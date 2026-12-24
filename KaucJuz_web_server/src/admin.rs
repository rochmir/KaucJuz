//! Panel administratora: logowanie kontem aplikacji (ranga admin/owner), pulpit, użytkownicy, sieci,
//! zgłoszenia, regulamin, testerzy; zdjęcia do nauki w admin_proby.rs, wydania APK w admin_wydania.rs.
//! Nigdy nie logujemy e-maili, haseł ani treści zgłoszeń.

use crate::admin_wspolne::*;
use crate::app::App;
use crate::db::{transakcja, ustaw_ustawienie, ustawienie};
use crate::krypto::{hex, losowe, losowy_token, sprawdz_haslo};
use crate::wspolne::*;
use crate::{admin_proby, admin_wydania, czlonkostwo, konta, zalaczniki};
use hyper::Method;
use percent_encoding::percent_decode_str;
use rusqlite::types::Value as Sql;
use rusqlite::{params, params_from_iter, Connection, OptionalExtension, Row};
use serde_json::{json, Map, Value};
use std::collections::HashMap;
use std::path::Path;
use std::sync::{Arc, Mutex, MutexGuard, OnceLock};

const PREFIKS: &str = "/api/v1/admin";
const OKNO_15_MIN: i64 = 15 * 60 * 1000;
const LIMIT_LOGOWANIA: usize = 5;
const CZAS_TRWANIA_SESJI: i64 = 12 * GODZINA;
const CACHE_ZDJECIA_MS: i64 = 60 * 1000;
const RANGI: [&str; 3] = ["user", "admin", "owner"];
const STATUSY_ZGLOSZEN: [&str; 4] = ["nowe", "przyjete", "odrzucone", "zrobione"];
const TYPY_ZGLOSZEN: [&str; 3] = ["blad", "pomysl", "inne"];
const MAX_REGULAMIN: usize = 100 * 1024; // bajtów
const MAX_TEKST_ZGLOSZENIA: usize = 2000;
const MAX_WYNIKOW_SZUKANIA: i64 = 5000;

#[derive(Clone)]
struct Sesja {
    uzytkownik_id: String,
    csrf: String,
    wygasa: i64,
}

/// stan panelu w pamięci
#[derive(Default)]
pub struct Stan {
    /// token -> sesja
    sesje: Mutex<HashMap<String, Sesja>>,
    /// (czas odczytu, liczba zdjęć, bajty)
    cache_zdjecia: Mutex<Option<(i64, u64, u64)>>,
    sprzatanie_apk: OnceLock<()>,
}

fn blokuj<T>(m: &Mutex<T>) -> MutexGuard<'_, T> {
    m.lock().unwrap_or_else(|e| e.into_inner())
}

impl Stan {
    /// usuwa wygasłe sesje
    pub fn posprzataj(&self) {
        let teraz = teraz_ms();
        blokuj(&self.sesje).retain(|_, s| s.wygasa > teraz);
    }

    pub fn uniewaznij_cache(&self) {
        *blokuj(&self.cache_zdjecia) = None;
    }

    fn usun_sesje_panelu(&self, uzytkownik_id: &str) {
        blokuj(&self.sesje).retain(|_, s| s.uzytkownik_id != uzytkownik_id);
    }
}

// ---------- drobiazgi ----------
fn nie_znaleziono(tekst: &str) -> Blad {
    Blad::new(404, "NIE_ZNALEZIONO", tekst)
}

fn brak_uprawnien(tekst: &str) -> Blad {
    Blad::new(403, "BRAK_UPRAWNIEN", tekst)
}

fn blad_500(tekst: &str) -> Blad {
    Blad::new(500, "BLAD_SERWERA", tekst)
}

fn param(req: &Zadanie, nazwa: &str) -> String {
    req.param(nazwa).unwrap_or_default()
}

/// pole tekstowe obcięte jak String.slice(0, max) w JS
fn uciete(tekst: &str, max: usize) -> String {
    String::from_utf16_lossy(&tekst.encode_utf16().take(max).collect::<Vec<_>>())
}

fn pobierz_ciastko(req: &Zadanie, nazwa: &str) -> Option<String> {
    let surowe = req
        .naglowki
        .get_all("cookie")
        .iter()
        .map(|v| String::from_utf8_lossy(v.as_bytes()))
        .collect::<Vec<_>>()
        .join("; ");
    let wartosc = surowe
        .split(';')
        .find_map(|p| p.split_once('=').filter(|(k, _)| k.trim() == nazwa).map(|(_, v)| v.trim()))?;
    percent_decode_str(wartosc).decode_utf8().ok().map(|v| v.into_owned())
}

fn czy_secure(req: &Zadanie, produkcja: bool) -> bool {
    let host = req.naglowek("host").unwrap_or("").to_lowercase();
    if produkcja {
        return !host.starts_with("localhost");
    }
    !(host.starts_with("localhost") || host.starts_with("127.0.0.1") || host.starts_with("[::1]"))
}

/// token to hex albo pusty tekst, więc kodowanie URL nie jest potrzebne
fn buduj_ciastko(token: &str, max_age: i64, secure: bool) -> String {
    let mut c = format!("kj_admin={token}; Path=/; Max-Age={max_age}; HttpOnly; SameSite=Strict");
    if secure {
        c.push_str("; Secure");
    }
    c
}

fn uciekaj_csv(wartosc: &str) -> String {
    let mut s = wartosc.to_string();
    // ochrona przed wstrzykiwaniem formuł w arkuszach kalkulacyjnych
    if s.starts_with(['=', '+', '-', '@']) {
        s.insert(0, '\'');
    }
    if s.contains([';', '"', '\r', '\n']) {
        s = format!("\"{}\"", s.replace('"', "\"\""));
    }
    s
}

// ---------- konta i sesje ----------
struct Konto {
    id: String,
    ranga: String,
    zablokowany: i64,
    email_szyfr: Vec<u8>,
}

impl Konto {
    fn z_wiersza(r: &Row) -> rusqlite::Result<Konto> {
        Ok(Konto {
            id: r.get("id")?,
            ranga: r.get("ranga")?,
            zablokowany: r.get("zablokowany")?,
            email_szyfr: r.get("email_szyfr")?,
        })
    }

    fn jest_adminem(&self) -> bool {
        self.ranga == "admin" || self.ranga == "owner"
    }

    fn opis_ja(&self, app: &App) -> Value {
        let email = app.krypto.odszyfruj(Some(&self.email_szyfr));
        json!({"id": self.id, "emailMaska": maska_emaila(email.as_deref()), "ranga": self.ranga})
    }
}

fn konto(db: &Connection, id: &str) -> rusqlite::Result<Option<Konto>> {
    db.query_row("SELECT id, ranga, zablokowany, email_szyfr FROM uzytkownicy WHERE id = ?", [id], Konto::z_wiersza)
        .optional()
}

struct Zalogowany {
    token: String,
    uzytkownik_id: String,
    csrf: String,
    ranga: String,
    ja: Value,
}

/// sesja panelu + aktualna ranga i blokada z bazy; degradacja, blokada lub usunięcie konta = koniec sesji
fn sprawdz_sesje(app: &App, req: &Zadanie) -> Result<Option<Zalogowany>, Blad> {
    let Some(token) = pobierz_ciastko(req, "kj_admin").filter(|t| !t.is_empty()) else { return Ok(None) };
    let znaleziona = blokuj(&app.admin.sesje).get(&token).cloned();
    let Some(sesja) = znaleziona else { return Ok(None) };
    if teraz_ms() >= sesja.wygasa {
        blokuj(&app.admin.sesje).remove(&token);
        return Ok(None);
    }
    let u = konto(&app.db(), &sesja.uzytkownik_id)?;
    let Some(u) = u.filter(|u| u.zablokowany != 1 && u.jest_adminem()) else {
        blokuj(&app.admin.sesje).remove(&token);
        return Ok(None);
    };
    Ok(Some(Zalogowany {
        token,
        uzytkownik_id: sesja.uzytkownik_id,
        csrf: sesja.csrf,
        ja: u.opis_ja(app),
        ranga: u.ranga,
    }))
}

