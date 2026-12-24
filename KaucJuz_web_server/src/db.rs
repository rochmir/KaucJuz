//! Baza SQLite: schemat, migracje (PRAGMA user_version), licznik wersji bonów, sieci startowe.

use rusqlite::{params, Connection, OptionalExtension};
use std::path::Path;

const SCHEMAT: &str = r#"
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
  siec TEXT,
  kwota_gr INTEGER,
  termin TEXT,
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
"#;
const MIGRACJA_2: &str = r#"
        CREATE TABLE IF NOT EXISTS grupy (
          id TEXT PRIMARY KEY,
          nazwa_szyfr BLOB NOT NULL,
          admin_id TEXT NOT NULL,
          utworzono INTEGER NOT NULL,
          kod_zaproszenia TEXT UNIQUE,
          zaproszenie_wygasa INTEGER
        );
        -- bony rodzinne, które przestały być widoczne dla grupy (stały się osobiste, usunięte, właściciel wyszedł);
        -- wersja = moment utraty widoczności; z tego powstają stuby {id, usuniety:true} w GET /bony
        CREATE TABLE IF NOT EXISTS bony_ukryte (
          bon_id TEXT NOT NULL,
          grupa_id TEXT NOT NULL REFERENCES grupy(id) ON DELETE CASCADE,
          wersja INTEGER NOT NULL,
          PRIMARY KEY (bon_id, grupa_id)
        );
        CREATE INDEX IF NOT EXISTS idx_bony_ukryte_grupa ON bony_ukryte(grupa_id, wersja);
        CREATE INDEX IF NOT EXISTS idx_bony_zrodlo ON bony(zrodlo_id);
        CREATE INDEX IF NOT EXISTS idx_uzytkownicy_grupa ON uzytkownicy(grupa_id);
        CREATE INDEX IF NOT EXISTS idx_bony_wersja ON bony(wersja);
      "#;
