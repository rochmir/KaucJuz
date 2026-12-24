//! Udostępnianie bonów linkiem (POST/GET/DELETE /api/v1/udostepnienia, publiczne /api/v1/pub/u/...).

use crate::app::App;
use crate::czlonkostwo;
use crate::db::{nastepna_wersja, transakcja};
use crate::konta;
use crate::krypto::{self, Krypto};
use crate::wspolne::*;
use hyper::Method;
use regex::Regex;
use rusqlite::{params, Connection, OptionalExtension, Row};
use serde_json::{json, Value};
use std::collections::{HashMap, HashSet};
use std::sync::{Arc, LazyLock};

static REGEX_UUID_V4: LazyLock<Regex> = LazyLock::new(|| {
    Regex::new(r"^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$").unwrap()
});
static REGEX_TOKEN: LazyLock<Regex> = LazyLock::new(|| Regex::new(r"^[A-Za-z0-9_-]{16,64}$").unwrap());

static REGEX_USUN_BON: LazyLock<Regex> = LazyLock::new(|| {
    Regex::new(r"^/api/v1/udostepnienia/([0-9a-fA-F-]{36})/bony/([0-9a-fA-F-]{36})$").unwrap()
});
static REGEX_USUN: LazyLock<Regex> =
    LazyLock::new(|| Regex::new(r"^/api/v1/udostepnienia/([0-9a-fA-F-]{36})$").unwrap());
static REGEX_PUB_UZYJ: LazyLock<Regex> = LazyLock::new(|| {
    Regex::new(r"^/api/v1/pub/u/([A-Za-z0-9_-]{16,64})/bony/([0-9a-fA-F-]{36})/uzyj$").unwrap()
});
static REGEX_PUB_U: LazyLock<Regex> =
    LazyLock::new(|| Regex::new(r"^/api/v1/pub/u/([A-Za-z0-9_-]{16,64})$").unwrap());

struct BonPelny {
    id: String,
    uzytkownik_id: String,
    siec: Option<String>,
    kwota_gr: Option<i64>,
    termin: Option<String>,
    data_wydania: Option<String>,
    kod_szyfr: Option<Vec<u8>>,
    typ_kodu_szyfr: Option<Vec<u8>>,
    adres_szyfr: Option<Vec<u8>>,
    uzyty: i64,
    uzyty_kiedy: Option<i64>,
    usuniety: i64,
    zrodlo_id: Option<String>,
    puszki: Option<i64>,
    butelki: Option<i64>,
    opakowania_inne: Option<i64>,
    tylko_placowka: Option<bool>,
}

impl BonPelny {
    fn z_wiersza(w: &Row) -> rusqlite::Result<BonPelny> {
        Ok(BonPelny {
            id: w.get("id")?,
            uzytkownik_id: w.get("uzytkownik_id")?,
            siec: w.get("siec")?,
            kwota_gr: w.get("kwota_gr")?,
            termin: w.get("termin")?,
            data_wydania: w.get("data_wydania")?,
            kod_szyfr: w.get("kod_szyfr")?,
            typ_kodu_szyfr: w.get("typ_kodu_szyfr")?,
            adres_szyfr: w.get("adres_szyfr")?,
            uzyty: w.get("uzyty")?,
            uzyty_kiedy: w.get("uzyty_kiedy")?,
            usuniety: w.get("usuniety")?,
            zrodlo_id: w.get("zrodlo_id")?,
            puszki: w.get("puszki")?,
            butelki: w.get("butelki")?,
            opakowania_inne: w.get("opakowania_inne")?,
            tylko_placowka: w.get("tylko_placowka")?,
        })
    }
}

fn pobierz_bon_pelny(db: &Connection, id: &str) -> rusqlite::Result<Option<BonPelny>> {
    db.query_row("SELECT * FROM bony WHERE id = ?", [id], BonPelny::z_wiersza)
        .optional()
}

fn opis_bonu_po_id(
    db: &Connection,
    krypto: &Krypto,
    id: &str,
    cache: &mut HashMap<String, String>,
) -> rusqlite::Result<Value> {
    db.query_row("SELECT * FROM bony WHERE id = ?", [id], |w| {
        czlonkostwo::opis_bonu(db, krypto, w, cache)
    })
}

