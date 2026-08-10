-- Flyway V01: 学员信息与获奖档案
SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS `biz_student` (
  `id` varchar(32) NOT NULL COMMENT '主键',
  `name` varchar(64) NOT NULL COMMENT '姓名',
  `id_card_encrypted` varchar(512) NOT NULL COMMENT '身份证号密文',
  `id_card_hash` char(64) NOT NULL COMMENT '身份证号摘要，用于精确查询',
  `phone_encrypted` varchar(512) NOT NULL COMMENT '手机号密文',
  `phone_hash` char(64) NOT NULL COMMENT '手机号摘要，用于精确查询',
  `sex` tinyint DEFAULT NULL COMMENT '性别',
  `crowd_type` varchar(32) DEFAULT NULL COMMENT '重点人群类型',
  `town_code` varchar(32) DEFAULT NULL COMMENT '乡镇编码',
  `address_encrypted` varchar(1024) DEFAULT NULL COMMENT '地址密文',
  `education` varchar(32) DEFAULT NULL COMMENT '学历',
  `wechat_open_id` varchar(128) DEFAULT NULL COMMENT '微信 OpenID',
  `wechat_union_id` varchar(128) DEFAULT NULL COMMENT '微信 UnionID',
  `status` tinyint NOT NULL DEFAULT 0 COMMENT '状态：0正常 1冻结 2注销',
  `created_by` varchar(64) DEFAULT NULL,
  `created_id` varchar(32) DEFAULT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `updated_by` varchar(64) DEFAULT NULL,
  `updated_id` varchar(32) DEFAULT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `is_deleted` tinyint(1) NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_student_id_card` (`id_card_hash`, `is_deleted`),
  UNIQUE KEY `uk_student_phone` (`phone_hash`, `is_deleted`),
  KEY `idx_student_town_crowd` (`town_code`, `crowd_type`),
  KEY `idx_student_union_id` (`wechat_union_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='学员档案';

CREATE TABLE IF NOT EXISTS `biz_student_award` (
  `id` varchar(32) NOT NULL COMMENT '主键',
  `student_id` varchar(32) NOT NULL COMMENT '学员ID',
  `name` varchar(128) NOT NULL COMMENT '奖项名称',
  `award_level` varchar(32) DEFAULT NULL COMMENT '奖项级别',
  `award_date` date DEFAULT NULL COMMENT '获奖日期',
  `description` varchar(1000) DEFAULT NULL COMMENT '说明',
  `created_by` varchar(64) DEFAULT NULL,
  `created_id` varchar(32) DEFAULT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `updated_by` varchar(64) DEFAULT NULL,
  `updated_id` varchar(32) DEFAULT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `is_deleted` tinyint(1) NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  KEY `idx_student_award_student` (`student_id`, `is_deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='学员获奖信息';
