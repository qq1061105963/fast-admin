-- 工时测算项目不展示杞县培训平台业务菜单，保留相关代码和系统通用权限。
SET NAMES utf8mb4;

CREATE TEMPORARY TABLE `_tmp_v120_qixian_menu_ids` (
  `id` varchar(27) NOT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB;

INSERT IGNORE INTO `_tmp_v120_qixian_menu_ids` (`id`)
SELECT menu.`id`
FROM `sys_menu` menu
LEFT JOIN `sys_menu` parent1 ON menu.`pid` = parent1.`id`
LEFT JOIN `sys_menu` parent2 ON parent1.`pid` = parent2.`id`
LEFT JOIN `sys_menu` parent3 ON parent2.`pid` = parent3.`id`
WHERE menu.`id` IN (
    'qixian_training', 'qixian_student', 'qixian_exam', 'qixian_portal',
    'qixian_stat', 'qixian_standard', 'qixian_integration'
  )
  OR parent1.`id` IN (
    'qixian_training', 'qixian_student', 'qixian_exam', 'qixian_portal',
    'qixian_stat', 'qixian_standard', 'qixian_integration'
  )
  OR parent2.`id` IN (
    'qixian_training', 'qixian_student', 'qixian_exam', 'qixian_portal',
    'qixian_stat', 'qixian_standard', 'qixian_integration'
  )
  OR parent3.`id` IN (
    'qixian_training', 'qixian_student', 'qixian_exam', 'qixian_portal',
    'qixian_stat', 'qixian_standard', 'qixian_integration'
  );

UPDATE `sys_menu` menu
INNER JOIN `_tmp_v120_qixian_menu_ids` removed ON removed.`id` = menu.`id`
SET menu.`status` = 0,
    menu.`is_deleted` = 1,
    menu.`updated_by` = 'migration-v120',
    menu.`updated_id` = 'migration-v120',
    menu.`updated_at` = CURRENT_TIMESTAMP(6);

DELETE role_menu
FROM `sys_roles_menus` role_menu
INNER JOIN `_tmp_v120_qixian_menu_ids` removed ON removed.`id` = role_menu.`menu_id`;

DROP TEMPORARY TABLE `_tmp_v120_qixian_menu_ids`;
