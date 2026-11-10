'use strict';
/**
 * KaucJuż – Frontend panelu administratora
 * Czysty JavaScript (ES2022), bez zewnętrznych bibliotek, pełna zgodność z CSP (script-src 'self').
 * Bezpieczne wstawianie danych (wyłącznie createElement / textContent / setAttribute).
 */

(function () {
  // ---------- Konfiguracja i stałe ----------
  const API_BASE = '/api/v1/admin';
  const CZAS_ODSWIEZANIA_PULPITU_MS = 60 * 1000; // 60 sekund

  // ---------- Stan aplikacji ----------
  const stan = {
    csrf: null,
    zalogowany: false,
    aktywnaSekcja: 'pulpit',

    // Skrót klawiszowy akordu 'g'
    akordG: false,
    timerAkorduG: null,

    // Pulpit
    pulpitDane: null,
    timerPulpit: null,
    ostatniaAktualizacjaPulpitu: null,

    // Użytkownicy
    uzytkownicy: {
      lista: [],
      strona: 1,
      stron: 1,
      razem: 0,
      szukaj: '',
      sortKolumna: 'utworzono',
      sortRosnaco: false,
      timerDebounce: null,
      usuwanyUzytkownik: null
    },

    // Sieci
    sieci: {
      lista: [],
      edytowaneId: null
    },

    // Zdjęcia do nauki
    zdjecia: {
      dni: [],
      wybranyDzien: null,
      pliki: [],
      aktywnyIndeks: -1,
      usuwanyPlik: null
    },

    // Testerzy
    testerzy: {
      pelnaLista: [],
      filtr: '',
      usuwanyEmail: null
    },

    // Dostępność modali
    otwartyModal: null,
    poprzedniFokus: null
  };

  // ---------- Formatowania (PLN, Daty, Liczby, Bajty) ----------
  const formatWaluty = new Intl.NumberFormat('pl-PL', {
    style: 'decimal',
    minimumFractionDigits: 2,
    maximumFractionDigits: 2
  });

  const formatLiczby = new Intl.NumberFormat('pl-PL');

  function formatZl(grosze) {
    if (typeof grosze !== 'number' || isNaN(grosze)) return '0,00 zł';
    return formatWaluty.format(grosze / 100) + ' zł';
  }

  function formatLiczba(liczba) {
    if (typeof liczba !== 'number' || isNaN(liczba)) return '0';
    return formatLiczby.format(liczba);
  }

  function formatData(tsLubIso) {
    if (!tsLubIso) return '—';
    const data = new Date(tsLubIso);
    if (isNaN(data.getTime())) return '—';

    const d = String(data.getDate()).padStart(2, '0');
    const m = String(data.getMonth() + 1).padStart(2, '0');
    const r = data.getFullYear();
    const godz = String(data.getHours()).padStart(2, '0');
    const min = String(data.getMinutes()).padStart(2, '0');

    return `${d}.${m}.${r} ${godz}:${min}`;
  }

  function formatGodzina(data) {
    if (!data) return '';
    const godz = String(data.getHours()).padStart(2, '0');
    const min = String(data.getMinutes()).padStart(2, '0');
    const sek = String(data.getSeconds()).padStart(2, '0');
    return `${godz}:${min}:${sek}`;
  }

  function formatBajty(bajty) {
    if (typeof bajty !== 'number' || isNaN(bajty) || bajty <= 0) return '0 B';
    const KB = 1024;
    const MB = KB * 1024;
    const GB = MB * 1024;

    if (bajty >= GB) return (bajty / GB).toFixed(2).replace('.', ',') + ' GB';
    if (bajty >= MB) return (bajty / MB).toFixed(1).replace('.', ',') + ' MB';
    if (bajty >= KB) return (bajty / KB).toFixed(1).replace('.', ',') + ' kB';
    return bajty + ' B';
  }

  // ---------- Bezpieczne manipulacje DOM ----------
  function el(tag, atrybuty = {}, ...dzieci) {
    const element = document.createElement(tag);
    for (const [k, v] of Object.entries(atrybuty)) {
      if (k === 'className') {
        element.className = v;
      } else if (k === 'style' && typeof v === 'object') {
        Object.assign(element.style, v);
      } else if (k === 'html') {
        element.innerHTML = v;
      } else if (k.startsWith('on') && typeof v === 'function') {
        element.addEventListener(k.slice(2).toLowerCase(), v);
      } else if (v === true) {
        element.setAttribute(k, '');
      } else if (v !== false && v != null) {
        element.setAttribute(k, String(v));
      }
    }
    for (const dziecko of dzieci) {
      if (dziecko == null) continue;
      if (typeof dziecko === 'string' || typeof dziecko === 'number') {
        element.appendChild(document.createTextNode(String(dziecko)));
      } else if (dziecko instanceof Node) {
        element.appendChild(dziecko);
      } else if (Array.isArray(dziecko)) {
        for (const d of dziecko) {
          if (d instanceof Node) element.appendChild(d);
          else if (d != null) element.appendChild(document.createTextNode(String(d)));
        }
      }
    }
    return element;
  }

  function wyczyscElement(element) {
    while (element.firstChild) {
      element.removeChild(element.firstChild);
    }
  }

  // ---------- System Toastów ----------
  function pokazToast(tresc, typ = 'sukces', czasMs = 3500) {
    const kontener = document.getElementById('kontener-toastow');
    if (!kontener) return;

    const toast = el('div', {
      className: `toast toast-${typ}`,
      role: 'alert'
    });

    const tekst = el('span', { className: 'toast-tekst' }, tresc);
    const btnZamknij = el('button', {
      type: 'button',
      className: 'toast-zamknij',
      'aria-label': 'Zamknij powiadomienie',
      onClick: () => {
        if (toast.parentNode) toast.parentNode.removeChild(toast);
      }
    }, '✕');

    toast.appendChild(tekst);
    toast.appendChild(btnZamknij);
    kontener.appendChild(toast);

    setTimeout(() => {
      if (toast.parentNode) {
        toast.parentNode.removeChild(toast);
      }
    }, czasMs);
  }

  // Kopiowanie do schowka
  async function skopiujDoSchowka(tekst, komunikatSukcesu = 'Skopiowano do schowka') {
    try {
      if (navigator.clipboard && navigator.clipboard.writeText) {
        await navigator.clipboard.writeText(tekst);
        pokazToast(komunikatSukcesu, 'sukces', 2000);
      } else {
        const tempInput = document.createElement('input');
        tempInput.value = tekst;
        document.body.appendChild(tempInput);
        tempInput.select();
        document.execCommand('copy');
        document.body.removeChild(tempInput);
        pokazToast(komunikatSukcesu, 'sukces', 2000);
      }
    } catch {
      pokazToast('Nie udało się skopiować do schowka', 'blad');
    }
  }

  // ---------- Klient HTTP API (Fetch z CSRF i Credentials) ----------
  async function zapytanieApi(sciezka, opcje = {}) {
    const url = sciezka.startsWith('/') ? sciezka : `${API_BASE}/${sciezka}`;
    const metoda = (opcje.method || 'GET').toUpperCase();
    const naglowki = {
      'Accept': 'application/json',
      ...(opcje.headers || {})
    };

    // Dołącz nagłówek X-Admin-CSRF dla metod modyfikujących stan
    if (['POST', 'PUT', 'DELETE', 'PATCH'].includes(metoda) && stan.csrf) {
      naglowki['X-Admin-CSRF'] = stan.csrf;
    }

    let cialo = opcje.body;
    if (cialo && typeof cialo === 'object' && !(cialo instanceof FormData) && !(cialo instanceof Blob)) {
      cialo = JSON.stringify(cialo);
      naglowki['Content-Type'] = 'application/json';
    }

    try {
      const odp = await fetch(url, {
        method: metoda,
        headers: naglowki,
        body: cialo,
        credentials: 'same-origin'
      });

      // Obsługa 401: wygaśnięcie sesji -> powrót do logowania
      if (odp.status === 401) {
        let dane401 = {};
        try {
          const contentType = odp.headers.get('content-type') || '';
          if (contentType.includes('application/json')) {
            dane401 = await odp.json();
          }
        } catch {
          // ignoruj błąd parsowania
        }

        const czySciezkaAuth = sciezka.includes('/logowanie') || sciezka.includes('/sesja');
        if (stan.zalogowany && !czySciezkaAuth) {
          stan.csrf = null;
          stan.zalogowany = false;
          pokazEkranLogowania('Sesja wygasła lub brak autoryzacji. Zaloguj się ponownie.');
        }

        return {
          ok: false,
          kod: dane401.kod || 'BRAK_AUTORYZACJI',
          status: 401,
          _status: 401,
          blad: dane401.blad || 'Nieprawidłowe hasło administratora.',
          ...dane401
        };
      }

      // Sprawdzenie czy odpowiedź jest w formacie JSON
      const contentType = odp.headers.get('content-type') || '';
      let dane;
      if (contentType.includes('application/json')) {
        dane = await odp.json();
      } else {
        dane = { ok: odp.ok, statusText: odp.statusText };
      }

      dane._status = odp.status;
      return dane;
    } catch (blad) {
      return { ok: false, kod: 'BLAD_POLACZENIA', blad: 'Błąd połączenia z serwerem.', status: 0 };
    }
  }

  // ---------- Zarządzanie Dostępnością Modali (Focus Trap) ----------
  function otworzModal(modalEl) {
    if (!modalEl) return;
    stan.poprzedniFokus = document.activeElement;
    stan.otwartyModal = modalEl;
    modalEl.removeAttribute('hidden');

    // Znajdź pierwszy element interaktywny
    const focusable = modalEl.querySelectorAll('button:not([disabled]), [href], input:not([disabled]), select:not([disabled]), textarea:not([disabled]), [tabindex]:not([tabindex="-1"])');
    if (focusable.length > 0) {
      // Jeśli to modal usuwania użytkownika, skup pole potwierdzenia
      const inputPotwierdz = modalEl.querySelector('#usun-potwierdzenie-kod');
      if (inputPotwierdz) {
        inputPotwierdz.focus();
      } else {
        focusable[0].focus();
      }
    }
  }

  function zamknijModal(modalEl) {
    if (!modalEl) modalEl = stan.otwartyModal;
    if (!modalEl) return;

    modalEl.setAttribute('hidden', '');
    if (stan.otwartyModal === modalEl) {
      stan.otwartyModal = null;
    }

    if (stan.poprzedniFokus && typeof stan.poprzedniFokus.focus === 'function') {
      stan.poprzedniFokus.focus();
    }
  }

  function zamknijWszystkieModale() {
    const modale = document.querySelectorAll('.modal-tlo:not([hidden])');
    modale.forEach(m => zamknijModal(m));
  }

  function obsluzTabWModalu(e) {
    if (!stan.otwartyModal) return;
    const focusable = stan.otwartyModal.querySelectorAll('button:not([disabled]), [href], input:not([disabled]), select:not([disabled]), textarea:not([disabled]), [tabindex]:not([tabindex="-1"])');
    if (focusable.length === 0) return;

    const pierwszy = focusable[0];
    const ostatni = focusable[focusable.length - 1];

    if (e.shiftKey && document.activeElement === pierwszy) {
      e.preventDefault();
      ostatni.focus();
    } else if (!e.shiftKey && document.activeElement === ostatni) {
      e.preventDefault();
      pierwszy.focus();
    }
  }

  // ---------- Zarządzanie Ekranami (Logowanie vs Panel) ----------
  function pokazEkranLogowania(komunikatBledu = null) {
    const ekranLogowania = document.getElementById('ekran-logowanie');
    const ekranPanel = document.getElementById('ekran-panel');
    const komAlert = document.getElementById('komunikat-logowanie');

    if (ekranLogowania) ekranLogowania.removeAttribute('hidden');
    if (ekranPanel) ekranPanel.setAttribute('hidden', '');

    if (komAlert) {
      if (komunikatBledu) {
        komAlert.textContent = komunikatBledu;
        komAlert.removeAttribute('hidden');
      } else {
        komAlert.setAttribute('hidden', '');
      }
    }

    const hasloInput = document.getElementById('haslo-admina');
    if (hasloInput) {
      hasloInput.value = '';
      setTimeout(() => hasloInput.focus(), 50);
    }

    zatrzymajAutoOdswiezaniePulpitu();
  }

  function pokazEkranPanelu() {
    const ekranLogowania = document.getElementById('ekran-logowanie');
    const ekranPanel = document.getElementById('ekran-panel');

    if (ekranLogowania) ekranLogowania.setAttribute('hidden', '');
    if (ekranPanel) ekranPanel.removeAttribute('hidden');

    obsluzNawigacjeHash();
  }

  // ---------- Logowanie i Wylogowanie ----------
  async function sprawdzSesjePoczatkowa() {
    const odp = await zapytanieApi(`${API_BASE}/sesja`);
    if (odp && odp.ok && odp.csrf) {
      stan.csrf = odp.csrf;
      stan.zalogowany = true;
      pokazEkranPanelu();
    } else {
      pokazEkranLogowania();
    }
  }

  async function zaloguj(haslo) {
    const komAlert = document.getElementById('komunikat-logowanie');
    const btnZaloguj = document.getElementById('btn-zaloguj');

    if (komAlert) komAlert.setAttribute('hidden', '');
    if (btnZaloguj) btnZaloguj.disabled = true;

    try {
      const odp = await zapytanieApi(`${API_BASE}/logowanie`, {
        method: 'POST',
        body: { haslo }
      });

      if (odp && odp.ok && odp.csrf) {
        stan.csrf = odp.csrf;
        stan.zalogowany = true;
        pokazToast('Zalogowano pomyślnie do panelu administratora', 'sukces');
        pokazEkranPanelu();
      } else {
        let wiadomosc = 'Wystąpił błąd podczas logowania.';
        if (odp && odp._status === 401) {
          wiadomosc = 'Nieprawidłowe hasło administratora.';
        } else if (odp && odp._status === 429) {
          wiadomosc = 'Za dużo prób. Spróbuj za 15 minut.';
        } else if (odp && odp.blad) {
          wiadomosc = odp.blad;
        }

        if (komAlert) {
          komAlert.textContent = wiadomosc;
          komAlert.removeAttribute('hidden');
        }
      }
    } finally {
      if (btnZaloguj) btnZaloguj.disabled = false;
    }
  }

  async function wyloguj() {
    try {
      await zapytanieApi(`${API_BASE}/wylogowanie`, { method: 'POST' });
    } catch {
      // Ignoruj błąd wylogowania po stronie sieci
    } finally {
      stan.csrf = null;
      stan.zalogowany = false;
      window.location.hash = '';
      pokazEkranLogowania('Zostałeś wylogowany z panelu.');
      pokazToast('Wylogowano z sesji administratora', 'info');
    }
  }

  // ---------- Nawigacja Hash (#pulpit, #uzytkownicy, ...) ----------
  const DOZWOLONE_SEKCJE = ['pulpit', 'uzytkownicy', 'sieci', 'zdjecia', 'testerzy'];

  const TYTULY_SEKCJI = {
    pulpit: { sciezka: 'Panel / Pulpit', tytul: 'Pulpit administratora' },
    uzytkownicy: { sciezka: 'Panel / Użytkownicy', tytul: 'Konta użytkowników' },
    sieci: { sciezka: 'Panel / Sieci sklepów', tytul: 'Słownik sieci sklepów' },
    zdjecia: { sciezka: 'Panel / Zdjęcia do nauki', tytul: 'Zdjęcia bonów do nauki' },
    testerzy: { sciezka: 'Panel / Testerzy', tytul: 'Zapisy na testy aplikacji' }
  };

  function obsluzNawigacjeHash() {
    if (!stan.zalogowany) return;

    let hash = (window.location.hash || '').replace(/^#/, '').toLowerCase();
    if (!DOZWOLONE_SEKCJE.includes(hash)) {
      hash = 'pulpit';
      window.location.hash = '#pulpit';
      return;
    }

    stan.aktywnaSekcja = hash;

    // Aktualizacja paska bocznego
    const linkiNav = document.querySelectorAll('.nav-link');
    linkiNav.forEach(link => {
      if (link.getAttribute('data-sekcja') === hash) {
        link.classList.add('aktywny');
      } else {
        link.classList.remove('aktywny');
      }
    });

    // Aktualizacja nagłówka widoku
    const sciezkaEl = document.getElementById('sciezka-nawigacji');
    const tytulEl = document.getElementById('tytul-widoku');
    const infoSekcji = TYTULY_SEKCJI[hash];
    if (sciezkaEl) sciezkaEl.textContent = infoSekcji.sciezka;
    if (tytulEl) tytulEl.textContent = infoSekcji.tytul;

    // Przełączanie kontenerów sekcji
    DOZWOLONE_SEKCJE.forEach(s => {
      const sekcjaEl = document.getElementById(`sekcja-${s}`);
      if (sekcjaEl) {
        if (s === hash) {
          sekcjaEl.removeAttribute('hidden');
        } else {
          sekcjaEl.setAttribute('hidden', '');
        }
      }
    });

    // Ładowanie danych danej sekcji
    if (hash === 'pulpit') {
      zaladujPulpit();
      uruchomAutoOdswiezaniePulpitu();
    } else {
      zatrzymajAutoOdswiezaniePulpitu();
    }

    if (hash === 'uzytkownicy') {
      zaladujUzytkownikow();
    } else if (hash === 'sieci') {
      zaladujSieci();
    } else if (hash === 'zdjecia') {
      zaladujDniZdjec();
    } else if (hash === 'testerzy') {
      zaladujTesterow();
    }
  }

  // ---------- Sekcja 1: PULPIT ----------
  async function zaladujPulpit() {
    const etykietaOdswiez = document.getElementById('pulpit-ostatnia-aktualizacja');
    const btnOdswiez = document.getElementById('btn-odswiez-pulpit');
    if (btnOdswiez) btnOdswiez.disabled = true;

    try {
      const odp = await zapytanieApi(`${API_BASE}/pulpit`);
      if (odp && odp.ok) {
        stan.pulpitDane = odp;
        stan.ostatniaAktualizacjaPulpitu = new Date();
        renderujPulpit(odp);
        if (etykietaOdswiez) {
          etykietaOdswiez.textContent = `Zaktualizowano: ${formatGodzina(stan.ostatniaAktualizacjaPulpitu)}`;
        }
      } else {
        if (etykietaOdswiez) etykietaOdswiez.textContent = 'Błąd pobierania danych pulpitu.';
        pokazToast('Nie udało się pobrać danych pulpitu', 'blad');
      }
    } finally {
      if (btnOdswiez) btnOdswiez.disabled = false;
    }
  }

  function renderujPulpit(dane) {
    // 1. Konta
    const k = dane.konta || {};
    const elKontaWsz = document.getElementById('stat-konta-wszystkie');
    const elKontaNowe7 = document.getElementById('stat-konta-nowe7');
    const elKontaNowe30 = document.getElementById('stat-konta-nowe30');
    const elKontaAkt30 = document.getElementById('stat-konta-aktywne30');

    if (elKontaWsz) elKontaWsz.textContent = formatLiczba(k.wszystkie ?? 0);
    if (elKontaNowe7) elKontaNowe7.textContent = `+${formatLiczba(k.nowe7 ?? 0)}`;
    if (elKontaNowe30) elKontaNowe30.textContent = formatLiczba(k.nowe30 ?? 0);
    if (elKontaAkt30) elKontaAkt30.textContent = formatLiczba(k.aktywne30 ?? 0);

    // 2. Bony wg statusu
    const b = dane.bony || {};
    const bAktywne = b.aktywne || {};
    const bKonczace = b.konczace || {};
    const bWykorzystane = b.wykorzystane || {};
    const bPrzeterminowane = b.przeterminowane || {};

    const elBonAktKwota = document.getElementById('stat-bony-aktywne-kwota');
    const elBonAktLiczba = document.getElementById('stat-bony-aktywne-liczba');
    if (elBonAktKwota) elBonAktKwota.textContent = formatZl(bAktywne.sumaGr ?? 0);
    if (elBonAktLiczba) elBonAktLiczba.textContent = `${formatLiczba(bAktywne.liczba ?? 0)} szt.`;

    const elBonKonKwota = document.getElementById('stat-bony-konczace-kwota');
    const elBonKonLiczba = document.getElementById('stat-bony-konczace-liczba');
    if (elBonKonKwota) elBonKonKwota.textContent = formatZl(bKonczace.sumaGr ?? 0);
    if (elBonKonLiczba) elBonKonLiczba.textContent = `${formatLiczba(bKonczace.liczba ?? 0)} szt.`;

    const elBonWykKwota = document.getElementById('stat-bony-wykorzystane-kwota');
    const elBonWykLiczba = document.getElementById('stat-bony-wykorzystane-liczba');
    if (elBonWykKwota) elBonWykKwota.textContent = formatZl(bWykorzystane.sumaGr ?? 0);
    if (elBonWykLiczba) elBonWykLiczba.textContent = `${formatLiczba(bWykorzystane.liczba ?? 0)} szt.`;

    const elBonPrzKwota = document.getElementById('stat-bony-przeterminowane-kwota');
    const elBonPrzLiczba = document.getElementById('stat-bony-przeterminowane-liczba');
    if (elBonPrzKwota) elBonPrzKwota.textContent = formatZl(bPrzeterminowane.sumaGr ?? 0);
    if (elBonPrzLiczba) elBonPrzLiczba.textContent = `${formatLiczba(bPrzeterminowane.liczba ?? 0)} szt.`;

    // 3. Linki udostępnień
    const l = dane.linki || {};
    const elLinkiAkt = document.getElementById('stat-linki-aktywne');
    const elLinkiAktPod = document.getElementById('stat-linki-aktywne-podstat');
    const elLinkiUzycia = document.getElementById('stat-linki-uzycia');
    if (elLinkiAkt) elLinkiAkt.textContent = formatLiczba(l.aktywne ?? 0);
    if (elLinkiAktPod) elLinkiAktPod.textContent = `${formatLiczba(l.aktywne ?? 0)} szt.`;
    if (elLinkiUzycia) elLinkiUzycia.textContent = `${formatLiczba(l.uzyciaPrzezLink ?? 0)} razy`;

    // 4. Zdjęcia
    const z = dane.zdjecia || {};
    const elZdjLiczba = document.getElementById('stat-zdjecia-liczba');
    const elZdjMiejsce = document.getElementById('stat-zdjecia-miejsce');
    if (elZdjLiczba) elZdjLiczba.textContent = formatLiczba(z.liczba ?? 0);
    if (elZdjMiejsce) elZdjMiejsce.textContent = formatBajty(z.bajty ?? 0);

    // 5. Testerzy
    const t = dane.testerzy || {};
    const elTesterzyLiczba = document.getElementById('stat-testerzy-liczba');
    if (elTesterzyLiczba) elTesterzyLiczba.textContent = formatLiczba(t.liczba ?? 0);

    // 6. Ręcznie generowany wykres słupkowy SVG
    renderujWykresDzienny(dane.dziennie || []);

    // 7. Tabela rozkładu wg sieci
    renderujTabeleWgSieci(dane.wgSieci || []);
  }

  // Oblicz ładne podziałki osi Y (krok 1, 2, 5, 10, 20, 50..., 4-5 podziałek, maks >= maxWartosc)
  function obliczSkaleY(maxWartosc) {
    const wartosc = Math.max(Number(maxWartosc) || 0, 1);

    let najlepszy = null;
    let potega = 1;
    while (!najlepszy || (potega * 1 <= najlepszy.maksimum)) {
      for (const mnoznik of [1, 2, 5]) {
        const krok = mnoznik * potega;
        for (const p of [4, 5]) {
          const maksimum = krok * p;
          if (maksimum >= wartosc) {
            if (!najlepszy || maksimum < najlepszy.maksimum || (maksimum === najlepszy.maksimum && p === 4)) {
              najlepszy = { krok, podzialki: p, maksimum };
            }
          }
        }
      }
      if (najlepszy && najlepszy.maksimum <= potega * 10) {
        break;
      }
      potega *= 10;
    }

    return najlepszy || { krok: 1, podzialki: 4, maksimum: 4 };
  }

  // Ręcznie rysowany wykres słupkowy SVG (bez bibliotek)
  function renderujWykresDzienny(dziennie) {
    const kontener = document.getElementById('wykres-dzienny-kontener');
    const dymek = document.getElementById('wykres-dymek');
    if (!kontener) return;

    wyczyscElement(kontener);

    if (!Array.isArray(dziennie) || dziennie.length === 0) {
      kontener.appendChild(el('div', { className: 'komorka-pusta' }, 'Brak danych o bonach z ostatnich 30 dni.'));
      return;
    }

    const SVG_NS = 'http://www.w3.org/2000/svg';
    const szer = 920;
    const wys = 240;
    const marginesGora = 20;
    const marginesDol = 36;
    const marginesLewy = 48;
    const marginesPrawy = 20;

    const szerObszaru = szer - marginesLewy - marginesPrawy;
    const wysObszaru = wys - marginesGora - marginesDol;

    // Oblicz maksimum i ładne podziałki osi Y
    const maxWartosc = Math.max(...dziennie.map(d => Number(d.liczba) || 0), 0);
    const { krok: krokY, podzialki: krokiY, maksimum: skalaY } = obliczSkaleY(maxWartosc);

    const svg = document.createElementNS(SVG_NS, 'svg');
    svg.setAttribute('viewBox', `0 0 ${szer} ${wys}`);
    svg.setAttribute('preserveAspectRatio', 'xMidYMid meet');

    // Poziome linie siatki (krokiY poziomów)
    for (let i = 0; i <= krokiY; i++) {
      const wartoscKroku = i * krokY;
      const yPoz = marginesGora + wysObszaru - (i * (wysObszaru / krokiY));

      const linia = document.createElementNS(SVG_NS, 'line');
      linia.setAttribute('x1', String(marginesLewy));
      linia.setAttribute('x2', String(szer - marginesPrawy));
      linia.setAttribute('y1', String(yPoz));
      linia.setAttribute('y2', String(yPoz));
      linia.setAttribute('class', 'wykres-siatka-linia');
      svg.appendChild(linia);

      const tekstY = document.createElementNS(SVG_NS, 'text');
      tekstY.setAttribute('x', String(marginesLewy - 8));
      tekstY.setAttribute('y', String(yPoz + 4));
      tekstY.setAttribute('text-anchor', 'end');
      tekstY.setAttribute('class', 'wykres-os-tekst');
      tekstY.textContent = formatLiczba(wartoscKroku);
      svg.appendChild(tekstY);
    }

    // Rysowanie słupków
    const n = dziennie.length;
    const krokX = szerObszaru / Math.max(n, 1);
    const szerSłupka = Math.max(krokX - 6, 4);

    dziennie.forEach((wpis, idx) => {
      const liczba = Number(wpis.liczba) || 0;
      const wysSłupka = Math.max((liczba / skalaY) * wysObszaru, (liczba > 0 ? 2 : 0));
      const x = marginesLewy + (idx * krokX) + (krokX - szerSłupka) / 2;
      const y = marginesGora + wysObszaru - wysSłupka;

      const rect = document.createElementNS(SVG_NS, 'rect');
      rect.setAttribute('x', String(x));
      rect.setAttribute('y', String(y));
      rect.setAttribute('width', String(szerSłupka));
      rect.setAttribute('height', String(wysSłupka));
      rect.setAttribute('class', 'wykres-slupek');
      rect.setAttribute('data-dzien', wpis.dzien || '');
      rect.setAttribute('data-liczba', String(liczba));

      // Obsługa dymka (tooltip)
      rect.addEventListener('mouseenter', (ev) => {
        if (!dymek) return;
        dymek.textContent = `${wpis.dzien}: ${formatLiczba(liczba)} bonów`;
        dymek.removeAttribute('hidden');
        const box = rect.getBoundingClientRect();
        const parentBox = kontener.getBoundingClientRect();
        dymek.style.left = `${(box.left - parentBox.left) + box.width / 2}px`;
        dymek.style.top = `${box.top - parentBox.top}px`;
      });

      rect.addEventListener('mouseleave', () => {
        if (dymek) dymek.setAttribute('hidden', '');
      });

      svg.appendChild(rect);

      // Etykiety osi X (co 5. etykieta licząc od ostatniej; ostatnia zawsze, pomijaj bliższe niż 4 słupki)
      const odKonca = (n - 1) - idx;
      if (odKonca === 0 || (odKonca % 5 === 0 && odKonca >= 4)) {
        const tekstX = document.createElementNS(SVG_NS, 'text');
        tekstX.setAttribute('x', String(x + szerSłupka / 2));
        tekstX.setAttribute('y', String(wys - 12));
        tekstX.setAttribute('text-anchor', 'middle');
        tekstX.setAttribute('class', 'wykres-os-tekst');

        // Format daty DD.MM
        const czesci = (wpis.dzien || '').split('-');
        const etykieta = czesci.length === 3 ? `${czesci[2]}.${czesci[1]}` : wpis.dzien;
        tekstX.textContent = etykieta;
        svg.appendChild(tekstX);
      }
    });

    kontener.appendChild(svg);
  }

  // Tabela "Według sieci" na pulpicie
  function renderujTabeleWgSieci(wgSieci) {
    const tbody = document.getElementById('tabela-wg-sieci-tbody');
    if (!tbody) return;

    wyczyscElement(tbody);

    if (!Array.isArray(wgSieci) || wgSieci.length === 0) {
      tbody.appendChild(el('tr', {}, el('td', { colSpan: 4, className: 'komorka-pusta' }, 'Brak danych o sieciach.')));
      return;
    }

    // Oblicz całkowitą liczbę bonów do udziału %
    const lacznieBonow = wgSieci.reduce((acc, s) => acc + (Number(s.liczba) || 0), 0) || 1;

    // Posortuj malejąco wg liczby bonów
    const posortowane = [...wgSieci].sort((a, b) => (Number(b.liczba) || 0) - (Number(a.liczba) || 0));

    posortowane.forEach(s => {
      const liczba = Number(s.liczba) || 0;
      const sumaGr = Number(s.sumaGr) || 0;
      const procent = ((liczba / lacznieBonow) * 100);
      const procentTekst = procent.toFixed(1).replace('.', ',') + '%';
      const kolor = s.kolor || '#007A47';
      const litera = (s.litera || (s.nazwa ? s.nazwa[0] : 'S')).toUpperCase();

      const tr = el('tr', {},
        el('td', {},
          el('div', { className: 'komorka-sieci' },
            el('span', { className: 'awatar-sieci', style: { backgroundColor: kolor } }, litera),
            el('span', { className: 'nazwa-sieci-tekst' }, s.nazwa || s.id)
          )
        ),
        el('td', { className: 'kol-liczba' }, formatLiczba(liczba)),
        el('td', { className: 'kol-kwota' }, formatZl(sumaGr)),
        el('td', {},
          el('div', { className: 'udzial-pasek-kontener' },
            el('div', { className: 'udzial-tor' },
              el('div', {
                className: 'udzial-wypelnienie',
                style: { width: `${Math.min(procent, 100)}%`, backgroundColor: kolor }
              })
            ),
            el('span', { className: 'udzial-wartosc-procent' }, procentTekst)
          )
        )
      );

      tbody.appendChild(tr);
    });
  }

  function uruchomAutoOdswiezaniePulpitu() {
    zatrzymajAutoOdswiezaniePulpitu();
    stan.timerPulpit = setInterval(() => {
      if (document.visibilityState === 'visible' && stan.zalogowany && stan.aktywnaSekcja === 'pulpit') {
        zaladujPulpit();
      }
    }, CZAS_ODSWIEZANIA_PULPITU_MS);
  }

  function zatrzymajAutoOdswiezaniePulpitu() {
    if (stan.timerPulpit) {
      clearInterval(stan.timerPulpit);
      stan.timerPulpit = null;
    }
  }

  // ---------- Sekcja 2: UŻYTKOWNICY ----------
  async function zaladujUzytkownikow() {
    const tbody = document.getElementById('tabela-uzytkownicy-tbody');
    const licznikInfo = document.getElementById('uzytkownicy-licznik-info');
    if (!tbody) return;

    wyczyscElement(tbody);
    tbody.appendChild(el('tr', {}, el('td', { colSpan: 9, className: 'komorka-pusta' }, 'Ładowanie użytkowników...')));

    const params = new URLSearchParams({
      szukaj: stan.uzytkownicy.szukaj,
      strona: String(stan.uzytkownicy.strona)
    });

    const odp = await zapytanieApi(`${API_BASE}/uzytkownicy?${params.toString()}`);

    if (odp && odp.ok) {
      stan.uzytkownicy.lista = odp.uzytkownicy || [];
      stan.uzytkownicy.strona = odp.strona || 1;
      stan.uzytkownicy.stron = odp.stron || 1;
      stan.uzytkownicy.razem = odp.razem || 0;

      if (licznikInfo) {
        licznikInfo.textContent = `Łącznie kont: ${formatLiczba(stan.uzytkownicy.razem)}`;
      }

      aktualizujPaginacjeUzytkownikow();
      sortujIRenderujUzytkownikow();
    } else {
      wyczyscElement(tbody);
      tbody.appendChild(el('tr', {}, el('td', { colSpan: 9, className: 'komorka-pusta' }, 'Nie udało się pobrać listy użytkowników.')));
      pokazToast('Błąd pobierania listy użytkowników', 'blad');
    }
  }

  function sortujIRenderujUzytkownikow() {
    const kol = stan.uzytkownicy.sortKolumna;
    const rosnaco = stan.uzytkownicy.sortRosnaco ? 1 : -1;

    stan.uzytkownicy.lista.sort((a, b) => {
      let va = a[kol];
      let vb = b[kol];

      if (kol === 'zablokowany') {
        va = a.zablokowany ? 1 : 0;
        vb = b.zablokowany ? 1 : 0;
      } else if (typeof va === 'string') {
        return va.localeCompare(vb, 'pl') * rosnaco;
      }

      va = va ?? 0;
      vb = vb ?? 0;
      return (va > vb ? 1 : (va < vb ? -1 : 0)) * rosnaco;
    });

    renderujTabeleUzytkownikow(stan.uzytkownicy.lista);
    aktualizujNaglowkiSortowania('tabela-uzytkownicy', kol, stan.uzytkownicy.sortRosnaco);
  }

  function renderujTabeleUzytkownikow(lista) {
    const tbody = document.getElementById('tabela-uzytkownicy-tbody');
    if (!tbody) return;

    wyczyscElement(tbody);

    if (lista.length === 0) {
      tbody.appendChild(el('tr', {}, el('td', { colSpan: 9, className: 'komorka-pusta' }, 'Brak użytkowników spełniających kryteria.')));
      return;
    }

    lista.forEach(u => {
      const idSkrot = (u.id || '').slice(0, 8);

      // Przycisk kopiowania pełnego ID
      const btnKopiujId = el('button', {
        type: 'button',
        className: 'btn-kopiuj',
        title: `Kopiuj pełne ID: ${u.id}`,
        'aria-label': `Kopiuj ID użytkownika ${u.id}`,
        onClick: (e) => {
          e.stopPropagation();
          skopiujDoSchowka(u.id, `Skopiowano ID: ${u.id}`);
        }
      }, '⧉');

      // Status
      const badgeStatus = u.zablokowany
        ? el('span', { className: 'badge badge-czerwony' }, 'Zablokowany')
        : el('span', { className: 'badge badge-zielony' }, 'Aktywny');

      // Akcje jako małe przyciski-ikony z title i aria-label
      const tytulBlokady = u.zablokowany ? 'Odblokuj' : 'Zablokuj';
      const btnBlokada = el('button', {
        type: 'button',
        className: `btn-tabela-ikona ${u.zablokowany ? 'sukces' : 'ostrzezenie'}`,
        title: tytulBlokady,
        'aria-label': tytulBlokady,
        html: u.zablokowany
          ? '<svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><rect x="3" y="11" width="18" height="11" rx="2" ry="2"/><path d="M7 11V7a5 5 0 0 1 9.9-1"/></svg>'
          : '<svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><rect x="3" y="11" width="18" height="11" rx="2" ry="2"/><path d="M7 11V7a5 5 0 0 1 10 0v4"/></svg>',
        onClick: () => przelaczBlokadeUzytkownika(u)
      });

      const btnWylogujSesje = el('button', {
        type: 'button',
        className: 'btn-tabela-ikona',
        title: 'Wyloguj wszędzie',
        'aria-label': 'Wyloguj wszędzie',
        html: '<svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4"/><polyline points="16 17 21 12 16 7"/><line x1="21" y1="12" x2="9" y2="12"/></svg>',
        onClick: () => wylogujSesjeUzytkownika(u)
      });

      const btnUsun = el('button', {
        type: 'button',
        className: 'btn-tabela-ikona koral',
        title: 'Usuń',
        'aria-label': 'Usuń',
        html: '<svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/><line x1="10" y1="11" x2="10" y2="17"/><line x1="14" y1="11" x2="14" y2="17"/></svg>',
        onClick: () => pokazModalUsunUzytkownika(u)
      });

      const tr = el('tr', {},
        el('td', {}, el('span', { className: 'pogrubienie' }, u.emailMaska || '—')),
        el('td', { className: 'kol-id' },
          el('span', { className: 'id-skrocony' },
            idSkrot,
            btnKopiujId
          )
        ),
        el('td', {}, formatData(u.utworzono)),
        el('td', {}, formatData(u.ostatnioAktywny)),
        el('td', { className: 'kol-liczba' }, formatLiczba(u.bonow ?? 0)),
        el('td', { className: 'kol-kwota' }, formatZl(u.aktywnychGr ?? 0)),
        el('td', { className: 'kol-liczba' }, formatLiczba(u.udostepnien ?? 0)),
        el('td', {}, badgeStatus),
        el('td', { className: 'kol-akcje' },
          el('div', { className: 'komorka-akcji' },
            btnBlokada,
            btnWylogujSesje,
            btnUsun
          )
        )
      );

      tbody.appendChild(tr);
    });
  }

  function aktualizujPaginacjeUzytkownikow() {
    const elInfo = document.getElementById('uzytkownicy-strona-info');
    const elNr = document.getElementById('uzytkownicy-numer-strony');
    const btnPierwsza = document.getElementById('btn-uzytkownicy-pierwsza');
    const btnPoprzednia = document.getElementById('btn-uzytkownicy-poprzednia');
    const btnNastepna = document.getElementById('btn-uzytkownicy-nastepna');
    const btnOstatnia = document.getElementById('btn-uzytkownicy-ostatnia');

    const s = stan.uzytkownicy.strona;
    const max = stan.uzytkownicy.stron;

    if (elInfo) elInfo.textContent = `Strona ${s} z ${max} (Łącznie: ${formatLiczba(stan.uzytkownicy.razem)})`;
    if (elNr) elNr.textContent = String(s);

    if (btnPierwsza) btnPierwsza.disabled = (s <= 1);
    if (btnPoprzednia) btnPoprzednia.disabled = (s <= 1);
    if (btnNastepna) btnNastepna.disabled = (s >= max);
    if (btnOstatnia) btnOstatnia.disabled = (s >= max);
  }

  async function przelaczBlokadeUzytkownika(u) {
    const nowyStan = !u.zablokowany;
    const odp = await zapytanieApi(`${API_BASE}/uzytkownicy/${encodeURIComponent(u.id)}/blokada`, {
      method: 'POST',
      body: { zablokowany: nowyStan }
    });

    if (odp && odp.ok) {
      u.zablokowany = nowyStan;
      sortujIRenderujUzytkownikow();
      pokazToast(nowyStan ? 'Konto zostało zablokowane' : 'Konto zostało odblokowane', 'sukces');
    } else {
      pokazToast('Nie udało się zmienić statusu blokady konta', 'blad');
    }
  }

  async function wylogujSesjeUzytkownika(u) {
    const odp = await zapytanieApi(`${API_BASE}/uzytkownicy/${encodeURIComponent(u.id)}/wyloguj`, {
      method: 'POST'
    });

    if (odp && odp.ok) {
      pokazToast(`Wylogowano użytkownika (${u.emailMaska}) ze wszystkich sesji`, 'sukces');
    } else {
      pokazToast('Nie udało się wylogować sesji użytkownika', 'blad');
    }
  }

  function pokazModalUsunUzytkownika(u) {
    stan.uzytkownicy.usuwanyUzytkownik = u;
    const emailSpan = document.getElementById('usun-uzytkownik-email');
    const kodInput = document.getElementById('usun-potwierdzenie-kod');
    const btnZatwierdz = document.getElementById('btn-zatwierdz-usun-uzytkownika');

    if (emailSpan) emailSpan.textContent = u.emailMaska || u.id;
    if (kodInput) kodInput.value = '';
    if (btnZatwierdz) btnZatwierdz.disabled = true;

    otworzModal(document.getElementById('modal-usun-uzytkownika'));
  }

  async function zatwierdzUsunUzytkownika() {
    const u = stan.uzytkownicy.usuwanyUzytkownik;
    if (!u) return;

    const btn = document.getElementById('btn-zatwierdz-usun-uzytkownika');
    if (btn) btn.disabled = true;

    try {
      const odp = await zapytanieApi(`${API_BASE}/uzytkownicy/${encodeURIComponent(u.id)}`, {
        method: 'DELETE'
      });

      if (odp && odp.ok) {
        zamknijModal(document.getElementById('modal-usun-uzytkownika'));
        pokazToast(`Konto użytkownika ${u.emailMaska} zostało trwale usunięte`, 'sukces');
        stan.uzytkownicy.usuwanyUzytkownik = null;
        zaladujUzytkownikow();
      } else {
        pokazToast('Nie udało się usunąć użytkownika', 'blad');
      }
    } finally {
      if (btn) btn.disabled = false;
    }
  }

  // ---------- Sekcja 3: SIECI SKLEPÓW ----------
  async function zaladujSieci() {
    const tbody = document.getElementById('tabela-sieci-tbody');
    if (!tbody) return;

    wyczyscElement(tbody);
    tbody.appendChild(el('tr', {}, el('td', { colSpan: 7, className: 'komorka-pusta' }, 'Ładowanie sieci sklepów...')));

    const odp = await zapytanieApi(`${API_BASE}/sieci`);
    if (odp && odp.ok) {
      stan.sieci.lista = odp.sieci || [];
      renderujTabeleSieci(stan.sieci.lista);
    } else {
      wyczyscElement(tbody);
      tbody.appendChild(el('tr', {}, el('td', { colSpan: 7, className: 'komorka-pusta' }, 'Nie udało się pobrać słownika sieci.')));
      pokazToast('Błąd pobierania słownika sieci', 'blad');
    }
  }

  function renderujTabeleSieci(lista) {
    const tbody = document.getElementById('tabela-sieci-tbody');
    if (!tbody) return;

    wyczyscElement(tbody);

    if (lista.length === 0) {
      tbody.appendChild(el('tr', {}, el('td', { colSpan: 7, className: 'komorka-pusta' }, 'Brak zdefiniowanych sieci w systemie.')));
      return;
    }

    // Sortuj wg kolejności rosnąco
    const posortowane = [...lista].sort((a, b) => (Number(a.kolejnosc) || 0) - (Number(b.kolejnosc) || 0));

    posortowane.forEach(s => {
      const kolor = s.kolor || '#007A47';
      const litera = (s.litera || (s.nazwa ? s.nazwa[0] : 'S')).toUpperCase();

      const awatar = el('span', {
        className: 'awatar-sieci',
        style: { backgroundColor: kolor }
      }, litera);

      const badgePlacowka = s.tylkoPlacowka
        ? el('span', { className: 'badge badge-niebieski' }, 'Tak (tylko placówka)')
        : el('span', { className: 'badge badge-szary' }, 'Nie (cała sieć)');

      const badgeAktywna = s.aktywna
        ? el('span', { className: 'badge badge-zielony' }, 'Aktywna')
        : el('span', { className: 'badge badge-szary' }, 'Nieaktywna');

      const btnEdytuj = el('button', {
        type: 'button',
        className: 'btn-tabela',
        onClick: () => pokazModalEdycjiSieci(s)
      }, 'Edytuj');

      const tr = el('tr', {},
        el('td', {}, awatar),
        el('td', {}, el('span', { className: 'pogrubienie' }, s.nazwa || s.id)),
        el('td', { className: 'kol-id' }, s.id),
        el('td', { className: 'kol-liczba' }, formatLiczba(s.kolejnosc ?? 0)),
        el('td', {}, badgePlacowka),
        el('td', {}, badgeAktywna),
        el('td', { className: 'kol-akcje' }, btnEdytuj)
      );

      tbody.appendChild(tr);
    });
  }

  function aktualizujLivePodgladSieci() {
    const inpNazwa = document.getElementById('siec-pole-nazwa');
    const inpId = document.getElementById('siec-pole-id');
    const inpLitera = document.getElementById('siec-pole-litera');
    const inpHex = document.getElementById('siec-pole-kolor-hex');

    const liveAwatar = document.getElementById('siec-live-awatar');
    const liveLitera = document.getElementById('siec-live-litera');
    const liveNazwa = document.getElementById('siec-live-nazwa');
    const liveId = document.getElementById('siec-live-id');

    const kolor = inpHex && /^#[0-9a-fA-F]{6}$/.test(inpHex.value) ? inpHex.value : '#007A47';
    const litera = inpLitera && inpLitera.value ? inpLitera.value.toUpperCase() : 'S';
    const nazwa = inpNazwa && inpNazwa.value.trim() ? inpNazwa.value.trim() : 'Nazwa sieci';
    const id = inpId && inpId.value.trim() ? inpId.value.trim() : 'id_sieci';

    if (liveAwatar) liveAwatar.style.backgroundColor = kolor;
    if (liveLitera) liveLitera.textContent = litera;
    if (liveNazwa) liveNazwa.textContent = nazwa;
    if (liveId) liveId.textContent = id;
  }

  function pokazModalDodajSiec() {
    stan.sieci.edytowaneId = null;

    const tytul = document.getElementById('modal-siec-tytul');
    const inpId = document.getElementById('siec-pole-id');
    const podpowiedzId = document.getElementById('siec-pole-id-podpowiedz');
    const inpNazwa = document.getElementById('siec-pole-nazwa');
    const inpLitera = document.getElementById('siec-pole-litera');
    const inpPicker = document.getElementById('siec-pole-kolor-picker');
    const inpHex = document.getElementById('siec-pole-kolor-hex');
    const chkPlacowka = document.getElementById('siec-pole-tylko-placowka');
    const chkAktywna = document.getElementById('siec-pole-aktywna');
    const inpKolejnosc = document.getElementById('siec-pole-kolejnosc');
    const komAlert = document.getElementById('komunikat-form-siec');

    if (tytul) tytul.textContent = 'Dodaj nową sieć';
    if (inpId) {
      inpId.value = '';
      inpId.disabled = false;
      inpId.removeAttribute('readonly');
    }
    if (podpowiedzId) podpowiedzId.textContent = 'Małe litery, cyfry i podkreślnik (2–30 znaków). Niezmienne po utworzeniu sieci.';
    if (inpNazwa) inpNazwa.value = '';
    if (inpLitera) inpLitera.value = '';
    if (inpPicker) inpPicker.value = '#007A47';
    if (inpHex) inpHex.value = '#007A47';
    if (chkPlacowka) chkPlacowka.checked = false;
    if (chkAktywna) chkAktywna.checked = true;
    if (inpKolejnosc) inpKolejnosc.value = '0';
    if (komAlert) komAlert.setAttribute('hidden', '');

    // Reset błędów
    document.querySelectorAll('.blad-pola').forEach(b => b.setAttribute('hidden', ''));

    aktualizujLivePodgladSieci();
    otworzModal(document.getElementById('modal-siec'));
  }

  function pokazModalEdycjiSieci(s) {
    stan.sieci.edytowaneId = s.id;

    const tytul = document.getElementById('modal-siec-tytul');
    const inpId = document.getElementById('siec-pole-id');
    const podpowiedzId = document.getElementById('siec-pole-id-podpowiedz');
    const inpNazwa = document.getElementById('siec-pole-nazwa');
    const inpLitera = document.getElementById('siec-pole-litera');
    const inpPicker = document.getElementById('siec-pole-kolor-picker');
    const inpHex = document.getElementById('siec-pole-kolor-hex');
    const chkPlacowka = document.getElementById('siec-pole-tylko-placowka');
    const chkAktywna = document.getElementById('siec-pole-aktywna');
    const inpKolejnosc = document.getElementById('siec-pole-kolejnosc');
    const komAlert = document.getElementById('komunikat-form-siec');

    if (tytul) tytul.textContent = `Edycja sieci: ${s.nazwa || s.id}`;
    if (inpId) {
      inpId.value = s.id;
      inpId.disabled = true; // Identyfikator jest niezmienny po utworzeniu
    }
    if (podpowiedzId) podpowiedzId.textContent = 'Identyfikator słownikowy jest niezmienny.';
    if (inpNazwa) inpNazwa.value = s.nazwa || '';
    if (inpLitera) inpLitera.value = s.litera || (s.nazwa ? s.nazwa[0] : '');
    const kolor = s.kolor || '#007A47';
    if (inpPicker) inpPicker.value = kolor;
    if (inpHex) inpHex.value = kolor;
    if (chkPlacowka) chkPlacowka.checked = s.tylkoPlacowka === true;
    if (chkAktywna) chkAktywna.checked = s.aktywna !== false;
    if (inpKolejnosc) inpKolejnosc.value = String(s.kolejnosc ?? 0);
    if (komAlert) komAlert.setAttribute('hidden', '');

    document.querySelectorAll('.blad-pola').forEach(b => b.setAttribute('hidden', ''));

    aktualizujLivePodgladSieci();
    otworzModal(document.getElementById('modal-siec'));
  }

  async function zapiszSiec(e) {
    e.preventDefault();

    const inpId = document.getElementById('siec-pole-id');
    const inpNazwa = document.getElementById('siec-pole-nazwa');
    const inpLitera = document.getElementById('siec-pole-litera');
    const inpHex = document.getElementById('siec-pole-kolor-hex');
    const chkPlacowka = document.getElementById('siec-pole-tylko-placowka');
    const chkAktywna = document.getElementById('siec-pole-aktywna');
    const inpKolejnosc = document.getElementById('siec-pole-kolejnosc');
    const komAlert = document.getElementById('komunikat-form-siec');
    const btnZapisz = document.getElementById('btn-zapisz-siec');

    let maBledy = false;
    const pokazBlad = (idBledu, tekst) => {
      const elB = document.getElementById(idBledu);
      if (elB) {
        elB.textContent = tekst;
        elB.removeAttribute('hidden');
      }
      maBledy = true;
    };

    document.querySelectorAll('.blad-pola').forEach(b => b.setAttribute('hidden', ''));
    if (komAlert) komAlert.setAttribute('hidden', '');

    const id = inpId ? inpId.value.trim() : '';
    const nazwa = inpNazwa ? inpNazwa.value.trim() : '';
    const litera = inpLitera ? inpLitera.value.trim().toUpperCase() : '';
    const kolor = inpHex ? inpHex.value.trim().toUpperCase() : '';
    const kolejnosc = inpKolejnosc ? Number(inpKolejnosc.value) || 0 : 0;
    const tylkoPlacowka = chkPlacowka ? chkPlacowka.checked : false;
    const aktywna = chkAktywna ? chkAktywna.checked : true;

    // Walidacja ID przy dodawaniu nowej
    if (!stan.sieci.edytowaneId) {
      if (!id || !/^[a-z0-9_]{2,30}$/.test(id)) {
        pokazBlad('blad-siec-id', 'Identyfikator musi mieć od 2 do 30 znaków (małe litery, cyfry, _).');
      }
    }

    if (!nazwa || nazwa.length < 2) {
      pokazBlad('blad-siec-nazwa', 'Podaj nazwę sieci (min. 2 znaki).');
    }

    if (!litera || litera.length !== 1) {
      pokazBlad('blad-siec-litera', 'Wymagany dokładnie 1 znak dla awatara.');
    }

    if (!kolor || !/^#[0-9A-F]{6}$/i.test(kolor)) {
      pokazBlad('blad-siec-kolor', 'Podaj poprawny kolor w formacie hex (#RRGGBB).');
    }

    if (maBledy) return;

    if (btnZapisz) btnZapisz.disabled = true;

    try {
      const payload = {
        nazwa,
        litera,
        kolor,
        tylkoPlacowka,
        aktywna,
        kolejnosc
      };

      let odp;
      if (stan.sieci.edytowaneId) {
        odp = await zapytanieApi(`${API_BASE}/sieci/${encodeURIComponent(stan.sieci.edytowaneId)}`, {
          method: 'PUT',
          body: payload
        });
      } else {
        payload.id = id;
        odp = await zapytanieApi(`${API_BASE}/sieci`, {
          method: 'POST',
          body: payload
        });
      }

      if (odp && odp.ok) {
        zamknijModal(document.getElementById('modal-siec'));
        pokazToast(`Zapisano sieć ${nazwa}`, 'sukces');
        zaladujSieci();
      } else {
        const wiadomosc = (odp && odp.blad) || 'Nie udało się zapisać sieci.';
        if (komAlert) {
          komAlert.textContent = wiadomosc;
          komAlert.removeAttribute('hidden');
        }
      }
    } finally {
      if (btnZapisz) btnZapisz.disabled = false;
    }
  }

  // ---------- Sekcja 4: ZDJĘCIA DO NAUKI ----------
  async function zaladujDniZdjec() {
    const listaDniEl = document.getElementById('lista-dni-zdjecia');
    const licznikDni = document.getElementById('licznik-dni-zdjecia');
    if (!listaDniEl) return;

    wyczyscElement(listaDniEl);
    listaDniEl.appendChild(el('li', { className: 'komorka-pusta' }, 'Ładowanie dni...'));

    const odp = await zapytanieApi(`${API_BASE}/zdjecia`);
    if (odp && odp.ok) {
      stan.zdjecia.dni = odp.dni || [];
      if (licznikDni) licznikDni.textContent = `${stan.zdjecia.dni.length} dni`;
      renderujListeDniZdjec(stan.zdjecia.dni);

      // Automatyczny wybór pierwszego dnia jeśli nic nie jest wybrane
      if (stan.zdjecia.dni.length > 0 && !stan.zdjecia.wybranyDzien) {
        wybierzDzienZdjec(stan.zdjecia.dni[0].dzien);
      }
    } else {
      wyczyscElement(listaDniEl);
      listaDniEl.appendChild(el('li', { className: 'komorka-pusta' }, 'Nie udało się pobrać listy dni.'));
      pokazToast('Błąd pobierania listy dni ze zdjęciami', 'blad');
    }
  }

  function renderujListeDniZdjec(dni) {
    const listaDniEl = document.getElementById('lista-dni-zdjecia');
    if (!listaDniEl) return;

    wyczyscElement(listaDniEl);

    if (dni.length === 0) {
      listaDniEl.appendChild(el('li', { className: 'komorka-pusta' }, 'Brak nadesłanych zdjęć.'));
      return;
    }

    dni.forEach(d => {
      const aktywny = (d.dzien === stan.zdjecia.wybranyDzien);
      const li = el('li', {
        className: `element-dnia ${aktywny ? 'aktywny' : ''}`,
        role: 'option',
        'aria-selected': aktywny ? 'true' : 'false',
        onClick: () => wybierzDzienZdjec(d.dzien)
      },
        el('div', { className: 'element-dnia-tekst' },
          el('span', { className: 'element-dnia-data' }, d.dzien),
          el('span', { className: 'element-dnia-rozmiar' }, formatBajty(d.bajty))
        ),
        el('span', { className: 'badge badge-zielony' }, `${formatLiczba(d.liczba)} zdjęć`)
      );

      listaDniEl.appendChild(li);
    });
  }

  async function wybierzDzienZdjec(dzien) {
    stan.zdjecia.wybranyDzien = dzien;
    renderujListeDniZdjec(stan.zdjecia.dni);

    const tytulDnia = document.getElementById('tytul-wybranego-dnia');
    const opisDnia = document.getElementById('opis-wybranego-dnia');
    const licznikDnia = document.getElementById('zdjecia-licznik-dnia');
    const akcjeDnia = document.getElementById('zdjecia-akcje-dnia');
    const siatka = document.getElementById('siatka-miniatur');

    if (tytulDnia) tytulDnia.textContent = `Dzień: ${dzien}`;
    if (opisDnia) opisDnia.textContent = 'Kliknij zdjęcie, aby otworzyć duży podgląd';
    if (akcjeDnia) akcjeDnia.removeAttribute('hidden');

    if (siatka) {
      wyczyscElement(siatka);
      siatka.appendChild(el('div', { className: 'stan-pusty-zdjecia' }, 'Ładowanie zdjęć z wybranego dnia...'));
    }

    const odp = await zapytanieApi(`${API_BASE}/zdjecia?dzien=${encodeURIComponent(dzien)}`);
    if (odp && odp.ok) {
      stan.zdjecia.pliki = odp.pliki || [];
      if (licznikDnia) licznikDnia.textContent = `${stan.zdjecia.pliki.length} zdjęć`;
      renderujSiatkeZdjec(stan.zdjecia.pliki, dzien);
    } else {
      if (siatka) {
        wyczyscElement(siatka);
        siatka.appendChild(el('div', { className: 'stan-pusty-zdjecia' }, 'Nie udało się pobrać zdjęć dla tego dnia.'));
      }
      pokazToast('Błąd pobierania zdjęć z wybranego dnia', 'blad');
    }
  }

  function renderujSiatkeZdjec(pliki, dzien) {
    const siatka = document.getElementById('siatka-miniatur');
    if (!siatka) return;

    wyczyscElement(siatka);

    if (pliki.length === 0) {
      siatka.appendChild(el('div', { className: 'stan-pusty-zdjecia' }, 'Brak zdjęć w tym katalogu.'));
      return;
    }

    pliki.forEach((p, idx) => {
      const sciezkaZdjecia = `${API_BASE}/zdjecia/${encodeURIComponent(dzien)}/${encodeURIComponent(p.nazwa)}`;

      const img = el('img', {
        src: sciezkaZdjecia,
        alt: `Zdjęcie bonu ${p.nazwa}`,
        loading: 'lazy'
      });

      const karta = el('div', {
        className: 'karta-miniatury',
        title: `${p.nazwa} (${formatBajty(p.bajty)})`,
        onClick: () => otworzLightbox(idx)
      },
        el('div', { className: 'miniatura-ramka' }, img),
        el('div', { className: 'miniatura-opis' },
          el('span', { className: 'miniatura-nazwa' }, p.nazwa),
          el('span', { className: 'miniatura-rozmiar' }, formatBajty(p.bajty))
        )
      );

      siatka.appendChild(karta);
    });
  }

  // Lightbox (duży podgląd ze strzałkami i klawiszem Delete)
  function otworzLightbox(indeks) {
    if (indeks < 0 || indeks >= stan.zdjecia.pliki.length) return;
    stan.zdjecia.aktywnyIndeks = indeks;
    aktualizujLightbox();
    otworzModal(document.getElementById('modal-podglad-zdjecia'));
  }

  function aktualizujLightbox() {
    const p = stan.zdjecia.pliki[stan.zdjecia.aktywnyIndeks];
    if (!p) return;

    const tytul = document.getElementById('lightbox-tytul');
    const meta = document.getElementById('lightbox-plik-meta');
    const licznik = document.getElementById('lightbox-licznik');
    const img = document.getElementById('lightbox-obraz');
    const sciezka = `${API_BASE}/zdjecia/${encodeURIComponent(stan.zdjecia.wybranyDzien)}/${encodeURIComponent(p.nazwa)}`;

    if (tytul) tytul.textContent = p.nazwa;
    if (meta) meta.textContent = `Dzień: ${stan.zdjecia.wybranyDzien} • Rozmiar: ${formatBajty(p.bajty)}`;
    if (licznik) licznik.textContent = `${stan.zdjecia.aktywnyIndeks + 1} z ${stan.zdjecia.pliki.length}`;
    if (img) {
      img.src = sciezka;
      img.alt = `Podgląd bonu: ${p.nazwa}`;
    }
  }

  function lightboxPoprzednie() {
    if (stan.zdjecia.pliki.length <= 1) return;
    stan.zdjecia.aktywnyIndeks = (stan.zdjecia.aktywnyIndeks - 1 + stan.zdjecia.pliki.length) % stan.zdjecia.pliki.length;
    aktualizujLightbox();
  }

  function lightboxNastepne() {
    if (stan.zdjecia.pliki.length <= 1) return;
    stan.zdjecia.aktywnyIndeks = (stan.zdjecia.aktywnyIndeks + 1) % stan.zdjecia.pliki.length;
    aktualizujLightbox();
  }

  function pokazModalUsunZdjecie() {
    const p = stan.zdjecia.pliki[stan.zdjecia.aktywnyIndeks];
    if (!p) return;
    stan.zdjecia.usuwanyPlik = p;

    const nazwaSpan = document.getElementById('usun-zdjecie-nazwa');
    if (nazwaSpan) nazwaSpan.textContent = p.nazwa;

    otworzModal(document.getElementById('modal-usun-zdjecie'));
  }

  async function zatwierdzUsunZdjecie() {
    const p = stan.zdjecia.usuwanyPlik;
    const dzien = stan.zdjecia.wybranyDzien;
    if (!p || !dzien) return;

    const btn = document.getElementById('btn-zatwierdz-usun-zdjecie');
    if (btn) btn.disabled = true;

    try {
      const odp = await zapytanieApi(`${API_BASE}/zdjecia/${encodeURIComponent(dzien)}/${encodeURIComponent(p.nazwa)}`, {
        method: 'DELETE'
      });

      if (odp && odp.ok) {
        zamknijModal(document.getElementById('modal-usun-zdjecie'));
        pokazToast(`Usunięto zdjęcie ${p.nazwa}`, 'sukces');

        // Usuń ze stanu lokalnego
        stan.zdjecia.pliki.splice(stan.zdjecia.aktywnyIndeks, 1);

        // Zaktualizuj siatkę
        renderujSiatkeZdjec(stan.zdjecia.pliki, dzien);

        // Zaktualizuj licznik dnia
        const licznikDnia = document.getElementById('zdjecia-licznik-dnia');
        if (licznikDnia) licznikDnia.textContent = `${stan.zdjecia.pliki.length} zdjęć`;

        if (stan.zdjecia.pliki.length === 0) {
          zamknijModal(document.getElementById('modal-podglad-zdjecia'));
          zaladujDniZdjec();
        } else {
          if (stan.zdjecia.aktywnyIndeks >= stan.zdjecia.pliki.length) {
            stan.zdjecia.aktywnyIndeks = stan.zdjecia.pliki.length - 1;
          }
          aktualizujLightbox();
        }
      } else {
        pokazToast('Nie udało się usunąć zdjęcia z serwera', 'blad');
      }
    } finally {
      if (btn) btn.disabled = false;
    }
  }

  // ---------- Sekcja 5: TESTERZY ----------
  async function zaladujTesterow() {
    const tbody = document.getElementById('tabela-testerzy-tbody');
    const licznikInfo = document.getElementById('testerzy-licznik-info');
    if (!tbody) return;

    wyczyscElement(tbody);
    tbody.appendChild(el('tr', {}, el('td', { colSpan: 4, className: 'komorka-pusta' }, 'Ładowanie listy testerów...')));

    const odp = await zapytanieApi(`${API_BASE}/testerzy`);
    if (odp && odp.ok) {
      stan.testerzy.pelnaLista = odp.testerzy || [];
      if (licznikInfo) {
        licznikInfo.textContent = `Łącznie testerów: ${formatLiczba(stan.testerzy.pelnaLista.length)}`;
      }
      filtrujIRenderujTesterow();
    } else {
      wyczyscElement(tbody);
      tbody.appendChild(el('tr', {}, el('td', { colSpan: 4, className: 'komorka-pusta' }, 'Nie udało się pobrać listy testerów.')));
      pokazToast('Błąd pobierania listy testerów', 'blad');
    }
  }

  function filtrujIRenderujTesterow() {
    const filtr = stan.testerzy.filtr.toLowerCase().trim();
    let lista = stan.testerzy.pelnaLista;

    if (filtr) {
      lista = lista.filter(t => (t.email || '').toLowerCase().includes(filtr));
    }

    renderujTabeleTesterow(lista);
  }

  function renderujTabeleTesterow(lista) {
    const tbody = document.getElementById('tabela-testerzy-tbody');
    if (!tbody) return;

    wyczyscElement(tbody);

    if (lista.length === 0) {
      const maFiltr = Boolean(stan.testerzy.filtr && stan.testerzy.filtr.trim());
      const komunikat = maFiltr ? 'Brak testerów spełniających kryteria.' : 'Brak zapisanych testerów';
      tbody.appendChild(el('tr', {}, el('td', { colSpan: 4, className: 'komorka-pusta' }, komunikat)));
      return;
    }

    lista.forEach(t => {
      // Pełny e-mail z przyciskiem szybkiego kopiowania
      const btnKopiujEmail = el('button', {
        type: 'button',
        className: 'btn-kopiuj',
        title: `Kopiuj adres: ${t.email}`,
        'aria-label': `Kopiuj adres e-mail ${t.email}`,
        onClick: () => skopiujDoSchowka(t.email, `Skopiowano adres: ${t.email}`)
      }, '⧉');

      const badgePlatforma = t.android
        ? el('span', { className: 'badge badge-zielony' }, 'Android')
        : el('span', { className: 'badge badge-szary' }, 'Inny');

      const btnUsun = el('button', {
        type: 'button',
        className: 'btn-tabela koral',
        onClick: () => pokazModalUsunTestera(t.email)
      }, 'Usuń');

      const tr = el('tr', {},
        el('td', {},
          el('span', { className: 'pogrubienie' }, t.email),
          btnKopiujEmail
        ),
        el('td', {}, badgePlatforma),
        el('td', {}, formatData(t.data)),
        el('td', { className: 'kol-akcje' }, btnUsun)
      );

      tbody.appendChild(tr);
    });
  }

  function pokazModalUsunTestera(email) {
    stan.testerzy.usuwanyEmail = email;
    const spanEmail = document.getElementById('usun-tester-email');
    if (spanEmail) spanEmail.textContent = email;

    otworzModal(document.getElementById('modal-usun-testera'));
  }

  async function zatwierdzUsunTestera() {
    const email = stan.testerzy.usuwanyEmail;
    if (!email) return;

    const btn = document.getElementById('btn-zatwierdz-usun-testera');
    if (btn) btn.disabled = true;

    try {
      const odp = await zapytanieApi(`${API_BASE}/testerzy`, {
        method: 'DELETE',
        body: { email }
      });

      if (odp && odp.ok) {
        zamknijModal(document.getElementById('modal-usun-testera'));
        pokazToast(`Usunięto testera ${email}`, 'sukces');
        stan.testerzy.pelnaLista = stan.testerzy.pelnaLista.filter(t => t.email !== email);
        const licznikInfo = document.getElementById('testerzy-licznik-info');
        if (licznikInfo) {
          licznikInfo.textContent = `Łącznie testerów: ${formatLiczba(stan.testerzy.pelnaLista.length)}`;
        }
        filtrujIRenderujTesterow();
      } else {
        pokazToast('Nie udało się usunąć testera z listy', 'blad');
      }
    } finally {
      if (btn) btn.disabled = false;
    }
  }

  // ---------- Sortowanie Kolumn Tabeli ----------
  function aktualizujNaglowkiSortowania(idTabeli, aktywnaKolumna, rosnaco) {
    const tabela = document.getElementById(idTabeli);
    if (!tabela) return;

    const ths = tabela.querySelectorAll('th[data-sort]');
    ths.forEach(th => {
      const kol = th.getAttribute('data-sort');
      const znacznik = th.querySelector('.znacznik-sortowania');
      if (kol === aktywnaKolumna) {
        th.classList.add('aktywny-sort');
        if (znacznik) znacznik.textContent = rosnaco ? '▲' : '▼';
      } else {
        th.classList.remove('aktywny-sort');
        if (znacznik) znacznik.textContent = '↕';
      }
    });
  }

  // ---------- Obsługa Skrótów Klawiszowych ----------
  function obsluzSkrotyKlawiszowe(e) {
    const aktywnyTag = (document.activeElement && document.activeElement.tagName) || '';
    const czyWPoluTekstowym = ['INPUT', 'TEXTAREA', 'SELECT'].includes(aktywnyTag);

    // Klawisz Escape: zawsze zamyka modal lub lightbox
    if (e.key === 'Escape') {
      if (stan.otwartyModal) {
        e.preventDefault();
        zamknijModal(stan.otwartyModal);
        return;
      }
      if (czyWPoluTekstowym) {
        document.activeElement.blur();
        return;
      }
    }

    // Tabulacja wewnątrz otwartego modalu (pułapka fokusu)
    if (e.key === 'Tab' && stan.otwartyModal) {
      obsluzTabWModalu(e);
      return;
    }

    // Jeśli lightbox jest otwarty, obsłuż strzałki i delete
    const modalLightbox = document.getElementById('modal-podglad-zdjecia');
    if (modalLightbox && !modalLightbox.hasAttribute('hidden')) {
      if (e.key === 'ArrowLeft') {
        e.preventDefault();
        lightboxPoprzednie();
        return;
      }
      if (e.key === 'ArrowRight') {
        e.preventDefault();
        lightboxNastepne();
        return;
      }
      if (e.key === 'Delete') {
        e.preventDefault();
        pokazModalUsunZdjecie();
        return;
      }
    }

    // Jeśli użytkownik pisze w polu tekstowym, nie przechwytuj skrótów nawigacji
    if (czyWPoluTekstowym) return;

    // Skrót '/': szybki fokus na wyszukiwarkę
    if (e.key === '/') {
      e.preventDefault();
      if (stan.aktywnaSekcja === 'uzytkownicy') {
        const inp = document.getElementById('uzytkownicy-szukaj');
        if (inp) inp.focus();
      } else if (stan.aktywnaSekcja === 'testerzy') {
        const inp = document.getElementById('testerzy-szukaj');
        if (inp) inp.focus();
      } else {
        window.location.hash = '#uzytkownicy';
        setTimeout(() => {
          const inp = document.getElementById('uzytkownicy-szukaj');
          if (inp) inp.focus();
        }, 50);
      }
      return;
    }

    // Skrót '?': pomoc skrótów
    if (e.key === '?' || (e.key === '/' && e.shiftKey)) {
      e.preventDefault();
      otworzModal(document.getElementById('modal-skroty'));
      return;
    }

    // Obsługa akordów 'g' + litera
    if (e.key === 'g' || e.key === 'G') {
      stan.akordG = true;
      clearTimeout(stan.timerAkorduG);
      stan.timerAkorduG = setTimeout(() => {
        stan.akordG = false;
      }, 1000);
      return;
    }

    if (stan.akordG) {
      stan.akordG = false;
      clearTimeout(stan.timerAkorduG);

      const k = e.key.toLowerCase();
      if (k === 'p') {
        e.preventDefault();
        window.location.hash = '#pulpit';
      } else if (k === 'u') {
        e.preventDefault();
        window.location.hash = '#uzytkownicy';
      } else if (k === 's') {
        e.preventDefault();
        window.location.hash = '#sieci';
      } else if (k === 'z') {
        e.preventDefault();
        window.location.hash = '#zdjecia';
      } else if (k === 't') {
        e.preventDefault();
        window.location.hash = '#testerzy';
      }
    }
  }

  // ---------- Inicjalizacja Zdarzeń Interfejsu ----------
  function zainicjujZdarzenia() {
    // 1. Logowanie
    const formLogowanie = document.getElementById('form-logowanie');
    if (formLogowanie) {
      formLogowanie.addEventListener('submit', (e) => {
        e.preventDefault();
        const inp = document.getElementById('haslo-admina');
        if (inp) zaloguj(inp.value);
      });
    }

    // 2. Wylogowanie
    const btnWyloguj = document.getElementById('btn-wyloguj');
    if (btnWyloguj) {
      btnWyloguj.addEventListener('click', () => wyloguj());
    }

    // 3. Skróty klawiszowe przycisk '?'
    const btnSkroty = document.getElementById('btn-otworz-skroty');
    if (btnSkroty) {
      btnSkroty.addEventListener('click', () => {
        otworzModal(document.getElementById('modal-skroty'));
      });
    }

    // 4. Odświeżanie pulpitu
    const btnOdswiezPulpit = document.getElementById('btn-odswiez-pulpit');
    if (btnOdswiezPulpit) {
      btnOdswiezPulpit.addEventListener('click', () => zaladujPulpit());
    }

    // 5. Wyszukiwanie użytkowników z debouncingiem (350 ms)
    const inpSzukajUzytkownicy = document.getElementById('uzytkownicy-szukaj');
    const btnWyczyscSzukaj = document.getElementById('btn-wyczysc-szukaj-uzytkownicy');
    if (inpSzukajUzytkownicy) {
      inpSzukajUzytkownicy.addEventListener('input', () => {
        const val = inpSzukajUzytkownicy.value;
        if (btnWyczyscSzukaj) {
          if (val) btnWyczyscSzukaj.removeAttribute('hidden');
          else btnWyczyscSzukaj.setAttribute('hidden', '');
        }
        clearTimeout(stan.uzytkownicy.timerDebounce);
        stan.uzytkownicy.timerDebounce = setTimeout(() => {
          stan.uzytkownicy.szukaj = val;
          stan.uzytkownicy.strona = 1;
          zaladujUzytkownikow();
        }, 350);
      });
    }

    if (btnWyczyscSzukaj) {
      btnWyczyscSzukaj.addEventListener('click', () => {
        if (inpSzukajUzytkownicy) {
          inpSzukajUzytkownicy.value = '';
          btnWyczyscSzukaj.setAttribute('hidden', '');
          stan.uzytkownicy.szukaj = '';
          stan.uzytkownicy.strona = 1;
          zaladujUzytkownikow();
          inpSzukajUzytkownicy.focus();
        }
      });
    }

    // 6. Sortowanie kolumn w użytkownikach
    const thsUzytkownicy = document.querySelectorAll('#tabela-uzytkownicy th[data-sort]');
    thsUzytkownicy.forEach(th => {
      th.addEventListener('click', () => {
        const kol = th.getAttribute('data-sort');
        if (stan.uzytkownicy.sortKolumna === kol) {
          stan.uzytkownicy.sortRosnaco = !stan.uzytkownicy.sortRosnaco;
        } else {
          stan.uzytkownicy.sortKolumna = kol;
          stan.uzytkownicy.sortRosnaco = true;
        }
        sortujIRenderujUzytkownikow();
      });
    });

    // 7. Paginacja użytkowników
    const btnPierwsza = document.getElementById('btn-uzytkownicy-pierwsza');
    const btnPoprzednia = document.getElementById('btn-uzytkownicy-poprzednia');
    const btnNastepna = document.getElementById('btn-uzytkownicy-nastepna');
    const btnOstatnia = document.getElementById('btn-uzytkownicy-ostatnia');

    if (btnPierwsza) btnPierwsza.addEventListener('click', () => { stan.uzytkownicy.strona = 1; zaladujUzytkownikow(); });
    if (btnPoprzednia) btnPoprzednia.addEventListener('click', () => { stan.uzytkownicy.strona = Math.max(1, stan.uzytkownicy.strona - 1); zaladujUzytkownikow(); });
    if (btnNastepna) btnNastepna.addEventListener('click', () => { stan.uzytkownicy.strona = Math.min(stan.uzytkownicy.stron, stan.uzytkownicy.strona + 1); zaladujUzytkownikow(); });
    if (btnOstatnia) btnOstatnia.addEventListener('click', () => { stan.uzytkownicy.strona = stan.uzytkownicy.stron; zaladujUzytkownikow(); });

    // 8. Potwierdzenie usuwania użytkownika wpisaniem "USUŃ"
    const inpPotwierdzUsun = document.getElementById('usun-potwierdzenie-kod');
    const btnZatwierdzUsunUzytkownika = document.getElementById('btn-zatwierdz-usun-uzytkownika');
    if (inpPotwierdzUsun && btnZatwierdzUsunUzytkownika) {
      inpPotwierdzUsun.addEventListener('input', () => {
        btnZatwierdzUsunUzytkownika.disabled = (inpPotwierdzUsun.value.trim() !== 'USUŃ');
      });
      btnZatwierdzUsunUzytkownika.addEventListener('click', () => zatwierdzUsunUzytkownika());
    }

    // 9. Sieci: przycisk dodawania nowej
    const btnDodajSiec = document.getElementById('btn-dodaj-siec');
    if (btnDodajSiec) {
      btnDodajSiec.addEventListener('click', () => pokazModalDodajSiec());
    }

    // Formularz sieci: podgląd live i synchronizacja pickera koloru
    const formSiec = document.getElementById('form-siec');
    const inpSiecPicker = document.getElementById('siec-pole-kolor-picker');
    const inpSiecHex = document.getElementById('siec-pole-kolor-hex');
    const inpSiecLitera = document.getElementById('siec-pole-litera');
    const inpSiecNazwa = document.getElementById('siec-pole-nazwa');
    const inpSiecId = document.getElementById('siec-pole-id');

    if (inpSiecPicker && inpSiecHex) {
      inpSiecPicker.addEventListener('input', () => {
        inpSiecHex.value = inpSiecPicker.value.toUpperCase();
        aktualizujLivePodgladSieci();
      });
      inpSiecHex.addEventListener('input', () => {
        if (/^#[0-9a-fA-F]{6}$/.test(inpSiecHex.value)) {
          inpSiecPicker.value = inpSiecHex.value;
        }
        aktualizujLivePodgladSieci();
      });
    }

    if (inpSiecLitera) inpSiecLitera.addEventListener('input', () => aktualizujLivePodgladSieci());
    if (inpSiecNazwa) inpSiecNazwa.addEventListener('input', () => aktualizujLivePodgladSieci());
    if (inpSiecId) inpSiecId.addEventListener('input', () => aktualizujLivePodgladSieci());

    if (formSiec) {
      formSiec.addEventListener('submit', (e) => zapiszSiec(e));
    }

    // 10. Lightbox nawigacja
    const btnLightboxPoprz = document.getElementById('btn-lightbox-poprzednie');
    const btnLightboxNast = document.getElementById('btn-lightbox-nastepne');
    const btnLightboxUsun = document.getElementById('btn-lightbox-usun');
    const btnZatwierdzUsunZdjecie = document.getElementById('btn-zatwierdz-usun-zdjecie');

    if (btnLightboxPoprz) btnLightboxPoprz.addEventListener('click', () => lightboxPoprzednie());
    if (btnLightboxNast) btnLightboxNast.addEventListener('click', () => lightboxNastepne());
    if (btnLightboxUsun) btnLightboxUsun.addEventListener('click', () => pokazModalUsunZdjecie());
    if (btnZatwierdzUsunZdjecie) btnZatwierdzUsunZdjecie.addEventListener('click', () => zatwierdzUsunZdjecie());

    // 11. Testerzy: filtr i potwierdzenie usunięcia
    const inpTesterzySzukaj = document.getElementById('testerzy-szukaj');
    const btnWyczyscTesterzy = document.getElementById('btn-wyczysc-szukaj-testerzy');
    if (inpTesterzySzukaj) {
      inpTesterzySzukaj.addEventListener('input', () => {
        const val = inpTesterzySzukaj.value;
        if (btnWyczyscTesterzy) {
          if (val) btnWyczyscTesterzy.removeAttribute('hidden');
          else btnWyczyscTesterzy.setAttribute('hidden', '');
        }
        stan.testerzy.filtr = val;
        filtrujIRenderujTesterow();
      });
    }

    if (btnWyczyscTesterzy) {
      btnWyczyscTesterzy.addEventListener('click', () => {
        if (inpTesterzySzukaj) {
          inpTesterzySzukaj.value = '';
          btnWyczyscTesterzy.setAttribute('hidden', '');
          stan.testerzy.filtr = '';
          filtrujIRenderujTesterow();
          inpTesterzySzukaj.focus();
        }
      });
    }

    const btnZatwierdzUsunTestera = document.getElementById('btn-zatwierdz-usun-testera');
    if (btnZatwierdzUsunTestera) {
      btnZatwierdzUsunTestera.addEventListener('click', () => zatwierdzUsunTestera());
    }

    // 12. Przyciski zamykania modali (delegacja atrybutu data-zamknij-modal)
    document.addEventListener('click', (e) => {
      const target = e.target;
      if (target.closest('[data-zamknij-modal]')) {
        const modal = target.closest('.modal-tlo');
        if (modal) zamknijModal(modal);
      } else if (target.classList.contains('modal-tlo')) {
        // Kliknięcie w tło za oknem
        zamknijModal(target);
      }
    });

    // 13. Zmiana hasha w URL (wstecz / dalej w przeglądarce)
    window.addEventListener('hashchange', () => obsluzNawigacjeHash());

    // 14. Globalne skróty klawiszowe
    document.addEventListener('keydown', (e) => obsluzSkrotyKlawiszowe(e));

    // 15. Auto-odświeżanie przy powrocie na kartę
    document.addEventListener('visibilitychange', () => {
      if (document.visibilityState === 'visible' && stan.zalogowany && stan.aktywnaSekcja === 'pulpit') {
        const teraz = Date.now();
        const ostatnio = stan.ostatniaAktualizacjaPulpitu ? stan.ostatniaAktualizacjaPulpitu.getTime() : 0;
        if (teraz - ostatnio > CZAS_ODSWIEZANIA_PULPITU_MS) {
          zaladujPulpit();
        }
      }
    });
  }

  // ---------- Start aplikacji po załadowaniu drzewa DOM ----------
  window.addEventListener('DOMContentLoaded', () => {
    zainicjujZdarzenia();
    sprawdzSesjePoczatkowa();
  });
})();
