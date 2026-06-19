<script lang="ts" setup>
import type {
  OnActionClickParams,
  VxeTableGridOptions,
} from '#/adapter/vxe-table';
import type { BizCertApi } from '#/api/biz/cert';

import { ref } from 'vue';

import { Page } from '@vben/common-ui';
import { Plus } from '@vben/icons';

import {
  Button,
  Input,
  message,
  Modal as AModal,
  Upload as AUpload,
} from 'ant-design-vue';

import { useVbenVxeGrid } from '#/adapter/vxe-table';
import {
  addCert,
  deleteCert,
  downloadSysFile,
  getCertPage,
  uploadCertFile,
} from '#/api/biz/cert';

import { useColumns, useGridFormSchema } from './data';

const [Grid, gridApi] = useVbenVxeGrid({
  formOptions: {
    schema: useGridFormSchema(),
    submitOnChange: false,
    submitOnEnter: true,
    collapsed: false,
  },
  gridOptions: {
    columns: useColumns(onActionClick),
    height: 'auto',
    keepSource: true,
    proxyConfig: {
      ajax: {
        query: async ({ page }, formValues) => {
          return await getCertPage({
            page: page.currentPage,
            pageSize: page.pageSize,
            ...formValues,
          });
        },
      },
    },
    rowConfig: { keyField: 'id' },
    toolbarConfig: {
      custom: true,
      export: false,
      refresh: true,
      search: true,
      zoom: true,
    },
  } as VxeTableGridOptions<BizCertApi.BizCert>,
});

function onActionClick({ code, row }: OnActionClickParams<BizCertApi.BizCert>) {
  if (code === 'delete') onDelete(row);
  else if (code === 'download') onDownload(row);
}

function saveBlob(blob: Blob, fileName: string) {
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = fileName;
  document.body.append(a);
  a.click();
  a.remove();
  URL.revokeObjectURL(url);
}

async function onDownload(row: BizCertApi.BizCert) {
  if (!row.fileId) {
    message.warning('该证书为历史数据,文件待 E1 物理搬运后才可下载');
    return;
  }
  try {
    const blob = (await downloadSysFile(row.fileId)) as unknown as Blob;
    saveBlob(blob, row.fileName || '证书');
  } catch {
    /* 全局拦截已提示 */
  }
}

function onDelete(row: BizCertApi.BizCert) {
  const hideLoading = message.loading({
    content: `正在删除 ${row.fileName}...`,
    duration: 0,
    key: 'action_process_msg',
  });
  deleteCert(row.id)
    .then(() => {
      message.success({ content: `删除成功`, key: 'action_process_msg' });
      gridApi.query();
    })
    .catch(() => hideLoading());
}

// ---------- 上传证书 ----------
const uploadOpen = ref(false);
const uploadMeterId = ref('');
const uploading = ref(false);

function openUpload() {
  uploadMeterId.value = '';
  uploadOpen.value = true;
}

const beforeUpload = async (file: File) => {
  if (!uploadMeterId.value.trim()) {
    message.warning('请先填写器具ID');
    return false;
  }
  try {
    uploading.value = true;
    const sf = await uploadCertFile(file, uploadMeterId.value.trim());
    await addCert({
      meterId: uploadMeterId.value.trim(),
      fileName: sf.originalName || file.name,
      fileId: sf.id,
      certificateUrl: sf.url,
    });
    message.success('证书上传成功');
    uploadOpen.value = false;
    gridApi.query();
  } catch {
    /* 全局拦截已提示 */
  } finally {
    uploading.value = false;
  }
  return false; // 阻止 antdv 自带上传
};
</script>

<template>
  <Page auto-content-height>
    <Grid table-title="器具证书">
      <template #toolbar-tools>
        <Button type="primary" @click="openUpload">
          <Plus class="size-5" />
          上传证书
        </Button>
      </template>
    </Grid>

    <AModal
      v-model:open="uploadOpen"
      title="上传证书"
      :footer="null"
      width="460px"
    >
      <div class="mb-3">
        <div class="mb-1 text-sm">器具ID(meterId)</div>
        <Input
          v-model:value="uploadMeterId"
          placeholder="该证书所属器具的 KSUID"
          allow-clear
        />
      </div>
      <AUpload
        :before-upload="beforeUpload"
        :show-upload-list="false"
        :disabled="uploading"
        accept=".pdf,.jpg,.jpeg,.png"
      >
        <Button type="primary" :loading="uploading">选择文件并上传</Button>
      </AUpload>
      <div class="text-muted-foreground mt-2 text-xs">
        文件存入 sys_file(bizType=meter_cert),再创建证书记录关联 fileId。
      </div>
    </AModal>
  </Page>
</template>
