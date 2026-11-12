'use strict';
// KaucJuż – strona regulaminu: pobiera treść z API i renderuje ją przez KaucMd (z ucieczką HTML).
(function () {
  const meta = document.getElementById('regulamin-meta');
  const tresc = document.getElementById('regulamin-tresc');
  const blad = document.getElementById('regulamin-blad');

  function pokazBlad(tekst) {
    meta.textContent = '';
    blad.textContent = tekst;
    blad.hidden = false;
  }

  function dataPl(ts) {
    const d = new Date(ts);
    if (isNaN(d.getTime())) return '';
    return d.toLocaleDateString('pl-PL', { day: 'numeric', month: 'long', year: 'numeric' });
  }

  fetch('/api/v1/regulamin', { headers: { Accept: 'application/json' } })
    .then((odp) => odp.json().then((dane) => ({ odp, dane })))
    .then(({ odp, dane }) => {
      if (!odp.ok || !dane || !dane.ok || typeof dane.md !== 'string') {
        pokazBlad('Nie udało się wczytać regulaminu. Spróbuj ponownie później.');
        return;
      }
      // wynik KaucMd.render zawiera wyłącznie znaczniki wygenerowane przez renderer
      tresc.innerHTML = window.KaucMd.render(dane.md);
      const czesci = ['Wersja ' + dane.wersja];
      const data = dane.zmieniono ? dataPl(dane.zmieniono) : '';
      if (data) czesci.push('obowiązuje od ' + data);
      meta.textContent = czesci.join(' · ');
    })
    .catch(() => pokazBlad('Nie udało się połączyć. Sprawdź internet i spróbuj ponownie.'));
})();
