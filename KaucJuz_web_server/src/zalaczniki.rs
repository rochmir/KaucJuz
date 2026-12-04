//! Załączniki zgłoszeń: walidacja sygnatury, szyfrowane pliki w DATA_DIR/zalaczniki, kasowanie.

use crate::app::App;
use rusqlite::{params_from_iter, Connection, Result};
use serde_json::{json, Value};
use std::collections::HashMap;
use std::path::PathBuf;
use tokio::io::AsyncWriteExt;

pub const MAX_ZALACZNIKOW: i64 = 5;
pub const MAX_ROZMIAR_ZALACZNIKA: usize = 10 * 1024 * 1024;
/// AES-256-GCM: IV(12) + TAG(16)
pub const SZYFR_NARZUT: u64 = 28;

pub fn rozszerzenie(typ: &str) -> Option<&'static str> {
    match typ {
        "image/jpeg" => Some("jpg"),
        "image/png" => Some("png"),
        "image/webp" => Some("webp"),
        "video/mp4" => Some("mp4"),
        _ => None,
    }
}

/// None = za mało danych, Some(false) = zła sygnatura
pub fn sprawdz_poczatek(typ: &str, b: &[u8]) -> Option<bool> {
    match typ {
        "image/jpeg" => (b.len() >= 3).then(|| b.starts_with(&[0xff, 0xd8, 0xff])),
        "image/png" => (b.len() >= 8).then(|| b.starts_with(&[0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a])),
        "image/webp" => (b.len() >= 12).then(|| &b[0..4] == b"RIFF" && &b[8..12] == b"WEBP"),
        "video/mp4" => (b.len() >= 12).then(|| &b[4..8] == b"ftyp"),
        _ => Some(false),
    }
}

pub fn sprawdz_sygnature(typ: &str, b: &[u8]) -> bool {
    let min = match typ {
        "image/jpeg" => 4,
        "image/png" => 8,
        "image/webp" | "video/mp4" => 12,
        _ => return false,
    };
    b.len() >= min && sprawdz_poczatek(typ, b) == Some(true)
}

fn sciezka_pliku(app: &App, nazwa: &str) -> Option<PathBuf> {
    let rdzen = nazwa.strip_suffix(".enc")?;
    (rdzen.len() == 36 && uuid::Uuid::try_parse(rdzen).is_ok()).then(|| app.zalaczniki_dir().join(nazwa))
}

pub struct Zapisany {
    pub id: String,
    pub plik: String,
}

/// szyfruje i zapisuje; liczników bajtów nie zmienia (robi to wywołujący przez app.dodaj_bajty)
pub async fn zapisz_plik(app: &App, dane: &[u8]) -> std::io::Result<Zapisany> {
    let id = uuid::Uuid::new_v4().to_string();
    let plik = format!("{id}.enc");
    let zaszyfrowany = app.krypto.szyfruj_bufor(dane);
    tokio::fs::create_dir_all(app.zalaczniki_dir()).await?;
    tokio::fs::create_dir_all(app.tmp_dir()).await?;
    let tmp = app.tmp_dir().join(format!("{}.part", uuid::Uuid::new_v4()));
    let zapis = async {
        let mut opcje = tokio::fs::OpenOptions::new();
        opcje.write(true).create_new(true);
        #[cfg(unix)]
        opcje.mode(0o600);
        let mut f = opcje.open(&tmp).await?;
        f.write_all(&zaszyfrowany).await?;
        f.flush().await?;
        tokio::fs::rename(&tmp, app.zalaczniki_dir().join(&plik)).await
    };
    if let Err(e) = zapis.await {
        let _ = tokio::fs::remove_file(&tmp).await;
        return Err(e);
    }
    Ok(Zapisany { id, plik })
}

/// Err(404 | 500)
pub async fn odczytaj_plik(app: &App, plik: &str) -> std::result::Result<Vec<u8>, u16> {
    let pelna = sciezka_pliku(app, plik).ok_or(404u16)?;
    let zaszyfrowany = tokio::fs::read(pelna)
        .await
        .map_err(|e| if e.kind() == std::io::ErrorKind::NotFound { 404u16 } else { 500u16 })?;
    app.krypto.odszyfruj_bufor(&zaszyfrowany).ok_or(500)
}

