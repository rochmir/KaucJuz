'use strict';
/** KaucJuż – panel: sekcja Zgłoszenia od użytkowników. */
(function () {
  const KJ = window.KJ;
  const el = KJ.el;
  let lista = null;

  const STATUSY = {
    nowe: ['Nowe', 'czerwony'],
    przyjete: ['Przyjęte', 'niebieski'],
    odrzucone: ['Odrzucone', 'szary'],
    zrobione: ['Zrobione', 'zielony']
  };
  const TYPY = { blad: 'Błąd', pomysl: 'Pomysł', inne: 'Inne' };

  function karta(z) {
    const st = STATUSY[z.status] || STATUSY.nowe;
    const wezlStatus = el('span', { className: 'zgl-status' }, KJ.badge(st[0], st[1]));

    const sel = el('select', { className: 'pole-tekstowe', id: 'zgl-status-' + z.id },
      (z.status === 'nowe' ? [['nowe', 'Nowe (bez decyzji)']] : []).concat([['przyjete', 'Przyjęte'], ['odrzucone', 'Odrzucone'], ['zrobione', 'Zrobione']])
        .map(([w, t]) => el('option', { value: w }, t)));
    sel.value = z.status;
    const odpowiedz = el('textarea', {
      className: 'pole-tekstowe', id: 'zgl-odp-' + z.id, rows: 3, maxlength: 2000,
      placeholder: 'Odpowiedź widoczna dla użytkownika w aplikacji'
    });
    odpowiedz.value = z.odpowiedz || '';
    const notatka = el('textarea', {
      className: 'pole-tekstowe', id: 'zgl-not-' + z.id, rows: 2, maxlength: 2000,
      placeholder: 'Prywatna notatka (niewidoczna dla użytkownika)'
    });
    notatka.value = z.notatka || '';
    const btn = el('button', { type: 'button', className: 'btn btn-glowny btn-maly' }, 'Zapisz');
    btn.addEventListener('click', async () => {
      btn.disabled = true;
      const odp = await KJ.api(`zgloszenia/${encodeURIComponent(z.id)}`, {
        method: 'PUT',
        body: { status: sel.value, notatka: notatka.value.trim(), odpowiedz: odpowiedz.value.trim() }
      });
      btn.disabled = false;
      if (odp.ok) {
        KJ.toast('Zapisano zgłoszenie');
        z.status = sel.value;
        z.notatka = notatka.value.trim();
        z.odpowiedz = odpowiedz.value.trim();
        const nowy = STATUSY[z.status] || STATUSY.nowe;
        KJ.wstaw(wezlStatus, KJ.badge(nowy[0], nowy[1]));
      } else {
        KJ.toast(KJ.blad(odp, 'Nie udało się zapisać zgłoszenia'), 'blad');
      }
    });

    const formularz = el('div', { className: 'zgl-formularz', hidden: true },
      el('div', { className: 'pole-grupa' }, el('label', { className: 'etykieta-pola', htmlFor: sel.id }, 'Status'), sel),
      el('div', { className: 'pole-grupa' }, el('label', { className: 'etykieta-pola', htmlFor: odpowiedz.id }, 'Odpowiedź dla użytkownika'), odpowiedz),
      el('div', { className: 'pole-grupa' }, el('label', { className: 'etykieta-pola', htmlFor: notatka.id }, 'Notatka prywatna'), notatka),
      btn);

    const btnOtworz = el('button', {
      type: 'button', className: 'btn btn-maly btn-kontur', 'aria-expanded': 'false',
      onClick: () => {
        const otw = formularz.hidden;
        formularz.hidden = !otw;
        btnOtworz.setAttribute('aria-expanded', String(otw));
        btnOtworz.textContent = otw ? 'Zwiń' : 'Obsłuż';
      }
    }, 'Obsłuż');

    return el('article', { className: 'zgl-karta' },
      el('div', { className: 'zgl-glowa' },
        KJ.badge(TYPY[z.typ] || z.typ || 'Inne', z.typ === 'blad' ? 'czerwony' : z.typ === 'pomysl' ? 'niebieski' : 'szary'),
        wezlStatus,
        el('span', { className: 'zgl-meta' }, [
          z.uzytkownik || 'konto usunięte',
          z.wersjaApp ? 'v' + z.wersjaApp : null,
          KJ.data(z.utworzono)
        ].filter(Boolean).join(' · ')),
        el('span', { className: 'wer-odstep' }),
        btnOtworz),
      el('p', { className: 'zgl-tresc' }, z.tresc || ''),
      formularz);
  }

  KJ.rejestruj({
    id: 'zgloszenia',
    tytul: 'Zgłoszenia od użytkowników',
    sciezka: 'Panel / Zgłoszenia',
    montuj(kontener) {
      lista = KJ.lista({
        endpoint: 'zgloszenia',
        klucz: 'zgloszenia',
        szukaj: 'Szukaj w treści zgłoszeń',
        rzeczownik: 'zgłoszeń',
        pusty: 'Brak zgłoszeń spełniających kryteria.',
        filtry: [
          { nazwa: 'status', etykieta: 'Status', typ: 'select', opcje: [['', 'Wszystkie'], ['nowe', 'Nowe'], ['przyjete', 'Przyjęte'], ['odrzucone', 'Odrzucone'], ['zrobione', 'Zrobione']] },
          { nazwa: 'typ', etykieta: 'Typ', typ: 'select', opcje: [['', 'Wszystkie'], ['blad', 'Błąd'], ['pomysl', 'Pomysł'], ['inne', 'Inne']] }
        ],
        render: (wiersze, cel) => cel.appendChild(el('div', { className: 'zgl-lista' }, wiersze.map(karta)))
      });
      kontener.appendChild(lista.wezel);
    },
    pokaz(par) {
      if (par) lista.ustawFiltry(par, true);
      else lista.przeladuj();
    },
    szukaj() { if (lista) lista.focusSzukaj(); }
  });
})();
