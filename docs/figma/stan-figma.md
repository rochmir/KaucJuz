# Stan pliku Figma „KaucJuz UI” – etap 1 (fundamenty i komponenty apki)

Plik: `F5JvVPNzDoIu1BPAXWUlgR` (konto edu, bez ograniczeń Startera). URL: https://www.figma.com/design/F5JvVPNzDoIu1BPAXWUlgR
Ten plik zastępuje stary raport (dotyczył pliku Dqrpn6dJgX6S7uvAv87spo).

## Strony
| Strona | ID | Zawartość |
|---|---|---|
| Tokeny | 0:1 | tablice kolorów Light/Dark, cienie, typografia, odstępy, promienie |
| Apka – komponenty | 2:2 | ikony, definicje komponentów, ramki pokazowe Light/Dark |
| Apka – ekrany | 2:3 | pusta (etap 2) |
| Strona – komponenty | 2:4 | pusta |
| Strona – widoki | 2:5 | pusta |
| Panel admina | 2:6 | pusta |

## Kolekcje zmiennych
| Kolekcja | ID | Tryby | Zawartość |
|---|---|---|---|
| Primitives | VariableCollectionId:2:7 | Wartość | 57 kolorów `paleta/<HEX>` (warianty z alfą: `paleta/FFCF5C-a16` itd.), scopes puste (ukryte w pickerach) |
| Color | VariableCollectionId:2:8 | **Light**, **Dark** | aliasy do Primitives; grupy `app/*` (nazwy z KaucColors, np. `app/zielenTekst`), `app/stale/*` (kolory na sztywno z kodu), `web/*` (nazwy CSS bez `--`), `web/stale/*`, `web/admin/*` (pow-wzniesiona, linia-ciemniejsza, pole, pole-hover, mieta-hover) oraz kolory cieni z alfą (`app/cienKarta`, `app/cienTurkus`, `app/cienZielen`, `web/cien*`, `web/admin/cien*`) |
| Spacing | VariableCollectionId:2:126 | Wartość | `sp/0 … sp/64` (0,2,3,4,6,8,10,12,14,16,18,20,22,24,28,32,36,40,48,56,64), scope GAP |
| Radius | VariableCollectionId:2:148 | Wartość | `r/app/*` (karta 20, przycisk 16, pole 18, pigulka 999, dolnyPasek 26, hero 24, kafelek 14, wiersz 12, tor 10, linia 3), `r/web/*`, `r/web/admin/*`; scope CORNER_RADIUS |

Code syntax: zmienne `app/*` mają ANDROID = `KaucColors.<nazwa>`; zmienne `web/*` mają WEB = `var(--<nazwa>)`; Spacing ma ANDROID `N.dp` i WEB `Npx`. Scopes ustawione wg roli (tło: FRAME_FILL/SHAPE_FILL, tekst: TEXT_FILL, obrys: STROKE_COLOR, cienie: EFFECT_COLOR, akcenty: ALL_FILLS+STROKE_COLOR).

Alfa: kolory z kodu zapisane jako ARGB (np. `#29FFCF5C`) zapisane poprawnie jako RGBA z alfą 16 % (sloncTlo, koralTlo, blekitTlo w Dark).

## Style
- Style tekstu (59): `app/*` (displayLarge … labelSmall, kwota, kwotaHero, kwotaHeroZl, kwotaNaglowek, kwotaKafelek, poleWartosc, pigulka, toast, odznaka, chip, wykorzystany, kodZaproszenia, kodBonu), `web/*` (h1, h1Mobile, teza, h2, h2Mobile, h3, lead, tekstHero, tekst, przycisk, przyciskMaly, etykietaPola, badge, nazwaTworcy, opisTworcy, stopka, mono), `web/admin/*` (naglowek, tytulKarty, opisKarty, kafelLiczba, tekst, przycisk, etykieta, podpowiedz, menu, logowanieTytul, sciezka, th). Lato Regular/Bold/Black; monospace: **Roboto Mono** (Consolas/Courier New niedostępne).
- Style efektów (16): `app/cien-karta`, `cien-przycisk`, `cien-hero`, `cien-fab`, `cien-migawka`, `cien-linia-skanu`; `web/cien`, `cien-zielen`, `cien-przycisk`, `cien-telefon`, `cien-fab`, `cien-arkusz`; `web/admin/cien`, `cien-karty`, `cien-duzy`, `cien-zielen`. **Kolor cienia jest związany ze zmienną** (z alfą), więc ten sam styl działa w Light i Dark.

## Strona Tokeny (0:1)
| Ramka | ID |
|---|---|
| Tokeny/Kolory/Light (próbki wszystkich grup + cienie) | 3:110 |
| Tokeny/Kolory/Dark | 3:477 |
| Tokeny/Typografia/apka | 4:2 |
| Tokeny/Typografia/strona i panel | 4:144 |
| Tokeny/Odstępy i promienie | 4:291 |

## Strona Apka – komponenty (2:2)
Ramki najwyższego poziomu: `Ikony` 6:2, `Definicje komponentów` 8:6 (jeden zestaw komponentów, związany ze zmiennymi, działa w obu trybach), `Pokaz komponentów apki/Light` 11:280 (explicit mode Light), `Pokaz komponentów apki/Dark` 11:949 (explicit mode Dark). Ramki pokazowe zawierają instancje wszystkich wariantów.

