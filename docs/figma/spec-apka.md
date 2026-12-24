# Specyfikacja wyglądu aplikacji KaucJuż – do odtworzenia w Figmie

Źródło: `android/app/src/main/java/pl/kaucjuz/app/ui` (Kotlin / Jetpack Compose, Material 3) oraz `res/values/*.xml` (teksty).

Konwencje:
- Wymiary w **dp** (w Figmie 1 dp = 1 px przy skali 1x). Teksty w **sp** traktuj jak px.
- Ramka każdego ekranu: **360 x 800**. Pasek stanu systemu ok. 24 dp, dolny pasek gestów ok. 16–24 dp (zależnie od urządzenia) – w Figmie zostaw je jako wolną przestrzeń lub jako auto-layout padding.
- Każdy ekran istnieje w dwóch wariantach kolorów: **Light** i **Dark** (patrz 1.1). Motyw wybiera system (`isSystemInDarkTheme`).
- Wszystkie nazwy tokenów (tlo, pow, tusz...) pochodzą z kodu i są podane, żeby można je było 1:1 zmapować na zmienne Figmy.

---

## 1. Tokeny (theme/)

### 1.1 Kolory – `KaucColors` (theme/Color.kt)

| Token | Znaczenie | Light | Dark |
|---|---|---|---|
| `tlo` | tło ekranu | `#F3F9F6` | `#0B1712` |
| `pow` | powierzchnia kart, pól, pasków | `#FFFFFF` | `#14241C` |
| `tusz` | tekst główny, ikony | `#0C2419` | `#EFFAF4` |
| `pom` | tekst pomocniczy, etykiety | `#587066` | `#9DB5A9` |
| `linia` | obrysy, separatory, tor progresu | `#E2ECE7` | `#21362B` |
| `zielen` | akcent (zielony) | `#16D67A` | `#16D67A` |
| `turkus` | akcent (turkus), cienie przycisków | `#0FC7A0` | `#0FC7A0` |
| `zielenTekst` | zielony tekst (na jasnym tle) | `#007A47` | `#2BE58C` |
| `mieta` | tło wyróżnienia (pastelowa zieleń) | `#DDF9EB` | `#123B29` |
| `slonce` | żółty (wykres „sieci”) | `#FFC22E` | `#FFC22E` |
| `sloncTlo` | tło ostrzeżenia / „uwaga” | `#FFF3CF` | `#29FFCF5C` (rgba 255,207,92, 16%) |
| `sloncTekst` | tekst ostrzeżenia | `#8A5A00` | `#FFCF5C` |
| `koral` | czerwień (wykres „przeterminowane”, konto) | `#FF5C5C` | `#FF5C5C` |
| `koralTlo` | tło błędu / przeterminowany | `#FFE6E4` | `#29FF8A80` (rgba 255,138,128, 16%) |
| `koralTekst` | tekst błędu, akcje destrukcyjne | `#C4202B` | `#FF8A80` |
| `blekit` | niebieski (wykres „wykorzystane”) | `#2E7BFF` | `#2E7BFF` |
| `blekitTlo` | tło statusu „przyjęte” | `#E3EEFF` | `#297AB0FF` (rgba 122,176,255, 16%) |
| `blekitTekst` | tekst statusu „przyjęte” | `#1B5FD0` | `#7AB0FF` |
| `ink` | tekst NA zielonym gradiencie (zawsze ciemny) | `#0C2419` | `#0C2419` |
| `cien` | kolor cienia kart | `#0C2419` | `#000000` |

Gradient główny `KaucGradient` (token `--grad`): liniowy **135°**, od `#16D67A` (lewy górny) do `#0FC7A0` (prawy dolny). Stały w obu motywach.

Mapowanie na Material 3 (`Theme.kt`, `toScheme`) – przydatne przy komponentach domyślnych (Switch, DatePicker, Snackbar, spinner, TextButton):
- primary = zielen, onPrimary = ink, primaryContainer = mieta, onPrimaryContainer = zielenTekst
- secondary = turkus, tertiary = slonce, tertiaryContainer = sloncTlo
- background / surfaceDim = tlo, surface / surfaceContainer* = pow, surfaceVariant / surfaceContainerHighest = linia
- onSurface / onBackground = tusz, onSurfaceVariant / outline = pom, outlineVariant = linia
- error = koral, onError = `#FFFFFF`, errorContainer = koralTlo, onErrorContainer = koralTekst
- inverseSurface = tusz, inverseOnSurface = pow

**Kolory na sztywno (nie z tokenów) – warto utworzyć jako osobne style w Figmie:**
- `#FFFFFF` – tło kafelków „Łącznie / Wykorzystane / Przeterminowane” w karcie hero portfela (`Color.White` α 0.62), tło obszaru kodu bonu (zawsze biały, także w dark), biały tekst odznaki liczby (kafelek Społeczności) i biały tekst awatarów.
- `#3D4F47` – napis „WYKORZYSTANY” na kodzie bonu.
- `#587066` – kolor zastępczy awatara bez koloru sieci i kolor „—” w ustawieniach.
- `#C4202B` – tekst błędu generowania kodu kreskowego (light).
- `#16D67A` – spinner w widoku bonu.
- Ramka skanera: gradient `#1C3328` → `#0F1F17`.
- Przycisk latarki: `#0C2419` α 60% (`#990C2419`).
- Kolor tekstu kodu bonu: `#000000` (czarny, monospace).
- Wykres „Według sieci”: `slonce`.

Marki sieci (`NetworkColors`) są zdefiniowane w kodzie (Biedronka `#E30613`, Lidl `#0050AA`, Kaufland `#E10915`, Żabka `#00843D`, Auchan `#D2232A`), ale **nie są używane** – właściwy kolor awatara pochodzi z API (`Network.color`, np. `#E30613`); gdy brak, używany jest `#587066`.

### 1.2 Cienie (`kaucShadow`, theme/Theme.kt)

| Nazwa | Parametry | Gdzie |
|---|---|---|
| Karta / pole | elevation **6 dp**, kolor `cien` (ambient i spot) | KaucCard, pola, kafelki, paski statystyk, ekran Ustawień |
| Okrągły przycisk (ikona) | 6 dp, `cien` | CircleIconButton, przycisk „Ghost” |
| Hero portfela | **8 dp**, kolor **turkus** | Karta „Aktywne środki” |
| Przycisk główny (Primary) | **8 dp**, kolor **turkus** | GradientButton |
| FAB skanera | **10 dp**, kolor **turkus** | Środek dolnego paska |
| Przycisk migawki | **8 dp**, kolor **turkus** | Ekran skanera |
| Linia skanowania | **8 dp**, kolor **zielen** | Ekran skanera |
| Pasek dolny | brak cienia; w górę gradient 12 dp od przezroczystego do `tusz` α 6% | KaucBottomBar |

### 1.3 Typografia (theme/Type.kt) – rodzina **Lato**

Pliki: `lato_regular` (400), `lato_bold` (700), `lato_black` (900). W kodzie są **tylko te trzy wagi** – `SemiBold` (600) renderuje się jako Bold, `Medium` (500) jako Regular. W Figmie używaj tylko Regular / Bold / Black.

| Styl Material (token) | Waga | Rozmiar sp | Line-height sp | Użycie |
|---|---|---|---|---|
| displayLarge | Black 900 | 44 | 50 | (rzadko) |
| displayMedium | Black 900 | 36 | 42 | (rzadko) |
| displaySmall | Black 900 | 30 | 36 | (rzadko) |
| headlineLarge | Bold 700 | 28 | 34 | (rzadko) |
| headlineMedium | Bold 700 | 24 | 30 | Tytuł zaślepki |
| headlineSmall | Bold 700 | 20 | 26 | Tytuły dialogów (`headlineSmall`), kwota w Społeczność/Dodaj bon od znajomego |
| titleLarge | Bold 700 | 18 | 24 | Tytuł na pasku górnym, tytuł karty hero logowania, nazwa grupy, kwota w „Wersji” |
| titleMedium | Bold 700 | 16 | 22 | Nagłówki sekcji („Najbliższy termin ważności”), nazwa sieci na liście bonów (16 sp) |
| titleSmall | Bold 700 | 14 | 20 | Komunikat pod loaderem |
| bodyLarge | Regular 400 | 16 | 24 | Tekst opisowy, wiersze akcji (zwykle 14 sp Bold / SemiBold) |
| bodyMedium | Regular 400 | 14 | 20 | Opisy, komunikaty, linki tekstowe |
| bodySmall | Regular 400 | 12 | 16 | Podpisy, błędy pod polem |
| labelLarge | Bold 700 | 15 | 20 | Tekst przycisków |
| labelMedium | Bold 700 | 12 | 16 | Etykiety pól (`Sieć`, `Kwota (zł)`), etykiety wierszy |
| labelSmall | Bold 700 | 11 | 14 | Etykiety dolnego paska |

Style specjalne:
- **AmountStyle / kwoty**: Lato Black, 20 sp (np. kwota na wierszu bonu, wartość pola).
- **Wartość w polu formularza** (`KaucTextField`): Lato Bold 20 sp, kolor `tusz`.
- **Duże kwoty**: Hero portfela 42 sp Black (lh 46), „zł” 22 sp Black; nagłówek bonu 27 sp Black; kwota w wierszu bonu 20 sp Black; kwota w kafelku statystyk 14 sp Black; kod grupy/zaproszenia 36 sp Black z tracking 6 sp.
- **Kod zaproszenia** – Lato Black 36 sp, letter-spacing 6 sp, wyśrodkowany.
- **Kod bonu** – monospace (FontFamily.Monospace), 14 sp, letter-spacing 3 sp, czarny.
- **Napis „Kauc” + „Już”** w logo-pętli: Lato Black, rozmiar = 22/128 szerokości logo, „Kauc” w `tusz`, „Już” w `zielen`.

### 1.4 Zaokrąglenia (theme/Shape.kt)

| Nazwa | Promień | Użycie |
|---|---|---|
| Card | **20 dp** | KaucCard, wiersze bonów, dialogi, kafelki, karty ustawień |
| Button | **16 dp** | Przyciski (GradientButton), tost, kafelki wyboru płci, notatka w raporcie |
| Field | **18 dp** | Pola formularza, karty sieci/terminu w formularzu bonu, pasek statystyk |
| Pill | **999 dp** (pełne) | Pigułki filtrów, statusy, FamilyChip, przełącznik 2-opcyjny, pasek postępu, pigułka nawigacji |
| Circle | 50% | Okrągłe przyciski ikon, awatary, FAB, migawka, kółka ikon |
| BottomBar | góra-lewo 26, góra-prawo 26 | Dolny pasek |
| Material xs/s/m/l/xl | 8 / 12 / 16 / 20 / 26 | Domyślne kształty M3 (rzadko używane wprost) |

