# Kaucjusz

**Opis:** Aplikacja do wygodnego przechowywania niewykorzystanych bonów kaucyjnych i zarządzania nimi.

## Problem
- Brak wygodnego sposobu przechowywania niewykorzystanych bonów kaucyjnych – papierowe bony łatwo zgubić, zniszczyć lub zapomnieć o nich przed upływem terminu ważności.

## Grupa docelowa
- Wszyscy użytkownicy systemu kaucyjnego.

## Funkcje aplikacji
- Skanowanie bonów kaucyjnych.
- Sortowanie bonów według sieci sklepów i daty ważności.
- Wyświetlanie bonu w postaci kodu kreskowego lub QR.
- Przypomnienia o zbliżającym się końcu ważności bonu (lokalnie, na telefonie).
- Zestawienie kwot: wszystkich bonów, aktywnych, wykorzystanych i przeterminowanych.
- Kopia i synchronizacja bonów między urządzeniami na zdalnym serwerze (wybór backendu w toku).
- Konta użytkowników.
- Udostępnianie bonów – pojedynczo lub grupowo – w formie linku dla niezalogowanych użytkowników. Udostępniona grupa ma być widoczna jako kilka bonów w jednym łączu, a jej status ma się synchronizować z oryginałami. Link ma termin ważności i można go unieważnić. Odbiorca otwiera go w przeglądarce, bez logowania i instalacji. Status „wykorzystany” jest wspólny: pierwsze oznaczenie wygrywa, a o ważności bonu w kasie decyduje sklep.
- Planowana funkcja AI: odczyt danych ze zdjęcia bonu. Własna mała sieć na telefonie przypisuje linie tekstu z OCR do pól (sieć, kwota, data wydania, termin ważności). Gdy pewność jest niska, otwiera się formularz „Sprawdź dane” do ręcznej poprawki. Zdjęcie i tekst z OCR zostają na telefonie; na serwer trafiają gotowe pola bonu przy synchronizacji.

## Zasada „najpierw klient”

Wszystko, co można zrobić na telefonie (a na stronie udostępnionego bonu w przeglądarce), robimy na kliencie. Serwer ma tylko cztery zadania: konta i logowanie, kopię i synchronizację bonów, linki udostępniania (token, ważność, unieważnienie) oraz wspólny status bonu. OCR, sortowanie, statystyki i przypomnienia działają lokalnie.

## Logo i wygląd

- Motyw „obieg”: żywa zieleń, miękkie karty bez obrysów, kolorowe pigułki statusów (aktywny, kończy się, przeterminowany, udostępnione) z ikoną i słowem.
- Typografia: Lato (kwoty i logo grubo, nagłówki pogrubione, reszta zwykła). Ikony: Material Symbols Rounded.
- Logo jest inspirowane polskim znakiem kaucji (zaokrąglona ramka, pętla ze strzałek), ale ma napis „Kaucjusz” zamiast „KAUCJA” i kwoty. Nie jest kopią znaku ustawowego.

<!--
=== INSPIRACJE: GDZIE SENSOWNIE UŻYĆ AI (PROSTEGO LLM) ===

1. [NAJWAŻNIEJSZE] Odczyt danych ze zdjęcia bonu
   - Kod kreskowy/QR dekoduje zwykła biblioteka (np. ML Kit, ZXing) – bez AI.
   - Tekst z bonu (sklep, kwota, data wydania, termin ważności, nr automatu)
     wyciąga OCR (ML Kit Text Recognition / Tesseract), a mały LLM zamienia
     „brudny” tekst z OCR na czysty JSON:
     { "siec": "Lidl", "kwota": 2.50, "data_wydania": "2026-10-01", "wazny_do": "..." }
   - Wymuszone structured output / JSON schema → łatwa walidacja w kodzie.
   - Fallback: jeśli LLM nie jest pewny, formularz z podpowiedziami do ręcznej poprawki.
   - Modele: lokalnie Gemma 3 1B/4B, Qwen 2.5 1.5B, Phi-3 mini (np. przez Ollama
     na serwerze za tunelem Cloudflare) albo tani model z API (np. Claude Haiku).

2. Rozpoznawanie sieci sklepów i reguł ważności
   - LLM normalizuje nazwy („LIDL Sp. z o.o.”, „Lidl PL” → „Lidl”).
   - Gdy na bonie brak daty ważności, aplikacja proponuje ją na podstawie
     reguł danej sieci (tabela w bazie, LLM tylko dopasowuje sieć).

3. Pytania w języku naturalnym (prosty asystent / czat)
   - „Ile mam bonów do Biedronki?”, „Które bony tracą ważność w tym tygodniu?”
   - LLM tłumaczy pytanie na filtr/zapytanie (function calling), dane liczy backend
     – model nie musi „znać” bazy, więc wystarczy mały model.

4. Inteligentne przypomnienia
   - Zamiast suchego „Bon wygasa jutro” – krótki, spersonalizowany komunikat:
     „Masz 3 bony do Żabki na 4,50 zł – 2 tracą ważność w piątek”.
   - Generowane raz dziennie wsadowo → tanio, nawet na małym modelu.

5. Wykrywanie duplikatów i błędów
   - Porównanie nowego skanu z istniejącymi (ten sam kod / bardzo podobny tekst OCR),
     ostrzeżenie „Ten bon prawdopodobnie już dodałeś”.

6. Podsumowania i statystyki opisowe
   - Miesięczne podsumowanie: „W październiku oddałeś butelki za 38 zł,
     najczęściej w Lidlu, 2 bony przepadły (1,00 zł)”.

=== INNE INSPIRACJE ===
- Eksport bonu do Google Wallet / Apple Wallet.
- Widżet na ekranie głównym z sumą aktywnych bonów.
- Geofencing: powiadomienie „Masz bony do tego sklepu” po wejściu w pobliże sklepu danej sieci.
- Tryb offline (lokalna kopia bonów, synchronizacja po odzyskaniu sieci) – ważne przy kasie.
- Oznaczanie bonu jako wykorzystanego jednym gestem (np. przesunięciem) przy kasie.
- Rozjaśnianie ekranu przy wyświetlaniu kodu – lepszy odczyt przez skaner.
- Grupy rodzinne/współdzielone portfele bonów.
- Eko-statystyki: liczba oddanych opakowań, szacunkowa oszczędność CO2.
- Historia i archiwum wykorzystanych bonów, eksport do CSV.
- Zabezpieczenie linków udostępniania: data wygaśnięcia linku, możliwość jego unieważnienia.
- Uwaga: darmowy tunel Cloudflare wymaga stale działającego komputera/serwera
  – warto rozważyć alternatywę (np. darmowy plan Supabase / Firebase).
-->
