import { requestClient } from '#/api/request';

export namespace BizOrgRelationApi {
  /** 我的审批/监管单位(对应后端 OrgRelationVo,camelCase) */
  export interface OrgRelation {
    [key: string]: any;
    /** 关系ID(解绑用) */
    id: string;
    /** 审批/监管机构ID */
    institId?: string;
    orgName?: string;
    orgCode?: string;
    areaCode?: string;
    /** instit/govern/both */
    relType?: string;
    remarks?: string;
  }

  /** 可添加机构(selectable,后端 Map 返回 snake_case 键) */
  export interface SelectableOrg {
    org_id: string;
    org_name: string;
    org_code?: string;
    area_code?: string;
    is_instit?: boolean;
    is_govern?: boolean;
  }
}

const BaseUrl = '/biz/org-relation';

/** 我的审批/监管单位列表(relType 可选 instit/govern;orgName 模糊) */
async function getMyRelations(params?: { orgName?: string; relType?: string }) {
  return requestClient.get<BizOrgRelationApi.OrgRelation[]>(BaseUrl, { params });
}

/** 可添加机构(检定/监管 + 已审核 + 未绑定) */
async function getSelectableOrgs(orgName?: string) {
  return requestClient.get<BizOrgRelationApi.SelectableOrg[]>(
    `${BaseUrl}/selectable`,
    { params: { orgName } },
  );
}

/** 批量绑定审批单位 */
async function bindOrgRelations(institIds: string[], relType: string) {
  return requestClient.post(BaseUrl, { institIds, relType });
}

/** 批量解绑(DELETE + body) */
async function unbindOrgRelations(ids: string[]) {
  return requestClient.delete(BaseUrl, { data: { ids } });
}

export {
  bindOrgRelations,
  getMyRelations,
  getSelectableOrgs,
  unbindOrgRelations,
};
