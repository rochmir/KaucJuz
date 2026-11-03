// KaucJuż – źródło logo (etykieta z pętlą strzałek, zainspirowana polskim znakiem kaucji)
// Eksport (z katalogu prezentacja2/):
//   typst compile --font-path fonts --input variant=jasne  assets/logo_src.typ assets/logo.svg        --format svg
//   typst compile --font-path fonts --input variant=ciemne assets/logo_src.typ assets/logo_ciemne.svg --format svg
//   typst compile --font-path fonts --input variant=ikona  assets/logo_src.typ assets/ikona.svg       --format svg
//   typst compile --font-path fonts --input variant=petla  assets/logo_src.typ assets/petla.svg       --format svg  (znak wodny)
//   typst compile --font-path fonts --input variant=napis  assets/logo_src.typ assets/napis.svg       --format svg  (sam napis, ten sam układ 128×60 co logo; do animacji ładowania)
// Glify są zamieniane na kontury, więc SVG nie wymaga zainstalowanej czcionki.

// Ramka z pętlą: dwie strzałki w kierunku zgodnym z ruchem wskazówek zegara,
// przerwy u góry i u dołu, zaokrąglone rogi (znak ustawowy ma ostre).
#let petla(w, h, t, r, c, gap: 0.07) = {
  let m = t / 2          // oś linii
  let head = t * 2.7     // wysokość grotu
  let hl = t * 2.5       // długość grotu
  let pad = (head - t) / 2   // grot wystaje poza ramkę
  let x0 = m + pad
  let x1 = w - m - pad
  let y0 = m + pad
  let y1 = h - m - pad
  let g = w * gap
  // górna strzałka: od lewej pionowej do przerwy
  let topTip = w * 0.40
  let topBarStart = topTip + g
  // dolna strzałka
  let botTip = w * 0.60
  let botBarEnd = botTip - g
  box(width: w, height: h, {
    // ścieżka A: pasek górny -> prawa pionowa -> dolny pasek do grotu
    place(top + left, curve(
      stroke: (paint: c, thickness: t, cap: "butt", join: "round"),
      curve.move((topBarStart, y0)),
      curve.line((x1 - r, y0)),
      curve.quad((x1, y0), (x1, y0 + r)),
      curve.line((x1, y1 - r)),
      curve.quad((x1, y1), (x1 - r, y1)),
      curve.line((botTip + hl, y1)),
    ))
    place(top + left, polygon(fill: c, (botTip, y1), (botTip + hl, y1 - head / 2), (botTip + hl, y1 + head / 2)))
    // ścieżka B: dolny pasek -> lewa pionowa -> górny pasek do grotu
    place(top + left, curve(
      stroke: (paint: c, thickness: t, cap: "butt", join: "round"),
      curve.move((botBarEnd, y1)),
      curve.line((x0 + r, y1)),
      curve.quad((x0, y1), (x0, y1 - r)),
      curve.line((x0, y0 + r)),
      curve.quad((x0, y0), (x0 + r, y0)),
      curve.line((topTip - hl, y0)),
    ))
    place(top + left, polygon(fill: c, (topTip, y0), (topTip - hl, y0 - head / 2), (topTip - hl, y0 + head / 2)))
  })
}

// Sam napis „KaucJuż” w polu 128×60 pt (to samo położenie co w logo)
// „Kauc” w kolorze tuszu, „Już” w zieleni marki (dwa kolory = dwa człony do osobnej animacji)
#let slowo(ink, acc) = text(font: "Lato", weight: "black", size: 22pt, tracking: -0.3pt, {
  text(fill: ink, "Kauc")
  text(fill: acc, "Już")
})

#let napis(ink: rgb("#0C2419"), acc: rgb("#009E5A")) = {
  box(width: 128pt, height: 60pt, {
    place(center + horizon, dy: 0.5pt, slowo(ink, acc))
  })
}

// Logo poziome: pętla + napis „KaucJuż” (Lato Black, „Kauc” tuszem, „Już” zielenią; bez kwoty)
#let logo(frame: rgb("#009E5A"), ink: rgb("#0C2419"), acc: rgb("#009E5A")) = {
  let w = 128pt
  let h = 60pt
  box(width: w, height: h, {
    petla(w, h, 4.2pt, 7pt, frame)
    place(center + horizon, dy: 0.5pt, slowo(ink, acc))  // jak w napis()
  })
}

// Ikona aplikacji: kwadrat, ta sama pętla i monogram KJ
#let ikona(bg: rgb("#16D67A"), frame: rgb("#0C2419"), ink: rgb("#0C2419")) = {
  let s = 96pt
  box(width: s, height: s, radius: 22pt, fill: bg, {
    place(center + horizon, petla(70pt, 62pt, 4.4pt, 8pt, frame))
    place(center + horizon, dy: 0.5pt, text(font: "Lato", weight: "black", size: 32pt, fill: ink, tracking: 0.8pt, "KJ"))
  })
}

// Sama pętla (znak wodny na makietach)
#let variant = sys.inputs.at("variant", default: none)
#if variant != none {
  set page(width: auto, height: auto, margin: 0pt, fill: none)
  if variant == "jasne" { logo() }
  else if variant == "ciemne" { logo(frame: rgb("#16D67A"), ink: white, acc: rgb("#16D67A")) }
  else if variant == "napis" { napis() }
  else if variant == "ikona" { ikona() }
  else if variant == "petla" { petla(140pt, 118pt, 9pt, 16pt, rgb("#0C2419")) }
}
