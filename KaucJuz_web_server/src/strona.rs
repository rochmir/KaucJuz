//! Ruch spoza /api/v1/: healthz, zdjęcia bonów, zapisy na testy, strony i pliki statyczne.
//! Nie logujemy ścieżek żądań, e-maili ani adresów IP.

use crate::admin_proby::{waliduj_pola, wylicz_termin};
use crate::app::App;
use crate::publiczne;
use crate::wspolne::*;
use base64::engine::{DecodePaddingMode, Engine, GeneralPurpose, GeneralPurposeConfig};
use hyper::Method;
use rusqlite::{params, Connection};
use serde_json::{json, Map, Value};
use std::path::{Component, Path, PathBuf};
use std::sync::{Arc, LazyLock};
use std::time::UNIX_EPOCH;
use tokio::io::{AsyncReadExt, AsyncWriteExt};

const MAX_ZDJECIE: usize = 8 * 1024 * 1024; // 8 MB
const LIMIT_ZDJEC_IP: usize = 40; // na godzinę
const LIMIT_TESTY_IP: usize = 10; // na godzinę

const TYP_HTML: &str = "text/html; charset=utf-8";
const STRONA_404: &str = r#"<!doctype html><html lang="pl"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1"><title>Nie znaleziono – KaucJuż</title><link rel="stylesheet" href="/css/style.css"></head><body><main class="blad404"><h1>Tu nic nie ma</h1><p>Strony, której szukasz, nie znaleźliśmy.</p><a class="btn" href="/">Wróć na stronę główną</a></main></body></html>"#;

/// dzisiejsza data UTC, RRRR-MM-DD
pub fn dzisiaj() -> String {
    chrono::Utc::now().format("%Y-%m-%d").to_string()
}

/// błąd spoza API v1: {"ok":false,"blad":..} (bez pola "kod")
fn blad(status: u16, tekst: &str, zamknij: bool) -> Odp {
    let mut o = odp_json(status, &json!({"ok": false, "blad": tekst}));
    if zamknij {
        ustaw(&mut o, "Connection", "close");
    }
    o
}

fn zla_metoda() -> Odp {
    blad(405, "Niedozwolona metoda.", false)
}

/// błąd przed odczytaniem całej treści: najpierw ją opróżniamy, potem zamykamy połączenie
async fn odrzuc(req: &mut Zadanie, status: u16, tekst: &str) -> Odp {
    req.oproznij().await;
    blad(status, tekst, true)
}

