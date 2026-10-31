#import "theme.typ": *

// Slajd 6 – M3: ekrany aplikacji + co dalej

#let podpis(t) = text(size: 8pt, fill: kMuted, t)

#slide([M3 · Ekrany aplikacji], sub: [prototyp w toku])[
  #grid(
    columns: (auto, 1fr),
    column-gutter: 0.5cm,
    grid(
      columns: 3,
      column-gutter: 0.25cm,
      row-gutter: 0.1cm,
      align: center,
      shot("01_portfel.png", height: 5.4cm),
      shot("02_bon.png", height: 5.4cm),
      shot("03_sprawdz_dane.png", height: 5.4cm),
      podpis[portfel], podpis[bon z kodem], podpis[sprawdź dane],
    ),
    {
      set text(size: 8.5pt)
      stack(
        spacing: 0.2cm,
        karta[
          #text(weight: "bold", fill: kGreenText)[Teraz]
          #v(0.1em)
          #set par(leading: 0.4em)
          user flow: dodanie bonu, użycie przy kasie, udostępnienie
        ],
        karta[
          #text(weight: "bold", fill: kGreenText)[Prototyp]
          #v(0.1em)
          #set par(leading: 0.4em)
          makiety low-fi, potem klikalny w Figmie, design system z trybem ciemnym
        ],
        karta(emph: true)[
          #text(weight: "bold", fill: kGreenText)[Testy]
          #v(0.1em)
          #set par(leading: 0.4em)
          3–5 osób, poprawki, konsultacja skanera z Erykiem
        ],
      )
    },
  )
]
