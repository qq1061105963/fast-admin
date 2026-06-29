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

// ===== 委托新增表单选项(复刻老 delegate_list.jsp 魔数值;列表/详情/新建共用)=====
/** 委托单类型 */
export const ORDER_TYPE_OPTIONS = [
  { label: '逾期未检', value: '1' },
  { label: '即将到期', value: '2' },
];
/** 送检类型 */
export const CHECK_TYPE_OPTIONS = [
  { label: '检定', value: '1' },
  { label: '校准', value: '2' },
  { label: '检测', value: '3' },
];
/** 送检方式 */
export const INSPE_LOCATION_OPTIONS = [
  { label: '自送检', value: '1' },
  { label: '邮寄送检', value: '2' },
  { label: '到现场检', value: '3' },
];
/** 是/否 */
export const YESNO_OPTIONS = [
  { label: '否', value: '1' },
  { label: '是', value: '2' },
];
/** 提取方式(证书/器具) */
export const EXT_WAY_OPTIONS = [
  { label: '自提', value: '1' },
  { label: '邮寄', value: '2' },
];
/** 付款方式 */
export const PAYMENT_WAY_OPTIONS = [
  { label: '现金', value: '1' },
  { label: '银行转账', value: '2' },
];

/** 选项值 → 中文(列表/详情翻译用) */
export function optLabel(
  options: Array<{ label: string; value: string }>,
  value?: string,
): string {
  if (value === null || value === undefined || value === '') return '-';
  return options.find((o) => o.value === value)?.label ?? value;
}

/**
 * 检定机构侧角色名(委托 B6:受理/收货/派岗/完检/退回 仅这些角色可操作)。
 * 含超级用户/系统管理员以便管理与演示账号测试。
 */
export const INSTIT_ROLES = [
  '检定单位管理员',
  '强检审核员',
  '检定业务受理员',
  '检定机构体验员',
  '测试检定角色',
  '科室主任',
  '超级用户',
  '系统管理员',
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

/** 送检方式翻译列(共用) */
const inspeLocationCol = {
  field: 'inspeLocation',
  title: '送检方式',
  width: 100,
  formatter: ({ cellValue }: any) => optLabel(INSPE_LOCATION_OPTIONS, cellValue),
};

/**
 * 表格列(按状态分组只显示本业务环节有数据的字段)。
 * new=新委托单:送检方式/创建时间 + 详情/发送/删除;
 * processing=受理中:送检方式/送检日期/受理时间 + 详情;
 * finished=已完成:送检方式/受理时间/完成时间 + 详情;
 * returned=已退回:退回原因/创建时间 + 详情。
 */
export function useColumns(
  statusGroup: string,
  onActionClick?: OnActionClickFn<BizDelegateApi.BizDelegate>,
): VxeTableGridOptions<BizDelegateApi.BizDelegate>['columns'] {
  const head: any[] = [
    { field: 'orderNo', title: '委托单号', width: 200, fixed: 'left' },
    { field: 'veriOrgName', title: '检定机构', width: 180, showOverflow: 'tooltip' },
    {
      cellRender: { name: 'CellTag', options: ORDER_STATUS_OPTIONS },
      field: 'orderStatus', title: '状态', width: 110,
    },
  ];
  const mid: Record<string, any[]> = {
    new: [
      inspeLocationCol,
      { field: 'createdAt', title: '创建时间', width: 165 },
    ],
    processing: [
      inspeLocationCol,
      { field: 'inspeDate', title: '送检日期', width: 165 },
      { field: 'acceptTime', title: '受理时间', width: 165 },
    ],
    finished: [
      inspeLocationCol,
      { field: 'acceptTime', title: '受理时间', width: 165 },
      { field: 'cpltTime', title: '完成时间', width: 165 },
    ],
    returned: [
      { field: 'refuseReason', title: '退回原因', minWidth: 160, showOverflow: 'tooltip' },
      { field: 'createdAt', title: '创建时间', width: 165 },
    ],
  };
  const ops =
    statusGroup === 'new'
      ? [
          { code: 'detail', text: '详情' },
          { code: 'send', text: '发送' },
          { code: 'delete', authCode: 'biz:delegate:delete' },
        ]
      : [{ code: 'detail', text: '详情' }];
  return [
    ...head,
    ...(mid[statusGroup] ?? [inspeLocationCol]),
    {
      align: 'right',
      cellRender: {
        attrs: { nameField: 'orderNo', nameTitle: '委托单', onClick: onActionClick },
        name: 'CellOperation',
        options: ops,
      },
      field: 'operation', fixed: 'right', headerAlign: 'center',
      showOverflow: false, title: '操作', width: statusGroup === 'new' ? 180 : 90,
    },
  ];
}
