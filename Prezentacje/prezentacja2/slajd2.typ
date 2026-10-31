#import "theme.typ": *

// Slajd 2 – M2 Architektura, zasada „najpierw klient”

#let warstwa(ic, nazwa, opis) = nbox(w: 1.6cm, fill: kBg, {
  ikona(ic, 0.45cm, kGreenText)
  v(0.1em)
  text(weight: "bold", size: 8.5pt, nazwa)
  linebreak()
  small(opis)
})

#let obowiazek(n, t) = grid(
  columns: (auto, 1fr),
  column-gutter: 4pt,
  align: horizon,
  num(n, c: kSun, size: 0.45cm),
  text(size: 8pt, t),
)

#slide([M2 · Architektura], sub: [najpierw klient: propozycja do zatwierdzenia w ADR])[
  #grid(
    columns: (9.0cm, 0.9cm, 1fr),
    align: horizon,
    karta(inset: 7pt)[
      #text(size: 8pt, weight: "bold", fill: kGreenText)[TELEFON: OCR, sieć, reguły, statusy, statystyki, kody]
      #v(0.15cm)
      #grid(
        columns: (auto, auto, auto, auto, auto, auto, auto),
        column-gutter: 0.08cm,
        align: horizon,
        warstwa("visibility", [Compose], [Material 3]),
        arr(),
        warstwa("edit", [ViewModel], [stan ekranu]),
        arr(),
        warstwa("sell", [Repository], [jedno źródło]),
        arr(),
        stack(
          spacing: 0.12cm,
          nbox(w: 1.6cm, fill: kMint)[#ik("database", c: kGreenText) #text(weight: "bold")[Room] \ #small[offline]],
          nbox(w: 1.6cm, fill: kBlueLight)[#ik("cloud_sync", c: kBlueText) #text(weight: "bold")[API] \ #small[synchr.]],
        ),
      )
      #v(0.15cm)
      #karta(fill: kMint, inset: (x: 5pt, y: 4pt))[
        #text(size: 8pt, weight: "bold")[#ik("memory", size: 0.36cm, c: kGreenText) Moduł ML na urządzeniu] #h(0.3em) #small[bez chmury i klucza API]
        #v(0.15cm)
        #grid(
          columns: (auto, auto, auto, auto, auto, auto, auto),
          column-gutter: 0.06cm,
          align: horizon,
          nbox[CameraX],
          arr(),
          nbox[ML Kit \ OCR + kod],
          arr(),
          aibox(w: 1.9cm)[własna sieć],
          arr(),
          nbox[parser],
        )
      ]
    ],
    align(center, stack(spacing: 0.1cm, text(size: 8pt, fill: kMuted)[online], arr())),
    stack(
      spacing: 0.25cm,
      karta(fill: kBlueLight, inset: (x: 7pt, y: 5pt))[
        #text(size: 8pt, weight: "bold", fill: kBlueText)[#ik("share", c: kBlueText, size: 0.36cm) PRZEGLĄDARKA]
        #v(0.1em)
        #text(size: 8pt)[strona statyczna: kody i przełączanie bonów u odbiorcy]
      ],
      karta(fill: kSunLight, inset: (x: 7pt, y: 5pt))[
        #text(size: 8pt, weight: "bold", fill: kSunText)[#ik("dns", c: kSunText, size: 0.36cm) SERWER: tylko to]
        #v(0.2em)
        #stack(
          spacing: 0.15cm,
          obowiazek(1, [konta i logowanie]),
          obowiazek(2, [kopia i synchronizacja]),
          obowiazek(3, [linki: token, ważność]),
          obowiazek(4, [wspólny status bonu]),
        )
      ],
    ),
  )
  #v(1fr)
  #block(width: 100%, fill: kInk, radius: 8pt, inset: (x: 9pt, y: 5pt), above: 0pt, below: 0pt)[
    #set text(size: 8.5pt, fill: white)
    #text(fill: kGreen, weight: "bold")[Najpierw klient:] na serwerze tylko to, czego klient nie zrobi sam i wiarygodnie.
  ]
]
