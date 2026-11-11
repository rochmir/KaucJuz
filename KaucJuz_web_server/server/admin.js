'use strict';
// KaucJuż – panel administratora: uwierzytelnianie, pulpit, użytkownicy, sieci, zdjęcia, testerzy.
// Node 22, bez zależności npm.

const fs = require('node:fs');
const fsp = require('node:fs/promises');
const path = require('node:path');
const crypto = require('node:crypto');
const { mapaLimitow, limit, ipKlienta, wyslij, json, bladApi, czytajJson, NAGLOWKI, log } = require('./wspolne');
const { transakcja } = require('./db');
const { utworzCzlonkostwo } = require('./czlonkostwo');

const OKNO_15_MIN = 15 * 60 * 1000;
const LIMIT_LOGOWANIA = 5;
const CZAS_TRWANIA_SESJI = 12 * 60 * 60 * 1000; // 12 godzin
const NA_STRONE_UZYTKOWNICY = 50;
const CACHE_ZDJECIA_MS = 60 * 1000; // 60 sekund

function staleCzasowoRowne(a, b) {
  if (typeof a !== 'string' || typeof b !== 'string') return false;
  const h1 = crypto.createHash('sha256').update(a).digest();
  const h2 = crypto.createHash('sha256').update(b).digest();
  return crypto.timingSafeEqual(h1, h2);
}

function formatterWarszawa() {
  return new Intl.DateTimeFormat('sv-SE', { timeZone: 'Europe/Warsaw' });
}

function dataWarszawa(dt = new Date()) {
  return formatterWarszawa().format(dt);
}

function dodajDni(dataStr, n) {
  const [r, m, d] = dataStr.split('-').map(Number);
  const dt = new Date(Date.UTC(r, m - 1, d + n, 12, 0, 0));
  return dt.toISOString().slice(0, 10);
}

function pobierzCiastko(req, nazwa) {
  const raw = req.headers['cookie'];
  if (!raw || typeof raw !== 'string') return null;
  const pary = raw.split(';');
  for (const p of pary) {
    const idx = p.indexOf('=');
    if (idx === -1) continue;
    const k = p.slice(0, idx).trim();
    if (k === nazwa) return decodeURIComponent(p.slice(idx + 1).trim());
  }
  return null;
}

function czySecure(req, produkcja) {
  const host = (req.headers['host'] || '').toLowerCase();
  const isLocal = host.startsWith('localhost') || host.startsWith('127.0.0.1') || host.startsWith('[::1]');
  if (produkcja) {
    return !host.startsWith('localhost');
  }
  return !isLocal;
}

function budujCiastko(token, maxAge, secure) {
  let c = `kj_admin=${encodeURIComponent(token)}; Path=/; Max-Age=${maxAge}; HttpOnly; SameSite=Strict`;
  if (secure) c += '; Secure';
  return c;
}

