export const MAX_DRAWING_SIZE = 50 * 1024 * 1024;

export interface CreateQuoteWithDrawingActions {
  attachDrawing: (taskId: string, fileId: string) => Promise<unknown>;
  createQuote: () => Promise<string>;
  deleteCreationDraft: (taskId: string) => Promise<unknown>;
  deleteUnattachedDrawing: (taskId: string, fileId: string) => Promise<unknown>;
  uploadDrawing: (file: File, taskId: string) => Promise<{ id: string }>;
}

export type CreationCleanupScope = 'drawing' | 'task';

export async function createQuoteWithDrawing(
  file: File,
  actions: CreateQuoteWithDrawingActions,
  onCleanupFailure?: (scopes: CreationCleanupScope[]) => void,
) {
  let taskId: string | undefined;
  let fileId: string | undefined;
  try {
    taskId = await actions.createQuote();
    const uploaded = await actions.uploadDrawing(file, taskId);
    fileId = uploaded.id;
    await actions.attachDrawing(taskId, fileId);
    return taskId;
  } catch (error) {
    const cleanupFailures: CreationCleanupScope[] = [];
    if (taskId && fileId) {
      try {
        await actions.deleteUnattachedDrawing(taskId, fileId);
      } catch {
        cleanupFailures.push('drawing');
      }
    }
    if (taskId) {
      try {
        await actions.deleteCreationDraft(taskId);
      } catch {
        cleanupFailures.push('task');
      }
    }
    if (cleanupFailures.length > 0) onCleanupFailure?.(cleanupFailures);
    throw error;
  }
}

export function createUploadLock() {
  let locked = false;
  return {
    acquire() {
      if (locked) return false;
      locked = true;
      return true;
    },
    release() {
      locked = false;
    },
  };
}

export async function runDrawingUploadAfterConfirmation(
  hasDrawing: boolean,
  confirmReplacement: () => Promise<boolean>,
  upload: () => Promise<unknown>,
) {
  if (hasDrawing && !(await confirmReplacement())) return false;
  await upload();
  return true;
}

export function formatFileSize(size?: number) {
  if (size === undefined || size === null) return '-';
  if (size < 1024) return `${size} B`;
  if (size < 1024 * 1024) return `${(size / 1024).toFixed(1)} KB`;
  return `${(size / 1024 / 1024).toFixed(2)} MB`;
}

export async function validateDrawingPdf(file: File) {
  if (!file.name.toLowerCase().endsWith('.pdf')) return '请选择PDF文件';
  if (!file.type || file.type !== 'application/pdf') return '文件MIME类型不是PDF';
  if (file.size > MAX_DRAWING_SIZE) return 'PDF文件不能超过50MB';
  const signature = new TextDecoder('ascii').decode(await file.slice(0, 5).arrayBuffer());
  if (signature !== '%PDF-') return '文件内容不是有效的PDF';
  return undefined;
}

export async function validateHistoryDrawing(file: File) {
  const name = file.name.toLowerCase();
  const ext = name.slice(name.lastIndexOf('.') + 1);
  if (!['jpeg', 'jpg', 'pdf', 'png'].includes(ext)) return '历史图纸仅支持PDF、JPG和PNG';
  const mimeByExt: Record<string, string> = {
    jpeg: 'image/jpeg',
    jpg: 'image/jpeg',
    pdf: 'application/pdf',
    png: 'image/png',
  };
  if (!file.type || file.type !== mimeByExt[ext]) return '文件MIME类型与历史图纸格式不匹配';
  if (file.size > MAX_DRAWING_SIZE) return '历史图纸不能超过50MB';
  const header = new Uint8Array(await file.slice(0, 8).arrayBuffer());
  const valid =
    (ext === 'pdf' && new TextDecoder('ascii').decode(header.slice(0, 5)) === '%PDF-') ||
    ((ext === 'jpg' || ext === 'jpeg') &&
      header[0] === 255 &&
      header[1] === 216 &&
      header[2] === 255) ||
    (ext === 'png' &&
      [137, 80, 78, 71, 13, 10, 26, 10].every((value, index) => header[index] === value));
  return valid ? undefined : '文件内容与历史图纸格式不匹配';
}
