#import "theme.typ": *

// Slajd 1 – strona tytułowa (odwzorowanie ramki tytułowej z prezentacja.tex)
#let logoSize = 2.3cm
#let logoX = 2.9cm - logoSize / 2          // środek logo: west + 2.9 cm
#let logoY = PH / 2 - 0.9cm - logoSize / 2 // środek logo: 0.9 cm nad środkiem

#page(margin: 0pt, footer: none, header: none, fill: kDark)[
  // zielony ukośny klin po lewej
  #place(top + left, polygon(
    fill: kGreen,
    (0cm, 0cm),
    (9.5cm, 0cm),
    (5.5cm, PH),
    (0cm, PH),
  ))

  // logo „K”
  #place(top + left, dx: logoX, dy: logoY, box(
    width: logoSize,
    height: logoSize,
    radius: 14pt,
    fill: kAccent,
    align(center + horizon, text(size: 48pt, weight: "bold", fill: kDark, "K")),
  ))

  // nazwa + hasło
  #place(top + left, dx: logoX + logoSize + 0.6cm, dy: logoY + 0.12cm, stack(
    spacing: 0.32cm,
    text(size: 40pt, weight: "bold", fill: white, "Kaucjusz"),
    block(width: 6.5cm, {
      set par(leading: 0.4em)
      text(size: 14.4pt, fill: white)[Wszystkie bony kaucyjne \ w jednym miejscu]
    }),
  ))

  // haczyk – problem w dwóch zdaniach
  #place(bottom + left, dx: 1.3cm, dy: -0.95cm, stack(
    spacing: 0.32cm,
    block(width: 9.5cm, {
      set par(leading: 0.45em)
      set text(size: 10pt)
      text(fill: white.transparentize(20%))[Papierowe bony giną, blakną i przepadają – a~z~nimi kaucja.]
      linebreak()
      text(weight: "bold", fill: white)[Kaucjusz trzyma je w telefonie.]
    }),
    text(size: 10pt, fill: kAccent, weight: "bold", "Październik 2026"),
  ))

  // makieta ekranu portfela
  #place(right + horizon, dx: -0.9cm, shot("02_portfel.png", height: 8cm))
]
