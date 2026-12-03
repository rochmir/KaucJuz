'use strict';
// KaucJuż – mały serwer strony: pliki statyczne + przyjmowanie zdjęć bonów i zapisów na testy.
// Node 22, bez zależności zewnętrznych.

const http = require('node:http');
const fs = require('node:fs');
const fsp = require('node:fs/promises');
const path = require('node:path');
const crypto = require('node:crypto');
const { NAGLOWKI, log, mapaLimitow, limit, ipKlienta, wyslij, json, blad, bladApi, czyPoprawnaDataKalendarzowa } = require('./wspolne');
const { utworzKrypto } = require('./krypto');
const { otworz: otworzBaze } = require('./db');
const { utworzKonta } = require('./konta');
const { utworzSieci } = require('./sieci');
const { utworzBony } = require('./bony');
const { utworzUdostepnienia } = require('./udostepnienia');
const { utworzGrupy } = require('./grupy');
const { utworzZnajomych } = require('./znajomi');
const { utworzZaproszenia } = require('./zaproszenia');
const { utworzZgloszenia } = require('./zgloszenia');
const { utworzZalaczniki } = require('./zalaczniki');
const { utworzPubliczne } = require('./publiczne');
const { utworzAdmin } = require('./admin');

const PORT = Number(process.env.PORT) || 8080;
const ADRES_PUBLICZNY = (process.env.ADRES_PUBLICZNY || 'https://kaucjuz.pl').replace(/\/+$/, '');
const DATA_DIR = path.resolve(process.env.DATA_DIR || '/data');
const MAX_ZDJEC_DZIENNIE = Number(process.env.MAX_ZDJEC_DZIENNIE) || 2000;
const MAX_BAJTOW = (Number(process.env.MAX_GB) || 5) * 1024 ** 3;
const PUBLIC_DIR = path.resolve(__dirname, '..', 'public');

const MAX_ZDJECIE = 8 * 1024 * 1024; // 8 MB
const LIMIT_ZDJEC_IP = 40; // na godzinę
const LIMIT_TESTY_IP = 10; // na godzinę
const GODZINA = 60 * 60 * 1000;

const ZDJECIA_DIR = path.join(DATA_DIR, 'zdjecia');
const ZALACZNIKI_DIR = path.join(DATA_DIR, 'zalaczniki');
const TMP_DIR = path.join(DATA_DIR, 'tmp');
const TESTERZY_PLIK = path.join(DATA_DIR, 'testerzy.jsonl');
const APK_DIR = path.join(DATA_DIR, 'apk');

const TYPY = {
  '.html': 'text/html; charset=utf-8',
  '.css': 'text/css; charset=utf-8',
  '.js': 'text/javascript; charset=utf-8',
  '.svg': 'image/svg+xml',
  '.ttf': 'font/ttf',
  '.png': 'image/png',
  '.ico': 'image/x-icon',
  '.txt': 'text/plain; charset=utf-8',
};

// ---------- stan w pamięci ----------
const ipZdjecia = mapaLimitow(); // ip -> [znaczniki czasu]; nigdy nie trafia na dysk
const ipTesty = mapaLimitow();
const testerzy = new Set();
let zajeteBajty = 0;
let dzien = dzisiaj();
let zdjecDzis = 0;
let db = null;
let moduly = [];
let publiczne = null;

function dodajBajty(n) {
  if (typeof n === 'number' && n > 0) {
    zajeteBajty += n;
  }
}

function odejmijBajty(n) {
  if (typeof n === 'number' && n > 0) {
    zajeteBajty = Math.max(0, zajeteBajty - n);
  }
}

function maMiejsce(n) {
  return zajeteBajty + (typeof n === 'number' && n > 0 ? n : 0) <= MAX_BAJTOW;
}

// panel admina działa tylko wtedy, gdy ustawiono właściciela (OWNER_EMAIL)
function czyAdminWlaczony() {
  const e = process.env.OWNER_EMAIL;
  return typeof e === 'string' && e.trim() !== '';
}