#[derive(Clone)]
pub struct Zalacznik {
    pub id: String,
    pub zgloszenie_id: String,
    pub plik: String,
    pub typ: String,
    pub rozmiar: i64,
    pub utworzono: i64,
}

impl Zalacznik {
    /// postać z listy API: {id, typ, rozmiar, utworzono}
    pub fn opis(&self) -> Value {
        json!({"id": self.id, "typ": self.typ, "rozmiar": self.rozmiar, "utworzono": self.utworzono})
    }
}

fn wiersze(db: &Connection, warunek: &str, args: &[&str]) -> Result<Vec<Zalacznik>> {
    let mut q = db.prepare(&format!(
        "SELECT id, zgloszenie_id, plik, typ, rozmiar, utworzono FROM zgloszenia_zalaczniki WHERE {warunek} ORDER BY utworzono ASC, id ASC"
    ))?;
    let wynik = q
        .query_map(params_from_iter(args), |r| {
            Ok(Zalacznik {
                id: r.get(0)?,
                zgloszenie_id: r.get(1)?,
                plik: r.get(2)?,
                typ: r.get(3)?,
                rozmiar: r.get(4)?,
                utworzono: r.get(5)?,
            })
        })?
        .collect();
    wynik
}

pub fn lista_dla_zgloszenia(db: &Connection, zgloszenie_id: &str) -> Result<Vec<Zalacznik>> {
    wiersze(db, "zgloszenie_id = ?", &[zgloszenie_id])
}

/// zgloszenie_id -> lista (zgłoszenia bez załączników nie występują w mapie)
pub fn lista_dla_zgloszen(db: &Connection, ids: &[&str]) -> Result<HashMap<String, Vec<Zalacznik>>> {
    let mut mapa: HashMap<String, Vec<Zalacznik>> = HashMap::new();
    if ids.is_empty() {
        return Ok(mapa);
    }
    let miejsca = vec!["?"; ids.len()].join(", ");
    for z in wiersze(db, &format!("zgloszenie_id IN ({miejsca})"), ids)? {
        mapa.entry(z.zgloszenie_id.clone()).or_default().push(z);
    }
    Ok(mapa)
}

pub fn pobierz_wiersz(db: &Connection, zgloszenie_id: &str, zalacznik_id: &str) -> Result<Option<Zalacznik>> {
    Ok(wiersze(db, "id = ? AND zgloszenie_id = ?", &[zalacznik_id, zgloszenie_id])?.pop())
}

/// Wołać w transakcji. Zwraca nazwy plików do usunięcia po zatwierdzeniu.
pub fn usun_wiersze_dla_zgloszenia(db: &Connection, zgloszenie_id: &str) -> Result<Vec<String>> {
    let pliki = lista_dla_zgloszenia(db, zgloszenie_id)?.into_iter().map(|z| z.plik).collect();
    db.execute("DELETE FROM zgloszenia_zalaczniki WHERE zgloszenie_id = ?", [zgloszenie_id])?;
    Ok(pliki)
}

/// Wołać w transakcji PRZED usunięciem użytkownika (zgloszenia ma ON DELETE SET NULL).
pub fn usun_wiersze_dla_uzytkownika(db: &Connection, uzytkownik_id: &str) -> Result<Vec<String>> {
    let warunek = "zgloszenie_id IN (SELECT id FROM zgloszenia WHERE uzytkownik_id = ?)";
    let pliki = wiersze(db, warunek, &[uzytkownik_id])?.into_iter().map(|z| z.plik).collect();
    db.execute(&format!("DELETE FROM zgloszenia_zalaczniki WHERE {warunek}"), [uzytkownik_id])?;
    Ok(pliki)
}

pub async fn usun_pliki_z_dysku(app: &App, pliki: &[String]) {
    for nazwa in pliki {
        let Some(pelna) = sciezka_pliku(app, nazwa) else { continue };
        let Ok(st) = tokio::fs::metadata(&pelna).await else { continue };
        if tokio::fs::remove_file(&pelna).await.is_ok() {
            app.odejmij_bajty(st.len());
        }
    }
}
