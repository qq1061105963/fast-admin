-- Flyway V119: 独立工艺确认门槛与最小权限
SET NAMES utf8mb4;

ALTER TABLE `biz_est_quote_task`
  ADD COLUMN `process_confirmed_scheme_id` varchar(32) DEFAULT NULL AFTER `selected_scheme_type`,
  ADD COLUMN `process_confirmed_by` varchar(32) DEFAULT NULL AFTER `process_confirmed_scheme_id`,
  ADD COLUMN `process_confirmed_at` datetime(6) DEFAULT NULL AFTER `process_confirmed_by`,
  ADD COLUMN `process_confirmation_snapshot_json` longtext AFTER `process_confirmed_at`;

INSERT INTO `sys_menu`
(`id`,`pid`,`name`,`code`,`type`,`status`,`meta_title`,`meta_order`,`remark`,`created_by`,`is_deleted`)
VALUES
('estimation_process_confirm','estimation_quote','EstimationProcessConfirm',
 'estimation:quote:process:confirm',3,1,'工艺确认',35,
 '确认当前所选方案的图纸特征、历史来源、工艺路线、设备与工时','system',0)
ON DUPLICATE KEY UPDATE `pid`=VALUES(`pid`),`name`=VALUES(`name`),`code`=VALUES(`code`),
 `type`=VALUES(`type`),`status`=VALUES(`status`),`meta_title`=VALUES(`meta_title`),
 `meta_order`=VALUES(`meta_order`),`remark`=VALUES(`remark`),`is_deleted`=0;

-- 只有工艺员和系统管理员默认获得独立工艺确认权限。
INSERT IGNORE INTO `sys_roles_menus` (`role_id`,`menu_id`)
SELECT r.id,m.id
FROM `sys_role` r
JOIN `sys_menu` m ON m.id='estimation_process_confirm'
WHERE r.code IN ('ESTIMATION_PROCESS_ENGINEER','System')
  AND r.is_deleted=0
  AND r.is_enabled=1
  AND m.is_deleted=0;
