'use strict';
// KaucJuż – zgłoszenia od użytkowników: POST/GET /api/v1/zgloszenia. Treść jest szyfrowana w bazie.

const crypto = require('node:crypto');
const { json, bladApi, czytajJson } = require('./wspolne');

const TYPY = new Set(['blad', 'pomysl', 'inne']);
const MAX_TRESC = 2000;
const LIMIT_NA_DOBE = 10;
const DOBA = 24 * 60 * 60 * 1000;
const REGEX_WERSJA = /^[0-9A-Za-z._+-]{1,20}$/;

function utworzZgloszenia({ db, krypto, konta }) {
  const q = {
    wstaw: db.prepare(
      `INSERT INTO zgloszenia (id, uzytkownik_id, typ, tresc_szyfr, wersja_app, status, utworzono, zmieniono)
       VALUES (?, ?, ?, ?, ?, 'nowe', ?, ?)`
    ),
    ileDzis: db.prepare('SELECT COUNT(*) AS n FROM zgloszenia WHERE uzytkownik_id = ? AND utworzono > ?'),
    moje: db.prepare(
      `SELECT id, typ, tresc_szyfr, status, odpowiedz_szyfr, utworzono, zmieniono
       FROM zgloszenia WHERE uzytkownik_id = ? ORDER BY utworzono DESC, id ASC LIMIT 50`
    ),
  };

  function opis(w) {
    return {
      id: w.id,
      typ: w.typ,
      tresc: krypto.odszyfruj(w.tresc_szyfr) || '',
      status: w.status,
      odpowiedz: w.odpowiedz_szyfr ? krypto.odszyfruj(w.odpowiedz_szyfr) : null,
      utworzono: w.utworzono,
      zmieniono: w.zmieniono,
    };
  }

  async function utworz(req, res) {
    const u = konta.uwierzytelnij(req);
    if (!u) return bladApi(res, 401, 'BRAK_AUTORYZACJI', 'Wymagane zalogowanie.');
    const d = await czytajJson(req);
    if (typeof d.typ !== 'string' || !TYPY.has(d.typ)) {
      return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Pole "typ" musi mieć wartość blad, pomysl lub inne.');
    }
    const tresc = typeof d.tresc === 'string' ? d.tresc.trim() : '';
    if (tresc.length < 1 || Array.from(tresc).length > MAX_TRESC) {
      return bladApi(res, 400, 'NIEPOPRAWNE_DANE', `Treść musi mieć od 1 do ${MAX_TRESC} znaków.`);
    }
    let wersjaApp = null;
    if (d.wersjaApp !== undefined && d.wersjaApp !== null) {
      if (typeof d.wersjaApp !== 'string' || !REGEX_WERSJA.test(d.wersjaApp)) {
        return bladApi(res, 400, 'NIEPOPRAWNE_DANE', 'Pole "wersjaApp" jest niepoprawne.');
      }
      wersjaApp = d.wersjaApp;
    }
    const teraz = Date.now();
    if (q.ileDzis.get(u.id, teraz - DOBA).n >= LIMIT_NA_DOBE) {
      return bladApi(res, 429, 'ZA_DUZO_PROB', 'Wysłano już dziś dużo zgłoszeń. Spróbuj ponownie jutro.');
    }
    const id = crypto.randomUUID();
    q.wstaw.run(id, u.id, d.typ, krypto.szyfruj(tresc), wersjaApp, teraz, teraz);
    json(res, 201, {
      ok: true,
      zgloszenie: { id, typ: d.typ, tresc, status: 'nowe', odpowiedz: null, utworzono: teraz, zmieniono: teraz },
    });
  }

  function lista(req, res) {
    const u = konta.uwierzytelnij(req);
    if (!u) return bladApi(res, 401, 'BRAK_AUTORYZACJI', 'Wymagane zalogowanie.');
    json(res, 200, { ok: true, zgloszenia: q.moje.all(u.id).map(opis) });
  }

  async function obsluz(req, res, sciezka) {
    if (sciezka !== '/api/v1/zgloszenia') return false;
    if (req.method === 'POST') await utworz(req, res);
    else if (req.method === 'GET') lista(req, res);
    else bladApi(res, 405, 'NIEPOPRAWNE_DANE', 'Niedozwolona metoda.');
    return true;
  }

  return { obsluz };
}

module.exports = { utworzZgloszenia };
