'use strict';
/**
 * KaucJuż – panel administratora: uruchomienie, logowanie, nawigacja po sekcjach, skróty klawiszowe.
 * Sekcje rejestrują się same (KJ.rejestruj) w plikach admin-*.js, ładowanych przed tym plikiem.
 */
(function () {
  const KJ = window.KJ;
  const $ = (id) => document.getElementById(id);

  const KOLEJNOSC = ['pulpit', 'uzytkownicy', 'sieci', 'zdjecia', 'zgloszenia', 'regulamin', 'wersje', 'testerzy'];
  const SKROTY = { p: 'pulpit', u: 'uzytkownicy', s: 'sieci', z: 'zdjecia', g: 'zgloszenia', r: 'regulamin', w: 'wersje', t: 'testerzy' };

  const zamontowane = {};
  let routeSeq = 0;
  let akordG = false;
  let timerAkordu = null;

  // ---------- Ekrany ----------
  function pokazLogowanie(komunikat) {
    zamknijWszystko();
    $('ekran-logowanie').hidden = false;
    $('ekran-panel').hidden = true;
    const k = $('komunikat-logowanie');
    if (komunikat) { k.textContent = komunikat; k.hidden = false; } else { k.hidden = true; }
    $('haslo-admina').value = '';
    setTimeout(() => ($('email-admina').value ? $('haslo-admina') : $('email-admina')).focus(), 50);
    const aktywna = KJ.sekcje[KJ.stan.aktywnaSekcja];
    if (aktywna && aktywna.ukryj) aktywna.ukryj();
    KJ.stan.aktywnaSekcja = null;
  }

  function zamknijWszystko() {
    document.querySelectorAll('.modal-tlo:not([hidden])').forEach((m) => { m._przyZamknieciu = null; m.hidden = true; });
    KJ.otwartyModal = null;
    const w = $('weryfikacja');
    if (w) w.hidden = true;
    document.body.classList.remove('weryfikacja-otwarta');
    KJ.weryfikacjaOtwarta = false;
  }

  function zresetujSekcje() {
    KOLEJNOSC.forEach((id) => {
      const k = $('sekcja-' + id);
      if (k) KJ.czysc(k);
      delete zamontowane[id];
    });
  }

  function ustawJa(ja) {
    KJ.stan.ja = ja || null;
    const info = $('ja-info');
    KJ.czysc(info);
    if (ja) {
      info.append(KJ.el('span', { className: 'ja-email' }, ja.emailMaska || '—'), KJ.rangaBadge(ja.ranga));
    }
    const boczny = $('ja-ranga-boczny');
    boczny.textContent = ja && ja.ranga === 'owner' ? 'WŁAŚCICIEL' : 'ADMIN';
  }

  function pokazPanel() {
    $('ekran-logowanie').hidden = true;
    $('ekran-panel').hidden = false;
    ustawJa(KJ.stan.ja);
    nawiguj();
  }

  KJ.naWylogowanie = function (komunikat) {
    KJ.stan.csrf = null;
    KJ.stan.zalogowany = false;
    ustawJa(null);
    zresetujSekcje();
    pokazLogowanie(komunikat);
  };

  // ---------- Logowanie ----------
  async function sprawdzSesje() {
    const odp = await KJ.api('sesja');
    if (odp && odp.ok && odp.csrf) {
      KJ.stan.csrf = odp.csrf;
      KJ.stan.zalogowany = true;
      KJ.stan.ja = odp.ja || null;
      pokazPanel();
    } else {
      pokazLogowanie();
    }
  }

  async function zaloguj(e) {
    e.preventDefault();
    const k = $('komunikat-logowanie');
    const btn = $('btn-zaloguj');
    const email = $('email-admina').value.trim();
    const haslo = $('haslo-admina').value;
    k.hidden = true;
    if (!email || !haslo) {
      k.textContent = 'Podaj adres e-mail i hasło.';
      k.hidden = false;
      return;
    }
    btn.disabled = true;
    try {
      const odp = await KJ.api('logowanie', { method: 'POST', body: { email, haslo } });
      if (odp.ok && odp.csrf) {
        KJ.stan.csrf = odp.csrf;
        KJ.stan.zalogowany = true;
        KJ.stan.ja = odp.ja || null;
        $('haslo-admina').value = '';
        KJ.toast('Zalogowano do panelu administratora');
        pokazPanel();
      } else {
        let t = KJ.blad(odp, 'Nie udało się zalogować.');
        if (odp._status === 401) t = 'Nieprawidłowy e-mail lub hasło albo brak uprawnień administratora.';
        else if (odp._status === 429) t = 'Za dużo prób logowania. Spróbuj za 15 minut.';
        else if (odp._status === 404) t = 'Panel jest wyłączony (brak skonfigurowanego właściciela).';
        k.textContent = t;
        k.hidden = false;
      }
    } finally {
      btn.disabled = false;
    }
  }

  async function wyloguj() {
    await KJ.api('wylogowanie', { method: 'POST' });
    window.location.hash = '';
    KJ.naWylogowanie('Wylogowano z panelu.');
    KJ.toast('Wylogowano z sesji administratora', 'info');
  }

  // ---------- Nawigacja ----------
  async function nawiguj() {
    if (!KJ.stan.zalogowany) return;
    let id = (window.location.hash || '').replace(/^#/, '').toLowerCase();
    if (!KOLEJNOSC.includes(id) || !KJ.sekcje[id]) {
      window.location.hash = '#pulpit';
      return;
    }
    const moje = ++routeSeq;
    const poprzednia = KJ.stan.aktywnaSekcja;
    if (poprzednia && poprzednia !== id && KJ.sekcje[poprzednia] && KJ.sekcje[poprzednia].ukryj) KJ.sekcje[poprzednia].ukryj();
    KJ.stan.aktywnaSekcja = id;

    document.querySelectorAll('.nav-link').forEach((a) => {
      const aktywny = a.dataset.sekcja === id;
      a.classList.toggle('aktywny', aktywny);
      if (aktywny) a.setAttribute('aria-current', 'page'); else a.removeAttribute('aria-current');
      if (aktywny && a.scrollIntoView) a.scrollIntoView({ block: 'nearest', inline: 'center' });
    });
    const def = KJ.sekcje[id];
    $('sciezka-nawigacji').textContent = def.sciezka;
    $('tytul-widoku').textContent = def.tytul;
    document.title = `${def.tytul} – KaucJuż – Panel`;
    KOLEJNOSC.forEach((s) => { $('sekcja-' + s).hidden = s !== id; });

    if (!zamontowane[id]) {
      zamontowane[id] = true;
      try {
        await def.montuj($('sekcja-' + id));
      } catch (blad) {
        zamontowane[id] = false;
        KJ.toast('Nie udało się zbudować widoku sekcji.', 'blad');
        console.error(blad);
        return;
      }
    }
    if (moje !== routeSeq) return; // użytkownik zdążył przejść gdzie indziej
    def.pokaz(KJ.pobierzParametry(id));
    window.scrollTo({ top: 0 });
  }
  KJ.odswiezSekcje = nawiguj;

  // ---------- Klawiatura ----------
  function wPolu(e) {
    const t = e.target;
    return t && (/^(INPUT|SELECT|TEXTAREA)$/.test(t.tagName) || t.isContentEditable);
  }

  document.addEventListener('keydown', (e) => {
    if (e.key === 'Tab') KJ.pulapkaTab(e);

    if (e.key === 'Escape') {
      if (KJ.otwartyModal) { KJ.zamknijModal(); return; }
      if (KJ.weryfikacjaOtwarta && KJ.zamknijWeryfikacje) { KJ.zamknijWeryfikacje(); return; }
    }

    if (!KJ.stan.zalogowany || KJ.otwartyModal || KJ.weryfikacjaOtwarta || wPolu(e) || e.ctrlKey || e.metaKey || e.altKey) return;

    if (e.key === '?') { e.preventDefault(); KJ.otworzModal($('modal-skroty')); return; }
    if (e.key === '/') {
      const sek = KJ.sekcje[KJ.stan.aktywnaSekcja];
      if (sek && sek.szukaj) { e.preventDefault(); sek.szukaj(); }
      return;
    }
    if (akordG) {
      const cel = SKROTY[e.key.toLowerCase()];
      akordG = false;
      clearTimeout(timerAkordu);
      if (cel) { e.preventDefault(); window.location.hash = '#' + cel; }
      return;
    }
    if (e.key === 'g') {
      akordG = true;
      clearTimeout(timerAkordu);
      timerAkordu = setTimeout(() => { akordG = false; }, 1200);
    }
  });

  // ---------- Start ----------
  let uruchomione = false;
  document.addEventListener('DOMContentLoaded', init);
  if (document.readyState !== 'loading') init();
  function init() {
    if (uruchomione) return;
    uruchomione = true;
    $('form-logowanie').addEventListener('submit', zaloguj);
    $('btn-wyloguj').addEventListener('click', wyloguj);
    $('btn-otworz-skroty').addEventListener('click', () => KJ.otworzModal($('modal-skroty')));
    window.addEventListener('hashchange', nawiguj);
    document.addEventListener('click', (e) => {
      const z = e.target.closest('[data-zamknij-modal]');
      if (z) { KJ.zamknijModal(z.closest('.modal-tlo')); return; }
      // kliknięcie w tło modala (poza kartą) zamyka okno
      if (e.target.classList && e.target.classList.contains('modal-tlo')) KJ.zamknijModal(e.target);
    });
    sprawdzSesje();
  }
})();