Komponenty (wszystkie w `Definicje komponentów`):
| Komponent | ID | Wariant / właściwości |
|---|---|---|
| CircleIconButton | 8:16 | Rozmiar 42/36/32; instance swap Ikona |
| Chip | 8:29 | Typ: Rodzinny, Admin, Ty, Sprawdź, Liczba |
| NetworkAvatar | 8:78 | Sieć (Biedronka, Lidl, Kaufland, Żabka, Auchan, Brak) x Rozmiar 28/40/44/48 |
| GradientButton | 8:109 | Wariant Primary/Soft/Ghost x Stan Normalny/Wyłączony/Ładowanie; Tekst, Ikona widoczna, Ikona (swap) |
| KaucCard | 8:110 | Tytuł, Treść |
| KaucTextField | 8:183 | Stan Normalny/Fokus/Błąd/Uwaga x Wartość Wypełnione/Puste; Etykieta, Ikona końcowa |
| StatusBadge | 10:38 | Status: Aktywny, Kończy się, Przeterminowany, Wykorzystany |
| FilterPill | 10:43 | Stan Zaznaczona/Niezaznaczona |
| TwoOptionToggle | 10:54 | Wybrany Lewy/Prawy |
| StatBar | 10:79 | Kolor Gradient/Błękit/Koral/Słońce |
| Toast | 10:85 | Akcja Bez akcji/Z akcją |
| Progress | 10:92 | Postęp 25/60/100 |
| Logo KaucJuż | 10:93 | (uproszczone, patrz niżej) |
| NavItem | 10:106 | Stan Aktywny/Nieaktywny; Ikona (swap) |
| KaucTopBar | 10:134 | Akcje Brak/Jedna/Dwie; Tytuł |
| Pasek portfela | 10:135 | – |
| KaucBottomBar (z FAB) | 10:307 | Aktywna: Bony/Statystyki/Społeczność/Ustawienia |
| Znak wodny petla | 11:118 | z `img/petla.svg`, krycie 13 % |
| KaucJuzLoader | 11:126 | Komunikat; pętla 11:125 (`Pętla loadera`) |
| Wiersz bonu | 11:176 | Zgaszony Nie/Tak; Nazwa sieci, Termin, Kwota, Rodzinny |
| Suwak bonu | 11:189 | Stan Początek/Potwierdzony |
| Dialog | 11:202 | Typ Zwykły/Usuwanie |
| Separator | 11:203 | – |
| Wiersz informacyjny | 11:210 | Separator Nie/Tak; Etykieta, Wartość |
| Wiersz ustawień | 11:219 | Typ Zwykły/Destrukcyjny |
| Baner skanu | 11:228 | Wynik Sukces/Niepowodzenie |
| Arkusz ustawień bonu | 11:229 | – |
| Arkusz wyboru sieci | 11:251 | – |

Ikony: 37 komponentów `Ikona/<nazwa>` w ramce 6:2 (24 z plików `img/ikony/*.svg` przez `createNodeFromSvg`, 12 dorysowanych ze ścieżek Material: arrow_back, close, check, keyboard_arrow_down, group, link, more_vert, delete, qr_code_scanner, flash, visibility_off, confirmation_number; `camera` = kopia photo_camera). Wektory związane z `app/tusz`, w komponentach nadpisywane na właściwy kolor.

## Odchylenia i uproszczenia
1. Brak skilla/zasobów MCP `figma-use` (brak narzędzia do czytania zasobów MCP w tym środowisku), pracowałem wg znajomości Plugin API.
2. Logo „KaucJuż” w pasku portfela i loaderze to tekst Lato Black (Kauc/Już), nie wektor z `logo.svg` (zawiera symbole `<use>`); pętla w loaderze jest wektorem z geometrii logo.
3. Ikona Group/Groups = `group`; ConfirmationNumber = własna ścieżka (bilet); brak wersji Filled/Outlined (aktywna/nieaktywna różnią się tylko kolorem i pigułką).
4. Ikony dorysowane z pamięci ścieżek Material – sprawdzone wizualnie, mogą nieznacznie różnić się od oryginałów.
5. Kolory marek sieci w NetworkAvatar są stałymi HEX (nie zmiennymi), zgodnie ze specyfikacją (pochodzą z API).
6. Nie odtworzono: gradientu cienia nad dolnym paskiem, paska stanu systemu (24 dp), wskaźnika ładowania „pull to refresh”, systemowego DatePickera.
7. TwoOptionToggle ma tło `tlo` jak w specyfikacji, więc na tle `tlo` jest niewidoczny (widoczny jest tylko zaznaczony segment).
8. Komponenty dialogu/arkuszy mają przykładowe teksty (poza „Usuń bon” i „Ustawienia bonu”, które są z kodu).
9. Próbka typografii H1 strony (56 px) zawija się przy prawej krawędzi tablicy (kosmetyka).

## Etap 2a – Ekrany 1–6 apki (strona „Apka – ekrany”, 2:3)
Każdy ekran: ramka 360x800, auto-layout, tło `app/tlo`, explicit mode kolekcji Color (Light `2:1` / Dark `2:2`). Układ: wiersz na ekran, Light x=0, Dark x=440 (odstęp 80), wiersze co 920 (800 + 120). Zbudowane z instancji komponentów etapu 1 (KaucTopBar, KaucTextField, GradientButton, Wiersz bonu, StatusBadge, NetworkAvatar, FilterPill, Baner skanu, Suwak bonu, TwoOptionToggle, Wiersz informacyjny, Separator, Pasek portfela, KaucBottomBar, Logo, Znak wodny petla); kolory, odstępy i promienie przez zmienne, teksty i cienie przez style.

| Ekran | Light | Dark |
|---|---|---|
| 01 Logowanie | 20:42 | 20:192 |
| 02 Rejestracja | 20:91 | 20:240 |
| 03 Portfel | 21:151 | 21:526 |
| 04 Bon | 21:399 | 21:732 |
| 05 Formularz bonu | 22:493 | 22:598 |
| 06 Skaner | 22:563 | 22:666 |