// ---------- dane do nauki: walidacja X-Dane i wymiary JPEG ----------
// Zwraca wyłącznie pola z listy poniżej i ich ramki; błędne pomija po cichu. Nic poza nimi nigdy nie jest zapisywane.
fn dane_z_naglowka(db: &Connection, naglowek: &str) -> Option<(Map<String, Value>, Option<Value>)> {
    static WZOR: LazyLock<regex::Regex> = LazyLock::new(|| regex::Regex::new("^[A-Za-z0-9_-]+={0,2}$").unwrap());
    if naglowek.len() > 4096 || !WZOR.is_match(naglowek) {
        return None;
    }
    // tolerancyjnie jak Buffer.from(.., 'base64url')
    let mut kod = naglowek.trim_end_matches('=');
    if kod.len() % 4 == 1 {
        kod = &kod[..kod.len() - 1];
    }
    let silnik = GeneralPurpose::new(
        &base64::alphabet::URL_SAFE,
        GeneralPurposeConfig::new()
            .with_decode_allow_trailing_bits(true)
            .with_decode_padding_mode(DecodePaddingMode::Indifferent),
    );
    let bufor = silnik.decode(kod).ok()?;
    if bufor.len() > 3072 {
        return None;
    }
    let d: Value = serde_json::from_str(&String::from_utf8_lossy(&bufor)).ok()?;
    let d = d.as_object()?;
    let mut wynik = Map::new();
    if let Some(siec) = d.get("siec").and_then(Value::as_str).filter(|s| dl(s) <= 40) {
        if db.query_row("SELECT 1 FROM sieci WHERE id = ?", [siec], |_| Ok(())).is_ok() {
            wynik.insert("siec".into(), siec.into());
        }
    }
    if let Some(kwota) = d.get("kwotaGr").and_then(calkowita).filter(|k| (1..=50000).contains(k)) {
        wynik.insert("kwotaGr".into(), kwota.into());
    }
    for pole in ["termin", "dataWydania"] {
        if let Some(data) = d.get(pole).and_then(Value::as_str).filter(|s| poprawna_data(s)) {
            wynik.insert(pole.into(), data.into());
        }
    }
    for (pole, zakres) in [("puszki", 0..=1000), ("butelki", 0..=1000), ("opakowaniaInne", 0..=1000), ("dniWaznosci", 1..=730)] {
        if let Some(n) = d.get(pole).and_then(calkowita).filter(|n| zakres.contains(n)) {
            wynik.insert(pole.into(), n.into());
        }
    }
    if let Some(adres) = d.get("adres").and_then(Value::as_str).map(str::trim).filter(|s| !s.is_empty() && dl(s) <= 200) {
        wynik.insert("adres".into(), adres.into());
    }
    if let Some(tylko) = d.get("tylkoPlacowka").and_then(Value::as_bool) {
        wynik.insert("tylkoPlacowka".into(), tylko.into());
    }
    wylicz_termin(&mut wynik);
    // starsza aplikacja wysyła osobne ramki „puszki” i „butelki”; bez mapowania przepadłaby cała lista
    let mut pola = d.get("pola").cloned();
    for r in pola.as_mut().and_then(Value::as_array_mut).into_iter().flatten() {
        if let Some(pole) = r.get_mut("pole") {
            if matches!(pole.as_str(), Some("puszki" | "butelki")) {
                *pole = "opakowania".into();
            }
        }
    }
    let ramki = pola.and_then(|p| waliduj_pola(&p).ok()).filter(|p| p.as_array().is_some_and(|l| !l.is_empty()));
    Some((wynik, ramki))
}

/// (szerokość, wysokość) z markera SOF; None, gdy nie uda się odczytać
fn wymiary_jpeg(b: &[u8]) -> Option<(u16, u16)> {
    let u16be = |i: usize| u16::from_be_bytes([b[i], b[i + 1]]);
    let mut i = 2;
    while i + 9 < b.len() {
        if b[i] != 0xff {
            i += 1;
            continue;
        }
        let m = b[i + 1];
        if m == 0xff {
            i += 1;
            continue;
        }
        if m == 0xd8 || m == 0x01 || (0xd0..=0xd7).contains(&m) {
            i += 2;
            continue;
        }
        let dlugosc = u16be(i + 2) as usize;
        if (0xc0..=0xcf).contains(&m) && m != 0xc4 && m != 0xc8 && m != 0xcc {
            let (wysokosc, szerokosc) = (u16be(i + 5), u16be(i + 7));
            return (szerokosc > 0 && wysokosc > 0).then_some((szerokosc, wysokosc));
        }
        if m == 0xda || dlugosc < 2 {
            return None;
        }
        i += 2 + dlugosc;
    }
    None
}

// ---------- zdjęcia ----------

/// usuwa plik tymczasowy także wtedy, gdy obsługa żądania zostanie porzucona
struct PlikTmp(PathBuf);

impl Drop for PlikTmp {
    fn drop(&mut self) {
        // po udanym przeniesieniu pliku już tu nie ma
        let _ = std::fs::remove_file(&self.0);
    }
}

