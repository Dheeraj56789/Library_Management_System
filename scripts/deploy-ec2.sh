#!/usr/bin/env bash
set -euo pipefail

PROJECT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
JAR_PATH="$PROJECT_DIR/target/libra-sphere-1.0.0.jar"
ENV_FILE="$PROJECT_DIR/.env"

cd "$PROJECT_DIR"

echo "==> [1/6] Checking Docker and Docker Compose..."
if ! command -v docker >/dev/null 2>&1; then
  echo "ERROR: Docker is not installed or not on PATH." >&2
  exit 1
fi
if ! docker compose version >/dev/null 2>&1; then
  echo "ERROR: Docker Compose v2 ('docker compose') is not available." >&2
  exit 1
fi

echo "==> [2/6] Checking system memory, swap, and disk space..."
free -h
df -h "$PROJECT_DIR"

echo "==> [3/6] Verifying prebuilt JAR and .env configuration..."
if [[ ! -f "$JAR_PATH" ]]; then
  echo "ERROR: Prebuilt JAR missing at $JAR_PATH" >&2
  echo "Build it on your Windows machine using .\\scripts\\build-local.ps1 and upload it via scp." >&2
  exit 1
fi
if [[ ! -f "$ENV_FILE" ]]; then
  echo "ERROR: $ENV_FILE not found." >&2
  echo "Create it from .env.production.example: cp .env.production.example .env && nano .env" >&2
  exit 1
fi

# Verify required non-placeholder variables without echoing secret values
set -a
# shellcheck disable=SC1090
source "$ENV_FILE"
set +a

for var_name in DB_NAME DB_USERNAME DB_PASSWORD MYSQL_ROOT_PASSWORD; do
  val="${!var_name:-}"
  if [[ -z "$val" || "$val" == REPLACE_WITH_* ]]; then
    echo "ERROR: $var_name is unset or still contains a placeholder in .env." >&2
    exit 1
  fi
done

echo "==> [4/6] Validating docker-compose.yml..."
docker compose config >/dev/null

echo "==> [5/6] Checking existing MySQL container/volume (preserving all data)..."
docker volume ls --filter "name=librasphere"
if docker ps -a --format '{{.Names}}' | grep -qx 'librasphere-mysql'; then
  echo "Found existing librasphere-mysql container; Docker Compose will preserve its persistent volume."
fi

echo "==> [6/6] Building lightweight runtime image and starting services..."
# Never pass '-v' to docker compose down; existing database volume must be preserved.
docker compose up -d --build --remove-orphans

echo "==> Waiting for LibraSphere app healthcheck (up to 90s)..."
for i in $(seq 1 18); do
  app_health="$(docker inspect --format '{{if .State.Health}}{{.State.Health.Status}}{{else}}starting{{end}}' librasphere-app 2>/dev/null || echo 'missing')"
  if [[ "$app_health" == "healthy" ]]; then
    echo "SUCCESS: librasphere-app is healthy!"
    docker compose ps
    exit 0
  fi
  echo "  Attempt $i/18: librasphere-app status = $app_health"
  sleep 5
done

echo "WARNING: librasphere-app did not report 'healthy' within 90s. Recent logs:" >&2
docker compose logs --tail=40 app
exit 1
