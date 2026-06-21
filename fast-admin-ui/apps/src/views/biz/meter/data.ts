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

export const BOOL_OPTIONS = [
  { label: '是', value: true },
  { label: '否', value: false },
];

/** ABC 管理码:存 1/2/3,展示 A/B/C */
export const ABC_OPTIONS = [
  { label: 'A', value: '1' },
  { label: 'B', value: '2' },
  { label: 'C', value: '3' },
];
const ABC_MAP: Record<string, string> = { '1': 'A', '2': 'B', '3': 'C' };

/** 检定/校准周期(月)— 老系统固定档位 */
export const VERI_MONTHS_OPTIONS = [0, 3, 6, 12, 24, 36, 60, 120].map((v) => ({
  label: String(v),
  value: v,
}));

/** 字典 ApiSelect 通用配置(供搜索/表单) */
export function dictSelect(dictType: string) {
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

/** 搜索表单(对齐老器具查询常用条件) */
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
    { component: 'ApiSelect', fieldName: 'categoryCode', label: '器具项别',
      componentProps: {
        allowClear: true,
        api: () => import('#/api/biz/meter').then((m) => m.getMeterCategories()),
        labelField: 'name', valueField: 'code', class: 'w-full',
      } },
  ];
}

/**
 * 表格列(默认展示字段参考老系统器具查询模块,重新规划列宽)。
 * 默认列:自编号/名称(点击详情)/规格型号/测量范围/ABC/用途/强检判定/流转状态/有效期 + 操作。
 */
export function useColumns(
  onActionClick?: OnActionClickFn<BizMeterApi.BizMeter>,
): VxeTableGridOptions<BizMeterApi.BizMeter>['columns'] {
  return [
    { type: 'checkbox', width: 44, fixed: 'left' },
    { field: 'devCode', title: '自编号', width: 130, fixed: 'left' },
    {
      // 点击器具名称查看详情(由 list.vue 的 cellClick 事件处理,className 提示可点)
      field: 'name',
      title: '器具名称',
      minWidth: 160,
      fixed: 'left',
      showOverflow: 'tooltip',
      className: 'text-primary cursor-pointer',
    },
    { field: 'model', title: '规格型号', width: 130, showOverflow: 'tooltip' },
    { field: 'meaRange', title: '测量范围', width: 130, showOverflow: 'tooltip' },
    { field: 'accuracy', title: '准确度', width: 110, showOverflow: 'tooltip' },
    { field: 'abcCode', title: 'ABC', width: 70,
      formatter: ({ cellValue }) => ABC_MAP[cellValue] ?? cellValue ?? '' },
    { field: 'usageCode', title: '用途', width: 90 },
    {
      cellRender: { name: 'CellTag', options: STRG_FLAG_OPTIONS },
      field: 'strgFlag', title: '强检判定', width: 100,
    },
    {
      cellRender: { name: 'CellTag', options: TRANS_STATUS_OPTIONS },
      field: 'transStatus', title: '流转状态', width: 100,
    },
    { field: 'validDate', title: '有效期', width: 120 },
    {
      align: 'right',
      cellRender: {
        attrs: { nameField: 'name', nameTitle: '器具', onClick: onActionClick },
        name: 'CellOperation',
        options: [
          { code: 'detail', text: '详情' },
          { code: 'cert', text: '证书' },
          { code: 'edit', authCode: 'biz:meter:edit' },
          { code: 'delete', authCode: 'biz:meter:delete' },
        ],
      },
      field: 'operation', fixed: 'right', headerAlign: 'center',
      showOverflow: false, title: '操作', width: 200,
    },
  ];
}

/**
 * 建档表单分区字段配置(参考老系统器具建档:器具信息/管理信息/溯源信息 三版块)。
 * required 为必填;form.vue 渲染为可折叠版块。字典项 dictType 走 ApiSelect。
 */
export interface FormField {
  field: keyof BizMeterApi.BizMeter | 'isFirstIdentify';
  label: string;
  type:
    | 'category'
    | 'class'
    | 'date'
    | 'dict'
    | 'input'
    | 'institution'
    | 'number'
    | 'select';
  required?: boolean;
  dictType?: string;
  options?: Array<{ label: string; value: any }>;
  help?: string;
  /** 仅"非首次检定"时必填(有效期/周期联动) */
  requiredWhenNotFirst?: boolean;
}

export interface FormSection {
  key: string;
  title: string;
  fields: FormField[];
}

export const FORM_SECTIONS: FormSection[] = [
  {
    key: 'base',
    title: '器具信息',
    fields: [
      { field: 'devCode', label: '器具编号', type: 'input', required: true },
      { field: 'name', label: '器具名称', type: 'input', required: true },
      { field: 'model', label: '规格型号', type: 'input', required: true },
      { field: 'meaRange', label: '测量范围', type: 'input', required: true },
      { field: 'accuracy', label: '准确度等级', type: 'input', required: true },
      { field: 'facCode', label: '出厂编号', type: 'input', required: true, help: '不能含汉字/空格' },
      { field: 'facName', label: '制造厂商', type: 'input', required: true },
      { field: 'prodPlace', label: '生产属地类别', type: 'dict', dictType: 'production_locale', required: true },
    ],
  },
  {
    key: 'manage',
    title: '管理信息',
    fields: [
      { field: 'abcCode', label: 'ABC管理码', type: 'select', options: ABC_OPTIONS, required: true },
      { field: 'categoryCode', label: '器具项别', type: 'category', required: true },
      { field: 'classCode', label: '器具种别', type: 'class', required: true },
      { field: 'profCode', label: '专业分类', type: 'dict', dictType: 'meter_major', required: true },
      { field: 'usageCode', label: '用途', type: 'dict', dictType: 'meter_usage', required: true },
      { field: 'transStatus', label: '器具状态', type: 'select', options: TRANS_STATUS_OPTIONS, required: true },
      { field: 'isCompulsoryMeter', label: '是否强检', type: 'select', options: BOOL_OPTIONS },
      { field: 'manageDept', label: '管理部门', type: 'input' },
      { field: 'useDept', label: '使用部门', type: 'input' },
      { field: 'owner', label: '使用人', type: 'input' },
      { field: 'ownerPhone', label: '使用人电话', type: 'input' },
      { field: 'veriOrgId', label: '计划送检机构', type: 'institution', help: '系统内已审核通过的检定机构' },
    ],
  },
  {
    key: 'trace',
    title: '溯源信息',
    fields: [
      { field: 'tracedWay', label: '溯源方式', type: 'dict', dictType: 'trace_method', required: true },
      { field: 'certiNo', label: '证书编号', type: 'input' },
      { field: 'isFirstIdentify', label: '是否首次检定', type: 'select',
        options: [{ label: '首次检定', value: 0 }, { label: '非首次检定', value: 1 }], required: true },
      { field: 'veriMonths', label: '检定/校准周期(月)', type: 'select', options: VERI_MONTHS_OPTIONS, requiredWhenNotFirst: true },
      { field: 'validDate', label: '有效期至', type: 'date', requiredWhenNotFirst: true, help: '不能早于出厂日期' },
      { field: 'confmConclusion', label: '检校结果确认', type: 'dict', dictType: 'verify_conclusion' },
    ],
  },
];
