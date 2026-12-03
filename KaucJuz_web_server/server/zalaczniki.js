'use strict';
// KaucJuż – załączniki do zgłoszeń: walidacja sygnatury, szyfrowane przechowywanie w DATA_DIR, kasowanie.

const fs = require('node:fs');
const fsp = require('node:fs/promises');
const path = require('node:path');
const crypto = require('node:crypto');
const { transakcja } = require('./db');

const MAX_ZALACZNIKOW = 5;
const MAX_ROZMIAR_ZALACZNIKA = 10 * 1024 * 1024; // 10 485 760 B
const SZYFR_NARZUT = 28; // AES-256-GCM: IV(12) + TAG(16)
const TYPY_DOZWOLONE = Object.freeze({
  'image/jpeg': 'jpg',
  'image/png': 'png',
  'image/webp': 'webp',
  'video/mp4': 'mp4',
});
const MIN_ROZMIAR_SYGNATURY = Object.freeze({
  'image/jpeg': 4,
  'image/png': 8,
  'image/webp': 12,
  'video/mp4': 12,
});
const PNG_SYGNATURA = Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]);
const REGEX_PLIK = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\.enc$/i;

function sprawdzPoczatek(typ, bufor) {
  if (typ === 'image/jpeg') {
    if (bufor.length < 3) return null;
    return bufor[0] === 0xff && bufor[1] === 0xd8 && bufor[2] === 0xff;
  }
  if (typ === 'image/png') {
    if (bufor.length < 8) return null;
    return bufor.subarray(0, 8).equals(PNG_SYGNATURA);
  }
  if (typ === 'image/webp') {
    if (bufor.length < 12) return null;
    return bufor.subarray(0, 4).toString('ascii') === 'RIFF' && bufor.subarray(8, 12).toString('ascii') === 'WEBP';
  }
  if (typ === 'video/mp4') {
    if (bufor.length < 12) return null;
    return bufor.subarray(4, 8).toString('ascii') === 'ftyp';
  }
  return false;
}

function sprawdzSygnature(typ, bufor) {
  if (!Buffer.isBuffer(bufor)) return false;
  const min = MIN_ROZMIAR_SYGNATURY[typ];
  if (!min || bufor.length < min) return false;
  return sprawdzPoczatek(typ, bufor) === true;
}

