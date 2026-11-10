'use strict';
// KaucJuż – synchronizacja bonów (GET /api/v1/bony, POST /api/v1/bony/sync).

const { json, bladApi, czytajJson } = require('./wspolne');
const { transakcja } = require('./db');

const REGEX_UUID_V4 = /^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/;

const DOZWOLONE_TYPY_KODU = new Set([
  'EAN_13',
  'EAN_8',
  'CODE_128',
  'CODE_39',
  'ITF',
  'QR_CODE',
  'DATA_MATRIX',
  'PDF_417',
]);

function czyPoprawnaDataKalendarzowa(str) {
  if (typeof str !== 'string' || !/^\d{4}-\d{2}-\d{2}$/.test(str)) return false;
  const [r, m, d] = str.split('-').map(Number);
  if (m < 1 || m > 12 || d < 1 || d > 31) return false;
  const dt = new Date(Date.UTC(r, m - 1, d));
  return dt.getUTCFullYear() === r && dt.getUTCMonth() === m - 1 && dt.getUTCDate() === d;
}

function walidujBon(b, qSprawdzSiec) {
  if (!b || typeof b !== 'object' || Array.isArray(b)) {
    return 'musi być obiektem JSON';
  }
  if (typeof b.id !== 'string' || !REGEX_UUID_V4.test(b.id)) {
    return 'pole "id" musi być poprawnym UUID v4 zapisanym małymi literami';
  }
  if (typeof b.siec !== 'string') {
    return 'pole "siec" musi być tekstem';
  }
  if (!qSprawdzSiec.get(b.siec)) {
    return `sieć "${b.siec}" nie istnieje w słowniku sieci`;
  }
  if (typeof b.kwotaGr !== 'number' || !Number.isInteger(b.kwotaGr) || b.kwotaGr < 1 || b.kwotaGr > 50000) {
    return 'pole "kwotaGr" musi być liczbą całkowitą z zakresu 1–50000';
  }
  if (typeof b.termin !== 'string' || !czyPoprawnaDataKalendarzowa(b.termin)) {
    return 'pole "termin" musi być poprawną datą kalendarzową w formacie RRRR-MM-DD';
  }
  if (b.dataWydania !== null && b.dataWydania !== undefined) {
    if (typeof b.dataWydania !== 'string' || !czyPoprawnaDataKalendarzowa(b.dataWydania)) {
      return 'pole "dataWydania" musi być poprawną datą kalendarzową w formacie RRRR-MM-DD lub null';
    }
  }
  if (b.kod !== null && b.kod !== undefined) {
    if (typeof b.kod !== 'string' || b.kod.length > 512) {
      return 'pole "kod" musi być tekstem o długości do 512 znaków lub null';
    }
  }
  if (b.typKodu !== null && b.typKodu !== undefined) {
    if (typeof b.typKodu !== 'string' || !DOZWOLONE_TYPY_KODU.has(b.typKodu)) {
      return 'pole "typKodu" ma nieobsługiwany typ kodu';
    }
  }
  if (b.adres !== null && b.adres !== undefined) {
    if (typeof b.adres !== 'string' || b.adres.length > 200) {
      return 'pole "adres" musi być tekstem o długości do 200 znaków lub null';
    }
  }
  if (typeof b.uzyty !== 'boolean') {
    return 'pole "uzyty" musi być wartością logiczną (true/false)';
  }
  const maxCzas = Date.now() + 24 * 3600 * 1000;
  if (b.uzytyKiedy !== null && b.uzytyKiedy !== undefined) {
    if (!Number.isSafeInteger(b.uzytyKiedy) || b.uzytyKiedy <= 0 || b.uzytyKiedy > maxCzas) {
      return 'pole "uzytyKiedy" musi być bezpieczną dodatnią liczbą całkowitą nie większą niż czas serwera + 24 h lub null';
    }
  }
  if (typeof b.usuniety !== 'boolean') {
    return 'pole "usuniety" musi być wartością logiczną (true/false)';
  }
  if (!Number.isSafeInteger(b.zmieniono) || b.zmieniono <= 0 || b.zmieniono > maxCzas) {
    return 'pole "zmieniono" musi być bezpieczną dodatnią liczbą całkowitą nie większą niż czas serwera + 24 h';
  }
  if (b.przywroc !== undefined && typeof b.przywroc !== 'boolean') {
    return 'pole "przywroc" musi być wartością logiczną (true/false)';
  }
  return null;
}