async fn obsluz_zdjecie(app: &App, req: &mut Zadanie) -> Odp {
    const NIE_ZAPISANO: &str = "Nie udało się zapisać zdjęcia.";
    const BRAK_MIEJSCA: &str = "Brak miejsca na serwerze. Spróbuj później.";
    const ZA_DUZE: &str = "Zdjęcie jest za duże (maksymalnie 8 MB).";

    if req.metoda != Method::POST {
        return zla_metoda();
    }
    if req.typ_tresci() != "image/jpeg" {
        return odrzuc(req, 415, "Przyjmujemy tylko zdjęcia JPEG.").await;
    }
    if req.naglowek("x-zgoda") != Some("tak") {
        return odrzuc(req, 400, "Brak zgody na wykorzystanie zdjęcia.").await;
    }
    let deklarowane = req.dlugosc_tresci();
    if deklarowane.is_some_and(|d| d > MAX_ZDJECIE as u64) {
        return odrzuc(req, 413, ZA_DUZE).await;
    }
    if app.limit("zdjecia", &req.ip(), LIMIT_ZDJEC_IP, GODZINA) {
        return odrzuc(req, 429, "Wysłano już dużo zdjęć. Spróbuj ponownie za godzinę.").await;
    }
    let wyczerpany = {
        let mut licznik = app.zdjecia_dzis.lock().unwrap_or_else(|e| e.into_inner());
        let dzis = dzisiaj();
        if licznik.0 != dzis {
            *licznik = (dzis, 0);
        }
        licznik.1 >= app.max_zdjec_dziennie
    };
    if wyczerpany {
        return odrzuc(req, 429, "Dzienny limit zdjęć został wyczerpany. Wróć jutro.").await;
    }
    if !app.ma_miejsce(deklarowane.unwrap_or(0)) {
        return odrzuc(req, 507, BRAK_MIEJSCA).await;
    }

    let (dane, ramki) = req.naglowek("x-dane").and_then(|n| dane_z_naglowka(&app.db(), n)).unwrap_or_default();
    let tmp = PlikTmp(app.tmp_dir().join(format!("{}.part", uuid::Uuid::new_v4())));
    let Ok(mut plik) = tokio::fs::OpenOptions::new().write(true).create_new(true).open(&tmp.0).await else {
        return odrzuc(req, 500, NIE_ZAPISANO).await;
    };
    let mut rozmiar = 0usize;
    let mut poczatek: Vec<u8> = Vec::new();
    loop {
        let kawalek = match req.kawalek().await {
            // klient przerwał wysyłanie; odpowiedź i tak do niego nie dotrze
            Err(()) => return blad(400, NIE_ZAPISANO, true),
            Ok(None) => break,
            Ok(Some(k)) => k,
        };
        rozmiar += kawalek.len();
        if rozmiar > MAX_ZDJECIE {
            return odrzuc(req, 413, ZA_DUZE).await;
        }
        if poczatek.len() < 3 {
            poczatek.extend_from_slice(&kawalek[..kawalek.len().min(3)]);
        }
        if plik.write_all(&kawalek).await.is_err() {
            return odrzuc(req, 500, NIE_ZAPISANO).await;
        }
    }
    if plik.flush().await.is_err() {
        return blad(500, NIE_ZAPISANO, true);
    }
    drop(plik);

    if rozmiar < 4 || !poczatek.starts_with(&[0xff, 0xd8, 0xff]) {
        return blad(400, "To nie wygląda na zdjęcie JPEG.", false);
    }
    if !app.ma_miejsce(rozmiar as u64) {
        return blad(507, BRAK_MIEJSCA, false);
    }
    let dzien = dzisiaj();
    let id = uuid::Uuid::new_v4().to_string();
    let zapis = async {
        let katalog = app.zdjecia_dir().join(&dzien);
        tokio::fs::create_dir_all(&katalog).await?;
        let wymiary = wymiary_jpeg(&tokio::fs::read(&tmp.0).await?);
        tokio::fs::rename(&tmp.0, katalog.join(format!("{id}.jpg"))).await?;
        Ok::<_, std::io::Error>(wymiary)
    };
    let wymiary = match zapis.await {
        Ok(w) => w,
        Err(e) => {
            log(format!("Błąd zapisu zdjęcia: {}", e.kind()));
            return blad(500, NIE_ZAPISANO, false);
        }
    };
    // czas zaokrąglony do dnia (bez powiązania z kontem)
    let polnoc = chrono::NaiveDate::parse_from_str(&dzien, "%Y-%m-%d")
        .ok()
        .and_then(|d| d.and_hms_opt(0, 0, 0))
        .map_or(0, |d| d.and_utc().timestamp_millis());
    // wiersz bez identyfikatora konta i adresu IP
    let wstawiono = app.db().execute(
        "INSERT INTO proby_nauki (id, dzien, dane, pola, szerokosc, wysokosc, status, utworzono)
         VALUES (?, ?, ?, ?, ?, ?, 'nowe', ?)",
        params![
            id,
            dzien,
            (!dane.is_empty()).then(|| Value::Object(dane).to_string()),
            ramki.map(|r| r.to_string()),
            wymiary.map(|w| w.0),
            wymiary.map(|w| w.1),
            polnoc
        ],
    );
    if let Err(e) = wstawiono {
        log(format!("Błąd zapisu wiersza zdjęcia: {e}"));
    }
    app.dodaj_bajty(rozmiar as u64);
    app.zdjecia_dzis.lock().unwrap_or_else(|e| e.into_inner()).1 += 1;
    log("Zapisano zdjęcie");
    odp_json(200, &json!({"ok": true}))
}

