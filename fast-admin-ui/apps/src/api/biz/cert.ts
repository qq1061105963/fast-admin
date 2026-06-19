import type { Recordable } from '@vben/types';

import { requestClient } from '#/api/request';

export namespace BizCertApi {
  /** 器具检定证书(一器具多证书) */
  export interface BizCert {
    [key: string]: any;
    id: string;
    meterId?: string;
    fileName?: string;
    certificateUrl?: string;
    fileId?: string;
    createdAt?: string;
  }
}

const BaseUrl = '/biz/cert';

/** 分页查询证书(返回 { items, total }) */
async function getCertPage(params: Recordable<any>) {
  return requestClient.get(BaseUrl, { params });
}

/** 某器具的证书列表 */
async function listCertByMeter(meterId: string) {
  return requestClient.get<BizCertApi.BizCert[]>(`${BaseUrl}/by-meter/${meterId}`);
}

/** 删除证书 */
async function deleteCert(id: string) {
  return requestClient.delete(`${BaseUrl}/${id}`);
}

/** sys_file 上传返回 */
export interface SysFileVo {
  id: string;
  originalName: string;
  url?: string;
  size?: number;
}

/** 上传文件到 sys_file(bizType=meter_cert),返回 SysFile */
async function uploadCertFile(file: File, meterId: string) {
  const form = new FormData();
  form.append('file', file);
  return requestClient.post<SysFileVo>('/system/file/upload', form, {
    params: { bizType: 'meter_cert', bizId: meterId },
    headers: { 'Content-Type': 'multipart/form-data' },
  });
}

/** 创建证书记录(上传 sys_file 后) */
async function addCert(data: {
  certificateUrl?: string;
  fileId: string;
  fileName: string;
  meterId: string;
}) {
  return requestClient.post(BaseUrl, data);
}

/** 下载 sys_file(返回 Blob) */
async function downloadSysFile(fileId: string) {
  return requestClient.get<Blob>(`/system/file/${fileId}/download`, {
    responseReturn: 'body',
    responseType: 'blob',
  });
}

export {
  addCert,
  deleteCert,
  downloadSysFile,
  getCertPage,
  listCertByMeter,
  uploadCertFile,
};
