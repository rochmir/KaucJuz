//! Synchronizacja bonów (GET /api/v1/bony, POST /api/v1/bony/sync).

use crate::app::App;
use crate::czlonkostwo;
use crate::db::{aktualna_wersja, nastepna_wersja, transakcja};
use crate::konta;
use crate::krypto::Krypto;
use crate::wspolne::*;
use hyper::Method;
use regex::Regex;
use rusqlite::{params, Connection, OptionalExtension, Row};
use serde_json::{json, Map, Value};
use std::collections::{HashMap, HashSet};
use std::sync::{Arc, LazyLock};

static REGEX_UUID_V4: LazyLock<Regex> = LazyLock::new(|| {
    Regex::new(r"^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$").unwrap()
});

const DOZWOLONE_TYPY_KODU: [&str; 8] = [
    "EAN_13",
    "EAN_8",
    "CODE_128",
    "CODE_39",
    "ITF",
    "QR_CODE",
    "DATA_MATRIX",
    "PDF_417",
];

struct BonWejscie {
    id: String,
    usuniety: bool,
    siec: Option<String>,
    kwota_gr: Option<i64>,
    termin: Option<String>,
    data_wydania: Option<String>,
    kod: Option<String>,
    typ_kodu: Option<String>,
    adres: Option<String>,
    uzyty: bool,
    uzyty_kiedy: Option<i64>,
    zmieniono: i64,
    rodzinny: Option<bool>,
    przywroc: Option<bool>,
    // None = brak klucza (bez zmiany), Some(None) = jawny null (wyczyść)
    puszki: Option<Option<i64>>,
    butelki: Option<Option<i64>>,
    opakowania_inne: Option<Option<i64>>,
    tylko_placowka: Option<Option<bool>>,
}

struct BonWiersz {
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
    uzyty_przez_link: i64,
    usuniety: i64,
    zmieniono: i64,
    rodzinny: i64,
    puszki: Option<i64>,
    butelki: Option<i64>,
    opakowania_inne: Option<i64>,
    tylko_placowka: Option<bool>,
}

impl BonWiersz {
    fn z_wiersza(w: &Row) -> rusqlite::Result<BonWiersz> {
        Ok(BonWiersz {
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
            uzyty_przez_link: w.get("uzyty_przez_link")?,
            usuniety: w.get("usuniety")?,
            zmieniono: w.get("zmieniono")?,
            rodzinny: w.get("rodzinny")?,
            puszki: w.get("puszki")?,
            butelki: w.get("butelki")?,
            opakowania_inne: w.get("opakowania_inne")?,
            tylko_placowka: w.get("tylko_placowka")?,
        })
    }
}

fn pobierz_bon_pelny(db: &Connection, id: &str) -> rusqlite::Result<Option<BonWiersz>> {
    db.query_row("SELECT * FROM bony WHERE id = ?", [id], BonWiersz::z_wiersza)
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

fn pole_opcjonalny_tekst(m: &Map<String, Value>, klucz: &str) -> Result<Option<String>, ()> {
    match m.get(klucz) {
        None | Some(Value::Null) => Ok(None),
        Some(Value::String(s)) => Ok(Some(s.clone())),
        Some(_) => Err(()),
    }
}

fn waliduj_bon(v: &Value, db: &Connection) -> Result<Result<BonWejscie, &'static str>, rusqlite::Error> {
    Ok(waliduj_bon_wew(v, db)?)
}

