'use strict';
// KaucJuż – rdzeń współdzielony przez konta, bony, udostępnienia, grupy i admina:
// opuszczanie grupy, widoczność bonów rodzinnych oraz propagacja statusu „wykorzystany” po rodzinie kopii.
// Wszystkie funkcje piszące wołać wewnątrz transakcji (db.transakcja).
//
// Model widoczności bonów w grupie (GET /bony):
//  * Bon cudzy jest widoczny dla żądającego tylko gdy: właściciel jest w tej samej grupie (uzytkownicy.grupa_id)
//    ORAZ bony.rodzinny = 1 ORAZ bony.usuniety = 0. Wersja bonu pochodzi z globalnego licznika.
//  * Gdy bon przestaje być widoczny (staje się osobisty, zostaje usunięty, właściciel opuszcza / zostaje usunięty z grupy,
//    konto jest kasowane), zapisujemy wiersz w bony_ukryte(bon_id, grupa_id, wersja) z NOWĄ wersją globalną.
//    GET /bony zwraca dla grupy stuby {id, usuniety:true, wersja} z bony_ukryte (wersja > od), o ile bon nie jest
//    w tym momencie znowu widoczny (wtedy idzie pełnym obiektem). Dzięki temu nie ujawniamy id bonów osobistych.
//  * Gdy właściciel dołącza do grupy, jego bony rodzinne dostają nową wersję, więc pozostali członkowie je pobiorą.
//  * Nowy członek (klient wykrywa zmianę grupaId) pobiera wszystko od od=0 (stuby pomijane przy od=0).

const { nastepnaWersja } = require('./db');

function utworzCzlonkostwo(db) {
  const q = {
    uzytkownik: db.prepare('SELECT grupa_id FROM uzytkownicy WHERE id = ?'),
    grupa: db.prepare('SELECT id, admin_id FROM grupy WHERE id = ?'),
    ileRodzinnych: db.prepare('SELECT COUNT(*) AS n FROM bony WHERE uzytkownik_id = ? AND rodzinny = 1 AND usuniety = 0'),
    ukryj: db.prepare(`
      INSERT INTO bony_ukryte (bon_id, grupa_id, wersja)
      SELECT id, ?, ? FROM bony WHERE uzytkownik_id = ? AND rodzinny = 1 AND usuniety = 0
      ON CONFLICT(bon_id, grupa_id) DO UPDATE SET wersja = excluded.wersja
    `),
    ukryjJeden: db.prepare(`
      INSERT INTO bony_ukryte (bon_id, grupa_id, wersja) VALUES (?, ?, ?)
      ON CONFLICT(bon_id, grupa_id) DO UPDATE SET wersja = excluded.wersja
    `),
    wyjdz: db.prepare('UPDATE uzytkownicy SET grupa_id = NULL, dolaczyl_do_grupy = NULL WHERE id = ?'),
    usunZaproszeniaDoGrupy: db.prepare(
      "DELETE FROM zaproszenia_bezposrednie WHERE typ = 'grupa' AND do_id = ? AND grupa_id = ?"
    ),
    usunZaproszeniaGrupy: db.prepare("DELETE FROM zaproszenia_bezposrednie WHERE typ = 'grupa' AND grupa_id = ?"),
    ilu: db.prepare('SELECT COUNT(*) AS n FROM uzytkownicy WHERE grupa_id = ?'),
    najdluzszy: db.prepare('SELECT id FROM uzytkownicy WHERE grupa_id = ? ORDER BY dolaczyl_do_grupy ASC, id ASC LIMIT 1'),
    ustawAdmina: db.prepare('UPDATE grupy SET admin_id = ? WHERE id = ?'),
    usunGrupe: db.prepare('DELETE FROM grupy WHERE id = ?'),
    korzen: db.prepare('SELECT id, zrodlo_id FROM bony WHERE id = ?'),
    rodzinaNieuzyta: db.prepare(
      'SELECT id FROM bony WHERE (id = ? OR zrodlo_id = ?) AND usuniety = 0 AND uzyty = 0'
    ),
    rodzinaUzyta: db.prepare(
      'SELECT id FROM bony WHERE (id = ? OR zrodlo_id = ?) AND usuniety = 0 AND uzyty = 1'
    ),
    ustawNieuzyty: db.prepare(
      'UPDATE bony SET uzyty = 0, uzyty_kiedy = NULL, uzyty_przez_link = 0, wersja = ? WHERE id = ?'
    ),
    ustawUzyty: db.prepare(
      'UPDATE bony SET uzyty = 1, uzyty_kiedy = ?, uzyty_przez_link = CASE WHEN id = ? THEN 1 ELSE uzyty_przez_link END, wersja = ? WHERE id = ?'
    ),
  };

  // Bon (jeśli był widoczny dla grupy) przestaje być widoczny – zostawia ślad do stuba.
  function ukryjBonDlaGrupy(bonId, grupaId, wersja) {
    q.ukryjJeden.run(bonId, grupaId, wersja);
  }

  // Użytkownik opuszcza grupę (dobrowolnie, wyrzucony albo usuwany z systemu).
  // Zwraca id grupy, z której wyszedł, albo null, gdy nie był w żadnej.
  function wyjdzZGrupy(uzytkownikId) {
    const u = q.uzytkownik.get(uzytkownikId);
    if (!u || !u.grupa_id) return null;
    const grupaId = u.grupa_id;
    if (q.ileRodzinnych.get(uzytkownikId).n > 0) {
      q.ukryj.run(grupaId, nastepnaWersja(db), uzytkownikId);
    }
    q.wyjdz.run(uzytkownikId);
    q.usunZaproszeniaDoGrupy.run(uzytkownikId, grupaId);
    const g = q.grupa.get(grupaId);
    if (g) {
      if (q.ilu.get(grupaId).n === 0) {
        q.usunGrupe.run(grupaId); // kaskadowo kasuje bony_ukryte i zaproszenia_bezposrednie
      } else if (g.admin_id === uzytkownikId) {
        q.ustawAdmina.run(q.najdluzszy.get(grupaId).id, grupaId);
        q.usunZaproszeniaGrupy.run(grupaId);
      }
    }
    return grupaId;
  }

  // Bon staje się wykorzystany: cała „rodzina kopii” (oryginał = zrodlo_id IS NULL + wszystkie kopie z zrodlo_id = oryginał)
  // dostaje uzyty=1, ten sam uzyty_kiedy i nową wersję. przezLinkId – bon, który oznaczono linkiem webowym (flaga
  // uzyty_przez_link tylko dla niego). Zwraca nową wersję albo null, gdy nic się nie zmieniło.
  function propagujUzyty(bonId, uzytyKiedy, przezLinkId) {
    const b = q.korzen.get(bonId);
    if (!b) return null;
    const korzen = b.zrodlo_id || b.id;
    const wiersze = q.rodzinaNieuzyta.all(korzen, korzen);
    if (wiersze.length === 0) return null;
    const wersja = nastepnaWersja(db);
    for (const w of wiersze) q.ustawUzyty.run(uzytyKiedy, przezLinkId || null, wersja, w.id);
    return wersja;
  }

  // Symetrycznie do propagujUzyty: cofnięcie „wykorzystany” w całej rodzinie kopii (uzyty=0, uzyty_kiedy=NULL,
  // uzyty_przez_link=0, nowa wersja). Zwraca nową wersję albo null, gdy nic się nie zmieniło.
  function propagujPrzywrocenie(bonId) {
    const b = q.korzen.get(bonId);
    if (!b) return null;
    const korzen = b.zrodlo_id || b.id;
    const wiersze = q.rodzinaUzyta.all(korzen, korzen);
    if (wiersze.length === 0) return null;
    const wersja = nastepnaWersja(db);
    for (const w of wiersze) q.ustawNieuzyty.run(wersja, w.id);
    return wersja;
  }

  return { wyjdzZGrupy, propagujUzyty, propagujPrzywrocenie, ukryjBonDlaGrupy };
}

