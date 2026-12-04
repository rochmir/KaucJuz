//! Wspólne narzędzia serwera: nagłówki, żądanie, odpowiedzi, błędy, daty.
//! Nigdy nie logujemy e-maili, haseł, tokenów, ścieżek żądań ani adresów IP.

use bytes::Bytes;
use futures_util::TryStreamExt;
use http_body_util::{combinators::BoxBody, BodyExt, Empty, Full, StreamBody};
use hyper::body::{Frame, Incoming};
use hyper::header::{HeaderMap, HeaderName, HeaderValue};
use hyper::{Method, Response, StatusCode};
use serde_json::{json, Map, Value};
use std::io;
use std::time::Duration;
use tokio::io::AsyncRead;
use tokio_util::io::ReaderStream;

pub const GODZINA: i64 = 60 * 60 * 1000;
pub const DOBA: i64 = 24 * GODZINA;

pub type Cialo = BoxBody<Bytes, io::Error>;
pub type Odp = Response<Cialo>;
pub type Wynik = Result<Odp, Blad>;

pub const NAGLOWKI: [(&str, &str); 4] = [
    (
        "Content-Security-Policy",
        "default-src 'self'; img-src 'self' data: blob:; style-src 'self' 'unsafe-inline'; script-src 'self'; connect-src 'self'; form-action 'self'; frame-ancestors 'none'; base-uri 'self'",
    ),
    ("X-Content-Type-Options", "nosniff"),
    ("Referrer-Policy", "strict-origin-when-cross-origin"),
    ("Permissions-Policy", "camera=(), microphone=(), geolocation=()"),
];

pub const TYP_JSON: &str = "application/json; charset=utf-8";

pub fn log(tekst: impl std::fmt::Display) {
    println!("{} {}", chrono::Utc::now().format("%Y-%m-%dT%H:%M:%S%.3fZ"), tekst);
}

/// Date.now() z JS
pub fn teraz_ms() -> i64 {
    chrono::Utc::now().timestamp_millis()
}

// ---------- błąd API: {"ok":false,"kod":...,"blad":...} ----------
#[derive(Debug)]
pub struct Blad {
    pub status: u16,
    pub kod: &'static str,
    pub tekst: String,
    pub zamknij: bool,
}

impl Blad {
    pub fn new(status: u16, kod: &'static str, tekst: impl Into<String>) -> Blad {
        Blad { status, kod, tekst: tekst.into(), zamknij: false }
    }
    /// odpowiedź z nagłówkiem Connection: close
    pub fn zamknij(mut self) -> Blad {
        self.zamknij = true;
        self
    }
    /// 400 NIEPOPRAWNE_DANE
    pub fn dane(tekst: impl Into<String>) -> Blad {
        Blad::new(400, "NIEPOPRAWNE_DANE", tekst)
    }
    /// 401 BRAK_AUTORYZACJI „Wymagane zalogowanie.”
    pub fn autoryzacja() -> Blad {
        Blad::new(401, "BRAK_AUTORYZACJI", "Wymagane zalogowanie.")
    }
    /// 405 „Niedozwolona metoda.”
    pub fn metoda() -> Blad {
        Blad::new(405, "NIEPOPRAWNE_DANE", "Niedozwolona metoda.")
    }
    pub fn serwer(przyczyna: impl std::fmt::Display) -> Blad {
        log(format!("Błąd obsługi żądania: {przyczyna}"));
        Blad::new(500, "BLAD_SERWERA", "Wystąpił błąd serwera.")
    }
    pub fn odpowiedz(self) -> Odp {
        let mut o = odp_json(self.status, &json!({"ok": false, "kod": self.kod, "blad": self.tekst}));
        if self.zamknij {
            ustaw(&mut o, "Connection", "close");
        }
        o
    }
}

impl From<rusqlite::Error> for Blad {
    fn from(e: rusqlite::Error) -> Blad {
        Blad::serwer(e)
    }
}
impl From<io::Error> for Blad {
    fn from(e: io::Error) -> Blad {
        Blad::serwer(e.kind())
    }
}

