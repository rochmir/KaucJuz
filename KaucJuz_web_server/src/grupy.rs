//! Grupy rodzinne: /api/v1/grupa/*, publiczny podgląd zaproszenia /api/v1/pub/g/:kod.
//! Maks. 8 osób w grupie, 1 grupa na użytkownika, zaproszenie 6-znakowe ważne 7 dni.

use crate::app::App;
use crate::db::{nastepna_wersja, transakcja};
use crate::konta::Uzytkownik;
use crate::wspolne::*;
use crate::{czlonkostwo, konta};
use hyper::Method;
use rand::rngs::OsRng;
use rand::Rng;
use regex::Regex;
use rusqlite::{params, Connection, OptionalExtension};
use serde_json::{json, Map, Value};
use std::sync::{Arc, LazyLock};

const ALFABET_KODU: &[u8] = b"ABCDEFGHJKMNPQRSTUVWXYZ23456789";
const DLUGOSC_KODU: usize = 6;
const WAZNOSC_ZAPROSZENIA: i64 = 7 * DOBA;
const MAX_CZLONKOW: i64 = 8;

static REGEX_PUB: LazyLock<Regex> =
    LazyLock::new(|| Regex::new(r"^/api/v1/pub/g/([A-Za-z0-9]{1,16})$").unwrap());
static REGEX_CZLONEK: LazyLock<Regex> =
    LazyLock::new(|| Regex::new(r"^/api/v1/grupa/czlonkowie/([0-9a-fA-F-]{36})$").unwrap());

struct Grupa {
    id: String,
    nazwa_szyfr: Vec<u8>,
    admin_id: String,
    utworzono: i64,
    kod_zaproszenia: Option<String>,
    zaproszenie_wygasa: Option<i64>,
}

fn poprawny_kod(kod: &str) -> bool {
    kod.len() == DLUGOSC_KODU && kod.bytes().all(|b| ALFABET_KODU.contains(&b))
}

fn nowy_kod(db: &Connection) -> Result<String, Blad> {
    for _ in 0..20 {
        let kod: String = (0..DLUGOSC_KODU)
            .map(|_| ALFABET_KODU[OsRng.gen_range(0..ALFABET_KODU.len())] as char)
            .collect();
        let zajety = db
            .query_row("SELECT 1 FROM grupy WHERE kod_zaproszenia = ?", [&kod], |_| Ok(()))
            .optional()?;
        if zajety.is_none() {
            return Ok(kod);
        }
    }
    Err(Blad::serwer("Nie udało się wygenerować kodu"))
}

fn pobierz_wiersz_grupy(db: &Connection, id: &str) -> rusqlite::Result<Option<Grupa>> {
    db.query_row(
        "SELECT id, nazwa_szyfr, admin_id, utworzono, kod_zaproszenia, zaproszenie_wygasa FROM grupy WHERE id = ?",
        [id],
        |r| {
            Ok(Grupa {
                id: r.get(0)?,
                nazwa_szyfr: r.get(1)?,
                admin_id: r.get(2)?,
                utworzono: r.get(3)?,
                kod_zaproszenia: r.get(4)?,
                zaproszenie_wygasa: r.get(5)?,
            })
        },
    )
    .optional()
}

fn grupa_po_kodzie(db: &Connection, kod: &str, teraz: i64) -> rusqlite::Result<Option<Grupa>> {
    db.query_row(
        "SELECT id, nazwa_szyfr, admin_id, utworzono, kod_zaproszenia, zaproszenie_wygasa
         FROM grupy WHERE kod_zaproszenia = ? AND zaproszenie_wygasa > ?",
        params![kod, teraz],
        |r| {
            Ok(Grupa {
                id: r.get(0)?,
                nazwa_szyfr: r.get(1)?,
                admin_id: r.get(2)?,
                utworzono: r.get(3)?,
                kod_zaproszenia: r.get(4)?,
                zaproszenie_wygasa: r.get(5)?,
            })
        },
    )
    .optional()
}

fn opis_zaproszenia(app: &App, g: &Grupa) -> Value {
    match (&g.kod_zaproszenia, g.zaproszenie_wygasa) {
        (Some(kod), Some(wygasa)) if !kod.is_empty() && wygasa > teraz_ms() => {
            json!({
                "kod": kod,
                "url": format!("{}/g/{}", app.adres_publiczny, kod),
                "wygasa": wygasa,
            })
        }
        _ => Value::Null,
    }
}

