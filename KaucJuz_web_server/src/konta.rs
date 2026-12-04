//! Konta: rejestracja, logowanie, sesje, profil, usuwanie konta.

use crate::app::App;
use crate::db::{transakcja, ustaw_ustawienie, ustawienie};
use crate::krypto::{hashuj_haslo, hex, losowy_token, skrot, sprawdz_haslo};
use crate::wspolne::*;
use crate::{czlonkostwo, zalaczniki};
use chrono::Datelike;
use hyper::Method;
use rusqlite::{params, Connection, OptionalExtension};
use serde_json::{json, Map, Value};
use std::sync::Arc;

const WAZNOSC_SESJI: i64 = 180 * DOBA;
const ZLE_DANE: &str = "Niepoprawny e-mail lub hasło.";
const MIN_WIEK: i32 = 13;
const MAX_WIEK: i32 = 120;

/// Zalogowany użytkownik (Authorization: Bearer).
pub struct Uzytkownik {
    pub id: String,
    pub haslo: String,
    pub grupa_id: Option<String>,
    pub token_skrot: Vec<u8>,
}

fn token_z_naglowka(req: &Zadanie) -> Option<&str> {
    let t = req.naglowek("authorization")?.trim().strip_prefix("Bearer ")?;
    ((20..=100).contains(&t.len()) && t.bytes().all(|c| c.is_ascii_alphanumeric() || c == b'_' || c == b'-')).then_some(t)
}

/// None = brak/zła/wygasła sesja albo konto zablokowane.
pub fn uwierzytelnij(db: &Connection, req: &Zadanie) -> rusqlite::Result<Option<Uzytkownik>> {
    let Some(token) = token_z_naglowka(req) else { return Ok(None) };
    let token_skrot = skrot(token);
    let wiersz = db
        .query_row(
            "SELECT s.ostatnio AS s_ostatnio, u.id, u.haslo, u.ostatnio_aktywny, u.zablokowany, u.grupa_id
             FROM sesje s JOIN uzytkownicy u ON u.id = s.uzytkownik_id WHERE s.token_skrot = ?",
            [&token_skrot],
            |r| {
                Ok((
                    r.get::<_, i64>("s_ostatnio")?,
                    r.get::<_, i64>("ostatnio_aktywny")?,
                    r.get::<_, i64>("zablokowany")?,
                    Uzytkownik {
                        id: r.get("id")?,
                        haslo: r.get("haslo")?,
                        grupa_id: r.get("grupa_id")?,
                        token_skrot: token_skrot.clone(),
                    },
                ))
            },
        )
        .optional()?;
    let Some((s_ostatnio, aktywny, zablokowany, u)) = wiersz else { return Ok(None) };
    let teraz = teraz_ms();
    if teraz - s_ostatnio > WAZNOSC_SESJI {
        db.execute("DELETE FROM sesje WHERE token_skrot = ?", [&u.token_skrot])?;
        return Ok(None);
    }
    if zablokowany == 1 {
        return Ok(None);
    }
    if teraz - s_ostatnio > GODZINA {
        db.execute("UPDATE sesje SET ostatnio = ? WHERE token_skrot = ?", params![teraz, u.token_skrot])?;
    }
    if teraz - aktywny > GODZINA {
        db.execute("UPDATE uzytkownicy SET ostatnio_aktywny = ? WHERE id = ?", params![teraz, u.id])?;
    }
    Ok(Some(u))
}

/// jak `uwierzytelnij`, ale brak sesji = Err 401
pub fn zalogowany(db: &Connection, req: &Zadanie) -> Result<Uzytkownik, Blad> {
    uwierzytelnij(db, req)?.ok_or_else(Blad::autoryzacja)
}

/// Właściciel = konto o e-mailu z OWNER_EMAIL (wiązane z ID przy pierwszym dopasowaniu); inni „owner” → „admin”.
pub fn zapewnij_ownera(app: &App, db: &Connection) {
    let Some(email) = app.owner_email.as_deref() else { return };
    let wynik = (|| -> rusqlite::Result<()> {
        let h = app.krypto.hmac(email);
        let hh = hex(&h);
        if ustawienie(db, "owner_email_hmac")?.as_deref() != Some(hh.as_str()) {
            ustaw_ustawienie(db, "owner_email_hmac", &hh)?;
            db.execute("DELETE FROM ustawienia WHERE klucz = 'owner_id'", [])?;
        }
        let owner = match ustawienie(db, "owner_id")?.filter(|v| !v.is_empty()) {
            Some(id) => id,
            None => {
                let konto: Option<String> = db
                    .query_row("SELECT id FROM uzytkownicy WHERE email_hmac = ?", [&h], |r| r.get(0))
                    .optional()?;
                let Some(id) = konto else { return Ok(()) };
                ustaw_ustawienie(db, "owner_id", &id)?;
                id
            }
        };
        db.execute("UPDATE uzytkownicy SET ranga = 'owner' WHERE id = ? AND ranga <> 'owner'", [&owner])?;
        db.execute("UPDATE uzytkownicy SET ranga = 'admin' WHERE ranga = 'owner' AND id <> ?", [&owner])?;
        Ok(())
    })();
    if let Err(e) = wynik {
        log(format!("Błąd ustawiania właściciela: {e}"));
    }
}

