//! Zgłoszenia od użytkowników: POST/GET /api/v1/zgloszenia i POST /api/v1/zgloszenia/:id/zalaczniki.

use crate::app::App;
use crate::db::transakcja;
use crate::wspolne::*;
use crate::{konta, zalaczniki};
use hyper::Method;
use rusqlite::{params, Connection, OptionalExtension};
use serde_json::{json, Value};
use std::sync::Arc;

const MAX_TRESC: usize = 2000;
const LIMIT_NA_DOBE: i64 = 10;
const LIMIT_ZALACZNIKOW_GODZINA: usize = 30;

fn za_duzy_plik() -> Blad {
    Blad::new(413, "ZA_DUZY_PLIK", "Plik jest za duży (maksymalnie 10 MB).")
}
fn brak_miejsca() -> Blad {
    Blad::new(507, "BLAD_SERWERA", "Brak miejsca na serwerze. Spróbuj później.")
}
fn zla_sygnatura() -> Blad {
    Blad::dane("Niepoprawny format lub sygnatura pliku.")
}

fn poprawna_wersja(s: &str) -> bool {
    (1..=20).contains(&s.len()) && s.bytes().all(|c| c.is_ascii_alphanumeric() || b"._+-".contains(&c))
}

async fn utworz(app: &App, req: &mut Zadanie) -> Wynik {
    let u = konta::zalogowany(&app.db(), req)?;
    let d = req.json(65536).await?;
    let typ = match d.get("typ").and_then(Value::as_str) {
        Some(t @ ("blad" | "pomysl" | "inne")) => t,
        _ => return Err(Blad::dane("Pole \"typ\" musi mieć wartość blad, pomysl lub inne.")),
    };
    let tresc = d.get("tresc").and_then(Value::as_str).unwrap_or("").trim();
    if tresc.is_empty() || tresc.chars().count() > MAX_TRESC {
        return Err(Blad::dane(format!("Treść musi mieć od 1 do {MAX_TRESC} znaków.")));
    }
    let wersja_app: Option<&str> = match d.get("wersjaApp") {
        None | Some(Value::Null) => None,
        Some(v) => match v.as_str().filter(|s| poprawna_wersja(s)) {
            Some(s) => Some(s),
            None => return Err(Blad::dane("Pole \"wersjaApp\" jest niepoprawne.")),
        },
    };
    let teraz = teraz_ms();
    let db = app.db();
    let ile: i64 = db.query_row(
        "SELECT COUNT(*) AS n FROM zgloszenia WHERE uzytkownik_id = ? AND utworzono > ?",
        params![u.id, teraz - DOBA],
        |r| r.get(0),
    )?;
    if ile >= LIMIT_NA_DOBE {
        return Err(Blad::new(429, "ZA_DUZO_PROB", "Wysłano już dziś dużo zgłoszeń. Spróbuj ponownie jutro."));
    }
    let id = uuid::Uuid::new_v4().to_string();
    db.execute(
        "INSERT INTO zgloszenia (id, uzytkownik_id, typ, tresc_szyfr, wersja_app, status, utworzono, zmieniono)
         VALUES (?, ?, ?, ?, ?, 'nowe', ?, ?)",
        params![id, u.id, typ, app.krypto.szyfruj(tresc), wersja_app, teraz, teraz],
    )?;
    Ok(odp_json(
        201,
        &json!({
            "ok": true,
            "zgloszenie": {"id": id, "typ": typ, "tresc": tresc, "status": "nowe", "odpowiedz": null, "utworzono": teraz, "zmieniono": teraz},
        }),
    ))
}

