import type { Recordable } from '@vben/types';

import { requestClient } from '#/api/request';

export namespace BizOrgApi {
  /** 机构(老 organization + t_org 合并迁移而来) */
  export interface BizOrg {
    [key: string]: any;
    /** 主键(KSUID) */
    id: string;
    /** 上级机构ID,顶级为 null */
    pid?: string;
    /** 上级机构名称(列表展示,后端 enrich) */
    pidName?: string;
    /** 当前登录人是否可维护该机构 */
    manageable?: boolean;
    /** 祖级路径(id 逗号链) */
    ancestors?: string;
    /** 统一社会信用代码/单位代码 */
    orgCode?: string;
    /** 单位名称 */
    name: string;
    /** 简称 */
    abbr?: string;
    /** 所属行业(dict:industry_type) */
    industryType?: string;
    /** 行政区域 */
    areaCode?: string;
    /** 联系地址 */
    address?: string;
    /** 法人代表 */
    legalRepre?: string;
    /** 联系人 */
    contact?: string;
    /** 联系电话 */
    contactPhone?: string;
    /** 单位邮箱 */
    orgEmail?: string;
    /** 拼音码 */
    symbol?: string;
    /** 管辖区域 */
    jurisCode?: string;
    /** 收款单位(检定机构收费信息) */
    payeeOrg?: string;
    /** 开户银行 */
    bankName?: string;
    /** 银行账号 */
    bankAccount?: string;
    /** 经度 */
    longitude?: number;
    /** 纬度 */
    latitude?: number;
    /** 是否检定校准机构 */
    isInstit?: boolean;
    /** 是否制造/销售企业 */
    isEnterp?: boolean;
    /** 是否政府管理单位 */
    isGovern?: boolean;
    /** 是否民生计量 */
    isPeoplive?: boolean;
    /** 是否一般使用单位 */
    isGeneral?: boolean;
    /** 单位状态(dict:org_audit_status) */
    auditStatus?: string;
    /** 审核日期 */
    auditDate?: string;
    /** 审核人 */
    auditPerson?: string;
    /** 数据来源 */
    whereFrom?: string;
    /** 单位简介 */
    introduction?: string;
    /** 创建时间(审计) */
    createdAt?: string;
    /** 更新时间(审计) */
    updatedAt?: string;
  }
}

const BaseUrl = '/biz/org';

/**
 * 分页查询机构(返回 { items, total })
 */
async function getOrgPage(params: Recordable<any>) {
  return requestClient.get(BaseUrl, { params });
}

/**
 * 机构列表(可按 pid 取子级,用于树/下拉)
 */
async function getOrgList(params?: Recordable<any>) {
  return requestClient.get<Array<BizOrgApi.BizOrg>>(`${BaseUrl}/list`, {
    params,
  });
}

/**
 * 新增机构
 */
async function addOrg(data: Omit<BizOrgApi.BizOrg, 'id'>) {
  return requestClient.post(BaseUrl, data);
}

/**
 * 更新机构
 */
async function updateOrg(data: Partial<BizOrgApi.BizOrg> & { id: string }) {
  return requestClient.put(BaseUrl, data);
}

/**
 * 删除机构
 */
async function deleteOrg(id: string) {
  return requestClient.delete(`${BaseUrl}/${id}`);
}

/**
 * 已审核通过的检定机构列表(供"计划送检机构"选择,不受数据权限限制)
 */
async function getInstitutions() {
  return requestClient.get<Array<{ id: string; name: string; orgCode?: string }>>(
    `${BaseUrl}/institutions`,
  );
}

/**
 * 注册审核(单步:approved 通过 / rejected 驳回)。待审列表用 getOrgPage({auditStatus:'pending'})。
 */
async function auditOrg(data: { auditPerson?: string; auditStatus: string; id: string }) {
  return requestClient.post(`${BaseUrl}/audit`, data);
}

/**
 * 唯一性校验(注册/编辑企业实时查重)。field=orgCode(信用代码)/name(单位名);返回 {unique}。
 */
async function checkOrgUnique(field: 'name' | 'orgCode', value: string, excludeId?: string) {
  return requestClient.get<{ unique: boolean }>(`${BaseUrl}/check-unique`, {
    params: { field, value, excludeId },
  });
}

export {
  addOrg,
  auditOrg,
  checkOrgUnique,
  deleteOrg,
  getInstitutions,
  getOrgList,
  getOrgPage,
  updateOrg,
};