fn waliduj_bon_wew(v: &Value, db: &Connection) -> Result<Result<BonWejscie, &'static str>, rusqlite::Error> {
    let Some(b) = v.as_object() else {
        return Ok(Err("musi być obiektem JSON"));
    };
    let Some(id) = b.get("id").and_then(Value::as_str).filter(|s| REGEX_UUID_V4.is_match(s)) else {
        return Ok(Err("pole \"id\" musi być poprawnym UUID v4 zapisanym małymi literami"));
    };
    let Some(usuniety) = b.get("usuniety").and_then(Value::as_bool) else {
        return Ok(Err("pole \"usuniety\" musi być wartością logiczną (true/false)"));
    };

    let Ok(siec) = pole_opcjonalny_tekst(b, "siec") else {
        return Ok(Err("pole \"siec\" musi być tekstem lub null"));
    };
    if let Some(ref s) = siec {
        let istnieje: Option<i64> = db
            .query_row("SELECT 1 FROM sieci WHERE id = ?", [s], |r| r.get(0))
            .optional()?;
        if istnieje.is_none() {
            // Obsłużymy komunikat z nazwą sieci wyżej lub zwracając String – tutaj używamy funkcji z String.
            return Ok(Err("SIEĆ_NIE_ISTNIEJE"));
        }
    }

    let kwota_gr = match b.get("kwotaGr") {
        None | Some(Value::Null) => None,
        Some(w) => match calkowita(w).filter(|&n| (1..=50000).contains(&n)) {
            Some(n) => Some(n),
            None => return Ok(Err("pole \"kwotaGr\" musi być liczbą całkowitą z zakresu 1–50000 lub null")),
        },
    };

    let termin = match pole_opcjonalny_tekst(b, "termin") {
        Ok(Some(t)) if poprawna_data(&t) => Some(t),
        Ok(None) => None,
        _ => return Ok(Err("pole \"termin\" musi być poprawną datą kalendarzową w formacie RRRR-MM-DD lub null")),
    };

    let data_wydania = match pole_opcjonalny_tekst(b, "dataWydania") {
        Ok(Some(t)) if poprawna_data(&t) => Some(t),
        Ok(None) => None,
        _ => return Ok(Err("pole \"dataWydania\" musi być poprawną datą kalendarzową w formacie RRRR-MM-DD lub null")),
    };

    let kod = if usuniety {
        match pole_opcjonalny_tekst(b, "kod") {
            Ok(Some(k)) if dl(&k) <= 512 => Some(k),
            Ok(None) => None,
            _ => return Ok(Err("pole \"kod\" musi być tekstem o długości do 512 znaków lub null")),
        }
    } else {
        match b.get("kod").and_then(Value::as_str) {
            Some(k) if !k.trim().is_empty() && dl(k) <= 512 => Some(k.to_string()),
            _ => return Ok(Err("pole \"kod\" musi być niepustym tekstem o długości do 512 znaków")),
        }
    };

    let typ_kodu = match pole_opcjonalny_tekst(b, "typKodu") {
        Ok(Some(t)) if DOZWOLONE_TYPY_KODU.contains(&t.as_str()) => Some(t),
        Ok(None) => None,
        _ => return Ok(Err("pole \"typKodu\" ma nieobsługiwany typ kodu")),
    };

    let adres = match pole_opcjonalny_tekst(b, "adres") {
        Ok(Some(a)) if dl(&a) <= 200 => Some(a),
        Ok(None) => None,
        _ => return Ok(Err("pole \"adres\" musi być tekstem o długości do 200 znaków lub null")),
    };

    let Some(uzyty) = b.get("uzyty").and_then(Value::as_bool) else {
        return Ok(Err("pole \"uzyty\" musi być wartością logiczną (true/false)"));
    };

    let max_czas = teraz_ms() + DOBA;
    let uzyty_kiedy = match b.get("uzytyKiedy") {
        None | Some(Value::Null) => None,
        Some(w) => match calkowita(w).filter(|&n| n > 0 && n <= max_czas) {
            Some(n) => Some(n),
            None => {
                return Ok(Err(
                    "pole \"uzytyKiedy\" musi być bezpieczną dodatnią liczbą całkowitą nie większą niż czas serwera + 24 h lub null",
                ))
            }
        },
    };

    let Some(zmieniono) = b.get("zmieniono").and_then(calkowita).filter(|&n| n > 0 && n <= max_czas) else {
        return Ok(Err(
            "pole \"zmieniono\" musi być bezpieczną dodatnią liczbą całkowitą nie większą niż czas serwera + 24 h",
        ));
    };

    let rodzinny = match b.get("rodzinny") {
        None => None,
        Some(Value::Bool(r)) => Some(*r),
        Some(_) => return Ok(Err("pole \"rodzinny\" musi być wartością logiczną (true/false)")),
    };

    let przywroc = match b.get("przywroc") {
        None => None,
        Some(Value::Bool(p)) => Some(*p),
        Some(_) => return Ok(Err("pole \"przywroc\" musi być wartością logiczną (true/false)")),
    };

    let liczba_opakowan = |klucz: &str| match b.get(klucz) {
        None => Ok(None),
        Some(Value::Null) => Ok(Some(None)),
        Some(w) => calkowita(w).filter(|n| (0..=1000).contains(n)).map(|n| Some(Some(n))).ok_or(()),
    };
    let Ok(puszki) = liczba_opakowan("puszki") else {
        return Ok(Err("pole \"puszki\" musi być liczbą całkowitą z zakresu 0–1000 lub null"));
    };
    let Ok(butelki) = liczba_opakowan("butelki") else {
        return Ok(Err("pole \"butelki\" musi być liczbą całkowitą z zakresu 0–1000 lub null"));
    };
    let Ok(opakowania_inne) = liczba_opakowan("opakowaniaInne") else {
        return Ok(Err("pole \"opakowaniaInne\" musi być liczbą całkowitą z zakresu 0–1000 lub null"));
    };

    let tylko_placowka = match b.get("tylkoPlacowka") {
        None => None,
        Some(Value::Null) => Some(None),
        Some(Value::Bool(t)) => Some(Some(*t)),
        Some(_) => return Ok(Err("pole \"tylkoPlacowka\" musi być wartością logiczną (true/false) lub null")),
    };

    Ok(Ok(BonWejscie {
        id: id.to_string(),
        usuniety,
        siec,
        kwota_gr,
        termin,
        data_wydania,
        kod,
        typ_kodu,
        adres,
        uzyty,
        uzyty_kiedy,
        zmieniono,
        rodzinny,
        przywroc,
        puszki,
        butelki,
        opakowania_inne,
        tylko_placowka,
    }))
}

