<script lang="ts" setup>
import { ref } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';

import { Input, message, Select, Table } from 'ant-design-vue';

import { bindOrgRelations, getSelectableOrgs } from '#/api/biz/org-relation';

import { REL_TYPE_OPTIONS } from '../data';

interface DrawerCtx {
  onRefresh?: () => void;
}

let onRefresh: (() => void) | undefined;

const relType = ref<string>('instit');
const submitting = ref(false);

const loading = ref(false);
const rows = ref<any[]>([]);
const searchName = ref('');
const selectedKeys = ref<string[]>([]);

const columns = [
  { title: '机构名称', dataIndex: 'org_name', ellipsis: true },
  { title: '信用代码', dataIndex: 'org_code', width: 180, ellipsis: true },
  { title: '行政区域', dataIndex: 'area_code', width: 100 },
];

async function loadSelectable() {
  loading.value = true;
  try {
    rows.value = (await getSelectableOrgs(searchName.value || undefined)) || [];
  } finally {
    loading.value = false;
  }
}

function onSelectChange(keys: string[]) {
  selectedKeys.value = keys;
}

async function onSubmit() {
  if (selectedKeys.value.length === 0) {
    message.warning('请至少勾选一个机构');
    return;
  }
  submitting.value = true;
  try {
    await bindOrgRelations(selectedKeys.value, relType.value);
    message.success(`已绑定 ${selectedKeys.value.length} 个审批单位`);
    onRefresh?.();
    drawerApi.close();
  } finally {
    submitting.value = false;
  }
}

const [Drawer, drawerApi] = useVbenDrawer({
  onConfirm: onSubmit,
  async onOpenChange(isOpen) {
    if (!isOpen) return;
    onRefresh = drawerApi.getData<DrawerCtx>()?.onRefresh;
    relType.value = 'instit';
    searchName.value = '';
    selectedKeys.value = [];
    await loadSelectable();
  },
});
</script>

<template>
  <Drawer title="添加审批单位" class="w-[760px]" confirm-text="确认绑定">
    <div class="flex flex-col gap-3">
      <div class="flex items-center gap-3">
        <span class="w-20 text-right">关系类型</span>
        <Select
          v-model:value="relType"
          :options="REL_TYPE_OPTIONS"
          class="w-48"
        />
        <Input.Search
          v-model:value="searchName"
          allow-clear
          class="ml-auto w-60"
          placeholder="按机构名称搜索"
          @search="loadSelectable"
        />
      </div>
      <div class="text-muted-foreground text-xs">
        仅列出已审核通过、且尚未绑定的检定/监管机构;已选 {{ selectedKeys.length }} 个。
      </div>
      <Table
        :columns="columns"
        :data-source="rows"
        :loading="loading"
        :pagination="{ pageSize: 10, showSizeChanger: true, size: 'small' }"
        :row-selection="{
          selectedRowKeys: selectedKeys,
          preserveSelectedRowKeys: true,
          onChange: onSelectChange,
        }"
        row-key="org_id"
        size="small"
        :scroll="{ y: 380 }"
      />
    </div>
  </Drawer>
</template>
