# KaucJuż – specyfikacja wyglądu strony WWW (do odtworzenia w Figmie)

Źródło: `KaucJuz_web_server/public/` (stan z 2026-11-18, wersja 0.3). Dokument opisuje wygląd na podstawie kodu CSS, HTML i JS. Wartości są przepisane dokładnie z plików; tam, gdzie wygląd zależy od danych z serwera lub od daty, zaznaczono to wprost.

Ramki do odtworzenia:
- **Desktop: 1440 px** (treść ograniczona do `max-width` podanych przy stronach, zwykle 1120 px, wyśrodkowana).
- **Mobile: 390 px** (16 px marginesu z obu stron, bez poziomego przewijania strony).

Motyw: domyślnie jasny. Ciemny motyw włącza się przez `prefers-color-scheme: dark`. W Figmie należy zrobić dwa tryby kolorów (Light / Dark) na zmiennych.

---

## 1. Tokeny

### 1.1 Kolory (HEX)

Wartości z `css/style.css` (`:root`), tę samą paletę mają `css/otworz.css`, `css/u.css` i `admin/admin.css` (panel ma kilka dodatkowych tokenów, patrz niżej).

| Token (CSS) | Nazwa w Figmie (proponowana) | Jasny | Ciemny | Użycie |
|---|---|---|---|---|
| `--tlo` | Tło / Strona | `#F3F9F6` | `#0B1712` | tło strony, tło kart w „przyciskach miękkich” |
| `--pow` | Tło / Powierzchnia | `#FFFFFF` | `#14241C` | karty, pola, nagłówki |
| `--tusz` | Tekst / Główny | `#0C2419` | `#EFFAF4` | tekst, ikony |
| `--pom` | Tekst / Drugorzędny | `#587066` | `#9DB5A9` | opisy, etykiety |
| `--linia` | Obrys / Linia | `#E2ECE7` | `#21362B` | obrysy, separatory, tory postępu |
| `--zielen` | Akcent / Zieleń | `#16D67A` | `#16D67A` | kropki, kreski, pierwszy stop gradientu |
| `--turkus` | Akcent / Turkus | `#0FC7A0` | `#0FC7A0` | drugi stop gradientu |
| `--zielen-tekst` | Zieleń / Tekst | `#007A47` | `#2BE58C` | tekst linków, aktywne pozycje menu |
| `--mieta` | Zieleń / Tło jasne | `#DDF9EB` | `#123B29` | aktywna pozycja, odznaki „ok” |
| `--slonce` | Żółty / Pełny | `#FFC22E` | `#FFC22E` | pasek „kończy się” w statystykach |
| `--slonce-tlo` | Żółty / Tło | `#FFF3CF` | `rgba(255,207,92,.16)` | ostrzeżenia |
| `--slonce-tekst` | Żółty / Tekst | `#8A5A00` | `#FFCF5C` | tekst ostrzeżeń |
| `--koral` | Koral / Pełny | `#FF5C5C` | `#FF5C5C` | przycisk „Usuń”, przeterminowane (pasek) |
| `--koral-tlo` | Koral / Tło | `#FFE6E4` | `rgba(255,138,128,.16)` | błędy, przeterminowane |
| `--koral-tekst` | Koral / Tekst | `#C4202B` | `#FF8A80` | tekst błędów |
| `--blekit` | Błękit / Pełny | `#2E7BFF` | `#2E7BFF` | pasek „wykorzystane” (stat.) |
| `--blekit-tlo` | Błękit / Tło | `#E3EEFF` | `rgba(122,176,255,.16)` | przycisk „Udostępnij”, odznaki info |
| `--blekit-tekst` | Błękit / Tekst | `#1B5FD0` | `#7AB0FF` | tekst info |
| `--ink` | Tekst na zieleni | `#0C2419` | `#0C2419` | napisy na gradiencie (zawsze tusz) |
| `--pole` | Tło pola | `#F3F9F6` | `#0B1712` | pola formularzy (strona) |
| `--telefon` | Ramka telefonu | `#0C2419` | `#050C09` | obudowa telefonu w demo |

Gradient marki (`--grad`): liniowy, 135°, `#16D67A` 0% → `#0FC7A0` 100%. Używany na przyciskach głównych, numerach kroków, awatarach zespołu, wypełnieniu suwaka i paskach.

Dodatkowe kolory stałe (nie zmieniają się w ciemnym motywie):
- `#009E5A` – „Już” w logotypie w treści i kolor linii ramki animacji ładowania (jasny). W ciemnym: `#16D67A`.
- `#00A862` → `#007A47` – gradient tekstu w nagłówku hero (jasny). W ciemnym: pełny `--grad`.
- `#007A47` – tło awatara „K” w karcie nadawcy (u.html); domyślny kolor sieci w panelu.
- `#00A862` – akcent checkboxa zgody.
- Marki sieci (awatary w demo i na stronie głównej): Biedronka `#E30613`, Lidl `#0050AA`, Kaufland `#E10915`, Żabka `#00843D`, Auchan `#D2232A`. Litery: B, L, K, Ż, A.
- Ekran telefonu w demo (zawartość kodu kreskowego/QR): tło obszaru kodu `#FFFFFF`, kolor kodu `#000000`, „WYKORZYSTANY” `#3D4F47` na białej nakładce `rgba(255,255,255,.92)`.
- Ekran skanowania (demo): gradient tła `#1C3328 → #0F1F17` (160°), kartka `#F7F7F2`, linie kartki `#CFD5CF`.
- Tło sceny weryfikacji zdjęć w panelu: `#0A1410`; podgląd zdjęcia `#030806`; overlay: `rgba(5,15,10,.5)` (arkusz), `rgba(5,15,10,.65)` (modal), `rgba(3,10,7,.92)` (lightbox).
- Logo panelu i pola kolorów zdjęć (weryfikacja): Sieć `#2E7BFF`, Kwota `#16D67A`, Data wydania `#FFC22E`, Termin `#FF5C5C`, Kod `#A855F7`.
- Ikona aplikacji (`img/ikona.svg`): tło `#16D67A`, znak `#0C2419`.
- Logotyp „Rupary” w sekcji twórców: kwadrat `#0F766E` z zaokrągleniem 8/32, znak biały.

Tokeny specyficzne dla panelu administratora (`admin/admin.css`):

| Token | Jasny | Ciemny |
|---|---|---|
| `--pow-wzniesiona` | `#FFFFFF` | `#1A3025` |
| `--linia-ciemniejsza` | `#D0E0D8` | `#2D483A` |
| `--pole` | `#F8FCFA` | `#0E1F17` |
| `--pole-hover` | `#EEF5F1` | `#162E23` |
| `--mieta-hover` | `#CEF5DF` | `#174C34` |
| `--ink` | `#0C2419` | `#0C2419` |


### 1.2 Typografia

- **Rodzina:** Lato (pliki w `fonts/`: `Lato-Regular.ttf` 400, `Lato-Bold.ttf` 700, `Lato-Black.ttf` 900). Brak kursywy. Fallback: system-ui.
- **Wagi używane:** 400 (tekst podstawowy, meta), 700 (przyciski, etykiety, linki), 900 (nagłówki, kwoty, liczby).
- **Pojedyncza czcionka monospace** (kody, identyfikatory, SHA): `Consolas`, `Courier New`, `ui-monospace` (fallback). W Figmie: Consolas, jeśli dostępny, inaczej Courier New.

Skala (strona główna, `html` / `body`: 17 px, `line-height` 1.55):

| Styl | Rozmiar | Waga | Line-height | Uwagi |
|---|---|---|---|---|
| H1 (hero) | `clamp(34px, 6vw, 56px)` → 56 px desktop, 34 px mobile | 900 | 1.08 | `letter-spacing: -0.5px` |
| Teza (czym jest) | `clamp(26px, 4.5vw, 40px)` → 40 / 26 px | 900 | 1.15 | `letter-spacing: -0.3px`, max 760 px |
| H2 sekcji | `clamp(26px, 4vw, 34px)` → 34 / 26 px | 900 | 1.15 | margin-bottom 10 px |
| H3 | 19 px | 700 | – | margin-bottom 6 px |
| Lead | 18 px | 400 | 1.55 | kolor `--pom`, max 640 px |
| Tekst hero | 19 px | 400 | 1.55 | kolor `--pom`, max 520 px |
| Tekst podstawowy | 17 px | 400 | 1.55 | |
| Przycisk | 16 px (`.btn`), 14 px (`.btn.maly`) | 700 | – | |
| Nazwa tworcy | 18 px | 900 | – | |
| Opis tworcy / sekcje | 15 px | 400 | 1.35 | kolor `--pom` |
| Stopka | 15 px (zastrzeżenie 14 px) | 400 | – | kolor `--pom` |
| Badge | 12 px | 700 | – | |
| Etykieta pola | 14 px | 700 | – | |

Skala demo (telefon, `font-size: 14px`, `line-height: 1.35`):
- Tytuł ekranu (appbar) – 20 px, waga 700 (h3), wyśrodkowany.
- Kwota w hero – 42 px / 900 (`.d-hero .kw`), dopisek „zł” 22 px.
- Kwota w karcie bonu – 27 px / 900 (`.d-glowa .kwota`).
- Wartość w wierszu bonu – 20 px / 900.
- Nazwa sieci w wierszu – 16 px / 700; meta – 12 px / 400 (pom).
- Etykiety statystyk – 11 px / 700; wartości – 14 px / 900.
- Pigułki filtrów – 13 px / 700.
- Nawigacja dolna – 11 px / 700.
- Status bar – 13 px / 700.
- Toast – 13 px / 700.

Skala panelu admina (`html { font-size: 14px; line-height: 1.45 }`):
- Nagłówek widoku (`.glowny-naglowek`) – 18 px / 900.
- Ścieżka (`.sciezka-nawigacji`) – 11 px / 700, WIELKIE LITERY, `letter-spacing: .5px`.
- Tytuł karty – 16 px / 900; opis karty – 12 px / 400.
- Kafel – tytuł 12 px / 700 WIELKIE LITERY; liczba główna 26 px / 900 (`tabular-nums`).
- Tekst przycisków – 13 px (standard), 12 px (`.btn-maly`), 11 px (`.btn-tabela`).
- Pola – 13 px (tekst), etykiety 12 px / 700, podpowiedzi 11 px, błędy 11 px / 700.
- Nagłówki tabeli – 11 px / 900 WIELKIE LITERY, `letter-spacing: .4px`; komórki – 13 px.
- Menu boczne – 13 px / 700; skróty 11 px; stopka paska bocznego 11–12 px.
- Logowanie: tytuł 24 px / 900; opis 13 px.
- Modal: tytuł 16 px / 900; pola 13 px.

### 1.3 Zaokrąglenia

| Token / element | Wartość |
|---|---|
| Karta (strona główna: `.karta`) | 22 px |
| Karta portfela (hero) | 28 px |
| Karta w demo (hero, pola, kod, wiersze) | 24 px (hero, kod), 18 px (pole), 20 px (wiersz bonu) |
| Przycisk (strona) | 16 px; mały – 14 px |
| Pole tekstowe (strona) | 14 px |
| Telefon (obudowa) | 46 px |
| Ekran telefonu | 38 px |
| Karta w otworz.html | 24 px |
| Karta w u.html | 20 px; wewnętrzne 14–16 px |
| Panel: `--radius-karty` | 14 px (karty, kafle, tabele) |
| Panel: `--radius-elementu` | 8 px (przyciski, pola, nawigacja) |
| Panel: małe przyciski, tabelowe | 5–6 px |
| Panel: modal | 16 px; logowanie 20 px |
| Pigułki, odznaki, pola szukania | 999 px (`--radius-pily`) |
| Ikony kolor (awatar, kółko) | 50 % |

### 1.4 Cienie

Strona główna:
- `--cien`: `0 3px 10px rgba(12,36,25,.06)` (jasny) / `0 3px 10px rgba(0,0,0,.25)` (ciemny).
- `--cien-zielen`: `0 5px 14px rgba(15,199,160,.18)` – karta portfela, bon w demo.
- Przycisk główny: `0 8px 18px rgba(15,199,160,.3)`.
- Obudowa telefonu: `0 24px 60px rgba(12,36,25,.25)`.
- Menu mobilne (panel): `0 14px 24px -12px rgba(12,36,25,.25)`.
- Dolna nawigacja demo: `0 -6px 20px rgba(12,36,25,.07)`; FAB: `0 8px 20px rgba(15,199,160,.45)`.
- Arkusz ustawień bonu: `0 -10px 30px rgba(0,0,0,.18)`.

Otwórz i Udostępniony bon (u):
- `--cien`: `0 6px 20px rgba(12,36,25,.07)` (jasny), `0 6px 20px rgba(0,0,0,.35)` (ciemny).
- Główny przycisk: `0 8px 18px rgba(15,199,160,.3)`; CTA baner: `0 10px 26px rgba(15,199,160,.28)`.

