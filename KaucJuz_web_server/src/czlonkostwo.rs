//! Rdzeń współdzielony: opuszczanie grupy, widoczność bonów rodzinnych, propagacja „wykorzystany”
//! po rodzinie kopii. Funkcje piszące wołać wewnątrz transakcji (db::transakcja).
//!
//! Model widoczności (GET /bony): cudzy bon widać, gdy właściciel jest w tej samej grupie, bon jest rodzinny
//! i nieusunięty. Gdy przestaje być widoczny, zapisujemy bony_ukryte(bon_id, grupa_id, wersja) z NOWĄ wersją,
//! z czego powstają stuby {id, usuniety:true, wersja}.

use crate::db::nastepna_wersja;
use crate::krypto::Krypto;
use rusqlite::{params, Connection, OptionalExtension, Result, Row};
use serde_json::{json, Value};
use std::collections::HashMap;

/// Bon (widoczny dotąd dla grupy) przestaje być widoczny – ślad do stuba.
pub fn ukryj_bon_dla_grupy(db: &Connection, bon_id: &str, grupa_id: &str, wersja: i64) -> Result<()> {
    db.execute(
        "INSERT INTO bony_ukryte (bon_id, grupa_id, wersja) VALUES (?, ?, ?)
         ON CONFLICT(bon_id, grupa_id) DO UPDATE SET wersja = excluded.wersja",
        params![bon_id, grupa_id, wersja],
    )?;
    Ok(())
}

pub fn grupa_uzytkownika(db: &Connection, uzytkownik_id: &str) -> Result<Option<String>> {
    Ok(db
        .query_row("SELECT grupa_id FROM uzytkownicy WHERE id = ?", [uzytkownik_id], |r| r.get::<_, Option<String>>(0))
        .optional()?
        .flatten()
        .filter(|g| !g.is_empty()))
}

/// Wyjście z grupy (dobrowolne, wyrzucenie, usunięcie konta). Zwraca id opuszczonej grupy.
pub fn wyjdz_z_grupy(db: &Connection, uzytkownik_id: &str) -> Result<Option<String>> {
    let Some(grupa_id) = grupa_uzytkownika(db, uzytkownik_id)? else { return Ok(None) };
    let ile: i64 = db.query_row(
        "SELECT COUNT(*) FROM bony WHERE uzytkownik_id = ? AND rodzinny = 1 AND usuniety = 0",
        [uzytkownik_id],
        |r| r.get(0),
    )?;
    if ile > 0 {
        let wersja = nastepna_wersja(db)?;
        db.execute(
            "INSERT INTO bony_ukryte (bon_id, grupa_id, wersja)
             SELECT id, ?, ? FROM bony WHERE uzytkownik_id = ? AND rodzinny = 1 AND usuniety = 0
             ON CONFLICT(bon_id, grupa_id) DO UPDATE SET wersja = excluded.wersja",
            params![grupa_id, wersja, uzytkownik_id],
        )?;
    }
    db.execute("UPDATE uzytkownicy SET grupa_id = NULL, dolaczyl_do_grupy = NULL WHERE id = ?", [uzytkownik_id])?;
    db.execute(
        "DELETE FROM zaproszenia_bezposrednie WHERE typ = 'grupa' AND do_id = ? AND grupa_id = ?",
        [uzytkownik_id, grupa_id.as_str()],
    )?;
    let admin: Option<String> = db
        .query_row("SELECT admin_id FROM grupy WHERE id = ?", [&grupa_id], |r| r.get(0))
        .optional()?;
    if let Some(admin) = admin {
        let zostalo: i64 = db.query_row("SELECT COUNT(*) FROM uzytkownicy WHERE grupa_id = ?", [&grupa_id], |r| r.get(0))?;
        if zostalo == 0 {
            // kaskadowo kasuje bony_ukryte i zaproszenia_bezposrednie
            db.execute("DELETE FROM grupy WHERE id = ?", [&grupa_id])?;
        } else if admin == uzytkownik_id {
            let nowy: String = db.query_row(
                "SELECT id FROM uzytkownicy WHERE grupa_id = ? ORDER BY dolaczyl_do_grupy ASC, id ASC LIMIT 1",
                [&grupa_id],
                |r| r.get(0),
            )?;
            db.execute("UPDATE grupy SET admin_id = ? WHERE id = ?", [&nowy, &grupa_id])?;
            db.execute("DELETE FROM zaproszenia_bezposrednie WHERE typ = 'grupa' AND grupa_id = ?", [&grupa_id])?;
        }
    }
    Ok(Some(grupa_id))
}

/// id korzenia rodziny kopii i id bonów rodziny o danym stanie `uzyty`
fn rodzina(db: &Connection, bon_id: &str, uzyty: i64) -> Result<Vec<String>> {
    let korzen: Option<(String, Option<String>)> = db
        .query_row("SELECT id, zrodlo_id FROM bony WHERE id = ?", [bon_id], |r| Ok((r.get(0)?, r.get(1)?)))
        .optional()?;
    let Some((id, zrodlo)) = korzen else { return Ok(Vec::new()) };
    let korzen = zrodlo.filter(|z| !z.is_empty()).unwrap_or(id);
    let mut q = db.prepare_cached("SELECT id FROM bony WHERE (id = ? OR zrodlo_id = ?) AND usuniety = 0 AND uzyty = ?")?;
    let wynik = q.query_map(params![korzen, korzen, uzyty], |r| r.get(0))?.collect();
    wynik
}

