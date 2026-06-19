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

/** 新增器具 */
async function addMeter(data: Omit<BizMeterApi.BizMeter, 'id'>) {
  return requestClient.post(BaseUrl, data);
}

/** 更新器具 */
async function updateMeter(data: Partial<BizMeterApi.BizMeter> & { id: string }) {
  return requestClient.put(BaseUrl, data);
}

/** 删除器具 */
async function deleteMeter(id: string) {
  return requestClient.delete(`${BaseUrl}/${id}`);
}

export { addMeter, deleteMeter, getMeterDetail, getMeterPage, updateMeter };