// ---------- Logowanie i sesja ----------
async fn logowanie(app: &App, req: &mut Zadanie) -> Wynik {
    if app.limit("admin-logowanie", &req.ip(), LIMIT_LOGOWANIA, OKNO_15_MIN) {
        return Err(Blad::new(429, "ZA_DUZO_PROB", "Zbyt wiele prób logowania. Spróbuj ponownie za 15 minut.").zamknij());
    }
    let d = req.json(65536).await?;
    let tekst = |k: &str| d.get(k).and_then(Value::as_str).unwrap_or("");
    let podany_email = uciete(&tekst("email").trim().to_lowercase(), 254);
    let haslo = uciete(tekst("haslo"), 200);
    let znalezione: Option<(String, Konto)> = {
        let db = app.db();
        konta::zapewnij_ownera(app, &db);
        if podany_email.is_empty() {
            None
        } else {
            db.query_row(
                "SELECT id, haslo, zablokowany, ranga, email_szyfr FROM uzytkownicy WHERE email_hmac = ?",
                [app.krypto.hmac(&podany_email)],
                |r| Ok((r.get("haslo")?, Konto::z_wiersza(r)?)),
            )
            .optional()?
        }
    };
    // zawsze liczymy hash, żeby czas odpowiedzi nie zdradzał, czy konto istnieje
    let zapis = znalezione.as_ref().map_or_else(|| app.krypto.falszywy_hash.clone(), |k| k.0.clone());
    let zgodne = sprawdz_haslo(haslo, zapis).await;
    let Some((_, k)) = znalezione.filter(|(_, k)| zgodne && k.zablokowany != 1 && k.jest_adminem()) else {
        log("Admin: nieudane logowanie");
        return Err(Blad::new(401, "ZLE_DANE_LOGOWANIA", "Niepoprawny e-mail lub hasło."));
    };
    log("Admin: zalogowano");
    let token = hex(&losowe(32));
    let csrf = losowy_token(24);
    blokuj(&app.admin.sesje).insert(
        token.clone(),
        Sesja { uzytkownik_id: k.id.clone(), csrf: csrf.clone(), wygasa: teraz_ms() + CZAS_TRWANIA_SESJI },
    );
    let mut o = odp_json(200, &json!({"ok": true, "csrf": csrf, "ja": k.opis_ja(app)}));
    ustaw(&mut o, "Set-Cookie", &buduj_ciastko(&token, CZAS_TRWANIA_SESJI / 1000, czy_secure(req, app.produkcja)));
    Ok(o)
}

fn wylogowanie(app: &App, req: &Zadanie, sesja: &Zalogowany) -> Wynik {
    blokuj(&app.admin.sesje).remove(&sesja.token);
    let mut o = odp_json(200, &json!({"ok": true}));
    ustaw(&mut o, "Set-Cookie", &buduj_ciastko("", 0, czy_secure(req, app.produkcja)));
    Ok(o)
}

// ---------- zdjęcia na dysku ----------
/// /^\d{4}-\d{2}-\d{2}$/
fn nazwa_dnia(s: &str) -> bool {
    let b = s.as_bytes();
    b.len() == 10 && b.iter().enumerate().all(|(i, c)| if i == 4 || i == 7 { *c == b'-' } else { c.is_ascii_digit() })
}

/// /^[0-9a-f-]{36}\.jpg$/i
fn nazwa_zdjecia(s: &str) -> bool {
    let b = s.as_bytes();
    b.len() == 40 && b[..36].iter().all(|c| c.is_ascii_hexdigit() || *c == b'-') && b[36..].eq_ignore_ascii_case(b".jpg")
}

/// (nazwa, bajty) zdjęć w katalogu dnia; bajty = None, gdy stat się nie udał
fn zdjecia_w_katalogu(katalog: &Path) -> std::io::Result<Vec<(String, Option<u64>)>> {
    let mut wynik = Vec::new();
    for p in std::fs::read_dir(katalog)? {
        let p = p?;
        let nazwa = p.file_name().to_string_lossy().into_owned();
        if p.file_type()?.is_file() && nazwa_zdjecia(&nazwa) {
            wynik.push((nazwa, std::fs::metadata(p.path()).ok().map(|m| m.len())));
        }
    }
    Ok(wynik)
}

/// nazwy katalogów dni
fn katalogi_dni(katalog: &Path) -> std::io::Result<Vec<String>> {
    let mut wynik = Vec::new();
    for w in std::fs::read_dir(katalog)? {
        let w = w?;
        let nazwa = w.file_name().to_string_lossy().into_owned();
        if w.file_type()?.is_dir() && nazwa_dnia(&nazwa) {
            wynik.push(nazwa);
        }
    }
    Ok(wynik)
}

/// (dzień, liczba, bajty)
fn statystyki_dni(katalog: &Path, dni: Vec<String>) -> Vec<(String, u64, u64)> {
    dni.into_iter()
        .map(|d| {
            let pliki = zdjecia_w_katalogu(&katalog.join(&d)).unwrap_or_default();
            let bajty: u64 = pliki.iter().filter_map(|p| p.1).sum();
            (d, pliki.len() as u64, bajty)
        })
        .collect()
}

async fn rozmiar_zdjec(app: &App) -> Result<(u64, u64), Blad> {
    let teraz = teraz_ms();
    let zapamietane = *blokuj(&app.admin.cache_zdjecia);
    if let Some((czas, liczba, bajty)) = zapamietane {
        if teraz - czas < CACHE_ZDJECIA_MS {
            return Ok((liczba, bajty));
        }
    }
    let katalog = app.zdjecia_dir();
    let (liczba, bajty) = tokio::task::spawn_blocking(move || {
        // błędy odczytu katalogu ignorujemy
        let dni = katalogi_dni(&katalog).unwrap_or_default();
        statystyki_dni(&katalog, dni).iter().fold((0u64, 0u64), |(l, b), d| (l + d.1, b + d.2))
    })
    .await
    .map_err(Blad::serwer)?;
    *blokuj(&app.admin.cache_zdjecia) = Some((teraz, liczba, bajty));
    Ok((liczba, bajty))
}

// ---------- Pulpit ----------
fn grupuj(db: &Connection, tabela: &str, kolumna: &str, klucze: &[&str]) -> rusqlite::Result<Value> {
    let mut wynik: Map<String, Value> = klucze.iter().map(|k| (k.to_string(), json!(0))).collect();
    let mut q = db.prepare(&format!("SELECT {kolumna} AS k, COUNT(*) AS n FROM {tabela} GROUP BY {kolumna}"))?;
    let wiersze = q.query_map([], |r| Ok((r.get::<_, Option<String>>(0)?, r.get::<_, i64>(1)?)))?;
    for w in wiersze {
        let (k, n) = w?;
        if let Some(pole) = k.and_then(|k| wynik.get_mut(&k)) {
            *pole = json!(n);
        }
    }
    Ok(Value::Object(wynik))
}

fn liczba(db: &Connection, sql: &str, parametry: impl rusqlite::Params) -> rusqlite::Result<i64> {
    db.query_row(sql, parametry, |r| r.get(0))
}

