import type { VbenFormSchema } from '#/adapter/form';
import type { OnActionClickFn, VxeTableGridOptions } from '#/adapter/vxe-table';
import type { BizDeptApi } from '#/api/biz/dept';

import { z } from '#/adapter/form';
import { getDeptList } from '#/api/biz/dept';

export const BOOL_OPTIONS = [
  { label: '是', value: true },
  { label: '否', value: false },
];

export const STATUS_OPTIONS = [
  { color: 'success', label: '启用', value: true },
  { color: 'error', label: '停用', value: false },
];

export const RESPON_OPTIONS = [
  { color: 'processing', label: '是', value: true },
  { color: 'default', label: '否', value: false },
];

/** 搜索表单 */
export function useGridFormSchema(): VbenFormSchema[] {
  return [
    {
      component: 'Input',
      fieldName: 'name',
      label: '部门名称',
      componentProps: { allowClear: true, placeholder: '支持模糊查询' },
    },
    {
      component: 'Select',
      fieldName: 'isResponDept',
      label: '计量主管',
      componentProps: { allowClear: true, options: BOOL_OPTIONS },
    },
  ];
}

/** 表格列 */
export function useColumns(
  onActionClick?: OnActionClickFn<BizDeptApi.BizDept>,
): VxeTableGridOptions<BizDeptApi.BizDept>['columns'] {
  return [
    { field: 'name', title: '部门名称', minWidth: 200, fixed: 'left', showOverflow: 'tooltip' },
    { field: 'contact', title: '联系人', width: 110 },
    { field: 'phone', title: '联系电话', width: 140 },
    { field: 'areaCode', title: '行政区域', width: 110 },
    {
      cellRender: { name: 'CellTag', options: RESPON_OPTIONS },
      field: 'isResponDept',
      title: '计量主管',
      width: 100,
    },
    {
      cellRender: { name: 'CellTag', options: STATUS_OPTIONS },
      field: 'status',
      title: '状态',
      width: 90,
    },
    {
      align: 'right',
      cellRender: {
        attrs: { nameField: 'name', nameTitle: '部门', onClick: onActionClick },
        name: 'CellOperation',
        options: [
          { code: 'edit', authCode: 'biz:dept:edit' },
          { code: 'delete', authCode: 'biz:dept:delete' },
        ],
      },
      field: 'operation',
      fixed: 'right',
      headerAlign: 'center',
      showOverflow: false,
      title: '操作',
      width: 130,
    },
  ];
}

/** 新增/编辑表单 */
export function useSchema(): VbenFormSchema[] {
  return [
    {
      component: 'Input',
      fieldName: 'name',
      label: '部门名称',
      formItemClass: 'col-span-2',
      rules: z.string().min(1, '部门名称必填'),
    },
    {
      component: 'ApiSelect',
      fieldName: 'pid',
      label: '上级部门',
      help: '留空为顶级部门',
      componentProps: {
        allowClear: true,
        api: () => getDeptList(),
        class: 'w-full',
        labelField: 'name',
        valueField: 'id',
      },
    },
    { component: 'Input', fieldName: 'contact', label: '联系人' },
    { component: 'Input', fieldName: 'phone', label: '联系电话' },
    { component: 'Input', fieldName: 'areaCode', label: '行政区域' },
    {
      component: 'RadioGroup',
      fieldName: 'isResponDept',
      label: '计量主管部门',
      componentProps: { buttonStyle: 'solid', optionType: 'button', options: BOOL_OPTIONS },
      defaultValue: false,
    },
    {
      component: 'RadioGroup',
      fieldName: 'status',
      label: '状态',
      componentProps: { buttonStyle: 'solid', optionType: 'button', options: STATUS_OPTIONS },
      defaultValue: true,
    },
  ];
}
