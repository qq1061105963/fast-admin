#!/bin/sh
set -eu
umask 077

usage() {
  echo "Usage: MACHINING_TIME_ESTIMATION_ENV_FILE=/secure/.env RESTORE_APPLICATION_CONFIRM=<data-file-name> RESTORE_CONFIG_CONFIRM=<config-file-name> $0 <application-data.tar.gz> <application-config.env>" >&2
  exit 2
}

[ "$#" -eq 2 ] || usage

data_file=$1
config_file=$2
data_name=$(basename "$data_file")
config_name=$(basename "$config_file")
compose_file=${COMPOSE_FILE:-deploy/docker-compose.yml}
project_name=${COMPOSE_PROJECT_NAME:-machining-time-estimation}

[ -n "${MACHINING_TIME_ESTIMATION_ENV_FILE:-}" ] || {
  echo "MACHINING_TIME_ESTIMATION_ENV_FILE is required" >&2
  exit 2
}
[ -f "$MACHINING_TIME_ESTIMATION_ENV_FILE" ] || {
  echo "Current environment file not found: $MACHINING_TIME_ESTIMATION_ENV_FILE" >&2
  exit 2
}
[ -r "$data_file" ] || {
  echo "Application data backup is not readable: $data_file" >&2
  exit 2
}
[ -r "$config_file" ] || {
  echo "Configuration backup is not readable: $config_file" >&2
  exit 2
}
[ -f "$compose_file" ] || {
  echo "Compose file not found: $compose_file" >&2
  exit 2
}
[ "${RESTORE_APPLICATION_CONFIRM:-}" = "$data_name" ] || {
  echo "Restore refused. Set RESTORE_APPLICATION_CONFIRM exactly to: $data_name" >&2
  exit 2
}
[ "${RESTORE_CONFIG_CONFIRM:-}" = "$config_name" ] || {
  echo "Restore refused. Set RESTORE_CONFIG_CONFIRM exactly to: $config_name" >&2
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
command -v tar >/dev/null 2>&1 || {
  echo "tar command not found" >&2
  exit 2
}

gzip -t "$data_file"
if ! tar -tzf "$data_file" >/dev/null; then
  echo "Application data backup is not a valid tar archive" >&2
  exit 2
fi
if ! tar -tzf "$data_file" | awk '
  /^\// { unsafe = 1 }
  {
    count = split($0, parts, "/")
    for (part_index = 1; part_index <= count; part_index++) {
      if (parts[part_index] == "..") unsafe = 1
    }
  }
  END { exit unsafe ? 1 : 0 }
'; then
  echo "Application data backup contains an unsafe path" >&2
  exit 2
fi
if ! tar -tvzf "$data_file" | awk '
  {
    entry_type = substr($0, 1, 1)
    if (entry_type != "-" && entry_type != "d") unsafe = 1
  }
  END { exit unsafe ? 1 : 0 }
'; then
  echo "Application data backup contains a link or unsupported entry type" >&2
  exit 2
fi

compose() {
  docker compose --env-file "$MACHINING_TIME_ESTIMATION_ENV_FILE" \
    -p "$project_name" -f "$compose_file" "$@"
}

echo "Stopping Web and API..."
compose stop web api

if [ "${RESTORE_SKIP_APPLICATION_SAFETY_BACKUP:-false}" != "true" ]; then
  safety_dir="$(dirname "$data_file")/pre-application-restore-$(date +%Y%m%d-%H%M%S)"
  echo "Creating pre-restore application safety backup: $safety_dir"
  MACHINING_TIME_ESTIMATION_ENV_FILE="$MACHINING_TIME_ESTIMATION_ENV_FILE" \
    COMPOSE_FILE="$compose_file" COMPOSE_PROJECT_NAME="$project_name" \
    sh "$(dirname "$0")/application-backup.sh" "$safety_dir"
else
  echo "WARNING: pre-restore application safety backup explicitly skipped"
fi

echo "Replacing LOCAL application data..."
if ! compose run --rm -T --no-deps --user 0:0 --entrypoint /bin/sh api -c '
  set -eu
  [ -d /app/data ]
  find /app/data -mindepth 1 -maxdepth 1 -exec rm -rf -- {} +
  tar -xzf - -C /app/data
  chown -R app:app /app/data
' < "$data_file"; then
  echo "Application data restore failed. Web and API remain stopped." >&2
  exit 1
fi

config_target_tmp="${MACHINING_TIME_ESTIMATION_ENV_FILE}.restore.$$"
trap 'rm -f -- "$config_target_tmp"' EXIT HUP INT TERM
cp "$config_file" "$config_target_tmp"
chmod 600 "$config_target_tmp"
mv "$config_target_tmp" "$MACHINING_TIME_ESTIMATION_ENV_FILE"
trap - EXIT HUP INT TERM

echo "Application data and runtime configuration restored. Web and API remain stopped."
echo "Start Redis and API only, verify actuator readiness and business file smoke checks, then start Web manually."