Odchylenia (etap 2a):
1. Rejestracja jest dłuższa niż 800 px – treść obcięta u dołu (jak w makiecie HTML; przycisk „Załóż konto” poza ramką).
2. Wiersz „Kaufland” w Portfelu jest odłączony od komponentu (detach), bo ma dodatkową linię „od: Jan”, której komponent nie ma.
3. Karty-pola Sieć / Termin ważności / Data wydania w formularzu (5) oraz kafle płci (2), hero, obszar kodu, kod kreskowy, ramka kamery, narożniki, latarka, migawka i pasek stanu (24 px) + pasek gestów (16 px) są rysowane od zera (brak komponentów), ze zmiennych i stylów.
4. Kod kreskowy to prostokąty (nie obraz); gradient kamery i linii skanu mają kolory związane ze zmiennymi `app/stale/skaner*`, `app/zielen`, `app/turkus`.
5. Przykładowe dane z makiet HTML (np. 46,84 zł w Portfelu, nie 12,34 zł ze specyfikacji).
6. TwoOptionToggle w ekranie Bon zmniejszony do 176 px szerokości (w komponencie 240).

## Etap 2b – Ekrany 7–12 apki (strona „Apka – ekrany”, 2:3)
Ten sam układ co 1–6 (ramka 360x800, Light x=0, Dark x=440, explicit mode kolekcji Color Light `2:1` / Dark `2:2`). Wiersze: 07 y=5520, 08 y=6440, 09 y=7360, 10 y=8280, 11 y=9200, 12 y=10120. Ramki Light są klonami ekranu 04 (pasek stanu i gestów), Dark to klony Light z innym trybem. Karty, wiersze i pigułki zbudowane z auto-layoutu ze zmiennych (kolory, odstępy, promienie), teksty i cień karty ze stylów; instancje: KaucTopBar, NetworkAvatar, GradientButton, Chip (Admin/Ty/Liczba), KaucBottomBar (08), Separator, TwoOptionToggle (12), ikony group/link/more_vert.

| Ekran | Light | Dark |
|---|---|---|
| 07 Udostępnianie | 26:954 | 26:1119 |
| 08 Społeczność | 26:1181 | 26:1340 |
| 09 Udostępnione bony | 26:1380 | 26:1543 |
| 10 Znajomi | 28:709 | 28:867 |
| 11 Grupa rodzinna | 28:921 | 28:1086 |
| 12 Bon od znajomego | 28:1141 | 28:1262 |

Odchylenia (etap 2b):
1. Wzorowane na makietach HTML: w 07 żaden znajomy nie jest zaznaczony, lista znajomych i opcje ważności są ucięte po prawej (przewijane poziomo); w 08 kafle w wierszu mają różną wysokość (align flex-start jak w HTML).
2. Awatary 36 dp to wariant 40 zmniejszony do 36 (litera nie skalowana); awatary osób to wariant „Brak” z wypełnieniem `app/zielenTekst`.
3. Kwota 18 sp Black użyła stylu `app/wykorzystany` (18/Black); „sem” (SemiBold) w listach to `app/titleMedium` (Bold).
4. Chipy ważności linku (07) i przyciski tekstowe („Usuń”, „Zmień nazwę”), kółko ikony kafla (08) rysowane od zera ze zmiennych; odstępy między elementami to ramki „Odstęp N” z paddingiem związanym ze zmienną.
5. Menu „więcej” (11) to ikona more_vert bez menu rozwijanego; okna dialogowe i stany alternatywne (bez grupy, błędy, ładowanie) nie są rysowane (poza zakresem makiet 07–12).

## Etap 2c – Ekrany 13–18 apki (strona „Apka – ekrany”, 2:3)
Ten sam układ (ramka 360x800, Light x=0, Dark x=440, explicit mode kolekcji Color Light `2:1` / Dark `2:2`, wiersze co 920). Ramki Light są klonami ekranów 08 (z dolnym paskiem / bez Wstecz) lub 09 (z Wstecz) z wyczyszczoną „Kolumną”; Dark to klony Light z trybem Dark. Karty, kafle, chipy i dialogi z auto-layoutu ze zmiennych (kolory, odstępy, promienie), teksty i cień karty ze stylów; instancje: KaucTopBar, KaucBottomBar (14, 16), KaucTextField, NetworkAvatar, GradientButton, StatBar (zdetachowane, patrz niżej), Wiersz informacyjny, Separator, Wiersz ustawień (3 wiersze konta). Dodano 9 ikon w ramce Ikony (6:2): `calendar_month` 31:1054, `logout` 31:1057, `delete_forever` 31:1060, `archive` 31:1063, `chevron_right` 31:1066, `feedback` 31:1069, `info` 31:1072, `privacy_tip` 31:1075, `open_in_new` 31:1078.

