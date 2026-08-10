import type { LocationQueryRaw } from 'vue-router';

import type { VbenFormSchema } from '#/adapter/form';
import type { OnActionClickFn, VxeTableGridOptions } from '#/adapter/vxe-table';
import type { EstimationQuoteApi } from '#/api/estimation/quote';

export const QUOTE_DETAIL_QUERY_KEY = 'taskId';

export function getQuoteDetailTaskId(value: unknown) {
  const firstValue = Array.isArray(value) ? value[0] : value;
  return typeof firstValue === 'string' && firstValue.trim() ? firstValue : undefined;
}

export function withQuoteDetailTaskId(
  { [QUOTE_DETAIL_QUERY_KEY]: _currentTaskId, ...query }: LocationQueryRaw,
  taskId?: string,
) {
  return taskId ? { ...query, [QUOTE_DETAIL_QUERY_KEY]: taskId } : query;
}

export function shouldResumeAnalysisPolling(status?: string) {
  return status === 'ANALYZING';
}

export function createDefaultReviewInput() {
  return { approved: true, comment: '' };
}

export const analysisStatusText: Record<string, string> = {
  ANALYZED: '已分析',
  ANALYZING: '分析中',
  DRAFT: '草稿',
  FAILED: '分析失败',
  NEED_CONFIRM: '待补录',
  UPLOADED: '已上传',
};

export const reviewStatusText: Record<string, string> = {
  APPROVED: '已审核',
  DRAFT: '草稿',
  FINALIZED: '已定稿',
  PENDING_REVIEW: '待审核',
  REJECTED: '已驳回',
  VOIDED: '已作废',
};

export function formatSchemeSource(scheme: EstimationQuoteApi.Scheme) {
  if (!scheme.sourcePartNo?.trim()) {
    return '无历史来源（待人工确认）';
  }
  const revision = scheme.sourceDrawingRevision?.trim() || '版次未记录';
  const sourceNo = scheme.sourceNo?.trim();
  return sourceNo
    ? `${scheme.sourcePartNo} / ${revision} / 来源 ${sourceNo}`
    : `${scheme.sourcePartNo} / ${revision}`;
}

export const reviewActionText: Record<string, string> = {
  ANALYSIS_CANCEL: '取消图纸分析',
  ANALYSIS_FAILED: '图纸分析失败',
  ANALYSIS_RECOVERED: '重启终止遗留分析',
  ANALYSIS_START: '发起图纸分析',
  ANALYSIS_SUCCESS: '图纸分析完成',
  APPROVE: '审核通过',
  ARCHIVE_HISTORY: '沉淀历史样本',
  CALCULATE: '计算报价',
  CANDIDATE_SELECT: '选择相似候选',
  COSTS_UPDATE: '修改方案费用',
  DRAWING_ATTACH: '关联图纸',
  DRAWING_REPLACE: '替换图纸',
  EXPORT: '导出正式报价',
  FEATURE_CONFIRM: '人工确认识别字段',
  FINALIZE: '正式定稿',
  HISTORY_SELECT: '人工指定历史零件',
  PARAMETERS_UPDATE: '修改测算参数',
  PROCESS_CONFIRM: '工艺确认',
  REJECT: '审核驳回',
  SCHEME_SELECT: '选择报价方案',
  STEPS_UPDATE: '修改工序',
  SUBMIT: '提交审核',
  TIME_FEEDBACK: '实际工时回填',
  SUPERSEDED: '被新版本取代',
  VERSION_COPY: '复制新版本',
  VERSION_CREATE: '创建报价版本',
  VOID: '作废报价',
  WITHDRAW: '撤回审核',
};

export type SchemeStepChangedField =
  | 'adjustmentCoefficient'
  | 'changeRuleCode'
  | 'difficultyCoefficient'
  | 'equipmentCode'
  | 'machineClass'
  | 'materialCoefficient'
  | 'processName'
  | 'runMinutes'
  | 'setupMinutes';

export type SchemeStepDifferenceStatus = 'ADDED' | 'ADJUSTED' | 'REMOVED' | 'UNCHANGED';

