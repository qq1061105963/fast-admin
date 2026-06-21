import type { Recordable } from '@vben/types';

import { requestClient } from '#/api/request';

export namespace BizMeterApi {
  /** 计量器具台账(← t_meters) */
  export interface BizMeter {
    [key: string]: any;
    id: string;
    orgId?: string;
    metCode?: string;
    devCode?: string;
    facCode?: string;
    name?: string;
    model?: string;
    meaRange?: string;
    accuracy?: string;
    facName?: string;
    categoryCode?: string;
    classCode?: string;
    abcCode?: string;
    profCode?: string;
    usageCode?: string;
    transStatus?: string;
    isCompulsoryMeter?: boolean;
    strgFlag?: string;
    quote?: boolean;
    veriOrgId?: string;
    validDate?: string;
    veriMonths?: number;
    tracedWay?: string;
    confmConclusion?: string;
    certiNo?: string;
    manageDept?: string;
    useDept?: string;
    owner?: string;
    ownerPhone?: string;
    whereFrom?: string;
    createdAt?: string;
    updatedAt?: string;
  }
}

const BaseUrl = '/biz/meter';

/** 分页查询器具(返回 { items, total }) */
async function getMeterPage(params: Recordable<any>) {
  return requestClient.get(BaseUrl, { params });
}

/** 器具详情 */
async function getMeterDetail(id: string) {
  return requestClient.get<BizMeterApi.BizMeter>(`${BaseUrl}/${id}`);
}

/** 新增器具,返回 { id }(供随后挂证书) */
async function addMeter(data: Omit<BizMeterApi.BizMeter, 'id'>) {
  return requestClient.post<{ id: string }>(BaseUrl, data);
}

/** 器具项别(全部) */
async function getMeterCategories() {
  return requestClient.get<Array<{ code: string; name: string }>>(
    '/biz/meter-dict/category',
  );
}

/** 器具种别(可按项别码级联) */
async function getMeterClasses(categoryCode?: string) {
  return requestClient.get<Array<{ categoryCode: string; code: string; name: string }>>(
    '/biz/meter-dict/class',
    { params: { categoryCode } },
  );
}

/** 台账统计(F1 范围内) */
async function getMeterStat() {
  return requestClient.get<{
    total: number;
    byStatus: Array<{ count: number; label: string }>;
    byStrg: Array<{ count: number; label: string }>;
    byCategory: Array<{ count: number; label: string }>;
  }>('/biz/meter/stat');
}

/** 导出 Excel(按当前查询条件 + F1 范围),返回 Blob */
async function exportMeter(params: Recordable<any>) {
  return requestClient.get<Blob>('/biz/meter/export', {
    params,
    responseReturn: 'body',
    responseType: 'blob',
  });
}

/** 更新器具 */
async function updateMeter(data: Partial<BizMeterApi.BizMeter> & { id: string }) {
  return requestClient.put(BaseUrl, data);
}

/** 删除器具 */
async function deleteMeter(id: string) {
  return requestClient.delete(`${BaseUrl}/${id}`);
}

/** 下载导入模板(Blob) */
async function downloadImportTemplate() {
  return requestClient.get<Blob>(`${BaseUrl}/import-template`, {
    responseReturn: 'body',
    responseType: 'blob',
  });
}

/** 导入结果 */
export interface MeterImportResult {
  total: number;
  success: number;
  skipped: number;
  fail: number;
  skippedDetail?: Array<{ devCode?: string; name?: string; reason?: string }>;
  errors?: any[];
}

/** 批量导入器具(Excel);orgId=归属机构(可空,默认当前用户机构) */
async function importMeters(file: File, orgId?: string) {
  const form = new FormData();
  form.append('file', file);
  return requestClient.post<MeterImportResult>(`${BaseUrl}/import`, form, {
    params: { orgId },
    headers: { 'Content-Type': 'multipart/form-data' },
  });
}

/** 批量删除 */
async function batchDeleteMeters(ids: string[]) {
  return requestClient.post(`${BaseUrl}/batch-delete`, { ids });
}

/** 批量改流转状态 */
async function batchUpdateStatus(ids: string[], transStatus: string) {
  return requestClient.post(`${BaseUrl}/batch-status`, { ids, transStatus });
}

/** 批量编辑(只改非空字段:项别/种别/用途/ABC/强检判定) */
async function batchUpdateMeters(data: {
  abcCode?: string;
  categoryCode?: string;
  classCode?: string;
  ids: string[];
  strgFlag?: string;
  usageCode?: string;
}) {
  return requestClient.post(`${BaseUrl}/batch-update`, data);
}

/** 打印数据(证书/标签字段) */
export interface MeterPrintVo {
  metCode?: string;
  devCode?: string;
  name?: string;
  model?: string;
  meaRange?: string;
  accuracy?: string;
  facName?: string;
  certiNo?: string;
  confmConclusion?: string;
  validDate?: string;
}

/** 取选中器具的打印数据 */
async function printMeters(ids: string[]) {
  return requestClient.post<MeterPrintVo[]>(`${BaseUrl}/print`, { ids });
}

export {
  addMeter,
  batchDeleteMeters,
  batchUpdateMeters,
  batchUpdateStatus,
  deleteMeter,
  downloadImportTemplate,
  exportMeter,
  getMeterCategories,
  getMeterClasses,
  getMeterDetail,
  getMeterPage,
  getMeterStat,
  importMeters,
  printMeters,
  updateMeter,
};