| Ekran / stan | y | Light | Dark |
|---|---|---|---|
| 13 Archiwum | 11040 | 34:797 | 34:903 |
| 13 Archiwum – szczegóły (dialog) | 11960 | 34:953 | 34:1087 |
| 14 Statystyki | 12880 | 35:881 | 35:1034 |
| 14 Statystyki – stan pusty | 13800 | 35:1057 | 35:1177 |
| 15 Profil – Mój profil (EDIT) | 14720 | 35:1199 | 35:1296 |
| 15 Profil – Uzupełnij profil (COMPLETE) | 15640 | 35:1325 | 35:1438 |
| 15 Profil – Uzupełnij profil, błędy | 16560 | 35:1470 | 35:1587 |
| 16 Ustawienia | 17480 | 45:1190 | 45:1370 |
| 16 Ustawienia – usunięcie konta (dialog) | 18400 | 45:1433 | 45:1611 |
| 16 Ustawienia – zgoda na naukę (dialog) | 19320 | 45:1684 | 45:1855 |
| 17 Zgłoszenie – wpisana treść | 20240 | 45:1928 | 45:2029 |
| 17 Zgłoszenie – po wysłaniu | 21160 | 45:2076 | 45:2166 |
| 17 Zgłoszenie – błąd sieci, pusta lista | 22080 | 45:2202 | 45:2284 |
| 18 Wersja – dostępna aktualizacja (krytyczna) | 23000 | 47:1559 | 47:1636 |
| 18 Wersja – pobieranie | 23920 | 47:1664 | 47:1739 |
| 18 Wersja – błąd sumy kontrolnej | 24840 | 47:1767 | 47:1843 |
| 18 Wersja – najnowsza | 25760 | 47:1870 | 47:1934 |

Odchylenia (etap 2c):
1. Instancje StatBar w ekranie 14 zostały odłączone (detach): zmiana szerokości wypełnienia wewnątrz instancji nie działała (resize ignorowany). W stanie pustym paski mają ukryte wypełnienie.
2. Ekran 16 jest dłuższy niż 800 px (przewijany) – sekcja „O aplikacji” jest ucięta u dołu ramki, jak w makiecie. Pełna treść w ramce `Kolumna` (clip).
3. Przełącznik Material 3 (52x32, gałka 24) i pasek postępu aktualizacji (8 px) rysowane od zera ze zmiennych (brak komponentów); kafle płci, chipy rodzaju zgłoszenia, pigułki statusu zgłoszeń, karty zgłoszeń, blok krytyczny i okna dialogowe z treścią (dialogi z makiet mają więcej treści niż komponent Dialog) – od zera.
4. Przyciski dialogów: „Usuń” w oknie szczegółów archiwum jest Regular (jak w makiecie HTML, nie Bold jak w spec), przyciski zawijają się do dwóch wierszy wyrównanych do prawej; „Anuluj” Regular.
5. Pole „Treść” (17) to instancja KaucTextField z wysokością 140; kursor tekstowy nie jest rysowany (tylko stan Fokus). Pole „Imię” w stanie startowym (15) jest puste ze stanem Fokus.
6. Bez kolejnych stanów spoza makiet (okno usuwania bonu z 3.14, wylogowanie, DatePicker, ładowanie listy zgłoszeń).
7. Wartość `Wersja 0.3.0 · dostępna aktualizacja` z separatorem „ · ”; ikony kółka konta i wierszy przekolorowywane na zmienne (`app/tusz`, `app/koralTekst`, `app/pom`, `app/zielenTekst`).

## Etap 3a – Strona www, część 1 (strony „Strona – komponenty” 2:4 i „Strona – widoki” 2:5)

### Strona – komponenty (2:4)
Ramki najwyższego poziomu: `Definicje komponentów strony` (komponenty, tryb Light) 55:1064 (ID korzenia: sekcje `Sekcja/<nazwa>` w jednej ramce 1700 px), `Pokaz komponentów strony/Light` 64:205 i `Pokaz komponentów strony/Dark` 64:1095 (explicit mode Light/Dark kolekcji Color, instancje wszystkich wariantów). Wszystko związane ze zmiennymi `web/*`, odstępami `sp/*`, promieniami `r/web/*` (brak zmiennej: `r/app/*`), stylami tekstu `web/*` i stylami cieni `web/cien*`; jeden zestaw działa w obu trybach.

| Komponent | ID | Warianty / właściwości |
|---|---|---|
| Logo KaucJuż | 55:1073 | pętla z SVG + napis Lato Black (Kauc / Już), kolory `web/tusz` i `web/stale/zielen-logo` |
| Przycisk | 55:1125 | Wariant Podstawowy/Miękki/Niebieski x Rozmiar Normalny/Mały x Stan Normalny/Wyłączony; Tekst, Ikona widoczna, Ikona (swap) |
| Odznaka | 55:1148 | Kolor Zielona/Żółta/Koralowa/Niebieska/Szara; Tekst, Ikona widoczna, Ikona |
| Ikona w kole | 55:1163 | Kolor Zielony/Żółty/Niebieski/Koralowy; Ikona |
| Przystanek drogi bonu | 55:1186 | Typ Zwykły/Nasz x Rozmiar 56/44; Tekst, Ikona |
| Pole formularza | 55:1205 | Stan Normalny/Fokus x Wartość Puste/Wypełnione; Etykieta |
| Pole wyboru (zgoda) | 55:1216 | Zaznaczone Nie/Tak; Tekst |
| Komunikat | 55:1225 | Typ OK/Błąd/Info; Tekst |
| Pasek postępu | 55:1234 | Postęp 0/60/100 (szer. 320) |
| Miniatura zdjęcia | 55:1254 | Stan Zwykła/Gotowa/Błąd |
| Pozycja menu | 55:1269 | Układ Desktop/Mobile x Stan Zwykła/Aktywna/CTA; Tekst |
| Nagłówek desktop (nawigacja) | 58:1086 | pojedynczy komponent 1440 (logo + 7 pozycji + CTA) |
| Nagłówek mobile (menu) | 58:1161 | Menu Zamknięte/Otwarte (otwarte z panelem pigułek) |
| Stopka | 58:1176 | Układ Desktop/Mobile |
| Nagłówek sekcji | 58:1201 | Układ Desktop/Mobile x Lead Nie/Tak; Tytuł, Lead |
| Karta | 58:1210 | Wariant Zwykła/Miętowa; Tytuł, Treść |
| Pigułka udostępnij | 58:1221 | Układ Desktop/Mobile |
| Wiersz z ikoną | 58:1224 | wskazówki i lista demo (ikona „ok” podmieniana przez swap zagnieżdżonej ikony) |
| Ostrzeżenie | 58:1231 | – |
| Powód | 59:1169 | Układ Desktop/Mobile x Kolor Zielona/Żółta/Niebieska; Tytuł, Opis, Ikona |
| Krok osi | 59:1184 | Układ Desktop/Mobile; Numer, Tytuł, Opis |
| Założenie | 59:1235 | Układ x Kolor (4); Tytuł, Opis, Ikona |
| Wyzwanie | 59:1270 | Układ x Kolor (4); Tekst, Ikona |
| Twórca | 59:1295 | Typ Litera/Rupary; Nazwa, Opis, Litera |
| Mini bon | 59:1333 | Sieć Biedronka/Lidl/Kaufland/Żabka/Auchan; Nazwa, Opis, Kwota |
| Karta portfela | 59:1336 | karta hero z 3 mini bonami |
| Karta – prześlij zdjęcia | 59:1369 | – |
| Karta – wyślij mailem | 59:1393 | – |
| Karta – zapis do testów | 59:1412 | – |
| Telefon demo | 63:1493 | Stan Podgląd (rozmyty + „Uruchom demo”) / Uruchomiony; 376x796 |