export interface SchemeStepDifference {
  changedFields: SchemeStepChangedField[];
  differenceStep?: EstimationQuoteApi.Step;
  historyStep?: EstimationQuoteApi.Step;
  status: SchemeStepDifferenceStatus;
}

export function createDefaultQuoteStep(seqNo: number): EstimationQuoteApi.Step {
  return {
    adjustmentCoefficient: 1,
    amount: 0,
    changeReason: '',
    changeRuleCode: '',
    difficultyCoefficient: 1,
    equipmentCode: '',
    machineClass: '',
    materialCoefficient: 1,
    processName: '',
    runCost: 0,
    runMinutes: 0,
    seqNo,
    setupCost: 0,
    setupMinutes: 0,
  };
}

function normalizedStepText(value?: string) {
  return value?.trim() ?? '';
}

function findMatchingStepIndex(
  historyStep: EstimationQuoteApi.Step,
  differenceSteps: EstimationQuoteApi.Step[],
) {
  const sourceRefId = normalizedStepText(historyStep.sourceRefId);
  if (sourceRefId) {
    return differenceSteps.findIndex(
      (item) => normalizedStepText(item.sourceRefId) === sourceRefId,
    );
  }

  const processId = normalizedStepText(historyStep.processId);
  if (processId) {
    return differenceSteps.findIndex((item) => normalizedStepText(item.processId) === processId);
  }

  const processName = normalizedStepText(historyStep.processName);
  return differenceSteps.findIndex((item) => normalizedStepText(item.processName) === processName);
}

function changedStepFields(
  historyStep: EstimationQuoteApi.Step,
  differenceStep: EstimationQuoteApi.Step,
) {
  const changedFields: SchemeStepChangedField[] = [];
  if (
    normalizedStepText(historyStep.processName) !== normalizedStepText(differenceStep.processName)
  ) {
    changedFields.push('processName');
  }
  if (
    normalizedStepText(historyStep.equipmentCode) !==
    normalizedStepText(differenceStep.equipmentCode)
  ) {
    changedFields.push('equipmentCode');
  }
  if (
    normalizedStepText(historyStep.machineClass) !== normalizedStepText(differenceStep.machineClass)
  ) {
    changedFields.push('machineClass');
  }
  if (Number(historyStep.runMinutes ?? 0) !== Number(differenceStep.runMinutes ?? 0)) {
    changedFields.push('runMinutes');
  }
  if (Number(historyStep.setupMinutes ?? 0) !== Number(differenceStep.setupMinutes ?? 0)) {
    changedFields.push('setupMinutes');
  }
  if (
    Number(historyStep.materialCoefficient ?? 1) !== Number(differenceStep.materialCoefficient ?? 1)
  ) {
    changedFields.push('materialCoefficient');
  }
  if (
    Number(historyStep.difficultyCoefficient ?? 1) !==
    Number(differenceStep.difficultyCoefficient ?? 1)
  ) {
    changedFields.push('difficultyCoefficient');
  }
  if (
    Number(historyStep.adjustmentCoefficient ?? 1) !==
    Number(differenceStep.adjustmentCoefficient ?? 1)
  ) {
    changedFields.push('adjustmentCoefficient');
  }
  if (
    normalizedStepText(historyStep.changeRuleCode) !==
    normalizedStepText(differenceStep.changeRuleCode)
  ) {
    changedFields.push('changeRuleCode');
  }
  return changedFields;
}

export function compareSchemeSteps(
  historySteps: EstimationQuoteApi.Step[],
  differenceSteps: EstimationQuoteApi.Step[],
): SchemeStepDifference[] {
  const unmatchedDifferenceSteps = [...differenceSteps];
  const differences = historySteps.map<SchemeStepDifference>((historyStep) => {
    const matchIndex = findMatchingStepIndex(historyStep, unmatchedDifferenceSteps);
    if (matchIndex < 0) {
      return { changedFields: [], historyStep, status: 'REMOVED' };
    }

    const differenceStep = unmatchedDifferenceSteps.splice(matchIndex, 1)[0];
    if (!differenceStep) {
      return { changedFields: [], historyStep, status: 'REMOVED' };
    }
    const changedFields = changedStepFields(historyStep, differenceStep);
    return {
      changedFields,
      differenceStep,
      historyStep,
      status: changedFields.length > 0 ? 'ADJUSTED' : 'UNCHANGED',
    };
  });

  return [
    ...differences,
    ...unmatchedDifferenceSteps.map((differenceStep) => ({
      changedFields: [],
      differenceStep,
      status: 'ADDED' as const,
    })),
  ];
}