// ---------- dane do nauki: walidacja X-Dane i wymiary JPEG ----------
// Zwraca wyłącznie 4 zatwierdzone pola; błędne pomija po cichu. Nic poza nimi nigdy nie jest zapisywane.
function daneZNaglowka(naglowek) {
  if (typeof naglowek !== 'string' || naglowek.length === 0 || naglowek.length > 1400) return null;
  let d;
  try {
    if (!/^[A-Za-z0-9_-]+={0,2}$/.test(naglowek)) return null;
    const bufor = Buffer.from(naglowek, 'base64url');
    if (bufor.length > 1024) return null;
    d = JSON.parse(bufor.toString('utf8'));
  } catch {
    return null;
  }
  if (!d || typeof d !== 'object' || Array.isArray(d)) return null;
  const wynik = {};
  if (typeof d.siec === 'string' && d.siec.length <= 40 && db.prepare('SELECT 1 FROM sieci WHERE id = ?').get(d.siec)) {
    wynik.siec = d.siec;
  }
  if (Number.isInteger(d.kwotaGr) && d.kwotaGr >= 1 && d.kwotaGr <= 50000) wynik.kwotaGr = d.kwotaGr;
  if (czyPoprawnaDataKalendarzowa(d.termin)) wynik.termin = d.termin;
  if (czyPoprawnaDataKalendarzowa(d.dataWydania)) wynik.dataWydania = d.dataWydania;
  return Object.keys(wynik).length ? wynik : null;
}

// szerokość i wysokość z markera SOF; null, gdy nie uda się odczytać
function wymiaryJpeg(b) {
  let i = 2;
  while (i + 9 < b.length) {
    if (b[i] !== 0xff) {
      i += 1;
      continue;
    }
    const m = b[i + 1];
    if (m === 0xff) {
      i += 1;
      continue;
    }
    if (m === 0xd8 || m === 0x01 || (m >= 0xd0 && m <= 0xd7)) {
      i += 2;
      continue;
    }
    const dl = b.readUInt16BE(i + 2);
    if (m >= 0xc0 && m <= 0xcf && m !== 0xc4 && m !== 0xc8 && m !== 0xcc) {
      const wysokosc = b.readUInt16BE(i + 5);
      const szerokosc = b.readUInt16BE(i + 7);
      return szerokosc > 0 && wysokosc > 0 ? { szerokosc, wysokosc } : null;
    }
    if (m === 0xda || dl < 2) return null;
    i += 2 + dl;
  }
  return null;
}

function dzisiaj() {
  return new Date().toISOString().slice(0, 10);
}

// ---------- start: katalogi, liczniki ----------
async function rozmiarKatalogu(dir) {
  let suma = 0;
  let wpisy;
  try {
    wpisy = await fsp.readdir(dir, { withFileTypes: true });
  } catch {
    return { bajty: 0, pliki: 0 };
  }
  let pliki = 0;
  for (const w of wpisy) {
    const p = path.join(dir, w.name);
    if (w.isDirectory()) {
      const r = await rozmiarKatalogu(p);
      suma += r.bajty;
      pliki += r.pliki;
    } else if (w.isFile()) {
      suma += (await fsp.stat(p)).size;
      pliki += 1;
    }
  }
  return { bajty: suma, pliki };
}

async function start() {
  await fsp.mkdir(ZDJECIA_DIR, { recursive: true });
  await fsp.mkdir(ZALACZNIKI_DIR, { recursive: true });
  await fsp.mkdir(TMP_DIR, { recursive: true });
  await fsp.mkdir(APK_DIR, { recursive: true });
  const krypto = utworzKrypto(DATA_DIR);
  db = otworzBaze(DATA_DIR);
  const zalaczniki = utworzZalaczniki({
    db,
    krypto,
    katalog: ZALACZNIKI_DIR,
    tmpDir: TMP_DIR,
    stan: { dodajBajty, odejmijBajty, maMiejsce },
  });
  const konta = utworzKonta({ db, krypto, zalaczniki });
  konta.zapewnijOwnera(process.env.OWNER_EMAIL);
  const bony = utworzBony({ db, krypto, konta });
  const udostepnienia = utworzUdostepnienia({ db, krypto, konta, adresPubliczny: ADRES_PUBLICZNY });
  const grupy = utworzGrupy({ db, krypto, konta, adresPubliczny: ADRES_PUBLICZNY });
  const znajomi = utworzZnajomych({ db, krypto, konta, adresPubliczny: ADRES_PUBLICZNY });
  const zaproszenia = utworzZaproszenia({ db, krypto, konta, grupy, znajomi });
  const zgloszenia = utworzZgloszenia({ db, krypto, konta, zalaczniki });
  publiczne = utworzPubliczne({ db, apkDir: APK_DIR });
  const sieci = utworzSieci({ db });
  const admin = utworzAdmin({
    db,
    krypto,
    konta,
    zalaczniki,
    ownerEmail: process.env.OWNER_EMAIL,
    sciezki: { ZDJECIA_DIR, TESTERZY_PLIK, APK_DIR },
    stan: { testerzy, odejmijBajty },
    produkcja: process.env.NODE_ENV === 'production',
  });
  moduly = [konta, sieci, bony, udostepnienia, znajomi, grupy, zaproszenia, zgloszenia, publiczne];
  if (czyAdminWlaczony()) moduly.push(admin);
  // sprzątanie niedokończonych wysyłek po poprzednim uruchomieniu
  for (const f of await fsp.readdir(TMP_DIR)) await fsp.unlink(path.join(TMP_DIR, f)).catch(() => {});
  zajeteBajty = (await rozmiarKatalogu(ZDJECIA_DIR)).bajty + (await rozmiarKatalogu(ZALACZNIKI_DIR)).bajty;
  zdjecDzis = (await rozmiarKatalogu(path.join(ZDJECIA_DIR, dzien))).pliki;
  try {
    for (const linia of fs.readFileSync(TESTERZY_PLIK, 'utf8').split('\n')) {
      if (!linia.trim()) continue;
      try {
        testerzy.add(JSON.parse(linia).email);
      } catch {
        /* pomiń uszkodzoną linię */
      }
    }
  } catch {
    /* brak pliku – to normalne */
  }
  server.listen(PORT, () => log(`Serwer działa na porcie ${PORT}`));
}

