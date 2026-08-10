#!/bin/sh
set -eu

project_root=$(CDPATH= cd -- "$(dirname "$0")/.." && pwd)
test_root=$(mktemp -d)

cleanup() {
  rm -rf -- "$test_root"
}
trap cleanup EXIT HUP INT TERM

for script in mysql-backup.sh mysql-restore.sh application-backup.sh \
  application-restore.sh verify-database-target.sh check-default-admin-password.sh \
  check-v117-duplicates.sh release.sh; do
  sh -n "$project_root/deploy/$script"
done

mock_bin="$test_root/bin"
backup_dir="$test_root/backups"
mkdir -p "$mock_bin"
printf '%s\n' '#!/bin/sh' \
  'printf "%s\\n" "-- MySQL dump" "-- Current Database: \`machining_time_estimation\`"' \
  > "$mock_bin/mysqldump"
chmod 700 "$mock_bin/mysqldump"

PATH="$mock_bin:$PATH" MYSQL_BACKUP_DIR="$backup_dir" \
  MYSQL_HOST=127.0.0.1 MYSQL_USER=backup MYSQL_PWD=test \
  MYSQL_DATABASE=machining_time_estimation DB_BACKUP_ONCE=true \
  sh "$project_root/deploy/mysql-backup.sh"

backup_file=$(find "$backup_dir" -type f -name 'machining_time_estimation-*.sql.gz' -print -quit)
[ -n "$backup_file" ] || {
  echo "mysql backup test did not create an archive" >&2
  exit 1
}
gzip -dc "$backup_file" | grep -Fq -- '-- Current Database: `machining_time_estimation`'
case $(ls -ld "$backup_file") in
  -rw-------*) ;;
  *)
    echo "mysql backup archive is not mode 0600" >&2
    exit 1
    ;;
esac
[ -z "$(find "$backup_dir" -type f \( -name '*.tmp' -o -name '*.sql.tmp' \) -print -quit)" ] || {
  echo "mysql backup test left a temporary file" >&2
  exit 1
}

target_check="$project_root/deploy/verify-database-target.sh"
SPRING_DATASOURCE_URL='jdbc:mysql://DB.Example.:3306/machining_time_estimation?useUnicode=true&serverTimezone=Asia/Shanghai' \
  MYSQL_HOST=db.example MYSQL_PORT=3306 MYSQL_DATABASE=machining_time_estimation \
  sh "$target_check" > "$test_root/database-target-hostname.out"
SPRING_DATASOURCE_URL='jdbc:mysql://192.0.2.10/machining_time_estimation?useSSL=false' \
  MYSQL_HOST=192.0.2.10 MYSQL_PORT=3306 MYSQL_DATABASE=machining_time_estimation \
  sh "$target_check" > "$test_root/database-target-ipv4.out"
SPRING_DATASOURCE_URL='jdbc:mysql://db.example:03306/machining_time_estimation' \
  MYSQL_HOST=db.example MYSQL_PORT=3306 MYSQL_DATABASE=machining_time_estimation \
  sh "$target_check" > "$test_root/database-target-numeric-port.out"
for mismatch in host port database; do
  jdbc_url='jdbc:mysql://db.example:3306/machining_time_estimation?useSSL=false'
  backup_host=db.example
  backup_port=3306
  backup_database=machining_time_estimation
  case "$mismatch" in
    host) backup_host=other.example ;;
    port) backup_port=3307 ;;
    database) backup_database=other_database ;;
  esac
  if SPRING_DATASOURCE_URL="$jdbc_url" MYSQL_HOST="$backup_host" \
    MYSQL_PORT="$backup_port" MYSQL_DATABASE="$backup_database" \
    sh "$target_check" > "$test_root/database-target-$mismatch.out" 2>&1; then
    echo "database target check accepted a $mismatch mismatch" >&2
    exit 1
  fi
  grep -q 'Database target mismatch' "$test_root/database-target-$mismatch.out"
