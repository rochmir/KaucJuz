#import "theme.typ": *

// Slajd 5 – M3: motyw „obieg” (logo, kolory, czcionka, ikony, statusy)

#let probka(c, nazwa, hex, fg: kInk) = box(width: 1.75cm, {
  box(width: 100%, height: 0.4cm, fill: c, radius: 8pt)
  v(0.1em)
  text(size: 8pt, weight: "bold", nazwa)
  linebreak()
  text(size: 8pt, fill: kMuted, hex)
})

#slide([M3 · Nowy motyw: „obieg”], sub: [żywa zieleń, miękkie karty, tusz])[
  #grid(
    columns: (auto, auto, auto, 1fr),
    column-gutter: 0.4cm,
    align: horizon,
    {
      box(fill: white, radius: 8pt, inset: 4pt, image("assets/znak_kaucja_referencja.png", height: 1.1cm))
      v(0.1em)
      small[znak ustawowy; źródło: gov.pl]
    },
    arr(),
    image("assets/logo.svg", height: 1.2cm),
    {
      set text(size: 8.5pt)
      set par(leading: 0.4em)
      [Inspiracja, nie kopia: zaokrąglona ramka, ta sama pętla strzałek, napis „Kaucjusz” zamiast „KAUCJA” i kwoty.]
    },
  )
  #v(0.1cm)
  #grid(
    columns: (auto, 1fr),
    column-gutter: 0.5cm,
    grid(
      columns: (auto,) * 4,
      column-gutter: 0.15cm,
      row-gutter: 0.12cm,
      probka(kInk, "tusz", "#0C2419"),
      probka(kGreen, "zieleń", "#16D67A"),
      probka(kTeal, "turkus", "#0FC7A0"),
      probka(kMint, "mięta", "#DDF9EB"),
      probka(kSun, "słońce", "#FFC22E"),
      probka(kCoral, "koral", "#FF5C5C"),
      probka(kBlue, "błękit", "#2E7BFF"),
      probka(kNight, "tło ciemne", "#0B1712"),
    ),
    {
      text(size: 8pt, fill: kMuted)[Czcionka: Lato (Black tylko kwoty i logo)]
      linebreak()
      text(size: 16pt, weight: "black")[97,50 zł]
      text(size: 11pt, weight: "bold")[ Bold · ]
      text(size: 10pt)[Regular]
      v(0.08cm)
      text(size: 8pt, fill: kMuted)[Ikony: Material Symbols Rounded]
      v(0.1em)
      stack(dir: ltr, spacing: 0.2cm, ..("account_balance_wallet", "document_scanner", "qr_code_2", "notifications", "share", "bar_chart").map(n => ikona(n, 0.5cm, kInk)))
      v(0.08cm)
      text(size: 8pt, fill: kMuted)[Sieci: awatar w kolorze marki]
      h(0.2cm)
      box(stack(dir: ltr, spacing: 0.1cm, awatar("B", rgb("#E30613")), awatar("L", rgb("#0050AA")), awatar("K", rgb("#E10915")), awatar("Ż", rgb("#00843D"))))
    },
  )
  #v(1fr)
  #karta(inset: (x: 8pt, y: 3pt))[
    #set text(size: 8.5pt)
    #status("aktywny") #h(0.1cm) #status("konczy") #h(0.1cm) #status("przeterminowany") #h(0.1cm) #status("udostepnione") #h(0.2cm) kolor + ikona + słowo
  ]
]