Dodane style tekstu (poza etapem 1): `web/nav`, `web/male`, `web/krokNr`, `web/kwotaHero`, `web/wyzwanie`, `web/wyzwanie17`, `web/pole16`, `web/drogaEtykieta`, `web/drogaEtykietaNasz`, `web/drogaEtykieta13`, `web/drogaEtykietaNasz13`, `web/mini`, `web/zal`, `web/zal16`, `web/avatarLitera`.

### Strona – widoki (2:5)
| Ramka | ID | Rozmiar |
|---|---|---|
| Strona główna – desktop | 69:1070 | 1440 x ok. 5077, x=0 |
| Strona główna – mobile | 71:1586 | 390 x ok. 6656, x=1520 (odstęp 80) |

Sekcje (ramki `Sekcja/…` w auto-layoutcie): Nagłówek, Hero, Czym jest, Dlaczego, Jak to działa, Demo, Założenia, Co jest trudne, Zdjęcia bonów, Zapisz się do testów, Twórcy, Stopka. Wszystko z instancji komponentów powyżej. Telefon w sekcji Demo: instancja `Telefon demo` (Podgląd), w mobile zmniejszona do 260 px (rescale).

### Odchylenia (etap 3a)
1. Logo: pętla z `logo.svg` (importowana ścieżki, bez symboli `<use>`) + napis jako tekst Lato Black 14 px; proporcje napisu przybliżone.
2. Znak wodny (pętla, krycie 13 %) w karcie portfela i telefonie to wektor z `petla.svg`, a nie komponent apki.
3. Podkreślenie „zakreślacza” pod „do systemu kaucyjnego.” (.znacznik) pominięte, zostaje zielony kolor tekstu. Gradient 135° ustawiony macierzą (przybliżenie).
4. Telefon demo uproszczony: pasek statusu z kropek, 5 wierszy bonów z datami umownymi (dziś = 18.11.2026), kafelki statystyk bez ikon, bez wiersza przeterminowanego widocznego w kadrze; rozmycie to Layer blur 3 (bez desaturacji 75 %).
5. Ikony w komponentach z wymianą (swap) tracą nadpisany kolor po podmianie; w widokach kolor ustawiany jest ponownie na instancji.
6. Pole formularza w trybie Dark ma kolor `web/pole` równy tłu strony (jak w CSS), więc jest niewidoczne bez obrysu.
7. H1 hero złamany ręcznie po „Bony kaucyjne” (wg specyfikacji), a nie przez zawijanie.
8. Mobile: „Czym jest” używa stylu `web/h2Mobile` (26 px) zamiast osobnego stylu tezy; pole „Zdjęcia”: komunikaty (puste) nie rysowane; wspólne pole „Pasek postępu” i „Miniatura zdjęcia” istnieją jako komponenty, ale nie występują w widoku (ukryte na starcie).
9. Hover/animacje, sticky i stan otwartego menu w widoku nie są pokazane (menu otwarte jest wariantem komponentu).

## Etap 3b – Strona www, część 2 (strona „Strona – widoki”, 2:5)
Ramki pod stroną główną (strona główna kończy się na y=6656), odstęp 120 px. Desktop x=0, mobile x=1520, tryb Light (explicit mode kolekcji Color `2:1`). Z instancji komponentów strony (Przycisk, Odznaka, Pozycja menu, Logo) oraz elementów z auto-layoutu ze zmiennych `web/*`, `sp/*`, `r/web/*`; cienie ze stylów `web/cien*`.