fn opis_grupy(app: &App, db: &Connection, g: &Grupa, uzytkownik_id: &str) -> rusqlite::Result<Value> {
    let mut q = db.prepare(
        "SELECT id, imie_szyfr, nazwisko_szyfr, dolaczyl_do_grupy FROM uzytkownicy
         WHERE grupa_id = ? ORDER BY dolaczyl_do_grupy ASC, id ASC",
    )?;
    let czlonkowie = q
        .query_map([&g.id], |r| {
            let id: String = r.get(0)?;
            let imie_szyfr: Option<Vec<u8>> = r.get(1)?;
            let nazwisko_szyfr: Option<Vec<u8>> = r.get(2)?;
            let dolaczyl: Option<i64> = r.get(3)?;
            let imie = app
                .krypto
                .odszyfruj(imie_szyfr.as_deref())
                .filter(|s| !s.is_empty())
                .unwrap_or_else(|| "Użytkownik".into());
            let nazwisko = app.krypto.odszyfruj(nazwisko_szyfr.as_deref()).unwrap_or_default();
            Ok(json!({
                "id": id,
                "imie": imie,
                "nazwisko": nazwisko,
                "admin": id == g.admin_id,
                "dolaczyl": dolaczyl,
            }))
        })?
        .collect::<rusqlite::Result<Vec<Value>>>()?;

    let nazwa = app.krypto.odszyfruj(Some(g.nazwa_szyfr.as_slice())).unwrap_or_default();
    let zaproszenie = if g.admin_id == uzytkownik_id {
        opis_zaproszenia(app, g)
    } else {
        Value::Null
    };

    Ok(json!({
        "id": g.id,
        "nazwa": nazwa,
        "adminId": g.admin_id,
        "utworzono": g.utworzono,
        "czlonkowie": czlonkowie,
        "zaproszenie": zaproszenie,
    }))
}

fn kontekst(db: &Connection, req: &Zadanie, wymaga_admina: bool) -> Result<(Uzytkownik, Grupa), Blad> {
    let u = konta::zalogowany(db, req)?;
    let g = match u.grupa_id.as_deref().filter(|s| !s.is_empty()) {
        Some(gid) => pobierz_wiersz_grupy(db, gid)?,
        None => None,
    }
    .ok_or_else(|| Blad::new(404, "NIE_ZNALEZIONO", "Nie należysz do żadnej grupy."))?;

    if wymaga_admina && g.admin_id != u.id {
        return Err(Blad::new(403, "BRAK_UPRAWNIEN", "Tylko administrator grupy może to zrobić."));
    }
    Ok((u, g))
}

fn nazwa_z_body(d: &Map<String, Value>) -> Result<String, Blad> {
    let nazwa = d.get("nazwa").and_then(Value::as_str).unwrap_or("").trim();
    if !(1..=40).contains(&dl(nazwa)) {
        return Err(Blad::dane("Nazwa grupy musi mieć od 1 do 40 znaków."));
    }
    Ok(nazwa.to_string())
}

fn pobierz_grupe(app: &App, req: &Zadanie) -> Wynik {
    let db = app.db();
    let u = konta::zalogowany(&db, req)?;
    let g = match u.grupa_id.as_deref().filter(|s| !s.is_empty()) {
        Some(gid) => pobierz_wiersz_grupy(&db, gid)?,
        None => None,
    };
    let grupa_json = match g {
        Some(ref g) => opis_grupy(app, &db, g, &u.id)?,
        None => Value::Null,
    };
    ok(json!({"ok": true, "grupa": grupa_json}))
}

