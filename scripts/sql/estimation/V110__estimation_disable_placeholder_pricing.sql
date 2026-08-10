-- Flyway V110: 禁止系统占位费率和规则被误用于正式报价
-- V100 为早期联调写入过示例金额；保留记录用于迁移追溯，但默认停用。
UPDATE `biz_est_equipment_rate`
SET `status` = 'INACTIVE'
WHERE `id` IN ('est_rate_cut', 'est_rate_cnc', 'est_rate_qc')
  AND `created_by` = 'system'
  AND `version` = '2026-V1'
  AND `is_deleted` = 0;

UPDATE `biz_est_pricing_rule`
SET `status` = 'INACTIVE'
WHERE `id` = 'est_rule_default'
  AND `created_by` = 'system'
  AND `version` = '2026-V1'
  AND `is_deleted` = 0;
