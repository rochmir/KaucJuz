# Kaucjusz – wyjaśnienie: kamienie milowe M2 i M3

Dokument dla zespołu (Roch, Kajtek, Eryk) i prowadzącego (inż. Dominik Ciura). Ma pozwolić zrozumieć zmiany także osobie, która nie uczestniczyła w rozmowie. Wszystko, co dotyczy M2 i M3, jest **planem lub propozycją**: żaden z tych kamieni milowych nie jest jeszcze wykonany. ADR-y mają status „propozycja”.

Źródła: `plan_projektu.md`, `README.md`, `koncept.md` oraz notatka `milestones2_3.md` (decyzje wyjściowe) i uwagi z przeglądu makiet (UI „za toporne”, kolory „zbyt stonowane”; chcemy stronę z udostępnionym bonem; zasada: jak najwięcej na urządzeniu klienckim, na serwerze tylko to, co konieczne).

---

## 1. W skrócie

1. Na tej prezentacji pokazujemy **M2 (Architektura) obowiązkowo** i **M3 (UX/UI) dodatkowo**. M0 i M1 są gotowe.
2. **Zasada „najpierw klient”:** wszystko, co się da, dzieje się na telefonie (a na stronie udostępnionego bonu: w przeglądarce). Serwer robi tylko cztery rzeczy: konta, kopię i synchronizację, linki udostępniania, wspólny status bonu.
3. **Zmiana AI:** zamiast LLM wywoływanego przez API trenujemy **własną małą sieć**, która sortuje tekst z OCR na pola bonu. Działa na telefonie.
4. **Zmiana UI:** nowy motyw „obieg” (żywa zieleń, miękkie karty, biblioteka ikon), a logo inspirowane polskim znakiem kaucji, z napisem „Kaucjusz” zamiast „KAUCJA” i kwoty.
5. **Nowość:** makieta strony WWW z udostępnionym bonem (działa w przeglądarce, z kodami, przełączaniem bonów i oznaczaniem jako wykorzystany).
6. Przygotowaliśmy 7-slajdową prezentację (`prezentacja.pdf`) i makiety: 3 ekrany aplikacji i stronę WWW.

---

## 2. Gdzie jesteśmy

Terminów nie podajemy: w `plan_projektu.md` kolumny „Termin” są puste i trzeba je uzupełnić zgodnie z harmonogramem zajęć.

| Kamień milowy | Rezultat wymagany | Status |
|---|---|---|
| M0 Zespół i pomysł | karta pomysłu + skład zespołu | zrealizowany |
| M1 Problem i produkt | definicja problemu | zrealizowany |
| **M2 Architektura** | architektura + ADR + plan | **obowiązkowo na tę prezentację; dopiero w planie** |
| **M3 UX/UI** | prototyp | **dodatkowo na tę prezentację; dopiero w planie (makiety są zalążkiem)** |
| M4 MVP | działający rdzeń | przyszły |
| M5 Dane, hardware, niezawodność | integracja + testy ewidencyjne | przyszły |
| M6 AI/ML | AI feature + testy | przyszły (zmienia się treść, sekcja 4) |
| M7 Integracja i stabilizacja | release candidate | przyszły |
| M8 Demo + obrona | finał + dokumentacja + obrona | przyszły |

**Jak czytamy „zaplanować milestone i przedstawienie obowiązkowo 2, ewentualnie 3”:** obowiązkowo przygotowujemy M2, a M3 pokazujemy dodatkowo, w takim zakresie, w jakim zdążymy (motyw, logo, makiety aplikacji i strony WWW). To interpretacja zespołu; warto ją potwierdzić z prowadzącym (sekcja 8).

---

## 3. M2 – Architektura

### 3.1 Wynik wymagany

Architektura + ADR + plan prac (jak w `plan_projektu.md`).

### 3.2 Zasada: najpierw klient

**Definicja.** Wszystko, co można zrobić na kliencie, robimy na kliencie. Klientem jest telefon, a dla strony udostępnionego bonu: przeglądarka. Serwer jest tylko dla tego, czego klient nie zrobi sam w sposób wiarygodny.

| Gdzie | Co się tam dzieje |
|---|---|
| **Na telefonie** | OCR, sieć klasyfikująca, parser i walidacja; reguły ważności (tabela `Store` dołączona do aplikacji); statusy bonów; sortowanie i wyszukiwanie; statystyki; wykrywanie duplikatów; przypomnienia (WorkManager lokalnie, bez powiadomień push z serwera); generowanie kodów kreskowych i QR |
| **W przeglądarce** (strona udostępnionego bonu) | statyczna strona bez renderowania po stronie serwera (np. Cloudflare Pages lub inny hosting statyczny); generowanie kodów; przełączanie bonów |
| **Na serwerze, tylko to** | (1) konta i logowanie; (2) kopia i synchronizacja bonów między urządzeniami; (3) linki udostępniania: token, ważność, unieważnienie; (4) wspólny status bonu i rozstrzyganie konfliktu |

**Dlaczego te cztery nie mogą być na kliencie:**