export function hasCurrentFeatureConfirmation(
  logs: EstimationQuoteApi.ReviewLog[],
  analysisGeneration?: number,
) {
  return logs.some(
    (item) => item.action === 'FEATURE_CONFIRM' && item.analysisGeneration === analysisGeneration,
  );
}

export function formatFeatureMeta(
  manuallyConfirmed: boolean,
  source?: string,
  confidence?: null | number,
) {
  if (manuallyConfirmed) return '来源：人工确认';
  if (source === 'OCR') return '来源：本地OCR初步识别 · 置信度未校准 · 需人工确认';
  if (source !== 'PDF_TEXT') return '来源：未识别';
  return `来源：PDF文本 · 置信度 ${((confidence ?? 0) * 100).toFixed(0)}%`;
}

export function getOcrRuntimePresentation(
  loading: boolean,
  loadFailed: boolean,
  status?: EstimationQuoteApi.OcrRuntimeStatus['status'],
) {
  if (loading) return { color: 'processing', retryable: false, text: '获取中' };
  if (loadFailed) return { color: 'error', retryable: true, text: '获取失败' };
  if (status === 'READY') return { color: 'success', retryable: false, text: '可用' };
  if (status === 'NOT_READY') return { color: 'warning', retryable: false, text: '未就绪' };
  if (status === 'DISABLED') return { color: 'default', retryable: false, text: '未启用' };
  return { color: 'default', retryable: false, text: '未知' };
}

function hasValue(value: unknown) {
  return value !== null && value !== undefined;
}

export function hasTimeFeedbackEntry(item: EstimationQuoteApi.TimeFeedbackItem) {
  return (
    hasValue(item.completedQuantity) ||
    hasValue(item.actualRunTotalMinutes) ||
    hasValue(item.actualSetupMinutes) ||
    !!item.occurredAt ||
    !!item.remark?.trim()
  );
}

export function isTimeFeedbackComplete(item: EstimationQuoteApi.TimeFeedbackItem) {
  return (
    hasValue(item.completedQuantity) &&
    Number(item.completedQuantity) > 0 &&
    hasValue(item.actualRunTotalMinutes) &&
    hasValue(item.actualSetupMinutes)
  );
}

function isEditableReviewStatus(reviewStatus?: string) {
  return !!reviewStatus && ['DRAFT', 'REJECTED'].includes(reviewStatus);
}

type ProcessConfirmationTask = Pick<
  EstimationQuoteApi.Task,
  | 'analysisStatus'
  | 'processConfirmedAt'
  | 'processConfirmedBy'
  | 'processConfirmedSchemeId'
  | 'reviewStatus'
  | 'selectedSchemeId'
>;

export function isCurrentProcessConfirmed(task?: ProcessConfirmationTask) {
  return !!(
    task?.selectedSchemeId &&
    task.processConfirmedSchemeId === task.selectedSchemeId &&
    task.processConfirmedBy?.trim() &&
    task.processConfirmedAt
  );
}

export function getProcessConfirmationPresentation(task?: ProcessConfirmationTask) {
  if (isCurrentProcessConfirmed(task)) {
    return { color: 'success', text: '工艺已确认' };
  }
  if (task?.selectedSchemeId) {
    return { color: 'warning', text: '工艺待确认' };
  }
  return { color: 'default', text: '未选择工艺方案' };
}

export function isProcessConfirmationAllowed(
  task: ProcessConfirmationTask | undefined,
  hasConfirmAccess: boolean,
) {
  return (
    hasConfirmAccess &&
    !!task?.selectedSchemeId &&
    task.analysisStatus === 'ANALYZED' &&
    isEditableReviewStatus(task.reviewStatus) &&
    !isCurrentProcessConfirmed(task)
  );
}