// ---------- zapis na testy ----------
fn zapisano_na_testy(app: &App, juz: bool) -> Odp {
    let apk = publiczne::najnowsze_apk(&app.db());
    odp_json(200, &json!({"ok": true, "juz": juz, "apk": apk}))
}

async fn obsluz_testy(app: &App, req: &mut Zadanie) -> Odp {
    if req.metoda != Method::POST {
        return zla_metoda();
    }
    if app.limit("testy", &req.ip(), LIMIT_TESTY_IP, GODZINA) {
        return odrzuc(req, 429, "Zbyt wiele prób. Spróbuj ponownie za godzinę.").await;
    }
    let mut bufor = Vec::new();
    loop {
        match req.kawalek().await {
            Err(()) => return blad(400, "Niepoprawne dane.", true),
            Ok(None) => break,
            Ok(Some(k)) => {
                if bufor.len() + k.len() > 2048 {
                    return odrzuc(req, 413, "Za dużo danych.").await;
                }
                bufor.extend_from_slice(&k);
            }
        }
    }
    let niepoprawne = || blad(400, "Niepoprawne dane.", false);
    let Ok(d) = serde_json::from_str::<Value>(&String::from_utf8_lossy(&bufor)) else { return niepoprawne() };
    if !d.is_object() && !d.is_array() {
        return niepoprawne();
    }
    // pułapka na boty: udajemy sukces i nic nie zapisujemy
    if d.get("strona").and_then(Value::as_str).is_some_and(|s| !s.trim().is_empty()) {
        return zapisano_na_testy(app, false);
    }
    let email = d.get("email").and_then(Value::as_str).map(|e| e.trim().to_lowercase()).unwrap_or_default();
    if email.is_empty() || !poprawny_email(&email) {
        return blad(400, "Podaj poprawny adres e-mail.", false);
    }
    // None = adres już był na liście
    let zapis: Option<std::io::Result<()>> = {
        let mut testerzy = app.testerzy.lock().unwrap_or_else(|e| e.into_inner());
        if testerzy.contains(&email) {
            None
        } else {
            let linia = json!({
                "email": email,
                "android": d.get("android") == Some(&Value::Bool(true)),
                "zgoda": true,
                "data": chrono::Utc::now().format("%Y-%m-%dT%H:%M:%S%.3fZ").to_string(),
            })
            .to_string()
                + "\n";
            let wynik = std::fs::OpenOptions::new()
                .append(true)
                .create(true)
                .open(app.testerzy_plik())
                .and_then(|mut f| std::io::Write::write_all(&mut f, linia.as_bytes()));
            if wynik.is_ok() {
                testerzy.insert(email);
            }
            Some(wynik)
        }
    };
    match zapis {
        None => zapisano_na_testy(app, true),
        Some(Ok(())) => {
            log("Nowy zapis na testy");
            zapisano_na_testy(app, false)
        }
        Some(Err(e)) => {
            log(format!("Błąd zapisu listy testów: {}", e.kind()));
            blad(500, "Nie udało się zapisać. Spróbuj później.", false)
        }
    }
}

// ---------- pliki statyczne ----------
fn typ_pliku(sciezka: &Path) -> Option<&'static str> {
    Some(match sciezka.extension()?.to_str()?.to_ascii_lowercase().as_str() {
        "html" => TYP_HTML,
        "css" => "text/css; charset=utf-8",
        "js" => "text/javascript; charset=utf-8",
        "svg" => "image/svg+xml",
        "ttf" => "font/ttf",
        "png" => "image/png",
        "ico" => "image/x-icon",
        "txt" => "text/plain; charset=utf-8",
        _ => return None,
    })
}

fn nie_znaleziono(head: bool) -> Odp {
    wyslij(404, if head { "" } else { STRONA_404 }, TYP_HTML, &[("Cache-Control", "no-cache")])
}