Zaokrąglenia **wstawione w kod** (nie z tokenów):
- **24 dp** – hero na logowaniu/rejestracji, nagłówek bonu i kartę kodu bonu, ramka skanera, górne rogi arkuszy modalnych (24).
- **14 dp** – kafelek „Łącznie / Wykorzystane / Przeterminowane” w hero, obszar kodu bonu.
- **16 dp** – banery w formularzu bonu (sukces/błąd skanu), pole „Sieć” w arkuszu (zaznaczone 12), tło notatki odpowiedzi (16).
- **12 dp** – wiersz sieci w arkuszu wyboru.
- **10 dp** – tor paska statystyk.
- **3 dp** – linia skanowania.
- **16 dp** – suwak „Przesuń, aby oznaczyć” (tor), gałka 14 dp.

### 1.5 Odstępy i wymiary typowe

- Marginesy poziome stron: **18 dp** (lista bonów, udostępnianie, znajomi, grupa, archiwum, statystyki, bon, formularz bonu, raport, wersja, portfel); **20 dp** (logowanie, rejestracja, ustawienia, profil, bon od znajomego, dodanie z linku); **16 dp** (skaner – kolumna).
- Pionowy margines góry/dołu treści: **8 dp** (większość), **12 dp** (ustawienia, bon od znajomego), **0** (logowanie – góra w obrębie scroll z 16).
- Odstęp między sekcjami/kartami: **10 dp** (lista bonów portfela i statystyk), **12 dp** (większość ekranów), **16 dp** (ustawienia, profil, logowanie).
- Wewnętrzny padding karty: **16 dp** (KaucCard domyślnie); wiersz bonu: start 12, end 16, top/bottom 12.
- Wysokość górnego paska: **64 dp** + pasek stanu (KaucTopBar); pasek portfela: **54 dp** + pasek stanu, padding h20 v6.
- Dolny pasek: **64 dp** (wysokość samego paska) + **14 dp** wysunięcie FAB; łącznie 78 dp + dolny inset systemu.
- Okrągły przycisk: **42 dp** (domyślnie), ikona **24 dp**. Warianty: 36 dp (zamknij w arkuszu), 32 dp (zamknij w arkuszu wyboru sieci).

---

## 2. Komponenty (components/)

### 2.1 CircleIconButton (CircleIconButton.kt)
- Okrąg **42 dp** (parametr `size`, domyślnie 42), tło `pow`, cień 6 dp `cien`.
- Ikona **24 dp**, kolor `tusz`, wyśrodkowana.
- Stany: normalny; kliknięcie (ripple standardowy). Brak stanu wyłączonego.
- Użycie: przycisk Wstecz (ArrowBack, AutoMirrored), Udostępnij (Share), Ustawienia bonu (Settings), Zamknij (Close), Profil na portfelu (Person).

### 2.2 GradientButton (GradientButton.kt) – trzy warianty + stan wyłączony/ładowania
- Szerokość: zwykle `fillMaxWidth`. Minimalna wysokość **52 dp**, padding poziomy **16**, pionowy **15**. Promień **16 dp**.
- Odstęp ikona–tekst: **8 dp** (wyśrodkowane w wierszu). Ikona **20 dp**.
- Tekst: `labelLarge` (Lato Bold 15 sp, lh 20).

| Wariant | Tło | Tekst/ikona | Cień |
|---|---|---|---|
| **Primary** (domyślny) | gradient 135° zielen→turkus | `ink` (`#0C2419`) | 8 dp turkus |
| **Soft** | `mieta` | `zielenTekst` | brak |
| **Ghost** | `pow` | `tusz` | 6 dp `cien` |
| **Wyłączony** (enabled=false, nie ładuje) | `linia` | `pom` | brak |
| **Ładowanie** (loading=true) | jak wariant, kliknięcie zablokowane | jak wariant; w miejscu tekstu/ikony spinner **20 dp**, grubość **2.5 dp**, kolor treści | jak wariant |

Przykłady użycia: „Zaloguj się” (Primary), „Załóż konto”, „Zapisz bon”, „Dodaj do portfela” (Soft), „Unieważnij” (Ghost), „Udostępnij” (Primary), „Kopiuj” (Soft), „Bon wykorzystany” (wyłączony, z ikoną CheckCircle).

### 2.3 KaucCard (KaucCard.kt)
- Tło `pow`, promień **20 dp**, cień 6 dp `cien`, bez obrysu.
- Padding wewnętrzny **16 dp** (parametr `contentPadding`), zawartość w kolumnie.
- Opcjonalnie klikalna (ripple).

### 2.4 KaucTextField (KaucTextField.kt) – pole formularza
- Całe pole to jedna karta: promień **18 dp**, tło `pow` (lub `sloncTlo` gdy „uwaga”), cień 6 dp (brak cienia przy „uwadze”).
- Wnętrze: padding start/end **16**, top **10**, bottom **12**.
- Etykieta u góry: `labelMedium` (Lato Bold 12 sp), kolor:
  - `pom` – normalnie,
  - `sloncTekst` – „uwaga” (pole puste przy obowiązkowym),
  - `koralTekst` – błąd.
- Wartość: Lato Bold **20 sp**, kolor `tusz`; odstęp 8 dp od elementów końcowych; pionowy padding wartości 2 dp.
- Placeholder: `pom` z α 60%, Lato Bold 20 sp (dla pól z wartością pustą).
- Element końcowy (trailing): np. ikona oka **24 dp** (`pom`), ikona kalendarza, odznaka „sprawdź”.
- Stany:
  - **Normalny**: bez obrysu.
  - **Fokus**: obrys **3 dp** kolor `zielen`; kursor `zielen`.
  - **Błąd**: obrys **2 dp** kolor `koral`; tekst błędu `bodySmall` (12 sp) w `koralTekst`, odstęp top 4 dp pod wartością.
  - **Uwaga** (`warning`): tło `sloncTlo`, etykieta `sloncTekst`, bez cienia.
  - **Wyłączony**: nie dotyczy wizualnie (brak osobnego stylu).
- Klawiatura: e-mail, hasło, dziesiętna (kwota), ASCII (kod), Characters (kod znajomego/grupy).

### 2.5 KaucTopBar (KaucTopBar.kt) – górny pasek
- Wysokość **64 dp** + pasek stanu (inset). Padding poziomy **16 dp**.
- Tytuł **wyśrodkowany**, `titleLarge` (Lato Bold 18), kolor `tusz`, jedna linia z wielokropkiem; padding poziomy **56 dp** (miejsce na przyciski).
- Lewy: przycisk Wstecz (CircleIconButton 42 dp, ikona ArrowBack).
- Prawy: sloty akcji, odstęp **8 dp** (np. Udostępnij + Ustawienia na bonie).
- Tło: brak (przezroczyste na `tlo`).

Pasek górny ekranu **portfela** (osobny, nie KaucTopBar): wysokość **54 dp** + pasek stanu, padding h20 v6, rozmieszczenie `SpaceBetween`: logo (`logo_kaucjuz`) **wysokość 36 dp** po lewej; okrągły przycisk Profil (ikona Person, 42 dp) po prawej.

### 2.6 KaucBottomBar (KaucBottomBar.kt) – dolny pasek
- Szerokość 100%. Pasek: wysokość **64 dp**, tło `pow`, zaokrąglenie **góra 26 dp**; pod spodem wypełnienie na inset dolny systemu.
- Cztery pozycje w rzędzie (`SpaceAround`), padding poziomy 6 dp; między 2. a 3. pozycją przerwa na FAB (szerokość FAB + 4 dp).
- Każda pozycja (`NavItem`): kolumna wycentrowana, odstęp ikona–etykieta 2 dp.
  - **Pigułka aktywna**: 56 x 30 dp, kolor `mieta`, kształt pełny; animacja skali 0.4→1 (220 ms) i przezroczystości (200 ms).
  - **Ikona**: 24 dp. Aktywna: kolor `zielenTekst`, wersja **Filled**; nieaktywna: kolor `pom`, wersja **Outlined**.
  - **Etykieta**: `labelSmall` (11 sp), jedna linia, wielokropek; aktywna **Bold**, nieaktywna **Medium** (→ Regular); kolor jak ikona. Zmiana koloru 200 ms.
- **FAB skanera** (wypukły, wysunięty 14 dp nad pasek): okrąg **56 dp**, gradient 135° zielen→turkus, obwódka **5 dp** w kolorze `tlo` (efekt wycięcia), cień 10 dp turkus, środek: ikona `QrCodeScanner` (rounded) **24 dp**, kolor `ink`.
- Całkowita wysokość bloku dolnego: 64 + 14 = **78 dp** + inset systemu.
- Gradient cienia nad paskiem: 12 dp, od przezroczystego do `tusz` α 6%.

Pozycje (kolejność z lewej): **Bony** (ConfirmationNumber) – **Statystyki** (BarChart) – [FAB skaner] – **Społeczność** (Groups) – **Ustawienia** (Settings).

### 2.7 StatusBadge (StatusBadge.kt) – pigułka statusu bonu
- Pigułka (promień 999), padding start **7**, end **10**, top/bottom **3**; odstęp ikona–tekst **4 dp**.
- Ikona **14 dp**, tekst `labelMedium` (Lato Bold 12 sp).

| Status | Tło | Tekst/ikona | Ikona | Tekst |
|---|---|---|---|---|
| ACTIVE | `mieta` | `zielenTekst` | CheckCircle | „aktywny” |
| EXPIRING | `sloncTlo` | `sloncTekst` | Schedule (zegar) | „kończy się” |
| EXPIRED | `koralTlo` | `koralTekst` | Warning (trójkąt) | „przeterminowany” |
| USED | `linia` | `pom` | CheckCircle | „wykorzystany” |

### 2.8 NetworkAvatar (NetworkAvatar.kt) – awatar sieci / osoby
- Koło, domyślnie **44 dp** (warianty: 28, 36, 40, 48 dp, w ekranie Społeczność 44 i 48).
- Tło: kolor marki (z API; gdy brak – `#587066`), kształt koło.
- Litera: pierwsza litera nazwy, wielka, kolor **biały**, Lato **Black**, rozmiar = **0.41 x rozmiar koła** (np. 44 dp → 18 sp).
- Dla osób (znajomi, członkowie grupy): inicjał (1 litera) na kolorze `zielenTekst`; w grupie – dwie inicjały (imię + nazwisko).
- Dla „Ty” nie ma osobnego awatara.

### 2.9 KaucJuzLoader (KaucJuzLoader.kt) – animacja ładowania
- Pełny ekran, tło `tlo`, treść wyśrodkowana, poziomy padding 24 dp.
- Logo-pętla: kontener **55% szerokości ekranu**, proporcje **128 : 60**.
  - Dwie strzałki (grot trójkątny) krążą po prostokącie zaokrąglonym (promień 7 jedn.), kolor `zielen`, grubość linii 4.2 jedn. (logo w jednostkach 128 x 60).
  - Animacja: **1100 ms**, liniowa, pętla ciągła.
  - W środku napis „**Kauc**” (`tusz`) + „**Już**” (`zielen`), Lato Black.
