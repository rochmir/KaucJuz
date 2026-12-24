"""Nauka hybrydowej sieci bonów (obraz + tekst OCR + położenie).

  python ml/trenuj.py przygotuj            zdjęcia + OCR -> cechy (ml/dane/cechy.pt)
  python ml/trenuj.py cv pelny,tekst,obraz 1   walidacja krzyżowa wariantów (nowe bony i nowe wzory), liczba ziaren
  python ml/trenuj.py reguly               punkt odniesienia bez sieci
  python ml/trenuj.py odpornosc            czy obraz pomaga, gdy OCR się myli
  python ml/trenuj.py eksport              nauka na całości + model .pte w assets aplikacji
  python ml/trenuj.py wzorzec              syntetyczny plik do testu zgodności Kotlin <-> Python
"""
import json
import pathlib
import random
import sys
import time

from datetime import date, timedelta

import numpy as np
import torch
import torch.nn as nn
import torch.nn.functional as F
from PIL import Image

import cechy as ce

KAT = pathlib.Path(__file__).parent
DANE = KAT / "dane" / "paczka2"
ASSETS = KAT.parent / "android/app/src/main/assets/bony"
SIECI = ["biedronka", "lidl", "kaufland", "spolem", "inna"]  # reszta sklepów tylko ze słownika
NAZWY = {"biedronka": "Biedronka", "lidl": "Lidl", "kaufland": "Kaufland", "zabka": "Żabka", "auchan": "Auchan", "carrefour": "Carrefour",
         "dino": "Dino", "netto": "Netto", "aldi": "Aldi", "stokrotka": "Stokrotka", "spolem": "Społem", "inna": "Inna"}
DZIS = date(2026, 12, 23)  # dzień eksportu paczki = "dzień skanu" przy ocenie; w nauce losowany
POLA = ["siec", "kwota", "dataWydania", "termin"]
LICZNIKI = ("puszki", "butelki", "opakowaniaInne")
IGN = -100


class Siec(nn.Module):
    """Jedna sieć: dla każdej linii łączy wycinek zdjęcia, znaki i położenie, potem linie patrzą na siebie nawzajem."""

    def __init__(s, d=64):
        super().__init__()
        def cnn(k):
            w = []
            for a, b in zip([1, 12, 24], [12, 24, k]):
                w += [nn.Conv2d(a, b, 3, 2, 1), nn.GroupNorm(4, b), nn.ReLU()]
            return nn.Sequential(*w)
        s.obraz, s.naglowek = cnn(32), cnn(32)
        s.po_obrazie = nn.Linear(32 * 4, 32)
        s.po_naglowku = nn.Linear(32 * 9, 32)
        s.emb = nn.Embedding(ce.INNY + 1, 16)
        s.znaki = nn.Conv1d(16, 48, 3, padding=1)
        s.znaki2 = nn.Conv1d(48, 48, 3, padding=1)
        s.liczby = nn.Linear(ce.G, 24)
        s.lacz = nn.Sequential(nn.Linear(32 + 48 * 3 + 24, d), nn.ReLU(), nn.Dropout(.2))
        s.q, s.k, s.v, s.o = (nn.Linear(d, d) for _ in range(4))
        s.n1, s.n2 = nn.LayerNorm(d), nn.LayerNorm(d)
        s.ff = nn.Sequential(nn.Linear(d, 96), nn.ReLU(), nn.Dropout(.2), nn.Linear(96, d))
        s.glowa = nn.Linear(d, 5)
        s.sklep = nn.Sequential(nn.Dropout(.3), nn.Linear(32 + d, len(SIECI)))

    def forward(s, W, Z, G, M, H):  # B,L,1,h,w | B,L,C | B,L,G | B,L | B,1,96,96
        B, L = M.shape
        W = W.reshape(B * L, 1, ce.LH, ce.LW)
        if s.training:  # w nauce liczymy tylko istniejące linie (ok. 2x szybciej); eksport ma stały kształt
            jest = M.reshape(-1) > 0
            W = W[jest]
        o = F.relu(s.po_obrazie(F.avg_pool2d(s.obraz(W), (3, 3)).reshape(-1, 32 * 4)))
        if s.training:
            o = torch.zeros(B * L, 32).masked_scatter(jest[:, None], o)
        Zp = Z.reshape(B * L, ce.C)
        z = s.emb(Zp).transpose(1, 2)
        z = F.relu(s.znaki2(F.relu(s.znaki(z)))).amax(2)
        # tekst linii wyżej i niżej: o znaczeniu daty decyduje zwykle napis nad nią
        z = z.reshape(B, L, -1)
        pusta = z[:, :1] * 0
        z = torch.cat([z, torch.cat([pusta, z[:, :-1]], 1), torch.cat([z[:, 1:], pusta], 1)], 2).reshape(B * L, -1)
        x = s.lacz(torch.cat([o, z, F.relu(s.liczby(G.reshape(B * L, ce.G)))], 1)).reshape(B, L, -1)
        q, k, v = (f(x).reshape(B, L, 4, -1).transpose(1, 2) for f in (s.q, s.k, s.v))
        a = q @ k.transpose(2, 3) / 4.0 + (M - 1).reshape(B, 1, 1, L) * 1e4
        x = s.n1(x + s.o((a.softmax(-1) @ v).transpose(1, 2).reshape(B, L, -1)))
        x = s.n2(x + s.ff(x))
        h = F.relu(s.po_naglowku(F.avg_pool2d(s.naglowek(H), 4).reshape(B, -1)))
        m = M.unsqueeze(-1)
        return s.glowa(x), s.sklep(torch.cat([h, (x * m).sum(1) / m.sum(1).clamp(min=1.)], 1))


