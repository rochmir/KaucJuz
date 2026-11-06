#!/bin/sh
# Test lokalny w Dockerze (Linux/macOS/Git Bash). Zmiany w public/ widać po odświeżeniu strony.
cd "$(dirname "$0")" || exit 1
echo "Strona: http://localhost:${KAUCJUZ_PORT:-8080}  (Ctrl+C zatrzymuje)"
exec docker compose -f docker-compose.local.yml up --build