- Odstęp **20 dp** do komunikatu; komunikat: `titleSmall` (14 sp Bold), kolor `pom`.
- Komunikaty użyte: „Odczytuję bon…” (domyślny, skan i odczyt), „Wczytuję portfel…” (ekran startowy).
- Semantyka: aria-live (dla czytników ekranu).

### 2.10 StartupGate (StartupGate.kt) – ekran startowy
- Przez co najmniej **1200 ms** pokazuje KaucJuzLoader „Wczytuję portfel…”, potem **crossfade 300 ms** do aplikacji.
- W Figmie: 1 ramka „Start” (loader) + przejście.
- Splash systemowy (`Theme.KaucJuz.Starting`, `ic_splash`): tło `#F3F9F6`, ikona splash = `ic_splash`.

### 2.11 KaucToastHost (KaucToastHost.kt) – komunikat (toast/snackbar)
- Pozycja: u dołu ekranu, marginesy poziome **18 dp**. Odstęp od dołu: **84 dp** gdy widoczny dolny pasek, **16 dp** gdy nie.
- Pigułka (prostokąt zaokrąglony **16 dp**), tło `tusz`, padding h **16**, v **12**; wewnątrz wyrównanie do środka (bez akcji) lub do lewej (z akcją).
- Tekst: 13 sp (`labelLarge` pomniejszony), kolor `pow` (w dark: ciemny tekst na jasnym tle), wyśrodkowany.
- Akcja (opcjonalnie, np. „Wersja” przy baneru aktualizacji): kolor `zielen`, 13 sp, po prawej, odstęp 12 dp.
- Czas: standard Snackbar (krótki/długi – baner aktualizacji ma `Long`).
- Wiadomości (przykłady): „Bon dodany do portfela”, „Oznaczono jako wykorzystany”, „Przywrócono bon”, „Bon usunięty”, „Skopiowano kod”, „Skopiowano link”, „Sesja wygasła – zaloguj się ponownie.”, „Dostępna nowa wersja KaucJuż: {wersja}” (akcja „Wersja”).

### 2.12 StatBar (w screens/stats/StatsScreen.kt) – pasek kwoty (używany tylko na Statystykach)
- Karta: promień **18 dp**, tło `pow`, cień 6 dp, padding h **16**, v **12**.
- Wiersz tytuł + kwota (`bodyLarge` Bold 16 sp, kolor `tusz`), rozmieszczone po obu stronach.
- Odstęp **8 dp**, tor: wysokość **10 dp**, promień 10, kolor `linia`.
- Wypełnienie: szerokość = udział (0–1), animacja 400 ms; kolor: gradient (dla „Wszystkie” i „Aktywne”), `blekit` (Wykorzystane), `koral` (Przeterminowane), `slonce` (sieci).

### 2.13 Pozostałe elementy wspólne
- **Pigułka filtra** (FilterPill, portfel): padding h **14**, v **8**, promień pełny, tekst 13 sp Bold. Zaznaczona: tło `tusz`, tekst `pow`; nie zaznaczona: tło `pow` + cień `cien`, tekst `tusz`.
- **Przełącznik 2-opcyjny** (TwoOptionToggle): kontener pigułka, tło `tlo`, padding **4 dp**; segment: pigułka, padding pionowy **8**, tekst 13 sp Bold. Zaznaczony: tło `pow` + cień, tekst `tusz`; nie zaznaczony: przezroczysty, tekst `pom`.
- **FamilyChip** („Rodzinny”): pigułka `mieta`, ikona Group **11 dp** w `zielenTekst`, tekst 10 sp Bold `zielenTekst`, padding h **7**, v **2**, odstęp 3 dp.
- **Badge „admin / Ty”** (grupa): zaokrąglenie 50%, padding h **8**, v **2**, tekst 11 sp Bold; admin = `mieta` + `zielenTekst`; „Ty” = `linia` + `pom`.
- **Odznaka „sprawdź”** (formularz bonu): pigułka, tło `pow`, padding h **8**, v **2**, tekst 11 sp Bold, kolor `sloncTekst`.
- **Odznaka liczby** (kafelek Znajomi): pigułka koralowa – tło `koralTekst`, biały tekst 12 sp Bold, padding h **8**, v **2**.
- **Separator**: `HorizontalDivider` 1 dp w kolorze `linia`.
- **Wiersz z ikoną (ustawienia)**: padding h **16**, v **14**, ikona **22 dp**, odstęp 12 dp, tekst `bodyLarge` SemiBold (16 sp, ale w kodzie 14–16 sp).
- **Dialog (AlertDialog)**: promień **20 dp** (KaucShapes.Card), tło `pow`; tytuł `headlineSmall` (20 sp Bold) – `tusz` lub `koralTekst` przy usuwaniu; treść `bodyMedium` `pom`; przyciski tekstowe: potwierdzenie (Bold) w `zielenTekst` lub `koralTekst`, anuluj w `pom`.
- **Arkusz modalny (ModalBottomSheet)**: promień górny **24 dp**, tło `pow`, bez podniesienia.
- **Pasek postępu (aktualizacja)**: wysokość **8 dp**, zaokrąglony, kolor wypełnienia `zielen`, tor `linia`.

### 2.14 PlaceholderScreen (components/PlaceholderScreen.kt)
- Zaślepka „w kolejnym kroku” (tytuł `headlineMedium`, tekst `bodyMedium` „Ten ekran pojawi się w kolejnym kroku.”). **Nieużywana** w nawigacji – nie trzeba jej projektować.

---

## 3. Ekrany (screens/)

Ogólnie: tło ekranu = `tlo`. Każdy ekran ma kolumnę/`LazyColumn` z przewijaniem. Odstępy w opisie: „spacing” = odstęp między elementami kolumny.

### 3.1 Logowanie (screens/login/LoginScreen.kt)
Ramka 360x800, bez górnego paska. Pasek stanu, potem treść (scroll, padding h **20**, v **16**, spacing **16**, wyśrodkowana w poziomie):
1. **Logo** `logo_kaucjuz` (wektor), rozmiar **160 x 54 dp**, padding top 12, bottom 4.
2. **Karta hero** (gradient 135° zielen→turkus), promień **24 dp**, padding h **20**, v **22**, pełna szerokość.
   - Znak wodny `ic_petla` (pętla strzałek), rozmiar **130 dp**, tint `ink`, przezroczystość **13%**, przesunięty x +24 dp, y −20 dp, wyrównany do góry-prawej.
   - Tytuł „**Twoje bony kaucyjne w jednym miejscu**” – `titleLarge` Bold 18 sp, kolor `ink`.
   - Podtytuł „**Wygodny portfel i skaner bonów ze wszystkich sieci handlowych.**” – `bodySmall` 12 sp, `ink` α 85%; odstęp 6 dp między tytułem a podtytułem.
3. Odstęp 4 dp.
4. **Pole „E-mail”** (KaucTextField) – placeholder „jan.kowalski@poczta.pl”, klawiatura e-mail, Next. Błąd (np. „Podaj prawidłowy adres e-mail (musi zawierać @ i kropkę)”).
5. **Pole „Hasło”** – placeholder „••••••••”, ukryte znaki, klawiatura hasło, Done (uruchamia logowanie). Końcowa ikona **oka**: `Visibility` / `VisibilityOff` (rounded), 24 dp, `pom`. Błędy pola hasła pokazywane są z walidacji ViewModelu (przy rejestracji: „Hasło musi mieć co najmniej 8 znaków”).
6. **Błąd ogólny** (jeśli jest): blok `koralTlo`, zaokrąglenie 16, padding h **16**, v **12**, tekst `bodyMedium` Bold, wyśrodkowany, kolor `koralTekst` (np. „Nieprawidłowy e-mail lub hasło.”, „Brak połączenia z internetem.”, „Za dużo prób. Spróbuj za chwilę.”, „To konto jest zablokowane.”).
7. **Przycisk „Zaloguj się”** – GradientButton Primary, pełna szerokość. Stan ładowania: spinner w przycisku; wyłączony podczas ładowania.
8. **Link** „Nie masz konta? **Załóż konto**” – wiersz wyśrodkowany, padding v 8, h 12: „Nie masz konta? " w `pom` 14 sp, „Załóż konto” `zielenTekst` Bold 14 sp.
9. **Nota bezpieczeństwa** – `bodySmall` 12 sp, `pom`, wyśrodkowana, padding h 12: „Hasła nie zapisujemy w postaci jawnej. Na serwer trafiają tylko dane potrzebne do synchronizacji bonów.”

Stany: normalny; ładowanie (spinner w przycisku, przycisk wyłączony); błąd (blok błędu ogólnego + błędy pod polami). Po sukcesie → Portfel.

### 3.2 Rejestracja (screens/register/RegisterScreen.kt)
Ramka 360x800. **Górny pasek KaucTopBar** „Rejestracja” z Wstecz. Treść: padding h **20**, v **8**, spacing **16**, scroll, pasek dolny inset.
1. Logo `logo_kaucjuz` **150 x 50 dp**, padding 4/4.
2. Karta hero jak w logowaniu (ten sam tekst: „Twoje bony kaucyjne w jednym miejscu” / „Wygodny portfel…”).
3. Odstęp 4 dp.
4. Pole **E-mail** (placeholder „jan.kowalski@poczta.pl”, Next).
5. Pole **Hasło** (placeholder „••••••••”, ikona oka, Next).
6. Pole **Powtórz hasło** (ta sama stylistyka, ikona oka, Next). Błąd: „Hasła nie są identyczne”.
7. **Dane profilu** (ProfileFields, patrz 3.13): Imię, Nazwisko, Płeć (kafelki 2 x 2), Data urodzenia.
8. Błąd ogólny (blok koralTlo) – jak w logowaniu.
9. **Przycisk „Załóż konto”** – GradientButton Primary, spinner przy ładowaniu.
10. Link „Masz już konto? **Zaloguj się**” (powrót) – jak w logowaniu.
11. Nota bezpieczeństwa (jak w logowaniu).

Walidacja: e-mail „Podaj prawidłowy adres e-mail (musi zawierać @ i kropkę)”; hasło „Hasło musi mieć co najmniej 8 znaków”; „Popraw błędy w formularzu”.

