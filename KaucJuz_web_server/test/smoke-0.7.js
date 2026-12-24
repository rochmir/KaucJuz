'use strict';
// Test dymny 0.7: puszki/butelki/tylkoPlacowka w bonach, kopie z linku, pulpit „opakowania” i migracja 7.
// Uruchomienie: node test/smoke-0.7.js (Node 22, bez zależności).

const assert = require('node:assert/strict');
const { spawn } = require('node:child_process');
const crypto = require('node:crypto');
const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const { DatabaseSync } = require('node:sqlite');

// binarka serwera Rust (cargo build --release); inną wskaż zmienną KAUCJUZ_SERWER
const SERWER = process.env.KAUCJUZ_SERWER || require('node:path').join(__dirname, '..', 'target', 'release', 'kaucjuz-web');
const PORT = 20000 + Math.floor(Math.random() * 20000);
const BAZA = `http://127.0.0.1:${PORT}`;
const DATA_DIR = fs.mkdtempSync(path.join(os.tmpdir(), 'kaucjuz-smoke-07-'));
const PLIK_BAZY = path.join(DATA_DIR, 'kaucjuz.db');
const OWNER_EMAIL = 'wlasciciel@example.com';
let proces;
let koniec = false;
let wykonane = 0;

function krok(opis) {
  wykonane += 1;
  console.log(`ok ${wykonane} - ${opis}`);
}

async function zapytaj(metoda, sciezka, { token, body, cookie, csrf } = {}) {
  const h = {};
  if (token) h.Authorization = `Bearer ${token}`;
  if (cookie) h.Cookie = cookie;
  if (csrf) h['X-Admin-CSRF'] = csrf;
  if (body !== undefined) h['Content-Type'] = 'application/json';
  const r = await fetch(BAZA + sciezka, { method: metoda, headers: h, body: body === undefined ? undefined : JSON.stringify(body) });
  const t = await r.text();
  let j = null;
  try { j = JSON.parse(t); } catch { /* nie JSON */ }
  return { status: r.status, json: j, tekst: t, naglowki: r.headers };
}

async function zarejestruj(email, imie) {
  const r = await zapytaj('POST', '/api/v1/auth/rejestracja', {
    body: { email, haslo: 'haslo12345', imie, nazwisko: 'Test', plec: 'M', dataUrodzenia: '1990-05-10' },
  });
  assert.equal(r.status, 201, r.tekst);
  return { token: r.json.token, id: r.json.uzytkownik.id };
}

async function czekajNaSerwer() {
  for (let i = 0; i < 100; i++) {
    try { if ((await fetch(BAZA + '/healthz')).ok) return; } catch { /* jeszcze nie */ }
    await new Promise((r) => setTimeout(r, 100));
  }
  throw new Error('Serwer nie wystartował');
}

async function uruchomSerwer() {
  proces = spawn(SERWER, [], {
    cwd: path.join(__dirname, '..'),
    env: { ...process.env, PORT: String(PORT), DATA_DIR, OWNER_EMAIL, NODE_ENV: 'test' },
    stdio: ['ignore', 'inherit', 'inherit'],
  });
  proces.on('exit', (kod) => {
    if (kod !== null && kod !== 0 && !koniec) {
      console.error('Serwer zakończył się nieoczekiwanie, kod', kod);
      process.exit(1);
    }
  });
  await czekajNaSerwer();
}

async function zatrzymajSerwer() {
  const wyjscie = new Promise((r) => proces.once('exit', r));
  koniec = true;
  proces.kill('SIGTERM');
  await wyjscie;
  koniec = false;
}

// otwiera bazę tylko na czas domknięcia
function wBazie(f) {
  const db = new DatabaseSync(PLIK_BAZY);
  try { return f(db); } finally { db.close(); }
}

const wiersz = (id) => wBazie((db) => db.prepare('SELECT puszki, butelki, tylko_placowka FROM bony WHERE id = ?').get(id));