fn lista(app: &App, req: &Zadanie) -> Wynik {
    let db = app.db();
    let u = konta::zalogowany(&db, req)?;
    let mut q = db.prepare(
        "SELECT id, typ, tresc_szyfr, status, odpowiedz_szyfr, utworzono, zmieniono
         FROM zgloszenia WHERE uzytkownik_id = ? ORDER BY utworzono DESC, id ASC LIMIT 50",
    )?;
    let zgloszenia = q
        .query_map([&u.id], |w| {
            let tresc: Option<Vec<u8>> = w.get(2)?;
            let odpowiedz: Option<Vec<u8>> = w.get(4)?;
            Ok(json!({
                "id": w.get::<_, String>(0)?,
                "typ": w.get::<_, String>(1)?,
                "tresc": app.krypto.odszyfruj(tresc.as_deref()).unwrap_or_default(),
                "status": w.get::<_, String>(3)?,
                "odpowiedz": app.krypto.odszyfruj(odpowiedz.as_deref()),
                "utworzono": w.get::<_, i64>(5)?,
                "zmieniono": w.get::<_, i64>(6)?,
            }))
        })?
        .collect::<rusqlite::Result<Vec<Value>>>()?;
    ok(json!({"ok": true, "zgloszenia": zgloszenia}))
}

/// zgłoszenie istnieje, należy do użytkownika i jest otwarte
fn sprawdz_zgloszenie(db: &Connection, id: &str, uzytkownik_id: &str) -> Result<(), Blad> {
    let zg: Option<(Option<String>, String)> = db
        .query_row("SELECT uzytkownik_id, status FROM zgloszenia WHERE id = ?", [id], |r| Ok((r.get(0)?, r.get(1)?)))
        .optional()?;
    match zg {
        Some((Some(wlasciciel), status)) if wlasciciel == uzytkownik_id => {
            if status == "nowe" || status == "przyjete" {
                Ok(())
            } else {
                Err(Blad::dane("Do zamkniętego zgłoszenia nie można dodać załącznika."))
            }
        }
        _ => Err(Blad::new(404, "NIE_ZNALEZIONO", "Nie znaleziono zgłoszenia.")),
    }
}

fn sprawdz_liczbe(db: &Connection, id: &str) -> Result<(), Blad> {
    let ile: i64 =
        db.query_row("SELECT COUNT(*) AS n FROM zgloszenia_zalaczniki WHERE zgloszenie_id = ?", [id], |r| r.get(0))?;
    if ile >= zalaczniki::MAX_ZALACZNIKOW {
        return Err(Blad::dane(format!(
            "Maksymalna liczba załączników na zgłoszenie to {}.",
            zalaczniki::MAX_ZALACZNIKOW
        )));
    }
    Ok(())
}

async fn czytaj_surowe_cialo(req: &mut Zadanie, typ: &str) -> Result<Vec<u8>, Blad> {
    let mut bufor: Vec<u8> = Vec::new();
    let mut poczatek: Vec<u8> = Vec::new();
    loop {
        let kawalek = match req.kawalek().await {
            Err(()) => return Err(Blad::dane("Przerwano wysyłanie pliku.")),
            Ok(None) => break,
            Ok(Some(k)) => k,
        };
        if bufor.len() + kawalek.len() > zalaczniki::MAX_ROZMIAR_ZALACZNIKA {
            return Err(za_duzy_plik());
        }
        if poczatek.len() < 12 {
            let ile = (12 - poczatek.len()).min(kawalek.len());
            poczatek.extend_from_slice(&kawalek[..ile]);
            if zalaczniki::sprawdz_poczatek(typ, &poczatek) == Some(false) {
                return Err(zla_sygnatura());
            }
        }
        bufor.extend_from_slice(&kawalek);
    }
    if bufor.is_empty() {
        return Err(Blad::dane("Plik nie może być pusty."));
    }
    if !zalaczniki::sprawdz_sygnature(typ, &bufor) {
        return Err(zla_sygnatura());
    }
    Ok(bufor)
}

