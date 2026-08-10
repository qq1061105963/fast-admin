-- Flyway V108: 基础价格版本唯一性，避免同一业务编码和版本出现歧义
ALTER TABLE `biz_est_equipment_rate`
  ADD UNIQUE KEY `uk_est_rate_version` (`equipment_code`, `version`, `is_deleted`);

ALTER TABLE `biz_est_material_price`
  ADD UNIQUE KEY `uk_est_material_version` (`material_code`, `version`, `is_deleted`);
