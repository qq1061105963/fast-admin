-- Flyway V113: 已定稿报价的实际工时反馈与预测误差样本
SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS `biz_est_time_feedback` (
  `id` varchar(32) NOT NULL,
  `task_id` varchar(32) NOT NULL,
  `scheme_id` varchar(32) NOT NULL,
  `step_id` varchar(32) NOT NULL,
  `seq_no` int NOT NULL,
  `process_name` varchar(128) NOT NULL,
  `completed_quantity` int NOT NULL,
  `predicted_run_minutes_per_piece` decimal(18,4) NOT NULL,
  `predicted_run_total_minutes` decimal(18,4) NOT NULL,
  `predicted_setup_minutes` decimal(18,4) NOT NULL,
  `actual_run_total_minutes` decimal(18,4) NOT NULL,
  `actual_setup_minutes` decimal(18,4) NOT NULL,
  `run_error_rate` decimal(12,6) DEFAULT NULL,
  `setup_error_rate` decimal(12,6) DEFAULT NULL,
  `occurred_at` date NOT NULL,
  `operator_id` varchar(32) DEFAULT NULL,
  `remark` varchar(1000) DEFAULT NULL,
  `created_by` varchar(64) DEFAULT NULL,
  `created_id` varchar(32) DEFAULT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `updated_by` varchar(64) DEFAULT NULL,
  `updated_id` varchar(32) DEFAULT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `is_deleted` tinyint(1) NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_est_feedback_step` (`task_id`, `step_id`, `is_deleted`),
  KEY `idx_est_feedback_scheme` (`scheme_id`, `occurred_at`),
  CONSTRAINT `chk_est_feedback_quantity` CHECK (`completed_quantity` > 0),
  CONSTRAINT `chk_est_feedback_actual` CHECK (`actual_run_total_minutes` >= 0 AND `actual_setup_minutes` >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='已定稿报价实际工时反馈';

INSERT INTO `sys_menu`
(`id`,`pid`,`name`,`code`,`type`,`status`,`meta_title`,`meta_order`,`remark`,`created_by`,`is_deleted`)
VALUES
('estimation_feedback_edit','estimation_quote','EstimationFeedbackEdit','estimation:feedback:edit',3,1,
 '实际工时回填',80,'回填已定稿方案的实际工时并形成评估样本','system',0)
ON DUPLICATE KEY UPDATE `pid`=VALUES(`pid`),`name`=VALUES(`name`),`code`=VALUES(`code`),
 `type`=VALUES(`type`),`status`=VALUES(`status`),`meta_title`=VALUES(`meta_title`),
 `meta_order`=VALUES(`meta_order`),`remark`=VALUES(`remark`),`is_deleted`=0;

INSERT IGNORE INTO `sys_roles_menus` (`role_id`, `menu_id`)
SELECT r.id, 'estimation_feedback_edit'
FROM `sys_role` r
WHERE r.code = 'System' AND r.is_deleted = 0 AND r.is_enabled = 1;