### 3.3 Portfel – ekran główny (screens/wallet/WalletScreen.kt)
Ramka 360x800. **Pasek górny portfela**: wysokość 54 + pasek stanu, padding h20 v6: logo **36 dp** wysokości (lewo), okrągły przycisk **Profil** (ikona Person, 42 dp) (prawo) → Ustawienia. Brak tytułu.
Treść: `LazyColumn`, padding h **18**, v **8**, spacing **10**; pociągnięcie w dół = odświeżenie (PullToRefresh).
1. **Hero „Aktywne środki”** (karta gradientowa, promień **24 dp**, cień 8 dp turkus, bez obrysu):
   - Znak wodny `ic_petla`, rozmiar **170 dp**, tint `ink`, α 13%, przesunięty x +26, y −18 (prawy górny róg).
   - Padding: start/end **20**, top **18**, bottom **16**.
   - Etykieta „Aktywne środki” – `labelMedium` 13 sp, `ink`.
   - Kwota: „**12,34**” – Lato Black **42 sp** (line-height 46), `ink`; po niej „**zł**” – Lato Black **22 sp**, `ink`, przesunięte w dół o 4 dp, odstęp 4 dp. Odstęp pod kwotą: 12 dp.
   - **Trzy kafelki** (wiersz, odstęp **8 dp**, każdy `weight 1`): tło biały α 62%, promień **14**, padding h **8**, v **7**; wewnątrz: wiersz ikona 13 dp + tytuł (11 sp Bold, `ink`), odstęp 2 dp, kwota (Lato Black **14 sp**, `ink`, jedna linia).
     - „**Łącznie**” – ikona ConfirmationNumber – suma bonów.
     - „**Wykorzyst.**” – ikona Payments – suma wykorzystanych.
     - „**Przeterm.**” – ikona Warning – suma przeterminowanych.
2. **Pigułki filtra sieci** – wiersz przewijany poziomo, odstęp **8 dp**, padding v **4**. Pierwsza: „**Wszystkie**”, potem po jednej pigułce na każdą sieć (nazwa z API). Zaznaczona: czarna pigułka (tusz). Patrz 2.13.
3. **Nagłówek sekcji**: wiersz `SpaceBetween`, wyrównanie do dołu, padding h 4, v 2:
   - lewo: „**Najbliższy termin ważności**” – `titleMedium` (16 sp Bold), `tusz`;
   - prawo: „**data ↑**” – `bodySmall` (12 sp), `pom`.
4. **Lista bonów** (każdy wiersz = karta, patrz niżej). Odstęp 10 dp.
   - **Stan pusty**: tekst „**Brak bonów. Dodaj pierwszy przyciskiem skanera.**” – `bodyMedium`, `pom`, wyśrodkowany, padding v **32**, h **16**.
   - **Ładowanie**: brak osobnego wskaźnika poza odświeżaniem (PullToRefresh).
5. **Pasek dolny**: rezerwa wysokości paska (78 dp + inset).

**Wiersz bonu (VoucherRow)**:
- Karta: pełna szerokość, promień **20**, tło `pow`, cień 6 dp, padding start **12**, end **16**, top/bottom **12**. Klikalna → ekran bonu.
- Gdy bon wykorzystany/przeterminowany (`isFaded`): przezroczystość **62%** całej karty.
- Wiersz (odstęp 12 dp, wyrównanie do środka):
  - **Awatar sieci** 44 dp (litera, kolor sieci).
  - **Kolumna środkowa** (weight 1, odstęp 2 dp):
    - wiersz: **nazwa sieci** (`titleMedium` 16 sp, `tusz`) + opcjonalnie **FamilyChip** („Rodzinny”) + opcjonalnie **ikona ostrzeżenia** 15 dp (`koralTekst`) przy błędzie synchronizacji (opis: „Błąd synchronizacji”);
    - **termin**: „do 12.03.2027” (`bodySmall` 12 sp, `pom`); gdy status „kończy się”: „do 12.03.2027 (za 3 dn.)”;
    - gdy bon cudzy: „od: Jan” (`bodySmall` 12 sp Bold, `pom`).
  - **Kolumna prawa** (wyrównanie do prawej, odstęp 5 dp):
    - **kwota** „12,34 zł” – Lato Black **20 sp**, `tusz` (przekreślona przy `isFaded`);
    - **StatusBadge** (patrz 2.7).

### 3.4 Bon – szczegóły (screens/voucher/VoucherScreen.kt)
Ramka 360x800. **KaucTopBar** „Bon kaucyjny”, Wstecz; akcje po prawej (tylko właściciel): **Udostępnij** (ikona Share) i **Ustawienia bonu** (ikona Settings), obie CircleIconButton 42 dp.
Treść: kolumna, scroll, padding h **18**, v **8**, spacing **12**.
1. **Nagłówek** (karta promień **24**, cień 6 dp, padding h **18**, v **16**, tło `pow`) – wiersz:
   - **Awatar** 44 dp;
   - kolumna (weight 1, odstęp 2 dp): **nazwa sieci** Lato Bold **20 sp**, `tusz`; poniżej (gdy cudzy lub rodzinny): „od: …” (12 sp Bold `pom`) i **FamilyChip**; następnie wiersz: ikona Event **14 dp** `pom` + „ważny do 12.03.2027” (`bodySmall` 12 sp, `pom`);
   - **kwota** Lato Black **27 sp**, `tusz`.
2. **Karta kodu** (promień **24**, cień 6 dp, padding h **18**, v **16**, tło `pow`):
   - **Obszar kodu** – zawsze **biały** (`#FFFFFF`), promień **14**, padding h **8**, v **14**, wyśrodkowany:
     - **Kod kreskowy**: obraz **92 dp** wysokości, szerokość 92% obszaru (640 x 180 px źródła, nearest-neighbour); **kod QR**: obraz **180 x 180 dp**.
     - pod kodem: numer kodu – monospace 14 sp, letter-spacing 3 sp, czarny, odstęp góra 6 dp.
     - **Ładowanie** kodu: spinner **28 dp**, grubość 2.5 dp, kolor `#16D67A`, w kontenerze wysokości 180 (QR) lub 92 (kreskowy).
     - **Brak kodu**: „Ten bon nie ma zapisanego kodu.” – `bodyMedium`, `#587066`, padding v 24.
     - **Błąd generowania**: tekst błędu `bodySmall` w `#C4202B`, padding v 24.
     - **Bon wykorzystany**: zawartość kodu przy przezroczystości **12%**, na niej napis „**WYKORZYSTANY**” – Lato Black 18 sp, kolor `#3D4F47`.
   - Pod obszarem kodu (jeśli adres placówki): wiersz padding top **10**, h **4**, odstęp 6 dp: ikona Storefront **16 dp** `pom` + „Ważny tylko w placówce: {adres}” (`bodySmall` 12 sp, `pom`).
3. **Wiersze informacyjne** (karta promień **20**, cień 6 dp, padding h **18**, v **4**). Każdy wiersz: padding v **10**, `SpaceBetween`; etykieta `bodyMedium` (14 sp, `pom`), wartość `bodyMedium` Bold (14 sp, `tusz`). Separatory `linia` 1 dp:
   - „**Status**” → odznaka StatusBadge;
   - „**Data wydania**” → np. „01.02.2027” (jeśli podana);
   - „**Widoczność**” (tylko właściciel, gdy jest w grupie): etykieta `bodyMedium` `pom` + odstęp 8 dp + **TwoOptionToggle** „Osobisty” / „Rodzinny”;
   - „**Dodano**” → data w formacie `dd.MM.rrrr` (np. „18.11.2026”), lub „—” gdy brak.
4. **Suwak „Przesuń, aby oznaczyć jako wykorzystany”** (patrz 3.4a) – gdy bon aktywny. Gdy nieaktywny (wykorzystany lub przeterminowany) – **GradientButton wyłączony** z ikoną CheckCircle, tekst „**Bon wykorzystany**” lub „**Bon przeterminowany**”.
5. **Przycisk „Udostępnij bon”** – GradientButton **Soft**, ikona Share, tylko dla właściciela.
6. Odstęp końcowy 16 dp.

Stany: ładowanie (bez bonu) – spinner `zielen` wyśrodkowany; brak bonu – „Ten bon nie ma zapisanego kodu.” wyśrodkowany `bodyLarge` `pom`.

**3.4a Suwak (VoucherSlider.kt)** – tor: wysokość **56 dp**, promień **16**, tło `pow`, cień 6 dp, pełna szerokość.
- Wypełnienie: gradient zielen→turkus rośnie za gałką (od lewej).
- Gałka: kwadrat **48 dp**, promień **14**, odstęp od krawędzi **4 dp**, ikona **ArrowForward 28 dp** (`tusz`); po potwierdzeniu – ikona CheckCircle.
- Tekst „**Przesuń, aby oznaczyć jako wykorzystany**” – `labelMedium` 13 sp Bold, `pom`, wyśrodkowany, start padding 60, end 16; przezroczystość znika wraz z postępem (×1.5).
- Próg potwierdzenia: **85%** długości toru; przy przekroczeniu wibracja; po zwolnieniu powyżej progu – animacja do końca i akcja.
- Stuknięcie w gałkę (ruch < 6 dp) – „szturchnięcie” 12 dp w prawo i powrót.
- Poniżej progu – powrót do 0 (250 ms).

### 3.5 Ustawienia bonu – arkusz (w VoucherScreen)
Arkusz dolny: promień górny **24**, tło `pow`, padding h **16**, dolny **24**.
- Wiersz tytułu: „**Ustawienia bonu**” (`titleMedium` Black) + przycisk Zamknij (CircleIconButton **36 dp**).
- Separator `linia`.
- **Przywróć jako niewykorzystany** – ikona Edit 22 dp, tytuł 14 sp Bold; aktywne tylko gdy bon wykorzystany; gdy nieaktywne – podtytuł „Bon nie jest oznaczony jako wykorzystany” (12 sp, `pom`), kolor treści α 55%. Padding v **14**, h **4**.
- Separator.
- **Usuń bon** – ikona DeleteForever, kolor `koralTekst`.
- Dialog „**Usuń bon**” (tytuł koralowy, treść „Czy na pewno chcesz usunąć ten bon? Tej operacji nie można cofnąć.”, przyciski „Usuń” (koral, Bold) i „Anuluj”).

### 3.6 Dodawanie / edycja bonu – formularz (screens/voucherform/VoucherFormScreen.kt)
Ramka 360x800. **KaucTopBar** „Sprawdź dane”, Wstecz. Treść: kolumna, scroll, padding h **18**, v **8**, spacing **12**, z przesunięciem nad klawiaturę.

Kolejność elementów:
1. **Baner skanowania** (tylko po skanie):
   - sukces: tło `mieta`, promień **16**, padding h **14**, v **12**, ikona CheckCircle **20 dp** (`zielenTekst`), tekst 13 sp: „**Odczytano kod ze zdjęcia**” (Bold `zielenTekst`) + „ – uzupełnij resztę danych” (`tusz`);
   - niepowodzenie: tło `sloncTlo`, ikona Warning 20 dp (`sloncTekst`), tekst 13 sp Bold `sloncTekst`: „Nie udało się odczytać kodu – możesz wpisać go ręcznie”.
