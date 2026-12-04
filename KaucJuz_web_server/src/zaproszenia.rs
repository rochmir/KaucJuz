//! Zaproszenia bezpośrednie w aplikacji: /api/v1/zaproszenia/*.
//! Typy: grupa (admin grupy zaprasza znajomego) i znajomy (członek grupy zaprasza innego członka tej grupy).

use crate::app::App;
use crate::db::transakcja;
use crate::wspolne::*;
use crate::{czlonkostwo, grupy, konta, znajomi};
use hyper::Method;
use regex::Regex;
use rusqlite::{params, Connection, OptionalExtension};
use serde_json::{json, Value};
use std::sync::{Arc, LazyLock};

const WAZNOSC_ZAPROSZENIA: i64 = 7 * DOBA;
const MAX_CZLONKOW: i64 = 8;
const MAX_ZNAJOMYCH: i64 = 50;
const MAX_WYSLANYCH: i64 = 50;

static REGEX_UUID_V4: LazyLock<Regex> =
    LazyLock::new(|| Regex::new(r"^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$").unwrap());
static REGEX_PRZYJMIJ: LazyLock<Regex> =
    LazyLock::new(|| Regex::new(r"^/api/v1/zaproszenia/([0-9a-fA-F-]{36})/przyjmij$").unwrap());
static REGEX_USUN: LazyLock<Regex> =
    LazyLock::new(|| Regex::new(r"^/api/v1/zaproszenia/([0-9a-fA-F-]{36})$").unwrap());

const WARUNEK_WYKONALNE: &str = "
  z.wygasa > ?
  AND u_od.zablokowany = 0 AND u_do.zablokowany = 0
  AND (
    (z.typ = 'grupa'
     AND g.id IS NOT NULL
     AND g.admin_id = z.od_id
     AND u_od.grupa_id = z.grupa_id
     AND (u_do.grupa_id IS NULL OR u_do.grupa_id != z.grupa_id)
     AND EXISTS (SELECT 1 FROM znajomi zn WHERE zn.a_id = z.od_id AND zn.b_id = z.do_id))
    OR
    (z.typ = 'znajomy'
     AND u_od.grupa_id IS NOT NULL
     AND u_od.grupa_id = u_do.grupa_id
     AND NOT EXISTS (SELECT 1 FROM znajomi zn WHERE zn.a_id = z.od_id AND zn.b_id = z.do_id))
  )
";

struct UzytkownikDane {
    grupa_id: Option<String>,
    zablokowany: i64,
}

struct ZaproszenieWiersz {
    id: String,
    typ: String,
    od_id: String,
    do_id: String,
    grupa_id: Option<String>,
    wygasa: i64,
}

fn pobierz_uzytkownika(db: &Connection, id: &str) -> rusqlite::Result<Option<UzytkownikDane>> {
    db.query_row(
        "SELECT grupa_id, zablokowany FROM uzytkownicy WHERE id = ?",
        [id],
        |r| {
            Ok(UzytkownikDane {
                grupa_id: r.get(0)?,
                zablokowany: r.get(1)?,
            })
        },
    )
    .optional()
}

fn pobierz_admina_grupy(db: &Connection, id: &str) -> rusqlite::Result<Option<String>> {
    db.query_row("SELECT admin_id FROM grupy WHERE id = ?", [id], |r| r.get(0)).optional()
}

fn jest_znajomym(db: &Connection, a_id: &str, b_id: &str) -> rusqlite::Result<bool> {
    Ok(db
        .query_row("SELECT 1 FROM znajomi WHERE a_id = ? AND b_id = ?", [a_id, b_id], |_| Ok(()))
        .optional()?
        .is_some())
}