| Funkcja serwera | Dlaczego klient nie wystarczy |
|---|---|
| Konta i logowanie | zaufanie: tożsamość musi potwierdzić ktoś poza telefonem |
| Kopia i synchronizacja | są inne urządzenia tego samego użytkownika; telefon sam nie ma jak ich zobaczyć, a przy utracie telefonu bony znikłyby |
| Linki udostępniania | odbiorca nie ma aplikacji ani konta; ważność i unieważnienie musi egzekwować ktoś, kogo odbiorca nie kontroluje (kod w przeglądarce można podejrzeć i obejść) |
| Wspólny status bonu | dwie osoby z tym samym linkiem mogą jednocześnie chcieć użyć bonu; ktoś musi rozstrzygnąć. Reguła: **pierwsze oznaczenie wygrywa**, żeby druga osoba od razu widziała, że bon jest już wykorzystany. To informacja, nie blokada: o ważności bonu w kasie decyduje system sklepu |

**Czego ta zasada nie zmienia.** Trening modelu (Google Colab) to praca deweloperska, nie serwer działający w czasie użytkowania. Nowy model trafia do użytkowników z aktualizacją aplikacji.

### 3.3 Warstwy (MVVM)

```
Compose UI  ->  ViewModel  ->  Repository  ->  Room (offline, źródło prawdy)
                                           \->  API (synchronizacja z serwerem)
```

- **Compose UI** – ekrany (Material 3), nawigacja.
- **ViewModel** – stan ekranu (UI state), logika prezentacji.
- **Repository** – jedno źródło danych; decyduje, czy czytać z Room, czy z API.
- **Room (SQLite)** – lokalna baza i źródło prawdy w trybie offline.
- **API** – komunikacja z serwerem; zmiany z telefonu idą w tle (kolejka zmian, WorkManager).

### 3.4 Moduły

| Moduł | Zawartość | Odpowiada |
|---|---|---|
| UI | ekrany Compose, motyw, nawigacja | Roch |
| Dane | Room, repozytoria, synchronizacja | Kajtek |
| Serwer | cztery obowiązki z sekcji 3.2 | Kajtek |
| Strona udostępnionego bonu | statyczna strona w przeglądarce (sekcja 6) | Kajtek (logika), Roch (wygląd) |
| Skanowanie (hardware) | CameraX, ML Kit Barcode, uprawnienia | Eryk |
| **ML na urządzeniu (nowy)** | ML Kit Text Recognition, sieć klasyfikująca (LiteRT), parser i walidacja | Eryk |
| Powiadomienia | przypomnienia lokalne o końcu ważności (WorkManager) | Eryk |

### 3.5 Model danych (encje z `plan_projektu.md`)

| Encja | Rola | Kluczowe relacje (szkic do ERD) |
|---|---|---|
| `User` | konto użytkownika | 1 : N z `Voucher` (właściciel bonu) |
| `Voucher` | bon: kwota, data wydania, ważny do, kod, status | N : 1 z `Store`, N : 1 z `User` |
| `Store` | sieć sklepów (tabela z nazwami i regułami ważności; dołączona do aplikacji) | 1 : N z `Voucher` |
| `ShareLink` | link udostępniania dla niezalogowanych: token, ważność, unieważnienie | wskazuje jeden `Voucher` albo `ShareGroup`; tworzy go `User` |
| `ShareGroup` | grupa bonów udostępniana razem | N : M z `Voucher` (tabela pośrednia, do ustalenia w ERD) |

To szkic: dokładne pola i klucze ustali Kajtek przy rysowaniu ERD.

### 3.6 Diagramy UML do przygotowania (3–4)

| Diagram | Kto |
|---|---|
| komponentów (warstwy, moduły, serwer, strona WWW) | Kajtek |
| ERD (model danych) | Kajtek |
| sekwencji „skanowanie bonu” (aparat, ML Kit, sieć, parser, formularz) | Eryk |
| przypadków użycia | Roch |

Plan projektu wymienia też diagram klas/stanów bonu i sekwencję „udostępnianie” (Kajtek); dochodzą jako dodatkowe, jeśli zostanie czas.

### 3.7 ADR-y (wszystkie ze statusem „propozycja”)

| ADR | Temat | Propozycja / uwagi | Kto |
|---|---|---|---|
| ADR-001 | UI i nawigacja | Jetpack Compose + Material 3 + Navigation Compose | Roch |
| ADR-002 | Backend | Cloudflare Tunnel + własny serwer **vs** usługa zarządzana (Supabase/Firebase). **Zalecenie: usługa zarządzana** (np. Supabase: logowanie + Postgres + reguły dostępu na poziomie wierszy), bo przy zasadzie „najpierw klient” serwer ma cztery obowiązki i prawie nie wymaga własnego kodu, a tunel wymaga stale włączonego komputera. **Do potwierdzenia przez Kajtka:** limity darmowego planu oraz to, że nieaktywny projekt w darmowym planie może zostać wstrzymany (do sprawdzenia) | Kajtek |
| ADR-003 | AI | **Własna sieć na urządzeniu zamiast LLM przez API** (zastępuje ADR o wyborze LLM z planu; sekcja 4) | Eryk |
| ADR-004 | Ikony i motyw (opcjonalny) | Material Symbols Rounded + motyw „obieg” (sekcja 5) | Roch |
| ADR-005 | **Najpierw klient: podział klient/serwer** | zasada i tabela z sekcji 3.2; egzekwowanie ważności i unieważnienia linków oraz rozstrzyganie konfliktu statusu tylko na serwerze | Kajtek |

