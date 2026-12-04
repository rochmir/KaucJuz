//! Znajomi: /api/v1/znajomi/*, publiczny podgląd zaproszenia /api/v1/pub/z/:kod.
//! Znajomość jest symetryczna (dwa wiersze), powstaje przez stały 6-znakowy kod lub zaproszenie w aplikacji, limit 50 znajomych.

use crate::app::App;
use crate::db::transakcja;
use crate::krypto::Krypto;
use crate::wspolne::*;
use crate::{czlonkostwo, konta};
use hyper::Method;
use rand::rngs::OsRng;
use rand::Rng;
use regex::Regex;
use rusqlite::{params, Connection, OptionalExtension};
use serde_json::{json, Value};
use std::cmp::Ordering;
use std::sync::{Arc, LazyLock};

const ALFABET_KODU: &[u8] = b"ABCDEFGHJKMNPQRSTUVWXYZ23456789";
const DLUGOSC_KODU: usize = 6;
const STALE_WYGASA: i64 = 4_102_444_800_000; // rok 2100: stały kod dla kompatybilności ze starszą aplikacją
const MAX_ZNAJOMYCH: i64 = 50;

static REGEX_PUB: LazyLock<Regex> =
    LazyLock::new(|| Regex::new(r"^/api/v1/pub/z/([A-Za-z0-9]{1,16})$").unwrap());
static REGEX_ZNAJOMY: LazyLock<Regex> =
    LazyLock::new(|| Regex::new(r"^/api/v1/znajomi/([0-9a-fA-F-]{36})$").unwrap());

pub struct ZnajomyWiersz {
    id: String,
    od: i64,
    imie_szyfr: Option<Vec<u8>>,
    nazwisko_szyfr: Option<Vec<u8>>,
    ostatnio: Option<i64>,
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
            .query_row("SELECT 1 FROM zaproszenia_znajomych WHERE kod = ?", [&kod], |_| Ok(()))
            .optional()?;
        if zajety.is_none() {
            return Ok(kod);
        }
    }
    Err(Blad::serwer("Nie udało się wygenerować kodu"))
}

fn opis_znajomego(krypto: &Krypto, w: &ZnajomyWiersz) -> Value {
    json!({
        "id": w.id,
        "imie": czlonkostwo::nazwa_skrocona(krypto, w.imie_szyfr.as_deref(), w.nazwisko_szyfr.as_deref()),
        "od": w.od,
        "ostatnioWyslano": w.ostatnio,
    })
}

fn zapewnij_zaproszenie(app: &App, db: &Connection, uzytkownik_id: &str) -> Result<Value, Blad> {
    let mut kod: Option<String> = db
        .query_row(
            "SELECT kod FROM zaproszenia_znajomych WHERE uzytkownik_id = ?",
            [uzytkownik_id],
            |r| r.get(0),
        )
        .optional()?;
    if kod.is_none() {
        let wygenerowany = nowy_kod(db)?;
        db.execute(
            "INSERT OR IGNORE INTO zaproszenia_znajomych (uzytkownik_id, kod, wygasa) VALUES (?, ?, ?)",
            params![uzytkownik_id, wygenerowany, STALE_WYGASA],
        )?;
        kod = db
            .query_row(
                "SELECT kod FROM zaproszenia_znajomych WHERE uzytkownik_id = ?",
                [uzytkownik_id],
                |r| r.get(0),
            )
            .optional()?;
    }
    let kod = kod.ok_or_else(|| Blad::serwer("zaproszenie"))?;
    Ok(json!({
        "kod": kod,
        "url": format!("{}/z/{}", app.adres_publiczny, kod),
        "wygasa": STALE_WYGASA,
    }))
}

fn lista(app: &App, req: &Zadanie) -> Wynik {
    let db = app.db();
    let u = konta::zalogowany(&db, req)?;
    let mut q = db.prepare(
        "SELECT z.b_id AS id, z.utworzono AS od, u.imie_szyfr, u.nazwisko_szyfr,
                (SELECT MAX(d.utworzono) FROM udostepnienia d WHERE d.uzytkownik_id = z.a_id AND d.dla_id = z.b_id) AS ostatnio
         FROM znajomi z JOIN uzytkownicy u ON u.id = z.b_id
         WHERE z.a_id = ?",
    )?;
    let mut wiersze = q
        .query_map([&u.id], |r| {
            Ok(ZnajomyWiersz {
                id: r.get(0)?,
                od: r.get(1)?,
                imie_szyfr: r.get(2)?,
                nazwisko_szyfr: r.get(3)?,
                ostatnio: r.get(4)?,
            })
        })?
        .collect::<rusqlite::Result<Vec<_>>>()?;

    // najpierw ostatnio obdarowani, potem reszta od najnowszej znajomości
    wiersze.sort_by(|a, b| match (a.ostatnio, b.ostatnio) {
        (Some(ao), Some(bo)) => bo.cmp(&ao).then_with(|| b.od.cmp(&a.od)),
        (Some(_), None) => Ordering::Less,
        (None, Some(_)) => Ordering::Greater,
        (None, None) => b.od.cmp(&a.od),
    });

    let znajomi: Vec<Value> = wiersze.iter().map(|w| opis_znajomego(&app.krypto, w)).collect();
    let zaproszenie = zapewnij_zaproszenie(app, &db, &u.id)?;
    ok(json!({"ok": true, "znajomi": znajomi, "zaproszenie": zaproszenie}))
}

