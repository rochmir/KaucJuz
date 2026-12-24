# KaucJuż – kontrakt API (v1)

Serwer: `KaucJuz_web_server` (Node 22, bez zależności npm, baza `node:sqlite` w `/data/kaucjuz.db`).
Adres produkcyjny: `https://kaucjuz.pl`. Wszystkie ścieżki poniżej zaczynają się od `/api/v1`.

## Zasady ogólne

- Treść żądań i odpowiedzi: JSON, UTF-8. Maksymalny rozmiar treści żądania: 64 kB.
- Sukces: kod 2xx i obiekt z `"ok": true`. Błąd: kod 4xx/5xx i `{"ok": false, "kod": "<KOD>", "blad": "<opis po polsku>"}`.
- Kody błędów: `NIEPOPRAWNE_DANE` (400; także 405 dla niedozwolonej metody i 413 dla zbyt dużej treści), `BRAK_AUTORYZACJI` (401), `KONTO_ZABLOKOWANE` (403), `NIE_ZNALEZIONO` (404), `EMAIL_ZAJETY` (409), `ZLE_DANE_LOGOWANIA` (401), `ZA_DUZO_PROB` (429), `LINK_NIEAKTYWNY` (410), `BLAD_SERWERA` (500), `ZA_MLODY` (400, wiek poniżej 13 lat), `JUZ_W_GRUPIE` (409), `GRUPA_PELNA` (409), `JUZ_DODANY` (409), `BRAK_UPRAWNIEN` (403, wymagany administrator grupy).
- Autoryzacja aplikacji: nagłówek `Authorization: Bearer <token>`. Token to 32 losowe bajty (base64url); serwer trzyma tylko jego SHA-256. Sesja wygasa po 180 dniach bez użycia.
- Czas: milisekundy od epoki (liczba całkowita, UTC). Daty kalendarzowe: tekst `RRRR-MM-DD`.
- Kwoty: liczba całkowita w groszach (`kwotaGr`), 1–50000.
- Identyfikatory bonów i udostępnień: UUID v4 (bon – generowany przez klienta, małe litery).

## Minimum danych jawnych

| Dane | Jak są trzymane |
|---|---|
| imię, nazwisko, data urodzenia, nazwa grupy | AES-256-GCM |
| płeć, rok urodzenia | jawnie (statystyki) |
| e-mail | AES-256-GCM (klucz serwera) + HMAC-SHA256 do wyszukiwania; admin widzi tylko maskę `r***@gmail.com` |
| hasło | scrypt (N=16384, r=8, p=1, sól 16 B, klucz 32 B) |
| token sesji | tylko SHA-256 |
| kod bonu, typ kodu, adres placówki | AES-256-GCM |
| token linku | SHA-256 do wyszukiwania + AES-256-GCM (żeby właściciel mógł odczytać link ponownie) |
| sieć, kwota, termin, status, daty | jawnie (potrzebne do statystyk) |
| liczby opakowań (puszki, butelki, bez podziału), znacznik `tylkoPlacowka` | jawnie (statystyki opakowań) |
| adres IP | tylko w pamięci, do limitów; nigdy na dysk ani do logów |

Klucz: zmienna `KLUCZ_DANYCH` (64 znaki hex). Gdy jej brak, serwer generuje klucz do `/data/klucz_danych.hex` (prawa 600) i wypisuje ostrzeżenie. Podklucze (szyfrowanie, HMAC) powstają przez HKDF-SHA256.

## Konta

### `POST /auth/rejestracja`
Żądanie: `{"email": "a@b.pl", "haslo": "min. 8 znaków", "imie": "Anna", "nazwisko": "Kowalska", "plec": "K", "dataUrodzenia": "1990-05-20"}`. E-mail jest przycinany i zamieniany na małe litery; maks. 254 znaki. Hasło: 8–200 znaków. Profil jest obowiązkowy: `imie` i `nazwisko` 1–50 znaków po przycięciu; `plec` ∈ `K`, `M`, `I` (inna), `N` (nie podaję); `dataUrodzenia` `RRRR-MM-DD`, wiek 13–120 lat (liczony na dzień żądania, UTC).
Odpowiedź 201: `{"ok": true, "token": "...", "uzytkownik": {...}}` (obiekt `uzytkownik` – niżej).
Błędy: `NIEPOPRAWNE_DANE` (także brak/zły profil lub wiek > 120), `ZA_MLODY` (400, wiek < 13), `EMAIL_ZAJETY`, `ZA_DUZO_PROB` (10 rejestracji na godzinę z jednego IP).