/// { id, imie } albo null, gdy konta już nie ma
fn opis_osoby(db: &Connection, krypto: &Krypto, id: Option<&str>) -> rusqlite::Result<Value> {
    let Some(id) = id.filter(|s| !s.is_empty()) else {
        return Ok(Value::Null);
    };
    let w: Option<(Option<Vec<u8>>, Option<Vec<u8>>)> = db
        .query_row("SELECT imie_szyfr, nazwisko_szyfr FROM uzytkownicy WHERE id = ?", [id], |r| {
            Ok((r.get(0)?, r.get(1)?))
        })
        .optional()?;
    Ok(match w {
        Some((imie_szyfr, nazwisko_szyfr)) => json!({
            "id": id,
            "imie": czlonkostwo::nazwa_skrocona(krypto, imie_szyfr.as_deref(), nazwisko_szyfr.as_deref()),
        }),
        None => Value::Null,
    })
}

struct PubUdostepnienie {
    id: String,
    wygasa: i64,
    uniewazniono: i64,
    zablokowany: i64,
}

fn sprawdz_pub_udostepnienie(db: &Connection, token: &str) -> Result<PubUdostepnienie, Blad> {
    let token_skrot = krypto::skrot(token);
    let ud: Option<PubUdostepnienie> = db
        .query_row(
            "SELECT ud.id, ud.wygasa, ud.uniewazniono, u.zablokowany
             FROM udostepnienia ud
             JOIN uzytkownicy u ON u.id = ud.uzytkownik_id
             WHERE ud.token_skrot = ?",
            [&token_skrot],
            |r| {
                Ok(PubUdostepnienie {
                    id: r.get("id")?,
                    wygasa: r.get("wygasa")?,
                    uniewazniono: r.get("uniewazniono")?,
                    zablokowany: r.get("zablokowany")?,
                })
            },
        )
        .optional()?;
    match ud {
        Some(ud) if ud.uniewazniono == 0 && ud.wygasa >= teraz_ms() && ud.zablokowany == 0 => Ok(ud),
        _ => Err(Blad::new(410, "LINK_NIEAKTYWNY", "Link jest nieaktywny.")),
    }
}

// ---------- POST /api/v1/udostepnienia ----------
async fn utworz_udostepnienie(app: &App, req: &mut Zadanie) -> Wynik {
    let u = konta::zalogowany(&app.db(), req)?;
    let d = req.json(65536).await?;

    let Some(bony_raw) = d.get("bony").and_then(Value::as_array) else {
        return Err(Blad::dane("Pole \"bony\" musi być tablicą identyfikatorów."));
    };
    if bony_raw.is_empty() || bony_raw.len() > 20 {
        return Err(Blad::dane("Udostępnienie musi zawierać od 1 do 20 bonów."));
    }
    let Some(dni) = d.get("dni").and_then(calkowita).filter(|&n| (1..=30).contains(&n)) else {
        return Err(Blad::dane("Pole \"dni\" musi być liczbą całkowitą z zakresu 1–30."));
    };

    let db = app.db();

    let dla_id: Option<String> = match d.get("dla") {
        None | Some(Value::Null) => None,
        Some(Value::String(s)) if REGEX_UUID_V4.is_match(s) => {
            let jest_znajomym: Option<i64> = db
                .query_row("SELECT 1 FROM znajomi WHERE a_id = ? AND b_id = ?", [&u.id, s], |r| r.get(0))
                .optional()?;
            if jest_znajomym.is_none() {
                return Err(Blad::dane("Pole \"dla\" musi być identyfikatorem Twojego znajomego."));
            }
            Some(s.clone())
        }
        Some(_) => return Err(Blad::dane("Pole \"dla\" musi być identyfikatorem Twojego znajomego.")),
    };

    let mut unikalne_bony = HashSet::new();
    let mut bony = Vec::with_capacity(bony_raw.len());
    for (i, v) in bony_raw.iter().enumerate() {
        let Some(bon_id) = v.as_str().filter(|s| REGEX_UUID_V4.is_match(s)) else {
            return Err(Blad::dane(format!("Niepoprawny identyfikator bonu pod indeksem {i}.")));
        };
        if !unikalne_bony.insert(bon_id) {
            return Err(Blad::dane(format!("Zduplikowany identyfikator bonu pod indeksem {i}.")));
        }
        bony.push(bon_id.to_string());
    }

    for bon_id in &bony {
        let w: Option<String> = db
            .query_row(
                "SELECT id FROM bony WHERE id = ? AND uzytkownik_id = ? AND usuniety = 0",
                [bon_id, &u.id],
                |r| r.get(0),
            )
            .optional()?;
        if w.is_none() {
            return Err(Blad::dane(format!(
                "Bon \"{bon_id}\" nie istnieje, jest usunięty lub należy do innego konta."
            )));
        }
    }

    let id = uuid::Uuid::new_v4().to_string();
    let token = krypto::losowy_token(24);
    let token_skrot = krypto::skrot(&token);
    let token_szyfr = app.krypto.szyfruj(&token);
    let teraz = teraz_ms();
    let wygasa = teraz + dni * DOBA;

    transakcja::<_, Blad>(&db, || {
        db.execute(
            "INSERT INTO udostepnienia (id, uzytkownik_id, token_skrot, token_szyfr, utworzono, wygasa, uniewazniono, dla_id)
             VALUES (?, ?, ?, ?, ?, ?, 0, ?)",
            params![id, u.id, token_skrot, token_szyfr, teraz, wygasa, dla_id],
        )?;
        for bon_id in &bony {
            db.execute(
                "INSERT INTO udostepnienia_bony (udostepnienie_id, bon_id) VALUES (?, ?)",
                [&id, bon_id],
            )?;
        }
        Ok(())
    })?;

    let url = format!("{}/u/{token}", app.adres_publiczny);
    let dla = opis_osoby(&db, &app.krypto, dla_id.as_deref())?;
    Ok(odp_json(
        201,
        &json!({
            "ok": true,
            "udostepnienie": {
                "id": id,
                "url": url,
                "bony": bony,
                "utworzono": teraz,
                "wygasa": wygasa,
                "uniewazniono": false,
                "dla": dla,
            },
        }),
    ))
}