| Ramka | ID | Rozmiar | y |
|---|---|---|---|
| Demo strony głównej – ekrany telefonu (12 telefonów w rzędzie) | 74:975 | 5512 x 1139 | 6776 |
| Otwórz link – desktop / mobile (bon) | 77:1269 / 77:1298 | 1440x900 / 390x844 | 8035 |
| Otwórz link – zaproszenie do grupy – desktop / mobile | 77:1327 / 77:1372 | j.w. | 9055 |
| Otwórz link – zaproszenie do znajomych – desktop / mobile | 77:1417 / 77:1458 | j.w. | 10075 |
| Otwórz link – zaproszenie wygasło – desktop / mobile | 77:1499 / 77:1545 | j.w. | 11095 |
| Polityka prywatności – desktop / mobile | 77:1591 / 77:1662 | 1440x1616 / 390x2440 | 12115 |
| Regulamin – desktop / mobile (przykładowy Markdown) | 77:1733 / 77:1791 | 1440x1129 / 390x1508 | 14647 |
| Udostępniony bon – ładowanie – desktop / mobile | 80:1405 / 80:1435 | 1440x900 / 390x844 | 16247 |
| Udostępniony bon – kod kreskowy – desktop / mobile | 80:1465 / 80:1642 | 1440x900 / 390x1171 | 17267 |
| Udostępniony bon – kod QR | 80:1804 / 80:2033 | 1440x900 / 390x1248 | 18558 |
| Udostępniony bon – potwierdzenie „Na pewno?” | 80:2256 / 80:2441 | 1440x900 / 390x1326 | 19926 |
| Udostępniony bon – wykorzystany | 80:2611 / 80:2792 | 1440x900 / 390x1171 | 21372 |
| Udostępniony bon – brak połączenia | 80:2958 / 80:3139 | 1440x900 / 390x1253 | 22663 |
| Udostępniony bon – brak kodu i placówka | 80:3305 / 80:3431 | 1440x900 / 390x1283 | 24036 |
| Udostępniony bon – link wygasł | 80:3551 / 80:3591 | 1440x900 / 390x844 | 25439 |

Demo (74:975): kolumny 01 Podgląd (instancja `Telefon demo`), 02 Bony – lista (góra), 03 Bony – lista po przewinięciu (razem 8 bonów), 04 Bon + suwak, 05 Suwak przesunięty + toast, 06 Bon wykorzystany, 07 Arkusz „Ustawienia bonu”, 08 Skaner, 09 Ładowanie, 10 Formularz „Sprawdź dane”, 11 Statystyki, 12 Udostępnione/Ustawienia (info + toast). Telefon 376x796, ekran 360x780, dane startowe z `demo.js`, „dziś” = 18.11.2026.

### Odchylenia (etap 3b)
1. Teksty nowych widoków (poza stylami z etapu 3a: `web/tekst`, `web/stopka` w stronach prawnych i `Przycisk`/`Odznaka`/`Pozycja menu` jako instancje) mają rozmiar i wagę ustawione ręcznie, bez stylów tekstu; kolory i odstępy związane ze zmiennymi, tam gdzie istnieje zmienna o danej wartości (inne odstępy np. 34, 30 – wartości surowe).
2. Telefony demo: nagłówek (logo, dzwonek, profil), hero, filtry, nagłówek listy, wiersz bonu, pasek statusu i dolna nawigacja to klony z telefonu komponentu `Telefon demo` (nie instancje); aktywna pozycja nawigacji przekolorowana ręcznie. Przyciemnienie arkusza (`rgba(5,15,10,.5)`) i gradient skanera są stałymi kolorami, nie zmiennymi. Animacje (pulsacja suwaka, linia skanu, obieg ramki logo) nie są odtworzone; ładowanie to statyczne logo 300 px.
3. Brak: wersji pełnoekranowej demo na telefonie, ekranu błędu formularza demo, trybu Dark nowych ramek, pełnego ekranu kodu (u.html), „Nie udało się wczytać regulaminu” (stan błędu regulaminu), stanów „Za dużo prób”/toastów JS.
4. Otwórz link: stan „bon” i trzy stany zaproszeń (grupa, znajomi, wygasłe); teksty zaproszeń (kod „K7Q 2XM”, „Grupa „Rodzina” · admin: Jan · 3 osoby”, „Jan zaprasza Cię do znajomych w KaucJuż”) są przykładowe, wg szablonów z `otworz.js`. Cień karty to `web/cien` (bliski, nie identyczny z 0 6 20 .07). Ikona bonu = `confirmation_number`.
5. u.html: dane przykładowe (3 bony: Biedronka 6,00 / Lidl 2,50 / Kaufland 4,00, link ważny do 25.11.2026, miejsce wydania „Biedronka, ul. Piłsudskiego 12”); teksty nadawcy („3 bony w udostępnieniu”) przybliżone. Kod kreskowy i QR to prostokąty (QR nie jest poprawnym kodem). Wysokości mobile hug (do 1326 px), desktop min. 900.
6. Regulamin: treść wymyślona (nagłówki H1–H3, listy, cytat, blok kodu, linia, link); prawdziwy tekst jest na serwerze. Stopki stron prawnych zbudowane od zera (linki + zastrzeżenie), nie z komponentu `Stopka` (ma inne linki).
7. Mobile stron prawnych: nagłówek z zawijaniem (logo + linki w jednym wierszu, bo mieszczą się); nagłówek Otwórz link i u.html używa instancji `Logo KaucJuż` 85x40 jak w stronie głównej.

## Etap 3c – Panel admina (strona „Panel admina”, 2:6)
Układ: komponenty od y=0, ramki pokazowe pod nimi (Light x=0, Dark x=1920), potem widoki w pionie co 120 px (Light x=0, Dark x=1560, ten sam y). Explicit mode kolekcji Color: Light `2:1` / Dark `2:2` (panel ma tryb ciemny w CSS przez `prefers-color-scheme`). Wszystko z auto-layoutu; kolory, odstępy, promienie związane ze zmiennymi (`web/*`, `web/admin/*`, `sp/*`, `r/web/admin/*`), teksty ze stylów `web/admin/*`, cienie ze stylów `web/admin/cien*`. Dodane style tekstu: `web/admin/badge`, `odznakaAdmin`, `przyciskMaly`, `przyciskTabela`, `kafelTytul`, `monoMaly`, `monoKbd`, `h4`, `awatar13`, `awatar22`, `tekst13Bold`.

