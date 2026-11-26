'use strict';
// KaucJuż – strona: menu, pojawianie przy przewijaniu, formularze (zdjęcia, mail, zapis na testy).

const ADRES = '284679@student.pwr.edu.pl';
const MAX_ZDJEC = 10;
const MAX_BOK = 2000;

const $ = (id) => document.getElementById(id);

// ---------- menu na telefonie ----------
(function () {
  const przycisk = $('menu-btn');
  const panel = $('menu');
  if (!przycisk || !panel) return;
  const mq = window.matchMedia('(max-width: 860px)');

  function ustaw(otwarte, fokus) {
    panel.classList.toggle('otwarte', otwarte);
    przycisk.setAttribute('aria-expanded', String(otwarte));
    if (otwarte) { panel.removeAttribute('inert'); } else if (mq.matches) { panel.setAttribute('inert', ''); }
    if (!otwarte && fokus) przycisk.focus();
  }
  // zamknięte menu nie może łapać fokusu (tylko w widoku mobilnym)
  function synchronizuj() {
    if (mq.matches) { if (!panel.classList.contains('otwarte')) panel.setAttribute('inert', ''); }
    else { panel.removeAttribute('inert'); panel.classList.remove('otwarte'); przycisk.setAttribute('aria-expanded', 'false'); }
  }
  synchronizuj();
  mq.addEventListener('change', synchronizuj);

  przycisk.addEventListener('click', () => ustaw(przycisk.getAttribute('aria-expanded') !== 'true'));
  panel.addEventListener('click', (e) => { if (e.target.closest('a')) ustaw(false); });
  document.addEventListener('keydown', (e) => {
    if (e.key === 'Escape' && przycisk.getAttribute('aria-expanded') === 'true') ustaw(false, true);
  });
  document.addEventListener('click', (e) => {
    if (przycisk.getAttribute('aria-expanded') === 'true' && !e.target.closest('.gora')) ustaw(false);
  });
})();

// ---------- podświetlenie sekcji w widoku ----------
(function () {
  const linki = Array.from(document.querySelectorAll('.nav a[href^="#"]:not(.cta)'));
  if (!linki.length || !('IntersectionObserver' in window)) return;
  const sekcje = linki.map((a) => document.getElementById(a.getAttribute('href').slice(1))).filter(Boolean);
  const wszystkie = Array.from(document.querySelectorAll('main > section[id]'));
  const widoczne = new Set();
  function odswiez() {
    // ostatnia (od góry) widoczna sekcja z paska środkowego okna
    const aktualna = wszystkie.filter((s) => widoczne.has(s)).pop();
    linki.forEach((a) => {
      const jest = !!aktualna && a.getAttribute('href') === '#' + aktualna.id;
      a.classList.toggle('aktywny', jest);
      if (jest) a.setAttribute('aria-current', 'location'); else a.removeAttribute('aria-current');
    });
  }
  const obs = new IntersectionObserver((wpisy) => {
    wpisy.forEach((w) => { if (w.isIntersecting) widoczne.add(w.target); else widoczne.delete(w.target); });
    odswiez();
  }, { rootMargin: '-45% 0px -50% 0px' });
  wszystkie.forEach((s) => obs.observe(s));
})();

// ---------- pojawianie przy przewijaniu ----------
(function () {
  const elementy = Array.from(document.querySelectorAll('.pojaw'));
  if (!('IntersectionObserver' in window)) { elementy.forEach((el) => el.classList.add('jest')); return; }
  const obs = new IntersectionObserver((wpisy) => {
    wpisy.forEach((w) => { if (w.isIntersecting) { w.target.classList.add('jest'); obs.unobserve(w.target); } });
  }, { threshold: 0.12, rootMargin: '0px 0px -6% 0px' });
  elementy.forEach((el) => obs.observe(el));
})();

function komunikat(el, typ, tekst) {
  el.className = 'komunikat' + (tekst ? ' ' + typ : '');
  el.textContent = tekst || '';
}

// ---------- zdjęcia ----------
const wybrane = []; // { plik, url, stan }
const listaMin = $('miniatury');
const msgZdjecia = $('msg-zdjecia');
const pasek = $('pasek-zdjecia');
const przyciskZdjecia = $('wyslij-zdjecia');
let wysylanie = false;

function odswiezPrzycisk() {
  const n = wybrane.length;
  przyciskZdjecia.disabled = wysylanie || n === 0;
  przyciskZdjecia.textContent = n ? `Akceptuję i wysyłam (${n})` : 'Akceptuję i wysyłam';
}

function rysujMiniatury() {
  listaMin.textContent = '';
  wybrane.forEach((w, i) => {
    const li = document.createElement('li');
    if (w.stan) li.className = w.stan;
    const img = document.createElement('img');
    img.src = w.url;
    img.alt = 'Podgląd zdjęcia ' + (i + 1);
    const b = document.createElement('button');
    b.type = 'button';
    b.textContent = '×';
    b.setAttribute('aria-label', 'Usuń zdjęcie ' + (i + 1));
    b.addEventListener('click', () => {
      URL.revokeObjectURL(w.url);
      wybrane.splice(wybrane.indexOf(w), 1);
      rysujMiniatury();
    });
    li.append(img, b);
    listaMin.append(li);
  });
  odswiezPrzycisk();
}