// ---------- POST /api/v1/udostepnienia/dodaj ----------
// Kopia powiązana: odbiorca dostaje własny bon, którego status „wykorzystany” jest wspólny z całą rodziną kopii.
async fn dodaj_kopie(app: &App, req: &mut Zadanie) -> Wynik {
    let u = konta::zalogowany(&app.db(), req)?;
    if app.limit("udostepnienia-dodaj", &req.ip(), 60, GODZINA) {
        return Err(Blad::new(429, "ZA_DUZO_PROB", "Zbyt wiele prób. Spróbuj ponownie później.").zamknij());
    }

    let d = req.json(65536).await?;
    let Some(token) = d.get("token").and_then(Value::as_str).filter(|s| REGEX_TOKEN.is_match(s)) else {
        return Err(Blad::dane("Pole \"token\" jest niepoprawne."));
    };
    let Some(bon_id) = d.get("bonId").and_then(Value::as_str).filter(|s| REGEX_UUID_V4.is_match(s)) else {
        return Err(Blad::dane("Pole \"bonId\" musi być poprawnym UUID v4."));
    };
    let Some(id) = d.get("id").and_then(Value::as_str).filter(|s| REGEX_UUID_V4.is_match(s)) else {
        return Err(Blad::dane("Pole \"id\" musi być poprawnym UUID v4 zapisanym małymi literami."));
    };
    let rodzinny = match d.get("rodzinny") {
        None => false,
        Some(Value::Bool(b)) => *b,
        Some(_) => return Err(Blad::dane("Pole \"rodzinny\" musi być wartością logiczną.")),
    };

    let db = app.db();
    let ud = sprawdz_pub_udostepnienie(&db, token)?;

    let w: Option<(i64, Option<String>)> = db
        .query_row(
            "SELECT b.usuniety, b.zrodlo_id
             FROM udostepnienia_bony ub
             JOIN bony b ON b.id = ub.bon_id
             WHERE ub.udostepnienie_id = ? AND b.id = ?",
            [&ud.id, bon_id],
            |r| Ok((r.get(0)?, r.get(1)?)),
        )
        .optional()?;
    let Some((w_usuniety, w_zrodlo_id)) = w.filter(|(usuniety, _)| *usuniety == 0) else {
        return Err(Blad::new(
            404,
            "NIE_ZNALEZIONO",
            "Bon nie istnieje w tym udostępnieniu lub został usunięty.",
        ));
    };
    let _ = w_usuniety;

    let bon_istnieje: Option<String> = db
        .query_row("SELECT uzytkownik_id FROM bony WHERE id = ?", [id], |r| r.get(0))
        .optional()?;
    if bon_istnieje.is_some() {
        // ponowienie po zgubionej odpowiedzi: ta sama kopia tego samego użytkownika -> zwróć ją
        let istniejacy = pobierz_bon_pelny(&db, id)?;
        let korzen_oryginalu = w_zrodlo_id.as_deref().filter(|s| !s.is_empty()).unwrap_or(bon_id);
        if let Some(istn) = istniejacy {
            if istn.uzytkownik_id == u.id
                && istn.usuniety == 0
                && istn.zrodlo_id.as_deref() == Some(korzen_oryginalu)
            {
                let mut cache = HashMap::new();
                let bon = opis_bonu_po_id(&db, &app.krypto, id, &mut cache)?;
                return Ok(odp_json(201, &json!({ "ok": true, "bon": bon })));
            }
        }
        return Err(Blad::dane("Bon o takim identyfikatorze już istnieje."));
    }

    enum WynikDodania {
        NieZnaleziono,
        JuzDodany,
        Limit(&'static str),
        Utworzono(Value),
    }

    let wynik = transakcja::<_, Blad>(&db, || {
        let Some(orig) = pobierz_bon_pelny(&db, bon_id)? else {
            return Ok(WynikDodania::NieZnaleziono);
        };
        if orig.usuniety == 1 {
            return Ok(WynikDodania::NieZnaleziono);
        }
        let korzen = orig
            .zrodlo_id
            .as_deref()
            .filter(|s| !s.is_empty())
            .unwrap_or(&orig.id);
        let moja_rodzina: Option<i64> = db
            .query_row(
                "SELECT 1 FROM bony WHERE uzytkownik_id = ? AND usuniety = 0 AND (id = ? OR zrodlo_id = ?) LIMIT 1",
                [&u.id, korzen, korzen],
                |r| r.get(0),
            )
            .optional()?;
        if moja_rodzina.is_some() {
            return Ok(WynikDodania::JuzDodany);
        }
        let liczba_aktywnych: i64 = db.query_row(
            "SELECT COUNT(*) FROM bony WHERE uzytkownik_id = ? AND usuniety = 0",
            [&u.id],
            |r| r.get(0),
        )?;
        if liczba_aktywnych + 1 > 500 {
            return Ok(WynikDodania::Limit("Przekroczono limit 500 bonów na konto."));
        }
        let liczba_wszystkich: i64 =
            db.query_row("SELECT COUNT(*) FROM bony WHERE uzytkownik_id = ?", [&u.id], |r| r.get(0))?;
        if liczba_wszystkich + 1 > 5000 {
            return Ok(WynikDodania::Limit("Przekroczono limit 5000 bonów na konto."));
        }

        let teraz = teraz_ms();
        let wersja = nastepna_wersja(&db)?;
        db.execute(
            "INSERT INTO bony (id, uzytkownik_id, siec, kwota_gr, termin, data_wydania, kod_szyfr, typ_kodu_szyfr, adres_szyfr,
                               uzyty, uzyty_kiedy, uzyty_przez_link, usuniety, zmieniono, utworzono, wersja, rodzinny, zrodlo_id,
                               puszki, butelki, opakowania_inne, tylko_placowka)
             VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 0, 0, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
            params![
                id,
                u.id,
                orig.siec,
                orig.kwota_gr,
                orig.termin,
                orig.data_wydania,
                orig.kod_szyfr,
                orig.typ_kodu_szyfr,
                orig.adres_szyfr,
                orig.uzyty,
                orig.uzyty_kiedy,
                teraz,
                teraz,
                wersja,
                i64::from(rodzinny),
                korzen,
                orig.puszki,
                orig.butelki,
                orig.opakowania_inne,
                orig.tylko_placowka,
            ],
        )?;
        let mut cache = HashMap::new();
        let bon = opis_bonu_po_id(&db, &app.krypto, id, &mut cache)?;
        Ok(WynikDodania::Utworzono(bon))
    })?;

    match wynik {
        WynikDodania::NieZnaleziono => Err(Blad::new(
            404,
            "NIE_ZNALEZIONO",
            "Bon nie istnieje w tym udostępnieniu lub został usunięty.",
        )),
        WynikDodania::JuzDodany => Err(Blad::new(409, "JUZ_DODANY", "Masz już ten bon w aplikacji.")),
        WynikDodania::Limit(tekst) => Err(Blad::dane(tekst)),
        WynikDodania::Utworzono(bon) => Ok(odp_json(201, &json!({ "ok": true, "bon": bon }))),
    }
}

