# Kaucjusz – plan projektu, milestone'y i podział pracy

**Zespół:** Roch (pomysłodawca), Kajtek, Eryk
**Prowadzący:** inż. Dominik Ciura

---

## 1. Role w zespole

| Osoba | Rola główna | Obszary odpowiedzialności | Obszary oceny (pkt) |
|---|---|---|---|
| **Roch** | Product Owner + UI/UX | wizja produktu, wymagania, makiety i prototyp, design system, wszystkie ekrany w Jetpack Compose, nawigacja, prezentacja i demo | Problem/wymagania/produkt (10), UX/UI (10), Demo (10) |
| **Kajtek** | Architektura + dane | architektura MVVM, model danych, Room (SQLite), serwer/zdalna baza, konta użytkowników, synchronizacja online/offline, udostępnianie linków | Architektura (10), Dane/ONLINE/OFFLINE (10), Implementacja Android (15 – współdzielone) |
| **Eryk** | AI/ML + hardware + QA | kamera (CameraX), dekodowanie kodów (ML Kit Barcode), OCR (ML Kit Text Recognition), parsowanie tekstu LLM-em, powiadomienia o ważności, strategia testów | AI/ML (15), hardware (w ramach 10 za dane/hardware), Testowanie (10) |

**Zasady wspólne:**
- Każdy pisze testy jednostkowe do swojego kodu; Eryk prowadzi strategię testów i testy integracyjne/UI.
- Obrona jest wspólna – każdy musi umieć wyjaśnić swoje decyzje i ogólnie rozumieć cały projekt (także kod wygenerowany przez AI).
- Praca na Gicie: gałąź `main` + gałęzie funkcjonalne, merge przez Pull Request z review przez min. 1 inną osobę.
- Każda decyzja techniczna → krótki ADR w `docs/adr/`.

---

## 2. Wymagania techniczne z założeń projektu – jak je spełniamy

| Wymaganie | Realizacja w Kaucjuszu | Odpowiedzialny |
|---|---|---|
| Android Studio, Kotlin | Kotlin + Jetpack Compose | wszyscy |
| Minimum API 26 | `minSdk = 26` | Kajtek |
| MVVM | UI (Compose) → ViewModel → Repository → Room / API | Kajtek |
| Komponent hardware | **kamera** – skanowanie bonu (kod + zdjęcie do OCR) | Eryk |
| Trwałe dane – SQLite | **Room** jako lokalna baza (źródło prawdy w trybie offline) | Kajtek |
| AI/ML (uzasadnione) | OCR + LLM zamieniający tekst z bonu na JSON (sieć, kwota, data ważności) | Eryk |

**Uzasadnienie AI:** ręczne przepisywanie danych z bonu jest główną barierą użycia aplikacji. OCR + LLM pozwala dodać bon jednym zdjęciem, a formularz z podpowiedziami służy jako fallback, gdy model nie jest pewny.

---

## 3. Milestone'y

> Kolumnę „Termin” uzupełnijcie zgodnie z harmonogramem zajęć.

### M0 – Zespół i pomysł
**Rezultat:** karta pomysłu + skład zespołu
**Termin:** ____

| Zadanie | Kto |
|---|---|
| Karta pomysłu (problem, grupa docelowa, główne funkcje) na bazie `koncept.md` | Roch |
| Prezentacja wstępna | Roch (+ wszyscy) |
| Założenie repozytorium, tablicy zadań (GitHub Projects / Trello), komunikatora | Kajtek |
| Rozeznanie możliwości ML Kit (Barcode, Text Recognition) i dostępnych LLM | Eryk |

### M1 – Problem i produkt
**Rezultat:** definicja problemu
**Termin:** ____

| Zadanie | Kto |
|---|---|
| Opis problemu i użytkownika, persony, 2–3 krótkie wywiady/ankieta z użytkownikami systemu kaucyjnego | Roch |
| Wymagania funkcjonalne i niefunkcjonalne, user stories, priorytety (MoSCoW) | Roch |
| Zakres MVP (co wchodzi, co nie) | Roch + Kajtek |
| Analiza konkurencji / istniejących rozwiązań (np. aplikacje sieci sklepów) | Eryk |
| Wstępna analiza ryzyk technicznych (serwer, offline, jakość OCR) | Kajtek + Eryk |