/// wysyła plik z ETag (obsługuje 304 i HEAD); brak pliku = strona 404
async fn wyslij_plik(req: &Zadanie, pelna: &Path, typ: &str, cache: &str, extra: &[(&str, &str)]) -> Odp {
    let head = req.metoda == Method::HEAD;
    let Ok(st) = tokio::fs::metadata(pelna).await else { return nie_znaleziono(head) };
    if !st.is_file() {
        return nie_znaleziono(head);
    }
    let mtime_ms = st.modified().ok().and_then(|t| t.duration_since(UNIX_EPOCH).ok()).map_or(0, |d| d.as_millis());
    let etag = format!("\"{:x}-{:x}\"", st.len(), mtime_ms);
    let dlugosc = st.len().to_string();
    let mut naglowki: Vec<(&str, &str)> = vec![("ETag", etag.as_str()), ("Cache-Control", cache)];
    naglowki.extend_from_slice(extra);
    let pasuje = req.naglowek("if-none-match").is_some_and(|inm| {
        inm == "*"
            || inm.split(',').any(|e| {
                let e = e.trim();
                e.strip_prefix("W/").unwrap_or(e) == etag
            })
    });
    if pasuje {
        return odpowiedz(304, puste(), &naglowki);
    }
    let cialo = if head {
        puste()
    } else {
        match tokio::fs::File::open(pelna).await {
            Ok(f) => strumien(f.take(st.len())),
            Err(_) => return nie_znaleziono(head),
        }
    };
    naglowki.push(("Content-Type", typ));
    naglowki.push(("Content-Length", dlugosc.as_str()));
    odpowiedz(200, cialo, &naglowki)
}

/// jak decodeURIComponent: None dla błędnej sekwencji % lub niepoprawnego UTF-8
fn dekoduj_sciezke(s: &str) -> Option<String> {
    let b = s.as_bytes();
    let poprawne = b
        .iter()
        .enumerate()
        .all(|(i, c)| *c != b'%' || b.get(i + 1..i + 3).is_some_and(|h| h.iter().all(u8::is_ascii_hexdigit)));
    if !poprawne {
        return None;
    }
    percent_encoding::percent_decode_str(s).decode_utf8().ok().map(|c| c.into_owned())
}

/// ścieżka pliku wewnątrz `baza` albo None (ochrona przed wyjściem poza katalog)
fn sciezka_w_katalogu(baza: &Path, rel: &str) -> Option<PathBuf> {
    let mut pelna = baza.to_path_buf();
    // rozwijamy "." i ".." tekstowo (już po dekodowaniu %2e, %2f), jak path.resolve
    for segment in rel.split('/') {
        match segment {
            "" | "." => {}
            ".." => {
                pelna.pop();
            }
            _ => {
                // backslash, bajt zerowy i prefiksy dysków (Windows) odrzucamy
                let mut skladniki = Path::new(segment).components();
                let zwykly = matches!(skladniki.next(), Some(Component::Normal(_))) && skladniki.next().is_none();
                if !zwykly || segment.contains('\\') || segment.contains('\0') {
                    return None;
                }
                pelna.push(segment);
            }
        }
    }
    pelna.starts_with(baza).then_some(pelna)
}

async fn obsluz_statyczny(app: &App, req: &Zadanie, sciezka: &str) -> Odp {
    let head = req.metoda == Method::HEAD;
    if req.metoda != Method::GET && !head {
        return zla_metoda();
    }
    let Some(mut rel) = dekoduj_sciezke(sciezka) else { return nie_znaleziono(head) };
    if rel.ends_with('/') {
        rel.push_str("index.html");
    }
    let Ok(baza) = std::path::absolute(&app.public_dir) else { return nie_znaleziono(head) };
    let Some(pelna) = sciezka_w_katalogu(&baza, &rel) else { return nie_znaleziono(head) };
    let Some(typ) = typ_pliku(&pelna) else { return nie_znaleziono(head) };
    let cache = if typ.starts_with("font/") { "public, max-age=2592000" } else { "no-cache" };
    // po zdekodowaniu: /%61dmin/ czy /css/../admin/ nie omijają blokady wyłączonego panelu
    let panel = pelna.starts_with(baza.join("admin"));
    if panel && app.owner_email.is_none() {
        return nie_znaleziono(head);
    }
    let extra: &[(&str, &str)] = if panel {
        &[("X-Robots-Tag", "noindex, nofollow")]
    } else {
        &[]
    };
    wyslij_plik(req, &pelna, typ, cache, extra).await
}

