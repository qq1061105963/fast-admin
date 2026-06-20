import type { VbenFormSchema } from '#/adapter/form';
import type { OnActionClickFn, VxeTableGridOptions } from '#/adapter/vxe-table';
import type { SystemRoleApi } from '#/api';

/** 数据范围(F1):与后端 sys_role.data_scope 对应 */
export const DATA_SCOPE_OPTIONS = [
  { color: 'default', label: '全部数据', value: 1 },
  { color: 'processing', label: '本机构及下级', value: 2 },
  { color: 'warning', label: '本机构', value: 3 },
  { color: 'cyan', label: '本辖区(行政区划)', value: 4 },
];

export function useFormSchema(): VbenFormSchema[] {
  return [
    {
      component: 'Input',
      fieldName: 'name',
      label: '角色名称',
      rules: 'required',
    },
    {
      component: 'RadioGroup',
      componentProps: {
        buttonStyle: 'solid',
        options: [
          { label: '启用', value: 1 },
          { label: '禁用', value: 0 },
        ],
        optionType: 'button',
      },
      defaultValue: 1,
      fieldName: 'status',
      label: '状态',
    },
    {
      component: 'Select',
      componentProps: { allowClear: false, options: DATA_SCOPE_OPTIONS },
      defaultValue: 1,
      fieldName: 'dataScope',
      label: '数据范围',
      help: '控制该角色用户可见的机构数据范围(全部/本机构及下级/本机构)',
    },
    {
      component: 'Textarea',
      fieldName: 'remark',
      label: '备注',
    },
    {
      component: 'Input',
      fieldName: 'permissions',
      formItemClass: 'items-start',
      label: '设置权限',
      modelPropName: 'modelValue',
    },
  ];
}

export function useGridFormSchema(): VbenFormSchema[] {
  return [
    {
      component: 'Input',
      fieldName: 'name',
      label: '角色名称',
    },
    { component: 'Input', fieldName: 'id', label: 'ID' },
    {
      component: 'Select',
      componentProps: {
        allowClear: true,
        options: [
          { label: '启用', value: 1 },
          { label: '禁用', value: 0 },
        ],
      },
      fieldName: 'status',
      label: '状态',
    },
    {
      component: 'Input',
      fieldName: 'remark',
      label: '备注',
    },
    {
      component: 'RangePicker',
      fieldName: 'createTime',
      label: '创建时间',
    },
  ];
}

export function useColumns<T = SystemRoleApi.SystemRole>(
  onActionClick: OnActionClickFn<T>,
  onStatusChange?: (newStatus: any, row: T) => PromiseLike<boolean | undefined>,
): VxeTableGridOptions['columns'] {
  return [
    {
      field: 'name',
      title: '角色名称',
      width: 200,
    },
    {
      field: 'id',
      title: 'ID',
      width: 280,
    },
    {
      cellRender: {
        attrs: { beforeChange: onStatusChange },
        name: onStatusChange ? 'CellSwitch' : 'CellTag',
      },
      field: 'status',
      title: '状态',
      width: 100,
    },
    {
      cellRender: { name: 'CellTag', options: DATA_SCOPE_OPTIONS },
      field: 'dataScope',
      title: '数据范围',
      width: 130,
    },
    {
      field: 'remark',
      minWidth: 100,
      title: '备注',
    },
    {
      field: 'createTime',
      title: '创建时间',
      width: 200,
    },
    {
      align: 'center',
      cellRender: {
        attrs: {
          nameField: 'name',
          nameTitle: '角色',
          onClick: onActionClick,
        },
        name: 'CellOperation',
        options: [
          {
            code: 'edit', // 默认的编辑按钮
            authCode: 'system:role:edit',
          },
          {
            code: 'delete', // 默认的删除按钮
            authCode: 'system:role:del',
            disabled: (row: SystemRoleApi.SystemRole) => {
              return row.name === '系统管理员';
            },
          },
        ],
      },
      field: 'operation',
      fixed: 'right',
      title: '操作',
      width: 130,
    },
  ];
}