2. **Sieć sklepów** (karta-pole, promień **18**, padding start/end **16**, top **10**, bottom **12**):
   - puste: tło `sloncTlo`, etykieta „Sieć” `sloncTekst`, odznaka „sprawdź”, bez cienia;
   - wypełnione: tło `pow`, cień 6 dp, etykieta `pom`;
   - wartość: awatar **28 dp** + nazwa sieci Lato Bold 20 sp (`tusz`); pusta: „Wybierz sieć…” (Lato Bold 20, `pom` α 65%); po prawej ikona KeyboardArrowDown (`pom`, a `sloncTekst` gdy puste).
   - Kliknięcie → arkusz wyboru sieci (3.6a).
3. **Kwota (zł)** – KaucTextField; etykieta „Kwota (zł)”; placeholder „0,00”; klawiatura dziesiętna; pole puste → „uwaga” (żółte tło, odznaka „sprawdź”); błąd: „Podaj poprawną kwotę (od 0,01 zł do 500 zł)”.
4. **Termin ważności** – jak Sieć: etykieta „Termin ważności”, wartość „12.03.2027” (Lato Bold 20 sp) lub placeholder „Wybierz datę”; ikona Event (kalendarz); pusta → uwaga + odznaka. Gdy data w przeszłości: „**Termin już minął**” (`bodySmall` Bold, `sloncTekst`, odstęp 4 dp). Błąd: „Podaj termin ważności”.
5. **Data wydania (opcjonalnie)** – karta pola, zawsze `pow` z cieniem; etykieta „Data wydania (opcjonalnie)”; placeholder „Wybierz datę (opcjonalnie)”; ikona Event; po wybraniu: data + ikona zamknięcia **X 22 dp** (czyści pole).
6. **Kod bonu** – KaucTextField, etykieta „Kod bonu”, placeholder „Wpisz kod bonu”, klawiatura ASCII. Pod polem (odstęp 6 dp, góra 4): przełącznik **Kreskowy / QR** – tylko gdy kod wpisany ręcznie (kod ze skanera zachowuje swój typ).
7. **Kto widzi bon** – tylko gdy użytkownik jest w grupie: etykieta `labelMedium` `pom` (wcięcie 4 dp), odstęp 6 dp, **TwoOptionToggle** „Osobisty” / „Rodzinny”.
8. **Adres placówki** – tylko gdy sieć ma flagę „tylko w sklepie wydania”: KaucTextField „Adres placówki”, placeholder „np. ul. Marszałkowska 10, Warszawa”, uwaga gdy pusty (odznaka „sprawdź”); pod polem opis `bodySmall` `pom` (wcięcie 4): „Ta sieć honoruje bon tylko w sklepie, w którym go wydano.”; błąd: „Podaj adres placówki (maks. 200 znaków)”.
9. Odstęp 8 dp.
10. **Przycisk „Zapisz bon”** – GradientButton Primary, pełna szerokość; ładowanie: spinner.
11. **Błąd ogólny** pod przyciskiem: `bodySmall` Bold, `koralTekst`, wyśrodkowany, odstęp góra 4 (np. „Popraw błędy w formularzu”).
12. Odstęp końcowy 20 dp.

Po zapisie: toast „Bon dodany do portfela” i powrót do Portfela.

**3.6a Arkusz „Wybierz sieć sklepów”**: promień górny 24, tło `pow`, padding h **18**, dolny **32**; wiersz tytułu (padding v 12): „Wybierz sieć sklepów” (`titleMedium` Bold) + Zamknij (32 dp). Separator. Lista (max wysokość **420 dp**, góra 8, odstęp 6): wiersz: promień **12**, padding h **12**, v **10**, odstęp 14, awatar **40 dp**, nazwa (`bodyLarge`; zaznaczona Bold w `zielenTekst`, inne Medium w `tusz`), zaznaczona – tło `mieta` i ikona Check **20 dp** (`zielenTekst`).

**3.6b Wybór daty**: systemowy Material 3 DatePicker w oknie dialogowym (kolory z motywu: primary = zielen). Przyciski: „Wybierz” (`zielenTekst`, Bold) i „Anuluj” (`pom`). Dla daty urodzenia – zakres 1900 → dziś, dni przyszłe niedostępne.

### 3.7 Skaner (screens/scan/ScanScreen.kt)
Ramka 360x800. **KaucTopBar** „Dodaj bon”, Wstecz. Kolumna: padding start/end **16**, top **8**, bottom **24**.

Stan główny (kamera dostępna):
1. **Podgląd kamery** – ramka: promień **24**, tło gradient (`#1C3328` → `#0F1F17`), cień 6 dp; wysokość elastyczna (min **200**, max **520** dp, wypełnia wolne miejsce); podgląd kamery wypełnia ramkę (skalowanie FILL_CENTER).
   - **Linia skanowania**: wysokość **3 dp**, poziomy margines **20**, gradient przezroczysty → zielen → turkus → zielen → przezroczysty, cień 8 dp zielen; porusza się w pionie między 8% a 92% wysokości (pętla 1800 ms, tam i z powrotem).
   - **Narożniki celownika**: 4 linie w rogach ramki (inset **18 dp**), długość **36 dp**, grubość **4 dp**, zakończenia zaokrąglone, kolor `zielen`.
   - **Latarka** (tylko gdy urządzenie ma lampę): okrąg **42 dp**, tło `#0C2419` α 60%, odstęp góra-środek 14 dp; ikona FlashOff (biała) / FlashOn (`zielen`) **22 dp**; etykiety: „Włącz latarkę” / „Wyłącz latarkę”.
   - Dotknięcie podglądu = ustawienie ostrości.
2. Odstęp 12 dp.
3. Tekst „**Skieruj aparat na bon kaucyjny**” – `bodyMedium` `pom`, wyśrodkowany.
4. Odstęp 14 dp.
5. **Przycisk migawki**: okrąg **72 dp**, gradient zielen→turkus, cień 8 dp turkus; ikona PhotoCamera **34 dp** w kolorze `ink`.
6. Odstęp 6 dp, napis „**Zrób zdjęcie bonu**” – `labelLarge`, `tusz`.
7. Odstęp 6 dp, link „**Wpisz ręcznie**” – `bodyMedium` Bold, `pom`; wcięcie: padding h **16**, v **8**, zaokrąglenie 16 (obszar dotyku).

Stany:
- **Analiza** (po zrobieniu zdjęcia): pełny ekran KaucJuzLoader „Odczytuję bon…” z tym samym paskiem górnym „Dodaj bon”.
- **Brak aparatu**: ikona NoPhotography w kółku **64 dp** (`sloncTlo`, ikona **32 dp** `sloncTekst`); odstęp 16; tytuł „Urządzenie nie posiada aparatu.” (`titleMedium`, `tusz`, wyśrodkowany); odstęp 8; „Możesz wpisać dane bonu ręcznie.” (`bodyMedium` `pom`); odstęp 24; przycisk „Wpisz ręcznie” (GradientButton Primary).
- **Brak zgody na aparat**: kółko **64 dp** z ikoną PhotoCamera **32 dp** (tło `mieta`, ikona `zielenTekst`); odstęp 16; tekst „Aparat jest potrzebny do zrobienia zdjęcia bonu.” (`titleMedium`); odstęp 24; przycisk **„Zezwól”** (Primary) lub po odmowie **„Otwórz ustawienia”** (Primary); odstęp 12; link „Wpisz ręcznie” (`labelLarge`, `pom`, padding h16 v10).

### 3.8 Udostępnianie bonu (screens/share/ShareScreen.kt)
Ramka 360x800. **KaucTopBar** „Udostępnianie bonu”, Wstecz. Kolumna: padding h **18**, v **8**, spacing **12**, scroll.
1. **Karta bonu** (KaucCard, pełna szerokość): wiersz – awatar **44 dp**; kolumna (weight 1): nazwa sieci (`labelMedium`, `pom`), kwota (`titleLarge` 18 sp Black, `tusz`), „Ważny do 12.03.2027” (`labelMedium` `pom`).
2. **Wybór znajomego** (jeśli są znajomi): podpis „Wyślij znajomemu” (`labelMedium` `pom`), odstęp 8; wiersz przewijany poziomo, odstęp **14 dp**; każdy element – kolumna szerokości **64 dp**, wyśrodkowana:
   - awatar **48 dp** z obwódką **3 dp** (zaznaczony: `tusz`; nie: przezroczysta), wewnętrzny padding 3 dp;
   - imię (`labelMedium`, 1 linia, wielokropek): `tusz` Bold gdy zaznaczony, inaczej `pom`.
3. **Karta „Ważność linku”** (KaucCard): tytuł `titleMedium` Bold „Ważność linku”; odstęp 8; wiersz przewijany poziomo, odstęp 8: **FilterChip** z opcjami **1, 3, 7, 14, 30 dni** (etykiety: „1 dzień”, „3 dni”, „7 dni”, „14 dni”, „30 dni”). Zaznaczony: tło `mieta`, tekst `zielenTekst`. Wyłączone po utworzeniu linku.
4. Tekst informacyjny (`bodyMedium` `pom`): „Odbiorca zobaczy kod i będzie mógł oznaczyć bon jako wykorzystany albo dodać go do swojej aplikacji.”
5. Błąd (koralny `bodyMedium`): „Brak połączenia z internetem” lub inny błąd z serwera.
6. **Przycisk**:
   - przed utworzeniem: GradientButton Primary, pełna szerokość: „Utwórz link” (bez wybranego znajomego) lub „Wyślij do {imię}”; spinner podczas tworzenia;
   - po utworzeniu: **karta „Link jest gotowy”** (KaucCard): tytuł `titleMedium` Bold; odstęp 6; adres linku `bodyMedium` w `zielenTekst`; odstęp 12; **Udostępnij** (Primary, pełna szerokość) → systemowy arkusz udostępniania z tekstem „Bon w KaucJuż: {link}”; odstęp 8; **Kopiuj** (Soft, pełna szerokość) → schowek + toast „Skopiowano link”.
7. Odstęp końcowy 16.

Stany: bon nie znaleziony → „Nie znaleziono bonu.”; bon cudzy → karta bonu + „Możesz udostępniać tylko bony, które sam dodałeś.”; po wysłaniu do znajomego → toast „Wysłano do {imię}” i powrót.

### 3.9 Społeczność – zakładka (screens/shared/SharedScreen.kt)
Ramka 360x800. **KaucTopBar** „Społeczność” (bez Wstecz). Dolny pasek widoczny. Treść: kolumna, scroll, padding h **18**, v **8**, spacing **12**; pull-to-refresh.
- **Wiersz 1** (spacing 12): dwa kafelki po **weight 1**:
  - **Grupa rodzinna** – ikona Group; podtytuł: nazwa grupy lub „Załóż lub dołącz”.
  - **Udostępnione bony** – ikona Link; podtytuł: „Brak aktywnych linków” lub „N aktywnych linków” (odmiana: 1 „aktywny link”, 2–4 „aktywne linki”, 5+ „aktywnych linków”).
