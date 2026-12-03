# API 0.5 (zmiany względem 0.4.5)

Format odpowiedzi i błędów jak w `api.md` / `api-0.3.md`. Wszystko wymaga `Authorization: Bearer`.
Stare wersje aplikacji muszą działać dalej (tylko dodajemy pola i trasy).

## Otrzymane udostępnienia
`GET /api/v1/udostepnienia/odebrane`: pomija bony, które odbiorca ma już w portfelu (ta sama rodzina kopii,
`usuniety = 0`). Udostępnienie bez żadnego pozostałego bonu nie jest zwracane.

## Usunięcie jednego bonu z udostępnienia
`DELETE /api/v1/udostepnienia/:id/bony/:bonId` (tylko właściciel udostępnienia).
200 `{ok:true, uniewazniono:boolean}`; gdy to był ostatni bon, udostępnienie jest unieważniane.
404 `NIE_ZNALEZIONO`: nie moje udostępnienie albo nie ma w nim tego bonu.

## Kod znajomego: stały
- `GET /api/v1/znajomi`: `zaproszenie` zawsze niepuste (serwer tworzy kod, gdy go brak).
- `POST /api/v1/znajomi/zaproszenie`: „wygeneruj nowy”, stary przestaje działać.
- Kod nie wygasa. Pole `wygasa` zostaje dla starych aplikacji = 4102444800000 (rok 2100).
- Istniejące kody przestają wygasać (migracja).

## Kod grupy: jednorazowy
Po udanym `POST /api/v1/grupa/dolacz` kod grupy znika. Nowy wydaje ręcznie administrator
(`POST /api/v1/grupa/zaproszenie`, ważny 7 dni). Drugie użycie: 410 `LINK_NIEAKTYWNY`.

## Zaproszenia w aplikacji (nowe)
Dwa typy: `grupa` (administrator grupy zaprasza swojego znajomego) i `znajomy` (członek grupy zaprasza
innego członka swojej grupy, który nie jest jeszcze znajomym). Zaproszenie ważne 7 dni.

- `GET /api/v1/zaproszenia` 200:
  `{ok:true,
    odebrane:[{id, typ, od:{id,imie}, grupa:string|null, utworzono}],
    wyslane:[{id, typ, dla:string}]}`
  (`imie` = nazwa skrócona jak u znajomych; `grupa` = nazwa grupy dla typu `grupa`; `dla` = id adresata).
  Zwracane są tylko zaproszenia nadal wykonalne (ważne, nadawca nadal spełnia warunki).
- `POST /api/v1/zaproszenia` `{typ:"grupa"|"znajomy", dla:"<uuid>"}` → 201 `{ok:true, id}`.
  Błędy: 400 `NIEPOPRAWNE_DANE` (zły typ, nie znajomy / nie z mojej grupy, limit), 403 `BRAK_UPRAWNIEN`
  (typ `grupa`, nie jestem administratorem), 404 `NIE_ZNALEZIONO` (nie mam grupy), 409 `JUZ_DODANY`
  (już w tej grupie / już znajomi / takie zaproszenie już czeka), 429 `ZA_DUZO_PROB`.
- `POST /api/v1/zaproszenia/:id/przyjmij` (adresat) → 200 `{ok:true}`.
  Błędy: 410 `LINK_NIEAKTYWNY`, 409 `JUZ_W_GRUPIE`, 409 `GRUPA_PELNA`, 409 `JUZ_DODANY`, 400 limit znajomych.
- `DELETE /api/v1/zaproszenia/:id` (adresat odrzuca albo nadawca wycofuje) → 200 `{ok:true}`; obcy: 404.

Przyjęcie zaproszenia do grupy działa dokładnie jak dołączenie kodem (w tym podbicie wersji bonów rodzinnych),
ale nie zużywa kodu grupy. Przyjęcie zaproszenia `znajomy` działa jak `POST /znajomi/dodaj` (limit 50).
Usunięcie z listy znajomych kasuje oczekujące zaproszenia między tymi osobami.
Baza przechowuje tylko identyfikatory kont i grupy oraz daty (żadnych nowych danych osobowych).

## Załączniki do zgłoszeń (nowe)
Do 5 plików na zgłoszenie, każdy do 10 MB (10 485 760 B). Typy: `image/jpeg`, `image/png`, `image/webp`,
`video/mp4`; serwer sprawdza sygnaturę pliku, nie tylko nagłówek.

- `POST /api/v1/zgloszenia` bez zmian; aplikacja bierze `id` utworzonego zgłoszenia z odpowiedzi.
- `POST /api/v1/zgloszenia/:id/zalaczniki`: surowe bajty pliku w body, `Content-Type` = typ pliku.
  Tylko autor zgłoszenia, tylko gdy status `nowe` lub `przyjete`. 201 `{ok:true, id}`.
  Błędy: 404 `NIE_ZNALEZIONO` (nie moje), 400 `NIEPOPRAWNE_DANE` (typ, pusty plik, limit 5, zamknięte),
  413 `ZA_DUZY_PLIK` (> 10 MB), 429 `ZA_DUZO_PROB`.
- Pliki leżą w `DATA_DIR` zaszyfrowane (jak inne dane wrażliwe), nazwy losowe, bez oryginalnych nazw.
- Pobierać i oglądać może tylko admin w panelu (lista zgłoszeń pokazuje załączniki).
- Kasowane z dysku i bazy, gdy zgłoszenie dostaje status `zrobione` lub `odrzucone`, gdy zgłoszenie jest
  usuwane i gdy usuwane jest konto autora.
