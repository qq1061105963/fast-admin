-- Flyway V96: 默认每日培训统计快照任务
SET NAMES utf8mb4;

INSERT INTO `sys_job` (
  `id`, `job_name`, `job_group`, `bean_name`, `method_name`, `method_params`,
  `cron_expression`, `misfire_policy`, `concurrent`, `status`, `remark`,
  `created_by`, `created_at`, `updated_by`, `updated_at`, `is_deleted`
)
SELECT
  'qixian_stat_daily_snapshot', '每日培训统计快照', 'QIXIAN',
  'statSnapshotJob', 'execute', NULL, '0 10 0 * * ?', 2, 0, 1,
  '每日00:10生成全量培训统计快照',
  'system', CURRENT_TIMESTAMP, 'system', CURRENT_TIMESTAMP, 0
WHERE NOT EXISTS (
  SELECT 1 FROM `sys_job`
  WHERE `job_name` = '每日培训统计快照'
    AND `job_group` = 'QIXIAN'
    AND `is_deleted` = 0
);
