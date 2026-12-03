'use strict';
// KaucJuż – panel administratora: logowanie kontem aplikacji (ranga admin/owner), pulpit, użytkownicy, sieci,
// zgłoszenia, regulamin, testerzy; zdjęcia do nauki w admin_proby.js, wydania APK w admin_wydania.js.
// Node 22, bez zależności npm. Nigdy nie logujemy e-maili, haseł ani treści zgłoszeń.

const fs = require('node:fs');
const fsp = require('node:fs/promises');
const path = require('node:path');
const crypto = require('node:crypto');
const { mapaLimitow, limit, ipKlienta, json, bladApi, czytajJson, NAGLOWKI, log } = require('./wspolne');
const { transakcja } = require('./db');
const { utworzCzlonkostwo } = require('./czlonkostwo');
const { utworzProby } = require('./admin_proby');
const { utworzWydania } = require('./admin_wydania');
const { TYPY_DOZWOLONE } = require('./zalaczniki');
const {
  NA_STRONE,
  DZIEN_MS,
  staleCzasowoRowne,
  dataWarszawa,
  dodajDni,
  zakresDat,
  numerStrony,
  paginacja,
  maskaEmaila,
} = require('./admin_wspolne');

const PREFIKS = '/api/v1/admin';
const OKNO_15_MIN = 15 * 60 * 1000;
const LIMIT_LOGOWANIA = 5;
const CZAS_TRWANIA_SESJI = 12 * 60 * 60 * 1000; // 12 godzin
const CACHE_ZDJECIA_MS = 60 * 1000; // 60 sekund
const RANGI = ['user', 'admin', 'owner'];
const STATUSY_ZGLOSZEN = ['nowe', 'przyjete', 'odrzucone', 'zrobione'];
const TYPY_ZGLOSZEN = ['blad', 'pomysl', 'inne'];
const MAX_REGULAMIN = 100 * 1024; // bajtów
const MAX_TEKST_ZGLOSZENIA = 2000;
const MAX_WYNIKOW_SZUKANIA = 5000;

function pobierzCiastko(req, nazwa) {
  const raw = req.headers['cookie'];
  if (!raw || typeof raw !== 'string') return null;
  for (const p of raw.split(';')) {
    const idx = p.indexOf('=');
    if (idx === -1) continue;
    if (p.slice(0, idx).trim() === nazwa) {
      try {
        return decodeURIComponent(p.slice(idx + 1).trim());
      } catch {
        return null;
      }
    }
  }
  return null;
}

