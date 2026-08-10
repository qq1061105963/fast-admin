import type { EstimationQuoteApi } from '#/api/estimation/quote';

import { describe, expect, it, vi } from 'vitest';

import {
  compareSchemeSteps,
  createDefaultQuoteStep,
  createDefaultReviewInput,
  formatFeatureMeta,
  formatSchemeSource,
  getOcrRuntimePresentation,
  getProcessConfirmationPresentation,
  getQuoteDetailTaskId,
  hasCurrentFeatureConfirmation,
  hasTimeFeedbackEntry,
  isAnalyzedQuoteModificationAllowed,
  isCurrentProcessConfirmed,
  isFeatureConfirmationAllowed,
  isProcessConfirmationAllowed,
  isQuoteModificationAllowed,
  isTimeFeedbackComplete,
  reviewActionText,
  shouldResumeAnalysisPolling,
  useColumns,
  useGridFormSchema,
  useQuoteStepColumns,
  withQuoteDetailTaskId,
} from './data';

function quoteStep(overrides: Partial<EstimationQuoteApi.Step> = {}): EstimationQuoteApi.Step {
  return {
    adjustmentCoefficient: 1,
    amount: 0,
    difficultyCoefficient: 1,
    materialCoefficient: 1,
    processName: '车削',
    runCost: 0,
    runMinutes: 10,
    seqNo: 1,
    setupCost: 0,
    setupMinutes: 5,
    ...overrides,
  };
}

function operationOptions() {
  const column = useColumns(vi.fn())?.find((item) => item.field === 'operation') as any;
  return column.cellRender.options as Array<{
    authCode: string;
    code: string;
    show?: (row: Record<string, any>) => boolean;
  }>;
}

describe('scheme source presentation', () => {
  it('shows the real history part, drawing revision and source number', () => {
    expect(
      formatSchemeSource({
        sourceDrawingRevision: ' B ',
        sourceNo: ' HISTORY-001 ',
        sourcePartNo: 'PART-001',
      } as EstimationQuoteApi.Scheme),
    ).toBe('PART-001 / B / 来源 HISTORY-001');
  });

  it('does not invent a source when the scheme has none', () => {
    expect(formatSchemeSource({} as EstimationQuoteApi.Scheme)).toBe('无历史来源（待人工确认）');
  });
});

describe('quote step grid', () => {
  it('keeps every editable and calculated step field in VXE Grid slots', () => {
    const columns = useQuoteStepColumns() ?? [];
    const fields = columns.map((item) => item.field);

    expect(fields).toEqual([
      'seqNo',
      'processName',
      'equipmentCode',
      'machineClass',
      'runMinutes',
      'setupMinutes',
      'materialCoefficient',
      'difficultyCoefficient',
      'adjustmentCoefficient',
      'changeRuleCode',
      'runRate',
      'setupRate',
      'runCost',
      'setupCost',
      'rateVersion',
      'sourceType',
      'confidence',
      'amount',
      'changeReason',
      'operation',
    ]);
    expect(columns.slice(1).every((item) => item.slots?.default === item.field)).toBe(true);
    expect(columns.at(-1)).toEqual(expect.objectContaining({ fixed: 'right' }));
  });
});

