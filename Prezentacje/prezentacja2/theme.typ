// Kaucjusz – motyw slajdów „obieg”: żywa zieleń, miękkie karty bez ramek, tusz do tekstu.
// Strona 16 × 9 cm, czcionka Lato (katalog fonts/), ikony Material Symbols Rounded (assets/ikony/).
// Na żywej zieleni i słońcu tekst jest zawsze tuszem, nigdy białym.

// ---------- kolory (jasny) ----------
#let kBg = rgb("#F3F9F6")        // tło
#let kPaper = rgb("#FFFFFF")     // powierzchnia
#let kInk = rgb("#0C2419")       // tusz (tekst)
#let kMuted = rgb("#587066")     // tekst pomocniczy
#let kLine = rgb("#E2ECE7")      // linia
#let kGreen = rgb("#16D67A")     // zieleń żywa (wypełnienia)
#let kTeal = rgb("#0FC7A0")      // turkus (koniec gradientu)
#let kGreenText = rgb("#007A47") // zieleń do tekstu
#let kMint = rgb("#DDF9EB")      // mięta
#let kSun = rgb("#FFC22E")       // słońce
#let kSunLight = rgb("#FFF3CF")
#let kSunText = rgb("#8A5A00")
#let kCoral = rgb("#FF5C5C")     // koral
#let kCoralLight = rgb("#FFE6E4")
#let kCoralText = rgb("#C4202B")
#let kBlue = rgb("#2E7BFF")      // błękit (udostępnione, linki)
#let kBlueLight = rgb("#E3EEFF")
#let kBlueText = rgb("#1B5FD0")
#let kLogoGreen = rgb("#00A862") // ramka logo na jasnym tle
// ---------- kolory (ciemny) ----------
#let kNight = rgb("#0B1712")
#let kNightSurface = rgb("#14241C")
#let kNightText = rgb("#EFFAF4")
#let kNightMuted = rgb("#9DB5A9")
#let kNightGreen = rgb("#2BE58C")
#let kNightMint = rgb("#123B29")
#let kNightSun = rgb("#FFCF5C")
#let kNightCoral = rgb("#FF8A80")
#let kNightBlue = rgb("#7AB0FF")

#let kGrad = gradient.linear(kGreen, kTeal, angle: 20deg)

#let PW = 16cm
#let PH = 9cm

// ścieżki liczone względem tego pliku
#let shots = "ekrany/png/"

// ---------- ikony (Material Symbols Rounded, Apache 2.0) ----------
#let ikona(name, size, c) = image(
  bytes(read("assets/ikony/" + name + ".svg").replace("<svg ", "<svg fill=\"" + c.to-hex() + "\" ")),
  format: "svg",
  height: size,
)

// ikona w linii tekstu
#let ik(name, c: kInk, size: 0.4cm) = box(baseline: 0.12 * size, ikona(name, size, c))

// ---------- motyw ----------
#let theme(body) = {
  set document(title: "Kaucjusz – kamienie milowe M2–M3")
  set page(
    width: PW,
    height: PH,
    fill: kBg,
    margin: (x: 0.9cm, top: 0.45cm, bottom: 0.7cm),
    footer-descent: 35%,
    footer: context {
      set text(size: 8pt, fill: kMuted)
      grid(
        columns: (1fr, auto),
        [#text(fill: kInk, weight: "black")[Kaucjusz] #h(0.2em)·#h(0.2em) kamienie milowe M2–M3],
        [#counter(page).display() / #counter(page).final().first()],
      )
    },
  )
  set text(font: "Lato", size: 10pt, lang: "pl", fill: kInk)
  set par(leading: 0.5em)
  set block(breakable: false, spacing: 0.35em)
  set par(spacing: 0.35em)
  set list(
    marker: box(baseline: -0.1em, polygon(fill: kGreenText, (0pt, 0pt), (0.42em, 0.24em), (0pt, 0.48em))),
    body-indent: 0.5em,
    spacing: 0.5em,
  )
  body
}

// krótka strzałka pod tytułem (żywa zieleń)
#let strzalka(w: 1.5cm, c: kGreen) = {
  // trzon i grot jako jeden wielokąt, żeby zawsze leżały na jednej osi
  let wys = 7.2pt // wysokość grotu
  let t = 2.2pt // grubość trzonu
  let g = 7pt // długość grotu
  box(width: w, height: wys, place(top + left, polygon(
    fill: c,
    (0pt, (wys - t) / 2),
    (w - g, (wys - t) / 2),
    (w - g, 0pt),
    (w, wys / 2),
    (w - g, wys),
    (w - g, (wys + t) / 2),
    (0pt, (wys + t) / 2),
  )))
}

