#!/usr/bin/env bash
set -euo pipefail

PROJECT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$PROJECT_DIR"

echo "=== LibraSphere EC2 Health Check ==="
echo ""
echo "[1] Host Memory & Disk:"
free -h
df -h "$PROJECT_DIR"

echo ""
echo "[2] Docker Compose Containers:"
docker compose ps

echo ""
echo "[3] MySQL Health Status:"
mysql_status="$(docker inspect --format '{{if .State.Health}}{{.State.Health.Status}}{{else}}{{.State.Status}}{{end}}' librasphere-mysql 2>/dev/null || echo 'not_found')"
echo "  librasphere-mysql: $mysql_status"

echo ""
echo "[4] Spring Boot App Health Status:"
app_status="$(docker inspect --format '{{if .State.Health}}{{.State.Health.Status}}{{else}}{{.State.Status}}{{end}}' librasphere-app 2>/dev/null || echo 'not_found')"
echo "  librasphere-app:   $app_status"

echo ""
echo "[5] HTTP Endpoint Probes (localhost:8080):"
if command -v curl >/dev/null 2>&1; then
  home_code="$(curl -s -o /dev/null -w '%{http_code}' http://127.0.0.1:8080/ || echo '000')"
  api_code="$(curl -s -o /dev/null -w '%{http_code}' http://127.0.0.1:8080/api/v1/books || echo '000')"
  echo "  GET /             -> HTTP $home_code"
  echo "  GET /api/v1/books -> HTTP $api_code"
  if [[ "$home_code" != "200" || "$api_code" != "200" ]]; then
    echo "ERROR: One or more HTTP endpoints are not returning 200." >&2
    exit 1
  fi
else
  echo "  curl not found; checking via container wget..."
  docker exec librasphere-app wget -q --spider http://127.0.0.1:8080/api/v1/books
  echo "  GET /api/v1/books -> OK"
fi

echo ""
echo "Health check PASSED."