fn nowe_zaproszenie(app: &App, req: &Zadanie) -> Wynik {
    let db = app.db();
    let u = konta::zalogowany(&db, req)?;
    let kod = nowy_kod(&db)?;
    db.execute(
        "INSERT OR REPLACE INTO zaproszenia_znajomych (uzytkownik_id, kod, wygasa) VALUES (?, ?, ?)",
        params![u.id, kod, STALE_WYGASA],
    )?;
    let zaproszenie = zapewnij_zaproszenie(app, &db, &u.id)?;
    Ok(odp_json(201, &json!({"ok": true, "zaproszenie": zaproszenie})))
}

fn uniewaznij_zaproszenie(app: &App, req: &Zadanie) -> Wynik {
    let db = app.db();
    let u = konta::zalogowany(&db, req)?;
    db.execute("DELETE FROM zaproszenia_znajomych WHERE uzytkownik_id = ?", [&u.id])?;
    ok(json!({"ok": true}))
}

/// GET /api/v1/pub/z/:kod
fn podglad_zaproszenia(app: &App, req: &Zadanie, kod_surowy: &str) -> Wynik {
    if app.limit("pub_z", &req.ip(), 60, 60 * 1000) {
        return Err(Blad::new(429, "ZA_DUZO_PROB", "Zbyt wiele zapytań. Spróbuj za chwilę.").zamknij());
    }
    let kod = kod_surowy.to_uppercase();
    let db = app.db();
    let dane: Option<(Option<Vec<u8>>, Option<Vec<u8>>)> = if poprawny_kod(&kod) {
        db.query_row(
            "SELECT u.imie_szyfr, u.nazwisko_szyfr
             FROM zaproszenia_znajomych zz JOIN uzytkownicy u ON u.id = zz.uzytkownik_id
             WHERE zz.kod = ? AND u.zablokowany = 0",
            [&kod],
            |r| Ok((r.get(0)?, r.get(1)?)),
        )
        .optional()?
    } else {
        None
    };
    let Some((imie_szyfr, nazwisko_szyfr)) = dane else {
        return Err(Blad::new(410, "LINK_NIEAKTYWNY", "Zaproszenie jest nieaktywne."));
    };
    ok(json!({
        "ok": true,
        "imie": czlonkostwo::nazwa_skrocona(&app.krypto, imie_szyfr.as_deref(), nazwisko_szyfr.as_deref()),
    }))
}

/// Dodaje symetryczną znajomość; wołać wewnątrz transakcji.
pub fn dodaj_znajomosc(db: &Connection, uzytkownik_id: &str, druga_id: &str) -> Result<ZnajomyWiersz, Blad> {
    if druga_id == uzytkownik_id {
        return Err(Blad::dane("Nie możesz dodać samego siebie."));
    }
    let jest = db
        .query_row(
            "SELECT 1 FROM znajomi WHERE a_id = ? AND b_id = ?",
            [uzytkownik_id, druga_id],
            |_| Ok(()),
        )
        .optional()?;
    if jest.is_some() {
        return Err(Blad::new(409, "JUZ_DODANY", "Ta osoba jest już na Twojej liście znajomych."));
    }
    let ilu_a: i64 = db.query_row("SELECT COUNT(*) FROM znajomi WHERE a_id = ?", [uzytkownik_id], |r| r.get(0))?;
    let ilu_b: i64 = db.query_row("SELECT COUNT(*) FROM znajomi WHERE a_id = ?", [druga_id], |r| r.get(0))?;
    if ilu_a >= MAX_ZNAJOMYCH || ilu_b >= MAX_ZNAJOMYCH {
        return Err(Blad::dane(format!("Osiągnięto maksymalną liczbę znajomych ({MAX_ZNAJOMYCH}).")));
    }
    let teraz = teraz_ms();
    db.execute(
        "INSERT INTO znajomi (a_id, b_id, utworzono) VALUES (?, ?, ?)",
        params![uzytkownik_id, druga_id, teraz],
    )?;
    db.execute(
        "INSERT INTO znajomi (a_id, b_id, utworzono) VALUES (?, ?, ?)",
        params![druga_id, uzytkownik_id, teraz],
    )?;
    let znajomy = db.query_row(
        "SELECT z.b_id AS id, z.utworzono AS od, u.imie_szyfr, u.nazwisko_szyfr,
                (SELECT MAX(d.utworzono) FROM udostepnienia d WHERE d.uzytkownik_id = z.a_id AND d.dla_id = z.b_id) AS ostatnio
         FROM znajomi z JOIN uzytkownicy u ON u.id = z.b_id
         WHERE z.a_id = ? AND z.b_id = ?",
        [uzytkownik_id, druga_id],
        |r| {
            Ok(ZnajomyWiersz {
                id: r.get(0)?,
                od: r.get(1)?,
                imie_szyfr: r.get(2)?,
                nazwisko_szyfr: r.get(3)?,
                ostatnio: r.get(4)?,
            })
        },
    )?;
    Ok(znajomy)
}