// ---------- GET /api/v1/udostepnienia ----------
fn pobierz_udostepnienia(app: &App, req: &Zadanie) -> Wynik {
    let db = app.db();
    let u = konta::zalogowany(&db, req)?;

    let teraz = teraz_ms();
    let granica_30_dni = teraz - 30 * DOBA;

    let mut q = db.prepare(
        "SELECT id, token_szyfr, utworzono, wygasa, uniewazniono, dla_id
         FROM udostepnienia
         WHERE uzytkownik_id = ?
           AND (
             (uniewazniono = 0 AND wygasa >= ?)
             OR wygasa >= ?
             OR utworzono >= ?
           )
         ORDER BY utworzono DESC",
    )?;
    let wiersze = q
        .query_map(params![u.id, teraz, granica_30_dni, granica_30_dni], |r| {
            Ok((
                r.get::<_, String>("id")?,
                r.get::<_, Option<Vec<u8>>>("token_szyfr")?,
                r.get::<_, i64>("utworzono")?,
                r.get::<_, i64>("wygasa")?,
                r.get::<_, i64>("uniewazniono")?,
                r.get::<_, Option<String>>("dla_id")?,
            ))
        })?
        .collect::<rusqlite::Result<Vec<_>>>()?;

    let mut q_bony = db.prepare("SELECT bon_id FROM udostepnienia_bony WHERE udostepnienie_id = ?")?;
    let mut udostepnienia = Vec::with_capacity(wiersze.len());
    for (id, token_szyfr, utworzono, wygasa, uniewazniono, dla_id) in wiersze {
        let token = app.krypto.odszyfruj(token_szyfr.as_deref()).filter(|t| !t.is_empty());
        let url = token.map(|t| format!("{}/u/{t}", app.adres_publiczny));
        let bony = q_bony
            .query_map([&id], |r| r.get::<_, String>(0))?
            .collect::<rusqlite::Result<Vec<_>>>()?;
        let dla = opis_osoby(&db, &app.krypto, dla_id.as_deref())?;
        udostepnienia.push(json!({
            "id": id,
            "url": url,
            "bony": bony,
            "utworzono": utworzono,
            "wygasa": wygasa,
            "uniewazniono": uniewazniono == 1,
            "dla": dla,
        }));
    }

    ok(json!({ "ok": true, "udostepnienia": udostepnienia }))
}