const MIGRACJA_3: &str = r#"
        -- znajomość jest symetryczna: dwa wiersze (a,b) i (b,a)
        CREATE TABLE IF NOT EXISTS znajomi (
          a_id TEXT NOT NULL REFERENCES uzytkownicy(id) ON DELETE CASCADE,
          b_id TEXT NOT NULL REFERENCES uzytkownicy(id) ON DELETE CASCADE,
          utworzono INTEGER NOT NULL,
          PRIMARY KEY (a_id, b_id)
        );
        CREATE INDEX IF NOT EXISTS idx_znajomi_b ON znajomi(b_id);
        CREATE TABLE IF NOT EXISTS zaproszenia_znajomych (
          uzytkownik_id TEXT PRIMARY KEY REFERENCES uzytkownicy(id) ON DELETE CASCADE,
          kod TEXT NOT NULL UNIQUE,
          wygasa INTEGER NOT NULL
        );
        CREATE INDEX IF NOT EXISTS idx_udostepnienia_dla ON udostepnienia(dla_id);
        CREATE TABLE IF NOT EXISTS zgloszenia (
          id TEXT PRIMARY KEY,
          uzytkownik_id TEXT REFERENCES uzytkownicy(id) ON DELETE SET NULL,
          typ TEXT NOT NULL,                       -- blad | pomysl | inne
          tresc_szyfr BLOB NOT NULL,
          wersja_app TEXT,
          status TEXT NOT NULL DEFAULT 'nowe',     -- nowe | przyjete | odrzucone | zrobione
          notatka_szyfr BLOB,                      -- notatka admina (niewidoczna dla użytkownika)
          odpowiedz_szyfr BLOB,                    -- odpowiedź widoczna dla zgłaszającego
          utworzono INTEGER NOT NULL,
          zmieniono INTEGER NOT NULL
        );
        CREATE INDEX IF NOT EXISTS idx_zgloszenia_status ON zgloszenia(status, utworzono);
        CREATE INDEX IF NOT EXISTS idx_zgloszenia_uzytkownik ON zgloszenia(uzytkownik_id);
        CREATE TABLE IF NOT EXISTS regulamin (
          wersja INTEGER PRIMARY KEY,
          md TEXT NOT NULL,
          utworzono INTEGER NOT NULL,
          autor_id TEXT
        );
        CREATE TABLE IF NOT EXISTS wydania (
          id TEXT PRIMARY KEY,
          kod INTEGER NOT NULL UNIQUE,             -- versionCode
          nazwa TEXT NOT NULL,                     -- versionName
          plik TEXT NOT NULL,                      -- nazwa pliku w DATA_DIR/apk
          rozmiar INTEGER NOT NULL,
          sha256 TEXT NOT NULL,
          notatki TEXT NOT NULL DEFAULT '',
          krytyczna INTEGER NOT NULL DEFAULT 0,    -- starsze wersje tracą funkcje sieciowe
          utworzono INTEGER NOT NULL,
          autor_id TEXT
        );
        -- zdjęcia do nauki (anonimowe: bez powiązania z kontem)
        CREATE TABLE IF NOT EXISTS proby_nauki (
          id TEXT PRIMARY KEY,                     -- uuid pliku .jpg
          dzien TEXT NOT NULL,                     -- RRRR-MM-DD (katalog)
          dane TEXT,                               -- JSON z aplikacji: siec, kwotaGr, termin, dataWydania
          pola TEXT,                               -- JSON: ramki z aplikacji, poprawiane przez admina
          szerokosc INTEGER,
          wysokosc INTEGER,
          status TEXT NOT NULL DEFAULT 'nowe',     -- nowe | zweryfikowane | odrzucone
          utworzono INTEGER NOT NULL,
          zweryfikowano INTEGER
        );
        CREATE INDEX IF NOT EXISTS idx_proby_status ON proby_nauki(status, utworzono);
        INSERT OR IGNORE INTO regulamin (wersja, md, utworzono, autor_id)
          VALUES (1, '# Regulamin

Treść regulaminu zostanie uzupełniona w panelu administratora.', 0, NULL);
      "#;
const MIGRACJA_4: &str = r#"
          CREATE TABLE bony_nowa (
            id TEXT PRIMARY KEY,
            uzytkownik_id TEXT NOT NULL REFERENCES uzytkownicy(id) ON DELETE CASCADE,
            siec TEXT,
            kwota_gr INTEGER,
            termin TEXT,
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
            wersja INTEGER NOT NULL,
            rodzinny INTEGER NOT NULL DEFAULT 0,
            zrodlo_id TEXT
          );
          INSERT INTO bony_nowa (
            id, uzytkownik_id, siec, kwota_gr, termin, data_wydania,
            kod_szyfr, typ_kodu_szyfr, adres_szyfr, uzyty, uzyty_kiedy,
            uzyty_przez_link, usuniety, zmieniono, utworzono, wersja,
            rodzinny, zrodlo_id
          )
          SELECT
            id, uzytkownik_id, siec, kwota_gr, termin, data_wydania,
            kod_szyfr, typ_kodu_szyfr, adres_szyfr, uzyty, uzyty_kiedy,
            uzyty_przez_link, usuniety, zmieniono, utworzono, wersja,
            COALESCE(rodzinny, 0), zrodlo_id
          FROM bony;
          DROP TABLE bony;
          ALTER TABLE bony_nowa RENAME TO bony;
          CREATE INDEX IF NOT EXISTS idx_bony_uzytkownik_wersja ON bony(uzytkownik_id, wersja);
          CREATE INDEX IF NOT EXISTS idx_bony_zrodlo ON bony(zrodlo_id);
          CREATE INDEX IF NOT EXISTS idx_bony_wersja ON bony(wersja);
          PRAGMA user_version = 4;
        "#;
const MIGRACJA_5: &str = r#"
        CREATE TABLE IF NOT EXISTS zaproszenia_bezposrednie (
          id TEXT PRIMARY KEY,
          typ TEXT NOT NULL,
          od_id TEXT NOT NULL REFERENCES uzytkownicy(id) ON DELETE CASCADE,
          do_id TEXT NOT NULL REFERENCES uzytkownicy(id) ON DELETE CASCADE,
          grupa_id TEXT REFERENCES grupy(id) ON DELETE CASCADE,
          utworzono INTEGER NOT NULL,
          wygasa INTEGER NOT NULL,
          UNIQUE(typ, od_id, do_id)
        );
        CREATE INDEX IF NOT EXISTS idx_zaproszenia_do ON zaproszenia_bezposrednie(do_id, wygasa);
        CREATE INDEX IF NOT EXISTS idx_zaproszenia_od ON zaproszenia_bezposrednie(od_id, wygasa);
        PRAGMA user_version = 5;
      "#;
const MIGRACJA_6: &str = r#"
        CREATE TABLE IF NOT EXISTS zgloszenia_zalaczniki (
          id TEXT PRIMARY KEY,
          zgloszenie_id TEXT NOT NULL REFERENCES zgloszenia(id) ON DELETE CASCADE,
          plik TEXT NOT NULL,
          typ TEXT NOT NULL,
          rozmiar INTEGER NOT NULL,
          utworzono INTEGER NOT NULL
        );
        CREATE INDEX IF NOT EXISTS idx_zgloszenia_zalaczniki_zgloszenie ON zgloszenia_zalaczniki(zgloszenie_id, utworzono);
        PRAGMA user_version = 6;
      "#;

const SIECI_STARTOWE: [(&str, &str, &str, &str, i64); 11] = [
  ("biedronka", "Biedronka", "B", "#E30613", 0),
  ("lidl", "Lidl", "L", "#0050AA", 0),
  ("kaufland", "Kaufland", "K", "#E10915", 0),
  ("zabka", "Żabka", "Ż", "#00843D", 0),
  ("auchan", "Auchan", "A", "#E0001A", 0),
  ("carrefour", "Carrefour", "C", "#004E9F", 0),
  ("dino", "Dino", "D", "#D6001C", 0),
  ("netto", "Netto", "N", "#B38F00", 0),
  ("aldi", "Aldi", "A", "#00005F", 0),
  ("stokrotka", "Stokrotka", "S", "#D4007A", 0),
  ("inna", "Inna", "I", "#587066", 1),
];

/// Transakcja BEGIN IMMEDIATE; Err z domknięcia cofa zmiany.
pub fn transakcja<T, E: From<rusqlite::Error>>(db: &Connection, f: impl FnOnce() -> Result<T, E>) -> Result<T, E> {
    struct Cofnij<'a>(&'a Connection);
    impl Drop for Cofnij<'_> {
        fn drop(&mut self) {
            // po udanym COMMIT połączenie jest w autocommit; w innym razie (błąd, panika) cofamy
            if !self.0.is_autocommit() {
                let _ = self.0.execute_batch("ROLLBACK");
            }
        }
    }
    db.execute_batch("BEGIN IMMEDIATE")?;
    let _straznik = Cofnij(db);
    let wynik = f()?;
    db.execute_batch("COMMIT")?;
    Ok(wynik)
}

