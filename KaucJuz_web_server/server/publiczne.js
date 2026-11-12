'use strict';
// KaucJuż – publiczne punkty API: regulamin, najnowsza wersja aplikacji i pobranie APK.

const fs = require('node:fs');
const fsp = require('node:fs/promises');
const path = require('node:path');
const { NAGLOWKI, mapaLimitow, limit, ipKlienta, json, bladApi, log } = require('./wspolne');

const GODZINA = 60 * 60 * 1000;
const LIMIT_APK_IP = 30; // na godzinę

function utworzPubliczne({ db, apkDir }) {
  const limitApk = mapaLimitow();

  const q = {
    regulamin: db.prepare('SELECT wersja, md, utworzono FROM regulamin ORDER BY wersja DESC LIMIT 1'),
    najnowsze: db.prepare(
      'SELECT kod, nazwa, plik, rozmiar, sha256, notatki, krytyczna, utworzono FROM wydania ORDER BY kod DESC LIMIT 1'
    ),
  };

  // dla zapisów na testy: { nazwa, url, rozmiar } albo null
  function najnowszeApk() {
    const w = q.najnowsze.get();
    return w ? { nazwa: w.nazwa, url: '/api/v1/wersja/apk', rozmiar: w.rozmiar } : null;
  }

  function regulamin(req, res) {
    const w = q.regulamin.get();
    if (!w) return bladApi(res, 404, 'NIE_ZNALEZIONO', 'Brak regulaminu.');
    json(res, 200, { ok: true, wersja: w.wersja, md: w.md, zmieniono: w.utworzono });
  }

  function wersja(req, res) {
    const w = q.najnowsze.get();
    json(res, 200, {
      ok: true,
      najnowsza: w
        ? {
            kod: w.kod,
            nazwa: w.nazwa,
            rozmiar: w.rozmiar,
            sha256: w.sha256,
            notatki: w.notatki,
            krytyczna: w.krytyczna === 1,
            data: w.utworzono,
          }
        : null,
    });
  }

  // pojedynczy zakres "bytes=a-b" (także "a-" i "-n"); null = niepoprawny lub niespełnialny
  function zakres(naglowek, rozmiar) {
    const m = /^bytes=(\d*)-(\d*)$/.exec(String(naglowek).trim());
    if (!m || (m[1] === '' && m[2] === '')) return null;
    let od;
    let doo;
    if (m[1] === '') {
      const n = Number(m[2]);
      if (n === 0) return null;
      od = Math.max(0, rozmiar - n);
      doo = rozmiar - 1;
    } else {
      od = Number(m[1]);
      doo = m[2] === '' ? rozmiar - 1 : Math.min(Number(m[2]), rozmiar - 1);
    }
    if (od >= rozmiar || od > doo) return null;
    return { od, doo };
  }

  async function apk(req, res) {
    const head = req.method === 'HEAD';
    const range = req.headers['range'];
    if (!head && limit(limitApk, ipKlienta(req), LIMIT_APK_IP, GODZINA)) {
      return bladApi(res, 429, 'ZA_DUZO_PROB', 'Zbyt wiele pobrań. Spróbuj ponownie później.', true);
    }
    const w = q.najnowsze.get();
    if (!w) return bladApi(res, 404, 'NIE_ZNALEZIONO', 'Brak dostępnej aplikacji.');
    const pelna = path.resolve(apkDir, path.basename(w.plik));
    let st;
    try {
      st = await fsp.stat(pelna);
    } catch {
      log('Brak pliku APK najnowszego wydania');
      return bladApi(res, 404, 'NIE_ZNALEZIONO', 'Brak dostępnej aplikacji.');
    }
    if (!st.isFile()) return bladApi(res, 404, 'NIE_ZNALEZIONO', 'Brak dostępnej aplikacji.');
    const nazwaPliku = `KaucJuz-${String(w.nazwa).replace(/[^A-Za-z0-9._-]/g, '_')}.apk`;
    const naglowki = {
      ...NAGLOWKI,
      'Content-Type': 'application/vnd.android.package-archive',
      'Content-Disposition': `attachment; filename="${nazwaPliku}"`,
      'Accept-Ranges': 'bytes',
      'Cache-Control': 'no-cache',
    };
    let status = 200;
    let od = 0;
    let doo = st.size - 1;
    if (typeof range === 'string' && range.trim() !== '') {
      const z = zakres(range, st.size);
      if (!z) {
        res.writeHead(416, { ...naglowki, 'Content-Range': `bytes */${st.size}`, 'Content-Length': 0 });
        return res.end();
      }
      status = 206;
      od = z.od;
      doo = z.doo;
      naglowki['Content-Range'] = `bytes ${od}-${doo}/${st.size}`;
    }
    naglowki['Content-Length'] = doo - od + 1;
    res.writeHead(status, naglowki);
    if (head || st.size === 0) return res.end();
    const strumien = fs.createReadStream(pelna, { start: od, end: doo });
    strumien.on('error', () => res.destroy());
    res.on('close', () => strumien.destroy());
    strumien.pipe(res);
  }

  async function obsluz(req, res, sciezka) {
    if (sciezka === '/api/v1/regulamin' || sciezka === '/api/v1/wersja') {
      if (req.method !== 'GET') {
        bladApi(res, 405, 'NIEPOPRAWNE_DANE', 'Niedozwolona metoda.');
        return true;
      }
      (sciezka === '/api/v1/regulamin' ? regulamin : wersja)(req, res);
      return true;
    }
    if (sciezka === '/api/v1/wersja/apk') {
      if (req.method !== 'GET' && req.method !== 'HEAD') {
        bladApi(res, 405, 'NIEPOPRAWNE_DANE', 'Niedozwolona metoda.');
        return true;
      }
      await apk(req, res);
      return true;
    }
    return false;
  }

  return { obsluz, najnowszeApk };
}

module.exports = { utworzPubliczne };
