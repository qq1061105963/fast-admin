import type { Recordable } from '@vben/types';

import type { BizDelegateApi } from '#/api/biz/delegate';

import { requestClient } from '#/api/request';

export namespace BizConfirmApi {
  /** 计量确认明细(= biz_delegate_item) */
  export type ConfirmItem = BizDelegateApi.BizDelegateItem;

  /** 单条计量确认入参 */
  export interface ConfirmInput {
    itemId: string;
    confmConclusion: string;
    validDate?: string;
    certiNo?: string;
    confmMan?: string;
  }

  /** 批量计量确认入参 */
  export interface ConfirmBatchInput {
    itemIds: string[];
    confmConclusion: string;
    validDate?: string;
    certiNo?: string;
    confmMan?: string;
  }

  /** 批量确认结果 */
  export interface ConfirmBatchResult {
    total: number;
    success: number;
    skipped: number;
    skippedIds: string[];
  }
}

const BaseUrl = '/biz/confirm';

/** 待确认列表(已完检未确认,返回 {items,total}) */
async function getConfirmPending(params: Recordable<any>) {
  return requestClient.get(`${BaseUrl}/pending`, { params });
}

/** 确认记录列表(已确认,返回 {items,total}) */
async function getConfirmRecords(params: Recordable<any>) {
  return requestClient.get(`${BaseUrl}/records`, { params });
}

/** 执行单条计量确认 */
async function doConfirm(data: BizConfirmApi.ConfirmInput) {
  return requestClient.post(BaseUrl, data);
}

/** 批量计量确认(同一结论;不合格→器具停用) */
async function doBatchConfirm(data: BizConfirmApi.ConfirmBatchInput) {
  return requestClient.post<BizConfirmApi.ConfirmBatchResult>(
    `${BaseUrl}/batch`,
    data,
  );
}

export { doBatchConfirm, doConfirm, getConfirmPending, getConfirmRecords };
