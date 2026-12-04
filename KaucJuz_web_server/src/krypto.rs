//! AES-256-GCM, HMAC, skróty i hasła (scrypt). Format zgodny bajt w bajt z dawnym serwerem Node.

use crate::wspolne::Blad;
use aes_gcm::aead::{Aead, KeyInit};
use aes_gcm::{Aes256Gcm, Key, Nonce};
use base64::engine::general_purpose::{STANDARD, URL_SAFE_NO_PAD};
use base64::Engine;
use hkdf::Hkdf;
use hmac::{Hmac, Mac};
use rand::RngCore;
use sha2::{Digest, Sha256};
use std::io::Write;
use std::path::Path;

const LOG_N: u8 = 14; // N = 16384
const R: u32 = 8;
const P: u32 = 1;

pub struct Krypto {
    szyfr: Aes256Gcm,
    k_hmac: [u8; 32],
    /// poprawny format, losowa zawartość – do wyrównania czasu, gdy konta nie ma
    pub falszywy_hash: String,
}

pub fn losowe(n: usize) -> Vec<u8> {
    let mut b = vec![0; n];
    rand::rngs::OsRng.fill_bytes(&mut b);
    b
}

pub fn losowy_token(bajty: usize) -> String {
    URL_SAFE_NO_PAD.encode(losowe(bajty))
}

pub fn skrot(tekst: &str) -> Vec<u8> {
    Sha256::digest(tekst.as_bytes()).to_vec()
}

pub fn hex(b: &[u8]) -> String {
    b.iter().map(|x| format!("{x:02x}")).collect()
}

fn z_hex(s: &str) -> Option<Vec<u8>> {
    (s.len() == 64 && s.bytes().all(|c| c.is_ascii_hexdigit()))
        .then(|| (0..64).step_by(2).map(|i| u8::from_str_radix(&s[i..i + 2], 16).unwrap()).collect())
}

fn klucz_scrypt(haslo: &str, sol: &[u8]) -> Option<[u8; 32]> {
    let parametry = scrypt::Params::new(LOG_N, R, P, 32).ok()?;
    let mut klucz = [0u8; 32];
    scrypt::scrypt(haslo.as_bytes(), sol, &parametry, &mut klucz).ok()?;
    Some(klucz)
}

fn zapis_hasla(sol: &[u8], klucz: &[u8]) -> String {
    format!("scrypt$16384$8$1${}${}", STANDARD.encode(sol), STANDARD.encode(klucz))
}

pub async fn hashuj_haslo(haslo: String) -> Result<String, Blad> {
    tokio::task::spawn_blocking(move || {
        let sol = losowe(16);
        klucz_scrypt(&haslo, &sol).map(|k| zapis_hasla(&sol, &k))
    })
    .await
    .map_err(Blad::serwer)?
    .ok_or_else(|| Blad::serwer("scrypt"))
}

pub async fn sprawdz_haslo(haslo: String, zapis: String) -> bool {
    tokio::task::spawn_blocking(move || {
        let c: Vec<&str> = zapis.split('$').collect();
        if c.len() != 6 || c[..4] != ["scrypt", "16384", "8", "1"] {
            return false;
        }
        let (Ok(sol), Ok(oczekiwany)) = (STANDARD.decode(c[4]), STANDARD.decode(c[5])) else { return false };
        let Some(klucz) = klucz_scrypt(&haslo, &sol) else { return false };
        stale_rowne(&klucz, &oczekiwany)
    })
    .await
    .unwrap_or(false)
}

/// porównanie w stałym czasie (przy równej długości)
pub fn stale_rowne(a: &[u8], b: &[u8]) -> bool {
    a.len() == b.len() && a.iter().zip(b).fold(0u8, |r, (x, y)| r | (x ^ y)) == 0
}