fn lista(app: &App, req: &Zadanie) -> Wynik {
    let db = app.db();
    let u = konta::zalogowany(&db, req)?;
    let teraz = teraz_ms();

    let sql_odebrane = format!(
        "SELECT z.id, z.typ, z.od_id, z.utworzono,
                u_od.imie_szyfr, u_od.nazwisko_szyfr,
                g.nazwa_szyfr AS grupa_nazwa_szyfr
         FROM zaproszenia_bezposrednie z
         JOIN uzytkownicy u_od ON u_od.id = z.od_id
         JOIN uzytkownicy u_do ON u_do.id = z.do_id
         LEFT JOIN grupy g ON g.id = z.grupa_id
         WHERE z.do_id = ? AND {WARUNEK_WYKONALNE}
         ORDER BY z.utworzono DESC, z.id ASC"
    );
    let mut q_odebrane = db.prepare(&sql_odebrane)?;
    let odebrane = q_odebrane
        .query_map(params![u.id, teraz], |r| {
            let id: String = r.get(0)?;
            let typ: String = r.get(1)?;
            let od_id: String = r.get(2)?;
            let utworzono: i64 = r.get(3)?;
            let imie_szyfr: Option<Vec<u8>> = r.get(4)?;
            let nazwisko_szyfr: Option<Vec<u8>> = r.get(5)?;
            let grupa_nazwa_szyfr: Option<Vec<u8>> = r.get(6)?;
            let grupa = if typ == "grupa" {
                Value::String(app.krypto.odszyfruj(grupa_nazwa_szyfr.as_deref()).unwrap_or_default())
            } else {
                Value::Null
            };
            Ok(json!({
                "id": id,
                "typ": typ,
                "od": {
                    "id": od_id,
                    "imie": czlonkostwo::nazwa_skrocona(&app.krypto, imie_szyfr.as_deref(), nazwisko_szyfr.as_deref()),
                },
                "grupa": grupa,
                "utworzono": utworzono,
            }))
        })?
        .collect::<rusqlite::Result<Vec<Value>>>()?;

    let sql_wyslane = format!(
        "SELECT z.id, z.typ, z.do_id
         FROM zaproszenia_bezposrednie z
         JOIN uzytkownicy u_od ON u_od.id = z.od_id
         JOIN uzytkownicy u_do ON u_do.id = z.do_id
         LEFT JOIN grupy g ON g.id = z.grupa_id
         WHERE z.od_id = ? AND {WARUNEK_WYKONALNE}
         ORDER BY z.utworzono DESC, z.id ASC"
    );
    let mut q_wyslane = db.prepare(&sql_wyslane)?;
    let wyslane = q_wyslane
        .query_map(params![u.id, teraz], |r| {
            Ok(json!({
                "id": r.get::<_, String>(0)?,
                "typ": r.get::<_, String>(1)?,
                "dla": r.get::<_, String>(2)?,
            }))
        })?
        .collect::<rusqlite::Result<Vec<Value>>>()?;

    ok(json!({"ok": true, "odebrane": odebrane, "wyslane": wyslane}))
}