- **Wiersz 2**: kafelek **Znajomi** (ikona People) + pusty element (połowa szerokości); podtytuł: „N bon(y) czeka/czekają/bonów czeka” gdy są odebrane, inaczej „Brak znajomych” lub „N znajomy/znajomych”; **odznaka** z liczbą odebranych (koralowa, w prawym górnym rogu kafelka).

**Kafelek (CommunityTile)**: KaucCard (padding 16); u góry wiersz: ikona w kółku **44 dp** (tło `mieta`, ikona **24 dp** `zielenTekst`) + przestrzeń + ewentualna odznaka; odstęp 12; tytuł `titleMedium` Bold `tusz`; odstęp 2; podtytuł `bodyMedium` `pom`, max 2 linie.

### 3.10 Grupa rodzinna (screens/shared/GroupScreen.kt)
Ramka 360x800. **KaucTopBar** „Grupa rodzinna”, Wstecz. Lista, padding h **18**, v **8**; jedna **KaucCard** (pełna szerokość).

**Bez grupy**:
- Tytuł sekcji „Grupa rodzinna” (`titleMedium` Bold); odstęp 8; opis „Członkowie grupy widzą nawzajem swoje bony rodzinne. Każdy może oznaczyć taki bon jako wykorzystany, ale usunąć go może tylko osoba, która go dodała.” (`bodyMedium` `pom`); odstęp 14; **„Załóż grupę”** (Primary, pełna szerokość); odstęp 8; **„Dołącz kodem”** (Soft, pełna szerokość).

**Z grupą**:
- Wiersz nagłówka: kolumna (weight 1): „Grupa rodzinna” (`labelMedium` `pom`), nazwa grupy (`titleLarge` Bold `tusz`); dla admina po prawej **„Zmień nazwę”** (TextButton, `zielenTekst`).
- Odstęp 6; „**Członkowie (N z 8)**” (`labelMedium` `pom`); odstęp 4.
- **Lista członków**: wiersz (padding v 6, odstęp 12): awatar **40 dp** (inicjały, `zielenTekst`); kolumna (weight 1): imię i nazwisko (`bodyLarge` SemiBold `tusz`, 1 linia); odznaki: „**admin**” (tło `mieta`, tekst `zielenTekst`) i „**Ty**” (tło `linia`, tekst `pom`); dla admina przy innych osobach – ikona **MoreVert** (`pom`) → menu: „**Usuń z grupy**”, „**Przekaż rolę admina**”.
- **Dla admina – sekcja zaproszenia**: separator `linia` 1 dp (odstęp 10 góra/dół); tytuł „**Zaproszenie**”; odstęp 8:
  - bez aktywnego: „Nie ma aktywnego zaproszenia.” (`bodyMedium` `pom`); odstęp 10; **„Utwórz zaproszenie”** (Primary, pełna szerokość);
  - aktywne: **kod** 6 znaków (Lato Black 36 sp, tracking 6 sp, wyśrodkowany, `tusz`); „Ważne do 18.11.2026 14:30” (`labelMedium` `pom`, wyśrodkowane); odstęp 12; **„Udostępnij zaproszenie”** (Primary); odstęp 8; wiersz: **„Kopiuj kod”** (Soft) i **„Unieważnij”** (Ghost), po **weight 1**.
- Odstęp 10; **„Opuść grupę”** (Ghost, pełna szerokość).

**Okna dialogowe** (AlertDialog, promień 20):
- „Nowa grupa rodzinna” – pole „Nazwa grupy” (max 40 znaków) – „Utwórz” / „Anuluj”.
- „Zmień nazwę grupy” – to samo pole – „Zapisz” / „Anuluj”.
- „Dołącz do grupy” – pole „Kod zaproszenia (6 znaków)”; po wpisaniu 6 znaków podgląd: „Grupa: {nazwa}”, „Administrator: {imię}”, „Liczba członków: {n}”, a przy pełnej: „Ta grupa jest już pełna.” (koralowy); przycisk „Dołącz” aktywny gdy podgląd gotowy; „Anuluj”.
- „Usunąć {imię} z grupy? Ta osoba przestanie widzieć bony rodzinne.” – „Usuń z grupy” (koral).
- „Przekazać rolę administratora osobie {imię}? Stracisz uprawnienia administratora.” – „Przekaż rolę admina”.
- „Opuścić grupę „{nazwa}”? Przestaniesz widzieć bony rodzinne pozostałych osób.” (+ ostrzeżenie dla admina „Jesteś administratorem. Po Twoim wyjściu rola administratora przejdzie na inną osobę.”) – „Opuść grupę” (koral).

Tekst zaproszenia do udostępnienia: „Dołącz do mojej grupy rodzinnej w KaucJuż: {link} (kod: {kod})”. Kod: alfabet bez znaków mylących (A–Z bez I, L, O + 2–9).

### 3.11 Znajomi (screens/shared/FriendsScreen.kt)
Ramka 360x800. **KaucTopBar** „Znajomi”, Wstecz. Kolumna scroll, padding h **18**, v **8**, spacing **12**. Trzy karty (KaucCard), każda z tytułem sekcji (`titleMedium` Bold `tusz`):

1. **Odebrane od znajomych** (tylko gdy są): dla każdego nadawcy – „Od: {imię}” (`labelMedium` `pom`), odstęp 8; dla każdego bonu wiersz: awatar **36 dp** (kolor sieci), kolumna (weight 1): nazwa sieci (`bodyLarge` SemiBold), „ważny do …” (`labelMedium` `pom`); po prawej kwota (`titleMedium` Bold); pod spodem: **„Dodaj do portfela”** (Soft, pełna szerokość) lub tekst „Wykorzystany” (`labelMedium` `pom`).
2. **Twój kod zaproszenia**: tekst „Wymieńcie się kodem, a potem wysyłajcie sobie bony jednym dotknięciem.” + **„Utwórz kod”** (Primary) – lub aktywny kod: 36 sp Black, tracking 6 sp, „Ważne do …”, **„Udostępnij zaproszenie”** (Primary), wiersz **„Kopiuj”** (Soft) i **„Nowy kod”** (Soft), **„Unieważnij”** (Ghost). Pod spodem separator `linia` 1 dp i **„Wpisz kod znajomego”** (Soft, pełna szerokość).
3. **Twoi znajomi**: lista; pusta – „Nie masz jeszcze znajomych.”; wiersz: awatar **40 dp** (inicjał, `zielenTekst`), imię (`bodyLarge` SemiBold, weight 1), **„Usuń”** (TextButton, `koralTekst`).

Okno „**Dodaj znajomego**”: pole „Kod znajomego (6 znaków)” (wielkie litery); po 6 znakach podgląd: „{imię} zaprasza Cię do znajomych” (Bold) lub błąd (`koralTekst`); „**Dodaj**” (aktywne po podglądzie) / „Anuluj”.
Usuwanie: „Usunąć {imię} ze znajomych? Udostępnione sobie bony przestaną być widoczne.” – „Usuń” (koral).

Tekst zaproszenia: „Dodaj mnie do znajomych w KaucJuż: {link} (kod: {kod})”.

### 3.12 Udostępnione bony – lista linków (screens/shared/SharedVouchersScreen.kt)
Ramka 360x800. **KaucTopBar** „Udostępnione bony”, Wstecz. `LazyColumn` padding h **18**, v **8**, spacing **12**; pull-to-refresh.
- Pusta lista: karta z tekstem „Nie masz jeszcze żadnych linków. Otwórz bon i wybierz „Udostępnij”, aby go wysłać komuś.” (`bodyMedium` `pom`).
- **Karta linku** (KaucCard):
  - „Ważne do 18.11.2026 14:30” – `titleMedium` Bold `tusz`;
  - „wygasa za N dni” / „wygasa dzisiaj” – `labelMedium` `pom`;
  - opcjonalnie „dla: {imię}” – `labelMedium` Bold `zielenTekst`;
  - odstęp 6; lista bonów w linku: wiersz (padding v 6, odstęp 12): awatar **36 dp**, nazwa sieci (`bodyLarge` SemiBold, 1 linia), „ważny do …” (`labelMedium` `pom`), kwota (`titleMedium` Bold, po prawej); jeśli brak danych o bonach: „Bony: N” (`bodyMedium` `pom`);
  - odstęp 10; wiersz przycisków (odstęp 8, po weight 1): **„Kopiuj link”** (Soft) i **„Udostępnij link”** (Primary);
  - odstęp 8; **„Unieważnij”** (Ghost, pełna szerokość).
- Okno „Unieważnić ten link? Osoby z linkiem nie zobaczą już bonów.” – „Unieważnij” (koral) / „Anuluj”.

### 3.13 Dodanie bonu od znajomego z linku (screens/addshared/AddSharedScreen.kt)
Ramka 360x800. **KaucTopBar** „Bon od znajomego”, Wstecz. Kolumna: padding h **20**, v **12**, spacing **16**, scroll; dolny inset.
- **Ładowanie**: spinner wyśrodkowany (`zielen`), odstęp góry 48.
- **Błąd** (tekst `bodyLarge` `koralTekst`): „Link wygasł lub został unieważniony” / „Masz już ten bon” / „Nie znaleziono tego bonu” / „Brak połączenia z internetem.”; dla błędu sieci i innego: przycisk **„Spróbuj ponownie”** (Soft, pełna szerokość).
- **Karta bonu** (padding **16**, promień **20**, cień 6 dp, tło `pow`, odstęp 10): wiersz – awatar **48 dp**; kolumna (weight 1): nazwa sieci (`titleMedium`), „ważny do 12.03.2027” (`bodyMedium` `pom`); po prawej kwota (`headlineSmall` 20 sp Bold). Pod spodem: „Kod kreskowy” / „Kod QR” (`bodyMedium` `pom`); adres placówki (`bodyMedium` `pom`) jeśli jest.
- Jeśli bon wykorzystany: tekst „**Ten bon został już wykorzystany**” (`bodyLarge` `pom`).
- Jeśli aktywny:
  - w grupie: **TwoOptionToggle** „Osobisty” / „Rodzinny” (pełna szerokość);
  - błąd dodania (koralny `bodyMedium`) – treść jak w błędach powyżej;
  - **„Dodaj do portfela”** – GradientButton Primary, pełna szerokość; spinner podczas dodawania.
- Po dodaniu: toast „Bon dodany do portfela” i przejście do bonu.