describe('quote list actions', () => {
  it('keeps every required quote filter and result column in the reused grid', () => {
    const fields = useGridFormSchema().map((item) => item.fieldName);
    expect(fields).toEqual(
      expect.arrayContaining([
        'analysisStatus',
        'createdAtRange',
        'createdBy',
        'customerOrProject',
        'partName',
        'partNo',
        'quoteType',
        'reviewStatus',
        'taskNo',
      ]),
    );

    const columns = useColumns(vi.fn())?.map((item) => item.field);
    expect(columns).toEqual(
      expect.arrayContaining([
        'analysisConfidence',
        'analysisStatus',
        'createdAt',
        'createdBy',
        'finalAmount',
        'finalUnitAmount',
        'materialName',
        'partName',
        'partNo',
        'quantity',
        'reviewStatus',
        'selectedSchemeType',
        'taskNo',
        'updatedAt',
      ]),
    );
  });

  it.each([
    ['submit', 'estimation:quote:edit'],
    ['finalize', 'estimation:quote:finalize'],
    ['void', 'estimation:quote:void'],
  ])('exposes %s with the expected permission', (code, authCode) => {
    expect(operationOptions()).toEqual(
      expect.arrayContaining([expect.objectContaining({ authCode, code })]),
    );
  });

  it('only shows submit for an analyzed editable quote with a selected scheme', () => {
    const submit = operationOptions().find((item) => item.code === 'submit');
    const row = {
      analysisStatus: 'ANALYZED',
      processConfirmedAt: '2026-07-29T10:00:00',
      processConfirmedBy: 'process-1',
      processConfirmedSchemeId: 'scheme-1',
      reviewStatus: 'DRAFT',
      selectedSchemeId: 'scheme-1',
    };

    expect(submit?.show?.(row)).toBe(true);
    expect(submit?.show?.({ ...row, analysisStatus: 'NEED_CONFIRM' })).toBe(false);
    expect(submit?.show?.({ ...row, selectedSchemeId: undefined })).toBe(false);
    expect(submit?.show?.({ ...row, processConfirmedSchemeId: undefined })).toBe(false);
  });

  it('keeps quote editing disabled without the edit permission', () => {
    expect(isQuoteModificationAllowed('DRAFT', false)).toBe(false);
    expect(isQuoteModificationAllowed('REJECTED', true)).toBe(true);
    expect(isQuoteModificationAllowed('FINALIZED', true)).toBe(false);
    expect(isQuoteModificationAllowed('DRAFT', true, 'ANALYZING')).toBe(false);
  });

  it('only enables feature confirmation after analysis produced editable fields', () => {
    expect(isFeatureConfirmationAllowed('DRAFT', true, 'NEED_CONFIRM')).toBe(true);
    expect(isFeatureConfirmationAllowed('REJECTED', true, 'ANALYZED')).toBe(true);
    expect(isFeatureConfirmationAllowed('DRAFT', true, 'UPLOADED')).toBe(false);
    expect(isFeatureConfirmationAllowed('DRAFT', true, 'FAILED')).toBe(false);
    expect(isFeatureConfirmationAllowed('PENDING_REVIEW', true, 'ANALYZED')).toBe(false);
    expect(isFeatureConfirmationAllowed('DRAFT', false, 'ANALYZED')).toBe(false);
  });

  it('only enables candidate and scheme changes for an analyzed editable quote', () => {
    expect(isAnalyzedQuoteModificationAllowed('DRAFT', true, 'ANALYZED')).toBe(true);
    expect(isAnalyzedQuoteModificationAllowed('REJECTED', true, 'ANALYZED')).toBe(true);
    expect(isAnalyzedQuoteModificationAllowed('DRAFT', true, 'NEED_CONFIRM')).toBe(false);
    expect(isAnalyzedQuoteModificationAllowed('DRAFT', true, 'FAILED')).toBe(false);
    expect(isAnalyzedQuoteModificationAllowed('FINALIZED', true, 'ANALYZED')).toBe(false);
    expect(isAnalyzedQuoteModificationAllowed('DRAFT', false, 'ANALYZED')).toBe(false);
  });
});

describe('process confirmation gate', () => {
  const unconfirmedTask = {
    analysisStatus: 'ANALYZED',
    reviewStatus: 'DRAFT',
    selectedSchemeId: 'scheme-1',
  } as const;
  const confirmedTask = {
    ...unconfirmedTask,
    processConfirmedAt: '2026-07-29T10:00:00',
    processConfirmedBy: 'process-1',
    processConfirmedSchemeId: 'scheme-1',
  } as const;

  it('only accepts a complete confirmation for the currently selected scheme', () => {
    expect(isCurrentProcessConfirmed(confirmedTask)).toBe(true);
    expect(
      isCurrentProcessConfirmed({ ...confirmedTask, processConfirmedSchemeId: 'scheme-2' }),
    ).toBe(false);
    expect(isCurrentProcessConfirmed({ ...confirmedTask, processConfirmedBy: '' })).toBe(false);
    expect(isCurrentProcessConfirmed({ ...confirmedTask, processConfirmedAt: undefined })).toBe(
      false,
    );
  });

  it('presents unselected, pending and confirmed states distinctly', () => {
    expect(
      getProcessConfirmationPresentation({ ...unconfirmedTask, selectedSchemeId: undefined }),
    ).toEqual({ color: 'default', text: '未选择工艺方案' });
    expect(getProcessConfirmationPresentation(unconfirmedTask)).toEqual({
      color: 'warning',
      text: '工艺待确认',
    });
    expect(getProcessConfirmationPresentation(confirmedTask)).toEqual({
      color: 'success',
      text: '工艺已确认',
    });
  });

  it('requires the dedicated permission and an editable analyzed task before confirming', () => {
    expect(isProcessConfirmationAllowed(unconfirmedTask, true)).toBe(true);
    expect(isProcessConfirmationAllowed(unconfirmedTask, false)).toBe(false);
    expect(
      isProcessConfirmationAllowed({ ...unconfirmedTask, analysisStatus: 'ANALYZING' }, true),
    ).toBe(false);
    expect(
      isProcessConfirmationAllowed({ ...unconfirmedTask, reviewStatus: 'PENDING_REVIEW' }, true),
    ).toBe(false);
    expect(isProcessConfirmationAllowed(confirmedTask, true)).toBe(false);
  });
});

