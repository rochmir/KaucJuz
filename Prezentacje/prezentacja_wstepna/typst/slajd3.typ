#import "theme.typ": *

// ---------- lokalne pomocnicze ----------

// węzeł diagramu w pozycji bezwzględnej (cm)
#let pnode(x, y, w, h, body, fill: kLight, stroke: 0.8pt + kGreen, fg: kDark, bold: false) = place(
  dx: x * 1cm,
  dy: y * 1cm,
  box(
    width: w * 1cm,
    height: h * 1cm,
    fill: fill,
    stroke: stroke,
    radius: 5pt,
    inset: (x: 3pt, y: 2pt),
    align(center + horizon, {
      set par(leading: 0.4em)
      text(size: 9pt, fill: fg, weight: if bold { "bold" } else { "regular" }, body)
    }),
  ),
)

// strzałka z (x1, y1) do (x2, y2) w cm
#let parr(x1, y1, x2, y2, c: kGrey) = {
  let dx = x2 - x1
  let dy = y2 - y1
  let len = calc.sqrt(dx * dx + dy * dy)
  let ux = dx / len
  let uy = dy / len
  let L = 0.16
  let W = 0.075
  let bx = x2 - ux * L
  let by = y2 - uy * L
  place(line(start: (x1 * 1cm, y1 * 1cm), end: (bx * 1cm, by * 1cm), stroke: 0.9pt + c))
  place(polygon(
    fill: c,
    (x2 * 1cm, y2 * 1cm),
    ((bx - uy * W) * 1cm, (by + ux * W) * 1cm),
    ((bx + uy * W) * 1cm, (by - ux * W) * 1cm),
  ))
}

#let sl(body) = text(size: 7pt, weight: "regular", body)

// krok planu
#let step(t, c, fg: white) = box(
  width: 100%,
  height: 0.62cm,
  fill: c,
  radius: 5pt,
  align(center + horizon, text(size: 9pt, weight: "bold", fill: fg, t)),
)
#let sarr = text(fill: kGrey.lighten(30%), size: 10pt)[$arrow.r$]
#let sdesc(body) = text(size: 7.5pt, fill: kGrey, body)
#let phase(t, c, fc) = {
  stack(spacing: 2.5pt, line(length: 100%, stroke: 1.6pt + c), text(size: 7.5pt, weight: "bold", fill: fc, t))
}

// ---------- slajd ----------
#slide("Pod maską i plan", sub: "Architektura, AI i etapy prac")[
  // --- architektura ---
  #block(width: 100%, height: 2.45cm, above: 0pt, below: 0.28cm)[
    // ramka serwera
    #place(dx: 6.85cm, dy: 0.32cm, box(
      width: 7.35cm,
      height: 2.13cm,
      radius: 8pt,
      stroke: (paint: kGrey, dash: "dashed", thickness: 0.6pt),
    ))
    #place(dx: 6.85cm, dy: -0.02cm, box(width: 7.35cm, align(center, text(size: 7.5pt, fill: kGrey)[serwer domowy / VPS])))

    #pnode(0, 0.12, 3.1, 1.0, fill: kDark, stroke: none, fg: white)[Aplikacja mobilna \ #sl[skaner, portfel]]
    #pnode(0, 1.4, 3.1, 0.95, fill: kAccent, stroke: none, bold: true)[Strona WWW \ #sl[udostępnione bony]]
    #pnode(3.9, 0.62, 2.45, 1.2, fill: white, stroke: 1pt + kAccent)[Tunel Cloudflare \ #sl[HTTPS]]
    #pnode(7.15, 0.62, 2.75, 1.2)[Serwer API \ #sl[REST, logowanie, \ udostępnianie]]
    #pnode(11.05, 0.5, 2.85, 0.82)[Baza danych \ #sl[bony, konta]]
    #pnode(11.05, 1.45, 2.85, 0.82, fill: kViolet.lighten(90%), stroke: 0.8pt + kViolet, fg: kViolet.darken(30%))[LLM \ #sl[lokalny / API]]

    #parr(3.1, 0.62, 3.9, 1.02)
    #parr(3.1, 1.875, 3.9, 1.42)
    #parr(6.35, 1.22, 7.15, 1.22)
    #parr(9.9, 1.0, 11.05, 0.91)
    #parr(9.9, 1.44, 11.05, 1.86)
  ]

  // --- AI ---
  #block(width: 100%, fill: kViolet.lighten(92%), radius: 4pt, inset: (x: 6pt, y: 4pt), above: 0pt, below: 0.25cm)[
    #set text(size: 8.5pt)
    #text(fill: kViolet.darken(20%), weight: "bold")[AI:]
    OCR + mały LLM: tekst bonu #sym.arrow.r JSON (sieć, kwota, daty)
    #h(1fr) #text(fill: kGrey)[z walidacją i ręczną poprawką]
  ]

  // --- plan realizacji ---
  #grid(
    columns: (1fr, 0.42cm, 1fr, 0.42cm, 1fr, 0.42cm, 1fr),
    row-gutter: 3pt,
    align: center + horizon,
    step("1. Fundamenty", kDark), sarr,
    step("2. Portfel bonów", kGreen), sarr,
    step("3. Skanowanie", color.mix((kGreen, 70%), (kAccent, 30%))), sarr,
    step("4. Udostępnianie", kAccent, fg: kDark),
    sdesc[baza, API, tunel, konta], [],
    sdesc[dodawanie, lista, kod QR], [],
    sdesc[OCR + LLM, przypomnienia], [],
    sdesc[linki, bony grupowe],
    grid.cell(colspan: 3, inset: (top: 2pt), phase("MVP", kGreen.lighten(30%), kGreen)),
    [],
    grid.cell(colspan: 3, inset: (top: 2pt), phase("pełna wersja", kAccent, kAccent.darken(25%))),
  )

  // --- zamknięcie ---
  #v(1fr)
  #block(width: 100%, fill: kDark, radius: 6pt, inset: (x: 10pt, y: 5.5pt), above: 0pt, below: 0pt)[
    #set text(fill: white, size: 10.5pt)
    #text(fill: kAccent, weight: "bold")[Kaucjusz] – żaden bon kaucyjny więcej nie przepadnie.
    #h(1fr)
    #text(fill: kAccent, weight: "bold", size: 11pt)[Pytania?]
  ]
]