done
if SPRING_DATASOURCE_URL='jdbc:mysql://db-a.example,db-b.example/machining_time_estimation' \
  MYSQL_HOST=db-a.example MYSQL_PORT=3306 MYSQL_DATABASE=machining_time_estimation \
  sh "$target_check" > "$test_root/database-target-multihost.out" 2>&1; then
  echo "database target check accepted a multi-host JDBC URL" >&2
  exit 1
fi
grep -q 'must use one IPv4 address or hostname' "$test_root/database-target-multihost.out"

printf '%s\n' '#!/bin/sh' \
  'if [ "${MOCK_MYSQL_FAIL:-false}" = true ]; then exit 1; fi' \
  'case " $* " in' \
  '  *"FROM sys_user"*) printf "%s\n" "${MOCK_DEFAULT_ADMIN_COUNT:-0}" ;;' \
  '  *"information_schema.tables"*) printf "%s\n" "${MOCK_V117_TABLE_COUNT:-11}" ;;' \
  '  *"biz_est_quote_task.task_no"*)' \
  '    if [ "${MOCK_V117_DUPLICATES:-false}" = true ]; then' \
  '      printf "%s\t%s\n" "biz_est_quote_task.task_no" "1"' \
  '    fi ;;' \
  '  *) echo "unexpected mysql invocation: $*" >&2; exit 1 ;;' \
  'esac' > "$mock_bin/mysql"
chmod 700 "$mock_bin/mysql"

default_admin_check="$project_root/deploy/check-default-admin-password.sh"
PATH="$mock_bin:$PATH" MYSQL_HOST=db.example MYSQL_PORT=3306 MYSQL_USER=backup \
  MYSQL_PWD=test MYSQL_DATABASE=machining_time_estimation \
  sh "$default_admin_check" > "$test_root/default-admin.out"
if PATH="$mock_bin:$PATH" MOCK_DEFAULT_ADMIN_COUNT=1 MYSQL_HOST=db.example MYSQL_PORT=3306 \
  MYSQL_USER=backup MYSQL_PWD=test MYSQL_DATABASE=machining_time_estimation \
  sh "$default_admin_check" > "$test_root/default-admin-failure.out" 2>&1; then
  echo "default administrator check accepted admin/admin123" >&2
  exit 1
fi
grep -q 'change the public admin/admin123 default password' \
  "$test_root/default-admin-failure.out"

v117_check="$project_root/deploy/check-v117-duplicates.sh"
PATH="$mock_bin:$PATH" MYSQL_HOST=db.example MYSQL_PORT=3306 MYSQL_USER=backup \
  MYSQL_PWD=test MYSQL_DATABASE=machining_time_estimation \
  sh "$v117_check" > "$test_root/v117-preflight.out"
PATH="$mock_bin:$PATH" MOCK_V117_TABLE_COUNT=0 MYSQL_HOST=db.example MYSQL_PORT=3306 \
  MYSQL_USER=backup MYSQL_PWD=test MYSQL_DATABASE=machining_time_estimation \
  sh "$v117_check" > "$test_root/v117-preflight-new-schema.out"
grep -q 'estimation tables do not exist' "$test_root/v117-preflight-new-schema.out"
if PATH="$mock_bin:$PATH" MOCK_V117_TABLE_COUNT=10 MYSQL_HOST=db.example MYSQL_PORT=3306 \
  MYSQL_USER=backup MYSQL_PWD=test MYSQL_DATABASE=machining_time_estimation \
  sh "$v117_check" > "$test_root/v117-preflight-partial.out" 2>&1; then
  echo "V117 preflight accepted a partial estimation schema" >&2
  exit 1
fi
grep -q 'refused a partial estimation schema' "$test_root/v117-preflight-partial.out"
if PATH="$mock_bin:$PATH" MOCK_V117_DUPLICATES=true MYSQL_HOST=db.example MYSQL_PORT=3306 \
  MYSQL_USER=backup MYSQL_PWD=test MYSQL_DATABASE=machining_time_estimation \
  sh "$v117_check" > "$test_root/v117-preflight-duplicates.out" 2>&1; then
  echo "V117 preflight accepted duplicate active keys" >&2
  exit 1
