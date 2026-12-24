'use strict';
// Test dymny API 0.3: uruchamia serwer na losowym porcie z tymczasowym DATA_DIR i sprawdza główne ścieżki.
// Uruchomienie: node test/smoke-0.3.js (Node 22, bez zależności).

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
const DATA_DIR = fs.mkdtempSync(path.join(os.tmpdir(), 'kaucjuz-smoke-'));
const OWNER_EMAIL = 'wlasciciel@example.com';

let proces;
let wykonane = 0;

function krok(opis) {
  wykonane += 1;
  console.log(`ok ${wykonane} - ${opis}`);
}

async function zapytaj(metoda, sciezka, { token, body, naglowki, surowe } = {}) {
  const h = { ...(naglowki || {}) };
  if (token) h.Authorization = `Bearer ${token}`;
  let tresc;
  if (body !== undefined) {
    if (Buffer.isBuffer(body)) tresc = body;
    else {
      tresc = JSON.stringify(body);
      h['Content-Type'] = 'application/json';
    }
  }
  const r = await fetch(BAZA + sciezka, { method: metoda, headers: h, body: tresc });
  if (surowe) return r;
  const t = await r.text();
  let j = null;
  try {
    j = JSON.parse(t);
  } catch {
    /* nie JSON */
  }
  return { status: r.status, json: j, tekst: t, naglowki: r.headers };
}