function dodajPliki(pliki) {
  let pominieto = 0;
  for (const plik of pliki) {
    if (!plik.type.startsWith('image/')) { pominieto++; continue; }
    if (wybrane.length >= MAX_ZDJEC) { pominieto++; continue; }
    wybrane.push({ plik, url: URL.createObjectURL(plik), stan: '' });
  }
  rysujMiniatury();
  komunikat(msgZdjecia, 'info', pominieto ? `Pominięto ${pominieto} plik(ów). Możesz wysłać maksymalnie ${MAX_ZDJEC} zdjęć naraz.` : '');
}

for (const id of ['plik-galeria', 'plik-aparat']) {
  $(id).addEventListener('change', (e) => {
    dodajPliki(Array.from(e.target.files));
    e.target.value = '';
  });
}

// Zmniejsza zdjęcie i zapisuje je jako nowy JPEG – to usuwa EXIF, GPS i inne metadane.
async function przygotuj(plik) {
  let zrodlo;
  let szer;
  let wys;
  try {
    zrodlo = await createImageBitmap(plik, { imageOrientation: 'from-image' });
    szer = zrodlo.width;
    wys = zrodlo.height;
  } catch {
    zrodlo = await new Promise((ok, nie) => {
      const img = new Image();
      img.onload = () => ok(img);
      img.onerror = () => nie(new Error('odczyt'));
      img.src = URL.createObjectURL(plik);
    });
    szer = zrodlo.naturalWidth;
    wys = zrodlo.naturalHeight;
  }
  const skala = Math.min(1, MAX_BOK / Math.max(szer, wys));
  const canvas = document.createElement('canvas');
  canvas.width = Math.max(1, Math.round(szer * skala));
  canvas.height = Math.max(1, Math.round(wys * skala));
  const ctx = canvas.getContext('2d');
  ctx.fillStyle = '#fff';
  ctx.fillRect(0, 0, canvas.width, canvas.height);
  ctx.drawImage(zrodlo, 0, 0, canvas.width, canvas.height);
  if (zrodlo.close) zrodlo.close();
  return new Promise((ok, nie) => canvas.toBlob((b) => (b ? ok(b) : nie(new Error('kodowanie'))), 'image/jpeg', 0.85));
}

async function wyslijJedno(blob) {
  const odp = await fetch('/api/zdjecia', {
    method: 'POST',
    headers: { 'Content-Type': 'image/jpeg', 'X-Zgoda': 'tak' },
    body: blob,
  });
  let dane = {};
  try { dane = await odp.json(); } catch { /* brak treści */ }
  if (!odp.ok || !dane.ok) throw new Error(dane.blad || 'Nie udało się wysłać zdjęcia.');
}

$('form-zdjecia').addEventListener('submit', async (e) => {
  e.preventDefault();
  if (!wybrane.length) return komunikat(msgZdjecia, 'err', 'Najpierw wybierz przynajmniej jedno zdjęcie.');
  if (wysylanie) return;

  wysylanie = true;
  odswiezPrzycisk();
  pasek.hidden = false;
  const razem = wybrane.length;
  let udane = 0;
  let ostatniBlad = '';
  komunikat(msgZdjecia, 'info', 'Wysyłamy…');

  for (let i = 0; i < razem; i++) {
    const w = wybrane[i];
    try {
      await wyslijJedno(await przygotuj(w.plik));
      w.stan = 'ok';
      udane++;
    } catch (err) {
      w.stan = 'err';
      ostatniBlad = err.message === 'odczyt' ? 'Nie udało się odczytać jednego ze zdjęć.' : err.message;
      if (/limit|godzin|miejsca/i.test(ostatniBlad)) break; // dalsze próby nie mają sensu
    }
    const proc = Math.round(((i + 1) / razem) * 100);
    pasek.firstElementChild.style.width = proc + '%';
    pasek.setAttribute('aria-valuenow', String(proc));
    rysujMiniatury();
  }

  wysylanie = false;
  if (udane === razem) {
    komunikat(msgZdjecia, 'ok', 'Dziękujemy! Zdjęcia dotarły do nas.');
    wybrane.splice(0).forEach((w) => URL.revokeObjectURL(w.url));
    rysujMiniatury();
  } else {
    // zostawiamy tylko te, które się nie udały, żeby można było spróbować ponownie
    for (let i = wybrane.length - 1; i >= 0; i--) {
      if (wybrane[i].stan === 'ok') { URL.revokeObjectURL(wybrane[i].url); wybrane.splice(i, 1); }
      else wybrane[i].stan = '';
    }
    rysujMiniatury();
    komunikat(msgZdjecia, 'err', `Wysłano ${udane} z ${razem}. ${ostatniBlad || 'Spróbuj ponownie.'}`);
  }
  setTimeout(() => { pasek.hidden = true; pasek.firstElementChild.style.width = '0'; }, 1500);
});