// ---------- zdjęcia ----------
async function obsluzZdjecie(req, res) {
  if (req.method !== 'POST') return blad(res, 405, 'Niedozwolona metoda.');
  const typ = (req.headers['content-type'] || '').split(';')[0].trim().toLowerCase();
  if (typ !== 'image/jpeg') return blad(res, 415, 'Przyjmujemy tylko zdjęcia JPEG.', true);
  if (req.headers['x-zgoda'] !== 'tak') return blad(res, 400, 'Brak zgody na wykorzystanie zdjęcia.', true);

  const deklarowane = Number(req.headers['content-length']);
  if (deklarowane > MAX_ZDJECIE) return blad(res, 413, 'Zdjęcie jest za duże (maksymalnie 8 MB).', true);

  if (limit(ipZdjecia, ipKlienta(req), LIMIT_ZDJEC_IP, GODZINA)) {
    return blad(res, 429, 'Wysłano już dużo zdjęć. Spróbuj ponownie za godzinę.', true);
  }
  if (dzisiaj() !== dzien) {
    dzien = dzisiaj();
    zdjecDzis = 0;
  }
  if (zdjecDzis >= MAX_ZDJEC_DZIENNIE) return blad(res, 429, 'Dzienny limit zdjęć został wyczerpany. Wróć jutro.', true);
  if (zajeteBajty + (deklarowane || 0) > MAX_BAJTOW) return blad(res, 507, 'Brak miejsca na serwerze. Spróbuj później.', true);

  const dane = daneZNaglowka(req.headers['x-dane']);
  const tmp = path.join(TMP_DIR, `${crypto.randomUUID()}.part`);
  let rozmiar = 0;
  let poczatek = Buffer.alloc(0);
  let przerwano = false;
  const plik = fs.createWriteStream(tmp, { flags: 'wx' });

  const sprzatnij = () => fsp.unlink(tmp).catch(() => {});

  req.on('data', (kawalek) => {
    if (przerwano) return;
    rozmiar += kawalek.length;
    if (rozmiar > MAX_ZDJECIE) {
      przerwano = true;
      plik.destroy();
      sprzatnij();
      blad(res, 413, 'Zdjęcie jest za duże (maksymalnie 8 MB).', true);
      res.on('finish', () => req.destroy());
      return;
    }
    if (poczatek.length < 3) poczatek = Buffer.concat([poczatek, kawalek.subarray(0, 3)]);
    if (!plik.write(kawalek)) {
      req.pause();
      plik.once('drain', () => req.resume());
    }
  });
  req.on('aborted', () => {
    przerwano = true;
    plik.destroy();
    sprzatnij();
  });
  req.on('error', () => {
    przerwano = true;
    plik.destroy();
    sprzatnij();
  });
  plik.on('error', () => {
    if (przerwano) return;
    przerwano = true;
    sprzatnij();
    blad(res, 500, 'Nie udało się zapisać zdjęcia.', true);
  });
  req.on('end', () => {
    if (przerwano) return;
    plik.end(async () => {
      try {
        if (rozmiar < 4 || poczatek[0] !== 0xff || poczatek[1] !== 0xd8 || poczatek[2] !== 0xff) {
          await sprzatnij();
          return blad(res, 400, 'To nie wygląda na zdjęcie JPEG.');
        }
        if (zajeteBajty + rozmiar > MAX_BAJTOW) {
          await sprzatnij();
          return blad(res, 507, 'Brak miejsca na serwerze. Spróbuj później.');
        }
        const dzienZdjecia = dzisiaj();
        const idZdjecia = crypto.randomUUID();
        const katalog = path.join(ZDJECIA_DIR, dzienZdjecia);
        await fsp.mkdir(katalog, { recursive: true });
        const wymiary = wymiaryJpeg(await fsp.readFile(tmp));
        await fsp.rename(tmp, path.join(katalog, `${idZdjecia}.jpg`));
        try {
          // wiersz bez identyfikatora konta i adresu IP
          db.prepare(
            `INSERT INTO proby_nauki (id, dzien, dane, szerokosc, wysokosc, status, utworzono)
             VALUES (?, ?, ?, ?, ?, 'nowe', ?)`
          ).run(idZdjecia, dzienZdjecia, dane ? JSON.stringify(dane) : null, wymiary ? wymiary.szerokosc : null, wymiary ? wymiary.wysokosc : null, Date.parse(dzienZdjecia + 'T00:00:00Z')); // czas zaokrąglony do dnia (bez powiązania z kontem)
        } catch (e) {
          log('Błąd zapisu wiersza zdjęcia:', e.code || e.message);
        }
        zajeteBajty += rozmiar;
        zdjecDzis += 1;
        log('Zapisano zdjęcie');
        json(res, 200, { ok: true });
      } catch (e) {
        await sprzatnij();
        log('Błąd zapisu zdjęcia:', e.code || e.message);
        blad(res, 500, 'Nie udało się zapisać zdjęcia.');
      }
    });
  });
}