Panel admina:
- `--cien`: `0 2px 8px rgba(12,36,25,.06)`.
- `--cien-karty`: `0 3px 12px rgba(12,36,25,.05)`.
- `--cien-duzy`: `0 14px 34px rgba(12,36,25,.14)` (modale, toasty, karta logowania).
- `--cien-zielen`: `0 5px 14px rgba(15,199,160,.22)`.
- Przycisk główny: `0 2px 6px rgba(15,199,160,.25)`.
- Kolumna akcji w tabeli (sticky): `-4px 0 8px rgba(0,0,0,.06)`.
- Ciemny motyw: `--cien` `0 2px 8px rgba(0,0,0,.28)`, `--cien-karty` `0 3px 12px rgba(0,0,0,.32)`, `--cien-duzy` `0 14px 34px rgba(0,0,0,.55)`.

### 1.5 Odstępy

Skala używana w CSS (przybliżona siatka 4 px): 4, 6, 8, 10, 12, 14, 16, 18, 20, 22, 24, 28, 32, 36, 40, 48, 56 px.

Kluczowe wartości:
- Margines boczny (`.wrap`): 16 px na mobile (`max(16px, env(safe-area-inset))`).
- Pionowy padding sekcji (strona główna): 56 px góra/dół; 40 px poniżej 560 px.
- Odstęp między sekcjami w siatce: 16 px (`.siatka`), 20 px (kafle admina).
- Karta (strona): padding 22 px. Karta w panelu: 16–20 px.
- Pole formularza (strona): padding 14 px 16 px.
- Pola w panelu: padding 8 px 12 px; odstęp etykieta–pole 6 px; między polami 16 px.
- Panel: nagłówek 64 px wysokości, padding 0 32 px (20 px w przedziale 1024–1279).
- Panel: kontener widoków padding 24 px 32 px 48 px; 28 px 40 px 60 px od 1440 px; 14 px 12 px 40 px na telefonie.
- Pasek boczny: 240 px szerokości (260 px od 1440, 210 px w przedziale 1024–1279), padding 16 px 12 px.

### 1.6 Breakpointy

| Plik | Próg | Co się zmienia |
|---|---|---|
| `style.css` | 980 px | siatka 4 kolumny → 2 |
| `style.css` | 860 px | menu zwija się w przycisk „Menu”; hero w jednej kolumnie; siatki 2–3 kolumny → 1; sekcja „Dlaczego” jako lista; demo w jednej kolumnie; twórcy 1 kolumna |
| `style.css` | 760 px | oś czasu „Jak to działa” jako pionowa; „Założenia” 2 kolumny |
| `style.css` | 560 px | siatka 4 → 1; sekcje 40 px pionowo; „Co jest trudne” 1 kolumna |
| `style.css` | 480 px | „Droga bonu” z mniejszymi kółkami (44 px) i etykietami 13 px |
| `admin.css` | 1440 px | pasek boczny 260 px, większe marginesy |
| `admin.css` | 1279–1024 px | pasek boczny 210 px, kafle 2 kolumny |
| `admin.css` | 1240 px | kafle 2 kolumny |
| `admin.css` | 1100 px (rozszerzenia) | regulamin: edytor / podgląd przełącznik |
| `admin-rozszerzenia.css` | 900 px | pasek boczny → górny pasek z przewijaną nawigacją; weryfikacja w jednej kolumnie |
| `admin.css` | 600 px | skróty w jednej kolumnie |
| `admin-rozszerzenia.css` | 560 px | kafle 1 kolumna; siatka zdjęć 120 px |
| `u.css` | 899 px / 900 px | karta nadawcy: ukryta pigułka; 900 px i więcej: dwie kolumny |
| `otworz.css` | brak | karta wyśrodkowana, max 440 px |

JS strony głównej: menu i mobilny podgląd telefonu przełączają się przy `max-width: 860px`; pełny ekran demo na telefonie przy `(max-width: 860px), (pointer: coarse) and (max-width: 1024px)`.

### 1.7 Ikony

Ikony strony głównej to Material Symbols Rounded zapisane jako SVG w `img/ikony/` i używane jako maska CSS (kolor = `currentColor`). Rozmiary: 15 px (`.i.s`), 22 px (domyślnie), 28 px (`.i.l`), 44 px (`.i.xl`).

Mapowanie klas `ic-*` na pliki:

| Klasa | Plik | Gdzie |
|---|---|---|
| `ic-wallet` | account_balance_wallet.svg | portfel, „Bony” w demo, „Przefiltruj” |
| `ic-next` | arrow_forward.svg | strzałka (obracana w „Wróć”) |
| `ic-stats` | bar_chart.svg | „Statystyki” |
| `ic-ok` | check_circle.svg | odznaka „aktywny”, potwierdzenie |
| `ic-scan` | document_scanner.svg | skaner, FAB „Dodaj bon” |
| `ic-event` | event.svg | termin |
| `ic-filter` | filter_list.svg | (nieużywana na stronie głównej) |
| `ic-lock` | lock.svg | prywatność |
| `ic-bell` | notifications.svg | dzwonek w demo |
| `ic-camera` | photo_camera.svg | aparat |
| `ic-qr` | qr_code_2.svg | kod QR |
| `ic-clock` | schedule.svg | zegar, „kończy się” |
| `ic-gear` | settings.svg | ustawienia |
| `ic-share` | share.svg | udostępnij |
| `ic-shop` | storefront.svg | sklep / kasa |
| `ic-warn` | warning.svg | ostrzeżenie, przeterminowane |
| `ic-pay` | payments.svg | płatność, „wykorzystany” |
| `ic-person` | person.svg | profil |
| `ic-eye` | visibility.svg | „Wypróbuj demo” |
| `ic-edit` | edit.svg | edycja, przywracanie |
| `ic-tag` | sell.svg | automat |
| `ic-home` | home.svg | (nieużywana na stronie głównej) |
| `ic-plus` | add.svg | dodaj |
| `ic-cloud` | cloud_sync.svg | reset demo, odśwież |

Ikony w `otworz.html` i `u.html` są wpisane inline jako ścieżki SVG (`viewBox="0 -960 960 960"`), rozmiary: 16 px (`.i.s`), 22 px (domyślnie), 28–32 px (`.i.l`). Ikony panelu: maski z `img/ikony/` (`bar_chart`, `person`, `storefront`, `photo_camera`, `check_circle`, `lock`, `notifications`, `edit`, `cloud_sync`, `visibility`, `warning`, `payments`, `schedule`, `share`, `add`, `arrow_forward`).

Znak wodny w kartach hero: `img/petla.svg` (140×118 viewBox), krycie 13 %.

### 1.8 Logo i obrazy

| Plik | Opis | Użycie |
|---|---|---|
| `img/logo.svg` | logotyp, viewBox 128×60, kolor linii `#009E5A` | nagłówki (jasny) |
| `img/logo_ciemne.svg` | ten sam logotyp, `#16D67A` | nagłówki (ciemny, `<picture>` z `prefers-color-scheme`) |
| `img/ikona.svg` | ikona aplikacji 96×96, zielone tło, znak `#0C2419` | favicon |
| `img/petla.svg` | pętla/znak, `#0C2419` | znak wodny w kartach |
| `img/rupary.svg` | logotyp autora, kwadrat `#0F766E` | sekcja Twórcy |

Wysokości logotypu: 40 px (nagłówek strony głównej, otwórz, u, prywatność, regulamin), 36 px (appbar w demo), 76×36 px w demo, 52 px (logowanie panelu), 34 px (pasek boczny panelu), 28 px (pasek boczny na telefonie).

---

## 2. Komponenty wielokrotnego użytku

### 2.1 Strona główna i podstrony (`style.css`)

**Przycisk podstawowy `.btn`**
- Układ: inline-flex, wyśrodkowany, `gap` 8 px.
- Padding 14 px 24 px, radius 16 px, tekst 16 px / 700, kolor `--ink`.
- Tło: gradient `--grad`; cień `0 8px 18px rgba(15,199,160,.3)`.
- Hover: przesunięcie w górę o 1 px (`translateY(-1px)`), czas 0,15 s.
- Wariant `.miekki` (drugorzędny): tło `--pow`, tekst `--tusz`, cień `--cien`.
- Wariant `.niebieski`: tło `--blekit-tlo`, tekst `--blekit-tekst`, bez cienia.
- Wariant `.maly`: padding 10 px 18 px, 14 px, radius 14 px.
- Stan wyłączony: tło `--linia`, tekst `--pom`, bez cienia.

**Odznaka `.badge`**
- Inline-flex, padding 3 px 10 px 3 px 7 px, radius 999 px, 12 px / 700, ikona 15 px.
- Warianty: `green` (`--mieta` / `--zielen-tekst`), `sun`, `coral`, `blue`, `grey` (`--linia` / `--pom`).

**Pigułka „Ikona w kole” `.ikona-kolo`**
- 48×48 px, koło, tło `--mieta`, ikona `--zielen-tekst`, margines dolny 12 px. Warianty: `sun`, `blue`, `coral`.

**Karta `.karta`**
- Tło `--pow`, radius 22 px, cień `--cien`, padding 22 px. Wariant `.mieta` (tło `--mieta`, bez cienia).

**Nagłówek (sticky) `.gora`**
- Pozycja sticky, z-index 20, tło `--tlo` z przezroczystością 88 %, rozmycie tła 10 px.
- Wysokość: padding 10 px góra/dół + logo 40 px = 60 px.
- Logo: wysokość 40 px.
- Desktop: linki w pigułkach: padding 8 px 14 px, radius 999 px, 15 px, kolor `--pom`. Hover: tło `--pow`, kolor `--tusz`. Aktywny: tło `--mieta`, kolor `--zielen-tekst`. CTA („Zapisz się do testów”): gradient, tekst `--ink`.
- Mobile (≤860 px): przycisk „Menu” – pigułka, padding 9 px 16 px 9 px 14 px, tło `--pow`, cień `--cien`, 15 px / 700. Ikona: pasek 18×2 px z dwoma kreskami (±6 px), przy otwarciu zamienia się w „X” (obrót 45°/-45°).
- Panel mobilny: pozycja absolutna, pod nagłówkiem, pełna szerokość, tło `--tlo`, cień `0 14px 24px -12px rgba(12,36,25,.25)`, animacja 0,25 s. Pozycje: pigułki z tłem `--pow` i cieniem, aktywna `--mieta`, CTA na całą szerokość (padding 14 px 16 px, gradient).

**Stopka `.stopka`**
- Padding 36 px góra / 48 px dół. Kolor `--pom`, 15 px. Linki w rzędzie z odstępem 18 px. Zastrzeżenie 14 px, max 760 px.

**Pole formularza**
- Etykieta 14 px / 700, odstęp 6 px.
- Pole `input[type=email]`: padding 14 px 16 px, radius 14 px, tło `--pole`, bez obrysu, 16 px.
- Focus: obrys 3 px `--zielen` (cień `0 0 0 3px`).
- Checkbox zgody: 22×22 px, akcent `#00A862`, tekst 15 px.

**Miniatury zdjęć `.miniatury`**
- Siatka `repeat(auto-fill, minmax(84px, 1fr))`, odstęp 10 px, kwadrat, radius 16 px.
- Przycisk usunięcia: koło 30 px, tło `rgba(12,36,25,.75)`, znak × biały 18 px, w prawym górnym rogu (4 px).
- Stan „ok”: zielone kółko 26 px z ✓; „błąd”: koralowe z „!”.

**Pasek postępu `.pasek`**
- Wysokość 10 px, radius 10 px, tło `--linia`, wypełnienie gradient.

**Komunikat `.komunikat`**
- Radius 16 px, padding 12 px 16 px, 15 px / 700. Warianty: `ok` (`--mieta`), `err` (`--koral-tlo`), `info` (`--blekit-tlo`).

**Pole adresu `.adres`**
- Tło `--pole`, radius 16 px, padding 10 px 10 px 10 px 16 px; kod 15 px Consolas; przycisk `.btn.miekki.maly`.

**Mały przycisk ikonowy okrągły `.d-iconbtn`** (w demo): 42×42 px, koło, tło `--pow`, cień `--cien`.

**Suwak „przesuń, aby oznaczyć jako wykorzystany” `.d-suwak`** – patrz sekcja 3.2 (Ekran Bon).

### 2.2 Telefon w demo (`.phone`, `.screen`)

- Obudowa `.phone`: 376×796 px, radius 46 px, padding 8 px, tło `--telefon`, cień `0 24px 60px rgba(12,36,25,.25)`.
- Ekran `.screen`: 360×780 px (wewnątrz), radius 38 px, tło `--tlo`, zawartość w kolumnie, 14 px / 1.35.
- Skalowanie: na wąskim ekranie (≤860 px) podgląd ma szerokość min(260 px, 70 % szerokości), reszta (desktop) do 376 px lub mniej, jeśli nie mieści się w oknie (szer. okna − 32 px).