async fn utworz_grupe(app: &App, req: &mut Zadanie) -> Wynik {
    let u = konta::zalogowany(&app.db(), req)?;
    let nazwa = nazwa_z_body(&req.json(65536).await?)?;
    let id = uuid::Uuid::new_v4().to_string();
    let db = app.db();
    transakcja::<_, Blad>(&db, || {
        let teraz = teraz_ms();
        // u.grupa_id z uwierzytelnienia może być nieaktualne tylko przy równoległych żądaniach tego samego konta
        if czlonkostwo::grupa_uzytkownika(&db, &u.id)?.is_some() {
            return Err(Blad::new(409, "JUZ_W_GRUPIE", "Należysz już do grupy."));
        }
        db.execute(
            "INSERT INTO grupy (id, nazwa_szyfr, admin_id, utworzono) VALUES (?, ?, ?, ?)",
            params![id, app.krypto.szyfruj(&nazwa), u.id, teraz],
        )?;
        db.execute(
            "UPDATE uzytkownicy SET grupa_id = ?, dolaczyl_do_grupy = ? WHERE id = ?",
            params![id, teraz, u.id],
        )?;
        Ok(())
    })?;
    let g = pobierz_wiersz_grupy(&db, &id)?.ok_or_else(|| Blad::serwer("utworzona grupa"))?;
    Ok(odp_json(201, &json!({"ok": true, "grupa": opis_grupy(app, &db, &g, &u.id)?})))
}

async fn zmien_nazwe(app: &App, req: &mut Zadanie) -> Wynik {
    let (u, g) = {
        let db = app.db();
        kontekst(&db, req, true)?
    };
    let nazwa = nazwa_z_body(&req.json(65536).await?)?;
    let db = app.db();
    db.execute(
        "UPDATE grupy SET nazwa_szyfr = ? WHERE id = ?",
        params![app.krypto.szyfruj(&nazwa), g.id],
    )?;
    let g = pobierz_wiersz_grupy(&db, &g.id)?.ok_or_else(|| Blad::serwer("grupa"))?;
    ok(json!({"ok": true, "grupa": opis_grupy(app, &db, &g, &u.id)?}))
}

fn nowe_zaproszenie(app: &App, req: &Zadanie) -> Wynik {
    let db = app.db();
    let (_u, g) = kontekst(&db, req, true)?;
    let kod = nowy_kod(&db)?;
    db.execute(
        "UPDATE grupy SET kod_zaproszenia = ?, zaproszenie_wygasa = ? WHERE id = ?",
        params![kod, teraz_ms() + WAZNOSC_ZAPROSZENIA, g.id],
    )?;
    let g = pobierz_wiersz_grupy(&db, &g.id)?.ok_or_else(|| Blad::serwer("grupa"))?;
    ok(json!({"ok": true, "zaproszenie": opis_zaproszenia(app, &g)}))
}

fn uniewaznij_zaproszenie(app: &App, req: &Zadanie) -> Wynik {
    let db = app.db();
    let (_u, g) = kontekst(&db, req, true)?;
    db.execute(
        "UPDATE grupy SET kod_zaproszenia = NULL, zaproszenie_wygasa = NULL WHERE id = ?",
        [&g.id],
    )?;
    ok(json!({"ok": true}))
}

/// GET /api/v1/pub/g/:kod
fn podglad_zaproszenia(app: &App, req: &Zadanie, kod_surowy: &str) -> Wynik {
    if app.limit("pub_g", &req.ip(), 60, 60 * 1000) {
        return Err(Blad::new(429, "ZA_DUZO_PROB", "Zbyt wiele zapytań. Spróbuj za chwilę.").zamknij());
    }
    let kod = kod_surowy.to_uppercase();
    let db = app.db();
    let g = if poprawny_kod(&kod) {
        grupa_po_kodzie(&db, &kod, teraz_ms())?
    } else {
        None
    }
    .ok_or_else(|| Blad::new(410, "LINK_NIEAKTYWNY", "Zaproszenie jest nieaktywne."))?;

    let admin_dane: Option<(Option<Vec<u8>>, Option<Vec<u8>>)> = db
        .query_row(
            "SELECT imie_szyfr, nazwisko_szyfr FROM uzytkownicy WHERE id = ?",
            [&g.admin_id],
            |r| Ok((r.get(0)?, r.get(1)?)),
        )
        .optional()?;
    let admin = admin_dane
        .map(|(i, n)| czlonkostwo::nazwa_skrocona(&app.krypto, i.as_deref(), n.as_deref()))
        .unwrap_or_else(|| "Użytkownik".into());
    let liczba: i64 = db.query_row("SELECT COUNT(*) FROM uzytkownicy WHERE grupa_id = ?", [&g.id], |r| r.get(0))?;
    let nazwa = app.krypto.odszyfruj(Some(g.nazwa_szyfr.as_slice())).unwrap_or_default();

    ok(json!({
        "ok": true,
        "nazwa": nazwa,
        "liczbaCzlonkow": liczba,
        "admin": admin,
        "pelna": liczba >= MAX_CZLONKOW,
    }))
}

