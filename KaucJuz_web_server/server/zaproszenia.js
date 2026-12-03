'use strict';
// KaucJuż – zaproszenia bezpośrednie w aplikacji: /api/v1/zaproszenia/*.
// Typy: grupa (admin grupy zaprasza znajomego) i znajomy (członek grupy zaprasza innego członka tej grupy).

const crypto = require('node:crypto');
const { mapaLimitow, limit, json, bladApi, czytajJson } = require('./wspolne');
const { transakcja } = require('./db');
const { nazwaSkrocona } = require('./czlonkostwo');

const WAZNOSC_ZAPROSZENIA = 7 * 24 * 60 * 60 * 1000;
const MAX_CZLONKOW = 8;
const MAX_ZNAJOMYCH = 50;
const MAX_WYSLANYCH = 50;
const REGEX_UUID_V4 = /^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/;
const TYPY = new Set(['grupa', 'znajomy']);

const WARUNEK_WYKONALNE = `
  z.wygasa > ?
  AND u_od.zablokowany = 0 AND u_do.zablokowany = 0
  AND (
    (z.typ = 'grupa'
     AND g.id IS NOT NULL
     AND g.admin_id = z.od_id
     AND u_od.grupa_id = z.grupa_id
     AND (u_do.grupa_id IS NULL OR u_do.grupa_id != z.grupa_id)
     AND EXISTS (SELECT 1 FROM znajomi zn WHERE zn.a_id = z.od_id AND zn.b_id = z.do_id))
    OR
    (z.typ = 'znajomy'
     AND u_od.grupa_id IS NOT NULL
     AND u_od.grupa_id = u_do.grupa_id
     AND NOT EXISTS (SELECT 1 FROM znajomi zn WHERE zn.a_id = z.od_id AND zn.b_id = z.do_id))
  )
`;

