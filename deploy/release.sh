#!/bin/sh
set -eu

project_root=$(CDPATH= cd -- "$(dirname "$0")/.." && pwd)
compose_file=${COMPOSE_FILE:-$project_root/deploy/docker-compose.yml}
project_name=${COMPOSE_PROJECT_NAME:-machining-time-estimation}

fail() {
  echo "$1" >&2
  exit 2
}

[ -n "${MACHINING_TIME_ESTIMATION_ENV_FILE:-}" ] || \
  fail "MACHINING_TIME_ESTIMATION_ENV_FILE is required"
[ -f "$MACHINING_TIME_ESTIMATION_ENV_FILE" ] || \
  fail "Environment file not found: $MACHINING_TIME_ESTIMATION_ENV_FILE"
[ -n "${DEPLOY_BACKUP_DIR:-}" ] || fail "DEPLOY_BACKUP_DIR is required"
[ -n "${DEPLOY_IMAGE_TAG:-}" ] || fail "DEPLOY_IMAGE_TAG is required"
[ -n "${DEPLOY_EXPECTED_FLYWAY_VERSION:-}" ] || \
  fail "DEPLOY_EXPECTED_FLYWAY_VERSION is required"

case "$DEPLOY_BACKUP_DIR" in
  ''|/) fail "DEPLOY_BACKUP_DIR must be a dedicated directory" ;;
esac
printf '%s\n' "$DEPLOY_IMAGE_TAG" | grep -Eq '^[0-9a-f]{40}$' || \
  fail "DEPLOY_IMAGE_TAG must be a full 40-character lowercase Git SHA"
printf '%s\n' "$DEPLOY_EXPECTED_FLYWAY_VERSION" \
  | grep -Eq '^[0-9]+([.][0-9]+)*$' || \
  fail "DEPLOY_EXPECTED_FLYWAY_VERSION must be a Flyway version"
command -v docker >/dev/null 2>&1 || fail "docker command not found"
command -v git >/dev/null 2>&1 || fail "git command not found"

source_revision=$(git -C "$project_root" rev-parse HEAD)
[ "$source_revision" = "$DEPLOY_IMAGE_TAG" ] || \
  fail "DEPLOY_IMAGE_TAG must match the checked-out Git revision $source_revision"

export DEPLOY_IMAGE_TAG

compose() {
  docker compose --env-file "$MACHINING_TIME_ESTIMATION_ENV_FILE" \
    -p "$project_name" -f "$compose_file" "$@"
}

api_cleanup_armed=false
web_cleanup_armed=false

cleanup_release() {
  status=$?
  trap - EXIT HUP INT TERM
  if [ "$api_cleanup_armed" = "true" ]; then
    echo "Release failed after starting the new API; stopping services started by this release..." >&2
    if [ "$web_cleanup_armed" = "true" ]; then
      compose stop web api || echo "WARNING: failed to stop Web/API after release failure" >&2
    else
      compose stop api || echo "WARNING: failed to stop API after release failure" >&2
    fi
  fi
  exit "$status"
}

trap cleanup_release EXIT
trap 'exit 130' HUP INT TERM

echo "Validating release configuration for $DEPLOY_IMAGE_TAG..."
compose config --quiet

echo "Checking that application and backup credentials target the same database..."
compose --profile backup run --rm -T --no-deps --entrypoint /bin/sh \
  mysql-backup /usr/local/bin/verify-database-target.sh

echo "Checking that the public default administrator password has been changed..."
compose --profile backup run --rm -T --no-deps --entrypoint /bin/sh \
  mysql-backup /usr/local/bin/check-default-admin-password.sh

echo "Creating the stopped-write LOCAL data and runtime configuration backup..."
MACHINING_TIME_ESTIMATION_ENV_FILE="$MACHINING_TIME_ESTIMATION_ENV_FILE" \
  COMPOSE_FILE="$compose_file" COMPOSE_PROJECT_NAME="$project_name" \
  sh "$project_root/deploy/application-backup.sh" "$DEPLOY_BACKUP_DIR"

echo "Creating the release database backup..."
DB_BACKUP_ONCE=true
export DB_BACKUP_ONCE
compose --profile backup run --rm -T mysql-backup

echo "Checking V117 active-record keys for duplicate data..."
compose --profile backup run --rm -T --no-deps --entrypoint /bin/sh \
  mysql-backup /usr/local/bin/check-v117-duplicates.sh

echo "Building Git SHA tagged API and Web images..."
compose build api web

echo "Starting Redis and the single API migration instance; Web remains stopped..."
api_cleanup_armed=true
compose up -d --no-build --scale api=1 redis api

echo "Checking API readiness (database, Redis and disk are required)..."
compose exec -T api curl -fsS --retry 10 --retry-delay 5 --retry-connrefused \
  http://127.0.0.1:8080/actuator/health/readiness

echo "Checking Flyway history..."
flyway_state=$(compose --profile backup run --rm -T --no-deps \
  --entrypoint /bin/sh mysql-backup -c '
    set -eu
    failed_count=$(mysql --default-character-set=utf8mb4 \
      --host="$MYSQL_HOST" --port="$MYSQL_PORT" --user="$MYSQL_USER" \
      "$MYSQL_DATABASE" --batch --skip-column-names \
      -e "SELECT COUNT(*) FROM flyway_schema_history WHERE success <> 1")
    current_version=$(mysql --default-character-set=utf8mb4 \
      --host="$MYSQL_HOST" --port="$MYSQL_PORT" --user="$MYSQL_USER" \
      "$MYSQL_DATABASE" --batch --skip-column-names \
      -e "SELECT version FROM flyway_schema_history WHERE success = 1 AND version IS NOT NULL ORDER BY installed_rank DESC LIMIT 1")
    printf "%s|%s\n" "$failed_count" "$current_version"
  ')
failed_count=${flyway_state%%|*}
current_version=${flyway_state#*|}
case "$failed_count" in
  ''|*[!0-9]*) fail "Flyway verification returned an invalid failure count" ;;
esac
[ "$failed_count" = "0" ] || fail "Flyway history contains failed migrations"
[ "$current_version" = "$DEPLOY_EXPECTED_FLYWAY_VERSION" ] || \
  fail "Flyway version mismatch: expected $DEPLOY_EXPECTED_FLYWAY_VERSION, got ${current_version:-empty}"

echo "API and Flyway gates passed; starting Web..."
web_cleanup_armed=true
compose up -d --no-build web
compose ps

healthcheck_url=${DEPLOY_HEALTHCHECK_URL:-}
if [ -z "$healthcheck_url" ]; then
  healthcheck_url=$(sed -n 's/^DEPLOY_HEALTHCHECK_URL=//p' \
    "$MACHINING_TIME_ESTIMATION_ENV_FILE" | tail -n 1)
fi
if [ -n "$healthcheck_url" ]; then
  curl -fsSIL --retry 10 --retry-delay 5 "$healthcheck_url"
fi

api_cleanup_armed=false
web_cleanup_armed=false
trap - EXIT HUP INT TERM

echo "Release $DEPLOY_IMAGE_TAG is running. Previous Git SHA images were retained for rollback."