/// sprawdzenia i odczyt treści przed zapisem pliku; zwraca (id użytkownika, typ, treść)
async fn przyjmij_plik(app: &App, req: &mut Zadanie, id_zgloszenia: &str) -> Result<(String, String, Vec<u8>), Blad> {
    let u = konta::zalogowany(&app.db(), req)?;
    if app.limit("zalaczniki", &u.id, LIMIT_ZALACZNIKOW_GODZINA, GODZINA) {
        return Err(Blad::new(429, "ZA_DUZO_PROB", "Wysłano już dużo załączników. Spróbuj ponownie za godzinę."));
    }
    sprawdz_zgloszenie(&app.db(), id_zgloszenia, &u.id)?;
    let typ = req.typ_tresci();
    if zalaczniki::rozszerzenie(&typ).is_none() {
        return Err(Blad::dane("Dozwolone typy to: image/jpeg, image/png, image/webp, video/mp4."));
    }
    sprawdz_liczbe(&app.db(), id_zgloszenia)?;
    let deklarowane = req.dlugosc_tresci();
    if deklarowane.is_some_and(|d| d > zalaczniki::MAX_ROZMIAR_ZALACZNIKA as u64) {
        return Err(za_duzy_plik());
    }
    if !app.ma_miejsce(deklarowane.unwrap_or(0) + zalaczniki::SZYFR_NARZUT) {
        return Err(brak_miejsca());
    }
    let bufor = czytaj_surowe_cialo(req, &typ).await?;
    if !app.ma_miejsce(bufor.len() as u64 + zalaczniki::SZYFR_NARZUT) {
        return Err(brak_miejsca());
    }
    Ok((u.id, typ, bufor))
}

async fn dodaj_zalacznik(app: &App, req: &mut Zadanie, id_zgloszenia: &str) -> Wynik {
    let (uzytkownik_id, typ, bufor) = match przyjmij_plik(app, req, id_zgloszenia).await {
        Ok(w) => w,
        Err(e) => {
            // odczytujemy resztę treści, żeby klient dostał odpowiedź z błędem
            req.oproznij().await;
            return Err(e);
        }
    };
    let rozmiar_zaszyfrowany = bufor.len() as u64 + zalaczniki::SZYFR_NARZUT;
    app.dodaj_bajty(rozmiar_zaszyfrowany);
    let zapisany = match zalaczniki::zapisz_plik(app, &bufor).await {
        Ok(z) => z,
        Err(e) => {
            app.odejmij_bajty(rozmiar_zaszyfrowany);
            return Err(e.into());
        }
    };
    let wynik = {
        let db = app.db();
        transakcja::<_, Blad>(&db, || {
            sprawdz_zgloszenie(&db, id_zgloszenia, &uzytkownik_id)?;
            sprawdz_liczbe(&db, id_zgloszenia)?;
            db.execute(
                "INSERT INTO zgloszenia_zalaczniki (id, zgloszenie_id, plik, typ, rozmiar, utworzono)
                 VALUES (?, ?, ?, ?, ?, ?)",
                params![zapisany.id, id_zgloszenia, zapisany.plik, typ, bufor.len() as i64, teraz_ms()],
            )?;
            Ok(())
        })
    };
    if let Err(e) = wynik {
        // usunięcie pliku odejmuje też jego bajty od licznika
        zalaczniki::usun_pliki_z_dysku(app, std::slice::from_ref(&zapisany.plik)).await;
        return Err(e);
    }
    Ok(odp_json(201, &json!({"ok": true, "id": zapisany.id})))
}

/// id z /api/v1/zgloszenia/:id/zalaczniki
fn id_ze_sciezki(sciezka: &str) -> Option<&str> {
    let id = sciezka.strip_prefix("/api/v1/zgloszenia/")?.strip_suffix("/zalaczniki")?;
    ((1..=64).contains(&id.len()) && id.bytes().all(|c| c.is_ascii_alphanumeric() || c == b'_' || c == b'-')).then_some(id)
}

pub async fn obsluz(app: &Arc<App>, req: &mut Zadanie) -> Option<Wynik> {
    if req.sciezka == "/api/v1/zgloszenia" {
        return Some(if req.metoda == Method::POST {
            utworz(app, req).await
        } else if req.metoda == Method::GET {
            lista(app, req)
        } else {
            Err(Blad::metoda())
        });
    }
    let id = id_ze_sciezki(&req.sciezka)?.to_string();
    Some(if req.metoda == Method::POST { dodaj_zalacznik(app, req, &id).await } else { Err(Blad::metoda()) })
}
