-- Flyway V111: 保留成功导入的历史 Excel 来源文件
ALTER TABLE `biz_est_history_part`
  ADD COLUMN `source_file_id` varchar(32) DEFAULT NULL AFTER `source_no`,
  ADD KEY `idx_est_history_source_file` (`source_file_id`);