fi
grep -q 'biz_est_quote_task.task_no' "$test_root/v117-preflight-duplicates.out"

printf '%s\n' '-- Current Database: `machining_time_estimation`' | gzip > "$test_root/restore.sql.gz"
printf '%s\n' 'SPRING_DATASOURCE_URL=dummy' > "$test_root/runtime.env"
if MACHINING_TIME_ESTIMATION_ENV_FILE="$test_root/runtime.env" \
  RESTORE_CONFIRM=restore.sql.gz RESTORE_DATABASE=machining_time_estimation \
  RESTORE_DATABASE_CONFIRM=machining_time_estimation \
  sh "$project_root/deploy/mysql-restore.sh" "$test_root/restore.sql.gz" \
  > "$test_root/restore.out" 2>&1; then
  echo "mysql restore accepted a missing destructive confirmation" >&2
  exit 1
fi
grep -q 'RESTORE_DROP_CONFIRM exactly to: DROP_AND_RECREATE_machining_time_estimation' \
  "$test_root/restore.out"

printf '%s\n' '#!/bin/sh' \
  'case " $* " in' \
  '  *" stop web api "*) exit 0 ;;' \
  '  *" tar -C /app/data -czf - . "*) cat "$MOCK_APPLICATION_ARCHIVE" ;;' \
  '  *" run "*) gzip -t - ;;' \
  '  *) echo "unexpected docker invocation: $*" >&2; exit 1 ;;' \
  'esac' > "$mock_bin/docker"
chmod 700 "$mock_bin/docker"
mkdir -p "$test_root/application-source"
printf '%s\n' 'drawing-data' > "$test_root/application-source/drawing.txt"
tar -czf "$test_root/application-data.tar.gz" -C "$test_root/application-source" .
printf '%s\n' 'SPRING_DATASOURCE_URL=restored' > "$test_root/application-config.env"
PATH="$mock_bin:$PATH" MOCK_APPLICATION_ARCHIVE="$test_root/application-data.tar.gz" \
  MACHINING_TIME_ESTIMATION_ENV_FILE="$test_root/runtime.env" \
  sh "$project_root/deploy/application-backup.sh" "$test_root/application-backups" \
  > "$test_root/application-backup.out"
application_backup=$(find "$test_root/application-backups" -type f \
  -name 'machining-time-estimation-application-data-*.tar.gz' -print -quit)
config_backup=$(find "$test_root/application-backups" -type f \
  -name 'machining-time-estimation-application-config-*.env' -print -quit)
[ -n "$application_backup" ] && [ -n "$config_backup" ]
gzip -t "$application_backup"
cmp "$test_root/runtime.env" "$config_backup"
for backup_artifact in "$application_backup" "$config_backup"; do
  case $(ls -ld "$backup_artifact") in
    -rw-------*) ;;
    *)
      echo "application backup file is not mode 0600: $backup_artifact" >&2
      exit 1
      ;;
  esac
done
PATH="$mock_bin:$PATH" MACHINING_TIME_ESTIMATION_ENV_FILE="$test_root/runtime.env" \
  RESTORE_APPLICATION_CONFIRM=application-data.tar.gz \
  RESTORE_CONFIG_CONFIRM=application-config.env \
  RESTORE_SKIP_APPLICATION_SAFETY_BACKUP=true \
  sh "$project_root/deploy/application-restore.sh" \
  "$test_root/application-data.tar.gz" "$test_root/application-config.env" \
  > "$test_root/application-restore.out"
cmp "$test_root/application-config.env" "$test_root/runtime.env"

tar -czPf "$test_root/unsafe-application-data.tar.gz" \
  "$test_root/application-source/drawing.txt"
