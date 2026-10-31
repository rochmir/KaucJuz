#import "theme.typ": *

// Slajd 4 – zmiana AI: własna sieć zamiast LLM

#let krok(ic, t, s, emph: false) = {
  let body = {
    ikona(ic, 0.45cm, if emph { kInk } else { kGreenText })
    v(0.1em)
    text(weight: "bold", size: 8.5pt, t)
    linebreak()
    text(size: 8pt, fill: if emph { kInk } else { kMuted }, s)
  }
  if emph { nbox(w: 3.15cm, fill: kGrad, body) } else { nbox(w: 3.15cm, body) }
}

#slide([Zmiana AI: własna sieć zamiast LLM], sub: [propozycja, wszystko na telefonie])[
  #grid(
    columns: (auto, auto, auto, auto, auto, auto, auto),
    column-gutter: 0.08cm,
    align: horizon,
    krok("photo_camera", [Aparat], [CameraX]),
    arr(),
    krok("document_scanner", [ML Kit], [OCR + kod]),
    arr(),
    krok("memory", [Sieć], [klasyfikuje linie], emph: true),
    arr(),
    krok("check_circle", [Parser], [walidacja]),
  )
  #v(0.05cm)
  #align(right, small[niska pewność: formularz „Sprawdź dane” #ik("edit", c: kMuted, size: 0.35cm)])
  #v(0.1cm)
  #grid(
    columns: (1fr, 1fr),
    column-gutter: 0.3cm,
    karta[
      #text(size: 9pt, weight: "bold", fill: kMuted)[Było w planie: LLM przez API]
      #v(0.15em)
      #set text(size: 8.5pt)
      #set par(leading: 0.4em)
      #set list(spacing: 0.3em)
      - klucz API i koszty
      - endpoint na serwerze
      - wymaga internetu
      - dane bonu idą do dostawcy
    ],
    karta(emph: true)[
      #text(size: 9pt, weight: "bold", fill: kGreenText)[Proponujemy: własna sieć]
      #v(0.15em)
      #set text(size: 8.5pt)
      #set par(leading: 0.4em)
      #set list(spacing: 0.3em)
      - bez kluczy i kosztów
      - działa offline, na telefonie
      - zdjęcie i OCR zostają na telefonie
      - własny wkład AI/ML (kurs)
    ],
  )
  #v(0.15cm)
  #text(size: 8pt)[
    #text(weight: "bold")[Dane:] 30–50 zdjęć tylko do testów; trening na zdjęciach i bonach syntetycznych. #text(weight: "bold")[Koszt:] etykiety, douczanie przy nowym układzie. #text(weight: "bold")[Ocena:] regex vs sieć; formularz ręczny zostaje jako zapas.
  ]
]
