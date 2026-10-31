# Kaucjusz – plan projektu, milestone'y i podział pracy

**Zespół:** Roch (pomysłodawca), Kajtek, Eryk
**Prowadzący:** inż. Dominik Ciura

---

## 1. Role w zespole

| Osoba | Rola główna | Obszary odpowiedzialności | Obszary oceny (pkt) |
|---|---|---|---|
| **Roch** | Product Owner + UI/UX | wizja produktu, wymagania, makiety i prototyp, design system, wszystkie ekrany w Jetpack Compose, nawigacja, prezentacja i demo | Problem/wymagania/produkt (10), UX/UI (10), Demo (10) |
| **Kajtek** | Architektura + dane | architektura MVVM, model danych, Room (SQLite), serwer/zdalna baza, konta użytkowników, synchronizacja online/offline, udostępnianie linków | Architektura (10), Dane/ONLINE/OFFLINE (10), Implementacja Android (15 – współdzielone) |
| **Eryk** | AI/ML + hardware + QA | kamera (CameraX), dekodowanie kodów (ML Kit Barcode), OCR (ML Kit Text Recognition), trening i eksport własnej sieci klasyfikującej (PyTorch, ExecuTorch), parser i walidacja, przypomnienia o ważności (lokalnie), strategia testów | AI/ML (15), hardware (w ramach 10 za dane/hardware), Testowanie (10) |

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
| AI/ML (uzasadnione) | OCR (ML Kit Text Recognition) + własna mała sieć klasyfikująca na urządzeniu (ExecuTorch): linie tekstu z bonu na pola (sieć, kwota, data wydania, termin ważności) | Eryk |

**Uzasadnienie AI:** ręczne przepisywanie danych z bonu jest główną barierą użycia aplikacji. OCR i własna sieć na telefonie pozwalają dodać bon jednym zdjęciem, bez wysyłania zdjęcia na zewnętrzne API i bez kosztów oraz klucza API. Formularz „Sprawdź dane” służy jako zapas, gdy model nie jest pewny. Kurs wymaga własnego wkładu AI/ML, a zespół sam trenuje, ocenia i eksportuje model.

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

**Po MVP:** OCR i własna sieć na urządzeniu, konta i serwer, synchronizacja, przypomnienia, statystyki kwot, udostępnianie linkiem, strona udostępnionego bonu.

### M2 – Architektura
**Rezultat:** architektura + ADR + plan
**Status:** w toku; ADR-y to propozycje
**Termin:** ____

| Zadanie | Kto |
|---|---|
| Diagram architektury (warstwy MVVM, moduły, przepływ danych) | Kajtek |
| Model danych (encje: `User`, `Voucher`, `Store`, `ShareLink`, `ShareGroup`) + diagram ERD | Kajtek |
| ADR-001 (propozycja): UI i nawigacja – Jetpack Compose + Material 3 + Navigation Compose | Roch |
| ADR-002 (propozycja): backend – zalecana usługa zarządzana (np. Supabase lub Firebase), do potwierdzenia przez Kajtka (limity darmowego planu, wstrzymywanie nieaktywnych projektów); alternatywa: **Cloudflare Tunnel + własny serwer** (tunel wymaga stale działającego komputera) | Kajtek |
| ADR-003 (propozycja): AI – własna sieć na urządzeniu zamiast LLM przez API | Eryk |
| ADR-004 (propozycja, opcjonalny): ikony i motyw – Material Symbols Rounded + motyw „obieg” | Roch |
| ADR-005 (propozycja): najpierw klient – podział klient/serwer; ważność i unieważnienie linków oraz rozstrzyganie statusu bonu tylko na serwerze | Kajtek |
| Diagramy UML (3–4): przypadków użycia, sekwencji „skanowanie bonu”, sekwencji „udostępnianie”, klas/stanów bonu | Roch (use case), Eryk (sekwencja skanu), Kajtek (klasy, sekwencja udostępniania) |
| Plan prac z podziałem na sprinty | Roch |