### 2.3 Panel administratora (`admin/admin.css`, `admin-rozszerzenia.css`)

**Przycisk `.btn`**: inline-flex, padding 9 px 16 px, radius 8 px, 13 px / 700, gap 8 px, min-height 38 px (mobile). Aktywne wciśnięcie: przesunięcie 1 px w dół.

Warianty:
- `.btn-glowny`: gradient, tekst `--ink`, cień `0 2px 6px rgba(15,199,160,.25)`, hover `brightness(1.05)`.
- `.btn-miekki`: tło `--pole`, obrys 1 px `--linia`, tekst `--tusz`; hover: tło `--pole-hover`, obrys `--linia-ciemniejsza`.
- `.btn-kontur`: tło `--pow`, obrys `--linia`; hover: tło `--pole`, obrys i tekst `--zielen-tekst`.
- `.btn-koral`: tło `--koral-tekst`, tekst `#FFFFFF`, hover `brightness(1.1)`.
- `.btn-maly`: padding 6 px 12 px, 12 px, radius 6 px.
- `.btn-pelny`: 100 % szerokości.
- `.btn-tabela`: padding 4 px 8 px, 11 px / 700, radius 5 px, obrys `--linia`, tło `--pow`. Wariant `koral`: tekst `--koral-tekst`, tło `--koral-tlo`. Wariant `ostrzezenie`: tekst `--slonce-tekst`, tło `--slonce-tlo`.
- `.btn-tabela-ikona`: 26×26 px, radius 5 px, obrys `--linia`; warianty kolorów: `ostrzezenie`, `sukces`, `koral`.
- `.btn-kopiuj` (przy identyfikatorach): 18×18 px, radius 4 px, tło `--pole`, 10 px.
- Stan wyłączony: krycie 55 %, kursor nieaktywny.

**Odznaka `.badge`**: inline-flex, padding 2 px 8 px, radius 999 px, 11 px / 700, line-height 1.35.
- `badge-admin`: gradient, tekst `--ink`, 10 px / 900, `letter-spacing` .5 px (używana przy „ADMIN” i „WŁAŚCICIEL”).
- `badge-zielony`, `badge-ostrzezenie`, `badge-czerwony`, `badge-niebieski`, `badge-szary`: tła tokenów `*-tlo` / `--mieta` / `--linia`, tekst odpowiednich `*-tekst`.

**Pola formularza**
- `.pole-grupa`: kolumna, odstęp 6 px, margines dolny 16 px.
- `.etykieta-pola`: 12 px / 700. `.wymagane`: gwiazdka w kolorze `--koral-tekst`.
- `.pole-tekstowe`: 100 %, padding 8 px 12 px, radius 8 px, obrys 1 px `--linia`, tło `--pole`, 13 px. Focus: obrys `--zielen-tekst`, cień `0 0 0 3px rgba(22,214,122,.18)`.
- `.pole-podpowiedz` – 11 px, `--pom`. `.blad-pola` – 11 px / 700, `--koral-tekst`.
- `.siatka-dwa-pola`: 2 kolumny, odstęp 12 px.
- Kolor marki: próbnik `.pole-kolor-picker` 38×38 px, radius 8 px, obrys `--linia`; pole HEX: mono, max 120 px, wielkie litery.
- `.pole-grupa-opcje` (checkboxy): tło `--pole`, obrys `--linia`, radius 8 px, padding 12 px; checkbox 18 px, akcent `#007A47`; tekst 13 px / etykieta 11 px `--pom`.
- `.komunikat-bledu`: tło `--koral-tlo`, tekst `--koral-tekst`, padding 10 px 14 px, radius 8 px, 12 px / 700.
- Pole wyszukiwania: ikona lupy po lewej (12 px inset, 16 px), padding lewy 36 px, prawy 32 px, czyść (×) 18 px okrąg. Maks. szerokość 420 px.

**Karta `.karta-tabeli` / `.karta-pulpitu`**: tło `--pow`, obrys 1 px `--linia`, radius 14 px, cień `--cien-karty`, padding 20 px 24 px (nagłówek karty: tytuł 16 px / 900, opis 12 px `--pom`).

**Kafel liczbowy `.kafelek-liczbowy`**: tło `--pow`, obrys `--linia`, radius 14 px, padding 16 px 18 px, min-height 110 px, cień `--cien-karty`. Nagłówek kafla: 12 px / 700 WIELKIE LITERY `--pom`. Liczba: 26 px / 900, `tabular-nums`. Podstatystyki: 11 px, rozdzielone górną linią `--linia`, z odstępem 12 px.

**Tabela `.tabela-danych`**: 13 px, bez odstępów między komórkami.
- Nagłówek: tło `--pole`, 11 px / 900 WIELKIE LITERY, `--pom`, padding 8 px 10 px, obrys dolny, przyklejony u góry.
- Komórka: padding 8 px 10 px, obrys dolny `--linia`, tekst `--tusz`; najechanie kursorem: tło `--pole`.
- Kolumny liczbowe i kwotowe: wyrównanie do prawej, `tabular-nums`.
- Kolumna akcji: przyklejona do prawej (sticky) z cieniem `-4px 0 8px rgba(0,0,0,.06)`.
- Komórka pusta: wyśrodkowany tekst `--pom`, padding 36 px 16 px.

**Paginacja `.pasek-paginacji`**: tło `--pole`, obrys górny; padding 12 px 18 px; opis 12 px; bieżąca strona: pigułka 28 px wysokości, tło `--mieta`, tekst `--zielen-tekst`, 12 px / 900.

**Pasek narzędzi tabeli** (`.pasek-narzedzi-tabeli`): wyszukiwarka + filtr („Filtry”) + licznik „N kont / wyników” (12 px / 700) + akcje (przyciski); odstęp dolny 14 px.

**Panel filtrów** (`.panel-filtrow`): tło `--pow`, obrys `--linia`, radius 14 px, padding 14 px 16 px, siatka pól `repeat(auto-fill, minmax(170px, 1fr))`, odstęp 12 px.

**Stany listy**: pusty `.stan-pusty` – wyśrodkowany tekst `--pom`, przerywany obrys `--linia-ciemniejsza`, padding 36 px 16 px; błąd `.stan-blad` – koralowy obrys i tekst.

**Modal `.modal-tlo` + `.modal-karta`**
- Tło: `rgba(5,15,10,.65)`, rozmycie 4 px, wyśrodkowany, padding 20 px, z-index 100.
- Karta: tło `--pow`, radius 16 px, obrys `--linia`, cień `--cien-duzy`, szerokość max 460 px (wariant `modal-srednia` 520 px, `modal-skroty` 640 px). Animacja wjazdu 16 px w górę.
- Nagłówek: padding 16 px 20 px, obrys dolny, tytuł 16 px / 900, przycisk ✕ 32 px okrągły.
- Treść: padding 20 px, maks. wysokość `calc(85vh - 120px)`, przewijana.
- Stopka: padding 14 px 20 px, tło `--pole`, obrys górny, przyciski wyrównane do prawej, odstęp 10 px.

**Toast `.toast`**
- Kontener: prawy dolny róg (24 px), szerokość max 380 px, odstęp 8 px.
- Karta: tło `--pow-wzniesiona`, obrys `--linia`, lewy pasek 4 px (zielony / koralowy / błękitny), radius 8 px, cień `--cien-duzy`, 13 px / 700, wjazd 12 px.

**Panel logowania `.karta-logowania`**: max 420 px, radius 20 px, padding 36 px 32 px, obrys `--linia`, cień `--cien-duzy`, wyśrodkowany w oknie (min-height 100vh, tło `--tlo`).
- Logo 52 px wysokości, nad tytułem, odstęp 16 px.
- Tytuł „Panel administratora” – 24 px / 900; opis „Zaloguj się kontem aplikacji z rangą administratora” – 13 px `--pom`.
- Pola: „Adres e-mail” (placeholder „np. admin@kaucjuz.pl”), „Hasło” (placeholder „Twoje hasło do aplikacji”).
- Przycisk „Zaloguj się”: `btn-glowny btn-pelny`.
- Stopka: „Dostęp tylko dla administratorów KaucJuż.” – 11 px, `--pom`, odstęp górny 24 px.

**Pasek boczny `.pasek-boczny`** – patrz sekcja 3.7.

**Wykres słupkowy** (SVG, viewBox 920×240): patrz sekcja 3.7.

### 2.4 Demo (wewnątrz telefonu) – komponenty

- **Pasek statusu** `.d-status`: wysokość 34 px, padding 12 px 26 px 0, 13 px / 700, dwie wartości po obu stronach („9:41” i „●●●● ▮”).
- **Pasek górny** `.d-appbar`: padding 6 px 20 px 10 px, minimalna wysokość 54 px; tytuł 20 px / 700 wyśrodkowany; przycisk wstecz 42 px okrągły (ikona „strzałka” obrócona 180°).
- **Pigułka filtra** `.d-pill`: padding 8 px 14 px, radius 999 px, tło `--pow`, cień, 13 px / 700. Aktywna `.on`: tło `--tusz`, tekst `--pow`.
- **Wiersz bonu** `.d-bon`: przycisk 100 % szerokości, tło `--pow`, radius 20 px, cień, padding 12 px 16 px 12 px 12 px, odstęp 10 px pod spodem. Układ: awatar 44 px | nazwa (16 px / 700) + meta (12 px `--pom`) | po prawej kwota (20 px / 900) i odznaka. Przeterminowany/wykorzystany: `.stary` – krycie 62 %, kwota przekreślona.
- **Odznaki** w demo: `aktywny` (zielona, ikona ok), `kończy się` (żółta, zegar), `przeterminowany` (koralowa, ostrzeżenie), `wykorzystany` (szara, ok). Odznaka: 12 px / 700, ikona 15 px.
- **Dolna nawigacja** `.d-nav`: wysokość 76 px (+ safe area), tło `--pow`, radius 26 px 26 px 0 0, cień, 5 pozycji rozmieszczonych równomiernie. Każda: kolumna 64 px szerokości, ikona 22 px, etykieta 11 px / 700 (`--pom`; aktywna `--zielen-tekst`). Środkowy FAB: 60 px okrąg, gradient, tekst `--ink`, wysunięty o 30 px ponad pasek, obwódka 5 px w kolorze `--tlo`.
- **Przycisk duży** `.d-btn`: 100 % szerokości, padding 15 px, radius 16 px, 15 px / 700, gradient, cień, margines górny 12 px. Warianty: `miekki` (tło `--pow`), `niebieski` (tło `--blekit-tlo`, margines 8 px); stan wyłączony: krycie 50 %.
- **Karta nagłówka bonu** `.d-glowa`: radius 24 px, padding 16 px 18 px, tło `--pow`, cień; tytuł sieci 20 px / 700, linia „ważny do …” 12 px `--pom` z ikoną zegara 15 px; kwota 27 px / 900.
- **Przełącznik kodu** `.d-toggle`: tło `--tlo`, radius 999 px, padding 4 px; przyciski 13 px / 700, aktywny: tło `--pow`, cień.
- **Obszar kodu** `.d-obszar`: tło `#FFFFFF`, radius 14 px, padding 14 px 8 px 10 px.
- **Pasek kodu kreskowego** `.barcode`: wysokość 92 px. **Kod QR** `.qr`: siatka 25×25 modułów po 6 px.
- **Numer pod kodem** `.cyfry`: Consolas 14 px, `letter-spacing: 3px`, wyśrodkowany.
- **Tekst pomocniczy** `.poglad`: 11 px, `--pom`.
- **Wiersze informacji** `.d-wiersze`: tło `--pow`, radius 20 px, cień, padding 4 px 18 px; wiersz: padding 9 px 0, 14 px, obrys dolny `--linia`; etykieta w `--pom`.
- **Suwak** `.d-suwak` – opis w sekcji 3.2.
- **Pole formularza** `.d-pole`: tło `--pow`, radius 18 px, cień, padding 10 px 16 px 12 px; etykieta 12 px / 700 `--pom` (z prawej dopisek „sprawdź” w wariancie ostrzegawczym); wartość 20 px / 700. Focus: pierścień 3 px `--zielen`. Wariant `uwaga`: tło `--slonce-tlo`, bez cienia, etykieta w `--slonce-tekst`.
- **Komunikat „Odczytano”** `.d-skanowano`: tło `--mieta`, radius 16 px, padding 10 px 14 px, 13 px / 700 w kolorze `--zielen-tekst`.
- **Słupki statystyk** `.d-slupek`: tło `--pow`, radius 18 px, cień, padding 12 px 16 px; etykieta z wartością 14 px / 700; tor 10 px `--linia`; wypełnienie gradient (warianty: `sun` żółte `--slonce`, `coral` `--koral`, `blue` `--blekit`).
- **Informacja** `.d-info`: tło `--mieta`, radius 16 px, padding 12 px 14 px, 13 px.
- **Toast** `.d-toast`: u dołu ekranu (18 px od boków, 92 px od dołu), tło `--tusz`, tekst `--pow`, radius 16 px, padding 12 px 16 px, 13 px / 700, wyśrodkowany; wejście z opacity.
- **Arkusz dolny** `.d-arkusz`: patrz sekcja 3.2.