**Proponowany zakres MVP:**
- dodawanie bonu (skan kodu + ręczny formularz),
- lista bonów z sortowaniem po sieci i dacie ważności,
- wyświetlanie bonu jako kod kreskowy/QR,
- oznaczanie bonu jako wykorzystany,
- lokalna baza Room.

**Po MVP:** OCR + LLM, konta i serwer, synchronizacja, przypomnienia, statystyki kwot, udostępnianie linkiem.

### M2 – Architektura
**Rezultat:** architektura + ADR + plan
**Termin:** ____

| Zadanie | Kto |
|---|---|
| Diagram architektury (warstwy MVVM, moduły, przepływ danych) | Kajtek |
| Model danych (encje: `User`, `Voucher`, `Store`, `ShareLink`, `ShareGroup`) + diagram ERD | Kajtek |
| ADR: wybór backendu – **Cloudflare Tunnel + własny serwer vs Supabase/Firebase** (tunel wymaga stale działającego komputera) | Kajtek |
| ADR: wybór LLM – lokalny (Ollama: Gemma/Qwen) vs API (np. Claude Haiku), on-device vs serwer | Eryk |
| ADR: Jetpack Compose + Material 3, biblioteka nawigacji | Roch |
| Diagramy UML (3–4): przypadków użycia, sekwencji „skanowanie bonu”, sekwencji „udostępnianie”, klas/stanów bonu | Roch (use case), Eryk (sekwencja skanu), Kajtek (klasy, sekwencja udostępniania) |
| Plan prac z podziałem na sprinty | Roch |

### M3 – UX/UI
**Rezultat:** prototyp
**Termin:** ____

| Zadanie | Kto |
|---|---|
| User flow (dodanie bonu, użycie przy kasie, udostępnienie) | Roch |
| Makiety low-fi → prototyp klikalny w Figmie | Roch |
| Design system: kolory, typografia, komponenty (karta bonu, status, chipy sieci), tryb ciemny | Roch |
| Ekrany: lista bonów, szczegóły/kod, skaner, formularz, statystyki, logowanie, udostępnianie | Roch |
| Testy użyteczności prototypu na 3–5 osobach + poprawki | Roch (+ Eryk jako obserwator) |
| Konsultacja wykonalności ekranu skanera i podglądu kamery | Eryk |
| Konsultacja, jakie dane ekranów dostarcza ViewModel (UI state) | Kajtek |

**Pomysły UX warte uwzględnienia:** rozjaśnianie ekranu przy wyświetlaniu kodu, oznaczanie bonu jako wykorzystany gestem przesunięcia, wyraźny kolor dla bonów, którym kończy się ważność.

### M4 – MVP
**Rezultat:** działający rdzeń
**Termin:** ____

| Zadanie | Kto |
|---|---|
| Szkielet projektu: MVVM, DI (Hilt), nawigacja, Room, repozytoria | Kajtek |
| CRUD bonów w Room, sortowanie i filtrowanie | Kajtek |
| Implementacja ekranów MVP w Compose wg prototypu (lista, szczegóły, formularz) | Roch |
| Generowanie i wyświetlanie kodu kreskowego/QR (np. ZXing) | Roch |
| Skaner kodu z CameraX + ML Kit Barcode, uprawnienia do kamery | Eryk |
| Pierwsze testy jednostkowe (ViewModel, repozytorium) + konfiguracja CI | Eryk |

### M5 – Dane, hardware, niezawodność
**Rezultat:** integracja + testy ewidencyjne
**Termin:** ____

| Zadanie | Kto |
|---|---|
| Backend: API, baza na serwerze, konta użytkowników (rejestracja/logowanie) | Kajtek |
| Synchronizacja offline-first (Room jako źródło prawdy, kolejka zmian, WorkManager) | Kajtek |
| Udostępnianie bonów linkiem (pojedynczo i grupowo) z synchronizacją statusu, wygasanie/unieważnianie linku | Kajtek |
| Ekrany: logowanie, udostępnianie, widok wspólnej grupy, stany offline/błędów/ładowania | Roch |
| Przypomnienia o końcu ważności (WorkManager + notyfikacje) | Eryk |
| Niezawodność kamery: słabe światło, pognieciony bon, brak uprawnień, brak kamery | Eryk |
| Testy ewidencyjne: brak sieci, konflikty synchronizacji, restart aplikacji, migracje bazy – z raportem | Eryk + Kajtek |