fn wczytaj_klucz(data_dir: &Path) -> Result<Vec<u8>, String> {
    if let Ok(env) = std::env::var("KLUCZ_DANYCH") {
        if !env.is_empty() {
            return z_hex(&env).ok_or_else(|| "KLUCZ_DANYCH musi mieć dokładnie 64 znaki hex.".into());
        }
    }
    let plik = data_dir.join("klucz_danych.hex");
    let tekst = match std::fs::read_to_string(&plik) {
        Ok(t) => t.trim().to_string(),
        Err(e) if e.kind() == std::io::ErrorKind::NotFound => {
            let nowy = hex(&losowe(32));
            std::fs::create_dir_all(data_dir).map_err(|e| e.to_string())?;
            let mut opcje = std::fs::OpenOptions::new();
            opcje.write(true).create_new(true);
            #[cfg(unix)]
            std::os::unix::fs::OpenOptionsExt::mode(&mut opcje, 0o600);
            opcje
                .open(&plik)
                .and_then(|mut f| writeln!(f, "{nowy}"))
                .map_err(|e| e.to_string())?;
            nowy
        }
        Err(e) => return Err(e.to_string()),
    };
    let klucz = z_hex(&tekst).ok_or_else(|| format!("Plik {} nie zawiera klucza hex (64 znaki).", plik.display()))?;
    crate::wspolne::log(format!(
        "UWAGA: brak zmiennej KLUCZ_DANYCH – używam klucza z pliku {}. Zrób jego kopię zapasową; bez niego dane w bazie są nie do odczytania.",
        plik.display()
    ));
    Ok(klucz)
}

impl Krypto {
    pub fn nowe(data_dir: &Path) -> Result<Krypto, String> {
        let hkdf = Hkdf::<Sha256>::new(Some(&[]), &wczytaj_klucz(data_dir)?);
        let (mut k_szyfr, mut k_hmac) = ([0u8; 32], [0u8; 32]);
        hkdf.expand(b"kaucjuz-szyfr-v1", &mut k_szyfr).map_err(|e| e.to_string())?;
        hkdf.expand(b"kaucjuz-hmac-v1", &mut k_hmac).map_err(|e| e.to_string())?;
        Ok(Krypto {
            szyfr: Aes256Gcm::new(Key::<Aes256Gcm>::from_slice(&k_szyfr)),
            k_hmac,
            falszywy_hash: zapis_hasla(&losowe(16), &losowe(32)),
        })
    }

    /// wynik = IV(12) || TAG(16) || szyfrogram
    pub fn szyfruj_bufor(&self, dane: &[u8]) -> Vec<u8> {
        let iv = losowe(12);
        // biblioteka zwraca szyfrogram || tag
        let mut s = self.szyfr.encrypt(Nonce::from_slice(&iv), dane).expect("szyfrowanie AES-GCM");
        let tag = s.split_off(s.len() - 16);
        [iv, tag, s].concat()
    }

    pub fn odszyfruj_bufor(&self, b: &[u8]) -> Option<Vec<u8>> {
        if b.len() < 28 {
            return None;
        }
        let polaczone = [&b[28..], &b[12..28]].concat();
        self.szyfr.decrypt(Nonce::from_slice(&b[..12]), polaczone.as_slice()).ok()
    }

    pub fn szyfruj(&self, tekst: &str) -> Vec<u8> {
        self.szyfruj_bufor(tekst.as_bytes())
    }

    /// None dla None (NULL w bazie) i dla niepoprawnych danych
    pub fn odszyfruj(&self, b: Option<&[u8]>) -> Option<String> {
        b.and_then(|b| self.odszyfruj_bufor(b)).map(|v| String::from_utf8_lossy(&v).into_owned())
    }

    pub fn hmac(&self, tekst: &str) -> Vec<u8> {
        let mut m = <Hmac<Sha256> as Mac>::new_from_slice(&self.k_hmac).expect("klucz HMAC");
        m.update(tekst.as_bytes());
        m.finalize().into_bytes().to_vec()
    }
}
