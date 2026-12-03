'use strict';
// KaucJuż – zgłoszenia od użytkowników: POST/GET /api/v1/zgloszenia i POST /api/v1/zgloszenia/:id/zalaczniki.

const crypto = require('node:crypto');
const { mapaLimitow, limit, json, bladApi, czytajJson } = require('./wspolne');
const { transakcja } = require('./db');
const {
  MAX_ZALACZNIKOW,
  MAX_ROZMIAR_ZALACZNIKA,
  SZYFR_NARZUT,
  TYPY_DOZWOLONE,
  sprawdzPoczatek,
  sprawdzSygnature,
} = require('./zalaczniki');

const TYPY = new Set(['blad', 'pomysl', 'inne']);
const MAX_TRESC = 2000;
const LIMIT_NA_DOBE = 10;
const LIMIT_ZALACZNIKOW_GODZINA = 30;
const DOBA = 24 * 60 * 60 * 1000;
const GODZINA = 60 * 60 * 1000;
const REGEX_WERSJA = /^[0-9A-Za-z._+-]{1,20}$/;
const REGEX_ZALACZNIK_SCIEZKA = /^\/api\/v1\/zgloszenia\/([A-Za-z0-9_-]{1,64})\/zalaczniki$/;
const STATUSY_OTWARTE = new Set(['nowe', 'przyjete']);

function odrzuc(req, res, status, kod, tekst) {
  if (res.headersSent) return;
  bladApi(res, status, kod, tekst, false);
  let odrzucone = 0;
  const timer = setTimeout(() => req.destroy(), 1500);
  timer.unref();
  const zakoncz = () => clearTimeout(timer);
  req.on('data', (k) => {
    odrzucone += k.length;
    if (odrzucone > 16 * 1024 * 1024) {
      zakoncz();
      req.destroy();
    }
  });
  req.on('end', zakoncz);
  req.on('close', zakoncz);
  req.resume();
}

function czytajSuroweCialo(req, typ) {
  return new Promise((resolve) => {
    const kawalki = [];
    let poczatek = Buffer.alloc(0);
    let rozmiar = 0;
    let zakonczono = false;

    const naDane = (kawalek) => {
      if (zakonczono) return;
      rozmiar += kawalek.length;
      if (rozmiar > MAX_ROZMIAR_ZALACZNIKA) {
        return przerwij(413, 'ZA_DUZY_PLIK', 'Plik jest za duży (maksymalnie 10 MB).');
      }
      if (poczatek.length < 12) {
        poczatek = Buffer.concat([poczatek, kawalek.subarray(0, 12 - poczatek.length)]);
        const okPoczatek = sprawdzPoczatek(typ, poczatek);
        if (okPoczatek === false) {
          return przerwij(400, 'NIEPOPRAWNE_DANE', 'Niepoprawny format lub sygnatura pliku.');
        }
      }
      kawalki.push(kawalek);
    };
    const naBlad = () => przerwij(400, 'NIEPOPRAWNE_DANE', 'Przerwano wysyłanie pliku.');
    const naKoniec = () => {
      if (zakonczono) return;
      if (rozmiar === 0) return koniec({ status: 400, kod: 'NIEPOPRAWNE_DANE', tekst: 'Plik nie może być pusty.' });
      const bufor = Buffer.concat(kawalki);
      if (!sprawdzSygnature(typ, bufor)) {
        return koniec({ status: 400, kod: 'NIEPOPRAWNE_DANE', tekst: 'Niepoprawny format lub sygnatura pliku.' });
      }
      koniec({ bufor });
    };

    const koniec = (wynik) => {
      if (zakonczono) return;
      zakonczono = true;
      req.off('data', naDane);
      req.off('aborted', naBlad);
      req.off('error', naBlad);
      req.off('end', naKoniec);
      resolve(wynik);
    };
    const przerwij = (status, kod, tekst) => {
      if (zakonczono) return;
      req.pause();
      koniec({ status, kod, tekst });
    };

    req.on('data', naDane);
    req.on('aborted', naBlad);
    req.on('error', naBlad);
    req.on('end', naKoniec);
  });
}