// ---------- GET /api/v1/udostepnienia/odebrane ----------
// Aktywne udostępnienia skierowane do mnie od osób, które nadal są moimi znajomymi (bez kodów bonów).
fn pobierz_odebrane(app: &App, req: &Zadanie) -> Wynik {
    let db = app.db();
    let u = konta::zalogowany(&db, req)?;

    let mut q = db.prepare(
        "SELECT ud.id, ud.uzytkownik_id, ud.token_szyfr, ud.utworzono, ud.wygasa
         FROM udostepnienia ud
         JOIN znajomi z ON z.a_id = ud.dla_id AND z.b_id = ud.uzytkownik_id
         JOIN uzytkownicy u ON u.id = ud.uzytkownik_id
         WHERE ud.dla_id = ? AND ud.uniewazniono = 0 AND ud.wygasa >= ? AND u.zablokowany = 0
         ORDER BY ud.utworzono DESC",
    )?;
    let wiersze = q
        .query_map(params![u.id, teraz_ms()], |r| {
            Ok((
                r.get::<_, String>("id")?,
                r.get::<_, String>("uzytkownik_id")?,
                r.get::<_, Option<Vec<u8>>>("token_szyfr")?,
                r.get::<_, i64>("utworzono")?,
                r.get::<_, i64>("wygasa")?,
            ))
        })?
        .collect::<rusqlite::Result<Vec<_>>>()?;

    let mut q_bony = db.prepare(
        "SELECT b.id, b.siec, b.kwota_gr, b.termin, b.uzyty
         FROM udostepnienia_bony ub JOIN bony b ON b.id = ub.bon_id
         WHERE ub.udostepnienie_id = ? AND b.usuniety = 0
           AND NOT EXISTS (
             SELECT 1 FROM bony b2
             WHERE b2.uzytkownik_id = ? AND b2.usuniety = 0
               AND COALESCE(b2.zrodlo_id, b2.id) = COALESCE(b.zrodlo_id, b.id)
           )
         ORDER BY b.termin IS NULL, b.termin ASC, b.utworzono ASC",
    )?;

    let mut odebrane = Vec::new();
    for (id, uzytkownik_id, token_szyfr, utworzono, wygasa) in wiersze {
        let Some(token) = app.krypto.odszyfruj(token_szyfr.as_deref()).filter(|t| !t.is_empty()) else {
            continue;
        };
        let od = opis_osoby(&db, &app.krypto, Some(&uzytkownik_id))?;
        if od.is_null() {
            continue;
        }
        let bony = q_bony
            .query_map([&id, &u.id], |b| {
                Ok(json!({
                    "id": b.get::<_, String>("id")?,
                    "siec": b.get::<_, Option<String>>("siec")?,
                    "kwotaGr": b.get::<_, Option<i64>>("kwota_gr")?,
                    "termin": b.get::<_, Option<String>>("termin")?,
                    "uzyty": b.get::<_, i64>("uzyty")? == 1,
                }))
            })?
            .collect::<rusqlite::Result<Vec<_>>>()?;
        if bony.is_empty() {
            continue;
        }
        odebrane.push(json!({
            "id": id,
            "token": token,
            "od": od,
            "bony": bony,
            "utworzono": utworzono,
            "wygasa": wygasa,
        }));
    }

    ok(json!({ "ok": true, "odebrane": odebrane }))
}

