import type { Recordable } from '@vben/types';

import { requestClient } from '#/api/request';

export namespace SystemRoleApi {
  export interface SystemRole {
    [key: string]: any;
    id: string;
    name: string;
    permissions: string[];
    remark?: string;
    status: 0 | 1;
    /** 数据范围(F1):1全部 2本机构及下级 3本机构 4本辖区 */
    dataScope?: 1 | 2 | 3 | 4;
  }
}
const BaseUrl = '/system/role';

/**
 * 获取角色列表数据
 */
async function getRoleList(params: Recordable<any>) {
  return requestClient.get<Array<SystemRoleApi.SystemRole>>(BaseUrl, {
    params,
  });
}

/**
 * 创建角色
 * @param data 角色数据
 */
async function createRole(data: Omit<SystemRoleApi.SystemRole, 'id'>) {
  return requestClient.post(BaseUrl, data);
}

/**
 * 更新角色
 *
 * @param id 角色 ID
 * @param data 角色数据
 */
async function updateRole(data: Omit<SystemRoleApi.SystemRole, 'id'>) {
  return requestClient.put(`${BaseUrl}`, data);
}

/**
 * 删除角色
 * @param id 角色 ID
 */
async function deleteRole(id: string) {
  return requestClient.delete(`${BaseUrl}/${id}`);
}

export { createRole, deleteRole, getRoleList, updateRole };