function utworzZaproszenia({ db, krypto, konta, grupy, znajomi }) {
  const limitWyslij = mapaLimitow();

  const q = {
    odebrane: db.prepare(`
      SELECT z.id, z.typ, z.od_id, z.utworzono,
             u_od.imie_szyfr, u_od.nazwisko_szyfr,
             g.nazwa_szyfr AS grupa_nazwa_szyfr
      FROM zaproszenia_bezposrednie z
      JOIN uzytkownicy u_od ON u_od.id = z.od_id
      JOIN uzytkownicy u_do ON u_do.id = z.do_id
      LEFT JOIN grupy g ON g.id = z.grupa_id
      WHERE z.do_id = ? AND ${WARUNEK_WYKONALNE}
      ORDER BY z.utworzono DESC, z.id ASC
    `),
    wyslane: db.prepare(`
      SELECT z.id, z.typ, z.do_id
      FROM zaproszenia_bezposrednie z
      JOIN uzytkownicy u_od ON u_od.id = z.od_id
      JOIN uzytkownicy u_do ON u_do.id = z.do_id
      LEFT JOIN grupy g ON g.id = z.grupa_id
      WHERE z.od_id = ? AND ${WARUNEK_WYKONALNE}
      ORDER BY z.utworzono DESC, z.id ASC
    `),
    uzytkownik: db.prepare('SELECT id, grupa_id, zablokowany FROM uzytkownicy WHERE id = ?'),
    grupa: db.prepare('SELECT id, admin_id FROM grupy WHERE id = ?'),
    jestZnajomym: db.prepare('SELECT 1 FROM znajomi WHERE a_id = ? AND b_id = ?'),
    iluWGrupie: db.prepare('SELECT COUNT(*) AS n FROM uzytkownicy WHERE grupa_id = ?'),
    iluZnajomych: db.prepare('SELECT COUNT(*) AS n FROM znajomi WHERE a_id = ?'),
    ileWyslanych: db.prepare('SELECT COUNT(*) AS n FROM zaproszenia_bezposrednie WHERE od_id = ? AND wygasa > ?'),
    istniejace: db.prepare('SELECT id, grupa_id, wygasa FROM zaproszenia_bezposrednie WHERE typ = ? AND od_id = ? AND do_id = ?'),
    poId: db.prepare('SELECT * FROM zaproszenia_bezposrednie WHERE id = ?'),
    wstaw: db.prepare(`
      INSERT INTO zaproszenia_bezposrednie (id, typ, od_id, do_id, grupa_id, utworzono, wygasa)
      VALUES (?, ?, ?, ?, ?, ?, ?)
    `),
    usunPoId: db.prepare('DELETE FROM zaproszenia_bezposrednie WHERE id = ?'),
    usunZnajomychMiedzy: db.prepare(
      "DELETE FROM zaproszenia_bezposrednie WHERE typ = 'znajomy' AND ((od_id = ? AND do_id = ?) OR (od_id = ? AND do_id = ?))"
    ),
    wygasle: db.prepare('DELETE FROM zaproszenia_bezposrednie WHERE wygasa <= ?'),
  };

  const sprzatanie = () => {
    try {
      q.wygasle.run(Date.now());
    } catch {
      /* sprzątanie nie jest krytyczne */
    }
  };
  sprzatanie();
  setInterval(sprzatanie, 6 * 60 * 60 * 1000).unref();

  function lista(req, res) {
    const u = konta.uwierzytelnij(req);
    if (!u) return bladApi(res, 401, 'BRAK_AUTORYZACJI', 'Wymagane zalogowanie.');
    const teraz = Date.now();
    const odebrane = q.odebrane.all(u.id, teraz).map((w) => ({
      id: w.id,
      typ: w.typ,
      od: {
        id: w.od_id,
        imie: nazwaSkrocona(krypto, w.imie_szyfr, w.nazwisko_szyfr),
      },
      grupa: w.typ === 'grupa' ? (krypto.odszyfruj(w.grupa_nazwa_szyfr) || '') : null,
      utworzono: w.utworzono,
    }));
    const wyslane = q.wyslane.all(u.id, teraz).map((w) => ({
      id: w.id,
      typ: w.typ,
      dla: w.do_id,
    }));
    json(res, 200, { ok: true, odebrane, wyslane });
  }

  async function utworz(req, res) {
    const u = konta.uwierzytelnij(req);
    if (!u) return bladApi(res, 401, 'BRAK_AUTORYZACJI', 'Wymagane zalogowanie.');
    if (limit(limitWyslij, u.id, 30, 60 * 60 * 1000)) {
      return bladApi(res, 429, 'ZA_DUZO_PROB', 'Zbyt wiele prób. Spróbuj ponownie za godzinę.', true);
    }

    const d = await czytajJson(req);
    if (typeof d.typ !== 'string' || !TYPY.has(d.typ)) {
      return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Pole "typ" musi mieć wartość "grupa" albo "znajomy".');
    }
    if (typeof d.dla !== 'string' || !REGEX_UUID_V4.test(d.dla) || d.dla === u.id) {
      return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Pole "dla" jest niepoprawne.');
    }

    const wynik = transakcja(db, () => {
      const teraz = Date.now();
      const adresat = q.uzytkownik.get(d.dla);
      if (!adresat || adresat.zablokowany === 1) {
        return { status: 400, kod: 'NIEPOPRAWNE_DANE', tekst: 'Nie znaleziono adresata.' };
      }
      const nadawca = q.uzytkownik.get(u.id);
      const g = nadawca?.grupa_id ? q.grupa.get(nadawca.grupa_id) : null;
      if (!g) {
        return { status: 404, kod: 'NIE_ZNALEZIONO', tekst: 'Nie należysz do żadnej grupy.' };
      }

      if (d.typ === 'grupa') {
        if (g.admin_id !== u.id) {
          return { status: 403, kod: 'BRAK_UPRAWNIEN', tekst: 'Tylko administrator grupy może zapraszać do grupy.' };
        }
        if (!q.jestZnajomym.get(u.id, d.dla)) {
          return { status: 400, kod: 'NIEPOPRAWNE_DANE', tekst: 'Możesz zaprosić do grupy tylko swojego znajomego.' };
        }
        if (adresat.grupa_id === g.id) {
          return { status: 409, kod: 'JUZ_DODANY', tekst: 'Ta osoba jest już w tej grupie.' };
        }
        if (q.iluWGrupie.get(g.id).n >= MAX_CZLONKOW) {
          return { status: 400, kod: 'NIEPOPRAWNE_DANE', tekst: `Grupa ma już maksymalną liczbę członków (${MAX_CZLONKOW}).` };
        }
      } else {
        if (adresat.grupa_id !== g.id) {
          return { status: 400, kod: 'NIEPOPRAWNE_DANE', tekst: 'Możesz zaprosić tylko członka swojej grupy.' };
        }
        if (q.jestZnajomym.get(u.id, d.dla)) {
          return { status: 409, kod: 'JUZ_DODANY', tekst: 'Ta osoba jest już na Twojej liście znajomych.' };
        }
        if (q.iluZnajomych.get(u.id).n >= MAX_ZNAJOMYCH || q.iluZnajomych.get(d.dla).n >= MAX_ZNAJOMYCH) {
          return { status: 400, kod: 'NIEPOPRAWNE_DANE', tekst: `Osiągnięto maksymalną liczbę znajomych (${MAX_ZNAJOMYCH}).` };
        }
      }

      const istniejace = q.istniejace.get(d.typ, u.id, d.dla);
      if (istniejace) {
        const nieaktualne = istniejace.wygasa <= teraz || (d.typ === 'grupa' && istniejace.grupa_id !== g.id);
        if (!nieaktualne) {
          return { status: 409, kod: 'JUZ_DODANY', tekst: 'Takie zaproszenie już czeka na odpowiedź.' };
        }
        q.usunPoId.run(istniejace.id);
      }

      if (q.ileWyslanych.get(u.id, teraz).n >= MAX_WYSLANYCH) {
        return { status: 400, kod: 'NIEPOPRAWNE_DANE', tekst: 'Osiągnięto limit oczekujących zaproszeń.' };
      }

      const id = crypto.randomUUID();
      q.wstaw.run(id, d.typ, u.id, d.dla, d.typ === 'grupa' ? g.id : null, teraz, teraz + WAZNOSC_ZAPROSZENIA);
      return { status: 201, id };
    });

    if (wynik.status !== 201) return bladApi(res, wynik.status, wynik.kod, wynik.tekst);
    json(res, 201, { ok: true, id: wynik.id });
  }

  function przyjmij(req, res, id) {
    const u = konta.uwierzytelnij(req);
    if (!u) return bladApi(res, 401, 'BRAK_AUTORYZACJI', 'Wymagane zalogowanie.');

    const wynik = transakcja(db, () => {
      const teraz = Date.now();
      const z = q.poId.get(id);
      if (!z || z.do_id !== u.id || z.wygasa <= teraz) {
        return { status: 410, kod: 'LINK_NIEAKTYWNY', tekst: 'Zaproszenie jest nieaktywne.' };
      }
      const nadawca = q.uzytkownik.get(z.od_id);
      const adresat = q.uzytkownik.get(u.id);
      if (!nadawca || nadawca.zablokowany === 1 || !adresat) {
        return { status: 410, kod: 'LINK_NIEAKTYWNY', tekst: 'Zaproszenie jest nieaktywne.' };
      }

      if (z.typ === 'grupa') {
        const g = z.grupa_id ? q.grupa.get(z.grupa_id) : null;
        if (!g || g.admin_id !== z.od_id || nadawca.grupa_id !== z.grupa_id || !q.jestZnajomym.get(z.od_id, z.do_id)) {
          return { status: 410, kod: 'LINK_NIEAKTYWNY', tekst: 'Zaproszenie jest nieaktywne.' };
        }
        const dol = grupy.dolaczUzytkownika(u.id, z.grupa_id, { zuzyjKod: false });
        if (dol.blad === 'LINK_NIEAKTYWNY') return { status: 410, kod: 'LINK_NIEAKTYWNY', tekst: 'Zaproszenie jest nieaktywne.' };
        if (dol.blad === 'JUZ_W_GRUPIE') return { status: 409, kod: 'JUZ_W_GRUPIE', tekst: 'Należysz już do grupy.' };
        if (dol.blad === 'GRUPA_PELNA') {
          return { status: 409, kod: 'GRUPA_PELNA', tekst: `Grupa ma już maksymalną liczbę członków (${MAX_CZLONKOW}).` };
        }
        q.usunPoId.run(z.id);
        return { status: 200 };
      }

      if (!nadawca.grupa_id || nadawca.grupa_id !== adresat.grupa_id) {
        return { status: 410, kod: 'LINK_NIEAKTYWNY', tekst: 'Zaproszenie jest nieaktywne.' };
      }
      const dod = znajomi.dodajZnajomosc(u.id, z.od_id);
      if (dod.blad === 'JUZ_DODANY') return { status: 409, kod: 'JUZ_DODANY', tekst: 'Ta osoba jest już na Twojej liście znajomych.' };
      if (dod.blad === 'LIMIT') {
        return { status: 400, kod: 'NIEPOPRAWNE_DANE', tekst: `Osiągnięto maksymalną liczbę znajomych (${MAX_ZNAJOMYCH}).` };
      }
      q.usunZnajomychMiedzy.run(u.id, z.od_id, z.od_id, u.id);
      return { status: 200 };
    });

    if (wynik.status !== 200) return bladApi(res, wynik.status, wynik.kod, wynik.tekst);
    json(res, 200, { ok: true });
  }

  function usun(req, res, id) {
    const u = konta.uwierzytelnij(req);
    if (!u) return bladApi(res, 401, 'BRAK_AUTORYZACJI', 'Wymagane zalogowanie.');
    const z = q.poId.get(id);
    if (!z || (z.od_id !== u.id && z.do_id !== u.id)) {
      return bladApi(res, 404, 'NIE_ZNALEZIONO', 'Nie znaleziono zaproszenia.');
    }
    q.usunPoId.run(id);
    json(res, 200, { ok: true });
  }

  async function obsluz(req, res, sciezka) {
    if (sciezka === '/api/v1/zaproszenia') {
      if (req.method === 'GET') {
        lista(req, res);
        return true;
      }
      if (req.method === 'POST') {
        await utworz(req, res);
        return true;
      }
      bladApi(res, 405, 'NIEPOPRAWNE_DANE', 'Niedozwolona metoda.');
      return true;
    }

    const mPrzyjmij = /^\/api\/v1\/zaproszenia\/([0-9a-fA-F-]{36})\/przyjmij$/.exec(sciezka);
    if (mPrzyjmij) {
      if (req.method !== 'POST') {
        bladApi(res, 405, 'NIEPOPRAWNE_DANE', 'Niedozwolona metoda.');
        return true;
      }
      przyjmij(req, res, mPrzyjmij[1]);
      return true;
    }

    const mUsun = /^\/api\/v1\/zaproszenia\/([0-9a-fA-F-]{36})$/.exec(sciezka);
    if (mUsun) {
      if (req.method !== 'DELETE') {
        bladApi(res, 405, 'NIEPOPRAWNE_DANE', 'Niedozwolona metoda.');
        return true;
      }
      usun(req, res, mUsun[1]);
      return true;
    }

    return false;
  }

  return { obsluz };
}

module.exports = { utworzZaproszenia };