// ---------- zapis na testy ----------
const REGEX_EMAIL = /^[^\s@<>()[\]\\,;:"]+@[^\s@<>()[\]\\,;:"]+\.[^\s@<>()[\]\\,;:"]{2,}$/;

function apkInfo() {
  try {
    return publiczne ? publiczne.najnowszeApk() : null;
  } catch {
    return null;
  }
}

function obsluzTesty(req, res) {
  if (req.method !== 'POST') return blad(res, 405, 'Niedozwolona metoda.');
  if (limit(ipTesty, ipKlienta(req), LIMIT_TESTY_IP, GODZINA)) {
    return blad(res, 429, 'Zbyt wiele prób. Spróbuj ponownie za godzinę.', true);
  }
  const kawalki = [];
  let rozmiar = 0;
  let przerwano = false;
  req.on('data', (k) => {
    if (przerwano) return;
    rozmiar += k.length;
    if (rozmiar > 2048) {
      przerwano = true;
      blad(res, 413, 'Za dużo danych.', true);
      res.on('finish', () => req.destroy());
      return;
    }
    kawalki.push(k);
  });
  req.on('error', () => {
    przerwano = true;
  });
  req.on('end', () => {
    if (przerwano) return;
    let d;
    try {
      d = JSON.parse(Buffer.concat(kawalki).toString('utf8'));
    } catch {
      return blad(res, 400, 'Niepoprawne dane.');
    }
    if (!d || typeof d !== 'object') return blad(res, 400, 'Niepoprawne dane.');
    // pułapka na boty: udajemy sukces i nic nie zapisujemy
    if (typeof d.strona === 'string' && d.strona.trim() !== '') return json(res, 200, { ok: true, juz: false, apk: apkInfo() });
    const email = typeof d.email === 'string' ? d.email.trim().toLowerCase() : '';
    if (!email || email.length > 254 || !REGEX_EMAIL.test(email)) return blad(res, 400, 'Podaj poprawny adres e-mail.');
    if (testerzy.has(email)) return json(res, 200, { ok: true, juz: true, apk: apkInfo() });
    const linia = JSON.stringify({ email, android: d.android === true, zgoda: true, data: new Date().toISOString() }) + '\n';
    fs.appendFile(TESTERZY_PLIK, linia, (err) => {
      if (err) {
        log('Błąd zapisu listy testów:', err.code);
        return blad(res, 500, 'Nie udało się zapisać. Spróbuj później.');
      }
      testerzy.add(email);
      log('Nowy zapis na testy');
      json(res, 200, { ok: true, juz: false, apk: apkInfo() });
    });
  });
}

// ---------- pliki statyczne ----------
const STRONA_404 = `<!doctype html><html lang="pl"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1"><title>Nie znaleziono – KaucJuż</title><link rel="stylesheet" href="/css/style.css"></head><body><main class="blad404"><h1>Tu nic nie ma</h1><p>Strony, której szukasz, nie znaleźliśmy.</p><a class="btn" href="/">Wróć na stronę główną</a></main></body></html>`;

function nieZnaleziono(res, head) {
  wyslij(res, 404, head ? '' : STRONA_404, 'text/html; charset=utf-8', { 'Cache-Control': 'no-cache' });
}

async function obsluzStatyczny(req, res, sciezka) {
  const head = req.method === 'HEAD';
  if (req.method !== 'GET' && !head) return blad(res, 405, 'Niedozwolona metoda.');
  let rel;
  try {
    rel = decodeURIComponent(sciezka);
  } catch {
    return nieZnaleziono(res, head);
  }
  if (rel.includes('\0')) return nieZnaleziono(res, head);
  if (rel.endsWith('/')) rel += 'index.html';
  const pelna = path.resolve(PUBLIC_DIR, '.' + path.sep + rel);
  if (pelna !== PUBLIC_DIR && !pelna.startsWith(PUBLIC_DIR + path.sep)) return nieZnaleziono(res, head);
  const typ = TYPY[path.extname(pelna).toLowerCase()];
  if (!typ) return nieZnaleziono(res, head);
  let st;
  try {
    st = await fsp.stat(pelna);
  } catch {
    return nieZnaleziono(res, head);
  }
  if (!st.isFile()) return nieZnaleziono(res, head);
  const etag = `"${st.size.toString(16)}-${Math.floor(st.mtimeMs).toString(16)}"`;
  const czcionka = typ.startsWith('font/');
  const cache = czcionka ? 'public, max-age=2592000' : 'no-cache';
  const naglowkiExtra = {};
  if (sciezka.startsWith('/admin/') || sciezka === '/admin') {
    naglowkiExtra['X-Robots-Tag'] = 'noindex, nofollow';
  }
  const inm = req.headers['if-none-match'];
  if (inm && (inm === '*' || inm.split(',').some((e) => e.trim().replace(/^W\//, '') === etag))) {
    res.writeHead(304, { ...NAGLOWKI, ETag: etag, 'Cache-Control': cache, ...naglowkiExtra });
    return res.end();
  }
  res.writeHead(200, {
    ...NAGLOWKI,
    'Content-Type': typ,
    'Content-Length': st.size,
    ETag: etag,
    'Cache-Control': cache,
    ...naglowkiExtra,
  });
  if (head) return res.end();
  const strumien = fs.createReadStream(pelna);
  strumien.on('error', () => res.destroy());
  strumien.pipe(res);
}

// ---------- strona odbiorcy udostępnienia (/u/<token>) ----------
async function obsluzOdbiorce(req, res, plik = 'u.html') {
  const head = req.method === 'HEAD';
  if (req.method !== 'GET' && !head) return blad(res, 405, 'Niedozwolona metoda.');
  const pelna = path.resolve(PUBLIC_DIR, plik);
  let st;
  try {
    st = await fsp.stat(pelna);
  } catch {
    return nieZnaleziono(res, head);
  }
  if (!st.isFile()) return nieZnaleziono(res, head);
  const etag = `"${st.size.toString(16)}-${Math.floor(st.mtimeMs).toString(16)}"`;
  const cache = 'no-cache';
  const naglowkiExtra = {
    'Referrer-Policy': 'no-referrer',
    'X-Robots-Tag': 'noindex, nofollow',
  };
  const inm = req.headers['if-none-match'];
  if (inm && (inm === '*' || inm.split(',').some((e) => e.trim().replace(/^W\//, '') === etag))) {
    res.writeHead(304, { ...NAGLOWKI, ETag: etag, 'Cache-Control': cache, ...naglowkiExtra });
    return res.end();
  }
  res.writeHead(200, {
    ...NAGLOWKI,
    'Content-Type': 'text/html; charset=utf-8',
    'Content-Length': st.size,
    ETag: etag,
    'Cache-Control': cache,
    ...naglowkiExtra,
  });
  if (head) return res.end();
  const strumien = fs.createReadStream(pelna);
  strumien.on('error', () => res.destroy());
  strumien.pipe(res);
}

// ---------- Digital Asset Links (App Links dla aplikacji Android) ----------
function odciskiCertyfikatu() {
  return (process.env.ANDROID_CERT_SHA256 || '')
    .split(',')
    .map((x) => x.trim().toUpperCase())
    .map((x) => (/^[0-9A-F]{64}$/.test(x) ? x.match(/../g).join(':') : x))
    .filter((x) => /^([0-9A-F]{2}:){31}[0-9A-F]{2}$/.test(x));
}

function obsluzAssetLinks(req, res) {
  const head = req.method === 'HEAD';
  if (req.method !== 'GET' && !head) return blad(res, 405, 'Niedozwolona metoda.');
  const odciski = odciskiCertyfikatu();
  const tresc = odciski.length
    ? [
        {
          relation: ['delegate_permission/common.handle_all_urls'],
          target: { namespace: 'android_app', package_name: 'pl.kaucjuz.app', sha256_cert_fingerprints: odciski },
        },
      ]
    : [];
  wyslij(res, 200, head ? '' : JSON.stringify(tresc), 'application/json; charset=utf-8', { 'Cache-Control': 'public, max-age=3600' });
}

// ---------- API v1 ----------
async function obsluzApi(req, res, sciezka) {
  try {
    for (const modul of moduly) {
      if (await modul.obsluz(req, res, sciezka)) return;
    }
    bladApi(res, 404, 'NIE_ZNALEZIONO', 'Nie znaleziono.');
  } catch (e) {
    if (res.headersSent) return void res.destroy();
    if (e && (e.status === 400 || e.status === 413)) {
      const zamknij = e.status === 413;
      bladApi(res, e.status, 'NIEPOPRAWNE_DANE', e.message, zamknij);
      if (zamknij) res.on('finish', () => req.destroy());
      return;
    }
    log('Błąd obsługi żądania:', (e && (e.code || e.message)) || 'nieznany');
    bladApi(res, 500, 'BLAD_SERWERA', 'Wystąpił błąd serwera.');
  }
}

// ---------- serwer ----------
const server = http.createServer((req, res) => {
  const sciezka = (req.url || '/').split('?')[0];
  if (sciezka === '/healthz') return wyslij(res, 200, 'ok', 'text/plain; charset=utf-8', { 'Cache-Control': 'no-store' });
  if (sciezka === '/api/zdjecia') return void obsluzZdjecie(req, res);
  if (sciezka === '/api/testy') return obsluzTesty(req, res);
  if (sciezka.startsWith('/api/v1/')) return void obsluzApi(req, res, sciezka);
  if (sciezka.startsWith('/api/')) return blad(res, 404, 'Nie znaleziono.');
  if (/^\/u\/[A-Za-z0-9_-]{16,64}$/.test(sciezka)) return void obsluzOdbiorce(req, res);
  if (/^\/dodaj\/[A-Za-z0-9_-]{16,64}\/[0-9a-fA-F-]{36}$/.test(sciezka) || /^\/[gz]\/[A-Za-z0-9]{4,12}$/.test(sciezka)) {
    return void obsluzOdbiorce(req, res, 'otworz.html');
  }
  if (sciezka === '/regulamin') return void obsluzStatyczny(req, res, '/regulamin.html');
  if (sciezka === '/.well-known/assetlinks.json') return obsluzAssetLinks(req, res);
  if (sciezka === '/admin' || sciezka.startsWith('/admin/')) {
    if (!czyAdminWlaczony()) return nieZnaleziono(res, req.method === 'HEAD');
    const sciezkaAdmin = (sciezka === '/admin' || sciezka === '/admin/') ? '/admin/index.html' : sciezka;
    return void obsluzStatyczny(req, res, sciezkaAdmin);
  }
  void obsluzStatyczny(req, res, sciezka);
});
// 10 min: wgrywanie APK (do 200 MB) przez panel admina trwa dłużej niż minutę; nagłówki nadal muszą dojść w 15 s
server.requestTimeout = 10 * 60 * 1000;
server.headersTimeout = 15 * 1000;

function zamknij() {
  log('Zamykanie serwera');
  const zamknijBaze = () => {
    try {
      if (db) db.close();
    } catch {
      /* ignoruj */
    }
  };
  server.close(() => {
    zamknijBaze();
    process.exit(0);
  });
  server.closeIdleConnections();
  setTimeout(() => {
    zamknijBaze();
    process.exit(0);
  }, 5000).unref();
}
process.on('SIGTERM', zamknij);
process.on('SIGINT', zamknij);

start().catch((e) => {
  console.error('Nie udało się uruchomić serwera:', e);
  process.exit(1);
});
