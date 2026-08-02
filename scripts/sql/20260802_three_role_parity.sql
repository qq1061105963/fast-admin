-- 使用单位(21)、检定机构(22)、监管机构(23)功能一致性补齐。
-- 可重复执行；新增/更新本次业务菜单与缺失关联，并撤销三类单位管理员不应持有的高风险机构按钮。

INSERT INTO sys_menu
    (id, pid, name, code, type, status, path, component, icon,
     meta_title, meta_order, created_at, updated_at, is_deleted)
VALUES
    ('bizMemberMenu00000000000000', NULL, '用户管理', 'biz:member:list', 1, 1,
     '/biz/member', '/biz/member/list', 'lucide:users', '用户管理', 70, NOW(), NOW(), 0),
    ('bizMemberAdd000000000000000', 'bizMemberMenu00000000000000', '新增', 'biz:member:add', 3, 1,
     NULL, NULL, NULL, '新增', 1, NOW(), NOW(), 0),
    ('bizMemberEdit00000000000000', 'bizMemberMenu00000000000000', '编辑', 'biz:member:edit', 3, 1,
     NULL, NULL, NULL, '编辑', 2, NOW(), NOW(), 0),
    ('bizMemberDel000000000000000', 'bizMemberMenu00000000000000', '删除', 'biz:member:delete', 3, 1,
     NULL, NULL, NULL, '删除', 3, NOW(), NOW(), 0)
ON DUPLICATE KEY UPDATE
    name=VALUES(name), code=VALUES(code), status=VALUES(status), path=VALUES(path),
    component=VALUES(component), icon=VALUES(icon), meta_title=VALUES(meta_title),
    meta_order=VALUES(meta_order), updated_at=NOW(), is_deleted=0;

-- 三类单位管理员：本单位用户管理（含按钮权限）。
INSERT INTO sys_roles_menus(role_id, menu_id)
SELECT r.id, m.id
FROM sys_role r
JOIN sys_menu m ON (m.id='bizMemberMenu00000000000000' OR m.pid='bizMemberMenu00000000000000')
WHERE r.code IN ('OLD_role_21', 'OLD_role_22', 'OLD_role_23')
  AND r.is_deleted=0 AND m.is_deleted=0
  AND NOT EXISTS (
      SELECT 1 FROM sys_roles_menus rm WHERE rm.role_id=r.id AND rm.menu_id=m.id
  );

-- 三类单位管理员只维护自身单位信息，不允许新增机构或删除自身/辖区机构。
DELETE rm
FROM sys_roles_menus rm
JOIN sys_role r ON r.id=rm.role_id
JOIN sys_menu m ON m.id=rm.menu_id
WHERE r.code IN ('OLD_role_21', 'OLD_role_22', 'OLD_role_23')
  AND m.code IN ('biz:org:add', 'biz:org:delete');

-- 三类单位管理员：本单位部门管理。
INSERT INTO sys_roles_menus(role_id, menu_id)
SELECT r.id, m.id
FROM sys_role r
JOIN sys_menu m ON (m.id='bizDeptMenu0000000000000000' OR m.pid='bizDeptMenu0000000000000000')
WHERE r.code IN ('OLD_role_21', 'OLD_role_22', 'OLD_role_23')
  AND r.is_deleted=0 AND m.is_deleted=0
  AND NOT EXISTS (
      SELECT 1 FROM sys_roles_menus rm WHERE rm.role_id=r.id AND rm.menu_id=m.id
  );

-- 三类单位管理员：单位信息查看/编辑。新系统不授予“删除本单位”，修复旧系统可误删自身机构的问题。
INSERT INTO sys_roles_menus(role_id, menu_id)
SELECT r.id, m.id
FROM sys_role r
JOIN sys_menu m ON m.code IN ('biz:org:list', 'biz:org:edit')
WHERE r.code IN ('OLD_role_21', 'OLD_role_22', 'OLD_role_23')
  AND r.is_deleted=0 AND m.is_deleted=0
  AND NOT EXISTS (
      SELECT 1 FROM sys_roles_menus rm WHERE rm.role_id=r.id AND rm.menu_id=m.id
  );

-- 检定机构：补回检定情况统计、检定台账（老权限 210/211/215）。
INSERT INTO sys_roles_menus(role_id, menu_id)
SELECT r.id, m.id
FROM sys_role r
JOIN sys_menu m ON (
    m.id='bizStatCatalog0000000000000'
    OR m.code IN ('biz:stat:report', 'biz:stat:ledger')
)
WHERE r.code='OLD_role_22' AND r.is_deleted=0 AND m.is_deleted=0
  AND NOT EXISTS (
      SELECT 1 FROM sys_roles_menus rm WHERE rm.role_id=r.id AND rm.menu_id=m.id
  );

-- 监管机构：补回强检登记审核、审核记录（老权限 172/173/175/190/209）。
INSERT INTO sys_roles_menus(role_id, menu_id)
SELECT r.id, m.id
FROM sys_role r
JOIN sys_menu m ON (
    m.id='bizApplyAuditCat00000000000'
    OR m.code IN ('biz:apply-audit:list', 'biz:apply-audit:records', 'biz:apply:audit')
)
WHERE r.code='OLD_role_23' AND r.is_deleted=0 AND m.is_deleted=0
  AND NOT EXISTS (
      SELECT 1 FROM sys_roles_menus rm WHERE rm.role_id=r.id AND rm.menu_id=m.id
  );
