# KaucJuż – kontrakt API (v1)

Serwer: `KaucJuz_web_server` (Node 22, bez zależności npm, baza `node:sqlite` w `/data/kaucjuz.db`).
Adres produkcyjny: `https://kaucjuz.pl`. Wszystkie ścieżki poniżej zaczynają się od `/api/v1`.

## Zasady ogólne

- Treść żądań i odpowiedzi: JSON, UTF-8. Maksymalny rozmiar treści żądania: 64 kB.
- Sukces: kod 2xx i obiekt z `"ok": true`. Błąd: kod 4xx/5xx i `{"ok": false, "kod": "<KOD>", "blad": "<opis po polsku>"}`.
- Kody błędów: `NIEPOPRAWNE_DANE` (400; także 405 dla niedozwolonej metody i 413 dla zbyt dużej treści), `BRAK_AUTORYZACJI` (401), `KONTO_ZABLOKOWANE` (403), `NIE_ZNALEZIONO` (404), `EMAIL_ZAJETY` (409), `ZLE_DANE_LOGOWANIA` (401), `ZA_DUZO_PROB` (429), `LINK_NIEAKTYWNY` (410), `BLAD_SERWERA` (500).
- Autoryzacja aplikacji: nagłówek `Authorization: Bearer <token>`. Token to 32 losowe bajty (base64url); serwer trzyma tylko jego SHA-256. Sesja wygasa po 180 dniach bez użycia.
- Czas: milisekundy od epoki (liczba całkowita, UTC). Daty kalendarzowe: tekst `RRRR-MM-DD`.
- Kwoty: liczba całkowita w groszach (`kwotaGr`), 1–50000.
- Identyfikatory bonów i udostępnień: UUID v4 (bon – generowany przez klienta, małe litery).

## Minimum danych jawnych

| Dane | Jak są trzymane |
|---|---|
| e-mail | AES-256-GCM (klucz serwera) + HMAC-SHA256 do wyszukiwania; admin widzi tylko maskę `r***@gmail.com` |
| hasło | scrypt (N=16384, r=8, p=1, sól 16 B, klucz 32 B) |
| token sesji | tylko SHA-256 |
| kod bonu, typ kodu, adres placówki | AES-256-GCM |
| token linku | SHA-256 do wyszukiwania + AES-256-GCM (żeby właściciel mógł odczytać link ponownie) |
| sieć, kwota, termin, status, daty | jawnie (potrzebne do statystyk) |
| adres IP | tylko w pamięci, do limitów; nigdy na dysk ani do logów |

Klucz: zmienna `KLUCZ_DANYCH` (64 znaki hex). Gdy jej brak, serwer generuje klucz do `/data/klucz_danych.hex` (prawa 600) i wypisuje ostrzeżenie. Podklucze (szyfrowanie, HMAC) powstają przez HKDF-SHA256.

## Konta

### `POST /auth/rejestracja`
Żądanie: `{"email": "a@b.pl", "haslo": "min. 8 znaków"}`. E-mail jest przycinany i zamieniany na małe litery; maks. 254 znaki. Hasło: 8–200 znaków.
Odpowiedź 201: `{"ok": true, "token": "...", "uzytkownik": {"id": "uuid", "email": "a@b.pl", "utworzono": 1760000000000}}`.
Błędy: `NIEPOPRAWNE_DANE`, `EMAIL_ZAJETY`, `ZA_DUZO_PROB` (10 rejestracji na godzinę z jednego IP).

### `POST /auth/logowanie`
Żądanie jak wyżej. Odpowiedź 200 jak przy rejestracji.
Błędy: `ZLE_DANE_LOGOWANIA` (ten sam komunikat dla złego e-maila i złego hasła, stały czas odpowiedzi), `KONTO_ZABLOKOWANE`, `ZA_DUZO_PROB` (20 prób na godzinę z jednego IP).

### `POST /auth/wylogowanie` (wymaga tokenu)
Usuwa bieżącą sesję. Odpowiedź: `{"ok": true}`.

### `GET /ja` (wymaga tokenu)
Odpowiedź: `{"ok": true, "uzytkownik": {...}}`.