Uwaga: zalecenie w ADR-002 zmienia zapis w README („darmowy tunel Cloudflare”), więc dopóki Kajtek nie potwierdzi, traktujemy je jako hipotezę.

### 3.8 Plan prac M2 (zadania na osoby)

Kolumna „Termin” celowo pusta, do uzupełnienia według harmonogramu zajęć.

| Osoba | Zadania w M2 | Termin |
|---|---|---|
| Roch | ADR-001 i ADR-004; diagram przypadków użycia; plan sprintów | |
| Kajtek | diagram architektury i ERD; ADR-002 (z limitami darmowego planu) i ADR-005; diagramy klas i udostępniania | |
| Eryk | ADR-003 (sieć zamiast LLM); sekwencja skanowania; szkic etykiet danych (SIEC, KWOTA, DATA_WYDANIA, WAZNY_DO, KOD, INNE) | |

---

## 4. Zmiana AI: własna sieć zamiast LLM

### 4.1 Co się zmienia

W planie: OCR (ML Kit) + LLM przez API, który zamienia tekst z bonu na JSON `{ siec, kwota, data_wydania, wazny_do }`.
Proponujemy: OCR (ML Kit) + **własna mała sieć neuronowa**, która **klasyfikuje** linie lub tokeny tekstu z OCR. To nie jest generowanie tekstu, tylko przypisanie etykiety każdej linii.

Etykiety: `SIEC`, `KWOTA`, `DATA_WYDANIA`, `WAZNY_DO`, `KOD`, `INNE`.

To bezpośrednio realizuje zasadę „najpierw klient”: cały tor od aparatu do formularza działa na telefonie.

### 4.2 Przepływ na urządzeniu

```
Aparat (CameraX)
   -> ML Kit Barcode          -> kod (bez AI)
   -> ML Kit Text Recognition -> linie tekstu + współrzędne
        -> sieć klasyfikująca (tekst znakami + pozycja na bonie)
        -> parser (daty, kwota, dopasowanie sieci do tabeli Store)
        -> walidacja
        -> formularz „Sprawdź dane” (gdy pewność jest niska)
```

Kod bonu odczytuje ML Kit Barcode i nie wymaga żadnej sieci.

### 4.3 Propozycja modelu

- Mały model znakowy: **1D CNN albo BiLSTM** na znakach linii, z dołożonymi cechami układu (położenie i rozmiar linii na bonie).
- Trening w Pythonie (PyTorch albo Keras), np. w Google Colab.
- Eksport do **LiteRT / TensorFlow Lite** i uruchamianie na telefonie.
- Szczegóły (architektura, rozmiar) należą do Eryka i trafią do ADR-003.

### 4.4 Dlaczego

- brak klucza API i kosztów,
- działa offline (zgodnie z offline-first),
- zdjęcie i tekst z OCR nie wychodzą z telefonu (na serwer trafiają tylko gotowe pola bonu przy synchronizacji),
- własny wkład AI/ML, czego wymaga kurs.

### 4.5 Przed i po

| | W planie (LLM przez API) | Propozycja (własna sieć) |
|---|---|---|
| Zadanie | tekst z OCR -> JSON | klasyfikacja linii z OCR + parser |
| Gdzie działa | serwer pośredniczy w wywołaniu | telefon |
| Internet | wymagany | niepotrzebny |
| Koszty i klucz | tak | nie |
| Prywatność | tekst bonu idzie do dostawcy | zdjęcie i tekst z OCR zostają na telefonie |
| Nowy układ bonu | zwykle działa | może wymagać douczenia |
| Praca zespołu | prompt, schemat, walidacja | dane, etykiety, trening, eksport |
| Rola w kursie | wywołanie cudzego modelu | własny model |

### 4.6 Koszty, powiedziane wprost

- Potrzebne są **etykietowane dane**, a gotowego zbioru nie ma.
- Dobrze działają tylko **sieci widziane w treningu**; nowe układy wymagają douczenia i aktualizacji aplikacji.
- To **więcej pracy dla Eryka** niż prompt do LLM.

### 4.7 Dane

- **Zbiór testowy 30–50 prawdziwych zdjęć** z planu jest **tylko testowy**: nigdy nie trenujemy na nim sieci.
- Trening: zebrane zdjęcia + **syntetyczne bony** (generator szablonów + zniekształcenia typowe dla OCR, np. O/0, l/1).
- Zbieranie zaczynamy od M3, bo praca nad modelem jest w M6.

### 4.8 Metryki i porównanie

- F1 dla każdego pola,
- odsetek bonów z wszystkimi polami poprawnie,
- czas na urządzeniu.

„Porównanie 2 modeli” z M6 zmienia się na **reguły/regex (baza) vs sieć**. Progów akceptacji nie ma w planie: **Eryk ustala je po zrobieniu bazy** (regex).

### 4.9 Co wypada, co zostaje