def wczytaj():
    ann = json.loads((DANE / "annotations.json").read_text("utf-8"))
    ocr = json.loads((DANE / "ocr.json").read_text("utf-8"))
    popr = json.loads((KAT / "poprawki.json").read_text("utf-8"))
    kat = {c["id"]: c["name"] for c in ann["categories"]}
    for im in ann["images"]:
        nazwa = im["file_name"][7:]
        o, p = ocr[nazwa], popr.get(nazwa[:8], {})
        s = o["w"] / im["width"]
        ramki = [(kat[a["category_id"]], [v * s for v in a["bbox"]], a["attributes"].get("wartosc")) for a in ann["annotations"] if a["image_id"] == im["id"]]
        prawda = {k: v for k, _, v in ramki if k in POLA and v is not None} | {k: v for k, v in p.items() if k in POLA}
        # opakowania i placówkę czytają same reguły: prawda służy tylko do oceny
        at = {kat[a["category_id"]]: a["attributes"] for a in ann["annotations"] if a["image_id"] == im["id"]}
        op = at.get("opakowania", {})
        op = {k: op[k] for k in LICZNIKI if op.get(k)} if op else {k: at[k]["wartosc"] for k in LICZNIKI if at.get(k, {}).get("wartosc")}
        op = {k: v for k, v in (op | {k: p[k] for k in LICZNIKI if k in p}).items() if v}
        dod = {"opakowania": op, "tylkoPlacowka": p.get("tylkoPlacowka", at.get("tylkoPlacowka", {}).get("wartosc", False))}
        if "adres" in at or "adres" in p:
            dod["adres"] = p.get("adres") or at["adres"].get("wartosc")
        yield im["id"], nazwa, im["file_name"], o, ramki, prawda, p, dod


def etykiety(linie, ramki, prawda):
    """Linia dostaje klasę, gdy ma właściwą wartość i leży w ramce; ta sama wartość gdzie indziej jest pomijana w stracie."""
    y = [0] * len(linie)
    R = {k: b for k, b, _ in ramki}

    def w(l, k):
        if k not in R:
            return True  # pole dodane poprawką, bez ramki
        a, b, c, d = l["b"]
        x, yy, sz, wy = R[k]
        return yy - 6 <= (b + d) / 2 <= yy + wy + 6 and min(c, x + sz) - max(a, x) > .3 * (c - a)
    for i, l in enumerate(linie):
        kw, da, dn, t = ce.kwota(l["t"]), ce.data(l["t"]), ce.dni(l["t"]), ce.uprosc(l["t"])
        if "siec" in R and w(l, "siec"):
            y[i] = 1
        if kw and kw[0] == prawda.get("kwota"):
            y[i] = 2 if w(l, "kwota") else IGN
        elif "kwota" in R and w(l, "kwota") and any(c.isdigit() for c in t):
            y[i] = IGN
        if da and da[0].isoformat() == prawda.get("dataWydania"):
            y[i] = 3 if w(l, "dataWydania") else IGN
        elif da and da[0].isoformat() == prawda.get("termin"):
            y[i] = 4 if w(l, "termin") else IGN
        elif da:
            y[i] = IGN
        elif dn and "TERAZ" not in t:
            y[i] = 4
    if "dataWydania" in R and 3 not in y:  # data w ramce nieczytelna dla OCR: nie ucz, że to zwykły tekst
        y = [IGN if e == 0 and w(l, "dataWydania") and any(c.isdigit() for c in l["t"]) else e for e, l in zip(y, linie)]
    if any(e == 4 and ce.data(l["t"]) for e, l in zip(y, linie)):  # jest data ważności: "120 DNI" to tylko reklama
        y = [0 if e == 4 and not ce.data(l["t"]) else e for e, l in zip(y, linie)]
    return y


