#!/usr/bin/env bash
set -euo pipefail

DIR="$(cd "$(dirname "$0")" && pwd)"
cd "$DIR"

GITHUB_HTML_URL="https://kont-premysl-sliva.github.io/mini-Sklady-2027/minisklady_pc.html"
GITHUB_RAW_HTML_URL="https://raw.githubusercontent.com/Kont-premysl-sliva/mini-Sklady-2027/main/minisklady_pc.html"

ENTRY="minisklady_pc.html"
if [ ! -f "$ENTRY" ]; then
  if [ -f "minisklady.html" ]; then
    ENTRY="minisklady.html"
  elif [ -f "index.html" ]; then
    ENTRY="index.html"
  fi
fi

# Always pull the latest version from GitHub on startup (falls back to local file if offline)
if command -v curl >/dev/null 2>&1; then
  echo "Kontroluji a stahuji nejnovejsi verzi Minisklady z GitHubu..."
  TS="$(date +%s)"
  TMP_FILE="${ENTRY}.gh_tmp"
  UPDATED=0
  for URL_CAND in "${GITHUB_HTML_URL}?t=${TS}" "${GITHUB_RAW_HTML_URL}?t=${TS}"; do
    if curl -fsSL --max-time 6 -H "Cache-Control: no-cache" "$URL_CAND" -o "$TMP_FILE" 2>/dev/null; then
      if grep -q "APP_VERSION" "$TMP_FILE" && grep -q "MINISKLADY" "$TMP_FILE"; then
        mv "$TMP_FILE" "$ENTRY"
        UPDATED=1
        echo "Nejnovejsi verze uspesne nactena z GitHubu (${ENTRY})."
        break
      fi
    fi
    rm -f "$TMP_FILE"
  done
  if [ "$UPDATED" -eq 0 ] && [ ! -f "$ENTRY" ]; then
    echo "CHYBA: Nepodarilo se stahnout minisklady_pc.html z GitHubu a lokalni soubor neexistuje."
    read -r -p "Stisknete Enter pro zavreni..."
    exit 1
  fi
fi

if [ ! -f "$ENTRY" ]; then
  echo "CHYBA: Ve slozce $DIR nebyl nalezen soubor minisklady_pc.html."
  read -r -p "Stisknete Enter pro zavreni..."
  exit 1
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
