'use strict';
// KaucJuż – wspólne narzędzia serwera: nagłówki, odpowiedzi, limity, czytanie JSON.

const NAGLOWKI = {
  'Content-Security-Policy':
    "default-src 'self'; img-src 'self' data: blob:; style-src 'self' 'unsafe-inline'; script-src 'self'; connect-src 'self'; form-action 'self'; frame-ancestors 'none'; base-uri 'self'",
  'X-Content-Type-Options': 'nosniff',
  'Referrer-Policy': 'strict-origin-when-cross-origin',
  'Permissions-Policy': 'camera=(), microphone=(), geolocation=()',
};

function log(...a) {
  console.log(new Date().toISOString(), ...a);
}

// ---------- limity (tylko w pamięci; adresy IP nigdy nie trafiają na dysk) ----------
const rejestrLimitow = new Set();
const NAJDLUZSZE_OKNO = 60 * 60 * 1000;

// tworzy mapę limitów objętą okresowym sprzątaniem
function mapaLimitow() {
  const m = new Map();
  rejestrLimitow.add(m);
  return m;
}

// zwraca true, jeśli limit przekroczony; w przeciwnym razie zapisuje próbę
function limit(mapa, klucz, max, oknoMs) {
  const teraz = Date.now();
  const lista = (mapa.get(klucz) || []).filter((t) => teraz - t < oknoMs);
  if (lista.length >= max) {
    mapa.set(klucz, lista);
    return true;
  }
  lista.push(teraz);
  mapa.set(klucz, lista);
  return false;
}

setInterval(() => {
  const teraz = Date.now();
  for (const mapa of rejestrLimitow) {
    for (const [k, lista] of mapa) {
      if (!lista.some((t) => teraz - t < NAJDLUZSZE_OKNO)) mapa.delete(k);
    }
  }
}, 10 * 60 * 1000).unref();

function ipKlienta(req) {
  const cf = req.headers['cf-connecting-ip'];
  return (typeof cf === 'string' && cf) || req.socket.remoteAddress || 'nieznany';
}

// ---------- odpowiedzi ----------
function wyslij(res, kod, tresc, typ, extra) {
  res.writeHead(kod, { ...NAGLOWKI, 'Content-Type': typ, ...extra });
  res.end(tresc);
}

function json(res, kod, obj) {
  wyslij(res, kod, JSON.stringify(obj), 'application/json; charset=utf-8', { 'Cache-Control': 'no-store' });
}

function blad(res, kod, tekst, zamknij) {
  const extra = zamknij ? { Connection: 'close' } : undefined;
  res.writeHead(kod, { ...NAGLOWKI, 'Content-Type': 'application/json; charset=utf-8', 'Cache-Control': 'no-store', ...extra });
  res.end(JSON.stringify({ ok: false, blad: tekst }));
}

// błąd API zgodny z kontraktem: {"ok":false,"kod":...,"blad":...}
function bladApi(res, status, kod, tekst, zamknij) {
  const extra = zamknij ? { Connection: 'close' } : undefined;
  res.writeHead(status, { ...NAGLOWKI, 'Content-Type': 'application/json; charset=utf-8', 'Cache-Control': 'no-store', ...extra });
  res.end(JSON.stringify({ ok: false, kod, blad: tekst }));
}

function bladZeStatusem(status, tekst) {
  const e = new Error(tekst);
  e.status = status;
  return e;
}

// czyta treść żądania jako obiekt JSON; błędy mają pole .status (400 / 413)
function czytajJson(req, maxBajtow = 65536) {
  return new Promise((resolve, reject) => {
    const typ = (req.headers['content-type'] || '').split(';')[0].trim().toLowerCase();
    if (typ !== 'application/json') return reject(bladZeStatusem(400, 'Wymagany nagłówek Content-Type: application/json.'));
    const deklarowane = Number(req.headers['content-length']);
    if (deklarowane > maxBajtow) return reject(bladZeStatusem(413, 'Treść żądania jest za duża.'));
    const kawalki = [];
    let rozmiar = 0;
    let koniec = false;
    req.on('data', (k) => {
      if (koniec) return;
      rozmiar += k.length;
      if (rozmiar > maxBajtow) {
        koniec = true;
        reject(bladZeStatusem(413, 'Treść żądania jest za duża.'));
        return;
      }
      kawalki.push(k);
    });
    req.on('error', () => {
      if (koniec) return;
      koniec = true;
      reject(bladZeStatusem(400, 'Przerwano wysyłanie danych.'));
    });
    req.on('end', () => {
      if (koniec) return;
      koniec = true;
      let d;
      try {
        d = JSON.parse(Buffer.concat(kawalki).toString('utf8'));
      } catch {
        return reject(bladZeStatusem(400, 'Niepoprawny JSON.'));
      }
      if (!d || typeof d !== 'object' || Array.isArray(d)) return reject(bladZeStatusem(400, 'Oczekiwano obiektu JSON.'));
      resolve(d);
    });
  });
}

function czyPoprawnaDataKalendarzowa(str) {
  if (typeof str !== 'string' || !/^\d{4}-\d{2}-\d{2}$/.test(str)) return false;
  const [r, m, d] = str.split('-').map(Number);
  if (m < 1 || m > 12 || d < 1 || d > 31) return false;
  const dt = new Date(Date.UTC(r, m - 1, d));
  return dt.getUTCFullYear() === r && dt.getUTCMonth() === m - 1 && dt.getUTCDate() === d;
}

module.exports = {
  czyPoprawnaDataKalendarzowa,
  NAGLOWKI,
  log,
  mapaLimitow,
  limit,
  ipKlienta,
  wyslij,
  json,
  blad,
  bladApi,
  czytajJson,
};
