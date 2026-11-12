'use strict';
// KaucJuż – panel admina: wydania aplikacji (APK) – lista, wgrywanie strumieniowe, pobieranie z Range, usuwanie.

const fs = require('node:fs');
const fsp = require('node:fs/promises');
const path = require('node:path');
const crypto = require('node:crypto');
const { NAGLOWKI, log, json, bladApi } = require('./wspolne');

const MAX_APK = 200 * 1024 * 1024; // 200 MB
const MAX_KOD = 2100000000; // granica versionCode w Androidzie
const REGEX_NAZWA = /^[0-9A-Za-z._-]{1,30}$/;
const REGEX_PLIK = /^[0-9a-f-]{36}\.apk$/;
const TYPY_APK = ['application/vnd.android.package-archive', 'application/octet-stream'];

function utworzWydania({ db, sciezki, maksBajtow = MAX_APK }) {
  const katalog = path.resolve(sciezki.APK_DIR);

  // sprzątanie niedokończonych wgrań po awarii
  fsp
    .readdir(katalog)
    .then((pliki) => Promise.all(pliki.filter((f) => /^\.tmp-.+\.part$/.test(f)).map((f) => fsp.unlink(path.join(katalog, f)).catch(() => {}))))
    .catch(() => {});

  function opisz(w, najnowszyKod) {
    return {
      id: w.id,
      kod: w.kod,
      nazwa: w.nazwa,
      rozmiar: w.rozmiar,
      sha256: w.sha256,
      notatki: w.notatki,
      krytyczna: w.krytyczna === 1,
      utworzono: w.utworzono,
      najnowsze: w.kod === najnowszyKod,
    };
  }

  function lista(req, res) {
    const wiersze = db.prepare('SELECT * FROM wydania ORDER BY kod DESC').all();
    const najnowszy = wiersze.length ? wiersze[0].kod : null;
    json(res, 200, { ok: true, wydania: wiersze.map((w) => opisz(w, najnowszy)) });
  }

  // błąd z zamknięciem połączenia (nie czytamy dalej treści żądania)
  function odrzuc(req, res, status, kod, tekst) {
    bladApi(res, status, kod, tekst, true);
    res.on('finish', () => req.destroy());
  }

  async function wgraj(req, res, sesja) {
    const url = new URL(req.url, 'http://localhost');
    const nazwa = url.searchParams.get('nazwa') || '';
    const kodTekst = url.searchParams.get('kod') || '';
    const krytycznaTekst = url.searchParams.get('krytyczna') || '0';
    const notatki = url.searchParams.get('notatki') || '';
    if (!REGEX_NAZWA.test(nazwa)) {
      return odrzuc(req, res, 400, 'NIEPOPRAWNE_DANE', 'Nazwa wersji: 1-30 znaków (litery, cyfry, kropka, myślnik, podkreślnik).');
    }
    if (!/^\d{1,10}$/.test(kodTekst) || Number(kodTekst) < 1 || Number(kodTekst) > MAX_KOD) {
      return odrzuc(req, res, 400, 'NIEPOPRAWNE_DANE', 'Kod wersji musi być dodatnią liczbą całkowitą.');
    }
    const kod = Number(kodTekst);
    if (krytycznaTekst !== '0' && krytycznaTekst !== '1') {
      return odrzuc(req, res, 400, 'NIEPOPRAWNE_DANE', 'Pole "krytyczna" musi mieć wartość 0 lub 1.');
    }
    if (notatki.length > 2000) return odrzuc(req, res, 400, 'NIEPOPRAWNE_DANE', 'Notatki mogą mieć maksymalnie 2000 znaków.');
    const maks = db.prepare('SELECT MAX(kod) AS m FROM wydania').get().m;
    if (maks !== null && kod <= maks) {
      return odrzuc(req, res, 400, 'NIEPOPRAWNE_DANE', `Kod wersji musi być większy od dotychczasowego maksimum (${maks}).`);
    }
    const typ = (req.headers['content-type'] || '').split(';')[0].trim().toLowerCase();
    if (!TYPY_APK.includes(typ)) return odrzuc(req, res, 415, 'NIEPOPRAWNE_DANE', 'Wymagany Content-Type: application/vnd.android.package-archive.');
    const deklarowane = Number(req.headers['content-length']);
    if (deklarowane > maksBajtow) return odrzuc(req, res, 413, 'NIEPOPRAWNE_DANE', 'Plik jest za duży (maksymalnie 200 MB).');

    await fsp.mkdir(katalog, { recursive: true });
    const tmp = path.join(katalog, `.tmp-${crypto.randomUUID()}.part`);
    const hash = crypto.createHash('sha256');
    let rozmiar = 0;
    let poczatek = Buffer.alloc(0);
    let blad = null; // { status, kod, tekst }
    const plik = fs.createWriteStream(tmp, { flags: 'wx' });
    const sprzatnij = () => fsp.unlink(tmp).catch(() => {});

    const wynik = await new Promise((resolve) => {
      let zakonczono = false;
      const koniec = (v) => {
        if (zakonczono) return;
        zakonczono = true;
        resolve(v);
      };
      const przerwij = (status, kodBledu, tekst) => {
        if (blad) return;
        blad = { status, kod: kodBledu, tekst };
        plik.destroy();
        koniec(null);
      };
      req.on('data', (kawalek) => {
        if (blad) return;
        rozmiar += kawalek.length;
        if (rozmiar > maksBajtow) return przerwij(413, 'NIEPOPRAWNE_DANE', 'Plik jest za duży (maksymalnie 200 MB).');
        if (poczatek.length < 4) {
          poczatek = Buffer.concat([poczatek, kawalek.subarray(0, 4 - poczatek.length)]);
          if (poczatek.length === 4 && poczatek.compare(Buffer.from([0x50, 0x4b, 0x03, 0x04])) !== 0) {
            return przerwij(400, 'NIEPOPRAWNE_DANE', 'To nie wygląda na plik APK (brak nagłówka ZIP).');
          }
        }
        hash.update(kawalek);
        if (!plik.write(kawalek)) {
          req.pause();
          plik.once('drain', () => req.resume());
        }
      });
      req.on('aborted', () => przerwij(400, 'NIEPOPRAWNE_DANE', 'Przerwano wysyłanie danych.'));
      req.on('error', () => przerwij(400, 'NIEPOPRAWNE_DANE', 'Przerwano wysyłanie danych.'));
      plik.on('error', () => przerwij(500, 'BLAD_SERWERA', 'Nie udało się zapisać pliku.'));
      req.on('end', () => {
        if (blad) return;
        plik.end(() => koniec(true));
      });
    });

    if (!wynik) {
      await sprzatnij();
      if (blad.status === 500) return bladApi(res, 500, blad.kod, blad.tekst);
      return odrzuc(req, res, blad.status, blad.kod, blad.tekst);
    }
    if (rozmiar < 4 || poczatek.length < 4 || poczatek.compare(Buffer.from([0x50, 0x4b, 0x03, 0x04])) !== 0) {
      await sprzatnij();
      return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'To nie wygląda na plik APK (brak nagłówka ZIP).');
    }

    const id = crypto.randomUUID();
    const nazwaPliku = `${id}.apk`;
    try {
      await fsp.rename(tmp, path.join(katalog, nazwaPliku));
    } catch {
      await sprzatnij();
      return bladApi(res, 500, 'BLAD_SERWERA', 'Nie udało się zapisać pliku.');
    }
    const w = {
      id,
      kod,
      nazwa,
      plik: nazwaPliku,
      rozmiar,
      sha256: hash.digest('hex'),
      notatki,
      krytyczna: krytycznaTekst === '1' ? 1 : 0,
      utworzono: Date.now(),
    };
    try {
      // kod musi nadal być większy od maksimum (równoległe wgranie) – UNIQUE(kod) pilnuje tego dodatkowo
      const m = db.prepare('SELECT MAX(kod) AS m FROM wydania').get().m;
      if (m !== null && kod <= m) throw new Error('KOD');
      db.prepare(
        `INSERT INTO wydania (id, kod, nazwa, plik, rozmiar, sha256, notatki, krytyczna, utworzono, autor_id)
         VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`
      ).run(w.id, w.kod, w.nazwa, w.plik, w.rozmiar, w.sha256, w.notatki, w.krytyczna, w.utworzono, sesja.uzytkownikId);
    } catch {
      await fsp.unlink(path.join(katalog, nazwaPliku)).catch(() => {});
      return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Kod wersji jest już zajęty lub nieaktualny.');
    }
    log('Admin: wgrano wydanie aplikacji');
    json(res, 201, { ok: true, wydanie: opisz(w, kod) });
  }

  function sciezkaPliku(w) {
    if (!REGEX_PLIK.test(w.plik)) return null;
    const pelna = path.resolve(katalog, w.plik);
    return pelna.startsWith(katalog + path.sep) ? pelna : null;
  }

  async function usun(req, res, id) {
    const w = db.prepare('SELECT * FROM wydania WHERE id = ?').get(id);
    if (!w) return bladApi(res, 404, 'NIE_ZNALEZIONO', 'Wydanie nie istnieje.');
    db.prepare('DELETE FROM wydania WHERE id = ?').run(id);
    const pelna = sciezkaPliku(w);
    if (pelna) await fsp.unlink(pelna).catch(() => {});
    json(res, 200, { ok: true });
  }

  // pobranie APK strumieniem, z obsługą jednego zakresu Range
  async function pobierz(req, res, id) {
    const w = db.prepare('SELECT * FROM wydania WHERE id = ?').get(id);
    if (!w) return bladApi(res, 404, 'NIE_ZNALEZIONO', 'Wydanie nie istnieje.');
    const pelna = sciezkaPliku(w);
    let st;
    try {
      st = pelna ? await fsp.stat(pelna) : null;
    } catch {
      st = null;
    }
    if (!st || !st.isFile()) return bladApi(res, 404, 'NIE_ZNALEZIONO', 'Plik APK nie został znaleziony.');
    const rozmiar = st.size;
    const naglowki = {
      ...NAGLOWKI,
      'Content-Type': 'application/vnd.android.package-archive',
      'Content-Disposition': `attachment; filename="KaucJuz-${w.nazwa}.apk"`,
      'Accept-Ranges': 'bytes',
      'Cache-Control': 'private, no-store',
    };
    let start = 0;
    let koniec = rozmiar - 1;
    let status = 200;
    const zakres = req.headers['range'];
    if (typeof zakres === 'string') {
      const m = /^bytes=(\d*)-(\d*)$/.exec(zakres.trim());
      if (!m || (m[1] === '' && m[2] === '')) {
        res.writeHead(416, { ...naglowki, 'Content-Range': `bytes */${rozmiar}` });
        return res.end();
      }
      if (m[1] === '') {
        const n = Number(m[2]);
        if (n === 0) {
          res.writeHead(416, { ...naglowki, 'Content-Range': `bytes */${rozmiar}` });
          return res.end();
        }
        start = Math.max(0, rozmiar - n);
      } else {
        start = Number(m[1]);
        if (m[2] !== '') koniec = Math.min(Number(m[2]), rozmiar - 1);
      }
      if (start >= rozmiar || start > koniec) {
        res.writeHead(416, { ...naglowki, 'Content-Range': `bytes */${rozmiar}` });
        return res.end();
      }
      status = 206;
      naglowki['Content-Range'] = `bytes ${start}-${koniec}/${rozmiar}`;
    }
    naglowki['Content-Length'] = koniec - start + 1;
    res.writeHead(status, naglowki);
    if (req.method === 'HEAD') return res.end();
    const strumien = fs.createReadStream(pelna, { start, end: koniec });
    strumien.on('error', () => res.destroy());
    res.on('close', () => strumien.destroy());
    strumien.pipe(res);
  }

  return { lista, wgraj, usun, pobierz };
}

module.exports = { utworzWydania };