// ---------- DELETE /api/v1/udostepnienia/:id ----------
fn usun_udostepnienie(app: &App, req: &Zadanie, id: &str) -> Wynik {
    let db = app.db();
    let u = konta::zalogowany(&db, req)?;

    let wlasciciel: Option<String> = db
        .query_row("SELECT uzytkownik_id FROM udostepnienia WHERE id = ?", [id], |r| r.get(0))
        .optional()?;
    if wlasciciel.as_deref() != Some(u.id.as_str()) {
        return Err(Blad::new(404, "NIE_ZNALEZIONO", "Nie znaleziono udostępnienia."));
    }

    db.execute("UPDATE udostepnienia SET uniewazniono = 1 WHERE id = ?", [id])?;
    ok(json!({ "ok": true }))
}

// ---------- DELETE /api/v1/udostepnienia/:id/bony/:bonId ----------
fn usun_bon_z_udostepnienia(app: &App, req: &Zadanie, id: &str, bon_id: &str) -> Wynik {
    let db = app.db();
    let u = konta::zalogowany(&db, req)?;

    let wynik = transakcja::<_, Blad>(&db, || {
        let w: Option<(String, i64)> = db
            .query_row(
                "SELECT uzytkownik_id, uniewazniono FROM udostepnienia WHERE id = ?",
                [id],
                |r| Ok((r.get(0)?, r.get(1)?)),
            )
            .optional()?;
        let Some((wlasciciel, w_uniewazniono)) = w.filter(|(uid, _)| uid == &u.id) else {
            return Ok(None);
        };
        let _ = wlasciciel;
        let changes = db.execute(
            "DELETE FROM udostepnienia_bony WHERE udostepnienie_id = ? AND bon_id = ?",
            [id, bon_id],
        )?;
        if changes == 0 {
            return Ok(None);
        }
        let pozostalo: i64 = db.query_row(
            "SELECT COUNT(*) FROM udostepnienia_bony ub JOIN bony b ON b.id = ub.bon_id
             WHERE ub.udostepnienie_id = ? AND b.usuniety = 0",
            [id],
            |r| r.get(0),
        )?;
        let uniewazniono = w_uniewazniono == 1 || pozostalo == 0;
        if w_uniewazniono == 0 && pozostalo == 0 {
            db.execute("UPDATE udostepnienia SET uniewazniono = 1 WHERE id = ?", [id])?;
        }
        Ok(Some(uniewazniono))
    })?;

    let Some(uniewazniono) = wynik else {
        return Err(Blad::new(404, "NIE_ZNALEZIONO", "Nie znaleziono bonu w tym udostępnieniu."));
    };
    ok(json!({ "ok": true, "uniewazniono": uniewazniono }))
}