if PATH="$mock_bin:$PATH" MACHINING_TIME_ESTIMATION_ENV_FILE="$test_root/runtime.env" \
  RESTORE_APPLICATION_CONFIRM=unsafe-application-data.tar.gz \
  RESTORE_CONFIG_CONFIRM=application-config.env \
  RESTORE_SKIP_APPLICATION_SAFETY_BACKUP=true \
  sh "$project_root/deploy/application-restore.sh" \
  "$test_root/unsafe-application-data.tar.gz" "$test_root/application-config.env" \
  > "$test_root/unsafe-application-restore.out" 2>&1; then
  echo "application restore accepted an absolute archive path" >&2
  exit 1
fi
grep -q 'contains an unsafe path' "$test_root/unsafe-application-restore.out"

mkdir -p "$test_root/link-application-source"
ln -s /tmp "$test_root/link-application-source/external-link"
tar -czf "$test_root/link-application-data.tar.gz" \
  -C "$test_root/link-application-source" .
if PATH="$mock_bin:$PATH" MACHINING_TIME_ESTIMATION_ENV_FILE="$test_root/runtime.env" \
  RESTORE_APPLICATION_CONFIRM=link-application-data.tar.gz \
  RESTORE_CONFIG_CONFIRM=application-config.env \
  RESTORE_SKIP_APPLICATION_SAFETY_BACKUP=true \
  sh "$project_root/deploy/application-restore.sh" \
  "$test_root/link-application-data.tar.gz" "$test_root/application-config.env" \
  > "$test_root/link-application-restore.out" 2>&1; then
  echo "application restore accepted a symbolic link" >&2
  exit 1
fi
grep -q 'contains a link or unsupported entry type' \
  "$test_root/link-application-restore.out"

printf '%s\n' \
  'SPRING_DATASOURCE_URL=jdbc:mysql://db.example/machining_time_estimation' \
  'SPRING_DATASOURCE_USERNAME=app' \
  'SPRING_DATASOURCE_PASSWORD=test' \
  'REDIS_PASSWORD=test' \
  'MYSQL_BACKUP_HOST=db.example' \
  'MYSQL_BACKUP_DATABASE=machining_time_estimation' \
  'MYSQL_BACKUP_USER=backup' \
  'MYSQL_BACKUP_PASSWORD=test' \
  'DEPLOY_HEALTHCHECK_URL=' > "$test_root/release.env"

printf '%s\n' '#!/bin/sh' \
  'case " $* " in' \
  '  *" config --quiet "*) event=config ;;' \
  '  *"verify-database-target.sh"*) event=database-target-check ;;' \
  '  *"check-default-admin-password.sh"*) event=default-admin-check ;;' \
  '  *" stop web api "*) event=stop-services ;;' \
  '  *" stop api "*) event=cleanup-api ;;' \
  '  *" tar -C /app/data -czf - . "*) event=application-backup ;;' \
  '  *" --profile backup run --rm -T mysql-backup "*) event=database-backup ;;' \
  '  *"check-v117-duplicates.sh"*) event=v117-preflight ;;' \
  '  *" build api web "*) event=build-images ;;' \
  '  *" up -d --no-build --scale api=1 redis api "*) event=start-api ;;' \
  '  *" exec -T api curl "*) event=api-readiness ;;' \
  '  *" --entrypoint /bin/sh mysql-backup -c "*) event=flyway-check ;;' \
  '  *" up -d --no-build web "*) event=start-web ;;' \
  '  *" ps "*) event=compose-ps ;;' \
  '  *) echo "unexpected docker invocation: $*" >&2; exit 1 ;;' \
  'esac' \
  'printf "%s\n" "$event" >> "$MOCK_DOCKER_LOG"' \
  'case "$event" in' \
  '  database-target-check) [ "${MOCK_DATABASE_TARGET_FAIL:-false}" != true ] ;;' \
  '  default-admin-check) [ "${MOCK_DEFAULT_ADMIN_FAIL:-false}" != true ] ;;' \
  '  application-backup) cat "$MOCK_APPLICATION_ARCHIVE" ;;' \
  '  database-backup) [ "${MOCK_DATABASE_BACKUP_FAIL:-false}" != true ] ;;' \
  '  v117-preflight) [ "${MOCK_V117_PREFLIGHT_FAIL:-false}" != true ] ;;' \
  '  start-api) [ "${MOCK_START_API_FAIL:-false}" != true ] ;;' \
  '  api-readiness) [ "${MOCK_READINESS_FAIL:-false}" != true ] ;;' \
  '  flyway-check) printf "0|%s\n" "${MOCK_FLYWAY_VERSION:-119}" ;;' \
  'esac' > "$mock_bin/docker"
