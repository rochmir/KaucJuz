#import "theme.typ": *

// Slajd 1 – tytułowy (ciemny) + oś kamieni milowych

// jeden węzeł osi
#let ms(i, state) = {
  let w = 0.62cm
  if state == "done" {
    box(width: w, height: w, radius: 50%, fill: kNightGreen, align(center + horizon, text(size: 8pt, weight: "black", fill: kNight, "M" + str(i))))
  } else if state == "current" {
    box(width: w, height: w, radius: 50%, fill: kGreen, stroke: 2pt + white, align(center + horizon, text(size: 8pt, weight: "black", fill: kNight, "M" + str(i))))
  } else if state == "opt" {
    box(width: w, height: w, radius: 50%, stroke: (paint: kNightGreen, thickness: 1.2pt, dash: "dashed"), align(center + horizon, text(size: 8pt, weight: "bold", fill: kNightGreen, "M" + str(i))))
  } else {
    box(width: w, height: w, radius: 50%, stroke: 0.7pt + white.transparentize(60%), align(center + horizon, text(size: 8pt, fill: white.transparentize(40%), "M" + str(i))))
  }
}

#page(margin: 0pt, footer: none, header: none, fill: kNight)[
  // duży zielony panel z prawej, na nim makieta
  #place(top + right, rect(width: 5.6cm, height: PH, fill: kGrad))
  #place(top + right, dx: 0.5cm, dy: -1.1cm, image("assets/petla.svg", width: 6.4cm))

  #place(top + left, dx: 1.1cm, dy: 1.0cm, image("assets/logo_ciemne.svg", width: 5.6cm))

  #place(top + left, dx: 1.1cm, dy: 3.85cm, block(width: 9.4cm, {
    set par(leading: 0.4em)
    text(size: 17pt, weight: "bold", fill: kNightText)[Postęp prac: \ kamienie milowe M2 i M3]
  }))

  #place(top + left, dx: 1.1cm, dy: 5.3cm, block(width: 9.4cm, {
    set text(size: 10pt, fill: kNightText)
    text(weight: "bold")[Roch · Kajtek · Eryk]
    linebreak()
    text(fill: kNightMuted)[Aplikacje mobilne, TIN, sem. 5, Politechnika Wrocławska]
    linebreak()
    text(fill: kNightMuted)[Prowadzący: inż. Dominik Ciura]
  }))

  // oś M0–M8
  #place(top + left, dx: 1.1cm, dy: 6.75cm, {
    let n = 9
    grid(
      columns: (auto,) * n,
      column-gutter: 0.3cm,
      align: center,
      ..range(n).map(i => ms(i, if i < 2 { "done" } else if i == 2 { "current" } else if i == 3 { "opt" } else { "todo" })),
    )
    v(0.25cm)
    set text(size: 8pt, fill: kNightText)
    grid(
      columns: (auto, auto, auto),
      column-gutter: 0.35cm,
      [#box(baseline: 20%, circle(radius: 3pt, fill: kNightGreen)) M0, M1: gotowe],
      [#box(baseline: 20%, circle(radius: 3pt, fill: kGreen, stroke: 1.2pt + white)) M2: aktualny, obowiązkowo],
      [#box(baseline: 20%, circle(radius: 3pt, stroke: (paint: kNightGreen, dash: "dashed"))) M3: dodatkowo],
    )
  })

  #place(right + horizon, dx: -0.9cm, shot("01_portfel.png", height: 7.7cm))
]
