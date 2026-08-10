import { requestClient } from '#/api/request';

export namespace EstimationEvaluationApi {
  export interface TimeFeedbackRow {
    actualRunTotalMinutes: number;
    actualSetupMinutes: number;
    category?: string;
    completedQuantity: number;
    id: string;
    occurredAt: string;
    operatorId?: string;
    partName?: string;
    partNo?: string;
    predictedRunMinutesPerPiece: number;
    predictedRunTotalMinutes: number;
    predictedSetupMinutes: number;
    processName: string;
    remark?: string;
    runErrorRate?: null | number;
    seqNo: number;
    setupErrorRate?: null | number;
    taskId: string;
    taskNo: string;
  }

  export interface TimeFeedbackSummary {
    actualRunTotalMinutes: number;
    actualSetupMinutes: number;
    completedQuantity: number;
    feedbackCount: number;
    predictedRunTotalMinutes: number;
    predictedSetupMinutes: number;
    runBiasRate?: null | number;
    runEvaluableCount: number;
    runMape?: null | number;
    setupBiasRate?: null | number;
    setupEvaluableCount: number;
    setupMape?: null | number;
    taskCount: number;
  }

  export interface PageResult<T> {
    items: T[];
    total: number;
  }
}

const BaseUrl = '/estimation/evaluation/time-feedback';

export function getTimeFeedbackEvaluationPage(params: Record<string, any>) {
  return requestClient.get<
    EstimationEvaluationApi.PageResult<EstimationEvaluationApi.TimeFeedbackRow>
  >(BaseUrl, { params });
}

export function getTimeFeedbackEvaluationSummary(params: Record<string, any>) {
  return requestClient.get<EstimationEvaluationApi.TimeFeedbackSummary>(`${BaseUrl}/summary`, {
    params,
  });
}