async fn utworz(app: &App, req: &mut Zadanie) -> Wynik {
    let u = konta::zalogowany(&app.db(), req)?;
    if app.limit("wyslij_zaproszenie", &u.id, 30, GODZINA) {
        return Err(Blad::new(429, "ZA_DUZO_PROB", "Zbyt wiele prób. Spróbuj ponownie za godzinę.").zamknij());
    }

    let d = req.json(65536).await?;
    let typ = d.get("typ").and_then(Value::as_str).unwrap_or("");
    if typ != "grupa" && typ != "znajomy" {
        return Err(Blad::dane("Pole \"typ\" musi mieć wartość \"grupa\" albo \"znajomy\"."));
    }
    let Some(dla) = d
        .get("dla")
        .and_then(Value::as_str)
        .filter(|s| REGEX_UUID_V4.is_match(s) && *s != u.id)
    else {
        return Err(Blad::dane("Pole \"dla\" jest niepoprawne."));
    };

    let id = {
        let db = app.db();
        transakcja::<_, Blad>(&db, || {
            let teraz = teraz_ms();
            let adresat = pobierz_uzytkownika(&db, dla)?
                .filter(|a| a.zablokowany != 1)
                .ok_or_else(|| Blad::dane("Nie znaleziono adresata."))?;

            let nadawca = pobierz_uzytkownika(&db, &u.id)?;
            let grupa_id = nadawca
                .and_then(|n| n.grupa_id)
                .filter(|g| !g.is_empty())
                .ok_or_else(|| Blad::new(404, "NIE_ZNALEZIONO", "Nie należysz do żadnej grupy."))?;
            let admin_id = pobierz_admina_grupy(&db, &grupa_id)?
                .ok_or_else(|| Blad::new(404, "NIE_ZNALEZIONO", "Nie należysz do żadnej grupy."))?;

            if typ == "grupa" {
                if admin_id != u.id {
                    return Err(Blad::new(
                        403,
                        "BRAK_UPRAWNIEN",
                        "Tylko administrator grupy może zapraszać do grupy.",
                    ));
                }
                if !jest_znajomym(&db, &u.id, dla)? {
                    return Err(Blad::dane("Możesz zaprosić do grupy tylko swojego znajomego."));
                }
                if adresat.grupa_id.as_deref() == Some(grupa_id.as_str()) {
                    return Err(Blad::new(409, "JUZ_DODANY", "Ta osoba jest już w tej grupie."));
                }
                let ilu: i64 =
                    db.query_row("SELECT COUNT(*) FROM uzytkownicy WHERE grupa_id = ?", [&grupa_id], |r| r.get(0))?;
                if ilu >= MAX_CZLONKOW {
                    return Err(Blad::dane(format!(
                        "Grupa ma już maksymalną liczbę członków ({MAX_CZLONKOW})."
                    )));
                }
            } else {
                if adresat.grupa_id.as_deref() != Some(grupa_id.as_str()) {
                    return Err(Blad::dane("Możesz zaprosić tylko członka swojej grupy."));
                }
                if jest_znajomym(&db, &u.id, dla)? {
                    return Err(Blad::new(
                        409,
                        "JUZ_DODANY",
                        "Ta osoba jest już na Twojej liście znajomych.",
                    ));
                }
                let ilu_a: i64 = db.query_row("SELECT COUNT(*) FROM znajomi WHERE a_id = ?", [&u.id], |r| r.get(0))?;
                let ilu_b: i64 = db.query_row("SELECT COUNT(*) FROM znajomi WHERE a_id = ?", [dla], |r| r.get(0))?;
                if ilu_a >= MAX_ZNAJOMYCH || ilu_b >= MAX_ZNAJOMYCH {
                    return Err(Blad::dane(format!(
                        "Osiągnięto maksymalną liczbę znajomych ({MAX_ZNAJOMYCH})."
                    )));
                }
            }

            let istniejace: Option<(String, Option<String>, i64)> = db
                .query_row(
                    "SELECT id, grupa_id, wygasa FROM zaproszenia_bezposrednie WHERE typ = ? AND od_id = ? AND do_id = ?",
                    [typ, u.id.as_str(), dla],
                    |r| Ok((r.get(0)?, r.get(1)?, r.get(2)?)),
                )
                .optional()?;
            if let Some((ist_id, ist_grupa_id, ist_wygasa)) = istniejace {
                let nieaktualne = ist_wygasa <= teraz
                    || (typ == "grupa" && ist_grupa_id.as_deref() != Some(grupa_id.as_str()));
                if !nieaktualne {
                    return Err(Blad::new(
                        409,
                        "JUZ_DODANY",
                        "Takie zaproszenie już czeka na odpowiedź.",
                    ));
                }
                db.execute("DELETE FROM zaproszenia_bezposrednie WHERE id = ?", [&ist_id])?;
            }

            let ile_wyslanych: i64 = db.query_row(
                "SELECT COUNT(*) FROM zaproszenia_bezposrednie WHERE od_id = ? AND wygasa > ?",
                params![u.id, teraz],
                |r| r.get(0),
            )?;
            if ile_wyslanych >= MAX_WYSLANYCH {
                return Err(Blad::dane("Osiągnięto limit oczekujących zaproszeń."));
            }

            let id = uuid::Uuid::new_v4().to_string();
            let grupa_kol = (typ == "grupa").then_some(grupa_id.as_str());
            db.execute(
                "INSERT INTO zaproszenia_bezposrednie (id, typ, od_id, do_id, grupa_id, utworzono, wygasa)
                 VALUES (?, ?, ?, ?, ?, ?, ?)",
                params![id, typ, u.id, dla, grupa_kol, teraz, teraz + WAZNOSC_ZAPROSZENIA],
            )?;
            Ok(id)
        })?
    };

    Ok(odp_json(201, &json!({"ok": true, "id": id})))
}