### 3.14 Archiwum (screens/archive/ArchiveScreen.kt)
Ramka 360x800. **KaucTopBar** „Archiwum”, Wstecz. `LazyColumn` padding h **18**, v **8**, spacing **10**.
1. Opis (`bodyMedium` `pom`): „Bony wykorzystane ponad godzinę temu. W portfelu znikają po godzinie od oznaczenia, w statystykach nadal się liczą.”
2. Pole **„Szukaj”** (KaucTextField, placeholder „Nazwa sieci”) – tylko gdy archiwum nie jest puste.
3. **Karty bonów** (KaucCard, klikalne, padding 16): wiersz (odstęp 12): awatar **40 dp**; kolumna (weight 1): nazwa sieci (`bodyLarge` SemiBold), „Wykorzystano 18.11.2026 14:30” (`labelMedium` `pom`); po prawej kwota (`titleMedium` Bold, `pom`).
4. Stan pusty: „Archiwum jest puste. Wykorzystane bony pojawią się tu godzinę po oznaczeniu.” (w karcie, `bodyMedium` `pom`); wynik wyszukiwania pusty: „Nic nie znaleziono.”
5. Podpowiedź na dole: „Pokazano najnowsze. Pozostałe (N) znajdziesz wyszukiwaniem.” (`labelMedium` `pom`).

**Okno szczegółów** (AlertDialog, promień 20, tło `pow`): tytuł = nazwa sieci (`headlineSmall`, `tusz`); wiersze (padding v 10, separatory `linia`): „Kwota”, „Ważny do”, „Wykorzystano”, „Data wydania” (jeśli jest), „Placówka” (jeśli jest), „Dodał(a)” (dla cudzych). Przyciski: dla właściciela – „**Przywróć jako niewykorzystany**” (zielony, Bold) i „**Usuń**” (koral, po lewej); dla cudzego – „Zamknij” (`pom`).
Okno usuwania: „Usuń bon” / „Czy na pewno chcesz usunąć ten bon? Tej operacji nie można cofnąć.” – „Usuń” (koral, Bold) / „Anuluj”.

### 3.15 Statystyki (screens/stats/StatsScreen.kt)
Ramka 360x800. **KaucTopBar** „Statystyki” (bez Wstecz). Dolny pasek widoczny. Kolumna scroll, padding h **18**, v **8**, spacing **10**.
1. Nagłówek „**Kwoty według statusu**” – `titleMedium` Bold `tusz`, padding start 4, top 4, bottom 2.
2. Cztery paski (StatBar): „**Wszystkie**” (100%, gradient), „**Aktywne**” (udział, gradient), „**Wykorzystane**” (udział, `blekit`), „**Przeterminowane**” (udział, `koral`). Kwoty w formacie „12,34 zł”.
3. Nagłówek „**Według sieci**” – `titleMedium` Bold, odstęp góra 16.
4. Paski sieci (`slonce`): nazwa sieci, kwota, udział (animowany). Gdy brak bonów: „Brak bonów. Dodaj pierwszy przyciskiem skanera.” (`bodyMedium` `pom`).
5. Odstęp końcowy 16.


### 3.16 Profil – uzupełnienie i edycja (screens/profile/ProfileScreen.kt, ProfileFields.kt)
Ramka 360x800. Tryb **COMPLETE** (po pierwszym logowaniu, bez Wstecz) – tytuł „**Uzupełnij profil**”; tryb **EDIT** (z Ustawień) – tytuł „**Mój profil**” z Wstecz. Kolumna scroll, padding h **20**, v **8**, spacing **16**.
1. (Tylko COMPLETE) opis `bodyMedium` `pom`: „Uzupełnij dane konta, aby korzystać z grupy rodzinnej i udostępniania.”
2. **Imię** (KaucTextField, placeholder brak, wielkie litery na początku słowa; błąd: „Podaj imię (do 50 znaków)”).
3. **Nazwisko** (analogicznie; błąd: „Podaj nazwisko (do 50 znaków)”).
4. **Płeć** – etykieta „Płeć” (`labelMedium`, `pom`, wcięcie 4, odstęp 8); siatka **2 x 2** kafelków (odstęp 8, każdy kafelek `weight 1`): promień **16**, padding h **12**, v **14**, tekst `labelLarge` (15 sp):
   - nie zaznaczony: tło `pow`, obrys **1 dp** `linia`, tekst `tusz` (Regular);
   - zaznaczony: tło `mieta`, obrys **2 dp** `zielen`, tekst `zielenTekst` (Bold).
   - Opcje: „**Kobieta**”, „**Mężczyzna**”, „**Inna**”, „**Nie podaję**”. Błąd: „Wybierz opcję”.
5. **Data urodzenia** – KaucTextField tylko do odczytu, placeholder „**DD.MM.RRRR**”, wartość w formacie dd.MM.rrrr, końcowa ikona **kalendarza** (CalendarMonth, `pom`); kliknięcie otwiera DatePicker (przyciski „OK” / „Anuluj”, zakres 1900 → dziś). Błędy: „Podaj datę urodzenia”, „Data urodzenia nie może być w przyszłości”, „Podaj prawidłową datę urodzenia”, „Aplikacja jest dla osób, które ukończyły 13 lat.”
6. Przycisk **„Zapisz”** – GradientButton Primary, pełna szerokość, spinner podczas zapisu.
7. (Tylko COMPLETE) **„Wyloguj się”** – TextButton, pełna szerokość, kolor `pom`.

Toasty: „Profil zapisany”, „Popraw błędy w formularzu”, „Nie udało się zapisać profilu”, „Brak połączenia z internetem.”.

### 3.17 Ustawienia (screens/settings/SettingsScreen.kt)
Ramka 360x800. **KaucTopBar** „Ustawienia” (bez Wstecz). Dolny pasek widoczny. Kolumna scroll, padding h **20**, v **12**, spacing **16**. Wszystkie karty: promień **20**, cień 6 dp, tło `pow`.

1. **Karta konta** (padding 16): wiersz (odstęp 14): kółko **52 dp** (tło `mieta`, ikona Person **28 dp** `zielenTekst`); kolumna (weight 1, odstęp 2): „**Profil**” (`labelMedium` `pom`), imię i nazwisko lub e-mail lub „—” (`titleMedium` `tusz`, 1 linia), a gdy jest imię – e-mail (`bodyMedium` `pom`).
2. **Karta akcji konta** (wiersze po 14 dp pionowo, 16 poziomo, ikona **22 dp**, odstęp 12, tekst `bodyLarge` SemiBold; separatory `linia`):
   - „**Edytuj profil**” (ikona Person, `tusz`);
   - „**Wyloguj się**” (ikona Logout, `tusz`);
   - „**Usuń konto**” (ikona DeleteForever, `koralTekst`).
3. **Karta archiwum i zgłoszeń**:
   - „**Archiwum**” (ikona Archive; strzałka w prawo **18 dp**, `pom`);
   - „**Zgłoś problem lub pomysł**” (ikona Feedback; strzałka).
4. Etykieta sekcji „**Prywatność i nauka**” – `labelLarge` (14 sp Bold), `pom`, wcięcie 4, odstęp góra 4.
5. **Karta przełącznika**: wiersz z przełącznikiem (padding 16/14): tytuł „**Pomagam uczyć KaucJuż**” (`bodyLarge` SemiBold `tusz`), opis „Wysyłamy zdjęcie bonu, dane zatwierdzone w formularzu (sieć, kwotę i daty) oraz ich miejsce na zdjęciu. Bez informacji o Twoim koncie.” (`bodyMedium` `pom`); **przełącznik** Material 3 – włączony: ścieżka `zielen`. Gdy włączony: separator i drugi przełącznik „**Tylko przez Wi-Fi**” (domyślnie wyłączony) z opisem „Gdy wyłączone, zdjęcia wysyłamy też przez dane komórkowe.”
6. Etykieta „**O aplikacji**” (jak wyżej).
7. **Karta „O aplikacji”**:
   - „**Wersja 1.x.x**” (+ gdy dostępna aktualizacja: „ · dostępna aktualizacja”), ikona Info, strzałka; klik → ekran Wersja;
   - separator; przełącznik „**Powiadomienia o aktualizacjach**” z opisem „Informacja o nowej wersji przy uruchomieniu aplikacji.”;
   - separator; „**Polityka prywatności**” (ikona PrivacyTip, ikona OpenInNew po prawej) – otwiera przeglądarkę.
8. Odstęp końcowy 16.

Okna:
- **Zgoda na naukę** (przy pierwszym włączeniu): tytuł „Pomóż uczyć KaucJuż” (`headlineSmall` `tusz`); treść: „Po zapisaniu bonu dodanego ze zdjęcia wyślemy to zdjęcie, dane zatwierdzone w formularzu (sieć, kwotę, termin ważności, datę wydania) oraz miejsca tych danych i kodu na zdjęciu. Na zdjęciu widać cały bon, także jego kod. Nie dołączamy informacji o Twoim koncie. Służy to wyłącznie do uczenia rozpoznawania bonów. Wysyłamy przez Wi-Fi lub dane komórkowe. W ustawieniach możesz wybrać tylko Wi-Fi albo w każdej chwili wyłączyć wysyłanie.” + link „Polityka prywatności” (podkreślony, `zielenTekst`); przyciski „**Zgadzam się**” (`zielenTekst` Bold) i „Anuluj” (`pom`).
- **Ponowna zgoda na naukę** (raz, na głównych ekranach, gdy funkcja była włączona za zgodą na starszą treść): to samo okno z pierwszym akapitem „Zmieniliśmy treść zgody, dlatego pytamy ponownie. Dopóki się nie zgodzisz, nie wysyłamy zdjęć.” (SemiBold `tusz`) i przyciskami „**Zgadzam się**” / „Nie zgadzam się”; dotknięcie obok nie zamyka.
- **Wylogowanie**: tytuł „Wylogowanie” (`tusz`), treść „Czy na pewno chcesz się wylogować z aplikacji?”, „**Wyloguj**” (koral Bold) / „Anuluj” (w trakcie – spinner 16 dp).
- **Usunięcie konta**: tytuł „Usunięcie konta” (`koral`); treść „Ta operacja jest nieodwracalna. Wszystkie Twoje dane i przypisane bony zostaną trwale usunięte. Aby potwierdzić, podaj swoje hasło:”; pole „Hasło” (ukryte, placeholder ••••••••, błąd z serwera); „**Usuń konto**” (koral Bold; spinner w trakcie) / „Anuluj”.

### 3.18 Zgłoszenie problemu (screens/report/ReportScreen.kt)
Ramka 360x800. **KaucTopBar** „Zgłoszenie”, Wstecz. Kolumna scroll, padding h **18**, v **8**, spacing **12**.
1. **Karta formularza** (KaucCard):
   - wiersz **FilterChip** (odstęp 8): „**Błąd**”, „**Pomysł**”, „**Inne**” – zaznaczony: tło `mieta`, tekst `zielenTekst`;
   - odstęp 12; pole **„Treść (n/2000)”** (KaucTextField, wielolinijkowe, min. wysokość **140 dp**, placeholder „Opisz krótko, o co chodzi”);
   - błąd sieci/serwera (`bodyMedium` `koralTekst`, odstęp góra 10);
   - po wysłaniu: „**Dziękujemy, zgłoszenie zostało wysłane.**” (`bodyMedium` SemiBold `zielenTekst`, odstęp 10);
   - odstęp 12; **„Wyślij”** – GradientButton Primary, pełna szerokość; nieaktywny gdy tekst pusty; spinner podczas wysyłki.
