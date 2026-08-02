<script lang="ts" setup>
import type { BizApplyApi } from '#/api/biz/apply';

import { ref } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';

import { Input, message, Select, Table } from 'ant-design-vue';

import { createApply, getSelectableMeters } from '#/api/biz/apply';
import { getInstitutions } from '#/api/biz/org';

interface DrawerCtx {
  onRefresh?: () => void;
}

let onRefresh: (() => void) | undefined;

// ---------- 表单头 ----------
const institId = ref<string>();
const inspeLocation = ref<string>();
const remarks = ref<string>();
const institOptions = ref<Array<{ label: string; value: string }>>([]);
const submitting = ref(false);

// ---------- 器具选择器 ----------
const meterLoading = ref(false);
const meterRows = ref<any[]>([]);
const meterTotal = ref(0);
const searchName = ref('');
const pageState = ref({ current: 1, pageSize: 10 });
// 跨页保留勾选
const selectedKeys = ref<string[]>([]);

const meterColumns = [
  { title: '器具名称', dataIndex: 'name', width: 160, ellipsis: true },
  { title: '型号', dataIndex: 'model', width: 110, ellipsis: true },
  { title: '出厂编号', dataIndex: 'facCode', width: 130, ellipsis: true },
  { title: '设备编号', dataIndex: 'devCode', width: 130, ellipsis: true },
];

async function loadInstitutions() {
  const list = (await getInstitutions()) || [];
  institOptions.value = list.map((o: any) => ({ label: o.name, value: o.id }));
}

async function loadMeters() {
  meterLoading.value = true;
  try {
    const res: any = await getSelectableMeters({
      name: searchName.value || undefined,
      page: pageState.value.current,
      pageSize: pageState.value.pageSize,
    });
    meterRows.value = res?.items || [];
    meterTotal.value = res?.total || 0;
  } finally {
    meterLoading.value = false;
  }
}

function onSearch() {
  pageState.value.current = 1;
  loadMeters();
}

function onTableChange(pag: any) {
  pageState.value.current = pag.current;
  pageState.value.pageSize = pag.pageSize;
  loadMeters();
}

function onSelectChange(keys: Array<number | string>) {
  selectedKeys.value = keys.map(String);
}

async function onSubmit() {
  if (!institId.value) {
    message.warning('请选择检定机构');
    return;
  }
  if (selectedKeys.value.length === 0) {
    message.warning('请至少勾选一台备案器具');
    return;
  }
  submitting.value = true;
  try {
    const payload: BizApplyApi.ApplyCreate = {
      institId: institId.value,
      inspeLocation: inspeLocation.value,
      remarks: remarks.value,
      meterIds: selectedKeys.value,
    };
    await createApply(payload);
    message.success(`备案登记成功(${selectedKeys.value.length} 台)`);
    onRefresh?.();
    drawerApi.close();
  } catch {
    /* 全局拦截已提示 */
  } finally {
    submitting.value = false;
  }
}

const [Drawer, drawerApi] = useVbenDrawer({
  onConfirm: onSubmit,
  async onOpenChange(isOpen) {
    if (!isOpen) return;
    const ctx = drawerApi.getData<DrawerCtx>();
    onRefresh = ctx?.onRefresh;
    // 重置
    institId.value = undefined;
    inspeLocation.value = undefined;
    remarks.value = undefined;
    searchName.value = '';
    selectedKeys.value = [];
    pageState.value = { current: 1, pageSize: 10 };
    await Promise.all([loadInstitutions(), loadMeters()]);
  },
});
</script>

<template>
  <Drawer title="备案登记" class="w-[860px]" confirm-text="提交登记">
    <div class="flex flex-col gap-3">
      <div class="flex items-center gap-3">
        <span class="w-24 text-right"> <span class="text-red-500">*</span> 检定机构 </span>
        <Select
          v-model:value="institId"
          :options="institOptions"
          class="flex-1"
          show-search
          option-filter-prop="label"
          placeholder="选择已审核通过的检定机构"
        />
      </div>
      <div class="flex items-center gap-3">
        <span class="w-24 text-right">送检方式</span>
        <Input
          v-model:value="inspeLocation"
          allow-clear
          class="flex-1"
          placeholder="可选,如 送检/现场"
        />
      </div>
      <div class="flex items-start gap-3">
        <span class="w-24 pt-1 text-right">备注</span>
        <Input.TextArea
          v-model:value="remarks"
          :rows="2"
          allow-clear
          class="flex-1"
          placeholder="可选"
        />
      </div>

      <div class="mt-2 flex items-center justify-between">
        <span class="font-medium">
          可备案器具
          <span class="text-muted-foreground text-xs">
            (本机构 · 在用 · 强检;已选 {{ selectedKeys.length }} 台)
          </span>
        </span>
        <Input.Search
          v-model:value="searchName"
          allow-clear
          class="w-60"
          placeholder="按器具名称搜索"
          @search="onSearch"
        />
      </div>

      <Table
        :columns="meterColumns"
        :data-source="meterRows"
        :loading="meterLoading"
        :pagination="{
          current: pageState.current,
          pageSize: pageState.pageSize,
          total: meterTotal,
          showSizeChanger: true,
          size: 'small',
        }"
        :row-selection="{
          selectedRowKeys: selectedKeys,
          preserveSelectedRowKeys: true,
          onChange: onSelectChange,
        }"
        row-key="id"
        size="small"
        :scroll="{ y: 360 }"
        @change="onTableChange"
      />
    </div>
  </Drawer>
</template>