def przygotuj():
    zb = []
    for id_, nazwa, plik, o, ramki, prawda, p, dod in wczytaj():
        img = Image.open(DANE / plik).convert("RGB")
        if img.size != (o["w"], o["h"]):
            img = img.resize((o["w"], o["h"]), Image.BILINEAR)
        (W, Z, G, M, H), linie = ce.cechy(ce.szary(img), o, DZIS)
        y = etykiety(linie, ramki, prawda)
        kod = o["codes"][0]["v"] if o["codes"] else nazwa
        # seria z 7 XII to prawie identyczne ujęcia: zawsze razem w jednej części
        tomra = prawda.get("siec") == "biedronka" and any("BON WA" in ce.uprosc(l["t"]) or "PLN" in ce.uprosc(l["t"]) for l in linie)
        wzor = ("biedronka-tomra" if tomra else prawda.get("siec", "?"))
        zb.append(dict(id=id_, nazwa=nazwa, x=[torch.from_numpy(np.asarray(v)) for v in (W, Z, G, M, H)], y=torch.tensor(y + [IGN] * (ce.L - len(y))),
                       linie=linie, wszystkie=o["lines"], prawda=prawda, dodatkowe=dod, wzor=wzor, grupa="tomra" if tomra else kod, pomin=p.get("pomin")))
        print(id_, wzor, len(o["lines"]), {c: y.count(c) for c in (1, 2, 3, 4)}, {k: prawda.get(k) for k in POLA}, p.get("pomin", "")[:20])
    torch.save(zb, KAT / "dane/cechy.pt")


# --- urozmaicanie ---
SKLEPY = ["ZABKA POLSKA", "CARREFOUR POLSKA", "DINO POLSKA S.A.", "NETTO SP. Z O.O.", "STOKROTKA", "TOPAZ", "POLOMARKET", "INTERMARCHE", "DEALZ", "MILA", "DELIKATESY CENTRUM", "LEWIATAN"]
ZAMIANY = [("DATA WYDRUKU", ["DATA WYDANIA", "WYDANO", "DATA", "WYDRUKOWANO"]), ("DO WYKORZYSTANIA DO DNIA", ["WAZNY DO", "WAZNE DO", "TERMIN WAZNOSCI"]),
           ("BON WAZNY DO DNIA", ["WAZNY DO", "TERMIN WAZNOSCI", "KUPON WAZNY DO"]), ("SUMA", ["RAZEM", "WARTOSC BONU", "KWOTA"]), ("WARTOSC KUPONU", ["WARTOSC BONU", "KWOTA BONU"])]


