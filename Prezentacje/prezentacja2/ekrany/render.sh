#!/usr/bin/env bash
# Renderuje makiety HTML (ekrany/*.html) do PNG (ekrany/png/) przez headless Chrome.
# Uruchamiać z dowolnego miejsca: bash Prezentacje/prezentacja2/ekrany/render.sh
set -e
cd "$(dirname "$0")"
mkdir -p png
# Chrome albo Edge (Chromium); można wskazać zmienną CHROME
for c in "$CHROME" "/c/Program Files/Google/Chrome/Application/chrome.exe" "/c/Program Files (x86)/Microsoft/Edge/Application/msedge.exe"; do
  if [ -n "$c" ] && [ -x "$c" ]; then CHROME="$c"; break; fi
done
PROFILE="$(mktemp -d)"
for f in [0-9]*.html; do
  name="${f%.html}"
  "$CHROME" --headless=new --disable-gpu --hide-scrollbars --user-data-dir="$(cygpath -w "$PROFILE")" \
    --default-background-color=00000000 --force-device-scale-factor=2 \
    --window-size=392,812 --virtual-time-budget=2000 \
    --screenshot="$(cygpath -w "$PWD/png/$name.png")" "file:///$(cygpath -m "$PWD/$f")" >/dev/null 2>&1
  echo "png/$name.png"
done
# strona udostępnionego bonu: telefon, komputer i stan „link wygasł”
shot() { # nazwa, parametry, rozmiar, skala
  "$CHROME" --headless=new --disable-gpu --hide-scrollbars --user-data-dir="$(cygpath -w "$PROFILE")"     --default-background-color=00000000 --force-device-scale-factor="$4"     --window-size="$3" --virtual-time-budget=2000     --screenshot="$(cygpath -w "$PWD/png/$1.png")" "file:///$(cygpath -m "$PWD/web_udostepniony.html")?$2" >/dev/null 2>&1
  echo "png/$1.png"
}
shot 04_web_telefon "rama=telefon" 392,812 2
shot 05_web_komputer "rama=komputer" 1280,800 1.5
shot 06_web_telefon_wygasl "rama=telefon&stan=wygasl" 392,812 2
rm -rf "$PROFILE"