describe('quote detail route recovery', () => {
  it('reads a persisted task id and preserves unrelated query values', () => {
    expect(getQuoteDetailTaskId(['task-1', 'task-2'])).toBe('task-1');
    expect(getQuoteDetailTaskId('')).toBeUndefined();

    const original = { keyword: 'shaft', taskId: 'old-task' };
    expect(withQuoteDetailTaskId(original, 'task-1')).toEqual({
      keyword: 'shaft',
      taskId: 'task-1',
    });
    expect(original.taskId).toBe('old-task');
    expect(withQuoteDetailTaskId(original)).toEqual({ keyword: 'shaft' });
  });

  it('resumes polling only for an analyzing task', () => {
    expect(shouldResumeAnalysisPolling('ANALYZING')).toBe(true);
    expect(shouldResumeAnalysisPolling('ANALYZED')).toBe(false);
    expect(shouldResumeAnalysisPolling()).toBe(false);
  });
});

describe('quote review input', () => {
  it('starts every review with approval selected and no inherited comment', () => {
    expect(createDefaultReviewInput()).toEqual({ approved: true, comment: '' });
  });
});

describe('recognized field source', () => {
  it('accepts a feature confirmation from the current analysis generation', () => {
    expect(
      hasCurrentFeatureConfirmation(
        [{ action: 'FEATURE_CONFIRM', analysisGeneration: 3, id: 'review-log-1' }],
        3,
      ),
    ).toBe(true);
  });

  it('ignores a feature confirmation from an older analysis generation', () => {
    expect(
      hasCurrentFeatureConfirmation(
        [{ action: 'FEATURE_CONFIRM', analysisGeneration: 2, id: 'review-log-1' }],
        3,
      ),
    ).toBe(false);
  });

  it('requires a feature confirmation log', () => {
    expect(hasCurrentFeatureConfirmation([], 3)).toBe(false);
  });

  it('marks OCR fields as uncalibrated and requiring manual confirmation', () => {
    expect(formatFeatureMeta(false, 'OCR')).toContain('本地OCR初步识别');
    expect(formatFeatureMeta(false, 'OCR')).toContain('需人工确认');
  });

  it('keeps manually confirmed values ahead of machine sources', () => {
    expect(formatFeatureMeta(true, 'OCR')).toBe('来源：人工确认');
  });
});

describe('ocr runtime status presentation', () => {
  it('distinguishes loading and request failure from a genuinely disabled runtime', () => {
    expect(getOcrRuntimePresentation(true, false)).toEqual({
      color: 'processing',
      retryable: false,
      text: '获取中',
    });
    expect(getOcrRuntimePresentation(false, true)).toEqual({
      color: 'error',
      retryable: true,
      text: '获取失败',
    });
    expect(getOcrRuntimePresentation(false, false, 'DISABLED')).toEqual({
      color: 'default',
      retryable: false,
      text: '未启用',
    });
    expect(getOcrRuntimePresentation(false, false)).toEqual({
      color: 'default',
      retryable: false,
      text: '未知',
    });
  });

  it('preserves the ready and not-ready runtime states', () => {
    expect(getOcrRuntimePresentation(false, false, 'READY').text).toBe('可用');
    expect(getOcrRuntimePresentation(false, false, 'NOT_READY').text).toBe('未就绪');
  });
});

