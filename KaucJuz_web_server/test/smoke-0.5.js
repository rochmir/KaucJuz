'use strict';
// Test dymny API 0.5: sprawdza wszystkie punkty kontraktu docs/api-0.5.md.
// Uruchomienie: node test/smoke-0.5.js (Node 22, bez zależności).

const assert = require('node:assert/strict');
const { spawn } = require('node:child_process');
const crypto = require('node:crypto');
const fs = require('node:fs');
const http = require('node:http');
const os = require('node:os');
const path = require('node:path');
const { DatabaseSync } = require('node:sqlite');

// binarka serwera Rust (cargo build --release); inną wskaż zmienną KAUCJUZ_SERWER
const SERWER = process.env.KAUCJUZ_SERWER || require('node:path').join(__dirname, '..', 'target', 'release', 'kaucjuz-web');
const PORT = 20000 + Math.floor(Math.random() * 20000);
const BAZA = `http://127.0.0.1:${PORT}`;
const DATA_DIR = fs.mkdtempSync(path.join(os.tmpdir(), 'kaucjuz-smoke-05-'));
const STALE_WYGASA = 4102444800000;

let proces;
let koniec = false;
let wykonane = 0;

function krok(opis) {
  wykonane += 1;
  console.log(`ok ${wykonane} - ${opis}`);
}

