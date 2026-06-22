import type { Recordable } from '@vben/types';

import { requestClient } from '#/api/request';

export namespace BizStatApi {
  /** 首页概览(数值已按当前用户数据权限范围 F1 自动过滤) */
  export interface Overview {
    orgTotal: number;
    meterTotal: number;
    meterInUse: number;
    delegateTotal: number;
    delegateCompleted: number;
    applyTotal: number;
    applyPending: number;
    certTotal: number;
  }

  /** 检定情况汇总报表 - 维度 */
  export type ReportDimension = 'district' | 'meter_name' | 'organization';

  /** 检定情况汇总报表 - 行(按 辖区/单位/器具名称 聚合) */
  export interface VerificationReportRow {
    /** 分组键(辖区:area_code;单位:org_id;器具名:器具名) */
    key: string;
    /** 显示名(单位维度=单位名,其余=同 key) */
    name: string;
    /** 已确认检定件数 */
    total: number;
    /** 合格件数 */
    qualified: number;
    /** 不合格件数 */
    unqualified: number;
    /** 合格率(%) */
    qualificationRate: number;
    /** 站内检定件数 */
    innerVerify: number;
    /** 站外检定件数 */
    outerVerify: number;
    /** 细分件数:辖区/单位=专业码(meter_major);器具名=用途码(meter_usage);空码=unknown */
    breakdown: Record<string, number>;
  }
}

/** 首页概览统计 */
async function getStatOverview() {
  return requestClient.get<BizStatApi.Overview>('/biz/stat/overview');
}

/** 检定情况汇总报表(按当前用户数据范围 F1 自动过滤) */
async function getVerificationReport(params: Recordable<any>) {
  return requestClient.get<BizStatApi.VerificationReportRow[]>(
    '/biz/stat/verification-report',
    { params },
  );
}

/** 检定台账明细分页(状态/专业/用途/辖区/日期筛选,F1 数据范围自动过滤) */
async function getVerificationLedger(params: Recordable<any>) {
  return requestClient.get('/biz/stat/ledger', { params });
}

/** 检定台账导出 Excel(同筛选;返回 Blob) */
async function exportVerificationLedger(params: Recordable<any>) {
  return requestClient.get<Blob>('/biz/stat/ledger/export', {
    params,
    responseReturn: 'body',
    responseType: 'blob',
  });
}

export {
  exportVerificationLedger,
  getStatOverview,
  getVerificationLedger,
  getVerificationReport,
};