/// część pulpitu przed odczytem katalogu zdjęć
fn pulpit_bony(db: &Connection, teraz: i64) -> rusqlite::Result<(Value, Value, Vec<Value>, Vec<Value>, Value)> {
    let dzis = data_warszawa(teraz);
    let dzis_plus7 = dodaj_dni(&dzis, 7);

    let konta = db.query_row(
        "SELECT
           COUNT(*) AS wszystkie,
           COUNT(CASE WHEN utworzono >= ? THEN 1 END) AS nowe7,
           COUNT(CASE WHEN utworzono >= ? THEN 1 END) AS nowe30,
           COUNT(CASE WHEN ostatnio_aktywny >= ? THEN 1 END) AS aktywne30
         FROM uzytkownicy",
        params![teraz - 7 * DZIEN_MS, teraz - 30 * DZIEN_MS, teraz - 30 * DZIEN_MS],
        |r| {
            Ok(json!({
                "wszystkie": r.get::<_, i64>(0)?,
                "nowe7": r.get::<_, i64>(1)?,
                "nowe30": r.get::<_, i64>(2)?,
                "aktywne30": r.get::<_, i64>(3)?,
            }))
        },
    )?;

    let bony = db.query_row(
        "SELECT
           COUNT(CASE WHEN uzyty = 0 AND (termin IS NULL OR termin > ?) THEN 1 END) AS akt_liczba,
           COALESCE(SUM(CASE WHEN uzyty = 0 AND (termin IS NULL OR termin > ?) THEN kwota_gr END), 0) AS akt_suma,
           COUNT(CASE WHEN uzyty = 0 AND termin IS NOT NULL AND termin >= ? AND termin <= ? THEN 1 END) AS kon_liczba,
           COALESCE(SUM(CASE WHEN uzyty = 0 AND termin IS NOT NULL AND termin >= ? AND termin <= ? THEN kwota_gr END), 0) AS kon_suma,
           COUNT(CASE WHEN uzyty = 1 THEN 1 END) AS wyk_liczba,
           COALESCE(SUM(CASE WHEN uzyty = 1 THEN kwota_gr END), 0) AS wyk_suma,
           COUNT(CASE WHEN uzyty = 0 AND termin IS NOT NULL AND termin < ? THEN 1 END) AS prz_liczba,
           COALESCE(SUM(CASE WHEN uzyty = 0 AND termin IS NOT NULL AND termin < ? THEN kwota_gr END), 0) AS prz_suma
         FROM bony
         WHERE usuniety = 0",
        params![dzis_plus7, dzis_plus7, dzis, dzis_plus7, dzis, dzis_plus7, dzis, dzis],
        |r| {
            let para = |i: usize| -> rusqlite::Result<Value> {
                Ok(json!({"liczba": r.get::<_, i64>(i)?, "sumaGr": r.get::<_, i64>(i + 1)?}))
            };
            Ok(json!({"aktywne": para(0)?, "konczace": para(2)?, "wykorzystane": para(4)?, "przeterminowane": para(6)?}))
        },
    )?;

    let wg_sieci = db
        .prepare(
            "SELECT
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
             ORDER BY liczba DESC, sumaGr DESC",
        )?
        .query_map([], |r| {
            Ok(json!({
                "id": r.get::<_, Option<String>>(0)?,
                "nazwa": r.get::<_, String>(1)?,
                "litera": r.get::<_, String>(2)?,
                "kolor": r.get::<_, String>(3)?,
                "liczba": r.get::<_, i64>(4)?,
                "sumaGr": r.get::<_, i64>(5)?,
            }))
        })?
        .collect::<rusqlite::Result<Vec<_>>>()?;

    let mut dni: Vec<(String, i64)> = (0..30i64).rev().map(|i| (dodaj_dni(&dzis, -i), 0)).collect();
    let mut q = db.prepare("SELECT utworzono FROM bony WHERE usuniety = 0 AND utworzono >= ?")?;
    for utworzono in q.query_map([teraz - 32 * DZIEN_MS], |r| r.get::<_, i64>(0))? {
        let dzien = data_warszawa(utworzono?);
        if let Some(d) = dni.iter_mut().find(|d| d.0 == dzien) {
            d.1 += 1;
        }
    }
    let dziennie: Vec<Value> = dni.into_iter().map(|(d, n)| json!({"dzien": d, "liczba": n})).collect();

    let linki = json!({
        "aktywne": liczba(db, "SELECT COUNT(*) AS n FROM udostepnienia WHERE uniewazniono = 0 AND wygasa > ?", [teraz])?,
        "uzyciaPrzezLink": liczba(db, "SELECT COUNT(*) AS n FROM bony WHERE usuniety = 0 AND uzyty_przez_link = 1", [])?,
    });
    Ok((konta, bony, wg_sieci, dziennie, linki))
}

async fn pulpit(app: &App) -> Wynik {
    let (konta, bony, wg_sieci, dziennie, linki) = pulpit_bony(&app.db(), teraz_ms())?;

    let (ile_zdjec, bajty_zdjec) = rozmiar_zdjec(app).await?;
    let testerzy = blokuj(&app.testerzy).len();

    let db = app.db();
    let rangi = grupuj(&db, "uzytkownicy", "ranga", &RANGI)?;
    let zgloszenia = grupuj(&db, "zgloszenia", "status", &STATUSY_ZGLOSZEN)?;
    let proby = grupuj(&db, "proby_nauki", "status", &["nowe", "zweryfikowane", "odrzucone"])?;
    let pary = liczba(&db, "SELECT COUNT(*) AS n FROM znajomi", [])? / 2;
    let grupy = liczba(&db, "SELECT COUNT(*) AS n FROM grupy", [])?;
    // bez kopii z udostępnień, żeby nie liczyć tych samych opakowań dwa razy
    let opakowania = db.query_row(
        "SELECT COALESCE(SUM(puszki), 0), COALESCE(SUM(butelki), 0), COALESCE(SUM(opakowania_inne), 0),
                COUNT(COALESCE(puszki, butelki, opakowania_inne))
         FROM bony WHERE usuniety = 0 AND zrodlo_id IS NULL",
        [],
        |r| {
            let (puszki, butelki, inne): (i64, i64, i64) = (r.get(0)?, r.get(1)?, r.get(2)?);
            Ok(json!({"puszki": puszki, "butelki": butelki, "inne": inne, "razem": puszki + butelki + inne, "bonow": r.get::<_, i64>(3)?}))
        },
    )?;
    let wersja = db
        .query_row("SELECT kod, nazwa FROM wydania ORDER BY kod DESC LIMIT 1", [], |r| {
            Ok(json!({"kod": r.get::<_, i64>(0)?, "nazwa": r.get::<_, String>(1)?}))
        })
        .optional()?;

    ok(json!({
        "ok": true,
        "konta": konta,
        "bony": bony,
        "opakowania": opakowania,
        "wgSieci": wg_sieci,
        "dziennie": dziennie,
        "linki": linki,
        "zdjecia": {"liczba": ile_zdjec, "bajty": bajty_zdjec},
        "testerzy": {"liczba": testerzy},
        "rangi": rangi,
        "zgloszenia": zgloszenia,
        "proby": proby,
        "znajomi": {"pary": pary},
        "grupy": {"liczba": grupy},
        "wersja": wersja,
    }))
}

// ---------- Użytkownicy ----------
fn uzytkownicy(app: &App, req: &Zadanie) -> Wynik {
    let szukaj = param(req, "szukaj").trim().to_string();
    let ranga = param(req, "ranga");
    let zablokowany = param(req, "zablokowany");
    let aktywny = param(req, "aktywny");
    if !ranga.is_empty() && !RANGI.contains(&ranga.as_str()) {
        return Err(Blad::dane("Niepoprawna ranga."));
    }
    if !["", "0", "1"].contains(&zablokowany.as_str()) {
        return Err(Blad::dane("Pole \"zablokowany\" musi mieć wartość 0 lub 1."));
    }
    if !["", "7", "30", "90"].contains(&aktywny.as_str()) {
        return Err(Blad::dane("Pole \"aktywny\" musi mieć wartość 7, 30 lub 90."));
    }
    let (od, do_ms) = zakres_dat(req.param("od").as_deref(), req.param("do").as_deref())
        .ok_or_else(|| Blad::dane("Daty muszą mieć format RRRR-MM-DD."))?;

    let teraz = teraz_ms();
    let dzis = data_warszawa(teraz);
    let mut warunki: Vec<&str> = Vec::new();
    let mut parametry: Vec<Sql> = Vec::new();

    if szukaj.contains('@') {
        warunki.push("u.email_hmac = ?");
        parametry.push(Sql::Blob(app.krypto.hmac(&szukaj.to_lowercase())));
    } else if !szukaj.is_empty() {
        let prefiks = szukaj.to_lowercase();
        if !prefiks.bytes().all(|c| matches!(c, b'0'..=b'9' | b'a'..=b'f' | b'-')) {
            return ok(json!({"ok": true, "strona": 1, "stron": 1, "razem": 0, "uzytkownicy": []}));
        }
        warunki.push("u.id LIKE ?");
        parametry.push(Sql::Text(prefiks + "%"));
    }
    if !ranga.is_empty() {
        warunki.push("u.ranga = ?");
        parametry.push(Sql::Text(ranga));
    }
    if !zablokowany.is_empty() {
        warunki.push("u.zablokowany = ?");
        parametry.push(Sql::Integer(i64::from(zablokowany == "1")));
    }
    if let Ok(dni) = aktywny.parse::<i64>() {
        warunki.push("u.ostatnio_aktywny >= ?");
        parametry.push(Sql::Integer(teraz - dni * DZIEN_MS));
    }
    if let Some(od) = od {
        warunki.push("u.utworzono >= ?");
        parametry.push(Sql::Integer(od));
    }
    if let Some(do_ms) = do_ms {
        warunki.push("u.utworzono < ?");
        parametry.push(Sql::Integer(do_ms));
    }
    let gdzie = if warunki.is_empty() { String::new() } else { format!("WHERE {}", warunki.join(" AND ")) };

    let db = app.db();
    let razem: i64 = db.query_row(
        &format!("SELECT COUNT(*) AS razem FROM uzytkownicy u {gdzie}"),
        params_from_iter(&parametry),
        |r| r.get(0),
    )?;
    let (strona, stron, offset) = paginacja(razem, numer_strony(req));
    let mut wszystkie = vec![Sql::Text(dzis), Sql::Integer(teraz)];
    wszystkie.extend(parametry);
    wszystkie.extend([Sql::Integer(NA_STRONE), Sql::Integer(offset)]);
    let mut q = db.prepare(&format!(
        "SELECT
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
         {gdzie}
         ORDER BY u.utworzono DESC
         LIMIT ? OFFSET ?"
    ))?;
    let lista = q
        .query_map(params_from_iter(&wszystkie), |r| {
            let email = app.krypto.odszyfruj(r.get::<_, Option<Vec<u8>>>("email_szyfr")?.as_deref());
            Ok(json!({
                "id": r.get::<_, String>("id")?,
                "emailMaska": maska_emaila(email.as_deref()),
                "ranga": r.get::<_, String>("ranga")?,
                "utworzono": r.get::<_, i64>("utworzono")?,
                "ostatnioAktywny": r.get::<_, i64>("ostatnio_aktywny")?,
                "zablokowany": r.get::<_, i64>("zablokowany")? == 1,
                "bonow": r.get::<_, i64>("bonow")?,
                "aktywnychGr": r.get::<_, i64>("aktywnychGr")?,
                "udostepnien": r.get::<_, i64>("udostepnien")?,
            }))
        })?
        .collect::<rusqlite::Result<Vec<_>>>()?;
    ok(json!({"ok": true, "strona": strona, "stron": stron, "razem": razem, "uzytkownicy": lista}))
}

