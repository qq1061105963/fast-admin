-- Flyway V102: 材料自动计价与报价追溯字段
ALTER TABLE `biz_est_quote_task`
  ADD COLUMN `blank_weight_kg` decimal(18,6) DEFAULT NULL AFTER `material_cost`,
  ADD COLUMN `material_loss_coefficient` decimal(18,6) NOT NULL DEFAULT 1 AFTER `blank_weight_kg`;

ALTER TABLE `biz_est_quote_scheme`
  ADD COLUMN `material_price_version` varchar(64) DEFAULT NULL AFTER `rule_version`,
  ADD COLUMN `pricing_snapshot_json` longtext AFTER `material_price_version`;

ALTER TABLE `biz_est_quote_step`
  ADD COLUMN `rate_version` varchar(64) DEFAULT NULL AFTER `setup_rate`;
