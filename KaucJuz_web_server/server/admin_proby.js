'use strict';
// KaucJuż – panel admina: zdjęcia do nauki (proby_nauki): lista, ramki, status, eksport COCO (ZIP).
// Zdjęcia są anonimowe (bez konta); dane i ramki są wyłącznie z opt-in „Pomagam uczyć KaucJuż”.

const fs = require('node:fs');
const fsp = require('node:fs/promises');
const path = require('node:path');
const { NAGLOWKI, log, json, bladApi, czytajJson, czyPoprawnaDataKalendarzowa } = require('./wspolne');
const { utworzZip } = require('./admin_zip');
const { NA_STRONE, zakresDat, numerStrony, paginacja } = require('./admin_wspolne');

const REGEX_ID = /^[0-9a-f-]{36}$/;
const REGEX_PLIK = /^[0-9a-f-]{36}\.jpg$/i;
const REGEX_DZIEN = /^\d{4}-\d{2}-\d{2}$/;
const STATUSY = ['nowe', 'zweryfikowane', 'odrzucone'];
const POLA = ['siec', 'kwota', 'dataWydania', 'termin', 'kod']; // kolejność = id kategorii COCO (od 1)
const MAX_RAMEK = 10;
const MAX_ZDJEC_W_ZIP = 20000;

// rozmiar JPEG z nagłówka SOF; zwraca { szerokosc, wysokosc } albo null
function wymiaryJpeg(buf) {
  if (buf.length < 4 || buf[0] !== 0xff || buf[1] !== 0xd8) return null;
  let i = 2;
  while (i + 4 <= buf.length) {
    if (buf[i] !== 0xff) return null;
    while (i < buf.length && buf[i] === 0xff) i++;
    const m = buf[i];
    i++;
    if (m === 0xd8 || m === 0x01 || (m >= 0xd0 && m <= 0xd7)) continue;
    if (m === 0xd9 || m === 0xda) return null;
    if (i + 2 > buf.length) return null;
    const dl = buf.readUInt16BE(i);
    if (m >= 0xc0 && m <= 0xcf && m !== 0xc4 && m !== 0xc8 && m !== 0xcc) {
      if (i + 7 > buf.length) return null;
      const wysokosc = buf.readUInt16BE(i + 3);
      const szerokosc = buf.readUInt16BE(i + 5);
      return szerokosc > 0 && wysokosc > 0 ? { szerokosc, wysokosc } : null;
    }
    if (dl < 2) return null;
    i += dl;
  }
  return null;
}

async function wymiaryPliku(sciezka) {
  let fh;
  try {
    fh = await fsp.open(sciezka, 'r');
    const buf = Buffer.alloc(1024 * 1024);
    const { bytesRead } = await fh.read(buf, 0, buf.length, 0);
    return wymiaryJpeg(buf.subarray(0, bytesRead));
  } catch {
    return null;
  } finally {
    if (fh) await fh.close().catch(() => {});
  }
}

function czyLiczba01(x) {
  return typeof x === 'number' && Number.isFinite(x) && x >= 0 && x <= 1;
}

function parsujJson(tekst, domyslna) {
  if (!tekst) return domyslna;
  try {
    return JSON.parse(tekst);
  } catch {
    return domyslna;
  }
}