def urozmaic(p, r):
    W, Z, G, M, H = (v.clone() for v in p["x"])
    y, sk = p["y"].clone(), SIECI.index(p["prawda"]["siec"]) if p["prawda"].get("siec") in SIECI else 4
    n = int(M.sum())
    obcy = r.random() < .2  # bon nieznanego sklepu: inne nazwy, inne logo
    teksty = [ce.uprosc(l["t"]) for l in p["linie"]]
    zam = {a: r.choice(b) for a, b in ZAMIANY if r.random() < .3}
    for i, t in enumerate(teksty):
        for a, b in zam.items():
            t = t.replace(a, b)
        if obcy and y[i] == 1:
            t = r.choice(SKLEPY) if r.random() < .5 else "".join(r.choice("ABDEKLMNOPRSTWZ ") for _ in range(r.randint(5, 25)))
            W[i] = torch.roll(W[i], r.randint(12, 84), 2)
        elif obcy:
            for s in ("BIEDRONKA", "LIDL", "KAUFLAND"):
                t = t.replace(s, r.choice(SKLEPY).split()[0])
        z = [c if r.random() > .04 else r.choice("0OI1LSB.,: ") for c in t]
        Z[i] = torch.tensor(ce.znaki("".join(z)))
    if obcy:
        sk = 4
        H = torch.roll(H.flip(r.choice([1, 2])), (r.randint(0, 95), r.randint(0, 95)), (1, 2)) if r.random() < .5 else torch.randn_like(H) * r.random()
    # dzień skanu: zwykle wkrótce po wydaniu, czasem już po terminie
    pr = p["prawda"]
    wyd = date.fromisoformat(pr["dataWydania"]) if pr.get("dataWydania") else date.fromisoformat(pr["termin"]) - timedelta(110) if pr.get("termin") else DZIS
    dzis = wyd + timedelta(r.randint(0, 40) if r.random() < .9 else r.randint(100, 400))
    for i, l in enumerate(p["linie"]):
        if da := ce.data(l["t"]):
            G[i, 12], G[i, 13] = da[0] > dzis, da[0] <= dzis
    # położenie: przesunięcie, skala, pochylenie i rozciągnięcie bonu w pionie
    kat, sx, sy = r.gauss(0, .06), 1 + r.gauss(0, .08), 1 + r.gauss(0, .12)
    gx, gy = G[:, 0].clone(), G[:, 1].clone()
    G[:n, 0] = (gx * sx + gy * kat + r.gauss(0, .05))[:n]
    G[:n, 1] = (gy * sy - gx * kat + r.gauss(0, .08))[:n]
    G[:n, 2] *= sx
    G[:n, 3] *= 1 + r.gauss(0, .1)
    # obraz
    for X in (W[:n], H):
        X *= 1 + r.gauss(0, .2)
        X += r.gauss(0, .2) + torch.randn_like(X) * abs(r.gauss(0, .2))
    if r.random() < .3:
        W = F.avg_pool2d(W, 3, 1, 1)
    if r.random() < .3:
        H = F.avg_pool2d(H[None], 5, 1, 2)[0]
    W = torch.roll(W, (r.randint(-2, 2), r.randint(-4, 4)), (2, 3))
    H = torch.roll(H, (r.randint(-8, 8), r.randint(-8, 8)), (1, 2))
    # brak części wejść: sieć nie może polegać tylko na jednym źródle
    u = r.random()
    if u < .12:
        W.zero_()
    elif u < .24:
        Z[:n] = ce.INNY
    if r.random() < .1:
        H.zero_()
    # OCR gubi linie, zdjęcie bywa ucięte
    za = torch.rand(ce.L) < .07
    if r.random() < .2:
        za |= G[:, 1] < r.uniform(-1.2, -.3)
    if r.random() < .2:
        za |= G[:, 1] > r.uniform(.6, 2.5)
    M = M * (~za)
    ds = {i: ce.data(l["t"])[0] for i, l in enumerate(p["linie"]) if M[i] and ce.data(l["t"])}
    rozne = len(set(ds.values())) > 1
    for i, d in ds.items():
        G[i, 7], G[i, 8] = rozne and d == max(ds.values()), rozne and d == min(ds.values())
    zost = (M > 0).nonzero()[:, 0]  # usunięte linie znikają naprawdę, żeby sąsiedzi się przesunęli
    kol = torch.cat([zost, (M == 0).nonzero()[:, 0]])
    W, Z, G, M, y = W[kol], Z[kol], G[kol], M[kol], y[kol]
    Z[M == 0] = 0
    y[M == 0] = IGN
    if M.sum() == 0:
        return urozmaic(p, r)
    return [W, Z, G, M, H], y, sk


