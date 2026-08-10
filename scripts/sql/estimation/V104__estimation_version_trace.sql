-- Flyway V104: 报价版本来源追溯
ALTER TABLE `biz_est_quote_task`
  ADD COLUMN `source_task_id` varchar(32) DEFAULT NULL AFTER `version`,
  ADD KEY `idx_est_task_source` (`source_task_id`);
