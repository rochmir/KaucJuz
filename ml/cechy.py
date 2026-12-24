"""Parser wartości i cechy wejściowe sieci.

UWAGA: te same reguły są w Kotlinie (data/recognition/VoucherText.kt i VoucherFeatures.kt).
Zmiana tutaj wymaga zmiany tam; pilnuje tego test zgodności na pliku wzorcowym (trenuj.py eksport).
"""
import re
import unicodedata
from datetime import date, timedelta

import numpy as np

L, C, LH, LW, HS, G = 64, 32, 24, 96, 96, 14  # linie, znaki, wycinek linii, nagłówek, cechy liczbowe
ZNAKI = "\0 0ABCDEFGHIJKLMNOPQRSTUVWXYZ.,:-/*%€"  # indeks 0 = dopełnienie, cyfry -> '0', reszta -> INNY
INNY = len(ZNAKI)
MIES = ["STY", "LUT", "MAR", "KWI", "MAJ", "CZE", "LIP", "SIE", "WRZ", "PAZ", "LIS", "GRU"]
CYFRY = {"O": "0", "Q": "0", "D": "0", "I": "1", "L": "1", "Z": "2", "S": "5", "G": "6", "E": "6", "B": "8"}


def uprosc(t):
    t = unicodedata.normalize("NFD", t.replace("ł", "l").replace("Ł", "L"))
    return "".join(c for c in t if unicodedata.category(c) != "Mn").upper()


def _cyfry(s):
    return "".join(CYFRY.get(c, c) for c in s)


KWOTA = re.compile(r"(?<![0-9.,])([0-9]{1,3}) ?[.,]{1,2} ?([0-9SO]{2})(?![0-9])(?! ?[.,:-] ?[0-9])")


def kwota(t):
    """-> (grosze, czy_poprawiano) albo None. Euro nigdy nie jest kwotą w PLN."""
    u = uprosc(t)
    if "€" in u or "EUR" in u or data(t):  # godzina przy dacie (18.34) to nie kwota
        return None
    m = list(KWOTA.finditer(u))
    if not m:
        return None
    zl, gr = m[-1].groups()
    v = int(zl) * 100 + int(_cyfry(gr))
    return (v, not gr.isdigit()) if 1 <= v <= 50000 else None


_C = "[0-9OQDILZSGEB]"
ISO = re.compile(r"(20[0-9]{2})[-.,]([0-9]{2})[-.,]([0-9]{2})")
DMR = re.compile(r"([0-9]{2})[-.,]([0-9]{2})[-.,](20[0-9]{2})")
MSC = re.compile(rf"([0-9O]{{2}})-?([A-Z]{{3,4}})-?(2[0O]2{_C})")


def _miesiac(s):
    s = s.replace("LJ", "U").replace("IJ", "U")
    if len(s) != 3:
        return None
    odl = [sum(a != b for a, b in zip(s, m)) for m in MIES]
    k = min(odl)
    return (odl.index(k) + 1, k > 0) if k <= 1 and odl.count(k) == 1 else None


def data(t):
    """-> (date, czy_poprawiano) albo None."""
    u = re.sub(r"\s", "", uprosc(t))
    kand = [(m.group(1), m.group(2), m.group(3), False) for m in ISO.finditer(u)]
    kand += [(m.group(3), m.group(2), m.group(1), False) for m in DMR.finditer(u)]
    for m in MSC.finditer(u):
        mm = _miesiac(m.group(2))
        if mm:
            r, d = _cyfry(m.group(3)), _cyfry(m.group(1))
            kand.append((r, str(mm[0]), d, mm[1] or r != m.group(3) or d != m.group(1)))
    for r, mi, d, p in kand:
        try:
            w = date(int(r), int(mi), int(d))
        except ValueError:
            continue
        if 2025 <= w.year <= 2035:
            return w, p
    return None


DNI = re.compile(r"(?<![0-9])([0-9][0-9O]{1,2}) ?C?DN[IL1]")


def dni(t):
    m = DNI.search(uprosc(t))
    n = int(_cyfry(m.group(1))) if m else 0
    return n if 7 <= n <= 730 else None


