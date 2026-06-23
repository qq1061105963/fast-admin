import type { VbenFormSchema } from '#/adapter/form';
import type { OnActionClickFn, VxeTableGridOptions } from '#/adapter/vxe-table';
import type { BizDelegateApi } from '#/api/biz/delegate';

/** 委托单状态(dict:delegate_status) */
export const ORDER_STATUS_OPTIONS = [
  { color: 'success', label: '已检校完成', value: 'completed' },
  { color: 'processing', label: '已派岗', value: 'assigned' },
  { color: 'processing', label: '已受理', value: 'accepted' },
  { color: 'default', label: '新委托单', value: 'created' },
  { color: 'default', label: '已发送', value: 'sent' },
  { color: 'default', label: '已收到', value: 'received' },
  { color: 'error', label: '已退回', value: 'returned' },
  { color: 'default', label: '已缴费', value: 'paid' },
  { color: 'default', label: '已取货证', value: 'picked_up' },
];

/** 明细状态(dict:delegate_detail_status) */
export const DETAIL_STATUS_OPTIONS = [
  { color: 'success', label: '已完检', value: 'completed' },
  { color: 'processing', label: '已受理', value: 'accepted' },
  { color: 'error', label: '已退回', value: 'returned' },
];

/** 收货核对(dict:receive_status) */
export const RECEIVE_STATUS_OPTIONS = [
  { color: 'success', label: '已核对', value: 'received' },
  { color: 'default', label: '未核对', value: 'unchecked' },
];

/** 计量确认结论(dict:verify_conclusion) */
export const CONFM_OPTIONS = [
  { color: 'success', label: '合格', value: 'qualified' },
  { color: 'warning', label: '限用', value: 'limited' },
  { color: 'warning', label: '准用', value: 'permitted' },
  { color: 'error', label: '不合格', value: 'unqualified' },
];

/** 搜索表单 */
export function useGridFormSchema(): VbenFormSchema[] {
  return [
    { component: 'Input', fieldName: 'orderNo', label: '委托单号',
      componentProps: { allowClear: true, placeholder: '模糊查询' } },
    { component: 'Select', fieldName: 'orderStatus', label: '委托状态',
      componentProps: { allowClear: true, options: ORDER_STATUS_OPTIONS } },
  ];
}

/** 主体列(各状态分页共用) */
function baseColumns(): VxeTableGridOptions<BizDelegateApi.BizDelegate>['columns'] {
  return [
    { field: 'orderNo', title: '委托单号', width: 200, fixed: 'left' },
    { field: 'veriOrgName', title: '检定机构', width: 180, showOverflow: 'tooltip' },
    {
      cellRender: { name: 'CellTag', options: ORDER_STATUS_OPTIONS },
      field: 'orderStatus', title: '状态', width: 120,
    },
    { field: 'inspeLocation', title: '送检方式', width: 90 },
    { field: 'inspeDate', title: '送检日期', width: 160 },
    { field: 'acceptTime', title: '受理时间', width: 160 },
    { field: 'cpltTime', title: '完成时间', width: 160 },
  ];
}

/** 表格列(受理中/已完成/已退回:详情 + 删除) */
export function useColumns(
  onActionClick?: OnActionClickFn<BizDelegateApi.BizDelegate>,
): VxeTableGridOptions<BizDelegateApi.BizDelegate>['columns'] {
  return [
    ...baseColumns()!,
    {
      align: 'right',
      cellRender: {
        attrs: { nameField: 'orderNo', nameTitle: '委托单', onClick: onActionClick },
        name: 'CellOperation',
        options: [
          { code: 'detail', text: '详情' },
          { code: 'delete', authCode: 'biz:delegate:delete' },
        ],
      },
      field: 'operation', fixed: 'right', headerAlign: 'center',
      showOverflow: false, title: '操作', width: 140,
    },
  ];
}

/** 新委托单页表格列(详情 + 发送 + 删除) */
export function useNewColumns(
  onActionClick?: OnActionClickFn<BizDelegateApi.BizDelegate>,
): VxeTableGridOptions<BizDelegateApi.BizDelegate>['columns'] {
  return [
    ...baseColumns()!,
    {
      align: 'right',
      cellRender: {
        attrs: { nameField: 'orderNo', nameTitle: '委托单', onClick: onActionClick },
        name: 'CellOperation',
        options: [
          { code: 'detail', text: '详情' },
          { code: 'send', text: '发送' },
          { code: 'delete', authCode: 'biz:delegate:delete' },
        ],
      },
      field: 'operation', fixed: 'right', headerAlign: 'center',
      showOverflow: false, title: '操作', width: 180,
    },
  ];
}
