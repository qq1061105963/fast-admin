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
    /** C7 明细 join 器具信息(后端 enrich) */
    meterName?: string;
    meterModel?: string;
    meterFacCode?: string;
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

/** 新建委托单(使用单位;完全复刻老表单;clientOrgId 后端取登录机构,返回 { id }) */
async function createDelegate(data: Recordable<any> & { meterIds: string[]; veriOrgId: string }) {
  return requestClient.post<{ id: string }>(BaseUrl, data);
}

/** 可委托器具(本机构+在用+未占用;mode=overdue/expiring/any),分页 { items, total } */
async function getSelectableMeters(params: Recordable<any>) {
  return requestClient.get(`${BaseUrl}/selectable-meters`, { params });
}

/** 按机构取部门(委托新增"检定单位部门"下拉;绕 F1) */
async function getDeptsByOrg(orgId: string) {
  return requestClient.get<Array<{ id: string; name: string }>>(
    `/biz/dept/by-org`,
    { params: { orgId } },
  );
}

/** 发送委托单(created → sent) */
async function sendDelegate(id: string) {
  return requestClient.post(`${BaseUrl}/${id}/send`);
}

/** 编辑委托单头(仅 created 状态;veriOrgId/checkType/inspeLocation/remarks) */
async function updateDelegate(data: {
  checkType?: string;
  id: string;
  inspeLocation?: string;
  remarks?: string;
  veriOrgId?: string;
}) {
  return requestClient.put(BaseUrl, data);
}

/** 克隆委托单(复制主表+明细生成新单,返回 { id }) */
async function cloneDelegate(id: string) {
  return requestClient.post<{ id: string }>(`${BaseUrl}/${id}/clone`);
}

/** 移除委托单中的器具(仅 created;释放器具占用) */
async function removeDelegateItems(id: string, meterIds: string[]) {
  return requestClient.post(`${BaseUrl}/${id}/remove-items`, { meterIds });
}

/** 受理(meterIds 为空=全部明细) */
async function acceptDelegate(id: string, meterIds?: string[]) {
  return requestClient.post(`${BaseUrl}/${id}/accept`, { meterIds });
}

/** 退回(释放器具) */
async function refuseDelegate(id: string, reason?: string, meterIds?: string[]) {
  return requestClient.post(`${BaseUrl}/${id}/refuse`, { meterIds, reason });
}

/** 收货核对 */
async function receiveDelegate(id: string, meterIds?: string[]) {
  return requestClient.post(`${BaseUrl}/${id}/receive`, { meterIds });
}

/** 派岗/外发 */
async function assignDelegate(id: string) {
  return requestClient.post(`${BaseUrl}/${id}/assign`);
}

/** 完检明细 */
export interface CompleteItemInput {
  meterId: string;
  confmConclusion?: string;
  caliRstText?: string;
  certiNo?: string;
  validDate?: string;
  tester?: string;
  checker?: string;
  confmMan?: string;
}

/** 批量完检 */
async function completeDelegate(id: string, items: CompleteItemInput[]) {
  return requestClient.post(`${BaseUrl}/${id}/complete`, { items });
}

export {
  acceptDelegate,
  assignDelegate,
  cloneDelegate,
  completeDelegate,
  createDelegate,
  deleteDelegate,
  getDelegateDetail,
  getDelegateItems,
  getDelegatePage,
  getDeptsByOrg,
  getSelectableMeters,
  receiveDelegate,
  refuseDelegate,
  removeDelegateItems,
  sendDelegate,
  updateDelegate,
};