// „Anna K.” z odszyfrowanego profilu (gdy brak profilu: „Użytkownik”)
function nazwaSkrocona(krypto, imieSzyfr, nazwiskoSzyfr) {
  const imie = krypto.odszyfruj(imieSzyfr);
  if (!imie) return 'Użytkownik';
  const nazwisko = krypto.odszyfruj(nazwiskoSzyfr) || '';
  const litera = Array.from(nazwisko.trim())[0];
  return litera ? `${imie} ${litera.toUpperCase()}.` : imie;
}

// Serializer bonu do odpowiedzi API (z polami rodzinny, wlasciciel, zrodloId). w = pełny wiersz tabeli bony.
// cache (Map) – opcjonalna pamięć podręczna nazw właścicieli na czas jednego żądania.
function utworzOpisBonu(db, krypto) {
  const qWlasciciel = db.prepare('SELECT imie_szyfr, nazwisko_szyfr FROM uzytkownicy WHERE id = ?');
  return function opisBonu(w, cache) {
    const usuniety = w.usuniety === 1;
    let imie = cache ? cache.get(w.uzytkownik_id) : undefined;
    if (imie === undefined) {
      const p = qWlasciciel.get(w.uzytkownik_id);
      imie = p ? nazwaSkrocona(krypto, p.imie_szyfr, p.nazwisko_szyfr) : 'Użytkownik';
      if (cache) cache.set(w.uzytkownik_id, imie);
    }
    return {
      id: w.id,
      siec: w.siec ?? null,
      kwotaGr: w.kwota_gr ?? null,
      termin: w.termin ?? null,
      dataWydania: w.data_wydania ?? null,
      kod: usuniety ? null : krypto.odszyfruj(w.kod_szyfr),
      typKodu: usuniety ? null : krypto.odszyfruj(w.typ_kodu_szyfr),
      adres: usuniety ? null : krypto.odszyfruj(w.adres_szyfr),
      uzyty: w.uzyty === 1,
      uzytyKiedy: w.uzyty_kiedy ?? null,
      usuniety,
      zmieniono: w.zmieniono,
      wersja: w.wersja,
      rodzinny: w.rodzinny === 1,
      wlasciciel: { id: w.uzytkownik_id, imie },
      zrodloId: w.zrodlo_id ?? null,
    };
  };
}

module.exports = { utworzCzlonkostwo, nazwaSkrocona, utworzOpisBonu };