### `POST /auth/logowanie`
Żądanie jak wyżej. Odpowiedź 200 jak przy rejestracji.
Błędy: `ZLE_DANE_LOGOWANIA` (ten sam komunikat dla złego e-maila i złego hasła, stały czas odpowiedzi), `KONTO_ZABLOKOWANE`, `ZA_DUZO_PROB` (20 prób na godzinę z jednego IP).

### `POST /auth/wylogowanie` (wymaga tokenu)
Usuwa bieżącą sesję. Odpowiedź: `{"ok": true}`.

### Obiekt `uzytkownik`
```json
{"id": "uuid", "email": "a@b.pl", "utworzono": 1760000000000,
 "profil": {"imie": "Anna", "nazwisko": "Kowalska", "plec": "K", "dataUrodzenia": "1990-05-20"},
 "grupaId": "uuid"}
```
`profil` jest `null` dla kont założonych przed wprowadzeniem profilu (klient musi poprosić o uzupełnienie przez `PUT /ja/profil`). `grupaId` jest `null`, gdy użytkownik nie należy do grupy.

### `GET /ja` (wymaga tokenu)
Odpowiedź: `{"ok": true, "uzytkownik": {...}}`.

### `PUT /ja/profil` (wymaga tokenu)
Żądanie: pola profilu jak przy rejestracji (`imie`, `nazwisko`, `plec`, `dataUrodzenia`; wszystkie wymagane, te same reguły, w tym `ZA_MLODY`). Odpowiedź: `{"ok": true, "uzytkownik": {...}}`.

### `DELETE /ja` (wymaga tokenu)
Żądanie: `{"haslo": "..."}`. Trwale usuwa konto, bony, udostępnienia i sesje; opuszcza też grupę (jak `POST /grupa/opusc`). Odpowiedź: `{"ok": true}`.

## Sieci sklepów

### `GET /sieci` (publiczne)
Odpowiedź: `{"ok": true, "wersja": 3, "sieci": [{"id": "biedronka", "nazwa": "Biedronka", "litera": "B", "kolor": "#E30613", "tylkoPlacowka": false, "aktywna": true}]}`.
`tylkoPlacowka: true` oznacza, że bon jest honorowany tylko w placówce, w której go wydano; aplikacja pyta wtedy o adres. `wersja` rośnie przy każdej zmianie słownika. Nieaktywnych sieci nie proponuje się przy dodawaniu, ale zostają w odpowiedzi, by stare bony miały nazwę.
Sieci startowe: Biedronka, Lidl, Kaufland, Żabka, Auchan, Carrefour, Dino, Netto, Aldi, Stokrotka, Inna (`inna`, `tylkoPlacowka: true`).

## Bony (synchronizacja)

Obiekt bonu:

```json
{
  "id": "uuid",
  "siec": "biedronka",
  "kwotaGr": 600,
  "termin": "2026-12-31",
  "dataWydania": "2026-11-01",
  "kod": "5901234123457",
  "typKodu": "EAN_13",
  "adres": "ul. Przykładowa 1, Wrocław",
  "puszki": 2,
  "butelki": 1,
  "opakowaniaInne": null,
  "tylkoPlacowka": false,
  "uzyty": false,
  "uzytyKiedy": null,
  "usuniety": false,
  "zmieniono": 1760000000000,
  "wersja": 12
}
```

