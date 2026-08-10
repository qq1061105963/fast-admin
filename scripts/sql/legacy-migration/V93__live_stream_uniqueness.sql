-- 同一媒体服务商下，未删除直播课时的 StreamName 必须唯一。
-- 软删除或非直播课时生成 NULL，不阻止历史数据保留和 StreamName 后续复用。
ALTER TABLE `biz_course_chapter`
  ADD COLUMN `active_live_stream_identity` varchar(161)
    GENERATED ALWAYS AS (
      CASE
        WHEN `is_deleted` = 0
          AND `type` = 2
          AND `media_provider` IS NOT NULL
          AND `live_stream_key` IS NOT NULL
        THEN CONCAT(LOWER(TRIM(`media_provider`)), '/', TRIM(`live_stream_key`))
        ELSE NULL
      END
    ) STORED COMMENT '有效直播流唯一标识',
  ADD UNIQUE KEY `uk_course_chapter_live_stream` (`active_live_stream_identity`);
