import type { EstimationMasterApi } from './master';

import { beforeEach, describe, expect, it, vi } from 'vitest';

import { requestClient } from '#/api/request';

import { getMasterPage } from './master';

vi.mock('#/api/request', () => ({
  requestClient: {
    get: vi.fn(),
  },
}));

describe('estimation master page API', () => {
  beforeEach(() => vi.clearAllMocks());

  it('supports the safe history row projection on the shared page endpoint', () => {
    getMasterPage<EstimationMasterApi.HistoryPartRow>('history', { page: 1, pageSize: 20 });

    expect(requestClient.get).toHaveBeenCalledWith('/estimation/master/history', {
      params: { page: 1, pageSize: 20 },
    });
  });
});