- `dataWydania`, `kod`, `typKodu`, `adres`, `uzytyKiedy` mogą być `null`. `kod`: maks. 512 znaków. `adres`: maks. 200 znaków.
- `puszki`, `butelki`, `opakowaniaInne` (opakowania bez podziału na rodzaj) – trzy rozłączne liczniki, każdy to liczba całkowita 0–1000 albo `null` (`0` to nie to samo co `null`); sumy nie zapisujemy. `tylkoPlacowka` – `true`, `false` albo `null`; `null` znaczy „jak w ustawieniu sieci” (patrz `GET /sieci`). W `POST /bony/sync` brak klucza = bez zmiany wartości, jawny `null` = wyczyść. Odpowiedzi `GET /bony` i `POST /bony/sync` zwracają wartości surowe, także `null`. Stara aplikacja (0.6.0) tych pól nie wysyła.
- `rodzinny` (boolean, domyślnie `false`) – bon widoczny dla pozostałych członków grupy właściciela. Zmienia go tylko właściciel (traktowany jak pole treści: wygrywa nowsze `zmieniono`); brak pola w żądaniu = bez zmiany.
- Tylko w odpowiedziach: `wlasciciel` (`{"id": "uuid", "imie": "Anna K."}` – imię i pierwsza litera nazwiska z kropką; dla kont bez profilu „Użytkownik”) oraz `zrodloId` (`uuid` albo `null` – id bonu oryginalnego dla kopii powiązanej, patrz `POST /udostepnienia/dodaj`).
- `typKodu`: `EAN_13`, `EAN_8`, `CODE_128`, `CODE_39`, `ITF`, `QR_CODE`, `DATA_MATRIX`, `PDF_417` albo `null`.
- `zmieniono` – czas ostatniej zmiany na kliencie. `wersja` – nadawana przez serwer z jednego **globalnego** licznika (`ustawienia.wersja_globalna`) przy każdym zapisie bonu (sync, link, kopia powiązana, oznaczenie przez członka grupy, propagacja „wykorzystany”, zmiany członkostwa); służy jako kursor `od` także dla bonów innych członków grupy. Stare kursory klientów pozostają poprawne (licznik zainicjowano wartością `MAX(wersja)`).

### `GET /bony?od=<wersja>` (wymaga tokenu)
Zwraca (posortowane rosnąco po `wersja`, `wersja > od`, domyślnie `od=0`):
1. własne bony, także usunięte (`usuniety: true`, pola zaszyfrowane wtedy `null`),
2. bony `rodzinny: true` (nieusunięte) pozostałych członków mojej grupy (z `wlasciciel`),
3. stuby `{"id": "uuid", "usuniety": true, "wersja": 15}` dla cudzych bonów, które przestały być widoczne (właściciel zmienił na osobisty, usunął, opuścił grupę / został z niej usunięty albo skasował konto). Klient usuwa lokalnie bon o tym id. Stubów nie ma przy `od=0`.

Widoczność: bon innego użytkownika jest widoczny tylko, gdy należy do tej samej grupy ORAZ `rodzinny=1` ORAZ nie jest usunięty. Gdy właściciel dołącza do grupy, jego bony rodzinne dostają nową wersję, więc pozostali członkowie je pobiorą przy następnym `GET`.
Odpowiedź: `{"ok": true, "bony": [...], "wersja": 12, "grupaId": "uuid" | null}` (`wersja` – aktualna wartość licznika globalnego; używać jako następnego `od`). Gdy `grupaId` różni się od zapamiętanego przez klienta, klient usuwa lokalnie wszystkie bony niebędące jego własnymi i robi pełne pobranie od `od=0`.