function utworzZalaczniki({ db, krypto, katalog, tmpDir, stan }) {
  const bazowyKatalog = path.resolve(katalog);
  const katalogTmp = path.resolve(tmpDir);

  const q = {
    dlaZgloszenia: db.prepare(
      'SELECT id, typ, rozmiar, utworzono FROM zgloszenia_zalaczniki WHERE zgloszenie_id = ? ORDER BY utworzono ASC, id ASC'
    ),
    jeden: db.prepare(
      'SELECT id, zgloszenie_id, plik, typ, rozmiar, utworzono FROM zgloszenia_zalaczniki WHERE id = ? AND zgloszenie_id = ?'
    ),
    plikiZgloszenia: db.prepare('SELECT plik FROM zgloszenia_zalaczniki WHERE zgloszenie_id = ?'),
    usunZgloszenia: db.prepare('DELETE FROM zgloszenia_zalaczniki WHERE zgloszenie_id = ?'),
    plikiUzytkownika: db.prepare(
      `SELECT zz.plik FROM zgloszenia_zalaczniki zz
       JOIN zgloszenia z ON z.id = zz.zgloszenie_id
       WHERE z.uzytkownik_id = ?`
    ),
    usunUzytkownika: db.prepare(
      `DELETE FROM zgloszenia_zalaczniki
       WHERE zgloszenie_id IN (SELECT id FROM zgloszenia WHERE uzytkownik_id = ?)`
    ),
  };

  function sciezkaPliku(nazwaPliku) {
    if (typeof nazwaPliku !== 'string' || !REGEX_PLIK.test(nazwaPliku)) return null;
    const pelna = path.resolve(bazowyKatalog, nazwaPliku);
    return pelna.startsWith(bazowyKatalog + path.sep) ? pelna : null;
  }

  async function zapiszPlik(bufor) {
    const id = crypto.randomUUID();
    const plik = `${id}.enc`;
    const pelna = sciezkaPliku(plik);
    if (!pelna) throw new Error('Niepoprawna ścieżka załącznika');
    const zaszyfrowany = krypto.szyfrujBufor(bufor);
    const tmp = path.join(katalogTmp, `${crypto.randomUUID()}.part`);
    await fsp.mkdir(bazowyKatalog, { recursive: true });
    await fsp.mkdir(katalogTmp, { recursive: true });
    try {
      await fsp.writeFile(tmp, zaszyfrowany, { flag: 'wx', mode: 0o600 });
      await fsp.rename(tmp, pelna);
    } catch (e) {
      await fsp.unlink(tmp).catch(() => {});
      throw e;
    }
    return { id, plik, rozmiarZaszyfrowany: zaszyfrowany.length };
  }

  async function odczytajPlik(wiersz) {
    const pelna = sciezkaPliku(wiersz.plik);
    if (!pelna) return { blad: 404 };
    let zaszyfrowany;
    try {
      zaszyfrowany = await fsp.readFile(pelna);
    } catch (e) {
      if (e && e.code === 'ENOENT') return { blad: 404 };
      return { blad: 500 };
    }
    const odszyfrowany = krypto.odszyfrujBufor(zaszyfrowany);
    if (!odszyfrowany) return { blad: 500 };
    return { bufor: odszyfrowany };
  }

  function listaDlaZgloszenia(zgloszenieId) {
    return q.dlaZgloszenia.all(zgloszenieId);
  }

  function listaDlaZgloszen(ids) {
    const mapa = new Map();
    if (!ids.length) return mapa;
    const miejsca = ids.map(() => '?').join(', ');
    const wiersze = db
      .prepare(
        `SELECT id, zgloszenie_id, typ, rozmiar, utworzono
         FROM zgloszenia_zalaczniki
         WHERE zgloszenie_id IN (${miejsca})
         ORDER BY utworzono ASC, id ASC`
      )
      .all(...ids);
    for (const w of wiersze) {
      let lista = mapa.get(w.zgloszenie_id);
      if (!lista) {
        lista = [];
        mapa.set(w.zgloszenie_id, lista);
      }
      lista.push({ id: w.id, typ: w.typ, rozmiar: w.rozmiar, utworzono: w.utworzono });
    }
    return mapa;
  }

  // Wywoływać wewnątrz transakcji SQLite.
  function usunWierszeDlaZgloszenia(zgloszenieId) {
    const pliki = q.plikiZgloszenia.all(zgloszenieId).map((w) => w.plik);
    if (pliki.length) q.usunZgloszenia.run(zgloszenieId);
    return pliki;
  }

  // Wywoływać wewnątrz transakcji SQLite PRZED usunięciem wiersza użytkownika (zgloszenia ma ON DELETE SET NULL).
  function usunWierszeDlaUzytkownika(uzytkownikId) {
    const pliki = q.plikiUzytkownika.all(uzytkownikId).map((w) => w.plik);
    if (pliki.length) q.usunUzytkownika.run(uzytkownikId);
    return pliki;
  }

  async function usunPlikiZDysku(pliki) {
    for (const nazwa of pliki) {
      const pelna = sciezkaPliku(nazwa);
      if (!pelna) continue;
      try {
        const st = await fsp.stat(pelna);
        await fsp.unlink(pelna);
        if (stan && typeof stan.odejmijBajty === 'function') stan.odejmijBajty(st.size);
      } catch {
        /* brak pliku lub błąd odczytu stat – ignorujemy przy sprzątaniu */
      }
    }
  }

  async function usunDlaZgloszenia(zgloszenieId) {
    const pliki = transakcja(db, () => usunWierszeDlaZgloszenia(zgloszenieId));
    if (pliki.length) await usunPlikiZDysku(pliki);
  }

  async function usunDlaUzytkownika(uzytkownikId) {
    const pliki = transakcja(db, () => usunWierszeDlaUzytkownika(uzytkownikId));
    if (pliki.length) await usunPlikiZDysku(pliki);
  }

  function dodajBajty(n) {
    if (stan && typeof stan.dodajBajty === 'function') stan.dodajBajty(n);
  }

  function odejmijBajty(n) {
    if (stan && typeof stan.odejmijBajty === 'function') stan.odejmijBajty(n);
  }

  function maMiejsce(n) {
    return !stan || typeof stan.maMiejsce !== 'function' || stan.maMiejsce(n);
  }

  function pobierzWiersz(zgloszenieId, zalacznikId) {
    return q.jeden.get(zalacznikId, zgloszenieId);
  }

  return {
    listaDlaZgloszenia,
    listaDlaZgloszen,
    pobierzWiersz,
    zapiszPlik,
    odczytajPlik,
    usunWierszeDlaZgloszenia,
    usunWierszeDlaUzytkownika,
    usunPlikiZDysku,
    usunDlaZgloszenia,
    usunDlaUzytkownika,
    dodajBajty,
    odejmijBajty,
    maMiejsce,
  };
}

module.exports = {
  MAX_ZALACZNIKOW,
  MAX_ROZMIAR_ZALACZNIKA,
  SZYFR_NARZUT,
  TYPY_DOZWOLONE,
  sprawdzPoczatek,
  sprawdzSygnature,
  utworzZalaczniki,
};