---

## 3. Strony i widoki

### 3.1 Strona główna (`index.html` + `css/style.css` + `js/main.js` + `js/demo.js`)

Kolejność sekcji (od góry):

**Nagłówek (sticky)**: patrz 2.1. Logo po lewej (85×40 px), menu po prawej (desktop: linki; mobile: przycisk „Menu”).
Pozycje menu (kolejność): Czym jest · Dlaczego · Jak to działa · Demo · Założenia · Zdjęcia bonów · Twórcy · CTA „Zapisz się do testów”.

**1. Hero** (`.hero`, padding-top 32 px, siatka 1.1fr / 0.9fr, odstęp 40 px, wyrównanie do środka)
- Lewa kolumna:
  - H1: „Bony kaucyjne” (kolor `--tusz`) + nowa linia w gradiencie tekstu „Już zawsze pod ręką” (`#00A862 → #007A47`, w ciemnym motywie pełny gradient marki).
  - Akapit (19 px, `--pom`, max 520 px, margines 18 px góra, 26 px dół): „KaucJuż zbiera Twoje bony w jednym miejscu, pilnuje terminów i pokazuje kod przy kasie. Koniec z zagubionymi karteczkami.”
  - Przyciski: „Wypróbuj demo” (`.btn` z ikoną oka, link do `#demo`) i „Zapisz się do testów” (`.btn.miekki`, link do `#testy`). Odstęp 12 px, zawijanie.
- Prawa kolumna – karta portfela (`.karta-portfel`, max 440 px, wyrównana do prawej, radius 28 px, padding 24 px, gradient, cień zielony, kolor tekstu `--ink`):
  - Znak wodny `petla.svg`: szerokość 190 px, krycie 13 %, poza kadrem (prawo −30 px, góra −22 px).
  - „Aktywne środki” – 16 px / 700 (pogrubione).
  - „12,50 zł” – 46 px / 900, „zł” 24 px, margines 2 px góra, 16 px dół.
  - Trzy wiersze (`.mini-bon`): tło `rgba(255,255,255,.72)`, radius 18 px, padding 10 px 14 px, odstęp 12 px w wierszu, odstęp między wierszami 8 px:
    1. awatar „B” (Biedronka, 42 px) | „Biedronka” 15 px / 700 + „kończy się wkrótce” (12 px) | „6,00 zł” 18 px / 900
    2. „L” (Lidl) | „Lidl” + „aktywny” | „2,50 zł”
    3. „K” (Kaufland) | „Kaufland” + „aktywny” | „4,00 zł”
- Mobile: jedna kolumna, odstęp 28 px, karta na pełną szerokość (margines 0). Nagłówek H1 34 px.

**2. Czym jest** (`#czym-jest`)
- Teza (kolor `--tusz`, 40 px / 900): „Twoja aplikacja” + wyróżnienie „do systemu kaucyjnego.” (`.znacznik`: kolor `--zielen-tekst`, podkreślenie zielone 28 % krycia od 62 % wysokości).
- Opis (18 px, `--pom`, max 640 px, odstęp 18 px góra, 40 px dół): „Oddajesz butelkę, automat drukuje bon, a KaucJuż przechowuje go w telefonie. Pilnuje terminu i pokazuje kod przy kasie, więc żaden bon nie przepada.”
- „Droga bonu” (4 kolumny, max 760 px): kółka 56 px (mobile ≤480: 44 px), kolor `--mieta` z ikoną `--zielen-tekst`; czwarte kółko „nasze” – gradient i cień. Połączenie: pozioma linia 3 px na wysokości środka kółek, od 12,5 % do 87,5 % szerokości, gradient `--linia` → `--zielen` → `--turkus`, animacja wjazdu. Etykiety pod kółkami, 15 px / 700 (mobile 13 px), wyśrodkowane.
  - Kroki: **Butelka** (ikona płatności), **Automat** (ikona tagu), **Bon w Kauc*Już** (ikona portfela, „Już” w kolorze `#009E5A` / `#16D67A`), **Kasa** (ikona sklepu).

**3. Dlaczego** (`#dlaczego`)
- Nagłówek sekcji: „Dlaczego Kauc*Już*?” (H2) + pasek akcentu 56×5 px (gradient, margines 14 px).
- Trzy kolumny (`.powody`), oddzielone pionowymi liniami `--linia` (padding 6 px 28 px; pierwsza bez lewego, ostatnia bez prawego paddingu):
  1. ikona zegara (44 px, kolor żółty) – **Oddajesz od razu** – „Butelkę wrzucisz do automatu, kiedy masz po drodze, bez noszenia jej do większych zakupów.”
  2. ikona płatności (44 px, zielona) – **Wykorzystujesz przy okazji** – „Bon zrealizujesz przy następnych zakupach, także w innym sklepie tej samej sieci.”
  3. ikona QR (44 px, niebieska) – **Bez pilnowania papierków** – „Wszystkie bony masz w telefonie, więc nie szukasz świstka w portfelu.”
- Mobile (≤860 px): kolumna jednokolumnowa; każdy element jako wiersz: ikona 44 px w lewej kolumnie (obejmuje 2 wiersze), tytuł i opis w prawej; linie poziome `--linia` między elementami, padding 20 px 0.

**4. Jak to działa** (`#jak-to-dziala`)
- Nagłówek: „Jak to działa” + akcent.
- Oś czasu (4 kolumny; mobile: 1 kolumna z pionową linią 3 px po lewej, odstęp 22 px):
  - Linia gradientowa (`--zielen` → `--turkus` → `--blekit`), 3 px, na wysokości środka numerów (20 px od góry).
  - Krok: numer w kole 42 px (gradient, tekst `--ink`, 18 px / 900), obwódka 5 px w kolorze `--tlo`.
  1. **Zrób zdjęcie bonu** – „Jedno wystarczy. Papierek możesz wyrzucić.”
  2. **Reszta dzieje się sama** – „Aplikacja odczyta sieć, kwotę i termin. Ty tylko sprawdzasz.”
  3. **Pokaż kod przy kasie** – „Kod kreskowy lub QR wyświetlasz z telefonu.”
  4. **Przypomnimy o terminie** – „Damy znać, zanim bon straci ważność.”
- Pod osią – pigułka „udostępnij”: tło `--mieta`, radius 999 px (mobile 22 px), padding 10 px 18 px, ikona udostępniania (`--blekit-tekst`), tekst: **„Bon możesz też udostępnić”** (pogrubione) + „ zwykłym linkiem, bez instalowania aplikacji i zakładania konta.”

**5. Wypróbuj demo** (`#demo`) – patrz sekcja 3.2 (ekrany demo). Układ: dwie kolumny (`1fr auto`, odstęp 40 px); mobile – jedna kolumna.
- Lewa kolumna: lead „Tak wygląda KaucJuż w telefonie. Uruchom demo i pobaw się bonami.”; lista z ikonami (kolor zielony, odstęp 10 px): „Przefiltruj bony według sieci.” (portfel), „Otwórz bon, żeby zobaczyć kod.” (QR), „Dodaj nowy bon zielonym skanerem.” (skaner); dopisek 14 px `--pom`: „Wersja poglądowa: kody są ozdobne, a bony przykładowe.”
- Prawa kolumna: telefon (sekcja 2.2) z przyciskiem „Uruchom demo” (`.btn`, wyśrodkowany na podglądzie, z ikoną trójkąta play 13×16 px) i w stanie uruchomionym – przyciski „Opuść demo” i „Resetuj demo” (`.btn.miekki.maly`, pod telefonem, odstęp 10 px).
- Stan podglądu: telefon rozmyty (1,5 px), nasycenie 75 %, krycie 72 %, nieinteraktywny.

**6. Na czym nam zależy** (`#zalozenia`)
- Nagłówek: „Na czym nam zależy”.
- Cztery kolumny (`dl.zal`, odstęp 20 px / 24 px); mobile ≤760 px – 2 kolumny, tytuły 16 px:
  - ikona 28 px (wyśrodkowana na tytule, zielona) – **Prywatność** – „Zdjęcia bonów zostają w Twoim telefonie.”
  - ikona zegara (żółta) – **Bez internetu** – „Kod pokażesz nawet bez zasięgu.”
  - ikona „ok” (niebieska) – **Bez reklam** – „Tylko Twoje bony, żadnych okienek.”
  - ikona płatności (koralowa) – **Za darmo** – „To projekt studencki.”
- Tytuły 18 px / 900, opisy `--pom`.

**7. Co jest trudne** (`#wyzwania`)
- Nagłówek: „Co jest trudne”, lead (18 px, `--pom`): „Bon to mała karteczka, a sporo się z nią dzieje.”
- Lista dwukolumnowa (max 760 px, odstęp 18 px / 32 px), pozycje 18 px / 700 z ikoną 28 px (mobile: 1 kolumna, 17 px):
  - ikona sklepu (żółta) – „Każda sieć drukuje inaczej”
  - ikona ostrzeżenia (koralowa) – „Papier blaknie i się gniecie”
  - ikona terminu (niebieska) – „Różne terminy ważności”
  - ikona zegara (zielona) – „Kasa bez zasięgu”

**8. Pomóż nam – wyślij zdjęcia bonów** (`#zdjecia`)
- Nagłówek: „Pomóż nam – wyślij zdjęcia bonów”, lead: „Uczymy aplikację rozpoznawać bony. Każde zdjęcie pomaga.”
- Ostrzeżenie (`.ostrzezenie`): tło `--slonce-tlo`, radius 22 px, padding 18 px 22 px, ikona ostrzeżenia 28 px (żółta), tekst `--tusz`: **„Wysyłaj tylko bony wykorzystane lub przeterminowane.”** + „ Kod na ważnym bonie może wykorzystać każdy, kto go zobaczy.”
- Wskazówki: nagłówek H3 „Jak zrobić dobre zdjęcie”; lista 3 pozycji z ikoną „ok” (zielona, margines 3 px), siatka auto-fit min 240 px, odstęp 6 px / 28 px:
  - „Cały bon w kadrze, dobrze oświetlony.”
  - „Mile widziane różne sieci, także pomięte i wyblakłe bony.”
  - „Bez twarzy, kart płatniczych i danych osobowych.”
- Dwie karty w siatce 2 kolumny (od 860 px – jedna pod drugą). Odstęp 16 px.

  **Karta A – „Prześlij przez stronę”** (`.karta.droga`, padding 22 px, odstęp 14 px):
  - Nagłówek H3 z ikoną aparatu.
  - Dwa przyciski `.btn.miekki.maly`: „+ Wybierz zdjęcia” (ikona plus) i „Zrób zdjęcie” (ikona aparatu).
  - Akapit (14 px, `--pom`): „Do 10 zdjęć naraz. Przed wysłaniem zmniejszamy je w Twojej przeglądarce i usuwamy ukryte dane, np. lokalizację.”
  - Siatka miniatur (pusta na starcie, po wyborze pliku – kwadraty 84 px+).
  - Pasek postępu (ukryty na starcie).
  - Przycisk „Akceptuję i wysyłam” (`.btn`, pełny, na starcie wyłączony – szary `--linia`, tekst `--pom`; po wyborze: „Akceptuję i wysyłam (n)”).
  - Nota (14 px `--pom`): „Wysyłając, zgadzasz się na użycie zdjęć do nauki aplikacji (polityka prywatności).”
  - Pole komunikatu (ukryte, dopiero po akcji).

  **Karta B – „Albo wyślij mailem”** (`.droga.luzna`: lewy obrys 4 px `--linia`, padding-left 22 px):
  - H3 z ikoną strzałki: „Albo wyślij mailem”.
  - Akapit: „Dołącz zdjęcia jako załączniki. Nasza skrzynka zobaczy Twój adres nadawcy.”
  - Przycisk „Napisz maila” (`.btn`).
  - Pole adresu (`.adres`): kod „284679@student.pwr.edu.pl” (Consolas 15 px) + przycisk „Kopiuj adres” (`.btn.miekki.maly`).
  - Komunikat po kopiowaniu: „Skopiowano adres.”

