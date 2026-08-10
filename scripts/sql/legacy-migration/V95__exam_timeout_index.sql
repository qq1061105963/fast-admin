ALTER TABLE `biz_exam_record`
  ADD KEY `idx_exam_record_timeout` (`status`, `is_deleted`, `deadline_at`);