chmod 700 "$mock_bin/docker"

release_sha=$(git -C "$project_root" rev-parse HEAD)
release_log="$test_root/release.log"
PATH="$mock_bin:$PATH" MOCK_DOCKER_LOG="$release_log" \
  MOCK_APPLICATION_ARCHIVE="$test_root/application-data.tar.gz" \
  MACHINING_TIME_ESTIMATION_ENV_FILE="$test_root/release.env" \
  DEPLOY_BACKUP_DIR="$test_root/release-backups" \
  DEPLOY_IMAGE_TAG="$release_sha" DEPLOY_EXPECTED_FLYWAY_VERSION=119 \
  sh "$project_root/deploy/release.sh" > "$test_root/release.out"
printf '%s\n' config database-target-check default-admin-check stop-services application-backup \
  database-backup v117-preflight build-images start-api api-readiness \
  flyway-check start-web compose-ps \
  > "$test_root/release.expected"
cmp "$test_root/release.expected" "$release_log"

: > "$release_log"
if PATH="$mock_bin:$PATH" MOCK_DOCKER_LOG="$release_log" \
  MOCK_APPLICATION_ARCHIVE="$test_root/application-data.tar.gz" \
  MOCK_DATABASE_TARGET_FAIL=true \
  MACHINING_TIME_ESTIMATION_ENV_FILE="$test_root/release.env" \
  DEPLOY_BACKUP_DIR="$test_root/database-target-failure-backups" \
  DEPLOY_IMAGE_TAG="$release_sha" DEPLOY_EXPECTED_FLYWAY_VERSION=119 \
  sh "$project_root/deploy/release.sh" \
  > "$test_root/database-target-failure.out" 2>&1; then
  echo "release accepted mismatched application and backup database targets" >&2
  exit 1
fi
printf '%s\n' config database-target-check > "$test_root/database-target-failure.expected"
cmp "$test_root/database-target-failure.expected" "$release_log"

: > "$release_log"
if PATH="$mock_bin:$PATH" MOCK_DOCKER_LOG="$release_log" \
  MOCK_APPLICATION_ARCHIVE="$test_root/application-data.tar.gz" \
  MOCK_DEFAULT_ADMIN_FAIL=true \
  MACHINING_TIME_ESTIMATION_ENV_FILE="$test_root/release.env" \
  DEPLOY_BACKUP_DIR="$test_root/default-admin-failure-backups" \
  DEPLOY_IMAGE_TAG="$release_sha" DEPLOY_EXPECTED_FLYWAY_VERSION=119 \
  sh "$project_root/deploy/release.sh" \
  > "$test_root/default-admin-release-failure.out" 2>&1; then
  echo "release accepted the public default administrator password" >&2
  exit 1
fi
printf '%s\n' config database-target-check default-admin-check \
  > "$test_root/default-admin-release-failure.expected"
cmp "$test_root/default-admin-release-failure.expected" "$release_log"

: > "$release_log"
if PATH="$mock_bin:$PATH" MOCK_DOCKER_LOG="$release_log" \
  MOCK_APPLICATION_ARCHIVE="$test_root/application-data.tar.gz" \
  MOCK_DATABASE_BACKUP_FAIL=true \
  MACHINING_TIME_ESTIMATION_ENV_FILE="$test_root/release.env" \
  DEPLOY_BACKUP_DIR="$test_root/database-backup-failure-backups" \
  DEPLOY_IMAGE_TAG="$release_sha" DEPLOY_EXPECTED_FLYWAY_VERSION=119 \
  sh "$project_root/deploy/release.sh" \
  > "$test_root/database-backup-failure.out" 2>&1; then
  echo "release accepted a failed database backup" >&2
  exit 1
