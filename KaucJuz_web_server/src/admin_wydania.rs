//! Panel admina: wydania aplikacji (APK) – lista, wgrywanie strumieniowe, pobieranie z Range, usuwanie.
//! Wywoływane z admin.rs po sprawdzeniu sesji, CSRF, metody i uprawnień.

use crate::admin_wspolne::zakres_bajtow;
use crate::app::App;
use crate::krypto::hex;
use crate::wspolne::*;
use hyper::Method;
use rusqlite::{params, Connection, OptionalExtension, Row};
use serde_json::{json, Value};
use sha2::{Digest, Sha256};
use std::io::SeekFrom;
use std::path::PathBuf;
use tokio::io::{AsyncReadExt, AsyncSeekExt, AsyncWriteExt};

const MAX_APK: u64 = 200 * 1024 * 1024; // 200 MB
const MAX_KOD: i64 = 2_100_000_000; // granica versionCode w Androidzie
const TYPY_APK: [&str; 2] = ["application/vnd.android.package-archive", "application/octet-stream"];
const NAGLOWEK_ZIP: [u8; 4] = [0x50, 0x4b, 0x03, 0x04];
const ZA_DUZY: &str = "Plik jest za duży (maksymalnie 200 MB).";
const NIE_APK: &str = "To nie wygląda na plik APK (brak nagłówka ZIP).";

struct Wydanie {
    id: String,
    kod: i64,
    nazwa: String,
    plik: String,
    rozmiar: i64,
    sha256: String,
    notatki: String,
    krytyczna: bool,
    utworzono: i64,
}

impl Wydanie {
    fn z_wiersza(w: &Row) -> rusqlite::Result<Wydanie> {
        Ok(Wydanie {
            id: w.get("id")?,
            kod: w.get("kod")?,
            nazwa: w.get("nazwa")?,
            plik: w.get("plik")?,
            rozmiar: w.get("rozmiar")?,
            sha256: w.get("sha256")?,
            notatki: w.get("notatki")?,
            krytyczna: w.get::<_, i64>("krytyczna")? == 1,
            utworzono: w.get("utworzono")?,
        })
    }

    fn opis(&self, najnowszy_kod: Option<i64>) -> Value {
        json!({
            "id": self.id,
            "kod": self.kod,
            "nazwa": self.nazwa,
            "rozmiar": self.rozmiar,
            "sha256": self.sha256,
            "notatki": self.notatki,
            "krytyczna": self.krytyczna,
            "utworzono": self.utworzono,
            "najnowsze": Some(self.kod) == najnowszy_kod,
        })
    }

    fn sciezka(&self, app: &App) -> Option<PathBuf> {
        let rdzen = self.plik.strip_suffix(".apk")?;
        (rdzen.len() == 36 && rdzen.bytes().all(|c| matches!(c, b'0'..=b'9' | b'a'..=b'f' | b'-')))
            .then(|| app.apk_dir().join(&self.plik))
    }
}

/// sprzątanie niedokończonych wgrań po awarii (wołać raz, przed pierwszym wgraniem)
pub fn posprzataj_tymczasowe(app: &App) {
    let Ok(wpisy) = std::fs::read_dir(app.apk_dir()) else { return };
    for f in wpisy.flatten() {
        let nazwa = f.file_name();
        let nazwa = nazwa.to_string_lossy();
        if nazwa.len() > ".tmp-.part".len() && nazwa.starts_with(".tmp-") && nazwa.ends_with(".part") {
            let _ = std::fs::remove_file(f.path());
        }
    }
}

fn jedno(db: &Connection, id: &str) -> Result<Wydanie, Blad> {
    db.query_row("SELECT * FROM wydania WHERE id = ?", [id], Wydanie::z_wiersza)
        .optional()?
        .ok_or_else(|| Blad::new(404, "NIE_ZNALEZIONO", "Wydanie nie istnieje."))
}

fn maks_kod(db: &Connection) -> rusqlite::Result<Option<i64>> {
    db.query_row("SELECT MAX(kod) AS m FROM wydania", [], |r| r.get(0))
}

