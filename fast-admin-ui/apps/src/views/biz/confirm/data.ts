import type { VbenFormSchema } from '#/adapter/form';
import type { OnActionClickFn, VxeTableGridOptions } from '#/adapter/vxe-table';
import type { BizConfirmApi } from '#/api/biz/confirm';

/** 计量确认结论(dict:verify_conclusion) */
export const CONFM_OPTIONS = [
  { color: 'success', label: '合格', value: 'qualified' },
  { color: 'warning', label: '限用', value: 'limited' },
  { color: 'warning', label: '准用', value: 'permitted' },
  { color: 'error', label: '不合格', value: 'unqualified' },
];

/** 明细状态(dict:delegate_detail_status) */
export const DETAIL_STATUS_OPTIONS = [
  { color: 'success', label: '已完检', value: 'completed' },
  { color: 'processing', label: '已受理', value: 'accepted' },
  { color: 'error', label: '已退回', value: 'returned' },
];

/** 搜索表单 */
export function useGridFormSchema(): VbenFormSchema[] {
  return [
    {
      component: 'Input',
      fieldName: 'certiNo',
      label: '证书编号',
      componentProps: { allowClear: true, placeholder: '模糊查询' },
    },
    {
      component: 'Input',
      fieldName: 'meterId',
      label: '器具ID',
      componentProps: { allowClear: true, placeholder: '精确匹配' },
    },
  ];
}

/**
 * 待确认列表列(完检确认页)。
 * 注:明细仅含 meterId(暂存器具id,名称 join 待统一后做),先展示原始字段。
 */
export function usePendingColumns(
  onActionClick?: OnActionClickFn<BizConfirmApi.ConfirmItem>,
): VxeTableGridOptions<BizConfirmApi.ConfirmItem>['columns'] {
  return [
    { type: 'checkbox', width: 44, fixed: 'left' },
    { field: 'meterId', title: '器具ID', minWidth: 200, showOverflow: 'tooltip' },
    { field: 'certiNo', title: '证书编号', width: 180, showOverflow: 'tooltip' },
    {
      cellRender: { name: 'CellTag', options: DETAIL_STATUS_OPTIONS },
      field: 'detailStatus',
      title: '明细状态',
      width: 100,
    },
    { field: 'caliStartDate', title: '检校开始', width: 120 },
    { field: 'caliCpltDate', title: '完检日期', width: 120 },
    { field: 'caliRstText', title: '检校结论原文', minWidth: 160, showOverflow: 'tooltip' },
    { field: 'validDate', title: '有效期', width: 120 },
    {
      align: 'right',
      cellRender: {
        attrs: { nameField: 'certiNo', nameTitle: '明细', onClick: onActionClick },
        name: 'CellOperation',
        options: [{ code: 'confirm', text: '确认', authCode: 'biz:confirm:do' }],
      },
      field: 'operation',
      fixed: 'right',
      headerAlign: 'center',
      showOverflow: false,
      title: '操作',
      width: 100,
    },
  ];
}

/** 确认记录列表列(只读) */
export function useRecordColumns(): VxeTableGridOptions<BizConfirmApi.ConfirmItem>['columns'] {
  return [
    { field: 'meterId', title: '器具ID', minWidth: 200, showOverflow: 'tooltip' },
    { field: 'certiNo', title: '证书编号', width: 180, showOverflow: 'tooltip' },
    {
      cellRender: { name: 'CellTag', options: CONFM_OPTIONS },
      field: 'confmConclusion',
      title: '确认结论',
      width: 100,
    },
    { field: 'validDate', title: '有效期', width: 120 },
    { field: 'confmMan', title: '确认人', width: 120, showOverflow: 'tooltip' },
    { field: 'caliCpltDate', title: '完检日期', width: 120 },
    { field: 'caliRstText', title: '检校结论原文', minWidth: 160, showOverflow: 'tooltip' },
  ];
}
