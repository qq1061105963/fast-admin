import type { VbenFormSchema } from '#/adapter/form';
import type { OnActionClickFn, VxeTableGridOptions } from '#/adapter/vxe-table';
import type { BizOrgApi } from '#/api/biz/org';

import { z } from '#/adapter/form';
import { checkOrgUnique } from '#/api/biz/org';
import { listDictDataByType } from '#/api/system/dict';

/**
 * 单位状态(dict:org_audit_status)。
 * 语义值由 ETL 从老 OrgStatus 1/2/3/4/5 映射而来。
 */
export const AUDIT_STATUS_OPTIONS = [
  { color: 'success', label: '审核通过', value: 'approved' },
  { color: 'warning', label: '待审核', value: 'pending' },
  { color: 'default', label: '暂停服务', value: 'suspended' },
  { color: 'error', label: '已撤销', value: 'revoked' },
  { color: 'error', label: '不通过', value: 'rejected' },
];

/** 是/否(单位性质标志位) */
export const BOOL_OPTIONS = [
  { label: '是', value: true },
  { label: '否', value: false },
];

/** 单位性质标志位字段(老 t_org IsInstit/IsGovern/... 业务核心) */
export const NATURE_FIELDS: Array<{ field: keyof BizOrgApi.BizOrg; label: string }> = [
  { field: 'isInstit', label: '检定校准机构' },
  { field: 'isEnterp', label: '制造/销售企业' },
  { field: 'isGovern', label: '政府管理单位' },
  { field: 'isPeoplive', label: '民生计量' },
  { field: 'isGeneral', label: '一般使用单位' },
];

/**
 * 搜索区表单 schema(对应 OrgQuery 的查询字段)
 */
export function useGridFormSchema(): VbenFormSchema[] {
  return [
    {
      component: 'Input',
      fieldName: 'name',
      label: '单位名称',
      componentProps: { allowClear: true, placeholder: '支持模糊查询' },
    },
    {
      component: 'Input',
      fieldName: 'orgCode',
      label: '单位代码',
      componentProps: { allowClear: true, placeholder: '支持模糊查询' },
    },
    {
      component: 'Input',
      fieldName: 'areaCode',
      label: '行政区域',
      componentProps: { allowClear: true, placeholder: '精确,如 150204' },
    },
    {
      component: 'Select',
      fieldName: 'auditStatus',
      label: '单位状态',
      componentProps: {
        allowClear: true,
        options: AUDIT_STATUS_OPTIONS,
      },
    },
  ];
}

/**
 * 表格列配置
 */
export function useColumns(
  onActionClick?: OnActionClickFn<BizOrgApi.BizOrg>,
): VxeTableGridOptions<BizOrgApi.BizOrg>['columns'] {
  return [
    {
      align: 'left',
      field: 'name',
      fixed: 'left',
      minWidth: 240,
      title: '单位名称',
      showOverflow: 'tooltip',
    },
    { field: 'orgCode', title: '单位代码', width: 180 },
    {
      field: 'pidName',
      title: '上级机构',
      width: 160,
      showOverflow: 'tooltip',
      formatter: ({ cellValue }: any) => cellValue || '—',
    },
    { field: 'areaCode', title: '行政区域', width: 100 },
    {
      cellRender: { name: 'CellTag', options: AUDIT_STATUS_OPTIONS },
      field: 'auditStatus',
      title: '单位状态',
      width: 100,
    },
    { field: 'legalRepre', title: '法人代表', width: 110 },
    { field: 'contact', title: '联系人', width: 100 },
    { field: 'contactPhone', title: '联系电话', width: 130 },
    {
      field: 'address',
      title: '联系地址',
      minWidth: 200,
      showOverflow: 'tooltip',
    },
    {
      align: 'right',
      cellRender: {
        attrs: {
          nameField: 'name',
          nameTitle: '机构',
          onClick: onActionClick,
        },
        name: 'CellOperation',
        options: [
          { code: 'detail', text: '详情' },
          {
            code: 'edit',
            authCode: 'biz:org:edit',
            show: (row: BizOrgApi.BizOrg) => row.manageable !== false,
          },
          {
            code: 'delete',
            authCode: 'biz:org:delete',
            show: (row: BizOrgApi.BizOrg) => row.manageable !== false,
          },
        ],
      },
      field: 'operation',
      fixed: 'right',
      headerAlign: 'center',
      showOverflow: false,
      title: '操作',
      width: 180,
    },
  ];
}

