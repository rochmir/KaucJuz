'use strict';
/**
 * KaucJuż – panel: wspólny komponent list (wyszukiwanie, zwijane filtry, paginacja 50/strona).
 * Odpowiedź API: {ok, strona, stron, razem, <klucz>: [...]}.
 */
(function () {
  const KJ = window.KJ;
  const el = KJ.el;

  /**
   * opcje:
   *  endpoint            – ścieżka względem /api/v1/admin (bez query)
   *  klucz               – nazwa pola tablicy w odpowiedzi
   *  szukaj              – tekst placeholdera pola szukania (false = bez wyszukiwania)
   *  filtry              – [{nazwa, etykieta, typ: 'select'|'date'|'tekst', opcje: [[wartosc, etykieta], ...]}]
   *  poczatkowe          – początkowe wartości filtrów i szukaj
   *  rzeczownik          – np. 'kont' (do „Razem: N kont”)
   *  render(wiersze, cel, odp, lista) – wypełnia kontener wyników
   *  pusty               – komunikat przy braku wyników
   *  akcje               – węzły dołączane do paska narzędzi (po prawej)
   */
  KJ.lista = function (opcje) {
    const filtry = opcje.filtry || [];
    const lista = {
      wartosci: Object.assign({ szukaj: '' }, opcje.poczatkowe || {}),
      strona: 1,
      stron: 1,
      razem: 0,
      wiersze: [],
      seq: 0
    };

    const pole = {}; // nazwa -> element formularza

    // ----- pasek narzędzi -----
    const maSzukaj = opcje.szukaj !== false;
    let inputSzukaj = null;
    let timer = null;
    const wrapSzukaj = maSzukaj
      ? el('div', { className: 'wyszukiwarka-pole-wrap' },
        el('span', { className: 'wyszukiwarka-ikona', 'aria-hidden': 'true' }),
        inputSzukaj = el('input', {
          type: 'search',
          className: 'pole-tekstowe wyszukiwarka-pole',
          placeholder: opcje.szukaj || 'Szukaj…',
          'aria-label': opcje.szukaj || 'Szukaj',
          value: lista.wartosci.szukaj || '',
          dataset: { szukajGlowne: '1' },
          onInput: () => {
            clearTimeout(timer);
            timer = setTimeout(() => {
              lista.wartosci.szukaj = inputSzukaj.value.trim();
              lista.strona = 1;
              lista.przeladuj();
            }, 300);
          }
        }))
      : null;

    const btnFiltry = filtry.length
      ? el('button', {
        type: 'button',
        className: 'btn btn-maly btn-kontur',
        'aria-expanded': 'false',
        onClick: () => {
          const otw = panelFiltrow.hidden;
          panelFiltrow.hidden = !otw;
          btnFiltry.setAttribute('aria-expanded', String(otw));
        }
      }, 'Filtry')
      : null;

    const info = el('span', { className: 'pasek-narzedzi-info', role: 'status' }, '');
    const toolbar = el('div', { className: 'pasek-narzedzi-tabeli' },
      el('div', { className: 'pasek-narzedzi-lewa' }, wrapSzukaj, btnFiltry),
      el('div', { className: 'pasek-narzedzi-akcje' }, info, opcje.akcje || null)
    );

    // ----- panel filtrów (zwijany) -----
    let panelFiltrow = null;
    if (filtry.length) {
      const pola = filtry.map((f) => {
        let input;
        if (f.typ === 'select') {
          input = el('select', { className: 'pole-tekstowe', id: 'f-' + opcje.klucz + '-' + f.nazwa },
            (f.opcje || []).map(([w, t]) => el('option', { value: w }, t)));
        } else {
          input = el('input', {
            type: f.typ === 'date' ? 'date' : 'text',
            className: 'pole-tekstowe',
            id: 'f-' + opcje.klucz + '-' + f.nazwa
          });
        }
        input.value = lista.wartosci[f.nazwa] || '';
        input.addEventListener('change', () => {
          lista.wartosci[f.nazwa] = input.value;
          lista.strona = 1;
          aktualizujLicznikFiltrow();
          lista.przeladuj();
        });
        pole[f.nazwa] = input;
        return el('div', { className: 'pole-grupa filtr-pole' },
          el('label', { className: 'etykieta-pola', htmlFor: input.id }, f.etykieta), input);
      });
      panelFiltrow = el('div', { className: 'panel-filtrow', hidden: true },
        el('div', { className: 'panel-filtrow-siatka' }, pola),
        el('button', {
          type: 'button',
          className: 'btn btn-maly btn-miekki',
          onClick: () => lista.ustawFiltry({}, true)
        }, 'Wyczyść filtry')
      );
    }

    const wynik = el('div', { className: 'lista-wynik' });

    // ----- paginacja -----
    const opisStrony = el('div', { className: 'paginacja-opis' }, '');
    const btnPoprz = el('button', { type: 'button', className: 'btn btn-maly btn-kontur', onClick: () => idz(lista.strona - 1) }, '‹ Poprzednia');
    const btnNast = el('button', { type: 'button', className: 'btn btn-maly btn-kontur', onClick: () => idz(lista.strona + 1) }, 'Następna ›');
    const paginacja = el('div', { className: 'pasek-paginacji' },
      opisStrony, el('div', { className: 'paginacja-przyciski' }, btnPoprz, btnNast));

    function idz(n) {
      if (n < 1 || n > lista.stron) return;
      lista.strona = n;
      lista.przeladuj();
      wezel.scrollIntoView({ block: 'start', behavior: 'smooth' });
    }

    function aktualizujLicznikFiltrow() {
      if (!btnFiltry) return;
      const n = filtry.filter((f) => lista.wartosci[f.nazwa]).length;
      btnFiltry.textContent = n ? `Filtry (${n})` : 'Filtry';
    }

    function aktualizujPaginacje() {
      opisStrony.textContent = `Strona ${lista.strona} z ${lista.stron}`;
      btnPoprz.disabled = lista.strona <= 1;
      btnNast.disabled = lista.strona >= lista.stron;
      paginacja.hidden = lista.stron <= 1;
    }

    // ----- ładowanie -----
    lista.przeladuj = async function () {
      const moje = ++lista.seq;
      wezel.classList.add('laduje');
      const par = { strona: lista.strona };
      if (maSzukaj) par.szukaj = lista.wartosci.szukaj;
      filtry.forEach((f) => { par[f.nazwa] = lista.wartosci[f.nazwa]; });
      const odp = await KJ.api(opcje.endpoint + KJ.qs(par));
      if (moje !== lista.seq) return; // nieaktualna odpowiedź
      wezel.classList.remove('laduje');
      if (odp && odp.ok) {
        lista.wiersze = odp[opcje.klucz] || [];
        lista.strona = odp.strona || 1;
        lista.stron = odp.stron || 1;
        lista.razem = odp.razem != null ? odp.razem : lista.wiersze.length;
        info.textContent = `Razem: ${KJ.liczba(lista.razem)}${opcje.rzeczownik ? ' ' + opcje.rzeczownik : ''}`;
        KJ.czysc(wynik);
        if (!lista.wiersze.length) {
          wynik.appendChild(el('div', { className: 'stan-pusty' }, opcje.pusty || 'Brak wyników.'));
        } else {
          opcje.render(lista.wiersze, wynik, odp, lista);
        }
        aktualizujPaginacje();
        if (opcje.poZaladowaniu) opcje.poZaladowaniu(odp, lista);
      } else if (odp._status !== 401) {
        KJ.wstaw(wynik, el('div', { className: 'stan-pusty stan-blad' }, KJ.blad(odp, 'Nie udało się pobrać listy.')));
        paginacja.hidden = true;
      }
    };

    /** Ustawia wartości filtrów (i szukaj) z zewnątrz i przeładowuje. czyscWszystkie=true zeruje resztę. */
    lista.ustawFiltry = function (wartosci, odswiez) {
      const nowe = { szukaj: '' };
      if (!odswiez) Object.assign(nowe, lista.wartosci);
      Object.assign(nowe, wartosci || {});
      if (odswiez && !Object.keys(wartosci || {}).length) nowe.szukaj = '';
      lista.wartosci = nowe;
      if (inputSzukaj) inputSzukaj.value = nowe.szukaj || '';
      filtry.forEach((f) => { if (pole[f.nazwa]) pole[f.nazwa].value = nowe[f.nazwa] || ''; });
      lista.strona = 1;
      aktualizujLicznikFiltrow();
      if (panelFiltrow && filtry.some((f) => nowe[f.nazwa])) {
        panelFiltrow.hidden = false;
        btnFiltry.setAttribute('aria-expanded', 'true');
      }
      return lista.przeladuj();
    };

    const wezel = el('div', { className: 'lista' }, toolbar, panelFiltrow, wynik, paginacja);
    lista.wezel = wezel;
    lista.focusSzukaj = () => { if (inputSzukaj) inputSzukaj.focus(); };
    aktualizujLicznikFiltrow();
    aktualizujPaginacje();
    return lista;
  };

  /**
   * Tabela. kolumny: [{naglowek, klasa, render(wiersz) -> Node|string}].
   * Zwraca węzeł karty z tabelą (wstawiany do kontenera wyników).
   */
  KJ.tabela = function (kolumny, wiersze, opcje) {
    opcje = opcje || {};
    const thead = el('thead', {}, el('tr', {},
      kolumny.map((k) => el('th', { scope: 'col', className: k.klasa || '' }, k.naglowek))));
    const tbody = el('tbody', {}, wiersze.map((w) => {
      const tr = el('tr', {}, kolumny.map((k) => {
        const tresc = k.render(w);
        return el('td', { className: k.klasa || '', 'data-etykieta': k.naglowek }, tresc == null ? '—' : tresc);
      }));
      if (opcje.klasaWiersza) {
        const kl = opcje.klasaWiersza(w);
        if (kl) tr.className = kl;
      }
      return tr;
    }));
    return el('div', { className: 'karta-tabeli' },
      el('div', { className: 'tabela-opakowanie' },
        el('table', { className: 'tabela-danych tabela-narzedziowa' }, thead, tbody)));
  };

  /** Mały przycisk akcji w tabeli. */
  KJ.przyciskTabeli = function (tekst, klasa, onClick, tytul) {
    return el('button', {
      type: 'button',
      className: 'btn-tabela' + (klasa ? ' ' + klasa : ''),
      title: tytul || tekst,
      onClick
    }, tekst);
  };
})();