// ---------- GET /api/v1/pub/u/:token ----------
fn pobierz_pub_u(app: &App, req: &Zadanie, token: &str) -> Wynik {
    if app.limit("udostepnienia-pub-u", &req.ip(), 120, 60 * 1000) {
        return Err(Blad::new(429, "ZA_DUZO_PROB", "Zbyt wiele zapytań. Spróbuj za chwilę.").zamknij());
    }

    let db = app.db();
    let ud = sprawdz_pub_udostepnienie(&db, token)?;

    let mut q = db.prepare(
        "SELECT b.id, b.siec, b.kwota_gr, b.termin, b.kod_szyfr, b.typ_kodu_szyfr, b.adres_szyfr,
                b.uzyty, b.uzyty_kiedy,
                COALESCE(b.tylko_placowka, s.tylko_placowka, 0) AS tylko_placowka,
                s.nazwa AS siec_nazwa, s.litera AS siec_litera, s.kolor AS siec_kolor
         FROM udostepnienia_bony ub
         JOIN bony b ON b.id = ub.bon_id
         LEFT JOIN sieci s ON s.id = b.siec
         WHERE ub.udostepnienie_id = ? AND b.usuniety = 0
         ORDER BY b.termin IS NULL, b.termin ASC, b.utworzono ASC",
    )?;
    let bony = q
        .query_map([&ud.id], |b| {
            let siec_id: Option<String> = b.get("siec")?;
            let siec = match siec_id.filter(|s| !s.is_empty()) {
                Some(id) => {
                    let nazwa = b
                        .get::<_, Option<String>>("siec_nazwa")?
                        .filter(|s| !s.is_empty())
                        .unwrap_or_else(|| id.clone());
                    let litera = b
                        .get::<_, Option<String>>("siec_litera")?
                        .filter(|s| !s.is_empty())
                        .unwrap_or_else(|| {
                            id.chars()
                                .next()
                                .map(|c| c.to_uppercase().to_string())
                                .unwrap_or_default()
                        });
                    let kolor = b
                        .get::<_, Option<String>>("siec_kolor")?
                        .filter(|s| !s.is_empty())
                        .unwrap_or_else(|| "#587066".to_string());
                    json!({
                        "id": id,
                        "nazwa": nazwa,
                        "litera": litera,
                        "kolor": kolor,
                    })
                }
                None => Value::Null,
            };
            Ok(json!({
                "id": b.get::<_, String>("id")?,
                "siec": siec,
                "kwotaGr": b.get::<_, Option<i64>>("kwota_gr")?,
                "termin": b.get::<_, Option<String>>("termin")?,
                "kod": app.krypto.odszyfruj(b.get::<_, Option<Vec<u8>>>("kod_szyfr")?.as_deref()),
                "typKodu": app.krypto.odszyfruj(b.get::<_, Option<Vec<u8>>>("typ_kodu_szyfr")?.as_deref()),
                "adres": app.krypto.odszyfruj(b.get::<_, Option<Vec<u8>>>("adres_szyfr")?.as_deref()),
                "tylkoPlacowka": b.get::<_, bool>("tylko_placowka")?,
                "uzyty": b.get::<_, i64>("uzyty")? == 1,
                "uzytyKiedy": b.get::<_, Option<i64>>("uzyty_kiedy")?,
            }))
        })?
        .collect::<rusqlite::Result<Vec<_>>>()?;

    ok(json!({
        "ok": true,
        "wygasa": ud.wygasa,
        "bony": bony,
    }))
}