### M6 – AI/ML
**Rezultat:** AI feature + testy
**Termin:** ____

| Zadanie | Kto |
|---|---|
| OCR zdjęcia bonu (ML Kit Text Recognition) | Eryk |
| LLM: tekst z OCR → JSON `{ siec, kwota, data_wydania, wazny_do }` z wymuszonym schematem i walidacją | Eryk |
| Normalizacja nazw sieci + reguły ważności dla sieci (tabela w bazie) | Eryk + Kajtek |
| Endpoint na serwerze pośredniczący w wywołaniu LLM (klucz API nie trafia do aplikacji) | Kajtek |
| UI: podgląd rozpoznanych danych, oznaczenie niepewnych pól, ręczna poprawka | Roch |
| Zbiór testowy 30–50 zdjęć bonów, metryki (trafność pól, czas odpowiedzi), porównanie 2 modeli | Eryk |
| (opcjonalnie) wykrywanie duplikatów bonów | Eryk |

### M7 – Integracja i stabilizacja
**Rezultat:** release candidate
**Termin:** ____

| Zadanie | Kto |
|---|---|
| Statystyki kwot: wszystkie / aktywne / wykorzystane / przeterminowane | Kajtek (logika) + Roch (UI) |
| Dopracowanie UI: animacje, dostępność (TalkBack, kontrast, rozmiar czcionki), tryb ciemny | Roch |
| Testy UI (Compose UI Test), testy end-to-end głównych ścieżek | Eryk |
| Naprawa błędów, wydajność, obsługa błędów sieci | wszyscy |
| Build release (podpisany APK), stabilny serwer na czas demo | Kajtek |

### M8 – Demo + obrona
**Rezultat:** finał + dokumentacja + obrona
**Termin:** ____

| Zadanie | Kto |
|---|---|
| Scenariusz demo + prezentacja + nagranie zapasowego wideo z demo | Roch |
| Dokumentacja: problem i użytkownik, wymagania, MVP, UI/UX | Roch |
| Dokumentacja: architektura, model danych, ADR, instrukcja uruchomienia | Kajtek |
| Dokumentacja: komponent hardware, AI/ML, testy, ograniczenia | Eryk |
| Diagramy UML + case studies (zebrane z M2, zaktualizowane) | wszyscy |
| Sekcja „wkład członków” | Roch (na podstawie historii Gita i tablicy zadań) |
| Próba obrony – każdy odpowiada na pytania z cudzego obszaru | wszyscy |

---

## 4. Podsumowanie obciążenia

| Milestone | Roch | Kajtek | Eryk |
|---|---|---|---|
| M0 Zespół i pomysł | ●●● | ● | ● |
| M1 Problem i produkt | ●●● | ● | ● |
| M2 Architektura | ● | ●●● | ●● |
| M3 UX/UI | ●●● | ● | ● |
| M4 MVP | ●● | ●●● | ●● |
| M5 Dane, hardware | ●● | ●●● | ●● |
| M6 AI/ML | ● | ●● | ●●● |
| M7 Integracja | ●● | ●● | ●● |
| M8 Demo + obrona | ●●● | ●● | ●● |

Obciążenie rozkłada się mniej więcej równo: Roch prowadzi początek projektu i finał, Kajtek środek (architektura, dane), a Eryk M5–M6 (AI i hardware).

---

## 5. Pomysły poza zakresem (jeśli zostanie czas)
- Widżet z sumą aktywnych bonów.
- Eksport do Google Wallet.
- Asystent w języku naturalnym („Ile mam bonów do Biedronki?”).
- Spersonalizowane przypomnienia generowane przez LLM.
- Geofencing – powiadomienie przy sklepie danej sieci.
- Eko-statystyki, eksport historii do CSV.
