-- Flyway V97: 杞县培训业务默认角色及权限矩阵
SET NAMES utf8mb4;

INSERT INTO `sys_role`
  (`id`, `name`, `code`, `remark`, `is_enabled`, `data_scope`, `created_by`, `updated_by`, `is_deleted`)
VALUES
  ('qixian_business_auditor', '业务审核管理员', 'QIXIAN_BUSINESS_AUDITOR',
   '负责人社业务审核、内容发布、考试监管、统计及标准库管理', 1, 1, 'system', 'system', 0),
  ('qixian_institution_admin', '培训机构管理员', 'QIXIAN_INSTITUTION_ADMIN',
   '管理本机构培训业务；账号还必须在培训机构页面完成机构绑定', 1, 4, 'system', 'system', 0)
ON DUPLICATE KEY UPDATE
  `name` = VALUES(`name`),
  `remark` = VALUES(`remark`),
  `is_enabled` = VALUES(`is_enabled`),
  `data_scope` = VALUES(`data_scope`),
  `updated_by` = VALUES(`updated_by`),
  `is_deleted` = 0;

-- 业务审核管理员：除系统运维、对接客户端密钥管理外的全量培训业务权限。
INSERT IGNORE INTO `sys_roles_menus` (`role_id`, `menu_id`)
SELECT r.id, m.id
FROM `sys_role` r
JOIN `sys_menu` m ON m.id IN (
  'qixian_training',
  'qixian_student', 'qixian_student_archive', 'qixian_student_archive_edit',
  'qx_student_archive_export',
  'qixian_institution', 'qixian_institution_add', 'qixian_institution_edit',
  'qixian_institution_approve', 'qixian_institution_reject', 'qixian_inst_admin_bind',
  'qixian_plan', 'qixian_plan_add', 'qixian_plan_edit', 'qixian_plan_submit',
  'qixian_plan_review', 'qixian_plan_delete',
  'qixian_org_resource', 'qixian_org_resource_edit', 'qixian_org_resource_delete',
  'qixian_class', 'qixian_class_add', 'qixian_class_edit', 'qixian_class_publish',
  'qixian_class_manage', 'qixian_class_delete',
  'qixian_course', 'qixian_course_add', 'qixian_course_edit', 'qixian_course_publish',
  'qixian_course_offline', 'qixian_course_delete',
  'qixian_enrollment', 'qixian_enroll_approve', 'qixian_enroll_reject',
  'qixian_enroll_export',
  'qixian_evaluation', 'qixian_assessment_list', 'qixian_assessment_edit',
  'qixian_exam',
  'qixian_exam_question', 'qixian_exam_question_add', 'qixian_exam_question_edit',
  'qixian_exam_question_delete',
  'qixian_exam_paper', 'qixian_exam_paper_add', 'qixian_exam_paper_edit',
  'qixian_exam_paper_publish', 'qixian_exam_paper_disable', 'qixian_exam_paper_delete',
  'qixian_exam_schedule', 'qixian_exam_schedule_add', 'qixian_exam_schedule_edit',
  'qx_exam_schedule_publish', 'qixian_exam_schedule_end',
  'qixian_exam_schedule_delete', 'qixian_exam_record_review', 'qixian_exam_record',
  'qixian_exam_certificate', 'qx_exam_cert_template',
  'qx_exam_cert_generate',
  'qixian_portal', 'qixian_portal_content', 'qixian_portal_content_edit',
  'qx_portal_content_publish', 'qixian_portal_banner', 'qixian_portal_policy',
  'qixian_portal_policy_edit', 'qx_portal_policy_publish',
  'qixian_stat', 'qixian_stat_dashboard', 'qixian_stat_export',
  'qixian_stat_snapshot', 'qixian_stat_ledger', 'qixian_stat_ledger_export',
  'qixian_standard', 'qixian_standard_manage',
  'qx_std_student_import', 'qx_std_student_export',
  'qx_std_course_import', 'qx_std_course_export',
  'qx_std_institution_import', 'qx_std_institution_export',
  'qx_std_teacher_import', 'qx_std_teacher_export',
  'qx_std_assessment_import', 'qx_std_assessment_export'
)
WHERE r.code = 'QIXIAN_BUSINESS_AUDITOR'
  AND r.is_deleted = 0
  AND m.is_deleted = 0;

-- 培训机构管理员：只授予机构日常经营所需功能，业务服务继续强制机构绑定范围。
INSERT IGNORE INTO `sys_roles_menus` (`role_id`, `menu_id`)
SELECT r.id, m.id
FROM `sys_role` r
JOIN `sys_menu` m ON m.id IN (
  'qixian_training',
  'qixian_student', 'qixian_student_archive',
  'qixian_institution', 'qixian_institution_edit',
  'qixian_plan', 'qixian_plan_add', 'qixian_plan_edit', 'qixian_plan_submit',
  'qixian_plan_delete',
  'qixian_org_resource', 'qixian_org_resource_edit', 'qixian_org_resource_delete',
  'qixian_class', 'qixian_class_add', 'qixian_class_edit', 'qixian_class_publish',
  'qixian_class_manage', 'qixian_class_delete',
  'qixian_course', 'qixian_course_add', 'qixian_course_edit', 'qixian_course_publish',
  'qixian_course_offline', 'qixian_course_delete',
  'qixian_enrollment', 'qixian_enroll_approve', 'qixian_enroll_reject',
  'qixian_enroll_export',
  'qixian_evaluation', 'qixian_assessment_list',
  'qixian_exam',
  'qixian_exam_question', 'qixian_exam_question_add', 'qixian_exam_question_edit',
  'qixian_exam_question_delete',
  'qixian_exam_paper', 'qixian_exam_paper_add', 'qixian_exam_paper_edit',
  'qixian_exam_paper_publish', 'qixian_exam_paper_disable', 'qixian_exam_paper_delete',
  'qixian_exam_schedule', 'qixian_exam_schedule_add', 'qixian_exam_schedule_edit',
  'qx_exam_schedule_publish', 'qixian_exam_schedule_end',
  'qixian_exam_schedule_delete', 'qixian_exam_record_review', 'qixian_exam_record',
  'qixian_exam_certificate', 'qx_exam_cert_generate',
  'qixian_stat', 'qixian_stat_dashboard', 'qixian_stat_export',
  'qixian_stat_snapshot', 'qixian_stat_ledger', 'qixian_stat_ledger_export'
)
WHERE r.code = 'QIXIAN_INSTITUTION_ADMIN'
  AND r.is_deleted = 0
  AND m.is_deleted = 0;