describe('scheme step differences', () => {
  it('defaults every coefficient for a new manually added step', () => {
    expect(createDefaultQuoteStep(3)).toEqual(
      expect.objectContaining({
        adjustmentCoefficient: 1,
        changeRuleCode: '',
        difficultyCoefficient: 1,
        materialCoefficient: 1,
        seqNo: 3,
      }),
    );
  });

  it('marks a step that only exists in the difference scheme as added', () => {
    const differences = compareSchemeSteps(
      [quoteStep({ sourceRefId: 'history-step-1' })],
      [quoteStep({ sourceRefId: 'history-step-1' }), quoteStep({ processName: '钻孔', seqNo: 2 })],
    );

    expect(differences).toEqual(
      expect.arrayContaining([
        expect.objectContaining({
          differenceStep: expect.objectContaining({ processName: '钻孔' }),
          status: 'ADDED',
        }),
      ]),
    );
  });

  it('marks a step that only exists in the history scheme as removed', () => {
    const differences = compareSchemeSteps(
      [
        quoteStep({ sourceRefId: 'history-step-1' }),
        quoteStep({ processName: '磨削', seqNo: 2, sourceRefId: 'history-step-2' }),
      ],
      [quoteStep({ sourceRefId: 'history-step-1' })],
    );

    expect(differences).toEqual(
      expect.arrayContaining([
        expect.objectContaining({
          historyStep: expect.objectContaining({ processName: '磨削' }),
          status: 'REMOVED',
        }),
      ]),
    );
  });

  it('reports every quoted field changed on a matched source step', () => {
    const differences = compareSchemeSteps(
      [
        quoteStep({
          equipmentCode: 'LATHE-01',
          machineClass: '车床',
          sourceRefId: 'history-step-1',
        }),
      ],
      [
        quoteStep({
          adjustmentCoefficient: 1.2,
          changeRuleCode: 'RULE-STEP-001',
          difficultyCoefficient: 1.3,
          equipmentCode: 'MILL-01',
          machineClass: '加工中心',
          materialCoefficient: 1.1,
          processName: '精铣',
          runMinutes: 12,
          setupMinutes: 6,
          sourceRefId: 'history-step-1',
        }),
      ],
    );

    expect(differences).toEqual([
      expect.objectContaining({
        changedFields: [
          'processName',
          'equipmentCode',
          'machineClass',
          'runMinutes',
          'setupMinutes',
          'materialCoefficient',
          'difficultyCoefficient',
          'adjustmentCoefficient',
          'changeRuleCode',
        ],
        status: 'ADJUSTED',
      }),
    ]);
  });
});

describe('quote audit timeline', () => {
  it('labels actual time feedback', () => {
    expect(reviewActionText.TIME_FEEDBACK).toBe('实际工时回填');
  });

  it('labels process confirmation', () => {
    expect(reviewActionText.PROCESS_CONFIRM).toBe('工艺确认');
  });

  it('labels the complete analysis lifecycle', () => {
    expect(reviewActionText).toMatchObject({
      ANALYSIS_CANCEL: '取消图纸分析',
      ANALYSIS_FAILED: '图纸分析失败',
      ANALYSIS_RECOVERED: '重启终止遗留分析',
      ANALYSIS_START: '发起图纸分析',
      ANALYSIS_SUCCESS: '图纸分析完成',
    });
  });
});

describe('actual time feedback rows', () => {
  const emptyRow = {
    actualRunTotalMinutes: null,
    actualSetupMinutes: null,
    completedQuantity: null,
    occurredAt: null,
    predictedRunMinutesPerPiece: 10,
    predictedRunTotalMinutes: null,
    predictedSetupMinutes: 20,
    processName: '数控铣',
    remark: null,
    runErrorRate: null,
    seqNo: 1,
    setupErrorRate: null,
    stepId: 'step-1',
  };

  it('does not treat backend nulls as entered values', () => {
    expect(hasTimeFeedbackEntry(emptyRow)).toBe(false);
    expect(isTimeFeedbackComplete(emptyRow)).toBe(false);
  });

  it('accepts zero actual minutes when quantity is positive', () => {
    const row = {
      ...emptyRow,
      actualRunTotalMinutes: 0,
      actualSetupMinutes: 0,
      completedQuantity: 10,
    };
    expect(hasTimeFeedbackEntry(row)).toBe(true);
    expect(isTimeFeedbackComplete(row)).toBe(true);
  });
});
