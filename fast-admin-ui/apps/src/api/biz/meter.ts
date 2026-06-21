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

export {
  addMeter,
  deleteMeter,
  exportMeter,
  getMeterCategories,
  getMeterClasses,
  getMeterDetail,
  getMeterPage,
  getMeterStat,
  updateMeter,
};