/// admin nie działa na innym adminie ani właścicielu, nikt nie działa na właścicielu ani na sobie
/// (poza rangą – osobna reguła)
fn cel_dzialania(app: &App, sesja: &Zalogowany, id: &str) -> Result<(), Blad> {
    let cel = konto(&app.db(), id)?.ok_or_else(|| nie_znaleziono("Użytkownik nie istnieje."))?;
    if cel.ranga == "owner" || cel.id == sesja.uzytkownik_id {
        return Err(brak_uprawnien("Tej operacji nie można wykonać na właścicielu ani na własnym koncie."));
    }
    if cel.ranga == "admin" && sesja.ranga != "owner" {
        return Err(brak_uprawnien("Tylko właściciel może wykonać tę operację na administratorze."));
    }
    Ok(())
}

async fn blokada_uzytkownika(app: &App, req: &mut Zadanie, sesja: &Zalogowany, id: &str) -> Wynik {
    cel_dzialania(app, sesja, id)?;
    let d = req.json(65536).await?;
    let Some(zablokowany) = d.get("zablokowany").and_then(Value::as_bool) else {
        return Err(Blad::dane("Wymagane pole logiczne \"zablokowany\"."));
    };
    {
        let db = app.db();
        transakcja::<_, Blad>(&db, || {
            db.execute("UPDATE uzytkownicy SET zablokowany = ? WHERE id = ?", params![i64::from(zablokowany), id])?;
            if zablokowany {
                db.execute("DELETE FROM sesje WHERE uzytkownik_id = ?", [id])?;
            }
            Ok(())
        })?;
    }
    if zablokowany {
        app.admin.usun_sesje_panelu(id);
    }
    ok(json!({"ok": true}))
}

fn wyloguj_uzytkownika(app: &App, sesja: &Zalogowany, id: &str) -> Wynik {
    cel_dzialania(app, sesja, id)?;
    app.db().execute("DELETE FROM sesje WHERE uzytkownik_id = ?", [id])?;
    app.admin.usun_sesje_panelu(id);
    ok(json!({"ok": true}))
}

async fn usun_uzytkownika(app: &App, sesja: &Zalogowany, id: &str) -> Wynik {
    cel_dzialania(app, sesja, id)?;
    let pliki = {
        let db = app.db();
        transakcja::<_, Blad>(&db, || {
            czlonkostwo::wyjdz_z_grupy(&db, id)?; // przekazanie admina / usunięcie pustej grupy, stuby
            let pliki = zalaczniki::usun_wiersze_dla_uzytkownika(&db, id)?;
            db.execute("DELETE FROM uzytkownicy WHERE id = ?", [id])?;
            Ok(pliki)
        })?
    };
    zalaczniki::usun_pliki_z_dysku(app, &pliki).await;
    app.admin.usun_sesje_panelu(id);
    ok(json!({"ok": true}))
}

async fn ranga_uzytkownika(app: &App, req: &mut Zadanie, sesja: &Zalogowany, id: &str) -> Wynik {
    if sesja.ranga != "owner" {
        return Err(brak_uprawnien("Rangi może zmieniać tylko właściciel."));
    }
    let cel = konto(&app.db(), id)?.ok_or_else(|| nie_znaleziono("Użytkownik nie istnieje."))?;
    if cel.ranga == "owner" || cel.id == sesja.uzytkownik_id {
        return Err(brak_uprawnien("Nie można zmienić rangi właściciela ani własnej."));
    }
    let d = req.json(65536).await?;
    let Some(ranga) = d.get("ranga").and_then(Value::as_str).filter(|r| *r == "admin" || *r == "user") else {
        return Err(Blad::dane("Ranga musi mieć wartość \"admin\" albo \"user\"."));
    };
    app.db().execute("UPDATE uzytkownicy SET ranga = ? WHERE id = ?", [ranga, id])?;
    if ranga == "user" {
        app.admin.usun_sesje_panelu(id);
    }
    ok(json!({"ok": true, "ranga": ranga}))
}

// ---------- Słownik sieci sklepów ----------
/// Number(wartosc) || 1
fn wersja_sieci(w: &str) -> i64 {
    w.trim().parse::<f64>().ok().filter(|n| n.is_finite() && *n != 0.0).map_or(1, |n| n as i64)
}

fn podbij_wersje_sieci(db: &Connection) -> rusqlite::Result<()> {
    let nowa = ustawienie(db, "wersja_sieci")?.map_or(1, |w| wersja_sieci(&w)).saturating_add(1);
    ustaw_ustawienie(db, "wersja_sieci", &nowa.to_string())
}

fn pobierz_sieci(app: &App, req: &Zadanie) -> Wynik {
    let szukaj = param(req, "szukaj").trim().to_lowercase();
    let aktywna = param(req, "aktywna");
    if !["", "0", "1"].contains(&aktywna.as_str()) {
        return Err(Blad::dane("Pole \"aktywna\" musi mieć wartość 0 lub 1."));
    }
    let db = app.db();
    let wersja = ustawienie(&db, "wersja_sieci")?.map_or(1, |w| wersja_sieci(&w));

    let mut warunki: Vec<&str> = Vec::new();
    let mut parametry: Vec<Sql> = Vec::new();
    if !szukaj.is_empty() {
        warunki.push(r"(LOWER(s.nazwa) LIKE ? ESCAPE '\' OR s.id LIKE ? ESCAPE '\')");
        let wzor = format!("%{}%", szukaj.replace('\\', r"\\").replace('%', r"\%").replace('_', r"\_"));
        parametry.push(Sql::Text(wzor.clone()));
        parametry.push(Sql::Text(wzor));
    }
    if !aktywna.is_empty() {
        warunki.push("s.aktywna = ?");
        parametry.push(Sql::Integer(i64::from(aktywna == "1")));
    }
    let gdzie = if warunki.is_empty() { String::new() } else { format!("WHERE {}", warunki.join(" AND ")) };
    let razem: i64 = db.query_row(
        &format!("SELECT COUNT(*) AS n FROM sieci s {gdzie}"),
        params_from_iter(&parametry),
        |r| r.get(0),
    )?;
    let (strona, stron, offset) = paginacja(razem, numer_strony(req));
    parametry.extend([Sql::Integer(NA_STRONE), Sql::Integer(offset)]);
    let mut q = db.prepare(&format!(
        "SELECT s.id, s.nazwa, s.litera, s.kolor, s.tylko_placowka, s.aktywna, s.kolejnosc,
                (SELECT COUNT(*) FROM bony b WHERE b.siec = s.id AND b.usuniety = 0) AS bonow
         FROM sieci s
         {gdzie}
         ORDER BY s.kolejnosc ASC, s.nazwa ASC
         LIMIT ? OFFSET ?"
    ))?;
    let sieci = q
        .query_map(params_from_iter(&parametry), |r| {
            Ok(json!({
                "id": r.get::<_, String>(0)?,
                "nazwa": r.get::<_, String>(1)?,
                "litera": r.get::<_, String>(2)?,
                "kolor": r.get::<_, String>(3)?,
                "tylkoPlacowka": r.get::<_, i64>(4)? == 1,
                "aktywna": r.get::<_, i64>(5)? == 1,
                "kolejnosc": r.get::<_, i64>(6)?,
                "bonow": r.get::<_, i64>(7)?,
            }))
        })?
        .collect::<rusqlite::Result<Vec<_>>>()?;
    ok(json!({"ok": true, "wersja": wersja, "strona": strona, "stron": stron, "razem": razem, "sieci": sieci}))
}

struct PolaSieci<'a> {
    nazwa: &'a str,
    litera: &'a str,
    kolor: String,
    tylko_placowka: i64,
    aktywna: i64,
    kolejnosc: i64,
}

