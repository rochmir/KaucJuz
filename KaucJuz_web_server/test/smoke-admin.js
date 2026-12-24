'use strict';
// Test dymny panelu admina 0.3: uruchamia serwer na losowym porcie z tymczasowym DATA_DIR.
// Uruchomienie: node test/smoke-admin.js (Node 22, bez zależności).

const assert = require('node:assert/strict');
const { spawn } = require('node:child_process');
const crypto = require('node:crypto');
const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const zlib = require('node:zlib');
const { DatabaseSync } = require('node:sqlite');

// binarka serwera Rust (cargo build --release); inną wskaż zmienną KAUCJUZ_SERWER
const SERWER = process.env.KAUCJUZ_SERWER || require('node:path').join(__dirname, '..', 'target', 'release', 'kaucjuz-web');
const PORT = 20000 + Math.floor(Math.random() * 20000);
const BAZA = `http://127.0.0.1:${PORT}`;
const DATA_DIR = fs.mkdtempSync(path.join(os.tmpdir(), 'kaucjuz-smoke-admin-'));
const OWNER_EMAIL = 'wlasciciel@example.com';
const HASLO = 'haslo12345';
const TYP_APK = 'application/vnd.android.package-archive';

let proces;
let wykonane = 0;
let logiSerwera = '';

function krok(opis) {
  wykonane += 1;
  console.log(`ok ${wykonane} - ${opis}`);
}

async function zapytaj(metoda, sciezka, { token, body, naglowki, surowe, cookie, csrf } = {}) {
  const h = { ...(naglowki || {}) };
  if (token) h.Authorization = `Bearer ${token}`;
  if (cookie) h.Cookie = cookie;
  if (csrf) h['X-Admin-CSRF'] = csrf;
  let tresc;
  if (body !== undefined) {
    if (Buffer.isBuffer(body)) tresc = body;
    else {
      tresc = JSON.stringify(body);
      h['Content-Type'] = 'application/json';
    }
  }
  const r = await fetch(BAZA + sciezka, { method: metoda, headers: h, body: tresc });
  if (surowe) {
    const bufor = Buffer.from(await r.arrayBuffer());
    return { status: r.status, bufor, naglowki: r.headers };
  }
  const t = await r.text();
  let j = null;
  try {
    j = JSON.parse(t);
  } catch {
    /* nie JSON */
  }
  return { status: r.status, json: j, tekst: t, naglowki: r.headers };
}

// sesja panelu: zapamiętuje ciasteczko i token CSRF
function panel(cookie, csrf) {
  const wywolaj = (metoda, sciezka, opcje = {}) => zapytaj(metoda, '/api/v1/admin' + sciezka, { cookie, csrf, ...opcje });
  return { cookie, csrf, zapytaj: wywolaj };
}

async function zalogujPanel(email, haslo = HASLO) {
  const r = await zapytaj('POST', '/api/v1/admin/logowanie', { body: { email, haslo } });
  if (r.status !== 200) return { r };
  const cookie = r.naglowki.getSetCookie()[0].split(';')[0];
  return { r, ...panel(cookie, r.json.csrf) };
}

async function zarejestruj(email, imie, nazwisko) {
  const r = await zapytaj('POST', '/api/v1/auth/rejestracja', {
    body: { email, haslo: HASLO, imie, nazwisko, plec: 'N', dataUrodzenia: '1990-05-10' },
  });
  assert.equal(r.status, 201, r.tekst);
  return { token: r.json.token, u: r.json.uzytkownik };
}

async function czekajNaSerwer() {
  for (let i = 0; i < 100; i++) {
    try {
      const r = await fetch(BAZA + '/healthz');
      if (r.ok) return;
    } catch {
      /* jeszcze nie działa */
    }
    await new Promise((r) => setTimeout(r, 100));
  }
  throw new Error('Serwer nie wystartował');
}

function minimalnyJpeg(szer, wys) {
  const app0 = Buffer.from([0xff, 0xe0, 0x00, 0x10, 0x4a, 0x46, 0x49, 0x46, 0, 1, 1, 0, 0, 1, 0, 1, 0, 0]);
  const sof = Buffer.alloc(19);
  sof.writeUInt16BE(0xffc0, 0);
  sof.writeUInt16BE(17, 2);
  sof[4] = 8;
  sof.writeUInt16BE(wys, 5);
  sof.writeUInt16BE(szer, 7);
  sof[9] = 3;
  return Buffer.concat([Buffer.from([0xff, 0xd8]), app0, sof, Buffer.from([0xff, 0xd9])]);
}

