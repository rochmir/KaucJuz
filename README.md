# Kaucjusz

Aplikacja mobilna (Android) do przechowywania bonów kaucyjnych i zarządzania nimi.

> **Status:** projekt na etapie koncepcji i planowania. Kod aplikacji jeszcze nie powstał – repozytorium zawiera dokumenty planistyczne, prezentację wstępną i makiety ekranów.

## O projekcie

**Problem:** brak wygodnego sposobu przechowywania niewykorzystanych bonów kaucyjnych – papierowe bony łatwo zgubić, zniszczyć lub zapomnieć o nich przed upływem terminu ważności.

**Grupa docelowa:** wszyscy użytkownicy systemu kaucyjnego.

**Planowane funkcje:**
- skanowanie bonów kaucyjnych,
- sortowanie bonów według sieci sklepów i daty ważności,
- wyświetlanie bonu jako kodu kreskowego lub QR,
- przypomnienia o zbliżającym się końcu ważności,
- zestawienie kwot: wszystkie, aktywne, wykorzystane i przeterminowane bony,
- konta użytkowników i przechowywanie danych w bazie na zdalnym serwerze (udostępnianym przez darmowy tunel Cloudflare),
- udostępnianie bonów (pojedynczo lub grupowo) linkiem dla niezalogowanych; status udostępnionych bonów synchronizuje się z oryginałami,
- funkcja AI: odczyt danych ze zdjęcia bonu (OCR + LLM zamieniający tekst na JSON: sieć, kwota, termin ważności), z formularzem do ręcznej poprawki jako fallbackiem.

Szczegółowy plan, milestone'y i podział pracy: [`plan_projektu.md`](plan_projektu.md). Opis koncepcji: [`koncept.md`](koncept.md).

## Planowany stos technologiczny

- Kotlin, Jetpack Compose, Material 3
- minSdk 26
- architektura MVVM (UI -> ViewModel -> Repository -> Room / API), Hilt
- Room (SQLite) jako lokalna baza, synchronizacja offline-first z WorkManager
- CameraX, ML Kit (Barcode, Text Recognition), ZXing (generowanie kodów)
- LLM wywoływany przez serwer (klucz API nie trafia do aplikacji)

## Struktura repozytorium

```
.
├── koncept.md                  # koncepcja aplikacji
├── plan_projektu.md            # plan projektu, role, milestone'y
├── prezentacja1/               # (pusty)
└── prezentacja_wstepna/        # prezentacja wstępna i makiety
    ├── prezentacja.tex         # prezentacja w Beamer (LaTeX)
    ├── prezentacja.pdf         # skompilowana prezentacja
    ├── typst/                  # wersja w Typst (prezentacja.typ, slajd1-3.typ,
    │                           #   theme.typ, fonts/, prezentacja.pdf)
    ├── ekrany/                 # makiety ekranów w HTML (01_logowanie ... 08_przypomnienia),
    │   │                       #   style.css, codes.js
    │   └── png/                # wyrenderowane makiety (PNG)
    └── render_ekrany.sh        # skrypt renderujący makiety HTML do PNG
```

## Jak zbudować prezentację i makiety

Prezentacja (LaTeX/Beamer), w katalogu `prezentacja_wstepna/`:

```bash
latexmk -pdf prezentacja.tex
```

Prezentacja (Typst), w katalogu `prezentacja_wstepna/typst/`:

```bash
typst compile prezentacja.typ
```

Makiety ekranów (HTML -> PNG), z Git Bash, w katalogu `prezentacja_wstepna/`. Wymaga zainstalowanego Google Chrome (domyślna ścieżka: `/c/Program Files/Google/Chrome/Application/chrome.exe`); inną ścieżkę wskaż zmienną `CHROME`:

```bash
bash render_ekrany.sh
# lub z własną ścieżką do Chrome:
CHROME="/c/sciezka/do/chrome.exe" bash render_ekrany.sh
```

Wyniki trafiają do `prezentacja_wstepna/ekrany/png/`.

## Zespół

| Osoba | Rola |
|---|---|
| Roch | Product Owner + UI/UX |
| Kajtek | Architektura + dane |
| Eryk | AI/ML + hardware + QA |

**Opiekun:** inż. Dominik Ciura
**Kurs:** Aplikacje mobilne, TIN, semestr 5, Politechnika Wrocławska

## Workflow

- Gałąź `main` + gałęzie funkcjonalne.
- Zmiany trafiają do `main` przez Pull Request z review co najmniej jednej innej osoby.
- Każda decyzja techniczna: krótki ADR w `docs/adr/`.

## Licencja

Projekt akademicki.
