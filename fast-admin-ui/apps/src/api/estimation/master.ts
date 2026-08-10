import { requestClient } from '#/api/request';

export namespace EstimationMasterApi {
  export type MasterType = 'history' | 'material' | 'process' | 'rate' | 'rule';
  export interface PageResult<T = Record<string, any>> {
    items: T[];
    total: number;
  }
  export interface HistoryStep {
    equipmentCode?: string;
    historicalUnitPrice?: number;
    id?: string;
    machineClass?: string;
    processName: string;
    runMinutes: number;
    seqNo: number;
    setupMinutes: number;
  }
  export interface HistoryPartRow {
    category?: string;
    dimensions?: string;
    drawingRevision?: string;
    enabled: boolean;
    hasDrawing: boolean;
    historicalPrice?: number;
    id: string;
    materialCode?: string;
    partName?: string;
    partNo: string;
    sourceNo?: string;
  }
  export interface HistoryImportReport {
    partCount: number;
    skippedRows: number;
    stepCount: number;
    totalRows: number;
    warnings: string[];
  }
}

const BaseUrl = '/estimation/master';

export function getMasterPage<T = Record<string, any>>(
  type: EstimationMasterApi.MasterType,
  params: Record<string, any>,
) {
  return requestClient.get<EstimationMasterApi.PageResult<T>>(`${BaseUrl}/${type}`, { params });
}
export function saveMaster(type: EstimationMasterApi.MasterType, data: Record<string, any>) {
  return requestClient.post(`${BaseUrl}/${type}`, data);
}
export function deleteMaster(type: EstimationMasterApi.MasterType, id: string) {
  return requestClient.delete(`${BaseUrl}/${type}/${id}`);
}
export function getHistorySteps(id: string) {
  return requestClient.get<EstimationMasterApi.HistoryStep[]>(`${BaseUrl}/history/${id}/steps`);
}
export function saveHistorySteps(id: string, steps: EstimationMasterApi.HistoryStep[]) {
  return requestClient.put(`${BaseUrl}/history/${id}/steps`, steps);
}
export function importHistory(fileId: string) {
  return requestClient.post<EstimationMasterApi.HistoryImportReport>(
    `${BaseUrl}/history/import/${fileId}`,
  );
}
export function deleteHistoryImportFile(fileId: string) {
  return requestClient.delete(`${BaseUrl}/history/import/${fileId}`);
}
export function attachHistoryDrawing(id: string, fileId: string) {
  return requestClient.post(`${BaseUrl}/history/${id}/drawing`, { fileId });
}
export function getHistoryDrawing(id: string) {
  return requestClient.get<Blob>(`${BaseUrl}/history/${id}/drawing`, {
    responseReturn: 'body',
    responseType: 'blob',
  });
}
export function detachHistoryDrawing(id: string) {
  return requestClient.delete(`${BaseUrl}/history/${id}/drawing`);
}
export function deleteUnattachedHistoryDrawing(id: string, fileId: string) {
  return requestClient.delete(`${BaseUrl}/history/${id}/drawing/${fileId}`);
}