/// Dołącza użytkownika do grupy; wołać wewnątrz transakcji.
pub fn dolacz_uzytkownika(
    db: &Connection,
    uzytkownik_id: &str,
    grupa_id: &str,
    zuzyj_kod: bool,
) -> Result<String, Blad> {
    if czlonkostwo::grupa_uzytkownika(db, uzytkownik_id)?.is_some() {
        return Err(Blad::new(409, "JUZ_W_GRUPIE", "Należysz już do grupy."));
    }
    let g = pobierz_wiersz_grupy(db, grupa_id)?
        .ok_or_else(|| Blad::new(410, "LINK_NIEAKTYWNY", "Zaproszenie jest nieaktywne."))?;
    let ilu: i64 = db.query_row("SELECT COUNT(*) FROM uzytkownicy WHERE grupa_id = ?", [&g.id], |r| r.get(0))?;
    if ilu >= MAX_CZLONKOW {
        return Err(Blad::new(
            409,
            "GRUPA_PELNA",
            format!("Grupa ma już maksymalną liczbę członków ({MAX_CZLONKOW})."),
        ));
    }
    db.execute(
        "UPDATE uzytkownicy SET grupa_id = ?, dolaczyl_do_grupy = ? WHERE id = ?",
        params![g.id, teraz_ms(), uzytkownik_id],
    )?;
    db.execute(
        "DELETE FROM zaproszenia_bezposrednie WHERE typ = 'grupa' AND do_id = ? AND grupa_id = ?",
        [uzytkownik_id, g.id.as_str()],
    )?;
    // bony rodzinne nowego członka mają trafić do pozostałych: nowa wersja globalna
    let ile_rodzinnych: i64 = db.query_row(
        "SELECT COUNT(*) FROM bony WHERE uzytkownik_id = ? AND rodzinny = 1 AND usuniety = 0",
        [uzytkownik_id],
        |r| r.get(0),
    )?;
    if ile_rodzinnych > 0 {
        let wersja = nastepna_wersja(db)?;
        db.execute(
            "UPDATE bony SET wersja = ? WHERE uzytkownik_id = ? AND rodzinny = 1 AND usuniety = 0",
            params![wersja, uzytkownik_id],
        )?;
    }
    if zuzyj_kod {
        db.execute(
            "UPDATE grupy SET kod_zaproszenia = NULL, zaproszenie_wygasa = NULL WHERE id = ?",
            [&g.id],
        )?;
    }
    Ok(g.id)
}

async fn dolacz_do_grupy(app: &App, req: &mut Zadanie) -> Wynik {
    let u = konta::zalogowany(&app.db(), req)?;
    if app.limit("dolacz_grupa", &req.ip(), 20, GODZINA) {
        return Err(Blad::new(429, "ZA_DUZO_PROB", "Zbyt wiele prób. Spróbuj ponownie za godzinę.").zamknij());
    }
    let d = req.json(65536).await?;
    let kod = d.get("kod").and_then(Value::as_str).unwrap_or("").trim().to_uppercase();
    if !poprawny_kod(&kod) {
        return Err(Blad::new(410, "LINK_NIEAKTYWNY", "Zaproszenie jest nieaktywne."));
    }

    let db = app.db();
    let grupa_id = transakcja::<_, Blad>(&db, || {
        if czlonkostwo::grupa_uzytkownika(&db, &u.id)?.is_some() {
            return Err(Blad::new(409, "JUZ_W_GRUPIE", "Należysz już do grupy."));
        }
        let g = grupa_po_kodzie(&db, &kod, teraz_ms())?
            .ok_or_else(|| Blad::new(410, "LINK_NIEAKTYWNY", "Zaproszenie jest nieaktywne."))?;
        dolacz_uzytkownika(&db, &u.id, &g.id, true)
    })?;
    let g = pobierz_wiersz_grupy(&db, &grupa_id)?.ok_or_else(|| Blad::serwer("grupa"))?;
    ok(json!({"ok": true, "grupa": opis_grupy(app, &db, &g, &u.id)?}))
}