| Wypada z planu | Zostaje |
|---|---|
| ADR wyboru LLM (Ollama vs API) | OCR ML Kit, ML Kit Barcode |
| Endpoint na serwerze dla LLM | serwer: konta, synchronizacja, linki, wspólny status |
| klucz API i jego ochrona | formularz „Sprawdź dane” z ręczną poprawką |
| prompt, wymuszony schemat JSON | normalizacja nazw sieci i tabela `Store` |
| „porównanie 2 modeli” (dwa LLM-y) | zbiór testowy 30–50 zdjęć, metryki |

### 4.10 Ryzyka

| Ryzyko | Co robimy |
|---|---|
| za mało danych treningowych | syntetyczne bony, zbieranie od M3 |
| sieć nie bije regexu | to też wynik (do opisania w dokumentacji); formularz ręczny zostaje jako zapas |
| błędy OCR (O/0, l/1) | zniekształcenia w danych syntetycznych, walidacja w parserze |
| nowy układ bonu | douczanie; ocena na zbiorze testowym |
| rozmiar i czas modelu na telefonie | mały model znakowy; mierzymy czas na urządzeniu |

---

## 5. M3 – UX/UI

### 5.1 Wynik wymagany

Prototyp. W planie: user flow, makiety low-fi, prototyp klikalny w Figmie, design system, ekrany, testy użyteczności na 3–5 osobach. Na tej prezentacji pokazujemy zalążek: motyw, logo, 3 ekrany aplikacji i stronę WWW; reszta jest przed nami.

### 5.2 User flow do narysowania (Roch)

1. Dodanie bonu: skan -> „Sprawdź dane” -> zapis.
2. Użycie przy kasie: portfel -> bon -> kod -> oznaczenie jako wykorzystany.
3. Udostępnienie: bon -> link -> strona dla odbiorcy (bez logowania).

### 5.3 Motyw „obieg” (zastępuje wcześniejszy „etykieta”)

**Dlaczego zmiana.** Poprzedni wariant był „toporny”, a kolory zbyt stonowane: obrysy wszędzie, ramki w ramkach (obrysowana plakietka sieci w obrysowanej karcie), bardzo małe zaokrąglenia, zbyt dużo Lato Black, jedna ciemna zieleń na szarości.

**Zasady nowego motywu**

- Karty bez obrysów; głębia z miękkich cieni (np. `0 6px 20px rgba(12, 36, 25, .07)`).
- Brak zagnieżdżonych ramek.
- Promienie: karty 20 px, przyciski 16 px, plakietki i filtry w kształcie pigułki.
- Hojne odstępy.
- Lato Black tylko dla kwot i logo; nagłówki Lato Bold; reszta Regular.
- Kolor wraca w dużych płaszczyznach: gradient żywej zieleni na karcie sumy, kolorowe pigułki statusów.
- **Na żywej zieleni i słońcu tekst jest zawsze tuszem, nigdy białym.**

**Tokeny kolorów**

| Token | Jasny | Ciemny | Użycie |
|---|---|---|---|
| tło | `#F3F9F6` | `#0B1712` | tło ekranu |
| powierzchnia | `#FFFFFF` | `#14241C` | karty |
| tusz (tekst) | `#0C2419` | `#EFFAF4` | tekst główny |
| pomocniczy | `#587066` | `#9DB5A9` | podpisy |
| linia | `#E2ECE7` | `#1E3328` (propozycja) | separatory |
| zieleń żywa (wypełnienia) | `#16D67A` | `#2BE58C` | przyciski, gradient, FAB |
| turkus (koniec gradientu) | `#0FC7A0` | `#0FC7A0` | gradient |
| zieleń tekst | `#007A47` | `#2BE58C` | tekst „aktywny”, linki |
| mięta | `#DDF9EB` | `#123B29` | tło statusu „aktywny” |
| słońce (wypełnienie) | `#FFC22E` | `#FFCF5C` | akcent, „kończy się” |
| słońce tło / tekst | `#FFF3CF` / `#8A5A00` | `#FFCF5C` na tle (tło pigułki: propozycja `#3A2E0E`) | status „kończy się”, pole „sprawdź” |
| koral (wypełnienie) | `#FF5C5C` | `#FF8A80` | akcent błędu |
| koral tło / tekst | `#FFE6E4` / `#C4202B` | `#FF8A80` na tle (tło pigułki: propozycja `#3F1C1C`) | status „przeterminowany” |
| błękit (wypełnienie) | `#2E7BFF` | `#7AB0FF` | udostępnione, linki |
| błękit tło / tekst | `#E3EEFF` / `#1B5FD0` | `#7AB0FF` na tle (tło pigułki: propozycja `#14284A`) | pigułka „udostępnione” |

Wartości ciemnego trybu oznaczone „propozycja” (linia i tła pigułek) nie były w ustaleniach; są dobrane przez nas i wymagają sprawdzenia w Figmie.

**Kontrast (WCAG).** Przeliczyliśmy kontrast dla wszystkich par tekst/tło używanych w makietach i na slajdach. Wszystkie pary spełniają 4,5 : 1, więc **żaden token tekstu nie wymagał zmiany**.

