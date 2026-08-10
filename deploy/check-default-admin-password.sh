#!/bin/sh
set -eu

fail() {
  echo "$1" >&2
  exit 2
}

database_name=${MYSQL_DATABASE:-}
mysql_port=${MYSQL_PORT:-3306}
case "$database_name" in
  ''|*[!A-Za-z0-9_]*) fail "MYSQL_BACKUP_DATABASE contains unsupported characters" ;;
esac
case "$mysql_port" in
  ''|*[!0-9]*) fail "MYSQL_BACKUP_PORT must be a numeric TCP port" ;;
esac
[ -n "${MYSQL_HOST:-}" ] || fail "MYSQL_BACKUP_HOST is required"
[ -n "${MYSQL_USER:-}" ] || fail "MYSQL_BACKUP_USER is required"
[ -n "${MYSQL_PWD:-}" ] || fail "MYSQL_BACKUP_PASSWORD is required"

default_password_hash='$2a$10$XAdN.cVbK71pIQJVyJnd0OVnpygrgplDE9QQg3q5cztEGb/dyfdla'
default_admin_count=$(mysql --default-character-set=utf8mb4 \
  --host="$MYSQL_HOST" --port="$mysql_port" --user="$MYSQL_USER" \
  "$database_name" --batch --skip-column-names -e \
  "SELECT COUNT(*) FROM sys_user
   WHERE is_deleted = 0 AND username = 'admin' AND password = '$default_password_hash'" \
  | tr -d '[:space:]')

case "$default_admin_count" in
  ''|*[!0-9]*) fail "Default administrator password check returned an invalid count" ;;
  0) echo "Default administrator password has been changed." ;;
  *) fail "Release refused: change the public admin/admin123 default password before deployment" ;;
esac