### Komponenty (ramka `Definicje komponentów panelu` 82:12; ramki pokazowe `Pokaz komponentów panelu/Light` 99:2119, `/Dark` 100:4512)
| Komponent (zestaw) | ID | Warianty / właściwości |
|---|---|---|
| Przycisk panelu | 82:47 | Wariant Główny/Miękki/Kontur/Koral x Rozmiar Normalny/Mały x Stan Normalny/Wyłączony; Tekst |
| Przycisk w tabeli | 82:56 | Typ Zwykły/Koral/Ostrzeżenie; Tekst |
| Odznaka | 82:71 | Kolor Zielony/Ostrzeżenie/Czerwony/Niebieski/Szary/Admin (gradient, rangi: Admin = „WŁAŚCICIEL”, Niebieski = „Admin”, Szary = „Użytkownik”); Tekst |
| Pole tekstowe | 82:104 | Stan Normalny/Fokus/Błąd x Wartość Puste/Wypełnione; Etykieta, Wartość, Podpowiedź |
| Pole wyszukiwania | 82:115 | Wartość Puste/Wypełnione; Tekst |
| Pole wyboru (opcja) | 82:130 | Zaznaczone Nie/Tak; Tytuł, Opis |
| Awatar sieci | 82:137 | Rozmiar 28/48; Litera (kolor marki nadpisywany na instancji) |
| Podstatystyka | 85:31 | Kolor Zwykły/Zielony/Niebieski/Szary/Czerwony/Ostrzeżenie |
| Kafel statystyk | 85:78 | Podstatystyki 1/2/3/4; Tytuł, Liczba |
| Paginacja | 85:102 | Strona Pierwsza/Środkowa/Ostatnia; Opis |
| Toast | 85:123 | Typ Sukces/Błąd/Info; Treść |
| Modal potwierdzenia | 85:157 | Typ Standardowy/Ze słowem; Tytuł, Tekst (przyciski to zagnieżdżone instancje Przycisku) |
| Pozycja nawigacji | 85:178 | Stan Zwykła/Aktywna; Etykieta, Skrót |
| Pasek boczny | 85:1027 | Aktywna = Pulpit/Użytkownicy/Sieci/Zdjęcia do nauki/Zgłoszenia/Regulamin/Wersje/Testerzy (260x900, logo, odznaka ADMIN, status sesji, skróty, Wyloguj) |
| Górny pasek | 85:1030 | Ścieżka, Tytuł, E-mail (odznaka rangi) |
| Wykres dzienny (30 słupków, siatka, oś) | 85:1040 | jeden komponent z przykładowymi danymi |

### Widoki (Light / Dark)
| Widok | Light | Dark | Rozmiar |
|---|---|---|---|
| 01 Logowanie | 88:636 | 99:2794 | 1440x900 |
| 01 Logowanie – błąd | 88:664 | 99:2806 | 1440x900 |
| 02 Pulpit (13 kafli, wykres, rozkład wg sieci) | 88:694 | 99:2820 | 1440x1587 |
| 03 Użytkownicy (filtry rozwinięte, tabela, paginacja) | 88:1147 | 99:2951 | 1440x1023 |
| 04 Sieci | 88:1601 | 99:3216 | 1440x900 |
| 05 Zdjęcia do nauki – lista | 94:1295 | 99:3401 | 1440x919 |
| 06 Weryfikacja zdjęcia (pełny ekran, ramki pól) | 94:2011 | 99:3965 | 1440x900 |
| 07 Zgłoszenia (jedno rozwinięte „Obsłuż”) | 94:2194 | 99:4120 | 1440x1034 |
| 08 Regulamin (edytor, podgląd, historia) | 97:1604 | 99:4183 | 1440x1014 |
| 09 Wersje (formularz z postępem 64 %, aktualna, archiwum) | 97:1767 | 99:4232 | 1440x1270 |
| 10 Testerzy | 97:1986 | 99:4320 | 1440x900 |

### Modale (osobne ramki 1440x900 z przyciemnieniem)
| Modal | Light | Dark |
|---|---|---|
| Potwierdzenie – zablokowanie konta | 98:1986 | 99:4438 |
| Potwierdzenie – usunięcie konta (wpisz USUŃ) | 98:2001 | 99:4441 |
| Potwierdzenie – nadanie rangi admina | 98:2021 | 99:4444 |
| Sieć – dodawanie | 98:2036 | 99:4447 |
| Sieć – dodawanie, błędy walidacji | 98:2098 | 99:4479 |
| Sieć – edycja (Biedronka) | 98:2160 | 99:4511 |
| Skróty klawiszowe | 98:2222 | 99:4543 |

