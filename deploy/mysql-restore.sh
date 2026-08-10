#!/bin/sh
set -eu
umask 077

usage() {
  echo "Usage: MACHINING_TIME_ESTIMATION_ENV_FILE=/secure/.env RESTORE_CONFIRM=<backup-file-name> RESTORE_DATABASE_CONFIRM=<database> RESTORE_DROP_CONFIRM=DROP_AND_RECREATE_<database> $0 <backup.sql.gz>" >&2
  exit 2
}

[ "$#" -eq 1 ] || usage

backup_file=$1
backup_name=$(basename "$backup_file")
compose_file=${COMPOSE_FILE:-deploy/docker-compose.yml}
project_name=${COMPOSE_PROJECT_NAME:-machining-time-estimation}
database_name=${RESTORE_DATABASE:-machining_time_estimation}
safety_raw=

case "$database_name" in
  ''|*[!A-Za-z0-9_]*)
    echo "MYSQL_DATABASE contains unsupported characters" >&2
    exit 2
    ;;
esac

cleanup() {
  if [ -n "${safety_raw:-}" ] && [ -f "$safety_raw" ]; then
    rm -f "$safety_raw"
  fi
}

trap cleanup EXIT
trap 'cleanup; exit 130' HUP INT TERM

[ -n "${MACHINING_TIME_ESTIMATION_ENV_FILE:-}" ] || {
  echo "MACHINING_TIME_ESTIMATION_ENV_FILE is required" >&2
  exit 2
}
[ -f "$MACHINING_TIME_ESTIMATION_ENV_FILE" ] || {
  echo "Environment file not found: $MACHINING_TIME_ESTIMATION_ENV_FILE" >&2
  exit 2
}
[ -f "$compose_file" ] || {
  echo "Compose file not found: $compose_file" >&2
  exit 2
}
[ -r "$backup_file" ] || {
  echo "Backup file is not readable: $backup_file" >&2
  exit 2
}
[ "${RESTORE_CONFIRM:-}" = "$backup_name" ] || {
  echo "Restore refused. Set RESTORE_CONFIRM exactly to: $backup_name" >&2
  exit 2
}
[ "${RESTORE_DATABASE_CONFIRM:-}" = "$database_name" ] || {
  echo "Restore refused. Set RESTORE_DATABASE_CONFIRM exactly to: $database_name" >&2
  exit 2
}
destructive_confirmation="DROP_AND_RECREATE_${database_name}"
[ "${RESTORE_DROP_CONFIRM:-}" = "$destructive_confirmation" ] || {
  echo "Restore refused. Set RESTORE_DROP_CONFIRM exactly to: $destructive_confirmation" >&2
  exit 2
}

command -v docker >/dev/null 2>&1 || {
  echo "docker command not found" >&2
  exit 2
}
command -v gzip >/dev/null 2>&1 || {
  echo "gzip command not found" >&2
  exit 2
}

gzip -t "$backup_file"
if ! gzip -dc "$backup_file" | grep -q "Current Database: \`$database_name\`"; then
  echo "Backup does not identify the expected database: $database_name" >&2
  exit 2
fi

if command -v sha256sum >/dev/null 2>&1; then
  checksum=$(sha256sum "$backup_file" | awk '{print $1}')
elif command -v shasum >/dev/null 2>&1; then
  checksum=$(shasum -a 256 "$backup_file" | awk '{print $1}')
else
  echo "sha256sum or shasum command is required" >&2
  exit 2
fi

compose() {
  docker compose --env-file "$MACHINING_TIME_ESTIMATION_ENV_FILE" \
    -p "$project_name" -f "$compose_file" "$@"
}

mysql_client() {
  docker compose --env-file "$MACHINING_TIME_ESTIMATION_ENV_FILE" \
    -p "$project_name" -f "$compose_file" --profile tools \
    run --rm -T mysql-client "$@"
}