fn dodaj_kolumne(db: &Connection, tabela: &str, kolumna: &str, definicja: &str) -> rusqlite::Result<()> {
    let kolumny = db
        .prepare(&format!("PRAGMA table_info({tabela})"))?
        .query_map([], |r| r.get::<_, String>("name"))?
        .collect::<rusqlite::Result<Vec<_>>>()?;
    if !kolumny.iter().any(|n| n == kolumna) {
        db.execute_batch(&format!("ALTER TABLE {tabela} ADD COLUMN {kolumna} {definicja}"))?;
    }
    Ok(())
}

/// Poprawki etykiet zdjęć: {"<uuid zdjęcia>": {częściowe dane}}. Stosowane tylko raz, w migracji 8.
const POPRAWKI_ZDJEC: &str = include_str!("poprawki-zdjec.json");

/// Trzeci licznik opakowań (bez podziału), jedna ramka „opakowania” zamiast „puszki”/„butelki” i poprawki etykiet.
/// Statusy zdjęć zostają.
fn migracja_8(db: &Connection, poprawki: &str) -> rusqlite::Result<()> {
    dodaj_kolumne(db, "bony", "opakowania_inne", "INTEGER")?;
    // ramki są zapisane jako zwarty JSON; NULL i uszkodzony tekst przechodzą bez zmian
    db.execute_batch(
        r#"UPDATE proby_nauki
           SET pola = replace(replace(pola, '"pole":"puszki"', '"pole":"opakowania"'), '"pole":"butelki"', '"pole":"opakowania"')"#,
    )?;
    let poprawki: serde_json::Map<String, serde_json::Value> =
        serde_json::from_str(poprawki).map_err(|e| rusqlite::Error::ToSqlConversionFailure(Box::new(e)))?;
    for (id, latka) in poprawki {
        // json_patch: null w poprawce usuwa klucz
        db.execute(
            "UPDATE proby_nauki SET dane = json_patch(CASE WHEN json_valid(dane) THEN dane ELSE '{}' END, ?) WHERE id = ?",
            [latka.to_string(), id],
        )?;
    }
    db.execute_batch("PRAGMA user_version = 8")
}