pub fn posprzataj_sesje(db: &Connection) {
    let _ = db.execute("DELETE FROM sesje WHERE ostatnio < ?", [teraz_ms() - WAZNOSC_SESJI]);
}

/// obiekt „uzytkownik” z API; profil = null, gdy nieuzupełniony
fn opis_uzytkownika(app: &App, db: &Connection, id: &str) -> rusqlite::Result<Value> {
    db.query_row(
        "SELECT id, email_szyfr, utworzono, imie_szyfr, nazwisko_szyfr, data_urodzenia_szyfr, plec, grupa_id, ranga
         FROM uzytkownicy WHERE id = ?",
        [id],
        |w| {
            let tajne = |k: &str| -> rusqlite::Result<Option<String>> {
                Ok(app.krypto.odszyfruj(w.get::<_, Option<Vec<u8>>>(k)?.as_deref()))
            };
            let profil = match tajne("imie_szyfr")?.filter(|i| !i.is_empty()) {
                Some(imie) => json!({
                    "imie": imie,
                    "nazwisko": tajne("nazwisko_szyfr")?.unwrap_or_default(),
                    "plec": w.get::<_, Option<String>>("plec")?,
                    "dataUrodzenia": tajne("data_urodzenia_szyfr")?,
                }),
                None => Value::Null,
            };
            Ok(json!({
                "id": w.get::<_, String>("id")?,
                "email": tajne("email_szyfr")?,
                "utworzono": w.get::<_, i64>("utworzono")?,
                "profil": profil,
                "grupaId": w.get::<_, Option<String>>("grupa_id")?,
                "ranga": w.get::<_, Option<String>>("ranga")?.filter(|r| !r.is_empty()).unwrap_or_else(|| "user".into()),
            }))
        },
    )
}

struct Profil {
    imie: String,
    nazwisko: String,
    plec: String,
    data_urodzenia: String,
    rok: i64,
}

fn tekst<'a>(d: &'a Map<String, Value>, k: &str) -> &'a str {
    d.get(k).and_then(Value::as_str).unwrap_or("")
}

/// pełne lata na dziś (UTC)
fn wiek(data: &str) -> i32 {
    let Ok(u) = chrono::NaiveDate::parse_from_str(data, "%Y-%m-%d") else { return -1 };
    let dzis = chrono::Utc::now().date_naive();
    dzis.year() - u.year() - i32::from((dzis.month(), dzis.day()) < (u.month(), u.day()))
}

fn dane_profilu(d: &Map<String, Value>) -> Result<Profil, Blad> {
    let imie = tekst(d, "imie").trim();
    let nazwisko = tekst(d, "nazwisko").trim();
    if !(1..=50).contains(&dl(imie)) {
        return Err(Blad::dane("Imię musi mieć od 1 do 50 znaków."));
    }
    if !(1..=50).contains(&dl(nazwisko)) {
        return Err(Blad::dane("Nazwisko musi mieć od 1 do 50 znaków."));
    }
    let plec = tekst(d, "plec");
    if !["K", "M", "I", "N"].contains(&plec) {
        return Err(Blad::dane("Pole \"plec\" musi mieć wartość K, M, I lub N."));
    }
    let data = tekst(d, "dataUrodzenia");
    if !poprawna_data(data) {
        return Err(Blad::dane("Pole \"dataUrodzenia\" musi być poprawną datą w formacie RRRR-MM-DD."));
    }
    let w = wiek(data);
    if !(0..=MAX_WIEK).contains(&w) {
        return Err(Blad::dane("Podaj prawdziwą datę urodzenia."));
    }
    if w < MIN_WIEK {
        return Err(Blad::new(400, "ZA_MLODY", format!("Z aplikacji mogą korzystać osoby w wieku co najmniej {MIN_WIEK} lat.")));
    }
    Ok(Profil {
        imie: imie.into(),
        nazwisko: nazwisko.into(),
        plec: plec.into(),
        data_urodzenia: data.into(),
        rok: data[..4].parse().unwrap_or(0),
    })
}

