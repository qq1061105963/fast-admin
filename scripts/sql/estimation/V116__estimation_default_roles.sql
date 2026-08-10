-- Flyway V116: 工时测算默认业务角色、最小权限矩阵与原图下载权限
SET NAMES utf8mb4;

INSERT INTO `sys_menu`
(`id`,`pid`,`name`,`code`,`type`,`status`,`meta_title`,`meta_order`,`remark`,`created_by`,`is_deleted`)
VALUES
('estimation_drawing_download','estimation_quote','EstimationDrawingDownload',
 'estimation:quote:drawing:download',3,1,'下载原图',75,
 '下载报价原 PDF 或候选历史原图；逐页预览仍使用报价查看权限','system',0)
ON DUPLICATE KEY UPDATE `pid`=VALUES(`pid`),`name`=VALUES(`name`),`code`=VALUES(`code`),
 `type`=VALUES(`type`),`status`=VALUES(`status`),`meta_title`=VALUES(`meta_title`),
 `meta_order`=VALUES(`meta_order`),`remark`=VALUES(`remark`),`is_deleted`=0;

INSERT INTO `sys_role`
(`id`,`name`,`code`,`remark`,`is_enabled`,`data_scope`,`created_by`,`updated_by`,`is_deleted`)
VALUES
('estimation_quote_operator','报价员','ESTIMATION_QUOTE_OPERATOR',
 '创建测算、上传分析、编辑报价并提交审核',1,1,'system','system',0),
('estimation_process_engineer','工艺员','ESTIMATION_PROCESS_ENGINEER',
 '确认图纸特征、历史候选、工艺路线和工时',1,1,'system','system',0),
('estimation_quote_reviewer','报价审核员','ESTIMATION_QUOTE_REVIEWER',
 '审核费用、定稿、导出和作废正式报价',1,1,'system','system',0),
('estimation_master_admin','基础数据管理员','ESTIMATION_MASTER_ADMIN',
 '管理工序、费率、材料价格、报价规则和历史样本',1,1,'system','system',0),
('estimation_readonly','只读查看者','ESTIMATION_READONLY',
 '只读查看测算任务和正式报价，不授予原图下载权限',1,1,'system','system',0)
ON DUPLICATE KEY UPDATE
 `name`=VALUES(`name`),`remark`=VALUES(`remark`),`is_enabled`=VALUES(`is_enabled`),
 `data_scope`=VALUES(`data_scope`),`updated_by`=VALUES(`updated_by`),`is_deleted`=0;

-- 报价员：创建、上传、分析、编辑、提交和导出；不授予审核、定稿或作废权限。
INSERT IGNORE INTO `sys_roles_menus` (`role_id`,`menu_id`)
SELECT r.id,m.id
FROM `sys_role` r
JOIN `sys_menu` m ON m.id IN (
 'estimation_root','estimation_quote','estimation_quote_add','estimation_quote_analyze',
 'estimation_quote_edit','estimation_quote_export','estimation_drawing_download'
)
WHERE r.code='ESTIMATION_QUOTE_OPERATOR' AND r.is_deleted=0 AND m.is_deleted=0;

-- 工艺员：查看并修订识别与工艺，回填和评估实际工时；不审核最终金额。
INSERT IGNORE INTO `sys_roles_menus` (`role_id`,`menu_id`)
SELECT r.id,m.id
FROM `sys_role` r
JOIN `sys_menu` m ON m.id IN (
 'estimation_root','estimation_quote','estimation_quote_edit','estimation_drawing_download',
 'estimation_feedback_edit','estimation_feedback_eval'
)
WHERE r.code='ESTIMATION_PROCESS_ENGINEER' AND r.is_deleted=0 AND m.is_deleted=0;

-- 报价审核员：审核、定稿、导出和作废；不授予任务编辑或基础数据管理权限。
INSERT IGNORE INTO `sys_roles_menus` (`role_id`,`menu_id`)
SELECT r.id,m.id
FROM `sys_role` r
JOIN `sys_menu` m ON m.id IN (
 'estimation_root','estimation_quote','estimation_quote_review','estimation_quote_finalize',
 'estimation_quote_void','estimation_quote_export','estimation_drawing_download'
)
WHERE r.code='ESTIMATION_QUOTE_REVIEWER' AND r.is_deleted=0 AND m.is_deleted=0;

-- 基础数据管理员：维护主数据、历史样本并查看工时评估；不授予报价写权限。
INSERT IGNORE INTO `sys_roles_menus` (`role_id`,`menu_id`)
SELECT r.id,m.id
FROM `sys_role` r
JOIN `sys_menu` m ON m.id IN (
 'estimation_root','estimation_process','estimation_rate','estimation_material',
 'estimation_rule','estimation_history','estimation_feedback_eval'
)
WHERE r.code='ESTIMATION_MASTER_ADMIN' AND r.is_deleted=0 AND m.is_deleted=0;

-- 只读查看者只获得任务和正式报价查看入口，原 PDF 与候选原图另行受控。
INSERT IGNORE INTO `sys_roles_menus` (`role_id`,`menu_id`)
SELECT r.id,m.id
FROM `sys_role` r
JOIN `sys_menu` m ON m.id IN ('estimation_root','estimation_quote')
WHERE r.code='ESTIMATION_READONLY' AND r.is_deleted=0 AND m.is_deleted=0;

-- 已有系统管理员补齐本次新增的原图下载权限。
INSERT IGNORE INTO `sys_roles_menus` (`role_id`,`menu_id`)
SELECT r.id,m.id
FROM `sys_role` r
JOIN `sys_menu` m ON m.id='estimation_drawing_download'
WHERE r.code='System' AND r.is_deleted=0 AND r.is_enabled=1 AND m.is_deleted=0;