async function testy() {
  const wlasciciel = await zarejestruj(OWNER_EMAIL, 'Wlodek');
  const ania = await zarejestruj('ania07@example.com', 'Ania');
  const bartek = await zarejestruj('bartek07@example.com', 'Bartek');

  let zegar = Date.now() - 60000;
  const bon = (id, siec, extra) => ({
    id, siec, kod: '5901234567890', typKodu: 'EAN_13', uzyty: false, usuniety: false, zmieniono: ++zegar, ...extra,
  });
  const sync = (b) => zapytaj('POST', '/api/v1/bony/sync', { token: ania.token, body: { bony: [b] } });
  const syncOk = async (b) => {
    const r = await sync(b);
    assert.equal(r.status, 200, r.tekst);
    return r.json.bony[0];
  };
  const pola = (o) => ({ puszki: o.puszki, butelki: o.butelki, tylkoPlacowka: o.tylkoPlacowka });

  // ---------- 1. zapis i odczyt ----------
  const a = crypto.randomUUID();
  const zapisane = { puszki: 3, butelki: 0, tylkoPlacowka: true };
  assert.deepEqual(pola(await syncOk(bon(a, 'biedronka', zapisane))), zapisane);
  const pob = await zapytaj('GET', '/api/v1/bony', { token: ania.token });
  assert.deepEqual(pola(pob.json.bony.find((b) => b.id === a)), zapisane);
  krok('sync: puszki/butelki/tylkoPlacowka zapisane i zwrócone, 0 zostaje 0');

  // ---------- 2. brak kluczy (stara aplikacja) ----------
  assert.deepEqual(pola(await syncOk(bon(a, 'biedronka', { kwotaGr: 150 }))), zapisane);
  krok('sync: nowsze zmieniono bez nowych kluczy zachowuje wartości');

  // ---------- 3. jawny null ----------
  const puste = { puszki: null, butelki: null, tylkoPlacowka: null };
  assert.deepEqual(pola(await syncOk(bon(a, 'biedronka', puste))), puste);
  assert.deepEqual({ ...wiersz(a) }, { puszki: null, butelki: null, tylko_placowka: null });
  krok('sync: jawny null czyści wartości');

  // ---------- 4. walidacja ----------
  for (const klucz of ['puszki', 'butelki']) {
    for (const zla of [-1, 1001, 1.5, '5']) {
      const r = await sync(bon(a, 'biedronka', { [klucz]: zla }));
      assert.equal(r.status, 400, `${klucz}=${JSON.stringify(zla)}: ${r.tekst}`);
    }
  }
  assert.equal((await sync(bon(a, 'biedronka', { tylkoPlacowka: 'tak' }))).status, 400);
  krok('sync: błędne puszki/butelki/tylkoPlacowka dają 400');

  // ---------- 5. udostępnienie, kopia, /pub/u ----------
  const danePelne = { puszki: 5, butelki: 4, tylkoPlacowka: true };
  await syncOk(bon(a, 'biedronka', danePelne));
  const inna = crypto.randomUUID(); // null + sieć „inna” (tylko_placowka = 1)
  const zwykla = crypto.randomUUID(); // null + biedronka
  const odwolana = crypto.randomUUID(); // jawne false + „inna”
  await syncOk(bon(inna, 'inna', { puszki: 2 }));
  await syncOk(bon(zwykla, 'biedronka'));
  await syncOk(bon(odwolana, 'inna', { tylkoPlacowka: false }));

  const ud = await zapytaj('POST', '/api/v1/udostepnienia', { token: ania.token, body: { bony: [a, inna, zwykla, odwolana], dni: 7 } });
  assert.equal(ud.status, 201, ud.tekst);
  const token = ud.json.udostepnienie.url.split('/u/')[1];

  const pub = await zapytaj('GET', `/api/v1/pub/u/${token}`);
  assert.equal(pub.status, 200, pub.tekst);
  const publiczny = (id) => pub.json.bony.find((b) => b.id === id);
  assert.equal(publiczny(a).tylkoPlacowka, true);
  assert.equal(publiczny(inna).tylkoPlacowka, true);
  assert.equal(publiczny(zwykla).tylkoPlacowka, false);
  assert.equal(publiczny(odwolana).tylkoPlacowka, false);
  assert.ok(!('puszki' in publiczny(a)) && !('butelki' in publiczny(a)));

  const kopia = crypto.randomUUID();
  const dodaj = await zapytaj('POST', '/api/v1/udostepnienia/dodaj', { token: bartek.token, body: { token, bonId: a, id: kopia } });
  assert.equal(dodaj.status, 201, dodaj.tekst);
  assert.deepEqual(pola(dodaj.json.bon), danePelne);
  krok('udostępnienie: kopia dziedziczy pola, /pub/u zwraca efektywne tylkoPlacowka');

  // ---------- 7. pulpit ----------
  const log = await zapytaj('POST', '/api/v1/admin/logowanie', { body: { email: OWNER_EMAIL, haslo: 'haslo12345' } });
  assert.equal(log.status, 200, log.tekst);
  const cookie = log.naglowki.getSetCookie()[0].split(';')[0];
  const pulpit = await zapytaj('GET', '/api/v1/admin/pulpit', { cookie, csrf: log.json.csrf });
  assert.equal(pulpit.status, 200, pulpit.tekst);
  assert.deepEqual(pulpit.json.opakowania, { puszki: 7, butelki: 4, bonow: 2 });
  assert.ok(wlasciciel.id);
  krok('pulpit: opakowania bez podwójnego liczenia kopii z linku');

  // ---------- 6. migracja 7 ----------
  await zatrzymajSerwer();
  const dane = JSON.stringify({ siec: 'biedronka', kwotaGr: 150 });
  const ramki = JSON.stringify([{ pole: 'kwota', x: 1, y: 2, w: 3, h: 4 }]);
  wBazie((db) => {
    for (const k of ['puszki', 'butelki', 'tylko_placowka']) db.exec(`ALTER TABLE bony DROP COLUMN ${k}`);
    const wstaw = db.prepare(
      "INSERT INTO proby_nauki (id, dzien, dane, pola, status, utworzono, zweryfikowano) VALUES (?, '2026-01-01', ?, ?, ?, 1, ?)"
    );
    wstaw.run('p-zweryfikowane', dane, ramki, 'zweryfikowane', 123);
    wstaw.run('p-odrzucone', dane, ramki, 'odrzucone', 123);
    wstaw.run('p-nowe', dane, ramki, 'nowe', null);
    db.exec('PRAGMA user_version = 6');
  });

  const proba = (id) => wBazie((db) => ({ ...db.prepare('SELECT status, zweryfikowano, dane, pola FROM proby_nauki WHERE id = ?').get(id) }));

  await uruchomSerwer();
  assert.deepEqual(proba('p-zweryfikowane'), { status: 'nowe', zweryfikowano: null, dane, pola: ramki });
  assert.deepEqual(proba('p-odrzucone'), { status: 'odrzucone', zweryfikowano: 123, dane, pola: ramki });
  assert.deepEqual(proba('p-nowe'), { status: 'nowe', zweryfikowano: null, dane, pola: ramki });
  assert.equal(wBazie((db) => db.prepare('PRAGMA user_version').get().user_version), 7);
  assert.deepEqual({ ...wiersz(a) }, { puszki: null, butelki: null, tylko_placowka: null });
  krok('migracja 7: nowe kolumny, zweryfikowane wracają do „nowe”, dane i ramki zostają');

  await zatrzymajSerwer();
  wBazie((db) => db.exec("UPDATE proby_nauki SET status = 'zweryfikowane', zweryfikowano = 456 WHERE id = 'p-nowe'"));
  await uruchomSerwer();
  assert.equal(proba('p-nowe').status, 'zweryfikowane');
  assert.equal(proba('p-nowe').zweryfikowano, 456);
  krok('migracja 7: ponowny start nie cofa weryfikacji');
}

async function main() {
  await uruchomSerwer();
  await testy();
}

main()
  .then(() => console.log(`\nWszystkie testy dymne 0.7 przeszły (${wykonane}).`))
  .catch((e) => {
    console.error('\nBŁĄD TESTU:', e);
    process.exitCode = 1;
  })
  .finally(() => {
    koniec = true;
    if (proces) proces.kill('SIGTERM');
    setTimeout(() => {
      try { fs.rmSync(DATA_DIR, { recursive: true, force: true }); } catch { /* ignoruj */ }
      process.exit(process.exitCode || 0);
    }, 500);
  });
