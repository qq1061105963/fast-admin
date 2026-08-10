-- 杞县业务迁移依赖 fast-admin 基础表。
-- 新环境应先执行 scripts/sql/fast_admin_init.sql；若基础表不存在，本迁移会立即失败，
-- 避免只创建部分业务表后才在菜单迁移阶段报错。
SELECT 1 FROM `sys_menu` LIMIT 1;
SELECT 1 FROM `sys_role` LIMIT 1;
