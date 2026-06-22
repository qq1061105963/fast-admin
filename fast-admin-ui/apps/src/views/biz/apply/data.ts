import type { VbenFormSchema } from '#/adapter/form';
import type { OnActionClickFn, VxeTableGridOptions } from '#/adapter/vxe-table';
import type { BizApplyApi } from '#/api/biz/apply';

/**
 * 审核状态(dict:apply_audit_status)。
 * 兼容两套:迁移数据用 pending/auditing/passed/rejected_or_cancelled;
 * 新审核动作(ApplyService.audit)写 approved/rejected。
 */
export const APPLY_AUDIT_OPTIONS = [
  { color: 'warning', label: '等待审核', value: 'pending' },
  { color: 'processing', label: '正在审核', value: 'auditing' },
  { color: 'success', label: '审核通过', value: 'passed' },
  { color: 'error', label: '撤销/未通过', value: 'rejected_or_cancelled' },
  { color: 'success', label: '已通过', value: 'approved' },
  { color: 'error', label: '已驳回', value: 'rejected' },
];

/** 强检确认结果(dict:apply_strg_result) */
export const STRG_RESULT_OPTIONS = [
  { color: 'processing', label: '确认强检', value: 'compulsory' },
  { color: 'default', label: '确认非强检', value: 'non_compulsory' },
];

/** 搜索表单 */
export function useGridFormSchema(): VbenFormSchema[] {
  return [
    { component: 'Input', fieldName: 'applyNo', label: '申请单号',
      componentProps: { allowClear: true, placeholder: '模糊查询' } },
    { component: 'Select', fieldName: 'auditStatus', label: '审核状态',
      componentProps: { allowClear: true, options: APPLY_AUDIT_OPTIONS } },
  ];
}

/** 主体列(申请单号 + 状态 + 申请/受理信息),列表与审核页共用 */
function baseColumns(): VxeTableGridOptions<BizApplyApi.BizApply>['columns'] {
  return [
    { field: 'applyNo', title: '申请单号', width: 180, fixed: 'left' },
    {
      cellRender: { name: 'CellTag', options: APPLY_AUDIT_OPTIONS },
      field: 'auditStatus', title: '审核状态', width: 110,
    },
    { field: 'applyPeo', title: '申请人', width: 110 },
    { field: 'applyDate', title: '申请日期', width: 160 },
    { field: 'institPeo', title: '机构受理人', width: 110 },
    { field: 'institDate', title: '受理日期', width: 160 },
    { field: 'inspeLocation', title: '检定地点', width: 100 },
  ];
}

/** 表格列(使用单位 备案管理:详情/审核 + 删除) */
export function useColumns(
  onActionClick?: OnActionClickFn<BizApplyApi.BizApply>,
): VxeTableGridOptions<BizApplyApi.BizApply>['columns'] {
  return [
    ...baseColumns()!,
    {
      align: 'right',
      cellRender: {
        attrs: { nameField: 'applyNo', nameTitle: '申请单', onClick: onActionClick },
        name: 'CellOperation',
        options: [
          { code: 'detail', text: '详情/审核' },
          { code: 'delete', authCode: 'biz:apply:delete' },
        ],
      },
      field: 'operation', fixed: 'right', headerAlign: 'center',
      showOverflow: false, title: '操作', width: 150,
    },
  ];
}

/** 审核页表格列(检定机构 强检审核:操作仅 详情/审核,无删除) */
export function useAuditColumns(
  onActionClick?: OnActionClickFn<BizApplyApi.BizApply>,
): VxeTableGridOptions<BizApplyApi.BizApply>['columns'] {
  return [
    ...baseColumns()!,
    {
      align: 'right',
      cellRender: {
        attrs: { nameField: 'applyNo', nameTitle: '申请单', onClick: onActionClick },
        name: 'CellOperation',
        options: [{ code: 'detail', text: '详情/审核' }],
      },
      field: 'operation', fixed: 'right', headerAlign: 'center',
      showOverflow: false, title: '操作', width: 100,
    },
  ];
}
