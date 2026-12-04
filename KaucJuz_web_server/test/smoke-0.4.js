'use strict';
// Test dymny API 0.4: sprawdza zmiany z wersji 0.4:
// 1. Schemat bazy v4 (kolumny siec, kwota_gr, termin mogą być NULL).
// 2. Bon z samym kodem przechodzi walidację i synchronizację.
// 3. Bon bez kodu (lub pusty kod) dla bonu aktywnego jest odrzucany (400 NIEPOPRAWNE_DANE).
// 4. Bon oznaczony jako usunięty (usuniety: true) bez kodu przechodzi synchronizację.
// 5. Blokada profilu: zmiana imienia, daty urodzenia lub płci po ustawieniu daje 409 PROFIL_ZABLOKOWANY,
//    a to samo żądanie z identycznymi wartościami (lub zmiana innych pól, np. nazwiska) przechodzi (200).
// 6. Udostępnienie bonu z samym kodem oraz pobranie przez link publiczny /api/v1/pub/u/:token.
//
// Uruchomienie: node test/smoke-0.4.js (Node 22, bez zależności).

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
const DATA_DIR = fs.mkdtempSync(path.join(os.tmpdir(), 'kaucjuz-smoke-04-'));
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

async function zarejestruj(email, imie, nazwisko, { dataUrodzenia = '1990-05-10', plec = 'M' } = {}) {
  const r = await zapytaj('POST', '/api/v1/auth/rejestracja', {
    body: { email, haslo: 'haslo12345', imie, nazwisko, plec, dataUrodzenia },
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

async function testy() {
  const db = new DatabaseSync(path.join(DATA_DIR, 'kaucjuz.db'));

  // ---------- 1. Migracja schematu v4 ----------
  const { user_version } = db.prepare('PRAGMA user_version').get();
  assert.ok(user_version >= 4, `user_version bazy powinno wynosić co najmniej 4 (jest ${user_version})`);

  const kolumny = db.prepare('PRAGMA table_info(bony)').all();
  const siecKol = kolumny.find((k) => k.name === 'siec');
  const kwotaKol = kolumny.find((k) => k.name === 'kwota_gr');
  const terminKol = kolumny.find((k) => k.name === 'termin');
  assert.ok(siecKol, 'kolumna siec musi istnieć');
  assert.ok(kwotaKol, 'kolumna kwota_gr musi istnieć');
  assert.ok(terminKol, 'kolumna termin musi istnieć');
  assert.equal(siecKol.notnull, 0, 'kolumna siec powinna zezwalać na NULL (notnull = 0)');
  assert.equal(kwotaKol.notnull, 0, 'kolumna kwota_gr powinna zezwalać na NULL (notnull = 0)');
  assert.equal(terminKol.notnull, 0, 'kolumna termin powinna zezwalać na NULL (notnull = 0)');
  krok('migracja schematu v4: kolumny siec, kwota_gr, termin dopuszczają NULL');

  // ---------- 2. Blokada profilu (PUT /api/v1/ja/profil) ----------
  const jan = await zarejestruj('jan@example.com', 'Jan', 'Kowalski', {
    dataUrodzenia: '1990-05-10',
    plec: 'M',
  });
  assert.equal(jan.u.profil.imie, 'Jan');
  assert.equal(jan.u.profil.nazwisko, 'Kowalski');
  assert.equal(jan.u.profil.plec, 'M');
  assert.equal(jan.u.profil.dataUrodzenia, '1990-05-10');

  // Próba zmiany imienia po ustawieniu daje 409 PROFIL_ZABLOKOWANY
  const zmianaImienia = await zapytaj('PUT', '/api/v1/ja/profil', {
    token: jan.token,
    body: {
      imie: 'Piotr',
      nazwisko: 'Kowalski',
      plec: 'M',
      dataUrodzenia: '1990-05-10',
    },
  });
  assert.equal(zmianaImienia.status, 409, zmianaImienia.tekst);
  assert.equal(zmianaImienia.json.ok, false);
  assert.equal(zmianaImienia.json.kod, 'PROFIL_ZABLOKOWANY');
  assert.equal(zmianaImienia.json.blad, 'Imienia, daty urodzenia i płci nie można zmienić.');

  // Próba zmiany daty urodzenia daje 409
  const zmianaDaty = await zapytaj('PUT', '/api/v1/ja/profil', {
    token: jan.token,
    body: {
      imie: 'Jan',
      nazwisko: 'Kowalski',
      plec: 'M',
      dataUrodzenia: '1992-01-01',
    },
  });
  assert.equal(zmianaDaty.status, 409);
  assert.equal(zmianaDaty.json.kod, 'PROFIL_ZABLOKOWANY');
  assert.equal(zmianaDaty.json.blad, 'Imienia, daty urodzenia i płci nie można zmienić.');

  // Próba zmiany płci daje 409
  const zmianaPlci = await zapytaj('PUT', '/api/v1/ja/profil', {
    token: jan.token,
    body: {
      imie: 'Jan',
      nazwisko: 'Kowalski',
      plec: 'K',
      dataUrodzenia: '1990-05-10',
    },
  });
  assert.equal(zmianaPlci.status, 409);
  assert.equal(zmianaPlci.json.kod, 'PROFIL_ZABLOKOWANY');
  assert.equal(zmianaPlci.json.blad, 'Imienia, daty urodzenia i płci nie można zmienić.');

  // Identyczne wartości imienia, daty i płci (ale zmiana nazwiska) przechodzi (200)
  const zmianaNazwiska = await zapytaj('PUT', '/api/v1/ja/profil', {
    token: jan.token,
    body: {
      imie: 'Jan',
      nazwisko: 'Nowak',
      plec: 'M',
      dataUrodzenia: '1990-05-10',
    },
  });
  assert.equal(zmianaNazwiska.status, 200, zmianaNazwiska.tekst);
  assert.equal(zmianaNazwiska.json.ok, true);
  assert.equal(zmianaNazwiska.json.uzytkownik.profil.imie, 'Jan');
  assert.equal(zmianaNazwiska.json.uzytkownik.profil.nazwisko, 'Nowak');
  assert.equal(zmianaNazwiska.json.uzytkownik.profil.plec, 'M');
  assert.equal(zmianaNazwiska.json.uzytkownik.profil.dataUrodzenia, '1990-05-10');

  // Weryfikacja GET /api/v1/ja
  const ja = await zapytaj('GET', '/api/v1/ja', { token: jan.token });
  assert.equal(ja.status, 200);
  assert.equal(ja.json.uzytkownik.profil.nazwisko, 'Nowak');
  krok('blokada profilu: próba zmiany imienia/daty/płci daje 409 PROFIL_ZABLOKOWANY, te same wartości przechodzą');

  // ---------- 3. Bony: sam kod przechodzi, brak kodu odrzucony ----------
  const teraz = Date.now();
  const bonSamKodId = crypto.randomUUID();

  // Bon z samym kodem (brak siec, kwotaGr, termin) -> 200 OK
  const syncSamKod = await zapytaj('POST', '/api/v1/bony/sync', {
    token: jan.token,
    body: {
      bony: [
        {
          id: bonSamKodId,
          kod: '5901234567890',
          typKodu: 'EAN_13',
          uzyty: false,
          uzytyKiedy: null,
          usuniety: false,
          zmieniono: teraz,
        },
      ],
    },
  });
  assert.equal(syncSamKod.status, 200, syncSamKod.tekst);
  assert.equal(syncSamKod.json.ok, true);
  const wstawiony = syncSamKod.json.bony.find((b) => b.id === bonSamKodId);
  assert.ok(wstawiony, 'bon powinien zostać zwrócony w odpowiedzi');
  assert.equal(wstawiony.kod, '5901234567890');
  assert.equal(wstawiony.typKodu, 'EAN_13');
  assert.equal(wstawiony.siec, null);
  assert.equal(wstawiony.kwotaGr, null);
  assert.equal(wstawiony.termin, null);
  assert.equal(wstawiony.dataWydania, null);

  // Odczyt przez GET /api/v1/bony
  const pobraneBony = await zapytaj('GET', '/api/v1/bony', { token: jan.token });
  assert.equal(pobraneBony.status, 200);
  const zListy = pobraneBony.json.bony.find((b) => b.id === bonSamKodId);
  assert.ok(zListy);
  assert.equal(zListy.kod, '5901234567890');
  assert.equal(zListy.siec, null);
  assert.equal(zListy.kwotaGr, null);
  assert.equal(zListy.termin, null);
  krok('bony: bon z samym kodem (siec, kwotaGr, termin równe null) przechodzi pomyślnie');

  // Bon bez kodu (pole kod pominięte) dla bonu aktywnego -> 400
  const bonBezKoduId = crypto.randomUUID();
  const syncBezKodu = await zapytaj('POST', '/api/v1/bony/sync', {
    token: jan.token,
    body: {
      bony: [
        {
          id: bonBezKoduId,
          siec: 'biedronka',
          kwotaGr: 500,
          termin: '2099-12-31',
          uzyty: false,
          usuniety: false,
          zmieniono: teraz,
        },
      ],
    },
  });
  assert.equal(syncBezKodu.status, 400, syncBezKodu.tekst);
  assert.equal(syncBezKodu.json.kod, 'NIEPOPRAWNE_DANE');
  assert.match(syncBezKodu.json.blad, /pole "kod"/);

  // Bon z kodem będącym pustym ciągiem -> 400
  const syncPustyKod = await zapytaj('POST', '/api/v1/bony/sync', {
    token: jan.token,
    body: {
      bony: [
        {
          id: crypto.randomUUID(),
          kod: '   ',
          uzyty: false,
          usuniety: false,
          zmieniono: teraz,
        },
      ],
    },
  });
  assert.equal(syncPustyKod.status, 400);
  assert.equal(syncPustyKod.json.kod, 'NIEPOPRAWNE_DANE');

  // Bon z kod: null dla bonu aktywnego -> 400
  const syncNullKod = await zapytaj('POST', '/api/v1/bony/sync', {
    token: jan.token,
    body: {
      bony: [
        {
          id: crypto.randomUUID(),
          kod: null,
          uzyty: false,
          usuniety: false,
          zmieniono: teraz,
        },
      ],
    },
  });
  assert.equal(syncNullKod.status, 400);
  assert.equal(syncNullKod.json.kod, 'NIEPOPRAWNE_DANE');
  krok('bony: aktywny bon bez kodu, z pustym kodem lub kod=null zostaje odrzucony (400)');

  // Bon oznaczony jako usunięty (usuniety: true) bez kodu przechodzi synchronizację
  const bonUsunietyId = crypto.randomUUID();
  const syncUsunietyBezKodu = await zapytaj('POST', '/api/v1/bony/sync', {
    token: jan.token,
    body: {
      bony: [
        {
          id: bonUsunietyId,
          kod: null,
          uzyty: false,
          usuniety: true,
          zmieniono: teraz,
        },
      ],
    },
  });
  assert.equal(syncUsunietyBezKodu.status, 200, syncUsunietyBezKodu.tekst);
  assert.equal(syncUsunietyBezKodu.json.ok, true);
  krok('bony: usunięty bon (usuniety: true) bez kodu przechodzi synchronizację');

  // ---------- 4. Udostępnienie bonu bez sieci/kwoty/terminu ----------
  const ud = await zapytaj('POST', '/api/v1/udostepnienia', {
    token: jan.token,
    body: { bony: [bonSamKodId], dni: 7 },
  });
  assert.equal(ud.status, 201, ud.tekst);
  const tokenUd = ud.json.udostepnienie.url.split('/u/')[1];
  assert.ok(tokenUd);

  const pubU = await zapytaj('GET', `/api/v1/pub/u/${tokenUd}`);
  assert.equal(pubU.status, 200, pubU.tekst);
  assert.equal(pubU.json.bony.length, 1);
  const pubBon = pubU.json.bony[0];
  assert.equal(pubBon.id, bonSamKodId);
  assert.equal(pubBon.kod, '5901234567890');
  assert.equal(pubBon.siec, null);
  assert.equal(pubBon.kwotaGr, null);
  assert.equal(pubBon.termin, null);
  krok('udostępnienie: bon bez sieci/kwoty/terminu wyświetla się poprawnie w publicznym linku');

  // ---------- 5. Zapis na testy i link do pobrania APK ----------
  // Zapis na testy przed dodaniem wydania
  const t1 = await zapytaj('POST', '/api/testy', { body: { email: 'nowy_tester@example.com', android: true } });
  assert.equal(t1.status, 200);
  assert.equal(t1.json.ok, true);
  assert.equal(t1.json.juz, false);

  // Dodajemy wydanie APK do bazy i sprawdzamy odpowiedź /api/testy dla zapisanego adresu
  const apkTresc = crypto.randomBytes(500);
  fs.writeFileSync(path.join(DATA_DIR, 'apk', 'app-0.4.0.apk'), apkTresc);
  db.prepare(
    'INSERT INTO wydania (id, kod, nazwa, plik, rozmiar, sha256, notatki, krytyczna, utworzono) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)'
  ).run(crypto.randomUUID(), 4, '0.4.0', 'app-0.4.0.apk', 500, 'hash04', 'Wydanie 0.4.0', 0, Date.now());

  const t2 = await zapytaj('POST', '/api/testy', { body: { email: 'nowy_tester@example.com' } });
  assert.equal(t2.status, 200);
  assert.equal(t2.json.ok, true);
  assert.equal(t2.json.juz, true);
  assert.deepEqual(t2.json.apk, { nazwa: '0.4.0', url: '/api/v1/wersja/apk', rozmiar: 500 });
  krok('testy: po zapisie zwracane są dane APK do natychmiastowego pobrania');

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
    console.log(`\nWszystkie testy dymne 0.4 przeszły (${wykonane}).`);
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
