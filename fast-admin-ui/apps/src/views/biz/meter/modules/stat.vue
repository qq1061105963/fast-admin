<script lang="ts" setup>
import { ref } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';

import { Spin, Table } from 'ant-design-vue';

import { getMeterStat } from '#/api/biz/meter';

const loading = ref(false);
const total = ref(0);
const byStatus = ref<Array<{ count: number; label: string }>>([]);
const byStrg = ref<Array<{ count: number; label: string }>>([]);
const byCategory = ref<Array<{ count: number; label: string }>>([]);

const cols = [
  { title: '分类', dataIndex: 'label', key: 'label' },
  { title: '数量', dataIndex: 'count', key: 'count', width: 120 },
];

const [Drawer, drawerApi] = useVbenDrawer({
  footer: false,
  class: 'w-[640px]',
  async onOpenChange(isOpen) {
    if (!isOpen) return;
    loading.value = true;
    try {
      const d = await getMeterStat();
      total.value = d.total;
      byStatus.value = d.byStatus || [];
      byStrg.value = d.byStrg || [];
      byCategory.value = d.byCategory || [];
    } finally {
      loading.value = false;
    }
  },
});
</script>

<template>
  <Drawer title="台账统计">
    <Spin :spinning="loading">
      <div class="bg-primary/5 mb-4 rounded-lg p-4">
        <span class="text-muted-foreground text-sm">器具总数(当前数据范围)</span>
        <div class="text-3xl font-semibold">{{ total.toLocaleString() }}</div>
      </div>
      <div class="mb-2 font-medium">按流转状态</div>
      <Table
        :columns="cols"
        :data-source="byStatus"
        :pagination="false"
        row-key="label"
        size="small"
        class="mb-4"
      />
      <div class="mb-2 font-medium">按强检判定</div>
      <Table
        :columns="cols"
        :data-source="byStrg"
        :pagination="false"
        row-key="label"
        size="small"
        class="mb-4"
      />
      <div class="mb-2 font-medium">按项别(前15)</div>
      <Table
        :columns="cols"
        :data-source="byCategory"
        :pagination="false"
        row-key="label"
        size="small"
      />
    </Spin>
  </Drawer>
</template>