### `POST /bony/sync` (wymaga tokenu)
Żądanie: `{"bony": [<obiekt bonu bez pola wersja>, ...]}` (maks. 200 naraz).
Reguły scalania dla każdego bonu:
1. Nieznany `id` – wstawienie.
2. Znany `id` bonu innego konta – pominięcie (odpowiedź w `odrzucone`). Wyjątek: bon `rodzinny` (nieusunięty) właściciela z tej samej grupy – uwzględniane jest wyłącznie `uzyty: true` (+ `uzytyKiedy`), pozostałe pola są ignorowane, bon nie trafia do `odrzucone`, a w odpowiedzi wraca jego aktualny stan. Członek grupy nie może go usunąć, edytować ani przywrócić.
3. Pola treści (sieć, kwota, termin, data wydania, kod, typ, adres, puszki, butelki, opakowaniaInne, tylkoPlacowka): wygrywa nowsze `zmieniono`. Brak klucza w żądaniu = bez zmiany.
4. `usuniety: true` jest ostateczne.
5. `uzyty`: pierwsze oznaczenie wygrywa. Jeśli serwer ma `uzyty: true`, przesłane `uzyty: false` jest ignorowane, chyba że bon ma też pole `"przywroc": true` (świadome „Przywróć jako niewykorzystany” przez właściciela) i `zmieniono` późniejsze niż `uzytyKiedy` na serwerze. Pole `przywroc` jest opcjonalne, domyślnie `false`, i nie jest zapisywane ani zwracane; klient wysyła je tylko w pierwszej synchronizacji po przywróceniu.
   Propagacja „wykorzystany”: gdy bon staje się `uzyty` (sync, link `/pub/u/.../uzyj`, członek grupy), wszystkie nieusunięte bony z jego „rodziny kopii” (oryginał, czyli `zrodloId = null`, oraz wszystkie kopie z `zrodloId` = oryginał) dostają `uzyty = true`, ten sam `uzytyKiedy` i nową wersję. „Przywróć” działa tylko na bonie właściciela i nie propaguje się.
6. `zmieniono` i `uzytyKiedy` muszą być bezpiecznymi liczbami całkowitymi > 0 i nie większymi niż czas serwera + 24 h (inaczej `NIEPOPRAWNE_DANE`). Oznaczenie przez link nie zmienia `zmieniono` bonu (tylko `uzyty`, `uzytyKiedy` i `wersja`).
Odpowiedź: `{"ok": true, "bony": [<aktualny stan każdego przesłanego bonu>], "odrzucone": ["uuid"], "wersja": 14, "grupaId": "uuid" | null}`.
Limit: 500 nieusuniętych bonów na konto oraz 5000 wszystkich wierszy (z usuniętymi) na konto (`NIEPOPRAWNE_DANE` po przekroczeniu).

## Udostępnianie

Obiekt udostępnienia: `{"id": "uuid", "url": "https://kaucjuz.pl/u/<token>", "bony": ["uuid", ...], "utworzono": 1760000000000, "wygasa": 1760600000000, "uniewazniono": false}`.

### `POST /udostepnienia` (wymaga tokenu)
Żądanie: `{"bony": ["uuid", ...], "dni": 7}` (1–20 bonów własnych, nieusuniętych; `dni` z zakresu 1–30).
Odpowiedź 201: `{"ok": true, "udostepnienie": {...}}`. Token: 24 losowe bajty base64url.
Adres bazowy linku: zmienna `ADRES_PUBLICZNY` (domyślnie `https://kaucjuz.pl`).

### `POST /udostepnienia/dodaj` (wymaga tokenu)
Kopia powiązana: odbiorca linku dodaje bon do własnego konta.
Żądanie: `{"token": "<token linku>", "bonId": "uuid bonu z linku", "id": "uuid nowego bonu (generuje klient)", "rodzinny": false}`.
Serwer tworzy bon użytkownika z danymi oryginału (sieć, kwota, termin, data wydania, kod, typ kodu, adres, puszki, butelki, opakowaniaInne, tylkoPlacowka), `zrodloId` = oryginał (jeśli `bonId` sam jest kopią – jego oryginał), `uzyty` jak oryginał, `rodzinny` z żądania (domyślnie `false`). Status „wykorzystany” jest potem wspólny z oryginałem, linkiem webowym i wszystkimi kopiami.
Odpowiedź 201: `{"ok": true, "bon": {<obiekt bonu>}}`. Błędy: 410 `LINK_NIEAKTYWNY` (link nieznany, wygasły, unieważniony), 404 `NIE_ZNALEZIONO` (bon nie należy do linku albo jest usunięty), 409 `JUZ_DODANY` (użytkownik ma już nieusunięty bon z tej rodziny kopii, także gdy jest właścicielem oryginału), 400 `NIEPOPRAWNE_DANE` (m.in. `id` już istnieje, limity konta jak przy sync: 500 / 5000), 429 `ZA_DUZO_PROB` (60 na godzinę z IP).

### `GET /udostepnienia` (wymaga tokenu)
Odpowiedź: `{"ok": true, "udostepnienia": [...]}` – aktywne oraz wygasłe/unieważnione z ostatnich 30 dni.