export function isQuoteModificationAllowed(
  reviewStatus: string | undefined,
  hasEditAccess: boolean,
  analysisStatus?: string,
) {
  return hasEditAccess && analysisStatus !== 'ANALYZING' && isEditableReviewStatus(reviewStatus);
}

export function isFeatureConfirmationAllowed(
  reviewStatus: string | undefined,
  hasEditAccess: boolean,
  analysisStatus?: string,
) {
  return (
    hasEditAccess &&
    isEditableReviewStatus(reviewStatus) &&
    !!analysisStatus &&
    ['ANALYZED', 'NEED_CONFIRM'].includes(analysisStatus)
  );
}

export function isAnalyzedQuoteModificationAllowed(
  reviewStatus: string | undefined,
  hasEditAccess: boolean,
  analysisStatus?: string,
) {
  return hasEditAccess && isEditableReviewStatus(reviewStatus) && analysisStatus === 'ANALYZED';
}

const schemeTypeText: Record<string, string> = {
  DIFFERENCE: '差异修正',
  HISTORY_REUSE: '历史复用',
};

export function useQuoteStepColumns(): VxeTableGridOptions<EstimationQuoteApi.Step>['columns'] {
  const slotColumn = (field: string, title: string, width: number) => ({
    field,
    slots: { default: field },
    title,
    width,
  });

  return [
    { field: 'seqNo', title: '#', width: 46 },
    slotColumn('processName', '工序', 150),
    slotColumn('equipmentCode', '设备编码', 120),
    slotColumn('machineClass', '设备分类', 110),
    slotColumn('runMinutes', '运行分钟/件', 125),
    slotColumn('setupMinutes', '准结分钟/批', 125),
    slotColumn('materialCoefficient', '材料系数', 105),
    slotColumn('difficultyCoefficient', '难度系数', 105),
    slotColumn('adjustmentCoefficient', '人工调整系数', 125),
    slotColumn('changeRuleCode', '变更规则编号', 145),
    slotColumn('runRate', '运行费率/小时', 125),
    slotColumn('setupRate', '准结费率/小时', 125),
    slotColumn('runCost', '运行费用/批', 115),
    slotColumn('setupCost', '准结费用/批', 115),
    slotColumn('rateVersion', '费率版本', 110),
    slotColumn('sourceType', '来源', 110),
    slotColumn('confidence', '置信度', 90),
    slotColumn('amount', '金额', 100),
    slotColumn('changeReason', '调整原因', 160),
    {
      field: 'operation',
      fixed: 'right',
      slots: { default: 'operation' },
      title: '操作',
      width: 70,
    },
  ];
}

export function useGridFormSchema(): VbenFormSchema[] {
  return [
    { component: 'Input', fieldName: 'taskNo', label: '任务编号' },
    { component: 'Input', fieldName: 'partNo', label: '零件号' },
    { component: 'Input', fieldName: 'partName', label: '零件名称' },
    { component: 'Input', fieldName: 'customerOrProject', label: '客户/项目' },
    { component: 'Input', fieldName: 'createdBy', label: '创建人' },
    { component: 'RangePicker', fieldName: 'createdAtRange', label: '创建时间' },
    {
      component: 'Select',
      componentProps: {
        allowClear: true,
        options: [
          { label: '仅加工费', value: 'PROCESSING_ONLY' },
          { label: '加工费+材料费', value: 'PROCESSING_WITH_MATERIAL' },
        ],
      },
      fieldName: 'quoteType',
      label: '报价类型',
    },
    {
      component: 'Select',
      componentProps: {
        allowClear: true,
        options: Object.entries(analysisStatusText).map(([value, label]) => ({ label, value })),
      },
      fieldName: 'analysisStatus',
      label: '分析状态',
    },
    {
      component: 'Select',
      componentProps: {
        allowClear: true,
        options: Object.entries(reviewStatusText).map(([value, label]) => ({ label, value })),
      },
      fieldName: 'reviewStatus',
      label: '审核状态',
    },
  ];
}

