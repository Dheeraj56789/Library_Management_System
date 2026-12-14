#!/usr/bin/env bash
set -euo pipefail

PROJECT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
ENV_FILE="$PROJECT_DIR/.env"
BACKUP_DIR="$PROJECT_DIR/backups"

if [[ ! -f "$ENV_FILE" ]]; then
  echo "ERROR: $ENV_FILE not found." >&2
  exit 1
fi

set -a
# shellcheck disable=SC1090
source "$ENV_FILE"
set +a

DB_NAME="${DB_NAME:-librasphere}"
MYSQL_ROOT_PASSWORD="${MYSQL_ROOT_PASSWORD:-}"
if [[ -z "$MYSQL_ROOT_PASSWORD" ]]; then
  echo "ERROR: MYSQL_ROOT_PASSWORD must be set in $ENV_FILE." >&2
  exit 1
fi

if ! docker ps --format '{{.Names}}' | grep -qx 'librasphere-mysql'; then
  echo "ERROR: Container 'librasphere-mysql' is not running." >&2
  exit 1
fi

mkdir -p "$BACKUP_DIR"
TIMESTAMP="$(date +%Y%m%d_%H%M%S)"
OUT_FILE="$BACKUP_DIR/${DB_NAME}_${TIMESTAMP}.sql.gz"

echo "==> Creating compressed InnoDB backup of '$DB_NAME'..."
docker exec -e MYSQL_PWD="$MYSQL_ROOT_PASSWORD" librasphere-mysql \
  mysqldump -u root --single-transaction --routines --triggers --no-tablespaces "$DB_NAME" \
  | gzip > "$OUT_FILE"

if [[ ! -s "$OUT_FILE" ]]; then
  echo "ERROR: Backup file is empty; removing $OUT_FILE." >&2
  rm -f "$OUT_FILE"
  exit 1
fi

chmod 600 "$OUT_FILE"
echo "==> Backup saved: $OUT_FILE ($(du -h "$OUT_FILE" | cut -f1))"
