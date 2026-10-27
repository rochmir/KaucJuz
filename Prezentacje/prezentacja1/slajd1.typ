#import "theme.typ": *

// Slajd 1 – strona tytułowa + oś kamieni milowych
#let logoSize = 2.3cm
#let logoX = 2.9cm - logoSize / 2
#let logoY = PH / 2 - 1.5cm - logoSize / 2

// jeden węzeł osi: kółko z etykietą
#let ms(i, state) = {
  let w = 0.62cm
  let body = if state == "done" {
    box(width: w, height: w, radius: 50%, fill: kAccent, align(center + horizon, text(size: 7.5pt, weight: "bold", fill: kDark, "M" + str(i))))
  } else if state == "next" {
    box(width: w, height: w, radius: 50%, stroke: 1.4pt + kAccent, align(center + horizon, text(size: 7.5pt, weight: "bold", fill: kAccent, "M" + str(i))))
  } else {
    box(width: w, height: w, radius: 50%, stroke: 0.7pt + white.transparentize(50%), align(center + horizon, text(size: 7.5pt, fill: white.transparentize(30%), "M" + str(i))))
  }
  body
}

#page(margin: 0pt, footer: none, header: none, fill: kDark)[
  #place(top + left, polygon(
    fill: kGreen,
    (0cm, 0cm),
    (9.5cm, 0cm),
    (5.5cm, PH),
    (0cm, PH),
  ))

  #place(top + left, dx: logoX, dy: logoY, box(
    width: logoSize,
    height: logoSize,
    radius: 14pt,
    fill: kAccent,
    align(center + horizon, text(size: 48pt, weight: "bold", fill: kDark, "K")),
  ))

  #place(top + left, dx: logoX + logoSize + 0.6cm, dy: logoY + 0.12cm, stack(
    spacing: 0.32cm,
    text(size: 40pt, weight: "bold", fill: white, "Kaucjusz"),
    block(width: 6.5cm, {
      set par(leading: 0.4em)
      text(size: 14.4pt, fill: white)[Postęp prac: \ kamienie milowe M0 i M1]
    }),
  ))

  // zespół, prowadzący, data
  #place(top + left, dx: 1.3cm, dy: 5.05cm, stack(
    spacing: 0.22cm,
    block(width: 9.5cm, {
      set text(size: 10pt)
      text(weight: "bold", fill: white)[Roch · Kajtek · Eryk]
      linebreak()
      text(fill: white.transparentize(20%))[Prowadzący: inż. Dominik Ciura]
    }),
    text(size: 10pt, fill: kAccent, weight: "bold", "Październik 2026"),
  ))

  // oś kamieni milowych
  #place(top + left, dx: 1.3cm, dy: 6.65cm, {
    let n = 9
    let gap = 0.42cm
    block(width: 9.3cm, {
      grid(
        columns: (auto,) * n,
        column-gutter: gap,
        align: center,
        ..range(n).map(i => ms(i, if i < 2 { "done" } else if i == 2 { "next" } else { "todo" })),
      )
    })
    v(0.1cm)
    grid(
      columns: (auto, auto),
      column-gutter: 0.6cm,
      align: horizon,
      box[#box(baseline: 0.1cm, done(size: 0.38cm, c: kAccent)) #h(0.1cm) #text(size: 8pt, fill: white)[M0, M1 – zrealizowane]],
      text(size: 8pt, fill: kAccent)[Następny: M2 Architektura],
    )
  })

  #place(right + horizon, dx: -0.9cm, shot("02_portfel.png", height: 8cm))
]
