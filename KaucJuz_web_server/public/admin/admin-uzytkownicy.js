'use strict';
/** KaucJuż – panel: sekcja Użytkownicy. */
(function () {
  const KJ = window.KJ;
  const el = KJ.el;
  let lista = null;

  async function blokada(u) {
    const nowy = !u.zablokowany;
    if (nowy) {
      const tak = await KJ.potwierdz({
        tytul: 'Zablokowanie konta',
        tekst: `Zablokować konto ${u.emailMaska}? Użytkownik zostanie wylogowany i nie zaloguje się ponownie.`,
        przycisk: 'Zablokuj'
      });
      if (!tak) return;
    }
    const odp = await KJ.api(`uzytkownicy/${encodeURIComponent(u.id)}/blokada`, { method: 'POST', body: { zablokowany: nowy } });
    if (odp.ok) {
      KJ.toast(nowy ? 'Konto zostało zablokowane' : 'Konto zostało odblokowane');
      lista.przeladuj();
    } else {
      KJ.toast(KJ.blad(odp, 'Nie udało się zmienić blokady konta'), 'blad');
    }
  }

  async function wyloguj(u) {
    const tak = await KJ.potwierdz({
      tytul: 'Wylogowanie użytkownika',
      tekst: `Wylogować konto ${u.emailMaska} ze wszystkich urządzeń?`,
      przycisk: 'Wyloguj',
      ostrzezenie: false
    });
    if (!tak) return;
    const odp = await KJ.api(`uzytkownicy/${encodeURIComponent(u.id)}/wyloguj`, { method: 'POST' });
    if (odp.ok) KJ.toast('Wylogowano użytkownika ze wszystkich sesji');
    else KJ.toast(KJ.blad(odp, 'Nie udało się wylogować użytkownika'), 'blad');
  }

  async function usun(u) {
    const tak = await KJ.potwierdz({
      tytul: 'Usunięcie konta',
      tekst: `Operacja nieodwracalna. Trwale usunie konto ${u.emailMaska}, wszystkie jego bony, udostępnienia i sesje.`,
      przycisk: 'Trwale usuń konto',
      slowo: 'USUŃ'
    });
    if (!tak) return;
    const odp = await KJ.api(`uzytkownicy/${encodeURIComponent(u.id)}`, { method: 'DELETE' });
    if (odp.ok) {
      KJ.toast('Konto zostało usunięte');
      lista.przeladuj();
    } else {
      KJ.toast(KJ.blad(odp, 'Nie udało się usunąć użytkownika'), 'blad');
    }
  }

  async function zmienRange(u) {
    const nadaj = u.ranga !== 'admin';
    const tak = await KJ.potwierdz({
      tytul: nadaj ? 'Nadanie rangi admina' : 'Odebranie rangi admina',
      tekst: nadaj
        ? `Nadać ${u.emailMaska} rangę admina? Zyska dostęp do panelu administratora.`
        : `Odebrać ${u.emailMaska} rangę admina? Straci dostęp do panelu.`,
      przycisk: nadaj ? 'Nadaj admina' : 'Odbierz admina',
      ostrzezenie: !nadaj
    });
    if (!tak) return;
    const odp = await KJ.api(`uzytkownicy/${encodeURIComponent(u.id)}/ranga`, { method: 'POST', body: { ranga: nadaj ? 'admin' : 'user' } });
    if (odp.ok) {
      KJ.toast(nadaj ? 'Nadano rangę admina' : 'Odebrano rangę admina');
      lista.przeladuj();
    } else {
      KJ.toast(KJ.blad(odp, 'Nie udało się zmienić rangi'), 'blad');
    }
  }

  function renderuj(wiersze, cel) {
    const jestOwnerem = KJ.stan.ja && KJ.stan.ja.ranga === 'owner';
    const mojeId = KJ.stan.ja && KJ.stan.ja.id;
    cel.appendChild(KJ.tabela([
      { naglowek: 'E-mail (maska)', render: (u) => el('span', { className: 'pogrubienie' }, u.emailMaska || '—') },
      { naglowek: 'Ranga', render: (u) => KJ.rangaBadge(u.ranga) },
      {
        naglowek: 'ID',
        klasa: 'kol-id',
        render: (u) => el('span', { className: 'id-skrocony' }, (u.id || '').slice(0, 8),
          el('button', {
            type: 'button', className: 'btn-kopiuj', title: 'Kopiuj pełne ID', 'aria-label': 'Kopiuj pełne ID użytkownika',
            onClick: () => KJ.kopiuj(u.id, 'Skopiowano ID')
          }, '⧉'))
      },
      { naglowek: 'Utworzono', render: (u) => KJ.data(u.utworzono) },
      { naglowek: 'Ostatnio aktywny', render: (u) => KJ.data(u.ostatnioAktywny) },
      { naglowek: 'Bony', klasa: 'kol-liczba', render: (u) => KJ.liczba(u.bonow || 0) },
      { naglowek: 'Aktywne zł', klasa: 'kol-kwota', render: (u) => KJ.zl(u.aktywnychGr || 0) },
      { naglowek: 'Linki', klasa: 'kol-liczba', render: (u) => KJ.liczba(u.udostepnien || 0) },
      { naglowek: 'Status', render: (u) => u.zablokowany ? KJ.badge('Zablokowany', 'czerwony') : KJ.badge('Aktywny', 'zielony') },
      {
        naglowek: 'Akcje',
        klasa: 'kol-akcje',
        render: (u) => {
          const akcje = [
            KJ.przyciskTabeli(u.zablokowany ? 'Odblokuj' : 'Zablokuj', u.zablokowany ? '' : 'ostrzezenie', () => blokada(u)),
            KJ.przyciskTabeli('Wyloguj', '', () => wyloguj(u), 'Wyloguj ze wszystkich urządzeń')
          ];
          if (jestOwnerem && u.ranga !== 'owner' && u.id !== mojeId) {
            akcje.push(KJ.przyciskTabeli(u.ranga === 'admin' ? 'Odbierz admina' : 'Nadaj admina', '', () => zmienRange(u)));
          }
          if (u.ranga !== 'owner' && u.id !== mojeId) akcje.push(KJ.przyciskTabeli('Usuń', 'koral', () => usun(u)));
          return el('div', { className: 'komorka-akcji komorka-akcji-zawijana' }, akcje);
        }
      }
    ], wiersze));
  }

  KJ.rejestruj({
    id: 'uzytkownicy',
    tytul: 'Konta użytkowników',
    sciezka: 'Panel / Użytkownicy',
    montuj(kontener) {
      lista = KJ.lista({
        endpoint: 'uzytkownicy',
        klucz: 'uzytkownicy',
        szukaj: 'E-mail lub początek ID',
        rzeczownik: 'kont',
        pusty: 'Brak użytkowników spełniających kryteria.',
        filtry: [
          { nazwa: 'ranga', etykieta: 'Ranga', typ: 'select', opcje: [['', 'Wszystkie'], ['user', 'Użytkownik'], ['admin', 'Admin'], ['owner', 'Właściciel']] },
          { nazwa: 'zablokowany', etykieta: 'Blokada', typ: 'select', opcje: [['', 'Wszystkie'], ['0', 'Aktywne'], ['1', 'Zablokowane']] },
          { nazwa: 'aktywny', etykieta: 'Aktywność', typ: 'select', opcje: [['', 'Dowolna'], ['7', 'Ostatnie 7 dni'], ['30', 'Ostatnie 30 dni'], ['90', 'Ostatnie 90 dni']] },
          { nazwa: 'od', etykieta: 'Utworzono od', typ: 'date' },
          { nazwa: 'do', etykieta: 'Utworzono do', typ: 'date' }
        ],
        render: renderuj
      });
      kontener.appendChild(lista.wezel);
    },
    pokaz(par) {
      if (par) lista.ustawFiltry(par, true);
      else lista.przeladuj();
    },
    szukaj() { if (lista) lista.focusSzukaj(); }
  });
})();