function czySecure(req, produkcja) {
  const host = (req.headers['host'] || '').toLowerCase();
  const isLocal = host.startsWith('localhost') || host.startsWith('127.0.0.1') || host.startsWith('[::1]');
  if (produkcja) return !host.startsWith('localhost');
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
  if (/^[=+\-@]/.test(s)) s = "'" + s;
  if (/[;"\r\n]/.test(s)) s = '"' + s.replace(/"/g, '""') + '"';
  return s;
}

function utworzAdmin({ db, krypto, konta, zalaczniki, ownerEmail, sciezki, stan, produkcja }) {
  const czlonkostwo = utworzCzlonkostwo(db);
  const email = typeof ownerEmail === 'string' ? ownerEmail.trim().toLowerCase() : '';
  const adminWlaczony = email.length > 0;
  if (!adminWlaczony) {
    log('UWAGA: brak OWNER_EMAIL – panel admina wyłączony.');
  }

  const limitLogowan = mapaLimitow();
  const sesje = new Map(); // token -> { uzytkownikId, csrf, wygasa }

  // Sprzątanie wygasłych sesji w pamięci co 10 minut
  setInterval(() => {
    const teraz = Date.now();
    for (const [t, s] of sesje) {
      if (s.wygasa <= teraz) sesje.delete(t);
    }
  }, 10 * 60 * 1000).unref();

  const q = {
    uzytkownik: db.prepare('SELECT id, ranga, zablokowany, email_szyfr FROM uzytkownicy WHERE id = ?'),
    poEmailu: db.prepare('SELECT id, haslo, zablokowany, ranga, email_szyfr FROM uzytkownicy WHERE email_hmac = ?'),
  };

  let cacheZdjecia = null;
  let cacheZdjeciaCzas = 0;
  const uniewaznCache = () => {
    cacheZdjecia = null;
  };

  const proby = utworzProby({ db, sciezki, stan, uniewaznCache });
  const wydania = utworzWydania({ db, sciezki });

  function zapewnijOwnera() {
    if (!adminWlaczony) return;
    try {
      if (konta && typeof konta.zapewnijOwnera === 'function') konta.zapewnijOwnera(email);
    } catch {
      log('Admin: nie udało się ustawić właściciela');
    }
  }
  zapewnijOwnera();

  function usunSesjePanelu(uzytkownikId) {
    for (const [t, s] of sesje) {
      if (s.uzytkownikId === uzytkownikId) sesje.delete(t);
    }
  }

  function opisJa(w) {
    return { id: w.id, emailMaska: maskaEmaila(krypto.odszyfruj(w.email_szyfr)), ranga: w.ranga };
  }

  async function pobierzRozmiarZdjec() {
    const teraz = Date.now();
    if (cacheZdjecia && teraz - cacheZdjeciaCzas < CACHE_ZDJECIA_MS) return cacheZdjecia;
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

  // sesja panelu + aktualna ranga i blokada z bazy; degradacja, blokada lub usunięcie konta = koniec sesji
  function sprawdzSesje(req) {
    const token = pobierzCiastko(req, 'kj_admin');
    if (!token) return null;
    const sesja = sesje.get(token);
    if (!sesja) return null;
    if (Date.now() >= sesja.wygasa) {
      sesje.delete(token);
      return null;
    }
    const u = q.uzytkownik.get(sesja.uzytkownikId);
    if (!u || u.zablokowany === 1 || (u.ranga !== 'admin' && u.ranga !== 'owner')) {
      sesje.delete(token);
      return null;
    }
    return { token, ...sesja, ranga: u.ranga, ja: opisJa(u) };
  }

  function sprawdzCsrf(req, sesja) {
    const naglowek = req.headers['x-admin-csrf'];
    if (!naglowek || typeof naglowek !== 'string') return false;
    return staleCzasowoRowne(naglowek, sesja.csrf);
  }

  // ---------- Logowanie i sesja ----------
  async function logowanie(req, res) {
    if (limit(limitLogowan, ipKlienta(req), LIMIT_LOGOWANIA, OKNO_15_MIN)) {
      return bladApi(res, 429, 'ZA_DUZO_PROB', 'Zbyt wiele prób logowania. Spróbuj ponownie za 15 minut.', true);
    }
    const d = await czytajJson(req);
    const podanyEmail = typeof d.email === 'string' ? d.email.trim().toLowerCase().slice(0, 254) : '';
    const haslo = typeof d.haslo === 'string' ? d.haslo.slice(0, 200) : '';
    zapewnijOwnera();
    const konto = podanyEmail ? q.poEmailu.get(krypto.hmac(podanyEmail)) : null;
    // zawsze liczymy hash, żeby czas odpowiedzi nie zdradzał, czy konto istnieje
    const zgodne = await krypto.sprawdzHaslo(haslo, konto ? konto.haslo : krypto.FALSZYWY_HASH);
    if (!konto || !zgodne || konto.zablokowany === 1 || (konto.ranga !== 'admin' && konto.ranga !== 'owner')) {
      log('Admin: nieudane logowanie');
      return bladApi(res, 401, 'ZLE_DANE_LOGOWANIA', 'Niepoprawny e-mail lub hasło.');
    }
    log('Admin: zalogowano');
    const token = crypto.randomBytes(32).toString('hex');
    const csrf = crypto.randomBytes(24).toString('base64url');
    sesje.set(token, { uzytkownikId: konto.id, csrf, wygasa: Date.now() + CZAS_TRWANIA_SESJI });
    res.setHeader('Set-Cookie', budujCiastko(token, Math.floor(CZAS_TRWANIA_SESJI / 1000), czySecure(req, produkcja)));
    json(res, 200, { ok: true, csrf, ja: opisJa(konto) });
  }

  function wylogowanie(req, res, sesja) {
    sesje.delete(sesja.token);
    res.setHeader('Set-Cookie', budujCiastko('', 0, czySecure(req, produkcja)));
    json(res, 200, { ok: true });
  }

  // ---------- Pulpit ----------
  async function pulpit(req, res) {
    const fmt = new Intl.DateTimeFormat('sv-SE', { timeZone: 'Europe/Warsaw' });
    const terazDt = new Date();
    const dzis = fmt.format(terazDt);
    const dzisPlus7 = dodajDni(dzis, 7);
    const terazMs = terazDt.getTime();

    const qKonta = db.prepare(`
      SELECT
        COUNT(*) AS wszystkie,
        COUNT(CASE WHEN utworzono >= ? THEN 1 END) AS nowe7,
        COUNT(CASE WHEN utworzono >= ? THEN 1 END) AS nowe30,
        COUNT(CASE WHEN ostatnio_aktywny >= ? THEN 1 END) AS aktywne30
      FROM uzytkownicy
    `).get(terazMs - 7 * DZIEN_MS, terazMs - 30 * DZIEN_MS, terazMs - 30 * DZIEN_MS);
    const konta = { wszystkie: qKonta.wszystkie, nowe7: qKonta.nowe7, nowe30: qKonta.nowe30, aktywne30: qKonta.aktywne30 };

    const qBony = db.prepare(`
      SELECT
        COUNT(CASE WHEN uzyty = 0 AND (termin IS NULL OR termin > ?) THEN 1 END) AS akt_liczba,
        COALESCE(SUM(CASE WHEN uzyty = 0 AND (termin IS NULL OR termin > ?) THEN kwota_gr END), 0) AS akt_suma,
        COUNT(CASE WHEN uzyty = 0 AND termin IS NOT NULL AND termin >= ? AND termin <= ? THEN 1 END) AS kon_liczba,
        COALESCE(SUM(CASE WHEN uzyty = 0 AND termin IS NOT NULL AND termin >= ? AND termin <= ? THEN kwota_gr END), 0) AS kon_suma,
        COUNT(CASE WHEN uzyty = 1 THEN 1 END) AS wyk_liczba,
        COALESCE(SUM(CASE WHEN uzyty = 1 THEN kwota_gr END), 0) AS wyk_suma,
        COUNT(CASE WHEN uzyty = 0 AND termin IS NOT NULL AND termin < ? THEN 1 END) AS prz_liczba,
        COALESCE(SUM(CASE WHEN uzyty = 0 AND termin IS NOT NULL AND termin < ? THEN kwota_gr END), 0) AS prz_suma
      FROM bony
      WHERE usuniety = 0
    `).get(dzisPlus7, dzisPlus7, dzis, dzisPlus7, dzis, dzisPlus7, dzis, dzis);
    const bony = {
      aktywne: { liczba: qBony.akt_liczba, sumaGr: qBony.akt_suma },
      konczace: { liczba: qBony.kon_liczba, sumaGr: qBony.kon_suma },
      wykorzystane: { liczba: qBony.wyk_liczba, sumaGr: qBony.wyk_suma },
      przeterminowane: { liczba: qBony.prz_liczba, sumaGr: qBony.prz_suma },
    };

    const wgSieci = db.prepare(`
      SELECT
        b.siec AS id,
        COALESCE(s.nazwa, b.siec, 'Brak') AS nazwa,
        COALESCE(s.litera, UPPER(SUBSTR(b.siec, 1, 1)), '?') AS litera,
        COALESCE(s.kolor, '#587066') AS kolor,
        COUNT(*) AS liczba,
        COALESCE(SUM(b.kwota_gr), 0) AS sumaGr
      FROM bony b
      LEFT JOIN sieci s ON s.id = b.siec
      WHERE b.usuniety = 0
      GROUP BY b.siec, s.nazwa, s.litera, s.kolor
      ORDER BY liczba DESC, sumaGr DESC
    `).all().map((s) => ({ id: s.id ?? null, nazwa: s.nazwa, litera: s.litera, kolor: s.kolor, liczba: s.liczba, sumaGr: s.sumaGr }));

    const dni = [];
    const mapaDni = new Map();
    for (let i = 29; i >= 0; i--) {
      const dStr = dodajDni(dzis, -i);
      dni.push(dStr);
      mapaDni.set(dStr, 0);
    }
    for (const b of db.prepare('SELECT utworzono FROM bony WHERE usuniety = 0 AND utworzono >= ?').all(terazMs - 32 * DZIEN_MS)) {
      const dStr = fmt.format(new Date(b.utworzono));
      if (mapaDni.has(dStr)) mapaDni.set(dStr, mapaDni.get(dStr) + 1);
    }
    const dziennie = dni.map((d) => ({ dzien: d, liczba: mapaDni.get(d) }));

    const linki = {
      aktywne: db.prepare('SELECT COUNT(*) AS n FROM udostepnienia WHERE uniewazniono = 0 AND wygasa > ?').get(terazMs).n,
      uzyciaPrzezLink: db.prepare('SELECT COUNT(*) AS n FROM bony WHERE usuniety = 0 AND uzyty_przez_link = 1').get().n,
    };

    const zdjeciaStat = await pobierzRozmiarZdjec();
    const zdjecia = { liczba: zdjeciaStat.liczba, bajty: zdjeciaStat.bajty };
    const testerzy = { liczba: stan && stan.testerzy ? stan.testerzy.size : 0 };

    const grupuj = (tabela, kolumna, klucze) => {
      const wynik = Object.fromEntries(klucze.map((k) => [k, 0]));
      for (const w of db.prepare(`SELECT ${kolumna} AS k, COUNT(*) AS n FROM ${tabela} GROUP BY ${kolumna}`).all()) {
        if (w.k in wynik) wynik[w.k] = w.n;
      }
      return wynik;
    };
    const rangi = grupuj('uzytkownicy', 'ranga', RANGI);
    const zgloszenia = grupuj('zgloszenia', 'status', STATUSY_ZGLOSZEN);
    const probyStat = grupuj('proby_nauki', 'status', ['nowe', 'zweryfikowane', 'odrzucone']);
    const znajomi = { pary: Math.floor(db.prepare('SELECT COUNT(*) AS n FROM znajomi').get().n / 2) };
    const grupy = { liczba: db.prepare('SELECT COUNT(*) AS n FROM grupy').get().n };
    const najnowsza = db.prepare('SELECT kod, nazwa FROM wydania ORDER BY kod DESC LIMIT 1').get();
    const wersja = najnowsza ? { kod: najnowsza.kod, nazwa: najnowsza.nazwa } : null;

    json(res, 200, {
      ok: true,
      konta,
      bony,
      wgSieci,
      dziennie,
      linki,
      zdjecia,
      testerzy,
      rangi,
      zgloszenia,
      proby: probyStat,
      znajomi,
      grupy,
      wersja,
    });
  }

  // ---------- Użytkownicy ----------
  async function uzytkownicy(req, res) {
    const url = new URL(req.url, 'http://localhost');
    const szukaj = (url.searchParams.get('szukaj') || '').trim();
    const ranga = url.searchParams.get('ranga') || '';
    const zablokowany = url.searchParams.get('zablokowany') || '';
    const aktywny = url.searchParams.get('aktywny') || '';
    if (ranga && !RANGI.includes(ranga)) return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Niepoprawna ranga.');
    if (zablokowany && zablokowany !== '0' && zablokowany !== '1') {
      return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Pole "zablokowany" musi mieć wartość 0 lub 1.');
    }
    if (aktywny && !['7', '30', '90'].includes(aktywny)) {
      return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Pole "aktywny" musi mieć wartość 7, 30 lub 90.');
    }
    const zakres = zakresDat(url.searchParams.get('od'), url.searchParams.get('do'));
    if (!zakres) return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Daty muszą mieć format RRRR-MM-DD.');

    const terazMs = Date.now();
    const dzis = dataWarszawa(new Date());
    const warunki = [];
    const parametry = [];

    if (szukaj.includes('@')) {
      warunki.push('u.email_hmac = ?');
      parametry.push(krypto.hmac(szukaj.toLowerCase()));
    } else if (szukaj.length > 0) {
      const prefiks = szukaj.toLowerCase();
      if (!/^[0-9a-f-]+$/.test(prefiks)) {
        return json(res, 200, { ok: true, strona: 1, stron: 1, razem: 0, uzytkownicy: [] });
      }
      warunki.push('u.id LIKE ?');
      parametry.push(prefiks + '%');
    }
    if (ranga) {
      warunki.push('u.ranga = ?');
      parametry.push(ranga);
    }
    if (zablokowany) {
      warunki.push('u.zablokowany = ?');
      parametry.push(Number(zablokowany));
    }
    if (aktywny) {
      warunki.push('u.ostatnio_aktywny >= ?');
      parametry.push(terazMs - Number(aktywny) * DZIEN_MS);
    }
    if (zakres.odMs !== null) {
      warunki.push('u.utworzono >= ?');
      parametry.push(zakres.odMs);
    }
    if (zakres.doMs !== null) {
      warunki.push('u.utworzono < ?');
      parametry.push(zakres.doMs);
    }
    const where = warunki.length ? 'WHERE ' + warunki.join(' AND ') : '';

    const razem = db.prepare(`SELECT COUNT(*) AS razem FROM uzytkownicy u ${where}`).get(...parametry).razem;
    const p = paginacja(razem, numerStrony(url));
    const wiersze = db.prepare(`
      SELECT
        u.id,
        u.email_szyfr,
        u.utworzono,
        u.ostatnio_aktywny,
        u.zablokowany,
        u.ranga,
        (SELECT COUNT(*) FROM bony b WHERE b.uzytkownik_id = u.id AND b.usuniety = 0) AS bonow,
        (SELECT COALESCE(SUM(b.kwota_gr), 0) FROM bony b WHERE b.uzytkownik_id = u.id AND b.usuniety = 0 AND b.uzyty = 0 AND (b.termin IS NULL OR b.termin >= ?)) AS aktywnychGr,
        (SELECT COUNT(*) FROM udostepnienia ud WHERE ud.uzytkownik_id = u.id AND ud.uniewazniono = 0 AND ud.wygasa > ?) AS udostepnien
      FROM uzytkownicy u
      ${where}
      ORDER BY u.utworzono DESC
      LIMIT ? OFFSET ?
    `).all(dzis, terazMs, ...parametry, NA_STRONE, p.offset);

    const lista = wiersze.map((u) => ({
      id: u.id,
      emailMaska: maskaEmaila(krypto.odszyfruj(u.email_szyfr)),
      ranga: u.ranga,
      utworzono: u.utworzono,
      ostatnioAktywny: u.ostatnio_aktywny,
      zablokowany: u.zablokowany === 1,
      bonow: u.bonow,
      aktywnychGr: u.aktywnychGr,
      udostepnien: u.udostepnien,
    }));
    json(res, 200, { ok: true, strona: p.strona, stron: p.stron, razem, uzytkownicy: lista });
  }

  // admin nie działa na innym adminie ani właścicielu, nikt nie działa na właścicielu ani na sobie
  // (poza rangą – osobna reguła); zwraca konto docelowe albo null po wysłaniu odpowiedzi błędu
  function celDzialania(res, sesja, id) {
    const cel = q.uzytkownik.get(id);
    if (!cel) {
      bladApi(res, 404, 'NIE_ZNALEZIONO', 'Użytkownik nie istnieje.');
      return null;
    }
    if (cel.ranga === 'owner' || cel.id === sesja.uzytkownikId) {
      bladApi(res, 403, 'BRAK_UPRAWNIEN', 'Tej operacji nie można wykonać na właścicielu ani na własnym koncie.');
      return null;
    }
    if (cel.ranga === 'admin' && sesja.ranga !== 'owner') {
      bladApi(res, 403, 'BRAK_UPRAWNIEN', 'Tylko właściciel może wykonać tę operację na administratorze.');
      return null;
    }
    return cel;
  }

  async function blokadaUzytkownika(req, res, sesja, id) {
    const cel = celDzialania(res, sesja, id);
    if (!cel) return;
    const d = await czytajJson(req);
    if (typeof d.zablokowany !== 'boolean') {
      return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Wymagane pole logiczne "zablokowany".');
    }
    const nowyStan = d.zablokowany ? 1 : 0;
    transakcja(db, () => {
      db.prepare('UPDATE uzytkownicy SET zablokowany = ? WHERE id = ?').run(nowyStan, id);
      if (nowyStan === 1) db.prepare('DELETE FROM sesje WHERE uzytkownik_id = ?').run(id);
    });
    if (nowyStan === 1) usunSesjePanelu(id);
    json(res, 200, { ok: true });
  }

  function wylogujUzytkownika(req, res, sesja, id) {
    const cel = celDzialania(res, sesja, id);
    if (!cel) return;
    db.prepare('DELETE FROM sesje WHERE uzytkownik_id = ?').run(id);
    usunSesjePanelu(id);
    json(res, 200, { ok: true });
  }

  async function usunUzytkownika(req, res, sesja, id) {
    const cel = celDzialania(res, sesja, id);
    if (!cel) return;
    let plikiDoUsuniecia = [];
    transakcja(db, () => {
      czlonkostwo.wyjdzZGrupy(id); // przekazanie admina / usunięcie pustej grupy, stuby dla pozostałych członków
      if (zalaczniki) plikiDoUsuniecia = zalaczniki.usunWierszeDlaUzytkownika(id);
      db.prepare('DELETE FROM uzytkownicy WHERE id = ?').run(id);
    });
    if (plikiDoUsuniecia.length && zalaczniki) await zalaczniki.usunPlikiZDysku(plikiDoUsuniecia);
    usunSesjePanelu(id);
    json(res, 200, { ok: true });
  }

  async function rangaUzytkownika(req, res, sesja, id) {
    if (sesja.ranga !== 'owner') {
      return bladApi(res, 403, 'BRAK_UPRAWNIEN', 'Rangi może zmieniać tylko właściciel.');
    }
    const cel = q.uzytkownik.get(id);
    if (!cel) return bladApi(res, 404, 'NIE_ZNALEZIONO', 'Użytkownik nie istnieje.');
    if (cel.ranga === 'owner' || cel.id === sesja.uzytkownikId) {
      return bladApi(res, 403, 'BRAK_UPRAWNIEN', 'Nie można zmienić rangi właściciela ani własnej.');
    }
    const d = await czytajJson(req);
    if (d.ranga !== 'admin' && d.ranga !== 'user') {
      return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Ranga musi mieć wartość "admin" albo "user".');
    }
    db.prepare('UPDATE uzytkownicy SET ranga = ? WHERE id = ?').run(d.ranga, id);
    if (d.ranga === 'user') usunSesjePanelu(id);
    json(res, 200, { ok: true, ranga: d.ranga });
  }

  // ---------- Słownik sieci sklepów ----------
  function pobierzSieci(req, res) {
    const url = new URL(req.url, 'http://localhost');
    const szukaj = (url.searchParams.get('szukaj') || '').trim().toLowerCase();
    const aktywna = url.searchParams.get('aktywna') || '';
    if (aktywna && aktywna !== '0' && aktywna !== '1') {
      return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Pole "aktywna" musi mieć wartość 0 lub 1.');
    }
    const w = db.prepare("SELECT wartosc FROM ustawienia WHERE klucz = 'wersja_sieci'").get();
    const wersja = w ? Number(w.wartosc) || 1 : 1;

    const warunki = [];
    const parametry = [];
    if (szukaj) {
      warunki.push("(LOWER(s.nazwa) LIKE ? ESCAPE '\\' OR s.id LIKE ? ESCAPE '\\')");
      const wzor = '%' + szukaj.replace(/[\\%_]/g, '\\$&') + '%';
      parametry.push(wzor, wzor);
    }
    if (aktywna) {
      warunki.push('s.aktywna = ?');
      parametry.push(Number(aktywna));
    }
    const where = warunki.length ? 'WHERE ' + warunki.join(' AND ') : '';
    const razem = db.prepare(`SELECT COUNT(*) AS n FROM sieci s ${where}`).get(...parametry).n;
    const p = paginacja(razem, numerStrony(url));
    const wiersze = db.prepare(`
      SELECT s.id, s.nazwa, s.litera, s.kolor, s.tylko_placowka, s.aktywna, s.kolejnosc,
             (SELECT COUNT(*) FROM bony b WHERE b.siec = s.id AND b.usuniety = 0) AS bonow
      FROM sieci s
      ${where}
      ORDER BY s.kolejnosc ASC, s.nazwa ASC
      LIMIT ? OFFSET ?
    `).all(...parametry, NA_STRONE, p.offset);

    const sieci = wiersze.map((s) => ({
      id: s.id,
      nazwa: s.nazwa,
      litera: s.litera,
      kolor: s.kolor,
      tylkoPlacowka: s.tylko_placowka === 1,
      aktywna: s.aktywna === 1,
      kolejnosc: s.kolejnosc,
      bonow: s.bonow,
    }));
    json(res, 200, { ok: true, wersja, strona: p.strona, stron: p.stron, razem, sieci });
  }

  // wspólna walidacja pól sieci; zwraca komunikat błędu albo null
  function bladPolSieci(d) {
    if (typeof d.nazwa !== 'string' || d.nazwa.length < 1 || d.nazwa.length > 40) return 'Nazwa musi mieć od 1 do 40 znaków.';
    if (typeof d.litera !== 'string' || Array.from(d.litera).length !== 1) return 'Litera musi być dokładnie jednym znakiem.';
    if (typeof d.kolor !== 'string' || !/^#[0-9A-Fa-f]{6}$/.test(d.kolor)) return 'Kolor musi być w formacie #RRGGBB.';
    if (typeof d.tylkoPlacowka !== 'boolean') return 'Pole "tylkoPlacowka" musi być wartością logiczną.';
    if (typeof d.aktywna !== 'boolean') return 'Pole "aktywna" musi być wartością logiczną.';
    if (!Number.isInteger(d.kolejnosc) || d.kolejnosc < 0 || d.kolejnosc > 999) return 'Kolejność musi być liczbą całkowitą z zakresu 0-999.';
    return null;
  }

  async function dodajSiec(req, res) {
    const d = await czytajJson(req);
    if (typeof d.id !== 'string' || !/^[a-z0-9_]{2,30}$/.test(d.id)) {
      return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Identyfikator musi mieć 2-30 znaków (małe litery, cyfry, podkreślnik).');
    }
    if (db.prepare('SELECT id FROM sieci WHERE id = ?').get(d.id)) {
      return bladApi(res, 409, 'NIEPOPRAWNE_DANE', 'Sieć o podanym identyfikatorze już istnieje.');
    }
    const blad = bladPolSieci(d);
    if (blad) return bladApi(res, 400, 'NIEPOPRAWNE_DANE', blad);
    transakcja(db, () => {
      db.prepare(`
        INSERT INTO sieci (id, nazwa, litera, kolor, tylko_placowka, aktywna, kolejnosc)
        VALUES (?, ?, ?, ?, ?, ?, ?)
      `).run(d.id, d.nazwa, d.litera, d.kolor.toUpperCase(), d.tylkoPlacowka ? 1 : 0, d.aktywna ? 1 : 0, d.kolejnosc);
      podbijWersjeSieci();
    });
    json(res, 200, { ok: true });
  }

  async function edytujSiec(req, res, id) {
    if (!db.prepare('SELECT id FROM sieci WHERE id = ?').get(id)) return bladApi(res, 404, 'NIE_ZNALEZIONO', 'Sieć nie istnieje.');
    const d = await czytajJson(req);
    const blad = bladPolSieci(d);
    if (blad) return bladApi(res, 400, 'NIEPOPRAWNE_DANE', blad);
    transakcja(db, () => {
      db.prepare(`
        UPDATE sieci SET nazwa = ?, litera = ?, kolor = ?, tylko_placowka = ?, aktywna = ?, kolejnosc = ? WHERE id = ?
      `).run(d.nazwa, d.litera, d.kolor.toUpperCase(), d.tylkoPlacowka ? 1 : 0, d.aktywna ? 1 : 0, d.kolejnosc, id);
      podbijWersjeSieci();
    });
    json(res, 200, { ok: true });
  }

  // ---------- Zgłoszenia od użytkowników ----------
  function opisZgloszenia(w, mapaZalacznikow) {
    const mail = w.email_szyfr ? krypto.odszyfruj(w.email_szyfr) : null;
    const listaZal = mapaZalacznikow
      ? mapaZalacznikow.get(w.id) || []
      : zalaczniki
        ? zalaczniki.listaDlaZgloszenia(w.id)
        : [];
    return {
      id: w.id,
      typ: w.typ,
      tresc: krypto.odszyfruj(w.tresc_szyfr) || '',
      status: w.status,
      wersjaApp: w.wersja_app ?? null,
      notatka: krypto.odszyfruj(w.notatka_szyfr),
      odpowiedz: krypto.odszyfruj(w.odpowiedz_szyfr),
      uzytkownik: w.uzytkownik_id && w.email_szyfr ? maskaEmaila(mail) : null,
      zalaczniki: listaZal,
      utworzono: w.utworzono,
      zmieniono: w.zmieniono,
    };
  }

  const SELECT_ZGLOSZEN = `
    SELECT z.*, u.email_szyfr FROM zgloszenia z LEFT JOIN uzytkownicy u ON u.id = z.uzytkownik_id`;

  function listaZgloszen(req, res) {
    const url = new URL(req.url, 'http://localhost');
    const status = url.searchParams.get('status') || '';
    const typ = url.searchParams.get('typ') || '';
    const szukaj = (url.searchParams.get('szukaj') || '').trim().toLowerCase();
    if (status && !STATUSY_ZGLOSZEN.includes(status)) return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Niepoprawny status.');
    if (typ && !TYPY_ZGLOSZEN.includes(typ)) return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Niepoprawny typ.');

    const warunki = [];
    const parametry = [];
    if (status) {
      warunki.push('z.status = ?');
      parametry.push(status);
    }
    if (typ) {
      warunki.push('z.typ = ?');
      parametry.push(typ);
    }
    const where = warunki.length ? 'WHERE ' + warunki.join(' AND ') : '';
    const strona = numerStrony(url);

    if (!szukaj) {
      const razem = db.prepare(`SELECT COUNT(*) AS n FROM zgloszenia z ${where}`).get(...parametry).n;
      const p = paginacja(razem, strona);
      const wiersze = db
        .prepare(`${SELECT_ZGLOSZEN} ${where} ORDER BY z.utworzono DESC, z.id LIMIT ? OFFSET ?`)
        .all(...parametry, NA_STRONE, p.offset);
      const mapaZal = zalaczniki ? zalaczniki.listaDlaZgloszen(wiersze.map((w) => w.id)) : new Map();
      return json(res, 200, {
        ok: true,
        strona: p.strona,
        stron: p.stron,
        razem,
        zgloszenia: wiersze.map((w) => opisZgloszenia(w, mapaZal)),
      });
    }
    // treść jest szyfrowana – wyszukiwanie po odszyfrowaniu w pamięci (z limitem)
    const puste = new Map();
    const wszystkie = db
      .prepare(`${SELECT_ZGLOSZEN} ${where} ORDER BY z.utworzono DESC, z.id LIMIT ?`)
      .all(...parametry, MAX_WYNIKOW_SZUKANIA)
      .map((w) => opisZgloszenia(w, puste))
      .filter((z) => [z.tresc, z.notatka, z.odpowiedz, z.wersjaApp].some((t) => typeof t === 'string' && t.toLowerCase().includes(szukaj)));
    const p = paginacja(wszystkie.length, strona);
    const wybrane = wszystkie.slice(p.offset, p.offset + NA_STRONE);
    if (zalaczniki && wybrane.length) {
      const mapaZal = zalaczniki.listaDlaZgloszen(wybrane.map((z) => z.id));
      for (const z of wybrane) z.zalaczniki = mapaZal.get(z.id) || [];
    }
    json(res, 200, {
      ok: true,
      strona: p.strona,
      stron: p.stron,
      razem: wszystkie.length,
      zgloszenia: wybrane,
    });
  }

  async function edytujZgloszenie(req, res, id) {
    const w = db.prepare('SELECT id FROM zgloszenia WHERE id = ?').get(id);
    if (!w) return bladApi(res, 404, 'NIE_ZNALEZIONO', 'Zgłoszenie nie istnieje.');
    const d = await czytajJson(req);
    const zmiany = [];
    const parametry = [];
    if (d.status !== undefined) {
      if (!STATUSY_ZGLOSZEN.includes(d.status)) return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Niepoprawny status.');
      zmiany.push('status = ?');
      parametry.push(d.status);
    }
    for (const [pole, kolumna] of [['notatka', 'notatka_szyfr'], ['odpowiedz', 'odpowiedz_szyfr']]) {
      if (d[pole] === undefined) continue;
      if (d[pole] !== null && (typeof d[pole] !== 'string' || d[pole].length > MAX_TEKST_ZGLOSZENIA)) {
        return bladApi(res, 400, 'NIEPOPRAWNE_DANE', `Pole "${pole}" może mieć maksymalnie ${MAX_TEKST_ZGLOSZENIA} znaków.`);
      }
      const tekst = d[pole] === null ? '' : d[pole].trim();
      zmiany.push(`${kolumna} = ?`);
      parametry.push(tekst ? krypto.szyfruj(tekst) : null);
    }
    if (!zmiany.length) return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Brak pól do zmiany.');
    zmiany.push('zmieniono = ?');
    parametry.push(Date.now());
    const zamykane = d.status === 'zrobione' || d.status === 'odrzucone';
    let plikiDoUsuniecia = [];
    transakcja(db, () => {
      db.prepare(`UPDATE zgloszenia SET ${zmiany.join(', ')} WHERE id = ?`).run(...parametry, id);
      if (zamykane && zalaczniki) plikiDoUsuniecia = zalaczniki.usunWierszeDlaZgloszenia(id);
    });
    if (plikiDoUsuniecia.length && zalaczniki) await zalaczniki.usunPlikiZDysku(plikiDoUsuniecia);
    const wiersz = db.prepare(`${SELECT_ZGLOSZEN} WHERE z.id = ?`).get(id);
    json(res, 200, { ok: true, zgloszenie: opisZgloszenia(wiersz) });
  }

  async function usunZgloszenie(req, res, id) {
    const w = db.prepare('SELECT id FROM zgloszenia WHERE id = ?').get(id);
    if (!w) return bladApi(res, 404, 'NIE_ZNALEZIONO', 'Zgłoszenie nie istnieje.');
    let plikiDoUsuniecia = [];
    transakcja(db, () => {
      if (zalaczniki) plikiDoUsuniecia = zalaczniki.usunWierszeDlaZgloszenia(id);
      db.prepare('DELETE FROM zgloszenia WHERE id = ?').run(id);
    });
    if (plikiDoUsuniecia.length && zalaczniki) await zalaczniki.usunPlikiZDysku(plikiDoUsuniecia);
    json(res, 200, { ok: true });
  }

  async function pobierzZalacznik(req, res, zgloszenieId, zalacznikId) {
    if (!zalaczniki) return bladApi(res, 404, 'NIE_ZNALEZIONO', 'Załącznik nie istnieje.');
    const w = zalaczniki.pobierzWiersz(zgloszenieId, zalacznikId);
    if (!w) return bladApi(res, 404, 'NIE_ZNALEZIONO', 'Załącznik nie istnieje.');
    const ext = Object.prototype.hasOwnProperty.call(TYPY_DOZWOLONE, w.typ) ? TYPY_DOZWOLONE[w.typ] : null;
    if (!ext) return bladApi(res, 500, 'BLAD_SERWERA', 'Nieobsługiwany typ załącznika.');
    const odczyt = await zalaczniki.odczytajPlik(w);
    if (odczyt.blad === 404) return bladApi(res, 404, 'NIE_ZNALEZIONO', 'Plik załącznika nie został znaleziony.');
    if (!odczyt.bufor) return bladApi(res, 500, 'BLAD_SERWERA', 'Nie udało się odszyfrować załącznika.');

    const bufor = odczyt.bufor;
    const rozmiar = bufor.length;
    const url = new URL(req.url, 'http://localhost');
    const pobierz = url.searchParams.get('pobierz') === '1';
    const disposition = pobierz ? 'attachment' : 'inline';
    const naglowki = {
      ...NAGLOWKI,
      'X-Robots-Tag': 'noindex, nofollow',
      'Content-Type': w.typ,
      'Content-Disposition': `${disposition}; filename="zalacznik-${w.id}.${ext}"`,
      'Accept-Ranges': 'bytes',
      'Cache-Control': 'no-store',
    };

    let start = 0;
    let koniec = rozmiar - 1;
    let status = 200;
    const zakres = req.headers['range'];
    if (typeof zakres === 'string') {
      const m = /^bytes=(\d*)-(\d*)$/.exec(zakres.trim());
      if (!m || (m[1] === '' && m[2] === '')) {
        res.writeHead(416, { ...naglowki, 'Content-Range': `bytes */${rozmiar}` });
        return res.end();
      }
      if (m[1] === '') {
        const n = Number(m[2]);
        if (n === 0) {
          res.writeHead(416, { ...naglowki, 'Content-Range': `bytes */${rozmiar}` });
          return res.end();
        }
        start = Math.max(0, rozmiar - n);
      } else {
        start = Number(m[1]);
        if (m[2] !== '') koniec = Math.min(Number(m[2]), rozmiar - 1);
      }
      if (start >= rozmiar || start > koniec) {
        res.writeHead(416, { ...naglowki, 'Content-Range': `bytes */${rozmiar}` });
        return res.end();
      }
      status = 206;
      naglowki['Content-Range'] = `bytes ${start}-${koniec}/${rozmiar}`;
    }

    const fragment = start === 0 && koniec === rozmiar - 1 ? bufor : bufor.subarray(start, koniec + 1);
    naglowki['Content-Length'] = fragment.length;
    res.writeHead(status, naglowki);
    if (req.method === 'HEAD') return res.end();
    res.end(fragment);
  }

  // ---------- Regulamin ----------
  function pobierzRegulamin(req, res) {
    const aktualny = db.prepare('SELECT wersja, md, utworzono FROM regulamin ORDER BY wersja DESC LIMIT 1').get() || null;
    const historia = db.prepare('SELECT wersja, utworzono FROM regulamin ORDER BY wersja DESC').all();
    json(res, 200, { ok: true, aktualny, historia });
  }

  function regulaminWersja(req, res, wersja) {
    const w = db.prepare('SELECT wersja, md, utworzono FROM regulamin WHERE wersja = ?').get(Number(wersja));
    if (!w) return bladApi(res, 404, 'NIE_ZNALEZIONO', 'Taka wersja regulaminu nie istnieje.');
    json(res, 200, { ok: true, ...w });
  }

  async function publikujRegulamin(req, res, sesja) {
    const d = await czytajJson(req, MAX_REGULAMIN * 4);
    if (typeof d.md !== 'string' || d.md.trim().length === 0) {
      return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Treść regulaminu nie może być pusta.');
    }
    if (Buffer.byteLength(d.md, 'utf8') > MAX_REGULAMIN) {
      return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Regulamin może mieć maksymalnie 100 kB.');
    }
    let wersja;
    transakcja(db, () => {
      wersja = (db.prepare('SELECT MAX(wersja) AS m FROM regulamin').get().m || 0) + 1;
      db.prepare('INSERT INTO regulamin (wersja, md, utworzono, autor_id) VALUES (?, ?, ?, ?)').run(wersja, d.md, Date.now(), sesja.uzytkownikId);
    });
    log('Admin: opublikowano nową wersję regulaminu');
    json(res, 201, { ok: true, wersja });
  }

  // ---------- Zdjęcia (starsze endpointy, po dniach i plikach) ----------
  async function listaZdjec(req, res) {
    const url = new URL(req.url, 'http://localhost');
    const dzien = url.searchParams.get('dzien');
    const katalogZdjec = path.resolve(sciezki.ZDJECIA_DIR);

    if (dzien) {
      if (!/^\d{4}-\d{2}-\d{2}$/.test(dzien)) return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Niepoprawny format dnia (RRRR-MM-DD).');
      const katDnia = path.resolve(katalogZdjec, dzien);
      if (!katDnia.startsWith(katalogZdjec + path.sep)) return bladApi(res, 403, 'BRAK_AUTORYZACJI', 'Niedozwolona ścieżka.');
      let wpisy;
      try {
        wpisy = await fsp.readdir(katDnia, { withFileTypes: true });
      } catch (e) {
        if (e.code === 'ENOENT') return json(res, 200, { ok: true, pliki: [] });
        return bladApi(res, 500, 'BLAD_SERWERA', 'Błąd odczytu katalogu zdjęć.');
      }
      const pliki = [];
      for (const w of wpisy) {
        if (w.isFile() && /^[0-9a-f-]{36}\.jpg$/i.test(w.name)) {
          const st = await fsp.stat(path.join(katDnia, w.name)).catch(() => null);
          if (st) pliki.push({ nazwa: w.name, bajty: st.size });
        }
      }
      pliki.sort((a, b) => a.nazwa.localeCompare(b.nazwa));
      return json(res, 200, { ok: true, pliki });
    }

    let wpisy;
    try {
      wpisy = await fsp.readdir(katalogZdjec, { withFileTypes: true });
    } catch {
      return json(res, 200, { ok: true, dni: [] });
    }
    const katalogi = wpisy.filter((w) => w.isDirectory() && /^\d{4}-\d{2}-\d{2}$/.test(w.name)).map((w) => w.name);
    katalogi.sort((a, b) => b.localeCompare(a)); // od najnowszego
    const dni = [];
    for (const d of katalogi) {
      const kat = path.join(katalogZdjec, d);
      const plikiDnia = await fsp.readdir(kat, { withFileTypes: true }).catch(() => []);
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

  // zwraca pełną ścieżkę pliku zdjęcia albo null po wysłaniu błędu
  function sciezkaZdjecia(res, dzien, plik) {
    if (!/^\d{4}-\d{2}-\d{2}$/.test(dzien)) {
      bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Niepoprawny format dnia.');
      return null;
    }
    if (!/^[0-9a-f-]{36}\.jpg$/.test(plik)) {
      bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Niepoprawny format nazwy pliku.');
      return null;
    }
    const katalogZdjec = path.resolve(sciezki.ZDJECIA_DIR);
    const pelna = path.resolve(katalogZdjec, dzien, plik);
    if (!pelna.startsWith(katalogZdjec + path.sep)) {
      bladApi(res, 403, 'BRAK_AUTORYZACJI', 'Niedozwolona ścieżka.');
      return null;
    }
    return pelna;
  }

  async function pobierzZdjecie(req, res, dzien, plik) {
    const pelna = sciezkaZdjecia(res, dzien, plik);
    if (!pelna) return;
    const st = await fsp.stat(pelna).catch(() => null);
    if (!st || !st.isFile()) return bladApi(res, 404, 'NIE_ZNALEZIONO', 'Zdjęcie nie zostało znalezione.');
    res.writeHead(200, {
      ...NAGLOWKI,
      'Content-Type': 'image/jpeg',
      'Content-Length': st.size,
      'Cache-Control': 'private, max-age=3600',
    });
    if (req.method === 'HEAD') return res.end();
    const strumien = fs.createReadStream(pelna);
    strumien.on('error', () => res.destroy());
    strumien.pipe(res);
  }

  async function usunZdjecie(req, res, dzien, plik) {
    const pelna = sciezkaZdjecia(res, dzien, plik);
    if (!pelna) return;
    const st = await fsp.stat(pelna).catch(() => null);
    if (!st) return bladApi(res, 404, 'NIE_ZNALEZIONO', 'Zdjęcie nie zostało znalezione.');
    try {
      await fsp.unlink(pelna);
    } catch {
      return bladApi(res, 500, 'BLAD_SERWERA', 'Nie udało się usunąć zdjęcia.');
    }
    uniewaznCache();
    proby.usunWierszPoNazwie(plik);
    if (stan && typeof stan.odejmijBajty === 'function') stan.odejmijBajty(st.size);
    fsp.rmdir(path.dirname(pelna)).catch(() => {}); // pusty katalog dnia
    json(res, 200, { ok: true });
  }

  // ---------- Testerzy ----------
  async function wczytajTesterow() {
    try {
      return await fsp.readFile(sciezki.TESTERZY_PLIK, 'utf8');
    } catch (e) {
      if (e.code === 'ENOENT') return '';
      throw e;
    }
  }

  function wpisyTesterow(zawartosc) {
    const wynik = [];
    for (const linia of zawartosc.split('\n')) {
      if (!linia.trim()) continue;
      try {
        const obj = JSON.parse(linia);
        if (obj && typeof obj.email === 'string') wynik.push({ email: obj.email, android: obj.android === true, data: obj.data || '' });
      } catch {
        /* pomiń uszkodzoną linię */
      }
    }
    return wynik;
  }

  async function pobierzTesterow(req, res) {
    let zawartosc;
    try {
      zawartosc = await wczytajTesterow();
    } catch {
      return bladApi(res, 500, 'BLAD_SERWERA', 'Błąd odczytu pliku testerów.');
    }
    json(res, 200, { ok: true, testerzy: wpisyTesterow(zawartosc) });
  }

  async function pobierzTesterowCsv(req, res) {
    let zawartosc;
    try {
      zawartosc = await wczytajTesterow();
    } catch {
      return bladApi(res, 500, 'BLAD_SERWERA', 'Błąd odczytu pliku testerów.');
    }
    const wiersze = ['email;android;data'];
    for (const t of wpisyTesterow(zawartosc)) {
      wiersze.push(`${uciekajCsv(t.email)};${uciekajCsv(t.android ? 'true' : 'false')};${uciekajCsv(t.data)}`);
    }
    const buf = Buffer.from('﻿' + wiersze.join('\r\n') + '\r\n', 'utf8');
    res.writeHead(200, {
      ...NAGLOWKI,
      'Content-Type': 'text/csv; charset=utf-8',
      'Content-Disposition': 'attachment; filename="testerzy.csv"',
      'Content-Length': buf.length,
      'Cache-Control': 'no-store',
    });
    if (req.method === 'HEAD') return res.end();
    res.end(buf);
  }

  async function usunTestera(req, res) {
    const d = await czytajJson(req);
    const adres = typeof d.email === 'string' ? d.email.trim().toLowerCase() : '';
    if (!adres) return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Wymagane pole email.');

    let zawartosc;
    try {
      zawartosc = await wczytajTesterow();
    } catch {
      return bladApi(res, 500, 'BLAD_SERWERA', 'Błąd odczytu pliku testerów.');
    }
    const zachowane = [];
    for (const linia of zawartosc.split('\n')) {
      if (!linia.trim()) continue;
      try {
        const obj = JSON.parse(linia);
        if (obj && typeof obj.email === 'string' && obj.email.trim().toLowerCase() === adres) continue;
      } catch {
        /* zachowaj uszkodzoną linię */
      }
      zachowane.push(linia);
    }
    const tmp = path.join(path.dirname(sciezki.TESTERZY_PLIK), `testerzy_${crypto.randomUUID()}.tmp`);
    try {
      await fsp.writeFile(tmp, zachowane.length > 0 ? zachowane.join('\n') + '\n' : '', 'utf8');
      await fsp.rename(tmp, sciezki.TESTERZY_PLIK);
    } catch {
      await fsp.unlink(tmp).catch(() => {});
      return bladApi(res, 500, 'BLAD_SERWERA', 'Błąd zapisu pliku testerów.');
    }
    if (stan && stan.testerzy) {
      for (const t of [...stan.testerzy]) {
        if (typeof t === 'string' && t.trim().toLowerCase() === adres) stan.testerzy.delete(t);
      }
    }
    json(res, 200, { ok: true });
  }

  // ---------- Wydania: kontrola uprawnień właściciela ----------
  function usunWydanie(req, res, sesja, id) {
    if (sesja.ranga !== 'owner') return bladApi(res, 403, 'BRAK_UPRAWNIEN', 'Wydania może usuwać tylko właściciel.');
    return wydania.usun(req, res, id);
  }

  // ---------- Tabela tras ----------
  // [wyrażenie, { METODA: (req, res, sesja, m) => ... }]; m = wynik dopasowania (grupy: parametry ścieżki)
  const ID = '([A-Za-z0-9_-]{1,64})';
  const trasy = [
    [/^\/wylogowanie$/, { POST: (req, res, s) => wylogowanie(req, res, s) }],
    [/^\/pulpit$/, { GET: (req, res) => pulpit(req, res) }],
    [/^\/uzytkownicy$/, { GET: (req, res) => uzytkownicy(req, res) }],
    [new RegExp(`^/uzytkownicy/${ID}/blokada$`), { POST: (req, res, s, m) => blokadaUzytkownika(req, res, s, m[1]) }],
    [new RegExp(`^/uzytkownicy/${ID}/wyloguj$`), { POST: (req, res, s, m) => wylogujUzytkownika(req, res, s, m[1]) }],
    [new RegExp(`^/uzytkownicy/${ID}/ranga$`), { POST: (req, res, s, m) => rangaUzytkownika(req, res, s, m[1]) }],
    [new RegExp(`^/uzytkownicy/${ID}$`), { DELETE: (req, res, s, m) => usunUzytkownika(req, res, s, m[1]) }],
    [/^\/sieci$/, { GET: (req, res) => pobierzSieci(req, res), POST: (req, res) => dodajSiec(req, res) }],
    [/^\/sieci\/([a-z0-9_]{2,30})$/, { PUT: (req, res, s, m) => edytujSiec(req, res, m[1]) }],
    [/^\/zdjecia$/, { GET: (req, res) => listaZdjec(req, res) }],
    [
      /^\/zdjecia\/(\d{4}-\d{2}-\d{2})\/([0-9a-f-]{36}\.jpg)$/,
      {
        GET: (req, res, s, m) => pobierzZdjecie(req, res, m[1], m[2]),
        HEAD: (req, res, s, m) => pobierzZdjecie(req, res, m[1], m[2]),
        DELETE: (req, res, s, m) => usunZdjecie(req, res, m[1], m[2]),
      },
    ],
    [/^\/testerzy$/, { GET: (req, res) => pobierzTesterow(req, res), DELETE: (req, res) => usunTestera(req, res) }],
    [/^\/testerzy\.csv$/, { GET: (req, res) => pobierzTesterowCsv(req, res), HEAD: (req, res) => pobierzTesterowCsv(req, res) }],
    [/^\/proby$/, { GET: (req, res) => proby.lista(req, res) }],
    [/^\/proby\/eksport\.zip$/, { GET: (req, res) => proby.eksport(req, res), HEAD: (req, res) => proby.eksport(req, res) }],
    [
      /^\/proby\/([0-9a-f-]{36})\/zdjecie$/,
      { GET: (req, res, s, m) => proby.zdjecie(req, res, m[1]), HEAD: (req, res, s, m) => proby.zdjecie(req, res, m[1]) },
    ],
    [
      /^\/proby\/([0-9a-f-]{36})$/,
      { PUT: (req, res, s, m) => proby.edytuj(req, res, m[1]), DELETE: (req, res, s, m) => proby.usun(req, res, m[1]) },
    ],
    [/^\/zgloszenia$/, { GET: (req, res) => listaZgloszen(req, res) }],
    [
      new RegExp(`^/zgloszenia/${ID}$`),
      { PUT: (req, res, s, m) => edytujZgloszenie(req, res, m[1]), DELETE: (req, res, s, m) => usunZgloszenie(req, res, m[1]) },
    ],
    [
      new RegExp(`^/zgloszenia/${ID}/zalaczniki/${ID}$`),
      {
        GET: (req, res, s, m) => pobierzZalacznik(req, res, m[1], m[2]),
        HEAD: (req, res, s, m) => pobierzZalacznik(req, res, m[1], m[2]),
      },
    ],
    [/^\/regulamin$/, { GET: (req, res) => pobierzRegulamin(req, res), POST: (req, res, s) => publikujRegulamin(req, res, s) }],
    [/^\/regulamin\/(\d{1,9})$/, { GET: (req, res, s, m) => regulaminWersja(req, res, m[1]) }],
    [/^\/wydania$/, { GET: (req, res) => wydania.lista(req, res), POST: (req, res, s) => wydania.wgraj(req, res, s) }],
    [new RegExp(`^/wydania/${ID}$`), { DELETE: (req, res, s, m) => usunWydanie(req, res, s, m[1]) }],
    [
      new RegExp(`^/wydania/${ID}/apk$`),
      { GET: (req, res, s, m) => wydania.pobierz(req, res, m[1]), HEAD: (req, res, s, m) => wydania.pobierz(req, res, m[1]) },
    ],
  ];

  // ---------- Główny ruter modułu ----------
  async function obsluz(req, res, sciezka) {
    if (sciezka !== PREFIKS && !sciezka.startsWith(PREFIKS + '/')) return false;

    if (!adminWlaczony) {
      bladApi(res, 404, 'NIE_ZNALEZIONO', 'Nie znaleziono.');
      return true;
    }
    res.setHeader('X-Robots-Tag', 'noindex, nofollow');
    const rel = sciezka.slice(PREFIKS.length);

    // logowanie: otwarte, z limitem IP
    if (rel === '/logowanie') {
      if (req.method !== 'POST') bladApi(res, 405, 'NIEPOPRAWNE_DANE', 'Niedozwolona metoda.');
      else await logowanie(req, res);
      return true;
    }

    const sesja = sprawdzSesje(req);

    if (rel === '/sesja') {
      if (req.method !== 'GET') bladApi(res, 405, 'NIEPOPRAWNE_DANE', 'Niedozwolona metoda.');
      else if (!sesja) bladApi(res, 401, 'BRAK_AUTORYZACJI', 'Brak aktywnej sesji.');
      else json(res, 200, { ok: true, csrf: sesja.csrf, ja: sesja.ja });
      return true;
    }

    if (!sesja) {
      bladApi(res, 401, 'BRAK_AUTORYZACJI', 'Brak autoryzacji.');
      return true;
    }
    // metody zmieniające stan wymagają nagłówka X-Admin-CSRF
    if (['POST', 'PUT', 'DELETE'].includes(req.method) && !sprawdzCsrf(req, sesja)) {
      bladApi(res, 403, 'BRAK_AUTORYZACJI', 'Niepoprawny token CSRF.');
      return true;
    }

    for (const [wyrazenie, metody] of trasy) {
      const m = wyrazenie.exec(rel);
      if (!m) continue;
      const fn = metody[req.method];
      if (!fn) bladApi(res, 405, 'NIEPOPRAWNE_DANE', 'Niedozwolona metoda.');
      else await fn(req, res, sesja, m);
      return true;
    }
    bladApi(res, 404, 'NIE_ZNALEZIONO', 'Nie znaleziono.');
    return true;
  }

  return { obsluz };
}

module.exports = { utworzAdmin };