fn opusc_grupe(app: &App, req: &Zadanie) -> Wynik {
    let db = app.db();
    let (u, _g) = kontekst(&db, req, false)?;
    transakcja::<_, Blad>(&db, || {
        czlonkostwo::wyjdz_z_grupy(&db, &u.id)?;
        Ok(())
    })?;
    ok(json!({"ok": true}))
}

fn usun_czlonka(app: &App, req: &Zadanie, id: &str) -> Wynik {
    let db = app.db();
    let (u, g) = kontekst(&db, req, true)?;
    if id == u.id {
        return Err(Blad::dane("Nie możesz usunąć samego siebie. Użyj opcji opuszczenia grupy."));
    }
    let jest = db
        .query_row("SELECT id FROM uzytkownicy WHERE id = ? AND grupa_id = ?", [id, g.id.as_str()], |_| Ok(()))
        .optional()?;
    if jest.is_none() {
        return Err(Blad::new(404, "NIE_ZNALEZIONO", "Nie ma takiego członka w grupie."));
    }
    transakcja::<_, Blad>(&db, || {
        czlonkostwo::wyjdz_z_grupy(&db, id)?;
        Ok(())
    })?;
    ok(json!({"ok": true}))
}

async fn przekaz_admina(app: &App, req: &mut Zadanie) -> Wynik {
    let (u, g) = {
        let db = app.db();
        kontekst(&db, req, true)?
    };
    let d = req.json(65536).await?;
    let db = app.db();
    let nowy_id = d.get("id").and_then(Value::as_str);
    let czlonek_ok = match nowy_id {
        Some(id) => db
            .query_row("SELECT id FROM uzytkownicy WHERE id = ? AND grupa_id = ?", [id, g.id.as_str()], |_| Ok(()))
            .optional()?
            .is_some(),
        None => false,
    };
    if !czlonek_ok {
        return Err(Blad::new(404, "NIE_ZNALEZIONO", "Nie ma takiego członka w grupie."));
    }
    let nowy_id = nowy_id.unwrap();
    transakcja::<_, Blad>(&db, || {
        db.execute("UPDATE grupy SET admin_id = ? WHERE id = ?", [nowy_id, g.id.as_str()])?;
        if nowy_id != u.id {
            db.execute("DELETE FROM zaproszenia_bezposrednie WHERE typ = 'grupa' AND grupa_id = ?", [&g.id])?;
        }
        Ok(())
    })?;
    let g = pobierz_wiersz_grupy(&db, &g.id)?.ok_or_else(|| Blad::serwer("grupa"))?;
    ok(json!({"ok": true, "grupa": opis_grupy(app, &db, &g, &u.id)?}))
}

pub async fn obsluz(app: &Arc<App>, req: &mut Zadanie) -> Option<Wynik> {
    let sciezka = req.sciezka.clone();
    let m = req.metoda.clone();

    if let Some(c) = REGEX_PUB.captures(&sciezka) {
        return Some(if m == Method::GET {
            podglad_zaproszenia(app, req, &c[1])
        } else {
            Err(Blad::metoda())
        });
    }
    if let Some(c) = REGEX_CZLONEK.captures(&sciezka) {
        return Some(if m == Method::DELETE {
            usun_czlonka(app, req, &c[1])
        } else {
            Err(Blad::metoda())
        });
    }

    Some(match sciezka.as_str() {
        "/api/v1/grupa" if m == Method::GET => pobierz_grupe(app, req),
        "/api/v1/grupa" if m == Method::POST => utworz_grupe(app, req).await,
        "/api/v1/grupa" if m == Method::PUT => zmien_nazwe(app, req).await,
        "/api/v1/grupa/zaproszenie" if m == Method::POST => nowe_zaproszenie(app, req),
        "/api/v1/grupa/zaproszenie" if m == Method::DELETE => uniewaznij_zaproszenie(app, req),
        "/api/v1/grupa/dolacz" if m == Method::POST => dolacz_do_grupy(app, req).await,
        "/api/v1/grupa/opusc" if m == Method::POST => opusc_grupe(app, req),
        "/api/v1/grupa/admin" if m == Method::POST => przekaz_admina(app, req).await,
        "/api/v1/grupa"
        | "/api/v1/grupa/zaproszenie"
        | "/api/v1/grupa/dolacz"
        | "/api/v1/grupa/opusc"
        | "/api/v1/grupa/admin" => Err(Blad::metoda()),
        _ => return None,
    })
}