function utworzProby({ db, sciezki, stan, uniewaznCache }) {
  const q = {
    wszystkieId: db.prepare('SELECT id, dzien FROM proby_nauki'),
    wstaw: db.prepare(
      `INSERT OR IGNORE INTO proby_nauki (id, dzien, dane, pola, szerokosc, wysokosc, status, utworzono, zweryfikowano)
       VALUES (?, ?, NULL, NULL, ?, ?, 'nowe', ?, NULL)`
    ),
    usunWiersz: db.prepare('DELETE FROM proby_nauki WHERE id = ?'),
    jeden: db.prepare('SELECT * FROM proby_nauki WHERE id = ?'),
    siec: db.prepare('SELECT id FROM sieci WHERE id = ?'),
  };

  function opisz(w) {
    const dane = parsujJson(w.dane, null);
    const pola = parsujJson(w.pola, []);
    return {
      id: w.id,
      dzien: w.dzien,
      status: w.status,
      dane: dane && typeof dane === 'object' ? dane : null,
      pola: Array.isArray(pola) ? pola : [],
      szerokosc: w.szerokosc ?? null,
      wysokosc: w.wysokosc ?? null,
      utworzono: w.utworzono,
      zweryfikowano: w.zweryfikowano ?? null,
    };
  }

  function sciezkaZdjecia(dzien, id) {
    if (!REGEX_DZIEN.test(dzien) || !REGEX_ID.test(id)) return null;
    const pelna = path.resolve(sciezki.ZDJECIA_DIR, dzien, id + '.jpg');
    if (!pelna.startsWith(path.resolve(sciezki.ZDJECIA_DIR) + path.sep)) return null;
    return pelna;
  }

  // dopisuje zdjęcia z dysku bez wiersza w tabeli (sprzed 0.3 albo wgrane bez danych) i usuwa wiersze bez pliku
  async function synchronizuj() {
    let dni;
    try {
      dni = await fsp.readdir(sciezki.ZDJECIA_DIR, { withFileTypes: true });
    } catch {
      return; // nie umiemy odczytać katalogu – nie ruszamy bazy
    }
    const znane = new Set(q.wszystkieId.all().map((w) => w.id));
    const naDysku = new Set();
    for (const d of dni) {
      if (!d.isDirectory() || !REGEX_DZIEN.test(d.name)) continue;
      let pliki;
      try {
        pliki = await fsp.readdir(path.join(sciezki.ZDJECIA_DIR, d.name), { withFileTypes: true });
      } catch {
        return; // niepełny odczyt – nie kasujemy wierszy
      }
      for (const p of pliki) {
        if (!p.isFile() || !REGEX_PLIK.test(p.name)) continue;
        const id = p.name.slice(0, -4).toLowerCase();
        naDysku.add(id);
        if (znane.has(id)) continue;
        const pelna = path.join(sciezki.ZDJECIA_DIR, d.name, p.name);
        const st = await fsp.stat(pelna).catch(() => null);
        if (!st) continue;
        const wym = await wymiaryPliku(pelna);
        q.wstaw.run(id, d.name, wym ? wym.szerokosc : null, wym ? wym.wysokosc : null, Math.floor(st.mtimeMs));
      }
    }
    for (const id of znane) {
      if (!naDysku.has(id)) q.usunWiersz.run(id);
    }
  }

  async function lista(req, res) {
    const url = new URL(req.url, 'http://localhost');
    const status = url.searchParams.get('status') || '';
    const siec = url.searchParams.get('siec') || '';
    if (status && !STATUSY.includes(status)) return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Niepoprawny status.');
    if (siec && !/^[a-z0-9_]{2,30}$/.test(siec)) return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Niepoprawna sieć.');
    const zakres = zakresDat(url.searchParams.get('od'), url.searchParams.get('do'));
    if (!zakres) return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Daty muszą mieć format RRRR-MM-DD.');

    await synchronizuj();

    const warunki = [];
    const parametry = [];
    if (status) {
      warunki.push('status = ?');
      parametry.push(status);
    }
    if (siec) {
      warunki.push("json_extract(CASE WHEN json_valid(dane) THEN dane ELSE '{}' END, '$.siec') = ?");
      parametry.push(siec);
    }
    if (zakres.odMs !== null) {
      warunki.push('utworzono >= ?');
      parametry.push(zakres.odMs);
    }
    if (zakres.doMs !== null) {
      warunki.push('utworzono < ?');
      parametry.push(zakres.doMs);
    }
    const where = warunki.length ? 'WHERE ' + warunki.join(' AND ') : '';
    const razem = db.prepare(`SELECT COUNT(*) AS n FROM proby_nauki ${where}`).get(...parametry).n;
    const p = paginacja(razem, numerStrony(url));
    const wiersze = db
      .prepare(`SELECT * FROM proby_nauki ${where} ORDER BY utworzono DESC, id LIMIT ? OFFSET ?`)
      .all(...parametry, NA_STRONE, p.offset);
    json(res, 200, { ok: true, strona: p.strona, stron: p.stron, razem, proby: wiersze.map(opisz) });
  }

  async function zdjecie(req, res, id) {
    const w = q.jeden.get(id);
    if (!w) return bladApi(res, 404, 'NIE_ZNALEZIONO', 'Zdjęcie nie istnieje.');
    const pelna = sciezkaZdjecia(w.dzien, id);
    if (!pelna) return bladApi(res, 403, 'BRAK_AUTORYZACJI', 'Niedozwolona ścieżka.');
    let st;
    try {
      st = await fsp.stat(pelna);
    } catch {
      return bladApi(res, 404, 'NIE_ZNALEZIONO', 'Zdjęcie nie zostało znalezione.');
    }
    res.writeHead(200, {
      ...NAGLOWKI,
      'Content-Type': 'image/jpeg',
      'Content-Length': st.size,
      'Cache-Control': 'private, max-age=3600',
    });
    if (req.method === 'HEAD') return res.end();
    const strumien = fs.createReadStream(pelna);
    strumien.on('error', () => res.destroy());
    strumien.pipe(res);
  }

  // zwraca { dane } albo { blad }
  function walidujDane(dane) {
    if (dane === null) return { dane: null };
    if (typeof dane !== 'object' || Array.isArray(dane)) return { blad: 'Pole "dane" musi być obiektem.' };
    const wynik = {};
    if (dane.siec !== undefined && dane.siec !== null) {
      if (typeof dane.siec !== 'string' || !q.siec.get(dane.siec)) return { blad: 'Nieznana sieć.' };
      wynik.siec = dane.siec;
    }
    if (dane.kwotaGr !== undefined && dane.kwotaGr !== null) {
      if (!Number.isInteger(dane.kwotaGr) || dane.kwotaGr < 1 || dane.kwotaGr > 50000) {
        return { blad: 'Kwota musi być liczbą całkowitą groszy z zakresu 1-50000.' };
      }
      wynik.kwotaGr = dane.kwotaGr;
    }
    for (const klucz of ['termin', 'dataWydania']) {
      if (dane[klucz] !== undefined && dane[klucz] !== null) {
        if (!czyPoprawnaDataKalendarzowa(dane[klucz])) return { blad: `Pole "${klucz}" musi być datą RRRR-MM-DD.` };
        wynik[klucz] = dane[klucz];
      }
    }
    return { dane: wynik };
  }

  function walidujPola(pola) {
    if (!Array.isArray(pola) || pola.length > MAX_RAMEK) return { blad: `Pole "pola" musi być listą (maks. ${MAX_RAMEK} ramek).` };
    const wynik = [];
    for (const r of pola) {
      if (!r || typeof r !== 'object' || !POLA.includes(r.pole)) return { blad: 'Niepoprawne pole ramki.' };
      if (![r.x, r.y, r.w, r.h].every(czyLiczba01) || r.w <= 0 || r.h <= 0) {
        return { blad: 'Współrzędne ramki muszą być liczbami z zakresu 0-1 (w i h większe od 0).' };
      }
      if (r.x + r.w > 1 + 1e-9 || r.y + r.h > 1 + 1e-9) return { blad: 'Ramka wychodzi poza zdjęcie.' };
      wynik.push({ pole: r.pole, x: r.x, y: r.y, w: r.w, h: r.h });
    }
    return { pola: wynik };
  }

  async function edytuj(req, res, id) {
    const w = q.jeden.get(id);
    if (!w) return bladApi(res, 404, 'NIE_ZNALEZIONO', 'Zdjęcie nie istnieje.');
    const d = await czytajJson(req);
    let dane = parsujJson(w.dane, null);
    let pola = parsujJson(w.pola, null);
    let status = w.status;
    if (d.dane !== undefined) {
      const r = walidujDane(d.dane);
      if (r.blad) return bladApi(res, 400, 'NIEPOPRAWNE_DANE', r.blad);
      dane = r.dane;
    }
    if (d.pola !== undefined) {
      const r = walidujPola(d.pola);
      if (r.blad) return bladApi(res, 400, 'NIEPOPRAWNE_DANE', r.blad);
      pola = r.pola;
    }
    if (d.status !== undefined) {
      if (!STATUSY.includes(d.status)) return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Niepoprawny status.');
      status = d.status;
    }
    const teraz = Date.now();
    let zweryfikowano = w.zweryfikowano ?? null;
    if (status === 'zweryfikowane') {
      if (w.status !== 'zweryfikowane' || d.status !== undefined) zweryfikowano = teraz;
    } else {
      zweryfikowano = null;
    }
    db.prepare('UPDATE proby_nauki SET dane = ?, pola = ?, status = ?, zweryfikowano = ? WHERE id = ?').run(
      dane === null ? null : JSON.stringify(dane),
      pola === null ? null : JSON.stringify(pola),
      status,
      zweryfikowano,
      id
    );
    json(res, 200, { ok: true, proba: opisz(q.jeden.get(id)) });
  }

  async function usun(req, res, id) {
    const w = q.jeden.get(id);
    if (!w) return bladApi(res, 404, 'NIE_ZNALEZIONO', 'Zdjęcie nie istnieje.');
    const pelna = sciezkaZdjecia(w.dzien, id);
    if (!pelna) return bladApi(res, 403, 'BRAK_AUTORYZACJI', 'Niedozwolona ścieżka.');
    let rozmiar = 0;
    try {
      rozmiar = (await fsp.stat(pelna)).size;
      await fsp.unlink(pelna);
    } catch (e) {
      if (e.code !== 'ENOENT') return bladApi(res, 500, 'BLAD_SERWERA', 'Nie udało się usunąć zdjęcia.');
    }
    q.usunWiersz.run(id);
    if (uniewaznCache) uniewaznCache();
    if (stan && typeof stan.odejmijBajty === 'function') stan.odejmijBajty(rozmiar);
    fsp.rmdir(path.dirname(pelna)).catch(() => {});
    json(res, 200, { ok: true });
  }

  // usunięcie wiersza po starym endpoincie DELETE /admin/zdjecia/:dzien/:plik
  function usunWierszPoNazwie(plik) {
    q.usunWiersz.run(plik.replace(/\.jpg$/i, '').toLowerCase());
  }

  const README = `KaucJuż – zdjęcia do nauki (eksport w formacie COCO)
=====================================================

Zawartość:
  images/<id>.jpg   zdjęcia bonów (tylko zdjęcia zweryfikowane i z co najmniej jedną ramką)
  annotations.json  adnotacje w formacie COCO (detekcja obiektów)
  README.txt        ten plik

Opis annotations.json:
  images       lista zdjęć: id (liczba), file_name (ścieżka względem katalogu głównego eksportu),
               width, height (w pikselach)
  annotations  lista ramek: id, image_id, category_id, bbox [x, y, szerokość, wysokość] w pikselach
               (lewy górny róg), area, iscrowd = 0 oraz attributes.wartosc – wartość pola
               zatwierdzona przez użytkownika (kwota w groszach, daty RRRR-MM-DD, identyfikator sieci);
               dla pola "kod" wartości nie ma (kodów bonów nie zbieramy)
  categories   pola na bonie: 1 siec, 2 kwota, 3 dataWydania, 4 termin, 5 kod

Wczytanie w PyTorch (torchvision), po rozpakowaniu archiwum do bieżącego katalogu:

  from torchvision.datasets import CocoDetection
  from torchvision.transforms import v2

  zbior = CocoDetection(root=".", annFile="annotations.json", transform=v2.ToTensor())
  obraz, cele = zbior[0]   # cele: lista słowników z kluczami bbox, category_id, attributes, ...

Uwaga: zdjęcia pochodzą wyłącznie z dobrowolnego opt-inu „Pomagam uczyć KaucJuż”. Nie udostępniaj ich dalej.
`;

  // eksport COCO jako strumieniowany ZIP; do archiwum trafiają wyłącznie zdjęcia zweryfikowane z ≥ 1 ramką
  async function eksport(req, res) {
    const wiersze = db
      .prepare("SELECT * FROM proby_nauki WHERE status = 'zweryfikowane' ORDER BY utworzono, id LIMIT ?")
      .all(MAX_ZDJEC_W_ZIP);
    const zdjecia = [];
    const adnotacje = [];
    let idObrazu = 0;
    for (const w of wiersze) {
      const pola = parsujJson(w.pola, []);
      if (!Array.isArray(pola) || pola.length === 0) continue;
      const pelna = sciezkaZdjecia(w.dzien, w.id);
      if (!pelna) continue;
      const st = await fsp.stat(pelna).catch(() => null);
      if (!st || !st.isFile()) continue;
      let szer = w.szerokosc;
      let wys = w.wysokosc;
      if (!szer || !wys) {
        const wym = await wymiaryPliku(pelna);
        if (!wym) continue;
        szer = wym.szerokosc;
        wys = wym.wysokosc;
        db.prepare('UPDATE proby_nauki SET szerokosc = ?, wysokosc = ? WHERE id = ?').run(szer, wys, w.id);
      }
      idObrazu++;
      const dane = parsujJson(w.dane, {}) || {};
      zdjecia.push({ id: w.id, sciezka: pelna, rozmiar: st.size, idObrazu, szer, wys });
      for (const r of pola) {
        const kat = POLA.indexOf(r.pole);
        if (kat === -1) continue;
        const ramka = [r.x * szer, r.y * wys, r.w * szer, r.h * wys].map((v) => Math.round(v * 100) / 100);
        const wpis = {
          id: adnotacje.length + 1,
          image_id: idObrazu,
          category_id: kat + 1,
          bbox: ramka,
          area: Math.round(ramka[2] * ramka[3] * 100) / 100,
          iscrowd: 0,
          attributes: {},
        };
        const klucz = { siec: 'siec', kwota: 'kwotaGr', dataWydania: 'dataWydania', termin: 'termin' }[r.pole];
        if (klucz && dane[klucz] !== undefined && dane[klucz] !== null) wpis.attributes.wartosc = dane[klucz];
        adnotacje.push(wpis);
      }
    }
    const coco = {
      images: zdjecia.map((z) => ({ id: z.idObrazu, file_name: `images/${z.id}.jpg`, width: z.szer, height: z.wys })),
      annotations: adnotacje,
      categories: POLA.map((nazwa, i) => ({ id: i + 1, name: nazwa })),
    };

    const dzis = new Date().toISOString().slice(0, 10);
    res.writeHead(200, {
      ...NAGLOWKI,
      'Content-Type': 'application/zip',
      'Content-Disposition': `attachment; filename="kaucjuz-proby-${dzis}.zip"`,
      'Cache-Control': 'no-store',
    });
    if (req.method === 'HEAD') return res.end();
    const zip = utworzZip(res);
    try {
      await zip.dodajBufor('README.txt', Buffer.from(README, 'utf8'));
      await zip.dodajBufor('annotations.json', Buffer.from(JSON.stringify(coco), 'utf8'));
      for (const z of zdjecia) await zip.dodajPlik(`images/${z.id}.jpg`, z.sciezka, z.rozmiar);
      await zip.zakoncz();
    } catch (e) {
      log('Błąd eksportu ZIP:', (e && (e.code || e.message)) || 'nieznany');
      res.destroy();
    }
  }

  return { lista, zdjecie, edytuj, usun, eksport, usunWierszPoNazwie, synchronizuj };
}

module.exports = { utworzProby, wymiaryJpeg };
