-- Flyway V121: 测算报价工作区独立详情路由
SET NAMES utf8mb4;

INSERT INTO `sys_menu`
(`id`,`pid`,`name`,`code`,`type`,`status`,`path`,`active_path`,`component`,`icon`,`meta_title`,`meta_order`,`meta_affix_tab`,`meta_keep_alive`,`meta_hide_in_menu`,`meta_hide_children_in_menu`,`meta_hide_in_breadcrumb`,`meta_hide_in_tab`,`remark`,`created_by`,`is_deleted`) VALUES
('estimation_quote_detail','estimation_root','EstimationQuoteDetail','estimation:quote:list',1,1,'/estimation/quote/:id','/estimation/quote','estimation/quote/list',NULL,'测算报价工作区',11,0,0,1,0,0,0,'独立展示单个测算报价任务','system',0)
ON DUPLICATE KEY UPDATE
`pid`=VALUES(`pid`),`name`=VALUES(`name`),`code`=VALUES(`code`),`type`=VALUES(`type`),`status`=VALUES(`status`),`path`=VALUES(`path`),`active_path`=VALUES(`active_path`),`component`=VALUES(`component`),`icon`=VALUES(`icon`),`meta_title`=VALUES(`meta_title`),`meta_order`=VALUES(`meta_order`),`meta_affix_tab`=VALUES(`meta_affix_tab`),`meta_keep_alive`=VALUES(`meta_keep_alive`),`meta_hide_in_menu`=VALUES(`meta_hide_in_menu`),`meta_hide_children_in_menu`=VALUES(`meta_hide_children_in_menu`),`meta_hide_in_breadcrumb`=VALUES(`meta_hide_in_breadcrumb`),`meta_hide_in_tab`=VALUES(`meta_hide_in_tab`),`remark`=VALUES(`remark`),`is_deleted`=0;

INSERT IGNORE INTO `sys_roles_menus` (`role_id`, `menu_id`)
SELECT `role_id`, 'estimation_quote_detail'
FROM `sys_roles_menus`
WHERE `menu_id` = 'estimation_quote';