/** 分组标题(撑满两列,作为表单内分隔) */
function divider(title: string): VbenFormSchema {
  return {
    component: 'Divider',
    fieldName: `_divider_${title}`,
    label: '',
    formItemClass: 'col-span-2 !mb-0',
    renderComponentContent: () => ({ default: () => title }),
  } as VbenFormSchema;
}

/**
 * 新增/编辑表单 schema(对应 OrgSaveDto)。
 * @param getExcludeId 编辑态返回当前机构 id,实时查重时排除自身;新增态返回 undefined。
 */
export function useSchema(getExcludeId?: () => string | undefined): VbenFormSchema[] {
  return [
    divider('基本信息'),
    {
      component: 'Input',
      fieldName: 'name',
      label: '单位名称',
      formItemClass: 'col-span-2',
      rules: z
        .string()
        .min(2, '单位名称不能少于2个字符')
        .refine(async (v) => {
          const result = await checkOrgUnique('name', v, getExcludeId?.());
          return result.unique;
        }, '单位名称已存在'),
    },
    {
      component: 'Input',
      fieldName: 'orgCode',
      label: '单位代码',
      help: '统一社会信用代码/单位代码',
      rules: z
        .string()
        .optional()
        .refine(async (v) => {
          if (!v) return true;
          const result = await checkOrgUnique('orgCode', v, getExcludeId?.());
          return result.unique;
        }, '统一社会信用代码已存在'),
    },
    {
      component: 'Input',
      fieldName: 'abbr',
      label: '简称',
    },
    {
      component: 'Input',
      fieldName: 'symbol',
      label: '拼音码',
    },
    {
      component: 'ApiSelect',
      fieldName: 'industryType',
      label: '所属行业',
      componentProps: {
        allowClear: true,
        api: () => listDictDataByType('industry_type'),
        labelField: 'dictLabel',
        valueField: 'dictValue',
        class: 'w-full',
      },
    },
    {
      component: 'Input',
      fieldName: 'areaCode',
      label: '行政区域',
      help: '行政区划代码,如 150204',
    },
    {
      component: 'Input',
      fieldName: 'jurisCode',
      label: '管辖区域',
    },
    {
      component: 'Select',
      fieldName: 'auditStatus',
      label: '单位状态',
      componentProps: { allowClear: true, options: AUDIT_STATUS_OPTIONS },
      defaultValue: 'pending',
    },

    divider('单位性质'),
    ...NATURE_FIELDS.map(
      ({ field, label }): VbenFormSchema => ({
        component: 'RadioGroup',
        fieldName: field as string,
        label,
        componentProps: { buttonStyle: 'solid', optionType: 'button', options: BOOL_OPTIONS },
        defaultValue: false,
      }),
    ),

    divider('联系信息'),
    {
      component: 'Input',
      fieldName: 'legalRepre',
      label: '法人代表',
    },
    {
      component: 'Input',
      fieldName: 'contact',
      label: '联系人',
    },
    {
      component: 'Input',
      fieldName: 'contactPhone',
      label: '联系电话',
    },
    {
      component: 'Input',
      fieldName: 'orgEmail',
      label: '单位邮箱',
      rules: z.string().email('邮箱格式不正确').optional().or(z.literal('')),
    },
    {
      component: 'Input',
      fieldName: 'address',
      label: '联系地址',
      formItemClass: 'col-span-2',
    },
    {
      component: 'InputNumber',
      fieldName: 'longitude',
      label: '经度',
      componentProps: { class: 'w-full', precision: 6, controls: false },
    },
    {
      component: 'InputNumber',
      fieldName: 'latitude',
      label: '纬度',
      componentProps: { class: 'w-full', precision: 6, controls: false },
    },

    divider('收费信息(检定机构)'),
    {
      component: 'Input',
      fieldName: 'payeeOrg',
      label: '收款单位',
    },
    {
      component: 'Input',
      fieldName: 'bankName',
      label: '开户银行',
    },
    {
      component: 'Input',
      fieldName: 'bankAccount',
      label: '银行账号',
    },

    divider('其他'),
    {
      component: 'Textarea',
      fieldName: 'introduction',
      label: '单位简介',
      formItemClass: 'col-span-2',
      componentProps: { rows: 3, maxLength: 500, showCount: true },
    },
  ];
}