fi
if grep -Eq '^(build-images|start-api|start-web)$' "$release_log"; then
  echo "release continued after the database backup failed" >&2
  exit 1
fi

: > "$release_log"
if PATH="$mock_bin:$PATH" MOCK_DOCKER_LOG="$release_log" \
  MOCK_APPLICATION_ARCHIVE="$test_root/application-data.tar.gz" \
  MOCK_V117_PREFLIGHT_FAIL=true \
  MACHINING_TIME_ESTIMATION_ENV_FILE="$test_root/release.env" \
  DEPLOY_BACKUP_DIR="$test_root/v117-preflight-failure-backups" \
  DEPLOY_IMAGE_TAG="$release_sha" DEPLOY_EXPECTED_FLYWAY_VERSION=119 \
  sh "$project_root/deploy/release.sh" \
  > "$test_root/v117-preflight-failure.out" 2>&1; then
  echo "release accepted a failed V117 duplicate preflight" >&2
  exit 1
fi
if grep -Eq '^(build-images|start-api|cleanup-api|start-web)$' "$release_log"; then
  echo "release continued or stopped an API after the preflight failed before API startup" >&2
  exit 1
fi

: > "$release_log"
if PATH="$mock_bin:$PATH" MOCK_DOCKER_LOG="$release_log" \
  MOCK_APPLICATION_ARCHIVE="$test_root/application-data.tar.gz" \
  MOCK_START_API_FAIL=true \
  MACHINING_TIME_ESTIMATION_ENV_FILE="$test_root/release.env" \
  DEPLOY_BACKUP_DIR="$test_root/api-start-failure-backups" \
  DEPLOY_IMAGE_TAG="$release_sha" DEPLOY_EXPECTED_FLYWAY_VERSION=119 \
  sh "$project_root/deploy/release.sh" \
  > "$test_root/api-start-failure.out" 2>&1; then
  echo "release accepted a failed API startup" >&2
  exit 1
fi
grep -q '^cleanup-api$' "$release_log"

: > "$release_log"
if PATH="$mock_bin:$PATH" MOCK_DOCKER_LOG="$release_log" \
  MOCK_APPLICATION_ARCHIVE="$test_root/application-data.tar.gz" \
  MOCK_READINESS_FAIL=true \
  MACHINING_TIME_ESTIMATION_ENV_FILE="$test_root/release.env" \
  DEPLOY_BACKUP_DIR="$test_root/readiness-failure-backups" \
  DEPLOY_IMAGE_TAG="$release_sha" DEPLOY_EXPECTED_FLYWAY_VERSION=119 \
  sh "$project_root/deploy/release.sh" \
  > "$test_root/readiness-failure.out" 2>&1; then
  echo "release accepted a failed API readiness check" >&2
  exit 1
fi
if grep -q '^start-web$' "$release_log"; then
  echo "release started Web after API readiness failed" >&2
  exit 1
fi
grep -q '^cleanup-api$' "$release_log"

: > "$release_log"
if PATH="$mock_bin:$PATH" MOCK_DOCKER_LOG="$release_log" \
  MOCK_APPLICATION_ARCHIVE="$test_root/application-data.tar.gz" \
  MOCK_FLYWAY_VERSION=118 \
  MACHINING_TIME_ESTIMATION_ENV_FILE="$test_root/release.env" \
  DEPLOY_BACKUP_DIR="$test_root/flyway-failure-backups" \
  DEPLOY_IMAGE_TAG="$release_sha" DEPLOY_EXPECTED_FLYWAY_VERSION=119 \
  sh "$project_root/deploy/release.sh" \
  > "$test_root/flyway-failure.out" 2>&1; then
  echo "release accepted an unexpected Flyway version" >&2
  exit 1
fi
grep -q 'Flyway version mismatch: expected 119, got 118' \
  "$test_root/flyway-failure.out"