function utworzBony({ db, krypto, konta }) {
  const qSprawdzSiec = db.prepare('SELECT 1 FROM sieci WHERE id = ?');
  const qLiczbaAktywnychBonowUzytkownika = db.prepare(
    'SELECT COUNT(*) AS ile FROM bony WHERE uzytkownik_id = ? AND usuniety = 0'
  );
  const qLiczbaWszystkichBonowUzytkownika = db.prepare(
    'SELECT COUNT(*) AS ile FROM bony WHERE uzytkownik_id = ?'
  );
  const qPobierzBonPelny = db.prepare('SELECT * FROM bony WHERE id = ?');
  const qWstawBon = db.prepare(`
    INSERT INTO bony (id, uzytkownik_id, siec, kwota_gr, termin, data_wydania, kod_szyfr, typ_kodu_szyfr, adres_szyfr,
                      uzyty, uzyty_kiedy, uzyty_przez_link, usuniety, zmieniono, utworzono, wersja)
    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
  `);
  const qAktualizujBon = db.prepare(`
    UPDATE bony
    SET siec = ?, kwota_gr = ?, termin = ?, data_wydania = ?,
        kod_szyfr = ?, typ_kodu_szyfr = ?, adres_szyfr = ?,
        uzyty = ?, uzyty_kiedy = ?, uzyty_przez_link = ?,
        usuniety = ?, zmieniono = ?, wersja = ?
    WHERE id = ?
  `);
  const qPobierzWersjeUzytkownika = db.prepare('SELECT wersja_bonow FROM uzytkownicy WHERE id = ?');
  const qZapiszWersjeUzytkownika = db.prepare('UPDATE uzytkownicy SET wersja_bonow = ? WHERE id = ?');
  const qPobierzBonyOdWersji = db.prepare(`
    SELECT id, siec, kwota_gr, termin, data_wydania, kod_szyfr, typ_kodu_szyfr, adres_szyfr,
           uzyty, uzyty_kiedy, usuniety, zmieniono, wersja
    FROM bony
    WHERE uzytkownik_id = ? AND wersja > ?
    ORDER BY wersja ASC
  `);

  async function pobierzBony(req, res) {
    const u = konta.uwierzytelnij(req);
    if (!u) return bladApi(res, 401, 'BRAK_AUTORYZACJI', 'Wymagane zalogowanie.');

    const uUrl = new URL(req.url, 'http://localhost');
    const odRaw = uUrl.searchParams.get('od');
    let od = 0;
    if (odRaw !== null && odRaw !== '') {
      od = Number(odRaw);
      if (!Number.isInteger(od) || od < 0) {
        return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Parametr "od" musi być nieujemną liczbą całkowitą.');
      }
    }

    const wiersze = qPobierzBonyOdWersji.all(u.id, od);
    const bony = wiersze.map((w) => {
      const usuniety = w.usuniety === 1;
      return {
        id: w.id,
        siec: w.siec,
        kwotaGr: w.kwota_gr,
        termin: w.termin,
        dataWydania: w.data_wydania ?? null,
        kod: usuniety ? null : krypto.odszyfruj(w.kod_szyfr),
        typKodu: usuniety ? null : krypto.odszyfruj(w.typ_kodu_szyfr),
        adres: usuniety ? null : krypto.odszyfruj(w.adres_szyfr),
        uzyty: w.uzyty === 1,
        uzytyKiedy: w.uzyty_kiedy ?? null,
        usuniety,
        zmieniono: w.zmieniono,
        wersja: w.wersja,
      };
    });

    const uRow = qPobierzWersjeUzytkownika.get(u.id);
    const wersja = uRow ? uRow.wersja_bonow : 0;
    json(res, 200, { ok: true, bony, wersja });
  }

  async function synchronizujBony(req, res) {
    const u = konta.uwierzytelnij(req);
    if (!u) return bladApi(res, 401, 'BRAK_AUTORYZACJI', 'Wymagane zalogowanie.');

    const d = await czytajJson(req);
    if (!d || !Array.isArray(d.bony)) {
      return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Pole "bony" musi być tablicą.');
    }
    if (d.bony.length > 200) {
      return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Paczka może zawierać maksymalnie 200 bonów.');
    }

    const widzialneId = new Set();
    for (let i = 0; i < d.bony.length; i++) {
      const b = d.bony[i];
      const blad = walidujBon(b, qSprawdzSiec);
      if (blad) {
        return bladApi(res, 400, 'NIEPOPRAWNE_DANE', `Błąd w bonie [indeks ${i}]: ${blad}.`);
      }
      if (widzialneId.has(b.id)) {
        return bladApi(res, 400, 'NIEPOPRAWNE_DANE', `Błąd w bonie [indeks ${i}]: zduplikowany identyfikator "${b.id}" w żądaniu.`);
      }
      widzialneId.add(b.id);
    }

    // Limity konta: 500 nieusuniętych bonów oraz 5000 wszystkich wierszy (z usuniętymi)
    const { ile: obecnaLiczbaAktywnych } = qLiczbaAktywnychBonowUzytkownika.get(u.id);
    const { ile: obecnaLiczbaWszystkich } = qLiczbaWszystkichBonowUzytkownika.get(u.id);
    let ileNowychAktywnych = 0;
    let ileNowychWierszy = 0;
    let ileZmienianychNaUsuniete = 0;

    for (const b of d.bony) {
      const istn = qPobierzBonPelny.get(b.id);
      if (!istn) {
        ileNowychWierszy++;
        if (b.usuniety !== true) {
          ileNowychAktywnych++;
        }
      } else if (istn.uzytkownik_id === u.id) {
        if (istn.usuniety === 0 && b.usuniety === true) {
          ileZmienianychNaUsuniete++;
        }
      }
    }

    if (obecnaLiczbaAktywnych + ileNowychAktywnych - ileZmienianychNaUsuniete > 500) {
      return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Przekroczono limit 500 bonów na konto.');
    }
    if (obecnaLiczbaWszystkich + ileNowychWierszy > 5000) {
      return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Przekroczono limit 5000 bonów na konto.');
    }

    const odrzucone = [];
    const przetworzoneBony = [];

    const wynikTransakcji = transakcja(db, () => {
      const uWiersz = qPobierzWersjeUzytkownika.get(u.id);
      let aktualnaWersjaKonta = uWiersz ? uWiersz.wersja_bonow : 0;
      const poczatkowaWersjaKonta = aktualnaWersjaKonta;
      const teraz = Date.now();

      for (const b of d.bony) {
        const istn = qPobierzBonPelny.get(b.id);

        // Reguła 2: Znany id innego konta – pominięcie (odpowiedź w odrzucone)
        if (istn && istn.uzytkownik_id !== u.id) {
          odrzucone.push(b.id);
          continue;
        }

        // Reguła 1: Nieznany id – wstawienie
        if (!istn) {
          aktualnaWersjaKonta += 1;
          const usuniety = b.usuniety === true;
          const uzyty = b.uzyty === true;
          const uzytyKiedy = uzyty ? (b.uzytyKiedy ?? teraz) : null;
          const kodSzyfr = usuniety ? null : krypto.szyfruj(b.kod ?? null);
          const typKoduSzyfr = usuniety ? null : krypto.szyfruj(b.typKodu ?? null);
          const adresSzyfr = usuniety ? null : krypto.szyfruj(b.adres ?? null);

          qWstawBon.run(
            b.id,
            u.id,
            b.siec,
            b.kwotaGr,
            b.termin,
            b.dataWydania ?? null,
            kodSzyfr,
            typKoduSzyfr,
            adresSzyfr,
            uzyty ? 1 : 0,
            uzytyKiedy,
            0, // uzyty_przez_link
            usuniety ? 1 : 0,
            b.zmieniono,
            teraz, // utworzono
            aktualnaWersjaKonta
          );

          przetworzoneBony.push({
            id: b.id,
            siec: b.siec,
            kwotaGr: b.kwotaGr,
            termin: b.termin,
            dataWydania: b.dataWydania ?? null,
            kod: usuniety ? null : (b.kod ?? null),
            typKodu: usuniety ? null : (b.typKodu ?? null),
            adres: usuniety ? null : (b.adres ?? null),
            uzyty,
            uzytyKiedy,
            usuniety,
            zmieniono: b.zmieniono,
            wersja: aktualnaWersjaKonta,
          });
          continue;
        }

        // Istniejący bon tego samego użytkownika – reguły 3, 4, 5
        const istnUsuniety = istn.usuniety === 1;
        const istnUzyty = istn.uzyty === 1;
        const istnUzytyKiedy = istn.uzyty_kiedy;
        const istnKod = krypto.odszyfruj(istn.kod_szyfr);
        const istnTypKodu = krypto.odszyfruj(istn.typ_kodu_szyfr);
        const istnAdres = krypto.odszyfruj(istn.adres_szyfr);

        // Reguła 4: usuniety: true jest ostateczne
        const nowyUsuniety = istnUsuniety || (b.usuniety === true);

        // Reguła 5: uzyty: pierwsze oznaczenie wygrywa
        let nowyUzyty = istnUzyty;
        let nowyUzytyKiedy = istnUzytyKiedy;
        let nowyUzytyPrzezLink = istn.uzyty_przez_link;

        if (!istnUzyty) {
          if (b.uzyty === true) {
            nowyUzyty = true;
            nowyUzytyKiedy = b.uzytyKiedy ?? teraz;
            nowyUzytyPrzezLink = 0;
          }
        } else {
          // Na serwerze uzyty = 1
          if (b.uzyty === false && b.przywroc === true) {
            if (istnUzytyKiedy === null || b.zmieniono > istnUzytyKiedy) {
              nowyUzyty = false;
              nowyUzytyKiedy = null;
              nowyUzytyPrzezLink = 0;
            }
          }
        }

        // Reguła 3: Pola treści: wygrywa nowsze zmieniono
        let nowaSiec = istn.siec;
        let nowaKwotaGr = istn.kwota_gr;
        let nowyTermin = istn.termin;
        let nowaDataWydania = istn.data_wydania ?? null;
        let nowyKod = istnKod ?? null;
        let nowyTypKodu = istnTypKodu ?? null;
        let nowyAdres = istnAdres ?? null;
        let nowyZmieniono = istn.zmieniono;

        if (b.zmieniono > istn.zmieniono) {
          nowaSiec = b.siec;
          nowaKwotaGr = b.kwotaGr;
          nowyTermin = b.termin;
          nowaDataWydania = b.dataWydania ?? null;
          nowyKod = b.kod ?? null;
          nowyTypKodu = b.typKodu ?? null;
          nowyAdres = b.adres ?? null;
          nowyZmieniono = b.zmieniono;
        }

        // Usunięcie czyści pola szyfrowane na NULL
        if (nowyUsuniety) {
          nowyKod = null;
          nowyTypKodu = null;
          nowyAdres = null;
        }

        const zmienilSie =
          nowyUsuniety !== istnUsuniety ||
          nowyUzyty !== istnUzyty ||
          nowyUzytyKiedy !== istnUzytyKiedy ||
          nowyUzytyPrzezLink !== istn.uzyty_przez_link ||
          nowaSiec !== istn.siec ||
          nowaKwotaGr !== istn.kwota_gr ||
          nowyTermin !== istn.termin ||
          nowaDataWydania !== (istn.data_wydania ?? null) ||
          nowyKod !== (istnKod ?? null) ||
          nowyTypKodu !== (istnTypKodu ?? null) ||
          nowyAdres !== (istnAdres ?? null) ||
          nowyZmieniono !== istn.zmieniono;

        let wersjaBonu = istn.wersja;
        if (zmienilSie) {
          aktualnaWersjaKonta += 1;
          wersjaBonu = aktualnaWersjaKonta;

          let kodSzyfr = null;
          let typKoduSzyfr = null;
          let adresSzyfr = null;

          if (!nowyUsuniety) {
            kodSzyfr = nowyKod !== istnKod ? krypto.szyfruj(nowyKod) : istn.kod_szyfr;
            typKoduSzyfr = nowyTypKodu !== istnTypKodu ? krypto.szyfruj(nowyTypKodu) : istn.typ_kodu_szyfr;
            adresSzyfr = nowyAdres !== istnAdres ? krypto.szyfruj(nowyAdres) : istn.adres_szyfr;
          }

          qAktualizujBon.run(
            nowaSiec,
            nowaKwotaGr,
            nowyTermin,
            nowaDataWydania,
            kodSzyfr,
            typKoduSzyfr,
            adresSzyfr,
            nowyUzyty ? 1 : 0,
            nowyUzytyKiedy,
            nowyUzytyPrzezLink,
            nowyUsuniety ? 1 : 0,
            nowyZmieniono,
            wersjaBonu,
            b.id
          );
        }

        przetworzoneBony.push({
          id: b.id,
          siec: nowaSiec,
          kwotaGr: nowaKwotaGr,
          termin: nowyTermin,
          dataWydania: nowaDataWydania,
          kod: nowyUsuniety ? null : nowyKod,
          typKodu: nowyUsuniety ? null : nowyTypKodu,
          adres: nowyUsuniety ? null : nowyAdres,
          uzyty: nowyUzyty,
          uzytyKiedy: nowyUzytyKiedy,
          usuniety: nowyUsuniety,
          zmieniono: nowyZmieniono,
          wersja: wersjaBonu,
        });
      }

      if (aktualnaWersjaKonta !== poczatkowaWersjaKonta) {
        qZapiszWersjeUzytkownika.run(aktualnaWersjaKonta, u.id);
      }

      return { wersja: aktualnaWersjaKonta };
    });

    json(res, 200, {
      ok: true,
      bony: przetworzoneBony,
      odrzucone,
      wersja: wynikTransakcji.wersja,
    });
  }

  async function obsluz(req, res, sciezka) {
    if (sciezka === '/api/v1/bony') {
      if (req.method !== 'GET') {
        bladApi(res, 405, 'NIEPOPRAWNE_DANE', 'Niedozwolona metoda.');
        return true;
      }
      await pobierzBony(req, res);
      return true;
    }
    if (sciezka === '/api/v1/bony/sync') {
      if (req.method !== 'POST') {
        bladApi(res, 405, 'NIEPOPRAWNE_DANE', 'Niedozwolona metoda.');
        return true;
      }
      await synchronizujBony(req, res);
      return true;
    }
    return false;
  }

  return { obsluz };
}

module.exports = { utworzBony };