// ---------- POST /api/v1/pub/u/:token/bony/:id/uzyj ----------
fn uzyj_bonu_przez_link(app: &App, req: &Zadanie, token: &str, bon_id: &str) -> Wynik {
    if app.limit("udostepnienia-pub-uzyj", &req.ip(), 30, 60 * 1000) {
        return Err(Blad::new(429, "ZA_DUZO_PROB", "Zbyt wiele prób. Spróbuj za chwilę.").zamknij());
    }

    let db = app.db();
    let ud = sprawdz_pub_udostepnienie(&db, token)?;

    let bon_wiersz: Option<(i64, Option<i64>, i64)> = db
        .query_row(
            "SELECT b.uzyty, b.uzyty_kiedy, b.usuniety
             FROM udostepnienia_bony ub
             JOIN bony b ON b.id = ub.bon_id
             WHERE ub.udostepnienie_id = ? AND b.id = ?",
            [&ud.id, bon_id],
            |r| Ok((r.get(0)?, r.get(1)?, r.get(2)?)),
        )
        .optional()?;
    let Some((w_uzyty, w_uzyty_kiedy, w_usuniety)) = bon_wiersz.filter(|(_, _, us)| *us == 0) else {
        return Err(Blad::new(
            404,
            "NIE_ZNALEZIONO",
            "Bon nie istnieje w tym udostępnieniu lub został usunięty.",
        ));
    };
    let _ = w_usuniety;

    if w_uzyty == 1 {
        return ok(json!({
            "ok": true,
            "uzyty": true,
            "uzytyKiedy": w_uzyty_kiedy,
            "juzByl": true,
        }));
    }

    let teraz = teraz_ms();
    let wynik = transakcja::<_, Blad>(&db, || {
        let aktualny: Option<(i64, Option<i64>)> = db
            .query_row("SELECT uzyty, uzyty_kiedy FROM bony WHERE id = ?", [bon_id], |r| {
                Ok((r.get(0)?, r.get(1)?))
            })
            .optional()?;
        if let Some((1, uzyty_kiedy)) = aktualny {
            return Ok(json!({
                "ok": true,
                "uzyty": true,
                "uzytyKiedy": uzyty_kiedy,
                "juzByl": true,
            }));
        }

        // cała rodzina kopii (oryginał + kopie powiązane) dostaje status „wykorzystany”
        czlonkostwo::propaguj_uzyty(&db, bon_id, teraz, Some(bon_id))?;

        Ok(json!({
            "ok": true,
            "uzyty": true,
            "uzytyKiedy": teraz,
            "juzByl": false,
        }))
    })?;

    ok(wynik)
}

pub async fn obsluz(app: &Arc<App>, req: &mut Zadanie) -> Option<Wynik> {
    let m = req.metoda.clone();
    let sciezka = req.sciezka.as_str();

    match sciezka {
        "/api/v1/udostepnienia" => {
            return Some(match m {
                Method::GET => pobierz_udostepnienia(app, req),
                Method::POST => utworz_udostepnienie(app, req).await,
                _ => Err(Blad::metoda()),
            });
        }
        "/api/v1/udostepnienia/odebrane" => {
            return Some(if m == Method::GET {
                pobierz_odebrane(app, req)
            } else {
                Err(Blad::metoda())
            });
        }
        "/api/v1/udostepnienia/dodaj" => {
            return Some(if m == Method::POST {
                dodaj_kopie(app, req).await
            } else {
                Err(Blad::metoda())
            });
        }
        _ => {}
    }

    if let Some(c) = REGEX_USUN_BON.captures(sciezka) {
        return Some(if m == Method::DELETE {
            usun_bon_z_udostepnienia(app, req, &c[1], &c[2])
        } else {
            Err(Blad::metoda())
        });
    }

    if let Some(c) = REGEX_USUN.captures(sciezka) {
        return Some(if m == Method::DELETE {
            usun_udostepnienie(app, req, &c[1])
        } else {
            Err(Blad::metoda())
        });
    }

    if let Some(c) = REGEX_PUB_UZYJ.captures(sciezka) {
        return Some(if m == Method::POST {
            uzyj_bonu_przez_link(app, req, &c[1], &c[2])
        } else {
            Err(Blad::metoda())
        });
    }

    if let Some(c) = REGEX_PUB_U.captures(sciezka) {
        return Some(if m == Method::GET {
            pobierz_pub_u(app, req, &c[1])
        } else {
            Err(Blad::metoda())
        });
    }

    None
}