### `DELETE /udostepnienia/:id` (wymaga tokenu)
Unieważnia link. Odpowiedź: `{"ok": true}`.

### `GET /pub/u/:token` (publiczne, limit 120 żądań na minutę z IP)
Odpowiedź 200:

```json
{
  "ok": true,
  "wygasa": 1760600000000,
  "bony": [
    {"id": "uuid", "siec": {"id": "biedronka", "nazwa": "Biedronka", "litera": "B", "kolor": "#E30613"},
     "kwotaGr": 600, "termin": "2026-12-31", "kod": "590...", "typKodu": "EAN_13", "adres": null,
     "tylkoPlacowka": false,
     "uzyty": false, "uzytyKiedy": null}
  ]
}
```

`tylkoPlacowka` to bool = wartość bonu, a gdy ta jest `null` – ustawienie sieci (`COALESCE`, brak = `false`). Liczby puszek i butelek ta odpowiedź nie zawiera.
Bony usunięte przez właściciela znikają z odpowiedzi. Link nieznany, wygasły lub unieważniony: 410 `LINK_NIEAKTYWNY` (bez rozróżniania przyczyn).

### `POST /pub/u/:token/bony/:id/uzyj` (publiczne, limit 30 na minutę z IP)
Oznacza bon jako wykorzystany (pierwsze oznaczenie wygrywa; cofnąć może tylko właściciel w aplikacji).
Odpowiedź: `{"ok": true, "uzyty": true, "uzytyKiedy": 1760000000000, "juzByl": false}`.

Strony pomocnicze: `GET /dodaj/<token>/<bonId>` oraz `GET /g/<KOD>` zwracają statyczny `public/otworz.html` (otwarcie w przeglądarce, gdy aplikacja nie przechwyciła linku). `GET /.well-known/assetlinks.json` – Digital Asset Links (`delegate_permission/common.handle_all_urls`, pakiet `pl.kaucjuz.app`) z odciskami SHA-256 certyfikatu ze zmiennej `ANDROID_CERT_SHA256` (lista po przecinku; format `AA:BB:...`, akceptowany też sam hex); przy pustej zmiennej odpowiedź to `[]`.

Strona odbiorcy: `GET /u/<token>` zwraca statyczny `public/u.html`; strona pobiera dane z `/pub/u/:token` i odświeża je co 5 s (oraz przy powrocie na kartę). Aplikacja odświeża status przez `GET /bony?od=` przy starcie, powrocie na pierwszy plan i co 10 s na ekranie bonu, który jest udostępniony.

## Grupy rodzinne

Zasady: każdy użytkownik jest w maks. 1 grupie, grupa ma maks. 8 osób. Twórca jest administratorem (zaprasza, usuwa członków, przekazuje rolę). Gdy admin wychodzi, rola przechodzi na najdłużej będącego członka; gdy wychodzi ostatni, grupa jest usuwana. Nazwa grupy jest szyfrowana w bazie. Członkowie widzą bony `rodzinny` pozostałych (patrz `GET /bony`); oznaczyć taki bon jako wykorzystany może każdy członek, usunąć/przywrócić/edytować – tylko właściciel.

Obiekt grupy: `{"id": "uuid", "nazwa": "Rodzina", "adminId": "uuid", "utworzono": 1760000000000, "czlonkowie": [{"id": "uuid", "imie": "Anna", "nazwisko": "Kowalska", "admin": true, "dolaczyl": 1760000000000}], "zaproszenie": {"kod": "K7M2PX", "url": "https://kaucjuz.pl/g/K7M2PX", "wygasa": 1760600000000} | null}`. `zaproszenie` widzi tylko admin (i tylko aktywne). Kod: 6 znaków z alfabetu `ABCDEFGHJKMNPQRSTUVWXYZ23456789`, ważny 7 dni, wielokrotnego użytku do limitu osób; wielkość liter przy wpisywaniu nie ma znaczenia.