export function useColumns(
  onActionClick: OnActionClickFn<EstimationQuoteApi.Task>,
): VxeTableGridOptions['columns'] {
  return [
    { field: 'taskNo', minWidth: 180, title: '任务编号' },
    { field: 'partNo', minWidth: 140, title: '零件号' },
    { field: 'drawingRevision', minWidth: 100, title: '图纸版次' },
    { field: 'partName', minWidth: 140, title: '零件名称' },
    { field: 'materialName', minWidth: 120, title: '材料' },
    { field: 'quantity', title: '数量', width: 80 },
    {
      field: 'analysisStatus',
      formatter: ({ cellValue }) => analysisStatusText[cellValue] ?? cellValue,
      title: '分析状态',
      width: 110,
    },
    {
      field: 'reviewStatus',
      formatter: ({ cellValue }) => reviewStatusText[cellValue] ?? cellValue,
      title: '审核状态',
      width: 110,
    },
    {
      field: 'selectedSchemeType',
      formatter: ({ cellValue }) => schemeTypeText[cellValue] ?? '-',
      title: '建议方案',
      width: 110,
    },
    {
      field: 'analysisConfidence',
      formatter: ({ cellValue }) =>
        cellValue === null || cellValue === undefined
          ? '-'
          : `${(Number(cellValue) * 100).toFixed(0)}%`,
      title: '置信度',
      width: 90,
    },
    {
      field: 'finalUnitAmount',
      formatter: ({ cellValue }) =>
        cellValue === null || cellValue === undefined ? '-' : `¥${Number(cellValue).toFixed(2)}`,
      title: '未税单价',
      width: 120,
    },
    {
      field: 'finalAmount',
      formatter: ({ cellValue }) =>
        cellValue === null || cellValue === undefined ? '-' : `¥${Number(cellValue).toFixed(2)}`,
      title: '未税总价',
      width: 120,
    },
    { field: 'createdAt', minWidth: 165, title: '创建时间' },
    { field: 'createdBy', minWidth: 110, title: '创建人' },
    { field: 'updatedAt', minWidth: 165, title: '更新时间' },
    {
      align: 'center',
      cellRender: {
        attrs: { nameField: 'taskNo', onClick: onActionClick },
        name: 'CellOperation',
        options: [
          { authCode: 'estimation:quote:list', code: 'view', text: '查看' },
          {
            authCode: 'estimation:quote:analyze',
            code: 'analyze',
            show: (row: EstimationQuoteApi.Task) =>
              ['FAILED', 'NEED_CONFIRM', 'UPLOADED'].includes(row.analysisStatus),
            text: '分析',
          },
          {
            authCode: 'estimation:quote:add',
            code: 'copy',
            show: (row: EstimationQuoteApi.Task) => row.reviewStatus === 'FINALIZED',
            text: '复制',
          },
          {
            authCode: 'estimation:quote:edit',
            code: 'submit',
            show: (row: EstimationQuoteApi.Task) =>
              ['DRAFT', 'REJECTED'].includes(row.reviewStatus) &&
              row.analysisStatus === 'ANALYZED' &&
              isCurrentProcessConfirmed(row),
            text: '提交审核',
          },
          {
            authCode: 'estimation:quote:finalize',
            code: 'finalize',
            show: (row: EstimationQuoteApi.Task) => row.reviewStatus === 'APPROVED',
            text: '定稿',
          },
          {
            authCode: 'estimation:quote:export',
            code: 'export',
            show: (row: EstimationQuoteApi.Task) => row.reviewStatus === 'FINALIZED',
            text: '导出',
          },
          {
            authCode: 'estimation:quote:void',
            code: 'void',
            danger: true,
            show: (row: EstimationQuoteApi.Task) => row.reviewStatus === 'FINALIZED',
            text: '作废',
          },
          {
            authCode: 'estimation:quote:edit',
            code: 'delete',
            danger: true,
            show: (row: EstimationQuoteApi.Task) =>
              row.reviewStatus === 'DRAFT' && row.analysisStatus !== 'ANALYZING',
            text: '删除',
          },
        ],
      },
      field: 'operation',
      fixed: 'right',
      title: '操作',
      width: 360,
    },
  ];
}
