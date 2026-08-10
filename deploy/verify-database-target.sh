#!/bin/sh
set -eu

fail() {
  echo "$1" >&2
  exit 2
}

normalize_host() {
  normalized=$(printf '%s' "$1" | tr '[:upper:]' '[:lower:]')
  case "$normalized" in
    *.) normalized=${normalized%.} ;;
  esac
  printf '%s\n' "$normalized"
}

validate_host() {
  case "$1" in
    ''|*[!A-Za-z0-9.-]*) fail "$2 must be an IPv4 address or hostname" ;;
  esac
}

validate_port() {
  case "$1" in
    ''|*[!0-9]*) fail "$2 must be a numeric TCP port" ;;
  esac
  [ "$1" -ge 1 ] && [ "$1" -le 65535 ] || \
    fail "$2 must be between 1 and 65535"
}

jdbc_url=${SPRING_DATASOURCE_URL:-}
case "$jdbc_url" in
  jdbc:mysql://*) ;;
  *) fail "SPRING_DATASOURCE_URL must use jdbc:mysql://host[:port]/database" ;;
esac

jdbc_target=${jdbc_url#jdbc:mysql://}
case "$jdbc_target" in
  */*) ;;
  *) fail "SPRING_DATASOURCE_URL must include a database name" ;;
esac

jdbc_authority=${jdbc_target%%/*}
jdbc_database_and_query=${jdbc_target#*/}
jdbc_database=${jdbc_database_and_query%%\?*}
case "$jdbc_database" in
  ''|*/*|*[!A-Za-z0-9_]*) \
    fail "SPRING_DATASOURCE_URL database name contains unsupported characters" ;;
esac
case "$jdbc_authority" in
  ''|*','*|'['*|*']'*|*'@'*|*';'*) \
    fail "SPRING_DATASOURCE_URL must use one IPv4 address or hostname" ;;
esac

case "$jdbc_authority" in
  *:*)
    jdbc_host=${jdbc_authority%:*}
    jdbc_port=${jdbc_authority##*:}
    case "$jdbc_host" in
      *:*) fail "SPRING_DATASOURCE_URL must use one IPv4 address or hostname" ;;
    esac
    ;;
  *)
    jdbc_host=$jdbc_authority
    jdbc_port=3306
    ;;
esac

backup_host=${MYSQL_HOST:-}
backup_port=${MYSQL_PORT:-3306}
backup_database=${MYSQL_DATABASE:-}

validate_host "$jdbc_host" "SPRING_DATASOURCE_URL host"
validate_host "$backup_host" "MYSQL_BACKUP_HOST"
validate_port "$jdbc_port" "SPRING_DATASOURCE_URL port"
validate_port "$backup_port" "MYSQL_BACKUP_PORT"
case "$backup_database" in
  ''|*[!A-Za-z0-9_]*) fail "MYSQL_BACKUP_DATABASE contains unsupported characters" ;;
esac

jdbc_host=$(normalize_host "$jdbc_host")
backup_host=$(normalize_host "$backup_host")

[ "$jdbc_host" = "$backup_host" ] \
  && [ "$jdbc_port" -eq "$backup_port" ] \
  && [ "$jdbc_database" = "$backup_database" ] \
  || fail "Database target mismatch: SPRING_DATASOURCE_URL and MYSQL_BACKUP_* must identify the same host, port and database"

echo "Application and backup database targets match."
