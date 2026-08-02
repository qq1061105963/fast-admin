<script lang="ts" setup>
import type { BizOrgRelationApi } from '#/api/biz/org-relation';

import { onMounted, ref } from 'vue';

import { Page, useVbenDrawer } from '@vben/common-ui';

import { Button, Input, message, Modal, Select, Table, Tag } from 'ant-design-vue';

import { getMyRelations, unbindOrgRelations } from '#/api/biz/org-relation';

import { REL_TYPE_OPTIONS, relTypeTag } from './data';
import Add from './modules/add.vue';

// 审批单位管理(使用单位):维护"我的审批单位/检定机构"。后端 applyOrgId=当前登录机构,天然隔离。
const loading = ref(false);
const rows = ref<BizOrgRelationApi.OrgRelation[]>([]);
const relType = ref<string | undefined>();
const searchName = ref('');
const selectedKeys = ref<string[]>([]);

const columns = [
  { title: '机构名称', dataIndex: 'orgName', ellipsis: true },
  { title: '信用代码', dataIndex: 'orgCode', width: 180, ellipsis: true },
  { title: '行政区域', dataIndex: 'areaCode', width: 100 },
  { title: '关系类型', dataIndex: 'relType', key: 'relType', width: 110 },
  { title: '备注', dataIndex: 'remarks', ellipsis: true },
];

async function load() {
  loading.value = true;
  try {
    rows.value =
      (await getMyRelations({
        relType: relType.value,
        orgName: searchName.value || undefined,
      })) || [];
    selectedKeys.value = [];
  } finally {
    loading.value = false;
  }
}

function onSelectChange(keys: Array<number | string>) {
  selectedKeys.value = keys.map(String);
}

function cellValue(
  record: Record<string, any>,
  dataIndex?: number | readonly (number | string)[] | string,
) {
  if (dataIndex === undefined) return '-';
  let value: any = record;
  if (Array.isArray(dataIndex)) {
    for (const key of dataIndex) value = value?.[key];
  } else {
    value = record[dataIndex as number | string];
  }
  return value ?? '-';
}

const [AddDrawer, addDrawerApi] = useVbenDrawer({
  connectedComponent: Add,
  destroyOnClose: true,
});

function onAdd() {
  addDrawerApi.setData({ onRefresh: load }).open();
}

function onUnbind(ids: string[], label: string) {
  if (ids.length === 0) {
    message.warning('请先勾选要解绑的审批单位');
    return;
  }
  Modal.confirm({
    title: '确认解绑?',
    content: label,
    okType: 'danger',
    okText: '解绑',
    onOk: async () => {
      await unbindOrgRelations(ids);
      message.success('已解绑');
      await load();
    },
  });
}

onMounted(load);
</script>

<template>
  <Page auto-content-height>
    <AddDrawer />
    <div class="bg-card mb-2 flex items-center gap-3 rounded-md p-3">
      <Select
        v-model:value="relType"
        :options="REL_TYPE_OPTIONS"
        allow-clear
        class="w-40"
        placeholder="关系类型"
        @change="load"
      />
      <Input.Search
        v-model:value="searchName"
        allow-clear
        class="w-64"
        placeholder="按机构名称搜索"
        @search="load"
      />
      <div class="ml-auto flex gap-2">
        <Button type="primary" @click="onAdd">添加审批单位</Button>
        <Button
          danger
          :disabled="selectedKeys.length === 0"
          @click="onUnbind(selectedKeys, `选中 ${selectedKeys.length} 个审批单位`)"
        >
          批量解绑{{ selectedKeys.length > 0 ? `(${selectedKeys.length})` : '' }}
        </Button>
      </div>
    </div>

    <Table
      :columns="columns"
      :data-source="rows"
      :loading="loading"
      :pagination="{ pageSize: 15, showSizeChanger: true, size: 'small' }"
      :row-selection="{
        selectedRowKeys: selectedKeys,
        preserveSelectedRowKeys: true,
        onChange: onSelectChange,
      }"
      row-key="id"
      size="small"
    >
      <template #bodyCell="{ column, record }">
        <template v-if="column.key === 'relType'">
          <Tag v-if="relTypeTag(record.relType)" :color="relTypeTag(record.relType)?.color">
            {{ relTypeTag(record.relType)?.label }}
          </Tag>
          <span v-else>{{ record.relType ?? '-' }}</span>
        </template>
        <template v-else>
          {{ cellValue(record, column.dataIndex) }}
        </template>
      </template>
    </Table>
  </Page>
</template>