| Para (tekst na tle) | Kontrast |
|---|---|
| tusz na tle / na powierzchni | 15,4 / 16,4 |
| pomocniczy na tle / powierzchni / mięcie | 5,0 / 5,4 / 4,8 |
| zieleń tekst na powierzchni / mięcie / tle | 5,4 / 4,9 / 5,1 |
| tusz na zieleni żywej / turkusie / słońcu | 8,5 / 7,6 / 10,2 |
| słońce tekst na tle słońca | 5,4 |
| koral tekst na tle korala | 4,9 |
| błękit tekst na tle błękitu | 5,0 |
| ciemny: tekst na tle / powierzchni | 17,1 / 15,1 |
| ciemny: pomocniczy na tle / powierzchni | 8,4 / 7,4 |
| ciemny: zieleń na tle / powierzchni / mięcie | 11,1 / 9,8 / 7,5 |
| ciemny: słońce / koral / błękit na tle | 12,5 / 8,0 / 8,3 |
| ciemny: tusz (`#0B1712`) na zieleni `#2BE58C` | 11,1 |
| biały na awatarach marek (Biedronka, Lidl, Kaufland, Żabka) | 4,9 / 7,7 / 4,9 / 4,8 |

Dwa wnioski praktyczne: (1) tusz na błękicie `#2E7BFF` ma tylko 4,2 : 1, więc błękit używamy jako tło tekstu tylko w jasnej odmianie (`#E3EEFF` z tekstem `#1B5FD0`), a pełny błękit jako grafikę; (2) ramka logo na jasnym tle miała 2,9 : 1 jako element graficzny (wymagane 3 : 1), więc jasny wariant dostał ciemniejszą zieleń `#009E5A` (3,3 : 1).

**Typografia:** Lato (Regular, Bold, Black), licencja SIL OFL (`fonts/OFL.txt`).

**Ikony:** Material Symbols Rounded (grubość 500, v0.48.2, Apache 2.0), kopia w `assets/ikony/`. W Compose: spakowane jako vector drawable albo `material-icons-extended`; **licencję artefaktu Compose trzeba sprawdzić przed wydaniem**, licencja zbioru źródłowego to Apache 2.0.

**Statusy:** aktywny = zieleń, kończy się = słońce, przeterminowany = koral, udostępnione = błękit. Zawsze **kolor + ikona + słowo** w miękkiej pigułce, nigdy sam kolor.

**Sieci sklepów:** małe okrągłe awatary z inicjałem w kolorze marki (Biedronka `#E30613`, Lidl `#0050AA`, Kaufland `#E10915`, Żabka `#00843D`), bez ramki. To odwraca wcześniejszą decyzję o neutralnych plakietkach.

**Komponenty:** karta sumy z gradientem i znakiem wodnym pętli, pigułki filtrów, wiersz bonu (awatar, nazwa, termin, kwota, pigułka statusu), dolna nawigacja z wypukłym okrągłym przyciskiem skanowania, pole formularza z cienkim paskiem pewności (niepewne: tło „słońce”), przycisk główny (gradient zieleni, tekst tuszem) i drugorzędny, przełącznik kod kreskowy / QR.

### 5.4 Logo

