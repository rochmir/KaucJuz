'use strict';
// KaucJuż – kryptografia: szyfrowanie danych (AES-256-GCM), HMAC, skróty, hasła (scrypt).

const fs = require('node:fs');
const path = require('node:path');
const crypto = require('node:crypto');

const SCRYPT_N = 16384;
const SCRYPT_R = 8;
const SCRYPT_P = 1;

function scryptAsync(haslo, sol, dlugosc) {
  return new Promise((resolve, reject) => {
    crypto.scrypt(haslo, sol, dlugosc, { N: SCRYPT_N, r: SCRYPT_R, p: SCRYPT_P }, (err, klucz) => {
      if (err) reject(err);
      else resolve(klucz);
    });
  });
}

async function hashujHaslo(haslo) {
  const sol = crypto.randomBytes(16);
  const klucz = await scryptAsync(String(haslo), sol, 32);
  return `scrypt$${SCRYPT_N}$${SCRYPT_R}$${SCRYPT_P}$${sol.toString('base64')}$${klucz.toString('base64')}`;
}

async function sprawdzHaslo(haslo, zapis) {
  const c = String(zapis).split('$');
  if (c.length !== 6 || c[0] !== 'scrypt') return false;
  const N = Number(c[1]);
  const r = Number(c[2]);
  const p = Number(c[3]);
  if (N !== SCRYPT_N || r !== SCRYPT_R || p !== SCRYPT_P) return false;
  const sol = Buffer.from(c[4], 'base64');
  const oczekiwany = Buffer.from(c[5], 'base64');
  if (oczekiwany.length !== 32) return false;
  const klucz = await scryptAsync(String(haslo), sol, 32);
  return crypto.timingSafeEqual(klucz, oczekiwany);
}

// poprawny format, losowa zawartość – do wyrównania czasu, gdy konta nie ma
const FALSZYWY_HASH = `scrypt$${SCRYPT_N}$${SCRYPT_R}$${SCRYPT_P}$${crypto.randomBytes(16).toString('base64')}$${crypto.randomBytes(32).toString('base64')}`;

function skrot(tekst) {
  return crypto.createHash('sha256').update(tekst).digest();
}

function losowyToken(bajty) {
  return crypto.randomBytes(bajty).toString('base64url');
}

function wczytajKlucz(DATA_DIR) {
  const env = process.env.KLUCZ_DANYCH;
  let hex;
  if (env) {
    if (!/^[0-9a-fA-F]{64}$/.test(env)) throw new Error('KLUCZ_DANYCH musi mieć dokładnie 64 znaki hex.');
    hex = env;
  } else {
    const plik = path.join(DATA_DIR, 'klucz_danych.hex');
    try {
      hex = fs.readFileSync(plik, 'utf8').trim();
    } catch (e) {
      if (e.code !== 'ENOENT') throw e;
      hex = crypto.randomBytes(32).toString('hex');
      fs.mkdirSync(DATA_DIR, { recursive: true });
      fs.writeFileSync(plik, hex + '\n', { mode: 0o600, flag: 'wx' });
    }
    if (!/^[0-9a-fA-F]{64}$/.test(hex)) throw new Error(`Plik ${plik} nie zawiera klucza hex (64 znaki).`);
    console.warn(
      `${new Date().toISOString()} UWAGA: brak zmiennej KLUCZ_DANYCH – używam klucza z pliku ${plik}. Zrób jego kopię zapasową; bez niego dane w bazie są nie do odczytania.`
    );
  }
  return Buffer.from(hex, 'hex');
}

function utworzKrypto(DATA_DIR) {
  const glowny = wczytajKlucz(DATA_DIR);
  const sol = Buffer.alloc(0);
  const kSzyfr = Buffer.from(crypto.hkdfSync('sha256', glowny, sol, 'kaucjuz-szyfr-v1', 32));
  const kHmac = Buffer.from(crypto.hkdfSync('sha256', glowny, sol, 'kaucjuz-hmac-v1', 32));

  // wynik = IV(12) || TAG(16) || szyfrogram
  function szyfrujBufor(bufor) {
    if (bufor === null || bufor === undefined) return null;
    const b = Buffer.isBuffer(bufor) ? bufor : Buffer.from(bufor);
    const iv = crypto.randomBytes(12);
    const c = crypto.createCipheriv('aes-256-gcm', kSzyfr, iv);
    const dane = Buffer.concat([c.update(b), c.final()]);
    return Buffer.concat([iv, c.getAuthTag(), dane]);
  }

  function odszyfrujBufor(bufor) {
    if (bufor === null || bufor === undefined) return null;
    try {
      const b = Buffer.isBuffer(bufor) ? bufor : Buffer.from(bufor);
      if (b.length < 28) return null;
      const d = crypto.createDecipheriv('aes-256-gcm', kSzyfr, b.subarray(0, 12));
      d.setAuthTag(b.subarray(12, 28));
      return Buffer.concat([d.update(b.subarray(28)), d.final()]);
    } catch {
      return null;
    }
  }

  function szyfruj(tekst) {
    if (tekst === null || tekst === undefined) return null;
    return szyfrujBufor(Buffer.from(String(tekst), 'utf8'));
  }

  function odszyfruj(bufor) {
    const b = odszyfrujBufor(bufor);
    return b === null ? null : b.toString('utf8');
  }

  function hmac(tekst) {
    return crypto.createHmac('sha256', kHmac).update(String(tekst)).digest();
  }

  return { szyfruj, odszyfruj, szyfrujBufor, odszyfrujBufor, hmac, skrot, losowyToken, hashujHaslo, sprawdzHaslo, FALSZYWY_HASH };
}

module.exports = {
  wczytajKlucz,
  utworzKrypto,
  hashujHaslo,
  sprawdzHaslo,
  skrot,
  losowyToken,
  FALSZYWY_HASH,
};