fn dane_logowania(d: &Map<String, Value>) -> Result<(String, String), Blad> {
    let email = tekst(d, "email").trim().to_lowercase();
    let haslo = tekst(d, "haslo");
    if email.is_empty() || !poprawny_email(&email) {
        return Err(Blad::dane("Podaj poprawny adres e-mail."));
    }
    if !(8..=200).contains(&dl(haslo)) {
        return Err(Blad::dane("Hasło musi mieć od 8 do 200 znaków."));
    }
    Ok((email, haslo.to_string()))
}

fn nowa_sesja(db: &Connection, uzytkownik_id: &str) -> rusqlite::Result<String> {
    let token = losowy_token(32);
    let teraz = teraz_ms();
    db.execute(
        "INSERT INTO sesje (token_skrot, uzytkownik_id, utworzono, ostatnio) VALUES (?, ?, ?, ?)",
        params![skrot(&token), uzytkownik_id, teraz, teraz],
    )?;
    Ok(token)
}

async fn rejestracja(app: &App, req: &mut Zadanie) -> Wynik {
    if app.limit("rejestracja", &req.ip(), 10, GODZINA) {
        return Err(Blad::new(429, "ZA_DUZO_PROB", "Zbyt wiele prób rejestracji. Spróbuj ponownie za godzinę.").zamknij());
    }
    let tresc = req.json(65536).await?;
    let (email, haslo) = dane_logowania(&tresc)?;
    let p = dane_profilu(&tresc)?;
    let email_hmac = app.krypto.hmac(&email);
    let zajety = || Blad::new(409, "EMAIL_ZAJETY", "Ten adres e-mail jest już zarejestrowany.");
    let jest = app
        .db()
        .query_row("SELECT 1 FROM uzytkownicy WHERE email_hmac = ?", [&email_hmac], |_| Ok(()))
        .optional()?;
    if jest.is_some() {
        return Err(zajety());
    }
    let hash = hashuj_haslo(haslo).await?;
    let id = uuid::Uuid::new_v4().to_string();
    let teraz = teraz_ms();
    let k = &app.krypto;
    let db = app.db();
    let wstawiono = db.execute(
        "INSERT INTO uzytkownicy (id, email_hmac, email_szyfr, haslo, utworzono, ostatnio_aktywny,
                                  imie_szyfr, nazwisko_szyfr, data_urodzenia_szyfr, plec, rok_urodzenia)
         VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
        params![id, email_hmac, k.szyfruj(&email), hash, teraz, teraz, k.szyfruj(&p.imie), k.szyfruj(&p.nazwisko), k.szyfruj(&p.data_urodzenia), p.plec, p.rok],
    );
    if let Err(e) = wstawiono {
        return Err(if e.to_string().contains("UNIQUE") { zajety() } else { e.into() });
    }
    zapewnij_ownera(app, &db);
    let token = nowa_sesja(&db, &id)?;
    Ok(odp_json(201, &json!({"ok": true, "token": token, "uzytkownik": opis_uzytkownika(app, &db, &id)?})))
}

async fn logowanie(app: &App, req: &mut Zadanie) -> Wynik {
    if app.limit("logowanie", &req.ip(), 20, GODZINA) {
        return Err(Blad::new(429, "ZA_DUZO_PROB", "Zbyt wiele prób logowania. Spróbuj ponownie za godzinę.").zamknij());
    }
    let (email, haslo) = dane_logowania(&req.json(65536).await?)?;
    let konto: Option<(String, String, i64)> = app
        .db()
        .query_row(
            "SELECT id, haslo, zablokowany FROM uzytkownicy WHERE email_hmac = ?",
            [app.krypto.hmac(&email)],
            |r| Ok((r.get(0)?, r.get(1)?, r.get(2)?)),
        )
        .optional()?;
    // zawsze liczymy hash, żeby czas odpowiedzi nie zdradzał, czy konto istnieje
    let zapis = konto.as_ref().map_or_else(|| app.krypto.falszywy_hash.clone(), |k| k.1.clone());
    let zgodne = sprawdz_haslo(haslo, zapis).await;
    let zle = || Blad::new(401, "ZLE_DANE_LOGOWANIA", ZLE_DANE);
    let (id, _, zablokowany) = konto.ok_or_else(zle)?;
    if !zgodne {
        return Err(zle());
    }
    if zablokowany == 1 {
        return Err(Blad::new(403, "KONTO_ZABLOKOWANE", "To konto zostało zablokowane."));
    }
    let db = app.db();
    db.execute("UPDATE uzytkownicy SET ostatnio_aktywny = ? WHERE id = ?", params![teraz_ms(), id])?;
    zapewnij_ownera(app, &db);
    let token = nowa_sesja(&db, &id)?;
    ok(json!({"ok": true, "token": token, "uzytkownik": opis_uzytkownika(app, &db, &id)?}))
}

