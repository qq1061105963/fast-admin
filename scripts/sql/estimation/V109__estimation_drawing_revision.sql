ALTER TABLE `biz_est_quote_task`
  ADD COLUMN `drawing_revision` varchar(32) DEFAULT NULL COMMENT '图纸版次' AFTER `part_no`,
  ADD KEY `idx_est_task_part_revision` (`part_no`, `drawing_revision`, `is_deleted`);

ALTER TABLE `biz_est_history_part`
  ADD COLUMN `drawing_revision` varchar(32) DEFAULT NULL COMMENT '图纸版次' AFTER `part_no`,
  ADD KEY `idx_est_history_part_revision` (`part_no`, `drawing_revision`, `enabled`, `is_deleted`);