| Metoda i ścieżka | Działanie |
|---|---|
| `GET /grupa` | `{"ok": true, "grupa": {...}}` albo `"grupa": null` |
| `POST /grupa` `{"nazwa"}` | zakłada grupę (nazwa 1–40 znaków), użytkownik zostaje adminem; 201 `{"ok": true, "grupa": {...}}`; 409 `JUZ_W_GRUPIE` |
| `PUT /grupa` `{"nazwa"}` | zmiana nazwy (admin); `{"ok": true, "grupa": {...}}` |
| `POST /grupa/zaproszenie` | admin; generuje nowy kod (stary przestaje działać); `{"ok": true, "zaproszenie": {...}}` |
| `DELETE /grupa/zaproszenie` | admin; unieważnia kod; `{"ok": true}` |
| `GET /pub/g/:kod` | publiczne, limit 60/min z IP; `{"ok": true, "nazwa", "liczbaCzlonkow", "admin": "Anna K.", "pelna": false}`; 410 `LINK_NIEAKTYWNY` (kod nieznany, wygasły lub unieważniony) |
| `POST /grupa/dolacz` `{"kod"}` | `{"ok": true, "grupa": {...}}`; 409 `JUZ_W_GRUPIE`, 410 `LINK_NIEAKTYWNY`, 409 `GRUPA_PELNA`; limit 20 prób na godzinę z IP |
| `POST /grupa/opusc` | `{"ok": true}` |
| `DELETE /grupa/czlonkowie/:id` | admin usuwa członka (siebie nie → 400); 404 gdy nie jest członkiem |
| `POST /grupa/admin` `{"id"}` | admin przekazuje rolę innemu członkowi; `{"ok": true, "grupa": {...}}` |

Błędy wspólne: 401 `BRAK_AUTORYZACJI`; 404 `NIE_ZNALEZIONO` („Nie należysz do żadnej grupy”) dla operacji wymagających członkostwa; 403 `BRAK_UPRAWNIEN` dla operacji admina wykonywanych przez zwykłego członka.
Dołączenie do grupy podbija globalną wersję bonów rodzinnych dołączającego, a wyjście, usunięcie z grupy i skasowanie konta tworzą stuby usunięcia dla pozostałych; jedno i drugie trafia do nich przy następnym `GET /bony`. Ponowienie `POST /udostepnienia/dodaj` z tym samym `id` (np. po zgubionej odpowiedzi) zwraca 201 z już utworzoną kopią. Klient zainteresowanego członka po zmianie `grupaId` czyści cudze bony i pobiera wszystko od `od=0`.

## Panel admina

Strona: `GET /admin` (`public/admin/index.html`). API pod `/api/v1/admin`, osobna sesja w ciasteczku `kj_admin` (HttpOnly, Secure poza localhost, SameSite=Strict, 12 h). Każde żądanie zmieniające stan wymaga nagłówka `X-Admin-CSRF` z wartością zwróconą przy logowaniu.
Logowanie kontem aplikacji (e-mail + hasło) z rangą `admin` albo `owner`; właściciela wyznacza zmienna `OWNER_EMAIL`. Gdy jej brak, panel i jego API odpowiadają 404. **Pełny, wiążący opis wersji 0.3 (rangi, nowe endpointy, filtry, próby nauki, zgłoszenia, regulamin, wydania APK) jest w `docs/api-0.3.md`**; poniżej zostaje opis podstawowych endpointów.

