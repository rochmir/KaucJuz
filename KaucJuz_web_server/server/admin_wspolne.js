'use strict';
// KaucJuż – drobne narzędzia wspólne dla modułów panelu admina.

const crypto = require('node:crypto');
const { czyPoprawnaDataKalendarzowa } = require('./wspolne');

const NA_STRONE = 50;
const DZIEN_MS = 86400000;

function staleCzasowoRowne(a, b) {
  if (typeof a !== 'string' || typeof b !== 'string') return false;
  const h1 = crypto.createHash('sha256').update(a).digest();
  const h2 = crypto.createHash('sha256').update(b).digest();
  return crypto.timingSafeEqual(h1, h2);
}

const formatterWarszawa = new Intl.DateTimeFormat('sv-SE', { timeZone: 'Europe/Warsaw' });
const formatterSzczegoly = new Intl.DateTimeFormat('en-US', {
  timeZone: 'Europe/Warsaw',
  hourCycle: 'h23',
  year: 'numeric',
  month: '2-digit',
  day: '2-digit',
  hour: '2-digit',
  minute: '2-digit',
  second: '2-digit',
});

function dataWarszawa(dt = new Date()) {
  return formatterWarszawa.format(dt);
}

function dodajDni(dataStr, n) {
  const [r, m, d] = dataStr.split('-').map(Number);
  return new Date(Date.UTC(r, m - 1, d + n, 12, 0, 0)).toISOString().slice(0, 10);
}

// przesunięcie strefy Europe/Warsaw względem UTC (ms) w danej chwili
function przesuniecieWarszawa(ms) {
  const c = {};
  for (const p of formatterSzczegoly.formatToParts(new Date(ms))) c[p.type] = p.value;
  const jakoUtc = Date.UTC(Number(c.year), Number(c.month) - 1, Number(c.day), Number(c.hour), Number(c.minute), Number(c.second));
  return jakoUtc - Math.floor(ms / 1000) * 1000;
}

// początek (00:00 czasu warszawskiego) dnia RRRR-MM-DD jako ms
function poczatekDnia(dataStr) {
  const utc = Date.UTC(...dataStr.split('-').map((x, i) => (i === 1 ? Number(x) - 1 : Number(x))));
  return utc - przesuniecieWarszawa(utc - 3 * 3600000);
}

// zakres [od, do) w ms z parametrów od/do (RRRR-MM-DD, oba włącznie); zwraca null przy błędnej dacie
function zakresDat(od, doDnia) {
  const wynik = { odMs: null, doMs: null };
  if (od) {
    if (!czyPoprawnaDataKalendarzowa(od)) return null;
    wynik.odMs = poczatekDnia(od);
  }
  if (doDnia) {
    if (!czyPoprawnaDataKalendarzowa(doDnia)) return null;
    wynik.doMs = poczatekDnia(dodajDni(doDnia, 1));
  }
  return wynik;
}

function numerStrony(url) {
  const s = Number(url.searchParams.get('strona'));
  return Number.isInteger(s) && s >= 1 ? s : 1;
}

function paginacja(razem, strona) {
  const stron = Math.max(1, Math.ceil(razem / NA_STRONE));
  const s = Math.min(strona, stron);
  return { strona: s, stron, offset: (s - 1) * NA_STRONE };
}

// „a***@domena” albo „***”, gdy e-maila nie da się odczytać
function maskaEmaila(email) {
  if (typeof email === 'string' && email.includes('@')) {
    const at = email.indexOf('@');
    return (email[0] || '*') + '***@' + email.slice(at + 1);
  }
  return '***';
}

module.exports = {
  NA_STRONE,
  DZIEN_MS,
  staleCzasowoRowne,
  dataWarszawa,
  dodajDni,
  poczatekDnia,
  zakresDat,
  numerStrony,
  paginacja,
  maskaEmaila,
};