fn pola_sieci(d: &Map<String, Value>) -> Result<PolaSieci<'_>, Blad> {
    let nazwa = d
        .get("nazwa")
        .and_then(Value::as_str)
        .filter(|n| (1..=40).contains(&dl(n)))
        .ok_or_else(|| Blad::dane("Nazwa musi mieć od 1 do 40 znaków."))?;
    let litera = d
        .get("litera")
        .and_then(Value::as_str)
        .filter(|l| l.chars().count() == 1)
        .ok_or_else(|| Blad::dane("Litera musi być dokładnie jednym znakiem."))?;
    let kolor = d
        .get("kolor")
        .and_then(Value::as_str)
        .filter(|k| k.len() == 7 && k.strip_prefix('#').is_some_and(|r| r.bytes().all(|c| c.is_ascii_hexdigit())))
        .ok_or_else(|| Blad::dane("Kolor musi być w formacie #RRGGBB."))?;
    let tylko_placowka = d
        .get("tylkoPlacowka")
        .and_then(Value::as_bool)
        .ok_or_else(|| Blad::dane("Pole \"tylkoPlacowka\" musi być wartością logiczną."))?;
    let aktywna = d
        .get("aktywna")
        .and_then(Value::as_bool)
        .ok_or_else(|| Blad::dane("Pole \"aktywna\" musi być wartością logiczną."))?;
    let kolejnosc = d
        .get("kolejnosc")
        .and_then(calkowita)
        .filter(|k| (0..=999).contains(k))
        .ok_or_else(|| Blad::dane("Kolejność musi być liczbą całkowitą z zakresu 0-999."))?;
    Ok(PolaSieci {
        nazwa,
        litera,
        kolor: kolor.to_uppercase(),
        tylko_placowka: i64::from(tylko_placowka),
        aktywna: i64::from(aktywna),
        kolejnosc,
    })
}

fn siec_istnieje(db: &Connection, id: &str) -> rusqlite::Result<bool> {
    Ok(db.query_row("SELECT id FROM sieci WHERE id = ?", [id], |_| Ok(())).optional()?.is_some())
}

/// [a-z0-9_]{2,30}
fn id_sieci(s: &str) -> bool {
    (2..=30).contains(&s.len()) && s.bytes().all(|c| matches!(c, b'a'..=b'z' | b'0'..=b'9' | b'_'))
}

async fn dodaj_siec(app: &App, req: &mut Zadanie) -> Wynik {
    let d = req.json(65536).await?;
    let Some(id) = d.get("id").and_then(Value::as_str).filter(|i| id_sieci(i)) else {
        return Err(Blad::dane("Identyfikator musi mieć 2-30 znaków (małe litery, cyfry, podkreślnik)."));
    };
    let db = app.db();
    if siec_istnieje(&db, id)? {
        return Err(Blad::new(409, "NIEPOPRAWNE_DANE", "Sieć o podanym identyfikatorze już istnieje."));
    }
    let p = pola_sieci(&d)?;
    transakcja::<_, Blad>(&db, || {
        db.execute(
            "INSERT INTO sieci (id, nazwa, litera, kolor, tylko_placowka, aktywna, kolejnosc) VALUES (?, ?, ?, ?, ?, ?, ?)",
            params![id, p.nazwa, p.litera, p.kolor, p.tylko_placowka, p.aktywna, p.kolejnosc],
        )?;
        podbij_wersje_sieci(&db)?;
        Ok(())
    })?;
    ok(json!({"ok": true}))
}

async fn edytuj_siec(app: &App, req: &mut Zadanie, id: &str) -> Wynik {
    if !siec_istnieje(&app.db(), id)? {
        return Err(nie_znaleziono("Sieć nie istnieje."));
    }
    let d = req.json(65536).await?;
    let p = pola_sieci(&d)?;
    let db = app.db();
    transakcja::<_, Blad>(&db, || {
        db.execute(
            "UPDATE sieci SET nazwa = ?, litera = ?, kolor = ?, tylko_placowka = ?, aktywna = ?, kolejnosc = ? WHERE id = ?",
            params![p.nazwa, p.litera, p.kolor, p.tylko_placowka, p.aktywna, p.kolejnosc, id],
        )?;
        podbij_wersje_sieci(&db)?;
        Ok(())
    })?;
    ok(json!({"ok": true}))
}

// ---------- Zgłoszenia od użytkowników ----------
const SELECT_ZGLOSZEN: &str = "SELECT z.*, u.email_szyfr FROM zgloszenia z LEFT JOIN uzytkownicy u ON u.id = z.uzytkownik_id";

/// obiekt zgłoszenia z pustą listą załączników (uzupełnia ją `dolacz_zalaczniki`)
fn opis_zgloszenia(app: &App, w: &Row) -> rusqlite::Result<Value> {
    let tajne = |k: &str| -> rusqlite::Result<Option<String>> {
        Ok(app.krypto.odszyfruj(w.get::<_, Option<Vec<u8>>>(k)?.as_deref()))
    };
    let email_szyfr: Option<Vec<u8>> = w.get("email_szyfr")?;
    let uzytkownik_id: Option<String> = w.get("uzytkownik_id")?;
    let uzytkownik = (uzytkownik_id.is_some_and(|u| !u.is_empty()) && email_szyfr.is_some())
        .then(|| maska_emaila(app.krypto.odszyfruj(email_szyfr.as_deref()).as_deref()));
    Ok(json!({
        "id": w.get::<_, String>("id")?,
        "typ": w.get::<_, String>("typ")?,
        "tresc": tajne("tresc_szyfr")?.unwrap_or_default(),
        "status": w.get::<_, String>("status")?,
        "wersjaApp": w.get::<_, Option<String>>("wersja_app")?,
        "notatka": tajne("notatka_szyfr")?,
        "odpowiedz": tajne("odpowiedz_szyfr")?,
        "uzytkownik": uzytkownik,
        "zalaczniki": [],
        "utworzono": w.get::<_, i64>("utworzono")?,
        "zmieniono": w.get::<_, i64>("zmieniono")?,
    }))
}

fn dolacz_zalaczniki(db: &Connection, zgloszenia: &mut [Value]) -> rusqlite::Result<()> {
    let mapa = {
        let ids: Vec<&str> = zgloszenia.iter().filter_map(|z| z["id"].as_str()).collect();
        zalaczniki::lista_dla_zgloszen(db, &ids)?
    };
    for z in zgloszenia {
        let lista: Vec<Value> = z["id"]
            .as_str()
            .and_then(|id| mapa.get(id))
            .map_or_else(Vec::new, |l| l.iter().map(|a| a.opis()).collect());
        z["zalaczniki"] = Value::Array(lista);
    }
    Ok(())
}

fn lista_zgloszen(app: &App, req: &Zadanie) -> Wynik {
    let status = param(req, "status");
    let typ = param(req, "typ");
    let szukaj = param(req, "szukaj").trim().to_lowercase();
    if !status.is_empty() && !STATUSY_ZGLOSZEN.contains(&status.as_str()) {
        return Err(Blad::dane("Niepoprawny status."));
    }
    if !typ.is_empty() && !TYPY_ZGLOSZEN.contains(&typ.as_str()) {
        return Err(Blad::dane("Niepoprawny typ."));
    }

    let mut warunki: Vec<&str> = Vec::new();
    let mut parametry: Vec<Sql> = Vec::new();
    if !status.is_empty() {
        warunki.push("z.status = ?");
        parametry.push(Sql::Text(status));
    }
    if !typ.is_empty() {
        warunki.push("z.typ = ?");
        parametry.push(Sql::Text(typ));
    }
    let gdzie = if warunki.is_empty() { String::new() } else { format!("WHERE {}", warunki.join(" AND ")) };
    let strona_zadana = numer_strony(req);
    let db = app.db();

    if szukaj.is_empty() {
        let razem: i64 = db.query_row(
            &format!("SELECT COUNT(*) AS n FROM zgloszenia z {gdzie}"),
            params_from_iter(&parametry),
            |r| r.get(0),
        )?;
        let (strona, stron, offset) = paginacja(razem, strona_zadana);
        parametry.extend([Sql::Integer(NA_STRONE), Sql::Integer(offset)]);
        let mut q = db.prepare(&format!("{SELECT_ZGLOSZEN} {gdzie} ORDER BY z.utworzono DESC, z.id LIMIT ? OFFSET ?"))?;
        let mut wiersze = q
            .query_map(params_from_iter(&parametry), |w| opis_zgloszenia(app, w))?
            .collect::<rusqlite::Result<Vec<_>>>()?;
        dolacz_zalaczniki(&db, &mut wiersze)?;
        return ok(json!({"ok": true, "strona": strona, "stron": stron, "razem": razem, "zgloszenia": wiersze}));
    }
    // treść jest szyfrowana – wyszukiwanie po odszyfrowaniu w pamięci (z limitem)
    parametry.push(Sql::Integer(MAX_WYNIKOW_SZUKANIA));
    let mut q = db.prepare(&format!("{SELECT_ZGLOSZEN} {gdzie} ORDER BY z.utworzono DESC, z.id LIMIT ?"))?;
    let mut wszystkie = q
        .query_map(params_from_iter(&parametry), |w| opis_zgloszenia(app, w))?
        .collect::<rusqlite::Result<Vec<_>>>()?;
    wszystkie.retain(|z| {
        ["tresc", "notatka", "odpowiedz", "wersjaApp"]
            .iter()
            .any(|k| z[*k].as_str().is_some_and(|t| t.to_lowercase().contains(&szukaj)))
    });
    let razem = wszystkie.len() as i64;
    let (strona, stron, offset) = paginacja(razem, strona_zadana);
    let mut wybrane: Vec<Value> = wszystkie.into_iter().skip(offset as usize).take(NA_STRONE as usize).collect();
    dolacz_zalaczniki(&db, &mut wybrane)?;
    ok(json!({"ok": true, "strona": strona, "stron": stron, "razem": razem, "zgloszenia": wybrane}))
}

