'use strict';
/**
 * KaucJuż – mały, bezpieczny renderer Markdown.
 * Obsługa: nagłówki #–####, akapity, **pogrubienie**, *kursywa*, `kod`, bloki ```kod```,
 * listy punktowane i numerowane, cytaty >, linie ---, linki [tekst](http/https/mailto).
 * Cały HTML z wejścia jest zamieniany na tekst PRZED parsowaniem, więc wynik zawiera
 * wyłącznie znaczniki wygenerowane tutaj.
 * Użycie: KaucMd.render(markdown) -> string HTML (wstawiać przez innerHTML kontenera).
 */
(function (glob) {
  function ucieknij(s) {
    return s
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;')
      .replace(/'/g, '&#39;');
  }

  const ZNAK = '\u0000';

  // Tekst w linii (już po ucieczce HTML).
  function inline(tekst) {
    const skrytka = [];
    const schowaj = (html) => {
      skrytka.push(html);
      return ZNAK + (skrytka.length - 1) + ZNAK;
    };

    // 1. kod w linii (zawartość nie jest dalej przetwarzana)
    let t = tekst.replace(/`([^`]+)`/g, (_, kod) => schowaj('<code>' + kod + '</code>'));

    // 2. linki – tylko http, https, mailto
    t = t.replace(/\[([^\]]+)\]\(([^)\s]+)\)/g, (calosc, etykieta, adres) => {
      if (!/^(https?:\/\/|mailto:)[^\s]+$/i.test(adres)) return calosc;
      const rel = /^mailto:/i.test(adres) ? '' : ' target="_blank" rel="noopener noreferrer"';
      return schowaj('<a href="' + adres + '"' + rel + '>' + wyroznienia(etykieta) + '</a>');
    });

    // 3. pogrubienie i kursywa
    t = wyroznienia(t);

    // 4. przywrócenie ukrytych fragmentów (kod może siedzieć w linku)
    let guard = 0;
    while (t.indexOf(ZNAK) !== -1 && guard++ < 5) {
      t = t.replace(new RegExp(ZNAK + '(\\d+)' + ZNAK, 'g'), (_, i) => skrytka[Number(i)] || '');
    }
    return t.split(ZNAK).join('');
  }

  function wyroznienia(t) {
    return t
      .replace(/\*\*([^\s*](?:[^*]*[^\s*])?)\*\*/g, '<strong>$1</strong>')
      .replace(/\*([^\s*](?:[^*]*[^\s*])?)\*/g, '<em>$1</em>');
  }

  const RE_NAGLOWEK = /^(#{1,4})\s+(.*)$/;
  const RE_HR = /^\s*([-*_])(?:\s*\1){2,}\s*$/;
  const RE_UL = /^\s{0,3}[-*+]\s+(.*)$/;
  const RE_OL = /^\s{0,3}\d{1,9}[.)]\s+(.*)$/;
  const RE_CYTAT = /^\s{0,3}&gt;\s?(.*)$/;
  const RE_KOD = /^\s{0,3}```/;

  function render(md) {
    if (md == null) return '';
    const tekst = ucieknij(String(md).split(ZNAK).join('').replace(/\r\n?/g, '\n'));
    const linie = tekst.split('\n');
    const wynik = [];
    let i = 0;

    const zaczynaBlok = (l) =>
      RE_NAGLOWEK.test(l) || RE_HR.test(l) || RE_UL.test(l) || RE_OL.test(l) || RE_CYTAT.test(l) || RE_KOD.test(l);

    while (i < linie.length) {
      const l = linie[i];

      if (/^\s*$/.test(l)) { i++; continue; }

      // blok kodu
      if (RE_KOD.test(l)) {
        const kod = [];
        i++;
        while (i < linie.length && !RE_KOD.test(linie[i])) { kod.push(linie[i]); i++; }
        i++; // zamykający ```
        wynik.push('<pre><code>' + kod.join('\n') + '</code></pre>');
        continue;
      }

      let m = l.match(RE_NAGLOWEK);
      if (m) {
        const poz = m[1].length;
        wynik.push('<h' + poz + '>' + inline(m[2].replace(/\s+#+\s*$/, '').trim()) + '</h' + poz + '>');
        i++;
        continue;
      }

      if (RE_HR.test(l)) { wynik.push('<hr>'); i++; continue; }

      // cytat
      if (RE_CYTAT.test(l)) {
        const czesci = [];
        while (i < linie.length && RE_CYTAT.test(linie[i])) {
          czesci.push(linie[i].match(RE_CYTAT)[1]);
          i++;
        }
        wynik.push('<blockquote>' + render(czesci.join('\n').replace(/&gt;/g, '>').replace(/&lt;/g, '<').replace(/&quot;/g, '"').replace(/&#39;/g, "'").replace(/&amp;/g, '&')) + '</blockquote>');
        continue;
      }

      // listy
      const czyUl = RE_UL.test(l);
      if (czyUl || RE_OL.test(l)) {
        const re = czyUl ? RE_UL : RE_OL;
        const pozycje = [];
        while (i < linie.length) {
          const mm = linie[i].match(re);
          if (mm) {
            pozycje.push(mm[1]);
            i++;
          } else if (/^\s{2,}\S/.test(linie[i]) && pozycje.length && !zaczynaBlok(linie[i])) {
            pozycje[pozycje.length - 1] += ' ' + linie[i].trim(); // ciąg dalszy pozycji
            i++;
          } else {
            break;
          }
        }
        const znacznik = czyUl ? 'ul' : 'ol';
        wynik.push('<' + znacznik + '>' + pozycje.map((p) => '<li>' + inline(p) + '</li>').join('') + '</' + znacznik + '>');
        continue;
      }

      // akapit
      const akapit = [];
      while (i < linie.length && !/^\s*$/.test(linie[i]) && (akapit.length === 0 || !zaczynaBlok(linie[i]))) {
        akapit.push(linie[i].trim());
        i++;
      }
      wynik.push('<p>' + akapit.map(inline).join('\n') + '</p>');
    }

    return wynik.join('\n');
  }

  glob.KaucMd = { render: render };
})(typeof window !== 'undefined' ? window : globalThis);
