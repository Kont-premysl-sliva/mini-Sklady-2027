#!/usr/bin/env bash
set -euo pipefail

DIR="$(cd "$(dirname "$0")" && pwd)"
cd "$DIR"

ENTRY="minisklady_pc.html"
if [ ! -f "$ENTRY" ]; then
  if [ -f "minisklady.html" ]; then
    ENTRY="minisklady.html"
  elif [ -f "index.html" ]; then
    ENTRY="index.html"
  else
    echo "CHYBA: Ve slozce $DIR nebyl nalezen soubor minisklady_pc.html."
    read -r -p "Stisknete Enter pro zavreni..."
    exit 1
  fi
fi

PORT=8765
URL="http://localhost:${PORT}/${ENTRY}"

open_browser() {
  if [ "$(uname -s)" = "Darwin" ]; then
    if [ -d "/Applications/Google Chrome.app" ]; then
      open -a "Google Chrome" "$1"
    else
      open "$1"
    fi
  elif command -v google-chrome >/dev/null 2>&1; then
    google-chrome "$1" >/dev/null 2>&1 &
  elif command -v chromium >/dev/null 2>&1; then
    chromium "$1" >/dev/null 2>&1 &
  elif command -v xdg-open >/dev/null 2>&1; then
    xdg-open "$1" >/dev/null 2>&1 &
  else
    echo "Otevrete v Google Chrome adresu: $1"
  fi
}

if command -v curl >/dev/null 2>&1 && curl -fsS "http://localhost:${PORT}/${ENTRY}" >/dev/null 2>&1; then
  echo "Minisklady server jiz bezi na ${URL} - oteviram Google Chrome..."
  open_browser "$URL"
  exit 0
fi

echo "============================================================"
echo "  MINISKLADY - Lokalni server pro Google Chrome + Firebase"
echo "  Adresa: ${URL}"
echo "  Toto okno nechte otevrene behem prace (ukonceni: Ctrl+C)"
echo "============================================================"

(sleep 1 && open_browser "$URL") &

if command -v python3 >/dev/null 2>&1; then
  exec python3 -m http.server "${PORT}" --bind 127.0.0.1
elif command -v python >/dev/null 2>&1; then
  exec python -m http.server "${PORT}" --bind 127.0.0.1
else
  echo "CHYBA: Nenalezen python3 pro spusteni lokalniho serveru."
  read -r -p "Stisknete Enter pro zavreni..."
  exit 1
fi