mysql_client sh -c '
  [ -n "${MYSQL_HOST:-}" ] || { echo "MYSQL_RESTORE_HOST is required" >&2; exit 2; }
  [ -n "${MYSQL_USER:-}" ] || { echo "MYSQL_RESTORE_USER is required" >&2; exit 2; }
  [ -n "${MYSQL_PWD:-}" ] || { echo "MYSQL_RESTORE_PASSWORD is required" >&2; exit 2; }
  case "${MYSQL_PORT:-}" in
    ""|*[!0-9]*) echo "MYSQL_RESTORE_PORT must be a positive integer" >&2; exit 2 ;;
  esac
  mysql --default-character-set=utf8mb4 --host="$MYSQL_HOST" --port="$MYSQL_PORT" --user="$MYSQL_USER" "$1" \
    -N -e "SELECT DATABASE()" | grep -Fx "$1" >/dev/null
' sh "$database_name"

echo "Restore target: $database_name"
echo "Backup file: $backup_file"
echo "SHA-256: $checksum"
echo "Stopping write-capable services..."
compose stop web api
compose --profile backup stop mysql-backup

safety_file="$(dirname "$backup_file")/pre-restore-$(date +%Y%m%d-%H%M%S).sql.gz"
safety_raw="${safety_file%.gz}.tmp"
if [ "${RESTORE_SKIP_SAFETY_BACKUP:-false}" != "true" ]; then
  echo "Creating safety backup: $safety_file"
  if ! mysql_client sh -c \
    'mysqldump --default-character-set=utf8mb4 --host="$MYSQL_HOST" --port="$MYSQL_PORT" --user="$MYSQL_USER" --single-transaction --routines --triggers --events --set-gtid-purged=OFF --no-tablespaces --databases "$1"' sh "$database_name" \
    > "$safety_raw"; then
    rm -f "$safety_raw" "$safety_file"
    echo "Safety backup failed. Services remain stopped; restore was not started." >&2
    exit 1
  fi
  if ! gzip -c "$safety_raw" > "$safety_file" || ! gzip -t "$safety_file"; then
    rm -f "$safety_raw" "$safety_file"
    echo "Safety backup compression failed. Services remain stopped; restore was not started." >&2
    exit 1
  fi
  chmod 600 "$safety_file"
  rm -f "$safety_raw"
else
  echo "WARNING: pre-restore safety backup explicitly skipped"
fi

echo "Dropping and recreating the dedicated target database..."
mysql_client sh -c \
  'mysql --default-character-set=utf8mb4 --host="$MYSQL_HOST" --port="$MYSQL_PORT" --user="$MYSQL_USER" \
    -e "DROP DATABASE IF EXISTS \`$1\`; CREATE DATABASE \`$1\` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci"' \
  sh "$database_name"

echo "Importing backup..."
if ! gzip -dc "$backup_file" | mysql_client sh -c \
  'mysql --default-character-set=utf8mb4 --host="$MYSQL_HOST" --port="$MYSQL_PORT" --user="$MYSQL_USER"'; then
  echo "Restore failed. Services remain stopped for investigation." >&2
  exit 1
fi

echo "Verifying restored database..."
mysql_client sh -c \
  'mysql --default-character-set=utf8mb4 --host="$MYSQL_HOST" --port="$MYSQL_PORT" --user="$MYSQL_USER" "$1" -N -e "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE()"' sh "$database_name" \
  | awk '$1 > 0 { found = 1 } END { exit found ? 0 : 1 }' || {
    echo "Restore verification failed: no tables found. Services remain stopped." >&2
    exit 1
  }

mysql_client sh -c \
  'mysql --default-character-set=utf8mb4 --host="$MYSQL_HOST" --port="$MYSQL_PORT" --user="$MYSQL_USER" "$1" -N -e "SELECT COUNT(*) FROM flyway_schema_history WHERE success = 0"' sh "$database_name" \
  | awk '$1 == 0 { valid = 1 } END { exit valid ? 0 : 1 }' || {
    echo "Restore verification failed: Flyway contains failed migrations. Services remain stopped." >&2
    exit 1
  }

mysql_client sh -c \
  'mysql --default-character-set=utf8mb4 --host="$MYSQL_HOST" --port="$MYSQL_PORT" --user="$MYSQL_USER" "$1" -e "SELECT installed_rank, version, description, success FROM flyway_schema_history ORDER BY installed_rank"' sh "$database_name"

echo "Restore completed. API and Web remain stopped."
echo "Next: start Redis and API only, verify actuator readiness and run the documented business smoke checks."
echo "Start Web manually only after those checks pass. Restart the backup profile separately if configured."
