'use strict';
/** KaucJuż – panel: sekcja Zgłoszenia od użytkowników. */
(function () {
  const KJ = window.KJ;
  const el = KJ.el;
  let lista = null;
  let modalPodglad = null;

  const STATUSY = {
    nowe: ['Nowe', 'czerwony'],
    przyjete: ['Przyjęte', 'niebieski'],
    odrzucone: ['Odrzucone', 'szary'],
    zrobione: ['Zrobione', 'zielony']
  };
  const TYPY = { blad: 'Błąd', pomysl: 'Pomysł', inne: 'Inne' };
  const TYPY_ZALACZNIKOW = {
    'image/jpeg': ['JPEG', 'jpg'],
    'image/png': ['PNG', 'png'],
    'image/webp': ['WebP', 'webp'],
    'video/mp4': ['MP4', 'mp4']
  };

  function zalacznikUrl(zgId, zalId, pobierz) {
    return `${KJ.API_BASE}/zgloszenia/${encodeURIComponent(zgId)}/zalaczniki/${encodeURIComponent(zalId)}${pobierz ? '?pobierz=1' : ''}`;
  }

  function zapewnijModalPodgladu() {
    if (modalPodglad) return modalPodglad;
    const tytul = el('h3', { className: 'modal-tytul', id: 'modal-zalacznik-tytul' }, 'Podgląd załącznika');
    const tresc = el('div', { className: 'modal-tresc zgl-modal-tresc' });
    const stopka = el('div', { className: 'modal-stopka' });
    const modal = el('div', {
      id: 'modal-zalacznik',
      className: 'modal-tlo',
      role: 'dialog',
      'aria-modal': 'true',
      'aria-labelledby': 'modal-zalacznik-tytul',
      hidden: true
    },
      el('div', { className: 'modal-karta zgl-modal-karta' },
        el('div', { className: 'modal-glowa' },
          tytul,
          el('button', { type: 'button', className: 'btn-zamknij-modal', 'data-zamknij-modal': true, title: 'Zamknij (Esc)', 'aria-label': 'Zamknij okno' }, '✕')),
        tresc,
        stopka));
    document.body.appendChild(modal);
    modalPodglad = { modal, tytul, tresc, stopka };
    return modalPodglad;
  }

  function otworzPodglad(z, a) {
    const m = zapewnijModalPodgladu();
    const info = TYPY_ZALACZNIKOW[a.typ] || ['Plik', 'bin'];
    const url = zalacznikUrl(z.id, a.id, false);
    const urlPobierz = zalacznikUrl(z.id, a.id, true);
    m.tytul.textContent = `Załącznik (${info[0]}, ${KJ.bajty(a.rozmiar)})`;
    const media = a.typ === 'video/mp4'
      ? el('video', { className: 'zgl-modal-media', src: url, controls: true, preload: 'metadata' })
      : el('img', { className: 'zgl-modal-media', src: url, alt: 'Podgląd załącznika' });
    KJ.wstaw(m.tresc, media);
    KJ.wstaw(m.stopka,
      KJ.linkPobierania(urlPobierz, 'Pobierz', 'btn btn-kontur btn-maly', `zalacznik-${a.id}.${info[1]}`),
      el('button', { type: 'button', className: 'btn btn-glowny btn-maly', 'data-zamknij-modal': true }, 'Zamknij'));
    m.modal._przyZamknieciu = () => {
      KJ.czysc(m.tresc);
    };
    KJ.otworzModal(m.modal);
  }

  function renderujZalaczniki(kontener, z) {
    KJ.czysc(kontener);
    const zalaczniki = Array.isArray(z.zalaczniki) ? z.zalaczniki : [];
    kontener.hidden = zalaczniki.length === 0;
    if (!zalaczniki.length) return;

    const elementy = zalaczniki.map((a) => {
      const info = TYPY_ZALACZNIKOW[a.typ] || ['Plik', 'bin'];
      const url = zalacznikUrl(z.id, a.id, false);
      const urlPobierz = zalacznikUrl(z.id, a.id, true);
      const podglad = a.typ === 'video/mp4'
        ? el('video', { className: 'zgl-zal-media', src: url, controls: true, preload: 'metadata' })
        : el('button', {
            type: 'button',
            className: 'zgl-zal-podglad-btn',
            title: 'Powiększ obraz',
            onClick: () => otworzPodglad(z, a)
          }, el('img', { className: 'zgl-zal-media', src: url, alt: 'Załącznik do zgłoszenia', loading: 'lazy' }));

      return el('div', { className: 'zgl-zal-karta' },
        el('div', { className: 'zgl-zal-ramka' }, podglad),
        el('div', { className: 'zgl-zal-dol' },
          el('span', { className: 'zgl-zal-meta' }, `${info[0]} · ${KJ.bajty(a.rozmiar)}`),
          el('div', { className: 'zgl-zal-akcje' },
            el('button', { type: 'button', className: 'btn-tabela', onClick: () => otworzPodglad(z, a) }, 'Podgląd'),
            KJ.linkPobierania(urlPobierz, 'Pobierz', 'btn-tabela', `zalacznik-${a.id}.${info[1]}`))));
    });

    kontener.append(
      el('div', { className: 'zgl-zal-naglowek' }, `Załączniki (${zalaczniki.length})`),
      el('div', { className: 'zgl-zal-siatka' }, elementy)
    );
  }

  function karta(z) {
    const st = STATUSY[z.status] || STATUSY.nowe;
    const wezlStatus = el('span', { className: 'zgl-status' }, KJ.badge(st[0], st[1]));
    const wezelZalaczniki = el('div', { className: 'zgl-zalaczniki', hidden: true });
    renderujZalaczniki(wezelZalaczniki, z);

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
        z.zalaczniki = odp.zgloszenie && Array.isArray(odp.zgloszenie.zalaczniki) ? odp.zgloszenie.zalaczniki : [];
        const nowy = STATUSY[z.status] || STATUSY.nowe;
        KJ.wstaw(wezlStatus, KJ.badge(nowy[0], nowy[1]));
        renderujZalaczniki(wezelZalaczniki, z);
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
      wezelZalaczniki,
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
