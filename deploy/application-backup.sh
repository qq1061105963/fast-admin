#!/bin/sh
set -eu
umask 077

usage() {
  echo "Usage: MACHINING_TIME_ESTIMATION_ENV_FILE=/secure/.env $0 <backup-directory>" >&2
  exit 2
}

[ "$#" -eq 1 ] || usage

backup_dir=$1
compose_file=${COMPOSE_FILE:-deploy/docker-compose.yml}
project_name=${COMPOSE_PROJECT_NAME:-machining-time-estimation}
data_tmp=
config_tmp=

case "$backup_dir" in
  ''|/)
    echo "A dedicated backup directory is required" >&2
    exit 2
    ;;
esac

cleanup() {
  [ -z "${data_tmp:-}" ] || rm -f -- "$data_tmp"
  [ -z "${config_tmp:-}" ] || rm -f -- "$config_tmp"
}

trap cleanup EXIT
trap 'exit 130' HUP INT TERM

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
command -v docker >/dev/null 2>&1 || {
  echo "docker command not found" >&2
  exit 2
}
command -v gzip >/dev/null 2>&1 || {
  echo "gzip command not found" >&2
  exit 2
}

mkdir -p "$backup_dir"
chmod 700 "$backup_dir"
backup_dir=$(cd "$backup_dir" && pwd -P)

compose() {
  docker compose --env-file "$MACHINING_TIME_ESTIMATION_ENV_FILE" \
    -p "$project_name" -f "$compose_file" "$@"
}

timestamp=$(date +%Y%m%d-%H%M%S)
data_file="${backup_dir}/${project_name}-application-data-${timestamp}.tar.gz"
config_file="${backup_dir}/${project_name}-application-config-${timestamp}.env"
data_tmp="${data_file}.tmp"
config_tmp="${config_file}.tmp"

echo "Stopping Web and API to create a consistent LOCAL file snapshot..."
compose stop web api

if ! compose --profile tools run --rm -T --no-deps --user 0:0 \
  --entrypoint /bin/sh application-data-tool \
  -c 'tar -C /app/data -czf - .' > "$data_tmp"; then
  echo "Application data backup failed. Web and API remain stopped." >&2
  exit 1
fi
gzip -t "$data_tmp"
mv "$data_tmp" "$data_file"
chmod 600 "$data_file"
data_tmp=

cp "$MACHINING_TIME_ESTIMATION_ENV_FILE" "$config_tmp"
chmod 600 "$config_tmp"
mv "$config_tmp" "$config_file"
config_tmp=

echo "Application data backup: $data_file"
echo "Runtime configuration backup: $config_file"
echo "Both files are mode 0600. Store the plaintext configuration backup in encrypted off-host storage."
echo "Web and API remain stopped; restart them manually after verifying the backup files."
