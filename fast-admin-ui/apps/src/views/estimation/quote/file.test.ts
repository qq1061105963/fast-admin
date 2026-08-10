import { describe, expect, it, vi } from 'vitest';

import {
  createQuoteWithDrawing,
  createUploadLock,
  formatFileSize,
  MAX_DRAWING_SIZE,
  runDrawingUploadAfterConfirmation,
  validateDrawingPdf,
  validateHistoryDrawing,
} from './file';

function drawingFile(content = '%PDF-1.7', name = 'drawing.pdf', type = 'application/pdf') {
  return new File([content], name, { type });
}

function drawingFileWithSize(size: number) {
  const file = drawingFile();
  Object.defineProperty(file, 'size', { value: size });
  return file;
}

describe('drawing PDF validation', () => {
  it('accepts a PDF with matching extension, MIME and signature', async () => {
    await expect(validateDrawingPdf(drawingFile())).resolves.toBeUndefined();
  });

  it('rejects a renamed non-PDF file', async () => {
    await expect(validateDrawingPdf(drawingFile('plain text'))).resolves.toBe(
      '文件内容不是有效的PDF',
    );
  });

  it('rejects invalid extension and MIME', async () => {
    await expect(validateDrawingPdf(drawingFile('%PDF-1.7', 'drawing.txt'))).resolves.toBe(
      '请选择PDF文件',
    );
    await expect(
      validateDrawingPdf(drawingFile('%PDF-1.7', 'drawing.pdf', 'text/plain')),
    ).resolves.toBe('文件MIME类型不是PDF');
    await expect(validateDrawingPdf(drawingFile('%PDF-1.7', 'drawing.pdf', ''))).resolves.toBe(
      '文件MIME类型不是PDF',
    );
  });

  it('accepts exactly 50MB and rejects a file above the business limit', async () => {
    await expect(
      validateDrawingPdf(drawingFileWithSize(MAX_DRAWING_SIZE)),
    ).resolves.toBeUndefined();
    await expect(validateDrawingPdf(drawingFileWithSize(MAX_DRAWING_SIZE + 1))).resolves.toBe(
      'PDF文件不能超过50MB',
    );
  });

  it('formats byte, KB and MB sizes with units', () => {
    expect(formatFileSize(512)).toBe('512 B');
    expect(formatFileSize(2048)).toBe('2.0 KB');
    expect(formatFileSize(2 * 1024 * 1024)).toBe('2.00 MB');
  });
});

describe('drawing upload lock', () => {
  it('rejects a duplicate trigger until the active upload releases the lock', () => {
    const lock = createUploadLock();

    expect(lock.acquire()).toBe(true);
    expect(lock.acquire()).toBe(false);
    lock.release();
    expect(lock.acquire()).toBe(true);
  });
});

describe('existing drawing replacement confirmation', () => {
  it('does not upload when the dangerous replacement confirmation is cancelled', async () => {
    const confirmReplacement = vi.fn().mockResolvedValue(false);
    const upload = vi.fn().mockResolvedValue(undefined);

    await expect(runDrawingUploadAfterConfirmation(true, confirmReplacement, upload)).resolves.toBe(
      false,
    );

    expect(confirmReplacement).toHaveBeenCalledOnce();
    expect(upload).not.toHaveBeenCalled();
  });

  it('uploads exactly once after replacement is confirmed', async () => {
    const confirmReplacement = vi.fn().mockResolvedValue(true);
    const upload = vi.fn().mockResolvedValue(undefined);

    await expect(runDrawingUploadAfterConfirmation(true, confirmReplacement, upload)).resolves.toBe(
      true,
    );

    expect(confirmReplacement).toHaveBeenCalledOnce();
    expect(upload).toHaveBeenCalledOnce();
  });

  it('uploads a first drawing without asking for replacement confirmation', async () => {
    const confirmReplacement = vi.fn().mockResolvedValue(true);
    const upload = vi.fn().mockResolvedValue(undefined);

    await expect(
      runDrawingUploadAfterConfirmation(false, confirmReplacement, upload),
    ).resolves.toBe(true);

    expect(confirmReplacement).not.toHaveBeenCalled();
    expect(upload).toHaveBeenCalledOnce();
  });
});

