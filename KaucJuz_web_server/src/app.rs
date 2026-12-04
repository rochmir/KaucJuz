//! Stan współdzielony serwera: konfiguracja, baza, krypto, limity i liczniki.

use crate::krypto::Krypto;
use crate::wspolne::{teraz_ms, DOBA};
use rusqlite::Connection;
use std::collections::{HashMap, HashSet};
use std::path::PathBuf;
use std::sync::atomic::{AtomicU64, Ordering};
use std::sync::{Mutex, MutexGuard};

pub struct App {
    db: Mutex<Connection>,
    pub krypto: Krypto,
    pub data_dir: PathBuf,
    pub public_dir: PathBuf,
    /// bez końcowego "/"
    pub adres_publiczny: String,
    /// OWNER_EMAIL po trim + małe litery; None = panel admina wyłączony
    pub owner_email: Option<String>,
    pub produkcja: bool,
    pub max_zdjec_dziennie: u64,
    pub max_bajtow: u64,
    pub zajete_bajty: AtomicU64,
    /// (dzień RRRR-MM-DD UTC, liczba zdjęć)
    pub zdjecia_dzis: Mutex<(String, u64)>,
    /// adresy z testerzy.jsonl
    pub testerzy: Mutex<HashSet<String>>,
    /// stan panelu admina w pamięci (sesje, cache)
    pub admin: crate::admin::Stan,
    limity: Mutex<HashMap<(&'static str, String), Vec<i64>>>,
}

impl App {
    pub fn nowa(db: Connection, krypto: Krypto, data_dir: PathBuf) -> App {
        let env = |k: &str| std::env::var(k).ok().filter(|v| !v.is_empty());
        let liczba = |k: &str, d: f64| env(k).and_then(|v| v.parse::<f64>().ok()).filter(|n| *n != 0.0).unwrap_or(d);
        App {
            db: Mutex::new(db),
            krypto,
            data_dir,
            public_dir: PathBuf::from(env("PUBLIC_DIR").unwrap_or_else(|| "public".into())),
            adres_publiczny: env("ADRES_PUBLICZNY")
                .unwrap_or_else(|| "https://kaucjuz.pl".into())
                .trim_end_matches('/')
                .to_string(),
            owner_email: env("OWNER_EMAIL").map(|e| e.trim().to_lowercase()).filter(|e| !e.is_empty()),
            produkcja: env("NODE_ENV").as_deref() == Some("production"),
            max_zdjec_dziennie: liczba("MAX_ZDJEC_DZIENNIE", 2000.0) as u64,
            max_bajtow: (liczba("MAX_GB", 5.0) * (1u64 << 30) as f64) as u64,
            zajete_bajty: AtomicU64::new(0),
            zdjecia_dzis: Mutex::new((String::new(), 0)),
            testerzy: Mutex::new(HashSet::new()),
            admin: Default::default(),
            limity: Mutex::new(HashMap::new()),
        }
    }

    /// Jedyne połączenie z bazą. Nie trzymać przez `.await` i nie brać drugi raz (zakleszczenie).
    pub fn db(&self) -> MutexGuard<'_, Connection> {
        self.db.lock().unwrap_or_else(|e| e.into_inner())
    }

    pub fn zdjecia_dir(&self) -> PathBuf {
        self.data_dir.join("zdjecia")
    }
    pub fn zalaczniki_dir(&self) -> PathBuf {
        self.data_dir.join("zalaczniki")
    }
    pub fn tmp_dir(&self) -> PathBuf {
        self.data_dir.join("tmp")
    }
    pub fn apk_dir(&self) -> PathBuf {
        self.data_dir.join("apk")
    }
    pub fn testerzy_plik(&self) -> PathBuf {
        self.data_dir.join("testerzy.jsonl")
    }

    pub fn dodaj_bajty(&self, n: u64) {
        self.zajete_bajty.fetch_add(n, Ordering::SeqCst);
    }
    pub fn odejmij_bajty(&self, n: u64) {
        let _ = self.zajete_bajty.try_update(Ordering::SeqCst, Ordering::SeqCst, |z| Some(z.saturating_sub(n)));
    }
    pub fn ma_miejsce(&self, n: u64) -> bool {
        self.zajete_bajty.load(Ordering::SeqCst).saturating_add(n) <= self.max_bajtow
    }

    /// true = limit przekroczony; w przeciwnym razie zapisuje próbę. Tylko w pamięci.
    pub fn limit(&self, nazwa: &'static str, klucz: &str, max: usize, okno_ms: i64) -> bool {
        let teraz = teraz_ms();
        let mut mapa = self.limity.lock().unwrap_or_else(|e| e.into_inner());
        let lista = mapa.entry((nazwa, klucz.to_string())).or_default();
        lista.retain(|t| teraz - t < okno_ms);
        if lista.len() >= max {
            return true;
        }
        lista.push(teraz);
        false
    }

    pub fn posprzataj_limity(&self) {
        let teraz = teraz_ms();
        let mut mapa = self.limity.lock().unwrap_or_else(|e| e.into_inner());
        mapa.retain(|_, l| l.iter().any(|t| teraz - t < DOBA));
    }
}
