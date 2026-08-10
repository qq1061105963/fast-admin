-- 补齐基础管理端接口所需的后台权限编码。
SET NAMES utf8mb4;

UPDATE `sys_menu`
SET `code` = 'system:dept:list'
WHERE `id` = '35PlZt0sYaZm7yBghgvZHyDlQ8R'
  AND (`code` IS NULL OR `code` = '');

INSERT INTO `sys_menu`
  (`id`, `pid`, `name`, `code`, `type`, `status`, `meta_title`, `meta_order`,
   `remark`, `created_by`, `is_deleted`)
VALUES
  ('qix_usr_add', '35akSVTGkD6d2WkjR0LUue4Rg1H', 'SysUserAdd',
   'system:user:add', 3, 1, '新增', 10, '新增后台用户', 'system', 0),
  ('qix_usr_edit', '35akSVTGkD6d2WkjR0LUue4Rg1H', 'SysUserEdit',
   'system:user:edit', 3, 1, '修改', 20, '修改后台用户', 'system', 0),
  ('qix_usr_delete', '35akSVTGkD6d2WkjR0LUue4Rg1H', 'SysUserDelete',
   'system:user:delete', 3, 1, '删除', 30, '删除后台用户', 'system', 0),
  ('qix_usr_import', '35akSVTGkD6d2WkjR0LUue4Rg1H', 'SysUserImport',
   'system:user:import', 3, 1, '导入', 40, '导入后台用户', 'system', 0),
  ('qix_usr_export', '35akSVTGkD6d2WkjR0LUue4Rg1H', 'SysUserExport',
   'system:user:export', 3, 1, '导出', 50, '导出后台用户', 'system', 0)
ON DUPLICATE KEY UPDATE
  `pid` = VALUES(`pid`),
  `name` = VALUES(`name`),
  `code` = VALUES(`code`),
  `type` = VALUES(`type`),
  `status` = VALUES(`status`),
  `meta_title` = VALUES(`meta_title`),
  `meta_order` = VALUES(`meta_order`),
  `remark` = VALUES(`remark`),
  `is_deleted` = 0;

INSERT IGNORE INTO `sys_roles_menus` (`role_id`, `menu_id`)
SELECT parent_role.`role_id`, child.`id`
FROM `sys_roles_menus` parent_role
INNER JOIN `sys_menu` child
  ON child.`pid` = '35akSVTGkD6d2WkjR0LUue4Rg1H'
 AND child.`id` IN ('qix_usr_add', 'qix_usr_edit', 'qix_usr_delete',
                    'qix_usr_import', 'qix_usr_export')
WHERE parent_role.`menu_id` = '35akSVTGkD6d2WkjR0LUue4Rg1H';
