<script lang="ts" setup>
import type { UploadProps } from 'ant-design-vue';

import type { MeterImportResult } from '#/api/biz/meter';

import { ref } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';

import {
  Alert,
  Button,
  message,
  Table,
  Upload,
  UploadDragger,
} from 'ant-design-vue';

import { downloadImportTemplate, importMeters } from '#/api/biz/meter';

const emit = defineEmits<{ success: [] }>();

const uploading = ref(false);
const result = ref<MeterImportResult>();

async function onDownloadTemplate() {
  try {
    const blob = (await downloadImportTemplate()) as unknown as Blob;
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `器具导入模板_${Date.now()}.xlsx`;
    document.body.append(a);
    a.click();
    a.remove();
    URL.revokeObjectURL(url);
  } catch {
    message.error('模板下载失败');
  }
}

/** 拦截默认上传,改为手动调用导入接口 */
const beforeUpload: UploadProps['beforeUpload'] = async (file) => {
  uploading.value = true;
  result.value = undefined;
  try {
    result.value = await importMeters(file as unknown as File);
    const r = result.value;
    if (r.success > 0) {
      message.success(`导入成功 ${r.success} 条`);
      emit('success');
    } else {
      message.warning('没有新增数据,请查看下方明细');
    }
  } finally {
    uploading.value = false;
  }
  return false; // 阻止 antd 自带上传
};

const skipCols = [
  { title: '自编号', dataIndex: 'devCode', key: 'devCode' },
  { title: '名称', dataIndex: 'name', key: 'name' },
  { title: '原因', dataIndex: 'reason', key: 'reason' },
];

const [Drawer] = useVbenDrawer({
  footer: false,
  onOpenChange(isOpen) {
    if (isOpen) result.value = undefined;
  },
});
</script>

<template>
  <Drawer title="批量导入器具" class="w-[680px]">
    <div class="flex flex-col gap-4">
      <Alert
        type="info"
        show-icon
        message="导入说明"
        description="1) 先下载模板,按列填写;2) 项别/种别/状态填中文名,系统自动反查编码;3) 同机构自编号重复将跳过。"
      />

      <div>
        <Button @click="onDownloadTemplate">下载导入模板</Button>
      </div>

      <Upload :before-upload="beforeUpload" :show-upload-list="false" accept=".xlsx,.xls">
        <UploadDragger :disabled="uploading">
          <p class="ant-upload-text">
            {{ uploading ? '正在导入...' : '点击或拖拽 Excel 文件到此处上传' }}
          </p>
          <p class="ant-upload-hint text-muted-foreground text-xs">
            支持 .xlsx / .xls
          </p>
        </UploadDragger>
      </Upload>

      <template v-if="result">
        <div class="flex flex-wrap gap-4 text-sm">
          <span>总行数:<b>{{ result.total }}</b></span>
          <span class="text-success">成功:<b>{{ result.success }}</b></span>
          <span class="text-warning">跳过:<b>{{ result.skipped }}</b></span>
          <span class="text-error">失败:<b>{{ result.fail }}</b></span>
        </div>
        <Table
          v-if="result.skippedDetail && result.skippedDetail.length > 0"
          :columns="skipCols"
          :data-source="result.skippedDetail"
          :pagination="false"
          row-key="devCode"
          size="small"
          :scroll="{ y: 240 }"
        />
      </template>
    </div>
  </Drawer>
</template>
