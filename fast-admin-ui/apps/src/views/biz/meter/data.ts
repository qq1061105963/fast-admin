import type { VbenFormSchema } from '#/adapter/form';
import type { OnActionClickFn, VxeTableGridOptions } from '#/adapter/vxe-table';
import type { BizMeterApi } from '#/api/biz/meter';

import { listDictDataByType } from '#/api/system/dict';

/** 器具流转状态(dict:meter_flow_status,静态用于 Tag/搜索) */
export const TRANS_STATUS_OPTIONS = [
  { color: 'success', label: '在用', value: 'in_use' },
  { color: 'default', label: '待验收', value: 'pending_accept' },
  { color: 'default', label: '已入库', value: 'stored' },
  { color: 'default', label: '已领出', value: 'issued' },
  { color: 'warning', label: '维修中', value: 'repairing' },
  { color: 'warning', label: '停用', value: 'stopped' },
  { color: 'warning', label: '禁用', value: 'disabled' },
  { color: 'warning', label: '封存', value: 'sealed' },
  { color: 'error', label: '已报废', value: 'scrapped' },
  { color: 'error', label: '已删除', value: 'removed' },
];

/** 器具强检判定(dict:meter_strg_flag) */
export const STRG_FLAG_OPTIONS = [
  { color: 'processing', label: '强检', value: 'compulsory' },
  { color: 'default', label: '未确认', value: 'unconfirmed' },
  { color: 'default', label: '非强检', value: 'non_compulsory' },
];

const BOOL_OPTIONS = [
  { label: '是', value: true },
  { label: '否', value: false },
];

/** 字典 ApiSelect 通用配置 */
function dictSelect(dictType: string) {
  return {
    component: 'ApiSelect' as const,
    componentProps: {
      allowClear: true,
      api: () => listDictDataByType(dictType),
      labelField: 'dictLabel',
      valueField: 'dictValue',
      class: 'w-full',
    },
  };
}

/** 搜索表单 */
export function useGridFormSchema(): VbenFormSchema[] {
  return [
    { component: 'Input', fieldName: 'metCode', label: '器具编码',
      componentProps: { allowClear: true, placeholder: '模糊查询' } },
    { component: 'Input', fieldName: 'name', label: '器具名称',
      componentProps: { allowClear: true, placeholder: '模糊查询' } },
    { component: 'Select', fieldName: 'transStatus', label: '流转状态',
      componentProps: { allowClear: true, options: TRANS_STATUS_OPTIONS } },
    { component: 'Select', fieldName: 'strgFlag', label: '强检判定',
      componentProps: { allowClear: true, options: STRG_FLAG_OPTIONS } },
    { ...dictSelect('meter_category'), fieldName: 'categoryCode', label: '器具项别' },
  ];
}

/** 表格列 */
export function useColumns(
  onActionClick?: OnActionClickFn<BizMeterApi.BizMeter>,
): VxeTableGridOptions<BizMeterApi.BizMeter>['columns'] {
  return [
    { field: 'metCode', title: '器具编码', width: 160, fixed: 'left' },
    { field: 'name', title: '器具名称', minWidth: 160, showOverflow: 'tooltip' },
    { field: 'model', title: '型号', width: 120, showOverflow: 'tooltip' },
    { field: 'meaRange', title: '测量范围', width: 120, showOverflow: 'tooltip' },
    {
      cellRender: { name: 'CellTag', options: TRANS_STATUS_OPTIONS },
      field: 'transStatus', title: '流转状态', width: 100,
    },
    {
      cellRender: { name: 'CellTag', options: STRG_FLAG_OPTIONS },
      field: 'strgFlag', title: '强检判定', width: 100,
    },
    { field: 'facName', title: '生产单位', width: 140, showOverflow: 'tooltip' },
    { field: 'validDate', title: '有效期', width: 160 },
    {
      align: 'right',
      cellRender: {
        attrs: { nameField: 'name', nameTitle: '器具', onClick: onActionClick },
        name: 'CellOperation',
        options: [
          { code: 'detail', text: '详情' },
          { code: 'edit', authCode: 'biz:meter:edit' },
          { code: 'delete', authCode: 'biz:meter:delete' },
        ],
      },
      field: 'operation', fixed: 'right', headerAlign: 'center',
      showOverflow: false, title: '操作', width: 180,
    },
  ];
}

/** 单位性质标志位用 ←→ 详情/表单共享(此处复用 nature 思路简化为单布尔) */
function divider(title: string): VbenFormSchema {
  return {
    component: 'Divider',
    fieldName: `_d_${title}`,
    label: '',
    formItemClass: 'col-span-2 !mb-0',
    renderComponentContent: () => ({ default: () => title }),
  } as VbenFormSchema;
}

/** 新增/编辑表单 */
export function useSchema(): VbenFormSchema[] {
  return [
    divider('基本信息'),
    { component: 'Input', fieldName: 'name', label: '器具名称',
      formItemClass: 'col-span-2', rules: 'required' },
    { component: 'Input', fieldName: 'metCode', label: '器具编码' },
    { component: 'Input', fieldName: 'devCode', label: '设备编号' },
    { component: 'Input', fieldName: 'facCode', label: '出厂编号' },
    { component: 'Input', fieldName: 'model', label: '型号' },
    { component: 'Input', fieldName: 'meaRange', label: '测量范围' },
    { component: 'Input', fieldName: 'accuracy', label: '准确度' },
    { component: 'Input', fieldName: 'facName', label: '生产单位' },

    divider('分类'),
    { ...dictSelect('meter_category'), fieldName: 'categoryCode', label: '器具项别' },
    { ...dictSelect('meter_class'), fieldName: 'classCode', label: '器具种别' },
    { ...dictSelect('abc_manage_code'), fieldName: 'abcCode', label: 'ABC管理码' },
    { ...dictSelect('meter_major'), fieldName: 'profCode', label: '器具专业' },
    { ...dictSelect('meter_usage'), fieldName: 'usageCode', label: '器具用途' },

    divider('状态/检定'),
    { component: 'Select', fieldName: 'transStatus', label: '流转状态',
      componentProps: { allowClear: true, options: TRANS_STATUS_OPTIONS }, defaultValue: 'pending_accept' },
    { component: 'Select', fieldName: 'strgFlag', label: '强检判定',
      componentProps: { allowClear: true, options: STRG_FLAG_OPTIONS }, defaultValue: 'unconfirmed' },
    { component: 'RadioGroup', fieldName: 'isCompulsoryMeter', label: '是否强检器具',
      componentProps: { buttonStyle: 'solid', optionType: 'button', options: BOOL_OPTIONS }, defaultValue: false },
    { ...dictSelect('trace_method'), fieldName: 'tracedWay', label: '溯源方式' },
    { ...dictSelect('verify_conclusion'), fieldName: 'confmConclusion', label: '确认结论' },
    { component: 'InputNumber', fieldName: 'veriMonths', label: '检定周期(月)',
      componentProps: { class: 'w-full', min: 0, precision: 0 } },
    { component: 'DatePicker', fieldName: 'validDate', label: '有效期',
      componentProps: { class: 'w-full', valueFormat: 'YYYY-MM-DD' } },
    { component: 'Input', fieldName: 'certiNo', label: '证书编号' },

    divider('其他'),
    { component: 'Input', fieldName: 'owner', label: '持有人' },
    { component: 'Input', fieldName: 'ownerPhone', label: '持有人电话' },
    { component: 'Input', fieldName: 'manageDept', label: '管理部门' },
    { component: 'Input', fieldName: 'useDept', label: '使用部门' },
  ];
}
