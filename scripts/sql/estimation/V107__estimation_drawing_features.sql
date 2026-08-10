-- Flyway V107: 报价日期、期望交期与图纸结构化特征
ALTER TABLE `biz_est_quote_task`
  ADD COLUMN `quote_date` date DEFAULT NULL AFTER `quote_type`,
  ADD COLUMN `expected_delivery_date` date DEFAULT NULL AFTER `quote_date`,
  ADD COLUMN `tolerance_requirements` varchar(512) DEFAULT NULL AFTER `dimensions`,
  ADD COLUMN `surface_roughness` varchar(256) DEFAULT NULL AFTER `tolerance_requirements`,
  ADD COLUMN `surface_treatment` varchar(512) DEFAULT NULL AFTER `surface_roughness`,
  ADD COLUMN `structure_features` varchar(1000) DEFAULT NULL AFTER `surface_treatment`,
  ADD COLUMN `analysis_confidence` decimal(8,6) NOT NULL DEFAULT 0 AFTER `analysis_status`,
  ADD COLUMN `selected_scheme_type` varchar(32) DEFAULT NULL AFTER `selected_scheme_id`;
