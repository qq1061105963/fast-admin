import type { SystemFileApi } from '#/api/system/file';

import { describe, expect, expectTypeOf, it, vi } from 'vitest';

import { useColumns } from './data';

function operationOptions() {
  const column = useColumns(vi.fn())?.find((item) => item.field === 'operation') as any;
  return column.cellRender.options as Array<{
    authCode?: string;
    code: string;
  }>;
}

describe('system file list contract', () => {
  it('only displays fields provided by the safe list projection', () => {
    const fields = useColumns(vi.fn())?.map((item) => item.field);

    expect(fields).not.toContain('bizId');
    expect(fields).toEqual(
      expect.arrayContaining([
        'originalName',
        'size',
        'ext',
        'contentType',
        'storageType',
        'bizType',
        'createdAt',
      ]),
    );
  });

  it('keeps download and delete without exposing preview', () => {
    const options = operationOptions();

    expect(options.map((item) => item.code)).toEqual(['download', 'delete']);
    expect(options).toEqual(
      expect.arrayContaining([
        expect.objectContaining({
          authCode: 'system:file:download',
          code: 'download',
        }),
        expect.objectContaining({
          authCode: 'system:file:delete',
          code: 'delete',
        }),
      ]),
    );
  });

  it('keeps list and upload responses on their minimal safe contracts', () => {
    expectTypeOf<SystemFileApi.FileListItem>().not.toHaveProperty('url');
    expectTypeOf<SystemFileApi.FileListItem>().not.toHaveProperty('bizId');
    expectTypeOf<SystemFileApi.FileListItem>().not.toHaveProperty('configId');
    expectTypeOf<SystemFileApi.FileListItem>().not.toHaveProperty('storageKey');

    expectTypeOf<SystemFileApi.FileUploadResult>().toHaveProperty('id').toEqualTypeOf<string>();
    expectTypeOf<SystemFileApi.FileUploadResult>()
      .toHaveProperty('url')
      .toEqualTypeOf<string | undefined>();
    expectTypeOf<SystemFileApi.FileUploadResult>().not.toHaveProperty('bizId');
    expectTypeOf<SystemFileApi.FileUploadResult>().not.toHaveProperty('configId');
    expectTypeOf<SystemFileApi.FileUploadResult>().not.toHaveProperty('storageKey');
  });
});