2. Etykieta „**Moje zgłoszenia**” – `labelLarge` `pom`, wcięcie 4.
3. **Karty zgłoszeń** (KaucCard): wiersz (rozłożony na boki): po lewej typ (`titleMedium` Bold) i data dd.MM.rrrr (`labelMedium` `pom`); po prawej **pigułka statusu** (`labelMedium`, padding h **10**, v **3**):
   - „Wysłane” – tło `linia`, tekst `pom`;
   - „Przyjęte” – `blekitTlo` / `blekitTekst`;
   - „Odrzucone” – `koralTlo` / `koralTekst`;
   - „Zrobione” – `mieta` / `zielenTekst`.
   Odstęp 8; treść zgłoszenia (`bodyMedium`, max 6 linii). Gdy jest odpowiedź: odstęp 10; blok tła `tlo`, promień **16**, padding **12**: etykieta „Odpowiedź” (`labelMedium` `pom`) + tekst (`bodyMedium` `tusz`).

Stany: ładowanie listy – spinner `zielen` (padding 8); błąd listy – karta z błędem i przyciskiem „Spróbuj ponownie” (Soft); pusta – „Nie wysłano jeszcze żadnych zgłoszeń.” (`bodyMedium` `pom`).

### 3.19 Wersja – aktualizacje (screens/update/VersionScreen.kt)
Ramka 360x800. **KaucTopBar** „Wersja”, Wstecz. Kolumna scroll, padding h **18**, v **8**, spacing **12**.
1. **Karta „Zainstalowana wersja”** (KaucCard): „Zainstalowana wersja” (`labelMedium` `pom`); wartość „**1.x.x (N)**” (`titleLarge` Bold `tusz`); odstęp 12; **„Sprawdź dostępność”** (Soft, pełna szerokość; spinner podczas sprawdzania; wyłączony w trakcie pobierania); po wyniku: „Masz najnowszą wersję” (`bodyMedium` SemiBold `zielenTekst`) lub „Nie udało się sprawdzić: brak połączenia z internetem.” (`koralTekst`), odstęp 10.
2. **Karta „Dostępna aktualizacja”** (tylko gdy jest wersja): „Dostępna aktualizacja” (`labelMedium` `pom`); „**Wersja 1.x.x**” (`titleLarge` Bold); „Rozmiar: 12,3 MB” (`labelMedium` `pom`); opcjonalnie blok krytyczny: tło `sloncTlo`, promień **16**, padding **12**, tekst `bodyMedium` `sloncTekst`: „Bez aktualizacji część funkcji sieciowych przestanie działać. Zaktualizuj aplikację.”; „**Co nowego**” (`labelMedium` `pom`) + treść zmian (`bodyMedium` `tusz`); odstęp 14;
   - w trakcie pobierania: **pasek postępu** wysokość **8 dp**, zaokrąglony, wypełnienie `zielen`, tor `linia`; odstęp 6; „Pobieranie… 45%” (`labelMedium` `pom`);
   - gdy nie pobrano: **„Zaktualizuj”** (Primary) → pobieranie; po pobraniu: **„Zainstaluj”** (Primary) → instalator systemowy;
   - błędy (`bodyMedium` `koralTekst`, odstęp 10): „Pobieranie nie powiodło się. Spróbuj ponownie.” / „Pobrany plik jest uszkodzony (niezgodna suma kontrolna). Spróbuj ponownie.” Komunikaty snackbar: „Zezwól tej aplikacji na instalowanie aplikacji, a potem wróć i stuknij „Zainstaluj”.” / „Nie udało się uruchomić instalacji.”

Baner o nowej wersji (globalny, snackbar nad dolnym paskiem): „Dostępna nowa wersja KaucJuż: {wersja}” z akcją „Wersja”; przy krytycznej: „Bez aktualizacji część funkcji sieciowych przestanie działać. Zaktualizuj aplikację.”

---

## 4. Nawigacja (navigation/)

### 4.1 Dolny pasek – zakładki (BottomTab)
Widoczny **tylko** na ekranach głównych: **Bony** (`wallet`), **Statystyki** (`stats`), **Społeczność** (`shared`), **Ustawienia** (`settings`). Wszystkie trasy pod tymi ekranami (bon, formularz, skaner, grupa, znajomi, archiwum, wersja, zgłoszenia, profil, logowanie, rejestracja) – pasek **ukryty** (zjeżdża w dół, 300 ms).
- FAB „Skanuj bon” jest **poza listą zakładek** i prowadzi do ekranu skanera (`scan`).
- Przełączanie zakładek – kierunek animacji wynika z kolejności (Bony→Statystyki→Społeczność→Ustawienia): wjazd z prawej przy przejściu „w prawo”, z lewej przy „w lewo”.

### 4.2 Przejścia ekranów
- Standard (ekrany w głąb, np. Portfel → Bon): nowy ekran wjeżdża **z prawej** (pełna szerokość) z fade; poprzedni wysuwa się w lewo o **¼ szerokości** z fade. Powrót: poprzedni wjeżdża z lewej (¼ szerokości) z fade, bieżący wysuwa się w prawo.
- Wszystkie przejścia trwają **300 ms**, easing FastOutSlowIn.
- Ekran startowy: loader 1200 ms + crossfade 300 ms.

### 4.3 Mapa przepływów
```
Start (bez sesji) → Logowanie
  Logowanie ── „Załóż konto” ──→ Rejestracja ── „Zaloguj się” ──→ Logowanie
  Logowanie / Rejestracja ── sukces ──→ Portfel (lub Uzupełnij profil – gdy brak profilu)
  Wylogowanie / sesja wygasła ──→ Logowanie (czyści stos)

Start (z sesją) → Portfel [zakładka „Bony”]
  Portfel ── kafelek bonu ──→ Bon
      Bon ── „Udostępnij” / „Udostępnij bon” ──→ Udostępnianie bonu ── wysłane/utworzone ──→ wstecz
      Bon ── ⚙ Ustawienia bonu (arkusz) ──→ Przywróć (zostaje) / Usuń ── dialog ── wstecz do Portfela
      Bon ── suwak „Przesuń…” (≥85%) ──→ oznaczony jako wykorzystany ──→ powrót do Portfela z filtrem sieci
  Portfel ── ⚙ (ikona Profil) ──→ Ustawienia [zakładka]
  Portfel / Statystyki / Społeczność / Ustawienia ── FAB skaner ──→ Skaner
      Skaner ── zdjęcie → kod odczytany ──→ Formularz bonu (kod + „Odczytano”)
      Skaner ── nie odczytano ──→ Formularz bonu („Nie udało się odczytać…”)
      Skaner ── „Wpisz ręcznie” ──→ Formularz bonu (pusty)
      Formularz ── „Zapisz bon” ──→ Portfel (toast „Bon dodany do portfela”)
      Formularz ── sieć ──→ arkusz wyboru sieci;  termin / data wydania ──→ okno daty

Społeczność [zakładka]
  ── Grupa rodzinna ──→ Grupa (załóż / dołącz kodem / zaproszenie / członkowie)
  ── Udostępnione bony ──→ Lista linków (kopiuj / udostępnij / unieważnij)
  ── Znajomi ──→ Znajomi (kod, dodaj znajomego, odebrane bony → „Dodaj do portfela”)

Ustawienia [zakładka]
  ── Edytuj profil ──→ Mój profil (wstecz)
  ── Wyloguj się / Usuń konto ──→ okna ──→ Logowanie
  ── Archiwum ──→ Archiwum (szczegóły bonu, przywróć / usuń)
  ── Zgłoś problem ──→ Zgłoszenie (typ, treść, lista moich zgłoszeń)
  ── Wersja 1.x.x ──→ Wersja (sprawdź, pobierz, zainstaluj)
  ── Pomagam uczyć KaucJuż (przełącznik) ──→ zgoda (okno)
  ── Polityka prywatności ──→ przeglądarka (kaucjuz.pl/prywatnosc.html)

Linki z zewnątrz (https://kaucjuz.pl/...) – zapamiętywane do czasu zalogowania i profilu:
  /dodaj/{token}/{bonId}  → Bon od znajomego (dodaj do portfela)
  /g/{KOD}                → Grupa rodzinna z oknem „Dołącz do grupy” (kod wpisany)
  /z/{KOD}                → Znajomi z oknem „Dodaj znajomego” (kod wpisany)

Baner o aktualizacji (snackbar) – akcja „Wersja” → Wersja.
```

### 4.4 Lista tras (ekranów) – do ułożenia w Figmie
Logowanie, Rejestracja, Uzupełnij profil, Portfel, Bon, Udostępnianie bonu, Skaner, Formularz bonu (Dane bonu / „Sprawdź dane”), Statystyki, Społeczność, Grupa rodzinna, Znajomi, Udostępnione bony, Bon od znajomego, Ustawienia, Mój profil, Archiwum, Zgłoszenie, Wersja. Zakładki (z dolnym paskiem): Portfel, Statystyki, Społeczność, Ustawienia.

---

## 5. Podsumowanie

- Plik zawiera: tokeny kolorów (Light/Dark HEX), cienie, typografię Lato (rozmiary, wagi, line-height), zaokrąglenia, odstępy; wymiary i stany komponentów (przyciski, karty, pola, paski, badge, awatar, loader, toast); 18 ekranów z kolejnością elementów, tekstami, ikonami i stanami; mapę nawigacji i przepływów.
- Niejasne / do ustalenia:
  1. Lato ma w kodzie tylko 3 wagi (400/700/900); SemiBold i Medium są renderowane jako Bold/Regular – w Figmie przyjęto te same trzy wagi.
  2. Kilka kolorów jest na sztywno w kodzie (biały, `#3D4F47`, `#16D67A` w spinnerze, `#C4202B` w kodzie kreskowym, ramka skanera) – nie są tokenami; w dark mode zostają takie same.
  3. Kolory sieci pochodzą z API (nieznane w specyfikacji); do Figmy przyjęto `#587066` jako zastępczy i kilka przykładowych marek z `NetworkColors` (nieużywanych w kodzie).
  4. Tło pigułek „sloncTlo/koralTlo/blekitTlo” w dark mode to rgba (16%) – w Figmie ustawić jako przezroczystość warstwy.
  5. Dokładna wysokość skanera jest elastyczna (200–520 dp); w ramce 360x800 przyjęto ~420 dp.
  6. Data: format `dd.MM.rrrr`; czas: `dd.MM.rrrr HH:mm`.
  7. Komponent `PlaceholderScreen` i `NetworkColors` nie są używane – pominięte w widokach.
  8. Okno wyboru daty to systemowy Material 3 DatePicker (tylko kolory z motywu) – w Figmie można użyć standardowego komponentu.