Ustawowy znak kaucji (załącznik do ustawy z 13.06.2013 o gospodarce opakowaniami, Dz.U. 2024 poz. 927; ilustracja na gov.pl: https://www.gov.pl/web/klimat/system-kaucyjny-oznakowanie) to jednokolorowa prostokątna ramka przerwana u góry i u dołu, dwie strzałki tworzące pętlę zgodnie z ruchem wskazówek zegara (górna w prawo, dolna w lewo) i dwa wyśrodkowane wiersze Lato Bold: „KAUCJA” oraz kwota.

Nasze logo to **inspiracja, nie kopia**:

| Cecha | Znak ustawowy | Logo Kaucjusz |
|---|---|---|
| Ramka | ostre rogi, grube linie, przerwy u góry i u dołu | **zaokrąglone rogi**, linie cieńsze o ok. 20%, te same przerwy |
| Strzałki | pętla zgodna z ruchem wskazówek zegara | ta sama pętla |
| Napis | „KAUCJA” + kwota, dwa wiersze | jeden wiersz „Kaucjusz” (Lato Black, małe i duże litery), **bez kwoty** |
| Kolory | monochromatyczny | jasne tło: ramka `#009E5A`, napis `#0C2419`; ciemne tło: ramka `#16D67A`, napis biały |

Warianty: poziome jasne (`logo.svg`), poziome ciemne (`logo_ciemne.svg`), kwadratowa **ikona aplikacji** (`ikona.svg`: kafel żywej zieleni, pętla i litera „K” tuszem) oraz sama pętla jako znak wodny (`petla.svg`). Źródło: `assets/logo_src.typ`.

### 5.4a Animacja ładowania

Strzałki logo krążą po ramce zgodnie z ruchem wskazówek zegara, a napis „Kaucjusz” stoi w miejscu. Cała animacja opiera się na jednej sztuczce: logo jest symetryczne środkowo (górny początek paska odpowiada dolnemu końcowi), więc przesunięcie obu strzałek o **pół obwodu** ramki daje obraz identyczny z wyjściowym. Pół okrążenia kończy się zatem dokładnie na logo i pętla jest bez szwu.

Trzy fazy:

| Faza | Czas | Co się dzieje |
|---|---|---|
| Wejście | 650 ms, ease-out | strzałki rosną od ogona, groty wędrują przed nimi na miejsce; napis pojawia się i unosi lekko, z opóźnieniem 250 ms |
| Pętla | 1100 ms ruchu + 180 ms pauzy na logo, w kółko | pół okrążenia, krzywa cubic-bezier(.65, 0, .35, 1); napis nieruchomy |
| Wyjście | puls 200 ms + zanik 250 ms | puls skali 1 → 1,04 → 1, potem zanik i wywołanie `onFinished` |

Zasady:
- **Nie opóźnia aplikacji.** Wyjście zaczyna się, gdy dane są gotowe, ale dopiero po lądowaniu bieżącego ruchu (nigdy w środku). Nie ma wymuszonych dodatkowych okrążeń; jeśli dane są gotowe w trakcie wejścia, wyjście następuje zaraz po nim.
- **Ograniczony ruch** (`prefers-reduced-motion` w HTML, skala animacji 0 w Androidzie): nieruchome logo, proste pojawienie i zanik, bez pętli.
- Kolory z tokenów logo: jasny tło `#F3F9F6`, ramka `#009E5A`, napis `#0C2419`; ciemny tło `#0B1712`, ramka `#16D67A`, napis biały.

Pliki: `animacja/animacja_ladowania.html` (działająca makieta; parametry `?t=<ms>` i `?stan=spoczynek` dają stałą klatkę do testów) oraz `animacja/KaucjuszLoader.kt` (Compose: `Canvas`, `PathMeasure`, `Animatable`). **Kodu Compose nie kompilowaliśmy**, bo nie ma jeszcze projektu Android; wzorzec ruchu sprawdziliśmy w HTML, a Kotlin trzeba będzie zbudować i dopracować po założeniu projektu. Napis do HTML pochodzi z `assets/napis.svg` (nowy wariant `napis` w `logo_src.typ`).

### 5.5 Co jest inaczej niż w wersji „etykieta” i starych makietach

| Było (stare makiety / „etykieta”) | Jest („obieg”) |
|---|---|
| obrysy kart (1 px / 1,5 pt tuszu) | brak obrysów, miękkie cienie |
| plakietka sieci z obrysem w obrysowanej karcie | okrągły awatar z inicjałem w kolorze marki |
| promienie 4–6 px | karty 20 px, przyciski 16 px, pigułki |
| Lato Black prawie wszędzie | Black tylko kwoty i logo, nagłówki Bold |
| jedna ciemna zieleń na szarym tle | żywa zieleń z turkusowym gradientem, słońce, koral, błękit |
| biała karta sumy z obrysem | karta sumy z gradientem i znakiem wodnym |
| przełącznik „przesuń” z obrysem | duży przycisk z gradientem |
| pole „sprawdź” z bursztynowym obrysem | pole na tle „słońce” i cienki pasek pewności |
| stary żółty/fioletowy motyw, emoji | usunięte; ikony Material Symbols Rounded |

### 5.6 Makiety aplikacji (`ekrany/`)

| Plik | Co pokazuje |
|---|---|
| `01_portfel.html` | karta sumy 97,50 zł (aktywne 23,50 zł, wykorzystane 63,50 zł, przeterminowane 10,50 zł), pigułki filtrów, wiersze bonów ze statusami, dolna nawigacja ze skanerem w środku |
| `02_bon.html` | bon Lidl 2,50 zł: kolorowy nagłówek w odcieniu marki, duży biały obszar kodu z przełącznikiem kod kreskowy/QR, szczegóły, przycisk „Oznacz jako wykorzystany” |
| `03_sprawdz_dane.html` | po skanowaniu: sieć, kwota, data wydania, ważny do; przy każdym polu cienki pasek pewności; pole „Kwota” na tle „słońce” z pigułką „sprawdź”; przycisk „Zapisz bon” |

Dane pochodzą ze starych makiet (Biedronka 6,00 zł, Lidl 2,50 zł, Kaufland 4,00 zł, Żabka 1,50 zł). Daty na makiecie portfela zakładają „dziś” w okolicy 03.10.2026. Kody kreskowe i QR są poglądowe.

### 5.7 Uwaga prawna

Znak kaucji jest określony ustawą, a licencja grafiki na gov.pl nie jest wskazana. Dlatego:
- plik `assets/znak_kaucja_referencja.png` służy wyłącznie do porównania na slajdzie, z podanym źródłem, i nie jest częścią aplikacji;
- nasze logo ma się wyraźnie różnić od znaku ustawowego (zaokrąglona ramka, napis „Kaucjusz”, brak kwoty, inne kolory), żeby nie dało się go z nim pomylić;
- przed publicznym wydaniem warto rozstrzygnąć to z prowadzącym (sekcja 8).

---

## 6. Strona udostępnionego bonu (makieta)

### 6.1 Co to jest

Strona, którą otwiera osoba, która dostała link do bonu. **Bez logowania i bez instalacji**: pokazuje kod kreskowy/QR do zeskanowania przy kasie. Makieta to jeden plik `ekrany/web_udostepniony.html` (HTML + CSS + JavaScript bez bibliotek, kody z `codes.js`). **To tylko makieta: nic nie łączy się z serwerem**, adres `kaucjusz.app/s/K7f2-qX9` i token są poglądowe.

### 6.2 Co działa w demo

- przełącznik kod kreskowy / kod QR (kody generuje przeglądarka),
- poprzedni / następny bon w grupie albo wybór z listy,
- „Oznacz jako wykorzystany” z krokiem potwierdzenia; po potwierdzeniu status zmienia się lokalnie na „wykorzystany”, kod jest zasłonięty, a suma „do wykorzystania” maleje (stan tylko w pamięci strony, po odświeżeniu wraca),
- dwa układy: telefon (kod na pierwszym planie) i komputer (≥ 900 px: po lewej karta z kodem, po prawej nadawca, lista bonów i zaproszenie do aplikacji; w nagłówku logo).

### 6.3 Treść (z poprzedniej makiety widoku udostępnionego)

Od: Ania K. · bon grupowy, 3 bony, 7,50 zł (Biedronka: 6,00 zł, 1,00 zł, 0,50 zł) · „bez logowania” · „Link ważny do 19.10.2026” · status „aktywny, zsynchronizowany” · zaproszenie „Chcesz przechowywać własne bony? Pobierz aplikację Kaucjusz”.

### 6.4 Stany strony

| Stan | Jak wywołać | Co widać |
|---|---|---|
| normalny | `web_udostepniony.html` | kod, lista bonów, nadawca |
| link wygasł lub unieważniony | `web_udostepniony.html?stan=wygasl` | „Link wygasł” i zaproszenie do aplikacji; brak kodów |
| ramki do zrzutów | `?rama=telefon`, `?rama=komputer` | pasek adresu przeglądarki; tylko do renderowania PNG |

### 6.5 Przepływ danych

```
Przeglądarka odbiorcy --(token z adresu)--> serwer: czy link ważny? które bony? jaki status?
                      <--(dane bonów, status)--
Przeglądarka: generuje kody, przełącza bony
Oznaczenie "wykorzystany" --> serwer: pierwsze oznaczenie wygrywa --> status dla wszystkich
```

Strona jest statyczna (bez renderowania na serwerze), a dane pobiera po tokenie. Ważność i unieważnienie egzekwuje wyłącznie serwer.

### 6.6 Bezpieczeństwo

- Token ma być **długą losową wartością**; krótki token z makiety jest tylko ilustracją.
- Strona: `noindex`, brak nagłówka referrer, ograniczanie liczby zapytań (rate limit).
- Pokazujemy tylko dane potrzebne do użycia bonu.
- **Każdy, kto ma link, może użyć bonu. Tak to jest zaprojektowane**: udostępnienie linkiem działa jak przekazanie papierowego bonu. Ryzyko ograniczają tylko ważność linku i możliwość jego unieważnienia; reguła „pierwsze oznaczenie wygrywa” jedynie informuje drugą osobę, bo użycie bonu w kasie rozstrzyga system sklepu.

### 6.7 Jak otworzyć

Plik `ekrany/web_udostepniony.html` otwieramy w przeglądarce (dwuklik). Zrzuty: `ekrany/png/04_web_telefon.png`, `05_web_komputer.png`, `06_web_telefon_wygasl.png`.

---

## 7. Co trzeba zaktualizować w dokumentach (jeszcze nie zrobione)

| Dokument | Zmiana |
|---|---|
| `README.md` | status (M2/M3 w toku); „Planowane funkcje”: zamiast „OCR + LLM” opis własnej sieci na urządzeniu; nowa zasada „najpierw klient” i rola serwera ograniczona do czterech zadań; stos technologiczny: usunąć „LLM wywoływany przez serwer”, dodać LiteRT i bibliotekę ikon; backend po decyzji ADR-002; funkcja „strona udostępnionego bonu”; struktura repozytorium: dodać `prezentacja2/` |
| `plan_projektu.md` | M2: ADR o LLM zastąpić ADR-003, dodać ADR-001/002/004/005 z numerami; M3: design system = motyw „obieg”, makieta strony udostępnionego bonu; M5: serwer ograniczony do czterech zadań, strona statyczna; M6: usunąć „LLM -> JSON” i „endpoint na serwerze”, dodać trening sieci, dane syntetyczne i „porównanie: regex vs sieć”; tabela wymagań (AI/ML) i uzasadnienie AI; rola Eryka (trening i eksport modelu zamiast „parsowania LLM-em”); „Po MVP” w M1; „Pomysły poza zakresem” (asystent LLM, przypomnienia LLM zostają luźnymi pomysłami) |
| `koncept.md` | opis funkcji AI, zasada „najpierw klient”, logo i wygląd (sprawdzić treść przed edycją) |
| `prezentacja1/`, `prezentacja_wstepna/` | bez zmian: dokumentują stan z M0–M1 |

---

## 8. Pytania otwarte

1. **Termin M2** (i M3): do ustalenia według harmonogramu zajęć; dotąd nie wpisujemy dat.
2. **Zgoda prowadzącego** na zmianę AI (własna sieć zamiast LLM) i na odczytanie „2, ewentualnie 3” tak, jak w sekcji 2.
3. **Backend** (Kajtek): potwierdzić zalecenie usługi zarządzanej, sprawdzić limity darmowego planu i wstrzymywanie nieaktywnych projektów; **własny kod na serwerze czy gotowe funkcje usługi** (reguły dostępu, funkcje brzegowe).
4. **Domena:** czy `kaucjusz.app` jest dostępna; do tego czasu adres jest tylko poglądowy.
5. **Licencja znaku:** czy grafika znaku kaucji z gov.pl może być pokazana na slajdzie (obecnie: tylko jako odnośnik porównawczy ze źródłem) i czy nasze logo jest wystarczająco odległe od znaku ustawowego.
6. **Licencja ikon w Compose:** sprawdzić licencję użytego artefaktu przed wydaniem (źródło ikon: Apache 2.0).
7. **Progi akceptacji sieci:** Eryk ustala po zrobieniu bazy (regex).
8. **Dane treningowe:** skąd zdjęcia bonów i kto etykietuje (propozycja: zbierać od M3).
9. **Hosting strony statycznej** (np. Cloudflare Pages lub podobny) i sposób egzekwowania limitu zapytań.

---

## 9. Plan prezentacji i budowanie

### 9.1 Slajdy (7) i kto mówi

| # | Slajd | Treść w jednym zdaniu | Mówi |
|---|---|---|---|
| 1 | Tytułowy | logo, zespół, prowadzący, oś M0–M8 (M0–M1 gotowe, M2 aktualny, M3 dodatkowo), makieta portfela | Roch |
| 2 | M2 Architektura: „najpierw klient” | duży obszar telefonu (warstwy MVVM + ML), przeglądarka, serwer z czterema obowiązkami, zasada w jednym zdaniu | Kajtek |
| 3 | M2 Decyzje i plan | pięć ADR-ów (propozycja), pięć encji, zadania na osoby | Kajtek |
| 4 | Zmiana AI | przepływ z siecią własną, przed/po, dane i koszty | Eryk |
| 5 | M3 Nowy motyw „obieg” | znak ustawowy -> logo Kaucjusz, paleta ze słońcem, koralem i błękitem, Lato, ikony, awatary sieci, statusy | Roch |
| 6 | M3 Ekrany aplikacji | trzy makiety, Figma i testy 3–5 osób | Roch |
| 7 | M3 Strona udostępnionego bonu | zrzuty na komputerze i telefonie, trzy punkty, „Dalej: M4 – MVP” | Kajtek |

Na tytułowym slajdzie nie ma daty.

### 9.2 Budowanie (z katalogu `Prezentacje/prezentacja2/`)

```bash
# prezentacja (PDF, 7 stron)
typst compile --root .. --font-path fonts prezentacja.typ prezentacja.pdf

# makiety HTML -> PNG (Chrome lub Edge, headless); renderuje też stronę WWW
bash ekrany/render.sh

# logo (SVG z konturami liter)
typst compile --font-path fonts --input variant=jasne  assets/logo_src.typ assets/logo.svg        --format svg
typst compile --font-path fonts --input variant=ciemne assets/logo_src.typ assets/logo_ciemne.svg --format svg
typst compile --font-path fonts --input variant=ikona  assets/logo_src.typ assets/ikona.svg       --format svg
typst compile --font-path fonts --input variant=petla  assets/logo_src.typ assets/petla.svg       --format svg
typst compile --font-path fonts --input variant=napis  assets/logo_src.typ assets/napis.svg       --format svg
```

Potrzebny jest Typst (testowano 0.15.1). `render.sh` szuka Chrome, a gdy go nie ma, Edge; przeglądarkę można wskazać zmienną `CHROME`.

### 9.3 Mapa katalogu `prezentacja2/`

| Ścieżka | Co to |
|---|---|
| `wyjasnienie_M2_M3.md` | ten dokument |
| `milestones2_3.md` | oryginalna notatka z decyzjami (nie zmieniana) |
| `prezentacja.typ`, `slajd1.typ` … `slajd7.typ` | źródło prezentacji |
| `theme.typ` | motyw slajdów (tokeny, karta, tag, status, awatar, `ikona()`, węzły diagramów) |
| `prezentacja.pdf` | skompilowana prezentacja |
| `fonts/` | Lato Regular/Bold/Black + licencja OFL |
| `assets/logo_src.typ` | źródło logo (parametry) |
| `assets/logo.svg`, `logo_ciemne.svg`, `ikona.svg`, `petla.svg` | logo jasne, ciemne, ikona aplikacji, znak wodny |
| `assets/napis.svg` | sam napis „Kaucjusz” (kontury, pole 128 × 60 jak logo); używany w animacji |
| `assets/ikony/` | ikony Material Symbols Rounded (SVG) + licencja Apache 2.0 |
| `assets/znak_kaucja_referencja.png` | wycinek znaku ustawowego, tylko do porównania na slajdzie |
| `ekrany/` | makiety HTML (`01_portfel`, `02_bon`, `03_sprawdz_dane`, `web_udostepniony`), `style.css`, `codes.js`, `render.sh` |
| `ekrany/png/` | wyrenderowane makiety: `01`–`03` (aplikacja), `04_web_telefon`, `05_web_komputer`, `06_web_telefon_wygasl` |
| `animacja/animacja_ladowania.html` | makieta animacji ładowania (jeden plik, bez bibliotek; przyciski, `?t=`, `?stan=spoczynek`) |
| `animacja/KaucjuszLoader.kt` | ten sam loader jako composable (Compose); niekompilowany |
