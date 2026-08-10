-- Flyway V106: 分析取消代次保护、审核撤回和定稿历史沉淀
ALTER TABLE `biz_est_quote_task`
  ADD COLUMN `analysis_generation` int NOT NULL DEFAULT 0 AFTER `analysis_status`;

ALTER TABLE `biz_est_analysis_snapshot`
  ADD COLUMN `analysis_generation` int NOT NULL DEFAULT 0 AFTER `file_id`,
  ADD KEY `idx_est_snapshot_generation` (`task_id`, `analysis_generation`, `status`);

ALTER TABLE `biz_est_history_part`
  ADD COLUMN `source_task_id` varchar(32) DEFAULT NULL AFTER `source_no`,
  ADD UNIQUE KEY `uk_est_history_source_task` (`source_task_id`);
