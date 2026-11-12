'use strict';
/** KaucJuż – panel: sekcja Wersje (wgrywanie APK z paskiem postępu, tabela wydań, archiwum). */
(function () {
  const KJ = window.KJ;
  const el = KJ.el;
  const MAX_APK = 200 * 1024 * 1024;

  let wydania = [];
  let najnowszeWezel;
  let archiwumWezel;
  const formularz = {};
  let wgrywanie = false;

  function skrotSha(s) { return s ? s.slice(0, 12) + '…' : '—'; }

  function wiersz(w) {
    const jestOwnerem = KJ.stan.ja && KJ.stan.ja.ranga === 'owner';
    const btnSha = el('button', {
      type: 'button', className: 'btn-kopiuj sha-kopiuj', title: 'Kopiuj pełny SHA-256', 'aria-label': 'Kopiuj SHA-256',
      onClick: () => KJ.kopiuj(w.sha256, 'Skopiowano SHA-256')
    }, '⧉');
    const akcje = [KJ.linkPobierania(`${KJ.API_BASE}/wydania/${encodeURIComponent(w.id)}/apk`, 'Pobierz APK', 'btn-tabela', `KaucJuz-${w.nazwa}.apk`)];
    if (jestOwnerem) {
      akcje.push(KJ.przyciskTabeli('Usuń', 'koral', async () => {
        const tak = await KJ.potwierdz({
          tytul: 'Usunięcie wydania',
          tekst: `Trwale usunąć wersję ${w.nazwa} (kod ${w.kod}) wraz z plikiem APK?${w.najnowsze ? ' To jest najnowsza wersja – użytkownicy dostaną poprzednią.' : ''}`,
          przycisk: 'Usuń wydanie'
        });
        if (!tak) return;
        const odp = await KJ.api(`wydania/${encodeURIComponent(w.id)}`, { method: 'DELETE' });
        if (odp.ok) { KJ.toast('Usunięto wydanie'); zaladuj(); }
        else KJ.toast(KJ.blad(odp, 'Nie udało się usunąć wydania'), 'blad');
      }));
    }
    return el('div', { className: 'wydanie' + (w.najnowsze ? ' najnowsze' : '') },
      el('div', { className: 'wydanie-glowa' },
        el('strong', { className: 'wydanie-nazwa' }, 'v' + w.nazwa),
        el('span', { className: 'pole-podpowiedz' }, `kod ${w.kod}`),
        w.najnowsze ? KJ.badge('Najnowsza', 'zielony') : null,
        w.krytyczna ? KJ.badge('Krytyczna', 'czerwony') : null,
        el('span', { className: 'wer-odstep' }),
        el('div', { className: 'komorka-akcji komorka-akcji-zawijana' }, akcje)),
      el('div', { className: 'wydanie-meta' },
        el('span', {}, KJ.data(w.utworzono)),
        el('span', {}, KJ.bajty(w.rozmiar || 0)),
        el('span', { className: 'sha' }, 'SHA-256: ', el('code', { title: w.sha256 || '' }, skrotSha(w.sha256)), btnSha)),
      w.notatki ? el('p', { className: 'wydanie-notatki' }, w.notatki) : null);
  }

  function renderuj() {
    KJ.czysc(najnowszeWezel);
    KJ.czysc(archiwumWezel);
    const archiwumKarta = archiwumWezel.parentNode;
    if (!wydania.length) {
      najnowszeWezel.appendChild(el('div', { className: 'stan-pusty' }, 'Nie wgrano jeszcze żadnej wersji aplikacji.'));
      archiwumKarta.hidden = true;
      return;
    }
    const posortowane = [...wydania].sort((a, b) => (b.kod || 0) - (a.kod || 0));
    const najnowsze = posortowane.find((w) => w.najnowsze) || posortowane[0];
    najnowszeWezel.appendChild(wiersz(Object.assign({}, najnowsze, { najnowsze: true })));
    const reszta = posortowane.filter((w) => w !== najnowsze);
    archiwumKarta.hidden = !reszta.length;
    archiwumKarta.querySelector('summary').textContent = `Archiwum (${reszta.length})`;
    reszta.forEach((w) => archiwumWezel.appendChild(wiersz(Object.assign({}, w, { najnowsze: false }))));
    const maks = Math.max(...wydania.map((w) => w.kod || 0));
    if (!formularz.kod.value) formularz.kod.value = String(maks + 1);
    formularz.kod.placeholder = String(maks + 1);
  }

  async function zaladuj() {
    const odp = await KJ.api('wydania');
    if (odp.ok) {
      wydania = odp.wydania || [];
      renderuj();
    } else if (odp._status !== 401) {
      KJ.toast(KJ.blad(odp, 'Nie udało się pobrać listy wersji'), 'blad');
    }
  }

  function komunikat(tekst, typ) {
    formularz.komunikat.textContent = tekst || '';
    formularz.komunikat.className = 'komunikat-form' + (tekst ? ' ' + (typ || 'info') : '');
    formularz.komunikat.hidden = !tekst;
  }

  function ustawPostep(proc) {
    formularz.postepPasek.style.width = proc + '%';
    formularz.postep.setAttribute('aria-valuenow', String(proc));
    formularz.postepTekst.textContent = proc + '%';
  }

  function wyslij(e) {
    e.preventDefault();
    if (wgrywanie) return;
    const plik = formularz.plik.files[0];
    const nazwa = formularz.nazwa.value.trim();
    const kod = Number(formularz.kod.value);
    if (!plik) return komunikat('Wybierz plik APK.', 'blad');
    if (plik.size > MAX_APK) return komunikat('Plik jest większy niż 200 MB.', 'blad');
    if (!nazwa) return komunikat('Podaj nazwę wersji (np. 0.3.0).', 'blad');
    if (!Number.isInteger(kod) || kod <= 0) return komunikat('versionCode musi być dodatnią liczbą całkowitą.', 'blad');

    const url = `${KJ.API_BASE}/wydania` + KJ.qs({
      nazwa, kod, krytyczna: formularz.krytyczna.checked ? '1' : '0', notatki: formularz.notatki.value.trim()
    });
    const xhr = new XMLHttpRequest();
    xhr.open('POST', url);
    xhr.setRequestHeader('X-Admin-CSRF', KJ.stan.csrf || '');
    xhr.setRequestHeader('Content-Type', 'application/vnd.android.package-archive');
    xhr.setRequestHeader('Accept', 'application/json');
    xhr.withCredentials = true;

    wgrywanie = true;
    formularz.przycisk.disabled = true;
    formularz.postep.hidden = false;
    ustawPostep(0);
    komunikat('Wysyłanie pliku…', 'info');

    xhr.upload.onprogress = (ev) => {
      if (ev.lengthComputable) ustawPostep(Math.round((ev.loaded / ev.total) * 100));
    };
    xhr.upload.onload = () => komunikat('Plik wysłany, serwer liczy sumę kontrolną…', 'info');
    const koniec = () => { wgrywanie = false; formularz.przycisk.disabled = false; };
    xhr.onerror = () => { koniec(); formularz.postep.hidden = true; komunikat('Błąd połączenia podczas wysyłania.', 'blad'); };
    xhr.onabort = xhr.onerror;
    xhr.onload = () => {
      koniec();
      let dane = {};
      try { dane = JSON.parse(xhr.responseText); } catch { /* brak JSON */ }
      if (xhr.status === 401) {
        if (KJ.naWylogowanie) KJ.naWylogowanie('Sesja wygasła. Zaloguj się ponownie.');
        return;
      }
      if (xhr.status >= 200 && xhr.status < 300 && dane.ok !== false) {
        ustawPostep(100);
        komunikat('Wgrano wersję ' + nazwa + '.', 'ok');
        KJ.toast('Wgrano wersję ' + nazwa);
        formularz.formularz.reset();
        formularz.kod.value = '';
        setTimeout(() => { formularz.postep.hidden = true; }, 1500);
        zaladuj();
      } else {
        formularz.postep.hidden = true;
        komunikat(KJ.blad(Object.assign({ _status: xhr.status }, dane), 'Nie udało się wgrać pliku.'), 'blad');
      }
    };
    xhr.send(plik);
  }

  KJ.rejestruj({
    id: 'wersje',
    tytul: 'Wersje aplikacji',
    sciezka: 'Panel / Wersje',
    montuj(kontener) {
      const f = formularz;
      f.plik = el('input', { type: 'file', id: 'wersja-plik', accept: '.apk,application/vnd.android.package-archive', className: 'pole-tekstowe' });
      f.nazwa = el('input', { type: 'text', id: 'wersja-nazwa', className: 'pole-tekstowe', maxlength: 40, placeholder: 'np. 0.3.0', autocomplete: 'off' });
      f.kod = el('input', { type: 'number', id: 'wersja-kod', className: 'pole-tekstowe', min: 1, step: 1, inputmode: 'numeric', placeholder: 'versionCode' });
      f.notatki = el('textarea', { id: 'wersja-notatki', className: 'pole-tekstowe', rows: 3, maxlength: 2000, placeholder: 'Co nowego w tej wersji' });
      f.krytyczna = el('input', { type: 'checkbox', id: 'wersja-krytyczna' });
      f.przycisk = el('button', { type: 'submit', className: 'btn btn-glowny' }, 'Wgraj APK');
      f.postepPasek = el('div', { className: 'postep-pasek' });
      f.postepTekst = el('span', { className: 'postep-tekst' }, '0%');
      f.postep = el('div', { className: 'postep', role: 'progressbar', 'aria-valuemin': '0', 'aria-valuemax': '100', 'aria-valuenow': '0', hidden: true },
        el('div', { className: 'postep-tor' }, f.postepPasek), f.postepTekst);
      f.komunikat = el('div', { className: 'komunikat-form', role: 'status', hidden: true });
      const grupa = (et, input) => el('div', { className: 'pole-grupa' }, el('label', { className: 'etykieta-pola', htmlFor: input.id }, et), input);

      f.formularz = el('form', { className: 'karta-pulpitu wersje-formularz', novalidate: true, onSubmit: wyslij },
        el('div', { className: 'karta-glowa' }, el('div', { className: 'karta-glowa-tekst' },
          el('h3', { className: 'karta-tytul' }, 'Wgraj nową wersję APK'),
          el('p', { className: 'karta-opis' }, 'Najnowsza wersja to ta z największym versionCode. Starsze trafiają do archiwum.'))),
        el('div', { className: 'karta-wnetrze' },
          grupa('Plik APK (maks. 200 MB)', f.plik),
          el('div', { className: 'siatka-dwa-pola' }, grupa('Nazwa wersji', f.nazwa), grupa('versionCode', f.kod)),
          grupa('Notatki do wydania', f.notatki),
          el('label', { className: 'opcja-checkbox' }, f.krytyczna,
            el('span', { className: 'checkbox-tekst' },
              el('strong', {}, 'Krytyczna'),
              el('small', {}, 'Starsze wersje tracą funkcje sieciowe (aplikacja pokaże mocniejszy komunikat).'))),
          f.postep, f.komunikat,
          el('div', {}, f.przycisk)));

      najnowszeWezel = el('div', { className: 'karta-wnetrze' });
      archiwumWezel = el('div', { className: 'karta-wnetrze' });
      kontener.append(
        f.formularz,
        el('div', { className: 'karta-pulpitu' },
          el('div', { className: 'karta-glowa' }, el('div', { className: 'karta-glowa-tekst' }, el('h3', { className: 'karta-tytul' }, 'Aktualna wersja'))),
          najnowszeWezel),
        el('details', { className: 'karta-pulpitu archiwum' },
          el('summary', { className: 'archiwum-naglowek' }, 'Archiwum'),
          archiwumWezel));
    },
    pokaz() { zaladuj(); }
  });
})();