### `DELETE /ja` (wymaga tokenu)
Żądanie: `{"haslo": "..."}`. Trwale usuwa konto, bony, udostępnienia i sesje. Odpowiedź: `{"ok": true}`.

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
  "uzyty": false,
  "uzytyKiedy": null,
  "usuniety": false,
  "zmieniono": 1760000000000,
  "wersja": 12
}
```

- `dataWydania`, `kod`, `typKodu`, `adres`, `uzytyKiedy` mogą być `null`. `kod`: maks. 512 znaków. `adres`: maks. 200 znaków.
- `typKodu`: `EAN_13`, `EAN_8`, `CODE_128`, `CODE_39`, `ITF`, `QR_CODE`, `DATA_MATRIX`, `PDF_417` albo `null`.
- `zmieniono` – czas ostatniej zmiany na kliencie. `wersja` – nadawana przez serwer, rośnie globalnie dla konta przy każdym zapisie; służy jako kursor.

### `GET /bony?od=<wersja>` (wymaga tokenu)
Zwraca bony konta o `wersja > od` (domyślnie 0), także usunięte (`usuniety: true`, pola zaszyfrowane wtedy puste).
Odpowiedź: `{"ok": true, "bony": [...], "wersja": 12}` (`wersja` – najwyższa wersja konta).

### `POST /bony/sync` (wymaga tokenu)
Żądanie: `{"bony": [<obiekt bonu bez pola wersja>, ...]}` (maks. 200 naraz).
Reguły scalania dla każdego bonu:
1. Nieznany `id` – wstawienie.
2. Znany `id` innego konta – pominięcie (odpowiedź w `odrzucone`).
3. Pola treści (sieć, kwota, termin, data wydania, kod, typ, adres): wygrywa nowsze `zmieniono`.
4. `usuniety: true` jest ostateczne.
5. `uzyty`: pierwsze oznaczenie wygrywa. Jeśli serwer ma `uzyty: true`, przesłane `uzyty: false` jest ignorowane, chyba że bon ma też pole `"przywroc": true` (świadome „Przywróć jako niewykorzystany” przez właściciela) i `zmieniono` późniejsze niż `uzytyKiedy` na serwerze. Pole `przywroc` jest opcjonalne, domyślnie `false`, i nie jest zapisywane ani zwracane; klient wysyła je tylko w pierwszej synchronizacji po przywróceniu.
6. `zmieniono` i `uzytyKiedy` muszą być bezpiecznymi liczbami całkowitymi > 0 i nie większymi niż czas serwera + 24 h (inaczej `NIEPOPRAWNE_DANE`). Oznaczenie przez link nie zmienia `zmieniono` bonu (tylko `uzyty`, `uzytyKiedy` i `wersja`).
Odpowiedź: `{"ok": true, "bony": [<aktualny stan każdego przesłanego bonu>], "odrzucone": ["uuid"], "wersja": 14}`.
Limit: 500 nieusuniętych bonów na konto oraz 5000 wszystkich wierszy (z usuniętymi) na konto (`NIEPOPRAWNE_DANE` po przekroczeniu).

## Udostępnianie

Obiekt udostępnienia: `{"id": "uuid", "url": "https://kaucjuz.pl/u/<token>", "bony": ["uuid", ...], "utworzono": 1760000000000, "wygasa": 1760600000000, "uniewazniono": false}`.

### `POST /udostepnienia` (wymaga tokenu)
Żądanie: `{"bony": ["uuid", ...], "dni": 7}` (1–20 bonów własnych, nieusuniętych; `dni` z zakresu 1–30).
Odpowiedź 201: `{"ok": true, "udostepnienie": {...}}`. Token: 24 losowe bajty base64url.
Adres bazowy linku: zmienna `ADRES_PUBLICZNY` (domyślnie `https://kaucjuz.pl`).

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
     "uzyty": false, "uzytyKiedy": null}
  ]
}
```

Bony usunięte przez właściciela znikają z odpowiedzi. Link nieznany, wygasły lub unieważniony: 410 `LINK_NIEAKTYWNY` (bez rozróżniania przyczyn).

### `POST /pub/u/:token/bony/:id/uzyj` (publiczne, limit 30 na minutę z IP)
Oznacza bon jako wykorzystany (pierwsze oznaczenie wygrywa; cofnąć może tylko właściciel w aplikacji).
Odpowiedź: `{"ok": true, "uzyty": true, "uzytyKiedy": 1760000000000, "juzByl": false}`.

Strona odbiorcy: `GET /u/<token>` zwraca statyczny `public/u.html`; strona pobiera dane z `/pub/u/:token` i odświeża je co 5 s (oraz przy powrocie na kartę). Aplikacja odświeża status przez `GET /bony?od=` przy starcie, powrocie na pierwszy plan i co 10 s na ekranie bonu, który jest udostępniony.

## Panel admina

Strona: `GET /admin` (`public/admin/index.html`). API pod `/api/v1/admin`, osobna sesja w ciasteczku `kj_admin` (HttpOnly, Secure poza localhost, SameSite=Strict, 12 h). Każde żądanie zmieniające stan wymaga nagłówka `X-Admin-CSRF` z wartością zwróconą przy logowaniu.
Hasło admina: zmienna `ADMIN_HASLO` (min. 12 znaków). Gdy jej brak, panel i jego API odpowiadają 404.

| Metoda i ścieżka | Działanie |
|---|---|
| `POST /admin/logowanie` `{"haslo"}` | start sesji; 5 prób na 15 min z IP; odpowiedź `{"ok": true, "csrf": "..."}` |
| `POST /admin/wylogowanie` | koniec sesji |
| `GET /admin/sesja` | `{"ok": true, "csrf": "..."}` albo 401 |
| `GET /admin/pulpit` | liczniki i szeregi do statystyk (niżej) |
| `GET /admin/uzytkownicy?szukaj=&strona=` | lista kont (50 na stronę): `id`, `emailMaska`, `utworzono`, `ostatnioAktywny`, `zablokowany`, `bonow`, `aktywnychGr`, `udostepnien`. `szukaj` = pełny e-mail (dopasowanie dokładne przez HMAC) albo początek `id` |
| `POST /admin/uzytkownicy/:id/blokada` `{"zablokowany": true}` | blokada konta (usuwa też sesje) |
| `POST /admin/uzytkownicy/:id/wyloguj` | usuwa wszystkie sesje konta |
| `DELETE /admin/uzytkownicy/:id` | usuwa konto z danymi |
| `GET /admin/sieci` / `POST /admin/sieci` / `PUT /admin/sieci/:id` | słownik sieci: `id` (a–z, 0–9, `_`, 2–30 znaków, niezmienne), `nazwa`, `litera`, `kolor`, `tylkoPlacowka`, `aktywna`, `kolejnosc` |
| `GET /admin/zdjecia?dzien=` | dni z liczbą zdjęć albo lista plików z danego dnia |
| `GET /admin/zdjecia/:dzien/:plik` | plik JPEG |
| `DELETE /admin/zdjecia/:dzien/:plik` | usuwa zdjęcie |
| `GET /admin/testerzy` / `GET /admin/testerzy.csv` / `DELETE /admin/testerzy` `{"email"}` | zapisy na testy |

Kształty odpowiedzi (wiążące dla serwera i `public/admin/admin.js`):

- `GET /admin/pulpit`: `{"ok":true, "konta":{"wszystkie","nowe7","nowe30","aktywne30"}, "bony":{"aktywne":{"liczba","sumaGr"},"konczace":{...},"wykorzystane":{...},"przeterminowane":{...}}, "wgSieci":[{"id","nazwa","litera","kolor","liczba","sumaGr"}], "dziennie":[{"dzien":"RRRR-MM-DD","liczba"}] (30 dni, także dni z zerem), "linki":{"aktywne","uzyciaPrzezLink"}, "zdjecia":{"liczba","bajty"}, "testerzy":{"liczba"}}`. Liczone tylko z bonów nieusuniętych; „kończące” = aktywne z terminem ≤ 7 dni (nie wliczają się do „aktywne”).
- `GET /admin/uzytkownicy`: `{"ok":true, "strona", "stron", "razem", "uzytkownicy":[{"id","emailMaska","utworzono","ostatnioAktywny","zablokowany","bonow","aktywnychGr","udostepnien"}]}`.
- `GET /admin/sieci`: `{"ok":true, "wersja", "sieci":[{"id","nazwa","litera","kolor","tylkoPlacowka","aktywna","kolejnosc"}]}`; `POST` przyjmuje wszystkie pola, `PUT` wszystkie poza `id`; każda zmiana podbija `wersja_sieci`.
- `GET /admin/zdjecia`: bez `dzien` → `{"ok":true, "dni":[{"dzien","liczba","bajty"}]}` (od najnowszego); z `dzien` → `{"ok":true, "pliki":[{"nazwa","bajty"}]}`.
- `GET /admin/testerzy`: `{"ok":true, "testerzy":[{"email","android","data"}]}`; `DELETE /admin/testerzy` `{"email"}`.

`GET /admin/pulpit` zwraca: liczbę kont (wszystkie, nowe z 7 i 30 dni, aktywne w 30 dni), liczbę bonów i sumy kwot według statusu (aktywne, kończące się, wykorzystane, przeterminowane), rozkład według sieci (liczba, suma), bony dodane dziennie z ostatnich 30 dni, liczbę aktywnych linków, liczbę oznaczeń „wykorzystany” przez link, liczbę zdjęć do nauki i zajęte miejsce, liczbę testerów.
