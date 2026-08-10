-- Flyway V103: 现有系统管理员默认获得工时测算完整菜单与权限
INSERT IGNORE INTO `sys_roles_menus` (`role_id`, `menu_id`)
SELECT r.id, m.id
FROM `sys_role` r
JOIN `sys_menu` m ON m.id LIKE 'estimation_%'
WHERE r.code = 'System'
  AND r.is_deleted = 0
  AND r.is_enabled = 1
  AND m.is_deleted = 0;