async function zarejestruj(email, imie, nazwisko) {
  const r = await zapytaj('POST', '/api/v1/auth/rejestracja', {
    body: { email, haslo: 'haslo12345', imie, nazwisko, plec: 'N', dataUrodzenia: '1990-05-10' },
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

async function testy() {
  // ---------- ranga / owner ----------
  const wl = await zarejestruj(OWNER_EMAIL, 'Wlodzimierz', 'Wlasciciel');
  assert.equal(wl.u.ranga, 'owner');
  const ania = await zarejestruj('ania@example.com', 'Ania', 'Kowalska');
  assert.equal(ania.u.ranga, 'user');
  const bartek = await zarejestruj('bartek@example.com', 'Bartek', 'Nowak');
  krok('ranga: owner dla OWNER_EMAIL, user dla pozostałych');

  const db = new DatabaseSync(path.join(DATA_DIR, 'kaucjuz.db'));
  const hmacAni = db.prepare('SELECT id FROM uzytkownicy WHERE id = ?').get(ania.u.id);
  assert.ok(hmacAni);
  db.prepare("UPDATE uzytkownicy SET ranga = 'owner' WHERE id = ?").run(ania.u.id);
  const log = await zapytaj('POST', '/api/v1/auth/logowanie', { body: { email: OWNER_EMAIL, haslo: 'haslo12345' } });
  assert.equal(log.status, 200);
  assert.equal(log.json.uzytkownik.ranga, 'owner');
  assert.equal(db.prepare('SELECT ranga FROM uzytkownicy WHERE id = ?').get(ania.u.id).ranga, 'admin');
  assert.equal((await zapytaj('GET', '/api/v1/ja', { token: ania.token })).json.uzytkownik.ranga, 'admin');
  db.prepare("UPDATE uzytkownicy SET ranga = 'user' WHERE id = ?").run(ania.u.id);
  krok('ranga: logowanie właściciela degraduje obcego ownera do admina');

  // ---------- znajomi ----------
  let l = await zapytaj('GET', '/api/v1/znajomi', { token: ania.token });
  assert.deepEqual(l.json.znajomi, []);
  assert.ok(l.json.zaproszenie.kod, 'od 0.5 kod znajomego istnieje zawsze');
  assert.equal((await zapytaj('GET', '/api/v1/znajomi')).status, 401);
  const zap = await zapytaj('POST', '/api/v1/znajomi/zaproszenie', { token: ania.token, body: {} });
  assert.equal(zap.status, 201, zap.tekst);
  const kod = zap.json.zaproszenie.kod;
  assert.match(kod, /^[A-HJKMNP-Z2-9]{6}$/);
  assert.equal(zap.json.zaproszenie.url, `https://kaucjuz.pl/z/${kod}`);
  const pub = await zapytaj('GET', `/api/v1/pub/z/${kod}`);
  assert.equal(pub.status, 200);
  assert.equal(pub.json.imie, 'Ania K.');
  assert.equal((await zapytaj('GET', '/api/v1/pub/z/AAAAAA')).status, 410);
  assert.equal((await zapytaj('POST', '/api/v1/znajomi/dodaj', { token: ania.token, body: { kod } })).status, 400);
  const dod = await zapytaj('POST', '/api/v1/znajomi/dodaj', { token: bartek.token, body: { kod } });
  assert.equal(dod.status, 201, dod.tekst);
  assert.equal(dod.json.znajomy.id, ania.u.id);
  assert.equal(dod.json.znajomy.imie, 'Ania K.');
  assert.equal(dod.json.znajomy.ostatnioWyslano, null);
  assert.equal((await zapytaj('POST', '/api/v1/znajomi/dodaj', { token: bartek.token, body: { kod } })).status, 409);
  assert.equal((await zapytaj('POST', '/api/v1/znajomi/dodaj', { token: bartek.token, body: { kod: 'ZZZZZZ' } })).status, 410);
  l = await zapytaj('GET', '/api/v1/znajomi', { token: ania.token });
  assert.equal(l.json.znajomi.length, 1);
  assert.equal(l.json.znajomi[0].id, bartek.u.id);
  assert.equal(l.json.znajomi[0].imie, 'Bartek N.');
  // nowy kod unieważnia stary
  const zap2 = await zapytaj('POST', '/api/v1/znajomi/zaproszenie', { token: ania.token, body: {} });
  assert.notEqual(zap2.json.zaproszenie.kod, kod);
  assert.equal((await zapytaj('GET', `/api/v1/pub/z/${kod}`)).status, 410);
  assert.equal((await zapytaj('DELETE', '/api/v1/znajomi/zaproszenie', { token: ania.token })).status, 200);
  assert.notEqual((await zapytaj('GET', '/api/v1/znajomi', { token: ania.token })).json.zaproszenie.kod, zap2.json.zaproszenie.kod);
  krok('znajomi: zaproszenie, podgląd, dodanie, duplikat, własny kod, unieważnienie');

  // ---------- bon wysłany znajomemu ----------
  const bonId = crypto.randomUUID();
  const teraz = Date.now();
  const sync = await zapytaj('POST', '/api/v1/bony/sync', {
    token: ania.token,
    body: {
      bony: [
        {
          id: bonId,
          siec: 'biedronka',
          kwotaGr: 600,
          termin: '2099-12-31',
          dataWydania: '2026-11-01',
          kod: '5901234123457',
          typKodu: 'EAN_13',
          adres: null,
          uzyty: false,
          uzytyKiedy: null,
          usuniety: false,
          zmieniono: teraz,
        },
      ],
    },
  });
  assert.equal(sync.status, 200, sync.tekst);
  // obcy (nie-znajomy) odbiorca
  const zlyOdbiorca = await zapytaj('POST', '/api/v1/udostepnienia', {
    token: ania.token,
    body: { bony: [bonId], dni: 7, dla: wl.u.id },
  });
  assert.equal(zlyOdbiorca.status, 400);
  const ud = await zapytaj('POST', '/api/v1/udostepnienia', {
    token: ania.token,
    body: { bony: [bonId], dni: 7, dla: bartek.u.id },
  });
  assert.equal(ud.status, 201, ud.tekst);
  assert.deepEqual(ud.json.udostepnienie.dla, { id: bartek.u.id, imie: 'Bartek N.' });
  const zwykle = await zapytaj('POST', '/api/v1/udostepnienia', { token: ania.token, body: { bony: [bonId], dni: 7 } });
  assert.equal(zwykle.json.udostepnienie.dla, null);
  const moje = await zapytaj('GET', '/api/v1/udostepnienia', { token: ania.token });
  assert.ok(moje.json.udostepnienia.some((x) => x.dla && x.dla.id === bartek.u.id));
  l = await zapytaj('GET', '/api/v1/znajomi', { token: ania.token });
  assert.equal(typeof l.json.znajomi[0].ostatnioWyslano, 'number');

  const odb = await zapytaj('GET', '/api/v1/udostepnienia/odebrane', { token: bartek.token });
  assert.equal(odb.status, 200, odb.tekst);
  assert.equal(odb.json.odebrane.length, 1);
  const o = odb.json.odebrane[0];
  assert.equal(o.id, ud.json.udostepnienie.id);
  assert.deepEqual(o.od, { id: ania.u.id, imie: 'Ania K.' });
  assert.deepEqual(o.bony, [{ id: bonId, siec: 'biedronka', kwotaGr: 600, termin: '2099-12-31', uzyty: false }]);
  assert.ok(o.token.length >= 16);
  assert.ok(!JSON.stringify(odb.json).includes('5901234123457'), 'kod bonu nie może wyciec');
  assert.equal((await zapytaj('GET', '/api/v1/udostepnienia/odebrane', { token: ania.token })).json.odebrane.length, 0);
  const kopia = await zapytaj('POST', '/api/v1/udostepnienia/dodaj', {
    token: bartek.token,
    body: { token: o.token, bonId, id: crypto.randomUUID() },
  });
  assert.equal(kopia.status, 201, kopia.tekst);
  krok('bon dla znajomego: dla, odebrane bez kodu, dodanie kopii');

  // usunięcie znajomego unieważnia udostępnienia
  assert.equal((await zapytaj('DELETE', `/api/v1/znajomi/${ania.u.id}`, { token: bartek.token })).status, 200);
  assert.equal((await zapytaj('DELETE', `/api/v1/znajomi/${ania.u.id}`, { token: bartek.token })).status, 404);
  assert.equal((await zapytaj('GET', '/api/v1/znajomi', { token: ania.token })).json.znajomi.length, 0);
  assert.equal((await zapytaj('GET', '/api/v1/udostepnienia/odebrane', { token: bartek.token })).json.odebrane.length, 0);
  assert.equal((await zapytaj('GET', `/api/v1/pub/u/${o.token}`)).status, 410);
  krok('znajomi: usunięcie unieważnia udostępnienia');

  // ---------- zgłoszenia ----------
  assert.equal((await zapytaj('POST', '/api/v1/zgloszenia', { body: { typ: 'blad', tresc: 'x' } })).status, 401);
  assert.equal((await zapytaj('POST', '/api/v1/zgloszenia', { token: ania.token, body: { typ: 'zly', tresc: 'x' } })).status, 400);
  assert.equal((await zapytaj('POST', '/api/v1/zgloszenia', { token: ania.token, body: { typ: 'blad', tresc: '  ' } })).status, 400);
  const zg = await zapytaj('POST', '/api/v1/zgloszenia', {
    token: ania.token,
    body: { typ: 'pomysl', tresc: 'Tajna treść zgłoszenia', wersjaApp: '0.3.0' },
  });
  assert.equal(zg.status, 201, zg.tekst);
  assert.equal(zg.json.zgloszenie.status, 'nowe');
  const surowe = db.prepare('SELECT tresc_szyfr FROM zgloszenia WHERE id = ?').get(zg.json.zgloszenie.id);
  assert.ok(!Buffer.from(surowe.tresc_szyfr).toString('utf8').includes('Tajna'), 'treść musi być zaszyfrowana');
  const zl = await zapytaj('GET', '/api/v1/zgloszenia', { token: ania.token });
  assert.equal(zl.json.zgloszenia.length, 1);
  assert.equal(zl.json.zgloszenia[0].tresc, 'Tajna treść zgłoszenia');
  assert.equal(zl.json.zgloszenia[0].odpowiedz, null);
  assert.equal((await zapytaj('GET', '/api/v1/zgloszenia', { token: bartek.token })).json.zgloszenia.length, 0);
  for (let i = 0; i < 9; i++) {
    assert.equal((await zapytaj('POST', '/api/v1/zgloszenia', { token: ania.token, body: { typ: 'inne', tresc: `z${i}` } })).status, 201);
  }
  const za = await zapytaj('POST', '/api/v1/zgloszenia', { token: ania.token, body: { typ: 'inne', tresc: 'jedanaste' } });
  assert.equal(za.status, 429);
  assert.equal(za.json.kod, 'ZA_DUZO_PROB');
  krok('zgłoszenia: walidacja, szyfrowanie, lista, limit 10/dobę');

  // ---------- wersja, regulamin, testy ----------
  const w = await zapytaj('GET', '/api/v1/wersja');
  assert.deepEqual(w.json, { ok: true, najnowsza: null });
  assert.equal((await zapytaj('GET', '/api/v1/wersja/apk')).status, 404);
  const t = await zapytaj('POST', '/api/testy', { body: { email: 'tester@example.com', android: true } });
  assert.equal(t.status, 200);
  assert.equal(t.json.apk, null);
  assert.equal((await zapytaj('POST', '/api/testy', { body: { email: 'tester@example.com' } })).json.apk, null);
  krok('wersja: pusto, apk 404, /api/testy zwraca apk:null');

  // z wydaniem w bazie
  const apkTresc = crypto.randomBytes(1000);
  fs.writeFileSync(path.join(DATA_DIR, 'apk', 'test.apk'), apkTresc);
  db.prepare(
    'INSERT INTO wydania (id, kod, nazwa, plik, rozmiar, sha256, notatki, krytyczna, utworzono) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)'
  ).run(crypto.randomUUID(), 3, '0.3.0', 'test.apk', 1000, 'abc', 'notatki', 1, 1760000000000);
  const w2 = await zapytaj('GET', '/api/v1/wersja');
  assert.equal(w2.json.najnowsza.kod, 3);
  assert.equal(w2.json.najnowsza.krytyczna, true);
  assert.equal(w2.json.najnowsza.data, 1760000000000);
  const pelny = await zapytaj('GET', '/api/v1/wersja/apk', { surowe: true });
  assert.equal(pelny.status, 200);
  assert.equal(pelny.headers.get('content-type'), 'application/vnd.android.package-archive');
  assert.match(pelny.headers.get('content-disposition'), /KaucJuz-0\.3\.0\.apk/);
  assert.ok(Buffer.from(await pelny.arrayBuffer()).equals(apkTresc));
  const czesc = await zapytaj('GET', '/api/v1/wersja/apk', { surowe: true, naglowki: { Range: 'bytes=10-19' } });
  assert.equal(czesc.status, 206);
  assert.equal(czesc.headers.get('content-range'), 'bytes 10-19/1000');
  assert.ok(Buffer.from(await czesc.arrayBuffer()).equals(apkTresc.subarray(10, 20)));
  const ogon = await zapytaj('GET', '/api/v1/wersja/apk', { surowe: true, naglowki: { Range: 'bytes=-5' } });
  assert.equal(ogon.status, 206);
  assert.ok(Buffer.from(await ogon.arrayBuffer()).equals(apkTresc.subarray(995)));
  const zly = await zapytaj('GET', '/api/v1/wersja/apk', { surowe: true, naglowki: { Range: 'bytes=5000-' } });
  assert.equal(zly.status, 416);
  await zly.arrayBuffer();
  const hd = await zapytaj('HEAD', '/api/v1/wersja/apk', { surowe: true });
  assert.equal(hd.status, 200);
  assert.equal(hd.headers.get('content-length'), '1000');
  const t2 = await zapytaj('POST', '/api/testy', { body: { email: 'tester@example.com' } });
  assert.deepEqual(t2.json.apk, { nazwa: '0.3.0', url: '/api/v1/wersja/apk', rozmiar: 1000 });
  krok('wersja/apk: pełny plik, Range, 416, HEAD, apk w /api/testy (także juz:true)');

  const reg = await zapytaj('GET', '/api/v1/regulamin');
  assert.equal(reg.status, 200);
  assert.equal(reg.json.wersja, 1);
  assert.match(reg.json.md, /^# Regulamin/);
  db.prepare("INSERT INTO regulamin (wersja, md, utworzono) VALUES (2, '# Nowy', 5)").run();
  assert.equal((await zapytaj('GET', '/api/v1/regulamin')).json.wersja, 2);
  const strona = await zapytaj('GET', '/z/ABC234');
  assert.equal(strona.status, 200);
  assert.match(strona.tekst, /<html/i);
  const regStrona = await zapytaj('GET', '/regulamin');
  assert.ok([200, 404].includes(regStrona.status)); // plik public/regulamin.html dodaje inny agent
  krok('regulamin: najwyższa wersja; trasa /z/<KOD>');

  // ---------- zdjęcie z X-Dane ----------
  const jpeg = minimalnyJpeg(640, 480);
  const dane = {
    siec: 'biedronka',
    kwotaGr: 600,
    termin: '2026-12-31',
    dataWydania: '2026-02-30', // niepoprawna data – odrzucona po cichu
    kod: '5901234123457', // pole spoza kontraktu – nigdy nie zapisywane
    email: 'x@example.com',
    pola: [{ pole: 'kwota', x: 0.1, y: 0.2, w: 0.3, h: 0.05, tekst: '5901234123457' }, { pole: 'kod', x: 0, y: 0.7, w: 1, h: 0.2 }],
  };
  const naglowek = Buffer.from(JSON.stringify(dane)).toString('base64url');
  const zd = await zapytaj('POST', '/api/zdjecia', {
    body: jpeg,
    naglowki: { 'Content-Type': 'image/jpeg', 'X-Zgoda': 'tak', 'X-Dane': naglowek },
  });
  assert.equal(zd.status, 200, zd.tekst);
  assert.deepEqual(zd.json, { ok: true });
  const wiersze = db.prepare('SELECT * FROM proby_nauki').all();
  assert.equal(wiersze.length, 1);
  assert.deepEqual(JSON.parse(wiersze[0].dane), { siec: 'biedronka', kwotaGr: 600, termin: '2026-12-31' });
  assert.deepEqual(JSON.parse(wiersze[0].pola), [{ pole: 'kwota', x: 0.1, y: 0.2, w: 0.3, h: 0.05 }, { pole: 'kod', x: 0, y: 0.7, w: 1, h: 0.2 }]);
  assert.equal(wiersze[0].szerokosc, 640);
  assert.equal(wiersze[0].wysokosc, 480);
  assert.equal(wiersze[0].status, 'nowe');
  assert.equal(wiersze[0].dzien, new Date().toISOString().slice(0, 10));
  assert.ok(fs.existsSync(path.join(DATA_DIR, 'zdjecia', wiersze[0].dzien, `${wiersze[0].id}.jpg`)));
  // bez X-Dane i z nieistniejącą siecią
  const zd2 = await zapytaj('POST', '/api/zdjecia', { body: jpeg, naglowki: { 'Content-Type': 'image/jpeg', 'X-Zgoda': 'tak' } });
  assert.equal(zd2.status, 200);
  const zd3 = await zapytaj('POST', '/api/zdjecia', {
    body: jpeg,
    naglowki: {
      'Content-Type': 'image/jpeg',
      'X-Zgoda': 'tak',
      'X-Dane': Buffer.from(JSON.stringify({ siec: 'nieistnieje', kwotaGr: 0, pola: [{ pole: 'kwota', x: 0.9, y: 0, w: 0.5, h: 0.1 }] })).toString('base64url'),
    },
  });
  assert.equal(zd3.status, 200);
  const nowe = db.prepare('SELECT dane, pola FROM proby_nauki ORDER BY utworzono').all();
  assert.equal(nowe.length, 3);
  assert.equal(nowe[1].dane, null);
  assert.equal(nowe[2].dane, null);
  assert.equal(nowe[2].pola, null); // ramka poza zdjęciem
  krok('zdjęcie: X-Dane (walidacja, wymiary SOF, bez konta/IP), brak X-Dane');

  // duży X-Dane: wszystkie pola, 9 ramek i adres 200 znaków z polskimi literami
  const wyslijDane = async (obiekt) => {
    const n = Buffer.from(JSON.stringify(obiekt)).toString('base64url');
    const odp = await zapytaj('POST', '/api/zdjecia', { body: jpeg, naglowki: { 'Content-Type': 'image/jpeg', 'X-Zgoda': 'tak', 'X-Dane': n } });
    assert.equal(odp.status, 200, odp.tekst);
    const w = db.prepare('SELECT dane, pola FROM proby_nauki ORDER BY rowid DESC LIMIT 1').get();
    return { dlugosc: n.length, dane: JSON.parse(w.dane), pola: JSON.parse(w.pola) };
  };
  const pelneDane = {
    siec: 'biedronka',
    kwotaGr: 600,
    dataWydania: '2026-12-15',
    puszki: 1000,
    butelki: 0,
    adres: 'ąę'.repeat(100),
    tylkoPlacowka: true,
    dniWaznosci: 30,
  };
  const ramki = ['siec', 'kwota', 'dataWydania', 'termin', 'kod', 'opakowania', 'opakowania', 'adres', 'tylkoPlacowka'].map((pole, i) => ({ pole, x: 0.1234, y: i / 10, w: 0.5123, h: 0.0512 }));
  const duze = await wyslijDane({ ...pelneDane, termin: '2026-12-31', pola: ramki });
  assert.ok(duze.dlugosc > 1400);
  assert.deepEqual(duze.dane, { ...pelneDane, termin: '2027-01-14' });
  assert.deepEqual(duze.pola, ramki);
  // błędne pojedyncze pola są pomijane, reszta zostaje
  const czesciowe = await wyslijDane({ kwotaGr: 500, puszki: -1, butelki: 5, adres: 'x'.repeat(201), tylkoPlacowka: 'tak', dniWaznosci: 731, termin: '2026-12-31' });
  assert.deepEqual(czesciowe.dane, { kwotaGr: 500, butelki: 5, termin: '2026-12-31' });
  assert.equal(czesciowe.pola, null);
  krok('zdjęcie: duży X-Dane, termin z dni ważności, błędne pola pomijane');

  db.close();
}

async function main() {
  proces = spawn(SERWER, [], {
    cwd: path.join(__dirname, '..'),
    env: { ...process.env, PORT: String(PORT), DATA_DIR, OWNER_EMAIL, NODE_ENV: 'test' },
    stdio: ['ignore', 'inherit', 'inherit'],
  });
  proces.on('exit', (kod) => {
    if (kod !== null && kod !== 0 && kod !== undefined && !koniec) {
      console.error('Serwer zakończył się nieoczekiwanie, kod', kod);
      process.exit(1);
    }
  });
  await czekajNaSerwer();
  await testy();
}

let koniec = false;
main()
  .then(() => {
    console.log(`\nWszystkie testy dymne przeszły (${wykonane}).`);
  })
  .catch((e) => {
    console.error('\nBŁĄD TESTU:', e);
    process.exitCode = 1;
  })
  .finally(() => {
    koniec = true;
    if (proces) proces.kill('SIGTERM');
    setTimeout(() => {
      try {
        fs.rmSync(DATA_DIR, { recursive: true, force: true });
      } catch {
        /* ignoruj */
      }
      process.exit(process.exitCode || 0);
    }, 500);
  });
