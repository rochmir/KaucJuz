'use strict';
// Kaucjusz – interaktywne demo aplikacji (wersja poglądowa). Czysty JS, stan w pamięci (+ opcjonalnie localStorage).

(function () {
  const root = document.getElementById('demo-skala');
  if (!root) return;

  const KLUCZ = 'kaucjusz-demo-v1';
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
    const [zl1, gr] = s.wszystkie.toFixed(2).split('.');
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
      <div class="d-appbar"><picture><source media="(prefers-color-scheme: dark)" srcset="/img/logo_ciemne.svg"><img src="/img/logo.svg" alt="Kaucjusz" width="76" height="36"></picture><span class="d-sp"></span>
        <span class="d-iconbtn" aria-hidden="true">${ik('ic-bell')}</span><span class="d-iconbtn" aria-hidden="true">${ik('ic-person')}</span></div>
      <div class="d-content" tabindex="-1">
        <div class="d-hero"><img class="znak" src="/img/petla.svg" alt="">
          <div class="et">Portfel łącznie</div><div class="kw">${zl1},${gr} <small>zł</small></div>
          <div class="d-stats">
            <div class="d-stat"><div class="k">${ik('ic-ok', 's')}Aktywne</div><b>${zl(s.aktywne)}</b></div>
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
      ${wstecz('Bon kaucyjny', `<button type="button" class="d-iconbtn" data-akcja="info" data-txt="Udostępnianie jest dostępne w aplikacji" aria-label="Udostępnij bon">${ik('ic-share')}</button>`)}
      <div class="d-content" tabindex="-1">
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
        <button type="button" class="d-btn" data-akcja="uzyj" ${nieAktywny ? 'disabled' : ''}>${ik('ic-ok')}${b.uzyty ? 'Bon wykorzystany' : st === 'stary' ? 'Bon przeterminowany' : 'Oznacz jako wykorzystany'}</button>
        <button type="button" class="d-btn niebieski" data-akcja="info" data-txt="Udostępnianie jest dostępne w aplikacji">${ik('ic-share')}Udostępnij bon</button>
      </div>`;
  }

  function widokDodaj() {
    return `${pasekStatusu}${wstecz('Dodaj bon')}
      <div class="d-content" tabindex="-1">
        <div class="d-info">W aplikacji robisz zdjęcie – tu symulujemy ten krok.</div>
        <div class="d-ramka" id="d-ramka"><div class="d-papier" aria-hidden="true"><i></i><i></i><i></i><i></i><i></i><i></i><i></i><i></i><i></i><i></i><i></i><i></i></div><div class="d-linia"></div></div>
        <p class="poglad" style="margin:0 0 4px">Zrób zdjęcie bonu</p>
        <button type="button" class="d-btn" id="d-skan" data-akcja="skan">${ik('ic-camera')}Symuluj skan</button>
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
          <button type="submit" class="d-btn">${ik('ic-ok')}Zapisz bon</button>
          <button type="button" class="d-btn miekki" data-akcja="wstecz" style="margin-top:8px">Anuluj</button>
        </form>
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
  const WIDOKI = { portfel: widokPortfel, bon: widokBon, dodaj: widokDodaj, form: widokForm, stat: widokStat,
    udostepnione: () => widokInfo('Udostępnione'), ustawienia: () => widokInfo('Ustawienia') };

  root.innerHTML = '<div class="phone" role="group" aria-label="Demo aplikacji Kaucjusz (wersja poglądowa)"><div class="screen"><div id="d-ekran" style="display:flex;flex-direction:column;flex:1;min-height:0"></div><div class="d-toast" id="d-toast" role="status" aria-live="polite"></div></div></div>';
  const ekran = root.querySelector('#d-ekran');
  const toast = root.querySelector('#d-toast');
  const telefon = root.querySelector('.phone');
  let timerToast = 0;

  function rysuj(fokus, zachowajScroll) {
    const stary = ekran.querySelector('.d-content');
    const pos = stary && zachowajScroll ? stary.scrollTop : 0;
    ekran.innerHTML = WIDOKI[stan.ekran]();
    const nowy = ekran.querySelector('.d-content');
    if (nowy) { nowy.scrollTop = pos; if (fokus) nowy.focus({ preventScroll: true }); }
  }
  function idz(cel) { stan.ekran = cel; rysuj(true); }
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
  root.addEventListener('click', (e) => {
    const el = e.target.closest('[data-akcja]');
    if (!el) return;
    const a = el.dataset.akcja;
    if (a === 'nav') {
      const cel = el.dataset.cel;
      if (cel === 'udostepnione' || cel === 'ustawienia') { idz(cel); pokazToast('Dostępne w aplikacji'); } else idz(cel);
    } else if (a === 'dodaj') idz('dodaj');
    else if (a === 'wstecz') idz(stan.ekran === 'form' ? 'dodaj' : 'portfel');
    else if (a === 'filtr') { stan.filtr = el.dataset.id; rysuj(false, true); }
    else if (a === 'bon') { stan.bonId = Number(el.dataset.id); stan.kod = 'kreskowy'; idz('bon'); }
    else if (a === 'kod') { stan.kod = el.dataset.id; rysuj(false, true); }
    else if (a === 'uzyj') {
      const b = stan.bony.find((x) => x.id === stan.bonId);
      if (b) { b.uzyty = true; zapisz(); rysuj(false, true); pokazToast('Oznaczono jako wykorzystany'); }
    } else if (a === 'info') pokazToast(el.dataset.txt || 'Dostępne w aplikacji');
    else if (a === 'skan') {
      el.disabled = true;
      el.lastChild.textContent = 'Odczytujemy bon…';
      document.getElementById('d-ramka').classList.add('skanuje');
      setTimeout(() => {
        if (stan.ekran !== 'dodaj') return;
        stan.form = odczytane();
        idz('form');
      }, 1000);
    }
  });

  root.addEventListener('submit', (e) => {
    if (e.target.id !== 'd-form') return;
    e.preventDefault();
    const kwota = parseFloat(root.querySelector('#d-kwota').value.replace(',', '.').replace(/[^\d.]/g, ''));
    const termin = root.querySelector('#d-termin').value;
    const blad = root.querySelector('#d-blad');
    if (!(kwota > 0) || kwota > 500) { blad.textContent = 'Podaj kwotę większą od zera.'; return; }
    if (!/^\d{4}-\d{2}-\d{2}$/.test(termin)) { blad.textContent = 'Podaj termin ważności.'; return; }
    stan.bony.push({ id: stan.nastepnyId++, siec: root.querySelector('#d-siec').value, kwota: Math.round(kwota * 100) / 100, termin, uzyty: false });
    zapisz();
    stan.filtr = 'wszystkie';
    idz('portfel');
    pokazToast('Bon dodany do portfela');
  });

  // ---------- skalowanie telefonu na wąskich ekranach ----------
  function dopasuj() {
    const s = Math.min(1, (document.documentElement.clientWidth - 32) / 376);
    root.style.width = Math.round(376 * s) + 'px';
    root.style.height = Math.round(796 * s) + 'px';
    telefon.style.transform = s < 1 ? `scale(${s})` : '';
  }
  window.addEventListener('resize', dopasuj);

  document.getElementById('demo-reset').addEventListener('click', () => {
    try { localStorage.removeItem(KLUCZ); } catch { /* ignorujemy */ }
    stan = nowyStan();
    rysuj(false);
    pokazToast('Demo zresetowane');
  });

  stan = wczytaj();
  dopasuj();
  rysuj(false);
})();