function dane64(obj) {
  return Buffer.from(JSON.stringify(obj)).toString('base64url');
}

// prosty parser ZIP (z katalogu centralnego); sprawdza też CRC-32 każdego wpisu
function rozpakuj(bufor) {
  const eocd = bufor.lastIndexOf(Buffer.from([0x50, 0x4b, 0x05, 0x06]));
  assert.ok(eocd >= 0, 'brak EOCD');
  const liczba = bufor.readUInt16LE(eocd + 10);
  let poz = bufor.readUInt32LE(eocd + 16);
  const wpisy = {};
  for (let i = 0; i < liczba; i++) {
    assert.equal(bufor.readUInt32LE(poz), 0x02014b50);
    const metoda = bufor.readUInt16LE(poz + 10);
    const crc = bufor.readUInt32LE(poz + 16);
    const rozmiar = bufor.readUInt32LE(poz + 24);
    const dl = bufor.readUInt16LE(poz + 28);
    const ex = bufor.readUInt16LE(poz + 30);
    const kom = bufor.readUInt16LE(poz + 32);
    const offset = bufor.readUInt32LE(poz + 42);
    const nazwa = bufor.subarray(poz + 46, poz + 46 + dl).toString('utf8');
    assert.equal(metoda, 0, 'oczekiwano STORE');
    assert.equal(bufor.readUInt32LE(offset), 0x04034b50);
    const start = offset + 30 + bufor.readUInt16LE(offset + 26) + bufor.readUInt16LE(offset + 28);
    const dane = bufor.subarray(start, start + rozmiar);
    assert.equal(zlib.crc32(dane) >>> 0, crc, `zły CRC: ${nazwa}`);
    wpisy[nazwa] = dane;
    poz += 46 + dl + ex + kom;
  }
  return wpisy;
}