// ---------- mail ----------
const temat = 'KaucJuż – zdjęcia bonów do nauki';
const tresc = 'Cześć!\n\nW załączniku przesyłam zdjęcia wykorzystanych/przeterminowanych bonów kaucyjnych do nauki aplikacji KaucJuż. Zgadzam się na ich wykorzystanie zgodnie z polityką prywatności: https://kaucjuz.pl/prywatnosc.html\n\nPozdrawiam';
$('mailto').href = 'mailto:' + ADRES + '?subject=' + encodeURIComponent(temat) + '&body=' + encodeURIComponent(tresc);

$('kopiuj-adres').addEventListener('click', async () => {
  const msg = $('msg-kopiuj');
  try {
    await navigator.clipboard.writeText(ADRES);
    komunikat(msg, 'ok', 'Skopiowano adres.');
  } catch {
    // awaryjnie: zaznacz adres, żeby można go było skopiować ręcznie
    const code = document.querySelector('.adres code');
    const zakres = document.createRange();
    zakres.selectNodeContents(code);
    const sel = window.getSelection();
    sel.removeAllRanges();
    sel.addRange(zakres);
    komunikat(msg, 'info', 'Adres jest zaznaczony – skopiuj go skrótem Ctrl+C.');
  }
});

// ---------- zapis na testy ----------
$('form-testy').addEventListener('submit', async (e) => {
  e.preventDefault();
  const msg = $('msg-testy');
  const email = $('testy-email').value.trim();
  if (!email || !$('testy-email').checkValidity()) return komunikat(msg, 'err', 'Podaj poprawny adres e-mail.');

  const przycisk = $('wyslij-testy');
  przycisk.disabled = true;
  komunikat(msg, 'info', 'Zapisujemy…');
  try {
    const odp = await fetch('/api/testy', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ email, android: $('testy-android').checked, strona: $('testy-strona').value }),
    });
    const dane = await odp.json().catch(() => ({}));
    if (odp.ok && dane.ok) {
      komunikat(msg, 'ok', dane.juz ? 'Ten adres już jest na liście. Możesz już pobrać aplikację.' : 'Zapisano! Możesz już pobrać aplikację.');
      if (!dane.juz) $('form-testy').reset();
      zapamietajZapis();
      if (dane.apk && dane.apk.url) {
        pokazApk(dane.apk);
      } else {
        fetch('/api/v1/wersja', { headers: { Accept: 'application/json' } })
          .then((o) => o.json())
          .then((w) => {
            const n = w && w.ok ? w.najnowsza : null;
            pokazApk(n ? { nazwa: n.nazwa, rozmiar: n.rozmiar, url: '/api/v1/wersja/apk' } : null);
          })
          .catch(() => pokazApk(null));
      }
    } else {
      komunikat(msg, 'err', dane.blad || 'Coś poszło nie tak. Spróbuj ponownie później.');
    }
  } catch {
    komunikat(msg, 'err', 'Nie udało się połączyć. Sprawdź internet i spróbuj ponownie.');
  }
  przycisk.disabled = false;
});

// ---------- pobranie aplikacji (po zapisie na testy) ----------
// W localStorage zapamiętujemy tylko znacznik „zapisano” – nigdy adres e-mail.
const KLUCZ_ZAPISU = 'kj_testy_zapisany';

function zapamietajZapis() {
  try { localStorage.setItem(KLUCZ_ZAPISU, '1'); } catch { /* brak dostępu do localStorage */ }
}

function czyZapisany() {
  try { return localStorage.getItem(KLUCZ_ZAPISU) === '1'; } catch { return false; }
}

function pokazApk(apk) {
  const blok = $('pobierz-apk');
  const przycisk = $('btn-apk');
  const info = $('apk-info');
  if (!blok || !przycisk || !info) return;
  blok.hidden = false;
  if (apk && apk.url) {
    const mb = typeof apk.rozmiar === 'number' && apk.rozmiar > 0
      ? ' (' + (apk.rozmiar / 1048576).toFixed(1).replace('.', ',') + ' MB)'
      : '';
    przycisk.textContent = 'Pobierz aplikację (Android) v' + apk.nazwa + mb;
    przycisk.href = apk.url;
    przycisk.hidden = false;
    info.textContent = 'Po pobraniu pliku Android może poprosić o zgodę na instalację z tego źródła.';
  } else {
    przycisk.hidden = true;
    info.textContent = 'Aplikacja pojawi się wkrótce.';
  }
}

if (czyZapisany()) {
  fetch('/api/v1/wersja', { headers: { Accept: 'application/json' } })
    .then((odp) => odp.json())
    .then((dane) => {
      const n = dane && dane.ok ? dane.najnowsza : null;
      pokazApk(n ? { nazwa: n.nazwa, rozmiar: n.rozmiar, url: '/api/v1/wersja/apk' } : null);
    })
    .catch(() => pokazApk(null));
}
