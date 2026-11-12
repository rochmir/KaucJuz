'use strict';
/** KaucJuż – panel: sekcja Regulamin (edytor Markdown, podgląd KaucMd, publikacja kolejnej wersji, historia). */
(function () {
  const KJ = window.KJ;
  const el = KJ.el;
  const MAX_BAJTOW = 100 * 1024;

  let kontenerRef = null;
  let aktualna = null; // {wersja, md, utworzono}
  let edytor;
  let podglad;
  let tryb = 'edycja'; // tylko na wąskich ekranach
  let btnPublikuj;
  let licznik;
  let nagl;
  let historiaWezel;
  let wezlyTryb = {};

  function bajty(s) { return new TextEncoder().encode(s).length; }

  function odswiezPodglad() {
    // KaucMd ucieka HTML z wejścia, więc wynik zawiera wyłącznie własne znaczniki
    podglad.innerHTML = window.KaucMd.render(edytor.value);
    const b = bajty(edytor.value);
    licznik.textContent = `${KJ.liczba(b)} / ${KJ.liczba(MAX_BAJTOW)} B`;
    licznik.classList.toggle('przekroczony', b > MAX_BAJTOW);
    const zmieniony = aktualna && edytor.value !== aktualna.md;
    btnPublikuj.disabled = !edytor.value.trim() || b > MAX_BAJTOW || !zmieniony;
  }

  function ustawTryb(t) {
    tryb = t;
    kontenerRef.classList.toggle('tryb-podglad', t === 'podglad');
    Object.entries(wezlyTryb).forEach(([k, b]) => {
      b.classList.toggle('aktywny', k === t);
      b.setAttribute('aria-pressed', String(k === t));
    });
  }

  async function publikuj() {
    const nastepna = ((aktualna && aktualna.wersja) || 0) + 1;
    const tak = await KJ.potwierdz({
      tytul: `Publikacja wersji ${nastepna}`,
      tekst: `Opublikować regulamin jako wersję ${nastepna}? Od razu pojawi się na stronie kaucjuz.pl/regulamin.html. Poprzednie wersje zostaną w historii.`,
      przycisk: `Opublikuj jako wersję ${nastepna}`,
      ostrzezenie: false
    });
    if (!tak) return;
    btnPublikuj.disabled = true;
    const odp = await KJ.api('regulamin', { method: 'POST', body: { md: edytor.value } });
    if (odp.ok) {
      KJ.toast(`Opublikowano wersję ${nastepna}`);
      await zaladuj();
    } else {
      KJ.toast(KJ.blad(odp, 'Nie udało się opublikować regulaminu'), 'blad');
      odswiezPodglad();
    }
  }

  async function podgladStarej(wersja, wezel) {
    const odp = await KJ.api(`regulamin/${encodeURIComponent(wersja)}`);
    if (!odp.ok) { KJ.toast(KJ.blad(odp, 'Nie udało się pobrać wersji'), 'blad'); return null; }
    const dane = odp.wersja && typeof odp.wersja === 'object' ? odp.wersja : odp;
    return dane;
  }

  function renderHistorii(historia) {
    KJ.czysc(historiaWezel);
    if (!historia || !historia.length) {
      historiaWezel.appendChild(el('p', { className: 'pole-podpowiedz' }, 'Brak wcześniejszych wersji.'));
      return;
    }
    historiaWezel.appendChild(el('ul', { className: 'historia-lista' }, historia.map((h) => {
      const podgladStarejWezel = el('div', { className: 'historia-podglad tekst-md', hidden: true });
      const btnPodglad = el('button', { type: 'button', className: 'btn-tabela', 'aria-expanded': 'false' }, 'Podgląd');
      let md = null;
      btnPodglad.addEventListener('click', async () => {
        if (!podgladStarejWezel.hidden) {
          podgladStarejWezel.hidden = true;
          btnPodglad.setAttribute('aria-expanded', 'false');
          btnPodglad.textContent = 'Podgląd';
          return;
        }
        if (md == null) {
          const d = await podgladStarej(h.wersja);
          if (!d) return;
          md = d.md || '';
          podgladStarejWezel.innerHTML = window.KaucMd.render(md);
        }
        podgladStarejWezel.hidden = false;
        btnPodglad.setAttribute('aria-expanded', 'true');
        btnPodglad.textContent = 'Zwiń';
      });
      const btnWczytaj = el('button', { type: 'button', className: 'btn-tabela' }, 'Wczytaj do edytora');
      btnWczytaj.addEventListener('click', async () => {
        if (edytor.value !== (aktualna && aktualna.md)) {
          const tak = await KJ.potwierdz({
            tytul: 'Zastąpić treść w edytorze?',
            tekst: `Niezapisane zmiany w edytorze zostaną zastąpione treścią wersji ${h.wersja}.`,
            przycisk: 'Wczytaj'
          });
          if (!tak) return;
        }
        if (md == null) {
          const d = await podgladStarej(h.wersja);
          if (!d) return;
          md = d.md || '';
        }
        edytor.value = md;
        odswiezPodglad();
        KJ.toast(`Wczytano wersję ${h.wersja} do edytora (jeszcze nie opublikowano)`, 'info');
        edytor.scrollIntoView({ block: 'center', behavior: 'smooth' });
      });
      return el('li', { className: 'historia-element' },
        el('div', { className: 'historia-wiersz' },
          el('strong', {}, `Wersja ${h.wersja}`),
          el('span', { className: 'pole-podpowiedz' }, KJ.data(h.utworzono)),
          el('span', { className: 'wer-odstep' }),
          btnPodglad, btnWczytaj),
        podgladStarejWezel);
    })));
  }

  async function zaladuj() {
    const odp = await KJ.api('regulamin');
    if (!odp.ok) {
      if (odp._status !== 401) KJ.toast(KJ.blad(odp, 'Nie udało się pobrać regulaminu'), 'blad');
      return;
    }
    aktualna = odp.aktualny || { wersja: 0, md: '' };
    edytor.value = aktualna.md || '';
    nagl.textContent = `Obecnie obowiązuje wersja ${aktualna.wersja} (${KJ.data(aktualna.utworzono)}). Edycja przygotowuje wersję ${aktualna.wersja + 1}.`;
    btnPublikuj.textContent = `Opublikuj jako wersję ${aktualna.wersja + 1}`;
    odswiezPodglad();
    renderHistorii(odp.historia || []);
  }

  KJ.rejestruj({
    id: 'regulamin',
    tytul: 'Regulamin',
    sciezka: 'Panel / Regulamin',
    montuj(kontener) {
      aktualna = null;
      kontenerRef = el('div', { className: 'regulamin-edytor' });
      nagl = el('p', { className: 'pole-podpowiedz' }, 'Ładowanie…');
      edytor = el('textarea', {
        className: 'pole-tekstowe regulamin-textarea', id: 'regulamin-md', spellcheck: 'true',
        'aria-label': 'Treść regulaminu w Markdown', onInput: odswiezPodglad
      });
      podglad = el('div', { className: 'regulamin-podglad tekst-md', 'aria-label': 'Podgląd regulaminu' });
      licznik = el('span', { className: 'licznik-znakow' }, '');
      btnPublikuj = el('button', { type: 'button', className: 'btn btn-glowny', onClick: publikuj, disabled: true }, 'Opublikuj');
      historiaWezel = el('div', {});

      wezlyTryb = {
        edycja: el('button', { type: 'button', className: 'btn btn-maly btn-miekki aktywny', 'aria-pressed': 'true', onClick: () => ustawTryb('edycja') }, 'Edycja'),
        podglad: el('button', { type: 'button', className: 'btn btn-maly btn-miekki', 'aria-pressed': 'false', onClick: () => ustawTryb('podglad') }, 'Podgląd')
      };

      kontenerRef.append(
        el('div', { className: 'regulamin-pasek' },
          el('div', { className: 'przelacznik-trybu', role: 'group', 'aria-label': 'Tryb widoku' }, wezlyTryb.edycja, wezlyTryb.podglad),
          licznik, el('span', { className: 'wer-odstep' }), btnPublikuj),
        el('div', { className: 'regulamin-dwa' },
          el('div', { className: 'regulamin-kolumna regulamin-kol-edycja' }, edytor),
          el('div', { className: 'regulamin-kolumna regulamin-kol-podglad' }, el('div', { className: 'karta-pulpitu regulamin-karta' }, podglad))));

      kontener.append(
        nagl,
        kontenerRef,
        el('div', { className: 'karta-pulpitu' },
          el('div', { className: 'karta-glowa' }, el('div', { className: 'karta-glowa-tekst' }, el('h3', { className: 'karta-tytul' }, 'Historia wersji'))),
          el('div', { className: 'karta-wnetrze' }, historiaWezel)));
    },
    pokaz() {
      // nie nadpisuj niepublikowanego szkicu przy powrocie do sekcji
      if (aktualna && edytor.value !== aktualna.md) { odswiezPodglad(); return; }
      zaladuj();
    }
  });
})();
