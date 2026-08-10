#!/bin/sh
set -eu
umask 077

backup_dir=${MYSQL_BACKUP_DIR:-/backups}
raw=
temporary=

cleanup() {
  [ -z "${raw:-}" ] || rm -f -- "$raw"
  [ -z "${temporary:-}" ] || rm -f -- "$temporary"
}

trap cleanup EXIT
trap 'exit 130' HUP INT TERM

mkdir -p "$backup_dir"
chmod 700 "$backup_dir"

database_name=${MYSQL_DATABASE:-machining_time_estimation}
mysql_port=${MYSQL_PORT:-3306}
backup_once=${DB_BACKUP_ONCE:-false}
backup_interval=${DB_BACKUP_INTERVAL_SECONDS:-86400}
retention_days=${DB_BACKUP_RETENTION_DAYS:-30}
case "$database_name" in
  ''|*[!A-Za-z0-9_]*)
    echo "MYSQL_DATABASE contains unsupported characters" >&2
    exit 2
    ;;
esac

[ -n "${MYSQL_HOST:-}" ] || {
  echo "MYSQL_HOST is required" >&2
  exit 2
}
[ -n "${MYSQL_USER:-}" ] || {
  echo "MYSQL_USER is required" >&2
  exit 2
}
[ -n "${MYSQL_PWD:-}" ] || {
  echo "MYSQL_PWD is required" >&2
  exit 2
}
case "$mysql_port" in
  ''|*[!0-9]*)
    echo "MYSQL_PORT must be a positive integer" >&2
    exit 2
    ;;
esac
case "$backup_interval" in
  ''|*[!0-9]*|0)
    echo "DB_BACKUP_INTERVAL_SECONDS must be a positive integer" >&2
    exit 2
    ;;
esac
case "$retention_days" in
  ''|*[!0-9]*)
    echo "DB_BACKUP_RETENTION_DAYS must be a non-negative integer" >&2
    exit 2
    ;;
esac
case "$backup_once" in
  true|false) ;;
  *)
    echo "DB_BACKUP_ONCE must be true or false" >&2
    exit 2
    ;;
esac

while true; do
  timestamp="$(date +%Y%m%d-%H%M%S)"
  target="${backup_dir}/${database_name}-${timestamp}.sql.gz"
  raw="${backup_dir}/.${database_name}-${timestamp}.sql.tmp"
  temporary="${target}.tmp"

  if mysqldump --host="${MYSQL_HOST}" --port="${mysql_port}" --user="${MYSQL_USER}" \
    --default-character-set=utf8mb4 \
    --single-transaction --routines --triggers --events \
    --set-gtid-purged=OFF --no-tablespaces \
    --databases "${database_name}" > "${raw}"; then
    if gzip -c "${raw}" > "${temporary}" && gzip -t "${temporary}"; then
      mv "${temporary}" "${target}"
      chmod 600 "${target}"
    else
      rm -f "${raw}" "${temporary}"
      echo "Database backup compression failed" >&2
      exit 1
    fi
  else
    rm -f "${raw}" "${temporary}"
    echo "Database backup failed" >&2
    exit 1
  fi

  rm -f "${raw}" "${temporary}"
  find "$backup_dir" -type f -name "${database_name}-*.sql.gz" \
    -mtime +"${retention_days}" -delete
  if [ "$backup_once" = "true" ]; then
    exit 0
  fi
  sleep "${backup_interval}"
done