if grep -q '^start-web$' "$release_log"; then
  echo "release started Web after Flyway verification failed" >&2
  exit 1
fi
grep -q '^cleanup-api$' "$release_log"

: > "$release_log"
if PATH="$mock_bin:$PATH" MOCK_DOCKER_LOG="$release_log" \
  MOCK_APPLICATION_ARCHIVE="$test_root/application-data.tar.gz" \
  MACHINING_TIME_ESTIMATION_ENV_FILE="$test_root/release.env" \
  DEPLOY_BACKUP_DIR="$test_root/wrong-revision-backups" \
  DEPLOY_IMAGE_TAG=aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa \
  DEPLOY_EXPECTED_FLYWAY_VERSION=119 \
  sh "$project_root/deploy/release.sh" \
  > "$test_root/wrong-revision.out" 2>&1; then
  echo "release accepted an image tag that does not match Git HEAD" >&2
  exit 1
fi
grep -q 'DEPLOY_IMAGE_TAG must match the checked-out Git revision' \
  "$test_root/wrong-revision.out"
[ ! -s "$release_log" ] || {
  echo "release invoked Docker before rejecting the mismatched Git SHA" >&2
  exit 1
}

grep -q 'tesseract-ocr-chi-sim' "$project_root/deploy/Dockerfile.api"
grep -q 'tesseract-ocr-eng' "$project_root/deploy/Dockerfile.api"
grep -q 'mvn -B clean verify' "$project_root/.github/workflows/deploy.yml"
grep -Fq 'pnpm exec vitest run --dom apps/src/views/estimation apps/src/api/estimation' \
  "$project_root/.github/workflows/deploy.yml"
grep -q 'actuator/health/readiness' "$project_root/deploy/release.sh"
grep -q 'cancel-in-progress: false' "$project_root/.github/workflows/deploy.yml"
grep -q 'DEPLOY_IMAGE_TAG=\$GITHUB_SHA' "$project_root/.github/workflows/deploy.yml"
grep -q 'run: sh deploy/release.sh' "$project_root/.github/workflows/deploy.yml"
if grep -Eq 'docker image prune|up -d --build' \
  "$project_root/.github/workflows/deploy.yml"; then
  echo "deployment workflow must retain rollback images and use the gated release script" >&2
  exit 1
fi
latest_migration=$(find "$project_root/scripts/sql/estimation" -type f \
  -name 'V*__*.sql' -exec basename {} \; \
  | sed -E 's/^V([0-9]+)__.*$/\1/' | sort -n | tail -n 1)
grep -q "DEPLOY_EXPECTED_FLYWAY_VERSION=$latest_migration" \
  "$project_root/.github/workflows/deploy.yml"
grep -Fq 'machining-time-estimation-api:${DEPLOY_IMAGE_TAG:?' \
  "$project_root/deploy/docker-compose.yml"
grep -Fq 'machining-time-estimation-web:${DEPLOY_IMAGE_TAG:?' \
  "$project_root/deploy/docker-compose.yml"
grep -q 'MANAGEMENT_ENDPOINT_HEALTH_GROUP_READINESS_INCLUDE: readinessState,db,redis,diskSpace' \
  "$project_root/deploy/docker-compose.yml"
grep -q 'application-data-tool' "$project_root/deploy/application-backup.sh"
grep -q 'verify-database-target.sh' "$project_root/deploy/release.sh"
grep -q 'check-default-admin-password.sh' "$project_root/deploy/release.sh"
grep -q 'check-v117-duplicates.sh' "$project_root/deploy/release.sh"
if grep -Eq 'machining-time-estimation-(api|web):latest' \
  "$project_root/deploy/docker-compose.yml"; then
  echo "application images must use a Git SHA tag" >&2
  exit 1
fi
if grep -Eq '^[[:space:]]*compose up .*web' "$project_root/deploy/mysql-restore.sh"; then
  echo "mysql restore must not start Web" >&2
  exit 1
fi

echo "Deploy script checks passed"
