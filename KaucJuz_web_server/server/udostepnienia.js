'use strict';
// KaucJuż – udostępnianie bonów linkiem (POST/GET/DELETE /api/v1/udostepnienia, publiczne /api/v1/pub/u/...).

const crypto = require('node:crypto');
const { mapaLimitow, limit, ipKlienta, json, bladApi, czytajJson } = require('./wspolne');
const { transakcja } = require('./db');

const REGEX_UUID_V4 = /^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/;
const REGEX_TOKEN = /^[A-Za-z0-9_-]{16,64}$/;

function utworzUdostepnienia({ db, krypto, konta, adresPubliczny }) {
  const bazaUrl = (adresPubliczny || 'https://kaucjuz.pl').replace(/\/+$/, '');
  const limitPubU = mapaLimitow();
  const limitPubUzyj = mapaLimitow();

  const qUdostepnieniePoId = db.prepare('SELECT id, uzytkownik_id, uniewazniono FROM udostepnienia WHERE id = ?');
  const qUniewaznij = db.prepare('UPDATE udostepnienia SET uniewazniono = 1 WHERE id = ?');
  const qSprawdzWlasnyBon = db.prepare('SELECT id FROM bony WHERE id = ? AND uzytkownik_id = ? AND usuniety = 0');
  const qWstawUdostepnienie = db.prepare(`
    INSERT INTO udostepnienia (id, uzytkownik_id, token_skrot, token_szyfr, utworzono, wygasa, uniewazniono)
    VALUES (?, ?, ?, ?, ?, ?, 0)
  `);
  const qWstawRelacjeBonu = db.prepare('INSERT INTO udostepnienia_bony (udostepnienie_id, bon_id) VALUES (?, ?)');
  const qPobierzUdostepnieniaUzytkownika = db.prepare(`
    SELECT id, token_szyfr, utworzono, wygasa, uniewazniono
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
    ORDER BY b.termin ASC, b.utworzono ASC
  `);
  const qPubBonWUdostepnieniu = db.prepare(`
    SELECT b.id, b.uzytkownik_id, b.uzyty, b.uzyty_kiedy, b.usuniety
    FROM udostepnienia_bony ub
    JOIN bony b ON b.id = ub.bon_id
    WHERE ub.udostepnienie_id = ? AND b.id = ?
  `);
  const qAktualizujUzytyBonu = db.prepare(`
    UPDATE bony
    SET uzyty = 1, uzyty_kiedy = ?, uzyty_przez_link = 1, wersja = ?
    WHERE id = ?
  `);
  const qZwiekszWersjeUzytkownika = db.prepare('UPDATE uzytkownicy SET wersja_bonow = wersja_bonow + 1 WHERE id = ?');
  const qPobierzWersjeUzytkownika = db.prepare('SELECT wersja_bonow FROM uzytkownicy WHERE id = ?');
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
      qWstawUdostepnienie.run(id, u.id, tokenSkrot, tokenSzyfr, teraz, wygasa);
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
      },
    });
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
      };
    });

    json(res, 200, { ok: true, udostepnienia });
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
      siec: {
        id: b.siec,
        nazwa: b.siec_nazwa || b.siec,
        litera: b.siec_litera || b.siec.slice(0, 1).toUpperCase(),
        kolor: b.siec_kolor || '#587066',
      },
      kwotaGr: b.kwota_gr,
      termin: b.termin,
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

      qZwiekszWersjeUzytkownika.run(ud.uzytkownik_id);
      const uRow = qPobierzWersjeUzytkownika.get(ud.uzytkownik_id);
      const nowaWersja = uRow ? uRow.wersja_bonow : 1;

      qAktualizujUzytyBonu.run(teraz, nowaWersja, bonId);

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
