'use strict';
// KaucJuż – baza SQLite (node:sqlite): schemat i sieci startowe.

const path = require('node:path');
const { DatabaseSync } = require('node:sqlite');

const SCHEMAT = `
CREATE TABLE IF NOT EXISTS uzytkownicy (
  id TEXT PRIMARY KEY,
  email_hmac BLOB NOT NULL UNIQUE,
  email_szyfr BLOB NOT NULL,
  haslo TEXT NOT NULL,
  utworzono INTEGER NOT NULL,
  ostatnio_aktywny INTEGER NOT NULL,
  zablokowany INTEGER NOT NULL DEFAULT 0,
  wersja_bonow INTEGER NOT NULL DEFAULT 0
);
CREATE TABLE IF NOT EXISTS sesje (
  token_skrot BLOB PRIMARY KEY,
  uzytkownik_id TEXT NOT NULL REFERENCES uzytkownicy(id) ON DELETE CASCADE,
  utworzono INTEGER NOT NULL,
  ostatnio INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_sesje_uzytkownik ON sesje(uzytkownik_id);
CREATE TABLE IF NOT EXISTS sieci (
  id TEXT PRIMARY KEY,
  nazwa TEXT NOT NULL,
  litera TEXT NOT NULL,
  kolor TEXT NOT NULL,
  tylko_placowka INTEGER NOT NULL DEFAULT 0,
  aktywna INTEGER NOT NULL DEFAULT 1,
  kolejnosc INTEGER NOT NULL DEFAULT 0
);
CREATE TABLE IF NOT EXISTS ustawienia (
  klucz TEXT PRIMARY KEY,
  wartosc TEXT NOT NULL
);
CREATE TABLE IF NOT EXISTS bony (
  id TEXT PRIMARY KEY,
  uzytkownik_id TEXT NOT NULL REFERENCES uzytkownicy(id) ON DELETE CASCADE,
  siec TEXT NOT NULL,
  kwota_gr INTEGER NOT NULL,
  termin TEXT NOT NULL,
  data_wydania TEXT,
  kod_szyfr BLOB,
  typ_kodu_szyfr BLOB,
  adres_szyfr BLOB,
  uzyty INTEGER NOT NULL DEFAULT 0,
  uzyty_kiedy INTEGER,
  uzyty_przez_link INTEGER NOT NULL DEFAULT 0,
  usuniety INTEGER NOT NULL DEFAULT 0,
  zmieniono INTEGER NOT NULL,
  utworzono INTEGER NOT NULL,
  wersja INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_bony_uzytkownik_wersja ON bony(uzytkownik_id, wersja);
CREATE TABLE IF NOT EXISTS udostepnienia (
  id TEXT PRIMARY KEY,
  uzytkownik_id TEXT NOT NULL REFERENCES uzytkownicy(id) ON DELETE CASCADE,
  token_skrot BLOB NOT NULL UNIQUE,
  token_szyfr BLOB NOT NULL,
  utworzono INTEGER NOT NULL,
  wygasa INTEGER NOT NULL,
  uniewazniono INTEGER NOT NULL DEFAULT 0
);
CREATE TABLE IF NOT EXISTS udostepnienia_bony (
  udostepnienie_id TEXT NOT NULL REFERENCES udostepnienia(id) ON DELETE CASCADE,
  bon_id TEXT NOT NULL REFERENCES bony(id) ON DELETE CASCADE,
  PRIMARY KEY (udostepnienie_id, bon_id)
);
`;

const SIECI_STARTOWE = [
  ['biedronka', 'Biedronka', 'B', '#E30613', 0],
  ['lidl', 'Lidl', 'L', '#0050AA', 0],
  ['kaufland', 'Kaufland', 'K', '#E10915', 0],
  ['zabka', 'Żabka', 'Ż', '#00843D', 0],
  ['auchan', 'Auchan', 'A', '#E0001A', 0],
  ['carrefour', 'Carrefour', 'C', '#004E9F', 0],
  ['dino', 'Dino', 'D', '#D6001C', 0],
  ['netto', 'Netto', 'N', '#B38F00', 0],
  ['aldi', 'Aldi', 'A', '#00005F', 0],
  ['stokrotka', 'Stokrotka', 'S', '#D4007A', 0],
  ['inna', 'Inna', 'I', '#587066', 1],
];

// transakcja synchroniczna; fn zwraca wynik, wyjątek cofa zmiany
function transakcja(db, fn) {
  db.exec('BEGIN IMMEDIATE');
  try {
    const wynik = fn();
    db.exec('COMMIT');
    return wynik;
  } catch (e) {
    try {
      db.exec('ROLLBACK');
    } catch {
      /* transakcja mogła już zostać zakończona */
    }
    throw e;
  }
}

function otworz(DATA_DIR) {
  const db = new DatabaseSync(path.join(DATA_DIR, 'kaucjuz.db'));
  db.exec('PRAGMA journal_mode = WAL');
  db.exec('PRAGMA foreign_keys = ON');
  db.exec('PRAGMA busy_timeout = 5000');
  db.exec(SCHEMAT);
  db.exec('PRAGMA user_version = 1');

  transakcja(db, () => {
    const { n } = db.prepare('SELECT COUNT(*) AS n FROM sieci').get();
    if (n === 0) {
      const wstaw = db.prepare(
        'INSERT INTO sieci (id, nazwa, litera, kolor, tylko_placowka, aktywna, kolejnosc) VALUES (?, ?, ?, ?, ?, 1, ?)'
      );
      SIECI_STARTOWE.forEach((s, i) => wstaw.run(s[0], s[1], s[2], s[3], s[4], i + 1));
      db.prepare("INSERT OR REPLACE INTO ustawienia (klucz, wartosc) VALUES ('wersja_sieci', '1')").run();
    }
  });
  return db;
}

module.exports = { otworz, transakcja };