/// Cała rodzina kopii dostaje uzyty=1. `przez_link_id` – bon oznaczony linkiem webowym.
/// Zwraca nową wersję albo None, gdy nic się nie zmieniło.
pub fn propaguj_uzyty(db: &Connection, bon_id: &str, uzyty_kiedy: i64, przez_link_id: Option<&str>) -> Result<Option<i64>> {
    let ids = rodzina(db, bon_id, 0)?;
    if ids.is_empty() {
        return Ok(None);
    }
    let wersja = nastepna_wersja(db)?;
    for id in ids {
        db.execute(
            "UPDATE bony SET uzyty = 1, uzyty_kiedy = ?, uzyty_przez_link = CASE WHEN id = ? THEN 1 ELSE uzyty_przez_link END, wersja = ? WHERE id = ?",
            params![uzyty_kiedy, przez_link_id, wersja, id],
        )?;
    }
    Ok(Some(wersja))
}

/// Cofnięcie „wykorzystany” w całej rodzinie kopii.
pub fn propaguj_przywrocenie(db: &Connection, bon_id: &str) -> Result<Option<i64>> {
    let ids = rodzina(db, bon_id, 1)?;
    if ids.is_empty() {
        return Ok(None);
    }
    let wersja = nastepna_wersja(db)?;
    for id in ids {
        db.execute(
            "UPDATE bony SET uzyty = 0, uzyty_kiedy = NULL, uzyty_przez_link = 0, wersja = ? WHERE id = ?",
            params![wersja, id],
        )?;
    }
    Ok(Some(wersja))
}

/// „Anna K.” z zaszyfrowanego profilu (bez profilu: „Użytkownik”)
pub fn nazwa_skrocona(krypto: &Krypto, imie_szyfr: Option<&[u8]>, nazwisko_szyfr: Option<&[u8]>) -> String {
    let Some(imie) = krypto.odszyfruj(imie_szyfr).filter(|i| !i.is_empty()) else { return "Użytkownik".into() };
    let nazwisko = krypto.odszyfruj(nazwisko_szyfr).unwrap_or_default();
    match nazwisko.trim().chars().next() {
        Some(litera) => format!("{imie} {}.", litera.to_uppercase()),
        None => imie,
    }
}

/// Serializer bonu do API. `w` = pełny wiersz tabeli bony (SELECT * / b.*).
/// `cache`: nazwy właścicieli na czas jednego żądania.
pub fn opis_bonu(db: &Connection, krypto: &Krypto, w: &Row, cache: &mut HashMap<String, String>) -> Result<Value> {
    let usuniety = w.get::<_, i64>("usuniety")? == 1;
    let wlasciciel: String = w.get("uzytkownik_id")?;
    if !cache.contains_key(&wlasciciel) {
        let imie = db
            .query_row("SELECT imie_szyfr, nazwisko_szyfr FROM uzytkownicy WHERE id = ?", [&wlasciciel], |r| {
                let (i, n): (Option<Vec<u8>>, Option<Vec<u8>>) = (r.get(0)?, r.get(1)?);
                Ok(nazwa_skrocona(krypto, i.as_deref(), n.as_deref()))
            })
            .optional()?
            .unwrap_or_else(|| "Użytkownik".into());
        cache.insert(wlasciciel.clone(), imie);
    }
    let tajne = |kolumna: &str| -> Result<Option<String>> {
        if usuniety {
            return Ok(None);
        }
        Ok(krypto.odszyfruj(w.get::<_, Option<Vec<u8>>>(kolumna)?.as_deref()))
    };
    Ok(json!({
        "id": w.get::<_, String>("id")?,
        "siec": w.get::<_, Option<String>>("siec")?,
        "kwotaGr": w.get::<_, Option<i64>>("kwota_gr")?,
        "termin": w.get::<_, Option<String>>("termin")?,
        "dataWydania": w.get::<_, Option<String>>("data_wydania")?,
        "kod": tajne("kod_szyfr")?,
        "typKodu": tajne("typ_kodu_szyfr")?,
        "adres": tajne("adres_szyfr")?,
        "puszki": w.get::<_, Option<i64>>("puszki")?,
        "butelki": w.get::<_, Option<i64>>("butelki")?,
        "opakowaniaInne": w.get::<_, Option<i64>>("opakowania_inne")?,
        "tylkoPlacowka": w.get::<_, Option<bool>>("tylko_placowka")?,
        "uzyty": w.get::<_, i64>("uzyty")? == 1,
        "uzytyKiedy": w.get::<_, Option<i64>>("uzyty_kiedy")?,
        "usuniety": usuniety,
        "zmieniono": w.get::<_, i64>("zmieniono")?,
        "wersja": w.get::<_, i64>("wersja")?,
        "rodzinny": w.get::<_, i64>("rodzinny")? == 1,
        "wlasciciel": { "id": wlasciciel, "imie": cache[&wlasciciel] },
        "zrodloId": w.get::<_, Option<String>>("zrodlo_id")?,
    }))
}
