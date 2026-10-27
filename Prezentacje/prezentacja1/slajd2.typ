#import "theme.typ": *

// Slajd 2 – M0: karta pomysłu + zespół + zrealizowane

#let osoba(inicjal, imie, rola, c) = grid(
  columns: (auto, 1fr),
  column-gutter: 5pt,
  align: horizon,
  num(inicjal, c: c, fg: if c == kAccent { kDark } else { white }, size: 0.62cm),
  {
    set par(leading: 0.35em)
    text(size: 9pt, weight: "bold", imie)
    linebreak()
    text(size: 8pt, fill: kGrey, rola)
  },
)

#let ok(body) = grid(
  columns: (auto, 1fr),
  column-gutter: 4pt,
  align: horizon,
  done(size: 0.36cm),
  text(size: 8pt, body),
)

#slide([M0 · Zespół i pomysł], sub: [Karta pomysłu + skład zespołu])[
  #grid(
    columns: (1.5fr, 1fr, auto),
    column-gutter: 0.35cm,
    callout([Karta pomysłu])[
      #set text(size: 8pt)
      #set par(leading: 0.4em)
      #text(weight: "bold", fill: kGreen)[Problem]#linebreak()
      Papierowe bony łatwo zgubić, zniszczyć lub przegapić ich termin ważności.
      #v(0.15em)
      #text(weight: "bold", fill: kGreen)[Grupa docelowa]#linebreak()
      Wszyscy użytkownicy systemu kaucyjnego.
      #v(0.15em)
      #text(weight: "bold", fill: kGreen)[Główne funkcje]#linebreak()
      skanowanie, sortowanie (sieć, data), kod kreskowy/QR, przypomnienia, zestawienie kwot, konta, udostępnianie linkiem
    ],
    callout([Skład zespołu], c: kDark)[
      #stack(
        spacing: 7pt,
        osoba("R", [Roch], [Product Owner + UI/UX], kGreen),
        osoba("K", [Kajtek], [architektura + dane], kDark),
        osoba("E", [Eryk], [AI/ML + hardware + QA], kViolet),
      )
    ],
    align(top, shot("01_logowanie.png", height: 3.7cm)),
  )
  #v(1fr)
  #block(width: 100%, fill: kBg, radius: 6pt, inset: (x: 7pt, y: 5pt), above: 0pt, below: 0pt)[
    #grid(
      columns: (auto, 0.8fr, 1.4fr),
      column-gutter: 8pt,
      row-gutter: 4pt,
      align: horizon,
      grid.cell(rowspan: 2, text(size: 9pt, weight: "bold", fill: kGreen)[Zrealizowane]),
      ok[karta pomysłu (koncept)],
      ok[repozytorium: github.com/rochmir/KaucjuszAPP],
      ok[skład zespołu i podział ról],
      ok[prezentacja wstępna, makiety 8 ekranów],
    )
  ]
]
