<script lang="ts" setup>
import type { BizDelegateApi } from '#/api/biz/delegate';

import { computed, ref } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';

import { Descriptions, DescriptionsItem, Table, Tag } from 'ant-design-vue';

import { getDelegateItems } from '#/api/biz/delegate';

import {
  CONFM_OPTIONS,
  DETAIL_STATUS_OPTIONS,
  ORDER_STATUS_OPTIONS,
  RECEIVE_STATUS_OPTIONS,
} from '../data';

const data = ref<BizDelegateApi.BizDelegate>();
const items = ref<BizDelegateApi.BizDelegateItem[]>([]);
const loading = ref(false);

const statusTag = computed(() =>
  ORDER_STATUS_OPTIONS.find((o) => o.value === data.value?.orderStatus),
);

function tagOf(opts: any[], v?: string) {
  return opts.find((o) => o.value === v);
}
function show(v: any) {
  return v === null || v === undefined || v === '' ? '-' : v;
}

const itemColumns = [
  { title: '明细状态', dataIndex: 'detailStatus', key: 'detailStatus', width: 90 },
  { title: '收货', dataIndex: 'receiveStatus', key: 'receiveStatus', width: 80 },
  { title: '确认结论', dataIndex: 'confmConclusion', key: 'confmConclusion', width: 90 },
  { title: '证书编号', dataIndex: 'certiNo', key: 'certiNo', width: 160, ellipsis: true },
  { title: '有效期', dataIndex: 'validDate', key: 'validDate', width: 160 },
  { title: '检校结论原文', dataIndex: 'caliRstText', key: 'caliRstText', ellipsis: true },
];

const [Drawer, drawerApi] = useVbenDrawer({
  footer: false,
  async onOpenChange(isOpen) {
    if (!isOpen) return;
    data.value = drawerApi.getData<BizDelegateApi.BizDelegate>();
    items.value = [];
    if (data.value?.id) {
      loading.value = true;
      try {
        items.value = (await getDelegateItems(data.value.id)) || [];
      } finally {
        loading.value = false;
      }
    }
  },
});
</script>

<template>
  <Drawer title="委托单详情" class="w-[900px]">
    <Descriptions
      v-if="data"
      :column="2"
      bordered
      size="small"
      :label-style="{ width: '110px' }"
    >
      <DescriptionsItem label="委托单号">{{ show(data.orderNo) }}</DescriptionsItem>
      <DescriptionsItem label="使用单位单号">{{ show(data.dOrderNo) }}</DescriptionsItem>
      <DescriptionsItem label="状态">
        <Tag v-if="statusTag" :color="statusTag.color">{{ statusTag.label }}</Tag>
        <span v-else>{{ show(data.orderStatus) }}</span>
      </DescriptionsItem>
      <DescriptionsItem label="送检方式">{{ show(data.inspeLocation) }}</DescriptionsItem>
      <DescriptionsItem label="送检日期">{{ show(data.inspeDate) }}</DescriptionsItem>
      <DescriptionsItem label="受理时间">{{ show(data.acceptTime) }}</DescriptionsItem>
      <DescriptionsItem label="派岗时间">{{ show(data.sendTime) }}</DescriptionsItem>
      <DescriptionsItem label="完成时间">{{ show(data.cpltTime) }}</DescriptionsItem>
      <DescriptionsItem label="数据来源">{{ show(data.whereFrom) }}</DescriptionsItem>
      <DescriptionsItem label="检定部门">{{ show(data.depNumber) }}</DescriptionsItem>
      <DescriptionsItem label="退回原因" :span="2">{{ show(data.refuseReason) }}</DescriptionsItem>
      <DescriptionsItem label="备注" :span="2">{{ show(data.remarks) }}</DescriptionsItem>
    </Descriptions>

    <div class="mb-2 mt-4 font-medium">器具明细({{ items.length }})</div>
    <Table
      :columns="itemColumns"
      :data-source="items"
      :loading="loading"
      :pagination="false"
      row-key="id"
      size="small"
      :scroll="{ y: 360 }"
    >
      <template #bodyCell="{ column, record }">
        <template v-if="column.key === 'detailStatus'">
          <Tag
            v-if="tagOf(DETAIL_STATUS_OPTIONS, record.detailStatus)"
            :color="tagOf(DETAIL_STATUS_OPTIONS, record.detailStatus).color"
          >
            {{ tagOf(DETAIL_STATUS_OPTIONS, record.detailStatus).label }}
          </Tag>
          <span v-else>-</span>
        </template>
        <template v-else-if="column.key === 'receiveStatus'">
          <Tag
            v-if="tagOf(RECEIVE_STATUS_OPTIONS, record.receiveStatus)"
            :color="tagOf(RECEIVE_STATUS_OPTIONS, record.receiveStatus).color"
          >
            {{ tagOf(RECEIVE_STATUS_OPTIONS, record.receiveStatus).label }}
          </Tag>
          <span v-else>-</span>
        </template>
        <template v-else-if="column.key === 'confmConclusion'">
          <Tag
            v-if="tagOf(CONFM_OPTIONS, record.confmConclusion)"
            :color="tagOf(CONFM_OPTIONS, record.confmConclusion).color"
          >
            {{ tagOf(CONFM_OPTIONS, record.confmConclusion).label }}
          </Tag>
          <span v-else>-</span>
        </template>
        <template v-else>
          {{ record[column.dataIndex] ?? '-' }}
        </template>
      </template>
    </Table>
  </Drawer>
</template>
