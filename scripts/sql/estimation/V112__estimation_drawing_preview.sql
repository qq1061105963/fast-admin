-- Flyway V112: PDF逐页受控预览，为本地或外部OCR提供统一输入
CREATE TABLE IF NOT EXISTS `biz_est_drawing_preview` (
  `id` varchar(32) NOT NULL,
  `task_id` varchar(32) NOT NULL,
  `source_file_id` varchar(32) NOT NULL,
  `analysis_generation` int NOT NULL,
  `page_no` int NOT NULL,
  `page_count` int NOT NULL,
  `preview_file_id` varchar(32) NOT NULL,
  `width` int NOT NULL,
  `height` int NOT NULL,
  `size` bigint NOT NULL,
  `created_by` varchar(64) DEFAULT NULL,
  `created_id` varchar(32) DEFAULT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `updated_by` varchar(64) DEFAULT NULL,
  `updated_id` varchar(32) DEFAULT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `is_deleted` tinyint(1) NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_est_preview_file` (`preview_file_id`),
  KEY `idx_est_preview_task` (`task_id`, `page_no`, `is_deleted`),
  KEY `idx_est_preview_source` (`source_file_id`, `is_deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='图纸页面受控预览';