// ---------- strona odbiorcy udostępnienia (/u/<token>) ----------
async fn obsluz_odbiorce(app: &App, req: &Zadanie, plik: &str) -> Odp {
    if req.metoda != Method::GET && req.metoda != Method::HEAD {
        return zla_metoda();
    }
    let extra = [("Referrer-Policy", "no-referrer"), ("X-Robots-Tag", "noindex, nofollow")];
    wyslij_plik(req, &app.public_dir.join(plik), TYP_HTML, "no-cache", &extra).await
}

// ---------- Digital Asset Links (App Links dla aplikacji Android) ----------
fn odciski_certyfikatu() -> Vec<String> {
    let hex = |s: &str| s.bytes().all(|c| matches!(c, b'0'..=b'9' | b'A'..=b'F'));
    std::env::var("ANDROID_CERT_SHA256")
        .unwrap_or_default()
        .split(',')
        .filter_map(|x| {
            let mut x = x.trim().to_uppercase();
            if x.len() == 64 && hex(&x) {
                x = (0..64).step_by(2).map(|i| &x[i..i + 2]).collect::<Vec<_>>().join(":");
            }
            let czesci: Vec<&str> = x.split(':').collect();
            let poprawny = czesci.len() == 32 && czesci.iter().all(|c| c.len() == 2 && hex(c));
            poprawny.then_some(x)
        })
        .collect()
}

fn obsluz_asset_links(req: &Zadanie) -> Odp {
    let head = req.metoda == Method::HEAD;
    if req.metoda != Method::GET && !head {
        return zla_metoda();
    }
    let odciski = odciski_certyfikatu();
    let tresc = if odciski.is_empty() {
        json!([])
    } else {
        json!([{
            "relation": ["delegate_permission/common.handle_all_urls"],
            "target": {"namespace": "android_app", "package_name": "pl.kaucjuz.app", "sha256_cert_fingerprints": odciski},
        }])
    };
    let tresc = if head { String::new() } else { tresc.to_string() };
    wyslij(200, tresc, TYP_JSON, &[("Cache-Control", "public, max-age=3600")])
}

// ---------- trasy ----------
pub async fn obsluz(app: &Arc<App>, req: &mut Zadanie) -> Odp {
    static ODBIORCA: LazyLock<regex::Regex> = LazyLock::new(|| regex::Regex::new("^/u/[A-Za-z0-9_-]{16,64}$").unwrap());
    static OTWORZ: LazyLock<regex::Regex> = LazyLock::new(|| {
        regex::Regex::new("^(/dodaj/[A-Za-z0-9_-]{16,64}/[0-9a-fA-F-]{36}|/[gz]/[A-Za-z0-9]{4,12})$").unwrap()
    });
    let sciezka = req.sciezka.clone();
    match sciezka.as_str() {
        "/healthz" => wyslij(200, "ok", "text/plain; charset=utf-8", &[("Cache-Control", "no-store")]),
        "/api/zdjecia" => obsluz_zdjecie(app, req).await,
        "/api/testy" => obsluz_testy(app, req).await,
        s if s.starts_with("/api/") => blad(404, "Nie znaleziono.", false),
        s if ODBIORCA.is_match(s) => obsluz_odbiorce(app, req, "u.html").await,
        s if OTWORZ.is_match(s) => obsluz_odbiorce(app, req, "otworz.html").await,
        "/regulamin" => obsluz_statyczny(app, req, "/regulamin.html").await,
        "/.well-known/assetlinks.json" => obsluz_asset_links(req),
        s if s == "/admin" || s.starts_with("/admin/") => {
            if app.owner_email.is_none() {
                return nie_znaleziono(req.metoda == Method::HEAD);
            }
            let s = if s == "/admin" || s == "/admin/" { "/admin/index.html" } else { s };
            obsluz_statyczny(app, req, s).await
        }
        s => obsluz_statyczny(app, req, s).await,
    }
}
