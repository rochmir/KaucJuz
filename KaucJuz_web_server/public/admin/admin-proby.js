'use strict';
/**
 * KaucJuż – panel: sekcja „Zdjęcia do nauki”.
 * Lista (siatka miniatur z filtrami) oraz pełnoekranowy widok weryfikacji:
 * zdjęcie na <canvas>, edycja danych i „mapowanie” – ramki pól rysowane przeciągnięciem
 * (współrzędne względne 0–1: x, y = lewy górny róg, w, h = rozmiar).
 */
(function () {
  const KJ = window.KJ;
  const el = KJ.el;

  const POLA = [
    { id: 'siec', etykieta: 'Sieć', kolor: '#2E7BFF', tekstNaKolorze: '#FFFFFF' },
    { id: 'kwota', etykieta: 'Kwota', kolor: '#16D67A', tekstNaKolorze: '#0C2419' },
    { id: 'dataWydania', etykieta: 'Data wydania', kolor: '#FFC22E', tekstNaKolorze: '#0C2419' },
    { id: 'termin', etykieta: 'Termin', kolor: '#FF5C5C', tekstNaKolorze: '#0C2419' },
    { id: 'kod', etykieta: 'Kod', kolor: '#A855F7', tekstNaKolorze: '#FFFFFF' },
    { id: 'opakowania', etykieta: 'Opakowania', kolor: '#C0187A', tekstNaKolorze: '#FFFFFF' },
    { id: 'adres', etykieta: 'Adres sklepu', kolor: '#8B4A1F', tekstNaKolorze: '#FFFFFF' },
    { id: 'tylkoPlacowka', etykieta: 'Tylko ta placówka', kolor: '#55606E', tekstNaKolorze: '#FFFFFF' }
  ];
  // dawne ramki osobnych linii opakowań
  const DAWNE_POLA = { puszki: 'opakowania', butelki: 'opakowania' };
  const POLE_PO_ID = Object.fromEntries(POLA.map((p) => [p.id, p]));
  const STATUSY = { nowe: ['Do weryfikacji', 'ostrzezenie'], zweryfikowane: ['Zweryfikowane', 'zielony'], odrzucone: ['Odrzucone', 'szary'] };
  const UCHWYTY = ['nw', 'n', 'ne', 'e', 'se', 's', 'sw', 'w'];
  const MIN_ROZMIAR = 0.006;
  const PROMIEN_UCHWYTU = 11; // px (kciuk)

  let lista = null;
  let siecSlownik = [];

  const zdjecieUrl = (id) => `${KJ.API_BASE}/proby/${encodeURIComponent(id)}/zdjecie`;

  function kwotaTekst(gr) {
    return typeof gr === 'number' ? (gr / 100).toFixed(2).replace('.', ',') + ' zł' : '';
  }
  function nazwaSieci(id) {
    if (!id) return '';
    const s = siecSlownik.find((x) => x.id === id);
    return s ? s.nazwa || s.id : id;
  }

  // =====================================================================
  //  LISTA (siatka miniatur)
  // =====================================================================
  function renderujSiatke(wiersze, cel) {
    cel.appendChild(el('div', { className: 'siatka-miniatur siatka-proby' }, wiersze.map((p, idx) => {
      const st = STATUSY[p.status] || STATUSY.nowe;
      const dane = p.dane || {};
      const opis = [nazwaSieci(dane.siec), kwotaTekst(dane.kwotaGr)].filter(Boolean).join(' · ') || 'brak danych';
      return el('button', {
        type: 'button',
        className: 'karta-miniatury miniatura-proby',
        'aria-label': `Otwórz zdjęcie z dnia ${KJ.dzien(p.dzien)}, ${st[0]}`,
        onClick: () => otworz(wiersze.slice(), idx)
      },
        el('div', { className: 'miniatura-ramka' },
          el('img', { src: zdjecieUrl(p.id), alt: '', loading: 'lazy' }),
          el('span', { className: 'miniatura-status badge badge-' + st[1] }, st[0]),
          (p.pola || []).length ? el('span', { className: 'miniatura-ramki badge badge-szary' }, '▭ ' + p.pola.length) : null),
        el('div', { className: 'miniatura-opis' },
          el('span', { className: 'miniatura-nazwa' }, opis),
          el('span', { className: 'miniatura-rozmiar' }, KJ.dzien(p.dzien))));
    })));
  }

  // =====================================================================
  //  WIDOK WERYFIKACJI
  // =====================================================================
  const W = {
    elementy: [],
    idx: 0,
    rekord: null,
    pola: [],
    zaznaczona: -1,
    narzedzie: 'siec',
    brudny: false,
    zajety: false,
    img: null,
    obrazGotowy: false,
    // rozmiar canvasu w px CSS
    cw: 0,
    ch: 0,
    interakcja: null,
    wezly: {}
  };
  KJ.weryfikacjaOtwarta = false;

  function zbudujWidok() {
    const root = document.getElementById('weryfikacja');
    KJ.czysc(root);
    const w = W.wezly;

    w.btnWroc = el('button', { type: 'button', className: 'btn btn-miekki btn-maly', onClick: () => zamknij(), title: 'Wróć do listy (Esc)' }, '‹ Lista');
    w.licznik = el('span', { className: 'wer-licznik' }, '');
    w.status = el('span', { className: 'badge badge-szary' }, '');
    w.meta = el('span', { className: 'wer-meta' }, '');
    w.btnPoprz = el('button', { type: 'button', className: 'btn btn-miekki btn-maly', onClick: () => idz(-1), title: 'Poprzednie zdjęcie (←)' }, '‹ Poprzednie');
    w.btnNast = el('button', { type: 'button', className: 'btn btn-miekki btn-maly', onClick: () => idz(1), title: 'Następne zdjęcie (→)' }, 'Następne ›');

    w.canvas = el('canvas', { className: 'wer-canvas', role: 'img', 'aria-label': 'Zdjęcie bonu – narysuj ramki pól przeciągnięciem' });
    w.ladowanie = el('div', { className: 'wer-ladowanie' }, 'Ładowanie zdjęcia…');
    w.scena = el('div', { className: 'wer-scena' }, w.canvas, w.ladowanie);

    // dane od użytkownika
    w.siec = el('select', { className: 'pole-tekstowe', id: 'wer-siec', onChange: oznaczZmiane });
    w.kwota = el('input', { type: 'text', inputmode: 'decimal', className: 'pole-tekstowe', id: 'wer-kwota', placeholder: 'np. 6,00', autocomplete: 'off', onInput: oznaczZmiane });
    const zmianaZPodgladem = () => { oznaczZmiane(); odswiezZalezne(); };
    w.dataWyd = el('input', { type: 'date', className: 'pole-tekstowe', id: 'wer-data-wyd', onInput: zmianaZPodgladem, onChange: zmianaZPodgladem });
    w.termin = el('input', { type: 'date', className: 'pole-tekstowe', id: 'wer-termin', onChange: oznaczZmiane });
    w.dni = el('input', { type: 'number', min: '1', max: '730', step: '1', inputmode: 'numeric', className: 'pole-tekstowe', id: 'wer-dni', onInput: zmianaZPodgladem });
    const liczba = (id) => el('input', { type: 'number', min: '0', max: '1000', step: '1', inputmode: 'numeric', className: 'pole-tekstowe', id, onInput: () => { oznaczZmiane(); odswiezRazem(); } });
    w.puszki = liczba('wer-puszki');
    w.butelki = liczba('wer-butelki');
    w.opakowaniaInne = liczba('wer-opakowania-inne');
    w.razem = el('p', { className: 'wer-razem', 'aria-live': 'polite' });
    w.adres = el('input', { type: 'text', maxlength: '200', className: 'pole-tekstowe', id: 'wer-adres', autocomplete: 'off', onInput: oznaczZmiane });
    w.tylkoPlacowka = el('select', { className: 'pole-tekstowe', id: 'wer-tylko-placowka', onChange: oznaczZmiane },
      el('option', { value: 'nie' }, 'Nie'),
      el('option', { value: 'tak' }, 'Tak'));
    const etykieta = (et, input) => el('label', { className: 'etykieta-pola', htmlFor: input.id }, et);
    const grupa = (et, input, ...reszta) => el('div', { className: 'pole-grupa' }, etykieta(et, input), input, reszta);

    // przyciski zaznaczania ramek – każdy stoi przy nazwie swojego pola
    w.przyciskiPol = {};
    w.licznikiRamek = {};
    const przycisk = (id) => {
      const i = POLA.findIndex((p) => p.id === id);
      const p = POLA[i];
      w.licznikiRamek[id] = el('span', { className: 'wer-pole-ile' });
      w.przyciskiPol[id] = el('button', {
        type: 'button',
        className: 'wer-pole-btn',
        'aria-pressed': 'false',
        'aria-label': `Zaznacz na zdjęciu: ${p.etykieta}`,
        onClick: () => wybierzNarzedzie(id)
      },
        el('span', { className: 'wer-pole-kolor', style: { backgroundColor: p.kolor }, 'aria-hidden': 'true' }),
        el('span', { className: 'wer-pole-tekst' }, 'Zaznacz'),
        w.licznikiRamek[id],
        el('kbd', {}, String(i + 1)));
      return w.przyciskiPol[id];
    };
    const poleZRamka = (id, et, input) => el('div', { className: 'pole-grupa' },
      el('div', { className: 'wer-naglowek' }, etykieta(et, input), przycisk(id)), input);

    // termin: data wprost albo liczba dni od wydania
    const radio = () => el('input', { type: 'radio', name: 'wer-tryb-terminu', onChange: zmianaZPodgladem });
    w.trybData = radio();
    w.trybDni = radio();
    w.grupaTermin = grupa('Data ważności', w.termin);
    w.podgladTerminu = el('p', { className: 'pole-podpowiedz', 'aria-live': 'polite' });
    w.grupaDni = grupa('Liczba dni (1–730)', w.dni);
    // legend i przycisk w jednym rzędzie (przycisk poza legend, żeby nie trafił do nazwy grupy)
    const zestaw = (klasa, id, nazwa, ...tresc) => el('fieldset', { className: klasa ? 'wer-zestaw ' + klasa : 'wer-zestaw' },
      el('legend', { className: 'etykieta-pola' }, nazwa),
      przycisk(id),
      el('div', { className: 'wer-zestaw-tresc' }, tresc));
    const siec = poleZRamka('siec', 'Sieć', w.siec);
    const kwota = poleZRamka('kwota', 'Kwota (zł)', w.kwota);
    const dataWyd = poleZRamka('dataWydania', 'Data wydania', w.dataWyd);
    const termin = zestaw('wer-termin', 'termin', 'Termin ważności',
      el('div', { className: 'wer-tryby' },
        el('label', { className: 'wer-tryb' }, w.trybData, 'Data'),
        el('label', { className: 'wer-tryb' }, w.trybDni, 'Dni od wydania')),
      w.grupaTermin, w.grupaDni, w.podgladTerminu);
    // kodu nie zbieramy – tylko ramka
    const kod = el('div', { className: 'pole-grupa' },
      el('div', { className: 'wer-naglowek' }, el('span', { className: 'etykieta-pola' }, 'Kod'), przycisk('kod')),
      el('p', { className: 'pole-podpowiedz' }, 'Treści kodu nie zbieramy – zaznacz tylko miejsce na zdjęciu.'));
    const opakowania = zestaw('', 'opakowania', 'Opakowania',
      el('div', { className: 'wer-liczniki' },
        grupa('Puszki', w.puszki), grupa('Butelki', w.butelki), grupa('Bez podziału', w.opakowaniaInne)),
      w.razem,
      el('p', { className: 'pole-podpowiedz' }, 'Jedna ramka obejmuje wszystkie linie opakowań. „Bez podziału” wypełnij tylko wtedy, gdy na bonie jest samo „Opakowania jednorazowe”.'));
    const adres = poleZRamka('adres', 'Adres sklepu', w.adres);
    const tylkoPlacowka = poleZRamka('tylkoPlacowka', 'Ważny tylko w tej placówce', w.tylkoPlacowka);

    w.listaRamek = el('ul', { className: 'wer-ramki' });

    w.btnZatwierdz = el('button', { type: 'button', className: 'btn btn-glowny', onClick: () => zapisz('zweryfikowane') }, 'Zatwierdź');
    w.btnOdrzuc = el('button', { type: 'button', className: 'btn btn-miekki', onClick: () => zapisz('odrzucone') }, 'Odrzuć');
    w.btnZapisz = el('button', { type: 'button', className: 'btn btn-miekki', onClick: () => zapisz(null), title: 'Zapisz bez zmiany statusu (Ctrl+S)' }, 'Zapisz');
    w.btnNowe = el('button', { type: 'button', className: 'btn btn-miekki btn-maly', onClick: () => zapisz('nowe') }, 'Oznacz jako nowe');
    w.btnUsun = el('button', { type: 'button', className: 'btn btn-koral btn-maly', onClick: usunBiezace }, 'Usuń zdjęcie');
    w.podpowiedz = el('p', { className: 'pole-podpowiedz' }, 'Zatwierdzić można zdjęcie z co najmniej jedną ramką.');

    w.panel = el('div', { className: 'wer-panel' },
      el('h3', { className: 'wer-h' }, 'Dane od użytkownika'),
      el('p', { className: 'pole-podpowiedz' }, `Popraw, jeśli na zdjęciu widać co innego. Aby oznaczyć pole na zdjęciu, naciśnij „Zaznacz” przy jego nazwie (klawisze 1–${POLA.length}) i przeciągnij prostokąt. To samo pole można zaznaczyć kilka razy.`),
      siec, kwota, dataWyd, termin, kod, opakowania, adres, tylkoPlacowka,
      el('h3', { className: 'wer-h' }, 'Ramki na zdjęciu'),
      el('p', { className: 'pole-podpowiedz' }, 'Wybraną ramkę przesuń lub zmień uchwytami; Delete ją usuwa.'),
      w.listaRamek,
      el('div', { className: 'wer-akcje' }, w.btnZatwierdz, w.btnOdrzuc, w.btnZapisz),
      w.podpowiedz,
      el('div', { className: 'wer-akcje-dodatkowe' }, w.btnNowe, w.btnUsun)
    );

    root.append(
      el('div', { className: 'wer-gora' },
        w.btnWroc,
        el('div', { className: 'wer-tytul' }, el('strong', {}, 'Weryfikacja zdjęcia '), w.licznik),
        w.status, w.meta,
        el('span', { className: 'wer-odstep' }),
        w.btnPoprz, w.btnNast),
      el('div', { className: 'wer-tresc' }, w.scena, w.panel)
    );

    podepnijCanvas();
  }

  function otworz(elementy, idx) {
    W.elementy = elementy;
    const root = document.getElementById('weryfikacja');
    zbudujWidok();
    root.hidden = false;
    document.body.classList.add('weryfikacja-otwarta');
    KJ.weryfikacjaOtwarta = true;
    pokazRekord(idx);
    window.addEventListener('resize', przeliczRozmiar);
    W.wezly.btnWroc.focus();
  }

  function ustawSiec() {
    // Opcje sieci; wartość z rekordu spoza słownika dodajemy przy ładowaniu rekordu.
    KJ.wstaw(W.wezly.siec, el('option', { value: '' }, '— nie ustawiono —'),
      siecSlownik.map((s) => el('option', { value: s.id }, s.nazwa || s.id)));
  }

  async function zamknij(zPominieciemPotwierdzenia) {
    if (!KJ.weryfikacjaOtwarta) return;
    if (W.brudny && !zPominieciemPotwierdzenia) {
      const tak = await KJ.potwierdz({
        tytul: 'Niezapisane zmiany',
        tekst: 'Masz niezapisane zmiany przy tym zdjęciu. Zamknąć bez zapisywania?',
        przycisk: 'Zamknij bez zapisu'
      });
      if (!tak) return;
    }
    document.getElementById('weryfikacja').hidden = true;
    document.body.classList.remove('weryfikacja-otwarta');
    KJ.weryfikacjaOtwarta = false;
    window.removeEventListener('resize', przeliczRozmiar);
    W.img = null;
    W.rekord = null;
    if (lista) lista.przeladuj();
  }
  KJ.zamknijWeryfikacje = () => zamknij();

  // ----- ładowanie rekordu -----
  function pokazRekord(idx) {
    const w = W.wezly;
    ustawSiec();
    W.idx = idx;
    W.rekord = W.elementy[idx];
    const p = W.rekord;
    W.pola = (p.pola || []).map((r) => ({ pole: DAWNE_POLA[r.pole] || r.pole, x: +r.x, y: +r.y, w: +r.w, h: +r.h }))
      .filter((r) => POLE_PO_ID[r.pole] && [r.x, r.y, r.w, r.h].every(isFinite));
    W.zaznaczona = -1;
    W.brudny = false;
    W.interakcja = null;
    W.obrazGotowy = false;

    const dane = p.dane || {};
    if (dane.siec && !siecSlownik.some((s) => s.id === dane.siec)) {
      w.siec.appendChild(el('option', { value: dane.siec }, dane.siec));
    }
    w.siec.value = dane.siec || '';
    w.kwota.value = typeof dane.kwotaGr === 'number' ? (dane.kwotaGr / 100).toFixed(2).replace('.', ',') : '';
    w.dataWyd.value = dane.dataWydania || '';
    w.termin.value = dane.termin || '';
    const maDni = typeof dane.dniWaznosci === 'number';
    w.dni.value = maDni ? String(dane.dniWaznosci) : '';
    w.trybDni.checked = maDni;
    w.trybData.checked = !maDni;
    for (const k of ['puszki', 'butelki', 'opakowaniaInne']) w[k].value = typeof dane[k] === 'number' ? String(dane[k]) : '';
    odswiezRazem();
    w.adres.value = dane.adres || '';
    w.tylkoPlacowka.value = dane.tylkoPlacowka === true ? 'tak' : 'nie';
    odswiezZalezne();

    w.licznik.textContent = `${idx + 1} z ${W.elementy.length}`;
    w.btnPoprz.disabled = idx <= 0;
    w.btnNast.disabled = idx >= W.elementy.length - 1;
    w.meta.textContent = `Dzień: ${KJ.dzien(p.dzien)}`;
    odswiezStatus();
    wybierzNarzedzie(W.narzedzie);
    odswiezRamki();

    w.ladowanie.hidden = false;
    w.ladowanie.textContent = 'Ładowanie zdjęcia…';
    const img = new Image();
    W.img = img;
    img.onload = () => {
      if (W.img !== img) return;
      W.obrazGotowy = true;
      w.ladowanie.hidden = true;
      przeliczRozmiar();
    };
    img.onerror = () => {
      if (W.img !== img) return;
      w.ladowanie.hidden = false;
      w.ladowanie.textContent = 'Nie udało się wczytać zdjęcia.';
    };
    img.src = zdjecieUrl(p.id);

    // rozgrzej cache następnego zdjęcia
    const nast = W.elementy[idx + 1];
    if (nast) new Image().src = zdjecieUrl(nast.id);
  }

  function odswiezStatus() {
    const w = W.wezly;
    const st = STATUSY[W.rekord.status] || STATUSY.nowe;
    w.status.className = 'badge badge-' + st[1];
    w.status.textContent = st[0];
    w.btnNowe.hidden = W.rekord.status === 'nowe';
    odswiezPrzyciski();
  }

  function odswiezPrzyciski() {
    const w = W.wezly;
    const brakRamek = W.pola.length === 0;
    w.btnZatwierdz.disabled = brakRamek || W.zajety;
    w.btnOdrzuc.disabled = W.zajety;
    w.btnZapisz.disabled = W.zajety;
    w.btnUsun.disabled = W.zajety;
    w.btnZatwierdz.title = brakRamek ? 'Najpierw zaznacz przynajmniej jedno pole na zdjęciu' : 'Zatwierdź i przejdź dalej';
    w.podpowiedz.hidden = !brakRamek;
  }

  function oznaczZmiane() { W.brudny = true; }

  // Suma trzech liczników opakowań – tylko do podglądu, nigdzie nie zapisywana.
  function odswiezRazem() {
    const w = W.wezly;
    const suma = [w.puszki, w.butelki, w.opakowaniaInne].reduce((s, p) => s + (Number(p.value) || 0), 0);
    const tekst = `Razem: ${suma}`;
    if (w.razem.textContent !== tekst) w.razem.textContent = tekst;
  }

  // Widoczność trybu terminu i podgląd wyliczonej daty.
  function odswiezZalezne() {
    const w = W.wezly;
    const trybDni = w.trybDni.checked;
    w.grupaTermin.hidden = trybDni;
    w.grupaDni.hidden = !trybDni;
    let podglad = '';
    if (trybDni) {
      const dni = Number(w.dni.value);
      const data = new Date(w.dataWyd.value + 'T00:00:00Z');
      if (!w.dataWyd.value || isNaN(data)) podglad = 'Uzupełnij datę wydania, aby wyliczyć termin';
      else if (!Number.isInteger(dni) || dni < 1 || dni > 730) podglad = 'Wpisz liczbę dni od 1 do 730.';
      else {
        data.setUTCDate(data.getUTCDate() + dni);
        const dwa = (n) => String(n).padStart(2, '0');
        podglad = `Termin: ${dwa(data.getUTCDate())}.${dwa(data.getUTCMonth() + 1)}.${data.getUTCFullYear()}`;
      }
    }
    // bez zmiany tekstu nie ruszamy węzła, żeby czytnik ekranu nie powtarzał komunikatu
    if (w.podgladTerminu.textContent !== podglad) w.podgladTerminu.textContent = podglad;
  }

  // ----- narzędzia i lista ramek -----
  function wybierzNarzedzie(id) {
    W.narzedzie = id;
    for (const [pole, b] of Object.entries(W.wezly.przyciskiPol)) {
      const aktywny = pole === id;
      b.classList.toggle('aktywny', aktywny);
      b.setAttribute('aria-pressed', String(aktywny));
      b.querySelector('.wer-pole-tekst').textContent = aktywny ? '✓ Zaznaczasz' : 'Zaznacz';
    }
  }

  // bez przebudowy listy, żeby nie zgubić fokusu klawiatury
  function wybierzRamke(i) {
    W.zaznaczona = i;
    [...W.wezly.listaRamek.children].forEach((li, n) => {
      li.classList.toggle('zaznaczona', n === i);
      li.firstChild.setAttribute('aria-pressed', String(n === i));
    });
    rysuj();
  }

  function odswiezRamki() {
    const w = W.wezly;
    KJ.czysc(w.listaRamek);
    if (!W.pola.length) {
      w.listaRamek.appendChild(el('li', { className: 'wer-ramki-pusto' }, 'Brak ramek.'));
    }
    W.pola.forEach((r, i) => {
      const def = POLE_PO_ID[r.pole];
      w.listaRamek.appendChild(el('li', { className: 'wer-ramka' + (i === W.zaznaczona ? ' zaznaczona' : '') },
        el('button', {
          type: 'button', className: 'wer-ramka-wybor', 'aria-pressed': String(i === W.zaznaczona),
          onClick: () => wybierzRamke(i)
        },
          el('span', { className: 'wer-pole-kolor', style: { backgroundColor: def.kolor }, 'aria-hidden': 'true' }),
          def.etykieta),
        el('button', {
          type: 'button', className: 'btn-tabela koral wer-ramka-usun', 'aria-label': `Usuń ramkę ${i + 1}: ${def.etykieta}`,
          onClick: () => usunRamke(i)
        }, 'Usuń')));
    });
    for (const p of POLA) {
      const ile = W.pola.filter((r) => r.pole === p.id).length;
      w.licznikiRamek[p.id].textContent = ile ? `×${ile}` : '';
      w.przyciskiPol[p.id].title = `Ramek na zdjęciu: ${ile}`;
    }
    odswiezPrzyciski();
  }

  function usunRamke(i) {
    if (i < 0 || i >= W.pola.length) return;
    const w = W.wezly;
    const fokusNaLiscie = w.listaRamek.contains(document.activeElement);
    const [usunieta] = W.pola.splice(i, 1);
    W.zaznaczona = -1;
    oznaczZmiane();
    odswiezRamki();
    rysuj();
    if (fokusNaLiscie) {
      // fokus na sąsiednią ramkę, a gdy nie ma żadnej – na przycisk zaznaczania tego pola
      const li = w.listaRamek.children[Math.min(i, W.pola.length - 1)];
      (W.pola.length ? li.firstChild : w.przyciskiPol[usunieta.pole]).focus();
    }
  }

  // ----- rozmiar i rysowanie -----
  function przeliczRozmiar() {
    if (!W.obrazGotowy || !W.img) return;
    const scena = W.wezly.scena;
    const maxW = Math.max(scena.clientWidth - 16, 50);
    const maxH = Math.max(scena.clientHeight - 16, 50);
    const iw = W.img.naturalWidth || 1;
    const ih = W.img.naturalHeight || 1;
    const skala = Math.min(maxW / iw, maxH / ih);
    W.cw = Math.max(1, Math.floor(iw * skala));
    W.ch = Math.max(1, Math.floor(ih * skala));
    const dpr = window.devicePixelRatio || 1;
    const c = W.wezly.canvas;
    c.width = Math.round(W.cw * dpr);
    c.height = Math.round(W.ch * dpr);
    c.style.width = W.cw + 'px';
    c.style.height = W.ch + 'px';
    rysuj();
  }

  function uchwyty(r) {
    const x0 = r.x * W.cw;
    const y0 = r.y * W.ch;
    const x1 = (r.x + r.w) * W.cw;
    const y1 = (r.y + r.h) * W.ch;
    const xs = (x0 + x1) / 2;
    const ys = (y0 + y1) / 2;
    return {
      nw: [x0, y0], n: [xs, y0], ne: [x1, y0], e: [x1, ys],
      se: [x1, y1], s: [xs, y1], sw: [x0, y1], w: [x0, ys]
    };
  }

  function rysuj() {
    const c = W.wezly.canvas;
    if (!c || !W.obrazGotowy) return;
    const ctx = c.getContext('2d');
    const dpr = window.devicePixelRatio || 1;
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    ctx.clearRect(0, 0, W.cw, W.ch);
    ctx.drawImage(W.img, 0, 0, W.cw, W.ch);

    W.pola.forEach((r, i) => {
      const def = POLE_PO_ID[r.pole];
      const x = r.x * W.cw;
      const y = r.y * W.ch;
      const w = r.w * W.cw;
      const h = r.h * W.ch;
      const sel = i === W.zaznaczona;
      ctx.fillStyle = def.kolor + (sel ? '44' : '2B');
      ctx.fillRect(x, y, w, h);
      ctx.strokeStyle = def.kolor;
      ctx.lineWidth = sel ? 3 : 2;
      ctx.strokeRect(x, y, w, h);
    });
    // etykiety po wszystkich ramkach, żeby wypełnienia ich nie przykrywały
    W.pola.forEach(rysujEtykiete);

    if (W.zaznaczona >= 0 && W.pola[W.zaznaczona]) {
      const r = W.pola[W.zaznaczona];
      const def = POLE_PO_ID[r.pole];
      const u = uchwyty(r);
      ctx.fillStyle = '#FFFFFF';
      ctx.strokeStyle = def.kolor;
      ctx.lineWidth = 2;
      UCHWYTY.forEach((n) => {
        const [ux, uy] = u[n];
        ctx.beginPath();
        ctx.rect(ux - 5, uy - 5, 10, 10);
        ctx.fill();
        ctx.stroke();
      });
    }
  }

  // Nazwa pola w lewym górnym rogu ramki, a gdy się nie mieści – nad nią (lub pod nią).
  function rysujEtykiete(r) {
    const def = POLE_PO_ID[r.pole];
    const ctx = W.wezly.canvas.getContext('2d');
    const x = r.x * W.cw;
    const y = r.y * W.ch;
    const h = r.h * W.ch;
    const H = 18;
    const M = 6; // odstęp od krawędzi ramki – uchwyt w rogu nie zasłania tekstu
    ctx.font = '700 12px system-ui, sans-serif';
    const tw = ctx.measureText(def.etykieta).width + 10;
    let lx = x;
    let ly;
    if (tw + 2 * M <= r.w * W.cw && H + 2 * M <= h) {
      lx = x + M;
      ly = y + M;
    } else {
      ly = y >= H ? y - H : y + h;
    }
    lx = Math.max(0, Math.min(lx, W.cw - tw));
    ly = Math.max(0, Math.min(ly, W.ch - H));
    ctx.fillStyle = def.kolor;
    ctx.fillRect(lx, ly, tw, H);
    ctx.fillStyle = def.tekstNaKolorze;
    ctx.textBaseline = 'middle';
    ctx.fillText(def.etykieta, lx + 5, ly + H / 2);
  }

  // ----- obsługa myszy / dotyku (Pointer Events) -----
  const klamra = (v) => Math.min(1, Math.max(0, v));

  function punkt(e) {
    const rect = W.wezly.canvas.getBoundingClientRect();
    return {
      nx: klamra((e.clientX - rect.left) / rect.width),
      ny: klamra((e.clientY - rect.top) / rect.height),
      px: e.clientX - rect.left,
      py: e.clientY - rect.top
    };
  }

  function trafUchwyt(px, py) {
    if (W.zaznaczona < 0) return null;
    const u = uchwyty(W.pola[W.zaznaczona]);
    for (const n of UCHWYTY) {
      if (Math.hypot(px - u[n][0], py - u[n][1]) <= PROMIEN_UCHWYTU) return n;
    }
    return null;
  }

  function trafRamke(nx, ny) {
    for (let i = W.pola.length - 1; i >= 0; i--) {
      const r = W.pola[i];
      if (nx >= r.x && nx <= r.x + r.w && ny >= r.y && ny <= r.y + r.h) return i;
    }
    return -1;
  }

  const KURSORY = { nw: 'nwse-resize', se: 'nwse-resize', ne: 'nesw-resize', sw: 'nesw-resize', n: 'ns-resize', s: 'ns-resize', e: 'ew-resize', w: 'ew-resize' };

  function podepnijCanvas() {
    const c = W.wezly.canvas;
    c.style.touchAction = 'none';

    c.addEventListener('pointerdown', (e) => {
      if (!W.obrazGotowy || e.button > 0) return;
      e.preventDefault();
      const p = punkt(e);
      c.setPointerCapture(e.pointerId);

      const uch = trafUchwyt(p.px, p.py);
      if (uch) {
        W.interakcja = { typ: 'rozmiar', uchwyt: uch };
        return;
      }
      const i = trafRamke(p.nx, p.ny);
      if (i >= 0) {
        W.zaznaczona = i;
        const r = W.pola[i];
        W.interakcja = { typ: 'ruch', dx: p.nx - r.x, dy: p.ny - r.y, ruszono: false };
        odswiezRamki();
        rysuj();
        return;
      }
      // nowa ramka wybranym narzędziem
      W.pola.push({ pole: W.narzedzie, x: p.nx, y: p.ny, w: 0, h: 0 });
      W.zaznaczona = W.pola.length - 1;
      W.interakcja = { typ: 'rysuj', ax: p.nx, ay: p.ny };
      rysuj();
    });

    c.addEventListener('pointermove', (e) => {
      if (!W.obrazGotowy) return;
      const p = punkt(e);
      const ak = W.interakcja;
      if (!ak) {
        const uch = trafUchwyt(p.px, p.py);
        c.style.cursor = uch ? KURSORY[uch] : (trafRamke(p.nx, p.ny) >= 0 ? 'move' : 'crosshair');
        return;
      }
      const r = W.pola[W.zaznaczona];
      if (!r) return;
      if (ak.typ === 'rysuj') {
        r.x = Math.min(ak.ax, p.nx);
        r.y = Math.min(ak.ay, p.ny);
        r.w = Math.abs(p.nx - ak.ax);
        r.h = Math.abs(p.ny - ak.ay);
      } else if (ak.typ === 'ruch') {
        r.x = Math.min(Math.max(p.nx - ak.dx, 0), 1 - r.w);
        r.y = Math.min(Math.max(p.ny - ak.dy, 0), 1 - r.h);
        ak.ruszono = true;
      } else if (ak.typ === 'rozmiar') {
        let x0 = r.x, y0 = r.y, x1 = r.x + r.w, y1 = r.y + r.h;
        if (ak.uchwyt.includes('w')) x0 = p.nx;
        if (ak.uchwyt.includes('e')) x1 = p.nx;
        if (ak.uchwyt.includes('n')) y0 = p.ny;
        if (ak.uchwyt.includes('s')) y1 = p.ny;
        r.x = Math.min(x0, x1); r.y = Math.min(y0, y1);
        r.w = Math.abs(x1 - x0); r.h = Math.abs(y1 - y0);
        // po „przerzuceniu” krawędzi uchwyt zmienia stronę
        if (x0 > x1) ak.uchwyt = ak.uchwyt.replace('w', '#').replace('e', 'w').replace('#', 'e');
        if (y0 > y1) ak.uchwyt = ak.uchwyt.replace('n', '#').replace('s', 'n').replace('#', 's');
      }
      rysuj();
    });

    const koniec = () => {
      const ak = W.interakcja;
      W.interakcja = null;
      if (!ak) return;
      const r = W.pola[W.zaznaczona];
      if (ak.typ === 'rysuj') {
        if (!r || r.w < MIN_ROZMIAR || r.h < MIN_ROZMIAR) {
          // zwykłe kliknięcie w puste miejsce – odznacz
          W.pola.splice(W.zaznaczona, 1);
          W.zaznaczona = -1;
        } else {
          // ramka obejmuje zdanie „tylko w tym sklepie”, więc odpowiedź brzmi Tak
          if (r.pole === 'tylkoPlacowka') W.wezly.tylkoPlacowka.value = 'tak';
          oznaczZmiane();
        }
      } else if (ak.typ === 'ruch') {
        if (ak.ruszono) oznaczZmiane();
      } else if (ak.typ === 'rozmiar') {
        oznaczZmiane();
        if (r && (r.w < MIN_ROZMIAR || r.h < MIN_ROZMIAR)) { W.pola.splice(W.zaznaczona, 1); W.zaznaczona = -1; }
      }
      odswiezRamki();
      rysuj();
    };
    c.addEventListener('pointerup', koniec);
    c.addEventListener('pointercancel', koniec);
  }

  // ----- zapis i nawigacja -----
  function zbierzDane() {
    const w = W.wezly;
    const dane = {};
    if (w.siec.value) dane.siec = w.siec.value;
    const kw = w.kwota.value.trim().replace(/\s/g, '').replace(',', '.');
    if (kw !== '') {
      const n = Number(kw);
      if (!isFinite(n) || n < 0 || n > 100000) return { blad: 'Niepoprawna kwota.', pole: w.kwota };
      dane.kwotaGr = Math.round(n * 100);
    }
    if (w.dataWyd.value) dane.dataWydania = w.dataWyd.value;
    const liczby = [['puszki', w.puszki, 0, 1000, 'Puszki'], ['butelki', w.butelki, 0, 1000, 'Butelki'],
      ['opakowaniaInne', w.opakowaniaInne, 0, 1000, 'Bez podziału']];
    if (w.trybDni.checked) liczby.push(['dniWaznosci', w.dni, 1, 730, 'Liczba dni']);
    else if (w.termin.value) dane.termin = w.termin.value;
    for (const [klucz, pole, min, max, nazwa] of liczby) {
      // przy błędnym wpisie value jest puste – bez badInput uznalibyśmy to za „nie podano”
      const n = Number(pole.value);
      // pusta liczba dni skasowałaby po cichu dotychczasowy termin
      if (pole.validity.badInput || (pole === w.dni && pole.value === '') || (pole.value !== '' && (!Number.isInteger(n) || n < min || n > max))) {
        return { blad: `${nazwa}: podaj liczbę całkowitą od ${min} do ${max}.`, pole };
      }
      if (pole.value !== '') dane[klucz] = n;
    }
    const adres = w.adres.value.trim();
    if (adres) dane.adres = adres;
    dane.tylkoPlacowka = w.tylkoPlacowka.value === 'tak';
    return { dane };
  }

  const zaokr = (v) => Math.round(v * 10000) / 10000;

  /** status: 'zweryfikowane' | 'odrzucone' | 'nowe' | null (bez zmiany). */
  async function zapisz(status) {
    if (W.zajety || !W.rekord) return;
    const nowyStatus = status || W.rekord.status || 'nowe';
    if (nowyStatus === 'zweryfikowane' && W.pola.length === 0) {
      KJ.toast('Zatwierdzenie wymaga co najmniej jednej ramki.', 'blad');
      return;
    }
    const z = zbierzDane();
    if (z.blad) { KJ.toast(z.blad, 'blad'); z.pole.focus(); return; }

    W.zajety = true;
    odswiezPrzyciski();
    const rekord = W.rekord;
    const pola = W.pola
      .filter((r) => r.w >= MIN_ROZMIAR && r.h >= MIN_ROZMIAR)
      .map((r) => ({ pole: r.pole, x: zaokr(r.x), y: zaokr(r.y), w: zaokr(r.w), h: zaokr(r.h) }));
    const odp = await KJ.api(`proby/${encodeURIComponent(rekord.id)}`, {
      method: 'PUT',
      body: { dane: z.dane, pola, status: nowyStatus }
    });
    W.zajety = false;
    if (!KJ.weryfikacjaOtwarta) return;
    if (!odp.ok) {
      odswiezPrzyciski();
      KJ.toast(KJ.blad(odp, 'Nie udało się zapisać zmian.'), 'blad');
      return;
    }
    rekord.status = nowyStatus;
    rekord.dane = (odp.proba && odp.proba.dane) || z.dane; // serwer wylicza termin z dni
    rekord.pola = pola;
    W.brudny = false;
    KJ.toast(nowyStatus === 'zweryfikowane' ? 'Zatwierdzono' : nowyStatus === 'odrzucone' ? 'Odrzucono' : 'Zapisano', 'sukces', 1800);
    if (status && status !== 'nowe') {
      // po decyzji przechodzimy do kolejnego zdjęcia
      if (W.idx < W.elementy.length - 1) pokazRekord(W.idx + 1);
      else { KJ.toast('To było ostatnie zdjęcie na tej stronie listy.', 'info'); zamknij(true); }
    } else {
      pokazRekord(W.idx);
    }
  }

  async function idz(krok) {
    const cel = W.idx + krok;
    if (cel < 0 || cel >= W.elementy.length) return;
    if (W.brudny) {
      const tak = await KJ.potwierdz({
        tytul: 'Niezapisane zmiany',
        tekst: 'Masz niezapisane zmiany przy tym zdjęciu. Przejść dalej bez zapisywania?',
        przycisk: 'Przejdź bez zapisu'
      });
      if (!tak) return;
    }
    pokazRekord(cel);
  }

  async function usunBiezace() {
    if (!W.rekord || W.zajety) return;
    const tak = await KJ.potwierdz({
      tytul: 'Usunięcie zdjęcia',
      tekst: 'Zdjęcie i jego dane zostaną trwale usunięte z serwera.',
      przycisk: 'Usuń trwale'
    });
    if (!tak) return;
    const rekord = W.rekord;
    W.zajety = true;
    const odp = await KJ.api(`proby/${encodeURIComponent(rekord.id)}`, { method: 'DELETE' });
    W.zajety = false;
    if (!odp.ok) {
      odswiezPrzyciski();
      KJ.toast(KJ.blad(odp, 'Nie udało się usunąć zdjęcia.'), 'blad');
      return;
    }
    KJ.toast('Usunięto zdjęcie');
    W.elementy.splice(W.idx, 1);
    W.brudny = false;
    if (!W.elementy.length) { zamknij(true); return; }
    pokazRekord(Math.min(W.idx, W.elementy.length - 1));
  }

  // ----- klawiatura -----
  document.addEventListener('keydown', (e) => {
    if (!KJ.weryfikacjaOtwarta || KJ.otwartyModal) return;
    const cel = e.target;
    const wPolu = cel && /^(INPUT|SELECT|TEXTAREA)$/.test(cel.tagName);
    if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 's') {
      e.preventDefault();
      zapisz(null);
      return;
    }
    if (wPolu || e.ctrlKey || e.metaKey || e.altKey) return;
    if (e.key === 'ArrowLeft') { e.preventDefault(); idz(-1); }
    else if (e.key === 'ArrowRight') { e.preventDefault(); idz(1); }
    else if (/^[1-9]$/.test(e.key) && POLA[e.key - 1]) { wybierzNarzedzie(POLA[e.key - 1].id); }
    else if ((e.key === 'Delete' || e.key === 'Backspace') && W.zaznaczona >= 0) { e.preventDefault(); usunRamke(W.zaznaczona); }
  });

  // =====================================================================
  //  SEKCJA
  // =====================================================================
  KJ.rejestruj({
    id: 'zdjecia',
    tytul: 'Zdjęcia do nauki',
    sciezka: 'Panel / Zdjęcia do nauki',
    async montuj(kontener) {
      siecSlownik = await KJ.pobierzSieci();
      lista = KJ.lista({
        endpoint: 'proby',
        klucz: 'proby',
        szukaj: false,
        rzeczownik: 'zdjęć',
        pusty: 'Brak zdjęć spełniających kryteria.',
        poczatkowe: { status: 'nowe' },
        filtry: [
          { nazwa: 'status', etykieta: 'Status', typ: 'select', opcje: [['', 'Wszystkie'], ['nowe', 'Do weryfikacji'], ['zweryfikowane', 'Zweryfikowane'], ['odrzucone', 'Odrzucone']] },
          { nazwa: 'siec', etykieta: 'Sieć', typ: 'select', opcje: [['', 'Wszystkie']].concat(siecSlownik.map((s) => [s.id, s.nazwa || s.id])) },
          { nazwa: 'od', etykieta: 'Od dnia', typ: 'date' },
          { nazwa: 'do', etykieta: 'Do dnia', typ: 'date' }
        ],
        akcje: KJ.linkPobierania(`${KJ.API_BASE}/proby/eksport.zip?status=zweryfikowane`, 'Eksportuj zweryfikowane (COCO ZIP)', 'btn btn-kontur btn-maly', 'kaucjuz-coco.zip'),
        render: renderujSiatke
      });
      kontener.appendChild(lista.wezel);
    },
    async pokaz(par) {
      siecSlownik = (await KJ.pobierzSieci()) || siecSlownik;
      if (par) lista.ustawFiltry(par, true);
      else lista.przeladuj();
    },
    ukryj() { if (KJ.weryfikacjaOtwarta) zamknij(true); }
  });
})();