// ---------- slajd z tytułem ----------
#let slide(title, sub: none, body) = {
  pagebreak(weak: true)
  block(width: 100%, below: 0.3em)[
    #text(size: 14.4pt, weight: "bold", fill: kInk, title)
    #if sub != none {
      h(0.5em)
      text(size: 9pt, fill: kMuted, sub)
    }
    #v(0.4em)
    #strzalka()
  ]
  body
}

// ---------- komponenty ----------
#let shot(f, height: 6cm) = image(shots + f, height: height)

// karta: biała, bez obrysu, promień 8 pt; wyróżniona = mięta
#let karta(body, emph: false, fill: none, inset: (x: 7pt, y: 6pt), w: 100%) = block(
  width: w,
  fill: if fill != none { fill } else if emph { kMint } else { kPaper },
  radius: 8pt,
  inset: inset,
  above: 0pt,
  below: 0pt,
  body,
)

// callout: karta z nagłówkiem
#let callout(title, body, emph: false, c: kGreenText) = karta(emph: emph)[
  #text(size: 9pt, weight: "bold", fill: c, title)
  #v(0.2em)
  #body
]

// plakietka
#let tag(t, c: kGreenText, bg: kMint) = box(
  fill: bg,
  radius: 20pt,
  inset: (x: 5pt, y: 2pt),
  outset: (y: 0.5pt),
  text(size: 8pt, weight: "bold", fill: c, t),
)

// status = kolor + ikona + słowo, miękka pigułka
#let status(kind) = {
  let (ic, c, bg, t) = if kind == "aktywny" { ("check_circle", kGreenText, kMint, "aktywny") } else if kind == "konczy" { ("schedule", kSunText, kSunLight, "kończy się") } else if kind == "udostepnione" { ("share", kBlueText, kBlueLight, "udostępnione") } else { ("warning", kCoralText, kCoralLight, "przeterminowany") }
  box(fill: bg, radius: 20pt, inset: (x: 5pt, y: 2pt), outset: (y: 0.5pt), {
    ik(ic, c: c, size: 0.3cm)
    h(0.15em)
    text(size: 8pt, weight: "bold", fill: c, t)
  })
}

// kółko z numerem / inicjałem (tekst tuszem na żywej zieleni)
#let num(n, c: kGreen, fg: kInk, size: 0.6cm) = box(
  width: size,
  height: size,
  radius: 50%,
  fill: c,
  align(center + horizon, text(fill: fg, weight: "bold", size: 9pt, str(n))),
)

// awatar sieci: koło z inicjałem w kolorze marki
#let awatar(ch, c, size: 0.6cm) = box(
  width: size,
  height: size,
  radius: 50%,
  fill: c,
  align(center + horizon, text(fill: white, weight: "black", size: 9pt, ch)),
)

// znaczek „zrobione”
#let done(size: 0.42cm, c: kGreenText) = box(baseline: 0.1 * size, ikona("check_circle", size, c))

// węzły diagramów: wypełnienia zamiast obrysów
#let nbox(body, fill: kPaper, fg: kInk, bold: false, w: auto, inset: (x: 4pt, y: 4pt)) = box(
  width: w,
  fill: fill,
  radius: 8pt,
  inset: inset,
  align(center, text(size: 8.5pt, fill: fg, weight: if bold { "bold" } else { "regular" }, body)),
)
// węzeł wyróżniony (sieć własna): gradient zieleni, tekst tuszem
#let aibox(body, w: auto) = nbox(body, fill: kGrad, fg: kInk, bold: true, w: w)

#let small(body) = text(size: 8pt, weight: "regular", fill: kMuted, body)

// strzałka między węzłami
#let arr(c: kMuted) = ikona("arrow_forward", 0.38cm, c)
