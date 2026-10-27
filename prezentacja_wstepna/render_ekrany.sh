#!/usr/bin/env bash
# Renderuje makiety HTML (ekrany/*.html) do PNG (ekrany/png/) przez headless Chrome.
set -e
cd "$(dirname "$0")/ekrany"
mkdir -p png
CHROME="${CHROME:-/c/Program Files/Google/Chrome/Application/chrome.exe}"
for f in *.html; do
  name="${f%.html}"
  "$CHROME" --headless=new --disable-gpu --hide-scrollbars \
    --default-background-color=00000000 --force-device-scale-factor=2 \
    --window-size=430,900 --virtual-time-budget=1500 \
    --screenshot="$(cygpath -w "$PWD/png/$name.png")" "file:///$(cygpath -m "$PWD/$f")" >/dev/null 2>&1
  echo "png/$name.png"
done