| Metoda i ścieżka | Działanie |
|---|---|
| `POST /admin/logowanie` `{"email","haslo"}` | start sesji; 5 prób na 15 min z IP; odpowiedź `{"ok": true, "csrf": "...", "ja": {"id","emailMaska","ranga"}}`; 401 `ZLE_DANE_LOGOWANIA` także dla zwykłego użytkownika |
| `POST /admin/wylogowanie` | koniec sesji |
| `GET /admin/sesja` | `{"ok": true, "csrf": "...", "ja": {...}}` albo 401 (ranga i blokada są sprawdzane przy każdym żądaniu) |
| `GET /admin/pulpit` | liczniki i szeregi do statystyk (niżej) |
| `GET /admin/uzytkownicy?szukaj=&strona=` | lista kont (50 na stronę): `id`, `emailMaska`, `utworzono`, `ostatnioAktywny`, `zablokowany`, `bonow`, `aktywnychGr`, `udostepnien`. `szukaj` = pełny e-mail (dopasowanie dokładne przez HMAC) albo początek `id` |
| `POST /admin/uzytkownicy/:id/blokada` `{"zablokowany": true}` | blokada konta (usuwa też sesje) |
| `POST /admin/uzytkownicy/:id/wyloguj` | usuwa wszystkie sesje konta |
| `DELETE /admin/uzytkownicy/:id` | usuwa konto z danymi (najpierw opuszcza grupę: przekazanie admina / usunięcie pustej grupy) |
| `GET /admin/sieci` / `POST /admin/sieci` / `PUT /admin/sieci/:id` | słownik sieci: `id` (a–z, 0–9, `_`, 2–30 znaków, niezmienne), `nazwa`, `litera`, `kolor`, `tylkoPlacowka`, `aktywna`, `kolejnosc` |
| `GET /admin/zdjecia?dzien=` | dni z liczbą zdjęć albo lista plików z danego dnia |
| `GET /admin/zdjecia/:dzien/:plik` | plik JPEG |
| `DELETE /admin/zdjecia/:dzien/:plik` | usuwa zdjęcie |
| `GET /admin/testerzy` / `GET /admin/testerzy.csv` / `DELETE /admin/testerzy` `{"email"}` | zapisy na testy |

Kształty odpowiedzi (wiążące dla serwera i `public/admin/admin.js`):

- `GET /admin/pulpit`: `{"ok":true, "konta":{"wszystkie","nowe7","nowe30","aktywne30"}, "bony":{"aktywne":{"liczba","sumaGr"},"konczace":{...},"wykorzystane":{...},"przeterminowane":{...}}, "wgSieci":[{"id","nazwa","litera","kolor","liczba","sumaGr"}], "dziennie":[{"dzien":"RRRR-MM-DD","liczba"}] (30 dni, także dni z zerem), "linki":{"aktywne","uzyciaPrzezLink"}, "zdjecia":{"liczba","bajty"}, "testerzy":{"liczba"}, "opakowania":{"puszki","butelki","inne","razem","bonow"}}`. Liczone tylko z bonów nieusuniętych; „kończące” = aktywne z terminem ≤ 7 dni (nie wliczają się do „aktywne”). `opakowania`: liczba puszek, butelek i opakowań bez podziału (`inne`), ich suma (`razem`) oraz bony z podaną co najmniej jedną z tych liczb; kopie z udostępnień (`zrodloId` ≠ `null`) pomijane, żeby nie liczyć tych samych opakowań dwa razy.
- `GET /admin/uzytkownicy`: `{"ok":true, "strona", "stron", "razem", "uzytkownicy":[{"id","emailMaska","utworzono","ostatnioAktywny","zablokowany","bonow","aktywnychGr","udostepnien"}]}`.
- `GET /admin/sieci`: `{"ok":true, "wersja", "sieci":[{"id","nazwa","litera","kolor","tylkoPlacowka","aktywna","kolejnosc"}]}`; `POST` przyjmuje wszystkie pola, `PUT` wszystkie poza `id`; każda zmiana podbija `wersja_sieci`.
- `GET /admin/zdjecia`: bez `dzien` → `{"ok":true, "dni":[{"dzien","liczba","bajty"}]}` (od najnowszego); z `dzien` → `{"ok":true, "pliki":[{"nazwa","bajty"}]}`.
- `GET /admin/testerzy`: `{"ok":true, "testerzy":[{"email","android","data"}]}`; `DELETE /admin/testerzy` `{"email"}`.

`GET /admin/pulpit` zwraca: liczbę kont (wszystkie, nowe z 7 i 30 dni, aktywne w 30 dni), liczbę bonów i sumy kwot według statusu (aktywne, kończące się, wykorzystane, przeterminowane), rozkład według sieci (liczba, suma), bony dodane dziennie z ostatnich 30 dni, liczbę aktywnych linków, liczbę oznaczeń „wykorzystany” przez link, liczbę zdjęć do nauki i zajęte miejsce, liczbę testerów, liczbę opakowań (puszki, butelki, bez podziału, razem, bony).
