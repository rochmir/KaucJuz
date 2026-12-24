'use strict';
/** KaucJuż – panel: sekcja Pulpit (kafle, liczniki z kontraktu 0.3, wykres dzienny, rozkład wg sieci). */
(function () {
  const KJ = window.KJ;
  const el = KJ.el;
  const SVG_NS = 'http://www.w3.org/2000/svg';
  const ODSWIEZANIE_MS = 60 * 1000;

  let timer = null;
  let kontenerKafli;
  let etykietaCzasu;
  let btnOdswiez;
  let wykresKontener;
  let wykresDymek;
  let tbodySieci;

  function kafel(tytul, glowna, podstat) {
    return el('article', { className: 'kafelek-liczbowy' },
      el('div', { className: 'kafelek-naglowek' }, el('span', { className: 'kafelek-tytul' }, tytul)),
      el('div', { className: 'kafelek-liczba-glowna' }, glowna),
      el('div', { className: 'kafelek-podstatystyki' }, (podstat || []).map(([etykieta, wartosc, kolor, klik]) => {
        let w;
        if (klik) {
          w = el('button', { type: 'button', className: 'podstat-link badge badge-' + (kolor || 'szary'), onClick: klik, title: 'Pokaż listę' }, wartosc);
        } else {
          w = el('span', { className: 'podstat-wartosc' + (kolor ? ' badge badge-' + kolor : '') }, wartosc);
        }
        return el('div', { className: 'podstat-element' }, el('span', { className: 'podstat-etykieta' }, etykieta), w);
      })));
  }

  function renderujKafle(d) {
    const k = d.konta || {};
    const b = d.bony || {};
    const l = d.linki || {};
    const z = d.zdjecia || {};
    const t = d.testerzy || {};
    const r = d.rangi || {};
    const zg = d.zgloszenia || {};
    const p = d.proby || {};
    const zn = d.znajomi || {};
    const g = d.grupy || {};
    const o = d.opakowania || {};
    const w = d.wersja || null;
    const n = (x) => KJ.liczba(x || 0);
    const bon = (o) => KJ.zl((o || {}).sumaGr || 0);
    const bonSzt = (o) => n((o || {}).liczba) + ' szt.';

    const idzZgl = (status) => () => KJ.przejdz('zgloszenia', { status });
    const idzProby = (status) => () => KJ.przejdz('zdjecia', { status });

    KJ.wstaw(kontenerKafli,
      kafel('Konta użytkowników', n(k.wszystkie), [
        ['Nowe 7 dni', '+' + n(k.nowe7), 'zielony'],
        ['Nowe 30 dni', n(k.nowe30)],
        ['Aktywne 30 dni', n(k.aktywne30)]
      ]),
      kafel('Rangi kont', n((r.user || 0) + (r.admin || 0) + (r.owner || 0)), [
        ['Użytkownicy', n(r.user)],
        ['Admini', n(r.admin), 'niebieski'],
        ['Właściciel', n(r.owner), 'zielony']
      ]),
      kafel('Bony aktywne', bon(b.aktywne), [['Liczba sztuk', bonSzt(b.aktywne), 'zielony']]),
      kafel('Kończące się (≤ 7 dni)', bon(b.konczace), [['Liczba sztuk', bonSzt(b.konczace), 'ostrzezenie']]),
      kafel('Wykorzystane bony', bon(b.wykorzystane), [['Liczba sztuk', bonSzt(b.wykorzystane), 'szary']]),
      kafel('Przeterminowane bony', bon(b.przeterminowane), [['Liczba sztuk', bonSzt(b.przeterminowane), 'czerwony']]),
      kafel('Zebrane opakowania', n(o.razem), [
        ['Puszki', n(o.puszki)],
        ['Butelki', n(o.butelki)],
        ['Bez podziału', n(o.inne)],
        ['Bony z podaną liczbą', n(o.bonow), 'szary']
      ]),
      kafel('Zgłoszenia od użytkowników', n(zg.nowe) + ' nowych', [
        ['Przyjęte', n(zg.przyjete), 'niebieski', idzZgl('przyjete')],
        ['Zrobione', n(zg.zrobione), 'zielony', idzZgl('zrobione')],
        ['Odrzucone', n(zg.odrzucone), 'szary', idzZgl('odrzucone')],
        ['Nowe', n(zg.nowe), (zg.nowe ? 'czerwony' : 'szary'), idzZgl('nowe')]
      ]),
      kafel('Zdjęcia do weryfikacji', n(p.nowe), [
        ['Zweryfikowane', n(p.zweryfikowane), 'zielony', idzProby('zweryfikowane')],
        ['Odrzucone', n(p.odrzucone), 'szary', idzProby('odrzucone')],
        ['Nowe', n(p.nowe), (p.nowe ? 'ostrzezenie' : 'szary'), idzProby('nowe')]
      ]),
      kafel('Znajomi i grupy', n(zn.pary) + ' par', [
        ['Grupy rodzinne', n(g.liczba)]
      ]),
      kafel('Aktualna wersja aplikacji', w ? 'v' + w.nazwa : 'brak', [
        ['Kod wersji', w ? String(w.kod) : '—', w ? 'zielony' : 'szary', () => KJ.przejdz('wersje')]
      ]),
      kafel('Udostępnienia (linki)', n(l.aktywne), [
        ['Aktywne linki', n(l.aktywne) + ' szt.', 'niebieski'],
        ['Oznaczenia przez link', n(l.uzyciaPrzezLink) + ' razy']
      ]),
      kafel('Zdjęcia do nauki', n(z.liczba), [['Zajęte miejsce', KJ.bajty(z.bajty || 0), 'szary']]),
      kafel('Zapisani testerzy', n(t.liczba), [['Lista', 'Pokaż', 'zielony', () => KJ.przejdz('testerzy')]])
    );
  }

  function obliczSkaleY(maxWartosc) {
    const wartosc = Math.max(Number(maxWartosc) || 0, 1);
    let najlepszy = null;
    let potega = 1;
    for (let i = 0; i < 8 && !najlepszy; i++, potega *= 10) {
      for (const m of [1, 2, 5]) {
        const krok = m * potega;
        for (const p of [4, 5]) {
          const maks = krok * p;
          if (maks >= wartosc && (!najlepszy || maks < najlepszy.maksimum || (maks === najlepszy.maksimum && p === 4))) {
            najlepszy = { krok, podzialki: p, maksimum: maks };
          }
        }
      }
    }
    return najlepszy || { krok: 1, podzialki: 4, maksimum: 4 };
  }

  function svgEl(nazwa, atr) {
    const e = document.createElementNS(SVG_NS, nazwa);
    for (const [k, v] of Object.entries(atr || {})) e.setAttribute(k, String(v));
    return e;
  }

  function renderujWykres(dziennie) {
    KJ.czysc(wykresKontener);
    if (!Array.isArray(dziennie) || !dziennie.length) {
      wykresKontener.appendChild(el('div', { className: 'komorka-pusta' }, 'Brak danych o bonach z ostatnich 30 dni.'));
      return;
    }
    const szer = 920, wys = 240, mG = 20, mD = 36, mL = 48, mP = 20;
    const szerO = szer - mL - mP;
    const wysO = wys - mG - mD;
    const maxW = Math.max(...dziennie.map((d) => Number(d.liczba) || 0), 0);
    const { krok, podzialki, maksimum } = obliczSkaleY(maxW);
    const svg = svgEl('svg', { viewBox: `0 0 ${szer} ${wys}`, preserveAspectRatio: 'xMidYMid meet' });

    for (let i = 0; i <= podzialki; i++) {
      const y = mG + wysO - i * (wysO / podzialki);
      svg.appendChild(svgEl('line', { x1: mL, x2: szer - mP, y1: y, y2: y, class: 'wykres-siatka-linia' }));
      const t = svgEl('text', { x: mL - 8, y: y + 4, 'text-anchor': 'end', class: 'wykres-os-tekst' });
      t.textContent = KJ.liczba(i * krok);
      svg.appendChild(t);
    }

    const n = dziennie.length;
    const krokX = szerO / Math.max(n, 1);
    const szerS = Math.max(krokX - 6, 4);
    dziennie.forEach((wpis, idx) => {
      const liczba = Number(wpis.liczba) || 0;
      const wS = Math.max((liczba / maksimum) * wysO, liczba > 0 ? 2 : 0);
      const x = mL + idx * krokX + (krokX - szerS) / 2;
      const y = mG + wysO - wS;
      const rect = svgEl('rect', { x, y, width: szerS, height: wS, class: 'wykres-slupek' });
      const pokaz = () => {
        wykresDymek.textContent = `${wpis.dzien}: ${KJ.liczba(liczba)} bonów`;
        wykresDymek.removeAttribute('hidden');
        const box = rect.getBoundingClientRect();
        const rodzic = wykresKontener.getBoundingClientRect();
        wykresDymek.style.left = `${box.left - rodzic.left + box.width / 2}px`;
        wykresDymek.style.top = `${box.top - rodzic.top}px`;
      };
      rect.addEventListener('mouseenter', pokaz);
      rect.addEventListener('mouseleave', () => wykresDymek.setAttribute('hidden', ''));
      svg.appendChild(rect);

      const odKonca = n - 1 - idx;
      if (odKonca === 0 || (odKonca % 5 === 0 && odKonca >= 4)) {
        const c = (wpis.dzien || '').split('-');
        const t = svgEl('text', { x: x + szerS / 2, y: wys - 12, 'text-anchor': 'middle', class: 'wykres-os-tekst' });
        t.textContent = c.length === 3 ? `${c[2]}.${c[1]}` : wpis.dzien;
        svg.appendChild(t);
      }
    });
    wykresKontener.appendChild(svg);
  }

  function renderujSieci(wgSieci) {
    KJ.czysc(tbodySieci);
    if (!Array.isArray(wgSieci) || !wgSieci.length) {
      tbodySieci.appendChild(el('tr', {}, el('td', { colSpan: 4, className: 'komorka-pusta' }, 'Brak danych o sieciach.')));
      return;
    }
    const razem = wgSieci.reduce((a, s) => a + (Number(s.liczba) || 0), 0) || 1;
    [...wgSieci].sort((a, b) => (Number(b.liczba) || 0) - (Number(a.liczba) || 0)).forEach((s) => {
      const liczba = Number(s.liczba) || 0;
      const proc = (liczba / razem) * 100;
      const kolor = /^#[0-9a-fA-F]{6}$/.test(s.kolor || '') ? s.kolor : '#587066';
      const litera = String(s.litera || (s.nazwa ? s.nazwa[0] : '?')).toUpperCase();
      tbodySieci.appendChild(el('tr', {},
        el('td', {}, el('div', { className: 'komorka-sieci' },
          el('span', { className: 'awatar-sieci', style: { backgroundColor: kolor } }, litera),
          el('span', { className: 'nazwa-sieci-tekst' }, s.nazwa || 'Brak'))),
        el('td', { className: 'kol-liczba' }, KJ.liczba(liczba)),
        el('td', { className: 'kol-kwota' }, KJ.zl(Number(s.sumaGr) || 0)),
        el('td', {}, el('div', { className: 'udzial-pasek-kontener' },
          el('div', { className: 'udzial-tor' },
            el('div', { className: 'udzial-wypelnienie', style: { width: Math.min(proc, 100) + '%', backgroundColor: kolor } })),
          el('span', { className: 'udzial-wartosc-procent' }, proc.toFixed(1).replace('.', ',') + '%')))
      ));
    });
  }

  async function zaladuj() {
    btnOdswiez.disabled = true;
    try {
      const odp = await KJ.api('pulpit');
      if (odp && odp.ok) {
        renderujKafle(odp);
        renderujWykres(odp.dziennie || []);
        renderujSieci(odp.wgSieci || []);
        const d = new Date();
        const p = (x) => String(x).padStart(2, '0');
        etykietaCzasu.textContent = `Zaktualizowano: ${p(d.getHours())}:${p(d.getMinutes())}:${p(d.getSeconds())}`;
      } else if (odp._status !== 401) {
        etykietaCzasu.textContent = 'Błąd pobierania danych pulpitu.';
        KJ.toast(KJ.blad(odp, 'Nie udało się pobrać danych pulpitu'), 'blad');
      }
    } finally {
      btnOdswiez.disabled = false;
    }
  }

  function montuj(kontener) {
    etykietaCzasu = el('span', { className: 'etykieta-odswiezenia' }, 'Ładowanie danych…');
    btnOdswiez = el('button', { type: 'button', className: 'btn btn-maly btn-kontur', onClick: zaladuj }, 'Odśwież teraz');
    kontenerKafli = el('div', { className: 'siatka-kafelkow' });
    wykresKontener = el('div', { className: 'wykres-kontener', role: 'img', 'aria-label': 'Wykres słupkowy liczby bonów dodanych w ostatnich 30 dniach' });
    wykresDymek = el('div', { className: 'wykres-dymek', hidden: true });
    tbodySieci = el('tbody', {}, el('tr', {}, el('td', { colSpan: 4, className: 'komorka-pusta' }, 'Ładowanie…')));

    kontener.append(
      el('div', { className: 'pulpit-sterowanie' },
        el('div', { className: 'pulpit-info-odswiezania' }, etykietaCzasu,
          el('span', { className: 'pulpit-auto-odswiezanie' }, 'auto-odświeżanie: 60 s')),
        btnOdswiez),
      kontenerKafli,
      el('div', { className: 'karta-pulpitu' },
        el('div', { className: 'karta-glowa' }, el('div', { className: 'karta-glowa-tekst' },
          el('h3', { className: 'karta-tytul' }, 'Bony dodane dziennie (ostatnie 30 dni)'),
          el('p', { className: 'karta-opis' }, 'Dynamika dodawania bonów przez użytkowników w ujęciu dobowym'))),
        el('div', { className: 'wykres-opakowanie' }, wykresKontener, wykresDymek)),
      el('div', { className: 'karta-pulpitu' },
        el('div', { className: 'karta-glowa' }, el('div', { className: 'karta-glowa-tekst' },
          el('h3', { className: 'karta-tytul' }, 'Rozkład bonów według sieci'),
          el('p', { className: 'karta-opis' }, 'Liczba, suma wartości oraz udział w portfelach użytkowników'))),
        el('div', { className: 'tabela-opakowanie' },
          el('table', { className: 'tabela-danych' },
            el('thead', {}, el('tr', {},
              el('th', { scope: 'col' }, 'Sieć'),
              el('th', { scope: 'col', className: 'kol-liczba' }, 'Liczba bonów'),
              el('th', { scope: 'col', className: 'kol-kwota' }, 'Suma wartości'),
              el('th', { scope: 'col' }, 'Udział'))),
            tbodySieci)))
    );
  }

  KJ.rejestruj({
    id: 'pulpit',
    tytul: 'Pulpit administratora',
    sciezka: 'Panel / Pulpit',
    montuj,
    pokaz() {
      zaladuj();
      clearInterval(timer);
      timer = setInterval(() => {
        if (document.visibilityState === 'visible' && KJ.stan.zalogowany && KJ.stan.aktywnaSekcja === 'pulpit') zaladuj();
      }, ODSWIEZANIE_MS);
    },
    ukryj() { clearInterval(timer); timer = null; }
  });
})();
