// Kaucjusz – kamienie milowe M2–M3 (7 slajdów), Typst
// Motyw „etykieta”: theme.typ; logo i ikony: assets/; makiety: ekrany/png/
// Kompilacja z katalogu prezentacja2/:
//   typst compile --root .. --font-path fonts prezentacja.typ prezentacja.pdf
// Makiety (HTML -> PNG): bash ekrany/render.sh

#import "theme.typ": *
#show: theme

#include "slajd1.typ"
#include "slajd2.typ"
#include "slajd3.typ"
#include "slajd4.typ"
#include "slajd5.typ"
#include "slajd6.typ"
#include "slajd7.typ"
