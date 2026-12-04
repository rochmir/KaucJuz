# KaucJuż – strona WWW i mały serwer

Strona `kaucjuz.pl`: opis projektu, interaktywne demo aplikacji, zbieranie zdjęć bonów do nauki (przez stronę lub mailem), zapis na testy i polityka prywatności. Całość to jeden obraz Docker: serwer w Rust (`src/`) i pliki strony (`public/`).

## Jak powstaje obraz

Push do gałęzi `main` ze zmianami w `KaucJuz_web_server/` uruchamia workflow `.github/workflows/kaucjuz-web.yml`. Najpierw uruchamia testy (etap `testy` w `Dockerfile`), potem buduje obraz (`linux/amd64`) i wysyła go do GHCR jako `ghcr.io/rochmir/kaucjuz-web` z tagami `latest` i `sha-<skrót>`. Workflow można też odpalić ręcznie (`workflow_dispatch`).

## Jednorazowa konfiguracja GHCR

Wybierz jedno:

- **Pakiet publiczny:** GitHub, Packages, `kaucjuz-web`, Package settings, Change visibility, Public. Serwer pobiera obraz bez logowania.
- **Pakiet prywatny:** na serwerze zaloguj się `docker login ghcr.io -u rochmir` i podaj jako hasło token PAT z uprawnieniem `read:packages`.

## Wdrożenie na serwerze (Debian)

Repozytorium nie jest potrzebne. Wystarczy plik `docker-compose.yml` (i opcjonalnie `.env`):

```bash
mkdir -p ~/kaucjuz && cd ~/kaucjuz
# skopiuj tu docker-compose.yml oraz (opcjonalnie) .env na podstawie .env.example
docker compose pull
docker compose up -d
```

**Aktualizacja** to te same dwie komendy: `docker compose pull && docker compose up -d`.

Sprawdzenie: `curl http://127.0.0.1:8080/healthz` powinno zwrócić `ok`.

### Cloudflare Tunnel (cloudflared)

W `config.yml` tunelu dodaj wpis (port jak w `KAUCJUZ_PORT`):

```yaml
ingress:
  - hostname: kaucjuz.pl
    service: http://localhost:8080
  - service: http_status:404
```

Potem utwórz rekord DNS i zrestartuj cloudflared:

```bash
cloudflared tunnel route dns <nazwa-tunelu> kaucjuz.pl
sudo systemctl restart cloudflared
```

Port jest domyślnie otwarty tylko na `127.0.0.1`. Jeśli cloudflared działa w innym kontenerze lub na innej maszynie, usuń `127.0.0.1:` w `docker-compose.yml` albo podłącz go do tej samej sieci Dockera i wskaż `http://kaucjuz-web:8080`.

## Zmienne środowiskowe

| Zmienna | Domyślnie | Znaczenie |
|---|---|---|
| `KAUCJUZ_PORT` | `8080` | port na hoście (tylko compose) |
| `PORT` | `8080` | port w kontenerze |
| `DATA_DIR` | `/data` | katalog na dane |
| `MAX_ZDJEC_DZIENNIE` | `2000` | dzienny limit przyjętych zdjęć |
| `MAX_GB` | `5` | maksymalna zajętość katalogów zdjęć i załączników |
| `OWNER_EMAIL` | puste | e-mail właściciela; konto aplikacji z tym adresem ma rangę `owner` i loguje się nim do panelu `/admin`. Bez tej zmiennej panel jest wyłączony (zastępuje dawne `ADMIN_HASLO`) |

Limity w pamięci: 40 zdjęć na godzinę i 10 zapisów na testy na godzinę na jedno IP (z nagłówka `CF-Connecting-IP`). Adresy IP nie są zapisywane na dysk.

## Dane

W wolumenie `/data`:

- `zdjecia/RRRR-MM-DD/<uuid>.jpg` – przesłane zdjęcia, bez żadnych danych o nadawcy,
- `zalaczniki/<uuid>.enc` – zaszyfrowane załączniki do otwartych zgłoszeń (losowe nazwy, usuwane po zamknięciu zgłoszenia lub usunięciu konta),
- `kaucjuz.db` – baza SQLite (konta, bony, znajomi, zgłoszenia, regulamin, wydania, `proby_nauki`; dane osobowe szyfrowane),
- `apk/` – pliki APK wgrane w panelu admina; najnowsze wydanie (największy `kod`) jest dostępne publicznie pod `/api/v1/wersja/apk`,
- `testerzy.jsonl` – zapisy na testy (jedna linia JSON: `email`, `android`, `zgoda`, `data`).

Nazwa wolumenu ma prefiks nazwy projektu compose (domyślnie nazwa katalogu), np. `kaucjuz_kaucjuz-dane`. Sprawdź ją:

```bash
docker volume ls
```

Pobranie kopii danych do bieżącego katalogu (podstaw właściwą nazwę wolumenu):

```bash
docker run --rm -v kaucjuz-web_kaucjuz-dane:/data -v "$PWD":/out alpine cp -r /data /out/
```

### Migracja ze starego wolumenu

Przed zmianą nazwy aplikacji wolumen nazywał się `kaucjusz-dane`. Aby przenieść dane do nowego (`kaucjuz-dane`; podstaw pełne nazwy z prefiksem projektu, jeśli trzeba):

```bash
docker run --rm -v kaucjusz-dane:/from -v kaucjuz-dane:/to alpine cp -a /from/. /to/
```

### Usuwanie danych osoby

- **E-mail z zapisu na testy:** usuń linię z tym adresem z `testerzy.jsonl` (np. `docker run --rm -v <wolumen>:/data alpine sed -i '/adres@przyklad.pl/d' /data/testerzy.jsonl`), a następnie `docker compose restart`, bo serwer trzyma listę w pamięci.
- **Zdjęcia:** nie są powiązane z osobą. Po dacie wysyłki podanej przez zainteresowanego możesz przejrzeć katalog z tego dnia i usunąć właściwe pliki. Zdjęcia nadesłane mailem usuń ze skrzynki.

## Podgląd lokalny bez Dockera

Potrzebny jest Rust (rustup) z kompilatorem C (SQLite jest wbudowywany):

```bash
cd KaucJuz_web_server
DATA_DIR=./data cargo run --release
# strona: http://localhost:8080
```

Serwer czyta pliki strony z katalogu `public/` (inny wskaż zmienną `PUBLIC_DIR`). Katalogi `data/` i `target/` są ignorowane przez git.

## Testy

Testy dymne (`test/*.js`) odpytują działający serwer po HTTP. W samym Dockerze:

```bash
docker build --target testy .
```

Lokalnie (Rust + Node 22): `cargo build --release`, potem `node test/smoke-0.5.js` itd. Inną binarkę wskaż zmienną `KAUCJUZ_SERWER`.

## Budowanie lokalne

W `docker-compose.yml` odkomentuj linię `build: .` (w katalogu `KaucJuz_web_server`), a potem `docker compose up -d --build`.

## Test lokalny w Dockerze

Wymagany jest tylko Docker. W katalogu `KaucJuz_web_server`:

```bash
./lokalnie.sh          # Windows: .\lokalnie.ps1
```

To samo co `docker compose -f docker-compose.local.yml up --build`. Strona jest pod `http://localhost:8080` (inny port: zmienna `KAUCJUZ_PORT`). Katalog `public/` jest podpięty tylko do odczytu, więc zmiany w HTML, CSS i JS widać po odświeżeniu przeglądarki bez przebudowy obrazu. Zmiany w `src/` wymagają ponownego `up --build`. Dane (zdjęcia, zapisy na testy) trafiają do wolumenu `kaucjuz-lokalne-dane`; usuniesz je przez `docker compose -f docker-compose.local.yml down -v`.
