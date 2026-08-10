import { requestClient } from '#/api/request';

export namespace EstimationQuoteApi {
  export type AnalysisStatus =
    | 'ANALYZED'
    | 'ANALYZING'
    | 'DRAFT'
    | 'FAILED'
    | 'NEED_CONFIRM'
    | 'UPLOADED';
  export type ReviewStatus =
    | 'APPROVED'
    | 'DRAFT'
    | 'FINALIZED'
    | 'PENDING_REVIEW'
    | 'REJECTED'
    | 'VOIDED';

  export interface Task {
    analysisStatus: AnalysisStatus;
    analysisGeneration?: number;
    analysisConfidence?: number;
    category?: string;
    createdAt?: string;
    createdBy?: string;
    customerName?: string;
    dimensions?: string;
    drawingRevision?: string;
    expectedDeliveryDate?: string;
    finalAmount?: number;
    finalUnitAmount?: number;
    id: string;
    hasDrawing: boolean;
    materialCode?: string;
    materialCost: number;
    blankWeightKg?: number;
    materialLossCoefficient?: number;
    materialName?: string;
    partName?: string;
    partNo?: string;
    projectName?: string;
    processConfirmedAt?: string;
    processConfirmedBy?: string;
    processConfirmedSchemeId?: string;
    quantity: number;
    quoteType: string;
    quoteDate?: string;
    remark?: string;
    reviewStatus: ReviewStatus;
    selectedSchemeId?: string;
    selectedSchemeType?: string;
    taskNo: string;
    technicalRequirements?: string;
    toleranceRequirements?: string;
    surfaceRoughness?: string;
    surfaceTreatment?: string;
    structureFeatures?: string;
    updatedAt?: string;
    version: number;
  }

  export interface AnalysisSnapshot {
    confidence: number;
    errorMessage?: string;
    fieldConfidences: Record<string, null | number>;
    fieldSources: Record<string, string>;
    id: string;
    provider: string;
    providerVersion: string;
    status: string;
  }

  export interface OcrRuntimeStatus {
    adapterVersion: string;
    availableLanguages: string[];
    enabled: boolean;
    message: string;
    provider: string;
    requiredLanguages: string[];
    runtimeVersion?: string;
    status: 'DISABLED' | 'NOT_READY' | 'READY';
  }

  export interface Candidate {
    historyPartId: string;
    id: string;
    rankNo: number;
    reasonSnapshot?: string;
    score: number;
    selected: boolean;
  }

  export interface CandidateDetail {
    candidate: Candidate;
    historyPart?: {
      category?: string;
      dimensions?: string;
      drawingRevision?: string;
      hasDrawing: boolean;
      historicalPrice?: number;
      id: string;
      materialCode?: string;
      partName?: string;
      partNo: string;
      sourceNo?: string;
    };
    historySteps: Array<{
      equipmentCode?: string;
      processName: string;
      runMinutes: number;
      seqNo: number;
      setupMinutes: number;
    }>;
  }

  export interface Step {
    adjustmentCoefficient: number;
    amount: number;
    changeRuleCode?: string;
    changeReason?: string;
    confidence?: number;
    difficultyCoefficient: number;
    equipmentCode?: string;
    id?: string;
    machineClass?: string;
    materialCoefficient: number;
    processId?: string;
    processName: string;
    runCost: number;
    runMinutes: number;
    runRate?: number;
    rateVersion?: string;
    seqNo: number;
    setupCost: number;
    setupMinutes: number;
    setupRate?: number;
    sourceRefId?: string;
    sourceType?: string;
  }

  export interface Scheme {
    baseProcessAmount: number;
    id: string;
    inspectionAmount: number;
    managementAmount: number;
    materialAmount: number;
    materialPriceVersion?: string;
    name: string;
    otherAmount: number;
    outsourcingAmount: number;
    processingAmount: number;
    profitAmount: number;
    riskAmount: number;
    ruleVersion?: string;
    schemeType: string;
    sourceDrawingRevision?: string;
    sourceNo?: string;
    sourcePartNo?: string;
    status: string;
    totalRunMinutes: number;
    totalSetupMinutes: number;
    toolingAmount: number;
    unitUntaxedAmount: number;
    untaxedAmount: number;
  }

