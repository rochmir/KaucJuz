'use strict';
// KaucJuż – konta użytkowników: rejestracja, logowanie, sesje, usuwanie konta.
// Nigdy nie logujemy e-maili, haseł, tokenów ani adresów IP.

const crypto = require('node:crypto');
const { mapaLimitow, limit, ipKlienta, json, bladApi, czytajJson } = require('./wspolne');

const REGEX_EMAIL = /^[^\s@<>()[\]\\,;:"]+@[^\s@<>()[\]\\,;:"]+\.[^\s@<>()[\]\\,;:"]{2,}$/;
const GODZINA = 60 * 60 * 1000;
const DZIEN = 24 * GODZINA;
const WAZNOSC_SESJI = 180 * DZIEN;

const ZLE_DANE = 'Niepoprawny e-mail lub hasło.';

function utworzKonta({ db, krypto }) {
  const limitRejestracji = mapaLimitow();
  const limitLogowan = mapaLimitow();

  const q = {
    poEmailu: db.prepare('SELECT id, haslo, zablokowany FROM uzytkownicy WHERE email_hmac = ?'),
    wstawUzytkownika: db.prepare(
      'INSERT INTO uzytkownicy (id, email_hmac, email_szyfr, haslo, utworzono, ostatnio_aktywny) VALUES (?, ?, ?, ?, ?, ?)'
    ),
    wstawSesje: db.prepare('INSERT INTO sesje (token_skrot, uzytkownik_id, utworzono, ostatnio) VALUES (?, ?, ?, ?)'),
    sesja: db.prepare(
      `SELECT s.ostatnio AS s_ostatnio, u.id, u.email_szyfr, u.haslo, u.utworzono, u.ostatnio_aktywny, u.zablokowany, u.wersja_bonow
       FROM sesje s JOIN uzytkownicy u ON u.id = s.uzytkownik_id WHERE s.token_skrot = ?`
    ),
    usunSesje: db.prepare('DELETE FROM sesje WHERE token_skrot = ?'),
    odswiezSesje: db.prepare('UPDATE sesje SET ostatnio = ? WHERE token_skrot = ?'),
    odswiezUzytkownika: db.prepare('UPDATE uzytkownicy SET ostatnio_aktywny = ? WHERE id = ?'),
    usunUzytkownika: db.prepare('DELETE FROM uzytkownicy WHERE id = ?'),
    haslo: db.prepare('SELECT haslo FROM uzytkownicy WHERE id = ?'),
    wygasleSesje: db.prepare('DELETE FROM sesje WHERE ostatnio < ?'),
  };

  const sprzatanie = () => {
    try {
      q.wygasleSesje.run(Date.now() - WAZNOSC_SESJI);
    } catch {
      /* sprzątanie nie jest krytyczne */
    }
  };
  sprzatanie();
  setInterval(sprzatanie, 6 * GODZINA).unref();

  function tokenZNaglowka(req) {
    const h = req.headers['authorization'];
    if (typeof h !== 'string') return null;
    const m = /^Bearer ([A-Za-z0-9_-]{20,100})$/.exec(h.trim());
    return m ? m[1] : null;
  }

  function uwierzytelnij(req) {
    const token = tokenZNaglowka(req);
    if (!token) return null;
    const skrot = krypto.skrot(token);
    const w = q.sesja.get(skrot);
    if (!w) return null;
    const teraz = Date.now();
    if (teraz - w.s_ostatnio > WAZNOSC_SESJI) {
      q.usunSesje.run(skrot);
      return null;
    }
    if (w.zablokowany === 1) return null;
    if (teraz - w.s_ostatnio > GODZINA) q.odswiezSesje.run(teraz, skrot);
    if (teraz - w.ostatnio_aktywny > GODZINA) q.odswiezUzytkownika.run(teraz, w.id);
    return {
      id: w.id,
      emailSzyfr: w.email_szyfr,
      haslo: w.haslo,
      utworzono: w.utworzono,
      wersjaBonow: w.wersja_bonow,
      tokenSkrot: skrot,
    };
  }

  function opisUzytkownika(u) {
    return { id: u.id, email: krypto.odszyfruj(u.emailSzyfr), utworzono: u.utworzono };
  }

  function nowaSesja(uzytkownikId) {
    const token = krypto.losowyToken(32);
    const teraz = Date.now();
    q.wstawSesje.run(krypto.skrot(token), uzytkownikId, teraz, teraz);
    return token;
  }

  // zwraca { email, haslo } albo null (po wysłaniu odpowiedzi 400)
  function daneLogowania(res, d) {
    const email = typeof d.email === 'string' ? d.email.trim().toLowerCase() : '';
    const haslo = typeof d.haslo === 'string' ? d.haslo : '';
    if (!email || email.length > 254 || !REGEX_EMAIL.test(email)) {
      bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Podaj poprawny adres e-mail.');
      return null;
    }
    if (haslo.length < 8 || haslo.length > 200) {
      bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Hasło musi mieć od 8 do 200 znaków.');
      return null;
    }
    return { email, haslo };
  }

  async function rejestracja(req, res) {
    if (limit(limitRejestracji, ipKlienta(req), 10, GODZINA)) {
      return bladApi(res, 429, 'ZA_DUZO_PROB', 'Zbyt wiele prób rejestracji. Spróbuj ponownie za godzinę.', true);
    }
    const dane = daneLogowania(res, await czytajJson(req));
    if (!dane) return;
    const emailHmac = krypto.hmac(dane.email);
    if (q.poEmailu.get(emailHmac)) return bladApi(res, 409, 'EMAIL_ZAJETY', 'Ten adres e-mail jest już zarejestrowany.');
    const hash = await krypto.hashujHaslo(dane.haslo);
    const id = crypto.randomUUID();
    const teraz = Date.now();
    try {
      q.wstawUzytkownika.run(id, emailHmac, krypto.szyfruj(dane.email), hash, teraz, teraz);
    } catch (e) {
      if (/UNIQUE/i.test(String(e.message))) return bladApi(res, 409, 'EMAIL_ZAJETY', 'Ten adres e-mail jest już zarejestrowany.');
      throw e;
    }
    const token = nowaSesja(id);
    json(res, 201, { ok: true, token, uzytkownik: { id, email: dane.email, utworzono: teraz } });
  }

  async function logowanie(req, res) {
    if (limit(limitLogowan, ipKlienta(req), 20, GODZINA)) {
      return bladApi(res, 429, 'ZA_DUZO_PROB', 'Zbyt wiele prób logowania. Spróbuj ponownie za godzinę.', true);
    }
    const dane = daneLogowania(res, await czytajJson(req));
    if (!dane) return;
    const konto = q.poEmailu.get(krypto.hmac(dane.email));
    // zawsze liczymy hash, żeby czas odpowiedzi nie zdradzał, czy konto istnieje
    const zgodne = await krypto.sprawdzHaslo(dane.haslo, konto ? konto.haslo : krypto.FALSZYWY_HASH);
    if (!konto || !zgodne) return bladApi(res, 401, 'ZLE_DANE_LOGOWANIA', ZLE_DANE);
    if (konto.zablokowany === 1) return bladApi(res, 403, 'KONTO_ZABLOKOWANE', 'To konto zostało zablokowane.');
    const w = db.prepare('SELECT email_szyfr, utworzono FROM uzytkownicy WHERE id = ?').get(konto.id);
    q.odswiezUzytkownika.run(Date.now(), konto.id);
    const token = nowaSesja(konto.id);
    json(res, 200, { ok: true, token, uzytkownik: opisUzytkownika({ id: konto.id, emailSzyfr: w.email_szyfr, utworzono: w.utworzono }) });
  }

  function wylogowanie(req, res) {
    const u = uwierzytelnij(req);
    if (!u) return bladApi(res, 401, 'BRAK_AUTORYZACJI', 'Wymagane zalogowanie.');
    q.usunSesje.run(u.tokenSkrot);
    json(res, 200, { ok: true });
  }

  function ja(req, res) {
    const u = uwierzytelnij(req);
    if (!u) return bladApi(res, 401, 'BRAK_AUTORYZACJI', 'Wymagane zalogowanie.');
    json(res, 200, { ok: true, uzytkownik: opisUzytkownika(u) });
  }

  async function usunKonto(req, res) {
    const u = uwierzytelnij(req);
    if (!u) return bladApi(res, 401, 'BRAK_AUTORYZACJI', 'Wymagane zalogowanie.');
    if (limit(limitLogowan, ipKlienta(req), 20, GODZINA)) {
      return bladApi(res, 429, 'ZA_DUZO_PROB', 'Zbyt wiele prób. Spróbuj ponownie za godzinę.', true);
    }
    const d = await czytajJson(req);
    const haslo = typeof d.haslo === 'string' ? d.haslo : '';
    if (!(await krypto.sprawdzHaslo(haslo, u.haslo))) return bladApi(res, 401, 'ZLE_DANE_LOGOWANIA', ZLE_DANE);
    q.usunUzytkownika.run(u.id); // kaskadowo: sesje, bony, udostępnienia
    json(res, 200, { ok: true });
  }

  const trasy = {
    '/api/v1/auth/rejestracja': { POST: rejestracja },
    '/api/v1/auth/logowanie': { POST: logowanie },
    '/api/v1/auth/wylogowanie': { POST: wylogowanie },
    '/api/v1/ja': { GET: ja, DELETE: usunKonto },
  };

  async function obsluz(req, res, sciezka) {
    const trasa = trasy[sciezka];
    if (!trasa) return false;
    const fn = trasa[req.method];
    if (!fn) {
      bladApi(res, 405, 'NIEPOPRAWNE_DANE', 'Niedozwolona metoda.', false);
      return true;
    }
    await fn(req, res);
    return true;
  }

  return { obsluz, uwierzytelnij };
}

module.exports = { utworzKonta };