**9. Zapisz się do testów** (`#testy`)
- Nagłówek: „Zapisz się do testów”; lead: „Szykujemy testy wersji na Androida. Damy znać mailem, gdy ruszą.”
- Karta formularza (max 560 px, `.karta.droga`):
  - Pole „Twój adres e-mail” (placeholder brak, typ e-mail, max 254 znaki).
  - Checkbox „Mam telefon z Androidem”.
  - Ukryte pole pułapki (poza ekranem).
  - Przycisk „Zapisz mnie” (`.btn`).
  - Nota: „Zapisując się, zgadzasz się na kontakt wyłącznie w sprawie testów (polityka prywatności).”
  - Komunikaty (sukces „Zapisano! Damy znać mailem, gdy ruszą testy.”, „Ten adres już jest na liście. Dziękujemy!”, błąd „Podaj poprawny adres e-mail.”, „Nie udało się połączyć. Sprawdź internet i spróbuj ponownie.”).
- Po zapisie (blok `#pobierz-apk`, max 560 px, margines 18 px): przycisk „Pobierz aplikację (Android) v{wersja} ({rozmiar} MB)” i zdanie „Po pobraniu pliku Android może poprosić o zgodę na instalację z tego źródła.”; gdy brak pliku: „Aplikacja pojawi się wkrótce.” (przycisku nie ma).

**10. Twórcy** (`#tworcy`)
- Nagłówek: „Twórcy”.
- Trzy kolumny (odstęp 20 px / 28 px; 1 kolumna do 860 px). Każdy: awatar 56 px + tekst:
  - Logotyp Rupary (kwadrat 56 px, zaokrąglenie 16 px, link) – **Roch Rupar** (18 px / 900, link bez podkreślenia; podkreślenie przy najechaniu) – „Pomysł, wygląd i projekt aplikacji”
  - Awatar 56 px gradient z literą „K” (24 px / 900, `--ink`) – **Kajetan Kacprzyk** – „Działanie aplikacji, dane i synchronizacja”
  - Awatar „E” – **Eryk Świątek** – „Aparat, rozpoznawanie bonów i testy”
- Opiekun (`.opiekun`, margines górny 26 px, `--pom`): „Projekt studencki z kursu „Aplikacje mobilne”, Politechnika Wrocławska.” / „Opiekun: inż. Dominik Ciura.”

**Stopka** (`.stopka`)
- Linki: „Regulamin”, „Polityka prywatności”, adres e-mail (`284679@student.pwr.edu.pl`).
- Zastrzeżenie (14 px): „KaucJuż to projekt studencki. Nie jest powiązany z operatorami systemu kaucyjnego ani z sieciami sklepów. Nazwy sieci w demo służą wyłącznie do ilustracji.”

### 3.2 Demo na stronie głównej (`js/demo.js`)

**Dane startowe** (8 bonów; daty względem dnia otwarcia, więc w Figmie trzeba przyjąć datę umowną):

| # | Sieć | Kwota | Termin | Stan |
|---|---|---|---|---|
| 1 | Biedronka | 6,00 zł | dziś +3 dni | kończy się |
| 2 | Lidl | 2,50 zł | +55 dni | aktywny |
| 3 | Kaufland | 4,00 zł | +12 dni | aktywny |
| 4 | Żabka | 1,50 zł | −9 dni | przeterminowany |
| 5 | Lidl | 3,00 zł | +20 dni | wykorzystany |
| 6 | Biedronka | 5,50 zł | +6 dni | kończy się |
| 7 | Kaufland | 2,00 zł | −30 dni | przeterminowany |
| 8 | Żabka | 4,50 zł | +34 dni | wykorzystany |

Reguły statusu: wykorzystany (oznaczony) → przeterminowany (termin minął) → „kończy się” (≤ 7 dni) → aktywny.
Sumy dla danych startowych: łącznie 29,00 zł; aktywne 18,00 zł; wykorzystane 7,50 zł; przeterminowane 3,50 zł.

**Stan startowy**: ekran „Bony”, filtr „Wszystkie”. Stan jest zapisywany w przeglądarce (klucz lokalny) – w Figmie pokazujemy stan startowy.

**Ekran 0 – Podgląd (przed uruchomieniem)**: telefon rozmyty z zawartością ekranu „Bony”; na środku przycisk „Uruchom demo”. Po kliknięciu: ekran z animacją ładowania i tekstem „Uruchamiam demo…” (przez 1,3 s), potem demo działa.

**Ekran 1 – Bony (lista; domyślny)**
- Pasek statusu.
- Pasek górny: logo 76×36 px (wersja ciemna przy ciemnym motywie) – odstęp – dzwonek i profil (dwa przyciski 42 px okrągłe, tylko ikony, nieaktywne).
- Karta hero (`.d-hero`: gradient, radius 24 px, padding 18 px 20 px 16 px, znak wodny 170 px, krycie 13 %):
  - „Aktywne środki” (13 px / 700)
  - „18,00 zł” (42 px / 900; „zł” 22 px)
  - Trzy kafelki (tło białe 62 %, radius 14 px): „Łącznie” 29,00 zł | „Wykorzyst.” 7,50 zł | „Przeterm.” 3,50 zł (etykieta 11 px + ikona, wartość 14 px / 900).
- Pigułki filtra (poziome przewijanie, odstęp 8 px, margines 14 px góra / 10 px dół): „Wszystkie” (aktywna), „Biedronka”, „Lidl”, „Kaufland”, „Żabka”.
- Nagłówek listy: „Najbliższy termin ważności” (15 px / 700) + „data ↑” (12 px `--pom`).
- Wiersze bonów (kolejność: aktywne i „kończące się” rosnąco po terminie, potem reszta rosnąco po terminie): 1. Biedronka (termin +3 dni: „do DD.MM.RRRR (za 3 dn.)”, odznaka kończy się), 2. Biedronka (+6, „za 6 dn.”), 3. Kaufland (+12, aktywny), 4. Lidl (+55, aktywny), 5. Kaufland (−30, przeterminowany, krycie 62 %), 6. Żabka (−9, przeterminowany), 7. Lidl (+20, wykorzystany), 8. Żabka (+34, wykorzystany). Daty w formacie DD.MM.RRRR („do DD.MM.RRRR”).
- Dolna nawigacja: „Bony” (aktywne), „Statystyki”, FAB (skaner), „Udostępnione”, „Ustawienia”.
- Kliknięcie w wiersz – ekran Bon. Filtr sieci zawęża listę (tylko wiersze wybranej sieci).
- Pusty stan: „Brak bonów. Dodaj pierwszy przyciskiem skanera.”

**Ekran 2 – Bon (szczegóły)** (`.d-content`, wstecz „Bon kaucyjny”; prawe przyciski: „Udostępnij” (ikona) i „Ustawienia bonu” (ikona koła zębatego)):
- Karta nagłówka: awatar sieci 42 px | nazwa sieci 20 px / 700 + „ważny do DD.MM.RRRR” (12 px, ikona zegara) | kwota 27 px / 900.
- Karta kodu (`.d-kod`, radius 24 px, padding 16 px 18 px 14 px):
  - Przełącznik „Kod kreskowy” / „Kod QR” (domyślnie kreskowy).
  - Biały obszar (radius 14 px): kod kreskowy (pasek 92 px wysokości, pasy czarne i białe o szerokościach 3–5 px) lub kod QR (25×25 modułów, 6 px każdy) i pod nim numer „5 xxxxxx xxxxx” (Consolas 14 px).
  - Napis „kod poglądowy – nie zadziała przy kasie” (11 px, wyśrodkowany).
  - Dla bonu wykorzystanego: nakładka „WYKORZYSTANY” (18 px / 900) na przyciemnionym kodzie (krycie 12 %).
- Karta wierszy (`.d-wiersze`): „Status” (odznaka), „Data wydania” (termin − 60 dni, DD.MM.RRRR), „Przypomnienie” „3 dni przed końcem”.
- **Suwak „przesuń, aby oznaczyć jako wykorzystany”** (`.d-suwak`):
  - Tor: wysokość 56 px, radius 16 px, tło `--pow`, cień.
  - Wypełnienie: gradient, od lewej, na starcie 56 px szerokości; rośnie wraz z gałką.
  - Tekst: „Przesuń, aby oznaczyć jako wykorzystany” – 13 px / 700, wyśrodkowany, z lewym wcięciem 60 px, kolor `--pom`; zanika w miarę przesuwania.
  - Gałka: 48×48 px, radius 14 px, ikona strzałki 34 px (`--tusz`), odstęp 4 px od krawędzi toru; po dojechaniu do końca zmienia ikonę na „ok”.
  - Zatwierdzenie: przesunięcie na ≥ 85 % długości i puszczenie (lub pełne przesunięcie). Wtedy: tor z pulsacją (zielona fala 14 px), toast „Oznaczono jako wykorzystany”, po ~1 s powrót do listy.
  - Animacja zachęty: gałka powoli przesuwa się o 6 px co 5 s; po kliknięciu „podpowiedź” (ruch 8 px).
- Dla bonu wykorzystanego lub przeterminowanego suwak zastępuje wyłączony przycisk „Bon wykorzystany” / „Bon przeterminowany” (`.d-btn`, krycie 50 %, z ikoną ok).
- Przycisk „Udostępnij bon” (`.d-btn.niebieski`): w demo toast „Udostępnianie jest dostępne w aplikacji”.

**Arkusz „Ustawienia bonu”** (z ikony koła zębatego; wjazd od dołu 0,25 s, tło przyciemnione `rgba(5,15,10,.5)`):
- Arkusz: tło `--pow`, radius 24 px 24 px 0 0, padding 8 px 16 px 18 px, uchwyt 40×4 px (kolor `--linia`).
- Nagłówek „Ustawienia bonu” (16 px / 900) + przycisk ✕ (36 px okrągły, tło `--tlo`).
- Wiersze (oddzielone linią `--linia`, padding 13 px 4 px, 14 px / 700):
  1. „Przywróć jako niewykorzystany” (ikona edycji) – dla bonu wykorzystanego aktywny; dla pozostałych wyłączony z podpisem „Bon nie jest oznaczony jako wykorzystany” (12 px, `--pom`).
  2. „Przypomnienie” (ikona dzwonka) – toast „Dostępne w aplikacji”.
  3. „Usuń bon” (ikona ostrzeżenia, kolor koralowy) – toast „Dostępne w aplikacji”.
- Po przywróceniu: toast „Przywrócono bon”.

**Ekran 3 – Dodaj bon (skaner)** (wstecz „Dodaj bon”):
- Ramka skanera (`.d-ramka`): wysokość 230 px, radius 24 px, gradient ciemnozielony; w środku kartka 130×190 px (`#F7F7F2`, obrót −3°, 12 pasków szarych `#CFD5CF`, co trzeci krótszy 60 %).
- Zielona linia skanowania (4 px, `--zielen`, poświata 14 px), przy skanowaniu przesuwa się w dół (10 % → 88 % wysokości, 1 s).
- Tekst pomocniczy: „W aplikacji robisz tu zdjęcie. W demo to symulacja.” (11 px, wyśrodkowany).
- Przycisk „Symuluj skan” (`.d-btn`, ikona aparatu). Po kliknięciu: tekst „Odczytujemy bon…”, przycisk wyłączony, po 0,7 s przejście do ekranu ładowania.

**Ekran 4 – Ładowanie („Odczytuję bon…”)**
- Wstecz „Dodaj bon”. Wyśrodkowana animacja: logotyp „KaucJuż” z obiegającą ramką (SVG 128×60, skalowany do 300 px szerokości, ruch 1,28 s w pętli) i napis „Odczytuję bon…” (14 px / 700, `--pom`). Czas: 1,8–2,4 s. Na ciemnym motywie linie białe / zielone.

**Ekran 5 – Sprawdź dane (formularz po odczycie)**
- Wstecz „Sprawdź dane”.
- Komunikat (`.d-skanowano`, zielony): „Odczytano ze zdjęcia – sprawdź, czy się zgadza”.
- Pola (`.d-pole`), losowe wartości startowe (sieć z listy, kwota 1,50–4,50 zł, termin 25–44 dni od dziś):
  1. **Sieć** – lista rozwijana: Biedronka, Lidl, Kaufland, Żabka, Auchan.
  2. **Kwota (zł)** – pole tekstowe z przecinkiem.
  3. **Termin ważności** (wariant ostrzegawczy żółty; dopisek „sprawdź”) – pole daty.
- Tekst błędu (koralowy, 11 px): „Podaj kwotę większą od zera.” / „Podaj termin ważności.”
- Przycisk „Zapisz bon” (`.d-btn`, ikona ok). Po zapisie: toast „Bon dodany do portfela”, powrót do listy z filtrem „Wszystkie”.

**Ekran 6 – Statystyki** (dolna nawigacja: „Statystyki” aktywna; pasek górny tylko tytuł „Statystyki”):
- Sekcja „Kwoty według statusu”: cztery słupki (`.d-slupek`, karty z cieniem):
  - Wszystkie 29,00 zł (100 %, gradient)
  - Aktywne 18,00 zł (62 %, gradient)
  - Wykorzystane 7,50 zł (26 %, niebieski)
  - Przeterminowane 3,50 zł (12 %, koralowy)
