import type { Recordable } from '@vben/types';

import { requestClient } from '#/api/request';

export namespace BizMemberApi {
  export interface Member {
    id: string;
    username: string;
    nickname?: string;
    phone?: string;
    email?: string;
    status: number;
    deptId?: string;
    deptName?: string;
    roleIds: string[];
    roleNames: string[];
    createdAt?: string;
    currentUser?: boolean;
  }

  export interface MemberSave {
    id?: string;
    username: string;
    password?: string;
    nickname?: string;
    phone?: string;
    email?: string;
    status: number;
    deptId?: string;
    roleIds: string[];
  }

  export interface Option {
    id: string;
    name: string;
  }
}

const BaseUrl = '/biz/member';

function getMemberPage(params: Recordable<any>) {
  return requestClient.get(BaseUrl, { params });
}

function getMemberRoles() {
  return requestClient.get<BizMemberApi.Option[]>(`${BaseUrl}/roles`);
}

function getMemberDepartments() {
  return requestClient.get<BizMemberApi.Option[]>(`${BaseUrl}/departments`);
}

function addMember(data: BizMemberApi.MemberSave) {
  return requestClient.post(BaseUrl, data);
}

function updateMember(data: BizMemberApi.MemberSave & { id: string }) {
  return requestClient.put(BaseUrl, data);
}

function deleteMember(id: string) {
  return requestClient.delete(`${BaseUrl}/${id}`);
}

export {
  addMember,
  deleteMember,
  getMemberDepartments,
  getMemberPage,
  getMemberRoles,
  updateMember,
};
