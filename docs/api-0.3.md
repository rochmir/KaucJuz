# KaucJuż – kontrakt API, zmiany w wersji 0.3

Dodatek do `docs/api.md` (wiążący dla serwera, panelu admina i aplikacji). Wszystkie ścieżki pod `/api/v1`, chyba że napisano inaczej.

Migracja bazy `user_version = 3` (`KaucJuz_web_server/server/db.js`) tworzy wszystkie nowe tabele: `znajomi`, `zaproszenia_znajomych`, `zgloszenia`, `regulamin`, `wydania`, `proby_nauki` oraz kolumny `uzytkownicy.ranga`, `udostepnienia.dla_id`.

## Rangi
`uzytkownik.ranga` ∈ `user` | `admin` | `owner` (nowe pole w obiekcie `uzytkownik`). Właściciela wyznacza zmienna `OWNER_EMAIL` (konto musi istnieć; przy starcie serwera i przy każdym logowaniu serwer ustawia mu `owner`, a każdemu innemu `owner` zmienia na `admin`). Tylko `owner` nadaje i odbiera rangę `admin`. `ADMIN_HASLO` przestaje obowiązywać; bez `OWNER_EMAIL` panel jest wyłączony (404).

## Znajomi
Znajomość jest symetryczna i powstaje przez kod zaproszenia (tak jak grupa rodzinna). Kod: 6 znaków z alfabetu grup, ważny 7 dni, wielokrotnego użytku, jeden aktywny kod na konto; limit 50 znajomych.
Obiekt znajomego: `{"id": "uuid", "imie": "Anna K.", "od": 1760000000000, "ostatnioWyslano": 1760000000000 | null}` (`imie` jak `wlasciciel`: imię + inicjał z kropką, bez profilu „Użytkownik”). Lista sortowana malejąco po `ostatnioWyslano` (puste na końcu, potem po `od` malejąco).

| Metoda i ścieżka | Działanie |
|---|---|
| `GET /znajomi` | `{"ok": true, "znajomi": [...], "zaproszenie": {"kod": "K7M2PX", "url": "https://kaucjuz.pl/z/K7M2PX", "wygasa": 1760600000000} \| null}` |
| `POST /znajomi/zaproszenie` | generuje nowy kod (stary przestaje działać); 201 `{"ok": true, "zaproszenie": {...}}` |
| `DELETE /znajomi/zaproszenie` | unieważnia kod; `{"ok": true}` |
| `GET /pub/z/:kod` | publiczne, limit 60/min z IP; `{"ok": true, "imie": "Anna K."}`; 410 `LINK_NIEAKTYWNY` |
| `POST /znajomi/dodaj` `{"kod"}` | dodaje znajomego (obie strony); 201 `{"ok": true, "znajomy": {...}}`; 409 `JUZ_DODANY`; 400 `NIEPOPRAWNE_DANE` dla własnego kodu lub przekroczonego limitu; 410 `LINK_NIEAKTYWNY`; limit 20 prób/godz. z IP |
| `DELETE /znajomi/:id` | usuwa znajomość (obie strony); 404 gdy nie jest znajomym |

Strona `GET /z/<KOD>` zwraca `public/otworz.html` (jak `/g/<KOD>`; aplikacja przechwytuje `https://kaucjuz.pl/z/<KOD>`).

### Wysyłanie bonu znajomemu
`POST /udostepnienia` przyjmuje dodatkowo opcjonalne `"dla": "<id znajomego>"` (musi być znajomym, inaczej 400 `NIEPOPRAWNE_DANE`). Powstaje zwykłe udostępnienie (token, link, ważność) przypisane do znajomego. Obiekt udostępnienia dostaje pole `"dla": {"id": "uuid", "imie": "Anna K."} | null`.

`GET /udostepnienia/odebrane` (token): `{"ok": true, "odebrane": [{"id": "uuid", "token": "...", "od": {"id": "uuid", "imie": "Anna K."}, "bony": [{"id": "uuid", "siec": "biedronka", "kwotaGr": 600, "termin": "2026-12-31", "uzyty": false}], "utworzono": 1760000000000, "wygasa": 1760600000000}]}` – tylko aktywne (nieunieważnione, niewygasłe) udostępnienia skierowane do mnie od osób, które nadal są moimi znajomymi. Odbiorca dodaje bon przez istniejące `POST /udostepnienia/dodaj` (`token` + `bonId`). Bez kodu bonu w tej odpowiedzi.
Usunięcie znajomego unieważnia jego udostępnienia skierowane do mnie i moje do niego.

