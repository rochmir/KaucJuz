//! Drobne narzędzia wspólne dla modułów panelu admina.

use crate::krypto::{skrot, stale_rowne};
use crate::wspolne::*;
use chrono::{Days, NaiveDate, Offset, TimeZone};
use chrono_tz::Europe::Warsaw;

pub const NA_STRONE: i64 = 50;
pub const DZIEN_MS: i64 = DOBA;

/// porównanie w stałym czasie (przez skróty, więc długość nie ma znaczenia)
pub fn stale_czasowo_rowne(a: &str, b: &str) -> bool {
    stale_rowne(&skrot(a), &skrot(b))
}

/// RRRR-MM-DD chwili `ms` w strefie Europe/Warsaw
pub fn data_warszawa(ms: i64) -> String {
    chrono::DateTime::from_timestamp_millis(ms)
        .map(|d| d.with_timezone(&Warsaw).format("%Y-%m-%d").to_string())
        .unwrap_or_default()
}

fn data(tekst: &str) -> Option<NaiveDate> {
    NaiveDate::parse_from_str(tekst, "%Y-%m-%d").ok()
}

fn przesun(d: NaiveDate, n: i64) -> NaiveDate {
    let o = Days::new(n.unsigned_abs());
    let wynik = if n < 0 { d.checked_sub_days(o) } else { d.checked_add_days(o) };
    wynik.unwrap_or(d)
}

pub fn dodaj_dni(data_str: &str, n: i64) -> String {
    data(data_str).map(|d| przesun(d, n).format("%Y-%m-%d").to_string()).unwrap_or_default()
}

/// przesunięcie strefy Europe/Warsaw względem UTC (ms) w danej chwili
fn przesuniecie_warszawa(ms: i64) -> i64 {
    chrono::DateTime::from_timestamp_millis(ms)
        .map_or(0, |d| i64::from(Warsaw.offset_from_utc_datetime(&d.naive_utc()).fix().local_minus_utc()) * 1000)
}

/// początek (00:00 czasu warszawskiego) dnia jako ms
fn poczatek_dnia(d: NaiveDate) -> i64 {
    let utc = d.and_hms_opt(0, 0, 0).map_or(0, |t| t.and_utc().timestamp_millis());
    utc - przesuniecie_warszawa(utc - 3 * GODZINA)
}

/// zakres [od, do) w ms z parametrów od/do (RRRR-MM-DD, oba włącznie); None przy błędnej dacie
pub fn zakres_dat(od: Option<&str>, do_dnia: Option<&str>) -> Option<(Option<i64>, Option<i64>)> {
    // pusty parametr = brak; lata 0000-0099 JS odrzuca (Date.UTC dodaje 1900)
    let parsuj = |t: Option<&str>| -> Option<Option<NaiveDate>> {
        match t.filter(|t| !t.is_empty()) {
            None => Some(None),
            Some(t) if poprawna_data(t) && !t.starts_with("00") => data(t).map(Some),
            Some(_) => None,
        }
    };
    let od_ms = parsuj(od)?.map(poczatek_dnia);
    let do_ms = parsuj(do_dnia)?.map(|d| poczatek_dnia(przesun(d, 1)));
    Some((od_ms, do_ms))
}

/// parametr "strona": liczba całkowita >= 1 (jak Number() z JS), inaczej 1
pub fn numer_strony(req: &Zadanie) -> i64 {
    let tekst = req.param("strona").unwrap_or_default();
    let t = tekst.trim();
    let z_prefiksem = |p: &str, podstawa: u32| {
        t.strip_prefix(p)
            .or_else(|| t.strip_prefix(&p.to_uppercase()))
            .filter(|r| !r.starts_with('+'))
            .and_then(|r| u64::from_str_radix(r, podstawa).ok())
            .map(|n| n as f64)
    };
    let s = z_prefiksem("0x", 16)
        .or_else(|| z_prefiksem("0o", 8))
        .or_else(|| z_prefiksem("0b", 2))
        .or_else(|| t.parse::<f64>().ok())
        .unwrap_or(0.0);
    if s.is_finite() && s.fract() == 0.0 && s >= 1.0 {
        s as i64
    } else {
        1
    }
}

/// (strona, stron, offset)
pub fn paginacja(razem: i64, strona: i64) -> (i64, i64, i64) {
    let stron = ((razem + NA_STRONE - 1) / NA_STRONE).max(1);
    let s = strona.min(stron);
    (s, stron, (s - 1) * NA_STRONE)
}

/// „a***@domena” albo „***”, gdy e-maila nie da się odczytać
pub fn maska_emaila(email: Option<&str>) -> String {
    match email.and_then(|e| e.split_once('@').map(|(_, domena)| (e, domena))) {
        Some((e, domena)) => format!("{}***@{domena}", e.chars().next().unwrap_or('*')),
        None => "***".into(),
    }
}

/// Nagłówek Range (jeden zakres). Ok(None) = brak nagłówka, Ok(Some((start, koniec))) = 206, Err = 416.
pub fn zakres_bajtow(req: &Zadanie, rozmiar: i64) -> Result<Option<(i64, i64)>, ()> {
    let Some(wartosc) = req.naglowki.get("range") else { return Ok(None) };
    let tekst = String::from_utf8_lossy(wartosc.as_bytes());
    let (a, b) = tekst.trim().strip_prefix("bytes=").and_then(|r| r.split_once('-')).ok_or(())?;
    let cyfry = |s: &str| s.bytes().all(|c| c.is_ascii_digit());
    if !cyfry(a) || !cyfry(b) || (a.is_empty() && b.is_empty()) {
        return Err(());
    }
    // zbyt duża liczba = bardzo duża (jak Number() w JS)
    let liczba = |s: &str| s.parse::<i64>().unwrap_or(i64::MAX);
    let mut koniec = rozmiar - 1;
    let start = if a.is_empty() {
        let n = liczba(b);
        if n == 0 {
            return Err(());
        }
        rozmiar.saturating_sub(n).max(0)
    } else {
        if !b.is_empty() {
            koniec = liczba(b).min(rozmiar - 1);
        }
        liczba(a)
    };
    if start >= rozmiar || start > koniec {
        return Err(());
    }
    Ok(Some((start, koniec)))
}
