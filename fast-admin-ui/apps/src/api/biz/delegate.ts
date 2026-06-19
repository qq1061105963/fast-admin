import type { Recordable } from '@vben/types';

import { requestClient } from '#/api/request';

export namespace BizDelegateApi {
  /** 检定委托主表 */
  export interface BizDelegate {
    [key: string]: any;
    id: string;
    orderNo?: string;
    dOrderNo?: string;
    clientOrgId?: string;
    veriOrgId?: string;
    orderStatus?: string;
    inspeLocation?: string;
    inspeDate?: string;
    acceptTime?: string;
    sendTime?: string;
    cpltTime?: string;
    whereFrom?: string;
    depNumber?: string;
    remarks?: string;
    refuseReason?: string;
    createdAt?: string;
  }

  /** 检定委托明细 */
  export interface BizDelegateItem {
    [key: string]: any;
    id: string;
    delegateId?: string;
    meterId?: string;
    detailStatus?: string;
    receiveStatus?: string;
    caliStartDate?: string;
    caliCpltDate?: string;
    caliRstText?: string;
    confmConclusion?: string;
    certiNo?: string;
    validDate?: string;
  }
}

const BaseUrl = '/biz/delegate';

/** 分页查询委托单(返回 { items, total }) */
async function getDelegatePage(params: Recordable<any>) {
  return requestClient.get(BaseUrl, { params });
}

/** 委托单详情 */
async function getDelegateDetail(id: string) {
  return requestClient.get<BizDelegateApi.BizDelegate>(`${BaseUrl}/${id}`);
}

/** 委托单的器具明细 */
async function getDelegateItems(id: string) {
  return requestClient.get<BizDelegateApi.BizDelegateItem[]>(
    `${BaseUrl}/${id}/items`,
  );
}

/** 删除委托单 */
async function deleteDelegate(id: string) {
  return requestClient.delete(`${BaseUrl}/${id}`);
}

export { deleteDelegate, getDelegateDetail, getDelegateItems, getDelegatePage };
