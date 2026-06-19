import type { VbenFormSchema } from '#/adapter/form';
import type { OnActionClickFn, VxeTableGridOptions } from '#/adapter/vxe-table';
import type { BizCertApi } from '#/api/biz/cert';

/** 搜索表单 */
export function useGridFormSchema(): VbenFormSchema[] {
  return [
    { component: 'Input', fieldName: 'fileName', label: '文件名',
      componentProps: { allowClear: true, placeholder: '模糊查询' } },
    { component: 'Input', fieldName: 'meterId', label: '器具ID',
      componentProps: { allowClear: true, placeholder: '精确(器具KSUID)' } },
  ];
}

/** 表格列 */
export function useColumns(
  onActionClick?: OnActionClickFn<BizCertApi.BizCert>,
): VxeTableGridOptions<BizCertApi.BizCert>['columns'] {
  return [
    { field: 'fileName', title: '证书文件名', minWidth: 260, showOverflow: 'tooltip', fixed: 'left' },
    { field: 'certificateUrl', title: '文件路径(待E1搬运)', minWidth: 300, showOverflow: 'tooltip' },
    { field: 'meterId', title: '器具ID', width: 230, showOverflow: 'tooltip' },
    { field: 'createdAt', title: '创建时间', width: 160 },
    {
      align: 'right',
      cellRender: {
        attrs: { nameField: 'fileName', nameTitle: '证书', onClick: onActionClick },
        name: 'CellOperation',
        options: [
          { code: 'download', text: '下载' },
          { code: 'delete', authCode: 'biz:cert:delete' },
        ],
      },
      field: 'operation', fixed: 'right', headerAlign: 'center',
      showOverflow: false, title: '操作', width: 140,
    },
  ];
}