pub fn lista(app: &App) -> Wynik {
    let db = app.db();
    let mut q = db.prepare("SELECT * FROM wydania ORDER BY kod DESC")?;
    let wiersze = q.query_map([], Wydanie::z_wiersza)?.collect::<rusqlite::Result<Vec<_>>>()?;
    let najnowszy = wiersze.first().map(|w| w.kod);
    let wydania: Vec<Value> = wiersze.iter().map(|w| w.opis(najnowszy)).collect();
    ok(json!({"ok": true, "wydania": wydania}))
}

/// plik tymczasowy znika także wtedy, gdy żądanie zostanie przerwane (timeout, rozłączenie)
struct Tymczasowy(PathBuf);

impl Drop for Tymczasowy {
    fn drop(&mut self) {
        let _ = std::fs::remove_file(&self.0);
    }
}

fn blad_zapisu() -> Blad {
    Blad::new(500, "BLAD_SERWERA", "Nie udało się zapisać pliku.")
}

/// strumień treści do pliku; zwraca (rozmiar, początek, sha256)
async fn odbierz(req: &mut Zadanie, tmp: &Tymczasowy) -> Result<(u64, Vec<u8>, String), Blad> {
    let mut opcje = tokio::fs::OpenOptions::new();
    opcje.write(true).create_new(true);
    let mut plik = opcje.open(&tmp.0).await.map_err(|_| blad_zapisu())?;
    let mut hash = Sha256::new();
    let mut rozmiar = 0u64;
    let mut poczatek: Vec<u8> = Vec::with_capacity(4);
    loop {
        let kawalek = match req.kawalek().await {
            Ok(Some(k)) => k,
            Ok(None) => break,
            Err(()) => return Err(Blad::dane("Przerwano wysyłanie danych.").zamknij()),
        };
        rozmiar += kawalek.len() as u64;
        if rozmiar > MAX_APK {
            return Err(Blad::new(413, "NIEPOPRAWNE_DANE", ZA_DUZY).zamknij());
        }
        if poczatek.len() < 4 {
            let ile = kawalek.len().min(4 - poczatek.len());
            poczatek.extend_from_slice(&kawalek[..ile]);
            if poczatek.len() == 4 && poczatek != NAGLOWEK_ZIP {
                return Err(Blad::dane(NIE_APK).zamknij());
            }
        }
        hash.update(&kawalek);
        plik.write_all(&kawalek).await.map_err(|_| blad_zapisu())?;
    }
    plik.flush().await.map_err(|_| blad_zapisu())?;
    drop(plik.into_std().await); // zamknij przed zmianą nazwy
    Ok((rozmiar, poczatek, hex(&hash.finalize())))
}

