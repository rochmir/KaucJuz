'use strict';
/** KaucJuż – panel: sekcja Testerzy (lista z wyszukiwaniem po stronie przeglądarki, paginacja 50/strona). */
(function () {
  const KJ = window.KJ;
  const el = KJ.el;
  const NA_STRONE = 50;

  let pelna = [];
  let filtr = '';
  let strona = 1;
  let wynik;
  let info;
  let opisStrony;
  let btnPoprz;
  let btnNast;
  let paginacja;
  let inputSzukaj;

  function przefiltrowane() {
    const f = filtr.toLowerCase();
    return f ? pelna.filter((t) => (t.email || '').toLowerCase().includes(f)) : pelna;
  }

  async function usun(t) {
    const tak = await KJ.potwierdz({
      tytul: 'Usunięcie wpisu testera',
      tekst: `Usunąć ${t.email} z listy zapisów na testy?`,
      przycisk: 'Usuń z listy'
    });
    if (!tak) return;
    const odp = await KJ.api('testerzy', { method: 'DELETE', body: { email: t.email } });
    if (odp.ok) {
      KJ.toast('Usunięto testera');
      pelna = pelna.filter((x) => x.email !== t.email);
      renderuj();
    } else {
      KJ.toast(KJ.blad(odp, 'Nie udało się usunąć testera'), 'blad');
    }
  }

  function renderuj() {
    const lista = przefiltrowane();
    const stron = Math.max(1, Math.ceil(lista.length / NA_STRONE));
    if (strona > stron) strona = stron;
    info.textContent = `Razem: ${KJ.liczba(lista.length)}${filtr ? ` (z ${KJ.liczba(pelna.length)})` : ''} testerów`;
    KJ.czysc(wynik);
    if (!lista.length) {
      wynik.appendChild(el('div', { className: 'stan-pusty' }, filtr ? 'Brak testerów spełniających kryteria.' : 'Brak zapisanych testerów.'));
    } else {
      const od = (strona - 1) * NA_STRONE;
      wynik.appendChild(KJ.tabela([
        {
          naglowek: 'Adres e-mail',
          render: (t) => el('span', {}, el('span', { className: 'pogrubienie' }, t.email),
            el('button', {
              type: 'button', className: 'btn-kopiuj', title: 'Kopiuj adres', 'aria-label': 'Kopiuj adres e-mail',
              onClick: () => KJ.kopiuj(t.email, 'Skopiowano adres')
            }, '⧉'))
        },
        { naglowek: 'Android', render: (t) => (t.android ? KJ.badge('Android', 'zielony') : KJ.badge('Inny', 'szary')) },
        { naglowek: 'Data zapisu', render: (t) => KJ.data(t.data) },
        { naglowek: 'Akcje', klasa: 'kol-akcje', render: (t) => KJ.przyciskTabeli('Usuń', 'koral', () => usun(t)) }
      ], lista.slice(od, od + NA_STRONE)));
    }
    opisStrony.textContent = `Strona ${strona} z ${stron}`;
    btnPoprz.disabled = strona <= 1;
    btnNast.disabled = strona >= stron;
    paginacja.hidden = stron <= 1;
  }

  async function zaladuj() {
    const odp = await KJ.api('testerzy');
    if (odp.ok) {
      pelna = odp.testerzy || [];
      renderuj();
    } else if (odp._status !== 401) {
      KJ.wstaw(wynik, el('div', { className: 'stan-pusty stan-blad' }, KJ.blad(odp, 'Nie udało się pobrać listy testerów.')));
    }
  }

  let timer = null;
  KJ.rejestruj({
    id: 'testerzy',
    tytul: 'Zapisy na testy aplikacji',
    sciezka: 'Panel / Testerzy',
    montuj(kontener) {
      inputSzukaj = el('input', {
        type: 'search', className: 'pole-tekstowe wyszukiwarka-pole', placeholder: 'Szukaj po adresie e-mail',
        'aria-label': 'Szukaj testera', dataset: { szukajGlowne: '1' },
        onInput: () => {
          clearTimeout(timer);
          timer = setTimeout(() => { filtr = inputSzukaj.value.trim(); strona = 1; renderuj(); }, 200);
        }
      });
      info = el('span', { className: 'pasek-narzedzi-info', role: 'status' }, '');
      wynik = el('div', { className: 'lista-wynik' });
      opisStrony = el('div', { className: 'paginacja-opis' });
      btnPoprz = el('button', { type: 'button', className: 'btn btn-maly btn-kontur', onClick: () => { strona--; renderuj(); } }, '‹ Poprzednia');
      btnNast = el('button', { type: 'button', className: 'btn btn-maly btn-kontur', onClick: () => { strona++; renderuj(); } }, 'Następna ›');
      paginacja = el('div', { className: 'pasek-paginacji' }, opisStrony, el('div', { className: 'paginacja-przyciski' }, btnPoprz, btnNast));

      kontener.append(el('div', { className: 'lista' },
        el('div', { className: 'pasek-narzedzi-tabeli' },
          el('div', { className: 'pasek-narzedzi-lewa' },
            el('div', { className: 'wyszukiwarka-pole-wrap' }, el('span', { className: 'wyszukiwarka-ikona', 'aria-hidden': 'true' }), inputSzukaj)),
          el('div', { className: 'pasek-narzedzi-akcje' }, info,
            KJ.linkPobierania(`${KJ.API_BASE}/testerzy.csv`, 'Pobierz CSV', 'btn btn-kontur btn-maly', 'testerzy.csv'))),
        wynik, paginacja));
    },
    pokaz() { zaladuj(); },
    szukaj() { if (inputSzukaj) inputSzukaj.focus(); }
  });
})();
