import type { VbenFormSchema } from '#/adapter/form';
import type { VxeTableGridOptions } from '#/adapter/vxe-table';

export function normalizeEvaluationFilters(values: Record<string, any>) {
  return {
    category: values.category?.trim() || undefined,
    occurredFrom: values.occurredAtRange?.[0]?.format('YYYY-MM-DD'),
    occurredTo: values.occurredAtRange?.[1]?.format('YYYY-MM-DD'),
    processName: values.processName?.trim() || undefined,
  };
}

export function formatMinutes(value?: null | number) {
  return value === null || value === undefined ? '-' : Number(value).toFixed(2);
}

export function formatRate(value?: null | number) {
  return value === null || value === undefined ? '-' : `${(Number(value) * 100).toFixed(2)}%`;
}

export function useGridFormSchema(): VbenFormSchema[] {
  return [
    { component: 'Input', fieldName: 'category', label: '零件分类' },
    { component: 'Input', fieldName: 'processName', label: '工序名称' },
    { component: 'RangePicker', fieldName: 'occurredAtRange', label: '发生日期' },
  ];
}

export function useColumns(): VxeTableGridOptions['columns'] {
  return [
    { field: 'occurredAt', title: '发生日期', width: 115 },
    { field: 'taskNo', minWidth: 180, title: '任务编号' },
    { field: 'partNo', minWidth: 130, title: '零件号' },
    { field: 'partName', minWidth: 130, title: '零件名称' },
    { field: 'category', minWidth: 110, title: '零件分类' },
    { field: 'seqNo', title: '序号', width: 70 },
    { field: 'processName', minWidth: 130, title: '工序名称' },
    { field: 'completedQuantity', title: '完成数量', width: 100 },
    {
      field: 'predictedRunMinutesPerPiece',
      formatter: ({ cellValue }) => formatMinutes(cellValue),
      title: '预测运行分钟/件',
      width: 145,
    },
    {
      field: 'predictedRunTotalMinutes',
      formatter: ({ cellValue }) => formatMinutes(cellValue),
      title: '预测运行总分钟',
      width: 140,
    },
    {
      field: 'actualRunTotalMinutes',
      formatter: ({ cellValue }) => formatMinutes(cellValue),
      title: '实际运行总分钟',
      width: 140,
    },
    {
      field: 'runErrorRate',
      formatter: ({ cellValue }) => formatRate(cellValue),
      title: '运行误差率',
      width: 110,
    },
    {
      field: 'predictedSetupMinutes',
      formatter: ({ cellValue }) => formatMinutes(cellValue),
      title: '预测准结分钟',
      width: 130,
    },
    {
      field: 'actualSetupMinutes',
      formatter: ({ cellValue }) => formatMinutes(cellValue),
      title: '实际准结分钟',
      width: 130,
    },
    {
      field: 'setupErrorRate',
      formatter: ({ cellValue }) => formatRate(cellValue),
      title: '准结误差率',
      width: 110,
    },
    { field: 'operatorId', minWidth: 110, title: '回填人' },
    { field: 'remark', minWidth: 180, title: '备注' },
  ];
}