function utworzZgloszenia({ db, krypto, konta, zalaczniki }) {
  const limitZalacznikow = mapaLimitow();

  const q = {
    wstaw: db.prepare(
      `INSERT INTO zgloszenia (id, uzytkownik_id, typ, tresc_szyfr, wersja_app, status, utworzono, zmieniono)
       VALUES (?, ?, ?, ?, ?, 'nowe', ?, ?)`
    ),
    ileDzis: db.prepare('SELECT COUNT(*) AS n FROM zgloszenia WHERE uzytkownik_id = ? AND utworzono > ?'),
    moje: db.prepare(
      `SELECT id, typ, tresc_szyfr, status, odpowiedz_szyfr, utworzono, zmieniono
       FROM zgloszenia WHERE uzytkownik_id = ? ORDER BY utworzono DESC, id ASC LIMIT 50`
    ),
    zgloszenie: db.prepare('SELECT id, uzytkownik_id, status FROM zgloszenia WHERE id = ?'),
    ileZalacznikow: db.prepare('SELECT COUNT(*) AS n FROM zgloszenia_zalaczniki WHERE zgloszenie_id = ?'),
    wstawZalacznik: db.prepare(
      `INSERT INTO zgloszenia_zalaczniki (id, zgloszenie_id, plik, typ, rozmiar, utworzono)
       VALUES (?, ?, ?, ?, ?, ?)`
    ),
  };

  function opis(w) {
    return {
      id: w.id,
      typ: w.typ,
      tresc: krypto.odszyfruj(w.tresc_szyfr) || '',
      status: w.status,
      odpowiedz: w.odpowiedz_szyfr ? krypto.odszyfruj(w.odpowiedz_szyfr) : null,
      utworzono: w.utworzono,
      zmieniono: w.zmieniono,
    };
  }

  async function utworz(req, res) {
    const u = konta.uwierzytelnij(req);
    if (!u) return bladApi(res, 401, 'BRAK_AUTORYZACJI', 'Wymagane zalogowanie.');
    const d = await czytajJson(req);
    if (typeof d.typ !== 'string' || !TYPY.has(d.typ)) {
      return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Pole "typ" musi mieć wartość blad, pomysl lub inne.');
    }
    const tresc = typeof d.tresc === 'string' ? d.tresc.trim() : '';
    if (tresc.length < 1 || Array.from(tresc).length > MAX_TRESC) {
      return bladApi(res, 400, 'NIEPOPRAWNE_DANE', `Treść musi mieć od 1 do ${MAX_TRESC} znaków.`);
    }
    let wersjaApp = null;
    if (d.wersjaApp !== undefined && d.wersjaApp !== null) {
      if (typeof d.wersjaApp !== 'string' || !REGEX_WERSJA.test(d.wersjaApp)) {
        return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Pole "wersjaApp" jest niepoprawne.');
      }
      wersjaApp = d.wersjaApp;
    }
    const teraz = Date.now();
    if (q.ileDzis.get(u.id, teraz - DOBA).n >= LIMIT_NA_DOBE) {
      return bladApi(res, 429, 'ZA_DUZO_PROB', 'Wysłano już dziś dużo zgłoszeń. Spróbuj ponownie jutro.');
    }
    const id = crypto.randomUUID();
    q.wstaw.run(id, u.id, d.typ, krypto.szyfruj(tresc), wersjaApp, teraz, teraz);
    json(res, 201, {
      ok: true,
      zgloszenie: { id, typ: d.typ, tresc, status: 'nowe', odpowiedz: null, utworzono: teraz, zmieniono: teraz },
    });
  }

  function lista(req, res) {
    const u = konta.uwierzytelnij(req);
    if (!u) return bladApi(res, 401, 'BRAK_AUTORYZACJI', 'Wymagane zalogowanie.');
    json(res, 200, { ok: true, zgloszenia: q.moje.all(u.id).map(opis) });
  }

  async function dodajZalacznik(req, res, idZgloszenia) {
    const u = konta.uwierzytelnij(req);
    if (!u) return odrzuc(req, res, 401, 'BRAK_AUTORYZACJI', 'Wymagane zalogowanie.');
    if (limit(limitZalacznikow, u.id, LIMIT_ZALACZNIKOW_GODZINA, GODZINA)) {
      return odrzuc(req, res, 429, 'ZA_DUZO_PROB', 'Wysłano już dużo załączników. Spróbuj ponownie za godzinę.');
    }

    const zg = q.zgloszenie.get(idZgloszenia);
    if (!zg || zg.uzytkownik_id !== u.id) {
      return odrzuc(req, res, 404, 'NIE_ZNALEZIONO', 'Nie znaleziono zgłoszenia.');
    }
    if (!STATUSY_OTWARTE.has(zg.status)) {
      return odrzuc(req, res, 400, 'NIEPOPRAWNE_DANE', 'Do zamkniętego zgłoszenia nie można dodać załącznika.');
    }

    const typ = (req.headers['content-type'] || '').split(';')[0].trim().toLowerCase();
    if (!Object.prototype.hasOwnProperty.call(TYPY_DOZWOLONE, typ)) {
      return odrzuc(req, res, 400, 'NIEPOPRAWNE_DANE', 'Dozwolone typy to: image/jpeg, image/png, image/webp, video/mp4.');
    }
    if (q.ileZalacznikow.get(idZgloszenia).n >= MAX_ZALACZNIKOW) {
      return odrzuc(req, res, 400, 'NIEPOPRAWNE_DANE', `Maksymalna liczba załączników na zgłoszenie to ${MAX_ZALACZNIKOW}.`);
    }

    const deklarowane = Number(req.headers['content-length']);
    if (Number.isFinite(deklarowane) && deklarowane > MAX_ROZMIAR_ZALACZNIKA) {
      return odrzuc(req, res, 413, 'ZA_DUZY_PLIK', 'Plik jest za duży (maksymalnie 10 MB).');
    }
    if (!zalaczniki.maMiejsce((Number.isFinite(deklarowane) && deklarowane > 0 ? deklarowane : 0) + SZYFR_NARZUT)) {
      return odrzuc(req, res, 507, 'BLAD_SERWERA', 'Brak miejsca na serwerze. Spróbuj później.');
    }

    const odczyt = await czytajSuroweCialo(req, typ);
    if (!odczyt.bufor) {
      return odrzuc(req, res, odczyt.status, odczyt.kod, odczyt.tekst);
    }
    const rozmiarZaszyfrowany = odczyt.bufor.length + SZYFR_NARZUT;
    if (!zalaczniki.maMiejsce(rozmiarZaszyfrowany)) {
      return odrzuc(req, res, 507, 'BLAD_SERWERA', 'Brak miejsca na serwerze. Spróbuj później.');
    }
    zalaczniki.dodajBajty(rozmiarZaszyfrowany);

    let zapisany;
    try {
      zapisany = await zalaczniki.zapiszPlik(odczyt.bufor);
    } catch (e) {
      zalaczniki.odejmijBajty(rozmiarZaszyfrowany);
      throw e;
    }

    let wynik;
    try {
      wynik = transakcja(db, () => {
        const terazZg = q.zgloszenie.get(idZgloszenia);
        if (!terazZg || terazZg.uzytkownik_id !== u.id) {
          return { status: 404, kod: 'NIE_ZNALEZIONO', tekst: 'Nie znaleziono zgłoszenia.' };
        }
        if (!STATUSY_OTWARTE.has(terazZg.status)) {
          return { status: 400, kod: 'NIEPOPRAWNE_DANE', tekst: 'Do zamkniętego zgłoszenia nie można dodać załącznika.' };
        }
        if (q.ileZalacznikow.get(idZgloszenia).n >= MAX_ZALACZNIKOW) {
          return { status: 400, kod: 'NIEPOPRAWNE_DANE', tekst: `Maksymalna liczba załączników na zgłoszenie to ${MAX_ZALACZNIKOW}.` };
        }
        q.wstawZalacznik.run(zapisany.id, idZgloszenia, zapisany.plik, typ, odczyt.bufor.length, Date.now());
        return { ok: true };
      });
    } catch (e) {
      await zalaczniki.usunPlikiZDysku([zapisany.plik]);
      throw e;
    }

    if (!wynik.ok) {
      await zalaczniki.usunPlikiZDysku([zapisany.plik]);
      return bladApi(res, wynik.status, wynik.kod, wynik.tekst);
    }

    json(res, 201, { ok: true, id: zapisany.id });
  }

  async function obsluz(req, res, sciezka) {
    if (sciezka === '/api/v1/zgloszenia') {
      if (req.method === 'POST') await utworz(req, res);
      else if (req.method === 'GET') lista(req, res);
      else bladApi(res, 405, 'NIEPOPRAWNE_DANE', 'Niedozwolona metoda.');
      return true;
    }
    const m = REGEX_ZALACZNIK_SCIEZKA.exec(sciezka);
    if (m) {
      if (req.method === 'POST') await dodajZalacznik(req, res, m[1]);
      else bladApi(res, 405, 'NIEPOPRAWNE_DANE', 'Niedozwolona metoda.');
      return true;
    }
    return false;
  }

  return { obsluz };
}

module.exports = { utworzZgloszenia };
