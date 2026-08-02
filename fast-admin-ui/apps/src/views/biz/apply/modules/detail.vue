<script lang="ts" setup>
import type { BizApplyApi } from '#/api/biz/apply';

import { computed, ref } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';

import {
  Button,
  Descriptions,
  DescriptionsItem,
  Input,
  message,
  Popconfirm,
  Table,
  Tag,
} from 'ant-design-vue';

import { auditApply, confirmStrg, getApplyItems } from '#/api/biz/apply';

import { APPLY_AUDIT_OPTIONS, STRG_RESULT_OPTIONS } from '../data';

interface DrawerCtx {
  onRefresh?: () => void;
  record: BizApplyApi.BizApply;
}

const data = ref<BizApplyApi.BizApply>();
const itemList = ref<BizApplyApi.BizApplyItem[]>([]);
const loading = ref(false);
const acting = ref(false);
const opinion = ref('');
let onRefresh: (() => void) | undefined;

const statusTag = computed(() =>
  APPLY_AUDIT_OPTIONS.find((o) => o.value === data.value?.auditStatus),
);
// 未审核态(可审核):pending/auditing/null
const canAudit = computed(() =>
  ['', 'auditing', null, 'pending', undefined].includes(data.value?.auditStatus as any),
);

function tagOf(opts: any[], v?: string) {
  return opts.find((o) => o.value === v);
}
function show(v: any) {
  return v === null || v === undefined || v === '' ? '-' : v;
}

const itemColumns = [
  { title: '器具名称', dataIndex: 'meterName', key: 'meterName', width: 160, ellipsis: true },
  { title: '型号', dataIndex: 'meterModel', key: 'meterModel', width: 110, ellipsis: true },
  { title: '出厂编号', dataIndex: 'meterFacCode', key: 'meterFacCode', width: 130, ellipsis: true },
  { title: '审批状态', dataIndex: 'auditStatus', key: 'auditStatus', width: 100 },
  { title: '强检确认', dataIndex: 'strgResult', key: 'strgResult', width: 110 },
  { title: '操作', key: 'op', width: 160 },
];

async function reload() {
  if (!data.value?.id) return;
  loading.value = true;
  try {
    itemList.value = (await getApplyItems(data.value.id)) || [];
  } finally {
    loading.value = false;
  }
}

async function onAudit(result: 'passed' | 'rejected_or_cancelled') {
  if (!data.value?.id) return;
  acting.value = true;
  try {
    await auditApply({
      id: data.value.id,
      auditStatus: result,
      opinion: opinion.value || undefined,
    });
    message.success(result === 'passed' ? '审核通过' : '已驳回');
    onRefresh?.();
    drawerApi.close();
  } catch {
    /* 全局拦截已提示 */
  } finally {
    acting.value = false;
  }
}

async function onConfirmStrg(item: Record<string, any>, strg: string) {
  if (!item.id) return;
  acting.value = true;
  try {
    await confirmStrg({ itemId: item.id, strgResult: strg });
    message.success('已确认');
    await reload();
  } catch {
    /* 全局拦截已提示 */
  } finally {
    acting.value = false;
  }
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

const [Drawer, drawerApi] = useVbenDrawer({
  footer: false,
  async onOpenChange(isOpen) {
    if (!isOpen) return;
    const ctx = drawerApi.getData<DrawerCtx>();
    data.value = ctx?.record;
    onRefresh = ctx?.onRefresh;
    opinion.value = '';
    itemList.value = [];
    await reload();
  },
});
</script>

<template>
  <Drawer title="强检申请详情" class="w-[900px]">
    <Descriptions v-if="data" :column="2" bordered size="small" :label-style="{ width: '110px' }">
      <DescriptionsItem label="申请单号">{{ show(data.applyNo) }}</DescriptionsItem>
      <DescriptionsItem label="审核状态">
        <Tag v-if="statusTag" :color="statusTag.color">{{ statusTag.label }}</Tag>
        <span v-else>{{ show(data.auditStatus) }}</span>
      </DescriptionsItem>
      <DescriptionsItem label="申请人">{{ show(data.applyPeo) }}</DescriptionsItem>
      <DescriptionsItem label="申请日期">{{ show(data.applyDate) }}</DescriptionsItem>
      <DescriptionsItem label="机构受理人">{{ show(data.institPeo) }}</DescriptionsItem>
      <DescriptionsItem label="受理日期">{{ show(data.institDate) }}</DescriptionsItem>
      <DescriptionsItem label="检定地点">{{ show(data.inspeLocation) }}</DescriptionsItem>
      <DescriptionsItem label="发起人">{{ show(data.originator) }}</DescriptionsItem>
      <DescriptionsItem label="审核意见" :span="2">{{ show(data.opinion) }}</DescriptionsItem>
      <DescriptionsItem label="备注" :span="2">{{ show(data.remarks) }}</DescriptionsItem>
    </Descriptions>

    <!-- 审核动作 -->
    <div v-if="canAudit" class="my-3 rounded border border-dashed p-3">
      <div class="mb-2 text-sm font-medium">单步审核</div>
      <Input v-model:value="opinion" placeholder="审核意见(可选)" class="mb-2" allow-clear />
      <div class="flex gap-2">
        <Popconfirm title="确认通过该申请?" @confirm="onAudit('passed')">
          <Button type="primary" :loading="acting">通过</Button>
        </Popconfirm>
        <Popconfirm title="确认驳回该申请?" @confirm="onAudit('rejected_or_cancelled')">
          <Button danger :loading="acting">驳回</Button>
        </Popconfirm>
      </div>
    </div>

    <div class="mb-2 mt-3 font-medium">器具明细({{ itemList.length }})</div>
    <Table
      :columns="itemColumns"
      :data-source="itemList"
      :loading="loading"
      :pagination="false"
      row-key="id"
      size="small"
      :scroll="{ y: 320 }"
    >
      <template #bodyCell="{ column, record }">
        <template v-if="column.key === 'auditStatus'">
          <Tag
            v-if="tagOf(APPLY_AUDIT_OPTIONS, record.auditStatus)"
            :color="tagOf(APPLY_AUDIT_OPTIONS, record.auditStatus).color"
          >
            {{ tagOf(APPLY_AUDIT_OPTIONS, record.auditStatus).label }}
          </Tag>
          <span v-else>-</span>
        </template>
        <template v-else-if="column.key === 'strgResult'">
          <Tag
            v-if="tagOf(STRG_RESULT_OPTIONS, record.strgResult)"
            :color="tagOf(STRG_RESULT_OPTIONS, record.strgResult).color"
          >
            {{ tagOf(STRG_RESULT_OPTIONS, record.strgResult).label }}
          </Tag>
          <span v-else>-</span>
        </template>
        <template v-else-if="column.key === 'op'">
          <div class="flex gap-1">
            <Button
              size="small"
              type="link"
              :loading="acting"
              @click="onConfirmStrg(record, 'compulsory')"
            >
              强检
            </Button>
            <Button
              size="small"
              type="link"
              :loading="acting"
              @click="onConfirmStrg(record, 'non_compulsory')"
            >
              非强检
            </Button>
          </div>
        </template>
        <template v-else>
          {{ cellValue(record, column.dataIndex) }}
        </template>
      </template>
    </Table>
  </Drawer>
</template>