### M3 – UX/UI
**Rezultat:** prototyp
**Status:** w toku; makiety są zalążkiem
**Termin:** ____

| Zadanie | Kto |
|---|---|
| User flow (dodanie bonu, użycie przy kasie, udostępnienie) | Roch |
| Makiety low-fi → prototyp klikalny w Figmie | Roch |
| Design system = motyw „obieg”: tokeny kolorów (jasny i ciemny), typografia Lato, ikony Material Symbols Rounded, komponenty (karta bonu, pigułka statusu, awatar sieci, pole formularza z paskiem pewności, przycisk główny) | Roch |
| Ekrany: lista bonów, szczegóły/kod, skaner, formularz, statystyki, logowanie, udostępnianie | Roch |
| Makieta strony udostępnionego bonu: statyczna strona bez logowania, kod kreskowy/QR, przełączanie bonów, oznaczenie jako wykorzystany (bez połączenia z serwerem) | Roch (wygląd), Kajtek (logika) |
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
| Serwer, ograniczony do czterech zadań: konta i logowanie; kopia i synchronizacja bonów; linki udostępniania; wspólny status bonu (zgodnie z ADR-002 i ADR-005) | Kajtek |
| Synchronizacja offline-first (Room jako źródło prawdy, kolejka zmian, WorkManager) | Kajtek |
| Udostępnianie bonów linkiem (pojedynczo i grupowo) z synchronizacją statusu; token, ważność i unieważnienie egzekwowane na serwerze | Kajtek |
| Strona udostępnionego bonu jako statyczna strona (hosting statyczny, dane pobierane po tokenie, bez renderowania na serwerze) | Kajtek (logika), Roch (wygląd) |
| Ekrany: logowanie, udostępnianie, widok wspólnej grupy, stany offline/błędów/ładowania | Roch |
| Przypomnienia o końcu ważności lokalnie (WorkManager, bez powiadomień push z serwera) | Eryk |
| Niezawodność kamery: słabe światło, pognieciony bon, brak uprawnień, brak kamery | Eryk |
| Testy ewidencyjne: brak sieci, konflikty synchronizacji, restart aplikacji, migracje bazy – z raportem | Eryk + Kajtek |

### M6 – AI/ML
**Rezultat:** AI feature + testy
**Termin:** ____

| Zadanie | Kto |
|---|---|
| OCR zdjęcia bonu (ML Kit Text Recognition) | Eryk |
| Własna sieć klasyfikująca: klasyfikacja linii tekstu z OCR na etykiety (SIEC, KWOTA, DATA_WYDANIA, WAZNY_DO, KOD, INNE); trening w PyTorchu (np. Google Colab), eksport do ExecuTorch | Eryk |
| Parser i walidacja: daty, kwota, dopasowanie nazwy sieci do tabeli `Store` (dołączonej do aplikacji) | Eryk + Kajtek |
| Dane treningowe: zdjęcia zebrane od M3 oraz syntetyczne bony (generator szablonów, zniekształcenia typowe dla OCR, np. O/0, l/1) | Eryk |
| UI: podgląd rozpoznanych danych, oznaczenie niepewnych pól, ręczna poprawka | Roch |
| Zbiór testowy 30–50 prawdziwych zdjęć (tylko do testów, nigdy do treningu); metryki: F1 dla każdego pola, odsetek bonów z wszystkimi polami poprawnie, czas na urządzeniu; porównanie reguły/regex (baza) vs sieć; progi akceptacji ustala Eryk po zbudowaniu bazy (regex) | Eryk |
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
- Asystent w języku naturalnym („Ile mam bonów do Biedronki?”) – luźny pomysł, wymagałby LLM.
- Spersonalizowane przypomnienia generowane przez LLM – luźny pomysł.
- Geofencing – powiadomienie przy sklepie danej sieci.
- Eko-statystyki, eksport historii do CSV.