# --- Opakowania i placówka: same reguły, bez udziału sieci neuronowej ---
OPAK = re.compile(r"^[^0-9A-Z]*([0-9OQILZSB]{1,3})[X*%]?([0-9]{8}|[0-9][.,][0-9]{2})?(PU+[SZ]|BU[TI]|PET|OPAK)")


def opakowania(t):
    """Linia "8x Puszka 4,00" -> (rodzaj, sztuk, czy_poprawiano, czy_bez_kaucji) albo None; "inne" = bon nie dzieli na puszki i butelki."""
    u = re.sub(r"\s", "", uprosc(t))
    m = OPAK.match(u)
    if not m:
        return None
    n = _cyfry(m.group(1))
    return {"PU": "puszki", "OP": "opakowaniaInne"}.get(m.group(3)[:2], "butelki"), int(n), n != m.group(1), "BEZ" in u


def zlicz(linie):
    """-> ({rodzaj: sztuk}, pewne) z wszystkich linii opakowań; kaucja 0,50 zł, bez kaucji 0,10 zł."""
    o = [x for l in linie if (x := opakowania(l["t"])) and x[1] > 0]
    w = {k: sum(x[1] for x in o if x[0] == k) for k in ("puszki", "butelki", "opakowaniaInne") if any(x[0] == k for x in o)}
    return w, sum(x[1] * (10 if x[3] else 50) for x in o), any(x[2] for x in o)


# "wyłącznie w sklepie, w którym był wydany" (Aldi, Lidl), "zrealizować w kasie sklepu" (Społem);
# Biedronka: "wyłącznie raz" i "wymienić na gotówkę w kasie sklepu" to nie to.
PLACOWKA = re.compile(r"WYL[A-Z]{3,6}EWSKLEPIE|ZREALI[A-Z]{3,6}WKASIESKL")
POCZTA = re.compile(r"(?<![0-9-])[0-9]{2}-[0-9]{3} ?[A-Z]")
ULICA = re.compile(r"(?<![A-Z])[UA]L[. ]+[A-Z]{3}.*[0-9]")
CENTRALE = re.compile("62-025|62-080|41-506|50-541|ZNIWNA|POZNANSKA 48")  # siedziby Biedronki, Lidla, Aldi i Kauflandu


def placowka(linie):
    """-> indeks linii z informacją, że bon działa tylko w sklepie wydania, albo None."""
    return next((i for i, l in enumerate(linie) if PLACOWKA.search(re.sub(r"[^A-Z]", "", uprosc(l["t"])))), None)


def adres(linie):
    """-> indeks linii z adresem sklepu (kod pocztowy, a gdy go brak, ulica; nie centrala sieci) albo None."""
    T = [uprosc(l["t"]) for l in linie]
    return next((i for w in (POCZTA, ULICA) for i, t in enumerate(T) if w.search(t) and not CENTRALE.search(t)), None)


# --- Sieć sklepów ze słownika (nazwa sieci albo nazwa spółki) ---
def _odl(a, b):
    p = list(range(len(b) + 1))
    for i, x in enumerate(a, 1):
        n = [i]
        for j, y in enumerate(b, 1):
            n.append(min(p[j] + 1, n[-1] + 1, p[j - 1] + (x != y)))
        p = n
    return p[-1]


def slownik(teksty, nazwy):
    """Najlepsze dopasowanie słowa do nazwy sieci; tolerancja 1 błędu na 6 liter. nazwy: {id: nazwa}."""
    wz = {**{uprosc(n): i for i, n in nazwy.items() if i != "inna"}, "JERONIMO": "biedronka"}
    naj = None
    for t in teksty:
        for s in re.findall(r"[A-Z0-9]+", uprosc(t)):
            for w, i in wz.items():
                if i not in nazwy:
                    continue
                k = _odl(s, w)
                if k <= len(w) // 6 and (naj is None or k < naj[0]):
                    naj = (k, i)
    return naj[1] if naj else None