fn pobierz_bony(app: &App, req: &Zadanie) -> Wynik {
    let db = app.db();
    let u = konta::zalogowany(&db, req)?;

    let od: i64 = match req.param("od") {
        Some(od_raw) if !od_raw.is_empty() => {
            let trimmed = od_raw.trim();
            if trimmed.is_empty() {
                0
            } else {
                trimmed
                    .parse::<i64>()
                    .ok()
                    .filter(|&n| n >= 0)
                    .ok_or_else(|| Blad::dane("Parametr \"od\" musi być nieujemną liczbą całkowitą."))?
            }
        }
        _ => 0,
    };

    let mut cache = HashMap::new();
    let mut elementy: Vec<Value> = {
        let mut q = db.prepare("SELECT * FROM bony WHERE uzytkownik_id = ? AND wersja > ? ORDER BY wersja ASC")?;
        let wlasne = q
            .query_map(params![u.id, od], |w| czlonkostwo::opis_bonu(&db, &app.krypto, w, &mut cache))?
            .collect::<rusqlite::Result<Vec<_>>>()?;
        wlasne
    };

    if let Some(grupa_id) = u.grupa_id.as_deref().filter(|g| !g.is_empty()) {
        {
            let mut q = db.prepare(
                "SELECT b.* FROM bony b JOIN uzytkownicy u ON u.id = b.uzytkownik_id
                 WHERE u.grupa_id = ? AND b.uzytkownik_id != ? AND b.rodzinny = 1 AND b.usuniety = 0 AND b.wersja > ?
                 ORDER BY b.wersja ASC",
            )?;
            let cudze = q.query_map(params![grupa_id, u.id, od], |w| {
                czlonkostwo::opis_bonu(&db, &app.krypto, w, &mut cache)
            })?;
            for w in cudze {
                elementy.push(w?);
            }
        }
        // przy pełnym pobraniu klient nie ma czego usuwać, więc stubów nie wysyłamy
        if od > 0 {
            let mut q = db.prepare(
                "SELECT bu.bon_id AS id, bu.wersja AS wersja FROM bony_ukryte bu
                 WHERE bu.grupa_id = ? AND bu.wersja > ?
                   AND NOT EXISTS (
                     SELECT 1 FROM bony b JOIN uzytkownicy u ON u.id = b.uzytkownik_id
                     WHERE b.id = bu.bon_id
                       AND (b.uzytkownik_id = ? OR (u.grupa_id = bu.grupa_id AND b.rodzinny = 1 AND b.usuniety = 0))
                   )
                 ORDER BY bu.wersja ASC",
            )?;
            let stuby = q.query_map(params![grupa_id, od, u.id], |s| {
                Ok(json!({
                    "id": s.get::<_, String>("id")?,
                    "usuniety": true,
                    "wersja": s.get::<_, i64>("wersja")?,
                }))
            })?;
            for s in stuby {
                elementy.push(s?);
            }
        }
    }

    elementy.sort_by_key(|v| v["wersja"].as_i64().unwrap_or(0));
    ok(json!({
        "ok": true,
        "bony": elementy,
        "wersja": aktualna_wersja(&db)?,
        "grupaId": u.grupa_id,
    }))
}