fn sprawdz_zgloszenie(db: &Connection, id: &str) -> Result<(), Blad> {
    db.query_row("SELECT id FROM zgloszenia WHERE id = ?", [id], |_| Ok(()))
        .optional()?
        .ok_or_else(|| nie_znaleziono("Zgłoszenie nie istnieje."))
}

async fn edytuj_zgloszenie(app: &App, req: &mut Zadanie, id: &str) -> Wynik {
    sprawdz_zgloszenie(&app.db(), id)?;
    let d = req.json(65536).await?;
    let mut zmiany: Vec<String> = Vec::new();
    let mut parametry: Vec<Sql> = Vec::new();
    let mut zamykane = false;
    if let Some(status) = d.get("status") {
        let Some(status) = status.as_str().filter(|s| STATUSY_ZGLOSZEN.contains(s)) else {
            return Err(Blad::dane("Niepoprawny status."));
        };
        zamykane = status == "zrobione" || status == "odrzucone";
        zmiany.push("status = ?".into());
        parametry.push(Sql::Text(status.into()));
    }
    for (pole, kolumna) in [("notatka", "notatka_szyfr"), ("odpowiedz", "odpowiedz_szyfr")] {
        let Some(v) = d.get(pole) else { continue };
        let tekst = match v {
            Value::Null => "",
            Value::String(s) if dl(s) <= MAX_TEKST_ZGLOSZENIA => s.trim(),
            _ => return Err(Blad::dane(format!("Pole \"{pole}\" może mieć maksymalnie {MAX_TEKST_ZGLOSZENIA} znaków."))),
        };
        zmiany.push(format!("{kolumna} = ?"));
        parametry.push(if tekst.is_empty() { Sql::Null } else { Sql::Blob(app.krypto.szyfruj(tekst)) });
    }
    if zmiany.is_empty() {
        return Err(Blad::dane("Brak pól do zmiany."));
    }
    zmiany.push("zmieniono = ?".into());
    parametry.push(Sql::Integer(teraz_ms()));
    parametry.push(Sql::Text(id.into()));
    let pliki = {
        let db = app.db();
        transakcja::<_, Blad>(&db, || {
            db.execute(&format!("UPDATE zgloszenia SET {} WHERE id = ?", zmiany.join(", ")), params_from_iter(&parametry))?;
            Ok(if zamykane { zalaczniki::usun_wiersze_dla_zgloszenia(&db, id)? } else { Vec::new() })
        })?
    };
    zalaczniki::usun_pliki_z_dysku(app, &pliki).await;
    let db = app.db();
    let mut wynik = vec![db.query_row(&format!("{SELECT_ZGLOSZEN} WHERE z.id = ?"), [id], |w| opis_zgloszenia(app, w))?];
    dolacz_zalaczniki(&db, &mut wynik)?;
    ok(json!({"ok": true, "zgloszenie": wynik.pop()}))
}

async fn usun_zgloszenie(app: &App, id: &str) -> Wynik {
    let pliki = {
        let db = app.db();
        sprawdz_zgloszenie(&db, id)?;
        transakcja::<_, Blad>(&db, || {
            let pliki = zalaczniki::usun_wiersze_dla_zgloszenia(&db, id)?;
            db.execute("DELETE FROM zgloszenia WHERE id = ?", [id])?;
            Ok(pliki)
        })?
    };
    zalaczniki::usun_pliki_z_dysku(app, &pliki).await;
    ok(json!({"ok": true}))
}

async fn pobierz_zalacznik(app: &App, req: &Zadanie, zgloszenie_id: &str, zalacznik_id: &str) -> Wynik {
    let w = zalaczniki::pobierz_wiersz(&app.db(), zgloszenie_id, zalacznik_id)?
        .ok_or_else(|| nie_znaleziono("Załącznik nie istnieje."))?;
    let ext = zalaczniki::rozszerzenie(&w.typ).ok_or_else(|| blad_500("Nieobsługiwany typ załącznika."))?;
    let mut bufor = zalaczniki::odczytaj_plik(app, &w.plik).await.map_err(|status| {
        if status == 404 {
            nie_znaleziono("Plik załącznika nie został znaleziony.")
        } else {
            blad_500("Nie udało się odszyfrować załącznika.")
        }
    })?;
    let rozmiar = bufor.len() as i64;
    let sposob = if req.param("pobierz").as_deref() == Some("1") { "attachment" } else { "inline" };
    let dyspozycja = format!("{sposob}; filename=\"zalacznik-{}.{ext}\"", w.id);
    let naglowki = [
        ("X-Robots-Tag", "noindex, nofollow"),
        ("Content-Type", w.typ.as_str()),
        ("Content-Disposition", dyspozycja.as_str()),
        ("Accept-Ranges", "bytes"),
        ("Cache-Control", "no-store"),
    ];
    let (status, start, koniec) = match zakres_bajtow(req, rozmiar) {
        Ok(None) => (200, 0, rozmiar - 1),
        Ok(Some((s, k))) => (206, s, k),
        Err(()) => {
            let mut o = odpowiedz(416, puste(), &naglowki);
            ustaw(&mut o, "Content-Range", &format!("bytes */{rozmiar}"));
            return Ok(o);
        }
    };
    let ile = (koniec - start + 1).max(0) as usize;
    let cialo = if req.metoda == Method::HEAD {
        puste()
    } else {
        bufor.truncate(start as usize + ile);
        bufor.drain(..start as usize);
        pelne(bufor)
    };
    let mut o = odpowiedz(status, cialo, &naglowki);
    if status == 206 {
        ustaw(&mut o, "Content-Range", &format!("bytes {start}-{koniec}/{rozmiar}"));
    }
    ustaw(&mut o, "Content-Length", &ile.to_string());
    Ok(o)
}

// ---------- Regulamin ----------
fn opis_regulaminu(r: &Row) -> rusqlite::Result<Value> {
    Ok(json!({"wersja": r.get::<_, i64>(0)?, "md": r.get::<_, String>(1)?, "utworzono": r.get::<_, i64>(2)?}))
}

fn pobierz_regulamin(app: &App) -> Wynik {
    let db = app.db();
    let aktualny = db
        .query_row("SELECT wersja, md, utworzono FROM regulamin ORDER BY wersja DESC LIMIT 1", [], opis_regulaminu)
        .optional()?;
    let mut q = db.prepare("SELECT wersja, utworzono FROM regulamin ORDER BY wersja DESC")?;
    let historia = q
        .query_map([], |r| Ok(json!({"wersja": r.get::<_, i64>(0)?, "utworzono": r.get::<_, i64>(1)?})))?
        .collect::<rusqlite::Result<Vec<_>>>()?;
    ok(json!({"ok": true, "aktualny": aktualny, "historia": historia}))
}

fn regulamin_wersja(app: &App, wersja: i64) -> Wynik {
    let w = app
        .db()
        .query_row("SELECT wersja, md, utworzono FROM regulamin WHERE wersja = ?", [wersja], |r| {
            Ok(json!({"ok": true, "wersja": r.get::<_, i64>(0)?, "md": r.get::<_, String>(1)?, "utworzono": r.get::<_, i64>(2)?}))
        })
        .optional()?
        .ok_or_else(|| nie_znaleziono("Taka wersja regulaminu nie istnieje."))?;
    ok(w)
}

