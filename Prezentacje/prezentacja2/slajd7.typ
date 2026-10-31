#import "theme.typ": *

// Slajd 7 – M3: strona udostępnionego bonu + zasada klienta + „Dalej”

#let punkt(ic, c, bg, t) = karta(inset: (x: 6pt, y: 5pt))[
  #grid(
    columns: (auto, 1fr),
    column-gutter: 5pt,
    align: horizon,
    box(width: 0.65cm, height: 0.65cm, radius: 50%, fill: bg, align(center + horizon, ikona(ic, 0.4cm, c))),
    text(size: 8pt, t),
  )
]

#slide([M3 · Strona udostępnionego bonu], sub: [makieta w przeglądarce, bez logowania])[
  #grid(
    columns: (8.0cm, auto, 1fr),
    column-gutter: 0.25cm,
    align: horizon,
    box(radius: 6pt, clip: true, stroke: 0.6pt + kLine, image("ekrany/png/05_web_komputer.png", width: 8.0cm)),
    shot("04_web_telefon.png", height: 5.2cm),
    stack(
      spacing: 0.2cm,
      punkt("lock", kBlueText, kBlueLight)[bez logowania i bez instalacji],
      punkt("qr_code_2", kGreenText, kMint)[kody generuje przeglądarka],
      punkt("dns", kSunText, kSunLight)[serwer tylko: token, ważność, status],
    ),
  )
  #v(1fr)
  #block(width: 100%, fill: kInk, radius: 8pt, inset: (x: 10pt, y: 5.5pt), above: 0pt, below: 0pt)[
    #set text(fill: white, size: 9.5pt)
    #text(fill: kGreen, weight: "bold")[Dalej: M4 – MVP] #h(0.4em) działający rdzeń: Room, lista, kod, skaner
  ]
]
