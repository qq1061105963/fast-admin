-- Flyway V117: 仅约束有效记录，允许相同业务键保留多条逻辑删除历史
SET NAMES utf8mb4;

ALTER TABLE `biz_est_quote_task`
  DROP INDEX `uk_est_task_no`,
  ADD COLUMN `active_task_no` varchar(32)
    GENERATED ALWAYS AS (IF(`is_deleted` = 0, `task_no`, NULL)) STORED,
  ADD COLUMN `active_source_task_id` varchar(32)
    GENERATED ALWAYS AS (IF(`is_deleted` = 0 AND `review_status` <> 'VOIDED',
      `source_task_id`, NULL)) STORED,
  ADD UNIQUE KEY `uk_est_task_no` (`active_task_no`),
  ADD UNIQUE KEY `uk_est_task_active_source` (`active_source_task_id`),
  ADD KEY `idx_est_task_created` (`is_deleted`, `created_at`);

ALTER TABLE `biz_est_similar_candidate`
  DROP INDEX `idx_est_candidate_rank`,
  ADD COLUMN `active_task_id` varchar(32)
    GENERATED ALWAYS AS (IF(`is_deleted` = 0, `task_id`, NULL)) STORED,
  ADD UNIQUE KEY `uk_est_candidate_rank` (`active_task_id`, `rank_no`);

ALTER TABLE `biz_est_quote_step`
  DROP INDEX `idx_est_step_seq`,
  ADD COLUMN `active_scheme_id` varchar(32)
    GENERATED ALWAYS AS (IF(`is_deleted` = 0, `scheme_id`, NULL)) STORED,
  ADD UNIQUE KEY `uk_est_step_seq` (`active_scheme_id`, `seq_no`);

ALTER TABLE `biz_est_drawing_preview`
  ADD COLUMN `active_task_id` varchar(32)
    GENERATED ALWAYS AS (IF(`is_deleted` = 0, `task_id`, NULL)) STORED,
  ADD UNIQUE KEY `uk_est_preview_page` (`active_task_id`, `source_file_id`, `page_no`);

ALTER TABLE `biz_est_process`
  DROP INDEX `uk_est_process_code`,
  ADD COLUMN `active_code` varchar(64)
    GENERATED ALWAYS AS (IF(`is_deleted` = 0, `code`, NULL)) STORED,
  ADD UNIQUE KEY `uk_est_process_code` (`active_code`);

ALTER TABLE `biz_est_equipment_rate`
  DROP INDEX `uk_est_rate_version`,
  ADD COLUMN `active_equipment_code` varchar(64)
    GENERATED ALWAYS AS (IF(`is_deleted` = 0, `equipment_code`, NULL)) STORED,
  ADD UNIQUE KEY `uk_est_rate_version` (`active_equipment_code`, `version`);

ALTER TABLE `biz_est_material_price`
  DROP INDEX `uk_est_material_version`,
  ADD COLUMN `active_material_code` varchar(64)
    GENERATED ALWAYS AS (IF(`is_deleted` = 0, `material_code`, NULL)) STORED,
  ADD UNIQUE KEY `uk_est_material_version` (`active_material_code`, `version`);

ALTER TABLE `biz_est_pricing_rule`
  DROP INDEX `uk_est_rule_version`,
  ADD COLUMN `active_code` varchar(64)
    GENERATED ALWAYS AS (IF(`is_deleted` = 0, `code`, NULL)) STORED,
  ADD UNIQUE KEY `uk_est_rule_version` (`active_code`, `version`);

ALTER TABLE `biz_est_history_part`
  DROP INDEX `uk_est_history_source_task`,
  ADD COLUMN `active_source_task_id` varchar(32)
    GENERATED ALWAYS AS (IF(`is_deleted` = 0, `source_task_id`, NULL)) STORED,
  ADD COLUMN `active_part_no` varchar(128)
    GENERATED ALWAYS AS (IF(`is_deleted` = 0, TRIM(`part_no`), NULL)) STORED,
  ADD COLUMN `active_drawing_revision` varchar(128)
    GENERATED ALWAYS AS (IF(`is_deleted` = 0, COALESCE(TRIM(`drawing_revision`), ''), NULL)) STORED,
  ADD UNIQUE KEY `uk_est_history_source_task` (`active_source_task_id`),
  ADD UNIQUE KEY `uk_est_history_part_revision` (`active_part_no`, `active_drawing_revision`),
  ADD KEY `idx_est_history_material` (`material_code`, `enabled`, `is_deleted`, `created_at`),
  ADD KEY `idx_est_history_drawing_file` (`drawing_file_id`, `is_deleted`);

ALTER TABLE `biz_est_history_step`
  DROP INDEX `uk_est_history_step`,
  ADD COLUMN `active_history_part_id` varchar(32)
    GENERATED ALWAYS AS (IF(`is_deleted` = 0, `history_part_id`, NULL)) STORED,
  ADD UNIQUE KEY `uk_est_history_step` (`active_history_part_id`, `seq_no`);

ALTER TABLE `biz_est_time_feedback`
  DROP INDEX `uk_est_feedback_step`,
  ADD COLUMN `active_task_id` varchar(32)
    GENERATED ALWAYS AS (IF(`is_deleted` = 0, `task_id`, NULL)) STORED,
  ADD UNIQUE KEY `uk_est_feedback_step` (`active_task_id`, `step_id`),
  ADD KEY `idx_est_feedback_occurred` (`is_deleted`, `occurred_at`);