# --- Cechy ---
def kotwica(o):
    """Prostokąt odniesienia: kod kreskowy, a gdy go nie ma, przybliżenie z linii tekstu."""
    if o["codes"]:
        x0, y0, x1, y1 = max((k["b"] for k in o["codes"]), key=lambda b: (b[2] - b[0]) * (b[3] - b[1]))
        return float(x0), float(y0), float(x1), float(y1), True
    b = np.array([l["b"] for l in o["lines"]], float)
    cx, x0, x1 = np.median((b[:, 0] + b[:, 2]) / 2), b[:, 0].min(), b[:, 2].max()
    w = max(40.0, .8 * (x1 - x0))
    dl = [l["b"] for l in o["lines"] if sum(c.isdigit() for c in l["t"]) >= 12]  # wydruk cyfr kodu
    cy = (dl[0][1] + dl[0][3]) / 2 - .15 * w if dl else b[:, 1].min() + .5 * w
    return float(cx - w / 2), float(cy - .17 * w), float(cx + w / 2), float(cy + .17 * w), False


def wybierz(linie):
    """Do L linii od góry; gdy jest ich więcej, najpierw te z wartością."""
    wart = [bool(kwota(l["t"]) or data(l["t"]) or dni(l["t"])) for l in linie]
    kol = sorted(range(len(linie)), key=lambda i: (not wart[i], linie[i]["b"][1], i))[:L]
    return [linie[i] for i in sorted(kol, key=lambda i: (linie[i]["b"][1], i))]


def znaki(t):
    u = uprosc(t)[:C]
    return [ZNAKI.index("0") if c.isdigit() and c.isascii() else (ZNAKI.find(c) if c in ZNAKI[1:] else INNY) for c in u] + [0] * (C - len(u))


def liczbowe(linie, kot, dzis):
    x0, y0, x1, y1, _ = kot
    w = max(x1 - x0, 1.0)
    K = [kwota(l["t"]) for l in linie]
    D = [data(l["t"]) for l in linie]
    N = [dni(l["t"]) for l in linie]
    ds = [d[0] for d in D if d]
    kw = [k[0] for k in K if k]
    out = np.zeros((len(linie), G), np.float32)
    for i, l in enumerate(linie):
        a, b, c, d = l["b"]
        out[i] = [
            ((a + c) / 2 - (x0 + x1) / 2) / w, ((b + d) / 2 - (y0 + y1) / 2) / w, (c - a) / w, 5 * (d - b) / w,
            K[i] is not None, D[i] is not None, N[i] is not None,
            D[i] is not None and len(set(ds)) > 1 and D[i][0] == max(ds),
            D[i] is not None and len(set(ds)) > 1 and D[i][0] == min(ds),
            K[i] is not None and K[i][0] == max(kw),
            K[i] is not None and kw.count(K[i][0]) > 1,
            sum(z.isascii() and z.isdigit() for z in l["t"]) / max(1, len(l["t"])),
            D[i] is not None and D[i][0] > dzis, D[i] is not None and D[i][0] <= dzis,  # data wydania nie może być z przyszłości
        ]
    return out.clip(-6, 6)


def szary(rgb):
    a = np.asarray(rgb, np.float32)
    return (a[..., 0] * .299 + a[..., 1] * .587 + a[..., 2] * .114) / 255


def wytnij(img, x0, y0, x1, y1, h, w):
    """Wycinek próbkowany dwuliniowo (3x3 na piksel wyniku, żeby nie gubić cienkich kresek); poza zdjęciem 0.5."""
    s = 3
    ys = y0 + (np.arange(h * s) + .5) * (y1 - y0) / (h * s) - .5
    xs = x0 + (np.arange(w * s) + .5) * (x1 - x0) / (w * s) - .5
    yi, xi = np.floor(ys).astype(int), np.floor(xs).astype(int)
    fy, fx = (ys - yi)[:, None], (xs - xi)[None]
    H, W = img.shape
    ok = ((yi >= 0) & (yi < H - 1))[:, None] & ((xi >= 0) & (xi < W - 1))[None]
    a, b = yi.clip(0, H - 2), xi.clip(0, W - 2)
    v = (img[a][:, b] * (1 - fy) + img[a + 1][:, b] * fy) * (1 - fx) + (img[a][:, b + 1] * (1 - fy) + img[a + 1][:, b + 1] * fy) * fx
    v = np.where(ok, v, .5)
    return v.reshape(h, s, w, s).mean((1, 3)).astype(np.float32)


def norm(v):
    return (v - v.mean()) / (v.std() + .05)


def pole_linii(b):
    x0, y0, x1, y1 = b
    m = .25 * (y1 - y0)
    return x0 - m, y0 - m, x1 + m, y1 + m