pub async fn wgraj(app: &App, req: &mut Zadanie, autor_id: &str) -> Wynik {
    let param = |n: &str| req.param(n).unwrap_or_default();
    let nazwa = param("nazwa");
    let kod_tekst = param("kod");
    let krytyczna_tekst = Some(param("krytyczna")).filter(|k| !k.is_empty()).unwrap_or_else(|| "0".into());
    let notatki = param("notatki");
    let odrzuc = |tekst: &str| Blad::dane(tekst).zamknij();
    if !(1..=30).contains(&nazwa.len()) || !nazwa.bytes().all(|c| c.is_ascii_alphanumeric() || matches!(c, b'.' | b'_' | b'-')) {
        return Err(odrzuc("Nazwa wersji: 1-30 znaków (litery, cyfry, kropka, myślnik, podkreślnik)."));
    }
    let kod = Some(&kod_tekst)
        .filter(|k| (1..=10).contains(&k.len()) && k.bytes().all(|c| c.is_ascii_digit()))
        .and_then(|k| k.parse::<i64>().ok())
        .filter(|k| (1..=MAX_KOD).contains(k))
        .ok_or_else(|| odrzuc("Kod wersji musi być dodatnią liczbą całkowitą."))?;
    if krytyczna_tekst != "0" && krytyczna_tekst != "1" {
        return Err(odrzuc("Pole \"krytyczna\" musi mieć wartość 0 lub 1."));
    }
    if dl(&notatki) > 2000 {
        return Err(odrzuc("Notatki mogą mieć maksymalnie 2000 znaków."));
    }
    let maks = maks_kod(&app.db())?;
    if let Some(maks) = maks.filter(|m| kod <= *m) {
        return Err(odrzuc(&format!("Kod wersji musi być większy od dotychczasowego maksimum ({maks}).")));
    }
    if !TYPY_APK.contains(&req.typ_tresci().as_str()) {
        return Err(Blad::new(415, "NIEPOPRAWNE_DANE", "Wymagany Content-Type: application/vnd.android.package-archive.").zamknij());
    }
    if req.dlugosc_tresci().is_some_and(|d| d > MAX_APK) {
        return Err(Blad::new(413, "NIEPOPRAWNE_DANE", ZA_DUZY).zamknij());
    }

    let katalog = app.apk_dir();
    tokio::fs::create_dir_all(&katalog).await?;
    let tmp = Tymczasowy(katalog.join(format!(".tmp-{}.part", uuid::Uuid::new_v4())));
    let (rozmiar, poczatek, sha256) = odbierz(req, &tmp).await?;
    if rozmiar < 4 || poczatek != NAGLOWEK_ZIP {
        return Err(Blad::dane(NIE_APK));
    }

    let id = uuid::Uuid::new_v4().to_string();
    let w = Wydanie {
        plik: format!("{id}.apk"),
        id,
        kod,
        nazwa,
        rozmiar: rozmiar as i64,
        sha256,
        notatki,
        krytyczna: krytyczna_tekst == "1",
        utworzono: teraz_ms(),
    };
    let docelowy = katalog.join(&w.plik);
    std::fs::rename(&tmp.0, &docelowy).map_err(|_| blad_zapisu())?;
    // kod musi nadal być większy od maksimum (równoległe wgranie) – UNIQUE(kod) pilnuje tego dodatkowo
    let zapisano = {
        let db = app.db();
        maks_kod(&db).and_then(|m| {
            if m.is_some_and(|m| kod <= m) {
                return Ok(false);
            }
            db.execute(
                "INSERT INTO wydania (id, kod, nazwa, plik, rozmiar, sha256, notatki, krytyczna, utworzono, autor_id)
                 VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                params![w.id, w.kod, w.nazwa, w.plik, w.rozmiar, w.sha256, w.notatki, i64::from(w.krytyczna), w.utworzono, autor_id],
            )
            .map(|_| true)
        })
    };
    if !matches!(zapisano, Ok(true)) {
        let _ = std::fs::remove_file(&docelowy);
        return Err(Blad::dane("Kod wersji jest już zajęty lub nieaktualny."));
    }
    log("Admin: wgrano wydanie aplikacji");
    Ok(odp_json(201, &json!({"ok": true, "wydanie": w.opis(Some(kod))})))
}

pub async fn usun(app: &App, id: &str) -> Wynik {
    let w = {
        let db = app.db();
        let w = jedno(&db, id)?;
        db.execute("DELETE FROM wydania WHERE id = ?", [id])?;
        w
    };
    if let Some(pelna) = w.sciezka(app) {
        let _ = tokio::fs::remove_file(pelna).await;
    }
    ok(json!({"ok": true}))
}

/// pobranie APK strumieniem, z obsługą jednego zakresu Range
pub async fn pobierz(app: &App, req: &Zadanie, id: &str) -> Wynik {
    let w = jedno(&app.db(), id)?;
    let brak = || Blad::new(404, "NIE_ZNALEZIONO", "Plik APK nie został znaleziony.");
    let pelna = w.sciezka(app).ok_or_else(brak)?;
    let st = tokio::fs::metadata(&pelna).await.ok().filter(|s| s.is_file()).ok_or_else(brak)?;
    let rozmiar = st.len() as i64;
    let dyspozycja = format!("attachment; filename=\"KaucJuz-{}.apk\"", w.nazwa);
    let naglowki = [
        ("Content-Type", "application/vnd.android.package-archive"),
        ("Content-Disposition", dyspozycja.as_str()),
        ("Accept-Ranges", "bytes"),
        ("Cache-Control", "private, no-store"),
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
    let ile = (koniec - start + 1).max(0) as u64;
    let cialo = if req.metoda == Method::HEAD {
        puste()
    } else {
        let mut f = tokio::fs::File::open(&pelna).await?;
        f.seek(SeekFrom::Start(start as u64)).await?;
        strumien(f.take(ile))
    };
    let mut o = odpowiedz(status, cialo, &naglowki);
    if status == 206 {
        ustaw(&mut o, "Content-Range", &format!("bytes {start}-{koniec}/{rozmiar}"));
    }
    ustaw(&mut o, "Content-Length", &ile.to_string());
    Ok(o)
}
