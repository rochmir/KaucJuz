'use strict';
// KaucJuż – synchronizacja bonów (GET /api/v1/bony, POST /api/v1/bony/sync).

const { json, bladApi, czytajJson, czyPoprawnaDataKalendarzowa } = require('./wspolne');
const { transakcja, nastepnaWersja, aktualnaWersja } = require('./db');
const { utworzCzlonkostwo, utworzOpisBonu } = require('./czlonkostwo');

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

function walidujBon(b, qSprawdzSiec) {
  if (!b || typeof b !== 'object' || Array.isArray(b)) {
    return 'musi być obiektem JSON';
  }
  if (typeof b.id !== 'string' || !REGEX_UUID_V4.test(b.id)) {
    return 'pole "id" musi być poprawnym UUID v4 zapisanym małymi literami';
  }
  if (typeof b.usuniety !== 'boolean') {
    return 'pole "usuniety" musi być wartością logiczną (true/false)';
  }
  if (b.siec !== null && b.siec !== undefined) {
    if (typeof b.siec !== 'string') {
      return 'pole "siec" musi być tekstem lub null';
    }
    if (!qSprawdzSiec.get(b.siec)) {
      return `sieć "${b.siec}" nie istnieje w słowniku sieci`;
    }
  }
  if (b.kwotaGr !== null && b.kwotaGr !== undefined) {
    if (typeof b.kwotaGr !== 'number' || !Number.isInteger(b.kwotaGr) || b.kwotaGr < 1 || b.kwotaGr > 50000) {
      return 'pole "kwotaGr" musi być liczbą całkowitą z zakresu 1–50000 lub null';
    }
  }
  if (b.termin !== null && b.termin !== undefined) {
    if (typeof b.termin !== 'string' || !czyPoprawnaDataKalendarzowa(b.termin)) {
      return 'pole "termin" musi być poprawną datą kalendarzową w formacie RRRR-MM-DD lub null';
    }
  }
  if (b.dataWydania !== null && b.dataWydania !== undefined) {
    if (typeof b.dataWydania !== 'string' || !czyPoprawnaDataKalendarzowa(b.dataWydania)) {
      return 'pole "dataWydania" musi być poprawną datą kalendarzową w formacie RRRR-MM-DD lub null';
    }
  }
  if (b.usuniety === true) {
    if (b.kod !== null && b.kod !== undefined) {
      if (typeof b.kod !== 'string' || b.kod.length > 512) {
        return 'pole "kod" musi być tekstem o długości do 512 znaków lub null';
      }
    }
  } else {
    if (typeof b.kod !== 'string' || b.kod.trim().length === 0 || b.kod.length > 512) {
      return 'pole "kod" musi być niepustym tekstem o długości do 512 znaków';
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
  if (!Number.isSafeInteger(b.zmieniono) || b.zmieniono <= 0 || b.zmieniono > maxCzas) {
    return 'pole "zmieniono" musi być bezpieczną dodatnią liczbą całkowitą nie większą niż czas serwera + 24 h';
  }
  if (b.rodzinny !== undefined && typeof b.rodzinny !== 'boolean') {
    return 'pole "rodzinny" musi być wartością logiczną (true/false)';
  }
  if (b.przywroc !== undefined && typeof b.przywroc !== 'boolean') {
    return 'pole "przywroc" musi być wartością logiczną (true/false)';
  }
  return null;
}

function utworzBony({ db, krypto, konta }) {
  const czlonkostwo = utworzCzlonkostwo(db);
  const opisBonu = utworzOpisBonu(db, krypto);

  const qSprawdzSiec = db.prepare('SELECT 1 FROM sieci WHERE id = ?');
  const qLiczbaAktywnychBonowUzytkownika = db.prepare(
    'SELECT COUNT(*) AS ile FROM bony WHERE uzytkownik_id = ? AND usuniety = 0'
  );
  const qLiczbaWszystkichBonowUzytkownika = db.prepare(
    'SELECT COUNT(*) AS ile FROM bony WHERE uzytkownik_id = ?'
  );
  const qPobierzBonPelny = db.prepare('SELECT * FROM bony WHERE id = ?');
  const qGrupaUzytkownika = db.prepare('SELECT grupa_id FROM uzytkownicy WHERE id = ?');
  const qAdminGrupy = db.prepare('SELECT admin_id FROM grupy WHERE id = ?');
  const qUsunCudzy = db.prepare(`
    UPDATE bony SET usuniety = 1, kod_szyfr = NULL, typ_kodu_szyfr = NULL, adres_szyfr = NULL,
                    zmieniono = ?, wersja = ?
    WHERE id = ?
  `);
  const qWstawBon =db.prepare(`
    INSERT INTO bony (id, uzytkownik_id, siec, kwota_gr, termin, data_wydania, kod_szyfr, typ_kodu_szyfr, adres_szyfr,
                      uzyty, uzyty_kiedy, uzyty_przez_link, usuniety, zmieniono, utworzono, wersja, rodzinny, zrodlo_id)
    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, NULL)
  `);
  const qAktualizujBon = db.prepare(`
    UPDATE bony
    SET siec = ?, kwota_gr = ?, termin = ?, data_wydania = ?,
        kod_szyfr = ?, typ_kodu_szyfr = ?, adres_szyfr = ?,
        uzyty = ?, uzyty_kiedy = ?, uzyty_przez_link = ?,
        usuniety = ?, zmieniono = ?, wersja = ?, rodzinny = ?
    WHERE id = ?
  `);
  const qWlasne = db.prepare('SELECT * FROM bony WHERE uzytkownik_id = ? AND wersja > ? ORDER BY wersja ASC');
  // bony rodzinne innych członków mojej grupy (patrz opis modelu widoczności w czlonkostwo.js)
  const qCudzeWidoczne = db.prepare(`
    SELECT b.* FROM bony b JOIN uzytkownicy u ON u.id = b.uzytkownik_id
    WHERE u.grupa_id = ? AND b.uzytkownik_id != ? AND b.rodzinny = 1 AND b.usuniety = 0 AND b.wersja > ?
    ORDER BY b.wersja ASC
  `);
  // stuby: bony, które przestały być widoczne dla grupy i nie są teraz widoczne (ani moje)
  const qStuby = db.prepare(`
    SELECT bu.bon_id AS id, bu.wersja AS wersja FROM bony_ukryte bu
    WHERE bu.grupa_id = ? AND bu.wersja > ?
      AND NOT EXISTS (
        SELECT 1 FROM bony b JOIN uzytkownicy u ON u.id = b.uzytkownik_id
        WHERE b.id = bu.bon_id
          AND (b.uzytkownik_id = ? OR (u.grupa_id = bu.grupa_id AND b.rodzinny = 1 AND b.usuniety = 0))
      )
    ORDER BY bu.wersja ASC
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

    const cache = new Map();
    const elementy = qWlasne.all(u.id, od).map((w) => opisBonu(w, cache));
    if (u.grupaId) {
      for (const w of qCudzeWidoczne.all(u.grupaId, u.id, od)) elementy.push(opisBonu(w, cache));
      // przy pełnym pobraniu klient nie ma czego usuwać, więc stubów nie wysyłamy
      if (od > 0) {
        for (const s of qStuby.all(u.grupaId, od, u.id)) elementy.push({ id: s.id, usuniety: true, wersja: s.wersja });
      }
    }
    elementy.sort((a, b) => a.wersja - b.wersja);
    json(res, 200, { ok: true, bony: elementy, wersja: aktualnaWersja(db), grupaId: u.grupaId });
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
    const cache = new Map();

    transakcja(db, () => {
      const teraz = Date.now();
      // grupa użytkownika czytana w transakcji (mogła się zmienić od uwierzytelnienia)
      const wGrupie = qGrupaUzytkownika.get(u.id)?.grupa_id ?? null;

      for (const b of d.bony) {
        const istn = qPobierzBonPelny.get(b.id);

        // Cudzy bon: tylko członek tej samej grupy i tylko bon rodzinny. Wolno: oznaczyć jako wykorzystany (każdy
        // członek), przywrócić (uzyty=false + przywroc=true, każdy członek, tylko gdy zmieniono nowsze niż
        // uzyty_kiedy) oraz usunąć (usuniety=true, tylko admin grupy; zwykły członek dostaje id w odrzucone).
        if (istn && istn.uzytkownik_id !== u.id) {
          const grupaWlasciciela = qGrupaUzytkownika.get(istn.uzytkownik_id)?.grupa_id ?? null;
          if (wGrupie && grupaWlasciciela === wGrupie && istn.rodzinny === 1 && istn.usuniety === 0) {
            if (b.usuniety === true) {
              if (qAdminGrupy.get(wGrupie)?.admin_id === u.id) {
                const wersjaBonu = nastepnaWersja(db);
                qUsunCudzy.run(Math.max(b.zmieniono, istn.zmieniono), wersjaBonu, b.id);
                czlonkostwo.ukryjBonDlaGrupy(b.id, wGrupie, wersjaBonu);
                przetworzoneBony.push(opisBonu(qPobierzBonPelny.get(b.id), cache));
              } else {
                odrzucone.push(b.id);
              }
              continue;
            }
            if (b.uzyty === true && istn.uzyty === 0) {
              czlonkostwo.propagujUzyty(istn.id, b.uzytyKiedy ?? teraz, null);
            } else if (
              b.uzyty === false && b.przywroc === true && istn.uzyty === 1 &&
              (istn.uzyty_kiedy === null || b.zmieniono > istn.uzyty_kiedy)
            ) {
              czlonkostwo.propagujPrzywrocenie(istn.id);
            }
            przetworzoneBony.push(opisBonu(qPobierzBonPelny.get(b.id), cache));
          } else {
            // Reguła 2: znany id innego konta – pominięcie (odpowiedź w odrzucone)
            odrzucone.push(b.id);
          }
          continue;
        }

        // Reguła 1: Nieznany id – wstawienie
        if (!istn) {
          const wersjaNowa = nastepnaWersja(db);
          const usuniety = b.usuniety === true;
          const uzyty = b.uzyty === true;
          const uzytyKiedy = uzyty ? (b.uzytyKiedy ?? teraz) : null;
          const kodSzyfr = usuniety ? null : krypto.szyfruj(b.kod ?? null);
          const typKoduSzyfr = usuniety ? null : krypto.szyfruj(b.typKodu ?? null);
          const adresSzyfr = usuniety ? null : krypto.szyfruj(b.adres ?? null);

          qWstawBon.run(
            b.id,
            u.id,
            b.siec ?? null,
            b.kwotaGr ?? null,
            b.termin ?? null,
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
            wersjaNowa,
            b.rodzinny === true ? 1 : 0
          );
          przetworzoneBony.push(opisBonu(qPobierzBonPelny.get(b.id), cache));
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

        // Reguła 3: Pola treści (razem z flagą rodzinny): wygrywa nowsze zmieniono
        let nowaSiec = istn.siec;
        let nowaKwotaGr = istn.kwota_gr;
        let nowyTermin = istn.termin;
        let nowaDataWydania = istn.data_wydania ?? null;
        let nowyKod = istnKod ?? null;
        let nowyTypKodu = istnTypKodu ?? null;
        let nowyAdres = istnAdres ?? null;
        let nowyZmieniono = istn.zmieniono;
        let nowyRodzinny = istn.rodzinny;

        if (b.zmieniono > istn.zmieniono) {
          nowaSiec = b.siec ?? null;
          nowaKwotaGr = b.kwotaGr ?? null;
          nowyTermin = b.termin ?? null;
          nowaDataWydania = b.dataWydania ?? null;
          nowyKod = b.kod ?? null;
          nowyTypKodu = b.typKodu ?? null;
          nowyAdres = b.adres ?? null;
          nowyZmieniono = b.zmieniono;
          if (b.rodzinny !== undefined) nowyRodzinny = b.rodzinny ? 1 : 0;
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
          nowaSiec !== (istn.siec ?? null) ||
          nowaKwotaGr !== (istn.kwota_gr ?? null) ||
          nowyTermin !== (istn.termin ?? null) ||
          nowaDataWydania !== (istn.data_wydania ?? null) ||
          nowyKod !== (istnKod ?? null) ||
          nowyTypKodu !== (istnTypKodu ?? null) ||
          nowyAdres !== (istnAdres ?? null) ||
          nowyZmieniono !== istn.zmieniono ||
          nowyRodzinny !== istn.rodzinny;

        if (zmienilSie) {
          const wersjaBonu = nastepnaWersja(db);

          let kodSzyfr = null;
          let typKoduSzyfr = null;
          let adresSzyfr = null;

          if (!nowyUsuniety) {
            kodSzyfr = nowyKod !== istnKod ? krypto.szyfruj(nowyKod) : istn.kod_szyfr;
            typKoduSzyfr = nowyTypKodu !== istnTypKodu ? krypto.szyfruj(nowyTypKodu) : istn.typ_kodu_szyfr;
            adresSzyfr = nowyAdres !== istnAdres ? krypto.szyfruj(nowyAdres) : istn.adres_szyfr;
          }

          qAktualizujBon.run(
            nowaSiec ?? null,
            nowaKwotaGr ?? null,
            nowyTermin ?? null,
            nowaDataWydania ?? null,
            kodSzyfr,
            typKoduSzyfr,
            adresSzyfr,
            nowyUzyty ? 1 : 0,
            nowyUzytyKiedy,
            nowyUzytyPrzezLink,
            nowyUsuniety ? 1 : 0,
            nowyZmieniono,
            wersjaBonu,
            nowyRodzinny,
            b.id
          );

          // bon był widoczny dla grupy, a przestał (osobisty / usunięty) – zostaw ślad do stuba
          if (wGrupie && istn.rodzinny === 1 && !istnUsuniety && (nowyRodzinny === 0 || nowyUsuniety)) {
            czlonkostwo.ukryjBonDlaGrupy(b.id, wGrupie, wersjaBonu);
          }
          // wykorzystany -> cała rodzina kopii
          if (nowyUzyty && !istnUzyty) {
            czlonkostwo.propagujUzyty(b.id, nowyUzytyKiedy, null);
          }
        }

        przetworzoneBony.push(opisBonu(qPobierzBonPelny.get(b.id), cache));
      }
    });

    json(res, 200, {
      ok: true,
      bony: przetworzoneBony,
      odrzucone,
      wersja: aktualnaWersja(db),
      grupaId: u.grupaId,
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
