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
}

/** 首页概览统计 */
async function getStatOverview() {
  return requestClient.get<BizStatApi.Overview>('/biz/stat/overview');
}

export { getStatOverview };