fn przyjmij(app: &App, req: &Zadanie, id: &str) -> Wynik {
    let db = app.db();
    let u = konta::zalogowany(&db, req)?;
    let nieaktywne = || Blad::new(410, "LINK_NIEAKTYWNY", "Zaproszenie jest nieaktywne.");

    transakcja::<_, Blad>(&db, || {
        let teraz = teraz_ms();
        let z = db
            .query_row(
                "SELECT id, typ, od_id, do_id, grupa_id, wygasa FROM zaproszenia_bezposrednie WHERE id = ?",
                [id],
                |r| {
                    Ok(ZaproszenieWiersz {
                        id: r.get(0)?,
                        typ: r.get(1)?,
                        od_id: r.get(2)?,
                        do_id: r.get(3)?,
                        grupa_id: r.get(4)?,
                        wygasa: r.get(5)?,
                    })
                },
            )
            .optional()?
            .filter(|z| z.do_id == u.id && z.wygasa > teraz)
            .ok_or_else(nieaktywne)?;

        let nadawca = pobierz_uzytkownika(&db, &z.od_id)?
            .filter(|n| n.zablokowany != 1)
            .ok_or_else(nieaktywne)?;
        let adresat = pobierz_uzytkownika(&db, &u.id)?.ok_or_else(nieaktywne)?;

        if z.typ == "grupa" {
            let grupa_id = z.grupa_id.as_deref().filter(|g| !g.is_empty()).ok_or_else(nieaktywne)?;
            let admin_id = pobierz_admina_grupy(&db, grupa_id)?.ok_or_else(nieaktywne)?;
            if admin_id != z.od_id
                || nadawca.grupa_id.as_deref() != Some(grupa_id)
                || !jest_znajomym(&db, &z.od_id, &z.do_id)?
            {
                return Err(nieaktywne());
            }
            grupy::dolacz_uzytkownika(&db, &u.id, grupa_id, false)?;
            db.execute("DELETE FROM zaproszenia_bezposrednie WHERE id = ?", [&z.id])?;
            return Ok(());
        }

        let nadawca_grupa = nadawca.grupa_id.as_deref().filter(|g| !g.is_empty()).ok_or_else(nieaktywne)?;
        if adresat.grupa_id.as_deref() != Some(nadawca_grupa) {
            return Err(nieaktywne());
        }
        znajomi::dodaj_znajomosc(&db, &u.id, &z.od_id)?;
        db.execute(
            "DELETE FROM zaproszenia_bezposrednie WHERE typ = 'znajomy' AND ((od_id = ? AND do_id = ?) OR (od_id = ? AND do_id = ?))",
            [u.id.as_str(), z.od_id.as_str(), z.od_id.as_str(), u.id.as_str()],
        )?;
        Ok(())
    })?;

    ok(json!({"ok": true}))
}

fn usun(app: &App, req: &Zadanie, id: &str) -> Wynik {
    let db = app.db();
    let u = konta::zalogowany(&db, req)?;
    let z: Option<(String, String)> = db
        .query_row(
            "SELECT od_id, do_id FROM zaproszenia_bezposrednie WHERE id = ?",
            [id],
            |r| Ok((r.get(0)?, r.get(1)?)),
        )
        .optional()?;
    let Some(_) = z.filter(|(od_id, do_id)| od_id == &u.id || do_id == &u.id) else {
        return Err(Blad::new(404, "NIE_ZNALEZIONO", "Nie znaleziono zaproszenia."));
    };
    db.execute("DELETE FROM zaproszenia_bezposrednie WHERE id = ?", [id])?;
    ok(json!({"ok": true}))
}

pub async fn obsluz(app: &Arc<App>, req: &mut Zadanie) -> Option<Wynik> {
    let sciezka = req.sciezka.clone();
    let m = req.metoda.clone();

    if sciezka == "/api/v1/zaproszenia" {
        return Some(match m {
            Method::GET => lista(app, req),
            Method::POST => utworz(app, req).await,
            _ => Err(Blad::metoda()),
        });
    }
    if let Some(c) = REGEX_PRZYJMIJ.captures(&sciezka) {
        return Some(if m == Method::POST {
            przyjmij(app, req, &c[1])
        } else {
            Err(Blad::metoda())
        });
    }
    if let Some(c) = REGEX_USUN.captures(&sciezka) {
        return Some(if m == Method::DELETE {
            usun(app, req, &c[1])
        } else {
            Err(Blad::metoda())
        });
    }

    None
}

/// usuwa wygasłe zaproszenia (przy starcie i cyklicznie)
pub fn posprzataj(db: &rusqlite::Connection) {
    let _ = db.execute("DELETE FROM zaproszenia_bezposrednie WHERE wygasa <= ?", [crate::wspolne::teraz_ms()]);
}