def pole_naglowka(kot):
    x0, y0, x1, _, _ = kot
    w = x1 - x0
    return x0 - .2 * w, y0 - 1.4 * w, x1 + .2 * w, y0


def cechy(img, o, dzis):
    """img: szary HxW 0..1 w skali OCR. -> (wycinki, znaki, liczbowe, maska, naglowek), linie"""
    linie = wybierz(o["lines"])
    kot = kotwica(o)
    n = len(linie)
    W = np.zeros((L, 1, LH, LW), np.float32)
    Z = np.zeros((L, C), np.int64)
    F = np.zeros((L, G), np.float32)
    M = np.zeros(L, np.float32)
    for i, l in enumerate(linie):
        W[i, 0] = norm(wytnij(img, *pole_linii(l["b"]), LH, LW))
        Z[i] = znaki(l["t"])
    F[:n] = liczbowe(linie, kot, dzis)
    M[:n] = 1
    return (W, Z, F, M, norm(wytnij(img, *pole_naglowka(kot), HS, HS))[None]), linie


def obca_waluta(linie):
    """Bon w euro: suma bywa powtórzona bez znaku waluty, więc żadna kwota z niego nie jest w PLN."""
    return any(re.search(r"€|\bEUR\b", uprosc(l["t"])) for l in linie)


def pod_do_dnia(linie, i):
    """Data tuż pod "BON WAŻNY DO DNIA:" to zawsze termin, także na przeterminowanym bonie."""
    return i > 0 and "DODNIA" in re.sub(r"\s", "", uprosc(linie[i - 1]["t"]))


def zloz(linie, p, siec_p, sieci, nazwy, dzis, pewne=.8, minimum=.4, wszystkie=None):
    """Prawdopodobieństwa sieci (linie x 5: INNE, SIEC, KWOTA, WYDANIE, TERMIN) -> pola bonu i zbiór niepewnych."""
    w, niep = {}, set()

    def naj(k, f, ok=lambda v: True):
        kand = [(float(p[i, k]), i, f(l["t"])) for i, l in enumerate(linie)]
        kand = [x for x in kand if x[2] is not None and x[0] >= minimum and ok(x[2]) and not (k == 3 and pod_do_dnia(linie, x[1]))]
        return max(kand, key=lambda x: (x[0], -x[1])) if kand else None

    if not obca_waluta(wszystkie or linie) and (k := naj(2, kwota)):
        w["kwota"] = k[2][0]
        if k[0] < pewne or k[2][1]:
            niep.add("kwota")
    if d := naj(3, data, lambda v: v[0] <= dzis):
        w["dataWydania"] = d[2][0].isoformat()
        if d[0] < pewne or d[2][1]:
            niep.add("dataWydania")
    wyd = d[2][0] if d else None
    t = naj(4, data, lambda v: wyd is None or v[0] > wyd)
    if t:
        w["termin"] = t[2][0].isoformat()
        if t[0] < pewne or t[2][1] or (wyd and t[2][0] > wyd + timedelta(400)):
            niep.add("termin")
    elif wyd and (n := naj(4, dni)):
        w["termin"] = (wyd + timedelta(n[2])).isoformat()
        if n[0] < pewne or "dataWydania" in niep:
            niep.add("termin")
    s = slownik([l["t"] for l in (wszystkie or linie)], nazwy)
    j = int(np.argmax(siec_p))
    # samo logo, bez nazwy w tekście: wymagamy .75, bo nieznany sklep bywa podobny do znanego
    ns = sieci[j] if sieci[j] != "inna" and siec_p[j] >= (minimum if s else .75) and sieci[j] in nazwy else None
    if s or ns:
        w["siec"] = s or ns
        if (s and ns and s != ns and siec_p[j] >= pewne) or (not s and siec_p[j] < pewne):
            niep.add("siec")
    # Drugi głos: czego sieć nie znalazła, uzupełniają reguły, zawsze jako "niepewne".
    for k, v in reguly(wszystkie or linie, nazwy, dzis).items():
        if k not in w and v not in w.values() and not (k == "dataWydania" and v >= w.get("termin", "9")) and not (k == "termin" and v <= w.get("dataWydania", "")):
            w[k] = v
            niep.add(k)
    dodatki(wszystkie or linie, w, niep)
    return w, niep