  export interface HistoryPart {
    category?: string;
    historicalPrice?: number;
    id: string;
    materialCode?: string;
    drawingRevision?: string;
    partName?: string;
    partNo: string;
    sourceNo?: string;
  }

  export interface SchemeDetail {
    scheme: Scheme;
    steps: Step[];
  }

  export interface ReviewLog {
    action: string;
    analysisGeneration?: number;
    comment?: string;
    createdAt?: string;
    fromStatus?: string;
    id: string;
    operatorId?: string;
    toStatus?: string;
  }

  export interface TimeFeedbackItem {
    actualRunTotalMinutes?: null | number;
    actualSetupMinutes?: null | number;
    completedQuantity?: null | number;
    id?: null | string;
    occurredAt?: null | string;
    operatorId?: null | string;
    predictedRunMinutesPerPiece: number;
    predictedRunTotalMinutes?: null | number;
    predictedSetupMinutes: number;
    processName: string;
    remark?: null | string;
    runErrorRate?: null | number;
    seqNo: number;
    setupErrorRate?: null | number;
    stepId: string;
  }

  export interface TimeFeedbackDetail {
    items: TimeFeedbackItem[];
    summary: {
      actualRunTotalMinutes: number;
      actualSetupMinutes: number;
      coverageRate: number;
      feedbackCount: number;
      predictedRunTotalMinutes: number;
      predictedSetupMinutes: number;
      runErrorRate?: null | number;
      setupErrorRate?: null | number;
      stepCount: number;
    };
  }

  export interface Detail {
    candidates: CandidateDetail[];
    drawingFile?: {
      contentType?: string;
      ext?: string;
      hash?: string;
      originalName: string;
      size?: number;
    };
    drawingPreviews: Array<{
      analysisGeneration: number;
      height: number;
      pageCount: number;
      pageNo: number;
      size: number;
      width: number;
    }>;
    latestAnalysis?: AnalysisSnapshot;
    reviewLogs: ReviewLog[];
    schemes: SchemeDetail[];
    task: Task;
    timeFeedback: TimeFeedbackDetail;
  }

  export interface PageResult {
    items: Task[];
    total: number;
  }
}

const BaseUrl = '/estimation/quote';

export const getQuotePage = (params: Record<string, any>) =>
  requestClient.get<EstimationQuoteApi.PageResult>(BaseUrl, { params });
export const getQuoteDetail = (id: string) =>
  requestClient.get<EstimationQuoteApi.Detail>(`${BaseUrl}/${id}`);
export const getQuoteSchemes = (id: string) =>
  requestClient.get<EstimationQuoteApi.SchemeDetail[]>(`${BaseUrl}/${id}/schemes`);
export const saveTimeFeedback = (
  id: string,
  items: Array<{
    actualRunTotalMinutes: number;
    actualSetupMinutes: number;
    completedQuantity: number;
    occurredAt?: string;
    remark?: string;
    stepId: string;
  }>,
) => requestClient.put(`${BaseUrl}/${id}/time-feedback`, { items });
export const createQuote = (data: Record<string, any>) => requestClient.post<string>(BaseUrl, data);
export const updateQuoteParameters = (id: string, data: Record<string, any>) =>
  requestClient.put(`${BaseUrl}/${id}`, data);
export const attachDrawing = (id: string, fileId: string) =>
  requestClient.post(`${BaseUrl}/${id}/drawing`, { fileId });
export const deleteUnattachedDrawing = (id: string, fileId: string) =>
  requestClient.delete(`${BaseUrl}/${id}/drawing/${fileId}`);
export const deleteCreationDraft = (id: string) =>
  requestClient.delete(`${BaseUrl}/${id}/creation-draft`);