async function zapytaj(metoda, sciezka, { token, body, naglowki, cookie, csrf, surowe } = {}) {
  const h = { ...(naglowki || {}) };
  if (token) h.Authorization = `Bearer ${token}`;
  if (cookie) h.Cookie = cookie;
  if (csrf) h['X-Admin-CSRF'] = csrf;
  let tresc;
  if (body !== undefined) {
    if (Buffer.isBuffer(body)) tresc = body;
    else {
      tresc = JSON.stringify(body);
      h['Content-Type'] = h['Content-Type'] || 'application/json';
    }
  }
  const r = await fetch(BAZA + sciezka, {
    method: metoda,
    headers: h,
    body: tresc,
  });
  if (surowe) {
    return { status: r.status, bufor: Buffer.from(await r.arrayBuffer()), naglowki: r.headers };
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

function wyslijStrumien(sciezka, { token, contentType, contentLength, kawalki }) {
  return new Promise((resolve, reject) => {
    const headers = {
      Authorization: `Bearer ${token}`,
      'Content-Type': contentType,
    };
    if (contentLength !== undefined) headers['Content-Length'] = String(contentLength);
    const req = http.request(
      { hostname: '127.0.0.1', port: PORT, path: sciezka, method: 'POST', headers },
      (res) => {
        const bufor = [];
        res.on('data', (d) => bufor.push(d));
        res.on('end', () => {
          const tekst = Buffer.concat(bufor).toString('utf8');
          let json = null;
          try {
            json = JSON.parse(tekst);
          } catch {
            /* nie JSON */
          }
          resolve({ status: res.statusCode, json, tekst });
        });
      }
    );
    req.on('error', () => {});
    for (const k of kawalki) {
      if (req.destroyed) break;
      req.write(k);
    }
    if (!req.destroyed) req.end();
  });
}

async function zarejestruj(email, imie, nazwisko = 'Test') {
  const r = await zapytaj('POST', '/api/v1/auth/rejestracja', {
    body: { email, haslo: 'haslo12345', imie, nazwisko, plec: 'M', dataUrodzenia: '1990-05-10' },
  });
  assert.equal(r.status, 201, r.tekst);
  return { token: r.json.token, id: r.json.uzytkownik.id };
}

async function czekajNaSerwer() {
  for (let i = 0; i < 100; i++) {
    try {
      if ((await fetch(BAZA + '/healthz')).ok) return;
    } catch {
      /* jeszcze nie */
    }
    await new Promise((r) => setTimeout(r, 100));
  }
  throw new Error('Serwer nie wystartował');
}

async function zaprzyjaznij(a, b) {
  const g = await zapytaj('GET', '/api/v1/znajomi', { token: a.token });
  assert.equal(g.status, 200, g.tekst);
  const d = await zapytaj('POST', '/api/v1/znajomi/dodaj', { token: b.token, body: { kod: g.json.zaproszenie.kod } });
  assert.equal(d.status, 201, d.tekst);
}

// uruchamia serwer na starej bazie (migracje przy starcie) i zatrzymuje go
async function migrujSerwerem(katalog) {
  const p = spawn(SERWER, [], {
    cwd: path.join(__dirname, '..'),
    env: { ...process.env, PORT: String(PORT + 1), DATA_DIR: katalog, OWNER_EMAIL: '' },
    stdio: ['ignore', 'pipe', 'inherit'],
  });
  const wyjscie = new Promise((r) => p.once('exit', r));
  await new Promise((resolve, reject) => {
    p.stdout.on('data', (d) => String(d).includes('Serwer działa') && resolve());
    p.once('exit', (kod) => reject(new Error('Serwer padł przy migracji, kod ' + kod)));
  });
  p.kill('SIGTERM');
  await wyjscie;
}

async function testMigracjiV4DoV5() {
  const tmpDir = fs.mkdtempSync(path.join(os.tmpdir(), 'kaucjuz-mig-v5-'));
  try {
    const dbFile = path.join(tmpDir, 'kaucjuz.db');
    const stara = new DatabaseSync(dbFile);
    stara.exec(`
      CREATE TABLE uzytkownicy (
        id TEXT PRIMARY KEY, email_hmac BLOB NOT NULL UNIQUE, email_szyfr BLOB NOT NULL,
        haslo TEXT NOT NULL, utworzono INTEGER NOT NULL, ostatnio_aktywny INTEGER NOT NULL,
        zablokowany INTEGER NOT NULL DEFAULT 0, wersja_bonow INTEGER NOT NULL DEFAULT 0,
        imie_szyfr BLOB, nazwisko_szyfr BLOB, data_urodzenia_szyfr BLOB, plec TEXT, rok_urodzenia INTEGER,
        grupa_id TEXT, dolaczyl_do_grupy INTEGER, ranga TEXT NOT NULL DEFAULT 'user'
      );
      CREATE TABLE sieci (id TEXT PRIMARY KEY, nazwa TEXT NOT NULL, litera TEXT NOT NULL, kolor TEXT NOT NULL,
        tylko_placowka INTEGER NOT NULL DEFAULT 0, aktywna INTEGER NOT NULL DEFAULT 1, kolejnosc INTEGER NOT NULL DEFAULT 0);
      CREATE TABLE ustawienia (klucz TEXT PRIMARY KEY, wartosc TEXT NOT NULL);
      CREATE TABLE grupy (id TEXT PRIMARY KEY, nazwa_szyfr BLOB NOT NULL, admin_id TEXT NOT NULL,
        utworzono INTEGER NOT NULL, kod_zaproszenia TEXT UNIQUE, zaproszenie_wygasa INTEGER);
      CREATE TABLE zaproszenia_znajomych (
        uzytkownik_id TEXT PRIMARY KEY REFERENCES uzytkownicy(id) ON DELETE CASCADE,
        kod TEXT NOT NULL UNIQUE, wygasa INTEGER NOT NULL
      );
      -- w prawdziwej bazie v4 tabela istnieje od v3; potrzebuje jej migracja 7
      CREATE TABLE proby_nauki (id TEXT PRIMARY KEY, dzien TEXT NOT NULL, dane TEXT, pola TEXT, szerokosc INTEGER,
        wysokosc INTEGER, status TEXT NOT NULL DEFAULT 'nowe', utworzono INTEGER NOT NULL, zweryfikowano INTEGER);
      INSERT INTO uzytkownicy (id, email_hmac, email_szyfr, haslo, utworzono, ostatnio_aktywny)
      VALUES ('u1', X'01', X'01', 'h', 1, 1);
      INSERT INTO zaproszenia_znajomych (uzytkownik_id, kod, wygasa) VALUES ('u1', 'ABC234', 1000);
      PRAGMA user_version = 4;
    `);
    stara.close();

    await migrujSerwerem(tmpDir);
    const zmigrowana = new DatabaseSync(dbFile);
    assert.equal(zmigrowana.prepare('PRAGMA user_version').get().user_version, 7);
    assert.equal(zmigrowana.prepare('SELECT wygasa FROM zaproszenia_znajomych WHERE uzytkownik_id = ?').get('u1').wygasa, STALE_WYGASA);
    const tabela = zmigrowana.prepare("SELECT name FROM sqlite_master WHERE type='table' AND name='zaproszenia_bezposrednie'").get();
    const tabelaZal = zmigrowana.prepare("SELECT name FROM sqlite_master WHERE type='table' AND name='zgloszenia_zalaczniki'").get();
    assert.ok(tabela);
    assert.ok(tabelaZal);
    zmigrowana.close();
  } finally {
    fs.rmSync(tmpDir, { recursive: true, force: true });
  }
}

async function testy() {
  await testMigracjiV4DoV5();
  const db = new DatabaseSync(path.join(DATA_DIR, 'kaucjuz.db'));
  assert.equal(db.prepare('PRAGMA user_version').get().user_version, 7);
  krok('migracja v5–v7: user_version=7, zaproszenia_bezposrednie i zgloszenia_zalaczniki');

  const ania = await zarejestruj('ania05@example.com', 'Ania', 'Kowalska');
  const bartek = await zarejestruj('bartek05@example.com', 'Bartek', 'Nowak');
  const celina = await zarejestruj('celina05@example.com', 'Celina', 'Wisniewska');
  const obcy = await zarejestruj('obcy05@example.com', 'Olek', 'Obcy');

  // ---------- 1. Stały kod znajomego ----------
  const z1 = await zapytaj('GET', '/api/v1/znajomi', { token: ania.token });
  assert.equal(z1.status, 200, z1.tekst);
  assert.ok(z1.json.zaproszenie, 'GET /znajomi zawsze zwraca kod');
  assert.match(z1.json.zaproszenie.kod, /^[A-HJKMNP-Z2-9]{6}$/);
  assert.equal(z1.json.zaproszenie.wygasa, STALE_WYGASA);
  const z1b = await zapytaj('GET', '/api/v1/znajomi', { token: ania.token });
  assert.equal(z1b.json.zaproszenie.kod, z1.json.zaproszenie.kod);

  const z2 = await zapytaj('POST', '/api/v1/znajomi/zaproszenie', { token: ania.token, body: {} });
  assert.equal(z2.status, 201, z2.tekst);
  assert.notEqual(z2.json.zaproszenie.kod, z1.json.zaproszenie.kod);
  assert.equal(z2.json.zaproszenie.wygasa, STALE_WYGASA);
  assert.equal((await zapytaj('GET', `/api/v1/pub/z/${z1.json.zaproszenie.kod}`)).status, 410);
  assert.equal((await zapytaj('GET', `/api/v1/pub/z/${z2.json.zaproszenie.kod}`)).status, 200);
  krok('stały kod znajomego: automatyczne tworzenie, wygasa=4102444800000, regeneracja unieważnia stary');

  // Ania i Bartek zostają znajomymi
  await zaprzyjaznij(ania, bartek);

  // ---------- 2. Odebrane udostępnienia + DELETE bonu z udostępnienia ----------
  const bon1 = crypto.randomUUID();
  const bon2 = crypto.randomUUID();
  const teraz = Date.now();
  const sync = await zapytaj('POST', '/api/v1/bony/sync', {
    token: ania.token,
    body: {
      bony: [
        { id: bon1, siec: 'biedronka', kwotaGr: 500, termin: '2099-12-31', kod: '5901111111111', typKodu: 'EAN_13', uzyty: false, usuniety: false, zmieniono: teraz },
        { id: bon2, siec: 'lidl', kwotaGr: 800, termin: '2099-12-31', kod: '5902222222222', typKodu: 'EAN_13', uzyty: false, usuniety: false, zmieniono: teraz },
      ],
    },
  });
  assert.equal(sync.status, 200, sync.tekst);

  const ud = await zapytaj('POST', '/api/v1/udostepnienia', {
    token: ania.token,
    body: { bony: [bon1, bon2], dni: 7, dla: bartek.id },
  });
  assert.equal(ud.status, 201, ud.tekst);
  const udId = ud.json.udostepnienie.id;
  const udToken = ud.json.udostepnienie.url.split('/u/')[1];

  let odb = await zapytaj('GET', '/api/v1/udostepnienia/odebrane', { token: bartek.token });
  assert.equal(odb.status, 200);
  assert.equal(odb.json.odebrane.length, 1);
  assert.equal(odb.json.odebrane[0].bony.length, 2);

  // Bartek dodaje kopię bon1 -> bon1 znika z odebranych
  const kopia1Id = crypto.randomUUID();
  const dodKopie1 = await zapytaj('POST', '/api/v1/udostepnienia/dodaj', {
    token: bartek.token,
    body: { token: udToken, bonId: bon1, id: kopia1Id },
  });
  assert.equal(dodKopie1.status, 201, dodKopie1.tekst);

  odb = await zapytaj('GET', '/api/v1/udostepnienia/odebrane', { token: bartek.token });
  assert.equal(odb.json.odebrane.length, 1);
  assert.deepEqual(odb.json.odebrane[0].bony.map((b) => b.id), [bon2]);

  // Bartek dodaje kopię bon2 -> całe udostępnienie znika z odebranych
  const kopia2Id = crypto.randomUUID();
  const dodKopie2 = await zapytaj('POST', '/api/v1/udostepnienia/dodaj', {
    token: bartek.token,
    body: { token: udToken, bonId: bon2, id: kopia2Id },
  });
  assert.equal(dodKopie2.status, 201, dodKopie2.tekst);
  odb = await zapytaj('GET', '/api/v1/udostepnienia/odebrane', { token: bartek.token });
  assert.equal(odb.json.odebrane.length, 0);

  // Bartek usuwa swoją kopię bon2 -> bon2 znów pojawia się w odebranych
  const usunKopie2 = await zapytaj('POST', '/api/v1/bony/sync', {
    token: bartek.token,
    body: { bony: [{ id: kopia2Id, kod: null, uzyty: false, usuniety: true, zmieniono: Date.now() }] },
  });
  assert.equal(usunKopie2.status, 200, usunKopie2.tekst);
  odb = await zapytaj('GET', '/api/v1/udostepnienia/odebrane', { token: bartek.token });
  assert.equal(odb.json.odebrane.length, 1);
  assert.deepEqual(odb.json.odebrane[0].bony.map((b) => b.id), [bon2]);
  krok('udostepnienia/odebrane: pomija bony z tej samej rodziny kopii (usuniety=0) i puste udostępnienia');

  // DELETE /api/v1/udostepnienia/:id/bony/:bonId – błędy uprawnień i ostatni bon
  assert.equal((await zapytaj('DELETE', `/api/v1/udostepnienia/${udId}/bony/${bon1}`)).status, 401);
  const delObcy = await zapytaj('DELETE', `/api/v1/udostepnienia/${udId}/bony/${bon1}`, { token: bartek.token });
  assert.equal(delObcy.status, 404);
  assert.equal(delObcy.json.kod, 'NIE_ZNALEZIONO');
  const delNieMa = await zapytaj('DELETE', `/api/v1/udostepnienia/${udId}/bony/${crypto.randomUUID()}`, { token: ania.token });
  assert.equal(delNieMa.status, 404);

  const del1 = await zapytaj('DELETE', `/api/v1/udostepnienia/${udId}/bony/${bon1}`, { token: ania.token });
  assert.equal(del1.status, 200, del1.tekst);
  assert.deepEqual(del1.json, { ok: true, uniewazniono: false });
  assert.equal((await zapytaj('GET', `/api/v1/pub/u/${udToken}`)).json.bony.length, 1);

  const del2 = await zapytaj('DELETE', `/api/v1/udostepnienia/${udId}/bony/${bon2}`, { token: ania.token });
  assert.equal(del2.status, 200, del2.tekst);
  assert.deepEqual(del2.json, { ok: true, uniewazniono: true });
  assert.equal((await zapytaj('GET', `/api/v1/pub/u/${udToken}`)).status, 410);
  krok('DELETE /udostepnienia/:id/bony/:bonId: uprawnienia 404, usunięcie częściowe i ostatniego bonu');

  // ---------- 3. Jednorazowy kod grupy ----------
  const g1 = await zapytaj('POST', '/api/v1/grupa', { token: ania.token, body: { nazwa: 'Domownicy' } });
  assert.equal(g1.status, 201, g1.tekst);
  const kodGr1 = await zapytaj('POST', '/api/v1/grupa/zaproszenie', { token: ania.token, body: {} });
  assert.equal(kodGr1.status, 200, kodGr1.tekst);
  const kodGrupy = kodGr1.json.zaproszenie.kod;

  const dol1 = await zapytaj('POST', '/api/v1/grupa/dolacz', { token: obcy.token, body: { kod: kodGrupy } });
  assert.equal(dol1.status, 200, dol1.tekst);
  const stanGrupy = await zapytaj('GET', '/api/v1/grupa', { token: ania.token });
  assert.equal(stanGrupy.json.grupa.zaproszenie, null, 'kod grupy znika po pierwszym użyciu');
  assert.equal((await zapytaj('GET', `/api/v1/pub/g/${kodGrupy}`)).status, 410);
  const dol2 = await zapytaj('POST', '/api/v1/grupa/dolacz', { token: celina.token, body: { kod: kodGrupy } });
  assert.equal(dol2.status, 410);
  assert.equal(dol2.json.kod, 'LINK_NIEAKTYWNY');

  // Admin ręcznie wydaje nowy kod (zostawiamy go, by sprawdzić, że przyjęcie zaproszenia w aplikacji go nie zużywa)
  const kodGr2 = await zapytaj('POST', '/api/v1/grupa/zaproszenie', { token: ania.token, body: {} });
  assert.equal(kodGr2.status, 200);
  const aktywnyKodGrupy = kodGr2.json.zaproszenie.kod;
  krok('jednorazowy kod grupy: znika po użyciu, drugie użycie daje 410 LINK_NIEAKTYWNY');

  // ---------- 4. Zaproszenia bezpośrednie w aplikacji ----------
  // Błędy POST /api/v1/zaproszenia
  assert.equal((await zapytaj('POST', '/api/v1/zaproszenia', { body: { typ: 'grupa', dla: bartek.id } })).status, 401);
  assert.equal((await zapytaj('POST', '/api/v1/zaproszenia', { token: ania.token, body: { typ: 'zly', dla: bartek.id } })).status, 400);
  assert.equal((await zapytaj('POST', '/api/v1/zaproszenia', { token: ania.token, body: { typ: 'grupa', dla: ania.id } })).status, 400);
  // bez grupy -> 404
  assert.equal((await zapytaj('POST', '/api/v1/zaproszenia', { token: bartek.token, body: { typ: 'grupa', dla: ania.id } })).status, 404);
  assert.equal((await zapytaj('POST', '/api/v1/zaproszenia', { token: bartek.token, body: { typ: 'znajomy', dla: ania.id } })).status, 404);
  // nie-admin grupy -> 403
  await zaprzyjaznij(obcy, bartek);
  const nieAdmin = await zapytaj('POST', '/api/v1/zaproszenia', { token: obcy.token, body: { typ: 'grupa', dla: bartek.id } });
  assert.equal(nieAdmin.status, 403);
  assert.equal(nieAdmin.json.kod, 'BRAK_UPRAWNIEN');
  // nie-znajomy -> 400
  const nieZnajomy = await zapytaj('POST', '/api/v1/zaproszenia', { token: ania.token, body: { typ: 'grupa', dla: celina.id } });
  assert.equal(nieZnajomy.status, 400);
  assert.equal(nieZnajomy.json.kod, 'NIEPOPRAWNE_DANE');
  // już w grupie -> 409 JUZ_DODANY
  await zaprzyjaznij(ania, obcy);
  const juzWGrupie = await zapytaj('POST', '/api/v1/zaproszenia', { token: ania.token, body: { typ: 'grupa', dla: obcy.id } });
  assert.equal(juzWGrupie.status, 409);
  assert.equal(juzWGrupie.json.kod, 'JUZ_DODANY');

  // Bartek ma bon rodzinny przed dołączeniem przez zaproszenie
  const bonBartka = crypto.randomUUID();
  await zapytaj('POST', '/api/v1/bony/sync', {
    token: bartek.token,
    body: { bony: [{ id: bonBartka, kod: '5903333333333', uzyty: false, usuniety: false, rodzinny: true, zmieniono: Date.now() }] },
  });
  const wersjaPrzedBartkiem = (await zapytaj('GET', '/api/v1/bony', { token: ania.token })).json.wersja;

  // Ania zaprasza Bartka do grupy
  const zapGr = await zapytaj('POST', '/api/v1/zaproszenia', { token: ania.token, body: { typ: 'grupa', dla: bartek.id } });
  assert.equal(zapGr.status, 201, zapGr.tekst);
  const zapGrId = zapGr.json.id;
  // duplikat czekającego zaproszenia -> 409 JUZ_DODANY
  assert.equal((await zapytaj('POST', '/api/v1/zaproszenia', { token: ania.token, body: { typ: 'grupa', dla: bartek.id } })).status, 409);

  // GET /api/v1/zaproszenia u Ani i Bartka
  const listaAni = await zapytaj('GET', '/api/v1/zaproszenia', { token: ania.token });
  assert.equal(listaAni.status, 200);
  assert.deepEqual(listaAni.json.wyslane, [{ id: zapGrId, typ: 'grupa', dla: bartek.id }]);
  const listaBartka = await zapytaj('GET', '/api/v1/zaproszenia', { token: bartek.token });
  assert.equal(listaBartka.json.odebrane.length, 1);
  assert.equal(listaBartka.json.odebrane[0].id, zapGrId);
  assert.equal(listaBartka.json.odebrane[0].typ, 'grupa');
  assert.deepEqual(listaBartka.json.odebrane[0].od, { id: ania.id, imie: 'Ania K.' });
  assert.equal(listaBartka.json.odebrane[0].grupa, 'Domownicy');
  assert.equal(typeof listaBartka.json.odebrane[0].utworzono, 'number');

  // Obcy i nadawca nie mogą usunąć ani przyjąć cudzego zaproszenia
  assert.equal((await zapytaj('DELETE', `/api/v1/zaproszenia/${zapGrId}`, { token: celina.token })).status, 404);
  assert.equal((await zapytaj('POST', `/api/v1/zaproszenia/${zapGrId}/przyjmij`, { token: celina.token })).status, 410);
  assert.equal((await zapytaj('POST', `/api/v1/zaproszenia/${zapGrId}/przyjmij`, { token: ania.token })).status, 410);

  // Bartek przyjmuje zaproszenie do grupy
  const przyjGr = await zapytaj('POST', `/api/v1/zaproszenia/${zapGrId}/przyjmij`, { token: bartek.token, body: {} });
  assert.equal(przyjGr.status, 200, przyjGr.tekst);
  assert.deepEqual(przyjGr.json, { ok: true });
  // Podbita wersja bonu rodzinnego Bartka i nienaruszony kod grupy
  const noweBonyAni = await zapytaj('GET', `/api/v1/bony?od=${wersjaPrzedBartkiem}`, { token: ania.token });
  assert.ok(noweBonyAni.json.bony.some((b) => b.id === bonBartka), 'Ania dostaje bon rodzinny Bartka');
  assert.equal((await zapytaj('GET', '/api/v1/grupa', { token: ania.token })).json.grupa.zaproszenie.kod, aktywnyKodGrupy);
  krok('zaproszenia grupa: tworzenie, lista, ochrona uprawnień, przyjęcie z podbiciem bonów i bez zużycia kodu');

  // ---------- 5. Zaproszenie typu znajomy + odrzucenie/wycofanie ----------
  // Celina dołącza kodem do grupy (nie zna jeszcze Bartka)
  assert.equal((await zapytaj('POST', '/api/v1/grupa/dolacz', { token: celina.token, body: { kod: aktywnyKodGrupy } })).status, 200);
  // Bartek i Olek są w grupie i już są znajomymi -> 409 JUZ_DODANY
  assert.equal((await zapytaj('POST', '/api/v1/zaproszenia', { token: bartek.token, body: { typ: 'znajomy', dla: obcy.id } })).status, 409);
  // Inny użytkownik spoza grupy -> 400
  const poza = await zarejestruj('poza05@example.com', 'Pawel', 'Poza');
  assert.equal((await zapytaj('POST', '/api/v1/zaproszenia', { token: bartek.token, body: { typ: 'znajomy', dla: poza.id } })).status, 400);

  // Bartek zaprasza Celinę (typ znajomy) i wycofuje (DELETE)
  const zapZnTmp = await zapytaj('POST', '/api/v1/zaproszenia', { token: bartek.token, body: { typ: 'znajomy', dla: celina.id } });
  assert.equal(zapZnTmp.status, 201, zapZnTmp.tekst);
  assert.equal((await zapytaj('GET', '/api/v1/zaproszenia', { token: celina.token })).json.odebrane[0].grupa, null);
  assert.equal((await zapytaj('DELETE', `/api/v1/zaproszenia/${zapZnTmp.json.id}`, { token: bartek.token })).status, 200);
  assert.equal((await zapytaj('DELETE', `/api/v1/zaproszenia/${zapZnTmp.json.id}`, { token: celina.token })).status, 404);

  // Bartek zaprasza Celinę ponownie, Celina przyjmuje
  const zapZn = await zapytaj('POST', '/api/v1/zaproszenia', { token: bartek.token, body: { typ: 'znajomy', dla: celina.id } });
  assert.equal(zapZn.status, 201, zapZn.tekst);
  const przyjZn = await zapytaj('POST', `/api/v1/zaproszenia/${zapZn.json.id}/przyjmij`, { token: celina.token, body: {} });
  assert.equal(przyjZn.status, 200, przyjZn.tekst);
  const znajomiCeliny = await zapytaj('GET', '/api/v1/znajomi', { token: celina.token });
  assert.ok(znajomiCeliny.json.znajomi.some((z) => z.id === bartek.id));
  krok('zaproszenia znajomy: walidacja, wycofanie, przyjęcie tworzy znajomość');

  // ---------- 6. Rozłączenia, wygasanie, limity, grupa pełna, już w grupie ----------
  // Zaproszenie typu grupa do poza, następnie Ania usuwa poza z grupy? (poza jest znajomym Ani i w osobnej grupie)
  await zaprzyjaznij(ania, poza);
  const zapPoza = await zapytaj('POST', '/api/v1/zaproszenia', { token: ania.token, body: { typ: 'grupa', dla: poza.id } });
  assert.equal(zapPoza.status, 201);

  // Poza zakłada własną grupę -> próba przyjęcia daje 409 JUZ_W_GRUPIE
  assert.equal((await zapytaj('POST', '/api/v1/grupa', { token: poza.token, body: { nazwa: 'Inna' } })).status, 201);
  const rJuz = await zapytaj('POST', `/api/v1/zaproszenia/${zapPoza.json.id}/przyjmij`, { token: poza.token, body: {} });
  assert.equal(rJuz.status, 409);
  assert.equal(rJuz.json.kod, 'JUZ_W_GRUPIE');

  // Usunięcie z listy znajomych kasuje oczekujące zaproszenia między tymi osobami
  assert.equal((await zapytaj('DELETE', `/api/v1/znajomi/${poza.id}`, { token: ania.token })).status, 200);
  assert.equal((await zapytaj('GET', '/api/v1/zaproszenia', { token: poza.token })).json.odebrane.length, 0);
  assert.equal((await zapytaj('POST', `/api/v1/zaproszenia/${zapPoza.json.id}/przyjmij`, { token: poza.token, body: {} })).status, 410);
  krok('usunięcie znajomego kasuje oczekujące zaproszenia; JUZ_W_GRUPIE daje 409');

  // Zaproszenie znika z GET gdy nadawca przestaje spełniać warunki + wygaśnięcie daje 410
  const m1 = await zarejestruj('m1_05@example.com', 'Marek', 'Jeden');
  const m2 = await zarejestruj('m2_05@example.com', 'Michal', 'Dwa');
  await zaprzyjaznij(m1, m2);
  await zapytaj('POST', '/api/v1/grupa', { token: m1.token, body: { nazwa: 'Testowa' } });
  const zWyg = await zapytaj('POST', '/api/v1/zaproszenia', { token: m1.token, body: { typ: 'grupa', dla: m2.id } });
  assert.equal(zWyg.status, 201);
  db.prepare('UPDATE zaproszenia_bezposrednie SET wygasa = ? WHERE id = ?').run(Date.now() - 1000, zWyg.json.id);
  assert.equal((await zapytaj('GET', '/api/v1/zaproszenia', { token: m2.token })).json.odebrane.length, 0);
  assert.equal((await zapytaj('POST', `/api/v1/zaproszenia/${zWyg.json.id}/przyjmij`, { token: m2.token, body: {} })).status, 410);

  // Ponowne zaproszenie po wygaśnięciu działa, potem m1 opuszcza grupę -> zaproszenie nieaktywne
  const zPon = await zapytaj('POST', '/api/v1/zaproszenia', { token: m1.token, body: { typ: 'grupa', dla: m2.id } });
  assert.equal(zPon.status, 201);
  await zapytaj('POST', '/api/v1/grupa/opusc', { token: m1.token, body: {} });
  assert.equal((await zapytaj('GET', '/api/v1/zaproszenia', { token: m2.token })).json.odebrane.length, 0);
  assert.equal((await zapytaj('POST', `/api/v1/zaproszenia/${zPon.json.id}/przyjmij`, { token: m2.token, body: {} })).status, 410);

  // Pełna grupa (8 osób) -> GRUPA_PELNA przy /przyjmij i 400 przy POST
  const gPelnaId = db.prepare('SELECT grupa_id FROM uzytkownicy WHERE id = ?').get(ania.id).grupa_id;
  for (let i = 0; i < 4; i++) {
    const uid = crypto.randomUUID();
    db.prepare(
      "INSERT INTO uzytkownicy (id, email_hmac, email_szyfr, haslo, utworzono, ostatnio_aktywny, grupa_id, dolaczyl_do_grupy) VALUES (?, ?, X'01', 'h', 1, 1, ?, ?)"
    ).run(uid, crypto.randomBytes(16), gPelnaId, Date.now());
  }
  // Ania ma już 8 członków: przed zapełnieniem wyślijmy zaproszenie dla m1 -> po zapełnieniu /przyjmij daje 409 GRUPA_PELNA
  // (usunąć 1 tymczasowo, wysłać zaproszenie, przywrócić)
  const tempU = db.prepare('SELECT id FROM uzytkownicy WHERE grupa_id = ? AND id != ? LIMIT 1').get(gPelnaId, ania.id);
  db.prepare('UPDATE uzytkownicy SET grupa_id = NULL WHERE id = ?').run(tempU.id);
  await zaprzyjaznij(ania, m1);
  const zapPrzedPelna = await zapytaj('POST', '/api/v1/zaproszenia', { token: ania.token, body: { typ: 'grupa', dla: m1.id } });
  assert.equal(zapPrzedPelna.status, 201);
  db.prepare('UPDATE uzytkownicy SET grupa_id = ? WHERE id = ?').run(gPelnaId, tempU.id);
  const rPelnaPrzyj = await zapytaj('POST', `/api/v1/zaproszenia/${zapPrzedPelna.json.id}/przyjmij`, { token: m1.token, body: {} });
  assert.equal(rPelnaPrzyj.status, 409);
  assert.equal(rPelnaPrzyj.json.kod, 'GRUPA_PELNA');
  await zaprzyjaznij(ania, m2);
  assert.equal((await zapytaj('POST', '/api/v1/zaproszenia', { token: ania.token, body: { typ: 'grupa', dla: m2.id } })).status, 400);

  // Limit znajomych (50) przy przyjmowaniu zaproszenia znajomy -> 400 NIEPOPRAWNE_DANE
  // Używamy celina i poza (nie są znajomymi) w nowej grupie testowej
  const grpLimitId = crypto.randomUUID();
  db.prepare('INSERT INTO grupy (id, nazwa_szyfr, admin_id, utworzono) VALUES (?, ?, ?, ?)').run(grpLimitId, Buffer.from([0]), poza.id, Date.now());
  db.prepare('UPDATE uzytkownicy SET grupa_id = ?, dolaczyl_do_grupy = ? WHERE id = ?').run(grpLimitId, Date.now(), poza.id);
  db.prepare('UPDATE uzytkownicy SET grupa_id = ?, dolaczyl_do_grupy = ? WHERE id = ?').run(grpLimitId, Date.now(), celina.id);
  const zapLim = await zapytaj('POST', '/api/v1/zaproszenia', { token: poza.token, body: { typ: 'znajomy', dla: celina.id } });
  assert.equal(zapLim.status, 201, zapLim.tekst);
  for (let i = 0; i < 50; i++) {
    const fid = crypto.randomUUID();
    db.prepare(
      "INSERT INTO uzytkownicy (id, email_hmac, email_szyfr, haslo, utworzono, ostatnio_aktywny) VALUES (?, ?, X'01', 'h', 1, 1)"
    ).run(fid, crypto.randomBytes(16));
    db.prepare('INSERT INTO znajomi (a_id, b_id, utworzono) VALUES (?, ?, 1), (?, ?, 1)').run(poza.id, fid, fid, poza.id);
  }
  const rLimPrzyj = await zapytaj('POST', `/api/v1/zaproszenia/${zapLim.json.id}/przyjmij`, { token: celina.token, body: {} });
  assert.equal(rLimPrzyj.status, 400);
  assert.equal(rLimPrzyj.json.kod, 'NIEPOPRAWNE_DANE');
  krok('wygasanie, utrata warunków nadawcy, GRUPA_PELNA i limit 50 znajomych');

  // Limit 429 ZA_DUZO_PROB
  const spammer = await zarejestruj('spam05@example.com', 'Spam', 'Test');
  await zapytaj('POST', '/api/v1/grupa', { token: spammer.token, body: { nazwa: 'Spam' } });
  let trafiono429 = false;
  for (let i = 0; i < 35; i++) {
    const r = await zapytaj('POST', '/api/v1/zaproszenia', { token: spammer.token, body: { typ: 'znajomy', dla: celina.id } });
    if (r.status === 429) {
      assert.equal(r.json.kod, 'ZA_DUZO_PROB');
      trafiono429 = true;
      break;
    }
  }
  assert.ok(trafiono429, 'limit wysyłania zaproszeń powinien zwrócić 429 ZA_DUZO_PROB');
  krok('limit prób: POST /api/v1/zaproszenia zwraca 429 ZA_DUZO_PROB');

  // Punkt 1 recenzji: dołączenie kodem i opuszczenie/wyrzucenie z grupy kasuje zaproszenie typu grupa
  // Reużywamy m1 i m2 (są znajomymi i bez grupy po linii 417)
  assert.equal((await zapytaj('POST', '/api/v1/grupa', { token: m1.token, body: { nazwa: 'P1Grupa' } })).status, 201);
  const kodP1a = (await zapytaj('POST', '/api/v1/grupa/zaproszenie', { token: m1.token, body: {} })).json.zaproszenie.kod;
  const zapP1a = await zapytaj('POST', '/api/v1/zaproszenia', { token: m1.token, body: { typ: 'grupa', dla: m2.id } });
  assert.equal(zapP1a.status, 201, zapP1a.tekst);
  // m2 dołącza jednorazowym kodem, potem zostaje wyrzucony
  assert.equal((await zapytaj('POST', '/api/v1/grupa/dolacz', { token: m2.token, body: { kod: kodP1a } })).status, 200);
  assert.equal((await zapytaj('DELETE', `/api/v1/grupa/czlonkowie/${m2.id}`, { token: m1.token })).status, 200);
  assert.equal((await zapytaj('GET', '/api/v1/zaproszenia', { token: m2.token })).json.odebrane.length, 0);
  assert.equal((await zapytaj('POST', `/api/v1/zaproszenia/${zapP1a.json.id}/przyjmij`, { token: m2.token, body: {} })).status, 410);
  assert.equal(db.prepare('SELECT COUNT(*) AS n FROM zaproszenia_bezposrednie WHERE id = ?').get(zapP1a.json.id).n, 0);

  // Ponowne zaproszenie po wyrzuceniu działa; potem dołączenie kodem i dobrowolne opuszczenie grupy
  const kodP1b = (await zapytaj('POST', '/api/v1/grupa/zaproszenie', { token: m1.token, body: {} })).json.zaproszenie.kod;
  const zapP1b = await zapytaj('POST', '/api/v1/zaproszenia', { token: m1.token, body: { typ: 'grupa', dla: m2.id } });
  assert.equal(zapP1b.status, 201, zapP1b.tekst);
  assert.equal((await zapytaj('POST', '/api/v1/grupa/dolacz', { token: m2.token, body: { kod: kodP1b } })).status, 200);
  assert.equal((await zapytaj('POST', '/api/v1/grupa/opusc', { token: m2.token, body: {} })).status, 200);
  assert.equal((await zapytaj('GET', '/api/v1/zaproszenia', { token: m2.token })).json.odebrane.length, 0);
  assert.equal((await zapytaj('POST', `/api/v1/zaproszenia/${zapP1b.json.id}/przyjmij`, { token: m2.token, body: {} })).status, 410);
  assert.equal(db.prepare('SELECT COUNT(*) AS n FROM zaproszenia_bezposrednie WHERE id = ?').get(zapP1b.json.id).n, 0);
  // Wysłanie kolejnego zaproszenia po dobrowolnym odejściu nie daje 409
  const zapP1c = await zapytaj('POST', '/api/v1/zaproszenia', { token: m1.token, body: { typ: 'grupa', dla: m2.id } });
  assert.equal(zapP1c.status, 201, zapP1c.tekst);
  assert.equal((await zapytaj('POST', '/api/v1/grupa/opusc', { token: m1.token, body: {} })).status, 200);
  krok('zaproszenia grupa: usunięcie przy dołączeniu kodem, wyrzuceniu i opuszczeniu grupy');

  // Punkt 3 recenzji: przekazanie admina lub opuszczenie grupy przez admina kasuje wysłane zaproszenia typu grupa
  assert.equal((await zapytaj('POST', '/api/v1/grupa/opusc', { token: celina.token, body: {} })).status, 200);
  const p3Grp = await zapytaj('POST', '/api/v1/grupa', { token: m1.token, body: { nazwa: 'P3Grupa' } });
  assert.equal(p3Grp.status, 201, p3Grp.tekst);
  const p3GrpId = p3Grp.json.grupa.id;
  const kodP3 = (await zapytaj('POST', '/api/v1/grupa/zaproszenie', { token: m1.token, body: {} })).json.zaproszenie.kod;
  assert.equal((await zapytaj('POST', '/api/v1/grupa/dolacz', { token: celina.token, body: { kod: kodP3 } })).status, 200);

  const zapP3Przekaz = await zapytaj('POST', '/api/v1/zaproszenia', { token: m1.token, body: { typ: 'grupa', dla: m2.id } });
  assert.equal(zapP3Przekaz.status, 201, zapP3Przekaz.tekst);
  assert.equal((await zapytaj('POST', '/api/v1/grupa/admin', { token: m1.token, body: { id: celina.id } })).status, 200);
  assert.equal(
    db.prepare("SELECT COUNT(*) AS n FROM zaproszenia_bezposrednie WHERE typ = 'grupa' AND grupa_id = ?").get(p3GrpId).n,
    0
  );
  assert.equal((await zapytaj('GET', '/api/v1/zaproszenia', { token: m1.token })).json.wyslane.length, 0);
  assert.equal((await zapytaj('GET', '/api/v1/zaproszenia', { token: m2.token })).json.odebrane.length, 0);
  assert.equal((await zapytaj('POST', `/api/v1/zaproszenia/${zapP3Przekaz.json.id}/przyjmij`, { token: m2.token, body: {} })).status, 410);

  // Zwrot admina, nowe zaproszenie i opuszczenie grupy przez admina -> skasowane w bazie, nie blokują limitu w nowej grupie
  assert.equal((await zapytaj('POST', '/api/v1/grupa/admin', { token: celina.token, body: { id: m1.id } })).status, 200);
  const zapP3Opusc = await zapytaj('POST', '/api/v1/zaproszenia', { token: m1.token, body: { typ: 'grupa', dla: m2.id } });
  assert.equal(zapP3Opusc.status, 201, zapP3Opusc.tekst);
  assert.equal((await zapytaj('POST', '/api/v1/grupa/opusc', { token: m1.token, body: {} })).status, 200);
  assert.equal(
    db.prepare("SELECT COUNT(*) AS n FROM zaproszenia_bezposrednie WHERE typ = 'grupa' AND grupa_id = ?").get(p3GrpId).n,
    0
  );
  assert.equal(
    db.prepare("SELECT COUNT(*) AS n FROM zaproszenia_bezposrednie WHERE od_id = ? AND typ = 'grupa'").get(m1.id).n,
    0
  );
  assert.equal((await zapytaj('GET', '/api/v1/zaproszenia', { token: m2.token })).json.odebrane.length, 0);
  assert.equal((await zapytaj('POST', `/api/v1/zaproszenia/${zapP3Opusc.json.id}/przyjmij`, { token: m2.token, body: {} })).status, 410);
  assert.equal((await zapytaj('POST', '/api/v1/grupa', { token: m1.token, body: { nazwa: 'P3Nowa' } })).status, 201);
  assert.equal((await zapytaj('POST', '/api/v1/zaproszenia', { token: m1.token, body: { typ: 'grupa', dla: m2.id } })).status, 201);
  krok('zaproszenia grupa: kasowanie przy przekazaniu admina i opuszczeniu grupy przez admina');

  // ---------- 7. Załączniki do zgłoszeń ----------
  const wlasciciel = await zarejestruj('wlasciciel@example.com', 'Owner', 'Test');
  const logAdm = await zapytaj('POST', '/api/v1/admin/logowanie', {
    body: { email: 'wlasciciel@example.com', haslo: 'haslo12345' },
  });
  assert.equal(logAdm.status, 200, logAdm.tekst);
  const admCookie = logAdm.naglowki.getSetCookie()[0].split(';')[0];
  const admCsrf = logAdm.json.csrf;

  const zg1 = await zapytaj('POST', '/api/v1/zgloszenia', {
    token: ania.token,
    body: { typ: 'blad', tresc: 'Problem z załącznikami', wersjaApp: '0.5.0' },
  });
  assert.equal(zg1.status, 201, zg1.tekst);
  const zg1Id = zg1.json.zgloszenie.id;

  const jpeg = Buffer.concat([Buffer.from([0xff, 0xd8, 0xff, 0xe0, 0x00, 0x10]), Buffer.from('JFIF_SEKRETNY_JPEG')]);
  const png = Buffer.concat([Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]), Buffer.from('IHDR_SEKRETNY_PNG')]);
  const webp = Buffer.concat([Buffer.from('RIFF'), Buffer.from([0x20, 0x00, 0x00, 0x00]), Buffer.from('WEBP'), Buffer.from('VP8 SEKRET')]);
  const mp4 = Buffer.concat([Buffer.from([0x00, 0x00, 0x00, 0x18]), Buffer.from('ftypisom'), Buffer.from('\x00\x00\x02\x00isomiso2SEKRET_MP4')]);

  // brak autoryzacji i obcy użytkownik
  assert.equal(
    (await zapytaj('POST', `/api/v1/zgloszenia/${zg1Id}/zalaczniki`, { body: jpeg, naglowki: { 'Content-Type': 'image/jpeg' } })).status,
    401
  );
  const rObcy = await zapytaj('POST', `/api/v1/zgloszenia/${zg1Id}/zalaczniki`, {
    token: bartek.token,
    body: jpeg,
    naglowki: { 'Content-Type': 'image/jpeg' },
  });
  assert.equal(rObcy.status, 404);
  assert.equal(rObcy.json.kod, 'NIE_ZNALEZIONO');

  // zły typ, pusty plik, złe sygnatury
  const rZlyTyp = await zapytaj('POST', `/api/v1/zgloszenia/${zg1Id}/zalaczniki`, {
    token: ania.token,
    body: Buffer.from('hello'),
    naglowki: { 'Content-Type': 'text/plain' },
  });
  assert.equal(rZlyTyp.status, 400);
  assert.equal(rZlyTyp.json.kod, 'NIEPOPRAWNE_DANE');

  const rPusty = await zapytaj('POST', `/api/v1/zgloszenia/${zg1Id}/zalaczniki`, {
    token: ania.token,
    body: Buffer.alloc(0),
    naglowki: { 'Content-Type': 'image/jpeg' },
  });
  assert.equal(rPusty.status, 400);
  assert.equal(rPusty.json.kod, 'NIEPOPRAWNE_DANE');

  for (const [typ, zleDane] of [
    ['image/jpeg', png],
    ['image/png', jpeg],
    ['image/webp', Buffer.from('RIFF\x00\x00\x00\x00WAVE1234')],
    ['video/mp4', Buffer.from('\x00\x00\x00\x18moov12345678')],
  ]) {
    const rZlaSyg = await zapytaj('POST', `/api/v1/zgloszenia/${zg1Id}/zalaczniki`, {
      token: ania.token,
      body: zleDane,
      naglowki: { 'Content-Type': typ },
    });
    assert.equal(rZlaSyg.status, 400, `zła sygnatura dla ${typ}`);
    assert.equal(rZlaSyg.json.kod, 'NIEPOPRAWNE_DANE');
  }
  krok('załączniki: autoryzacja, obcy użytkownik 404, typ, pusty plik i sprawdzanie sygnatur');

  // >10 MB (zarówno przez Content-Length jak i strumieniowo bez zaufania Content-Length)
  const zaDuzy = Buffer.concat([Buffer.from([0xff, 0xd8, 0xff, 0xe0]), Buffer.alloc(10 * 1024 * 1024 - 3, 0x41)]);
  assert.equal(zaDuzy.length, 10 * 1024 * 1024 + 1);
  const rZaDuzy = await zapytaj('POST', `/api/v1/zgloszenia/${zg1Id}/zalaczniki`, {
    token: ania.token,
    body: zaDuzy,
    naglowki: { 'Content-Type': 'image/jpeg' },
  });
  assert.equal(rZaDuzy.status, 413);
  assert.equal(rZaDuzy.json.kod, 'ZA_DUZY_PLIK');

  const kawalek1MB = Buffer.alloc(1024 * 1024, 0x42);
  const rKlamliweCL = await wyslijStrumien(`/api/v1/zgloszenia/${zg1Id}/zalaczniki`, {
    token: ania.token,
    contentType: 'image/jpeg',
    kawalki: [Buffer.from([0xff, 0xd8, 0xff, 0xe0]), ...Array.from({ length: 11 }, () => kawalek1MB)],
  });
  assert.equal(rKlamliweCL.status, 413, rKlamliweCL.tekst);
  assert.equal(rKlamliweCL.json.kod, 'ZA_DUZY_PLIK');
  krok('załączniki: limit 10 MB egzekwowany w trakcie czytania body (413 ZA_DUZY_PLIK)');

  // 5 poprawnych plików (JPEG, PNG, WebP, MP4, JPEG) + 6. odrzucony
  const wgrane = [];
  for (const [typ, dane] of [
    ['image/jpeg', jpeg],
    ['image/png', png],
    ['image/webp', webp],
    ['video/mp4', mp4],
    ['image/jpeg', jpeg],
  ]) {
    const r = await zapytaj('POST', `/api/v1/zgloszenia/${zg1Id}/zalaczniki`, {
      token: ania.token,
      body: dane,
      naglowki: { 'Content-Type': typ },
    });
    assert.equal(r.status, 201, r.tekst);
    assert.equal(r.json.ok, true);
    assert.match(r.json.id, /^[0-9a-f-]{36}$/);
    wgrane.push({ id: r.json.id, typ, dane });
  }

  const rSzosty = await zapytaj('POST', `/api/v1/zgloszenia/${zg1Id}/zalaczniki`, {
    token: ania.token,
    body: jpeg,
    naglowki: { 'Content-Type': 'image/jpeg' },
  });
  assert.equal(rSzosty.status, 400);
  assert.equal(rSzosty.json.kod, 'NIEPOPRAWNE_DANE');

  // Pliki na dysku zaszyfrowane i nazwy losowe (UUID.enc)
  const katZal = path.join(DATA_DIR, 'zalaczniki');
  const plikiNaDysku = fs.readdirSync(katZal);
  assert.equal(plikiNaDysku.length, 5);
  for (const p of plikiNaDysku) {
    assert.match(p, /^[0-9a-f-]{36}\.enc$/);
    const zaw = fs.readFileSync(path.join(katZal, p));
    assert.ok(!zaw.includes(Buffer.from('SEKRET')), 'załącznik na dysku musi być zaszyfrowany');
  }
  krok('załączniki: 4 dozwolone typy, szyfrowanie na dysku z losowymi nazwami, 6. plik odrzucony (400)');

  // Pobieranie przez nie-admina odrzucone; admin widzi listę i pobiera z bezpiecznymi nagłówkami + Range
  const zalIdJpeg = wgrane[0].id;
  const zalIdMp4 = wgrane[3].id;
  assert.equal((await zapytaj('GET', `/api/v1/admin/zgloszenia/${zg1Id}/zalaczniki/${zalIdJpeg}`)).status, 401);
  assert.equal(
    (await zapytaj('GET', `/api/v1/admin/zgloszenia/${zg1Id}/zalaczniki/${zalIdJpeg}`, { token: ania.token })).status,
    401
  );

  const listaZgAdm = await zapytaj('GET', '/api/v1/admin/zgloszenia', { cookie: admCookie });
  assert.equal(listaZgAdm.status, 200);
  const zg1Adm = listaZgAdm.json.zgloszenia.find((z) => z.id === zg1Id);
  assert.ok(zg1Adm);
  assert.equal(zg1Adm.zalaczniki.length, 5);
  assert.equal(zg1Adm.zalaczniki[0].plik, undefined);

  const pobrJpeg = await zapytaj('GET', `/api/v1/admin/zgloszenia/${zg1Id}/zalaczniki/${zalIdJpeg}`, {
    cookie: admCookie,
    surowe: true,
  });
  assert.equal(pobrJpeg.status, 200);
  assert.ok(pobrJpeg.bufor.equals(jpeg));
  assert.equal(pobrJpeg.naglowki.get('content-type'), 'image/jpeg');
  assert.equal(pobrJpeg.naglowki.get('x-content-type-options'), 'nosniff');
  assert.match(pobrJpeg.naglowki.get('content-disposition'), /^inline; filename="zalacznik-[0-9a-f-]{36}\.jpg"$/);
  assert.equal(pobrJpeg.naglowki.get('cache-control'), 'no-store');

  const pobrZal = await zapytaj('GET', `/api/v1/admin/zgloszenia/${zg1Id}/zalaczniki/${zalIdMp4}?pobierz=1`, {
    cookie: admCookie,
    surowe: true,
  });
  assert.equal(pobrZal.status, 200);
  assert.ok(pobrZal.bufor.equals(mp4));
  assert.equal(pobrZal.naglowki.get('content-type'), 'video/mp4');
  assert.match(pobrZal.naglowki.get('content-disposition'), /^attachment; filename="zalacznik-[0-9a-f-]{36}\.mp4"$/);

  const pobrRange = await zapytaj('GET', `/api/v1/admin/zgloszenia/${zg1Id}/zalaczniki/${zalIdMp4}`, {
    cookie: admCookie,
    naglowki: { Range: 'bytes=4-7' },
    surowe: true,
  });
  assert.equal(pobrRange.status, 206);
  assert.equal(pobrRange.bufor.toString('ascii'), 'ftyp');
  assert.equal(pobrRange.naglowki.get('content-range'), `bytes 4-7/${mp4.length}`);
  krok('załączniki: dostęp tylko dla admina, bezpieczne nagłówki, Range i deszyfrowanie');

  // Kasowanie po zamknięciu (zrobione / odrzucone)
  const zamknijZrobione = await zapytaj('PUT', `/api/v1/admin/zgloszenia/${zg1Id}`, {
    cookie: admCookie,
    csrf: admCsrf,
    body: { status: 'zrobione' },
  });
  assert.equal(zamknijZrobione.status, 200);
  assert.deepEqual(zamknijZrobione.json.zgloszenie.zalaczniki, []);
  assert.equal(fs.readdirSync(katZal).length, 0);
  assert.equal(db.prepare('SELECT COUNT(*) AS n FROM zgloszenia_zalaczniki WHERE zgloszenie_id = ?').get(zg1Id).n, 0);
  assert.equal(
    (await zapytaj('GET', `/api/v1/admin/zgloszenia/${zg1Id}/zalaczniki/${zalIdJpeg}`, { cookie: admCookie })).status,
    404
  );
  // Próba dodania do zamkniętego zgłoszenia -> 400 NIEPOPRAWNE_DANE
  const rDoZamknietego = await zapytaj('POST', `/api/v1/zgloszenia/${zg1Id}/zalaczniki`, {
    token: ania.token,
    body: jpeg,
    naglowki: { 'Content-Type': 'image/jpeg' },
  });
  assert.equal(rDoZamknietego.status, 400);
  assert.equal(rDoZamknietego.json.kod, 'NIEPOPRAWNE_DANE');

  // Zgłoszenie 2 -> dokładne 10 MB przechodzi, a potem odrzucone kasuje oba załączniki
  const zg2Id = (await zapytaj('POST', '/api/v1/zgloszenia', { token: ania.token, body: { typ: 'inne', tresc: 'Do odrzucenia' } })).json.zgloszenie.id;
  assert.equal(
    (await zapytaj('POST', `/api/v1/zgloszenia/${zg2Id}/zalaczniki`, { token: ania.token, body: png, naglowki: { 'Content-Type': 'image/png' } })).status,
    201
  );
  const dokladne10MB = Buffer.concat([Buffer.from([0xff, 0xd8, 0xff, 0xe0]), Buffer.alloc(10 * 1024 * 1024 - 4, 0x43)]);
  assert.equal(dokladne10MB.length, 10 * 1024 * 1024);
  const rDokladne = await zapytaj('POST', `/api/v1/zgloszenia/${zg2Id}/zalaczniki`, {
    token: ania.token,
    body: dokladne10MB,
    naglowki: { 'Content-Type': 'image/jpeg' },
  });
  assert.equal(rDokladne.status, 201, rDokladne.tekst);
  const pobr10MB = await zapytaj('GET', `/api/v1/admin/zgloszenia/${zg2Id}/zalaczniki/${rDokladne.json.id}`, {
    cookie: admCookie,
    surowe: true,
  });
  assert.equal(pobr10MB.status, 200);
  assert.equal(pobr10MB.bufor.length, dokladne10MB.length);
  assert.equal(fs.readdirSync(katZal).length, 2);
  assert.equal(
    (await zapytaj('PUT', `/api/v1/admin/zgloszenia/${zg2Id}`, { cookie: admCookie, csrf: admCsrf, body: { status: 'odrzucone' } })).status,
    200
  );
  assert.equal(fs.readdirSync(katZal).length, 0);
  krok('załączniki: kasowanie z bazy i dysku po zamknięciu zgłoszenia (zrobione/odrzucone)');

  // Kasowanie po usunięciu zgłoszenia (admin)
  const zg3Id = (await zapytaj('POST', '/api/v1/zgloszenia', { token: ania.token, body: { typ: 'inne', tresc: 'Do usunięcia' } })).json.zgloszenie.id;
  assert.equal(
    (await zapytaj('POST', `/api/v1/zgloszenia/${zg3Id}/zalaczniki`, { token: ania.token, body: webp, naglowki: { 'Content-Type': 'image/webp' } })).status,
    201
  );
  assert.equal(fs.readdirSync(katZal).length, 1);
  assert.equal((await zapytaj('DELETE', `/api/v1/admin/zgloszenia/${zg3Id}`, { cookie: admCookie, csrf: admCsrf })).status, 200);
  assert.equal(fs.readdirSync(katZal).length, 0);

  // Kasowanie po usunięciu konta (przez użytkownika i przez admina)
  const zg4Id = (await zapytaj('POST', '/api/v1/zgloszenia', { token: ania.token, body: { typ: 'blad', tresc: 'Konto usunie się samo' } })).json.zgloszenie.id;
  assert.equal(
    (await zapytaj('POST', `/api/v1/zgloszenia/${zg4Id}/zalaczniki`, { token: ania.token, body: webp, naglowki: { 'Content-Type': 'image/webp' } })).status,
    201
  );
  assert.equal(fs.readdirSync(katZal).length, 1);
  const delAnia = await zapytaj('DELETE', '/api/v1/ja', { token: ania.token, body: { haslo: 'haslo12345' } });
  assert.equal(delAnia.status, 200, delAnia.tekst);
  assert.equal(fs.readdirSync(katZal).length, 0);
  assert.equal(db.prepare('SELECT COUNT(*) AS n FROM zgloszenia_zalaczniki WHERE zgloszenie_id = ?').get(zg4Id).n, 0);

  const zg5Id = (await zapytaj('POST', '/api/v1/zgloszenia', { token: bartek.token, body: { typ: 'blad', tresc: 'Konto usunie admin' } })).json.zgloszenie.id;
  assert.equal(
    (await zapytaj('POST', `/api/v1/zgloszenia/${zg5Id}/zalaczniki`, { token: bartek.token, body: mp4, naglowki: { 'Content-Type': 'video/mp4' } })).status,
    201
  );
  assert.equal(fs.readdirSync(katZal).length, 1);
  const delBartekAdm = await zapytaj('DELETE', `/api/v1/admin/uzytkownicy/${bartek.id}`, { cookie: admCookie, csrf: admCsrf });
  assert.equal(delBartekAdm.status, 200, delBartekAdm.tekst);
  assert.equal(fs.readdirSync(katZal).length, 0);
  assert.equal(db.prepare('SELECT COUNT(*) AS n FROM zgloszenia_zalaczniki WHERE zgloszenie_id = ?').get(zg5Id).n, 0);
  krok('załączniki: kasowanie po usunięciu zgłoszenia oraz usunięciu konta (przez użytkownika i admina)');

  // Limit 429 ZA_DUZO_PROB dla załączników
  const spammerZal = await zarejestruj('spamzal05@example.com', 'SpamZal', 'Test');
  const zgSpam = (await zapytaj('POST', '/api/v1/zgloszenia', { token: spammerZal.token, body: { typ: 'inne', tresc: 'Spam załączników' } })).json.zgloszenie.id;
  let trafionoZal429 = false;
  for (let i = 0; i < 35; i++) {
    const r = await zapytaj('POST', `/api/v1/zgloszenia/${zgSpam}/zalaczniki`, {
      token: spammerZal.token,
      body: Buffer.from('bad'),
      naglowki: { 'Content-Type': 'text/plain' },
    });
    if (r.status === 429) {
      assert.equal(r.json.kod, 'ZA_DUZO_PROB');
      trafionoZal429 = true;
      break;
    }
  }
  assert.ok(trafionoZal429, 'limit wysyłania załączników powinien zwrócić 429 ZA_DUZO_PROB');
  krok('załączniki: limit prób zwraca 429 ZA_DUZO_PROB');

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
  .then(() => console.log(`\nWszystkie testy dymne 0.5 przeszły (${wykonane}).`))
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
