//! Panel admina: zdjęcia do nauki (proby_nauki): lista, ramki, status, eksport COCO (ZIP).
//! Zdjęcia są anonimowe (bez konta); dane i ramki są wyłącznie z opt-in „Pomagam uczyć KaucJuż”.

use futures_util::{StreamExt, TryStreamExt};
use crate::admin_wspolne::{dodaj_dni, numer_strony, paginacja, zakres_dat, NA_STRONE};
use crate::admin_zip::Zip;
use crate::app::App;
use crate::wspolne::*;
use hyper::Method;
use rusqlite::types::Value as Sql;
use rusqlite::{params, params_from_iter, Connection, OptionalExtension, Row};
use serde_json::{json, Map, Value};
use std::collections::HashSet;
use std::io::Read;
use std::path::{Path, PathBuf};
use std::sync::Arc;
use std::time::UNIX_EPOCH;

const STATUSY: [&str; 3] = ["nowe", "zweryfikowane", "odrzucone"];
// (id kategorii COCO, pole); id są stałe, 6 wycofane i nie wolno użyć go ponownie
const POLA: [(u8, &str); 8] = [
    (1, "siec"),
    (2, "kwota"),
    (3, "dataWydania"),
    (4, "termin"),
    (5, "kod"),
    (7, "opakowania"),
    (8, "adres"),
    (9, "tylkoPlacowka"),
];
// liczniki opakowań w `dane`; rozłączne, sumy nigdzie nie zapisujemy
const LICZNIKI: [&str; 3] = ["puszki", "butelki", "opakowaniaInne"];
const MAX_RAMEK: usize = 20;
const MAX_ZDJEC_W_ZIP: i64 = 20_000;
const BUFOR_WYMIAROW: usize = 1024 * 1024;

const README: &str = "KaucJuż – zdjęcia do nauki (eksport w formacie COCO)
=====================================================

Zawartość:
  images/<id>.jpg   zdjęcia bonów (tylko zdjęcia zweryfikowane i z co najmniej jedną ramką)
  annotations.json  adnotacje w formacie COCO (detekcja obiektów)
  README.txt        ten plik

