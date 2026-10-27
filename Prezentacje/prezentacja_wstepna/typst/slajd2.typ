#import "theme.typ": *

// Slajd 2 – jak działa Kaucjusz: ścieżka użytkownika w 4 krokach

#let krok(n, nazwa, opis) = {
  set par(leading: 0.4em)
  box(grid(
    columns: (auto, auto),
    column-gutter: 4pt,
    align: (center + horizon, left + horizon),
    num(n, size: 0.5cm),
    text(size: 10pt, weight: "bold", nazwa),
  ))
  v(3pt, weak: true)
  text(size: 8pt, fill: kGrey, opis)
}

#slide([Jak działa #text(fill: kGreen)[Kaucjusz]], sub: [Cyfrowy portfel na bony kaucyjne – w czterech krokach])[
  #let h = 3.5cm
  #grid(
    columns: (1fr, auto, 1fr, auto, 1fr, auto, 1fr),
    column-gutter: 2pt,
    row-gutter: 5pt,
    align: (x, y) => if calc.odd(x) { center + horizon } else { center + top },
    shot("03_skanowanie.png", height: h), arr,
    shot("02_portfel.png", height: h), arr,
    shot("04_bon.png", height: h), arr,
    shot("06_udostepnianie.png", height: h),
    align(center, krok(1, [Zeskanuj], [kod + AI odczytuje sieć, kwotę i termin ważności])), [],
    align(center, krok(2, [Przechowuj], [wszystkie bony w jednym miejscu, wg terminu])), [],
    align(center, krok(3, [Pokaż], [przy kasie: kod kreskowy lub QR z telefonu])), [],
    align(center, krok(4, [Udostępnij], [link do bonu lub grupy – odbiorca bez konta])),
  )
  #v(1fr)
  #align(center, text(size: 8pt, fill: kGrey)[
    a do tego:
    #tag[przypomnienia o ważności]
    #tag(c: kAccent)[zestawienie kwot]
    #tag(c: kDark)[filtry wg sieci sklepów]
  ])
]
