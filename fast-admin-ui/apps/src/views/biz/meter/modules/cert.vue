<script lang="ts" setup>
import type { BizCertApi } from '#/api/biz/cert';

import { ref } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';

import { message, Table } from 'ant-design-vue';

import { downloadSysFile, listCertByMeter } from '#/api/biz/cert';

const meterName = ref('');
const list = ref<BizCertApi.BizCert[]>([]);
const loading = ref(false);

const columns = [
  { title: '证书文件名', dataIndex: 'fileName', key: 'fileName', ellipsis: true },
  { title: '创建时间', dataIndex: 'createdAt', key: 'createdAt', width: 170 },
  { title: '操作', key: 'op', width: 90 },
];

function saveBlob(blob: Blob, name: string) {
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = name;
  document.body.append(a);
  a.click();
  a.remove();
  URL.revokeObjectURL(url);
}

async function onDownload(row: Record<string, any>) {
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

const [Drawer, drawerApi] = useVbenDrawer({
  footer: false,
  class: 'w-[680px]',
  async onOpenChange(isOpen) {
    if (!isOpen) return;
    const data = drawerApi.getData<{ meterId: string; name?: string }>();
    meterName.value = data?.name || '';
    list.value = [];
    if (data?.meterId) {
      loading.value = true;
      try {
        list.value = (await listCertByMeter(data.meterId)) || [];
      } finally {
        loading.value = false;
      }
    }
  },
});
</script>

<template>
  <Drawer :title="`器具证书${meterName ? ` · ${meterName}` : ''}`">
    <Table
      :columns="columns"
      :data-source="list"
      :loading="loading"
      :pagination="false"
      row-key="id"
      size="small"
    >
      <template #bodyCell="{ column, record }">
        <template v-if="column.key === 'op'">
          <a @click="onDownload(record)">下载</a>
        </template>
      </template>
    </Table>
  </Drawer>
</template>
