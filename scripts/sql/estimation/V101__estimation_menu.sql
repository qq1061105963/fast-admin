-- Flyway V101: 工时测算与加工报价菜单权限
SET NAMES utf8mb4;

INSERT INTO `sys_menu`
(`id`,`pid`,`name`,`code`,`type`,`status`,`path`,`component`,`icon`,`meta_title`,`meta_order`,`remark`,`created_by`,`is_deleted`) VALUES
('estimation_root',NULL,'EstimationManage',NULL,2,1,'/estimation',NULL,'lucide:calculator','工时测算',90,'工时测算与加工报价','system',0),
('estimation_quote','estimation_root','EstimationQuote','estimation:quote:list',1,1,'/estimation/quote','estimation/quote/list','lucide:file-cog','测算报价',10,'上传PDF图纸并分析报价','system',0),
('estimation_quote_add','estimation_quote','EstimationQuoteAdd','estimation:quote:add',3,1,NULL,NULL,NULL,'新建上传',10,'创建任务并关联图纸','system',0),
('estimation_quote_analyze','estimation_quote','EstimationQuoteAnalyze','estimation:quote:analyze',3,1,NULL,NULL,NULL,'图纸分析',20,'发起或重新分析','system',0),
('estimation_quote_edit','estimation_quote','EstimationQuoteEdit','estimation:quote:edit',3,1,NULL,NULL,NULL,'工艺报价',30,'修订识别、工艺和报价','system',0),
('estimation_quote_review','estimation_quote','EstimationQuoteReview','estimation:quote:review',3,1,NULL,NULL,NULL,'审核',40,'提交和审核报价','system',0),
('estimation_quote_finalize','estimation_quote','EstimationQuoteFinalize','estimation:quote:finalize',3,1,NULL,NULL,NULL,'定稿',50,'定稿正式报价','system',0),
('estimation_quote_void','estimation_quote','EstimationQuoteVoid','estimation:quote:void',3,1,NULL,NULL,NULL,'作废',60,'作废正式报价','system',0),
('estimation_quote_export','estimation_quote','EstimationQuoteExport','estimation:quote:export',3,1,NULL,NULL,NULL,'导出',70,'导出正式报价','system',0),
('estimation_process','estimation_root','EstimationProcess','estimation:master:manage',1,1,'/estimation/process','estimation/master/process','lucide:list-tree','工序库',20,'标准工序维护','system',0),
('estimation_rate','estimation_root','EstimationRate','estimation:master:manage',1,1,'/estimation/rate','estimation/master/rate','lucide:gauge','设备费率',30,'设备与人工小时费率','system',0),
('estimation_material','estimation_root','EstimationMaterial','estimation:master:manage',1,1,'/estimation/material','estimation/master/material','lucide:boxes','材料价格',40,'材料价格版本管理','system',0),
('estimation_rule','estimation_root','EstimationRule','estimation:master:manage',1,1,'/estimation/rule','estimation/master/rule','lucide:braces','报价规则',50,'报价公式和规则版本','system',0),
('estimation_history','estimation_root','EstimationHistory','estimation:history:manage',1,1,'/estimation/history','estimation/master/history','lucide:history','历史零件',60,'历史零件及工序工时','system',0)
ON DUPLICATE KEY UPDATE `pid`=VALUES(`pid`),`name`=VALUES(`name`),`code`=VALUES(`code`),`type`=VALUES(`type`),`status`=VALUES(`status`),`path`=VALUES(`path`),`component`=VALUES(`component`),`icon`=VALUES(`icon`),`meta_title`=VALUES(`meta_title`),`meta_order`=VALUES(`meta_order`),`remark`=VALUES(`remark`),`is_deleted`=0;