fn wylogowanie(app: &App, req: &Zadanie) -> Wynik {
    let db = app.db();
    let u = zalogowany(&db, req)?;
    db.execute("DELETE FROM sesje WHERE token_skrot = ?", [&u.token_skrot])?;
    ok(json!({"ok": true}))
}

fn ja(app: &App, req: &Zadanie) -> Wynik {
    let db = app.db();
    let u = zalogowany(&db, req)?;
    ok(json!({"ok": true, "uzytkownik": opis_uzytkownika(app, &db, &u.id)?}))
}

async fn zapisz_profil(app: &App, req: &mut Zadanie) -> Wynik {
    let u = zalogowany(&app.db(), req)?;
    let p = dane_profilu(&req.json(65536).await?)?;
    let k = &app.krypto;
    let db = app.db();
    let obecny: Option<(Option<Vec<u8>>, Option<Vec<u8>>, Option<String>)> = db
        .query_row("SELECT imie_szyfr, data_urodzenia_szyfr, plec FROM uzytkownicy WHERE id = ?", [&u.id], |r| {
            Ok((r.get(0)?, r.get(1)?, r.get(2)?))
        })
        .optional()?;
    if let Some((imie, data, plec)) = obecny {
        let zmieniono = |stare: Option<String>, nowe: &str| stare.is_some_and(|s| !s.trim().is_empty() && nowe != s.trim());
        if zmieniono(k.odszyfruj(imie.as_deref()), &p.imie)
            || zmieniono(k.odszyfruj(data.as_deref()), &p.data_urodzenia)
            || zmieniono(plec, &p.plec)
        {
            return Err(Blad::new(409, "PROFIL_ZABLOKOWANY", "Imienia, daty urodzenia i płci nie można zmienić."));
        }
    }
    db.execute(
        "UPDATE uzytkownicy SET imie_szyfr = ?, nazwisko_szyfr = ?, data_urodzenia_szyfr = ?, plec = ?, rok_urodzenia = ? WHERE id = ?",
        params![k.szyfruj(&p.imie), k.szyfruj(&p.nazwisko), k.szyfruj(&p.data_urodzenia), p.plec, p.rok, u.id],
    )?;
    ok(json!({"ok": true, "uzytkownik": opis_uzytkownika(app, &db, &u.id)?}))
}

async fn usun_konto(app: &App, req: &mut Zadanie) -> Wynik {
    let u = zalogowany(&app.db(), req)?;
    if app.limit("logowanie", &req.ip(), 20, GODZINA) {
        return Err(Blad::new(429, "ZA_DUZO_PROB", "Zbyt wiele prób. Spróbuj ponownie za godzinę.").zamknij());
    }
    let d = req.json(65536).await?;
    if !sprawdz_haslo(tekst(&d, "haslo").to_string(), u.haslo.clone()).await {
        return Err(Blad::new(401, "ZLE_DANE_LOGOWANIA", ZLE_DANE));
    }
    let pliki = {
        let db = app.db();
        transakcja::<_, Blad>(&db, || {
            czlonkostwo::wyjdz_z_grupy(&db, &u.id)?; // przekazanie admina / usunięcie pustej grupy, stuby
            let pliki = zalaczniki::usun_wiersze_dla_uzytkownika(&db, &u.id)?;
            db.execute("DELETE FROM udostepnienia WHERE dla_id = ?", [&u.id])?;
            db.execute("DELETE FROM uzytkownicy WHERE id = ?", [&u.id])?; // kaskadowo: sesje, bony, udostępnienia, znajomi
            Ok(pliki)
        })?
    };
    zalaczniki::usun_pliki_z_dysku(app, &pliki).await;
    ok(json!({"ok": true}))
}

pub async fn obsluz(app: &Arc<App>, req: &mut Zadanie) -> Option<Wynik> {
    let m = req.metoda.clone();
    Some(match req.sciezka.as_str() {
        "/api/v1/auth/rejestracja" if m == Method::POST => rejestracja(app, req).await,
        "/api/v1/auth/logowanie" if m == Method::POST => logowanie(app, req).await,
        "/api/v1/auth/wylogowanie" if m == Method::POST => wylogowanie(app, req),
        "/api/v1/ja" if m == Method::GET => ja(app, req),
        "/api/v1/ja" if m == Method::DELETE => usun_konto(app, req).await,
        "/api/v1/ja/profil" if m == Method::PUT => zapisz_profil(app, req).await,
        "/api/v1/auth/rejestracja" | "/api/v1/auth/logowanie" | "/api/v1/auth/wylogowanie" | "/api/v1/ja" | "/api/v1/ja/profil" => {
            Err(Blad::metoda())
        }
        _ => return None,
    })
}
