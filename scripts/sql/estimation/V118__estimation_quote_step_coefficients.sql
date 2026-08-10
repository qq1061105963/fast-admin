-- Flyway V118: 工序级材料/难度系数与变更规则追溯
SET NAMES utf8mb4;

ALTER TABLE `biz_est_quote_step`
  ADD COLUMN `material_coefficient` decimal(18,6) NOT NULL DEFAULT 1 AFTER `setup_minutes`,
  ADD COLUMN `difficulty_coefficient` decimal(18,6) NOT NULL DEFAULT 1 AFTER `material_coefficient`,
  ADD COLUMN `change_rule_code` varchar(64) DEFAULT NULL AFTER `adjustment_coefficient`;
