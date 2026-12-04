'use strict';
// Test dymny 0.4.5: cudze bony rodzinne – przywracanie (każdy członek) i usuwanie (tylko admin grupy).
// Uruchomienie: node test/smoke-0.4.5.js (Node 22, bez zależności).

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
const DATA_DIR = fs.mkdtempSync(path.join(os.tmpdir(), 'kaucjuz-smoke-045-'));
let proces;
let koniec = false;
let wykonane = 0;

function krok(opis) {
  wykonane += 1;
  console.log(`ok ${wykonane} - ${opis}`);
}

async function zapytaj(metoda, sciezka, { token, body } = {}) {
  const h = {};
  if (token) h.Authorization = `Bearer ${token}`;
  if (body !== undefined) h['Content-Type'] = 'application/json';
  const r = await fetch(BAZA + sciezka, { method: metoda, headers: h, body: body === undefined ? undefined : JSON.stringify(body) });
  const t = await r.text();
  let j = null;
  try { j = JSON.parse(t); } catch { /* nie JSON */ }
  return { status: r.status, json: j, tekst: t };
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

async function testy() {
  const db = new DatabaseSync(path.join(DATA_DIR, 'kaucjuz.db'));
  const admin = await zarejestruj('admin@example.com', 'Adam');
  const czlonek = await zarejestruj('czlonek@example.com', 'Czesc');
  const wlasciciel = await zarejestruj('wlasciciel2@example.com', 'Wiktor');

  // grupa założona bezpośrednio w bazie (admin = admin)
  const grupaId = crypto.randomUUID();
  db.prepare('INSERT INTO grupy (id, nazwa_szyfr, admin_id, utworzono) VALUES (?, ?, ?, ?)').run(
    grupaId, Buffer.from([0]), admin.id, Date.now()
  );
  for (const k of [admin, czlonek, wlasciciel]) {
    db.prepare('UPDATE uzytkownicy SET grupa_id = ?, dolaczyl_do_grupy = ? WHERE id = ?').run(grupaId, Date.now(), k.id);
  }

  const bonId = crypto.randomUUID();
  const t0 = Date.now() - 10000;
  const s1 = await zapytaj('POST', '/api/v1/bony/sync', {
    token: wlasciciel.token,
    body: { bony: [{ id: bonId, kod: '5901234567890', typKodu: 'EAN_13', uzyty: false, usuniety: false, rodzinny: true, zmieniono: t0 }] },
  });
  assert.equal(s1.status, 200, s1.tekst);

  const cudzy = (token, extra) =>
    zapytaj('POST', '/api/v1/bony/sync', {
      token,
      body: { bony: [{ id: bonId, kod: '5901234567890', typKodu: 'EAN_13', uzyty: false, usuniety: false, zmieniono: Date.now(), ...extra }] },
    });

  // oznaczenie jako wykorzystany przez członka
  const u = await zapytaj('POST', '/api/v1/bony/sync', {
    token: czlonek.token,
    body: { bony: [{ id: bonId, kod: 'x', uzyty: true, uzytyKiedy: Date.now() - 5000, usuniety: false, zmieniono: Date.now() - 5000 }] },
  });
  assert.equal(u.status, 200, u.tekst);
  assert.equal(db.prepare('SELECT uzyty FROM bony WHERE id = ?').get(bonId).uzyty, 1);

  // przywrócenie przez innego członka (nie właściciela)
  const p = await cudzy(admin.token, { uzyty: false, przywroc: true });
  assert.equal(p.status, 200, p.tekst);
  const w = db.prepare('SELECT uzyty, uzyty_kiedy, uzyty_przez_link FROM bony WHERE id = ?').get(bonId);
  assert.equal(w.uzyty, 0);
  assert.equal(w.uzyty_kiedy, null);
  assert.equal(w.uzyty_przez_link, 0);
  krok('cudzy bon: członek grupy przywraca wykorzystany bon');

  // przywrócenie bez przywroc:true nic nie robi
  await cudzy(czlonek.token, { uzyty: true, uzytyKiedy: Date.now() - 1000 });
  await cudzy(admin.token, { uzyty: false });
  assert.equal(db.prepare('SELECT uzyty FROM bony WHERE id = ?').get(bonId).uzyty, 1);
  // przywrócenie starsze niż uzyty_kiedy jest ignorowane
  await cudzy(admin.token, { uzyty: false, przywroc: true, zmieniono: Date.now() - 600000 });
  assert.equal(db.prepare('SELECT uzyty FROM bony WHERE id = ?').get(bonId).uzyty, 1);
  krok('cudzy bon: przywrócenie wymaga przywroc:true i nowszego zmieniono');

  // usuwanie przez zwykłego członka -> odrzucone
  const d1 = await cudzy(czlonek.token, { usuniety: true });
  assert.equal(d1.status, 200, d1.tekst);
  assert.deepEqual(d1.json.odrzucone, [bonId]);
  assert.equal(db.prepare('SELECT usuniety FROM bony WHERE id = ?').get(bonId).usuniety, 0);

  // usuwanie przez admina grupy
  const wersjaPrzed = db.prepare('SELECT wersja FROM bony WHERE id = ?').get(bonId).wersja;
  const d2 = await cudzy(admin.token, { usuniety: true, kod: null });
  assert.equal(d2.status, 200, d2.tekst);
  assert.deepEqual(d2.json.odrzucone, []);
  const r = db.prepare('SELECT usuniety, kod_szyfr, typ_kodu_szyfr, adres_szyfr, wersja FROM bony WHERE id = ?').get(bonId);
  assert.equal(r.usuniety, 1);
  assert.equal(r.kod_szyfr, null);
  assert.equal(r.typ_kodu_szyfr, null);
  assert.equal(r.adres_szyfr, null);
  assert.ok(r.wersja > wersjaPrzed);
  const stub = db.prepare('SELECT wersja FROM bony_ukryte WHERE bon_id = ? AND grupa_id = ?').get(bonId, grupaId);
  assert.ok(stub, 'powinien powstać ślad do stuba');

  const pob = await zapytaj('GET', `/api/v1/bony?od=${wersjaPrzed}`, { token: czlonek.token });
  assert.ok(pob.json.bony.some((b) => b.id === bonId && b.usuniety === true), 'członek dostaje stub');
  krok('cudzy bon: admin grupy usuwa, zwykły członek dostaje odrzucone, reszta dostaje stub');

  db.close();
}

async function main() {
  proces = spawn(SERWER, [], {
    cwd: path.join(__dirname, '..'),
    env: { ...process.env, PORT: String(PORT), DATA_DIR, OWNER_EMAIL: 'wlasciciel@example.com', NODE_ENV: 'test' },
    stdio: ['ignore', 'inherit', 'inherit'],
  });
  proces.on('exit', (kod) => {
    if (kod !== null && kod !== 0 && !koniec) {
      console.error('Serwer zakończył się nieoczekiwanie, kod', kod);
      process.exit(1);
    }
  });
  await czekajNaSerwer();
  await testy();
}

main()
  .then(() => console.log(`\nWszystkie testy dymne 0.4.5 przeszły (${wykonane}).`))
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
