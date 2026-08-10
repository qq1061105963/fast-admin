CREATE TABLE IF NOT EXISTS `biz_student_course` (
  `id` varchar(32) NOT NULL COMMENT '主键',
  `student_id` varchar(32) NOT NULL COMMENT '学员ID',
  `training_class_id` varchar(32) NOT NULL COMMENT '班次ID',
  `course_id` varchar(32) NOT NULL COMMENT '课程ID',
  `created_by` varchar(64) DEFAULT NULL,
  `created_id` varchar(32) DEFAULT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `updated_by` varchar(64) DEFAULT NULL,
  `updated_id` varchar(32) DEFAULT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `is_deleted` tinyint(1) NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_student_class_course` (`student_id`, `training_class_id`, `course_id`),
  KEY `idx_student_course_course` (`course_id`, `is_deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='学员选修课选择';