function uciekajCsv(wartosc) {
  let s = String(wartosc ?? '');
  // Ochrona przed wstrzykiwaniem formuł w arkuszach kalkulacyjnych
  if (/^[=+\-@]/.test(s)) {
    s = "'" + s;
  }
  if (/[;"\r\n]/.test(s)) {
    s = '"' + s.replace(/"/g, '""') + '"';
  }
  return s;
}

function utworzAdmin({ db, krypto, haslo, sciezki, stan, produkcja }) {
  const czlonkostwo = utworzCzlonkostwo(db);
  const adminWlaczony = typeof haslo === 'string' && haslo.length >= 12;
  if (!adminWlaczony) {
    log('UWAGA: brak poprawnego ADMIN_HASLO (wymagane min. 12 znaków) – panel admina wyłączony.');
  }

  const limitLogowan = mapaLimitow();
  const sesje = new Map(); // token -> { csrf, wygasa }

  // Sprzątanie wygasłych sesji w pamięci co 10 minut
  setInterval(() => {
    const teraz = Date.now();
    for (const [t, s] of sesje) {
      if (s.wygasa <= teraz) sesje.delete(t);
    }
  }, 10 * 60 * 1000).unref();

  let cacheZdjecia = null;
  let cacheZdjeciaCzas = 0;

  async function pobierzRozmiarZdjec() {
    const teraz = Date.now();
    if (cacheZdjecia && teraz - cacheZdjeciaCzas < CACHE_ZDJECIA_MS) {
      return cacheZdjecia;
    }
    let liczba = 0;
    let bajty = 0;
    try {
      const wpisy = await fsp.readdir(sciezki.ZDJECIA_DIR, { withFileTypes: true });
      for (const w of wpisy) {
        if (w.isDirectory() && /^\d{4}-\d{2}-\d{2}$/.test(w.name)) {
          const podKat = path.join(sciezki.ZDJECIA_DIR, w.name);
          const pliki = await fsp.readdir(podKat, { withFileTypes: true }).catch(() => []);
          for (const p of pliki) {
            if (p.isFile() && /^[0-9a-f-]{36}\.jpg$/i.test(p.name)) {
              liczba++;
              const st = await fsp.stat(path.join(podKat, p.name)).catch(() => null);
              if (st) bajty += st.size;
            }
          }
        }
      }
    } catch {
      // Ignorujemy błędy odczytu katalogu
    }
    cacheZdjecia = { liczba, bajty };
    cacheZdjeciaCzas = teraz;
    return cacheZdjecia;
  }

  function podbijWersjeSieci() {
    const w = db.prepare("SELECT wartosc FROM ustawienia WHERE klucz = 'wersja_sieci'").get();
    const nowaWersja = (w ? Number(w.wartosc) || 1 : 1) + 1;
    db.prepare(`
      INSERT INTO ustawienia (klucz, wartosc) VALUES ('wersja_sieci', ?)
      ON CONFLICT(klucz) DO UPDATE SET wartosc = excluded.wartosc
    `).run(String(nowaWersja));
  }

  function sprawdzSesje(req) {
    const token = pobierzCiastko(req, 'kj_admin');
    if (!token) return null;
    const sesja = sesje.get(token);
    if (!sesja) return null;
    if (Date.now() >= sesja.wygasa) {
      sesje.delete(token);
      return null;
    }
    return { token, ...sesja };
  }

  function sprawdzCsrf(req, sesja) {
    const csrfNaglowek = req.headers['x-admin-csrf'];
    if (!csrfNaglowek || typeof csrfNaglowek !== 'string') return false;
    return staleCzasowoRowne(csrfNaglowek, sesja.csrf);
  }

  // ---------- Obsługa logowania i sesji ----------
  async function logowanie(req, res) {
    if (limit(limitLogowan, ipKlienta(req), LIMIT_LOGOWANIA, OKNO_15_MIN)) {
      return bladApi(res, 429, 'ZA_DUZO_PROB', 'Zbyt wiele prób logowania. Spróbuj ponownie za 15 minut.', true);
    }
    const d = await czytajJson(req);
    const podaneHaslo = d && typeof d.haslo === 'string' ? d.haslo : '';
    const poprawne = staleCzasowoRowne(podaneHaslo, haslo);
    if (!poprawne) {
      log('Admin: nieudane logowanie');
      return bladApi(res, 401, 'ZLE_DANE_LOGOWANIA', 'Nieprawidłowe hasło administratora.');
    }
    log('Admin: zalogowano');
    const token = crypto.randomBytes(32).toString('hex');
    const csrf = crypto.randomBytes(24).toString('base64url');
    sesje.set(token, { csrf, wygasa: Date.now() + CZAS_TRWANIA_SESJI });
    const secure = czySecure(req, produkcja);
    res.setHeader('Set-Cookie', budujCiastko(token, Math.floor(CZAS_TRWANIA_SESJI / 1000), secure));
    json(res, 200, { ok: true, csrf });
  }

  function wylogowanie(req, res, sesja) {
    if (sesja) {
      sesje.delete(sesja.token);
    }
    const secure = czySecure(req, produkcja);
    res.setHeader('Set-Cookie', budujCiastko('', 0, secure));
    json(res, 200, { ok: true });
  }

  function pobierzSesje(req, res, sesja) {
    if (!sesja) {
      return bladApi(res, 401, 'BRAK_AUTORYZACJI', 'Brak aktywnej sesji.');
    }
    json(res, 200, { ok: true, csrf: sesja.csrf });
  }

  // ---------- Pulpit statystyk ----------
  async function pulpit(req, res) {
    const fmt = formatterWarszawa();
    const terazDt = new Date();
    const dzis = fmt.format(terazDt);
    const dzisPlus7 = dodajDni(dzis, 7);
    const terazMs = terazDt.getTime();

    // 1. Konta
    const qKonta = db.prepare(`
      SELECT
        COUNT(*) AS wszystkie,
        COUNT(CASE WHEN utworzono >= ? THEN 1 END) AS nowe7,
        COUNT(CASE WHEN utworzono >= ? THEN 1 END) AS nowe30,
        COUNT(CASE WHEN ostatnio_aktywny >= ? THEN 1 END) AS aktywne30
      FROM uzytkownicy
    `).get(
      terazMs - 7 * 86400000,
      terazMs - 30 * 86400000,
      terazMs - 30 * 86400000
    );

    const konta = {
      wszystkie: qKonta.wszystkie,
      nowe7: qKonta.nowe7,
      nowe30: qKonta.nowe30,
      aktywne30: qKonta.aktywne30
    };

    // 2. Bony wg statusu (tylko usuniety = 0)
    const qBony = db.prepare(`
      SELECT
        COUNT(CASE WHEN uzyty = 0 AND termin > ? THEN 1 END) AS akt_liczba,
        COALESCE(SUM(CASE WHEN uzyty = 0 AND termin > ? THEN kwota_gr END), 0) AS akt_suma,
        COUNT(CASE WHEN uzyty = 0 AND termin >= ? AND termin <= ? THEN 1 END) AS kon_liczba,
        COALESCE(SUM(CASE WHEN uzyty = 0 AND termin >= ? AND termin <= ? THEN kwota_gr END), 0) AS kon_suma,
        COUNT(CASE WHEN uzyty = 1 THEN 1 END) AS wyk_liczba,
        COALESCE(SUM(CASE WHEN uzyty = 1 THEN kwota_gr END), 0) AS wyk_suma,
        COUNT(CASE WHEN uzyty = 0 AND termin < ? THEN 1 END) AS prz_liczba,
        COALESCE(SUM(CASE WHEN uzyty = 0 AND termin < ? THEN kwota_gr END), 0) AS prz_suma
      FROM bony
      WHERE usuniety = 0
    `).get(
      dzisPlus7, dzisPlus7,
      dzis, dzisPlus7, dzis, dzisPlus7,
      dzis, dzis
    );

    const bony = {
      aktywne: { liczba: qBony.akt_liczba, sumaGr: qBony.akt_suma },
      konczace: { liczba: qBony.kon_liczba, sumaGr: qBony.kon_suma },
      wykorzystane: { liczba: qBony.wyk_liczba, sumaGr: qBony.wyk_suma },
      przeterminowane: { liczba: qBony.prz_liczba, sumaGr: qBony.prz_suma }
    };

    // 3. Rozkład wg sieci (join do sieci)
    const qWgSieci = db.prepare(`
      SELECT
        b.siec AS id,
        COALESCE(s.nazwa, b.siec) AS nazwa,
        COALESCE(s.litera, UPPER(SUBSTR(b.siec, 1, 1))) AS litera,
        COALESCE(s.kolor, '#007A47') AS kolor,
        COUNT(*) AS liczba,
        COALESCE(SUM(b.kwota_gr), 0) AS sumaGr
      FROM bony b
      JOIN sieci s ON s.id = b.siec
      WHERE b.usuniety = 0
      GROUP BY b.siec, s.nazwa, s.litera, s.kolor
      ORDER BY liczba DESC, sumaGr DESC
    `).all();

    const wgSieci = qWgSieci.map(s => ({
      id: s.id,
      nazwa: s.nazwa,
      litera: s.litera,
      kolor: s.kolor,
      liczba: s.liczba,
      sumaGr: s.sumaGr
    }));

    // 4. Bony dodane dziennie – 30 ostatnich dni wg utworzono, z zerami
    const dni = [];
    const mapaDni = new Map();
    for (let i = 29; i >= 0; i--) {
      const dStr = dodajDni(dzis, -i);
      dni.push(dStr);
      mapaDni.set(dStr, 0);
    }

    const odTs = terazMs - 32 * 86400000;
    const bonyDni = db.prepare('SELECT utworzono FROM bony WHERE usuniety = 0 AND utworzono >= ?').all(odTs);
    for (const b of bonyDni) {
      const dStr = fmt.format(new Date(b.utworzono));
      if (mapaDni.has(dStr)) {
        mapaDni.set(dStr, mapaDni.get(dStr) + 1);
      }
    }
    const dziennie = dni.map(d => ({ dzien: d, liczba: mapaDni.get(d) }));

    // 5. Linki udostępnień
    const qLinki = db.prepare(`
      SELECT COUNT(*) AS aktywne FROM udostepnienia WHERE uniewazniono = 0 AND wygasa > ?
    `).get(terazMs);

    const qUzycia = db.prepare(`
      SELECT COUNT(*) AS uzycia FROM bony WHERE usuniety = 0 AND uzyty_przez_link = 1
    `).get();

    const linki = {
      aktywne: qLinki.aktywne,
      uzyciaPrzezLink: qUzycia.uzycia
    };

    // 6. Zdjęcia do nauki
    const zdjeciaStat = await pobierzRozmiarZdjec();
    const zdjecia = {
      liczba: zdjeciaStat.liczba,
      bajty: zdjeciaStat.bajty
    };

    // 7. Testerzy
    const testerzy = {
      liczba: stan.testerzy ? stan.testerzy.size : 0
    };

    json(res, 200, {
      ok: true,
      konta,
      bony,
      wgSieci,
      dziennie,
      linki,
      zdjecia,
      testerzy
    });
  }

  // ---------- Użytkownicy ----------
  async function uzytkownicy(req, res) {
    const uUrl = new URL(req.url, 'http://localhost');
    const szukajRaw = uUrl.searchParams.get('szukaj') || '';
    const stronaRaw = uUrl.searchParams.get('strona');
    let strona = Number(stronaRaw) || 1;
    if (!Number.isInteger(strona) || strona < 1) strona = 1;

    const terazMs = Date.now();
    const dzis = dataWarszawa(new Date());

    const szukaj = szukajRaw.trim();
    let whereKlauzula = '';
    const paramsWhere = [];

    if (szukaj.includes('@')) {
      const emailHmac = krypto.hmac(szukaj.toLowerCase());
      whereKlauzula = 'WHERE u.email_hmac = ?';
      paramsWhere.push(emailHmac);
    } else if (szukaj.length > 0) {
      const prefiks = szukaj.toLowerCase();
      if (!/^[0-9a-f-]+$/.test(prefiks)) {
        return json(res, 200, {
          ok: true,
          strona: 1,
          stron: 1,
          razem: 0,
          uzytkownicy: []
        });
      }
      whereKlauzula = 'WHERE u.id LIKE ?';
      paramsWhere.push(prefiks + '%');
    }

    const qRazem = db.prepare(`SELECT COUNT(*) AS razem FROM uzytkownicy u ${whereKlauzula}`).get(...paramsWhere);
    const razem = qRazem ? qRazem.razem : 0;
    const stron = Math.max(1, Math.ceil(razem / NA_STRONE_UZYTKOWNICY));
    if (strona > stron) strona = stron;
    const offset = (strona - 1) * NA_STRONE_UZYTKOWNICY;

    const qLista = db.prepare(`
      SELECT
        u.id,
        u.email_szyfr,
        u.utworzono,
        u.ostatnio_aktywny,
        u.zablokowany,
        (SELECT COUNT(*) FROM bony b WHERE b.uzytkownik_id = u.id AND b.usuniety = 0) AS bonow,
        (SELECT COALESCE(SUM(b.kwota_gr), 0) FROM bony b WHERE b.uzytkownik_id = u.id AND b.usuniety = 0 AND b.uzyty = 0 AND b.termin >= ?) AS aktywnychGr,
        (SELECT COUNT(*) FROM udostepnienia ud WHERE ud.uzytkownik_id = u.id AND ud.uniewazniono = 0 AND ud.wygasa > ?) AS udostepnien
      FROM uzytkownicy u
      ${whereKlauzula}
      ORDER BY u.utworzono DESC
      LIMIT ? OFFSET ?
    `);

    const wiersze = qLista.all(dzis, terazMs, ...paramsWhere, NA_STRONE_UZYTKOWNICY, offset);

    const lista = wiersze.map(u => {
      let emailMaska = '***';
      try {
        const odszyfrowany = krypto.odszyfruj(u.email_szyfr);
        if (odszyfrowany && odszyfrowany.includes('@')) {
          const atIdx = odszyfrowany.indexOf('@');
          emailMaska = odszyfrowany[0] + '***@' + odszyfrowany.slice(atIdx + 1);
        }
      } catch {}

      return {
        id: u.id,
        emailMaska,
        utworzono: u.utworzono,
        ostatnioAktywny: u.ostatnio_aktywny,
        zablokowany: u.zablokowany === 1,
        bonow: u.bonow,
        aktywnychGr: u.aktywnychGr,
        udostepnien: u.udostepnien
      };
    });

    json(res, 200, {
      ok: true,
      strona,
      stron,
      razem,
      uzytkownicy: lista
    });
  }

  async function blokadaUzytkownika(req, res, id) {
    const istn = db.prepare('SELECT id FROM uzytkownicy WHERE id = ?').get(id);
    if (!istn) return bladApi(res, 404, 'NIE_ZNALEZIONO', 'Użytkownik nie istnieje.');

    const d = await czytajJson(req);
    if (typeof d.zablokowany !== 'boolean') {
      return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Wymagane pole logiczne "zablokowany".');
    }

    const nowyStan = d.zablokowany ? 1 : 0;
    transakcja(db, () => {
      db.prepare('UPDATE uzytkownicy SET zablokowany = ? WHERE id = ?').run(nowyStan, id);
      if (nowyStan === 1) {
        db.prepare('DELETE FROM sesje WHERE uzytkownik_id = ?').run(id);
      }
    });

    json(res, 200, { ok: true });
  }

  function wylogujUzytkownika(req, res, id) {
    const istn = db.prepare('SELECT id FROM uzytkownicy WHERE id = ?').get(id);
    if (!istn) return bladApi(res, 404, 'NIE_ZNALEZIONO', 'Użytkownik nie istnieje.');

    db.prepare('DELETE FROM sesje WHERE uzytkownik_id = ?').run(id);
    json(res, 200, { ok: true });
  }

  function usunUzytkownika(req, res, id) {
    const istn = db.prepare('SELECT id FROM uzytkownicy WHERE id = ?').get(id);
    if (!istn) return bladApi(res, 404, 'NIE_ZNALEZIONO', 'Użytkownik nie istnieje.');

    transakcja(db, () => {
      czlonkostwo.wyjdzZGrupy(id); // przekazanie admina / usunięcie pustej grupy, stuby dla pozostałych członków
      db.prepare('DELETE FROM uzytkownicy WHERE id = ?').run(id);
    });
    json(res, 200, { ok: true });
  }

  // ---------- Słownik sieci sklepów ----------
  function pobierzSieci(req, res) {
    const w = db.prepare("SELECT wartosc FROM ustawienia WHERE klucz = 'wersja_sieci'").get();
    const wersja = w ? Number(w.wartosc) || 1 : 1;
    const wiersze = db.prepare(`
      SELECT id, nazwa, litera, kolor, tylko_placowka, aktywna, kolejnosc
      FROM sieci
      ORDER BY kolejnosc ASC, nazwa ASC
    `).all();

    const sieci = wiersze.map(s => ({
      id: s.id,
      nazwa: s.nazwa,
      litera: s.litera,
      kolor: s.kolor,
      tylkoPlacowka: s.tylko_placowka === 1,
      aktywna: s.aktywna === 1,
      kolejnosc: s.kolejnosc
    }));

    json(res, 200, { ok: true, wersja, sieci });
  }

  async function dodajSiec(req, res) {
    const d = await czytajJson(req);
    if (typeof d.id !== 'string' || !/^[a-z0-9_]{2,30}$/.test(d.id)) {
      return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Identyfikator musi mieć 2-30 znaków (małe litery, cyfry, podkreślnik).');
    }
    const istn = db.prepare('SELECT id FROM sieci WHERE id = ?').get(d.id);
    if (istn) {
      return bladApi(res, 409, 'NIEPOPRAWNE_DANE', 'Sieć o podanym identyfikatorze już istnieje.');
    }
    if (typeof d.nazwa !== 'string' || d.nazwa.length < 1 || d.nazwa.length > 40) {
      return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Nazwa musi mieć od 1 do 40 znaków.');
    }
    if (typeof d.litera !== 'string' || Array.from(d.litera).length !== 1) {
      return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Litera musi być dokładnie jednym znakiem.');
    }
    if (typeof d.kolor !== 'string' || !/^#[0-9A-Fa-f]{6}$/.test(d.kolor)) {
      return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Kolor musi być w formacie #RRGGBB.');
    }
    if (typeof d.tylkoPlacowka !== 'boolean') {
      return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Pole "tylkoPlacowka" musi być wartością logiczną.');
    }
    if (typeof d.aktywna !== 'boolean') {
      return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Pole "aktywna" musi być wartością logiczną.');
    }
    if (typeof d.kolejnosc !== 'number' || !Number.isInteger(d.kolejnosc) || d.kolejnosc < 0 || d.kolejnosc > 999) {
      return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Kolejność musi być liczbą całkowitą z zakresu 0-999.');
    }

    transakcja(db, () => {
      db.prepare(`
        INSERT INTO sieci (id, nazwa, litera, kolor, tylko_placowka, aktywna, kolejnosc)
        VALUES (?, ?, ?, ?, ?, ?, ?)
      `).run(
        d.id,
        d.nazwa,
        d.litera,
        d.kolor.toUpperCase(),
        d.tylkoPlacowka ? 1 : 0,
        d.aktywna ? 1 : 0,
        d.kolejnosc
      );
      podbijWersjeSieci();
    });

    json(res, 200, { ok: true });
  }

  async function edytujSiec(req, res, id) {
    const istn = db.prepare('SELECT id FROM sieci WHERE id = ?').get(id);
    if (!istn) return bladApi(res, 404, 'NIE_ZNALEZIONO', 'Sieć nie istnieje.');

    const d = await czytajJson(req);
    if (typeof d.nazwa !== 'string' || d.nazwa.length < 1 || d.nazwa.length > 40) {
      return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Nazwa musi mieć od 1 do 40 znaków.');
    }
    if (typeof d.litera !== 'string' || Array.from(d.litera).length !== 1) {
      return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Litera musi być dokładnie jednym znakiem.');
    }
    if (typeof d.kolor !== 'string' || !/^#[0-9A-Fa-f]{6}$/.test(d.kolor)) {
      return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Kolor musi być w formacie #RRGGBB.');
    }
    if (typeof d.tylkoPlacowka !== 'boolean') {
      return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Pole "tylkoPlacowka" musi być wartością logiczną.');
    }
    if (typeof d.aktywna !== 'boolean') {
      return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Pole "aktywna" musi być wartością logiczną.');
    }
    if (typeof d.kolejnosc !== 'number' || !Number.isInteger(d.kolejnosc) || d.kolejnosc < 0 || d.kolejnosc > 999) {
      return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Kolejność musi być liczbą całkowitą z zakresu 0-999.');
    }

    transakcja(db, () => {
      db.prepare(`
        UPDATE sieci
        SET nazwa = ?, litera = ?, kolor = ?, tylko_placowka = ?, aktywna = ?, kolejnosc = ?
        WHERE id = ?
      `).run(
        d.nazwa,
        d.litera,
        d.kolor.toUpperCase(),
        d.tylkoPlacowka ? 1 : 0,
        d.aktywna ? 1 : 0,
        d.kolejnosc,
        id
      );
      podbijWersjeSieci();
    });

    json(res, 200, { ok: true });
  }

  // ---------- Zdjęcia do nauki ----------
  async function listaZdjec(req, res) {
    const uUrl = new URL(req.url, 'http://localhost');
    const dzien = uUrl.searchParams.get('dzien');

    if (dzien !== null && dzien !== undefined && dzien !== '') {
      if (!/^\d{4}-\d{2}-\d{2}$/.test(dzien)) {
        return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Niepoprawny format dnia (RRRR-MM-DD).');
      }
      const katDnia = path.resolve(sciezki.ZDJECIA_DIR, dzien);
      if (!katDnia.startsWith(sciezki.ZDJECIA_DIR + path.sep)) {
        return bladApi(res, 403, 'BRAK_AUTORYZACJI', 'Niedozwolona ścieżka.');
      }
      let wpisy;
      try {
        wpisy = await fsp.readdir(katDnia, { withFileTypes: true });
      } catch (e) {
        if (e.code === 'ENOENT') {
          return json(res, 200, { ok: true, pliki: [] });
        }
        return bladApi(res, 500, 'BLAD_SERWERA', 'Błąd odczytu katalogu zdjęć.');
      }
      const pliki = [];
      for (const w of wpisy) {
        if (w.isFile() && /^[0-9a-f-]{36}\.jpg$/i.test(w.name)) {
          const st = await fsp.stat(path.join(katDnia, w.name)).catch(() => null);
          if (st) {
            pliki.push({ nazwa: w.name, bajty: st.size });
          }
        }
      }
      pliki.sort((a, b) => a.nazwa.localeCompare(b.nazwa));
      return json(res, 200, { ok: true, pliki });
    }

    let wpisy;
    try {
      wpisy = await fsp.readdir(sciezki.ZDJECIA_DIR, { withFileTypes: true });
    } catch {
      return json(res, 200, { ok: true, dni: [] });
    }
    const dniKatalogi = wpisy.filter(w => w.isDirectory() && /^\d{4}-\d{2}-\d{2}$/.test(w.name)).map(w => w.name);
    dniKatalogi.sort((a, b) => b.localeCompare(a)); // Od najnowszego

    const dni = [];
    for (const d of dniKatalogi) {
      const kat = path.join(sciezki.ZDJECIA_DIR, d);
      let plikiDnia = [];
      try {
        plikiDnia = await fsp.readdir(kat, { withFileTypes: true });
      } catch {}
      let liczba = 0;
      let bajty = 0;
      for (const p of plikiDnia) {
        if (p.isFile() && /^[0-9a-f-]{36}\.jpg$/i.test(p.name)) {
          liczba++;
          const st = await fsp.stat(path.join(kat, p.name)).catch(() => null);
          if (st) bajty += st.size;
        }
      }
      dni.push({ dzien: d, liczba, bajty });
    }

    json(res, 200, { ok: true, dni });
  }

  async function pobierzZdjecie(req, res, dzien, plik) {
    if (!/^\d{4}-\d{2}-\d{2}$/.test(dzien)) {
      return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Niepoprawny format dnia.');
    }
    if (!/^[0-9a-f-]{36}\.jpg$/.test(plik)) {
      return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Niepoprawny format nazwy pliku.');
    }
    const pelna = path.resolve(sciezki.ZDJECIA_DIR, dzien, plik);
    if (!pelna.startsWith(sciezki.ZDJECIA_DIR + path.sep)) {
      return bladApi(res, 403, 'BRAK_AUTORYZACJI', 'Niedozwolona ścieżka.');
    }

    let st;
    try {
      st = await fsp.stat(pelna);
    } catch {
      return bladApi(res, 404, 'NIE_ZNALEZIONO', 'Zdjęcie nie zostało znalezione.');
    }
    if (!st.isFile()) return bladApi(res, 404, 'NIE_ZNALEZIONO', 'Zdjęcie nie zostało znalezione.');

    res.writeHead(200, {
      ...NAGLOWKI,
      'Content-Type': 'image/jpeg',
      'Content-Length': st.size,
      'Cache-Control': 'private, max-age=3600'
    });
    if (req.method === 'HEAD') return res.end();
    const stream = fs.createReadStream(pelna);
    stream.on('error', () => res.destroy());
    stream.pipe(res);
  }

  async function usunZdjecie(req, res, dzien, plik) {
    if (!/^\d{4}-\d{2}-\d{2}$/.test(dzien)) {
      return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Niepoprawny format dnia.');
    }
    if (!/^[0-9a-f-]{36}\.jpg$/.test(plik)) {
      return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Niepoprawny format nazwy pliku.');
    }
    const pelna = path.resolve(sciezki.ZDJECIA_DIR, dzien, plik);
    if (!pelna.startsWith(sciezki.ZDJECIA_DIR + path.sep)) {
      return bladApi(res, 403, 'BRAK_AUTORYZACJI', 'Niedozwolona ścieżka.');
    }

    let st;
    try {
      st = await fsp.stat(pelna);
    } catch {
      return bladApi(res, 404, 'NIE_ZNALEZIONO', 'Zdjęcie nie zostało znalezione.');
    }

    try {
      await fsp.unlink(pelna);
    } catch {
      return bladApi(res, 500, 'BLAD_SERWERA', 'Nie udało się usunąć zdjęcia.');
    }

    cacheZdjecia = null;
    if (stan && typeof stan.odejmijBajty === 'function') {
      stan.odejmijBajty(st.size);
    }

    // Spróbuj usunąć pusty katalog dnia
    const kat = path.dirname(pelna);
    fsp.rmdir(kat).catch(() => {});

    json(res, 200, { ok: true });
  }

  // ---------- Testerzy ----------
  async function pobierzTesterow(req, res) {
    let zawartosc = '';
    try {
      zawartosc = await fsp.readFile(sciezki.TESTERZY_PLIK, 'utf8');
    } catch (e) {
      if (e.code === 'ENOENT') {
        return json(res, 200, { ok: true, testerzy: [] });
      }
      return bladApi(res, 500, 'BLAD_SERWERA', 'Błąd odczytu pliku testerów.');
    }

    const linie = zawartosc.split('\n');
    const testerzy = [];
    for (const linia of linie) {
      if (!linia.trim()) continue;
      try {
        const obj = JSON.parse(linia);
        if (obj && typeof obj.email === 'string') {
          testerzy.push({
            email: obj.email,
            android: obj.android === true,
            data: obj.data || ''
          });
        }
      } catch {}
    }

    json(res, 200, { ok: true, testerzy });
  }

  async function pobierzTesterowCsv(req, res) {
    let zawartosc = '';
    try {
      zawartosc = await fsp.readFile(sciezki.TESTERZY_PLIK, 'utf8');
    } catch (e) {
      if (e.code !== 'ENOENT') {
        return bladApi(res, 500, 'BLAD_SERWERA', 'Błąd odczytu pliku testerów.');
      }
    }

    const linie = zawartosc.split('\n');
    const wierszeCsv = ['email;android;data'];

    for (const linia of linie) {
      if (!linia.trim()) continue;
      try {
        const obj = JSON.parse(linia);
        if (obj && typeof obj.email === 'string') {
          const email = uciekajCsv(obj.email);
          const android = uciekajCsv(obj.android === true ? 'true' : 'false');
          const data = uciekajCsv(obj.data || '');
          wierszeCsv.push(`${email};${android};${data}`);
        }
      } catch {}
    }

    const trescCsv = '\uFEFF' + wierszeCsv.join('\r\n') + '\r\n';
    const buf = Buffer.from(trescCsv, 'utf8');

    res.writeHead(200, {
      ...NAGLOWKI,
      'Content-Type': 'text/csv; charset=utf-8',
      'Content-Disposition': 'attachment; filename="testerzy.csv"',
      'Content-Length': buf.length,
      'Cache-Control': 'no-store'
    });
    if (req.method === 'HEAD') return res.end();
    res.end(buf);
  }

  async function usunTestera(req, res) {
    const d = await czytajJson(req);
    const email = typeof d.email === 'string' ? d.email.trim().toLowerCase() : '';
    if (!email) {
      return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Wymagane pole email.');
    }

    let zawartosc = '';
    try {
      zawartosc = await fsp.readFile(sciezki.TESTERZY_PLIK, 'utf8');
    } catch (e) {
      if (e.code === 'ENOENT') {
        return json(res, 200, { ok: true });
      }
      return bladApi(res, 500, 'BLAD_SERWERA', 'Błąd odczytu pliku testerów.');
    }

    const linie = zawartosc.split('\n');
    const zachowaneLinie = [];

    for (const linia of linie) {
      if (!linia.trim()) continue;
      try {
        const obj = JSON.parse(linia);
        if (obj && typeof obj.email === 'string' && obj.email.trim().toLowerCase() === email) {
          continue;
        }
      } catch {}
      zachowaneLinie.push(linia);
    }

    const tmpPlik = path.join(path.dirname(sciezki.TESTERZY_PLIK), `testerzy_${crypto.randomUUID()}.tmp`);
    try {
      await fsp.writeFile(tmpPlik, zachowaneLinie.length > 0 ? zachowaneLinie.join('\n') + '\n' : '', 'utf8');
      await fsp.rename(tmpPlik, sciezki.TESTERZY_PLIK);
    } catch {
      await fsp.unlink(tmpPlik).catch(() => {});
      return bladApi(res, 500, 'BLAD_SERWERA', 'Błąd zapisu pliku testerów.');
    }

    if (stan && stan.testerzy) {
      for (const t of stan.testerzy) {
        if (typeof t === 'string' && t.trim().toLowerCase() === email) {
          stan.testerzy.delete(t);
        }
      }
      stan.testerzy.delete(email);
    }

    json(res, 200, { ok: true });
  }

  // ---------- Główny ruter modułu ----------
  async function obsluz(req, res, sciezka) {
    if (sciezka !== '/api/v1/admin' && !sciezka.startsWith('/api/v1/admin/')) {
      return false;
    }

    if (!adminWlaczony) {
      bladApi(res, 404, 'NIE_ZNALEZIONO', 'Nie znaleziono.');
      return true;
    }

    // 1. Logowanie (otwarte z limitem IP)
    if (sciezka === '/api/v1/admin/logowanie') {
      if (req.method !== 'POST') {
        bladApi(res, 405, 'NIEPOPRAWNE_DANE', 'Niedozwolona metoda.');
        return true;
      }
      await logowanie(req, res);
      return true;
    }

    // 2. Weryfikacja sesji
    const sesja = sprawdzSesje(req);

    // Endpoint sesji (GET)
    if (sciezka === '/api/v1/admin/sesja') {
      if (req.method !== 'GET') {
        bladApi(res, 405, 'NIEPOPRAWNE_DANE', 'Niedozwolona metoda.');
        return true;
      }
      pobierzSesje(req, res, sesja);
      return true;
    }

    // Pozostałe endpointy wymagają aktywnej sesji
    if (!sesja) {
      bladApi(res, 401, 'BRAK_AUTORYZACJI', 'Brak autoryzacji.');
      return true;
    }

    // Metody modyfikujące stan (POST, PUT, DELETE) wymagają nagłówka X-Admin-CSRF
    if (['POST', 'PUT', 'DELETE'].includes(req.method)) {
      if (!sprawdzCsrf(req, sesja)) {
        return bladApi(res, 403, 'BRAK_AUTORYZACJI', 'Niepoprawny token CSRF.');
      }
    }

    // 3. Wylogowanie
    if (sciezka === '/api/v1/admin/wylogowanie') {
      if (req.method !== 'POST') {
        bladApi(res, 405, 'NIEPOPRAWNE_DANE', 'Niedozwolona metoda.');
        return true;
      }
      wylogowanie(req, res, sesja);
      return true;
    }

    // 4. Pulpit
    if (sciezka === '/api/v1/admin/pulpit') {
      if (req.method !== 'GET') {
        bladApi(res, 405, 'NIEPOPRAWNE_DANE', 'Niedozwolona metoda.');
        return true;
      }
      await pulpit(req, res);
      return true;
    }

    // 5. Użytkownicy
    if (sciezka === '/api/v1/admin/uzytkownicy') {
      if (req.method !== 'GET') {
        bladApi(res, 405, 'NIEPOPRAWNE_DANE', 'Niedozwolona metoda.');
        return true;
      }
      await uzytkownicy(req, res);
      return true;
    }

    const mBlokada = /^\/api\/v1\/admin\/uzytkownicy\/([A-Za-z0-9_-]+)\/blokada$/.exec(sciezka);
    if (mBlokada) {
      if (req.method !== 'POST') {
        bladApi(res, 405, 'NIEPOPRAWNE_DANE', 'Niedozwolona metoda.');
        return true;
      }
      await blokadaUzytkownika(req, res, mBlokada[1]);
      return true;
    }

    const mWylogujU = /^\/api\/v1\/admin\/uzytkownicy\/([A-Za-z0-9_-]+)\/wyloguj$/.exec(sciezka);
    if (mWylogujU) {
      if (req.method !== 'POST') {
        bladApi(res, 405, 'NIEPOPRAWNE_DANE', 'Niedozwolona metoda.');
        return true;
      }
      wylogujUzytkownika(req, res, mWylogujU[1]);
      return true;
    }

    const mUsunU = /^\/api\/v1\/admin\/uzytkownicy\/([A-Za-z0-9_-]+)$/.exec(sciezka);
    if (mUsunU) {
      if (req.method !== 'DELETE') {
        bladApi(res, 405, 'NIEPOPRAWNE_DANE', 'Niedozwolona metoda.');
        return true;
      }
      usunUzytkownika(req, res, mUsunU[1]);
      return true;
    }

    // 6. Słownik sieci
    if (sciezka === '/api/v1/admin/sieci') {
      if (req.method === 'GET') {
        pobierzSieci(req, res);
        return true;
      }
      if (req.method === 'POST') {
        await dodajSiec(req, res);
        return true;
      }
      bladApi(res, 405, 'NIEPOPRAWNE_DANE', 'Niedozwolona metoda.');
      return true;
    }

    const mEdytujSiec = /^\/api\/v1\/admin\/sieci\/([a-z0-9_]{2,30})$/.exec(sciezka);
    if (mEdytujSiec) {
      if (req.method !== 'PUT') {
        bladApi(res, 405, 'NIEPOPRAWNE_DANE', 'Niedozwolona metoda.');
        return true;
      }
      await edytujSiec(req, res, mEdytujSiec[1]);
      return true;
    }

    // 7. Zdjęcia do nauki
    if (sciezka === '/api/v1/admin/zdjecia') {
      if (req.method !== 'GET') {
        bladApi(res, 405, 'NIEPOPRAWNE_DANE', 'Niedozwolona metoda.');
        return true;
      }
      await listaZdjec(req, res);
      return true;
    }

    const mZdjecie = /^\/api\/v1\/admin\/zdjecia\/(\d{4}-\d{2}-\d{2})\/([0-9a-f-]{36}\.jpg)$/.exec(sciezka);
    if (mZdjecie) {
      const dzien = mZdjecie[1];
      const plik = mZdjecie[2];
      if (req.method === 'GET' || req.method === 'HEAD') {
        await pobierzZdjecie(req, res, dzien, plik);
        return true;
      }
      if (req.method === 'DELETE') {
        await usunZdjecie(req, res, dzien, plik);
        return true;
      }
      bladApi(res, 405, 'NIEPOPRAWNE_DANE', 'Niedozwolona metoda.');
      return true;
    }

    // 8. Testerzy
    if (sciezka === '/api/v1/admin/testerzy') {
      if (req.method === 'GET') {
        await pobierzTesterow(req, res);
        return true;
      }
      if (req.method === 'DELETE') {
        await usunTestera(req, res);
        return true;
      }
      bladApi(res, 405, 'NIEPOPRAWNE_DANE', 'Niedozwolona metoda.');
      return true;
    }

    if (sciezka === '/api/v1/admin/testerzy.csv') {
      if (req.method !== 'GET' && req.method !== 'HEAD') {
        bladApi(res, 405, 'NIEPOPRAWNE_DANE', 'Niedozwolona metoda.');
        return true;
      }
      await pobierzTesterowCsv(req, res);
      return true;
    }

    // Nieznana podścieżka admina
    bladApi(res, 404, 'NIE_ZNALEZIONO', 'Nie znaleziono.');
    return true;
  }

  return { obsluz };
}

module.exports = { utworzAdmin };