async fn publikuj_regulamin(app: &App, req: &mut Zadanie, sesja: &Zalogowany) -> Wynik {
    let d = req.json(MAX_REGULAMIN * 4).await?;
    let Some(md) = d.get("md").and_then(Value::as_str).filter(|m| !m.trim().is_empty()) else {
        return Err(Blad::dane("Treść regulaminu nie może być pusta."));
    };
    if md.len() > MAX_REGULAMIN {
        return Err(Blad::dane("Regulamin może mieć maksymalnie 100 kB."));
    }
    let wersja = {
        let db = app.db();
        transakcja::<_, Blad>(&db, || {
            let m: Option<i64> = db.query_row("SELECT MAX(wersja) AS m FROM regulamin", [], |r| r.get(0))?;
            let wersja = m.unwrap_or(0) + 1;
            db.execute(
                "INSERT INTO regulamin (wersja, md, utworzono, autor_id) VALUES (?, ?, ?, ?)",
                params![wersja, md, teraz_ms(), sesja.uzytkownik_id],
            )?;
            Ok(wersja)
        })?
    };
    log("Admin: opublikowano nową wersję regulaminu");
    Ok(odp_json(201, &json!({"ok": true, "wersja": wersja})))
}

// ---------- Zdjęcia (starsze endpointy, po dniach i plikach) ----------
async fn lista_zdjec(app: &App, req: &Zadanie) -> Wynik {
    let katalog = app.zdjecia_dir();
    let dzien = param(req, "dzien");

    if !dzien.is_empty() {
        if !nazwa_dnia(&dzien) {
            return Err(Blad::dane("Niepoprawny format dnia (RRRR-MM-DD)."));
        }
        let kat_dnia = katalog.join(&dzien);
        let wynik = tokio::task::spawn_blocking(move || zdjecia_w_katalogu(&kat_dnia)).await.map_err(Blad::serwer)?;
        let mut pliki = match wynik {
            Ok(p) => p,
            Err(e) if e.kind() == std::io::ErrorKind::NotFound => Vec::new(),
            Err(_) => return Err(blad_500("Błąd odczytu katalogu zdjęć.")),
        };
        pliki.sort_by(|a, b| a.0.cmp(&b.0));
        let pliki: Vec<Value> = pliki
            .into_iter()
            .filter_map(|(nazwa, bajty)| bajty.map(|b| json!({"nazwa": nazwa, "bajty": b})))
            .collect();
        return ok(json!({"ok": true, "pliki": pliki}));
    }

    let dni = tokio::task::spawn_blocking(move || {
        let mut katalogi = katalogi_dni(&katalog).unwrap_or_default();
        katalogi.sort_by(|a, b| b.cmp(a)); // od najnowszego
        statystyki_dni(&katalog, katalogi)
    })
    .await
    .map_err(Blad::serwer)?;
    let dni: Vec<Value> = dni.into_iter().map(|(d, l, b)| json!({"dzien": d, "liczba": l, "bajty": b})).collect();
    ok(json!({"ok": true, "dni": dni}))
}

/// `dzien` i `plik` sprawdza już tabela tras, więc ścieżka nie wyjdzie poza katalog zdjęć
async fn pobierz_zdjecie(app: &App, req: &Zadanie, dzien: &str, plik: &str) -> Wynik {
    let pelna = app.zdjecia_dir().join(dzien).join(plik);
    let st = tokio::fs::metadata(&pelna)
        .await
        .ok()
        .filter(|s| s.is_file())
        .ok_or_else(|| nie_znaleziono("Zdjęcie nie zostało znalezione."))?;
    let cialo = if req.metoda == Method::HEAD { puste() } else { strumien(tokio::fs::File::open(&pelna).await?) };
    let dlugosc = st.len().to_string();
    Ok(odpowiedz(
        200,
        cialo,
        &[("Content-Type", "image/jpeg"), ("Content-Length", dlugosc.as_str()), ("Cache-Control", "private, max-age=3600")],
    ))
}

async fn usun_zdjecie(app: &App, dzien: &str, plik: &str) -> Wynik {
    let pelna = app.zdjecia_dir().join(dzien).join(plik);
    let Ok(st) = tokio::fs::metadata(&pelna).await else {
        return Err(nie_znaleziono("Zdjęcie nie zostało znalezione."));
    };
    if tokio::fs::remove_file(&pelna).await.is_err() {
        return Err(blad_500("Nie udało się usunąć zdjęcia."));
    }
    app.admin.uniewaznij_cache();
    // wiersz próby do nauki (jeśli jest)
    app.db().execute("DELETE FROM proby_nauki WHERE id = ?", [plik.trim_end_matches(".jpg").to_lowercase()])?;
    app.odejmij_bajty(st.len());
    if let Some(katalog) = pelna.parent() {
        let _ = tokio::fs::remove_dir(katalog).await; // pusty katalog dnia
    }
    ok(json!({"ok": true}))
}

// ---------- Testerzy ----------
async fn wczytaj_testerow(app: &App) -> Result<String, Blad> {
    match tokio::fs::read(app.testerzy_plik()).await {
        Ok(b) => Ok(String::from_utf8_lossy(&b).into_owned()),
        Err(e) if e.kind() == std::io::ErrorKind::NotFound => Ok(String::new()),
        Err(_) => Err(blad_500("Błąd odczytu pliku testerów.")),
    }
}

/// (email, android, data)
fn wpisy_testerow(zawartosc: &str) -> Vec<(String, bool, Value)> {
    zawartosc
        .split('\n')
        .filter_map(|linia| {
            let o: Value = serde_json::from_str(linia).ok()?; // uszkodzoną linię pomijamy
            let email = o.get("email")?.as_str()?.to_string();
            // obj.data || ''
            let data = o
                .get("data")
                .filter(|d| match d {
                    Value::Null => false,
                    Value::Bool(b) => *b,
                    Value::Number(n) => n.as_f64() != Some(0.0),
                    Value::String(s) => !s.is_empty(),
                    _ => true,
                })
                .cloned()
                .unwrap_or_else(|| json!(""));
            Some((email, o.get("android") == Some(&Value::Bool(true)), data))
        })
        .collect()
}

async fn pobierz_testerow(app: &App) -> Wynik {
    let testerzy: Vec<Value> = wpisy_testerow(&wczytaj_testerow(app).await?)
        .into_iter()
        .map(|(email, android, data)| json!({"email": email, "android": android, "data": data}))
        .collect();
    ok(json!({"ok": true, "testerzy": testerzy}))
}

async fn pobierz_testerow_csv(app: &App, req: &Zadanie) -> Wynik {
    let mut csv = String::from("\u{FEFF}email;android;data\r\n");
    for (email, android, data) in wpisy_testerow(&wczytaj_testerow(app).await?) {
        let data = data.as_str().map_or_else(|| data.to_string(), str::to_string);
        csv.push_str(&format!("{};{android};{}\r\n", uciekaj_csv(&email), uciekaj_csv(&data)));
    }
    let dlugosc = csv.len().to_string();
    let cialo = if req.metoda == Method::HEAD { puste() } else { pelne(csv) };
    Ok(odpowiedz(
        200,
        cialo,
        &[
            ("Content-Type", "text/csv; charset=utf-8"),
            ("Content-Disposition", "attachment; filename=\"testerzy.csv\""),
            ("Content-Length", dlugosc.as_str()),
            ("Cache-Control", "no-store"),
        ],
    ))
}

async fn usun_testera(app: &App, req: &mut Zadanie) -> Wynik {
    let d = req.json(65536).await?;
    let adres = d.get("email").and_then(Value::as_str).unwrap_or("").trim().to_lowercase();
    if adres.is_empty() {
        return Err(Blad::dane("Wymagane pole email."));
    }
    // ta sama blokada co przy zapisie na testy – inaczej nowy adres mógłby zniknąć przy podmianie pliku
    let mut testerzy = blokuj(&app.testerzy);
    let plik = app.testerzy_plik();
    let zawartosc = match std::fs::read_to_string(&plik) {
        Ok(z) => z,
        Err(e) if e.kind() == std::io::ErrorKind::NotFound => String::new(),
        Err(_) => return Err(blad_500("Błąd zapisu pliku testerów.")),
    };
    let mut nowa = String::new();
    for linia in zawartosc.split('\n').filter(|l| !l.trim().is_empty()) {
        // uszkodzoną linię zachowujemy
        let usuwana = serde_json::from_str::<Value>(linia)
            .ok()
            .is_some_and(|o| o.get("email").and_then(Value::as_str).is_some_and(|e| e.trim().to_lowercase() == adres));
        if !usuwana {
            nowa.push_str(linia);
            nowa.push('\n');
        }
    }
    let tmp = plik.with_file_name(format!("testerzy_{}.tmp", uuid::Uuid::new_v4()));
    if std::fs::write(&tmp, nowa).and_then(|()| std::fs::rename(&tmp, &plik)).is_err() {
        let _ = std::fs::remove_file(&tmp);
        return Err(blad_500("Błąd zapisu pliku testerów."));
    }
    testerzy.retain(|t| t.trim().to_lowercase() != adres);
    ok(json!({"ok": true}))
}

