import { beforeEach, describe, expect, it, vi } from 'vitest';

import { requestClient } from '#/api/request';

import { confirmProcess, deleteCreationDraft, getQuotePreviewPage } from './quote';

vi.mock('#/api/request', () => ({
  requestClient: {
    delete: vi.fn(),
    get: vi.fn(),
    post: vi.fn(),
    put: vi.fn(),
  },
}));

describe('quote drawing preview API', () => {
  beforeEach(() => vi.clearAllMocks());

  it('reads a controlled JPEG page instead of the original PDF endpoint', () => {
    getQuotePreviewPage('task-1', 2);

    expect(requestClient.get).toHaveBeenCalledWith('/estimation/quote/task-1/preview/2', {
      responseReturn: 'body',
      responseType: 'blob',
    });
  });

  it('uses the scoped creation compensation endpoint', () => {
    deleteCreationDraft('task-1');

    expect(requestClient.delete).toHaveBeenCalledWith('/estimation/quote/task-1/creation-draft');
  });

  it('confirms the selected process scheme through the scoped task endpoint', () => {
    confirmProcess('task-1', 'scheme-1');

    expect(requestClient.post).toHaveBeenCalledWith(
      '/estimation/quote/task-1/scheme/scheme-1/process-confirm',
    );
  });
});
