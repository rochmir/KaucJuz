'use strict';
// KaucJuż – znajomi: /api/v1/znajomi/*, publiczny podgląd zaproszenia /api/v1/pub/z/:kod.
// Znajomość jest symetryczna (dwa wiersze), powstaje przez stały 6-znakowy kod lub zaproszenie w aplikacji, limit 50 znajomych.

const crypto = require('node:crypto');
const { mapaLimitow, limit, ipKlienta, json, bladApi, czytajJson } = require('./wspolne');
const { transakcja } = require('./db');
const { nazwaSkrocona } = require('./czlonkostwo');

const ALFABET_KODU = 'ABCDEFGHJKMNPQRSTUVWXYZ23456789';
const DLUGOSC_KODU = 6;
const STALE_WYGASA = 4102444800000; // rok 2100: stały kod dla kompatybilności ze starszą aplikacją
const MAX_ZNAJOMYCH = 50;
const REGEX_KOD = new RegExp(`^[${ALFABET_KODU}]{${DLUGOSC_KODU}}$`);

function utworzZnajomych({ db, krypto, konta, adresPubliczny }) {
  const bazaUrl = (adresPubliczny || 'https://kaucjuz.pl').replace(/\/+$/, '');
  const limitDodaj = mapaLimitow();
  const limitPubZ = mapaLimitow();

  const q = {
    lista: db.prepare(
      `SELECT z.b_id AS id, z.utworzono AS od, u.imie_szyfr, u.nazwisko_szyfr,
              (SELECT MAX(d.utworzono) FROM udostepnienia d WHERE d.uzytkownik_id = z.a_id AND d.dla_id = z.b_id) AS ostatnio
       FROM znajomi z JOIN uzytkownicy u ON u.id = z.b_id
       WHERE z.a_id = ?`
    ),
    jeden: db.prepare(
      `SELECT z.b_id AS id, z.utworzono AS od, u.imie_szyfr, u.nazwisko_szyfr,
              (SELECT MAX(d.utworzono) FROM udostepnienia d WHERE d.uzytkownik_id = z.a_id AND d.dla_id = z.b_id) AS ostatnio
       FROM znajomi z JOIN uzytkownicy u ON u.id = z.b_id
       WHERE z.a_id = ? AND z.b_id = ?`
    ),
    ilu: db.prepare('SELECT COUNT(*) AS n FROM znajomi WHERE a_id = ?'),
    jestZnajomym: db.prepare('SELECT 1 FROM znajomi WHERE a_id = ? AND b_id = ?'),
    wstaw: db.prepare('INSERT INTO znajomi (a_id, b_id, utworzono) VALUES (?, ?, ?)'),
    usun: db.prepare('DELETE FROM znajomi WHERE (a_id = ? AND b_id = ?) OR (a_id = ? AND b_id = ?)'),
    uniewaznUdostepnienia: db.prepare(
      'UPDATE udostepnienia SET uniewazniono = 1 WHERE (uzytkownik_id = ? AND dla_id = ?) OR (uzytkownik_id = ? AND dla_id = ?)'
    ),
    usunZaproszeniaMiedzy: db.prepare(
      'DELETE FROM zaproszenia_bezposrednie WHERE (od_id = ? AND do_id = ?) OR (od_id = ? AND do_id = ?)'
    ),
    zaproszenie: db.prepare('SELECT kod, wygasa FROM zaproszenia_znajomych WHERE uzytkownik_id = ?'),
    zaproszeniePoKodzie: db.prepare(
      `SELECT zz.uzytkownik_id, u.imie_szyfr, u.nazwisko_szyfr
       FROM zaproszenia_znajomych zz JOIN uzytkownicy u ON u.id = zz.uzytkownik_id
       WHERE zz.kod = ? AND u.zablokowany = 0`
    ),
    kodZajety: db.prepare('SELECT 1 FROM zaproszenia_znajomych WHERE kod = ?'),
    wstawJesliBrak: db.prepare(
      'INSERT OR IGNORE INTO zaproszenia_znajomych (uzytkownik_id, kod, wygasa) VALUES (?, ?, ?)'
    ),
    ustawZaproszenie: db.prepare(
      'INSERT OR REPLACE INTO zaproszenia_znajomych (uzytkownik_id, kod, wygasa) VALUES (?, ?, ?)'
    ),
    usunZaproszenie: db.prepare('DELETE FROM zaproszenia_znajomych WHERE uzytkownik_id = ?'),
  };

  function nowyKod() {
    for (let i = 0; i < 20; i++) {
      let kod = '';
      for (let j = 0; j < DLUGOSC_KODU; j++) kod += ALFABET_KODU[crypto.randomInt(ALFABET_KODU.length)];
      if (!q.kodZajety.get(kod)) return kod;
    }
    throw new Error('Nie udało się wygenerować kodu');
  }

  function opisZnajomego(w) {
    return {
      id: w.id,
      imie: nazwaSkrocona(krypto, w.imie_szyfr, w.nazwisko_szyfr),
      od: w.od,
      ostatnioWyslano: w.ostatnio ?? null,
    };
  }

  function zapewnijZaproszenie(uzytkownikId) {
    let z = q.zaproszenie.get(uzytkownikId);
    if (!z) {
      q.wstawJesliBrak.run(uzytkownikId, nowyKod(), STALE_WYGASA);
      z = q.zaproszenie.get(uzytkownikId);
    }
    return { kod: z.kod, url: `${bazaUrl}/z/${z.kod}`, wygasa: STALE_WYGASA };
  }

  function wymagaKonta(req, res) {
    const u = konta.uwierzytelnij(req);
    if (!u) bladApi(res, 401, 'BRAK_AUTORYZACJI', 'Wymagane zalogowanie.');
    return u;
  }

  function lista(req, res) {
    const u = wymagaKonta(req, res);
    if (!u) return;
    // najpierw ostatnio obdarowani, potem reszta od najnowszej znajomości
    const znajomi = q.lista
      .all(u.id)
      .sort((a, b) => {
        if (a.ostatnio != null && b.ostatnio != null) return b.ostatnio - a.ostatnio || b.od - a.od;
        if (a.ostatnio != null) return -1;
        if (b.ostatnio != null) return 1;
        return b.od - a.od;
      })
      .map(opisZnajomego);
    json(res, 200, { ok: true, znajomi, zaproszenie: zapewnijZaproszenie(u.id) });
  }

  function noweZaproszenie(req, res) {
    const u = wymagaKonta(req, res);
    if (!u) return;
    q.ustawZaproszenie.run(u.id, nowyKod(), STALE_WYGASA);
    json(res, 201, { ok: true, zaproszenie: zapewnijZaproszenie(u.id) });
  }

  function uniewaznZaproszenie(req, res) {
    const u = wymagaKonta(req, res);
    if (!u) return;
    q.usunZaproszenie.run(u.id);
    json(res, 200, { ok: true });
  }

  // GET /api/v1/pub/z/:kod
  function podgladZaproszenia(req, res, kodSurowy) {
    if (limit(limitPubZ, ipKlienta(req), 60, 60 * 1000)) {
      return bladApi(res, 429, 'ZA_DUZO_PROB', 'Zbyt wiele zapytań. Spróbuj za chwilę.', true);
    }
    const kod = kodSurowy.toUpperCase();
    const z = REGEX_KOD.test(kod) ? q.zaproszeniePoKodzie.get(kod) : null;
    if (!z) return bladApi(res, 410, 'LINK_NIEAKTYWNY', 'Zaproszenie jest nieaktywne.');
    json(res, 200, { ok: true, imie: nazwaSkrocona(krypto, z.imie_szyfr, z.nazwisko_szyfr) });
  }

  // Dodaje symetryczną znajomość; wołać wewnątrz transakcja().
  function dodajZnajomosc(uzytkownikId, drugaId) {
    if (drugaId === uzytkownikId) return { blad: 'WLASNY_KOD' };
    if (q.jestZnajomym.get(uzytkownikId, drugaId)) return { blad: 'JUZ_DODANY' };
    if (q.ilu.get(uzytkownikId).n >= MAX_ZNAJOMYCH || q.ilu.get(drugaId).n >= MAX_ZNAJOMYCH) {
      return { blad: 'LIMIT' };
    }
    const teraz = Date.now();
    q.wstaw.run(uzytkownikId, drugaId, teraz);
    q.wstaw.run(drugaId, uzytkownikId, teraz);
    return { znajomy: q.jeden.get(uzytkownikId, drugaId) };
  }

  async function dodaj(req, res) {
    const u = wymagaKonta(req, res);
    if (!u) return;
    if (limit(limitDodaj, ipKlienta(req), 20, 60 * 60 * 1000)) {
      return bladApi(res, 429, 'ZA_DUZO_PROB', 'Zbyt wiele prób. Spróbuj ponownie za godzinę.', true);
    }
    const d = await czytajJson(req);
    const kod = typeof d.kod === 'string' ? d.kod.trim().toUpperCase() : '';
    if (!REGEX_KOD.test(kod)) return bladApi(res, 410, 'LINK_NIEAKTYWNY', 'Zaproszenie jest nieaktywne.');

    const wynik = transakcja(db, () => {
      const z = q.zaproszeniePoKodzie.get(kod);
      if (!z) return { blad: 'LINK_NIEAKTYWNY' };
      return dodajZnajomosc(u.id, z.uzytkownik_id);
    });

    if (wynik.blad === 'LINK_NIEAKTYWNY') return bladApi(res, 410, 'LINK_NIEAKTYWNY', 'Zaproszenie jest nieaktywne.');
    if (wynik.blad === 'JUZ_DODANY') return bladApi(res, 409, 'JUZ_DODANY', 'Ta osoba jest już na Twojej liście znajomych.');
    if (wynik.blad === 'WLASNY_KOD') return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Nie możesz dodać samego siebie.');
    if (wynik.blad === 'LIMIT') {
      return bladApi(res, 400, 'NIEPOPRAWNE_DANE', `Osiągnięto maksymalną liczbę znajomych (${MAX_ZNAJOMYCH}).`);
    }
    json(res, 201, { ok: true, znajomy: opisZnajomego(wynik.znajomy) });
  }

  function usunZnajomego(req, res, id) {
    const u = wymagaKonta(req, res);
    if (!u) return;
    const usunieto = transakcja(db, () => {
      if (!q.jestZnajomym.get(u.id, id)) return false;
      q.usun.run(u.id, id, id, u.id);
      q.uniewaznUdostepnienia.run(u.id, id, id, u.id);
      q.usunZaproszeniaMiedzy.run(u.id, id, id, u.id);
      return true;
    });
    if (!usunieto) return bladApi(res, 404, 'NIE_ZNALEZIONO', 'Ta osoba nie jest Twoim znajomym.');
    json(res, 200, { ok: true });
  }

  const trasy = {
    '/api/v1/znajomi': { GET: lista },
    '/api/v1/znajomi/zaproszenie': { POST: noweZaproszenie, DELETE: uniewaznZaproszenie },
    '/api/v1/znajomi/dodaj': { POST: dodaj },
  };

  async function obsluz(req, res, sciezka) {
    const mPub = /^\/api\/v1\/pub\/z\/([A-Za-z0-9]{1,16})$/.exec(sciezka);
    const mZnajomy = /^\/api\/v1\/znajomi\/([0-9a-fA-F-]{36})$/.exec(sciezka);
    let fn = null;
    let arg;
    if (mPub) {
      fn = req.method === 'GET' ? podgladZaproszenia : null;
      arg = mPub[1];
    } else if (mZnajomy) {
      fn = req.method === 'DELETE' ? usunZnajomego : null;
      arg = mZnajomy[1];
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

  return { obsluz, dodajZnajomosc };
}

module.exports = { utworzZnajomych };
