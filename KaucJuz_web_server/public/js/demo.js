'use strict';
// KaucJuż – interaktywne demo aplikacji (wersja poglądowa). Czysty JS, stan w pamięci (+ opcjonalnie localStorage).

(function () {
  const root = document.getElementById('demo-skala');
  if (!root) return;

  const KLUCZ = 'kaucjuz-demo-v1';
  const SIECI = {
    biedronka: { nazwa: 'Biedronka', litera: 'B' },
    lidl: { nazwa: 'Lidl', litera: 'L' },
    kaufland: { nazwa: 'Kaufland', litera: 'K' },
    zabka: { nazwa: 'Żabka', litera: 'Ż' },
    auchan: { nazwa: 'Auchan', litera: 'A' },
  };
  const DZIEN = 86400000;

  // ---------- daty ----------
  const dzis = () => { const d = new Date(); return new Date(d.getFullYear(), d.getMonth(), d.getDate()); };
  const iso = (d) => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
  const zIso = (s) => { const [r, m, d] = s.split('-').map(Number); return new Date(r, m - 1, d); };
  const plus = (dni) => iso(new Date(dzis().getTime() + dni * DZIEN));
  const pl = (s) => { const [r, m, d] = s.split('-'); return `${d}.${m}.${r}`; };
  const dniDo = (s) => Math.round((zIso(s) - dzis()) / DZIEN);
  const zl = (n) => n.toFixed(2).replace('.', ',') + ' zł';

  // ---------- dane przykładowe (daty względem dzisiaj, więc zawsze jest miks statusów) ----------
  function przyklad() {
    return [
      { id: 1, siec: 'biedronka', kwota: 6.0, termin: plus(3), uzyty: false },
      { id: 2, siec: 'lidl', kwota: 2.5, termin: plus(55), uzyty: false },
      { id: 3, siec: 'kaufland', kwota: 4.0, termin: plus(12), uzyty: false },
      { id: 4, siec: 'zabka', kwota: 1.5, termin: plus(-9), uzyty: false },
      { id: 5, siec: 'lidl', kwota: 3.0, termin: plus(20), uzyty: true },
      { id: 6, siec: 'biedronka', kwota: 5.5, termin: plus(6), uzyty: false },
      { id: 7, siec: 'kaufland', kwota: 2.0, termin: plus(-30), uzyty: false },
      { id: 8, siec: 'zabka', kwota: 4.5, termin: plus(34), uzyty: true },
    ];
  }

  function status(b) {
    if (b.uzyty) return 'uzyty';
    const d = dniDo(b.termin);
    if (d < 0) return 'stary';
    return d <= 7 ? 'konczy' : 'aktywny';
  }
  const BADGE = {
    aktywny: ['green', 'ic-ok', 'aktywny'],
    konczy: ['sun', 'ic-clock', 'kończy się'],
    stary: ['coral', 'ic-warn', 'przeterminowany'],
    uzyty: ['grey', 'ic-ok', 'wykorzystany'],
  };

  // ---------- stan ----------
  let stan;
  function nowyStan() {
    return { ekran: 'portfel', filtr: 'wszystkie', bonId: null, kod: 'kreskowy', bony: przyklad(), nastepnyId: 100 };
  }
  function wczytaj() {
    try {
      const raw = localStorage.getItem(KLUCZ);
      if (raw) {
        const d = JSON.parse(raw);
        if (d && Array.isArray(d.bony) && d.bony.every((b) => SIECI[b.siec] && typeof b.kwota === 'number' && /^\d{4}-\d{2}-\d{2}$/.test(b.termin))) {
          const s = nowyStan();
          s.bony = d.bony;
          s.nastepnyId = d.nastepnyId || 100;
          return s;
        }
      }
    } catch { /* brak localStorage – demo działa dalej */ }
    return nowyStan();
  }
  function zapisz() {
    try { localStorage.setItem(KLUCZ, JSON.stringify({ bony: stan.bony, nastepnyId: stan.nastepnyId })); } catch { /* ignorujemy */ }
  }

  // ---------- pomocnicze ----------
  const esc = (t) => String(t).replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
  const ik = (nazwa, rozm) => `<span class="i ${rozm || ''} ${nazwa}" aria-hidden="true"></span>`;
  const badge = (b) => { const [kolor, ikona, txt] = BADGE[status(b)]; return `<span class="badge ${kolor}">${ik(ikona, 's')}${txt}</span>`; };
  const av = (siec) => `<span class="av ${siec}" aria-hidden="true">${SIECI[siec].litera}</span>`;

  // poglądowe kody – deterministycznie z ziarna (jak w makietach)
  function rng(seed) { let s = seed >>> 0; return () => (s = (s * 1664525 + 1013904223) >>> 0) / 4294967296; }
  function kodKreskowy(seed) {
    const r = rng(seed), u = 3;
    const pas = (w, bialy) => `<span class="${bialy ? 'w' : ''}" style="width:${w}px"></span>`;
    const straz = () => pas(u, 0) + pas(u, 1) + pas(u, 0);
    let h = straz();
    for (let i = 0; i < 46; i++) {
      h += pas((1 + Math.floor(r() * 3)) * u / 1.6, i % 2 === 0);
      if (i === 22) h += pas(u, 1) + straz();
    }
    return `<div class="barcode">${h + straz()}</div>`;
  }
  function kodQR(seed) {
    const r = rng(seed), n = 25, px = 6;
    const szuk = (x, y, ox, oy) => {
      const dx = x - ox, dy = y - oy;
      if (dx < 0 || dy < 0 || dx > 6 || dy > 6) return null;
      if (dx === 0 || dy === 0 || dx === 6 || dy === 6) return true;
      return dx >= 2 && dx <= 4 && dy >= 2 && dy <= 4;
    };
    const sep = (x, y, ox, oy) => x >= ox - 1 && x <= ox + 7 && y >= oy - 1 && y <= oy + 7;
    let h = '';
    for (let y = 0; y < n; y++) {
      for (let x = 0; x < n; x++) {
        let v = szuk(x, y, 0, 0);
        if (v === null) v = szuk(x, y, n - 7, 0);
        if (v === null) v = szuk(x, y, 0, n - 7);
        if (v === null) {
          if (sep(x, y, 0, 0) || sep(x, y, n - 7, 0) || sep(x, y, 0, n - 7)) v = false;
          else if (y === 6) v = x % 2 === 0;
          else if (x === 6) v = y % 2 === 0;
          else v = r() > 0.5;
        }
        h += `<div style="height:${px}px" class="${v ? 'b' : ''}"></div>`;
      }
    }
    return `<div class="qr" style="grid-template-columns:repeat(${n},${px}px)">${h}</div>`;
  }
  function cyfry(seed) {
    const r = rng(seed * 7 + 3);
    let s = '59';
    for (let i = 0; i < 11; i++) s += Math.floor(r() * 10);
    return `${s[0]} ${s.slice(1, 7)} ${s.slice(7)}`;
  }

  // ---------- widoki ----------
  const pasekStatusu = '<div class="d-status" aria-hidden="true"><span>9:41</span><span>●●●● ▮</span></div>';

  function nav(aktywny) {
    const poz = (id, ikona, txt) => `<button type="button" data-akcja="nav" data-cel="${id}" class="${aktywny === id ? 'on' : ''}"${aktywny === id ? ' aria-current="page"' : ''}>${ik(ikona)}${txt}</button>`;
    return `<nav class="d-nav" aria-label="Nawigacja aplikacji">
      ${poz('portfel', 'ic-wallet', 'Bony')}
      ${poz('stat', 'ic-stats', 'Statystyki')}
      <button type="button" class="fab" data-akcja="dodaj" aria-label="Dodaj bon">${ik('ic-scan', 'l')}</button>
      ${poz('udostepnione', 'ic-share', 'Udostępnione')}
      ${poz('ustawienia', 'ic-gear', 'Ustawienia')}
    </nav>`;
  }

  function wstecz(tytul, prawa) {
    return `<div class="d-appbar">
      <button type="button" class="d-iconbtn" data-akcja="wstecz" aria-label="Wróć">${ik('ic-next', 'flip')}</button>
      <h3>${tytul}</h3>${prawa || '<span class="d-iconbtn" style="visibility:hidden"></span>'}
    </div>`;
  }

  function sumy() {
    const s = { wszystkie: 0, aktywne: 0, uzyte: 0, stare: 0 };
    for (const b of stan.bony) {
      s.wszystkie += b.kwota;
      const st = status(b);
      if (st === 'uzyty') s.uzyte += b.kwota;
      else if (st === 'stary') s.stare += b.kwota;
      else s.aktywne += b.kwota;
    }
    return s;
  }

  function widokPortfel() {
    const s = sumy();
    const [zl1, gr] = s.aktywne.toFixed(2).split('.');
    const siecie = [...new Set(stan.bony.map((b) => b.siec))];
    const aktywne = stan.bony.filter((b) => status(b) === 'aktywny' || status(b) === 'konczy').sort((a, b) => a.termin.localeCompare(b.termin));
    const reszta = stan.bony.filter((b) => !aktywne.includes(b)).sort((a, b) => a.termin.localeCompare(b.termin));
    const lista = [...aktywne, ...reszta].filter((b) => stan.filtr === 'wszystkie' || b.siec === stan.filtr);
    const pigulka = (id, txt) => `<button type="button" class="d-pill ${stan.filtr === id ? 'on' : ''}" data-akcja="filtr" data-id="${id}" aria-pressed="${stan.filtr === id}">${txt}</button>`;
    const wiersz = (b) => {
      const st = status(b), d = dniDo(b.termin);
      const opis = `${SIECI[b.siec].nazwa}, ${zl(b.kwota)}, ważny do ${pl(b.termin)}, ${BADGE[st][2]}`;
      return `<button type="button" class="d-bon ${st === 'stary' || st === 'uzyty' ? 'stary' : ''}" data-akcja="bon" data-id="${b.id}" aria-label="${esc(opis)}">
        ${av(b.siec)}
        <span class="info"><span class="nazwa">${SIECI[b.siec].nazwa}</span><span class="meta" style="display:block">do ${pl(b.termin)}${st === 'konczy' ? ` (za ${d} dn.)` : ''}</span></span>
        <span class="prawa"><span class="wartosc">${zl(b.kwota)}</span>${badge(b)}</span>
      </button>`;
    };
    return `${pasekStatusu}
      <div class="d-appbar"><picture><source media="(prefers-color-scheme: dark)" srcset="/img/logo_ciemne.svg?v=2"><img src="/img/logo.svg?v=2" alt="KaucJuż" width="76" height="36"></picture><span class="d-sp"></span>
        <span class="d-iconbtn" aria-hidden="true">${ik('ic-bell')}</span><span class="d-iconbtn" aria-hidden="true">${ik('ic-person')}</span></div>
      <div class="d-content" tabindex="-1">
        <div class="d-hero"><img class="znak" src="/img/petla.svg" alt="">
          <div class="et">Aktywne środki</div><div class="kw">${zl1},${gr} <small>zł</small></div>
          <div class="d-stats">
            <div class="d-stat"><div class="k">${ik('ic-wallet', 's')}Łącznie</div><b>${zl(s.wszystkie)}</b></div>
            <div class="d-stat"><div class="k">${ik('ic-pay', 's')}Wykorzyst.</div><b>${zl(s.uzyte)}</b></div>
            <div class="d-stat"><div class="k">${ik('ic-warn', 's')}Przeterm.</div><b>${zl(s.stare)}</b></div>
          </div></div>
        <div class="d-pills" role="group" aria-label="Filtr sieci">${pigulka('wszystkie', 'Wszystkie')}${siecie.map((k) => pigulka(k, SIECI[k].nazwa)).join('')}</div>
        <div class="d-sekcja"><b>Najbliższy termin ważności</b><span>data ↑</span></div>
        ${lista.length ? lista.map(wiersz).join('') : '<p class="d-pusto">Brak bonów. Dodaj pierwszy przyciskiem skanera.</p>'}
      </div>${nav('portfel')}`;
  }

  function widokBon() {
    const b = stan.bony.find((x) => x.id === stan.bonId);
    if (!b) { stan.ekran = 'portfel'; return widokPortfel(); }
    const st = status(b);
    const kreskowy = stan.kod === 'kreskowy';
    const nieAktywny = st === 'uzyty' || st === 'stary';
    return `${pasekStatusu}
      ${wstecz('Bon kaucyjny', `<button type="button" class="d-iconbtn" data-akcja="info" data-txt="Udostępnianie jest dostępne w aplikacji" aria-label="Udostępnij bon">${ik('ic-share')}</button><button type="button" class="d-iconbtn" data-akcja="ustawieniaBonu" aria-label="Ustawienia bonu" aria-haspopup="dialog">${ik('ic-gear')}</button>`)}
      <div class="d-content" tabindex="-1"${stan.arkusz ? ' inert' : ''}>
        <div class="d-glowa">${av(b.siec)}<div class="t"><b>${SIECI[b.siec].nazwa}</b><span>${ik('ic-event', 's')}ważny do ${pl(b.termin)}</span></div><div class="kwota">${zl(b.kwota)}</div></div>
        <div class="d-kod">
          <div class="d-toggle" role="group" aria-label="Rodzaj kodu">
            <button type="button" data-akcja="kod" data-id="kreskowy" class="${kreskowy ? 'on' : ''}" aria-pressed="${kreskowy}">Kod kreskowy</button>
            <button type="button" data-akcja="kod" data-id="qr" class="${kreskowy ? '' : 'on'}" aria-pressed="${!kreskowy}">Kod QR</button>
          </div>
          <div class="d-obszar ${b.uzyty ? 'uzyty' : ''}"><div class="kodwrap">${kreskowy ? kodKreskowy(b.id * 31 + 7) : kodQR(b.id * 17 + 5)}<div class="cyfry">${cyfry(b.id)}</div></div>
            <div class="nakladka">WYKORZYSTANY</div></div>
          <p class="poglad">kod poglądowy – nie zadziała przy kasie</p>
        </div>
        <div class="d-wiersze">
          <div class="r"><span>Status</span>${badge(b)}</div>
          <div class="r"><span>Data wydania</span><b>${pl(iso(new Date(zIso(b.termin).getTime() - 60 * DZIEN)))}</b></div>
          <div class="r"><span>Przypomnienie</span><b>3 dni przed końcem</b></div>
        </div>
        ${nieAktywny
          ? `<button type="button" class="d-btn" disabled>${ik('ic-ok')}<span class="tekst">${b.uzyty ? 'Bon wykorzystany' : 'Bon przeterminowany'}</span></button>`
          : `<div class="d-suwak"><div class="d-suwak-wypelnienie"></div><span class="d-suwak-tekst">Przesuń, aby oznaczyć jako wykorzystany</span><button type="button" class="d-suwak-galka" data-akcja="uzyj" aria-label="Przesuń w prawo, aby oznaczyć bon jako wykorzystany">${ik('ic-next')}</button></div>`}
        <button type="button" class="d-btn niebieski" data-akcja="info" data-txt="Udostępnianie jest dostępne w aplikacji">${ik('ic-share')}Udostępnij bon</button>
      </div>${stan.arkusz ? arkuszBonu(b) : ''}`;
  }

  // dolny arkusz ustawień bonu (wewnątrz ekranu telefonu)
  function arkuszBonu(b) {
    const wiersz = (akcja, ikona, txt, klasa, atr) => `<button type="button" class="d-ark-wiersz ${klasa || ''}" data-akcja="${akcja}"${atr || ''}>${ik(ikona)}<span class="et">${txt}</span></button>`;
    return `<div class="d-arkusz-wrap">
      <div class="d-arkusz-tlo" data-akcja="zamknijArkusz"></div>
      <div class="d-arkusz" role="dialog" aria-modal="true" aria-labelledby="d-ark-tyt">
        <span class="d-ark-uchwyt" aria-hidden="true"></span>
        <div class="d-ark-glowa"><h4 id="d-ark-tyt">Ustawienia bonu</h4><button type="button" class="d-ark-x" data-akcja="zamknijArkusz" aria-label="Zamknij">✕</button></div>
        ${b.uzyty
          ? wiersz('przywroc', 'ic-edit', 'Przywróć jako niewykorzystany')
          : `<button type="button" class="d-ark-wiersz" data-akcja="przywroc" disabled>${ik('ic-edit')}<span class="et">Przywróć jako niewykorzystany<small>Bon nie jest oznaczony jako wykorzystany</small></span></button>`}
        ${wiersz('info', 'ic-bell', 'Przypomnienie', '', ' data-txt="Dostępne w aplikacji"')}
        ${wiersz('info', 'ic-warn', 'Usuń bon', 'koral', ' data-txt="Dostępne w aplikacji"')}
      </div>
    </div>`;
  }

  function widokDodaj() {
    return `${pasekStatusu}${wstecz('Dodaj bon')}
      <div class="d-content" tabindex="-1">
        <div class="d-ramka" id="d-ramka"><div class="d-papier" aria-hidden="true"><i></i><i></i><i></i><i></i><i></i><i></i><i></i><i></i><i></i><i></i><i></i><i></i></div><div class="d-linia"></div></div>
        <p class="poglad" style="margin:0 0 4px">W aplikacji robisz tu zdjęcie. W demo to symulacja.</p>
        <button type="button" class="d-btn" id="d-skan" data-akcja="skan">${ik('ic-camera')}Symuluj skan</button>
      </div>`;
  }

  // ekran „myślenia” przy dodawaniu bonu: animacja ładowania KaucJuż (obiegająca ramka + napis; kontury liter z napis.svg)
  const LADOWANIE_SVG = '<svg class="d-ladow-svg" viewBox="0 0 128 60" aria-hidden="true" focusable="false" xmlns="http://www.w3.org/2000/svg"><g class="d-ladow-petla"><g><path class="d-ladow-trzon" pathLength="1" d="M60.16 5.67h55.17c4.667 0 7 2.333 7 7v34.66c0 4.667-2.333 7-7 7h-28.03"/><path class="d-ladow-grot" d="M0-5.67L10.5 0 0 5.67Z"/></g><g transform="rotate(180 64 30)"><path class="d-ladow-trzon" pathLength="1" d="M60.16 5.67h55.17c4.667 0 7 2.333 7 7v34.66c0 4.667-2.333 7-7 7h-28.03"/><path class="d-ladow-grot" d="M0-5.67L10.5 0 0 5.67Z"/></g></g>' +
    '<g class="d-ladow-kauc"><g transform="matrix(1 0 0 -1 24.0115 38.4805)"><use href="#d-gEC06683EA98C771F3C9192FBC5EA677E" x="0" y="0"/><use href="#d-g7A6C77E74782C1F533E57AFF4A4B2C2" x="14.968" y="0"/><use href="#d-gB907019C489CDEE25A374784F4FECE90" x="25.932" y="0"/><use href="#d-g8BD06510BAF7C28536EF863EC3D58E30" x="38.095" y="0"/></g></g><g class="d-ladow-juz"><g transform="matrix(1 0 0 -1 72.7545 38.4805)"><use href="#d-gCF6A3367806886A926B53B6AAD7A0AD5" x="0" y="0"/><use href="#d-gB907019C489CDEE25A374784F4FECE90" x="8.896" y="0"/><use href="#d-gAA5338D7B81E44ACF87F66E9161B76BE" x="21.059" y="0"/></g></g><defs><symbol id="d-gEC06683EA98C771F3C9192FBC5EA677E" overflow="visible"><path d="M 0 0m 4.972 9.372h 0.649q 0.814 0 1.177 0.506l 4.037 5.401q 0.286 0.385 0.627 0.5335q 0.341 0.1485 0.836 0.1485h 2.86l -5.082 -6.545q -0.495 -0.638 -1.023 -0.913q 0.385 -0.154 0.693 -0.4015q 0.308 -0.2475 0.594 -0.6545l 5.214 -7.447h -2.937q -0.286 0 -0.4895 0.044q -0.2035 0.044 -0.3575 0.121q -0.154 0.077 -0.264 0.1925q -0.11 0.1155 -0.209 0.2695l -4.103 5.742q -0.209 0.297 -0.495 0.4235q -0.286 0.1265 -0.803 0.1265h -0.924v -6.919h -3.3v 15.961h 3.3v -6.589Z "/></symbol><symbol id="d-g7A6C77E74782C1F533E57AFF4A4B2C2" overflow="visible"><path d="M 0 0m 7.183 4.741q -1.111 -0.055 -1.848 -0.1925q -0.737 -0.1375 -1.1715 -0.3575q -0.4345 -0.22 -0.616 -0.5005q -0.1815 -0.2805 -0.1815 -0.6105q 0 -0.66 0.3685 -0.935q 0.3685 -0.275 1.0285 -0.275q 0.759 0 1.3145 0.2695q 0.5555 0.2695 1.1055 0.8415v 1.76Z m -6.182 5.027q 1.001 0.902 2.211 1.3475q 1.21 0.4455 2.618 0.4455q 1.012 0 1.8095 -0.33q 0.7975 -0.33 1.353 -0.9185q 0.5555 -0.5885 0.8525 -1.4025q 0.297 -0.814 0.297 -1.782v -7.128h -1.386q -0.429 0 -0.6545 0.121q -0.2255 0.121 -0.3685 0.506l -0.242 0.726q -0.429 -0.374 -0.8305 -0.66q -0.4015 -0.286 -0.8305 -0.4785q -0.429 -0.1925 -0.9185 -0.2915q -0.4895 -0.099 -1.0945 -0.099q -0.748 0 -1.364 0.198q -0.616 0.198 -1.0615 0.5885q -0.4455 0.3905 -0.6875 0.9735q -0.242 0.583 -0.242 1.342q 0 0.627 0.319 1.254q 0.319 0.627 1.0945 1.1385q 0.7755 0.5115 2.068 0.847q 1.2925 0.3355 3.2395 0.3795v 0.583q 0 1.067 -0.451 1.5675q -0.451 0.5005 -1.298 0.5005q -0.627 0 -1.045 -0.1485q -0.418 -0.1485 -0.7315 -0.319q -0.3135 -0.1705 -0.5885 -0.319q -0.275 -0.1485 -0.638 -0.1485q -0.319 0 -0.5335 0.1595q -0.2145 0.1595 -0.3575 0.3795l -0.539 0.968Z "/></symbol><symbol id="d-gB907019C489CDEE25A374784F4FECE90" overflow="visible"><path d="M 0 0m 11.209 11.341v -11.341h -1.87q -0.583 0 -0.748 0.528l -0.198 0.792q -0.341 -0.33 -0.704 -0.605q -0.363 -0.275 -0.7755 -0.473q -0.4125 -0.198 -0.891 -0.308q -0.4785 -0.11 -1.0395 -0.11q -0.924 0 -1.6445 0.319q -0.7205 0.319 -1.2045 0.891q -0.484 0.572 -0.737 1.364q -0.253 0.792 -0.253 1.738v 7.205h 3.036v -7.205q 0 -0.946 0.4345 -1.4685q 0.4345 -0.5225 1.2925 -0.5225q 0.638 0 1.199 0.2805q 0.561 0.2805 1.067 0.7645v 8.151h 3.036Z "/></symbol><symbol id="d-g8BD06510BAF7C28536EF863EC3D58E30" overflow="visible"><path d="M 0 0m 9.482 8.811q -0.132 -0.176 -0.264 -0.2695q -0.132 -0.0935 -0.374 -0.0935q -0.22 0 -0.4235 0.1265q -0.2035 0.1265 -0.4675 0.275q -0.264 0.1485 -0.627 0.275q -0.363 0.1265 -0.902 0.1265q -0.682 0 -1.1825 -0.2475q -0.5005 -0.2475 -0.8305 -0.7095q -0.33 -0.462 -0.4895 -1.122q -0.1595 -0.66 -0.1595 -1.485q 0 -1.738 0.6985 -2.662q 0.6985 -0.924 1.9085 -0.924q 0.418 0 0.7205 0.0715q 0.3025 0.0715 0.528 0.1815q 0.2255 0.11 0.3905 0.242q 0.165 0.132 0.3135 0.242q 0.1485 0.11 0.297 0.1815q 0.1485 0.0715 0.3355 0.0715q 0.352 0 0.55 -0.264l 0.869 -1.1q -0.484 -0.561 -1.034 -0.9295q -0.55 -0.3685 -1.1385 -0.583q -0.5885 -0.2145 -1.1935 -0.297q -0.605 -0.0825 -1.199 -0.0825q -1.045 0 -1.98 0.3905q -0.935 0.3905 -1.639 1.1385q -0.704 0.748 -1.1165 1.837q -0.4125 1.089 -0.4125 2.486q 0 1.243 0.363 2.31q 0.363 1.067 1.067 1.848q 0.704 0.781 1.7435 1.2265q 1.0395 0.4455 2.4035 0.4455q 1.298 0 2.277 -0.418q 0.979 -0.418 1.76 -1.21l -0.792 -1.078Z "/></symbol><symbol id="d-gCF6A3367806886A926B53B6AAD7A0AD5" overflow="visible"><path d="M 0 0m 7.986 5.72q 0 -1.342 -0.33 -2.4255q -0.33 -1.0835 -0.9955 -1.859q -0.6655 -0.7755 -1.6665 -1.1935q -1.001 -0.418 -2.332 -0.418q -0.605 0 -1.1935 0.0715q -0.5885 0.0715 -1.2375 0.2255q 0.044 0.484 0.088 0.968q 0.044 0.484 0.088 0.968q 0.033 0.264 0.209 0.4235q 0.176 0.1595 0.506 0.1595q 0.187 0 0.4785 -0.066q 0.2915 -0.066 0.7205 -0.066q 0.594 0 1.034 0.165q 0.44 0.165 0.737 0.539q 0.297 0.374 0.4455 0.9735q 0.1485 0.5995 0.1485 1.4575v 10.318h 3.3v -10.241Z "/></symbol><symbol id="d-gAA5338D7B81E44ACF87F66E9161B76BE" overflow="visible"><path d="M 0 0m 9.537 10.109q 0 -0.319 -0.11 -0.6215q -0.11 -0.3025 -0.286 -0.4895l -5.093 -6.71h 5.346v -2.288h -8.855v 1.254q 0 0.187 0.1045 0.473q 0.1045 0.286 0.2915 0.539l 5.137 6.787h -5.214v 2.288h 8.679v -1.232Z m -2.299 4.477q 0 -0.374 -0.154 -0.7095q -0.154 -0.3355 -0.4125 -0.583q -0.2585 -0.2475 -0.605 -0.396q -0.3465 -0.1485 -0.7425 -0.1485q -0.374 0 -0.7095 0.1485q -0.3355 0.1485 -0.5885 0.396q -0.253 0.2475 -0.4015 0.583q -0.1485 0.3355 -0.1485 0.7095q 0 0.385 0.1485 0.7205q 0.1485 0.3355 0.4015 0.5885q 0.253 0.253 0.5885 0.4015q 0.3355 0.1485 0.7095 0.1485q 0.396 0 0.7425 -0.1485q 0.3465 -0.1485 0.605 -0.4015q 0.2585 -0.253 0.4125 -0.5885q 0.154 -0.3355 0.154 -0.7205Z "/></symbol></defs></svg>';

  function widokLadowanie() {
    return `${pasekStatusu}${wstecz('Dodaj bon')}
      <div class="d-content d-ladow" tabindex="-1" role="status" aria-live="polite">
        <div class="d-ladow-scena">${LADOWANIE_SVG}</div>
        <p class="d-ladow-opis">Odczytuję bon…</p>
      </div>`;
  }

  function widokForm() {
    const f = stan.form;
    return `${pasekStatusu}${wstecz('Sprawdź dane')}
      <div class="d-content" tabindex="-1">
        <div class="d-skanowano">${ik('ic-ok')}<div>Odczytano ze zdjęcia <span>– sprawdź, czy się zgadza</span></div></div>
        <form id="d-form" novalidate>
          <label class="d-pole"><span class="et">Sieć</span><select id="d-siec">${Object.keys(SIECI).map((k) => `<option value="${k}" ${k === f.siec ? 'selected' : ''}>${SIECI[k].nazwa}</option>`).join('')}</select></label>
          <label class="d-pole"><span class="et">Kwota (zł)</span><input id="d-kwota" type="text" inputmode="decimal" value="${esc(f.kwota)}" autocomplete="off"></label>
          <label class="d-pole uwaga"><span class="et">Termin ważności <span>sprawdź</span></span><input id="d-termin" type="date" value="${esc(f.termin)}"></label>
          <p id="d-blad" class="poglad" style="color:var(--koral-tekst);min-height:16px" role="alert"></p>
          <button type="submit" class="d-btn">${ik('ic-ok')}Zapisz bon</button>        </form>
      </div>`;
  }

  function widokStat() {
    const s = sumy();
    const pasek = (txt, kwota, klasa) => `<div class="d-slupek ${klasa}"><div class="g"><span>${txt}</span><span>${zl(kwota)}</span></div><div class="tor"><i style="width:${s.wszystkie ? Math.round((kwota / s.wszystkie) * 100) : 0}%"></i></div></div>`;
    const wg = {};
    stan.bony.forEach((b) => { wg[b.siec] = (wg[b.siec] || 0) + b.kwota; });
    return `${pasekStatusu}<div class="d-appbar"><h3>Statystyki</h3></div>
      <div class="d-content" tabindex="-1">
        <div class="d-sekcja"><b>Kwoty według statusu</b></div>
        <div class="d-slupki">${pasek('Wszystkie', s.wszystkie, '')}${pasek('Aktywne', s.aktywne, '')}${pasek('Wykorzystane', s.uzyte, 'blue')}${pasek('Przeterminowane', s.stare, 'coral')}</div>
        <div class="d-sekcja" style="margin-top:16px"><b>Według sieci</b></div>
        <div class="d-slupki">${Object.keys(wg).map((k) => pasek(SIECI[k].nazwa, wg[k], 'sun')).join('')}</div>
      </div>${nav('stat')}`;
  }

  function widokInfo(tytul) {
    return `${pasekStatusu}<div class="d-appbar"><h3>${tytul}</h3></div>
      <div class="d-content" tabindex="-1"><div class="d-info">Ta część jest dostępna w aplikacji.</div></div>${nav(stan.ekran)}`;
  }

  // ---------- render ----------
  const WIDOKI = { portfel: widokPortfel, bon: widokBon, dodaj: widokDodaj, form: widokForm, ladowanie: widokLadowanie, stat: widokStat,
    udostepnione: () => widokInfo('Udostępnione'), ustawienia: () => widokInfo('Ustawienia') };

  root.innerHTML = '<div class="phone" role="group" aria-label="Demo aplikacji KaucJuż (wersja poglądowa)"><div class="screen"><div id="d-ekran" style="display:flex;flex-direction:column;flex:1;min-height:0"></div><div class="d-toast" id="d-toast" role="status" aria-live="polite"></div></div></div>';
  const ekran = root.querySelector('#d-ekran');
  const toast = root.querySelector('#d-toast');
  const telefon = root.querySelector('.phone');
  let timerToast = 0;

  // ---------- suwak „przesuń, aby oznaczyć jako wykorzystany” ----------
  const PROG_SUWAKA = 0.85;       // od tylu (0–1) puszczenie zatwierdza
  const MARGINES = 8;             // 2 × 4 px odstępu gałki od krawędzi toru
  let suw = null;   // { tor, galka, wyp, tekst, max, px, prog, skala, pid, x0, px0, przekroczony, ruszono, gotowe, timer }
  function wibruj(w) { try { if (typeof navigator.vibrate === 'function') navigator.vibrate(w); } catch { /* iOS i inne – ignorujemy */ } }
  function suwakDla(galka) {
    if (suw && suw.galka === galka) return suw;
    const tor = galka.closest('.d-suwak');
    suw = { tor, galka, wyp: tor.querySelector('.d-suwak-wypelnienie'), tekst: tor.querySelector('.d-suwak-tekst'), max: 0, px: 0, prog: 0, skala: 1, pid: null, x0: 0, px0: 0, przekroczony: false, ruszono: false, gotowe: false, timer: 0 };
    return suw;
  }
  function ustawSuwak(s, px, ms) {
    s.px = Math.max(0, Math.min(s.max, px));
    s.prog = s.max > 0 ? s.px / s.max : 0;
    s.tor.style.setProperty('--suw-t', ms + 'ms');
    s.galka.style.transform = `translateX(${s.px}px)`;
    s.wyp.style.width = `${s.px + s.galka.offsetWidth + MARGINES}px`;
    s.tekst.style.opacity = String(Math.max(0, 1 - s.prog * 1.5));
  }
  function przygotujSuwak(s) {
    s.max = Math.max(0, s.tor.clientWidth - s.galka.offsetWidth - MARGINES);
    const w = s.tor.offsetWidth;
    s.skala = (w && s.tor.getBoundingClientRect().width / w) || 1;   // telefon na desktopie bywa skalowany transformem
    s.tor.classList.add('aktywny');
    clearTimeout(s.timer);
  }
  function cofnijSuwak(s, ms) {   // powrót do 0 z animacją, potem przywrócenie stanu spoczynku
    s.pid = null;
    ustawSuwak(s, 0, ms);
    clearTimeout(s.timer);
    s.timer = setTimeout(() => { s.tor.classList.remove('aktywny', 'ciagnie'); if (suw === s) suw = null; }, ms + 20);
  }
  function anulujSuwak() {   // bez zatwierdzania: koniec przeciągania i natychmiastowy reset
    if (!suw) return;
    const s = suw;
    suw = null;
    clearTimeout(s.timer);
    if (s.pid != null) { try { s.galka.releasePointerCapture(s.pid); } catch { /* ignorujemy */ } }
    s.tor.classList.remove('aktywny', 'ciagnie', 'sukces');
    s.tor.style.removeProperty('--suw-t');
    s.galka.style.transform = '';
    s.wyp.style.width = '';
    s.tekst.style.opacity = '';
    const ikona = s.galka.firstElementChild;
    if (ikona) ikona.classList.replace('ic-ok', 'ic-next');
  }
  function zatwierdzSuwak(s) {
    if (s.gotowe) return;
    s.gotowe = true;
    s.pid = null;
    s.tor.classList.remove('ciagnie');
    ustawSuwak(s, s.max, 150);
    s.tor.classList.add('sukces');
    const ikona = s.galka.firstElementChild;
    if (ikona) ikona.classList.replace('ic-next', 'ic-ok');
    wibruj([30, 40, 60]);
    clearTimeout(s.timer);
    s.timer = setTimeout(() => {
      const b = stan.bony.find((x) => x.id === stan.bonId);
      if (suw === s && b && stan.ekran === 'bon') {
        b.uzyty = true; zapisz(); rysuj(false, true); pokazToast('Oznaczono jako wykorzystany');
        // po 0,5 s bez aktywności wracamy do listy, z której wybrano bon
        timerPowrotu = setTimeout(() => {
          timerPowrotu = 0;
          if (stan.ekran !== 'bon' || stan.arkusz) return;
          idz('portfel');
          const c = ekran.querySelector('.d-content');
          if (c) c.scrollTop = scrollPortfela;
        }, 1000);
      } else anulujSuwak();
    }, 300);
  }
  function koniecPrzeciagania(s) {
    if (s.pid == null) return;
    try { s.galka.releasePointerCapture(s.pid); } catch { /* ignorujemy */ }
    s.pid = null;
    s.tor.classList.remove('ciagnie');
    if (s.prog >= PROG_SUWAKA) zatwierdzSuwak(s); else cofnijSuwak(s, 250);
  }
  function krokSuwaka(s, prog) {
    prog = Math.max(0, Math.min(1, prog));
    ustawSuwak(s, prog * s.max, 150);
    if (prog >= 1) zatwierdzSuwak(s);
  }

  function rysuj(fokus, zachowajScroll) {
    anulujSuwak();
    const stary = ekran.querySelector('.d-content');
    const pos = stary && zachowajScroll ? stary.scrollTop : 0;
    ekran.innerHTML = WIDOKI[stan.ekran]();
    const nowy = ekran.querySelector('.d-content');
    if (nowy) { nowy.scrollTop = pos; if (fokus) nowy.focus({ preventScroll: true }); }
  }
  let timerSkan = 0;
  function anulujSkan() { clearTimeout(timerSkan); timerSkan = 0; }
  let timerPowrotu = 0, scrollPortfela = 0;
  function anulujPowrot() { clearTimeout(timerPowrotu); timerPowrotu = 0; }
  // automatyczny powrót przerywa tylko świadoma akcja na bonie (przycisk lub klawisz), nie przypadkowy dotyk czy przewinięcie
  telefon.addEventListener('click', (e) => { if (e.target.closest('[data-akcja]')) anulujPowrot(); }, true);
  telefon.addEventListener('keydown', anulujPowrot, true);
  function idz(cel) {
    anulujPowrot();
    if (stan.ekran === 'portfel' && cel === 'bon') { const c = ekran.querySelector('.d-content'); scrollPortfela = c ? c.scrollTop : 0; }
    anulujSkan(); stan.arkusz = false; stan.ekran = cel; rysuj(true); }
  function pokazToast(txt) {
    toast.textContent = txt;
    toast.classList.add('pokaz');
    clearTimeout(timerToast);
    timerToast = setTimeout(() => toast.classList.remove('pokaz'), 2400);
  }

  // przykładowe dane do formularza "odczytanych" ze zdjęcia
  function odczytane() {
    const klucze = Object.keys(SIECI), kw = [1.5, 2, 2.5, 3, 3.5, 4.5];
    return { siec: klucze[Math.floor(Math.random() * klucze.length)], kwota: zl(kw[Math.floor(Math.random() * kw.length)]).replace(' zł', ''), termin: plus(25 + Math.floor(Math.random() * 20)) };
  }

  // ---------- zdarzenia ----------
  telefon.addEventListener('click', (e) => {
    const el = e.target.closest('[data-akcja]');
    if (!el) return;
    const a = el.dataset.akcja;
    if (a === 'nav') {
      const cel = el.dataset.cel;
      if (cel === 'udostepnione' || cel === 'ustawienia') { idz(cel); pokazToast('Dostępne w aplikacji'); } else idz(cel);
    } else if (a === 'dodaj') idz('dodaj');
    else if (a === 'wstecz') idz(stan.ekran === 'form' || stan.ekran === 'ladowanie' ? 'dodaj' : 'portfel');
    else if (a === 'filtr') { stan.filtr = el.dataset.id; rysuj(false, true); }
    else if (a === 'bon') { stan.bonId = Number(el.dataset.id); stan.kod = 'kreskowy'; idz('bon'); }
    else if (a === 'kod') { stan.kod = el.dataset.id; rysuj(false, true); }
    else if (a === 'uzyj') {   // samo kliknięcie nie oznacza bonu – tylko podpowiedź (chyba że to koniec przeciągnięcia)
      if (suw && suw.ruszono) { suw.ruszono = false; return; }
      const tor = el.closest('.d-suwak');
      if (tor && !(suw && (suw.gotowe || suw.prog > 0))) tor.classList.add('podpowiedz');
    }
    else if (a === 'ustawieniaBonu') {
      stan.arkusz = true; toast.classList.remove('pokaz'); rysuj(false, true);
      const p = telefon.querySelector('.d-arkusz button:not([disabled])'); if (p) p.focus({ preventScroll: true });
    } else if (a === 'zamknijArkusz') zamknijArkusz(true);
    else if (a === 'przywroc') {
      const b = stan.bony.find((x) => x.id === stan.bonId);
      if (b && b.uzyty) { b.uzyty = false; zapisz(); stan.arkusz = false; rysuj(false, true); pokazToast('Przywrócono bon'); }
    } else if (a === 'info') pokazToast(el.dataset.txt || 'Dostępne w aplikacji');
    else if (a === 'skan') {
      if (timerSkan || el.disabled) return;   // ochrona przed wielokrotnym kliknięciem
      el.disabled = true;
      el.lastChild.textContent = 'Odczytujemy bon…';
      document.getElementById('d-ramka').classList.add('skanuje');
      timerSkan = setTimeout(() => {
        if (stan.ekran !== 'dodaj') { timerSkan = 0; return; }
        stan.ekran = 'ladowanie';
        rysuj(true);
        // faza „myślenia” 1,8–2,4 s z animacją ładowania, potem wynik
        timerSkan = setTimeout(() => {
          timerSkan = 0;
          if (stan.ekran !== 'ladowanie') return;
          stan.form = odczytane();
          idz('form');
        }, 1800 + Math.random() * 600);
      }, 700);
    }
  });

  function zamknijArkusz(fokus) {
    if (!stan.arkusz) return false;
    stan.arkusz = false;
    rysuj(false, true);
    if (fokus) { const g = telefon.querySelector('[data-akcja="ustawieniaBonu"]'); if (g) g.focus({ preventScroll: true }); }
    return true;
  }

  // suwak: wskaźnik (mysz/dotyk/pióro)
  telefon.addEventListener('pointerdown', (e) => {
    const galka = e.target.closest('.d-suwak-galka');
    if (!galka || e.button !== 0 || e.isPrimary === false || stan.ekran !== 'bon') return;
    if (suw && (suw.gotowe || suw.pid != null)) return;
    const s = suwakDla(galka);
    przygotujSuwak(s);
    s.tor.classList.remove('podpowiedz');
    s.tor.classList.add('ciagnie');
    try { galka.setPointerCapture(e.pointerId); } catch { /* np. zdarzenie syntetyczne */ }
    s.pid = e.pointerId; s.x0 = e.clientX; s.px0 = s.px; s.ruszono = false; s.przekroczony = s.prog >= PROG_SUWAKA;
    ustawSuwak(s, s.px, 0);
    wibruj(10);
  });
  telefon.addEventListener('pointermove', (e) => {
    const s = suw;
    if (!s || s.pid !== e.pointerId || s.gotowe) return;
    const dx = (e.clientX - s.x0) / s.skala;
    if (Math.abs(dx) > 3) s.ruszono = true;
    ustawSuwak(s, s.px0 + dx, 0);
    if (s.prog >= PROG_SUWAKA && !s.przekroczony) { s.przekroczony = true; wibruj(10); }
  });
  ['pointerup', 'pointercancel', 'lostpointercapture'].forEach((n) => telefon.addEventListener(n, (e) => { if (suw && suw.pid === e.pointerId) koniecPrzeciagania(suw); }));
  telefon.addEventListener('focusout', (e) => { if (suw && !suw.gotowe && suw.pid == null && e.target === suw.galka) cofnijSuwak(suw, 250); });
  telefon.addEventListener('contextmenu', (e) => { if (e.target.closest('.d-suwak')) e.preventDefault(); });
  telefon.addEventListener('animationend', (e) => { if (e.animationName === 'd-szturchniecie') { const t = e.target.closest('.d-suwak'); if (t) t.classList.remove('podpowiedz'); } });
  document.addEventListener('visibilitychange', () => { if (document.hidden && suw && !suw.gotowe) anulujSuwak(); });
  // suwak: klawiatura (strzałki, Home, End); Enter/Spacja tylko podpowiadają ruch (przez click)
  telefon.addEventListener('keydown', (e) => {
    const galka = e.target.closest('.d-suwak-galka');
    if (!galka || stan.ekran !== 'bon' || e.altKey || e.ctrlKey || e.metaKey) return;
    if (!['ArrowRight', 'ArrowLeft', 'ArrowUp', 'ArrowDown', 'Home', 'End'].includes(e.key)) return;
    e.preventDefault();
    if (suw && (suw.gotowe || suw.pid != null)) return;
    const s = suwakDla(galka);
    przygotujSuwak(s);
    s.tor.classList.remove('podpowiedz');
    if (e.key === 'ArrowRight' || e.key === 'ArrowUp') krokSuwaka(s, Math.floor(s.prog * 4 + 1e-6) / 4 + 0.25);
    else if (e.key === 'ArrowLeft' || e.key === 'ArrowDown') { if (s.prog <= 0.25 + 1e-6) cofnijSuwak(s, 150); else krokSuwaka(s, Math.ceil(s.prog * 4 - 1e-6) / 4 - 0.25); }
    else if (e.key === 'Home') cofnijSuwak(s, 150);
    else krokSuwaka(s, 1);
  });

  telefon.addEventListener('submit', (e) => {
    if (e.target.id !== 'd-form') return;
    e.preventDefault();
    const kwota = parseFloat(telefon.querySelector('#d-kwota').value.replace(',', '.').replace(/[^\d.]/g, ''));
    const termin = telefon.querySelector('#d-termin').value;
    const blad = telefon.querySelector('#d-blad');
    if (!(kwota > 0) || kwota > 500) { blad.textContent = 'Podaj kwotę większą od zera.'; return; }
    if (!/^\d{4}-\d{2}-\d{2}$/.test(termin)) { blad.textContent = 'Podaj termin ważności.'; return; }
    stan.bony.push({ id: stan.nastepnyId++, siec: telefon.querySelector('#d-siec').value, kwota: Math.round(kwota * 100) / 100, termin, uzyty: false });
    zapisz();
    stan.filtr = 'wszystkie';
    idz('portfel');
    pokazToast('Bon dodany do portfela');
  });

  // ---------- skalowanie telefonu ----------
  // wąski ekran: podgląd ~70% szerokości (maks. 260 px); szeroki: pełne 376 px (lub mniej, jeśli się nie mieści)
  const mqWaski = window.matchMedia('(max-width: 860px)');
  const mqTelefon = window.matchMedia('(max-width: 860px), (pointer: coarse) and (max-width: 1024px)');
  function dopasuj() {
    if (pelny) return;
    const szer = document.documentElement.clientWidth;
    const cel = mqWaski.matches ? Math.min(260, szer * 0.7) : Math.min(376, szer - 32);
    const s = Math.min(1, cel / 376);
    root.style.width = Math.round(376 * s) + 'px';
    root.style.height = Math.round(796 * s) + 'px';
    telefon.style.transform = s < 1 ? `scale(${s})` : '';
  }
  window.addEventListener('resize', dopasuj);

  // ---------- podgląd, uruchamianie, pełny ekran ----------
  const $ = (id) => document.getElementById(id);
  const scena = $('demo-scena');
  const btnStart = $('demo-start');
  const sterowanie = $('demo-sterowanie');
  const pelnyEl = $('demo-pelny');
  const pelnyMiejsce = $('demo-pelny-miejsce');
  // nakładka musi leżeć poza <main>, bo <main> dostaje „inert” na czas pełnego ekranu
  document.body.append(pelnyEl);
  const ekranTel = root.querySelector('.screen');
  const OSLANIANE = ['header.gora', 'main', 'footer.stopka'];
  let tryb = 'podglad';      // podglad | laduje | dziala
  let pelny = false;         // czy demo jest w nakładce na całym ekranie
  let weszlismyFs = false;   // czy przeglądarka przyznała prawdziwy fullscreen
  let zamykanie = false;     // ochrona przed podwójnym history.back()
  let timerStart = 0;
  let scrollZapamietany = 0;

  function ustawTryb(t) {
    tryb = t;
    scena.dataset.stan = t;
    telefon.toggleAttribute('inert', t !== 'dziala');
  }

  function usunLadowanieStartu() {
    clearTimeout(timerStart);
    timerStart = 0;
    const l = ekranTel.querySelector('.d-start');
    if (l) l.remove();
  }

  // wraca do portfela, jeśli demo opuszczono w trakcie dodawania bonu
  function porzadkujEkran() {
    anulujSkan();
    anulujSuwak();
    if (stan.arkusz) { stan.arkusz = false; rysuj(false, true); }
    if (stan.ekran === 'dodaj' || stan.ekran === 'ladowanie' || stan.ekran === 'form') { stan.ekran = 'portfel'; rysuj(false); }
    toast.classList.remove('pokaz');
  }

  function uruchom() {
    if (tryb !== 'podglad') return;
    if (mqTelefon.matches) otworzPelny();
    ustawTryb('laduje');
    btnStart.hidden = true;
    const l = document.createElement('div');
    l.className = 'd-start d-ladow';
    l.setAttribute('role', 'status');
    l.innerHTML = `<div class="d-ladow-scena">${LADOWANIE_SVG}</div><p class="d-ladow-opis">Uruchamiam demo…</p>`;
    ekranTel.append(l);
    timerStart = setTimeout(() => {
      timerStart = 0;
      l.remove();
      ustawTryb('dziala');
      if (!pelny) sterowanie.hidden = false;
      const c = ekranTel.querySelector('.d-content');
      if (c) c.focus({ preventScroll: true });
    }, 1300);
  }

  function opusc() {   // tryb „w miejscu”
    usunLadowanieStartu();
    porzadkujEkran();
    ustawTryb('podglad');
    sterowanie.hidden = true;
    btnStart.hidden = false;
    btnStart.focus({ preventScroll: true });
  }

  function otworzPelny() {
    pelny = true;
    zamykanie = false;
    scrollZapamietany = window.scrollY;
    telefon.style.transform = '';
    pelnyMiejsce.append(telefon);
    pelnyEl.hidden = false;
    document.documentElement.classList.add('demo-otwarte');
    OSLANIANE.forEach((sel) => { const el = document.querySelector(sel); if (el) el.inert = true; });
    try { history.pushState({ kaucjuzDemo: 1 }, ''); } catch { /* ignorujemy */ }
    if (pelnyEl.requestFullscreen) {
      try { const p = pelnyEl.requestFullscreen({ navigationUI: 'hide' }); if (p && p.catch) p.catch(() => {}); } catch { /* iOS i inne bez wsparcia */ }
    }
  }

  function zamknijWidok() {
    if (!pelny) return;
    pelny = false;
    zamykanie = false;
    weszlismyFs = false;
    usunLadowanieStartu();
    if (document.fullscreenElement && document.exitFullscreen) { try { document.exitFullscreen().catch(() => {}); } catch { /* ignorujemy */ } }
    root.append(telefon);
    pelnyEl.hidden = true;
    OSLANIANE.forEach((sel) => { const el = document.querySelector(sel); if (el) el.inert = false; });
    document.documentElement.classList.remove('demo-otwarte');
    porzadkujEkran();
    ustawTryb('podglad');
    sterowanie.hidden = true;
    btnStart.hidden = false;
    dopasuj();
    window.scrollTo({ top: scrollZapamietany, behavior: 'instant' });
    btnStart.focus({ preventScroll: true });
  }

  // zamknięcie z przycisku/Escape: przez historię, żeby nie zostawiać wpisu „wstecz”
  function zamknijPrzezUzytkownika() {
    if (!pelny || zamykanie) return;
    if (history.state && history.state.kaucjuzDemo) { zamykanie = true; history.back(); } else zamknijWidok();
  }

  window.addEventListener('popstate', () => { if (pelny) zamknijWidok(); });
  document.addEventListener('fullscreenchange', () => {
    if (document.fullscreenElement === pelnyEl) { weszlismyFs = true; return; }
    if (pelny && weszlismyFs) { weszlismyFs = false; zamknijPrzezUzytkownika(); }
  });
  document.addEventListener('keydown', (e) => {
    if (e.key !== 'Escape') return;
    if (stan.arkusz && tryb === 'dziala') { e.preventDefault(); zamknijArkusz(true); return; }   // najpierw zamykamy arkusz
    if (pelny) zamknijPrzezUzytkownika();
  });

  btnStart.addEventListener('click', uruchom);
  $('demo-opusc').addEventListener('click', opusc);
  $('demo-opusc-pelny').addEventListener('click', zamknijPrzezUzytkownika);

  function resetuj() {
    if (tryb === 'laduje') return;
    try { localStorage.removeItem(KLUCZ); } catch { /* ignorujemy */ }
    anulujSkan();
    anulujSuwak();
    stan = nowyStan();
    rysuj(false);
    pokazToast('Demo zresetowane');
  }
  $('demo-reset').addEventListener('click', resetuj);
  $('demo-reset-pelny').addEventListener('click', resetuj);

  stan = wczytaj();
  dopasuj();
  rysuj(false);
  ustawTryb('podglad');
})();
