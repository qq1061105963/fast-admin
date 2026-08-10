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

mysql_query() {
  mysql --default-character-set=utf8mb4 \
    --host="$MYSQL_HOST" --port="$mysql_port" --user="$MYSQL_USER" \
    "$database_name" --batch --skip-column-names -e "$1"
}

table_count=$(mysql_query "
  SELECT COUNT(*)
  FROM information_schema.tables
  WHERE table_schema = DATABASE()
    AND table_name IN (
      'biz_est_quote_task', 'biz_est_similar_candidate', 'biz_est_quote_step',
      'biz_est_drawing_preview', 'biz_est_process', 'biz_est_equipment_rate',
      'biz_est_material_price', 'biz_est_pricing_rule', 'biz_est_history_part',
      'biz_est_history_step', 'biz_est_time_feedback'
    )
" | tr -d '[:space:]')

case "$table_count" in
  0)
    echo "V117 duplicate preflight skipped: estimation tables do not exist in the new base schema."
    exit 0
    ;;
  11) ;;
  ''|*[!0-9]*) fail "V117 duplicate preflight returned an invalid table count" ;;
  *) fail "V117 duplicate preflight refused a partial estimation schema: expected 11 tables, found $table_count" ;;
esac

duplicate_groups=$(mysql_query "
  SELECT 'biz_est_quote_task.task_no', COUNT(*) FROM (
    SELECT task_no FROM biz_est_quote_task
    WHERE is_deleted = 0 GROUP BY task_no HAVING COUNT(*) > 1
  ) duplicate_task_no
  UNION ALL
  SELECT 'biz_est_quote_task.source_task_id', COUNT(*) FROM (
    SELECT source_task_id FROM biz_est_quote_task
    WHERE is_deleted = 0 AND review_status <> 'VOIDED' AND source_task_id IS NOT NULL
    GROUP BY source_task_id HAVING COUNT(*) > 1
  ) duplicate_task_source
  UNION ALL
  SELECT 'biz_est_similar_candidate.task_id_rank_no', COUNT(*) FROM (
    SELECT task_id, rank_no FROM biz_est_similar_candidate
    WHERE is_deleted = 0 GROUP BY task_id, rank_no HAVING COUNT(*) > 1
  ) duplicate_candidate_rank
  UNION ALL
  SELECT 'biz_est_quote_step.scheme_id_seq_no', COUNT(*) FROM (
    SELECT scheme_id, seq_no FROM biz_est_quote_step
    WHERE is_deleted = 0 GROUP BY scheme_id, seq_no HAVING COUNT(*) > 1
  ) duplicate_step_seq
  UNION ALL
  SELECT 'biz_est_drawing_preview.task_file_page', COUNT(*) FROM (
    SELECT task_id, source_file_id, page_no FROM biz_est_drawing_preview
    WHERE is_deleted = 0 GROUP BY task_id, source_file_id, page_no HAVING COUNT(*) > 1
  ) duplicate_preview_page
  UNION ALL
  SELECT 'biz_est_process.code', COUNT(*) FROM (
    SELECT code FROM biz_est_process
    WHERE is_deleted = 0 GROUP BY code HAVING COUNT(*) > 1
  ) duplicate_process_code
  UNION ALL
  SELECT 'biz_est_equipment_rate.code_version', COUNT(*) FROM (
    SELECT equipment_code, version FROM biz_est_equipment_rate
    WHERE is_deleted = 0 GROUP BY equipment_code, version HAVING COUNT(*) > 1
  ) duplicate_rate_version
  UNION ALL
  SELECT 'biz_est_material_price.code_version', COUNT(*) FROM (
    SELECT material_code, version FROM biz_est_material_price
    WHERE is_deleted = 0 GROUP BY material_code, version HAVING COUNT(*) > 1
  ) duplicate_material_version
  UNION ALL
  SELECT 'biz_est_pricing_rule.code_version', COUNT(*) FROM (
    SELECT code, version FROM biz_est_pricing_rule
    WHERE is_deleted = 0 GROUP BY code, version HAVING COUNT(*) > 1
  ) duplicate_rule_version
  UNION ALL
  SELECT 'biz_est_history_part.source_task_id', COUNT(*) FROM (
    SELECT source_task_id FROM biz_est_history_part
    WHERE is_deleted = 0 AND source_task_id IS NOT NULL
    GROUP BY source_task_id HAVING COUNT(*) > 1
  ) duplicate_history_source
  UNION ALL
  SELECT 'biz_est_history_part.part_revision', COUNT(*) FROM (
    SELECT TRIM(part_no), COALESCE(TRIM(drawing_revision), '') FROM biz_est_history_part
    WHERE is_deleted = 0
    GROUP BY TRIM(part_no), COALESCE(TRIM(drawing_revision), '') HAVING COUNT(*) > 1
  ) duplicate_history_revision
  UNION ALL
  SELECT 'biz_est_history_step.part_seq_no', COUNT(*) FROM (
    SELECT history_part_id, seq_no FROM biz_est_history_step
    WHERE is_deleted = 0 GROUP BY history_part_id, seq_no HAVING COUNT(*) > 1
  ) duplicate_history_step
  UNION ALL
  SELECT 'biz_est_time_feedback.task_step', COUNT(*) FROM (
    SELECT task_id, step_id FROM biz_est_time_feedback
    WHERE is_deleted = 0 GROUP BY task_id, step_id HAVING COUNT(*) > 1
  ) duplicate_feedback_step
" | awk '$2 != 0')

if [ -n "$duplicate_groups" ]; then
  echo "V117 duplicate preflight failed; duplicate group counts:" >&2
  printf '%s\n' "$duplicate_groups" >&2
  exit 1
fi

echo "V117 duplicate preflight passed."
