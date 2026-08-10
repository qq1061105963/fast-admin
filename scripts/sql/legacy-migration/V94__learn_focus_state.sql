ALTER TABLE `biz_learn_record`
  ADD COLUMN `last_focused` tinyint(1) NOT NULL DEFAULT 1
    COMMENT '最近一次心跳是否处于前台，用于按状态变化统计失焦次数'
    AFTER `focus_lost_count`;