// ---------- odpowiedzi ----------
pub fn pelne(dane: impl Into<Bytes>) -> Cialo {
    Full::new(dane.into()).map_err(|n| match n {}).boxed()
}

pub fn puste() -> Cialo {
    Empty::new().map_err(|n| match n {}).boxed()
}

/// strumień z pliku (lub innego czytnika); Content-Length ustaw osobno
pub fn strumien<R: AsyncRead + Send + Sync + 'static>(czytnik: R) -> Cialo {
    StreamBody::new(ReaderStream::with_capacity(czytnik, 64 * 1024).map_ok(Frame::data)).boxed()
}

/// ustawia (nadpisuje) nagłówek odpowiedzi
pub fn ustaw(o: &mut Odp, nazwa: &str, wartosc: &str) {
    if let (Ok(n), Ok(w)) = (HeaderName::from_bytes(nazwa.as_bytes()), HeaderValue::from_str(wartosc)) {
        o.headers_mut().insert(n, w);
    }
}

/// odpowiedź ze wspólnymi nagłówkami bezpieczeństwa; `extra` nadpisuje
pub fn odpowiedz(status: u16, cialo: Cialo, extra: &[(&str, &str)]) -> Odp {
    let mut o = Response::new(cialo);
    *o.status_mut() = StatusCode::from_u16(status).unwrap_or(StatusCode::INTERNAL_SERVER_ERROR);
    for (n, w) in NAGLOWKI.iter().chain(extra.iter()) {
        ustaw(&mut o, n, w);
    }
    o
}

pub fn wyslij(status: u16, tresc: impl Into<Bytes>, typ: &str, extra: &[(&str, &str)]) -> Odp {
    let mut o = odpowiedz(status, pelne(tresc), &[("Content-Type", typ)]);
    for (n, w) in extra {
        ustaw(&mut o, n, w);
    }
    o
}

/// JSON z Cache-Control: no-store
pub fn odp_json(status: u16, v: &Value) -> Odp {
    wyslij(status, v.to_string(), TYP_JSON, &[("Cache-Control", "no-store")])
}

/// skrót: Ok(200 JSON)
pub fn ok(v: Value) -> Wynik {
    Ok(odp_json(200, &v))
}

// ---------- żądanie ----------
pub struct Zadanie {
    pub metoda: Method,
    /// surowa ścieżka bez query (jak req.url.split('?')[0])
    pub sciezka: String,
    /// surowe query bez "?"
    pub query: String,
    pub naglowki: HeaderMap,
    pub peer: String,
    pub cialo: Option<Incoming>,
}

impl Zadanie {
    pub fn naglowek(&self, nazwa: &str) -> Option<&str> {
        self.naglowki.get(nazwa).and_then(|v| v.to_str().ok())
    }

    pub fn ip(&self) -> String {
        match self.naglowek("cf-connecting-ip") {
            Some(v) if !v.is_empty() => v.to_string(),
            _ => self.peer.clone(),
        }
    }

    /// parametr query zdekodowany jak URLSearchParams.get
    pub fn param(&self, nazwa: &str) -> Option<String> {
        let dekoduj = |s: &str| percent_encoding::percent_decode_str(&s.replace('+', " ")).decode_utf8_lossy().into_owned();
        self.query.split('&').filter(|p| !p.is_empty()).find_map(|p| {
            let (k, v) = p.split_once('=').unwrap_or((p, ""));
            (dekoduj(k) == nazwa).then(|| dekoduj(v))
        })
    }

    /// typ z Content-Type bez parametrów, małymi literami
    pub fn typ_tresci(&self) -> String {
        self.naglowek("content-type").unwrap_or("").split(';').next().unwrap_or("").trim().to_lowercase()
    }

    pub fn dlugosc_tresci(&self) -> Option<u64> {
        self.naglowek("content-length").and_then(|v| v.trim().parse().ok())
    }

