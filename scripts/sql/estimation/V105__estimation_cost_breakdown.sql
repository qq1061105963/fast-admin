-- Flyway V105: 报价费用分项、工序调整系数和正式未税单价
ALTER TABLE `biz_est_quote_task`
  ADD COLUMN `final_unit_amount` decimal(18,4) DEFAULT NULL AFTER `final_amount`;

ALTER TABLE `biz_est_quote_scheme`
  ADD COLUMN `base_process_amount` decimal(18,4) NOT NULL DEFAULT 0 AFTER `total_setup_minutes`,
  ADD COLUMN `outsourcing_amount` decimal(18,4) NOT NULL DEFAULT 0 AFTER `base_process_amount`,
  ADD COLUMN `tooling_amount` decimal(18,4) NOT NULL DEFAULT 0 AFTER `outsourcing_amount`,
  ADD COLUMN `inspection_amount` decimal(18,4) NOT NULL DEFAULT 0 AFTER `tooling_amount`,
  ADD COLUMN `other_amount` decimal(18,4) NOT NULL DEFAULT 0 AFTER `material_amount`,
  ADD COLUMN `risk_amount` decimal(18,4) NOT NULL DEFAULT 0 AFTER `other_amount`,
  ADD COLUMN `management_amount` decimal(18,4) NOT NULL DEFAULT 0 AFTER `risk_amount`,
  ADD COLUMN `profit_amount` decimal(18,4) NOT NULL DEFAULT 0 AFTER `management_amount`,
  ADD COLUMN `unit_untaxed_amount` decimal(18,4) NOT NULL DEFAULT 0 AFTER `profit_amount`;

ALTER TABLE `biz_est_quote_step`
  ADD COLUMN `adjustment_coefficient` decimal(18,6) NOT NULL DEFAULT 1 AFTER `setup_minutes`;

-- 逻辑删除记录可以保留多版；(业务键, is_deleted) 唯一索引在第二次删除时会冲突。
-- 当前记录唯一性由保存事务中的“先逻辑删除后插入”保证，索引用于查询而非错误约束历史版本。
ALTER TABLE `biz_est_similar_candidate`
  DROP INDEX `uk_est_candidate_rank`,
  ADD KEY `idx_est_candidate_rank` (`task_id`, `rank_no`, `is_deleted`);

ALTER TABLE `biz_est_quote_step`
  DROP INDEX `uk_est_step_seq`,
  ADD KEY `idx_est_step_seq` (`scheme_id`, `seq_no`, `is_deleted`);
