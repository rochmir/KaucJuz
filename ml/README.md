# Rozpoznawanie bonów: nauka sieci

Zdjęcie → ML Kit (tekst + miejsce kodu) → własna sieć w PyTorch → parser wartości → formularz „Sprawdź dane”.
Wszystko działa na telefonie, zdjęcie nigdzie nie wychodzi.

## Jak to działa

- **Sieć** (`trenuj.py`, ok. 80 tys. parametrów, `bony.pte` 0,4 MB) dostaje dla każdej linii tekstu naraz: wycinek zdjęcia, znaki z OCR
  (cyfry zamienione na `0`), tekst linii wyżej i niżej oraz położenie względem kodu kreskowego. Linie „widzą się” nawzajem (attention).
  Wynik: rola linii (sieć / kwota / data wydania / termin / inne) i sklep.
- **Parser** (`cechy.py`) wyciąga wartość ze wskazanej linii. Kwoty i daty nigdy nie są generowane przez sieć.
- **Reguły** są drugim głosem: uzupełniają pole, którego sieć nie znalazła, zawsze oznaczone jako niepewne.
- **Kod bonu** odczytuje wyłącznie czytnik kodów ML Kit.
- Bon w euro nie wypełnia kwoty. Nieznany sklep zostaje pusty.

`cechy.py` ma odpowiednik w Kotlinie (`data/recognition/VoucherText.kt`, `VoucherFeatures.kt`). Zmiana w jednym wymaga zmiany w drugim;
pilnuje tego `VoucherFeaturesTest` na syntetycznym pliku wzorcowym.

## Uruchomienie

    uv venv --python 3.12 ml/.venv
    uv pip install --python ml/.venv/Scripts/python.exe -r ml/requirements.txt

Na Windowsie dodaj `ml/.venv/Scripts` do PATH (eksport woła `flatc`). Rozpakuj paczkę zdjęć do `ml/dane/paczka1` i dołóż `ocr.json`:
wynik ML Kit z emulatora lub telefonu, dla zdjęć w skali do 1600 px (`{plik: {w, h, lines: [{t, b}], codes: [{b, v}]}}`).
Uczymy na odczytach ML Kit, bo takie same dostanie aplikacja.

    python ml/trenuj.py przygotuj              # cechy
    python ml/trenuj.py reguly                 # punkt odniesienia
    python ml/trenuj.py cv pelny,tekst,obraz 1 # walidacja krzyżowa
    python ml/trenuj.py odpornosc              # czy obraz pomaga, gdy OCR się myli
    python ml/trenuj.py eksport                # model do assets aplikacji
    python ml/trenuj.py wzorzec                # po zmianie cech lub parsera

`ml/dane/`, `ml/runs/` i zdjęcia są w `.gitignore` i nie mogą trafić do repo.

## Wyniki, paczka 1 (46 zdjęć po odrzuceniu 3 duplikatów i bonu w euro)

Walidacja krzyżowa: każdy bon oceniany przez sieć, która go nie widziała; seria z 7 XII zawsze w jednej części.

| Metoda | Wszystkie pola dobrze |
|---|---|
| Same reguły | 35/46 |
| Sieć bez drugiego głosu reguł | 42/46 |
| Sieć: tylko tekst + reguły | 45/46 |
| Sieć: tylko obraz i położenie + reguły | 44/46 |
| **Sieć pełna + reguły** | **45/46** |
| Sieć pełna, cały wzór bonu nieznany | 35/46 (Społem bez sklepu) |

Przewagę obrazu widać dopiero, gdy OCR zawodzi. Trafność sklepu przy losowo zepsutych znakach:

| Zepsute znaki | Pełna | Tylko tekst |
|---|---|---|
| 0% | 0,96 | 0,98 |
| 30% | 0,92 | 0,91 |
| 60% | 0,86 | 0,65 |
| 100% | 0,82 | 0,58 |

**Ograniczenia.** To walidacja krzyżowa, a nie osobny zbiór testowy: parser, reguły i progi były dobierane na tych samych zdjęciach, więc
wyniki są raczej zawyżone. Bony Społem pochodzą z jednego sklepu, 16 bonów Biedronki z jednej serii, a Aldi i Auchan mają po jednym
zdjęciu (sklep rozpoznaje słownik nazw). Poprawki błędnych etykiet: `poprawki.json`.

## Czas odczytu i obróbka zdjęcia

Pomiar w emulatorze na 50 zdjęciach (mediany; czasy tylko do porównań, nie z telefonu). OCR to ok. 94% czasu, własna sieć ok. 9 ms.

| Obraz dla modeli | OCR [ms] | Wszystkie pola dobrze |
|---|---|---|
| całe zdjęcie, 1600 px | 1929 | 45/50 |
| wycięty bon, 1600 px | 1746 | 45/50 |
| wycięty bon, 1200 px | 1633 | 40/50 |
| wycięty bon, 1200 px, szary + kontrast | 1593 | 44/50 |
| wycięty bon, 960 px | 1704 | 43/50 |
| wycięty bon, 960 px, szary + kontrast | 1772 | 41/50 |
| wycięty bon, 800 px, szary + kontrast | 1811 | 42/50 |

OCR kosztuje głównie za linię tekstu, nie za piksel, więc zostaje całe zdjęcie 1600 px. Odczyt idzie w tle:
formularz otwiera się po odczytaniu kodu, a pola wypełniają się po chwili (`PhotoScans.kt`).
