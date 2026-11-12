'use strict';
/** KaucJuż – panel: sekcja Sieci (słownik sieci sklepów; edycja w modalu #modal-siec z index.html). */
(function () {
  const KJ = window.KJ;
  const el = KJ.el;
  const $ = (id) => document.getElementById(id);
  let lista = null;
  let edytowaneId = null;
  let slownik = []; // ostatnio pobrane sieci (używane też przez weryfikację zdjęć)

  KJ.pobierzSieci = async function () {
    const wszystkie = [];
    let strona = 1;
    let stron = 1;
    do {
      const odp = await KJ.api('sieci' + KJ.qs({ strona }));
      if (!odp || !odp.ok) break;
      wszystkie.push(...(odp.sieci || []));
      stron = odp.stron || 1;
      strona++;
    } while (strona <= stron && strona <= 10);
    if (wszystkie.length) slownik = wszystkie;
    return slownik;
  };

  function renderuj(wiersze, cel) {
    const posortowane = [...wiersze].sort((a, b) => (Number(a.kolejnosc) || 0) - (Number(b.kolejnosc) || 0));
    cel.appendChild(KJ.tabela([
      {
        naglowek: 'Awatar',
        render: (s) => el('span', {
          className: 'awatar-sieci',
          style: { backgroundColor: /^#[0-9a-fA-F]{6}$/.test(s.kolor || '') ? s.kolor : '#007A47' }
        }, String(s.litera || (s.nazwa ? s.nazwa[0] : 'S')).toUpperCase())
      },
      { naglowek: 'Nazwa', render: (s) => el('span', { className: 'pogrubienie' }, s.nazwa || s.id) },
      { naglowek: 'Identyfikator', klasa: 'kol-id', render: (s) => s.id },
      { naglowek: 'Bony', klasa: 'kol-liczba', render: (s) => KJ.liczba(s.bonow || 0) },
      { naglowek: 'Kolejność', klasa: 'kol-liczba', render: (s) => KJ.liczba(s.kolejnosc || 0) },
      { naglowek: 'Tylko placówka', render: (s) => s.tylkoPlacowka ? KJ.badge('Tak', 'niebieski') : KJ.badge('Nie', 'szary') },
      { naglowek: 'Status', render: (s) => s.aktywna ? KJ.badge('Aktywna', 'zielony') : KJ.badge('Nieaktywna', 'szary') },
      { naglowek: 'Akcje', klasa: 'kol-akcje', render: (s) => KJ.przyciskTabeli('Edytuj', '', () => otworzFormularz(s)) }
    ], posortowane));
  }

  function podglad() {
    const kolor = /^#[0-9a-fA-F]{6}$/.test($('siec-pole-kolor-hex').value) ? $('siec-pole-kolor-hex').value : '#007A47';
    $('siec-live-awatar').style.backgroundColor = kolor;
    $('siec-live-litera').textContent = ($('siec-pole-litera').value || 'S').toUpperCase();
    $('siec-live-nazwa').textContent = $('siec-pole-nazwa').value.trim() || 'Nazwa sieci';
    $('siec-live-id').textContent = $('siec-pole-id').value.trim() || 'id_sieci';
  }

  function otworzFormularz(s) {
    edytowaneId = s ? s.id : null;
    $('modal-siec-tytul').textContent = s ? `Edycja sieci: ${s.nazwa || s.id}` : 'Dodaj nową sieć';
    $('siec-pole-id').value = s ? s.id : '';
    $('siec-pole-id').disabled = !!s;
    $('siec-pole-id-podpowiedz').textContent = s
      ? 'Identyfikator jest niezmienny.'
      : 'Małe litery, cyfry i podkreślnik (2–30 znaków). Niezmienne po utworzeniu sieci.';
    $('siec-pole-nazwa').value = s ? s.nazwa || '' : '';
    $('siec-pole-litera').value = s ? s.litera || (s.nazwa ? s.nazwa[0] : '') : '';
    const kolor = s && /^#[0-9a-fA-F]{6}$/.test(s.kolor || '') ? s.kolor : '#007A47';
    $('siec-pole-kolor-picker').value = kolor;
    $('siec-pole-kolor-hex').value = kolor;
    $('siec-pole-tylko-placowka').checked = !!(s && s.tylkoPlacowka);
    $('siec-pole-aktywna').checked = s ? s.aktywna !== false : true;
    $('siec-pole-kolejnosc').value = String(s ? s.kolejnosc || 0 : 0);
    $('komunikat-form-siec').hidden = true;
    document.querySelectorAll('#modal-siec .blad-pola').forEach((b) => { b.hidden = true; });
    podglad();
    KJ.otworzModal($('modal-siec'));
  }

  async function zapisz(e) {
    e.preventDefault();
    const blad = (id, t) => { const b = $(id); b.textContent = t; b.hidden = false; return true; };
    document.querySelectorAll('#modal-siec .blad-pola').forEach((b) => { b.hidden = true; });
    $('komunikat-form-siec').hidden = true;

    const id = $('siec-pole-id').value.trim();
    const nazwa = $('siec-pole-nazwa').value.trim();
    const litera = $('siec-pole-litera').value.trim().toUpperCase();
    const kolor = $('siec-pole-kolor-hex').value.trim().toUpperCase();
    let zle = false;
    if (!edytowaneId && !/^[a-z0-9_]{2,30}$/.test(id)) zle = blad('blad-siec-id', 'Identyfikator: 2–30 znaków (małe litery, cyfry, _).') || zle;
    if (nazwa.length < 2) zle = blad('blad-siec-nazwa', 'Podaj nazwę sieci (min. 2 znaki).') || zle;
    if (litera.length !== 1) zle = blad('blad-siec-litera', 'Wymagany dokładnie 1 znak.') || zle;
    if (!/^#[0-9A-F]{6}$/.test(kolor)) zle = blad('blad-siec-kolor', 'Podaj kolor w formacie #RRGGBB.') || zle;
    if (zle) return;

    const dane = {
      nazwa, litera, kolor,
      tylkoPlacowka: $('siec-pole-tylko-placowka').checked,
      aktywna: $('siec-pole-aktywna').checked,
      kolejnosc: Number($('siec-pole-kolejnosc').value) || 0
    };
    const btn = $('btn-zapisz-siec');
    btn.disabled = true;
    try {
      let odp;
      if (edytowaneId) {
        odp = await KJ.api(`sieci/${encodeURIComponent(edytowaneId)}`, { method: 'PUT', body: dane });
      } else {
        dane.id = id;
        odp = await KJ.api('sieci', { method: 'POST', body: dane });
      }
      if (odp.ok) {
        KJ.zamknijModal($('modal-siec'));
        KJ.toast(`Zapisano sieć ${nazwa}`);
        lista.przeladuj();
      } else {
        const k = $('komunikat-form-siec');
        k.textContent = KJ.blad(odp, 'Nie udało się zapisać sieci.');
        k.hidden = false;
      }
    } finally {
      btn.disabled = false;
    }
  }

  let podpiete = false;
  function podepnijFormularz() {
    if (podpiete) return;
    podpiete = true;
    $('form-siec').addEventListener('submit', zapisz);
    ['siec-pole-nazwa', 'siec-pole-id', 'siec-pole-litera'].forEach((id) => $(id).addEventListener('input', podglad));
    $('siec-pole-kolor-hex').addEventListener('input', () => {
      if (/^#[0-9a-fA-F]{6}$/.test($('siec-pole-kolor-hex').value)) $('siec-pole-kolor-picker').value = $('siec-pole-kolor-hex').value;
      podglad();
    });
    $('siec-pole-kolor-picker').addEventListener('input', () => {
      $('siec-pole-kolor-hex').value = $('siec-pole-kolor-picker').value.toUpperCase();
      podglad();
    });
  }

  KJ.rejestruj({
    id: 'sieci',
    tytul: 'Słownik sieci sklepów',
    sciezka: 'Panel / Sieci',
    montuj(kontener) {
      podepnijFormularz();
      lista = KJ.lista({
        endpoint: 'sieci',
        klucz: 'sieci',
        szukaj: 'Nazwa lub identyfikator sieci',
        rzeczownik: 'sieci',
        pusty: 'Brak sieci spełniających kryteria.',
        filtry: [{ nazwa: 'aktywna', etykieta: 'Status', typ: 'select', opcje: [['', 'Wszystkie'], ['1', 'Aktywne'], ['0', 'Nieaktywne']] }],
        akcje: el('button', { type: 'button', className: 'btn btn-glowny btn-maly', onClick: () => otworzFormularz(null) }, '+ Dodaj sieć'),
        render: renderuj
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
