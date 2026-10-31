#import "theme.typ": *

// Slajd 3 – M2 Decyzje (ADR), model danych (ERD) i plan prac

#let adr(n, t) = (
  text(size: 8pt, weight: "bold", fill: kMuted, n),
  text(size: 8.5pt, t),
  tag("propozycja", c: kSunText, bg: kSunLight),
)

#let ent(name) = nbox(w: 1.8cm, fill: kMint, inset: (x: 2pt, y: 3pt))[
  #text(weight: "bold", size: 8.5pt, name)
]
#let rel(t) = text(size: 8pt, fill: kMuted, t)

#let osoba(imie, c, body) = karta(inset: (x: 6pt, y: 4pt))[
  #grid(columns: (auto, 1fr), column-gutter: 5pt, align: horizon,
    num(imie.at(0), c: c, size: 0.5cm),
    text(size: 8.5pt, weight: "bold", imie))
  #v(0.15em)
  #set text(size: 8pt)
  #set par(leading: 0.4em)
  #body
]

#slide([M2 · Decyzje i plan], sub: [wynik wymagany: architektura + ADR + plan])[
  #grid(
    columns: (1fr, 5.6cm),
    column-gutter: 0.3cm,
    karta[
      #grid(
        columns: (auto, 1fr, auto),
        column-gutter: 6pt,
        row-gutter: 4pt,
        align: horizon,
        ..adr("ADR-001", [Compose + Material 3 + nawigacja]),
        ..adr("ADR-002", [backend zarządzany vs Tunnel]),
        ..adr("ADR-003", [własna sieć zamiast LLM]),
        ..adr("ADR-004", [ikony i motyw (opcjonalny)]),
        ..adr("ADR-005", [najpierw klient: podział]),
      )
      #v(0.1cm)
      #small[ADR-002: zalecana usługa zarządzana (mało kodu serwera); do potwierdzenia przez Kajtka.]
    ],
    karta[
      #grid(
        columns: (1fr, auto, 1fr),
        row-gutter: 0.15cm,
        align: center + horizon,
        ent("User"), rel[1:N], ent("Voucher"),
        [], rel[N:1], ent("Store"),
        ent("ShareGroup"), rel[N:M], ent("Voucher"),
      )
      #v(0.05cm)
      #small[ShareLink wskazuje bon lub grupę (szkic ERD). UML (3–4): komponentów, ERD, skanowania, przypadków użycia. Terminy: do ustalenia.]
    ],
  )
  #v(0.2cm)
  #grid(
    columns: (1fr, 1fr, 1fr),
    column-gutter: 0.25cm,
    osoba("Roch", kGreen)[ADR-001, ADR-004 \ UML: przypadki użycia \ plan sprintów],
    osoba("Kajtek", kTeal)[architektura, ERD \ ADR-002, ADR-005 \ UML: klasy, udostępnianie],
    osoba("Eryk", kSun)[ADR-003 (sieć) \ UML: sekwencja skanowania \ szkic etykiet danych],
  )
]