async fn synchronizuj_bony(app: &App, req: &mut Zadanie) -> Wynik {
    let u = konta::zalogowany(&app.db(), req)?;
    let d = req.json(65536).await?;
    let Some(bony_raw) = d.get("bony").and_then(Value::as_array) else {
        return Err(Blad::dane("Pole \"bony\" musi być tablicą."));
    };
    if bony_raw.len() > 200 {
        return Err(Blad::dane("Paczka może zawierać maksymalnie 200 bonów."));
    }

    let db = app.db();
    let mut widzialne_id = HashSet::new();
    let mut bony = Vec::with_capacity(bony_raw.len());

    for (i, v) in bony_raw.iter().enumerate() {
        let bon = match waliduj_bon(v, &db)? {
            Ok(b) => b,
            Err("SIEĆ_NIE_ISTNIEJE") => {
                let siec = v.get("siec").and_then(Value::as_str).unwrap_or("");
                return Err(Blad::dane(format!(
                    "Błąd w bonie [indeks {i}]: sieć \"{siec}\" nie istnieje w słowniku sieci."
                )));
            }
            Err(blad) => {
                return Err(Blad::dane(format!("Błąd w bonie [indeks {i}]: {blad}.")));
            }
        };
        if !widzialne_id.insert(bon.id.clone()) {
            return Err(Blad::dane(format!(
                "Błąd w bonie [indeks {i}]: zduplikowany identyfikator \"{}\" w żądaniu.",
                bon.id
            )));
        }
        bony.push(bon);
    }

    // Limity konta: 500 nieusuniętych bonów oraz 5000 wszystkich wierszy (z usuniętymi)
    let obecna_liczba_aktywnych: i64 = db.query_row(
        "SELECT COUNT(*) FROM bony WHERE uzytkownik_id = ? AND usuniety = 0",
        [&u.id],
        |r| r.get(0),
    )?;
    let obecna_liczba_wszystkich: i64 =
        db.query_row("SELECT COUNT(*) FROM bony WHERE uzytkownik_id = ?", [&u.id], |r| r.get(0))?;
    let mut ile_nowych_aktywnych: i64 = 0;
    let mut ile_nowych_wierszy: i64 = 0;
    let mut ile_zmienianych_na_usuniete: i64 = 0;

    for b in &bony {
        let istn: Option<(String, i64)> = db
            .query_row("SELECT uzytkownik_id, usuniety FROM bony WHERE id = ?", [&b.id], |r| {
                Ok((r.get(0)?, r.get(1)?))
            })
            .optional()?;
        match istn {
            None => {
                ile_nowych_wierszy += 1;
                if !b.usuniety {
                    ile_nowych_aktywnych += 1;
                }
            }
            Some((wlasciciel, usuniety)) if wlasciciel == u.id => {
                if usuniety == 0 && b.usuniety {
                    ile_zmienianych_na_usuniete += 1;
                }
            }
            _ => {}
        }
    }

    if obecna_liczba_aktywnych + ile_nowych_aktywnych - ile_zmienianych_na_usuniete > 500 {
        return Err(Blad::dane("Przekroczono limit 500 bonów na konto."));
    }
    if obecna_liczba_wszystkich + ile_nowych_wierszy > 5000 {
        return Err(Blad::dane("Przekroczono limit 5000 bonów na konto."));
    }

    let mut odrzucone: Vec<String> = Vec::new();
    let mut przetworzone_bony: Vec<Value> = Vec::new();
    let mut cache: HashMap<String, String> = HashMap::new();

    transakcja::<_, Blad>(&db, || {
        let teraz = teraz_ms();
        // grupa użytkownika czytana w transakcji (mogła się zmienić od uwierzytelnienia)
        let w_grupie = czlonkostwo::grupa_uzytkownika(&db, &u.id)?;

        for b in &bony {
            let istn = pobierz_bon_pelny(&db, &b.id)?;

            // Cudzy bon: tylko członek tej samej grupy i tylko bon rodzinny. Wolno: oznaczyć jako wykorzystany (każdy
            // członek), przywrócić (uzyty=false + przywroc=true, każdy członek, tylko gdy zmieniono nowsze niż
            // uzyty_kiedy) oraz usunąć (usuniety=true, tylko admin grupy; zwykły członek dostaje id w odrzucone).
            if let Some(ref istn) = istn {
                if istn.uzytkownik_id != u.id {
                    let grupa_wlasciciela = czlonkostwo::grupa_uzytkownika(&db, &istn.uzytkownik_id)?;
                    if let Some(ref g_id) = w_grupie {
                        if grupa_wlasciciela.as_deref() == Some(g_id.as_str())
                            && istn.rodzinny == 1
                            && istn.usuniety == 0
                        {
                            if b.usuniety {
                                let admin_id: Option<String> = db
                                    .query_row("SELECT admin_id FROM grupy WHERE id = ?", [g_id], |r| r.get(0))
                                    .optional()?;
                                if admin_id.as_deref() == Some(u.id.as_str()) {
                                    let wersja_bonu = nastepna_wersja(&db)?;
                                    db.execute(
                                        "UPDATE bony SET usuniety = 1, kod_szyfr = NULL, typ_kodu_szyfr = NULL, adres_szyfr = NULL,
                                                         zmieniono = ?, wersja = ?
                                         WHERE id = ?",
                                        params![b.zmieniono.max(istn.zmieniono), wersja_bonu, b.id],
                                    )?;
                                    czlonkostwo::ukryj_bon_dla_grupy(&db, &b.id, g_id, wersja_bonu)?;
                                    przetworzone_bony.push(opis_bonu_po_id(&db, &app.krypto, &b.id, &mut cache)?);
                                } else {
                                    odrzucone.push(b.id.clone());
                                }
                                continue;
                            }
                            if b.uzyty && istn.uzyty == 0 {
                                czlonkostwo::propaguj_uzyty(&db, &istn.id, b.uzyty_kiedy.unwrap_or(teraz), None)?;
                            } else if !b.uzyty
                                && b.przywroc == Some(true)
                                && istn.uzyty == 1
                                && istn.uzyty_kiedy.map_or(true, |uk| b.zmieniono > uk)
                            {
                                czlonkostwo::propaguj_przywrocenie(&db, &istn.id)?;
                            }
                            przetworzone_bony.push(opis_bonu_po_id(&db, &app.krypto, &b.id, &mut cache)?);
                            continue;
                        }
                    }
                    // Reguła 2: znany id innego konta – pominięcie (odpowiedź w odrzucone)
                    odrzucone.push(b.id.clone());
                    continue;
                }
            }

            // Reguła 1: Nieznany id – wstawienie
            let Some(istn) = istn else {
                let wersja_nowa = nastepna_wersja(&db)?;
                let uzyty_kiedy = if b.uzyty { Some(b.uzyty_kiedy.unwrap_or(teraz)) } else { None };
                let kod_szyfr = if b.usuniety {
                    None
                } else {
                    b.kod.as_deref().map(|k| app.krypto.szyfruj(k))
                };
                let typ_kodu_szyfr = if b.usuniety {
                    None
                } else {
                    b.typ_kodu.as_deref().map(|t| app.krypto.szyfruj(t))
                };
                let adres_szyfr = if b.usuniety {
                    None
                } else {
                    b.adres.as_deref().map(|a| app.krypto.szyfruj(a))
                };

                db.execute(
                    "INSERT INTO bony (id, uzytkownik_id, siec, kwota_gr, termin, data_wydania, kod_szyfr, typ_kodu_szyfr, adres_szyfr,
                                       uzyty, uzyty_kiedy, uzyty_przez_link, usuniety, zmieniono, utworzono, wersja, rodzinny,
                                       puszki, butelki, opakowania_inne, tylko_placowka, zrodlo_id)
                     VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, NULL)",
                    params![
                        b.id,
                        u.id,
                        b.siec,
                        b.kwota_gr,
                        b.termin,
                        b.data_wydania,
                        kod_szyfr,
                        typ_kodu_szyfr,
                        adres_szyfr,
                        i64::from(b.uzyty),
                        uzyty_kiedy,
                        0i64,
                        i64::from(b.usuniety),
                        b.zmieniono,
                        teraz,
                        wersja_nowa,
                        i64::from(b.rodzinny == Some(true)),
                        b.puszki.flatten(),
                        b.butelki.flatten(),
                        b.opakowania_inne.flatten(),
                        b.tylko_placowka.flatten(),
                    ],
                )?;
                przetworzone_bony.push(opis_bonu_po_id(&db, &app.krypto, &b.id, &mut cache)?);
                continue;
            };

            // Istniejący bon tego samego użytkownika – reguły 3, 4, 5
            let istn_usuniety = istn.usuniety == 1;
            let istn_uzyty = istn.uzyty == 1;
            let istn_uzyty_kiedy = istn.uzyty_kiedy;
            let istn_kod = app.krypto.odszyfruj(istn.kod_szyfr.as_deref());
            let istn_typ_kodu = app.krypto.odszyfruj(istn.typ_kodu_szyfr.as_deref());
            let istn_adres = app.krypto.odszyfruj(istn.adres_szyfr.as_deref());

            // Reguła 4: usuniety: true jest ostateczne
            let nowy_usuniety = istn_usuniety || b.usuniety;

            // Reguła 5: uzyty: pierwsze oznaczenie wygrywa
            let mut nowy_uzyty = istn_uzyty;
            let mut nowy_uzyty_kiedy = istn_uzyty_kiedy;
            let mut nowy_uzyty_przez_link = istn.uzyty_przez_link;

            if !istn_uzyty {
                if b.uzyty {
                    nowy_uzyty = true;
                    nowy_uzyty_kiedy = Some(b.uzyty_kiedy.unwrap_or(teraz));
                    nowy_uzyty_przez_link = 0;
                }
            } else if !b.uzyty && b.przywroc == Some(true) && istn_uzyty_kiedy.map_or(true, |uk| b.zmieniono > uk) {
                nowy_uzyty = false;
                nowy_uzyty_kiedy = None;
                nowy_uzyty_przez_link = 0;
            }

            // Reguła 3: Pola treści (razem z flagą rodzinny): wygrywa nowsze zmieniono
            let mut nowa_siec = istn.siec.clone();
            let mut nowa_kwota_gr = istn.kwota_gr;
            let mut nowy_termin = istn.termin.clone();
            let mut nowa_data_wydania = istn.data_wydania.clone();
            let mut nowy_kod = istn_kod.clone();
            let mut nowy_typ_kodu = istn_typ_kodu.clone();
            let mut nowy_adres = istn_adres.clone();
            let mut nowy_zmieniono = istn.zmieniono;
            let mut nowy_rodzinny = istn.rodzinny;
            let mut nowe_puszki = istn.puszki;
            let mut nowe_butelki = istn.butelki;
            let mut nowe_opakowania_inne = istn.opakowania_inne;
            let mut nowa_tylko_placowka = istn.tylko_placowka;

            if b.zmieniono > istn.zmieniono {
                nowa_siec = b.siec.clone();
                nowa_kwota_gr = b.kwota_gr;
                nowy_termin = b.termin.clone();
                nowa_data_wydania = b.data_wydania.clone();
                nowy_kod = b.kod.clone();
                nowy_typ_kodu = b.typ_kodu.clone();
                nowy_adres = b.adres.clone();
                nowy_zmieniono = b.zmieniono;
                if let Some(r) = b.rodzinny {
                    nowy_rodzinny = i64::from(r);
                }
                // stara aplikacja nie wysyła tych kluczy, więc brak = bez zmiany
                nowe_puszki = b.puszki.unwrap_or(istn.puszki);
                nowe_butelki = b.butelki.unwrap_or(istn.butelki);
                nowe_opakowania_inne = b.opakowania_inne.unwrap_or(istn.opakowania_inne);
                nowa_tylko_placowka = b.tylko_placowka.unwrap_or(istn.tylko_placowka);
            }

            // Usunięcie czyści pola szyfrowane na NULL
            if nowy_usuniety {
                nowy_kod = None;
                nowy_typ_kodu = None;
                nowy_adres = None;
            }

            let zmienil_sie = nowy_usuniety != istn_usuniety
                || nowy_uzyty != istn_uzyty
                || nowy_uzyty_kiedy != istn_uzyty_kiedy
                || nowy_uzyty_przez_link != istn.uzyty_przez_link
                || nowa_siec != istn.siec
                || nowa_kwota_gr != istn.kwota_gr
                || nowy_termin != istn.termin
                || nowa_data_wydania != istn.data_wydania
                || nowy_kod != istn_kod
                || nowy_typ_kodu != istn_typ_kodu
                || nowy_adres != istn_adres
                || nowy_zmieniono != istn.zmieniono
                || nowy_rodzinny != istn.rodzinny
                || nowe_puszki != istn.puszki
                || nowe_butelki != istn.butelki
                || nowe_opakowania_inne != istn.opakowania_inne
                || nowa_tylko_placowka != istn.tylko_placowka;

            if zmienil_sie {
                let wersja_bonu = nastepna_wersja(&db)?;

                let (kod_szyfr, typ_kodu_szyfr, adres_szyfr) = if nowy_usuniety {
                    (None, None, None)
                } else {
                    (
                        if nowy_kod != istn_kod {
                            nowy_kod.as_deref().map(|k| app.krypto.szyfruj(k))
                        } else {
                            istn.kod_szyfr.clone()
                        },
                        if nowy_typ_kodu != istn_typ_kodu {
                            nowy_typ_kodu.as_deref().map(|t| app.krypto.szyfruj(t))
                        } else {
                            istn.typ_kodu_szyfr.clone()
                        },
                        if nowy_adres != istn_adres {
                            nowy_adres.as_deref().map(|a| app.krypto.szyfruj(a))
                        } else {
                            istn.adres_szyfr.clone()
                        },
                    )
                };

                db.execute(
                    "UPDATE bony
                     SET siec = ?, kwota_gr = ?, termin = ?, data_wydania = ?,
                         kod_szyfr = ?, typ_kodu_szyfr = ?, adres_szyfr = ?,
                         uzyty = ?, uzyty_kiedy = ?, uzyty_przez_link = ?,
                         usuniety = ?, zmieniono = ?, wersja = ?, rodzinny = ?,
                         puszki = ?, butelki = ?, opakowania_inne = ?, tylko_placowka = ?
                     WHERE id = ?",
                    params![
                        nowa_siec,
                        nowa_kwota_gr,
                        nowy_termin,
                        nowa_data_wydania,
                        kod_szyfr,
                        typ_kodu_szyfr,
                        adres_szyfr,
                        i64::from(nowy_uzyty),
                        nowy_uzyty_kiedy,
                        nowy_uzyty_przez_link,
                        i64::from(nowy_usuniety),
                        nowy_zmieniono,
                        wersja_bonu,
                        nowy_rodzinny,
                        nowe_puszki,
                        nowe_butelki,
                        nowe_opakowania_inne,
                        nowa_tylko_placowka,
                        b.id,
                    ],
                )?;

                // bon był widoczny dla grupy, a przestał (osobisty / usunięty) – zostaw ślad do stuba
                if let Some(ref g_id) = w_grupie {
                    if istn.rodzinny == 1 && !istn_usuniety && (nowy_rodzinny == 0 || nowy_usuniety) {
                        czlonkostwo::ukryj_bon_dla_grupy(&db, &b.id, g_id, wersja_bonu)?;
                    }
                }
                // wykorzystany -> cała rodzina kopii
                if nowy_uzyty && !istn_uzyty {
                    czlonkostwo::propaguj_uzyty(&db, &b.id, nowy_uzyty_kiedy.unwrap_or(teraz), None)?;
                }
            }

            przetworzone_bony.push(opis_bonu_po_id(&db, &app.krypto, &b.id, &mut cache)?);
        }

        Ok(())
    })?;

    ok(json!({
        "ok": true,
        "bony": przetworzone_bony,
        "odrzucone": odrzucone,
        "wersja": aktualna_wersja(&db)?,
        "grupaId": u.grupa_id,
    }))
}

pub async fn obsluz(app: &Arc<App>, req: &mut Zadanie) -> Option<Wynik> {
    let m = req.metoda.clone();
    Some(match req.sciezka.as_str() {
        "/api/v1/bony" if m == Method::GET => pobierz_bony(app, req),
        "/api/v1/bony/sync" if m == Method::POST => synchronizuj_bony(app, req).await,
        "/api/v1/bony" | "/api/v1/bony/sync" => Err(Blad::metoda()),
        _ => return None,
    })
}
