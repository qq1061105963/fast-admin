import type { Recordable } from '@vben/types';

import { requestClient } from '#/api/request';

export namespace BizApplyApi {
  /** 强检申请主表 */
  export interface BizApply {
    [key: string]: any;
    id: string;
    applyNo?: string;
    applyOrgId?: string;
    institId?: string;
    auditStatus?: string;
    inspeLocation?: string;
    applyPeo?: string;
    applyDate?: string;
    institPeo?: string;
    institDate?: string;
    opinion?: string;
    remarks?: string;
    originator?: string;
  }

  /** 强检申请明细 */
  export interface BizApplyItem {
    [key: string]: any;
    id: string;
    applyId?: string;
    meterId?: string;
    auditStatus?: string;
    strgResult?: string;
  }
}

const BaseUrl = '/biz/apply';

/** 分页查询申请单(返回 { items, total }) */
async function getApplyPage(params: Recordable<any>) {
  return requestClient.get(BaseUrl, { params });
}

/** 申请单详情 */
async function getApplyDetail(id: string) {
  return requestClient.get<BizApplyApi.BizApply>(`${BaseUrl}/${id}`);
}

/** 申请单的器具明细 */
async function getApplyItems(id: string) {
  return requestClient.get<BizApplyApi.BizApplyItem[]>(`${BaseUrl}/${id}/items`);
}

/** 删除申请单 */
async function deleteApply(id: string) {
  return requestClient.delete(`${BaseUrl}/${id}`);
}

/** 单步审核(approved 通过 / rejected 驳回) */
async function auditApply(data: {
  auditStatus: string;
  id: string;
  institPeo?: string;
  opinion?: string;
}) {
  return requestClient.post(`${BaseUrl}/audit`, data);
}

/** 对明细确认强检/非强检 */
async function confirmStrg(data: { itemId: string; strgResult: string }) {
  return requestClient.post(`${BaseUrl}/confirm-strg`, data);
}

export {
  auditApply,
  confirmStrg,
  deleteApply,
  getApplyDetail,
  getApplyItems,
  getApplyPage,
};
