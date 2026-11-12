'use strict';
// KaucJuż – minimalny strumieniowy writer ZIP (metoda STORE, bez zależności).
// Pliki są wysyłane kawałkami do odpowiedzi HTTP, więc nie trzymamy ich w pamięci.

const fs = require('node:fs');
const zlib = require('node:zlib');

// zlib.crc32 jest dostępne od Node 22.2; w razie braku własna tablica
let TABELA = null;
function crc32Wlasne(bufor, poprzedni = 0) {
  if (!TABELA) {
    TABELA = new Uint32Array(256);
    for (let n = 0; n < 256; n++) {
      let c = n;
      for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1;
      TABELA[n] = c >>> 0;
    }
  }
  let c = ~poprzedni >>> 0;
  for (let i = 0; i < bufor.length; i++) c = TABELA[(c ^ bufor[i]) & 0xff] ^ (c >>> 8);
  return ~c >>> 0;
}
const crc32 = typeof zlib.crc32 === 'function' ? (b, p) => zlib.crc32(b, p) >>> 0 : crc32Wlasne;

function czasDos(dt) {
  const czas = (dt.getHours() << 11) | (dt.getMinutes() << 5) | (dt.getSeconds() >> 1);
  const rok = Math.max(1980, dt.getFullYear());
  const data = ((rok - 1980) << 9) | ((dt.getMonth() + 1) << 5) | dt.getDate();
  return { czas, data };
}

// out: strumień zapisu (odpowiedź HTTP); zwraca obiekt z metodami dodajBufor / dodajPlik / zakoncz
function utworzZip(out) {
  const wpisy = [];
  let przesuniecie = 0;
  let zamkniety = false;
  out.on('close', () => {
    zamkniety = true;
  });
  const { czas, data } = czasDos(new Date());

  // zapis z obsługą backpressure
  function zapisz(bufor) {
    return new Promise((resolve, reject) => {
      if (zamkniety || out.destroyed) return reject(new Error('Połączenie zamknięte.'));
      przesuniecie += bufor.length;
      if (out.write(bufor)) return resolve();
      const koniec = () => {
        out.off('drain', koniec);
        out.off('close', blad);
        resolve();
      };
      const blad = () => {
        out.off('drain', koniec);
        reject(new Error('Połączenie zamknięte.'));
      };
      out.once('drain', koniec);
      out.once('close', blad);
    });
  }

  function naglowekLokalny(nazwa, flagi, crc, rozmiar) {
    const n = Buffer.from(nazwa, 'utf8');
    const b = Buffer.alloc(30 + n.length);
    b.writeUInt32LE(0x04034b50, 0);
    b.writeUInt16LE(20, 4); // wersja potrzebna
    b.writeUInt16LE(flagi, 6);
    b.writeUInt16LE(0, 8); // STORE
    b.writeUInt16LE(czas, 10);
    b.writeUInt16LE(data, 12);
    b.writeUInt32LE(crc, 14);
    b.writeUInt32LE(rozmiar, 18);
    b.writeUInt32LE(rozmiar, 22);
    b.writeUInt16LE(n.length, 26);
    b.writeUInt16LE(0, 28);
    n.copy(b, 30);
    return b;
  }

  async function dodajBufor(nazwa, bufor) {
    const crc = crc32(bufor);
    const offset = przesuniecie;
    await zapisz(naglowekLokalny(nazwa, 0x0800, crc, bufor.length));
    if (bufor.length) await zapisz(bufor);
    wpisy.push({ nazwa, flagi: 0x0800, crc, rozmiar: bufor.length, offset });
  }

  // plik ze znanym rozmiarem; CRC liczone w locie, wpisane w „data descriptor”
  async function dodajPlik(nazwa, sciezka, rozmiar) {
    const offset = przesuniecie;
    const flagi = 0x0808;
    await zapisz(naglowekLokalny(nazwa, flagi, 0, 0));
    let crc = 0;
    let wyslano = 0;
    const strumien = fs.createReadStream(sciezka);
    try {
      for await (const kawalek of strumien) {
        crc = crc32(kawalek, crc);
        wyslano += kawalek.length;
        await zapisz(kawalek);
      }
    } finally {
      strumien.destroy();
    }
    if (wyslano !== rozmiar) throw new Error('Rozmiar pliku zmienił się w trakcie eksportu.');
    const d = Buffer.alloc(16);
    d.writeUInt32LE(0x08074b50, 0);
    d.writeUInt32LE(crc, 4);
    d.writeUInt32LE(rozmiar, 8);
    d.writeUInt32LE(rozmiar, 12);
    await zapisz(d);
    wpisy.push({ nazwa, flagi, crc, rozmiar, offset });
  }

  async function zakoncz() {
    const poczatekKatalogu = przesuniecie;
    for (const w of wpisy) {
      const n = Buffer.from(w.nazwa, 'utf8');
      const b = Buffer.alloc(46 + n.length);
      b.writeUInt32LE(0x02014b50, 0);
      b.writeUInt16LE(20, 4); // wersja, która utworzyła
      b.writeUInt16LE(20, 6); // wersja potrzebna
      b.writeUInt16LE(w.flagi, 8);
      b.writeUInt16LE(0, 10); // STORE
      b.writeUInt16LE(czas, 12);
      b.writeUInt16LE(data, 14);
      b.writeUInt32LE(w.crc, 16);
      b.writeUInt32LE(w.rozmiar, 20);
      b.writeUInt32LE(w.rozmiar, 24);
      b.writeUInt16LE(n.length, 28);
      b.writeUInt32LE(w.offset, 42);
      n.copy(b, 46);
      await zapisz(b);
    }
    const rozmiarKatalogu = przesuniecie - poczatekKatalogu;
    const e = Buffer.alloc(22);
    e.writeUInt32LE(0x06054b50, 0);
    e.writeUInt16LE(wpisy.length, 8);
    e.writeUInt16LE(wpisy.length, 10);
    e.writeUInt32LE(rozmiarKatalogu, 12);
    e.writeUInt32LE(poczatekKatalogu, 16);
    await zapisz(e);
    await new Promise((resolve) => out.end(resolve));
  }

  return { dodajBufor, dodajPlik, zakoncz };
}

module.exports = { utworzZip, crc32 };
