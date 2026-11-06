# Test lokalny w Dockerze (Windows). Zmiany w public/ widać po odświeżeniu strony.
Set-Location -Path $PSScriptRoot
$port = if ($env:KAUCJUZ_PORT) { $env:KAUCJUZ_PORT } else { '8080' }
Write-Host "Strona: http://localhost:$port  (Ctrl+C zatrzymuje)"
docker compose -f docker-compose.local.yml up --build
