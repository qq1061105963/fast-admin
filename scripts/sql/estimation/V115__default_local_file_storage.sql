-- Flyway V115: 没有激活文件存储时提供可直接使用的本地存储
SET NAMES utf8mb4;

INSERT INTO `sys_file_config` (
  `id`, `name`, `type`, `config`, `url_prefix`, `is_active`, `remark`,
  `created_by`, `created_id`, `created_at`, `updated_by`, `updated_id`, `updated_at`, `is_deleted`
)
SELECT
  'estimation_local_storage_v115',
  '工时测算默认本地存储',
  'LOCAL',
  JSON_OBJECT('basePath', './data'),
  '',
  1,
  '系统初始化默认配置；生产多实例部署应改用共享对象存储',
  'system',
  NULL,
  CURRENT_TIMESTAMP,
  'system',
  NULL,
  CURRENT_TIMESTAMP,
  0
FROM DUAL
WHERE NOT EXISTS (
  SELECT 1 FROM `sys_file_config` WHERE `is_active` = 1 AND `is_deleted` = 0
);