async fn dodaj(app: &App, req: &mut Zadanie) -> Wynik {
    let u = konta::zalogowany(&app.db(), req)?;
    if app.limit("dodaj_znajomego", &req.ip(), 20, GODZINA) {
        return Err(Blad::new(429, "ZA_DUZO_PROB", "Zbyt wiele prób. Spróbuj ponownie za godzinę.").zamknij());
    }
    let d = req.json(65536).await?;
    let kod = d.get("kod").and_then(Value::as_str).unwrap_or("").trim().to_uppercase();
    if !poprawny_kod(&kod) {
        return Err(Blad::new(410, "LINK_NIEAKTYWNY", "Zaproszenie jest nieaktywne."));
    }

    let znajomy = {
        let db = app.db();
        transakcja::<_, Blad>(&db, || {
            let druga_id: Option<String> = db
                .query_row(
                    "SELECT zz.uzytkownik_id
                     FROM zaproszenia_znajomych zz JOIN uzytkownicy u ON u.id = zz.uzytkownik_id
                     WHERE zz.kod = ? AND u.zablokowany = 0",
                    [&kod],
                    |r| r.get(0),
                )
                .optional()?;
            let Some(druga_id) = druga_id else {
                return Err(Blad::new(410, "LINK_NIEAKTYWNY", "Zaproszenie jest nieaktywne."));
            };
            dodaj_znajomosc(&db, &u.id, &druga_id)
        })?
    };

    Ok(odp_json(201, &json!({"ok": true, "znajomy": opis_znajomego(&app.krypto, &znajomy)})))
}

fn usun_znajomego(app: &App, req: &Zadanie, id: &str) -> Wynik {
    let db = app.db();
    let u = konta::zalogowany(&db, req)?;
    let usunieto = transakcja::<_, Blad>(&db, || {
        let jest = db
            .query_row("SELECT 1 FROM znajomi WHERE a_id = ? AND b_id = ?", [u.id.as_str(), id], |_| Ok(()))
            .optional()?;
        if jest.is_none() {
            return Ok(false);
        }
        db.execute(
            "DELETE FROM znajomi WHERE (a_id = ? AND b_id = ?) OR (a_id = ? AND b_id = ?)",
            [u.id.as_str(), id, id, u.id.as_str()],
        )?;
        db.execute(
            "UPDATE udostepnienia SET uniewazniono = 1 WHERE (uzytkownik_id = ? AND dla_id = ?) OR (uzytkownik_id = ? AND dla_id = ?)",
            [u.id.as_str(), id, id, u.id.as_str()],
        )?;
        db.execute(
            "DELETE FROM zaproszenia_bezposrednie WHERE (od_id = ? AND do_id = ?) OR (od_id = ? AND do_id = ?)",
            [u.id.as_str(), id, id, u.id.as_str()],
        )?;
        Ok(true)
    })?;
    if !usunieto {
        return Err(Blad::new(404, "NIE_ZNALEZIONO", "Ta osoba nie jest Twoim znajomym."));
    }
    ok(json!({"ok": true}))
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
    if let Some(c) = REGEX_ZNAJOMY.captures(&sciezka) {
        return Some(if m == Method::DELETE {
            usun_znajomego(app, req, &c[1])
        } else {
            Err(Blad::metoda())
        });
    }

    Some(match sciezka.as_str() {
        "/api/v1/znajomi" if m == Method::GET => lista(app, req),
        "/api/v1/znajomi/zaproszenie" if m == Method::POST => nowe_zaproszenie(app, req),
        "/api/v1/znajomi/zaproszenie" if m == Method::DELETE => uniewaznij_zaproszenie(app, req),
        "/api/v1/znajomi/dodaj" if m == Method::POST => dodaj(app, req).await,
        "/api/v1/znajomi" | "/api/v1/znajomi/zaproszenie" | "/api/v1/znajomi/dodaj" => Err(Blad::metoda()),
        _ => return None,
    })
}
