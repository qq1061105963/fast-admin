-- Flyway V05: 培训统计快照
SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS `biz_stat_snapshot` (
  `id` varchar(32) NOT NULL COMMENT '主键',
  `snapshot_date` date NOT NULL COMMENT '快照日期',
  `dimension_type` varchar(32) NOT NULL COMMENT '统计维度',
  `dimension_value` varchar(64) NOT NULL COMMENT '维度值',
  `metrics_json` json NOT NULL COMMENT '指标JSON',
  `created_by` varchar(64) DEFAULT NULL,
  `created_id` varchar(32) DEFAULT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `updated_by` varchar(64) DEFAULT NULL,
  `updated_id` varchar(32) DEFAULT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `is_deleted` tinyint(1) NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_stat_snapshot` (`snapshot_date`, `dimension_type`, `dimension_value`, `is_deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='培训统计快照';
