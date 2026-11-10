'use strict';
// KaucJuż – słownik sieci sklepów (GET /api/v1/sieci).

const { wyslij, bladApi } = require('./wspolne');

function utworzSieci({ db }) {
  function obsluz(req, res, sciezka) {
    if (sciezka !== '/api/v1/sieci') return false;
    if (req.method !== 'GET') {
      bladApi(res, 405, 'NIEPOPRAWNE_DANE', 'Niedozwolona metoda.');
      return true;
    }
    const wiersz = db.prepare("SELECT wartosc FROM ustawienia WHERE klucz = 'wersja_sieci'").get();
    const wersja = wiersz ? Number(wiersz.wartosc) : 1;
    const sieci = db
      .prepare('SELECT id, nazwa, litera, kolor, tylko_placowka, aktywna FROM sieci ORDER BY kolejnosc, nazwa')
      .all()
      .map((s) => ({
        id: s.id,
        nazwa: s.nazwa,
        litera: s.litera,
        kolor: s.kolor,
        tylkoPlacowka: s.tylko_placowka === 1,
        aktywna: s.aktywna === 1,
      }));
    wyslij(res, 200, JSON.stringify({ ok: true, wersja, sieci }), 'application/json; charset=utf-8', {
      'Cache-Control': 'no-cache',
    });
    return true;
  }
  return { obsluz };
}

module.exports = { utworzSieci };
