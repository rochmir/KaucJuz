/**
 * KaucJuż – obsługa strony otwierania w aplikacji (/dodaj/... oraz /g/<KOD>)
 * Czysty JS, IIFE, bez zewnętrznych zależności
 */
(function () {
  'use strict';

  // --- Elementy DOM ---
  const ikonaKontekstEl = document.getElementById('ikona-kontekst');
  const nadtytulEl = document.getElementById('nadtytul');
  const naglowekEl = document.getElementById('naglowek');
  const opisEl = document.getElementById('opis');
  const sekcjaKodGrupyEl = document.getElementById('sekcja-kod-grupy');
  const kodWartoscEl = document.getElementById('kod-tekst');
  const btnKopiujEl = document.getElementById('btn-kopiuj');
  const kopiujDymekEl = document.getElementById('kopiuj-dymek');
  const infoGrupaEl = document.getElementById('info-grupa');
  const infoGrupaTrescEl = document.getElementById('info-grupa-tresc');
  const komunikatWygasloEl = document.getElementById('komunikat-wygaslo');
  const btnOtworzEl = document.getElementById('btn-otworz');

  // --- Stałe ikony SVG ---
  const IKONA_BON = '<svg class="i l" aria-hidden="true" xmlns="http://www.w3.org/2000/svg" viewBox="0 -960 960 960"><path d="M542.63-425.5q-50 0-85-35t-35-85q0-50 35-85t85-35q50 0 85 35t35 85q0 50-35 85t-85 35ZM228.37-280q-28.33 0-48.35-20.02Q160-320.04 160-348.37v-394.26q0-28.2 20.02-48.29Q200.04-811 228.37-811h629q28.1 0 48.12 20.08 20.01 20.09 20.01 48.29v394.26q0 28.33-20.01 48.35Q885.47-280 857.37-280h-629Zm97.13-65.5H760q0-42 29-71t71-29v-200q-42 0-71-29.12t-29-70.88H325.5q0 41.76-29 70.88-29 29.12-71 29.12v200q42 0 71 29t29 71Zm440.43 191h-663.3q-28.1 0-48.12-20.01-20.01-20.02-20.01-48.12v-423.3q0-14.43 9.87-24.25T68.74-680q14.5 0 24.19 9.82 9.7 9.82 9.7 24.25v423.3h663.3q14.43 0 24.25 9.87t9.82 24.37q0 14.5-9.82 24.19-9.82 9.7-24.25 9.7Zm-540.43-191v-400 400Z"/></svg>';
  const IKONA_GRUPA = '<svg class="i l" aria-hidden="true" xmlns="http://www.w3.org/2000/svg" viewBox="0 -960 960 960"><path d="M0-240v-63q0-43 44-70t116-27q13 0 25 .5t23 2.5q-14 21-21 44t-7 48v65H0Zm240 0v-65q0-32 17.5-58.5T307-410q32-20 76.5-30t96.5-10q53 0 97.5 10t76.5 30q31 20 48.5 46.5T720-305v65H240Zm480 0v-65q0-26-6.5-49T693-397q11-2 23.5-2.5t23.5-.5q73 0 116.5 27t43.5 70v63H720ZM160-440q-50 0-85-35t-35-85q0-51 35-85.5t85-34.5q51 0 85.5 34.5T280-560q0 50-34.5 85T160-440Zm640 0q-50 0-85-35t-35-85q0-51 35-85.5t85-34.5q51 0 85.5 34.5T920-560q0 50-34.5 85T800-440Zm-320-40q-50 0-85-35t-35-85q0-51 35-85.5t85-34.5q51 0 85.5 34.5T600-600q0 50-34.5 85T480-480Z"/></svg>';

  // --- Analiza adresu i urządzenia ---
  const pathname = window.location.pathname || '';
  const czyAndroid = typeof navigator !== 'undefined' && navigator.userAgent && navigator.userAgent.indexOf('Android') !== -1;

  function formatujLiczbeCzlonkow(n) {
    if (n === 1) return '1 osoba';
    const dziesiatki = n % 100;
    const jednosci = n % 10;
    if (dziesiatki >= 11 && dziesiatki <= 14) return n + ' osób';
    if (jednosci >= 2 && jednosci <= 4) return n + ' osoby';
    return n + ' osób';
  }

  function ustawPrzyciskOtworz(sciezka) {
    if (!btnOtworzEl) return;
    const host = window.location.host;
    const fallback = encodeURIComponent(window.location.origin + '/?app=brak#pobierz');
    if (czyAndroid) {
      btnOtworzEl.href = 'intent://' + host + sciezka + '#Intent;scheme=https;package=pl.kaucjuz.app;S.browser_fallback_url=' + fallback + ';end';
    } else {
      btnOtworzEl.href = window.location.origin + '/?app=brak#pobierz';
    }
  }

  // Dopasowanie /g/<KOD>
  const dopasowanieGrupa = pathname.match(/^\/g\/([^\/?#]+)/i);
  // Dopasowanie /z/<KOD> (zaproszenie do znajomych)
  const dopasowanieZnajomi = pathname.match(/^\/z\/([^\/?#]+)/i);
  // Dopasowanie /dodaj/<token>/<bonId>
  const dopasowanieDodaj = pathname.match(/^\/dodaj\/([^\/?#]+)\/([^\/?#]+)/i);

  if (dopasowanieGrupa && dopasowanieGrupa[1]) {
    const kod = decodeURIComponent(dopasowanieGrupa[1]).trim().toUpperCase();
    ustawPrzyciskOtworz('/g/' + encodeURIComponent(kod));

    if (ikonaKontekstEl) ikonaKontekstEl.innerHTML = IKONA_GRUPA;
    if (nadtytulEl) {
      nadtytulEl.textContent = 'Zaproszenie do grupy rodzinnej';
      nadtytulEl.style.display = '';
    }
    if (opisEl) opisEl.style.display = 'none';

    if (sekcjaKodGrupyEl) sekcjaKodGrupyEl.style.display = '';
    if (kodWartoscEl) {
      kodWartoscEl.textContent = kod.length === 6
        ? kod.slice(0, 3) + ' ' + kod.slice(3)
        : kod.split('').join(' ');
    }

    if (btnKopiujEl) {
      btnKopiujEl.addEventListener('click', function () {
        if (!navigator.clipboard || !navigator.clipboard.writeText) return;
        navigator.clipboard.writeText(kod).then(function () {
          if (kopiujDymekEl) {
            kopiujDymekEl.textContent = 'Skopiowano!';
            setTimeout(function () {
              kopiujDymekEl.textContent = 'Kopiuj';
            }, 2000);
          }
        }).catch(function () {});
      });
    }

    // Pobranie danych grupy (GET /api/v1/pub/g/<KOD>)
    fetch('/api/v1/pub/g/' + encodeURIComponent(kod))
      .then(function (res) {
        if (res.status === 410) {
          if (komunikatWygasloEl) komunikatWygasloEl.style.display = 'inline-flex';
          if (infoGrupaEl) infoGrupaEl.style.display = 'none';
          if (btnOtworzEl) btnOtworzEl.classList.add('wygasly');
          return null;
        }
        if (!res.ok) return null;
        return res.json();
      })
      .then(function (dane) {
        if (!dane || !dane.ok) return;
        if (infoGrupaEl && infoGrupaTrescEl) {
          const nazwa = dane.nazwa || 'Grupa';
          const admin = dane.admin || '–';
          const liczba = typeof dane.liczbaCzlonkow === 'number' ? dane.liczbaCzlonkow : 1;
          infoGrupaTrescEl.textContent = 'Grupa \u201E' + nazwa + '\u201D \u00B7 admin: ' + admin + ' \u00B7 ' + formatujLiczbeCzlonkow(liczba);
          infoGrupaEl.style.display = 'inline-flex';
        }
      })
      .catch(function () {
        // Cicha obsługa błędu sieci – strona i kod do wpisania ręcznego pozostają dostępne
      });

  } else if (dopasowanieZnajomi && dopasowanieZnajomi[1]) {
    const kod = decodeURIComponent(dopasowanieZnajomi[1]).trim().toUpperCase();
    ustawPrzyciskOtworz('/z/' + encodeURIComponent(kod));

    document.title = 'Zaproszenie do znajomych – KaucJuż';
    if (ikonaKontekstEl) ikonaKontekstEl.innerHTML = IKONA_GRUPA;
    if (nadtytulEl) {
      nadtytulEl.textContent = 'Zaproszenie do znajomych';
      nadtytulEl.style.display = '';
    }
    if (opisEl) {
      opisEl.textContent = 'Dodaj znajomego w aplikacji, aby wysyłać sobie bony.';
      opisEl.style.display = '';
    }
    if (sekcjaKodGrupyEl) sekcjaKodGrupyEl.style.display = '';
    if (kodWartoscEl) {
      kodWartoscEl.textContent = kod.length === 6
        ? kod.slice(0, 3) + ' ' + kod.slice(3)
        : kod.split('').join(' ');
    }
    const instrukcjaEl = document.getElementById('instrukcja-kodu');
    if (instrukcjaEl) {
      instrukcjaEl.textContent = '';
      instrukcjaEl.append('Kod możesz wpisać w aplikacji: ');
      const b = document.createElement('b');
      b.textContent = 'Społeczność → Znajomi → Dodaj kodem';
      instrukcjaEl.append(b);
    }
    const linkWtorny = document.getElementById('link-wtorny');
    if (linkWtorny) {
      linkWtorny.textContent = 'Nie masz aplikacji? Pobierz KaucJuż';
      linkWtorny.href = '/#testy';
    }

    if (btnKopiujEl) {
      btnKopiujEl.addEventListener('click', function () {
        if (!navigator.clipboard || !navigator.clipboard.writeText) return;
        navigator.clipboard.writeText(kod).then(function () {
          if (kopiujDymekEl) {
            kopiujDymekEl.textContent = 'Skopiowano!';
            setTimeout(function () {
              kopiujDymekEl.textContent = 'Kopiuj';
            }, 2000);
          }
        }).catch(function () {});
      });
    }

    // Pobranie imienia zapraszającego (GET /api/v1/pub/z/<KOD>)
    fetch('/api/v1/pub/z/' + encodeURIComponent(kod))
      .then(function (res) {
        if (res.status === 410) {
          if (komunikatWygasloEl) komunikatWygasloEl.style.display = 'inline-flex';
          if (btnOtworzEl) btnOtworzEl.classList.add('wygasly');
          return null;
        }
        if (!res.ok) return null;
        return res.json();
      })
      .then(function (dane) {
        if (!dane || !dane.ok || !dane.imie) return;
        if (naglowekEl) naglowekEl.textContent = dane.imie + ' zaprasza Cię do znajomych w KaucJuż';
      })
      .catch(function () {
        // Cicha obsługa błędu sieci – kod do wpisania ręcznego pozostaje dostępny
      });

  } else if (dopasowanieDodaj && dopasowanieDodaj[1] && dopasowanieDodaj[2]) {
    const token = decodeURIComponent(dopasowanieDodaj[1]);
    const bonId = decodeURIComponent(dopasowanieDodaj[2]);
    ustawPrzyciskOtworz('/dodaj/' + encodeURIComponent(token) + '/' + encodeURIComponent(bonId));

    if (ikonaKontekstEl) ikonaKontekstEl.innerHTML = IKONA_BON;
    if (nadtytulEl) nadtytulEl.style.display = 'none';
    if (opisEl) {
      opisEl.textContent = 'Ten bon można dodać do Twojego portfela w aplikacji.';
      opisEl.style.display = '';
    }
    if (sekcjaKodGrupyEl) sekcjaKodGrupyEl.style.display = 'none';
    if (infoGrupaEl) infoGrupaEl.style.display = 'none';

  } else {
    // Domyślna ścieżka ogólna
    ustawPrzyciskOtworz(pathname || '/');
    if (ikonaKontekstEl) ikonaKontekstEl.innerHTML = IKONA_BON;
    if (nadtytulEl) nadtytulEl.style.display = 'none';
    if (opisEl) {
      opisEl.textContent = 'Ten bon można dodać do Twojego portfela w aplikacji.';
      opisEl.style.display = '';
    }
    if (sekcjaKodGrupyEl) sekcjaKodGrupyEl.style.display = 'none';
    if (infoGrupaEl) infoGrupaEl.style.display = 'none';
  }
})();