def ucz(zb, wariant, ziarno=0, epoki=45):
    torch.manual_seed(ziarno)
    np.random.seed(ziarno)
    r = random.Random(ziarno)
    m = Siec()
    opt = torch.optim.AdamW(m.parameters(), 3e-3, weight_decay=.02)
    kroki = epoki * -(-len(zb) // 8)
    sch = torch.optim.lr_scheduler.OneCycleLR(opt, 3e-3, total_steps=kroki, pct_start=.15)
    wagi = torch.tensor([.3, 1., 1.5, 1.5, 1.5])
    # wyrównanie wzorów bonów, inaczej uczy się głównie Biedronki
    ile = {p["wzor"]: sum(q["wzor"] == p["wzor"] for q in zb) for p in zb}
    pw = [ile[p["wzor"]] ** -.6 for p in zb]
    m.train()
    for _ in range(kroki):
        por = [urozmaic(p, r) for p in r.choices(zb, pw, k=8)]
        x = [torch.stack(v) for v in zip(*(q[0] for q in por))]
        x = maska(x, wariant)
        a, b = m(*x)
        st = F.cross_entropy(a.reshape(-1, 5), torch.cat([q[1] for q in por]), wagi, ignore_index=IGN, label_smoothing=.03)
        st = st + .5 * F.cross_entropy(b, torch.tensor([q[2] for q in por]), label_smoothing=.05)
        opt.zero_grad()
        st.backward()
        nn.utils.clip_grad_norm_(m.parameters(), 1.)
        opt.step()
        sch.step()
    return m.eval()


def maska(x, wariant):
    W, Z, G, M, H = x
    if wariant == "tekst":
        W, H = W * 0, H * 0
    if wariant == "obraz":
        Z = (Z > 0) * ce.INNY  # zostaje obraz i położenie
        G = torch.cat([G[..., :4], G[..., 4:] * 0], -1)
    return [W, Z, G, M, H]


@torch.no_grad()
def przewidz(modele, p, wariant="pelny"):
    x = maska([v[None] for v in p["x"]], wariant)
    wy = [m(*x) for m in modele]
    a = torch.stack([w[0].softmax(-1) for w in wy]).mean(0)[0].numpy()
    b = torch.stack([w[1].softmax(-1) for w in wy]).mean(0)[0].numpy()
    return a, b


def ocena(wyniki, tytul):
    """wyniki: [(p, pola, niepewne, siec_p)]"""
    print(f"== {tytul}: {len(wyniki)} bonów")
    for k in POLA:
        tp = sum(w.get(k) == p["prawda"].get(k) and k in w for p, w, *_ in wyniki)
        fp = sum(k in w and w[k] != p["prawda"].get(k) for p, w, *_ in wyniki)
        fn = sum(k in p["prawda"] and w.get(k) != p["prawda"][k] for p, w, *_ in wyniki)
        cichy = sum(k in w and w[k] != p["prawda"].get(k) and k not in n for p, w, n, *_ in wyniki)
        print(f"  {k:12} F1 {2 * tp / max(1, 2 * tp + fp + fn):.3f}  dobrze {tp}, źle {fp} (w tym bez ostrzeżenia {cichy}), brak lub źle {fn}")
    for k in ("opakowania", "tylkoPlacowka"):
        zle = [(p["id"], p["dodatkowe"][k], w.get(k)) for p, w, *_ in wyniki if (w.get(k) or None) != (p["dodatkowe"][k] or None)]
        print(f"  {k:13} (same reguły) dobrze {len(wyniki) - len(zle)}/{len(wyniki)}", *zle)
    ad = [(p["dodatkowe"].get("adres"), w.get("adres")) for p, w, *_ in wyniki if "adres" in p["dodatkowe"] or "adres" in w]
    print(f"  adres         (same reguły) odczytany na {sum(b is not None for _, b in ad)} z {len(ad)} bonów z adresem placówki")
    ok = sum(all(w.get(k) == p["prawda"].get(k) for k in POLA) for p, w, *_ in wyniki)
    print(f"  wszystkie pola dobrze: {ok}/{len(wyniki)}")
    for p, w, n, *_ in wyniki[:99]:
        z = {k: (p["prawda"].get(k), w.get(k), "?" if k in n else "!") for k in POLA if w.get(k) != p["prawda"].get(k)}
        if z:
            print("   ", p["id"], p["wzor"], z)


def _czesc(z):
    schemat, wariant, cz, ziarna = z
    torch.set_num_threads(1)
    zb = dane()
    klucz = "grupa" if schemat == "bony" else "wzor"
    ucz_, test = [p for p in zb if p[klucz] not in cz], [p for p in zb if p[klucz] in cz]
    mm = [ucz(ucz_, wariant, z) for z in range(ziarna)]
    wyn = []
    for p in test:
        a, b = przewidz(mm, p, wariant)
        n = len(p["linie"])
        q = {k: v for k, v in p.items() if k not in ("x", "y")}
        wyn.append((q, *ce.zloz(p["linie"], a[:n], b, SIECI, NAZWY, DZIS, wszystkie=p["wszystkie"]), b, a[:n]))
    return schemat, wariant, wyn


def _odpornosc(z):
    """Ten sam bon z zepsutym OCR (losowe znaki): trafność klas linii i sklepu dla sieci pełnej i samego tekstu."""
    wariant, cz, psuj = z
    torch.set_num_threads(1)
    zb = dane()
    m = ucz([p for p in zb if p["grupa"] not in cz], wariant)
    wyn = []
    for q, ile in enumerate(psuj):
        r = random.Random(7)
        for p in (p for p in zb if p["grupa"] in cz):
            for _ in range(5):
                x = [v.clone() for v in p["x"]]
                los = torch.tensor([[r.random() < ile for _ in range(ce.C)] for _ in range(ce.L)])
                x[1] = torch.where(los & (x[1] > 0), torch.randint(1, ce.INNY + 1, x[1].shape, generator=torch.Generator().manual_seed(r.randint(0, 9**6))), x[1])
                a, b = przewidz([m], dict(x=x), wariant)
                w = (p["y"] > 0).numpy()
                sk = p["prawda"].get("siec")
                wyn.append((wariant, ile, int((a.argmax(1)[w] == p["y"].numpy()[w]).sum()), int(w.sum()), sk in SIECI[:4], sk in SIECI and SIECI[int(b.argmax())] == sk))
    return wyn


def odpornosc():
    gr = sorted({p["grupa"] for p in dane()})
    random.Random(1).shuffle(gr)
    zad = [(w, gr[i::5], (0, .3, .6, 1.)) for w in ("pelny", "tekst") for i in range(5)]
    with torch.multiprocessing.Pool(8) as pula:
        wyn = sum(pula.map(_odpornosc, zad, chunksize=1), [])
    for w in ("pelny", "tekst"):
        for ile in (0, .3, .6, 1.):
            r = [x for x in wyn if x[:2] == (w, ile)]
            print(f"{w:6} zepsute znaki {ile:4.0%}: linie z polem {sum(x[2] for x in r) / sum(x[3] for x in r):.3f}, sklep {sum(x[5] for x in r if x[4]) / sum(x[4] for x in r):.3f}")


def dane():
    return [p for p in torch.load(KAT / "dane/cechy.pt", weights_only=False) if not p["pomin"]]


def cv(warianty, ziarna):
    """Każda część (fold) to osobny proces na jednym wątku."""
    zad = []
    for schemat, klucz in (("bony", "grupa"), ("wzory", "wzor")):
        gr = sorted({p[klucz] for p in dane()})
        random.Random(1).shuffle(gr)
        for w in warianty:
            zad += [(schemat, w, cz, ziarna) for cz in ([gr[i::5] for i in range(5)] if schemat == "bony" else [[g] for g in gr])]
    t = time.time()
    with torch.multiprocessing.Pool(min(8, len(zad))) as pula:
        wyn = pula.map(_czesc, zad, chunksize=1)
    torch.save(wyn, KAT / "runs/cv.pt")
    print(f"czas {time.time() - t:.0f} s")
    for schemat in ("bony", "wzory"):
        for w in warianty:
            r = sorted((x for s, v, c in wyn if (s, v) == (schemat, w) for x in c), key=lambda x: x[0]["id"])
            ocena(r, f"{schemat} / {w}")
            zn = [x for x in r if x[0]["prawda"].get("siec") in SIECI[:4]]
            print(f"  sama głowa sklepu (bez słownika): {sum(SIECI[int(x[3].argmax())] == x[0]['prawda']['siec'] for x in zn)}/{len(zn)}")


class Eksport(nn.Module):
    def __init__(s, m):
        super().__init__()
        s.m = m

    def forward(s, W, Z, G, M, H):
        a, b = s.m(W, Z, G, M, H)
        return a.softmax(-1), b.softmax(-1)


def eksport():
    from executorch.backends.xnnpack.partition.xnnpack_partitioner import XnnpackPartitioner
    from executorch.exir import to_edge_transform_and_lower
    torch.set_num_threads(6)
    zb = dane()
    t = time.time()
    m = Eksport(ucz(zb, "pelny", ziarno=0)).eval()
    print(f"nauka na całości: {time.time() - t:.0f} s")
    x = tuple(torch.stack([v]) for v in zb[0]["x"])
    prog = to_edge_transform_and_lower(torch.export.export(m, x), partitioner=[XnnpackPartitioner()]).to_executorch()
    ASSETS.mkdir(parents=True, exist_ok=True)
    (ASSETS / "bony.pte").write_bytes(prog.buffer)
    torch.save(m.m.state_dict(), KAT / "runs/bony.pt")
    print("bony.pte", len(prog.buffer) // 1024, "kB")
    # odniesienie dla sprawdzenia na telefonie: te same zdjęcia, ten sam wynik (nie trafia do repo)
    odn = {}
    for p in torch.load(KAT / "dane/cechy.pt", weights_only=False):
        with torch.no_grad():
            a, b = (v[0].numpy() for v in m(*[v[None] for v in p["x"]]))
        w, n = ce.zloz(p["linie"], a, b, SIECI, NAZWY, DZIS, wszystkie=p["wszystkie"])
        odn[p["nazwa"]] = dict(id=p["id"], pola=w, niepewne=sorted(n), prawda=p["prawda"], sklep=[round(float(v), 4) for v in b])
    (KAT / "runs/odniesienie.json").write_text(json.dumps(odn, ensure_ascii=False, indent=1), "utf-8")


def wzorzec():
    """Syntetyczny przypadek do testu zgodności Kotlin <-> Python (bez prawdziwych zdjęć)."""
    import base64
    import gzip
    r = np.random.default_rng(3)
    dzis = date(2026, 12, 20)
    teksty = ["Biedronka", "DATA WYDRUKU: 2026-12-07 15.10", "10 x Butelka 0.5 5,00zł", "PLN 1, S0", "PLN:8.10", "Suma: 15,00zł", "Suma:19,50zł",
              "650 zł", "PLN 26. 90", "BON WAŻNY DO DNIA:", "06-KUI-20 27", "15:45:37 07-GRLJ-20 26", "11:27 38 25-LIS-202e", "pt., 18.12.2026 - 11:48:00",
              "31-LUT-2026", "Kupon jest ważny 1o0 dni", "TERAZ AŻ 120 DNI", "606657-90390000-07940-00", "NIP: 7811897358", "9860854648241179665842000500",
              "Żółć ĄĘ ßŁó", "", "WARTOŚĆ KUPONU:", "650zł", "PLN 2., 50", "500,01", "0,00 PLN", "01-GRU-2O26", "2026-02-30", "LiDL", "Kaufiand Polska", "Auchan 226",
              "19* Bute lka kaucja", "lx But. bez kaucji", "7% 20663588 Puszka", "0x0, 50 Puszka ALU", "Zx Puszka kaUcja", "13x Opakowania jednorazowe", "24x 20 176896 PET",
              "Kupon Nàżiy wyłaznie w sklepie. w", "wyłącznie raz.", "Kupon możesz zrealizować w kasie skl", "na gotówkę w kasie sklepu.",
              "62-025 Kostrzyn", "ul. Zebrzydowicka 67, 44-210 Rybnik", "Sklep Nr 16, AL. Wyszyńskiego 13", "ul. Poznańska 48,"]
    przyp = []
    for kod in (True, False):
        H, W = 400, 300
        img = r.integers(0, 256, (H // 10, W // 10)).repeat(10, 0).repeat(10, 1).astype(np.uint8)
        linie = []
        for i in range(70):
            x, y = int(r.integers(-5, 200)), int(r.integers(-5, 390))
            linie.append(dict(t=teksty[i % len(teksty)] if i < 40 else f"linia {i}", b=[x, y, x + int(r.integers(5, 120)), y + int(r.integers(4, 20))]))
        o = dict(lines=linie, codes=[dict(b=[60, 150, 230, 200])] if kod else [])
        (cW, Z, G, M, cH), wyb = ce.cechy(img.astype(np.float32) / 255, o, dzis)
        P = r.dirichlet([.4] * 5, len(wyb))
        for sk in ([.05, .8, .05, .05, .05], [.1, .1, .1, .6, .1]):
            w, n = ce.zloz(wyb, P, np.array(sk), SIECI, NAZWY, dzis, wszystkie=linie)
            b64 = lambda a: base64.b64encode(np.asarray(a, "<f4").tobytes()).decode()
            przyp.append(dict(w=W, h=H, obraz=base64.b64encode(img.tobytes()).decode(), linie=[dict(t=l["t"], b=l["b"]) for l in linie], kod=o["codes"][0]["b"] if kod else None,
                              dzis=dzis.isoformat(), W=b64(cW[:6]), Z=Z.flatten().tolist(), G=b64(G), M=b64(M), H=b64(cH), P=b64(P), sklep=sk, pola=w, niepewne=sorted(n)))
    # układ jak na prawdziwym bonie, żeby sprawdzić składanie pól
    for tt, pp in (((["ALDI", "6,50 zł", "Kupon jest ważny 90 dni", "2026-11-07"]), (1, 2, 4, 3)), ((["Społem?", "PLN 1, S0", "BON WAZNY DO DNIA", "06-KWI-2027"]), (1, 2, 0, 4)),
                   ((["Continente", "€ 0.70", "0.70"]), (1, 2, 2)), ((["sklep", "5,00 PLN", "2026-12-01"]), (0, 0, 0)),
                   ((["Społem", "7,50 PLN", "10 x 0,50 Butelka PET", "5x0,50 Puszka ALU", "zrealizować w kasie sklepu", "Sklep Nr 16, AL. Wyszyńskiego 13"]), (1, 2, 0, 0, 0, 0)),
                   ((["ul. Rajska 8, 80-850 Gdańsk", "6,00 PLN", "13x Opakowania jednorazowe", "1x But. bez kaucji"]), (0, 2, 0, 0)), ((["x", "PLN 4.00", "2027-04-06", "2026-12-07"]), (0, 2, 3, 4)),
                   ((["Biedronka", "PLN 1.50", "BOH WAZHY DO DNIA:", "14-GRU-2026"]), (1, 2, 0, 3))):
        linie = [dict(t=t, b=[10, 20 * i, 90, 20 * i + 15]) for i, t in enumerate(tt)]
        P = np.array([[.9 if k == c else .025 for k in range(5)] for c in pp])
        w, n = ce.zloz(linie, P, np.array([.02, .02, .02, .9, .04]), SIECI, NAZWY, dzis)
        przyp.append(dict(linie=linie, dzis=dzis.isoformat(), P=b64(P), sklep=[.02, .02, .02, .9, .04], pola=w, niepewne=sorted(n)))
    d = lambda v: v and [v[0].isoformat(), v[1]]
    teksty += ["€ 0.70", "0,70 EUR"]
    out = dict(nazwy=NAZWY, teksty=[dict(t=t, kwota=ce.kwota(t), data=d(ce.data(t)), dni=ce.dni(t), opakowania=ce.opakowania(t), placowka=ce.placowka([dict(t=t)]) is not None, adres=ce.adres([dict(t=t)]) is not None, znaki=ce.znaki(t)) for t in teksty], przypadki=przyp)
    cel = KAT.parent / "android/app/src/test/resources/wzorzec_bony.json.gz"
    cel.parent.mkdir(parents=True, exist_ok=True)
    cel.write_bytes(gzip.compress(json.dumps(out, ensure_ascii=False).encode(), mtime=0))
    print(cel.name, cel.stat().st_size // 1024, "kB")


if __name__ == "__main__":
    torch.set_num_threads(3)
    k = sys.argv[1]
    if k == "przygotuj":
        przygotuj()
    elif k == "cv":
        cv(sys.argv[2].split(","), int(sys.argv[3]))
    elif k == "reguly":
        zb = dane()
        wyn = [(p, ce.reguly(p["wszystkie"], NAZWY, DZIS), set()) for p in zb]
        for p, w, n in wyn:
            ce.dodatki(p["wszystkie"], w, n)
        ocena(wyn, "same reguły")
    elif k == "eksport":
        eksport()
    elif k == "wzorzec":
        wzorzec()
    elif k == "odpornosc":
        odpornosc()
