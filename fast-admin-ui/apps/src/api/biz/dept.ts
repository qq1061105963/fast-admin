import type { Recordable } from '@vben/types';

import { requestClient } from '#/api/request';

export namespace BizDeptApi {
  /** 业务部门(← 老 department) */
  export interface BizDept {
    [key: string]: any;
    id: string;
    pid?: string;
    ancestors?: string;
    orgId?: string;
    name?: string;
    contact?: string;
    phone?: string;
    areaCode?: string;
    isResponDept?: boolean;
    status?: boolean;
    createdAt?: string;
  }
}

const BaseUrl = '/biz/dept';

/** 分页查询部门(返回 { items, total }) */
async function getDeptPage(params: Recordable<any>) {
  return requestClient.get(BaseUrl, { params });
}

/** 部门列表(可按 orgId/pid,用于树/下拉) */
async function getDeptList(params?: Recordable<any>) {
  return requestClient.get<BizDeptApi.BizDept[]>(`${BaseUrl}/list`, { params });
}

/** 新增部门 */
async function addDept(data: Omit<BizDeptApi.BizDept, 'id'>) {
  return requestClient.post(BaseUrl, data);
}

/** 更新部门 */
async function updateDept(data: Partial<BizDeptApi.BizDept> & { id: string }) {
  return requestClient.put(BaseUrl, data);
}

/** 删除部门 */
async function deleteDept(id: string) {
  return requestClient.delete(`${BaseUrl}/${id}`);
}

export { addDept, deleteDept, getDeptList, getDeptPage, updateDept };
