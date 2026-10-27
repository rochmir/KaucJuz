// Kaucjusz – wspólny motyw slajdów (odwzorowanie motywu Beamer z prezentacja.tex)
// Wymiary i rozmiary jak w Beamerze: strona 16 × 9 cm, tekst 11 pt, Latin Modern Sans.

// ---------- kolory ----------
#let kGreen = rgb("#1B8A5A")
#let kDark = rgb("#0F3D2E")
#let kLight = rgb("#E6F4EC")
#let kAccent = rgb("#F2B705")
#let kRed = rgb("#D64545")
#let kGrey = rgb("#6B7680")
#let kBg = rgb("#F6F8F7")
#let kViolet = rgb("#5B3CC4")

#let PW = 16cm
#let PH = 9cm

// ścieżka liczona względem tego pliku
#let shots = "../prezentacja_wstepna/ekrany/png/"

// ---------- motyw ----------
#let theme(body) = {
  set document(title: "Kaucjusz – kamienie milowe M0–M1")
  set page(
    width: PW,
    height: PH,
    margin: (x: 0.9cm, top: 0.55cm, bottom: 0.8cm),
    footer-descent: 35%,
    footer: context {
      set text(size: 8pt, fill: kGrey)
      grid(
        columns: (1fr, auto),
        [#text(fill: kGreen, weight: "bold")[Kaucjusz] #h(0.15em)·#h(0.15em) kamienie milowe M0–M1],
        [#counter(page).display() / #counter(page).final().first()],
      )
    },
  )
  set text(font: "Latin Modern Sans", size: 11pt, lang: "pl", fill: kDark)
  set par(leading: 0.55em)
  set block(breakable: false)
  set list(
    marker: box(baseline: -0.12em, polygon(fill: kGreen, (0pt, 0pt), (0.42em, 0.24em), (0pt, 0.48em))),
    body-indent: 0.5em,
    spacing: 0.6em,
  )
  set enum(numbering: n => text(fill: kGreen, weight: "bold", str(n) + "."))
  body
}

// ---------- slajd z tytułem (jak frametitle w Beamerze) ----------
#let slide(title, sub: none, body) = {
  pagebreak(weak: true)
  block(width: 100%, below: 0.7em)[
    #text(size: 14.4pt, weight: "bold", fill: kDark, title)
    #if sub != none {
      linebreak()
      text(size: 11pt, fill: kGrey, sub)
    }
    #v(-0.15em)
    #box(width: 2.2em, height: 2.5pt, fill: kAccent)
  ]
  body
}

// ---------- komponenty ----------

// makieta ekranu – sam obraz, bez obramowania
#let shot(f, height: 6cm) = image(shots + f, height: height)

// blok Beamera [rounded]: zielony nagłówek, jasne tło
#let callout(title, body, c: kGreen) = block(width: 100%, radius: 4pt, clip: true, spacing: 0pt)[
  #block(width: 100%, fill: c, inset: (x: 6pt, y: 4pt), below: 0pt)[#text(fill: white, weight: "bold", title)]
  #block(width: 100%, fill: kLight, inset: (x: 6pt, y: 5pt), above: 0pt)[#body]
]

// \etykieta – kolorowa plakietka
#let tag(t, c: kGreen) = box(
  fill: c.lighten(85%),
  radius: 3pt,
  inset: (x: 2.5pt, y: 2pt),
  outset: (y: 0.5pt),
  text(size: 8pt, weight: "bold", fill: c.darken(20%), t),
)

// kółko z numerem
#let num(n, c: kGreen, fg: white, size: 0.7cm) = box(
  width: size,
  height: size,
  radius: 50%,
  fill: c,
  align(center + horizon, text(fill: fg, weight: "bold", size: 10pt, str(n))),
)

// \feature – kafelek funkcji
#let feature(n, title, desc, c: kGreen) = block(width: 100%, fill: kBg, radius: 8pt, inset: 6pt)[
  #num(n, c: c, fg: if c == kAccent { kDark } else { white })
  #v(0.15em)
  #text(size: 9pt)[#text(weight: "bold", title) \ #desc]
]

// węzły diagramów (style box / darkbox / aibox / yellowbox z TikZ)
#let nbox(body, fill: kLight, stroke: 0.8pt + kGreen, fg: kDark, bold: false, w: auto) = box(
  width: w,
  fill: fill,
  stroke: stroke,
  radius: 4pt,
  inset: (x: 5pt, y: 4pt),
  align(center, text(size: 9.5pt, fill: fg, weight: if bold { "bold" } else { "regular" }, body)),
)
#let darkbox(body, w: auto) = nbox(body, fill: kDark, stroke: none, fg: white, w: w)
#let aibox(body, w: auto) = nbox(body, fill: kViolet.lighten(90%), stroke: 0.8pt + kViolet, fg: kViolet.darken(30%), w: w)
#let yellowbox(body, w: auto) = nbox(body, fill: kAccent, stroke: none, fg: kDark, bold: true, w: w)

// mały podpis w węźle (\scriptsize)
#let small(body) = text(size: 7.5pt, weight: "regular", body)

// strzałka
#let arr = text(fill: kGrey, size: 12pt)[$arrow.r$]

// ---------- dodatki: znaczek „zrobione” ----------
// kółko z zaznaczeniem (check rysowany liniami, bez zależności od glifów)
#let done(size: 0.42cm, c: kGreen) = box(
  width: size,
  height: size,
  radius: 50%,
  fill: c,
  {
    let s = size / 100
    place(top + left, line(start: (28 * s, 52 * s), end: (44 * s, 67 * s), stroke: (paint: white, thickness: 1.3pt, cap: "round")))
    place(top + left, line(start: (44 * s, 67 * s), end: (72 * s, 34 * s), stroke: (paint: white, thickness: 1.3pt, cap: "round")))
  },
)