- Sekcja „Według sieci” (żółte słupki, wartość procentowa względem sumy wszystkich):
  - Biedronka 11,50 zł (40 %)
  - Lidl 5,50 zł (19 %)
  - Kaufland 6,00 zł (21 %)
  - Żabka 6,00 zł (21 %)
- Nagłówki sekcji: 12 px `--pom`, pogrubiony tytuł 15 px.

**Ekran 7 – Udostępnione / Ustawienia** (z dolnej nawigacji; w demo tylko informacja):
- Pasek górny z tytułem („Udostępnione” lub „Ustawienia”).
- Karta informacyjna (`.d-info`, zielona): „Ta część jest dostępna w aplikacji.”
- Przy kliknięciu w nawigację: toast „Dostępne w aplikacji”.

**Pełny ekran demo na telefonie** (dotyk, szerokość ≤ 860 px lub dotyk ≤ 1024 px): nakładka na cały ekran, tło `--tlo`:
- Pasek górny (`.demo-pasek`, tło `--pow`, cień, padding 6 px 10 px 6 px 14 px): etykieta „Wersja demo” (14 px / 900, `--pom`), przycisk resetu (38 px okrągły, ikona chmury), przycisk „✕ Opuść demo” (tło `--tusz`, tekst `--pow`, radius 999 px, 14 px / 700).
- Telefon bez obudowy, pełna szerokość (maks. 560 px), bez paska statusu, dolna nawigacja 76 px.
- Wysokość: 100 dvh. Przy zamknięciu wraca do podglądu.

### 3.3 Otwórz w aplikacji (`otworz.html` + `css/otworz.css`)

Strona bez menu; `robots: noindex`. Tło `--tlo`, cały ekran jest kolumną, treść wyśrodkowana.

- Nagłówek (`.gora`): wyśrodkowane logo 40 px wysokości, wewnątrz linku do strony głównej, padding 18 px 20 px, max 600 px.
- Główna karta (`.karta-otworz`): tło `--pow`, radius 24 px, cień `0 6px 20px rgba(12,36,25,.07)`, padding 34 px 24 px 30 px, max 440 px, szerokość 100 %, wyśrodkowana, na całej wysokości strony z marginesem 16 px 20 px 32 px.
  1. Kółko z ikoną 68 px (tło `--mieta`, ikona 32 px `--zielen-tekst`), margines dolny 20 px. Ikona zmienia się w JS: dla zaproszenia do grupy – ikona osób (`IKONA_GRUPA`), dla bonu – ikona bonu (`IKONA_BON`); w HTML domyślnie jest ikona telefonu.
  2. Nadtytuł (tylko dla zaproszeń, ukryty domyślnie): „ZAPROSZENIE DO GRUPY RODZINNEJ” – 13 px / 700, WIELKIE LITERY, `letter-spacing` .8 px, kolor `--zielen-tekst`.
  3. Tytuł H1: „Otwórz w aplikacji KaucJuż” – 22 px / 900, margines 10 px dół.
  4. Opis (15 px, `--pom`, margines dolny 20 px): „Ten bon można dodać do Twojego portfela w aplikacji.”
  5. Sekcja kodu grupy (ukryta domyślnie): ramka `.kod-ramka` (tło `--tlo`, obrys przerywany 2 px `--linia`, radius 16 px, padding 14 px 18 px); kod 28 px / 900, `letter-spacing` 6 px, wielkie litery, Consolas; przycisk „Kopiuj” (tło `--pow`, cień, radius 10 px, padding 6 px 10 px, 12,5 px / 700, ikona kopiowania 16 px). Pod spodem: „Kod możesz wpisać w aplikacji: **Społeczność → Dołącz kodem**” (13 px). W zaproszeniu do znajomych podpis: „Społeczność → Znajomi → Dodaj kodem”.
  6. Znacznik grupy (ukryty domyślnie): pigułka `--blekit-tlo` / `--blekit-tekst`, 13,5 px / 700, padding 8 px 14 px, ikona grupy 16 px.
  7. Komunikat „Zaproszenie wygasło” (ukryty domyślnie): pigułka `--koral-tlo` / `--koral-tekst`, 13,5 px / 700, padding 9 px 16 px, ikona ostrzeżenia.
  8. Akcje (`.akcje`, odstęp 12 px, margines górny 8 px):
     - „Otwórz aplikację” (`.glowny`: szerokość 100 %, padding 15 px, radius 16 px, 16 px / 700, gradient, tekst `#0C2419`, cień). Wygasła – krycie 50 %, bez cienia i kliknięcia.
     - „Nie masz aplikacji? Poznaj KaucJuż” (link, 14 px / 700, `--pom`, padding 10 px; najechanie: podkreślenie i `--tusz`).
- Stopka: „KaucJuż – Twoje bony kaucyjne w telefonie”, 12 px, `--pom`, wyśrodkowana, przyklejona do dołu.
- Różnice: w zaproszeniu do znajomych nadtytuł i opis zmieniają się (np. „Dodaj znajomego w aplikacji, aby wysyłać sobie bony.”). Teksty są generowane w JS – w Figmie wystarczy wariant „bon” oraz wariant „zaproszenie”.

### 3.4 Udostępniony bon (`u.html` + `css/u.css`)

Strona publiczna dla linku; `robots: noindex`, `referrer: no-referrer`. Tło `--tlo`.

**Układ**
- Desktop (≥ 900 px): kontener max 1040 px, dwie kolumny: po lewej karta kodu (`.kod`, kolumna 1,05fr), po prawej: karta nadawcy, lista bonów, baner CTA (kolumna 1fr), odstęp 14 px / 24 px. Lista ma wiersze; CTA na dole.
- Mobile (< 900 px): jedna kolumna, kolejność: nadawca → kod → lista → CTA; odstępy 14 px; boczne marginesy 18 px.
- Stan „wygasł”: jedna kolumna, max 560 px, widoczna tylko karta „Link wygasł lub został unieważniony” i CTA.

**Elementy**
1. **Nagłówek** (`.gora`, max 1040 px, padding 14 px 18 px; od 900 px: 18 px): logo 40 px wysokości po lewej, po prawej pigułka „bez logowania” (tło `--blekit-tlo`, tekst `--blekit-tekst`, 12 px / 700, padding 6 px 12 px 6 px 9 px, ikona kłódki 16 px).
2. **Komunikat sieci** (ukryty, tylko przy braku połączenia): pasek `--slonce-tlo` / `--slonce-tekst`, radius 14 px, padding 10 px 16 px, 13,5 px / 700: „Brak połączenia z siecią. Wyświetlam ostatnio zapisane dane.” + przycisk „Spróbuj ponownie” (tło `--tusz`, biały tekst, pigułka, 12,5 px; w ciemnym `--slonce-tekst` z tekstem `#0C2419`).
3. **Stan ładowania**: wyśrodkowany spinner 38 px (obrys 4 px `--linia`, akcent `--zielen`, obrót 0,8 s) i tekst „Wczytywanie udostępnionego bonu...”.
4. **Karta nadawcy** (`.karta.nadawca`, padding 12 px 16 px, radius 20 px, cień): awatar 44 px (tło `#007A47`, litera „K”, 18 px / 900) | tytuł 16 px / 700 („Udostępnione bony” lub nazwa nadawcy), meta 12,5 px `--pom`, „Link ważny do DD.MM.RRRR” | pigułka „udostępnione” (`--blekit-tlo`) – ukryta na mobile.
5. **Karta kodu** (`.karta.kod`, padding 16 px 18 px 18 px):
   - Wiersz górny: awatar 44 px (litera sieci, np. „B”), nazwa sieci 18 px / 700 (obcięta), meta „Bon 1 z 1” (13 px `--pom`), kwota 34 px / 900 po prawej (np. „0,00 zł”).
   - Przełącznik (`.toggle`): tło `--tlo`, pigułka, padding 4 px, margines 14 px pion; przyciski „Kod kreskowy” (aktywny) i „Kod QR”; aktywny: tło `--pow`, cień; 14 px / 700.
   - **Obszar kodu** (`.obszar`): zawsze biały (`#FFFFFF`) z czarnym kodem (wymóg skanera), radius 16 px, obrys 1 px `--linia`, padding 18 px 10 px 12 px, min-height 160 px.
     - Kod kreskowy: wysokość 112 px (mobile) / 150 px (desktop), wyśrodkowany.
     - Kod QR: maks. 200 px szerokości (desktop 240 px), wyśrodkowany.
     - Komunikat „Ten bon nie ma zapisanego kodu – pokaż adres placówki lub poproś nadawcę o zdjęcie.” (14 px, `#587066`).
     - Numer pod kodem: Consolas 15 px, odstęp 4 px, pogrubiony, czarny.
     - Nakładka „Wykorzystany” (po oznaczeniu): biała przezroczystość 92 %, ikona oka 28 px, tekst 18 px / 900, kolor `#0C2419`.
   - Miejsce wydania (`.placowka`, ukryte domyślnie): tło `--tlo`, radius 12 px, padding 8 px 12 px, 13 px / 700 `--pom`, ikona placówki (zielona), tekst „Ważny tylko w placówce: …”.
   - Pasek stanu (`.stan`): odznaka „aktywny” / „kończy się” / „przeterminowany” / „wykorzystany” (pigułki 12 px / 700, padding 4 px 10 px 4 px 7 px) + „aktualizacja: przed chwilą” (12 px `--pom`; ukryta na mobile).
   - Nawigacja bonów (`.nawig`, odstęp 8 px): przyciski „Poprzedni” (ikona strzałki w lewo) i „Następny” (ikona w prawo), tło `--tlo`, radius 14 px, padding 12 px, 14 px / 700; wyłączony – krycie 35 %.
   - Przycisk „Oznacz jako wykorzystany” (`.glowny`, gradient, tekst `#0C2419`, 15 px / 700, radius 16 px). Po kliknięciu pojawia się panel potwierdzenia (`.potw`, tło `--slonce-tlo`, radius 16 px, padding 14 px): „**Na pewno?** Tej operacji nie cofniesz na tej stronie. Bon zostanie oznaczony jako wykorzystany dla wszystkich, którzy mają ten link.” + przyciski „Tak, oznacz” (tło `--tusz`, biały tekst; w ciemnym `#16D67A`) i „Anuluj” (tło `--pow`, cień). Animacja wjazdu 0,2 s.
   - Przycisk „Dodaj do aplikacji” (`.wtorny`, ukryty domyślnie): tło `--pow`, obrys `--linia`, radius 16 px, 15 px / 700, ikona telefonu.
   - Narzędzia: przycisk „Pełny ekran kodu” (`.btn-narzedzie`, tło `--tlo`, pigułka, 12,5 px / 700, `--pom`, ikona 16 px), wyrównany do prawej. Tryb pełnoekranowy: obszar 100 vw × 100 vh, kod kreskowy 45 vh (maks. 320 px), QR maks. 60 vh, numer 26 px.
6. **Lista bonów** (`.karta.lista`, padding 16 px 18 px): nagłówek „Bony w tej grupie” (15 px / 700) + „do wykorzystania: 0,00 zł” (12 px `--pom`, po prawej). Wiersze (`.wiersz`, padding 10 px, radius 14 px, odstęp 12 px): awatar 36 px | nazwa 15 px / 700 + data (12 px) | kwota 17 px / 900. Aktywny wiersz: tło `--mieta`; wykorzystany: kwota przekreślona, kolor `--pom`. Pusty stan: „W tej grupie nie ma obecnie żadnych bonów.”
7. **Baner CTA** (`.cta`): gradient, radius 20 px, padding 18 px, cień `0 10px 26px rgba(15,199,160,.28)`, tekst `#0C2419`:
   - „**Masz własne bony? KaucJuż przechowa je w telefonie**” (17 px / 700)
   - „Pobierz aplikację KaucJuż: skanuje bony, pilnuje terminów i działa bez internetu.” (13 px)
   - Przycisk „Przejdź do KaucJuż” (`.p`, tło `#0C2419`, biały tekst, 14 px / 700, padding 11 px 16 px, radius 14 px, ikona strzałki).
8. **Karta martwego linku** (`.martwy`, ukryta domyślnie; pokazuje się w stanie wygasł): wyśrodkowana, padding 34 px 20 px; ikona w kole 64 px (tło `--koral-tlo`, ikona 32 px `--koral-tekst`); tytuł „Link wygasł lub został unieważniony” (24 px / 700); opis „Minął termin ważności tego linku albo właściciel go unieważnił. Poproś o nowy link.” (15 px `--pom`, max 420 px).
9. **Stopka** (max 1040 px, 12 px `--pom`, wyśrodkowana): „Każdy, kto ma ten link, może użyć bonu przy kasie. Po oznaczeniu zmiana jest natychmiast widoczna u nadawcy.”