Opis annotations.json:
  images       lista zdjęć: id (liczba), file_name (ścieżka względem katalogu głównego eksportu),
               width, height (w pikselach)
  annotations  lista ramek: id, image_id, category_id, bbox [x, y, szerokość, wysokość] w pikselach
               (lewy górny róg), area, iscrowd = 0 oraz attributes.wartosc – wartość pola
               zatwierdzona przez użytkownika (kwota w groszach, daty RRRR-MM-DD, identyfikator sieci,
               adres jako tekst, tylkoPlacowka jako true/false; dla pola \"opakowania\" suma sztuk);
               dla pola \"opakowania\" bywają też attributes.puszki, attributes.butelki
               i attributes.opakowaniaInne (bez podziału) – tylko te, które podano;
               dla pola \"kod\" wartości nie ma (kodów bonów nie zbieramy).
               Dla pola \"termin\" bywa też attributes.dniWaznosci – liczba dni ważności od daty wydania
               (bez daty wydania nie ma wtedy wartosc)
  categories   pola na bonie: 1 siec, 2 kwota, 3 dataWydania, 4 termin, 5 kod, 7 opakowania,
               8 adres, 9 tylkoPlacowka (id 6 jest wycofane)
               Jedna ramka \"opakowania\" obejmuje wszystkie linie opakowań.
  To samo pole może mieć na zdjęciu kilka ramek.

Wczytanie w PyTorch (torchvision), po rozpakowaniu archiwum do bieżącego katalogu:

  from torchvision.datasets import CocoDetection
  from torchvision.transforms import v2

  zbior = CocoDetection(root=\".\", annFile=\"annotations.json\", transform=v2.ToTensor())
  obraz, cele = zbior[0]   # cele: lista słowników z kluczami bbox, category_id, attributes, ...

Uwaga: zdjęcia pochodzą wyłącznie z dobrowolnego opt-inu „Pomagam uczyć KaucJuż”. Nie udostępniaj ich dalej.
";

fn poprawne_id(s: &str) -> bool {
    s.len() == 36 && s.bytes().all(|c| matches!(c, b'0'..=b'9' | b'a'..=b'f' | b'-'))
}

fn poprawny_plik(s: &str) -> bool {
    let b = s.as_bytes();
    b.len() == 40 && b[..36].iter().all(|c| c.is_ascii_hexdigit() || *c == b'-') && b[36..].eq_ignore_ascii_case(b".jpg")
}

fn poprawny_dzien(s: &str) -> bool {
    let b = s.as_bytes();
    b.len() == 10 && b.iter().enumerate().all(|(i, c)| if i == 4 || i == 7 { *c == b'-' } else { c.is_ascii_digit() })
}

fn poprawna_siec(s: &str) -> bool {
    (2..=30).contains(&s.len()) && s.bytes().all(|c| matches!(c, b'a'..=b'z' | b'0'..=b'9' | b'_'))
}

/// Rozmiar JPEG z nagłówka SOF; zwraca Some((szerokość, wysokość)) albo None.
fn wymiary_jpeg(buf: &[u8]) -> Option<(u16, u16)> {
    if buf.len() < 4 || buf[0] != 0xff || buf[1] != 0xd8 {
        return None;
    }
    let mut i = 2;
    while i + 4 <= buf.len() {
        if buf[i] != 0xff {
            return None;
        }
        while i < buf.len() && buf[i] == 0xff {
            i += 1;
        }
        if i >= buf.len() {
            return None;
        }
        let m = buf[i];
        i += 1;
        if m == 0xd8 || m == 0x01 || (0xd0..=0xd7).contains(&m) {
            continue;
        }
        if m == 0xd9 || m == 0xda {
            return None;
        }
        if i + 2 > buf.len() {
            return None;
        }
        let dl = u16::from_be_bytes([buf[i], buf[i + 1]]) as usize;
        if (0xc0..=0xcf).contains(&m) && m != 0xc4 && m != 0xc8 && m != 0xcc {
            if i + 7 > buf.len() {
                return None;
            }
            let wysokosc = u16::from_be_bytes([buf[i + 3], buf[i + 4]]);
            let szerokosc = u16::from_be_bytes([buf[i + 5], buf[i + 6]]);
            return (szerokosc > 0 && wysokosc > 0).then_some((szerokosc, wysokosc));
        }
        if dl < 2 {
            return None;
        }
        i += dl;
    }
    None
}

fn wymiary_pliku_sync(sciezka: &Path) -> Option<(u16, u16)> {
    let mut plik = std::fs::File::open(sciezka).ok()?;
    let mut buf = vec![0u8; BUFOR_WYMIAROW];
    let mut przeczytano = 0;
    while przeczytano < buf.len() {
        match plik.read(&mut buf[przeczytano..]) {
            Ok(0) => break,
            Ok(n) => przeczytano += n,
            Err(e) if e.kind() == std::io::ErrorKind::Interrupted => continue,
            Err(_) => return None,
        }
    }
    wymiary_jpeg(&buf[..przeczytano])
}

async fn wymiary_pliku(sciezka: PathBuf) -> Option<(u16, u16)> {
    tokio::task::spawn_blocking(move || wymiary_pliku_sync(&sciezka)).await.ok().flatten()
}

fn parsuj_json(tekst: Option<&str>) -> Option<Value> {
    tekst.filter(|t| !t.is_empty()).and_then(|t| serde_json::from_str(t).ok())
}

struct Proba {
    id: String,
    dzien: String,
    dane: Option<String>,
    pola: Option<String>,
    szerokosc: Option<i64>,
    wysokosc: Option<i64>,
    status: String,
    utworzono: i64,
    zweryfikowano: Option<i64>,
}

impl Proba {
    fn z_wiersza(r: &Row) -> rusqlite::Result<Proba> {
        Ok(Proba {
            id: r.get("id")?,
            dzien: r.get("dzien")?,
            dane: r.get("dane")?,
            pola: r.get("pola")?,
            szerokosc: r.get("szerokosc")?,
            wysokosc: r.get("wysokosc")?,
            status: r.get("status")?,
            utworzono: r.get("utworzono")?,
            zweryfikowano: r.get("zweryfikowano")?,
        })
    }

    fn opisz(&self) -> Value {
        let dane = parsuj_json(self.dane.as_deref()).filter(|v| v.is_object() || v.is_array());
        let pola = parsuj_json(self.pola.as_deref()).and_then(|v| v.as_array().cloned()).unwrap_or_default();
        json!({
            "id": self.id,
            "dzien": self.dzien,
            "status": self.status,
            "dane": dane,
            "pola": pola,
            "szerokosc": self.szerokosc,
            "wysokosc": self.wysokosc,
            "utworzono": self.utworzono,
            "zweryfikowano": self.zweryfikowano,
        })
    }
}

fn pobierz_probe(db: &Connection, id: &str) -> rusqlite::Result<Option<Proba>> {
    db.query_row("SELECT * FROM proby_nauki WHERE id = ?", [id], Proba::z_wiersza).optional()
}

fn sciezka_zdjecia(app: &App, dzien: &str, id: &str) -> Option<PathBuf> {
    if !poprawny_dzien(dzien) || !poprawne_id(id) {
        return None;
    }
    Some(app.zdjecia_dir().join(dzien).join(format!("{id}.jpg")))
}

/// Dopisuje zdjęcia z dysku bez wiersza w tabeli (sprzed 0.3 albo wgrane bez danych) i usuwa wiersze bez pliku.
async fn synchronizuj(app: &App) -> Result<(), Blad> {
    let znane: HashSet<String> = {
        let db = app.db();
        let mut q = db.prepare("SELECT id FROM proby_nauki")?;
        let ids = q.query_map([], |r| r.get::<_, String>(0))?.collect::<rusqlite::Result<HashSet<_>>>()?;
        ids
    };

    let katalog = app.zdjecia_dir();
    let znane_skan = znane.clone();
    let wynik = tokio::task::spawn_blocking(move || {
        let Ok(dni) = std::fs::read_dir(&katalog) else {
            return None; // nie umiemy odczytać katalogu – nie ruszamy bazy
        };
        let mut na_dysku = HashSet::new();
        let mut do_wstawienia: Vec<(String, String, Option<i64>, Option<i64>, i64)> = Vec::new();
        for d in dni.flatten() {
            let Ok(ft) = d.file_type() else { continue };
            let nazwa_dnia = d.file_name().to_string_lossy().into_owned();
            if !ft.is_dir() || !poprawny_dzien(&nazwa_dnia) {
                continue;
            }
            let Ok(pliki) = std::fs::read_dir(d.path()) else {
                return None; // niepełny odczyt – nie kasujemy wierszy
            };
            for p in pliki.flatten() {
                let Ok(pft) = p.file_type() else { continue };
                let nazwa_pliku = p.file_name().to_string_lossy().into_owned();
                if !pft.is_file() || !poprawny_plik(&nazwa_pliku) {
                    continue;
                }
                let id = nazwa_pliku[..36].to_lowercase();
                na_dysku.insert(id.clone());
                if znane_skan.contains(&id) {
                    continue;
                }
                let pelna = p.path();
                let Ok(st) = std::fs::metadata(&pelna) else { continue };
                let mtime_ms = st
                    .modified()
                    .ok()
                    .and_then(|t| t.duration_since(UNIX_EPOCH).ok())
                    .map_or(0, |dur| dur.as_millis() as i64);
                let wym = wymiary_pliku_sync(&pelna);
                do_wstawienia.push((
                    id,
                    nazwa_dnia.clone(),
                    wym.map(|w| i64::from(w.0)),
                    wym.map(|w| i64::from(w.1)),
                    mtime_ms,
                ));
            }
        }
        Some((na_dysku, do_wstawienia))
    })
    .await
    .map_err(Blad::serwer)?;

    let Some((na_dysku, do_wstawienia)) = wynik else {
        return Ok(());
    };

    let db = app.db();
    {
        let mut wstaw = db.prepare(
            "INSERT OR IGNORE INTO proby_nauki (id, dzien, dane, pola, szerokosc, wysokosc, status, utworzono, zweryfikowano)
             VALUES (?, ?, NULL, NULL, ?, ?, 'nowe', ?, NULL)",
        )?;
        for (id, dzien, szer, wys, utworzono) in do_wstawienia {
            wstaw.execute(params![id, dzien, szer, wys, utworzono])?;
        }
    }
    {
        let mut usun = db.prepare("DELETE FROM proby_nauki WHERE id = ?")?;
        for id in znane {
            if !na_dysku.contains(&id) {
                usun.execute([id])?;
            }
        }
    }
    Ok(())
}

async fn lista(app: &App, req: &Zadanie) -> Wynik {
    let status = req.param("status").unwrap_or_default();
    let siec = req.param("siec").unwrap_or_default();
    if !status.is_empty() && !STATUSY.contains(&status.as_str()) {
        return Err(Blad::dane("Niepoprawny status."));
    }
    if !siec.is_empty() && !poprawna_siec(&siec) {
        return Err(Blad::dane("Niepoprawna sieć."));
    }
    let (od_ms, do_ms) = zakres_dat(req.param("od").as_deref(), req.param("do").as_deref())
        .ok_or_else(|| Blad::dane("Daty muszą mieć format RRRR-MM-DD."))?;

    synchronizuj(app).await?;

    let mut warunki: Vec<&str> = Vec::new();
    let mut parametry: Vec<Sql> = Vec::new();
    if !status.is_empty() {
        warunki.push("status = ?");
        parametry.push(Sql::Text(status));
    }
    if !siec.is_empty() {
        warunki.push("json_extract(CASE WHEN json_valid(dane) THEN dane ELSE '{}' END, '$.siec') = ?");
        parametry.push(Sql::Text(siec));
    }
    if let Some(od) = od_ms {
        warunki.push("utworzono >= ?");
        parametry.push(Sql::Integer(od));
    }
    if let Some(do_ms) = do_ms {
        warunki.push("utworzono < ?");
        parametry.push(Sql::Integer(do_ms));
    }
    let gdzie = if warunki.is_empty() { String::new() } else { format!("WHERE {}", warunki.join(" AND ")) };

    let db = app.db();
    let razem: i64 = db.query_row(
        &format!("SELECT COUNT(*) AS n FROM proby_nauki {gdzie}"),
        params_from_iter(&parametry),
        |r| r.get(0),
    )?;
    let (strona, stron, offset) = paginacja(razem, numer_strony(req));
    parametry.extend([Sql::Integer(NA_STRONE), Sql::Integer(offset)]);
    let mut q = db.prepare(&format!("SELECT * FROM proby_nauki {gdzie} ORDER BY utworzono DESC, id LIMIT ? OFFSET ?"))?;
    let proby: Vec<Value> = q
        .query_map(params_from_iter(&parametry), Proba::z_wiersza)?
        .map(|w| Ok(w?.opisz()))
        .collect::<rusqlite::Result<Vec<_>>>()?;

    ok(json!({"ok": true, "strona": strona, "stron": stron, "razem": razem, "proby": proby}))
}

async fn zdjecie(app: &App, req: &Zadanie, id: &str) -> Wynik {
    let w = pobierz_probe(&app.db(), id)?
        .ok_or_else(|| Blad::new(404, "NIE_ZNALEZIONO", "Zdjęcie nie istnieje."))?;
    let pelna = sciezka_zdjecia(app, &w.dzien, id)
        .ok_or_else(|| Blad::new(403, "BRAK_AUTORYZACJI", "Niedozwolona ścieżka."))?;
    let st = tokio::fs::metadata(&pelna)
        .await
        .ok()
        .filter(|s| s.is_file())
        .ok_or_else(|| Blad::new(404, "NIE_ZNALEZIONO", "Zdjęcie nie zostało znalezione."))?;
    let cialo = if req.metoda == Method::HEAD {
        puste()
    } else {
        strumien(tokio::fs::File::open(&pelna).await?)
    };
    let dlugosc = st.len().to_string();
    Ok(odpowiedz(
        200,
        cialo,
        &[("Content-Type", "image/jpeg"), ("Content-Length", dlugosc.as_str()), ("Cache-Control", "private, max-age=3600")],
    ))
}

fn waliduj_dane(db: &Connection, dane: &Value) -> Result<Value, Blad> {
    if dane.is_null() {
        return Ok(Value::Null);
    }
    let Some(obj) = dane.as_object() else {
        return Err(Blad::dane("Pole \"dane\" musi być obiektem."));
    };
    let mut wynik = Map::new();
    if let Some(siec) = obj.get("siec").filter(|v| !v.is_null()) {
        let Some(s) = siec.as_str() else {
            return Err(Blad::dane("Nieznana sieć."));
        };
        let istnieje = db
            .query_row("SELECT id FROM sieci WHERE id = ?", [s], |_| Ok(()))
            .optional()?
            .is_some();
        if !istnieje {
            return Err(Blad::dane("Nieznana sieć."));
        }
        wynik.insert("siec".into(), Value::String(s.to_string()));
    }
    if let Some(kwota) = obj.get("kwotaGr").filter(|v| !v.is_null()) {
        let Some(k) = calkowita(kwota).filter(|k| (1..=50_000).contains(k)) else {
            return Err(Blad::dane("Kwota musi być liczbą całkowitą groszy z zakresu 1-50000."));
        };
        wynik.insert("kwotaGr".into(), json!(k));
    }
    for klucz in ["termin", "dataWydania"] {
        if let Some(v) = obj.get(klucz).filter(|v| !v.is_null()) {
            let Some(s) = v.as_str().filter(|s| poprawna_data(s)) else {
                return Err(Blad::dane(format!("Pole \"{klucz}\" musi być datą RRRR-MM-DD.")));
            };
            wynik.insert(klucz.into(), Value::String(s.to_string()));
        }
    }
    for (klucz, zakres) in LICZNIKI.map(|k| (k, 0..=1000)).into_iter().chain([("dniWaznosci", 1..=730)]) {
        if let Some(v) = obj.get(klucz).filter(|v| !v.is_null()) {
            let Some(n) = calkowita(v).filter(|n| zakres.contains(n)) else {
                return Err(Blad::dane(format!(
                    "Pole \"{klucz}\" musi być liczbą całkowitą z zakresu {}-{}.",
                    zakres.start(),
                    zakres.end()
                )));
            };
            wynik.insert(klucz.into(), json!(n));
        }
    }
    if let Some(v) = obj.get("adres").filter(|v| !v.is_null()) {
        let Some(s) = v.as_str().map(str::trim).filter(|s| dl(s) <= 200) else {
            return Err(Blad::dane("Adres musi być tekstem o długości do 200 znaków."));
        };
        if !s.is_empty() {
            wynik.insert("adres".into(), Value::String(s.to_string()));
        }
    }
    if let Some(v) = obj.get("tylkoPlacowka").filter(|v| !v.is_null()) {
        let Some(b) = v.as_bool() else {
            return Err(Blad::dane("Pole \"tylkoPlacowka\" musi być wartością logiczną (true/false)."));
        };
        wynik.insert("tylkoPlacowka".into(), Value::Bool(b));
    }
    wylicz_termin(&mut wynik);
    Ok(Value::Object(wynik))
}

/// Gdy podano dni ważności, termin liczy serwer (dataWydania + dni); bez daty wydania terminu nie zapisujemy.
pub fn wylicz_termin(dane: &mut Map<String, Value>) {
    let Some(dni) = dane.get("dniWaznosci").and_then(Value::as_i64) else { return };
    let termin = dane.get("dataWydania").and_then(Value::as_str).map(|d| dodaj_dni(d, dni));
    match termin {
        Some(t) => {
            dane.insert("termin".into(), Value::String(t));
        }
        None => {
            dane.remove("termin");
        }
    }
}

fn czy_liczba_01(v: Option<&Value>) -> Option<f64> {
    v.and_then(Value::as_f64).filter(|n| n.is_finite() && (0.0..=1.0).contains(n))
}

pub fn waliduj_pola(pola: &Value) -> Result<Value, Blad> {
    let Some(lista) = pola.as_array().filter(|l| l.len() <= MAX_RAMEK) else {
        return Err(Blad::dane(format!("Pole \"pola\" musi być listą (maks. {MAX_RAMEK} ramek).")));
    };
    let mut wynik = Vec::with_capacity(lista.len());
    for r in lista {
        let Some(obj) = r.as_object() else {
            return Err(Blad::dane("Niepoprawne pole ramki."));
        };
        let Some(pole) = obj.get("pole").and_then(Value::as_str).filter(|p| POLA.iter().any(|(_, n)| n == p)) else {
            return Err(Blad::dane("Niepoprawne pole ramki."));
        };
        let (Some(x), Some(y), Some(w), Some(h)) = (
            czy_liczba_01(obj.get("x")),
            czy_liczba_01(obj.get("y")),
            czy_liczba_01(obj.get("w")),
            czy_liczba_01(obj.get("h")),
        ) else {
            return Err(Blad::dane("Współrzędne ramki muszą być liczbami z zakresu 0-1 (w i h większe od 0)."));
        };
        if w <= 0.0 || h <= 0.0 {
            return Err(Blad::dane("Współrzędne ramki muszą być liczbami z zakresu 0-1 (w i h większe od 0)."));
        }
        if x + w > 1.0 + 1e-9 || y + h > 1.0 + 1e-9 {
            return Err(Blad::dane("Ramka wychodzi poza zdjęcie."));
        }
        wynik.push(json!({"pole": pole, "x": x, "y": y, "w": w, "h": h}));
    }
    Ok(Value::Array(wynik))
}

async fn edytuj(app: &App, req: &mut Zadanie, id: &str) -> Wynik {
    if pobierz_probe(&app.db(), id)?.is_none() {
        return Err(Blad::new(404, "NIE_ZNALEZIONO", "Zdjęcie nie istnieje."));
    }
    let d = req.json(65536).await?;
    let db = app.db();
    let w = pobierz_probe(&db, id)?.ok_or_else(|| Blad::new(404, "NIE_ZNALEZIONO", "Zdjęcie nie istnieje."))?;

    let mut dane = parsuj_json(w.dane.as_deref());
    let mut pola = parsuj_json(w.pola.as_deref());
    let mut status = w.status.clone();

    if let Some(v) = d.get("dane") {
        let zw = waliduj_dane(&db, v)?;
        dane = if zw.is_null() { None } else { Some(zw) };
    }
    if let Some(v) = d.get("pola") {
        pola = Some(waliduj_pola(v)?);
    }
    if let Some(v) = d.get("status") {
        let Some(s) = v.as_str().filter(|s| STATUSY.contains(s)) else {
            return Err(Blad::dane("Niepoprawny status."));
        };
        status = s.to_string();
    }

    let teraz = teraz_ms();
    let zweryfikowano = if status == "zweryfikowane" {
        if w.status != "zweryfikowane" || d.contains_key("status") {
            Some(teraz)
        } else {
            w.zweryfikowano
        }
    } else {
        None
    };

    let dane_tekst = dane.as_ref().map(Value::to_string);
    let pola_tekst = pola.as_ref().map(Value::to_string);
    db.execute(
        "UPDATE proby_nauki SET dane = ?, pola = ?, status = ?, zweryfikowano = ? WHERE id = ?",
        params![dane_tekst, pola_tekst, status, zweryfikowano, id],
    )?;

    let zaktualizowana = pobierz_probe(&db, id)?
        .ok_or_else(|| Blad::new(404, "NIE_ZNALEZIONO", "Zdjęcie nie istnieje."))?;
    ok(json!({"ok": true, "proba": zaktualizowana.opisz()}))
}

async fn usun(app: &App, id: &str) -> Wynik {
    let w = pobierz_probe(&app.db(), id)?
        .ok_or_else(|| Blad::new(404, "NIE_ZNALEZIONO", "Zdjęcie nie istnieje."))?;
    let pelna = sciezka_zdjecia(app, &w.dzien, id)
        .ok_or_else(|| Blad::new(403, "BRAK_AUTORYZACJI", "Niedozwolona ścieżka."))?;

    let mut rozmiar: u64 = 0;
    match tokio::fs::metadata(&pelna).await {
        Ok(st) => {
            rozmiar = st.len();
            if let Err(e) = tokio::fs::remove_file(&pelna).await {
                if e.kind() != std::io::ErrorKind::NotFound {
                    return Err(Blad::new(500, "BLAD_SERWERA", "Nie udało się usunąć zdjęcia."));
                }
            }
        }
        Err(e) if e.kind() == std::io::ErrorKind::NotFound => {}
        Err(_) => return Err(Blad::new(500, "BLAD_SERWERA", "Nie udało się usunąć zdjęcia.")),
    }

    app.db().execute("DELETE FROM proby_nauki WHERE id = ?", [id])?;
    app.admin.uniewaznij_cache();
    app.odejmij_bajty(rozmiar);
    if let Some(kat) = pelna.parent() {
        let _ = tokio::fs::remove_dir(kat).await;
    }
    ok(json!({"ok": true}))
}

struct ZdjecieEksport {
    id: String,
    sciezka: PathBuf,
    rozmiar: u64,
    id_obrazu: usize,
    szer: i64,
    wys: i64,
}

fn zaokraglij_2(v: f64) -> f64 {
    (v * 100.0).round() / 100.0
}

/// Eksport COCO jako strumieniowany ZIP; do archiwum trafiają wyłącznie zdjęcia zweryfikowane z >= 1 ramką.
async fn eksport(app: &App, req: &Zadanie) -> Wynik {
    let wiersze: Vec<Proba> = {
        let db = app.db();
        let mut q = db.prepare("SELECT * FROM proby_nauki WHERE status = 'zweryfikowane' ORDER BY utworzono, id LIMIT ?")?;
        let w = q.query_map([MAX_ZDJEC_W_ZIP], Proba::z_wiersza)?.collect::<rusqlite::Result<Vec<_>>>()?;
        w
    };

    let mut zdjecia: Vec<ZdjecieEksport> = Vec::new();
    let mut adnotacje: Vec<Value> = Vec::new();
    let mut id_obrazu: usize = 0;

    for w in wiersze {
        let Some(pola_val) = parsuj_json(w.pola.as_deref()) else { continue };
        let Some(pola) = pola_val.as_array().filter(|p| !p.is_empty()) else { continue };
        let Some(pelna) = sciezka_zdjecia(app, &w.dzien, &w.id) else { continue };
        let Ok(st) = tokio::fs::metadata(&pelna).await else { continue };
        if !st.is_file() {
            continue;
        }
        let (szer, wys) = match (w.szerokosc, w.wysokosc) {
            (Some(s), Some(y)) if s > 0 && y > 0 => (s, y),
            _ => {
                let Some((s, y)) = wymiary_pliku(pelna.clone()).await else { continue };
                let (s, y) = (i64::from(s), i64::from(y));
                app.db().execute("UPDATE proby_nauki SET szerokosc = ?, wysokosc = ? WHERE id = ?", params![s, y, w.id])?;
                (s, y)
            }
        };

        id_obrazu += 1;
        let dane = parsuj_json(w.dane.as_deref()).and_then(|v| v.as_object().cloned()).unwrap_or_default();
        zdjecia.push(ZdjecieEksport {
            id: w.id,
            sciezka: pelna,
            rozmiar: st.len(),
            id_obrazu,
            szer,
            wys,
        });

        for r in pola {
            let Some(pole) = r.get("pole").and_then(Value::as_str) else { continue };
            let Some(&(kat, _)) = POLA.iter().find(|(_, n)| *n == pole) else { continue };
            let x = r.get("x").and_then(Value::as_f64).unwrap_or(0.0);
            let y = r.get("y").and_then(Value::as_f64).unwrap_or(0.0);
            let rw = r.get("w").and_then(Value::as_f64).unwrap_or(0.0);
            let rh = r.get("h").and_then(Value::as_f64).unwrap_or(0.0);
            let ramka = [
                zaokraglij_2(x * szer as f64),
                zaokraglij_2(y * wys as f64),
                zaokraglij_2(rw * szer as f64),
                zaokraglij_2(rh * wys as f64),
            ];
            let area = zaokraglij_2(ramka[2] * ramka[3]);
            let mut attributes = Map::new();
            let klucz = match pole {
                "siec" => Some("siec"),
                "kwota" => Some("kwotaGr"),
                "dataWydania" => Some("dataWydania"),
                "termin" => Some("termin"),
                "adres" => Some("adres"),
                "tylkoPlacowka" => Some("tylkoPlacowka"),
                _ => None,
            };
            if let Some(klucz) = klucz {
                if let Some(wartosc) = dane.get(klucz).filter(|v| !v.is_null()) {
                    attributes.insert("wartosc".into(), wartosc.clone());
                }
            }
            if pole == "opakowania" {
                let mut suma = None;
                for k in LICZNIKI {
                    if let Some(n) = dane.get(k).and_then(Value::as_i64) {
                        attributes.insert(k.into(), json!(n));
                        suma = Some(suma.unwrap_or(0) + n);
                    }
                }
                if let Some(suma) = suma {
                    attributes.insert("wartosc".into(), json!(suma));
                }
            }
            if pole == "termin" {
                if let Some(dni) = dane.get("dniWaznosci") {
                    attributes.insert("dniWaznosci".into(), dni.clone());
                }
            }
            adnotacje.push(json!({
                "id": adnotacje.len() + 1,
                "image_id": id_obrazu,
                "category_id": kat,
                "bbox": ramka,
                "area": area,
                "iscrowd": 0,
                "attributes": attributes,
            }));
        }
    }

    let coco = json!({
        "images": zdjecia.iter().map(|z| json!({
            "id": z.id_obrazu,
            "file_name": format!("images/{}.jpg", z.id),
            "width": z.szer,
            "height": z.wys,
        })).collect::<Vec<_>>(),
        "annotations": adnotacje,
        "categories": POLA.iter().map(|(id, nazwa)| json!({"id": id, "name": nazwa})).collect::<Vec<_>>(),
    });

    let dzis = chrono::Utc::now().format("%Y-%m-%d").to_string();
    let dyspozycja = format!("attachment; filename=\"kaucjuz-proby-{dzis}.zip\"");
    let naglowki = [
        ("Content-Type", "application/zip"),
        ("Content-Disposition", dyspozycja.as_str()),
        ("Cache-Control", "no-store"),
    ];
    if req.metoda == Method::HEAD {
        return Ok(odpowiedz(200, puste(), &naglowki));
    }

    let coco_bytes = serde_json::to_vec(&coco).map_err(Blad::serwer)?;
    let (pisarz, czytnik) = tokio::io::duplex(64 * 1024);
    let zadanie = tokio::spawn(async move {
        let mut zip = Zip::nowy(pisarz);
        let wynik: std::io::Result<()> = async {
            zip.dodaj_bufor("README.txt", README.as_bytes()).await?;
            zip.dodaj_bufor("annotations.json", &coco_bytes).await?;
            for z in zdjecia {
                zip.dodaj_plik(&format!("images/{}.jpg", z.id), &z.sciezka, z.rozmiar).await?;
            }
            zip.zakoncz().await
        }
        .await;
        if let Err(e) = &wynik {
            log(format!("Błąd eksportu ZIP: {:?}", e.kind()));
        }
        wynik
    });

    // błąd w trakcie pakowania zrywa odpowiedź – ucięty ZIP nie może wyglądać na pobrany
    let koniec = futures_util::stream::once(async move {
        match zadanie.await {
            Ok(Ok(())) => None,
            _ => Some(Err(std::io::Error::other("eksport przerwany"))),
        }
    })
    .filter_map(|x| async move { x });
    let cialo = tokio_util::io::ReaderStream::new(czytnik).chain(koniec).map_ok(hyper::body::Frame::data);
    Ok(odpowiedz(200, http_body_util::BodyExt::boxed(http_body_util::StreamBody::new(cialo)), &naglowki))
}

pub async fn obsluz(app: &Arc<App>, req: &mut Zadanie, podsciezka: &str) -> Option<Wynik> {
    let czesci: Vec<&str> = podsciezka.split('/').collect();
    match czesci.as_slice() {
        ["", "proby"] if req.metoda == Method::GET => Some(lista(app, req).await),
        ["", "proby", "eksport.zip"] if matches!(req.metoda, Method::GET | Method::HEAD) => Some(eksport(app, req).await),
        ["", "proby", id, "zdjecie"] if poprawne_id(id) && matches!(req.metoda, Method::GET | Method::HEAD) => {
            Some(zdjecie(app, req, id).await)
        }
        ["", "proby", id] if poprawne_id(id) && req.metoda == Method::PUT => Some(edytuj(app, req, id).await),
        ["", "proby", id] if poprawne_id(id) && req.metoda == Method::DELETE => Some(usun(app, id).await),
        _ => None,
    }
}
