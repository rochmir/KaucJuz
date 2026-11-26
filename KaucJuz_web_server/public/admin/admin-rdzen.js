'use strict';
/**
 * KaucJuż – panel administratora: rdzeń (wspólne narzędzia).
 * Czysty JavaScript, zgodny z CSP (script-src 'self'). Dane z serwera wstawiamy
 * wyłącznie przez textContent / createElement – to są dane od użytkowników.
 * Wystawia globalny obiekt KJ używany przez pozostałe pliki panelu.
 */
(function () {
  const API_BASE = '/api/v1/admin';

  const KJ = {
    API_BASE,
    stan: { csrf: null, ja: null, zalogowany: false, aktywnaSekcja: null },
    sekcje: {},          // id -> definicja sekcji
    parametry: {},       // id -> jednorazowe parametry przejścia (np. filtry z pulpitu)
    naWylogowanie: null, // ustawiane w admin.js
    otwartyModal: null,
    poprzedniFokus: null
  };
  window.KJ = KJ;

  // ---------- Formatowanie ----------
  const fmtLiczby = new Intl.NumberFormat('pl-PL');
  const fmtWaluty = new Intl.NumberFormat('pl-PL', { minimumFractionDigits: 2, maximumFractionDigits: 2 });

  KJ.liczba = (n) => (typeof n === 'number' && !isNaN(n) ? fmtLiczby.format(n) : '0');
  KJ.zl = (gr) => (gr === null || gr === undefined ? '—' : typeof gr === 'number' && !isNaN(gr) ? fmtWaluty.format(gr / 100) + ' zł' : '—');
  KJ.zlZGrosze = KJ.zl;

  KJ.data = function (ts) {
    if (!ts) return '—';
    const d = new Date(ts);
    if (isNaN(d.getTime())) return '—';
    const p = (x) => String(x).padStart(2, '0');
    return `${p(d.getDate())}.${p(d.getMonth() + 1)}.${d.getFullYear()} ${p(d.getHours())}:${p(d.getMinutes())}`;
  };

  KJ.dzien = function (iso) {
    if (!iso || typeof iso !== 'string') return '—';
    const m = iso.match(/^(\d{4})-(\d{2})-(\d{2})/);
    return m ? `${m[3]}.${m[2]}.${m[1]}` : iso;
  };

  KJ.bajty = function (b) {
    if (typeof b !== 'number' || isNaN(b) || b <= 0) return '0 B';
    if (b >= 1073741824) return (b / 1073741824).toFixed(2).replace('.', ',') + ' GB';
    if (b >= 1048576) return (b / 1048576).toFixed(1).replace('.', ',') + ' MB';
    if (b >= 1024) return (b / 1024).toFixed(1).replace('.', ',') + ' kB';
    return b + ' B';
  };

  // ---------- Bezpieczne DOM ----------
  // Atrybuty: className, style (obiekt), onXxx (zdarzenia), dataset, reszta przez setAttribute.
  // Celowo brak obsługi innerHTML.
  KJ.el = function (tag, atrybuty, ...dzieci) {
    const e = document.createElement(tag);
    for (const [k, v] of Object.entries(atrybuty || {})) {
      if (v == null || v === false) continue;
      if (k === 'className') e.className = v;
      else if (k === 'style' && typeof v === 'object') Object.assign(e.style, v);
      else if (k === 'dataset') Object.assign(e.dataset, v);
      else if (k === 'htmlFor') e.setAttribute('for', v);
      else if (k === 'value') e.value = v;
      else if (k === 'checked') e.checked = !!v;
      else if (k === 'disabled') e.disabled = !!v;
      else if (k.startsWith('on') && typeof v === 'function') e.addEventListener(k.slice(2).toLowerCase(), v);
      else if (v === true) e.setAttribute(k, '');
      else e.setAttribute(k, String(v));
    }
    dodaj(e, dzieci);
    return e;
  };

  function dodaj(rodzic, dzieci) {
    for (const d of dzieci) {
      if (d == null || d === false) continue;
      if (Array.isArray(d)) dodaj(rodzic, d);
      else if (d instanceof Node) rodzic.appendChild(d);
      else rodzic.appendChild(document.createTextNode(String(d)));
    }
  }

  KJ.czysc = function (e) {
    while (e.firstChild) e.removeChild(e.firstChild);
    return e;
  };

  KJ.wstaw = function (e, ...dzieci) {
    KJ.czysc(e);
    dodaj(e, dzieci);
    return e;
  };

  KJ.badge = (tekst, kolor) => KJ.el('span', { className: 'badge badge-' + (kolor || 'szary') }, tekst);

  const RANGI = {
    owner: ['Właściciel', 'admin'],
    admin: ['Admin', 'niebieski'],
    user: ['Użytkownik', 'szary']
  };
  KJ.rangaBadge = function (ranga) {
    const r = RANGI[ranga] || RANGI.user;
    return KJ.badge(r[0], r[1]);
  };

  // ---------- Powiadomienia ----------
  KJ.toast = function (tresc, typ, czasMs) {
    const kontener = document.getElementById('kontener-toastow');
    if (!kontener) return;
    const toast = KJ.el('div', { className: 'toast toast-' + (typ || 'sukces'), role: 'alert' });
    const usun = () => { if (toast.parentNode) toast.parentNode.removeChild(toast); };
    toast.append(
      KJ.el('span', { className: 'toast-tekst' }, tresc),
      KJ.el('button', { type: 'button', className: 'toast-zamknij', 'aria-label': 'Zamknij powiadomienie', onClick: usun }, '✕')
    );
    kontener.appendChild(toast);
    setTimeout(usun, czasMs || (typ === 'blad' ? 6000 : 3500));
  };

  KJ.kopiuj = async function (tekst, komunikat) {
    try {
      await navigator.clipboard.writeText(tekst);
      KJ.toast(komunikat || 'Skopiowano do schowka', 'sukces', 2000);
    } catch {
      KJ.toast('Nie udało się skopiować do schowka', 'blad');
    }
  };

  // ---------- Klient API ----------
  KJ.qs = function (obj) {
    const p = new URLSearchParams();
    for (const [k, v] of Object.entries(obj || {})) {
      if (v === '' || v == null) continue;
      p.set(k, String(v));
    }
    const s = p.toString();
    return s ? '?' + s : '';
  };

  KJ.api = async function (sciezka, opcje) {
    opcje = opcje || {};
    const url = sciezka.startsWith('/') ? sciezka : `${API_BASE}/${sciezka}`;
    const metoda = (opcje.method || 'GET').toUpperCase();
    const naglowki = { Accept: 'application/json', ...(opcje.headers || {}) };
    if (metoda !== 'GET' && KJ.stan.csrf) naglowki['X-Admin-CSRF'] = KJ.stan.csrf;

    let cialo = opcje.body;
    if (cialo && typeof cialo === 'object' && !(cialo instanceof Blob) && !(cialo instanceof FormData)) {
      cialo = JSON.stringify(cialo);
      naglowki['Content-Type'] = 'application/json';
    }

    try {
      const odp = await fetch(url, { method: metoda, headers: naglowki, body: cialo, credentials: 'same-origin' });
      let dane = {};
      if ((odp.headers.get('content-type') || '').includes('application/json')) {
        try { dane = await odp.json(); } catch { dane = {}; }
      } else {
        dane = { ok: odp.ok };
      }
      dane._status = odp.status;
      if (odp.status === 401) {
        dane.ok = false;
        const auth = url.includes('/logowanie') || url.includes('/sesja');
        if (KJ.stan.zalogowany && !auth && KJ.naWylogowanie) {
          KJ.naWylogowanie('Sesja wygasła lub brak uprawnień. Zaloguj się ponownie.');
        }
      }
      return dane;
    } catch {
      return { ok: false, _status: 0, kod: 'BLAD_POLACZENIA', blad: 'Błąd połączenia z serwerem.' };
    }
  };

  // Czytelny komunikat błędu z odpowiedzi API.
  KJ.blad = function (odp, domyslny) {
    if (!odp) return domyslny || 'Wystąpił błąd.';
    if (odp._status === 0) return 'Brak połączenia z serwerem.';
    if (odp._status === 401) return 'Sesja wygasła. Zaloguj się ponownie.';
    if (odp._status === 403) return odp.blad || 'Brak uprawnień do tej operacji.';
    if (odp._status === 429) return odp.blad || 'Za dużo żądań. Spróbuj za chwilę.';
    return odp.blad || domyslny || 'Wystąpił błąd.';
  };

  // ---------- Modale ----------
  const FOKUSOWALNE = 'button:not([disabled]), [href], input:not([disabled]), select:not([disabled]), textarea:not([disabled]), [tabindex]:not([tabindex="-1"])';

  KJ.otworzModal = function (modal, pierwszyFokus) {
    if (!modal) return;
    KJ.poprzedniFokus = document.activeElement;
    KJ.otwartyModal = modal;
    modal.removeAttribute('hidden');
    const cel = pierwszyFokus || modal.querySelector(FOKUSOWALNE);
    if (cel) cel.focus();
  };

  KJ.zamknijModal = function (modal) {
    modal = modal || KJ.otwartyModal;
    if (!modal) return;
    modal.setAttribute('hidden', '');
    if (KJ.otwartyModal === modal) KJ.otwartyModal = null;
    const cb = modal._przyZamknieciu;
    modal._przyZamknieciu = null;
    if (cb) cb();
    if (KJ.poprzedniFokus && typeof KJ.poprzedniFokus.focus === 'function' && document.contains(KJ.poprzedniFokus)) {
      KJ.poprzedniFokus.focus();
    }
  };

  KJ.pulapkaTab = function (e) {
    if (!KJ.otwartyModal) return;
    const f = KJ.otwartyModal.querySelectorAll(FOKUSOWALNE);
    if (!f.length) return;
    const pierwszy = f[0];
    const ostatni = f[f.length - 1];
    if (e.shiftKey && document.activeElement === pierwszy) { e.preventDefault(); ostatni.focus(); }
    else if (!e.shiftKey && document.activeElement === ostatni) { e.preventDefault(); pierwszy.focus(); }
  };

  /**
   * Okno potwierdzenia. Zwraca Promise<boolean>.
   * opcje: { tytul, tekst, przycisk, slowo (wymaga wpisania słowa), ostrzezenie (false = zielony przycisk) }
   */
  KJ.potwierdz = function (opcje) {
    return new Promise((rozwiaz) => {
      const modal = document.getElementById('modal-potwierdz');
      const ok = document.getElementById('btn-potwierdz-ok');
      const slowoWrap = document.getElementById('modal-potwierdz-slowo-wrap');
      const slowoEt = document.getElementById('modal-potwierdz-slowo-etykieta');
      const slowoIn = document.getElementById('modal-potwierdz-slowo');
      document.getElementById('modal-potwierdz-tytul').textContent = opcje.tytul || 'Potwierdzenie';
      document.getElementById('modal-potwierdz-tekst').textContent = opcje.tekst || '';
      ok.textContent = opcje.przycisk || 'Potwierdź';
      ok.className = 'btn ' + (opcje.ostrzezenie === false ? 'btn-glowny' : 'btn-koral');

      let zakonczone = false;
      const zakoncz = (wynik) => {
        if (zakonczone) return;
        zakonczone = true;
        ok.onclick = null;
        slowoIn.oninput = null;
        rozwiaz(wynik);
      };

      if (opcje.slowo) {
        slowoWrap.hidden = false;
        slowoEt.textContent = `Aby potwierdzić, wpisz słowo ${opcje.slowo}:`;
        slowoIn.value = '';
        ok.disabled = true;
        slowoIn.oninput = () => { ok.disabled = slowoIn.value.trim().toUpperCase() !== opcje.slowo.toUpperCase(); };
      } else {
        slowoWrap.hidden = true;
        ok.disabled = false;
      }

      modal._przyZamknieciu = () => zakoncz(false);
      ok.onclick = () => { zakoncz(true); KJ.zamknijModal(modal); };
      KJ.otworzModal(modal, opcje.slowo ? slowoIn : null);
    });
  };

  // ---------- Rejestr sekcji i nawigacja ----------
  /** def: { id, tytul, sciezka, montuj(kontener), pokaz(parametry), ukryj() } */
  KJ.rejestruj = function (def) { KJ.sekcje[def.id] = def; };

  /** Przejście do sekcji z jednorazowymi parametrami (np. wstępnie ustawionymi filtrami). */
  KJ.przejdz = function (id, parametry) {
    KJ.parametry[id] = parametry || null;
    if (window.location.hash === '#' + id) {
      if (KJ.odswiezSekcje) KJ.odswiezSekcje();
    } else {
      window.location.hash = '#' + id;
    }
  };

  KJ.pobierzParametry = function (id) {
    const p = KJ.parametry[id] || null;
    KJ.parametry[id] = null;
    return p;
  };

  // Prosty link-przycisk do pobrania pliku z API (ciasteczko sesji idzie z żądaniem).
  KJ.linkPobierania = function (href, tekst, klasa, nazwaPliku) {
    return KJ.el('a', { href, className: klasa || 'btn btn-kontur btn-maly', download: nazwaPliku || '' }, tekst);
  };
})();