async function testy() {
  const wl = await zarejestruj(OWNER_EMAIL, 'Wlodzimierz', 'Wlasciciel');
  const ania = await zarejestruj('ania@example.com', 'Ania', 'Kowalska');
  const bartek = await zarejestruj('bartek@example.com', 'Bartek', 'Nowak');
  const baza = new DatabaseSync(path.join(DATA_DIR, 'kaucjuz.db'));

  // ---------- logowanie ----------
  let r = await zapytaj('GET', '/api/v1/admin/pulpit');
  assert.equal(r.status, 401);
  assert.equal(r.naglowki.get('x-robots-tag'), 'noindex, nofollow');
  const zwykly = await zalogujPanel('ania@example.com');
  assert.equal(zwykly.r.status, 401);
  assert.equal(zwykly.r.json.kod, 'ZLE_DANE_LOGOWANIA');
  const zleHaslo = await zalogujPanel(OWNER_EMAIL, 'zle-haslo-123');
  assert.equal(zleHaslo.r.status, 401);
  assert.equal(zleHaslo.r.json.blad, zwykly.r.json.blad, 'ten sam komunikat dla złych danych i zwykłego użytkownika');
  const wlasciciel = await zalogujPanel(OWNER_EMAIL);
  assert.equal(wlasciciel.r.status, 200, wlasciciel.r.tekst);
  assert.equal(wlasciciel.r.json.ja.ranga, 'owner');
  assert.equal(wlasciciel.r.json.ja.emailMaska, 'w***@example.com');
  assert.ok(wlasciciel.csrf);
  r = await wlasciciel.zapytaj('GET', '/sesja');
  assert.equal(r.status, 200);
  assert.equal(r.json.ja.id, wl.u.id);
  krok('logowanie kontem aplikacji: owner tak, zwykły użytkownik i złe hasło 401');

  // CSRF
  r = await zapytaj('POST', '/api/v1/admin/regulamin', { cookie: wlasciciel.cookie, body: { md: '# x' } });
  assert.equal(r.status, 403);
  krok('CSRF: POST bez nagłówka X-Admin-CSRF odrzucony');

  // ---------- pulpit ----------
  r = await wlasciciel.zapytaj('GET', '/pulpit');
  assert.equal(r.status, 200);
  assert.deepEqual(r.json.rangi, { user: 2, admin: 0, owner: 1 });
  assert.deepEqual(Object.keys(r.json.zgloszenia).sort(), ['nowe', 'odrzucone', 'przyjete', 'zrobione']);
  assert.deepEqual(Object.keys(r.json.proby).sort(), ['nowe', 'odrzucone', 'zweryfikowane']);
  assert.equal(r.json.wersja, null);
  assert.equal(typeof r.json.znajomi.pary, 'number');
  assert.equal(typeof r.json.grupy.liczba, 'number');
  krok('pulpit: rangi, zgłoszenia, próby, znajomi, grupy, wersja');

  // ---------- rangi ----------
  r = await wlasciciel.zapytaj('GET', '/uzytkownicy');
  assert.equal(r.json.razem, 3);
  assert.equal(r.json.uzytkownicy.find((u) => u.id === ania.u.id).ranga, 'user');
  r = await wlasciciel.zapytaj('POST', `/uzytkownicy/${wl.u.id}/ranga`, { body: { ranga: 'user' } });
  assert.equal(r.status, 403, 'owner nie zmienia własnej rangi');
  r = await wlasciciel.zapytaj('POST', `/uzytkownicy/${ania.u.id}/ranga`, { body: { ranga: 'owner' } });
  assert.equal(r.status, 400);
  r = await wlasciciel.zapytaj('POST', `/uzytkownicy/${ania.u.id}/ranga`, { body: { ranga: 'admin' } });
  assert.equal(r.status, 200, r.tekst);
  r = await wlasciciel.zapytaj('POST', `/uzytkownicy/${bartek.u.id}/ranga`, { body: { ranga: 'admin' } });
  assert.equal(r.status, 200);
  const adminAnia = await zalogujPanel('ania@example.com');
  assert.equal(adminAnia.r.status, 200, adminAnia.r.tekst);
  assert.equal(adminAnia.r.json.ja.ranga, 'admin');
  const adminBartek = await zalogujPanel('bartek@example.com');
  assert.equal(adminBartek.r.status, 200);
  // admin nie zmienia rang
  r = await adminAnia.zapytaj('POST', `/uzytkownicy/${bartek.u.id}/ranga`, { body: { ranga: 'user' } });
  assert.equal(r.status, 403);
  // admin nie blokuje ani nie usuwa admina ani ownera
  r = await adminAnia.zapytaj('POST', `/uzytkownicy/${bartek.u.id}/blokada`, { body: { zablokowany: true } });
  assert.equal(r.status, 403);
  r = await adminAnia.zapytaj('POST', `/uzytkownicy/${wl.u.id}/blokada`, { body: { zablokowany: true } });
  assert.equal(r.status, 403);
  r = await adminAnia.zapytaj('DELETE', `/uzytkownicy/${bartek.u.id}`);
  assert.equal(r.status, 403);
  // limit prób logowania (5 na 15 min): to jest szósta
  const szosta = await zalogujPanel(OWNER_EMAIL);
  assert.equal(szosta.r.status, 429);
  krok('rangi: nadaje tylko owner; admin nie zmienia rang, nie blokuje ani nie usuwa admina/ownera; limit logowań');

  // ---------- filtry użytkowników ----------
  r = await wlasciciel.zapytaj('GET', '/uzytkownicy?ranga=admin');
  assert.equal(r.json.razem, 2);
  r = await wlasciciel.zapytaj('GET', '/uzytkownicy?ranga=owner');
  assert.equal(r.json.razem, 1);
  assert.equal(r.json.uzytkownicy[0].emailMaska, 'w***@example.com');
  r = await wlasciciel.zapytaj('GET', '/uzytkownicy?aktywny=7');
  assert.equal(r.json.razem, 3);
  r = await wlasciciel.zapytaj('GET', '/uzytkownicy?zablokowany=1');
  assert.equal(r.json.razem, 0);
  const dzis = new Date().toISOString().slice(0, 10);
  r = await wlasciciel.zapytaj('GET', `/uzytkownicy?od=${dzis}&do=${dzis}`);
  assert.ok(r.json.razem >= 1);
  r = await wlasciciel.zapytaj('GET', '/uzytkownicy?od=2000-01-01&do=2000-01-02');
  assert.equal(r.json.razem, 0);
  r = await wlasciciel.zapytaj('GET', '/uzytkownicy?szukaj=bartek@example.com');
  assert.equal(r.json.razem, 1);
  assert.equal(r.json.uzytkownicy[0].id, bartek.u.id);
  r = await wlasciciel.zapytaj('GET', '/uzytkownicy?ranga=superadmin');
  assert.equal(r.status, 400);
  r = await wlasciciel.zapytaj('GET', '/uzytkownicy?od=jutro');
  assert.equal(r.status, 400);
  krok('użytkownicy: filtry ranga, zablokowany, aktywny, od/do, szukaj');

  // ---------- sieci ----------
  r = await wlasciciel.zapytaj('GET', '/sieci?aktywna=1');
  assert.equal(r.status, 200);
  assert.ok(r.json.sieci.length > 0 && typeof r.json.sieci[0].bonow === 'number');
  assert.ok(r.json.razem >= r.json.sieci.length && r.json.strona === 1);
  const siecId = r.json.sieci[0].id;
  r = await wlasciciel.zapytaj('GET', '/sieci?szukaj=' + encodeURIComponent(siecId));
  assert.ok(r.json.sieci.some((s) => s.id === siecId));
  krok('sieci: filtry i pole bonow');

  // ---------- zgłoszenia ----------
  r = await zapytaj('POST', '/api/v1/zgloszenia', { token: ania.token, body: { typ: 'blad', tresc: 'Aplikacja zawiesza się przy skanowaniu', wersjaApp: '0.3.0' } });
  assert.equal(r.status, 201, r.tekst);
  const zgId = r.json.zgloszenie.id;
  const surowe = baza.prepare('SELECT tresc_szyfr FROM zgloszenia WHERE id = ?').get(zgId);
  assert.ok(!Buffer.from(surowe.tresc_szyfr).toString('utf8').includes('zawiesza'), 'treść zgłoszenia musi być zaszyfrowana');
  r = await adminAnia.zapytaj('GET', '/zgloszenia?status=nowe&typ=blad');
  assert.equal(r.json.razem, 1);
  assert.equal(r.json.zgloszenia[0].tresc, 'Aplikacja zawiesza się przy skanowaniu');
  assert.equal(r.json.zgloszenia[0].uzytkownik, 'a***@example.com');
  assert.equal(r.json.zgloszenia[0].notatka, null);
  r = await adminAnia.zapytaj('GET', '/zgloszenia?szukaj=ZAWIESZA');
  assert.equal(r.json.razem, 1);
  r = await adminAnia.zapytaj('GET', '/zgloszenia?szukaj=nic-takiego');
  assert.equal(r.json.razem, 0);
  r = await adminAnia.zapytaj('PUT', `/zgloszenia/${zgId}`, { body: { status: 'nieznany' } });
  assert.equal(r.status, 400);
  r = await adminAnia.zapytaj('PUT', `/zgloszenia/${zgId}`, { body: { status: 'przyjete', notatka: 'do sprawdzenia', odpowiedz: 'Dziękujemy, poprawimy.' } });
  assert.equal(r.status, 200, r.tekst);
  assert.equal(r.json.zgloszenie.status, 'przyjete');
  assert.equal(r.json.zgloszenie.notatka, 'do sprawdzenia');
  r = await adminAnia.zapytaj('GET', '/zgloszenia?status=przyjete');
  assert.equal(r.json.razem, 1);
  assert.equal(r.json.zgloszenia[0].odpowiedz, 'Dziękujemy, poprawimy.');
  r = await zapytaj('GET', '/api/v1/zgloszenia', { token: ania.token });
  assert.equal(r.json.zgloszenia[0].odpowiedz, 'Dziękujemy, poprawimy.');
  r = await adminAnia.zapytaj('PUT', '/zgloszenia/nie-ma-takiego', { body: { status: 'zrobione' } });
  assert.equal(r.status, 404);
  krok('zgłoszenia: lista z filtrami, szyfrowanie, PUT, odpowiedź widoczna dla użytkownika');

  // ---------- regulamin ----------
  r = await adminAnia.zapytaj('GET', '/regulamin');
  assert.equal(r.json.aktualny.wersja, 1);
  r = await adminAnia.zapytaj('POST', '/regulamin', { body: { md: '   ' } });
  assert.equal(r.status, 400);
  r = await adminAnia.zapytaj('POST', '/regulamin', { body: { md: 'a'.repeat(100 * 1024 + 1) } });
  assert.equal(r.status, 400);
  r = await adminAnia.zapytaj('POST', '/regulamin', { body: { md: '# Regulamin v2\n\nNowa treść.' } });
  assert.equal(r.status, 201, r.tekst);
  assert.equal(r.json.wersja, 2);
  r = await adminAnia.zapytaj('GET', '/regulamin');
  assert.equal(r.json.aktualny.wersja, 2);
  assert.deepEqual(r.json.historia.map((h) => h.wersja), [2, 1]);
  r = await adminAnia.zapytaj('GET', '/regulamin/1');
  assert.equal(r.status, 200);
  r = await adminAnia.zapytaj('GET', '/regulamin/9');
  assert.equal(r.status, 404);
  r = await zapytaj('GET', '/api/v1/regulamin');
  assert.equal(r.json.wersja, 2);
  assert.ok(r.json.md.startsWith('# Regulamin v2'));
  krok('regulamin: walidacja, wersja 2, historia, strona publiczna');

  // ---------- wydania (APK) ----------
  const apk = Buffer.concat([Buffer.from([0x50, 0x4b, 0x03, 0x04]), crypto.randomBytes(5000)]);
  const sciezkaApk = (kod, nazwa = '1.2.3') => `/wydania?nazwa=${nazwa}&kod=${kod}&krytyczna=1&notatki=${encodeURIComponent('Poprawki')}`;
  r = await adminAnia.zapytaj('POST', sciezkaApk(5), { body: apk, naglowki: { 'Content-Type': TYP_APK } });
  assert.equal(r.status, 201, r.tekst);
  assert.equal(r.json.wydanie.sha256, crypto.createHash('sha256').update(apk).digest('hex'));
  assert.equal(r.json.wydanie.rozmiar, apk.length);
  assert.equal(r.json.wydanie.krytyczna, true);
  const wydanieId = r.json.wydanie.id;
  r = await adminAnia.zapytaj('POST', sciezkaApk(5), { body: apk, naglowki: { 'Content-Type': TYP_APK } });
  assert.equal(r.status, 400, 'kod musi być większy od dotychczasowego');
  r = await adminAnia.zapytaj('POST', sciezkaApk(6), { body: Buffer.from('to nie jest apk'), naglowki: { 'Content-Type': TYP_APK } });
  assert.equal(r.status, 400, 'zły nagłówek pliku');
  r = await adminAnia.zapytaj('POST', sciezkaApk(7, 'zla nazwa!'), { body: apk, naglowki: { 'Content-Type': TYP_APK } });
  assert.equal(r.status, 400);
  r = await adminAnia.zapytaj('POST', sciezkaApk(7), { body: apk });
  assert.equal(r.status, 415);
  assert.deepEqual(fs.readdirSync(path.join(DATA_DIR, 'apk')).filter((f) => !f.endsWith('.apk')), [], 'brak śmieci po nieudanych wgraniach');
  r = await adminAnia.zapytaj('GET', '/wydania');
  assert.equal(r.json.wydania.length, 1);
  assert.equal(r.json.wydania[0].najnowsze, true);
  // pobranie z panelu, także z Range
  r = await adminAnia.zapytaj('GET', `/wydania/${wydanieId}/apk`, { surowe: true });
  assert.equal(r.status, 200);
  assert.ok(r.bufor.equals(apk));
  assert.match(r.naglowki.get('content-disposition'), /KaucJuz-1\.2\.3\.apk/);
  r = await adminAnia.zapytaj('GET', `/wydania/${wydanieId}/apk`, { surowe: true, naglowki: { Range: 'bytes=10-19' } });
  assert.equal(r.status, 206);
  assert.ok(r.bufor.equals(apk.subarray(10, 20)));
  assert.equal(r.naglowki.get('content-range'), `bytes 10-19/${apk.length}`);
  r = await adminAnia.zapytaj('GET', `/wydania/${wydanieId}/apk`, { surowe: true, naglowki: { Range: 'bytes=-4' } });
  assert.equal(r.status, 206);
  assert.ok(r.bufor.equals(apk.subarray(apk.length - 4)));
  r = await adminAnia.zapytaj('GET', `/wydania/${wydanieId}/apk`, { surowe: true, naglowki: { Range: 'bytes=999999-' } });
  assert.equal(r.status, 416);
  // strona publiczna
  r = await zapytaj('GET', '/api/v1/wersja');
  assert.equal(r.status, 200, r.tekst);
  assert.equal(r.json.najnowsza.kod, 5);
  assert.equal(r.json.najnowsza.nazwa, '1.2.3');
  assert.equal(r.json.najnowsza.krytyczna, true);
  r = await zapytaj('GET', '/api/v1/wersja/apk', { surowe: true });
  assert.equal(r.status, 200);
  assert.ok(r.bufor.equals(apk));
  r = await wlasciciel.zapytaj('GET', '/pulpit');
  assert.deepEqual(r.json.wersja, { kod: 5, nazwa: '1.2.3' });
  // usuwanie tylko przez ownera
  r = await adminAnia.zapytaj('DELETE', `/wydania/${wydanieId}`);
  assert.equal(r.status, 403);
  r = await wlasciciel.zapytaj('DELETE', `/wydania/${wydanieId}`);
  assert.equal(r.status, 200);
  assert.deepEqual(fs.readdirSync(path.join(DATA_DIR, 'apk')), []);
  r = await zapytaj('GET', '/api/v1/wersja');
  assert.equal(r.json.najnowsza, null);
  krok('wydania: upload strumieniowy z SHA-256, walidacje, Range, strona publiczna, DELETE tylko owner');

  // ---------- próby nauki ----------
  const jpeg = minimalnyJpeg(60, 40);
  const naglJpeg = { 'Content-Type': 'image/jpeg', 'X-Zgoda': 'tak' };
  r = await zapytaj('POST', '/api/zdjecia', { body: jpeg, naglowki: { ...naglJpeg, 'X-Dane': dane64({ siec: siecId, kwotaGr: 600, termin: '2026-12-31', dataWydania: '2026-11-01' }) } });
  assert.equal(r.status, 200, r.tekst);
  // zdjęcie sprzed 0.3: plik bez wiersza w tabeli
  const starySid = crypto.randomUUID();
  const katStary = path.join(DATA_DIR, 'zdjecia', '2026-01-15');
  fs.mkdirSync(katStary, { recursive: true });
  fs.writeFileSync(path.join(katStary, `${starySid}.jpg`), minimalnyJpeg(100, 50));

  r = await wlasciciel.zapytaj('GET', '/proby');
  assert.equal(r.status, 200, r.tekst);
  assert.equal(r.json.razem, 2);
  const nowa = r.json.proby.find((p) => p.id !== starySid);
  const stara = r.json.proby.find((p) => p.id === starySid);
  assert.ok(nowa && stara, 'dopisane zdjęcie z dysku');
  assert.equal(stara.dzien, '2026-01-15');
  assert.equal(stara.szerokosc, 100);
  assert.equal(stara.wysokosc, 50);
  assert.equal(stara.status, 'nowe');
  assert.deepEqual(nowa.dane, { siec: siecId, kwotaGr: 600, termin: '2026-12-31', dataWydania: '2026-11-01' });
  assert.equal(nowa.szerokosc, 60);
  r = await wlasciciel.zapytaj('GET', `/proby/${nowa.id}/zdjecie`, { surowe: true });
  assert.equal(r.status, 200);
  assert.ok(r.bufor.equals(jpeg));
  r = await wlasciciel.zapytaj('GET', `/proby?siec=${siecId}`);
  assert.equal(r.json.razem, 1);
  r = await wlasciciel.zapytaj('GET', '/proby?status=zweryfikowane');
  assert.equal(r.json.razem, 0);
  r = await wlasciciel.zapytaj('GET', '/proby?status=cokolwiek');
  assert.equal(r.status, 400);

  // walidacja PUT
  const ramka = { pole: 'kwota', x: 0.1, y: 0.2, w: 0.3, h: 0.1 };
  const zleBody = [
    { dane: { siec: 'nie_ma_takiej_sieci' } },
    { dane: { kwotaGr: 0 } },
    { dane: { kwotaGr: 50001 } },
    { dane: { kwotaGr: 12.5 } },
    { dane: { termin: '2026-02-30' } },
    { pola: [{ ...ramka, pole: 'cena' }] },
    { pola: [{ ...ramka, x: 0.8 }] },
    { pola: [{ ...ramka, y: -0.1 }] },
    { pola: Array.from({ length: 21 }, () => ramka) },
    { dane: { puszki: -1 } },
    { dane: { puszki: 1001 } },
    { dane: { puszki: 1.5 } },
    { dane: { butelki: '5' } },
    { dane: { opakowaniaInne: 1001 } },
    { pola: [{ ...ramka, pole: 'puszki' }] },
    { dane: { adres: 'a'.repeat(201) } },
    { dane: { tylkoPlacowka: 'tak' } },
    { dane: { dniWaznosci: 0 } },
    { dane: { dniWaznosci: 731 } },
    { status: 'zatwierdzone' },
  ];
  for (const b of zleBody) {
    r = await wlasciciel.zapytaj('PUT', `/proby/${nowa.id}`, { body: b });
    assert.equal(r.status, 400, JSON.stringify(b));
  }
  // termin z dni ważności liczy serwer: przez koniec roku, z nadpisaniem przysłanego
  r = await wlasciciel.zapytaj('PUT', `/proby/${nowa.id}`, { body: { dane: { dataWydania: '2026-12-15', dniWaznosci: 30, termin: '2026-01-01' } } });
  assert.equal(r.status, 200, r.tekst);
  assert.deepEqual(r.json.proba.dane, { dataWydania: '2026-12-15', dniWaznosci: 30, termin: '2027-01-14' });
  r = await wlasciciel.zapytaj('PUT', `/proby/${nowa.id}`, { body: { dane: { dniWaznosci: 30, termin: '2026-12-31', adres: '   ' } } });
  assert.equal(r.status, 200, r.tekst);
  assert.deepEqual(r.json.proba.dane, { dniWaznosci: 30 }, 'bez daty wydania nie ma terminu, pusty adres pominięty');
  const daneNowe = { puszki: 0, butelki: 12, opakowaniaInne: 3, adres: 'ul. Łąkowa 5, Łódź', tylkoPlacowka: false, dniWaznosci: 60 };
  r = await wlasciciel.zapytaj('PUT', `/proby/${nowa.id}`, {
    body: {
      dane: { siec: siecId, kwotaGr: 650, dataWydania: '2026-11-01', ...daneNowe, adres: `  ${daneNowe.adres}  ` },
      pola: [
        { pole: 'siec', x: 0.1, y: 0.1, w: 0.2, h: 0.1 },
        { pole: 'kwota', x: 0.5, y: 0.5, w: 0.5, h: 0.5 },
        { pole: 'kod', x: 0, y: 0.8, w: 1, h: 0.2 },
        ...['termin', 'opakowania', 'adres', 'tylkoPlacowka'].map((pole) => ({ ...ramka, pole })),
      ],
      status: 'zweryfikowane',
    },
  });
  assert.equal(r.status, 200, r.tekst);
  assert.equal(r.json.proba.status, 'zweryfikowane');
  assert.deepEqual(r.json.proba.dane, { siec: siecId, kwotaGr: 650, dataWydania: '2026-11-01', termin: '2026-12-31', ...daneNowe });
  assert.ok(r.json.proba.zweryfikowano > 0);
  // druga próba: zweryfikowana, ale bez ramek – nie trafi do eksportu
  r = await wlasciciel.zapytaj('PUT', `/proby/${stara.id}`, { body: { status: 'zweryfikowane' } });
  assert.equal(r.status, 200);

  // eksport ZIP
  r = await wlasciciel.zapytaj('GET', '/proby/eksport.zip?status=zweryfikowane', { surowe: true });
  assert.equal(r.status, 200);
  assert.equal(r.naglowki.get('content-type'), 'application/zip');
  const zip = rozpakuj(r.bufor);
  assert.deepEqual(Object.keys(zip).sort(), ['README.txt', 'annotations.json', `images/${nowa.id}.jpg`].sort());
  assert.ok(zip[`images/${nowa.id}.jpg`].equals(jpeg));
  const coco = JSON.parse(zip['annotations.json'].toString('utf8'));
  assert.deepEqual(coco.categories.map((c) => `${c.id} ${c.name}`),
    ['1 siec', '2 kwota', '3 dataWydania', '4 termin', '5 kod', '7 opakowania', '8 adres', '9 tylkoPlacowka']);
  assert.equal(coco.images.length, 1);
  assert.deepEqual(coco.images[0], { id: 1, file_name: `images/${nowa.id}.jpg`, width: 60, height: 40 });
  assert.equal(coco.annotations.length, 7);
  const aKwota = coco.annotations.find((a) => a.category_id === 2);
  assert.deepEqual(aKwota.bbox, [30, 20, 30, 20]);
  assert.equal(aKwota.area, 600);
  assert.equal(aKwota.iscrowd, 0);
  assert.equal(aKwota.image_id, 1);
  assert.equal(aKwota.attributes.wartosc, 650);
  assert.equal(coco.annotations.find((a) => a.category_id === 1).attributes.wartosc, siecId);
  assert.equal(coco.annotations.find((a) => a.category_id === 5).attributes.wartosc, undefined);
  const atrybuty = (kat) => coco.annotations.find((a) => a.category_id === kat).attributes;
  assert.deepEqual(atrybuty(4), { wartosc: '2026-12-31', dniWaznosci: 60 });
  assert.deepEqual(atrybuty(7), { puszki: 0, butelki: 12, opakowaniaInne: 3, wartosc: 15 });
  assert.deepEqual([8, 9].map((k) => atrybuty(k).wartosc), [daneNowe.adres, false]);
  const readme = zip['README.txt'].toString('utf8');
  assert.ok(readme.includes('CocoDetection'));
  krok('próby: dopisanie zdjęć z dysku, filtry, walidacja PUT, zapis ramek, eksport COCO ZIP');

  // usuwanie
  r = await wlasciciel.zapytaj('DELETE', `/proby/${stara.id}`);
  assert.equal(r.status, 200);
  assert.ok(!fs.existsSync(path.join(katStary, `${starySid}.jpg`)));
  r = await wlasciciel.zapytaj('GET', '/proby');
  assert.equal(r.json.razem, 1);
  r = await wlasciciel.zapytaj('GET', `/proby/${stara.id}/zdjecie`, { surowe: true });
  assert.equal(r.status, 404);
  // starszy endpoint zdjęć nadal działa
  r = await wlasciciel.zapytaj('GET', '/zdjecia');
  assert.equal(r.status, 200);
  assert.equal(r.json.dni.length, 1);
  krok('próby: DELETE usuwa plik i wiersz; stare endpointy zdjęć działają');

  // ---------- natychmiastowe skutki zmian rangi i blokady ----------
  r = await wlasciciel.zapytaj('POST', `/uzytkownicy/${bartek.u.id}/blokada`, { body: { zablokowany: true } });
  assert.equal(r.status, 200, r.tekst);
  r = await adminBartek.zapytaj('GET', '/pulpit');
  assert.equal(r.status, 401, 'zablokowany admin traci sesję od razu');
  r = await zapytaj('GET', '/api/v1/ja', { token: bartek.token });
  assert.equal(r.status, 401);
  r = await wlasciciel.zapytaj('GET', '/uzytkownicy?zablokowany=1');
  assert.equal(r.json.razem, 1);
  r = await wlasciciel.zapytaj('POST', `/uzytkownicy/${ania.u.id}/ranga`, { body: { ranga: 'user' } });
  assert.equal(r.status, 200);
  r = await adminAnia.zapytaj('GET', '/pulpit');
  assert.equal(r.status, 401, 'zdegradowany admin traci sesję od razu');
  r = await wlasciciel.zapytaj('DELETE', `/uzytkownicy/${bartek.u.id}`);
  assert.equal(r.status, 200);
  r = await wlasciciel.zapytaj('GET', '/uzytkownicy');
  assert.equal(r.json.razem, 2);
  krok('blokada i degradacja kończą sesję panelu natychmiast; owner usuwa konto admina');

  // ---------- wylogowanie ----------
  r = await wlasciciel.zapytaj('POST', '/wylogowanie');
  assert.equal(r.status, 200);
  r = await wlasciciel.zapytaj('GET', '/sesja');
  assert.equal(r.status, 401);
  baza.close();
  krok('wylogowanie');
}

async function main() {
  proces = spawn(SERWER, [], {
    cwd: path.join(__dirname, '..'),
    env: { ...process.env, PORT: String(PORT), DATA_DIR, OWNER_EMAIL, NODE_ENV: 'test', ADRES_PUBLICZNY: BAZA },
    stdio: ['ignore', 'pipe', 'pipe'],
  });
  proces.stdout.on('data', (d) => (logiSerwera += d));
  proces.stderr.on('data', (d) => (logiSerwera += d));
  try {
    await czekajNaSerwer();
    await testy();
    console.log(`\nWszystko OK (${wykonane} grup kontroli).`);
  } catch (e) {
    console.error('\nBŁĄD:', e);
    console.error('\n--- log serwera ---\n' + logiSerwera.slice(-3000));
    process.exitCode = 1;
  } finally {
    proces.kill('SIGTERM');
    setTimeout(() => {
      fs.rmSync(DATA_DIR, { recursive: true, force: true });
      process.exit(process.exitCode || 0);
    }, 500);
  }
}

main();
