/**
 * KaucJuż – logika strony udostępnionego bonu (/u/<token>)
 * Czysty JS, IIFE, bez zewnętrznych zależności poza vendor (JsBarcode, qrcode)
 */
(function () {
  'use strict';

  // --- Stałe i konfiguracja ---
  const SVG_NS = 'http://www.w3.org/2000/svg';
  const CZAS_ODPYTYWANIA_MS = 5000;
  const DOMYSLNY_KOMUNIKAT_SIECI = 'Brak połączenia z siecią. Wyświetlam ostatnio zapisane dane.';

  // --- Elementy DOM ---
  const stronaEl = document.getElementById('strona');
  const ukladEl = document.getElementById('uklad');
  const ladowanieStanEl = document.getElementById('ladowanie-stan');
  const komunikatSieciEl = document.getElementById('komunikat-sieci');
  const komunikatTekstEl = document.getElementById('komunikat-tekst');
  const btnPonowEl = document.getElementById('btn-ponow');

  // Sekcja nadawcy
  const nadawcaAvEl = document.getElementById('nadawca-av');
  const nadawcaTytulEl = document.getElementById('nadawca-tytul');
  const nadawcaMetaEl = document.getElementById('nadawca-meta');
  const nadawcaWaznoscEl = document.getElementById('nadawca-waznosc');

  // Sekcja kodu
  const avEl = document.getElementById('av');
  const nazwaSieciEl = document.getElementById('nazwa-sieci');
  const numerEl = document.getElementById('numer');
  const kwotaEl = document.getElementById('kwota');
  const tbBtn = document.getElementById('tb');
  const tqBtn = document.getElementById('tq');
  const obszarEl = document.getElementById('obszar');
  const barcodeDiv = document.getElementById('barcode');
  const barcodeSvg = document.getElementById('barcode-svg');
  const qrDiv = document.getElementById('qr');
  const brakKoduDiv = document.getElementById('brak-kodu');
  const brakKoduTekstEl = document.getElementById('brak-kodu-tekst');
  const cyfryEl = document.getElementById('cyfry');
  const nakladkaEl = document.getElementById('nakladka');
  const placowkaDiv = document.getElementById('placowka');
  const placowkaTekstEl = document.getElementById('placowka-tekst');
  const statusEl = document.getElementById('status');
  const ostatniaSynchEl = document.getElementById('ostatnia-synch');
  const prevBtn = document.getElementById('prev');
  const nextBtn = document.getElementById('next');
  const uzyjBtn = document.getElementById('uzyj');
  const dodajAppBtn = document.getElementById('dodaj-app');
  const potwDiv = document.getElementById('potw');
  const potwTakBtn = document.getElementById('potw-tak');
  const potwNieBtn = document.getElementById('potw-nie');
  const btnFullscreen = document.getElementById('btn-fullscreen');
  const btnFullscreenTekst = document.getElementById('btn-fullscreen-tekst');

  // Lista
  const pozostaloEl = document.getElementById('pozostalo');
  const wierszeEl = document.getElementById('wiersze');

  // Dostępność
  const dostepnoscKomunikatEl = document.getElementById('dostepnosc-komunikat');

  // --- Stan aplikacji ---
  let token = null;
  let aktualneBony = [];
  let wybranyBonId = null;
  let wybranyIndeks = 0;
  let biezacyTrybKodu = 'barcode'; // 'barcode' | 'qr'
  let czyMamyDane = false;
  let pobieranieWToku = false;
  let odpytywanieTimer = null;
  let czyZatrzymane = false;

  // Liczniki zapytań do zapobiegania wyścigom
  let licznikZadan = 0;
  let ostatnieZadanieOznaczenia = 0;
  let ostatnieZastosowaneZadanie = 0;

  // Obiekt do porównywania czy kod wybranego bonu się zmienił (unikanie niepotrzebnych przerysowań i migania)
  let ostatnioWyrenderowanyKod = {
    id: null,
    kod: null,
    typKodu: null,
    tryb: null
  };

  // --- Pomocnicze funkcje formatujące ---

  function formatujKwote(kwotaGr) {
    if (kwotaGr === null || kwotaGr === undefined) return '—';
    const gr = typeof kwotaGr === 'number' && !isNaN(kwotaGr) ? Math.round(kwotaGr) : null;
    if (gr === null) return '—';
    const zl = Math.floor(gr / 100);
    const reszta = Math.abs(gr % 100);
    return zl + ',' + String(reszta).padStart(2, '0') + ' zł';
  }

  function formatujTermin(terminStr) {
    if (!terminStr) return 'bez terminu';
    const czesci = String(terminStr).split('-');
    if (czesci.length === 3) {
      return 'do ' + czesci[2].padStart(2, '0') + '.' + czesci[1].padStart(2, '0') + '.' + czesci[0];
    }
    return 'do ' + terminStr;
  }

  function formatujWaznoscLinku(timestamp) {
    if (!timestamp) return '';
    const d = new Date(timestamp);
    const dd = String(d.getDate()).padStart(2, '0');
    const mm = String(d.getMonth() + 1).padStart(2, '0');
    const rrrr = d.getFullYear();
    const gg = String(d.getHours()).padStart(2, '0');
    const min = String(d.getMinutes()).padStart(2, '0');
    return 'Link ważny do ' + dd + '.' + mm + '.' + rrrr + ', ' + gg + ':' + min;
  }

  function oznajmij(tekst) {
    if (!dostepnoscKomunikatEl) return;
    dostepnoscKomunikatEl.textContent = '';
    setTimeout(function () {
      dostepnoscKomunikatEl.textContent = tekst;
    }, 50);
  }

  function obliczStatus(bon) {
    if (bon.uzyty) {
      return 'uzyty';
    }
    if (!bon.termin) {
      return 'aktywny';
    }

    const czesci = String(bon.termin).split('-');
    if (czesci.length !== 3) {
      return 'aktywny';
    }

    const rok = parseInt(czesci[0], 10);
    const miesiac = parseInt(czesci[1], 10) - 1;
    const dzien = parseInt(czesci[2], 10);

    const dataTerminu = new Date(rok, miesiac, dzien);
    dataTerminu.setHours(0, 0, 0, 0);

    const dzis = new Date();
    dzis.setHours(0, 0, 0, 0);

    const roznicaMs = dataTerminu.getTime() - dzis.getTime();
    const roznicaDni = Math.floor(roznicaMs / (1000 * 60 * 60 * 24));

    if (roznicaDni < 0) {
      return 'przeterminowany';
    }
    if (roznicaDni <= 7) {
      return 'konczy_sie';
    }
    return 'aktywny';
  }

  function sklonujPigulkeStatusu(status) {
    let tplId = 'tpl-pill-akt';
    if (status === 'uzyty') {
      tplId = 'tpl-pill-uz';
    } else if (status === 'przeterminowany') {
      tplId = 'tpl-pill-sta';
    } else if (status === 'konczy_sie') {
      tplId = 'tpl-pill-kon';
    }

    const tpl = document.getElementById(tplId);
    if (!tpl) return null;

    const klon = tpl.cloneNode(true);
    klon.removeAttribute('id');
    return klon;
  }

  // --- Wyciąganie tokenu z adresu ---

  function odczytajToken() {
    const sciezka = window.location.pathname || '';
    const dopasowanie = sciezka.match(/\/u\/([^\/?#]+)/);
    if (dopasowanie && dopasowanie[1] && dopasowanie[1].trim() !== '') {
      return decodeURIComponent(dopasowanie[1].trim());
    }
    return null;
  }

  function zbudujLinkDodaj(tokenWartosc, bonId) {
    const czyAndroid = typeof navigator !== 'undefined' && navigator.userAgent && navigator.userAgent.indexOf('Android') !== -1;
    const t = encodeURIComponent(tokenWartosc);
    const b = encodeURIComponent(bonId);
    if (czyAndroid) {
      const host = window.location.host;
      const fallback = encodeURIComponent(window.location.origin + '/?app=brak#pobierz');
      return 'intent://' + host + '/dodaj/' + t + '/' + b + '#Intent;scheme=https;package=pl.kaucjuz.app;S.browser_fallback_url=' + fallback + ';end';
    }
    return '/dodaj/' + t + '/' + b;
  }

  // --- Stany strony ---

  function pokazStanWygasly() {
    czyZatrzymane = true;
    zatrzymajOdpytywanie();

    if (ladowanieStanEl) ladowanieStanEl.hidden = true;
    if (komunikatSieciEl) komunikatSieciEl.hidden = true;

    if (stronaEl) stronaEl.classList.add('wygasl');
    if (ukladEl) ukladEl.style.display = '';

    oznajmij('Link wygasł lub został unieważniony.');
  }

  function pokazBladSieci(tekst) {
    if (czyZatrzymane) return;
    if (komunikatTekstEl) {
      komunikatTekstEl.textContent = tekst || DOMYSLNY_KOMUNIKAT_SIECI;
    }
    if (komunikatSieciEl) {
      komunikatSieciEl.hidden = false;
    }
    if (!czyMamyDane && ladowanieStanEl) {
      ladowanieStanEl.hidden = true;
    }
  }

  function ukryjBladSieci() {
    if (komunikatSieciEl) {
      komunikatSieciEl.hidden = true;
    }
    if (komunikatTekstEl) {
      komunikatTekstEl.textContent = DOMYSLNY_KOMUNIKAT_SIECI;
    }
  }

  // --- Rysowanie kodu kreskowego i QR ---

  function mapujFormatJsBarcode(typKodu) {
    switch (typKodu) {
      case 'EAN_13':
        return 'EAN13';
      case 'EAN_8':
        return 'EAN8';
      case 'CODE_128':
        return 'CODE128';
      case 'CODE_39':
        return 'CODE39';
      case 'ITF':
        return 'ITF';
      default:
        return 'CODE128';
    }
  }

  function renderujKodKreskowy(kod, typKodu) {
    if (!barcodeSvg || typeof window.JsBarcode !== 'function') return;

    while (barcodeSvg.firstChild) {
      barcodeSvg.removeChild(barcodeSvg.firstChild);
    }

    const opcje = {
      displayValue: false,
      background: '#ffffff',
      lineColor: '#000000',
      margin: 10
    };

    const targetFormat = mapujFormatJsBarcode(typKodu);

    try {
      window.JsBarcode(barcodeSvg, String(kod), {
        format: targetFormat,
        displayValue: opcje.displayValue,
        background: opcje.background,
        lineColor: opcje.lineColor,
        margin: opcje.margin
      });
    } catch (err1) {
      try {
        while (barcodeSvg.firstChild) {
          barcodeSvg.removeChild(barcodeSvg.firstChild);
        }
        window.JsBarcode(barcodeSvg, String(kod), {
          format: 'CODE128',
          displayValue: opcje.displayValue,
          background: opcje.background,
          lineColor: opcje.lineColor,
          margin: opcje.margin
        });
      } catch (err2) {
        // Zero błędów w konsoli - obsługa błędnego formatu bez wyrzucania błędu
      }
    }
  }

  function renderujKodQR(kod) {
    if (!qrDiv || typeof window.qrcode !== 'function') return;

    while (qrDiv.firstChild) {
      qrDiv.removeChild(qrDiv.firstChild);
    }

    try {
      const qr = window.qrcode(0, 'M');
      qr.addData(String(kod));
      qr.make();

      const count = qr.getModuleCount();
      const margin = 4;
      const size = count + margin * 2;

      const svg = document.createElementNS(SVG_NS, 'svg');
      svg.setAttribute('viewBox', '0 0 ' + size + ' ' + size);
      svg.setAttribute('role', 'img');
      svg.setAttribute('aria-label', 'Kod QR bonu');

      const bg = document.createElementNS(SVG_NS, 'rect');
      bg.setAttribute('x', '0');
      bg.setAttribute('y', '0');
      bg.setAttribute('width', String(size));
      bg.setAttribute('height', String(size));
      bg.setAttribute('fill', '#ffffff');
      svg.appendChild(bg);

      for (let r = 0; r < count; r++) {
        for (let c = 0; c < count; c++) {
          if (qr.isDark(r, c)) {
            const mod = document.createElementNS(SVG_NS, 'rect');
            mod.setAttribute('x', String(c + margin));
            mod.setAttribute('y', String(r + margin));
            mod.setAttribute('width', '1');
            mod.setAttribute('height', '1');
            mod.setAttribute('fill', '#000000');
            svg.appendChild(mod);
          }
        }
      }

      qrDiv.appendChild(svg);
    } catch (err) {
      // Zero błędów w konsoli - bezpieczna obsługa wyjątku generatora QR
    }
  }

  // --- Renderowanie i aktualizacja widoku ---

  function renderujPustyStan() {
    if (nazwaSieciEl) nazwaSieciEl.textContent = 'Brak bonów';
    if (numerEl) numerEl.textContent = 'Bon 0 z 0';
    if (kwotaEl) kwotaEl.textContent = '0,00 zł';
    if (prevBtn) prevBtn.disabled = true;
    if (nextBtn) nextBtn.disabled = true;
    if (uzyjBtn) uzyjBtn.disabled = true;
    if (dodajAppBtn) dodajAppBtn.style.display = 'none';
    if (cyfryEl) cyfryEl.textContent = '';
    if (barcodeDiv) barcodeDiv.style.display = 'none';
    if (qrDiv) qrDiv.style.display = 'none';
    if (brakKoduDiv) {
      brakKoduDiv.style.display = '';
      if (brakKoduTekstEl) {
        brakKoduTekstEl.textContent = 'Ten bon nie ma zapisanego kodu.';
      }
    }
    if (placowkaDiv) placowkaDiv.style.display = 'none';
    if (statusEl) {
      while (statusEl.firstChild) statusEl.removeChild(statusEl.firstChild);
    }
    if (pozostaloEl) pozostaloEl.textContent = 'do wykorzystania: 0,00 zł';
    if (obszarEl) obszarEl.classList.remove('uzyty');
    if (nakladkaEl) nakladkaEl.setAttribute('aria-hidden', 'true');
    if (avEl) {
      avEl.textContent = '–';
      avEl.style.backgroundColor = '#587066';
    }
    if (wierszeEl) {
      while (wierszeEl.firstChild) wierszeEl.removeChild(wierszeEl.firstChild);
      const p = document.createElement('p');
      p.style.padding = '12px';
      p.style.color = 'var(--pom)';
      p.style.fontSize = '14px';
      p.textContent = 'W tej grupie nie ma obecnie żadnych bonów.';
      wierszeEl.appendChild(p);
    }
  }

  function odswiezWidok(indeks) {
    if (!aktualneBony || aktualneBony.length === 0) {
      renderujPustyStan();
      return;
    }

    wybranyIndeks = Math.max(0, Math.min(indeks, aktualneBony.length - 1));
    const bon = aktualneBony[wybranyIndeks];
    wybranyBonId = bon.id;

    // Karta kodu - nagłówek
    const nazwaSieci = bon.siec && bon.siec.nazwa ? bon.siec.nazwa : 'Brak';
    const literaSieci = bon.siec && bon.siec.litera
      ? bon.siec.litera
      : (bon.siec && bon.siec.nazwa ? bon.siec.nazwa.charAt(0).toUpperCase() : '?');
    const kolorSieci = bon.siec && bon.siec.kolor ? bon.siec.kolor : '#587066';

    if (nazwaSieciEl) nazwaSieciEl.textContent = nazwaSieci;
    if (numerEl) numerEl.textContent = 'Bon ' + (wybranyIndeks + 1) + ' z ' + aktualneBony.length;
    if (kwotaEl) kwotaEl.textContent = formatujKwote(bon.kwotaGr);

    if (avEl) {
      avEl.textContent = literaSieci;
      avEl.style.backgroundColor = kolorSieci;
    }

    // Placówka
    if (placowkaDiv && placowkaTekstEl) {
      let tekst = '';
      if (bon.tylkoPlacowka) {
        tekst = bon.adres
          ? 'Ważny tylko w placówce: ' + bon.adres
          : 'Ważny tylko w placówce, która go wydała';
      } else if (bon.adres) {
        tekst = 'Sklep: ' + bon.adres;
      }
      placowkaDiv.style.display = tekst ? '' : 'none';
      placowkaTekstEl.textContent = tekst;
    }

    // Pigułka statusu w karcie kodu
    if (statusEl) {
      while (statusEl.firstChild) {
        statusEl.removeChild(statusEl.firstChild);
      }
      const st = obliczStatus(bon);
      const pillKlon = sklonujPigulkeStatusu(st);
      if (pillKlon) {
        statusEl.appendChild(pillKlon);
      }
    }

    // Przełączniki widoku kodu
    const isQr = (biezacyTrybKodu === 'qr');
    if (tbBtn) {
      tbBtn.classList.toggle('on', !isQr);
      tbBtn.setAttribute('aria-pressed', !isQr ? 'true' : 'false');
    }
    if (tqBtn) {
      tqBtn.classList.toggle('on', isQr);
      tqBtn.setAttribute('aria-pressed', isQr ? 'true' : 'false');
    }

    // Sprawdzenie czy dane kodu się zmieniły (unikanie niepotrzebnego przerysowywania i migania)
    const kodSieNieZmienil = (
      ostatnioWyrenderowanyKod.id === bon.id &&
      ostatnioWyrenderowanyKod.kod === bon.kod &&
      ostatnioWyrenderowanyKod.typKodu === bon.typKodu &&
      ostatnioWyrenderowanyKod.tryb === biezacyTrybKodu
    );

    if (!kodSieNieZmienil) {
      ostatnioWyrenderowanyKod = {
        id: bon.id,
        kod: bon.kod,
        typKodu: bon.typKodu,
        tryb: biezacyTrybKodu
      };

      if (!bon.kod) {
        if (barcodeDiv) barcodeDiv.style.display = 'none';
        if (qrDiv) qrDiv.style.display = 'none';
        if (brakKoduDiv) {
          brakKoduDiv.style.display = '';
          if (brakKoduTekstEl) {
            brakKoduTekstEl.textContent = 'Ten bon nie ma zapisanego kodu.';
          }
        }
        if (cyfryEl) cyfryEl.textContent = '';
      } else {
        if (brakKoduDiv) brakKoduDiv.style.display = 'none';
        if (cyfryEl) cyfryEl.textContent = bon.kod;

        if (isQr) {
          if (barcodeDiv) barcodeDiv.style.display = 'none';
          if (qrDiv) qrDiv.style.display = '';
          renderujKodQR(bon.kod);
        } else {
          if (qrDiv) qrDiv.style.display = 'none';
          if (barcodeDiv) barcodeDiv.style.display = '';
          renderujKodKreskowy(bon.kod, bon.typKodu);
        }
      }
    }

    // Nakładka WYKORZYSTANY i przycisk użycia
    if (obszarEl) {
      obszarEl.classList.toggle('uzyty', !!bon.uzyty);
    }
    if (nakladkaEl) {
      nakladkaEl.setAttribute('aria-hidden', bon.uzyty ? 'false' : 'true');
    }
    if (uzyjBtn) {
      uzyjBtn.disabled = !!bon.uzyty;
    }
    if (dodajAppBtn) {
      if (bon && !bon.uzyty) {
        dodajAppBtn.href = zbudujLinkDodaj(token, bon.id);
        dodajAppBtn.style.display = '';
      } else {
        dodajAppBtn.style.display = 'none';
      }
    }
    if (potwDiv && bon.uzyty) {
      potwDiv.classList.remove('pokaz');
    }

    // Przyciski nawigacji Poprzedni / Następny
    if (prevBtn) prevBtn.disabled = (wybranyIndeks <= 0);
    if (nextBtn) nextBtn.disabled = (wybranyIndeks >= aktualneBony.length - 1);

    // Suma do wykorzystania
    const sumaGr = aktualneBony.reduce(function (suma, b) {
      return b.uzyty || b.kwotaGr === null || b.kwotaGr === undefined ? suma : suma + b.kwotaGr;
    }, 0);
    if (pozostaloEl) {
      pozostaloEl.textContent = 'do wykorzystania: ' + formatujKwote(sumaGr);
    }

    // Lista bonów
    renderujListeBonow(aktualneBony, wybranyIndeks);
  }

  function renderujListeBonow(bony, aktywnyIdx) {
    if (!wierszeEl) return;

    while (wierszeEl.firstChild) {
      wierszeEl.removeChild(wierszeEl.firstChild);
    }

    bony.forEach(function (bon, i) {
      const itemEl = document.createElement('div');
      itemEl.setAttribute('role', 'listitem');

      const btn = document.createElement('button');
      btn.type = 'button';
      btn.className = 'wiersz' + (i === aktywnyIdx ? ' akt' : '') + (bon.uzyty ? ' uz' : '');

      const nazwaSieci = bon.siec && bon.siec.nazwa ? bon.siec.nazwa : 'Brak';
      const kwotaTekst = formatujKwote(bon.kwotaGr);

      // Awatar
      const av = document.createElement('div');
      av.className = 'av';
      av.setAttribute('aria-hidden', 'true');
      if (bon.siec && bon.siec.kolor) {
        av.style.backgroundColor = bon.siec.kolor;
      }
      const litera = bon.siec && bon.siec.litera
        ? bon.siec.litera
        : (bon.siec && bon.siec.nazwa ? bon.siec.nazwa.charAt(0).toUpperCase() : '?');
      av.textContent = litera;
      btn.appendChild(av);

      // Info (nazwa + termin)
      const info = document.createElement('div');
      info.className = 'n';

      const tytul = document.createElement('span');
      tytul.textContent = nazwaSieci;
      info.appendChild(tytul);

      const termin = document.createElement('small');
      termin.textContent = bon.termin ? formatujTermin(bon.termin) : 'bez terminu';
      info.appendChild(termin);

      btn.appendChild(info);

      // Pigułka statusu
      const st = obliczStatus(bon);
      const pillKlon = sklonujPigulkeStatusu(st);
      if (pillKlon) {
        btn.appendChild(pillKlon);
      }

      // Kwota
      const kwota = document.createElement('div');
      kwota.className = 'k';
      kwota.textContent = kwotaTekst;
      btn.appendChild(kwota);

      btn.addEventListener('click', function () {
        wybierzBon(i);
      });

      itemEl.appendChild(btn);
      wierszeEl.appendChild(itemEl);
    });
  }

  function wybierzBon(nowyIdx) {
    if (nowyIdx < 0 || nowyIdx >= aktualneBony.length) return;
    const nowyBon = aktualneBony[nowyIdx];
    wybranyBonId = nowyBon.id;

    // Domyślnie QR_CODE -> QR, inne -> kreskowy
    biezacyTrybKodu = (nowyBon.typKodu === 'QR_CODE') ? 'qr' : 'barcode';

    if (potwDiv) {
      potwDiv.classList.remove('pokaz');
    }

    odswiezWidok(nowyIdx);

    const nazwaSieci = nowyBon.siec && nowyBon.siec.nazwa ? nowyBon.siec.nazwa : 'Bon';
    oznajmij('Wybrano bon ' + (nowyIdx + 1) + ' z ' + aktualneBony.length + ': ' + nazwaSieci + ', ' + formatujKwote(nowyBon.kwotaGr));
  }

  // --- Zastosowanie danych z API ---

  function zastosujDane(dane) {
    czyMamyDane = true;
    aktualneBony = Array.isArray(dane.bony) ? dane.bony : [];
    // Sortowanie: termin ASC, brak terminu na końcu
    aktualneBony.sort(function (a, b) {
      if (!a.termin && b.termin) return 1;
      if (a.termin && !b.termin) return -1;
      if (a.termin && b.termin && a.termin !== b.termin) return a.termin.localeCompare(b.termin);
      return 0;
    });

    // Nagłówek nadawcy
    if (nadawcaWaznoscEl && dane.wygasa) {
      nadawcaWaznoscEl.textContent = formatujWaznoscLinku(dane.wygasa);
    }
    if (nadawcaTytulEl) {
      nadawcaTytulEl.textContent = aktualneBony.length === 1 ? 'Udostępniony bon' : 'Udostępnione bony';
    }
    if (nadawcaMetaEl) {
      const aktywneLiczba = aktualneBony.filter(function (b) { return !b.uzyty; }).length;
      nadawcaMetaEl.textContent = aktualneBony.length === 1
        ? '1 bon w tej grupie'
        : aktualneBony.length + ' bonów (' + aktywneLiczba + ' do wykorzystania)';
    }

    if (ladowanieStanEl) {
      ladowanieStanEl.hidden = true;
    }
    if (ukladEl) {
      ukladEl.style.display = '';
    }

    if (ostatniaSynchEl) {
      ostatniaSynchEl.textContent = 'aktualizacja: przed chwilą';
    }

    if (aktualneBony.length === 0) {
      renderujPustyStan();
      return;
    }

    // Ustalanie wybranego bonu (zachowanie poprzedniego lub domyślny)
    let idx = -1;
    if (wybranyBonId) {
      idx = aktualneBony.findIndex(function (b) { return b.id === wybranyBonId; });
    }
    if (idx === -1) {
      idx = 0;
      wybranyBonId = aktualneBony[0].id;
      biezacyTrybKodu = (aktualneBony[0].typKodu === 'QR_CODE') ? 'qr' : 'barcode';
    }

    odswiezWidok(idx);
  }

  // --- Pobieranie danych i synchronizacja ---

  async function pobierzDane() {
    if (czyZatrzymane) return;
    if (pobieranieWToku) return;
    pobieranieWToku = true;

    const idZadania = ++licznikZadan;

    try {
      const res = await fetch('/api/v1/pub/u/' + encodeURIComponent(token), {
        cache: 'no-store'
      });

      if (idZadania <= ostatnieZadanieOznaczenia || idZadania < ostatnieZastosowaneZadanie) {
        return;
      }

      if (res.status === 410 || res.status === 404) {
        pokazStanWygasly();
        return;
      }

      if (res.status === 429) {
        // 429 przy odpytywaniu -> ciche pominięcie (bez komunikatu o braku sieci), następne odpytanie normalnie
        return;
      }

      if (!res.ok) {
        pokazBladSieci();
        return;
      }

      const dane = await res.json();

      if (idZadania <= ostatnieZadanieOznaczenia || idZadania < ostatnieZastosowaneZadanie) {
        return;
      }

      if (!dane || !dane.ok) {
        pokazBladSieci();
        return;
      }

      ostatnieZastosowaneZadanie = idZadania;
      ukryjBladSieci();
      zastosujDane(dane);
    } catch (err) {
      if (idZadania <= ostatnieZadanieOznaczenia || idZadania < ostatnieZastosowaneZadanie) {
        return;
      }
      pokazBladSieci();
    } finally {
      if (idZadania >= licznikZadan || idZadania > ostatnieZadanieOznaczenia) {
        pobieranieWToku = false;
        zaplanujOdpytywanie();
      }
    }
  }

  function zatrzymajOdpytywanie() {
    if (odpytywanieTimer) {
      clearTimeout(odpytywanieTimer);
      odpytywanieTimer = null;
    }
  }

  function zaplanujOdpytywanie() {
    zatrzymajOdpytywanie();
    if (czyZatrzymane) return;
    if (document.visibilityState !== 'visible') return;

    odpytywanieTimer = setTimeout(function () {
      pobierzDane();
    }, CZAS_ODPYTYWANIA_MS);
  }

  // --- Akcja oznaczenia bonu jako wykorzystany ---

  async function oznaczJakoWykorzystany() {
    if (!token || !aktualneBony || wybranyIndeks < 0 || wybranyIndeks >= aktualneBony.length) {
      return;
    }

    const bon = aktualneBony[wybranyIndeks];
    if (!bon || bon.uzyty) return;

    if (typeof navigator !== 'undefined' && typeof navigator.vibrate === 'function') {
      try {
        navigator.vibrate(30);
      } catch (e) {}
    }

    if (potwTakBtn) potwTakBtn.disabled = true;
    if (potwNieBtn) potwNieBtn.disabled = true;
    if (uzyjBtn) uzyjBtn.disabled = true;

    try {
      const url = '/api/v1/pub/u/' + encodeURIComponent(token) + '/bony/' + encodeURIComponent(bon.id) + '/uzyj';
      const res = await fetch(url, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json'
        }
      });

      if (res.status === 410) {
        pokazStanWygasly();
        return;
      }

      if (res.status === 404) {
        if (potwDiv) potwDiv.classList.remove('pokaz');
        oznajmij('Tego bonu nie ma już w udostępnieniu.');
        ostatnieZadanieOznaczenia = licznikZadan;
        pobieranieWToku = false;
        zatrzymajOdpytywanie();
        await pobierzDane();
        return;
      }

      if (res.status === 429) {
        if (potwDiv) potwDiv.classList.remove('pokaz');
        pokazBladSieci('Za dużo prób. Spróbuj za chwilę.');
        oznajmij('Za dużo prób. Spróbuj za chwilę.');
        return;
      }

      if (res.ok) {
        const dane = (await res.json().catch(function () { return {}; })) || {};
        bon.uzyty = true;
        bon.uzytyKiedy = dane.uzytyKiedy;
        odswiezWidok(wybranyIndeks);

        ostatnieZadanieOznaczenia = licznikZadan;

        if (potwDiv) potwDiv.classList.remove('pokaz');
        oznajmij('Bon oznaczony jako wykorzystany.');

        pobieranieWToku = false;
        zatrzymajOdpytywanie();
        await pobierzDane();
      } else {
        pokazBladSieci();
      }
    } catch (err) {
      pokazBladSieci();
    } finally {
      if (potwDiv) potwDiv.classList.remove('pokaz');
      if (potwTakBtn) potwTakBtn.disabled = false;
      if (potwNieBtn) potwNieBtn.disabled = false;
      if (uzyjBtn) {
        const b = aktualneBony[wybranyIndeks];
        uzyjBtn.disabled = b ? !!b.uzyty : true;
      }
    }
  }

  // --- Pełny ekran ---

  function inicjalizujFullscreen() {
    if (!btnFullscreen || !obszarEl) return;

    function czyFullscreen() {
      return !!(document.fullscreenElement || document.webkitFullscreenElement);
    }

    function zmienStanPrzyciskFullscreen() {
      const fs = czyFullscreen();
      if (btnFullscreenTekst) {
        btnFullscreenTekst.textContent = fs ? 'Zamknij pełny ekran' : 'Pełny ekran kodu';
      }
      btnFullscreen.setAttribute('aria-label', fs ? 'Zamknij pełny ekran kodu' : 'Wyświetl kod na pełnym ekranie');
    }

    btnFullscreen.addEventListener('click', function () {
      if (!czyFullscreen()) {
        if (obszarEl.requestFullscreen) {
          obszarEl.requestFullscreen().catch(function () {});
        } else if (obszarEl.webkitRequestFullscreen) {
          obszarEl.webkitRequestFullscreen();
        }
      } else {
        if (document.exitFullscreen) {
          document.exitFullscreen().catch(function () {});
        } else if (document.webkitExitFullscreen) {
          document.webkitExitFullscreen();
        }
      }
    });

    document.addEventListener('fullscreenchange', zmienStanPrzyciskFullscreen);
    document.addEventListener('webkitfullscreenchange', zmienStanPrzyciskFullscreen);
  }

  // --- Zdarzenia interfejsu ---

  function podepnijZdarzenia() {
    // Ponów połączenie
    if (btnPonowEl) {
      btnPonowEl.addEventListener('click', function () {
        ukryjBladSieci();
        pobierzDane();
      });
    }

    // Przełączniki kodu
    if (tbBtn) {
      tbBtn.addEventListener('click', function () {
        if (biezacyTrybKodu !== 'barcode') {
          biezacyTrybKodu = 'barcode';
          odswiezWidok(wybranyIndeks);
          oznajmij('Przełączono na kod kreskowy.');
        }
      });
    }

    if (tqBtn) {
      tqBtn.addEventListener('click', function () {
        if (biezacyTrybKodu !== 'qr') {
          biezacyTrybKodu = 'qr';
          odswiezWidok(wybranyIndeks);
          oznajmij('Przełączono na kod QR.');
        }
      });
    }

    // Nawigacja Poprzedni / Następny
    if (prevBtn) {
      prevBtn.addEventListener('click', function () {
        if (wybranyIndeks > 0) {
          wybierzBon(wybranyIndeks - 1);
        }
      });
    }

    if (nextBtn) {
      nextBtn.addEventListener('click', function () {
        if (wybranyIndeks < aktualneBony.length - 1) {
          wybierzBon(wybranyIndeks + 1);
        }
      });
    }

    // Oznacz jako wykorzystany -> dialog potwierdzenia
    if (uzyjBtn) {
      uzyjBtn.addEventListener('click', function () {
        if (potwDiv) {
          potwDiv.classList.add('pokaz');
          if (potwNieBtn) potwNieBtn.focus();
        }
      });
    }

    if (potwNieBtn) {
      potwNieBtn.addEventListener('click', function () {
        if (potwDiv) {
          potwDiv.classList.remove('pokaz');
        }
        if (uzyjBtn) uzyjBtn.focus();
      });
    }

    if (potwTakBtn) {
      potwTakBtn.addEventListener('click', function () {
        oznaczJakoWykorzystany();
      });
    }

    // Widoczność karty -> natychmiastowe odświeżenie i wznawianie odpytywania
    document.addEventListener('visibilitychange', function () {
      if (document.visibilityState === 'visible') {
        if (!czyZatrzymane && token) {
          zatrzymajOdpytywanie();
          pobierzDane();
        }
      } else {
        zatrzymajOdpytywanie();
      }
    });

    inicjalizujFullscreen();
  }

  // --- Start aplikacji ---

  function start() {
    podepnijZdarzenia();

    token = odczytajToken();
    if (!token) {
      pokazStanWygasly();
      return;
    }

    pobierzDane();
  }

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', start);
  } else {
    start();
  }
})();