## Zgłoszenia od użytkowników
Statusy: `nowe` → `przyjete` | `odrzucone` | `zrobione`. Typy: `blad`, `pomysl`, `inne`. Treść, notatka i odpowiedź są szyfrowane w bazie.

| Metoda i ścieżka | Działanie |
|---|---|
| `POST /zgloszenia` (token) | `{"typ": "blad", "tresc": "1–2000 znaków", "wersjaApp": "0.3.0"}`; 201 `{"ok": true, "zgloszenie": {...}}`; limit 10 na dobę na konto (`ZA_DUZO_PROB`) |
| `GET /zgloszenia` (token) | moje zgłoszenia (ostatnie 50): `{"ok": true, "zgloszenia": [{"id", "typ", "tresc", "status", "odpowiedz": null \| "tekst", "utworzono", "zmieniono"}]}` |

## Wersje aplikacji (aktualizacje)
APK wgrywają ręcznie administratorzy w panelu. Najnowsza wersja = największy `kod` (versionCode). Starsze to archiwum widoczne tylko w panelu.

| Metoda i ścieżka | Działanie |
|---|---|
| `GET /wersja` (publiczne) | `{"ok": true, "najnowsza": {"kod": 3, "nazwa": "0.3.0", "rozmiar": 41234567, "sha256": "hex", "notatki": "tekst", "krytyczna": false, "data": 1760000000000} \| null}`. `krytyczna: true` = starsze wersje tracą funkcje sieciowe (aplikacja pokazuje mocniejszy komunikat, ale niczego nie wymusza) |
| `GET /wersja/apk` (publiczne, limit 30/godz. z IP) | strumień najnowszego APK (`application/vnd.android.package-archive`, `Content-Disposition: attachment; filename="KaucJuz-<nazwa>.apk"`); 404 gdy brak |

`POST /api/testy` (zapis na testy; żądanie bez zmian) zwraca dodatkowo `"apk": {"nazwa": "0.3.0", "url": "/api/v1/wersja/apk", "rozmiar": 123} | null` – także gdy `juz: true`. Strona pokazuje przycisk pobrania dopiero po zapisie.

## Regulamin
`GET /regulamin` (publiczne, JSON): `{"ok": true, "wersja": 2, "md": "# Regulamin ...", "zmieniono": 1760000000000}`. Strona `GET /regulamin.html` (i `/regulamin`) renderuje Markdown w przeglądarce (`public/js/md.js`, bez zewnętrznych bibliotek, z ucieczką HTML). Panel używa tego samego `md.js` w podglądzie.

## Zdjęcia do nauki z danymi (opt-in „Pomagam uczyć KaucJuż”)
`POST /api/zdjecia` (bez tokenu, anonimowo) przyjmuje dodatkowy opcjonalny nagłówek `X-Dane` = JSON zakodowany base64url (≤ 1 kB): `{"siec": "biedronka", "kwotaGr": 600, "termin": "2026-12-31", "dataWydania": "2026-11-01", "pola": [ramki]}` – wyłącznie dane zatwierdzone przez użytkownika w formularzu (nigdy kod bonu, adres ani id konta). Serwer waliduje pola (błędne odrzuca po cichu), odczytuje rozmiar JPEG z nagłówka SOF i zapisuje wiersz w `proby_nauki`. Odpowiedź bez zmian: `{"ok": true}`. Zdjęcia bez wiersza w tabeli (sprzed 0.3) są dopisywane przy pierwszym listowaniu w panelu.
Ramki (`pola`): lista `{"pole": "siec"|"kwota"|"dataWydania"|"termin"|"kod", "x", "y", "w", "h"}` we współrzędnych względnych 0–1 (lewy górny róg + rozmiar), odczytana przez aplikację (od 0.6.0) i poprawiana przez admina. W `X-Dane` jedna błędna ramka odrzuca całą listę `pola`, a pozostałe dane zostają.

