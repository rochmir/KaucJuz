#import "theme.typ": *

// Slajd 3 – M1: problem i produkt

#let pt(body) = text(size: 8.5pt, body)

#slide([M1 · Problem i produkt], sub: [Definicja problemu])[
  #grid(
    columns: (1fr, auto),
    column-gutter: 0.35cm,
    {
      grid(
        columns: (1fr, 1fr),
        column-gutter: 5pt,
        callout([Problem])[
          #set par(leading: 0.4em)
          #text(size: 8pt)[Papierowe bony kaucyjne giną, blakną i przepadają przed terminem ważności – a z nimi odzyskana kaucja.]
        ],
        callout([Użytkownik], c: kDark)[
          #set par(leading: 0.4em)
          #text(size: 8pt)[Każdy, kto oddaje opakowania w polskim systemie kaucyjnym i dostaje bon do wykorzystania w sklepie.]
        ],
      )
      v(0.2cm)
      grid(
        columns: (1fr, 1fr),
        column-gutter: 5pt,
        callout([Zakres MVP])[
          #set text(size: 8pt)
          #set par(leading: 0.4em)
          #set list(spacing: 0.35em, body-indent: 0.4em)
          - skan kodu + formularz
          - lista: sieć, data ważności
          - bon jako kod kreskowy/QR
          - oznaczanie jako wykorzystany
          - lokalna baza Room
        ],
        callout([Po MVP], c: kAccent.darken(25%))[
          #set text(size: 8pt)
          #set par(leading: 0.4em)
          #set list(spacing: 0.35em, body-indent: 0.4em)
          - OCR + LLM
          - konta, serwer, synchronizacja
          - przypomnienia
          - statystyki kwot
          - udostępnianie linkiem
        ],
      )
    },
    grid(
      columns: 3,
      column-gutter: 3pt,
      row-gutter: 2pt,
      align: center,
      shot("03_skanowanie.png", height: 3.6cm),
      shot("02_portfel.png", height: 3.6cm),
      shot("04_bon.png", height: 3.6cm),
      text(size: 7.5pt, fill: kGrey)[skan],
      text(size: 7.5pt, fill: kGrey)[portfel],
      text(size: 7.5pt, fill: kGrey)[bon],
    ),
  )
  #v(1fr)
  #block(width: 100%, fill: kDark, radius: 6pt, inset: (x: 10pt, y: 5.5pt), above: 0pt, below: 0pt)[
    #set text(fill: white, size: 9.5pt)
    #text(fill: kAccent, weight: "bold")[Dalej: M2 – Architektura]
    #h(0.4em) architektura + ADR + plan
  ]
]