describe('create quote with required drawing', () => {
  function firstInvocationOrder(value: { mock: { invocationCallOrder: number[] } }) {
    const order = value.mock.invocationCallOrder[0];
    if (order === undefined) throw new Error('expected function to be called');
    return order;
  }

  function actions(overrides: Record<string, unknown> = {}) {
    return {
      attachDrawing: vi.fn().mockResolvedValue(undefined),
      createQuote: vi.fn().mockResolvedValue('task-1'),
      deleteCreationDraft: vi.fn().mockResolvedValue(undefined),
      deleteUnattachedDrawing: vi.fn().mockResolvedValue(undefined),
      uploadDrawing: vi.fn().mockResolvedValue({ id: 'file-1' }),
      ...overrides,
    };
  }

  it('creates, uploads and attaches in strict order without cleanup', async () => {
    const drawing = drawingFile();
    const workflow = actions();

    await expect(createQuoteWithDrawing(drawing, workflow)).resolves.toBe('task-1');

    expect(workflow.createQuote).toHaveBeenCalledOnce();
    expect(workflow.uploadDrawing).toHaveBeenCalledWith(drawing, 'task-1');
    expect(workflow.attachDrawing).toHaveBeenCalledWith('task-1', 'file-1');
    expect(firstInvocationOrder(workflow.createQuote)).toBeLessThan(
      firstInvocationOrder(workflow.uploadDrawing),
    );
    expect(firstInvocationOrder(workflow.uploadDrawing)).toBeLessThan(
      firstInvocationOrder(workflow.attachDrawing),
    );
    expect(workflow.deleteUnattachedDrawing).not.toHaveBeenCalled();
    expect(workflow.deleteCreationDraft).not.toHaveBeenCalled();
  });

  it('does not compensate when task creation itself fails', async () => {
    const failure = new Error('create failed');
    const workflow = actions({ createQuote: vi.fn().mockRejectedValue(failure) });

    await expect(createQuoteWithDrawing(drawingFile(), workflow)).rejects.toBe(failure);

    expect(workflow.uploadDrawing).not.toHaveBeenCalled();
    expect(workflow.deleteCreationDraft).not.toHaveBeenCalled();
  });

  it('deletes the new draft when file upload fails', async () => {
    const failure = new Error('upload failed');
    const workflow = actions({ uploadDrawing: vi.fn().mockRejectedValue(failure) });

    await expect(createQuoteWithDrawing(drawingFile(), workflow)).rejects.toBe(failure);

    expect(workflow.deleteCreationDraft).toHaveBeenCalledWith('task-1');
    expect(workflow.deleteUnattachedDrawing).not.toHaveBeenCalled();
  });

  it('cleans the uploaded file before deleting the draft when attachment fails', async () => {
    const failure = new Error('attach failed');
    const workflow = actions({ attachDrawing: vi.fn().mockRejectedValue(failure) });

    await expect(createQuoteWithDrawing(drawingFile(), workflow)).rejects.toBe(failure);

    expect(workflow.deleteUnattachedDrawing).toHaveBeenCalledWith('task-1', 'file-1');
    expect(workflow.deleteCreationDraft).toHaveBeenCalledWith('task-1');
    expect(firstInvocationOrder(workflow.deleteUnattachedDrawing)).toBeLessThan(
      firstInvocationOrder(workflow.deleteCreationDraft),
    );
  });

  it('reports cleanup failures without hiding the original business failure', async () => {
    const failure = new Error('attach failed');
    const onCleanupFailure = vi.fn();
    const workflow = actions({
      attachDrawing: vi.fn().mockRejectedValue(failure),
      deleteCreationDraft: vi.fn().mockRejectedValue(new Error('task cleanup failed')),
      deleteUnattachedDrawing: vi.fn().mockRejectedValue(new Error('file cleanup failed')),
    });

    await expect(createQuoteWithDrawing(drawingFile(), workflow, onCleanupFailure)).rejects.toBe(
      failure,
    );

    expect(onCleanupFailure).toHaveBeenCalledWith(['drawing', 'task']);
  });
});

describe('history drawing validation', () => {
  it('accepts the PDF, JPEG and PNG formats present in the history samples', async () => {
    await expect(validateHistoryDrawing(drawingFile())).resolves.toBeUndefined();
    await expect(
      validateHistoryDrawing(
        new File([new Uint8Array([255, 216, 255, 224])], 'drawing.jpg', {
          type: 'image/jpeg',
        }),
      ),
    ).resolves.toBeUndefined();
    await expect(
      validateHistoryDrawing(
        new File([new Uint8Array([137, 80, 78, 71, 13, 10, 26, 10])], 'drawing.png', {
          type: 'image/png',
        }),
      ),
    ).resolves.toBeUndefined();
  });

  it('rejects unsupported extensions and renamed image content', async () => {
    await expect(
      validateHistoryDrawing(new File(['plain'], 'drawing.gif', { type: 'image/gif' })),
    ).resolves.toBe('历史图纸仅支持PDF、JPG和PNG');
    await expect(
      validateHistoryDrawing(new File(['plain'], 'drawing.jpg', { type: 'image/jpeg' })),
    ).resolves.toBe('文件内容与历史图纸格式不匹配');
    await expect(
      validateHistoryDrawing(
        new File([new Uint8Array([255, 216, 255, 224])], 'drawing.jpg', { type: '' }),
      ),
    ).resolves.toBe('文件MIME类型与历史图纸格式不匹配');
  });
});