**Komunikaty w JS** (do ułożenia w wariantach): „Bon oznaczony jako wykorzystany.”, „Tego bonu nie ma już w udostępnieniu.”, „Za dużo prób. Spróbuj za chwilę.”, „Przełączono na kod kreskowy.”, „Przełączono na kod QR.”, „Pełny ekran kodu” / „Zamknij pełny ekran”.

### 3.5 Polityka prywatności (`prywatnosc.html`)

Strona tekstowa (`style.css`):
- Nagłówek (`.gora`): logo 40 px po lewej; po prawej nawigacja: „Regulamin” i „Wróć na stronę główną” (pigułki 15 px).
- Treść (`.tekst-prawny`, max 760 px, wyśrodkowana, padding 32 px 16 px 56 px):
  - H1 „Polityka prywatności” (clamp 30–42 px, 900), pod nim „Ostatnia aktualizacja: 3 listopada 2026” (14 px, `--pom`).
  - H2 (22 px / 900, margines 28 px góra / 8 px dół): „Kto zbiera dane”, „Jakie dane zbieramy”, „Po co nam te dane”, „Podstawa przetwarzania”, „Jak długo przechowujemy dane”, „Gdzie są dane”, „Twoje prawa”, „Ciasteczka”.
  - Akapity i listy (kolor `--tusz`, 17 px, marginesy 8 px); listy z punktorami, zagnieżdżenie wcięciem 22 px.
  - Linki: kolor `--zielen-tekst`, podkreślenie.
- Stopka: linki (Strona główna · Regulamin · adres e-mail), zastrzeżenie 14 px.
- Uwaga: w kodzie HTML jest komentarz `<!-- DO POTWIERDZENIA -->` przy terminie przechowywania. W wizualizacji pokazujemy tekst bez komentarza.

### 3.6 Regulamin (`regulamin.html` + `js/regulamin.js`, `js/md.js`)

- Ten sam szablon co polityka prywatności (nagłówek z linkiem „Wróć na stronę główną”, stopka z trzema linkami).
- Treść jest pobierana z serwera i renderowana z Markdown: H1 (42 px / 900), H2 (22 px), H3 (18 px), H4 (16 px), listy, cytaty (lewa linia 4 px `--zielen`, tło `--mieta`, radius 12 px), kod (`--pole`, obrys `--linia`), poziome linie `--linia`.
- Pierwsza linia: „Wczytujemy regulamin…” (14 px `--pom`, rola status); po wczytaniu: „obowiązuje od DD.MM.RRRR” (w JS).
- Błąd: komunikat koralowy „Nie udało się wczytać regulaminu. Spróbuj ponownie później.” lub „Nie udało się połączyć. Sprawdź internet i spróbuj ponownie.”
- Treść samego regulaminu nie jest zapisana w plikach statycznych – do wizualizacji trzeba przyjąć przykładowy tekst.

### 3.7 Panel administratora (`admin/index.html` + `admin/admin.css` + `admin/admin-rozszerzenia.css` + `admin/*.js`)

Panel jest aplikacją jednostronicową: ekran logowania i główny ekran, przełączane przez JS. Desktop 1440 px: pasek boczny 260 px (stały, z lewej) + obszar treści (kontener max 1440 px, padding 28 px 40 px 60 px).

**Ekran logowania** – patrz sekcja 2.3 (karta 420 px, wyśrodkowana).

**Główny ekran (desktop)**

Pasek boczny `.pasek-boczny` (260 px szer., stały, tło `--pow`, prawy obrys `--linia`, padding 16 px 12 px):
- Nagłówek: logo 34 px wysokości (linia dolna `--linia`), odznaka „ADMIN” (gradient, 10 px / 900) – tu „ADMIN” lub „WŁAŚCICIEL” zależnie od rangi.
- Menu główne (8 pozycji, pionowo, odstęp 4 px; pozycja: ikona 18 px maski, nazwa 13 px / 700, skrót klawiszowy po prawej w postaci dwóch `kbd`, padding 9 px 12 px, radius 8 px; aktywna: tło `--mieta`, tekst `--zielen-tekst`):
  1. **Pulpit** (ikona wykresu) – skrót g p
  2. **Użytkownicy** (ikona osoby) – g u
  3. **Sieci** (ikona sklepu) – g s
  4. **Zdjęcia do nauki** (ikona aparatu) – g z
  5. **Zgłoszenia** (ikona dzwonka) – g g
  6. **Regulamin** (ikona edycji) – g r
  7. **Wersje** (ikona chmury synchronizacji) – g w
  8. **Testerzy** (ikona „ok”) – g t
- Dół paska (`margin-top: auto`, linia górna): status połączenia (kropka 8 px zielona z poświatą + „Sesja aktywna”, 11 px), przycisk „Skróty klawiszowe” (znak „?” w kółku 18 px, 12 px / 700, `--pom`), przycisk „Wyloguj” (ikona kłódki, tekst koralowy 12 px / 700, hover tło `--koral-tlo`).

Górny pasek `.gorny-pasek` (wysokość 64 px, sticky, tło `--pow`, dolny obrys, padding 0 32 px):
- Lewo: ścieżka („Panel / Pulpit”, 11 px / 700, WIELKIE LITERY) nad tytułem widoku (18 px / 900).
- Prawo: tekst „Zalogowano jako” z adresem e-mail (12 px / 700, ucinany do 220 px) + odznaka rangi; obok przestrzeń na akcje widoku (np. „+ Dodaj sieć”, „Opublikuj”).

Obszar treści: kontener widoków (odstęp 20 px między blokami).

**Zakładki (widoki) i ich układ**

**A. Pulpit** (`admin-pulpit.js`)
- Pasek sterowania (`.pulpit-sterowanie`: tło `--pow`, obrys, radius 8 px, padding 10 px 16 px): po lewej „Zaktualizowano: hh:mm:ss” (pogrubione) i „auto-odświeżanie: 60 s” z pulsującą zieloną kropką; po prawej przycisk „Odśwież teraz” (`btn-kontur btn-maly`).
- **13 kafli** w siatce 4 kolumny (1440) / 2 (≤1240) / 1 (≤560), odstęp 16 px. Każdy: tytuł (WIELKIE LITERY), wielka liczba (26 px / 900), pasek podstatystyk z odznakami:
  1. **Konta użytkowników** – liczba; „Nowe 7 dni” (+n, zielony), „Nowe 30 dni”, „Aktywne 30 dni”.
  2. **Rangi kont** – suma; „Użytkownicy”, „Admini” (niebieski), „Właściciel” (zielony).
  3. **Bony aktywne** – kwota w zł; „Liczba sztuk” (zielony).
  4. **Kończące się (≤ 7 dni)** – kwota; „Liczba sztuk” (żółty).
  5. **Wykorzystane bony** – kwota; „Liczba sztuk” (szary).
  6. **Przeterminowane bony** – kwota; „Liczba sztuk” (czerwony).
  7. **Zgłoszenia od użytkowników** – „N nowych”; „Przyjęte” (niebieski), „Zrobione” (zielony), „Odrzucone” (szary), „Nowe” (czerwony, gdy > 0).
  8. **Zdjęcia do weryfikacji** – liczba; „Zweryfikowane” (zielony), „Odrzucone” (szary), „Nowe” (żółty, gdy > 0).
  9. **Znajomi i grupy** – „N par”; „Grupy rodzinne”.
  10. **Aktualna wersja aplikacji** – „vX.Y.Z”; „Kod wersji” (zielony).
  11. **Udostępnienia (linki)** – liczba; „Aktywne linki” (niebieski, „n szt.”), „Oznaczenia przez link” („n razy”).
  12. **Zdjęcia do nauki** – liczba; „Zajęte miejsce” (rozmiar w kB/MB).
  13. **Zapisani testerzy** – liczba; „Lista” → „Pokaż” (zielony, link do zakładki).
  Kafle z odznakami jako przyciski otwierają odpowiednią zakładkę z filtrem.
- **Karta „Bony dodane dziennie (ostatnie 30 dni)”** (`.karta-pulpitu`, padding 20 px 24 px): tytuł 16 px / 900, opis 12 px „Dynamika dodawania bonów przez użytkowników w ujęciu dobowym”. Wykres SVG (viewBox 920×240, szerokość 100 %, min. 220 px): siatka pozioma przerywana `--linia`, etykiety osi Y (11 px `--pom`, po lewej), słupki zielone (`--zielen`, zaokrąglenie 3 px, najechanie `--turkus`), etykiety osi X co 5 dni („dd.mm”). Dymek przy najechaniu: tło `--tusz`, tekst `--pow`, 11 px / 700, zaokrąglenie 6 px, tekst „dzień: N bonów”.
- **Karta „Rozkład bonów według sieci”**: tytuł „Rozkład bonów według sieci”, opis „Liczba, suma wartości oraz udział w portfelach użytkowników”. Tabela: „Sieć” (awatar 28 px w kolorze sieci z literą + nazwa), „Liczba bonów” (wyrównane do prawej), „Suma wartości” (prawo), „Udział” (pasek 8 px w kolorze sieci, maks. 120 px + procent 11 px / 700, z przecinkiem). Puste: „Brak danych o sieciach.”

**B. Użytkownicy** (`admin-uzytkownicy.js` – „Konta użytkowników”)
- Pasek narzędzi: pole szukania („E-mail lub początek ID”), przycisk „Filtry” (ukrywa/pokazuje panel), licznik wyników (12 px / 700 `--pom`).
- Panel filtrów (`.panel-filtrow`): pola (siatka min 170 px): **Ranga** (Wszystkie / Użytkownik / Admin / Właściciel), **Blokada** (Wszystkie / Aktywne / Zablokowane), **Aktywność** (Dowolna / Ostatnie 7, 30, 90 dni), **Utworzono od**, **Utworzono do** (daty). Link „Wyczyść filtry”.
- Tabela (`.karta-tabeli`): kolumny w kolejności:
  1. E-mail (maska) – pogrubione
  2. Ranga – odznaka (Właściciel – odznaka w stylu „ADMIN” (gradient); Admin – niebieska; Użytkownik – szara)
  3. ID – pierwsze 8 znaków (mono 11 px) + przycisk kopiowania (⧉)
  4. Utworzono (DD.MM.RRRR GG:MM)
  5. Ostatnio aktywny
  6. Bony (liczba, wyrównana do prawej)
  7. Aktywne zł (kwota)
  8. Linki (liczba)
  9. Status – „Aktywny” (zielony) / „Zablokowany” (czerwony)
  10. Akcje (przyklejone do prawej): „Zablokuj”/„Odblokuj” (żółty / zwykły), „Wyloguj”, „Nadaj admina”/„Odbierz admina” (tylko właściciel), „Usuń” (koralowy). Przyciski zawijają się.
- Stopka: paginacja (opis „Strona X z Y”, „‹ Poprzednia”, bieżąca strona – pigułka `--mieta`, „Następna ›”).
- Pusty: „Brak użytkowników spełniających kryteria.”
- Okna potwierdzeń (`.modal-karta`): „Zablokowanie konta” (przycisk „Zablokuj”, żółte ostrzeżenie), „Wylogowanie użytkownika” („Wyloguj”), „Nadanie rangi admina” („Nadaj admina”), „Odebranie rangi admina” („Odbierz admina”, ostrzeżenie), „Usunięcie konta” – „Trwale usuń konto”, wymaga wpisania słowa „USUŃ” (pole tekstowe w modalu).

**C. Sieci** (`admin-sieci.js` – „Słownik sieci sklepów”)
- Pasek narzędzi: szukanie („Nazwa lub identyfikator sieci”), filtr „Status” (Wszystkie / Aktywne / Nieaktywne), przycisk „+ Dodaj sieć” (`btn-glowny btn-maly`) w górnym pasku.
- Tabela: „Awatar” (kółko 28 px w kolorze marki z literą, białe 13 px / 900), „Nazwa” (pogrubione), „Identyfikator” (mono, `kol-id`), „Bony” (liczba), „Kolejność” (liczba), „Tylko placówka” (odznaka Tak – niebieska / Nie – szara), „Status” (Aktywna – zielona / Nieaktywna – szara), „Akcje” – „Edytuj”.
- Modal „Dodaj nową sieć” / „Edytuj sieć” (520 px): podgląd awatara na żywo (blok `--pole`, obrys, padding 14 px 16 px; kółko 48 px w kolorze marki z literą, nazwa 15 px / 900, identyfikator mono 12 px), pola: **Identyfikator sieci (id) \*** (podpowiedź „Małe litery, cyfry i podkreślnik (2–30 znaków). Niezmienne po utworzeniu sieci.”), **Pełna nazwa sieci \***, dwa pola obok siebie: **Litera awatara (1 znak) \*** i **Kolejność wyświetlania** (liczba, domyślnie 0), **Kolor marki \*** (próbnik 38 px + pole HEX, domyślnie `#007A47`), panel dwóch checkboxów: „Tylko placówka wydania” (podpowiedź: „Bon honorowany wyłącznie w sklepie, w którym został wydany (aplikacja poprosi o adres).”) i „Aktywna w aplikacji” (domyślnie zaznaczony; „Sieć proponowana na liście wyboru przy dodawaniu nowych bonów przez użytkownika.”). Stopka: „Anuluj” (miękki) i „Zapisz sieć” (główny).
- Komunikaty walidacji (koralowe, 11 px / 700): „Identyfikator: 2–30 znaków (małe litery, cyfry, _).”, „Podaj nazwę sieci (min. 2 znaki).”, „Wymagany dokładnie 1 znak.”

