'use strict';
// KaucJuż – grupy rodzinne: /api/v1/grupa/*, publiczny podgląd zaproszenia /api/v1/pub/g/:kod.
// Maks. 8 osób w grupie, 1 grupa na użytkownika, zaproszenie 6-znakowe ważne 7 dni.

const crypto = require('node:crypto');
const { mapaLimitow, limit, ipKlienta, json, bladApi, czytajJson } = require('./wspolne');
const { transakcja, nastepnaWersja } = require('./db');
const { utworzCzlonkostwo, nazwaSkrocona } = require('./czlonkostwo');

const ALFABET_KODU = 'ABCDEFGHJKMNPQRSTUVWXYZ23456789';
const DLUGOSC_KODU = 6;
const WAZNOSC_ZAPROSZENIA = 7 * 24 * 60 * 60 * 1000;
const MAX_CZLONKOW = 8;
const REGEX_KOD = new RegExp(`^[${ALFABET_KODU}]{${DLUGOSC_KODU}}$`);

function utworzGrupy({ db, krypto, konta, adresPubliczny }) {
  const bazaUrl = (adresPubliczny || 'https://kaucjuz.pl').replace(/\/+$/, '');
  const czlonkostwo = utworzCzlonkostwo(db);
  const limitDolacz = mapaLimitow();
  const limitPubG = mapaLimitow();

  const q = {
    grupa: db.prepare('SELECT * FROM grupy WHERE id = ?'),
    grupaPoKodzie: db.prepare('SELECT * FROM grupy WHERE kod_zaproszenia = ? AND zaproszenie_wygasa > ?'),
    kodZajety: db.prepare('SELECT 1 FROM grupy WHERE kod_zaproszenia = ?'),
    czlonkowie: db.prepare(
      `SELECT id, imie_szyfr, nazwisko_szyfr, dolaczyl_do_grupy FROM uzytkownicy
       WHERE grupa_id = ? ORDER BY dolaczyl_do_grupy ASC, id ASC`
    ),
    ilu: db.prepare('SELECT COUNT(*) AS n FROM uzytkownicy WHERE grupa_id = ?'),
    wstawGrupe: db.prepare('INSERT INTO grupy (id, nazwa_szyfr, admin_id, utworzono) VALUES (?, ?, ?, ?)'),
    dolacz: db.prepare('UPDATE uzytkownicy SET grupa_id = ?, dolaczyl_do_grupy = ? WHERE id = ?'),
    usunZaproszeniaDoGrupy: db.prepare(
      "DELETE FROM zaproszenia_bezposrednie WHERE typ = 'grupa' AND do_id = ? AND grupa_id = ?"
    ),
    usunZaproszeniaGrupy: db.prepare("DELETE FROM zaproszenia_bezposrednie WHERE typ = 'grupa' AND grupa_id = ?"),
    grupaUzytkownika: db.prepare('SELECT grupa_id FROM uzytkownicy WHERE id = ?'),
    nazwa: db.prepare('UPDATE grupy SET nazwa_szyfr = ? WHERE id = ?'),
    zaproszenie: db.prepare('UPDATE grupy SET kod_zaproszenia = ?, zaproszenie_wygasa = ? WHERE id = ?'),
    czlonek: db.prepare('SELECT id FROM uzytkownicy WHERE id = ? AND grupa_id = ?'),
    ustawAdmina: db.prepare('UPDATE grupy SET admin_id = ? WHERE id = ?'),
    podbijRodzinne: db.prepare('UPDATE bony SET wersja = ? WHERE uzytkownik_id = ? AND rodzinny = 1 AND usuniety = 0'),
    ileRodzinnych: db.prepare('SELECT COUNT(*) AS n FROM bony WHERE uzytkownik_id = ? AND rodzinny = 1 AND usuniety = 0'),
    admin: db.prepare('SELECT imie_szyfr, nazwisko_szyfr FROM uzytkownicy WHERE id = ?'),
  };

  function nowyKod() {
    for (let i = 0; i < 20; i++) {
      let kod = '';
      for (let j = 0; j < DLUGOSC_KODU; j++) kod += ALFABET_KODU[crypto.randomInt(ALFABET_KODU.length)];
      if (!q.kodZajety.get(kod)) return kod;
    }
    throw new Error('Nie udało się wygenerować kodu');
  }

  function opisZaproszenia(g) {
    if (!g.kod_zaproszenia || !g.zaproszenie_wygasa || g.zaproszenie_wygasa <= Date.now()) return null;
    return { kod: g.kod_zaproszenia, url: `${bazaUrl}/g/${g.kod_zaproszenia}`, wygasa: g.zaproszenie_wygasa };
  }

  function opisGrupy(g, uzytkownikId) {
    const czlonkowie = q.czlonkowie.all(g.id).map((c) => ({
      id: c.id,
      imie: krypto.odszyfruj(c.imie_szyfr) || 'Użytkownik',
      nazwisko: krypto.odszyfruj(c.nazwisko_szyfr) || '',
      admin: c.id === g.admin_id,
      dolaczyl: c.dolaczyl_do_grupy,
    }));
    return {
      id: g.id,
      nazwa: krypto.odszyfruj(g.nazwa_szyfr) || '',
      adminId: g.admin_id,
      utworzono: g.utworzono,
      czlonkowie,
      zaproszenie: g.admin_id === uzytkownikId ? opisZaproszenia(g) : null,
    };
  }

  // zwraca { u, g } albo null (po wysłaniu błędu); wymagaAdmina – 403 dla zwykłego członka
  function kontekst(req, res, wymagaAdmina) {
    const u = konta.uwierzytelnij(req);
    if (!u) {
      bladApi(res, 401, 'BRAK_AUTORYZACJI', 'Wymagane zalogowanie.');
      return null;
    }
    const g = u.grupaId ? q.grupa.get(u.grupaId) : null;
    if (!g) {
      bladApi(res, 404, 'NIE_ZNALEZIONO', 'Nie należysz do żadnej grupy.');
      return null;
    }
    if (wymagaAdmina && g.admin_id !== u.id) {
      bladApi(res, 403, 'BRAK_UPRAWNIEN', 'Tylko administrator grupy może to zrobić.');
      return null;
    }
    return { u, g };
  }

  function nazwaZBody(res, d) {
    const nazwa = typeof d.nazwa === 'string' ? d.nazwa.trim() : '';
    if (nazwa.length < 1 || nazwa.length > 40) {
      bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Nazwa grupy musi mieć od 1 do 40 znaków.');
      return null;
    }
    return nazwa;
  }

  function pobierzGrupe(req, res) {
    const u = konta.uwierzytelnij(req);
    if (!u) return bladApi(res, 401, 'BRAK_AUTORYZACJI', 'Wymagane zalogowanie.');
    const g = u.grupaId ? q.grupa.get(u.grupaId) : null;
    json(res, 200, { ok: true, grupa: g ? opisGrupy(g, u.id) : null });
  }

  async function utworzGrupe(req, res) {
    const u = konta.uwierzytelnij(req);
    if (!u) return bladApi(res, 401, 'BRAK_AUTORYZACJI', 'Wymagane zalogowanie.');
    const nazwa = nazwaZBody(res, await czytajJson(req));
    if (!nazwa) return;
    const id = crypto.randomUUID();
    const wynik = transakcja(db, () => {
      const teraz = Date.now();
      // u.grupaId z uwierzytelnienia może być nieaktualne tylko przy równoległych żądaniach tego samego konta
      if (q.grupaUzytkownika.get(u.id)?.grupa_id) return false;
      q.wstawGrupe.run(id, krypto.szyfruj(nazwa), u.id, teraz);
      q.dolacz.run(id, teraz, u.id);
      return true;
    });
    if (!wynik) return bladApi(res, 409, 'JUZ_W_GRUPIE', 'Należysz już do grupy.');
    json(res, 201, { ok: true, grupa: opisGrupy(q.grupa.get(id), u.id) });
  }

  async function zmienNazwe(req, res) {
    const k = kontekst(req, res, true);
    if (!k) return;
    const nazwa = nazwaZBody(res, await czytajJson(req));
    if (!nazwa) return;
    q.nazwa.run(krypto.szyfruj(nazwa), k.g.id);
    json(res, 200, { ok: true, grupa: opisGrupy(q.grupa.get(k.g.id), k.u.id) });
  }

  function noweZaproszenie(req, res) {
    const k = kontekst(req, res, true);
    if (!k) return;
    q.zaproszenie.run(nowyKod(), Date.now() + WAZNOSC_ZAPROSZENIA, k.g.id);
    json(res, 200, { ok: true, zaproszenie: opisZaproszenia(q.grupa.get(k.g.id)) });
  }

  function uniewaznijZaproszenie(req, res) {
    const k = kontekst(req, res, true);
    if (!k) return;
    q.zaproszenie.run(null, null, k.g.id);
    json(res, 200, { ok: true });
  }

  // GET /api/v1/pub/g/:kod
  function podgladZaproszenia(req, res, kodSurowy) {
    if (limit(limitPubG, ipKlienta(req), 60, 60 * 1000)) {
      return bladApi(res, 429, 'ZA_DUZO_PROB', 'Zbyt wiele zapytań. Spróbuj za chwilę.', true);
    }
    const kod = kodSurowy.toUpperCase();
    const g = REGEX_KOD.test(kod) ? q.grupaPoKodzie.get(kod, Date.now()) : null;
    if (!g) return bladApi(res, 410, 'LINK_NIEAKTYWNY', 'Zaproszenie jest nieaktywne.');
    const a = q.admin.get(g.admin_id);
    const liczba = q.ilu.get(g.id).n;
    json(res, 200, {
      ok: true,
      nazwa: krypto.odszyfruj(g.nazwa_szyfr) || '',
      liczbaCzlonkow: liczba,
      admin: a ? nazwaSkrocona(krypto, a.imie_szyfr, a.nazwisko_szyfr) : 'Użytkownik',
      pelna: liczba >= MAX_CZLONKOW,
    });
  }

  // Dołącza użytkownika do grupy; wołać wewnątrz transakcja().
  function dolaczUzytkownika(uzytkownikId, grupaId, { zuzyjKod = false } = {}) {
    if (q.grupaUzytkownika.get(uzytkownikId)?.grupa_id) return { blad: 'JUZ_W_GRUPIE' };
    const g = q.grupa.get(grupaId);
    if (!g) return { blad: 'LINK_NIEAKTYWNY' };
    if (q.ilu.get(g.id).n >= MAX_CZLONKOW) return { blad: 'GRUPA_PELNA' };
    q.dolacz.run(g.id, Date.now(), uzytkownikId);
    q.usunZaproszeniaDoGrupy.run(uzytkownikId, g.id);
    // bony rodzinne nowego członka mają trafić do pozostałych: nowa wersja globalna
    if (q.ileRodzinnych.get(uzytkownikId).n > 0) q.podbijRodzinne.run(nastepnaWersja(db), uzytkownikId);
    if (zuzyjKod) q.zaproszenie.run(null, null, g.id);
    return { grupaId: g.id };
  }

  async function dolaczDoGrupy(req, res) {
    const u = konta.uwierzytelnij(req);
    if (!u) return bladApi(res, 401, 'BRAK_AUTORYZACJI', 'Wymagane zalogowanie.');
    if (limit(limitDolacz, ipKlienta(req), 20, 60 * 60 * 1000)) {
      return bladApi(res, 429, 'ZA_DUZO_PROB', 'Zbyt wiele prób. Spróbuj ponownie za godzinę.', true);
    }
    const d = await czytajJson(req);
    const kod = typeof d.kod === 'string' ? d.kod.trim().toUpperCase() : '';
    if (!REGEX_KOD.test(kod)) return bladApi(res, 410, 'LINK_NIEAKTYWNY', 'Zaproszenie jest nieaktywne.');

    const wynik = transakcja(db, () => {
      if (q.grupaUzytkownika.get(u.id)?.grupa_id) return { blad: 'JUZ_W_GRUPIE' };
      const g = q.grupaPoKodzie.get(kod, Date.now());
      if (!g) return { blad: 'LINK_NIEAKTYWNY' };
      return dolaczUzytkownika(u.id, g.id, { zuzyjKod: true });
    });

    if (wynik.blad === 'JUZ_W_GRUPIE') return bladApi(res, 409, 'JUZ_W_GRUPIE', 'Należysz już do grupy.');
    if (wynik.blad === 'LINK_NIEAKTYWNY') return bladApi(res, 410, 'LINK_NIEAKTYWNY', 'Zaproszenie jest nieaktywne.');
    if (wynik.blad === 'GRUPA_PELNA') return bladApi(res, 409, 'GRUPA_PELNA', `Grupa ma już maksymalną liczbę członków (${MAX_CZLONKOW}).`);
    json(res, 200, { ok: true, grupa: opisGrupy(q.grupa.get(wynik.grupaId), u.id) });
  }

  function opuscGrupe(req, res) {
    const k = kontekst(req, res, false);
    if (!k) return;
    transakcja(db, () => czlonkostwo.wyjdzZGrupy(k.u.id));
    json(res, 200, { ok: true });
  }

  function usunCzlonka(req, res, id) {
    const k = kontekst(req, res, true);
    if (!k) return;
    if (id === k.u.id) return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Nie możesz usunąć samego siebie. Użyj opcji opuszczenia grupy.');
    if (!q.czlonek.get(id, k.g.id)) return bladApi(res, 404, 'NIE_ZNALEZIONO', 'Nie ma takiego członka w grupie.');
    transakcja(db, () => czlonkostwo.wyjdzZGrupy(id));
    json(res, 200, { ok: true });
  }

  async function przekazAdmina(req, res) {
    const k = kontekst(req, res, true);
    if (!k) return;
    const d = await czytajJson(req);
    if (typeof d.id !== 'string' || !q.czlonek.get(d.id, k.g.id)) {
      return bladApi(res, 404, 'NIE_ZNALEZIONO', 'Nie ma takiego członka w grupie.');
    }
    transakcja(db, () => {
      q.ustawAdmina.run(d.id, k.g.id);
      if (d.id !== k.u.id) q.usunZaproszeniaGrupy.run(k.g.id);
    });
    json(res, 200, { ok: true, grupa: opisGrupy(q.grupa.get(k.g.id), k.u.id) });
  }

  const trasy = {
    '/api/v1/grupa': { GET: pobierzGrupe, POST: utworzGrupe, PUT: zmienNazwe },
    '/api/v1/grupa/zaproszenie': { POST: noweZaproszenie, DELETE: uniewaznijZaproszenie },
    '/api/v1/grupa/dolacz': { POST: dolaczDoGrupy },
    '/api/v1/grupa/opusc': { POST: opuscGrupe },
    '/api/v1/grupa/admin': { POST: przekazAdmina },
  };

  async function obsluz(req, res, sciezka) {
    const mPub = /^\/api\/v1\/pub\/g\/([A-Za-z0-9]{1,16})$/.exec(sciezka);
    const mCzlonek = /^\/api\/v1\/grupa\/czlonkowie\/([0-9a-fA-F-]{36})$/.exec(sciezka);
    let fn = null;
    let arg;
    if (mPub) {
      fn = req.method === 'GET' ? podgladZaproszenia : null;
      arg = mPub[1];
    } else if (mCzlonek) {
      fn = req.method === 'DELETE' ? usunCzlonka : null;
      arg = mCzlonek[1];
    } else if (trasy[sciezka]) {
      fn = trasy[sciezka][req.method] || null;
    } else {
      return false;
    }
    if (!fn) {
      bladApi(res, 405, 'NIEPOPRAWNE_DANE', 'Niedozwolona metoda.');
      return true;
    }
    await fn(req, res, arg);
    return true;
  }

  return { obsluz, dolaczUzytkownika };
}

module.exports = { utworzGrupy };