export const analyzeQuote = (id: string) => requestClient.post(`${BaseUrl}/${id}/analyze`);
export const cancelQuoteAnalysis = (id: string) =>
  requestClient.post(`${BaseUrl}/${id}/analyze/cancel`);
export const getQuoteProgress = (id: string) =>
  requestClient.get<EstimationQuoteApi.Task>(`${BaseUrl}/${id}/progress`);
export const getOcrRuntimeStatus = () =>
  requestClient.get<EstimationQuoteApi.OcrRuntimeStatus>(`${BaseUrl}/analysis/ocr-status`);
export const updateQuoteFeatures = (id: string, data: Record<string, any>) =>
  requestClient.put(`${BaseUrl}/${id}/features`, data);
export const selectCandidate = (id: string, candidateId: string) =>
  requestClient.post(`${BaseUrl}/${id}/candidate/${candidateId}/select`);
export const searchQuoteHistory = (keyword: string) =>
  requestClient.get<EstimationQuoteApi.HistoryPart[]>(`${BaseUrl}/history/search`, {
    params: { keyword },
  });
export const selectHistoryPart = (id: string, historyPartId: string) =>
  requestClient.post(`${BaseUrl}/${id}/history/${historyPartId}/select`);
export const saveSchemeSteps = (
  schemeId: string,
  steps: EstimationQuoteApi.Step[],
  removedSteps: Array<{ id: string; reason: string }>,
) => requestClient.put(`${BaseUrl}/scheme/${schemeId}/steps`, { removedSteps, steps });
export const updateSchemeCosts = (schemeId: string, data: Record<string, number>) =>
  requestClient.put(`${BaseUrl}/scheme/${schemeId}/costs`, data);
export const calculateScheme = (schemeId: string) =>
  requestClient.post(`${BaseUrl}/scheme/${schemeId}/calculate`);
export const chooseScheme = (id: string, schemeId: string) =>
  requestClient.post(`${BaseUrl}/${id}/scheme/${schemeId}/select`);
export const confirmProcess = (id: string, schemeId: string) =>
  requestClient.post(`${BaseUrl}/${id}/scheme/${schemeId}/process-confirm`);
export const submitQuote = (id: string) => requestClient.post(`${BaseUrl}/${id}/submit`);
export const withdrawQuote = (id: string) => requestClient.post(`${BaseUrl}/${id}/withdraw`);
export const reviewQuote = (id: string, approved: boolean, comment?: string) =>
  requestClient.post(`${BaseUrl}/${id}/review`, { approved, comment });
export const finalizeQuote = (id: string) => requestClient.post(`${BaseUrl}/${id}/finalize`);
export const voidQuote = (id: string, comment: string) =>
  requestClient.post(`${BaseUrl}/${id}/void`, { comment });
export const archiveQuoteHistory = (id: string) =>
  requestClient.post<string>(`${BaseUrl}/${id}/archive-history`);
export const copyQuoteVersion = (id: string) => requestClient.post<string>(`${BaseUrl}/${id}/copy`);
export const deleteQuote = (id: string) => requestClient.delete(`${BaseUrl}/${id}`);
export const getQuoteDrawing = (id: string) =>
  requestClient.get<Blob>(`${BaseUrl}/${id}/drawing`, {
    responseReturn: 'body',
    responseType: 'blob',
  });
export const getQuotePreviewPage = (id: string, pageNo: number) =>
  requestClient.get<Blob>(`${BaseUrl}/${id}/preview/${pageNo}`, {
    responseReturn: 'body',
    responseType: 'blob',
  });
export const getCandidateDrawing = (id: string, candidateId: string) =>
  requestClient.get<Blob>(`${BaseUrl}/${id}/candidate/${candidateId}/drawing`, {
    responseReturn: 'body',
    responseType: 'blob',
  });
export const exportQuote = (id: string) =>
  requestClient.get<Blob>(`${BaseUrl}/${id}/export`, {
    responseReturn: 'body',
    responseType: 'blob',
  });