**D. Zdjęcia do nauki** (`admin-proby.js`)
- Pasek narzędzi: filtry „Status” (Wszystkie / Do weryfikacji / Zweryfikowane / Odrzucone), „Sieć” (wszystkie z słownika), „Od dnia”, „Do dnia”.
- Siatka miniatur (`.siatka-miniatur.siatka-proby`, `repeat(auto-fill, minmax(150px, 1fr))`, odstęp 14 px): karta `.karta-miniatury` (obrys `--linia`, radius 8 px): ramka 3:4 z miniaturą (`object-fit: cover`); na zdjęciu: odznaka statusu u góry po lewej (Do weryfikacji – żółta, Zweryfikowane – zielona, Odrzucone – szara) i licznik ramek („▭ n”) u góry po prawej; pod spodem: „Sieć · kwota” (12 px / 700, obcięte) i data (10–11 px `--pom`). Najechanie: podniesienie 2 px, cień, obrys zielony.
- Pusty: „Brak zdjęć spełniających kryteria.”
- **Pełnoekranowa weryfikacja** (`#weryfikacja`, fixed, tło `--tlo`):
  - Górny pasek (padding 10 px 16 px, tło `--pow`, dolny obrys): „‹ Lista” (miękki, mały) | tytuł „Weryfikacja zdjęcia” (14 px) | licznik „n z N” (700 `--pom`) | odznaka statusu | metadane (12 px) | po prawej „‹ Poprzednie” / „Następne ›”.
  - Lewa część (scena, tło `#0A1410`): zdjęcie na białym płótnie (radius 6 px, cień), kursor krzyżyk; ramki pól rysowane przeciągnięciem w kolorach pól z sekcji 1.1, z uchwytami 8 punktów (kółka 11 px); wskaźnik ładowania „Ładowanie zdjęcia…” (biały tekst 14 px / 700).
  - Prawy panel (380 px, tło `--pow`, lewy obrys, padding 16 px, odstępy 10 px):
    - Nagłówek „Dane od użytkownika” (12 px / 900 WIELKIE LITERY): pola edycyjne z etykietami 12 px / 700 – „Sieć” (lista), „Kwota (zł)” i „Data wydania” w jednym rzędzie, „Termin ważności” (data).
    - Nagłówek „Mapowanie pól na zdjęciu” (12 px / 900): siatka 2 kolumny z pięcioma przyciskami pól (44 px wysokości, obrys 2 px, aktywny: obrys `--tusz` + zielony pierścień 3 px): kolorowy kwadrat 14 px + nazwa + klawisz „1”–„5”: Sieć (niebieski), Kwota (zielony), Data wydania (żółty), Termin (koralowy), Kod (fioletowy).
    - Lista ramek: wiersze z polem (listy rozwijane) i przyciskiem „×” (usuń ramkę, „Usuń ramkę n”); zaznaczona ramka: obrys `--zielen-tekst`, tło `--mieta`. Pusto: „Brak ramek.” (12 px `--pom`).
    - Przyciski (siatka 1,4fr / 1fr / 1fr): **Zatwierdź** (główny; wyłączony bez ramek, podpowiedź „Zatwierdzić można zdjęcie z co najmniej jedną ramką.”), **Odrzuć** (miękki), **Zapisz** (miękki). Dodatkowo: **Oznacz jako nowe** (mały miękki) i **Usuń zdjęcie** (mały koralowy) – tylko w zależności od statusu.
  - Okna: „Niezapisane zmiany” („Zamknij bez zapisu” / „Przejdź bez zapisu”), „Usunięcie zdjęcia” („Usuń trwale”).
  - Skróty: strzałki (poprzednie/następne), 1–5 (wybór pola), Delete (usuń ramkę), Ctrl+S (zapisz), Esc (wróć do listy).
  - Telefon/wąski ekran (≤ 900 px): scena 58 vh, panel pod spodem.

**E. Zgłoszenia** (`admin-zgloszenia.js` – „Zgłoszenia od użytkowników”)
- Pasek narzędzi: szukanie („Szukaj w treści zgłoszeń”), filtry „Status” (Wszystkie / Nowe / Przyjęte / Odrzucone / Zrobione), „Typ” (Wszystkie / Błąd / Pomysł / Inne).
- Lista kart (`.zgl-karta`, pionowo, odstęp 12 px; tło `--pow`, obrys, radius 14 px, padding 14 px 16 px, cień):
  - Nagłówek: odznaka typu (Błąd – czerwona, Pomysł – niebieska, Inne – szara) i odznaka statusu (Nowe – czerwona, Przyjęte – niebieska, Odrzucone – szara, Zrobione – zielona).
  - Metadane (12 px `--pom`): data, wersja, identyfikator; „konto usunięte” gdy brak konta.
  - Treść (14 px, interlinia 1,5, zachowane łamanie wierszy).
  - Przycisk „Obsłuż” (przełącza na „Zwiń”) i po rozwinięciu formularz (górny obrys): pole „Odpowiedź dla użytkownika” (`Odpowiedź widoczna dla użytkownika w aplikacji`, 3 wiersze, maks. 2000 znaków z licznikiem), „Prywatna notatka (niewidoczna dla użytkownika)” (2 wiersze), lista statusu i przycisk „Zapisz”. Komunikaty: „Zapisano zgłoszenie”, „Nie udało się zapisać zgłoszenia”.
- Pusty: „Brak zgłoszeń spełniających kryteria.”

**F. Regulamin** (`admin-regulamin.js`)
- Pasek: przełącznik trybu „Edytor / Podgląd” (widoczny ≤ 1100 px), przycisk „Opublikuj jako wersję N” (główny). Okno: „Publikacja wersji N”, „Opublikuj jako wersję N”.
- Układ dwóch kolumn (`.regulamin-dwa`, 1fr 1fr, odstęp 16 px; ≤ 1100 px: jedna kolumna):
  - Lewa: etykieta „Treść regulaminu w Markdown”, pole tekstowe mono 13 px, wysokość min. 62 vh, interlinia 1,5, zmiana rozmiaru pionowo.
  - Prawa: karta „Podgląd regulaminu” (padding 16 px 20 px, min. 62 vh, przewijana, max szerokość 760 px) – wyrenderowany Markdown (`.tekst-md`: H1 24 px, H2 19 px, H3 16 px, H4 14 px, cytat z lewą linią `--zielen`, kod mono).
- Historia wersji (lista `historia-element`, obrys 1 px, radius 8 px, padding 8 px 12 px): numer wersji, data, przycisk „Podgląd” / „Zwiń” (podgląd treści w ramce max 380 px), przycisk „Wczytaj” (okno „Zastąpić treść w edytorze?”). Pusto: „Brak wcześniejszych wersji.”

**G. Wersje** (`admin-wersje.js` – „Wersje aplikacji”)
- Formularz (max 720 px, karta):
  - Tytuł „Wgraj nową wersję APK”; opis: „Najnowsza wersja to ta z największym versionCode. Starsze trafiają do archiwum.”
  - Pola: **Plik APK (maks. 200 MB)** (wybór pliku, akceptuje `.apk`), para „Nazwa wersji” (placeholder „np. 0.3.0”, max 40) i „versionCode” (liczba, placeholder „versionCode”), **Notatki do wydania** (3 wiersze, placeholder „Co nowego w tej wersji”, max 2000), checkbox **Krytyczna** (podpowiedź: „Starsze wersje tracą funkcje sieciowe (aplikacja pokaże mocniejszy komunikat).”).
  - Pasek postępu (10 px, gradient, radius 999 px) z procentem (12 px / 700).
  - Przycisk „Wgraj APK” (główny). Komunikaty: „Wysyłanie pliku…”, „Plik wysłany, serwer liczy sumę kontrolną…”, „Wgrano wersję …”, „Plik jest większy niż 200 MB.”, „Podaj nazwę wersji (np. 0.3.0).”.
- Lista wydań (`.wydanie`, obrys, radius 8 px, padding 12 px 14 px; najnowsze: obrys i tło `--mieta`):
  - Nagłówek: nazwa wersji (16 px), odznaki „Najnowsza” (zielona), „Krytyczna” (czerwona).
  - Metadane (12 px): versionCode, rozmiar, data, SHA-256 (skrócony, z przyciskiem kopiowania „Kopiuj SHA-256”).
  - Notatki (13 px, zachowane łamanie).
  - Przyciski: „Pobierz APK” (link `btn-tabela`), „Usuń” (koralowy; okno „Usunięcie wydania”).
- Archiwum (`details`, „summary” z pogrubionym tytułem 14 px): starsze wersje.
- Pusto: „Nie wgrano jeszcze żadnej wersji aplikacji.”

**H. Testerzy** (`admin-testerzy.js` – „Zapisy na testy aplikacji”)
- Pasek narzędzi: szukanie („Szukaj po adresie e-mail”), licznik, przycisk „Pobierz CSV” (`btn-kontur btn-maly`).
- Tabela: „Adres e-mail” (z przyciskiem kopiowania), „Android” (odznaka „Android” zielona / „Inny” szara), „Data zapisu”, „Akcje” („Usuń”, koralowy; okno „Usunięcie wpisu testera”, „Usuń z listy”).
- Paginacja „‹ Poprzednia” / „Następna ›”. Pusto: „Brak zapisanych testerów.” / „Brak testerów spełniających kryteria.”

**Wspólne elementy zakładek**: każda zakładka ma tytuł w górnym pasku (np. „Konta użytkowników”, „Słownik sieci sklepów”, „Zgłoszenia od użytkowników”, „Zdjęcia do nauki”, „Regulamin”, „Wersje aplikacji”, „Zapisy na testy aplikacji”) i ścieżkę („Panel / …”).

**Toasty** (prawy dolny róg, sekcja 2.3): zielone (sukces), koralowe (błąd, 6 s), niebieskie (info, 3,5 s). Przykłady: „Konto zostało zablokowane”, „Nie udało się pobrać danych pulpitu”, „Zapisano zgłoszenie”.

**Okno skrótów klawiszowych** („Skróty klawiszowe panelu”, 640 px): trzy grupy: „Nawigacja po sekcjach” (g + litera – osiem pozycji), „Ogólne” (/ Pole wyszukiwania; Esc Zamknij okno; ? Ta lista), „Weryfikacja zdjęcia” (← / → Poprzednie / następne; 1–5 Wybór pola; Delete Usuń zaznaczoną ramkę; Ctrl+S Zapisz; Esc Wróć do listy). Stopka: przycisk „Rozumiem”.

**Modale** (ogólne): „Potwierdzenie” – tytuł (16 px / 900), treść (13 px), stopka: „Anuluj” (miękki) i przycisk akcji (koralowy lub główny). Wariant z polem słowa (USUŃ).

---

## 4. Niejasne lub do potwierdzenia

1. **Dane demo zależą od daty** – wartości statusów, „za N dn.” i daty w listach są liczone od dnia otwarcia; w Figmie trzeba przyjąć datę umowną i pokazać wszystkie cztery statusy.
2. **Losowe wartości na ekranie „Sprawdź dane”** (sieć, kwota, termin) – w projekcie statycznym przyjęto przykładowe wartości.
3. **Liczby na karcie hero strony głównej („12,50 zł”, „6,00 zł” itd.) są statyczne**, a w demo kwota aktywnych środków to 18,00 zł. Przyjęto wartości z HTML.
4. **Kolor logo „Rupary”** (`#0F766E`) nie pasuje do palety zieleni KaucJuż – to logo autora, zachowane bez zmian.
5. **Regulamin** – treść pochodzi z serwera (Markdown), w projekcie trzeba przyjąć treść przykładową.
6. **Ikony w `otworz.html` i `u.html`** są wpisane inline (inne ścieżki niż w `img/ikony/`); w Figmie dobrano odpowiedniki z Material Symbols.
8. **Stany pustych i błędów** zależą od odpowiedzi API; opisane są w teksty w JS, ale nie ma ich w HTML.
9. **Komentarz w polityce prywatności** („DO POTWIERDZENIA” przy okresie przechowywania) – tekst na stronie nie został zmieniony; warto go potwierdzić przed publikacją.
10. **Animacje** (pojawianie się sekcji, oś czasu, suwak, ładowanie) – w Figmie można zapisać jako prototypy lub notatki; `prefers-reduced-motion` ukrywa je u użytkowników.
