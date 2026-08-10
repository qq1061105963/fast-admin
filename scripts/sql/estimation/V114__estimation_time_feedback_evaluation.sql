-- Flyway V114: 实际工时评估台账只读权限和菜单
SET NAMES utf8mb4;

INSERT INTO `sys_menu`
(`id`,`pid`,`name`,`code`,`type`,`status`,`path`,`component`,`icon`,`meta_title`,`meta_order`,
 `remark`,`created_by`,`is_deleted`)
VALUES
('estimation_feedback_eval','estimation_root','EstimationFeedbackEvaluation',
 'estimation:feedback:evaluate',1,1,'/estimation/evaluation','estimation/evaluation/index',
 'lucide:chart-no-axes-combined','工时评估',70,
 '按实际工时样本评估预测偏差，不自动修改生产模型','system',0)
ON DUPLICATE KEY UPDATE `pid`=VALUES(`pid`),`name`=VALUES(`name`),`code`=VALUES(`code`),
 `type`=VALUES(`type`),`status`=VALUES(`status`),`path`=VALUES(`path`),
 `component`=VALUES(`component`),`icon`=VALUES(`icon`),`meta_title`=VALUES(`meta_title`),
 `meta_order`=VALUES(`meta_order`),`remark`=VALUES(`remark`),`is_deleted`=0;

INSERT IGNORE INTO `sys_roles_menus` (`role_id`, `menu_id`)
SELECT r.id, 'estimation_feedback_eval'
FROM `sys_role` r
WHERE r.code = 'System' AND r.is_deleted = 0 AND r.is_enabled = 1;