### Odchylenia (etap 3c)
1. Złożone elementy (karta panelu, tabela z wierszami, pasek narzędzi, panel filtrów, karta zgłoszenia, wydanie, historia regulaminu, miniatura zdjęcia, modal sieci i skrótów) są zbudowane funkcją z auto-layoutu i instancji komponentów, nie jako osobne komponenty (instancji nie da się rozszerzać o dzieci).
2. Rozmiary karty logowania (420, padding 32) przybliżone; styl `.wydanie.najnowsze` (zielony obrys 2 px) i szerokość modalu skrótów 640 wg CSS/zgadywane tam, gdzie CSS nie podaje wprost.
3. Przycisk Główny ma cień stylu `web/admin/cien-zielen` (0 5 14), nie 0 2 6 z CSS; Koral ma tekst na sztywno biały (#FFFFFF jak w CSS).
4. Kolory marek sieci, zdjęcia bonów (paragony, kod kreskowy), kolory ramek pól (#2E7BFF, #16D67A, #FFC22E, #FF5C5C, #A855F7) i przyciemnienie modali (#050F0A, 50 %) są stałymi, nie zmiennymi (jak w kodzie).
5. Weryfikacja zdjęcia: zdjęcie to rysunek (nie obraz), uchwyty zaznaczonej ramki nie narysowane; ramka ma wysokość ok. 900 (w aplikacji 100vh). Kod kreskowy to prostokąty.
6. Ikona wyszukiwania to `visibility` (jak w CSS), znak „⧉” przycisku kopiowania zastąpiony ikoną `link`; „▭ N” na miniaturze zdjęcia to tekst (może użyć czcionki zastępczej).
7. Nie narysowano: widoku mobilnego/tabletowego panelu (breakpointy 900/560), stanów ładowania list, komunikatów pustych list, tooltipu wykresu, toastów jako osobnych ramek (są tylko w ramkach pokazowych), widoku Regulamin w trybie węższym (przełącznik Edycja/Podgląd).
8. Dane przykładowe wymyślone (maskowane e-maile, kwoty, SHA-256 skrócone), data „dziś” 18.11.2026; kolumny tabeli użytkowników: przyciski akcji zawijają się do 2 wierszy.

## Etap 0.4.0 – nowości (strona „Apka – ekrany”, 2:3)
Klatki tylko w trybie Light, klony ekranów źródłowych postawione obok nich (ta sama wysokość y, kolumny x=1000/1440/1880/2320); rząd dolnego paska na y=26680.

| Klatka | ID | Prototyp (Smart Animate) |
|---|---|---|
| 04 Bon – przed wykorzystaniem (start) | 104:2034 | klik Suwak bonu → 04b (450 ms, ease-in); klik KaucTopBar → 04a |
| 04a Bon – arkusz ustawień | 104:1627 | klik arkusz → 05c; klik przyciemnienie → 04 |
| 04b Bon – wykorzystanie 50% (kod 50%, napis wchodzi) | 104:1741 | po 0 ms → 04c (450 ms, ease-out) |
| 04c Bon – wykorzystany (kod 12%, napis WYKORZYSTANY) | 104:1827 | klik → 04 |
| 05a Formularz – termin: Data | 104:2294 | klik „Tryb terminu” → 05b |
| 05b Formularz – termin: Liczba dni | 104:2330 | klik „Tryb terminu” → 05a |
| 05c Edytuj bon | 104:2366 | klik „Zapisz zmiany” → 04 |
| 06a Skaner – galeria | 105:1871 | klik migawki → 06b (auto-zdjęcie usunięte w 0.4.1) |
| 06b Skaner – po migawce: zamrożona klatka | 105:1908 | po 200 ms → 06c |
| 06c Skaner – odczytuję bon (w ramce) | 105:1945 | po 1,6 s → 05a |
| 08a Społeczność – równe kafle | 105:1999 | – |
| 15a Profil – dane zablokowane | 105:2069 | – |
| 16a Ustawienia – nauka na Wi-Fi i danych | 105:2125 | – |
| Nav 1 Bony → Nav 2 Statystyki → Nav 3 Społeczność → Nav 4 Ustawienia | 105:2204, 105:2265, 105:2326, 105:2387 | klik paska → kolejne klatki po 0 ms (120–140 ms) |

Przepływy (Present): „0.4.0 – Skaner: auto-zdjęcie, stop-klatka, odczyt”, „0.4.0 – Bon: dissolve, ustawienia, edycja”, „0.4.0 – Formularz: Data / Liczba dni”, „0.4.0 – Dolny pasek: Bony → Ustawienia”.

Zmiany w komponentach: „Arkusz ustawień bonu” (11:229) ma nowy wiersz „Edytuj szczegóły” (podpis „Sieć, kwota, termin ważności i kod”). Strona www: nagłówki „Dołącz do testów” i lead „Testy wersji na Androida już ruszyły…” w widokach (2:5), przycisk karty zapisu „Zapisz mnie i pobierz” (59:1412).

Odchylenia (0.4.0):
1. Brak wersji Dark nowych klatek.
2. Animacja wykorzystania (decyzja użytkownika): kod płynnie blednie do 12 %, a na nim pojawia się napis „WYKORZYSTANY” (bez cząsteczek); w kodzie DissolvingContent.
3. Ikona galerii (photo_library) wstawiona z SVG Material w kółku z gradientem migawki, nie jako komponent.
4. W Nav 3 → Nav 4 Smart Animate morfuje Portfel w Ustawienia (w apce ekran zmienia się bez przechodzenia przez pośrednie).
5. Analiza zrzutów przez Gemini: poprawiono kształt/wyrównanie ikony galerii, podwójny napis w 06c, równe kafle (156x154), mocniejszy rozpad w 04b.

### 0.4.0 – udostępnianie kilku bonów naraz
| Klatka | ID | Prototyp |
|---|---|---|
| 03a Portfel – zaznaczanie kilku bonów (długie przytrzymanie) | 108:2388 | klik „Udostępnij (2)” → 07a |
| 07a Udostępnianie – kilka bonów (jeden link / znajomy) | 108:2562 | – |
Przepływ: „0.4.0 – Udostępnianie kilku bonów”. Bonów nie scalamy – jedno udostępnienie zawiera listę bonów (serwer już to obsługuje: `udostepnienia_bony`).