def dodatki(linie, w, niep):
    """Dopisuje opakowania, "tylko ta placówka" i adres (tylko gdy potrzebny). Liczba opakowań jest pewna, gdy zgadza się z kwotą."""
    o, wartosc, popr = zlicz(linie)
    if o:
        w["opakowania"] = o
        if popr or wartosc != w.get("kwota"):
            niep.add("opakowania")
    if placowka(linie) is not None:
        w["tylkoPlacowka"] = True
        if (i := adres(linie)) is not None:
            w["adres"] = linie[i]["t"].strip()
            niep.add("adres")


def reguly(linie, nazwy, dzis):
    """Punkt odniesienia i drugi głos: same wyrażenia regularne, bez sieci neuronowej."""
    w = {}
    T = [uprosc(l["t"]) for l in linie]
    K = [(any(s in t for s in ("SUMA", "PLN", "ZL")), k[0]) for t, l in zip(T, linie) if (k := kwota(l["t"]))]
    if K and not obca_waluta(linie):
        w["kwota"] = max(K)[1]
    D = sorted({d[0] for l in linie if (d := data(l["t"]))})
    N = [n for l in linie if "TERAZ" not in uprosc(l["t"]) and (n := dni(l["t"]))]
    if len(D) > 1:
        w["dataWydania"], w["termin"] = D[0].isoformat(), D[-1].isoformat()
    elif D and (D[0] > dzis or any(data(l["t"]) and pod_do_dnia(linie, i) for i, l in enumerate(linie))):
        w["termin"] = D[0].isoformat()
    elif D:
        w["dataWydania"] = D[0].isoformat()
        if N:
            w["termin"] = (D[0] + timedelta(N[0])).isoformat()
    if s := slownik([l["t"] for l in linie], nazwy):
        w["siec"] = s
    return w


if __name__ == "__main__":
    assert kwota("PLN 1, S0") == (150, True) and kwota("Suma:19,50zł") == (1950, False) and kwota("€ 0.70") is None
    assert kwota("606657-90390000") is None and kwota("PLN 2., 50")[0] == 250 and kwota("2026-11-09 18.34") is None
    assert data("22134:05 03-GRU-2026")[0] == date(2026, 12, 3) and data("15:45:37 07-GRLJ-20 26")[0] == date(2026, 12, 7)
    assert data("pt., 18.12.2026 - 11:48:00") == (date(2026, 12, 18), False) and data("NIP: 7811897358") is None
    assert data("11:27 38 25-LIS-202e") == (date(2026, 11, 25), True) and data("31-LUT-2026") is None
    assert dni("Bon ważny jest 100 dnl od daty") == 100 == dni("ważny 1o0 dni") and dni("SN 90560384") is None
    N = {"biedronka": "Biedronka", "lidl": "Lidl", "aldi": "Aldi", "dino": "Dino"}
    assert slownik(["3eronimo Martins"], N) == "biedronka" and slownik(["ALDI Sp."], N) == "aldi" and slownik(["na", "Lid."], N) is None
    assert opakowania("19* Bute lka kaucja") == ("butelki", 19, False, False) and opakowania("lx But. bez kaucji") == ("butelki", 1, True, True)
    assert opakowania("7% 20663588 Puszka")[:2] == ("puszki", 7) and opakowania("0x0, 50 Puszka ALU")[1] == 0 and opakowania("Zx Puszka kaUcja")[:3] == ("puszki", 2, True)
    assert opakowania("13x Opakowania jednorazowe")[:2] == ("opakowaniaInne", 13) and opakowania("NaleznosSC z talonu za butelki") is None
    pl = lambda t: placowka([dict(t=t)]) is not None
    assert pl("Kupon Nàżiy wyłaznie w sklepie. w") and pl("wyłącznie w sklepie:") and pl("Kupon możesz zrealizować w kasie sklepu.")
    assert not pl("wyłącznie raz.") and not pl("na gotówkę w kasie sklepu.") and not pl("w dowolnym sklepie Lidl.")
    assert adres([dict(t="62-025 Kostrzyn"), dict(t="606657-90390000"), dict(t="ul. Zebrzydowicka 67, 44-210 Rybnik")]) == 2
    assert adres([dict(t="ul. Poznańska 48,"), dict(t="Sklep Nr 16, Betchatów, AL Wyszyńskiego 13")]) == 1
    print("ok")
