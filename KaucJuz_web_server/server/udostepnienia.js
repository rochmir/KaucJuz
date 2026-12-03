'use strict';
// KaucJuż – udostępnianie bonów linkiem (POST/GET/DELETE /api/v1/udostepnienia, publiczne /api/v1/pub/u/...).

const crypto = require('node:crypto');
const { mapaLimitow, limit, ipKlienta, json, bladApi, czytajJson } = require('./wspolne');
const { transakcja, nastepnaWersja } = require('./db');
const { utworzCzlonkostwo, utworzOpisBonu, nazwaSkrocona } = require('./czlonkostwo');

const REGEX_UUID_V4 = /^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/;
const REGEX_TOKEN = /^[A-Za-z0-9_-]{16,64}$/;

function utworzUdostepnienia({ db, krypto, konta, adresPubliczny }) {
  const bazaUrl = (adresPubliczny || 'https://kaucjuz.pl').replace(/\/+$/, '');
  const limitPubU = mapaLimitow();
  const limitPubUzyj = mapaLimitow();
  const limitDodaj = mapaLimitow();
  const czlonkostwo = utworzCzlonkostwo(db);
  const opisBonu = utworzOpisBonu(db, krypto);

  const qUdostepnieniePoId = db.prepare('SELECT id, uzytkownik_id, uniewazniono FROM udostepnienia WHERE id = ?');
  const qUniewaznij = db.prepare('UPDATE udostepnienia SET uniewazniono = 1 WHERE id = ?');
  const qSprawdzWlasnyBon = db.prepare('SELECT id FROM bony WHERE id = ? AND uzytkownik_id = ? AND usuniety = 0');
  const qWstawUdostepnienie = db.prepare(`
    INSERT INTO udostepnienia (id, uzytkownik_id, token_skrot, token_szyfr, utworzono, wygasa, uniewazniono, dla_id)
    VALUES (?, ?, ?, ?, ?, ?, 0, ?)
  `);
  const qJestZnajomym = db.prepare('SELECT 1 FROM znajomi WHERE a_id = ? AND b_id = ?');
  const qImie = db.prepare('SELECT imie_szyfr, nazwisko_szyfr FROM uzytkownicy WHERE id = ?');
  const qOdebrane = db.prepare(`
    SELECT ud.id, ud.uzytkownik_id, ud.token_szyfr, ud.utworzono, ud.wygasa
    FROM udostepnienia ud
    JOIN znajomi z ON z.a_id = ud.dla_id AND z.b_id = ud.uzytkownik_id
    JOIN uzytkownicy u ON u.id = ud.uzytkownik_id
    WHERE ud.dla_id = ? AND ud.uniewazniono = 0 AND ud.wygasa >= ? AND u.zablokowany = 0
    ORDER BY ud.utworzono DESC
  `);
  const qBonyOdebrane = db.prepare(`
    SELECT b.id, b.siec, b.kwota_gr, b.termin, b.uzyty
    FROM udostepnienia_bony ub JOIN bony b ON b.id = ub.bon_id
    WHERE ub.udostepnienie_id = ? AND b.usuniety = 0
      AND NOT EXISTS (
        SELECT 1 FROM bony b2
        WHERE b2.uzytkownik_id = ? AND b2.usuniety = 0
          AND COALESCE(b2.zrodlo_id, b2.id) = COALESCE(b.zrodlo_id, b.id)
      )
    ORDER BY b.termin IS NULL, b.termin ASC, b.utworzono ASC
  `);
  const qUsunBonZUdostepnienia = db.prepare('DELETE FROM udostepnienia_bony WHERE udostepnienie_id = ? AND bon_id = ?');
  const qIleAktywnychWUdostepnieniu = db.prepare(`
    SELECT COUNT(*) AS n
    FROM udostepnienia_bony ub JOIN bony b ON b.id = ub.bon_id
    WHERE ub.udostepnienie_id = ? AND b.usuniety = 0
  `);

  // { id, imie } albo null, gdy konta już nie ma
  function opisOsoby(id) {
    if (!id) return null;
    const w = qImie.get(id);
    return w ? { id, imie: nazwaSkrocona(krypto, w.imie_szyfr, w.nazwisko_szyfr) } : null;
  }
  const qWstawRelacjeBonu = db.prepare('INSERT INTO udostepnienia_bony (udostepnienie_id, bon_id) VALUES (?, ?)');
  const qPobierzUdostepnieniaUzytkownika = db.prepare(`
    SELECT id, token_szyfr, utworzono, wygasa, uniewazniono, dla_id
    FROM udostepnienia
    WHERE uzytkownik_id = ?
      AND (
        (uniewazniono = 0 AND wygasa >= ?)
        OR wygasa >= ?
        OR utworzono >= ?
      )
    ORDER BY utworzono DESC
  `);
  const qBonyDlaUdostepnienia = db.prepare('SELECT bon_id FROM udostepnienia_bony WHERE udostepnienie_id = ?');

  const qPubUdostepnienie = db.prepare(`
    SELECT ud.id, ud.uzytkownik_id, ud.wygasa, ud.uniewazniono, u.zablokowany
    FROM udostepnienia ud
    JOIN uzytkownicy u ON u.id = ud.uzytkownik_id
    WHERE ud.token_skrot = ?
  `);
  const qPubBony = db.prepare(`
    SELECT b.id, b.siec, b.kwota_gr, b.termin, b.kod_szyfr, b.typ_kodu_szyfr, b.adres_szyfr,
           b.uzyty, b.uzyty_kiedy,
           s.nazwa AS siec_nazwa, s.litera AS siec_litera, s.kolor AS siec_kolor
    FROM udostepnienia_bony ub
    JOIN bony b ON b.id = ub.bon_id
    LEFT JOIN sieci s ON s.id = b.siec
    WHERE ub.udostepnienie_id = ? AND b.usuniety = 0
    ORDER BY b.termin IS NULL, b.termin ASC, b.utworzono ASC
  `);
  const qPubBonWUdostepnieniu = db.prepare(`
    SELECT b.id, b.uzytkownik_id, b.uzyty, b.uzyty_kiedy, b.usuniety, b.zrodlo_id
    FROM udostepnienia_bony ub
    JOIN bony b ON b.id = ub.bon_id
    WHERE ub.udostepnienie_id = ? AND b.id = ?
  `);
  const qPobierzStanBonu = db.prepare('SELECT uzyty, uzyty_kiedy FROM bony WHERE id = ?');

  // ---------- POST /api/v1/udostepnienia ----------
  async function utworzUdostepnienie(req, res) {
    const u = konta.uwierzytelnij(req);
    if (!u) return bladApi(res, 401, 'BRAK_AUTORYZACJI', 'Wymagane zalogowanie.');

    const d = await czytajJson(req);
    if (!d || !Array.isArray(d.bony)) {
      return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Pole "bony" musi być tablicą identyfikatorów.');
    }
    if (d.bony.length < 1 || d.bony.length > 20) {
      return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Udostępnienie musi zawierać od 1 do 20 bonów.');
    }
    if (typeof d.dni !== 'number' || !Number.isInteger(d.dni) || d.dni < 1 || d.dni > 30) {
      return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Pole "dni" musi być liczbą całkowitą z zakresu 1–30.');
    }

    if (d.dla !== undefined && d.dla !== null) {
      if (typeof d.dla !== 'string' || !REGEX_UUID_V4.test(d.dla) || !qJestZnajomym.get(u.id, d.dla)) {
        return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Pole "dla" musi być identyfikatorem Twojego znajomego.');
      }
    }
    const dlaId = typeof d.dla === 'string' ? d.dla : null;

    const unikalneBony = new Set();
    for (let i = 0; i < d.bony.length; i++) {
      const bonId = d.bony[i];
      if (typeof bonId !== 'string' || !REGEX_UUID_V4.test(bonId)) {
        return bladApi(res, 400, 'NIEPOPRAWNE_DANE', `Niepoprawny identyfikator bonu pod indeksem ${i}.`);
      }
      if (unikalneBony.has(bonId)) {
        return bladApi(res, 400, 'NIEPOPRAWNE_DANE', `Zduplikowany identyfikator bonu pod indeksem ${i}.`);
      }
      unikalneBony.add(bonId);
    }

    for (const bonId of d.bony) {
      const w = qSprawdzWlasnyBon.get(bonId, u.id);
      if (!w) {
        return bladApi(res, 400, 'NIEPOPRAWNE_DANE', `Bon "${bonId}" nie istnieje, jest usunięty lub należy do innego konta.`);
      }
    }

    const id = crypto.randomUUID();
    const token = krypto.losowyToken(24);
    const tokenSkrot = krypto.skrot(token);
    const tokenSzyfr = krypto.szyfruj(token);
    const teraz = Date.now();
    const wygasa = teraz + d.dni * 24 * 60 * 60 * 1000;

    transakcja(db, () => {
      qWstawUdostepnienie.run(id, u.id, tokenSkrot, tokenSzyfr, teraz, wygasa, dlaId);
      for (const bonId of d.bony) {
        qWstawRelacjeBonu.run(id, bonId);
      }
    });

    const url = `${bazaUrl}/u/${token}`;
    json(res, 201, {
      ok: true,
      udostepnienie: {
        id,
        url,
        bony: d.bony,
        utworzono: teraz,
        wygasa,
        uniewazniono: false,
        dla: opisOsoby(dlaId),
      },
    });
  }

  const qPelnyBon = db.prepare('SELECT * FROM bony WHERE id = ?');
  const qBonIstnieje = db.prepare('SELECT uzytkownik_id FROM bony WHERE id = ?');
  const qMojaRodzina = db.prepare(
    'SELECT 1 FROM bony WHERE uzytkownik_id = ? AND usuniety = 0 AND (id = ? OR zrodlo_id = ?) LIMIT 1'
  );
  const qLiczbaAktywnych = db.prepare('SELECT COUNT(*) AS ile FROM bony WHERE uzytkownik_id = ? AND usuniety = 0');
  const qLiczbaWszystkich = db.prepare('SELECT COUNT(*) AS ile FROM bony WHERE uzytkownik_id = ?');
  const qWstawKopie = db.prepare(`
    INSERT INTO bony (id, uzytkownik_id, siec, kwota_gr, termin, data_wydania, kod_szyfr, typ_kodu_szyfr, adres_szyfr,
                      uzyty, uzyty_kiedy, uzyty_przez_link, usuniety, zmieniono, utworzono, wersja, rodzinny, zrodlo_id)
    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 0, 0, ?, ?, ?, ?, ?)
  `);

  // ---------- POST /api/v1/udostepnienia/dodaj ----------
  // Kopia powiązana: odbiorca dostaje własny bon, którego status „wykorzystany” jest wspólny z całą rodziną kopii.
  async function dodajKopie(req, res) {
    const u = konta.uwierzytelnij(req);
    if (!u) return bladApi(res, 401, 'BRAK_AUTORYZACJI', 'Wymagane zalogowanie.');
    if (limit(limitDodaj, ipKlienta(req), 60, 60 * 60 * 1000)) {
      return bladApi(res, 429, 'ZA_DUZO_PROB', 'Zbyt wiele prób. Spróbuj ponownie później.', true);
    }

    const d = await czytajJson(req);
    if (typeof d.token !== 'string' || !REGEX_TOKEN.test(d.token)) {
      return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Pole "token" jest niepoprawne.');
    }
    if (typeof d.bonId !== 'string' || !REGEX_UUID_V4.test(d.bonId)) {
      return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Pole "bonId" musi być poprawnym UUID v4.');
    }
    if (typeof d.id !== 'string' || !REGEX_UUID_V4.test(d.id)) {
      return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Pole "id" musi być poprawnym UUID v4 zapisanym małymi literami.');
    }
    if (d.rodzinny !== undefined && typeof d.rodzinny !== 'boolean') {
      return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Pole "rodzinny" musi być wartością logiczną.');
    }

    const ud = qPubUdostepnienie.get(krypto.skrot(d.token));
    if (!ud || ud.uniewazniono === 1 || ud.wygasa < Date.now() || ud.zablokowany === 1) {
      return bladApi(res, 410, 'LINK_NIEAKTYWNY', 'Link jest nieaktywny.');
    }
    const w = qPubBonWUdostepnieniu.get(ud.id, d.bonId);
    if (!w || w.usuniety === 1) {
      return bladApi(res, 404, 'NIE_ZNALEZIONO', 'Bon nie istnieje w tym udostępnieniu lub został usunięty.');
    }
    if (qBonIstnieje.get(d.id)) {
      // ponowienie po zgubionej odpowiedzi: ta sama kopia tego samego użytkownika -> zwróć ją
      const istniejacy = qPelnyBon.get(d.id);
      const korzenOryginalu = w.zrodlo_id || d.bonId;
      if (istniejacy && istniejacy.uzytkownik_id === u.id && istniejacy.usuniety === 0 &&
          istniejacy.zrodlo_id === korzenOryginalu) {
        return json(res, 201, { ok: true, bon: opisBonu(istniejacy) });
      }
      return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Bon o takim identyfikatorze już istnieje.');
    }

    const wynik = transakcja(db, () => {
      const orig = qPelnyBon.get(d.bonId);
      if (!orig || orig.usuniety === 1) return { status: 404 };
      const korzen = orig.zrodlo_id || orig.id;
      if (qMojaRodzina.get(u.id, korzen, korzen)) return { status: 409 };
      if (qLiczbaAktywnych.get(u.id).ile + 1 > 500) return { status: 400, tekst: 'Przekroczono limit 500 bonów na konto.' };
      if (qLiczbaWszystkich.get(u.id).ile + 1 > 5000) return { status: 400, tekst: 'Przekroczono limit 5000 bonów na konto.' };
      const teraz = Date.now();
      qWstawKopie.run(
        d.id,
        u.id,
        orig.siec ?? null,
        orig.kwota_gr ?? null,
        orig.termin ?? null,
        orig.data_wydania ?? null,
        orig.kod_szyfr,
        orig.typ_kodu_szyfr,
        orig.adres_szyfr,
        orig.uzyty,
        orig.uzyty_kiedy ?? null,
        teraz,
        teraz,
        nastepnaWersja(db),
        d.rodzinny === true ? 1 : 0,
        korzen
      );
      return { status: 201, bon: opisBonu(qPelnyBon.get(d.id)) };
    });

    if (wynik.status === 404) return bladApi(res, 404, 'NIE_ZNALEZIONO', 'Bon nie istnieje w tym udostępnieniu lub został usunięty.');
    if (wynik.status === 409) return bladApi(res, 409, 'JUZ_DODANY', 'Masz już ten bon w aplikacji.');
    if (wynik.status === 400) return bladApi(res, 400, 'NIEPOPRAWNE_DANE', wynik.tekst);
    json(res, 201, { ok: true, bon: wynik.bon });
  }

  // ---------- GET /api/v1/udostepnienia ----------
  async function pobierzUdostepnienia(req, res) {
    const u = konta.uwierzytelnij(req);
    if (!u) return bladApi(res, 401, 'BRAK_AUTORYZACJI', 'Wymagane zalogowanie.');

    const teraz = Date.now();
    const granica30Dni = teraz - 30 * 24 * 60 * 60 * 1000;

    const wiersze = qPobierzUdostepnieniaUzytkownika.all(u.id, teraz, granica30Dni, granica30Dni);
    const udostepnienia = wiersze.map((w) => {
      const token = krypto.odszyfruj(w.token_szyfr);
      const bonyWiersze = qBonyDlaUdostepnienia.all(w.id);
      return {
        id: w.id,
        url: token ? `${bazaUrl}/u/${token}` : null,
        bony: bonyWiersze.map((b) => b.bon_id),
        utworzono: w.utworzono,
        wygasa: w.wygasa,
        uniewazniono: w.uniewazniono === 1,
        dla: opisOsoby(w.dla_id),
      };
    });

    json(res, 200, { ok: true, udostepnienia });
  }

  // ---------- GET /api/v1/udostepnienia/odebrane ----------
  // Aktywne udostępnienia skierowane do mnie od osób, które nadal są moimi znajomymi (bez kodów bonów).
  async function pobierzOdebrane(req, res) {
    const u = konta.uwierzytelnij(req);
    if (!u) return bladApi(res, 401, 'BRAK_AUTORYZACJI', 'Wymagane zalogowanie.');
    const odebrane = [];
    for (const w of qOdebrane.all(u.id, Date.now())) {
      const token = krypto.odszyfruj(w.token_szyfr);
      const od = opisOsoby(w.uzytkownik_id);
      if (!token || !od) continue;
      const bony = qBonyOdebrane.all(w.id, u.id);
      if (bony.length === 0) continue;
      odebrane.push({
        id: w.id,
        token,
        od,
        bony: bony.map((b) => ({
          id: b.id,
          siec: b.siec ?? null,
          kwotaGr: b.kwota_gr ?? null,
          termin: b.termin ?? null,
          uzyty: b.uzyty === 1,
        })),
        utworzono: w.utworzono,
        wygasa: w.wygasa,
      });
    }
    json(res, 200, { ok: true, odebrane });
  }

  // ---------- DELETE /api/v1/udostepnienia/:id ----------
  async function usunUdostepnienie(req, res, id) {
    const u = konta.uwierzytelnij(req);
    if (!u) return bladApi(res, 401, 'BRAK_AUTORYZACJI', 'Wymagane zalogowanie.');

    const w = qUdostepnieniePoId.get(id);
    if (!w || w.uzytkownik_id !== u.id) {
      return bladApi(res, 404, 'NIE_ZNALEZIONO', 'Nie znaleziono udostępnienia.');
    }

    qUniewaznij.run(id);
    json(res, 200, { ok: true });
  }

  // ---------- DELETE /api/v1/udostepnienia/:id/bony/:bonId ----------
  async function usunBonZUdostepnienia(req, res, id, bonId) {
    const u = konta.uwierzytelnij(req);
    if (!u) return bladApi(res, 401, 'BRAK_AUTORYZACJI', 'Wymagane zalogowanie.');

    const wynik = transakcja(db, () => {
      const w = qUdostepnieniePoId.get(id);
      if (!w || w.uzytkownik_id !== u.id) return null;
      const info = qUsunBonZUdostepnienia.run(id, bonId);
      if (info.changes === 0) return null;
      const pozostalo = qIleAktywnychWUdostepnieniu.get(id).n;
      const uniewazniono = w.uniewazniono === 1 || pozostalo === 0;
      if (w.uniewazniono === 0 && pozostalo === 0) qUniewaznij.run(id);
      return { uniewazniono };
    });

    if (!wynik) {
      return bladApi(res, 404, 'NIE_ZNALEZIONO', 'Nie znaleziono bonu w tym udostępnieniu.');
    }
    json(res, 200, { ok: true, uniewazniono: wynik.uniewazniono });
  }

  // ---------- GET /api/v1/pub/u/:token ----------
  async function pobierzPubU(req, res, token) {
    if (limit(limitPubU, ipKlienta(req), 120, 60 * 1000)) {
      return bladApi(res, 429, 'ZA_DUZO_PROB', 'Zbyt wiele zapytań. Spróbuj za chwilę.', true);
    }

    const tokenSkrot = krypto.skrot(token);
    const ud = qPubUdostepnienie.get(tokenSkrot);
    if (!ud || ud.uniewazniono === 1 || ud.wygasa < Date.now() || ud.zablokowany === 1) {
      return bladApi(res, 410, 'LINK_NIEAKTYWNY', 'Link jest nieaktywny.');
    }

    const wiersze = qPubBony.all(ud.id);
    const bony = wiersze.map((b) => ({
      id: b.id,
      siec: b.siec
        ? {
            id: b.siec,
            nazwa: b.siec_nazwa || b.siec,
            litera: b.siec_litera || b.siec.slice(0, 1).toUpperCase(),
            kolor: b.siec_kolor || '#587066',
          }
        : null,
      kwotaGr: b.kwota_gr ?? null,
      termin: b.termin ?? null,
      kod: krypto.odszyfruj(b.kod_szyfr),
      typKodu: krypto.odszyfruj(b.typ_kodu_szyfr),
      adres: krypto.odszyfruj(b.adres_szyfr),
      uzyty: b.uzyty === 1,
      uzytyKiedy: b.uzyty_kiedy ?? null,
    }));

    json(res, 200, {
      ok: true,
      wygasa: ud.wygasa,
      bony,
    });
  }

  // ---------- POST /api/v1/pub/u/:token/bony/:id/uzyj ----------
  async function uzyjBonuPrzezLink(req, res, token, bonId) {
    if (limit(limitPubUzyj, ipKlienta(req), 30, 60 * 1000)) {
      return bladApi(res, 429, 'ZA_DUZO_PROB', 'Zbyt wiele prób. Spróbuj za chwilę.', true);
    }

    const tokenSkrot = krypto.skrot(token);
    const ud = qPubUdostepnienie.get(tokenSkrot);
    if (!ud || ud.uniewazniono === 1 || ud.wygasa < Date.now() || ud.zablokowany === 1) {
      return bladApi(res, 410, 'LINK_NIEAKTYWNY', 'Link jest nieaktywny.');
    }

    const bonWiersz = qPubBonWUdostepnieniu.get(ud.id, bonId);
    if (!bonWiersz || bonWiersz.usuniety === 1) {
      return bladApi(res, 404, 'NIE_ZNALEZIONO', 'Bon nie istnieje w tym udostępnieniu lub został usunięty.');
    }

    if (bonWiersz.uzyty === 1) {
      return json(res, 200, {
        ok: true,
        uzyty: true,
        uzytyKiedy: bonWiersz.uzyty_kiedy,
        juzByl: true,
      });
    }

    const teraz = Date.now();
    const wynik = transakcja(db, () => {
      const aktualny = qPobierzStanBonu.get(bonId);
      if (aktualny && aktualny.uzyty === 1) {
        return { ok: true, uzyty: true, uzytyKiedy: aktualny.uzyty_kiedy, juzByl: true };
      }

      // cała rodzina kopii (oryginał + kopie powiązane) dostaje status „wykorzystany”
      czlonkostwo.propagujUzyty(bonId, teraz, bonId);

      return { ok: true, uzyty: true, uzytyKiedy: teraz, juzByl: false };
    });

    json(res, 200, wynik);
  }

  async function obsluz(req, res, sciezka) {
    if (sciezka === '/api/v1/udostepnienia') {
      if (req.method === 'GET') {
        await pobierzUdostepnienia(req, res);
        return true;
      }
      if (req.method === 'POST') {
        await utworzUdostepnienie(req, res);
        return true;
      }
      bladApi(res, 405, 'NIEPOPRAWNE_DANE', 'Niedozwolona metoda.');
      return true;
    }

    if (sciezka === '/api/v1/udostepnienia/odebrane') {
      if (req.method !== 'GET') {
        bladApi(res, 405, 'NIEPOPRAWNE_DANE', 'Niedozwolona metoda.');
        return true;
      }
      await pobierzOdebrane(req, res);
      return true;
    }

    if (sciezka === '/api/v1/udostepnienia/dodaj') {
      if (req.method !== 'POST') {
        bladApi(res, 405, 'NIEPOPRAWNE_DANE', 'Niedozwolona metoda.');
        return true;
      }
      await dodajKopie(req, res);
      return true;
    }

    const mUsunBon = /^\/api\/v1\/udostepnienia\/([0-9a-fA-F-]{36})\/bony\/([0-9a-fA-F-]{36})$/.exec(sciezka);
    if (mUsunBon) {
      if (req.method !== 'DELETE') {
        bladApi(res, 405, 'NIEPOPRAWNE_DANE', 'Niedozwolona metoda.');
        return true;
      }
      await usunBonZUdostepnienia(req, res, mUsunBon[1], mUsunBon[2]);
      return true;
    }

    const mUsun = /^\/api\/v1\/udostepnienia\/([0-9a-fA-F-]{36})$/.exec(sciezka);
    if (mUsun) {
      if (req.method !== 'DELETE') {
        bladApi(res, 405, 'NIEPOPRAWNE_DANE', 'Niedozwolona metoda.');
        return true;
      }
      await usunUdostepnienie(req, res, mUsun[1]);
      return true;
    }

    const mUzyj = /^\/api\/v1\/pub\/u\/([A-Za-z0-9_-]{16,64})\/bony\/([0-9a-fA-F-]{36})\/uzyj$/.exec(sciezka);
    if (mUzyj) {
      if (req.method !== 'POST') {
        bladApi(res, 405, 'NIEPOPRAWNE_DANE', 'Niedozwolona metoda.');
        return true;
      }
      await uzyjBonuPrzezLink(req, res, mUzyj[1], mUzyj[2]);
      return true;
    }

    const mPub = /^\/api\/v1\/pub\/u\/([A-Za-z0-9_-]{16,64})$/.exec(sciezka);
    if (mPub) {
      if (req.method !== 'GET') {
        bladApi(res, 405, 'NIEPOPRAWNE_DANE', 'Niedozwolona metoda.');
        return true;
      }
      await pobierzPubU(req, res, mPub[1]);
      return true;
    }

    return false;
  }

  return { obsluz };
}

module.exports = { utworzUdostepnienia };