// ---------- Tabela tras ----------
/// [A-Za-z0-9_-]{1,64}
fn poprawne_id(s: &str) -> bool {
    (1..=64).contains(&s.len()) && s.bytes().all(|c| c.is_ascii_alphanumeric() || c == b'_' || c == b'-')
}

/// [0-9a-f-]{36}
fn uuid_male(s: &str) -> bool {
    s.len() == 36 && s.bytes().all(|c| matches!(c, b'0'..=b'9' | b'a'..=b'f' | b'-'))
}

/// zdjęcia do nauki: metodę sprawdza tabela tras, resztę robi admin_proby
async fn do_prob(app: &Arc<App>, req: &mut Zadanie, rel: &str, dozwolone: &[Method]) -> Wynik {
    if !dozwolone.contains(&req.metoda) {
        return Err(Blad::metoda());
    }
    admin_proby::obsluz(app, req, rel)
        .await
        .unwrap_or_else(|| Err(nie_znaleziono("Nie znaleziono.")))
}

/// trasy po sprawdzeniu sesji i CSRF; `rel` = ścieżka bez prefiksu panelu
async fn trasa(app: &Arc<App>, req: &mut Zadanie, sesja: &Zalogowany, rel: &str) -> Wynik {
    let m = req.metoda.clone();
    let get = m == Method::GET;
    let czytanie = get || m == Method::HEAD;
    let post = m == Method::POST;
    let put = m == Method::PUT;
    let delete = m == Method::DELETE;
    let czesci: Vec<&str> = rel.split('/').collect();

    match czesci.as_slice() {
        ["", "wylogowanie"] if post => wylogowanie(app, req, sesja),
        ["", "wylogowanie"] => Err(Blad::metoda()),
        ["", "pulpit"] if get => pulpit(app).await,
        ["", "pulpit"] => Err(Blad::metoda()),
        ["", "uzytkownicy"] if get => uzytkownicy(app, req),
        ["", "uzytkownicy"] => Err(Blad::metoda()),
        ["", "uzytkownicy", id, "blokada"] if poprawne_id(id) && post => blokada_uzytkownika(app, req, sesja, id).await,
        ["", "uzytkownicy", id, "wyloguj"] if poprawne_id(id) && post => wyloguj_uzytkownika(app, sesja, id),
        ["", "uzytkownicy", id, "ranga"] if poprawne_id(id) && post => ranga_uzytkownika(app, req, sesja, id).await,
        ["", "uzytkownicy", id, "blokada" | "wyloguj" | "ranga"] if poprawne_id(id) => Err(Blad::metoda()),
        ["", "uzytkownicy", id] if poprawne_id(id) && delete => usun_uzytkownika(app, sesja, id).await,
        ["", "uzytkownicy", id] if poprawne_id(id) => Err(Blad::metoda()),
        ["", "sieci"] if get => pobierz_sieci(app, req),
        ["", "sieci"] if post => dodaj_siec(app, req).await,
        ["", "sieci"] => Err(Blad::metoda()),
        ["", "sieci", id] if id_sieci(id) && put => edytuj_siec(app, req, id).await,
        ["", "sieci", id] if id_sieci(id) => Err(Blad::metoda()),
        ["", "zdjecia"] if get => lista_zdjec(app, req).await,
        ["", "zdjecia"] => Err(Blad::metoda()),
        ["", "zdjecia", dzien, plik] if nazwa_dnia(dzien) && plik.strip_suffix(".jpg").is_some_and(uuid_male) => {
            if czytanie {
                pobierz_zdjecie(app, req, dzien, plik).await
            } else if delete {
                usun_zdjecie(app, dzien, plik).await
            } else {
                Err(Blad::metoda())
            }
        }
        ["", "testerzy"] if get => pobierz_testerow(app).await,
        ["", "testerzy"] if delete => usun_testera(app, req).await,
        ["", "testerzy"] => Err(Blad::metoda()),
        ["", "testerzy.csv"] if czytanie => pobierz_testerow_csv(app, req).await,
        ["", "testerzy.csv"] => Err(Blad::metoda()),
        ["", "proby"] => do_prob(app, req, rel, &[Method::GET]).await,
        ["", "proby", "eksport.zip"] => do_prob(app, req, rel, &[Method::GET, Method::HEAD]).await,
        ["", "proby", id, "zdjecie"] if uuid_male(id) => do_prob(app, req, rel, &[Method::GET, Method::HEAD]).await,
        ["", "proby", id] if uuid_male(id) => do_prob(app, req, rel, &[Method::PUT, Method::DELETE]).await,
        ["", "zgloszenia"] if get => lista_zgloszen(app, req),
        ["", "zgloszenia"] => Err(Blad::metoda()),
        ["", "zgloszenia", id] if poprawne_id(id) && put => edytuj_zgloszenie(app, req, id).await,
        ["", "zgloszenia", id] if poprawne_id(id) && delete => usun_zgloszenie(app, id).await,
        ["", "zgloszenia", id] if poprawne_id(id) => Err(Blad::metoda()),
        ["", "zgloszenia", z, "zalaczniki", a] if poprawne_id(z) && poprawne_id(a) => {
            if czytanie {
                pobierz_zalacznik(app, req, z, a).await
            } else {
                Err(Blad::metoda())
            }
        }
        ["", "regulamin"] if get => pobierz_regulamin(app),
        ["", "regulamin"] if post => publikuj_regulamin(app, req, sesja).await,
        ["", "regulamin"] => Err(Blad::metoda()),
        ["", "regulamin", w] if (1..=9).contains(&w.len()) && w.bytes().all(|c| c.is_ascii_digit()) => {
            if get {
                regulamin_wersja(app, w.parse().unwrap_or(0))
            } else {
                Err(Blad::metoda())
            }
        }
        ["", "wydania"] if get => admin_wydania::lista(app),
        ["", "wydania"] if post => admin_wydania::wgraj(app, req, &sesja.uzytkownik_id).await,
        ["", "wydania"] => Err(Blad::metoda()),
        ["", "wydania", id] if poprawne_id(id) => {
            if !delete {
                Err(Blad::metoda())
            } else if sesja.ranga != "owner" {
                Err(brak_uprawnien("Wydania może usuwać tylko właściciel."))
            } else {
                admin_wydania::usun(app, id).await
            }
        }
        ["", "wydania", id, "apk"] if poprawne_id(id) => {
            if czytanie {
                admin_wydania::pobierz(app, req, id).await
            } else {
                Err(Blad::metoda())
            }
        }
        _ => Err(nie_znaleziono("Nie znaleziono.")),
    }
}

// ---------- Główny ruter modułu ----------
async fn ruter(app: &Arc<App>, req: &mut Zadanie, rel: &str) -> Wynik {
    // logowanie: otwarte, z limitem IP
    if rel == "/logowanie" {
        if req.metoda != Method::POST {
            return Err(Blad::metoda());
        }
        return logowanie(app, req).await;
    }

    let sesja = sprawdz_sesje(app, req)?;

    if rel == "/sesja" {
        if req.metoda != Method::GET {
            return Err(Blad::metoda());
        }
        let Some(s) = sesja else { return Err(Blad::new(401, "BRAK_AUTORYZACJI", "Brak aktywnej sesji.")) };
        return ok(json!({"ok": true, "csrf": s.csrf, "ja": s.ja}));
    }

    let Some(sesja) = sesja else { return Err(Blad::new(401, "BRAK_AUTORYZACJI", "Brak autoryzacji.")) };
    // metody zmieniające stan wymagają nagłówka X-Admin-CSRF
    if [Method::POST, Method::PUT, Method::DELETE].contains(&req.metoda)
        && !req.naglowek("x-admin-csrf").is_some_and(|n| !n.is_empty() && stale_czasowo_rowne(n, &sesja.csrf))
    {
        return Err(Blad::new(403, "BRAK_AUTORYZACJI", "Niepoprawny token CSRF."));
    }
    trasa(app, req, &sesja, rel).await
}

pub async fn obsluz(app: &Arc<App>, req: &mut Zadanie) -> Option<Wynik> {
    let rel = req.sciezka.strip_prefix(PREFIKS).filter(|r| r.is_empty() || r.starts_with('/'))?.to_string();
    if app.owner_email.is_none() {
        return Some(Err(nie_znaleziono("Nie znaleziono.")));
    }
    app.admin.sprzatanie_apk.get_or_init(|| admin_wydania::posprzataj_tymczasowe(app));

    let wynik = ruter(app, req, &rel).await;
    if wynik.is_err() {
        // klient może jeszcze wysyłać treść (np. APK) – bez tego mógłby nie dostać odpowiedzi
        req.oproznij().await;
    }
    let mut o = wynik.unwrap_or_else(Blad::odpowiedz);
    ustaw(&mut o, "X-Robots-Tag", "noindex, nofollow");
    Some(Ok(o))
}