fn migruj(db: &Connection) -> rusqlite::Result<()> {
    let v: i64 = db.query_row("PRAGMA user_version", [], |r| r.get(0))?;
    if v < 2 {
        transakcja::<_, rusqlite::Error>(db, || {
            for (tabela, kolumna, definicja) in [
                ("uzytkownicy", "imie_szyfr", "BLOB"),
                ("uzytkownicy", "nazwisko_szyfr", "BLOB"),
                ("uzytkownicy", "data_urodzenia_szyfr", "BLOB"),
                ("uzytkownicy", "plec", "TEXT"),
                ("uzytkownicy", "rok_urodzenia", "INTEGER"),
                ("uzytkownicy", "grupa_id", "TEXT"),
                ("uzytkownicy", "dolaczyl_do_grupy", "INTEGER"),
                ("bony", "rodzinny", "INTEGER NOT NULL DEFAULT 0"),
                ("bony", "zrodlo_id", "TEXT"),
            ] {
                dodaj_kolumne(db, tabela, kolumna, definicja)?;
            }
            db.execute_batch(MIGRACJA_2)?;
            db.execute(
                "INSERT OR IGNORE INTO ustawienia (klucz, wartosc) VALUES ('wersja_globalna', CAST((SELECT COALESCE(MAX(wersja), 0) FROM bony) AS TEXT))",
                [],
            )?;
            db.execute_batch("PRAGMA user_version = 2")
        })?;
    }
    if v < 3 {
        transakcja::<_, rusqlite::Error>(db, || {
            dodaj_kolumne(db, "uzytkownicy", "ranga", "TEXT NOT NULL DEFAULT 'user'")?;
            dodaj_kolumne(db, "udostepnienia", "dla_id", "TEXT")?;
            db.execute_batch(MIGRACJA_3)?;
            db.execute_batch("PRAGMA user_version = 3")
        })?;
    }
    if v < 4 {
        db.execute_batch("PRAGMA foreign_keys = OFF")?;
        let wynik = transakcja::<_, rusqlite::Error>(db, || db.execute_batch(MIGRACJA_4));
        db.execute_batch("PRAGMA foreign_keys = ON")?;
        wynik?;
    }
    if v < 5 {
        transakcja::<_, rusqlite::Error>(db, || {
            db.execute("UPDATE zaproszenia_znajomych SET wygasa = ?", [4102444800000_i64])?;
            db.execute_batch(MIGRACJA_5)
        })?;
    }
    if v < 6 {
        transakcja::<_, rusqlite::Error>(db, || db.execute_batch(MIGRACJA_6))?;
    }
    if v < 7 {
        transakcja::<_, rusqlite::Error>(db, || {
            for kolumna in ["puszki", "butelki", "tylko_placowka"] {
                dodaj_kolumne(db, "bony", kolumna, "INTEGER")?;
            }
            // doszły nowe pola do oznaczenia, więc zweryfikowane zdjęcia wracają do weryfikacji (dane i ramki zostają)
            db.execute_batch(
                "UPDATE proby_nauki SET status = 'nowe', zweryfikowano = NULL WHERE status = 'zweryfikowane';
                 PRAGMA user_version = 7",
            )
        })?;
    }
    if v < 8 {
        transakcja::<_, rusqlite::Error>(db, || migracja_8(db, POPRAWKI_ZDJEC))?;
    }
    Ok(())
}

/// Globalny licznik wersji bonów. Wołać TYLKO wewnątrz transakcji.
pub fn nastepna_wersja(db: &Connection) -> rusqlite::Result<i64> {
    db.execute(
        "UPDATE ustawienia SET wartosc = CAST(CAST(wartosc AS INTEGER) + 1 AS TEXT) WHERE klucz = 'wersja_globalna'",
        [],
    )?;
    aktualna_wersja(db)
}

pub fn aktualna_wersja(db: &Connection) -> rusqlite::Result<i64> {
    Ok(ustawienie(db, "wersja_globalna")?.and_then(|w| w.parse().ok()).unwrap_or(0))
}

pub fn ustawienie(db: &Connection, klucz: &str) -> rusqlite::Result<Option<String>> {
    db.query_row("SELECT wartosc FROM ustawienia WHERE klucz = ?", [klucz], |r| r.get(0)).optional()
}

pub fn ustaw_ustawienie(db: &Connection, klucz: &str, wartosc: &str) -> rusqlite::Result<()> {
    db.execute(
        "INSERT INTO ustawienia (klucz, wartosc) VALUES (?, ?) ON CONFLICT(klucz) DO UPDATE SET wartosc = excluded.wartosc",
        [klucz, wartosc],
    )?;
    Ok(())
}

pub fn otworz(data_dir: &Path) -> rusqlite::Result<Connection> {
    let db = Connection::open(data_dir.join("kaucjuz.db"))?;
    db.execute_batch("PRAGMA journal_mode = WAL; PRAGMA foreign_keys = ON; PRAGMA busy_timeout = 5000;")?;
    db.set_prepared_statement_cache_capacity(200);
    db.execute_batch(SCHEMAT)?;
    migruj(&db)?;
    transakcja::<_, rusqlite::Error>(&db, || {
        let n: i64 = db.query_row("SELECT COUNT(*) FROM sieci", [], |r| r.get(0))?;
        if n == 0 {
            for (i, s) in SIECI_STARTOWE.iter().enumerate() {
                db.execute(
                    "INSERT INTO sieci (id, nazwa, litera, kolor, tylko_placowka, aktywna, kolejnosc) VALUES (?, ?, ?, ?, ?, 1, ?)",
                    params![s.0, s.1, s.2, s.3, s.4, i as i64 + 1],
                )?;
            }
            db.execute("INSERT OR REPLACE INTO ustawienia (klucz, wartosc) VALUES ('wersja_sieci', '1')", [])?;
        }
        Ok(())
    })?;
    Ok(db)
}
