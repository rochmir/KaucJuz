'use strict';
// KaucJuż – konta użytkowników: rejestracja, logowanie, sesje, usuwanie konta.
// Nigdy nie logujemy e-maili, haseł, tokenów ani adresów IP.

const crypto = require('node:crypto');
const { log, mapaLimitow, limit, ipKlienta, json, bladApi, czytajJson, czyPoprawnaDataKalendarzowa } = require('./wspolne');
const { transakcja } = require('./db');
const { utworzCzlonkostwo } = require('./czlonkostwo');

const REGEX_EMAIL = /^[^\s@<>()[\]\\,;:"]+@[^\s@<>()[\]\\,;:"]+\.[^\s@<>()[\]\\,;:"]{2,}$/;
const GODZINA = 60 * 60 * 1000;
const DZIEN = 24 * GODZINA;
const WAZNOSC_SESJI = 180 * DZIEN;

const ZLE_DANE = 'Niepoprawny e-mail lub hasło.';

const PLCIE = new Set(['K', 'M', 'I', 'N']);
const MIN_WIEK = 13;
const MAX_WIEK = 120;

// pełne lata na dziś (UTC) dla daty RRRR-MM-DD
function wiekZDaty(data) {
  const [r, m, d] = data.split('-').map(Number);
  const dzis = new Date();
  let wiek = dzis.getUTCFullYear() - r;
  const mm = dzis.getUTCMonth() + 1;
  if (mm < m || (mm === m && dzis.getUTCDate() < d)) wiek -= 1;
  return wiek;
}

function utworzKonta({ db, krypto, zalaczniki }) {
  const czlonkostwo = utworzCzlonkostwo(db);
  const limitRejestracji = mapaLimitow();
  const limitLogowan = mapaLimitow();

  const q = {
    poEmailu: db.prepare('SELECT id, haslo, zablokowany FROM uzytkownicy WHERE email_hmac = ?'),
    wstawUzytkownika: db.prepare(
      `INSERT INTO uzytkownicy (id, email_hmac, email_szyfr, haslo, utworzono, ostatnio_aktywny,
                               imie_szyfr, nazwisko_szyfr, data_urodzenia_szyfr, plec, rok_urodzenia)
       VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`
    ),
    ustawProfil: db.prepare(
      'UPDATE uzytkownicy SET imie_szyfr = ?, nazwisko_szyfr = ?, data_urodzenia_szyfr = ?, plec = ?, rok_urodzenia = ? WHERE id = ?'
    ),
    opis: db.prepare(
      `SELECT id, email_szyfr, utworzono, imie_szyfr, nazwisko_szyfr, data_urodzenia_szyfr, plec, grupa_id, ranga
       FROM uzytkownicy WHERE id = ?`
    ),
    wstawSesje: db.prepare('INSERT INTO sesje (token_skrot, uzytkownik_id, utworzono, ostatnio) VALUES (?, ?, ?, ?)'),
    sesja: db.prepare(
      `SELECT s.ostatnio AS s_ostatnio, u.id, u.email_szyfr, u.haslo, u.utworzono, u.ostatnio_aktywny, u.zablokowany, u.grupa_id
       FROM sesje s JOIN uzytkownicy u ON u.id = s.uzytkownik_id WHERE s.token_skrot = ?`
    ),
    usunSesje: db.prepare('DELETE FROM sesje WHERE token_skrot = ?'),
    odswiezSesje: db.prepare('UPDATE sesje SET ostatnio = ? WHERE token_skrot = ?'),
    odswiezUzytkownika: db.prepare('UPDATE uzytkownicy SET ostatnio_aktywny = ? WHERE id = ?'),
    usunUzytkownika: db.prepare('DELETE FROM uzytkownicy WHERE id = ?'),
    haslo: db.prepare('SELECT haslo FROM uzytkownicy WHERE id = ?'),
    wygasleSesje: db.prepare('DELETE FROM sesje WHERE ostatnio < ?'),
    ustawOwnera: db.prepare("UPDATE uzytkownicy SET ranga = 'owner' WHERE email_hmac = ? AND ranga <> 'owner'"),
    zdejmijOwnera: db.prepare("UPDATE uzytkownicy SET ranga = 'admin' WHERE ranga = 'owner' AND email_hmac <> ?"),
    usunUdostepnieniaDla: db.prepare('DELETE FROM udostepnienia WHERE dla_id = ?'),
  };

  // Właściciel = konto o e-mailu z OWNER_EMAIL; każdy inny „owner” staje się „admin”.
  // Bez OWNER_EMAIL niczego nie zmieniamy (panel i tak jest wyłączony).
  function zapewnijOwnera(emailOwnera) {
    const email = typeof emailOwnera === 'string' ? emailOwnera.trim().toLowerCase() : '';
    if (!email) return;
    try {
      // Właściciel jest wiązany z ID konta przy pierwszym dopasowaniu OWNER_EMAIL. Po usunięciu konta
      // właściciela ponowna rejestracja tego samego adresu NIE przywraca rangi (zmień OWNER_EMAIL, by ją przypisać komuś nowemu).
      const h = krypto.hmac(email).toString('hex');
      const ust = (k) => (db.prepare('SELECT wartosc FROM ustawienia WHERE klucz = ?').get(k) || {}).wartosc;
      const zapisz = db.prepare('INSERT INTO ustawienia (klucz, wartosc) VALUES (?, ?) ON CONFLICT(klucz) DO UPDATE SET wartosc = excluded.wartosc');
      if (ust('owner_email_hmac') !== h) {
        zapisz.run('owner_email_hmac', h);
        db.prepare("DELETE FROM ustawienia WHERE klucz = 'owner_id'").run();
      }
      let ownerId = ust('owner_id');
      if (!ownerId) {
        const k = q.poEmailu.get(krypto.hmac(email));
        if (!k) return;
        ownerId = k.id;
        zapisz.run('owner_id', ownerId);
      }
      db.prepare("UPDATE uzytkownicy SET ranga = 'owner' WHERE id = ? AND ranga <> 'owner'").run(ownerId);
      db.prepare("UPDATE uzytkownicy SET ranga = 'admin' WHERE ranga = 'owner' AND id <> ?").run(ownerId);
    } catch (e) {
      log('Błąd ustawiania właściciela:', (e && (e.code || e.message)) || 'nieznany');
    }
  }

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
      grupaId: w.grupa_id ?? null,
      tokenSkrot: skrot,
    };
  }

  // obiekt „uzytkownik” z API; profil = null, gdy nie uzupełniony
  function opisUzytkownika(id) {
    const w = q.opis.get(id);
    const imie = krypto.odszyfruj(w.imie_szyfr);
    const profil = imie
      ? {
          imie,
          nazwisko: krypto.odszyfruj(w.nazwisko_szyfr) || '',
          plec: w.plec,
          dataUrodzenia: krypto.odszyfruj(w.data_urodzenia_szyfr),
        }
      : null;
    return {
      id: w.id,
      email: krypto.odszyfruj(w.email_szyfr),
      utworzono: w.utworzono,
      profil,
      grupaId: w.grupa_id ?? null,
      ranga: w.ranga || 'user',
    };
  }

  // waliduje pola profilu; zwraca obiekt do zapisu albo null (po wysłaniu odpowiedzi 400)
  function daneProfilu(res, d) {
    const imie = typeof d.imie === 'string' ? d.imie.trim() : '';
    const nazwisko = typeof d.nazwisko === 'string' ? d.nazwisko.trim() : '';
    if (imie.length < 1 || imie.length > 50) {
      bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Imię musi mieć od 1 do 50 znaków.');
      return null;
    }
    if (nazwisko.length < 1 || nazwisko.length > 50) {
      bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Nazwisko musi mieć od 1 do 50 znaków.');
      return null;
    }
    if (typeof d.plec !== 'string' || !PLCIE.has(d.plec)) {
      bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Pole "plec" musi mieć wartość K, M, I lub N.');
      return null;
    }
    if (!czyPoprawnaDataKalendarzowa(d.dataUrodzenia)) {
      bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Pole "dataUrodzenia" musi być poprawną datą w formacie RRRR-MM-DD.');
      return null;
    }
    const wiek = wiekZDaty(d.dataUrodzenia);
    if (wiek < 0 || wiek > MAX_WIEK) {
      bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Podaj prawdziwą datę urodzenia.');
      return null;
    }
    if (wiek < MIN_WIEK) {
      bladApi(res, 400, 'ZA_MLODY', `Z aplikacji mogą korzystać osoby w wieku co najmniej ${MIN_WIEK} lat.`);
      return null;
    }
    return { imie, nazwisko, plec: d.plec, dataUrodzenia: d.dataUrodzenia, rok: Number(d.dataUrodzenia.slice(0, 4)) };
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
    const tresc = await czytajJson(req);
    const dane = daneLogowania(res, tresc);
    if (!dane) return;
    const profil = daneProfilu(res, tresc);
    if (!profil) return;
    const emailHmac = krypto.hmac(dane.email);
    if (q.poEmailu.get(emailHmac)) return bladApi(res, 409, 'EMAIL_ZAJETY', 'Ten adres e-mail jest już zarejestrowany.');
    const hash = await krypto.hashujHaslo(dane.haslo);
    const id = crypto.randomUUID();
    const teraz = Date.now();
    try {
      q.wstawUzytkownika.run(
        id,
        emailHmac,
        krypto.szyfruj(dane.email),
        hash,
        teraz,
        teraz,
        krypto.szyfruj(profil.imie),
        krypto.szyfruj(profil.nazwisko),
        krypto.szyfruj(profil.dataUrodzenia),
        profil.plec,
        profil.rok
      );
    } catch (e) {
      if (/UNIQUE/i.test(String(e.message))) return bladApi(res, 409, 'EMAIL_ZAJETY', 'Ten adres e-mail jest już zarejestrowany.');
      throw e;
    }
    zapewnijOwnera(process.env.OWNER_EMAIL);
    const token = nowaSesja(id);
    json(res, 201, { ok: true, token, uzytkownik: opisUzytkownika(id) });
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
    q.odswiezUzytkownika.run(Date.now(), konto.id);
    zapewnijOwnera(process.env.OWNER_EMAIL);
    const token = nowaSesja(konto.id);
    json(res, 200, { ok: true, token, uzytkownik: opisUzytkownika(konto.id) });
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
    json(res, 200, { ok: true, uzytkownik: opisUzytkownika(u.id) });
  }

  async function zapiszProfil(req, res) {
    const u = uwierzytelnij(req);
    if (!u) return bladApi(res, 401, 'BRAK_AUTORYZACJI', 'Wymagane zalogowanie.');
    const profil = daneProfilu(res, await czytajJson(req));
    if (!profil) return;

    const obecny = q.opis.get(u.id);
    if (obecny) {
      const obecneImie = krypto.odszyfruj(obecny.imie_szyfr);
      const obecnaDataUrodzenia = krypto.odszyfruj(obecny.data_urodzenia_szyfr);
      const obecnaPlec = obecny.plec;

      const maImie = typeof obecneImie === 'string' && obecneImie.trim() !== '';
      const maDate = typeof obecnaDataUrodzenia === 'string' && obecnaDataUrodzenia.trim() !== '';
      const maPlec = typeof obecnaPlec === 'string' && obecnaPlec.trim() !== '';

      const zmienionoImie = maImie && profil.imie !== obecneImie.trim();
      const zmienionoDate = maDate && profil.dataUrodzenia !== obecnaDataUrodzenia.trim();
      const zmienionoPlec = maPlec && profil.plec !== obecnaPlec.trim();

      if (zmienionoImie || zmienionoDate || zmienionoPlec) {
        return bladApi(res, 409, 'PROFIL_ZABLOKOWANY', 'Imienia, daty urodzenia i płci nie można zmienić.');
      }
    }

    q.ustawProfil.run(
      krypto.szyfruj(profil.imie),
      krypto.szyfruj(profil.nazwisko),
      krypto.szyfruj(profil.dataUrodzenia),
      profil.plec,
      profil.rok,
      u.id
    );
    json(res, 200, { ok: true, uzytkownik: opisUzytkownika(u.id) });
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
    let plikiDoUsuniecia = [];
    transakcja(db, () => {
      czlonkostwo.wyjdzZGrupy(u.id); // przekazanie admina / usunięcie pustej grupy, stuby dla pozostałych
      if (zalaczniki) plikiDoUsuniecia = zalaczniki.usunWierszeDlaUzytkownika(u.id);
      q.usunUdostepnieniaDla.run(u.id); // udostępnienia skierowane do tego konta
      q.usunUzytkownika.run(u.id); // kaskadowo: sesje, bony, udostępnienia, znajomi
    });
    if (plikiDoUsuniecia.length && zalaczniki) await zalaczniki.usunPlikiZDysku(plikiDoUsuniecia);
    json(res, 200, { ok: true });
  }

  const trasy = {
    '/api/v1/auth/rejestracja': { POST: rejestracja },
    '/api/v1/auth/logowanie': { POST: logowanie },
    '/api/v1/auth/wylogowanie': { POST: wylogowanie },
    '/api/v1/ja': { GET: ja, DELETE: usunKonto },
    '/api/v1/ja/profil': { PUT: zapiszProfil },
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

  return { obsluz, uwierzytelnij, zapewnijOwnera };
}

module.exports = { utworzKonta };