    /// kolejny kawałek treści; None = koniec; Err = przerwane wysyłanie
    pub async fn kawalek(&mut self) -> Result<Option<Bytes>, ()> {
        let Some(cialo) = self.cialo.as_mut() else { return Ok(None) };
        loop {
            match cialo.frame().await {
                None => return Ok(None),
                Some(Err(_)) => return Err(()),
                Some(Ok(ramka)) => {
                    if let Ok(dane) = ramka.into_data() {
                        return Ok(Some(dane));
                    }
                }
            }
        }
    }

    /// Odczytuje i wyrzuca resztę treści (maks. 16 MB, 1,5 s), żeby klient dostał odpowiedź z błędem.
    pub async fn oproznij(&mut self) {
        let _ = tokio::time::timeout(Duration::from_millis(1500), async {
            let mut razem = 0;
            while let Ok(Some(k)) = self.kawalek().await {
                razem += k.len();
                if razem > 16 * 1024 * 1024 {
                    break;
                }
            }
        })
        .await;
    }

    /// cała treść do limitu; przekroczenie = 413 z Connection: close
    pub async fn bajty(&mut self, max: usize) -> Result<Vec<u8>, Blad> {
        let za_duza = || Blad::new(413, "NIEPOPRAWNE_DANE", "Treść żądania jest za duża.").zamknij();
        if self.dlugosc_tresci().is_some_and(|d| d > max as u64) {
            self.oproznij().await;
            return Err(za_duza());
        }
        let mut bufor = Vec::new();
        loop {
            match self.kawalek().await {
                Err(()) => return Err(Blad::dane("Przerwano wysyłanie danych.")),
                Ok(None) => return Ok(bufor),
                Ok(Some(k)) => {
                    if bufor.len() + k.len() > max {
                        self.oproznij().await;
                        return Err(za_duza());
                    }
                    bufor.extend_from_slice(&k);
                }
            }
        }
    }

    /// treść jako obiekt JSON (czytajJson z limitem 64 KB: `req.json(65536)`)
    pub async fn json(&mut self, max: usize) -> Result<Map<String, Value>, Blad> {
        if self.typ_tresci() != "application/json" {
            return Err(Blad::dane("Wymagany nagłówek Content-Type: application/json."));
        }
        let bufor = self.bajty(max).await?;
        let v: Value = serde_json::from_str(&String::from_utf8_lossy(&bufor)).map_err(|_| Blad::dane("Niepoprawny JSON."))?;
        match v {
            Value::Object(m) => Ok(m),
            _ => Err(Blad::dane("Oczekiwano obiektu JSON.")),
        }
    }
}

// ---------- zgodność z semantyką JS ----------
/// Number.isInteger: liczba JSON bez części ułamkowej (także 5.0) -> i64
pub fn calkowita(v: &Value) -> Option<i64> {
    let n = v.as_number()?;
    n.as_i64().or_else(|| n.as_f64().filter(|f| f.is_finite() && f.fract() == 0.0 && f.abs() < 9.2e18).map(|f| f as i64))
}

/// String.length z JS (jednostki UTF-16)
pub fn dl(s: &str) -> usize {
    s.encode_utf16().count()
}

pub fn poprawny_email(email: &str) -> bool {
    static R: std::sync::LazyLock<regex::Regex> = std::sync::LazyLock::new(|| {
        regex::Regex::new(r#"^[^\s@<>()\[\]\\,;:"]+@[^\s@<>()\[\]\\,;:"]+\.[^\s@<>()\[\]\\,;:"]{2,}$"#).unwrap()
    });
    dl(email) <= 254 && R.is_match(email)
}

/// "RRRR-MM-DD" i istniejąca data
pub fn poprawna_data(s: &str) -> bool {
    let b = s.as_bytes();
    b.len() == 10
        && !s.starts_with("00") // jak Date.UTC w JS: lata 0000–0099 odpadają
        && b.iter().enumerate().all(|(i, c)| if i == 4 || i == 7 { *c == b'-' } else { c.is_ascii_digit() })
        && chrono::NaiveDate::parse_from_str(s, "%Y-%m-%d").is_ok()
}
