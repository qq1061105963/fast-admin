-- Flyway V100: 工时测算与加工报价核心表
SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS `biz_est_quote_task` (
  `id` varchar(32) NOT NULL,
  `task_no` varchar(32) NOT NULL,
  `customer_name` varchar(128) DEFAULT NULL,
  `project_name` varchar(128) DEFAULT NULL,
  `part_no` varchar(128) DEFAULT NULL,
  `part_name` varchar(128) DEFAULT NULL,
  `category` varchar(64) DEFAULT NULL,
  `material_code` varchar(64) DEFAULT NULL,
  `material_name` varchar(128) DEFAULT NULL,
  `dimensions` varchar(512) DEFAULT NULL,
  `technical_requirements` text,
  `quantity` int NOT NULL,
  `quote_type` varchar(32) NOT NULL,
  `drawing_file_id` varchar(32) DEFAULT NULL,
  `analysis_status` varchar(32) NOT NULL,
  `review_status` varchar(32) NOT NULL,
  `selected_scheme_id` varchar(32) DEFAULT NULL,
  `material_cost` decimal(18,4) NOT NULL DEFAULT 0,
  `final_amount` decimal(18,4) DEFAULT NULL,
  `version` int NOT NULL DEFAULT 1,
  `remark` varchar(1000) DEFAULT NULL,
  `created_by` varchar(64) DEFAULT NULL,
  `created_id` varchar(32) DEFAULT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `updated_by` varchar(64) DEFAULT NULL,
  `updated_id` varchar(32) DEFAULT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `is_deleted` tinyint(1) NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_est_task_no` (`task_no`, `is_deleted`),
  KEY `idx_est_task_part` (`part_no`, `is_deleted`),
  KEY `idx_est_task_status` (`analysis_status`, `review_status`, `created_at`),
  KEY `idx_est_task_file` (`drawing_file_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='工时测算任务';

CREATE TABLE IF NOT EXISTS `biz_est_analysis_snapshot` (
  `id` varchar(32) NOT NULL,
  `task_id` varchar(32) NOT NULL,
  `file_id` varchar(32) NOT NULL,
  `provider` varchar(64) NOT NULL,
  `provider_version` varchar(64) NOT NULL,
  `raw_result` longtext,
  `normalized_result` longtext,
  `confidence` decimal(8,6) NOT NULL DEFAULT 0,
  `status` varchar(32) NOT NULL,
  `error_message` varchar(1000) DEFAULT NULL,
  `created_by` varchar(64) DEFAULT NULL,
  `created_id` varchar(32) DEFAULT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `updated_by` varchar(64) DEFAULT NULL,
  `updated_id` varchar(32) DEFAULT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `is_deleted` tinyint(1) NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  KEY `idx_est_snapshot_task` (`task_id`, `created_at`),
  KEY `idx_est_snapshot_file` (`file_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='图纸分析快照';

CREATE TABLE IF NOT EXISTS `biz_est_similar_candidate` (
  `id` varchar(32) NOT NULL,
  `task_id` varchar(32) NOT NULL,
  `history_part_id` varchar(32) NOT NULL,
  `rank_no` int NOT NULL,
  `score` decimal(8,6) NOT NULL,
  `reason_snapshot` varchar(1000) DEFAULT NULL,
  `selected` tinyint(1) NOT NULL DEFAULT 0,
  `created_by` varchar(64) DEFAULT NULL, `created_id` varchar(32) DEFAULT NULL,
  `created_at` datetime(6) DEFAULT NULL, `updated_by` varchar(64) DEFAULT NULL,
  `updated_id` varchar(32) DEFAULT NULL, `updated_at` datetime(6) DEFAULT NULL,
  `is_deleted` tinyint(1) NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_est_candidate_rank` (`task_id`, `rank_no`, `is_deleted`),
  KEY `idx_est_candidate_history` (`history_part_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='相似零件候选';

CREATE TABLE IF NOT EXISTS `biz_est_quote_scheme` (
  `id` varchar(32) NOT NULL,
  `task_id` varchar(32) NOT NULL,
  `scheme_type` varchar(32) NOT NULL,
  `source_part_id` varchar(32) DEFAULT NULL,
  `name` varchar(128) NOT NULL,
  `status` varchar(32) NOT NULL,
  `total_run_minutes` decimal(18,4) NOT NULL DEFAULT 0,
  `total_setup_minutes` decimal(18,4) NOT NULL DEFAULT 0,
  `processing_amount` decimal(18,4) NOT NULL DEFAULT 0,
  `material_amount` decimal(18,4) NOT NULL DEFAULT 0,
  `untaxed_amount` decimal(18,4) NOT NULL DEFAULT 0,
  `rule_version` varchar(64) DEFAULT NULL,
  `snapshot_json` longtext,
  `created_by` varchar(64) DEFAULT NULL, `created_id` varchar(32) DEFAULT NULL,
  `created_at` datetime(6) DEFAULT NULL, `updated_by` varchar(64) DEFAULT NULL,
  `updated_id` varchar(32) DEFAULT NULL, `updated_at` datetime(6) DEFAULT NULL,
  `is_deleted` tinyint(1) NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  KEY `idx_est_scheme_task` (`task_id`, `is_deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='报价方案';

CREATE TABLE IF NOT EXISTS `biz_est_quote_step` (
  `id` varchar(32) NOT NULL,
  `scheme_id` varchar(32) NOT NULL,
  `seq_no` int NOT NULL,
  `process_id` varchar(32) DEFAULT NULL,
  `process_name` varchar(128) NOT NULL,
  `machine_class` varchar(64) DEFAULT NULL,
  `equipment_code` varchar(64) DEFAULT NULL,
  `run_minutes` decimal(18,4) NOT NULL DEFAULT 0,
  `setup_minutes` decimal(18,4) NOT NULL DEFAULT 0,
  `run_rate` decimal(18,4) DEFAULT NULL,
  `setup_rate` decimal(18,4) DEFAULT NULL,
  `run_cost` decimal(18,4) NOT NULL DEFAULT 0,
  `setup_cost` decimal(18,4) NOT NULL DEFAULT 0,
  `amount` decimal(18,4) NOT NULL DEFAULT 0,
  `source_type` varchar(32) NOT NULL,
  `source_ref_id` varchar(32) DEFAULT NULL,
  `change_reason` varchar(1000) DEFAULT NULL,
  `confidence` decimal(8,6) DEFAULT NULL,
  `created_by` varchar(64) DEFAULT NULL, `created_id` varchar(32) DEFAULT NULL,
  `created_at` datetime(6) DEFAULT NULL, `updated_by` varchar(64) DEFAULT NULL,
  `updated_id` varchar(32) DEFAULT NULL, `updated_at` datetime(6) DEFAULT NULL,
  `is_deleted` tinyint(1) NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_est_step_seq` (`scheme_id`, `seq_no`, `is_deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='报价方案工序';

CREATE TABLE IF NOT EXISTS `biz_est_review_log` (
  `id` varchar(32) NOT NULL,
  `task_id` varchar(32) NOT NULL,
  `action` varchar(32) NOT NULL,
  `from_status` varchar(32) DEFAULT NULL,
  `to_status` varchar(32) DEFAULT NULL,
  `operator_id` varchar(32) DEFAULT NULL,
  `comment` varchar(1000) DEFAULT NULL,
  `snapshot` longtext,
  `created_by` varchar(64) DEFAULT NULL, `created_id` varchar(32) DEFAULT NULL,
  `created_at` datetime(6) DEFAULT NULL, `updated_by` varchar(64) DEFAULT NULL,
  `updated_id` varchar(32) DEFAULT NULL, `updated_at` datetime(6) DEFAULT NULL,
  `is_deleted` tinyint(1) NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  KEY `idx_est_review_task` (`task_id`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='报价审核轨迹';

CREATE TABLE IF NOT EXISTS `biz_est_process` (
  `id` varchar(32) NOT NULL,
  `code` varchar(64) NOT NULL,
  `name` varchar(128) NOT NULL,
  `category` varchar(64) DEFAULT NULL,
  `machine_class` varchar(64) DEFAULT NULL,
  `default_equipment_code` varchar(64) DEFAULT NULL,
  `enabled` tinyint(1) NOT NULL DEFAULT 1,
  `remark` varchar(1000) DEFAULT NULL,
  `created_by` varchar(64) DEFAULT NULL, `created_id` varchar(32) DEFAULT NULL,
  `created_at` datetime(6) DEFAULT NULL, `updated_by` varchar(64) DEFAULT NULL,
  `updated_id` varchar(32) DEFAULT NULL, `updated_at` datetime(6) DEFAULT NULL,
  `is_deleted` tinyint(1) NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`), UNIQUE KEY `uk_est_process_code` (`code`, `is_deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='标准工序库';

CREATE TABLE IF NOT EXISTS `biz_est_equipment_rate` (
  `id` varchar(32) NOT NULL,
  `equipment_code` varchar(64) NOT NULL,
  `equipment_name` varchar(128) NOT NULL,
  `machine_class` varchar(64) DEFAULT NULL,
  `run_rate` decimal(18,4) NOT NULL,
  `setup_rate` decimal(18,4) NOT NULL,
  `effective_from` date NOT NULL,
  `effective_to` date DEFAULT NULL,
  `version` varchar(64) NOT NULL,
  `status` varchar(32) NOT NULL,
  `created_by` varchar(64) DEFAULT NULL, `created_id` varchar(32) DEFAULT NULL,
  `created_at` datetime(6) DEFAULT NULL, `updated_by` varchar(64) DEFAULT NULL,
  `updated_id` varchar(32) DEFAULT NULL, `updated_at` datetime(6) DEFAULT NULL,
  `is_deleted` tinyint(1) NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  KEY `idx_est_rate_effective` (`equipment_code`, `status`, `effective_from`, `effective_to`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='设备与人工小时费率';

CREATE TABLE IF NOT EXISTS `biz_est_material_price` (
  `id` varchar(32) NOT NULL,
  `material_code` varchar(64) NOT NULL,
  `material_name` varchar(128) NOT NULL,
  `material_state` varchar(32) DEFAULT NULL,
  `specification` varchar(128) DEFAULT NULL,
  `unit` varchar(32) NOT NULL,
  `density` decimal(18,6) DEFAULT NULL,
  `untaxed_price` decimal(18,4) NOT NULL,
  `supplier` varchar(128) DEFAULT NULL,
  `effective_from` date NOT NULL,
  `effective_to` date DEFAULT NULL,
  `version` varchar(64) NOT NULL,
  `status` varchar(32) NOT NULL,
  `created_by` varchar(64) DEFAULT NULL, `created_id` varchar(32) DEFAULT NULL,
  `created_at` datetime(6) DEFAULT NULL, `updated_by` varchar(64) DEFAULT NULL,
  `updated_id` varchar(32) DEFAULT NULL, `updated_at` datetime(6) DEFAULT NULL,
  `is_deleted` tinyint(1) NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  KEY `idx_est_material_effective` (`material_code`, `status`, `effective_from`, `effective_to`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='材料价格';

CREATE TABLE IF NOT EXISTS `biz_est_pricing_rule` (
  `id` varchar(32) NOT NULL,
  `code` varchar(64) NOT NULL,
  `name` varchar(128) NOT NULL,
  `rule_json` longtext NOT NULL,
  `rounding_mode` varchar(32) NOT NULL,
  `version` varchar(64) NOT NULL,
  `status` varchar(32) NOT NULL,
  `effective_from` date NOT NULL,
  `effective_to` date DEFAULT NULL,
  `created_by` varchar(64) DEFAULT NULL, `created_id` varchar(32) DEFAULT NULL,
  `created_at` datetime(6) DEFAULT NULL, `updated_by` varchar(64) DEFAULT NULL,
  `updated_id` varchar(32) DEFAULT NULL, `updated_at` datetime(6) DEFAULT NULL,
  `is_deleted` tinyint(1) NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`), UNIQUE KEY `uk_est_rule_version` (`code`, `version`, `is_deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='报价规则';

CREATE TABLE IF NOT EXISTS `biz_est_history_part` (
  `id` varchar(32) NOT NULL,
  `part_no` varchar(128) NOT NULL,
  `part_name` varchar(128) DEFAULT NULL,
  `category` varchar(64) DEFAULT NULL,
  `material_code` varchar(64) DEFAULT NULL,
  `dimensions` varchar(512) DEFAULT NULL,
  `drawing_file_id` varchar(32) DEFAULT NULL,
  `source_no` varchar(128) DEFAULT NULL,
  `historical_price` decimal(18,4) DEFAULT NULL,
  `enabled` tinyint(1) NOT NULL DEFAULT 1,
  `created_by` varchar(64) DEFAULT NULL, `created_id` varchar(32) DEFAULT NULL,
  `created_at` datetime(6) DEFAULT NULL, `updated_by` varchar(64) DEFAULT NULL,
  `updated_id` varchar(32) DEFAULT NULL, `updated_at` datetime(6) DEFAULT NULL,
  `is_deleted` tinyint(1) NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  KEY `idx_est_history_part_no` (`part_no`, `enabled`, `is_deleted`),
  KEY `idx_est_history_similarity` (`category`, `material_code`, `enabled`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='历史零件';

CREATE TABLE IF NOT EXISTS `biz_est_history_step` (
  `id` varchar(32) NOT NULL,
  `history_part_id` varchar(32) NOT NULL,
  `seq_no` int NOT NULL,
  `process_name` varchar(128) NOT NULL,
  `machine_class` varchar(64) DEFAULT NULL,
  `equipment_code` varchar(64) DEFAULT NULL,
  `run_minutes` decimal(18,4) NOT NULL DEFAULT 0,
  `setup_minutes` decimal(18,4) NOT NULL DEFAULT 0,
  `historical_unit_price` decimal(18,4) DEFAULT NULL,
  `created_by` varchar(64) DEFAULT NULL, `created_id` varchar(32) DEFAULT NULL,
  `created_at` datetime(6) DEFAULT NULL, `updated_by` varchar(64) DEFAULT NULL,
  `updated_id` varchar(32) DEFAULT NULL, `updated_at` datetime(6) DEFAULT NULL,
  `is_deleted` tinyint(1) NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`), UNIQUE KEY `uk_est_history_step` (`history_part_id`, `seq_no`, `is_deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='历史零件工序工时';

INSERT INTO `biz_est_process` (`id`,`code`,`name`,`category`,`machine_class`,`default_equipment_code`,`enabled`,`created_by`,`is_deleted`) VALUES
  ('est_process_cut','CUT','下料','PREP','CUTTING','CUT-01',1,'system',0),
  ('est_process_rough','ROUGH','粗加工','MACHINING','CNC','CNC-01',1,'system',0),
  ('est_process_finish','FINISH','精加工','MACHINING','CNC','CNC-01',1,'system',0),
  ('est_process_drill','DRILL','钻孔攻丝','MACHINING','CNC','CNC-01',1,'system',0),
  ('est_process_inspect','INSPECT','检验','QUALITY','MANUAL','QC-01',1,'system',0)
ON DUPLICATE KEY UPDATE `name`=VALUES(`name`),`enabled`=VALUES(`enabled`);

INSERT INTO `biz_est_equipment_rate` (`id`,`equipment_code`,`equipment_name`,`machine_class`,`run_rate`,`setup_rate`,`effective_from`,`version`,`status`,`created_by`,`is_deleted`) VALUES
  ('est_rate_cut','CUT-01','通用下料设备','CUTTING',120.0000,80.0000,'2026-01-01','2026-V1','ACTIVE','system',0),
  ('est_rate_cnc','CNC-01','通用数控加工中心','CNC',240.0000,160.0000,'2026-01-01','2026-V1','ACTIVE','system',0),
  ('est_rate_qc','QC-01','人工检验工位','MANUAL',90.0000,90.0000,'2026-01-01','2026-V1','ACTIVE','system',0)
ON DUPLICATE KEY UPDATE `run_rate`=VALUES(`run_rate`),`setup_rate`=VALUES(`setup_rate`),`status`=VALUES(`status`);

INSERT INTO `biz_est_pricing_rule` (`id`,`code`,`name`,`rule_json`,`rounding_mode`,`version`,`status`,`effective_from`,`created_by`,`is_deleted`) VALUES
  ('est_rule_default','DEFAULT','默认加工报价规则','{"processCoefficient":1.0,"managementRate":0.0,"profitRate":0.0,"minimumCharge":0.0}','HALF_UP','2026-V1','ACTIVE','2026-01-01','system',0)
ON DUPLICATE KEY UPDATE `rule_json`=VALUES(`rule_json`),`status`=VALUES(`status`);