## Panel admina (0.3)
Logowanie kontem aplikacji (e-mail + hasło) z rangą `admin` albo `owner`; sesja i CSRF jak dotąd (ciasteczko `kj_admin`, nagłówek `X-Admin-CSRF`); ranga i blokada sprawdzane przy każdym żądaniu (zmiana rangi lub blokada kończy dostęp od razu). `POST /admin/logowanie` `{"email","haslo"}` → `{"ok": true, "csrf", "ja": {"id","emailMaska","ranga"}}`; `GET /admin/sesja` zwraca też `ja`. Zwykły użytkownik dostaje 401 `ZLE_DANE_LOGOWANIA` (jak przy złym haśle).
Wszystkie listy: `?szukaj=&strona=&...filtry`, 50 na stronę, odpowiedź `{"ok", "strona", "stron", "razem", "<klucz>": [...]}`.

| Ścieżka | Działanie |
|---|---|
| `GET /admin/pulpit` | jak dotąd + `rangi:{"user","admin","owner"}`, `zgloszenia:{"nowe","przyjete","odrzucone","zrobione"}`, `proby:{"nowe","zweryfikowane","odrzucone"}`, `znajomi:{"pary"}`, `grupy:{"liczba"}`, `wersja:{"kod","nazwa"}\|null` |
| `GET /admin/uzytkownicy?szukaj=&ranga=&zablokowany=0\|1&aktywny=7\|30\|90&od=&do=&strona=` | filtry: ranga, blokada, aktywność (dni), data utworzenia (`RRRR-MM-DD`); wiersz ma nowe pole `ranga` |
| `POST /admin/uzytkownicy/:id/ranga` `{"ranga":"admin"\|"user"}` | tylko `owner`; nie można zmienić rangi właściciela ani samego siebie |
| `GET /admin/sieci?szukaj=&aktywna=0\|1` | filtr; wiersz ma dodatkowo `bonow` |
| `GET /admin/proby?status=&siec=&od=&do=&strona=` | lista zdjęć do nauki: `{"id","dzien","status","dane","pola","utworzono"}` |
| `GET /admin/proby/:id/zdjecie` | JPEG |
| `PUT /admin/proby/:id` `{"dane":{...},"pola":[...],"status":"zweryfikowane"\|"odrzucone"\|"nowe"}` | poprawa danych, ramek i statusu |
| `DELETE /admin/proby/:id` | usuwa zdjęcie i wiersz |
| `GET /admin/proby/eksport.zip?status=zweryfikowane` | ZIP: `images/*.jpg`, `annotations.json` (COCO: `images`, `annotations` z `bbox` w pikselach `[x,y,w,h]`, `categories` = pola, `attributes.wartosc` = wartość pola), `README.txt` |
| `GET /admin/zgloszenia?status=&typ=&szukaj=&strona=` | wiersz: `id`, `typ`, `tresc`, `status`, `wersjaApp`, `notatka`, `odpowiedz`, `uzytkownik` (maska e-maila lub `null`), `utworzono`, `zmieniono` |
| `PUT /admin/zgloszenia/:id` `{"status","notatka","odpowiedz"}` | weryfikacja zgłoszenia |
| `GET /admin/regulamin` | `{"ok", "aktualny":{"wersja","md","utworzono"}, "historia":[{"wersja","utworzono"}]}`; `GET /admin/regulamin/:wersja` – pełna treść |
| `POST /admin/regulamin` `{"md"}` | publikuje nową wersję (maks. 100 kB) |
| `GET /admin/wydania` | wszystkie wydania od najnowszego z flagą `najnowsze` |
| `POST /admin/wydania?nazwa=&kod=&krytyczna=0\|1&notatki=` | wgranie APK: treść żądania = surowy plik (`Content-Type: application/vnd.android.package-archive`, ≤ 200 MB); serwer liczy SHA-256, sprawdza nagłówek ZIP (`PK`), `kod` musi być większy od dotychczasowych; zapis do `DATA_DIR/apk/` |
| `DELETE /admin/wydania/:id` | usuwa wydanie (tylko `owner`) |
| `GET /admin/wydania/:id/apk` | pobranie dowolnego (także archiwalnego) APK – tylko panel |

Panel nie pokazuje kodów bonów ani treści bonów kont; e-maile są maskowane. Jawne są tylko zdjęcia przesłane z opt-in.
