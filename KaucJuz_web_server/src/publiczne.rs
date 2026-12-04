//! Publiczne punkty API: regulamin, najnowsza wersja aplikacji i pobranie APK.

use crate::app::App;
use crate::wspolne::*;
use hyper::Method;
use rusqlite::{Connection, OptionalExtension};
use serde_json::{json, Value};
use std::io::SeekFrom;
use std::sync::Arc;
use tokio::io::{AsyncReadExt, AsyncSeekExt};

const LIMIT_APK_IP: usize = 30; // na godzinę

struct Wydanie {
    kod: i64,
    nazwa: String,
    plik: String,
    rozmiar: i64,
    sha256: String,
    notatki: String,
    krytyczna: i64,
    utworzono: i64,
}

fn najnowsze(db: &Connection) -> rusqlite::Result<Option<Wydanie>> {
    db.query_row(
        "SELECT kod, nazwa, plik, rozmiar, sha256, notatki, krytyczna, utworzono FROM wydania ORDER BY kod DESC LIMIT 1",
        [],
        |r| {
            Ok(Wydanie {
                kod: r.get(0)?,
                nazwa: r.get(1)?,
                plik: r.get(2)?,
                rozmiar: r.get(3)?,
                sha256: r.get(4)?,
                notatki: r.get(5)?,
                krytyczna: r.get(6)?,
                utworzono: r.get(7)?,
            })
        },
    )
    .optional()
}

/// dla zapisów na testy: {nazwa, url, rozmiar} albo None
pub fn najnowsze_apk(db: &Connection) -> Option<Value> {
    let w = najnowsze(db).ok().flatten()?;
    Some(json!({"nazwa": w.nazwa, "url": "/api/v1/wersja/apk", "rozmiar": w.rozmiar}))
}

fn regulamin(app: &App) -> Wynik {
    let w: Option<(i64, String, i64)> = app
        .db()
        .query_row("SELECT wersja, md, utworzono FROM regulamin ORDER BY wersja DESC LIMIT 1", [], |r| {
            Ok((r.get(0)?, r.get(1)?, r.get(2)?))
        })
        .optional()?;
    let Some((wersja, md, utworzono)) = w else { return Err(Blad::new(404, "NIE_ZNALEZIONO", "Brak regulaminu.")) };
    ok(json!({"ok": true, "wersja": wersja, "md": md, "zmieniono": utworzono}))
}

fn wersja(app: &App) -> Wynik {
    let w = najnowsze(&app.db())?;
    let opis = w.map(|w| {
        json!({
            "kod": w.kod,
            "nazwa": w.nazwa,
            "rozmiar": w.rozmiar,
            "sha256": w.sha256,
            "notatki": w.notatki,
            "krytyczna": w.krytyczna == 1,
            "data": w.utworzono,
        })
    });
    ok(json!({"ok": true, "najnowsza": opis}))
}

/// liczba z samych cyfr ASCII; zbyt duża = u64::MAX (w JS Number() nie zgłasza wtedy błędu)
fn liczba(s: &str) -> u64 {
    s.parse().unwrap_or(u64::MAX)
}

/// pojedynczy zakres "bytes=a-b" (także "a-" i "-n"); None = niepoprawny lub niespełnialny
fn zakres(naglowek: &str, rozmiar: u64) -> Option<(u64, u64)> {
    let (a, b) = naglowek.trim().strip_prefix("bytes=")?.split_once('-')?;
    let cyfry = |s: &str| s.bytes().all(|c| c.is_ascii_digit());
    if !cyfry(a) || !cyfry(b) || (a.is_empty() && b.is_empty()) || rozmiar == 0 {
        return None;
    }
    let ostatni = rozmiar - 1;
    let (od, doo) = if a.is_empty() {
        let n = liczba(b);
        if n == 0 {
            return None;
        }
        (rozmiar.saturating_sub(n), ostatni)
    } else {
        (liczba(a), if b.is_empty() { ostatni } else { liczba(b).min(ostatni) })
    };
    (od < rozmiar && od <= doo).then_some((od, doo))
}

async fn apk(app: &App, req: &Zadanie) -> Wynik {
    let head = req.metoda == Method::HEAD;
    let range = req.naglowki.get("range").map(|v| String::from_utf8_lossy(v.as_bytes()).into_owned());
    if !head && app.limit("apk", &req.ip(), LIMIT_APK_IP, GODZINA) {
        return Err(Blad::new(429, "ZA_DUZO_PROB", "Zbyt wiele pobrań. Spróbuj ponownie później.").zamknij());
    }
    let brak = || Blad::new(404, "NIE_ZNALEZIONO", "Brak dostępnej aplikacji.");
    let w = najnowsze(&app.db())?.ok_or_else(brak)?;
    let nazwa_w_katalogu = std::path::Path::new(&w.plik).file_name().ok_or_else(brak)?;
    let pelna = app.apk_dir().join(nazwa_w_katalogu);
    let Ok(st) = tokio::fs::metadata(&pelna).await else {
        log("Brak pliku APK najnowszego wydania");
        return Err(brak());
    };
    if !st.is_file() {
        return Err(brak());
    }
    let rozmiar = st.len();
    // jak w JS: zamiana po jednostkach UTF-16
    let nazwa: String = w
        .nazwa
        .encode_utf16()
        .map(|c| match u8::try_from(c) {
            Ok(b) if b.is_ascii_alphanumeric() || b"._-".contains(&b) => b as char,
            _ => '_',
        })
        .collect();
    let dyspozycja = format!("attachment; filename=\"KaucJuz-{nazwa}.apk\"");
    let naglowki = [
        ("Content-Type", "application/vnd.android.package-archive"),
        ("Content-Disposition", dyspozycja.as_str()),
        ("Accept-Ranges", "bytes"),
        ("Cache-Control", "no-cache"),
    ];
    let mut status = 200;
    let mut od = 0;
    let mut dlugosc = rozmiar;
    let mut content_range = None;
    if let Some(range) = range.filter(|r| !r.trim().is_empty()) {
        let Some((a, b)) = zakres(&range, rozmiar) else {
            let mut o = odpowiedz(416, puste(), &naglowki);
            ustaw(&mut o, "Content-Range", &format!("bytes */{rozmiar}"));
            ustaw(&mut o, "Content-Length", "0");
            return Ok(o);
        };
        status = 206;
        od = a;
        dlugosc = b - a + 1;
        content_range = Some(format!("bytes {a}-{b}/{rozmiar}"));
    }
    let cialo = if head || rozmiar == 0 {
        puste()
    } else {
        let mut plik = tokio::fs::File::open(&pelna).await?;
        plik.seek(SeekFrom::Start(od)).await?;
        strumien(plik.take(dlugosc))
    };
    let mut o = odpowiedz(status, cialo, &naglowki);
    if let Some(cr) = content_range {
        ustaw(&mut o, "Content-Range", &cr);
    }
    ustaw(&mut o, "Content-Length", &dlugosc.to_string());
    Ok(o)
}

pub async fn obsluz(app: &Arc<App>, req: &mut Zadanie) -> Option<Wynik> {
    let get = req.metoda == Method::GET;
    Some(match req.sciezka.as_str() {
        "/api/v1/regulamin" if get => regulamin(app),
        "/api/v1/wersja" if get => wersja(app),
        "/api/v1/regulamin" | "/api/v1/wersja" => Err(Blad::metoda()),
        "/api/v1/wersja/apk" if get || req.metoda == Method::HEAD => apk(app, req).await,
        "/api/v1/wersja/apk" => Err(Blad::metoda()),
        _ => return None,
    })
}
