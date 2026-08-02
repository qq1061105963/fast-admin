<script lang="ts" setup>
import type { TableColumnsType } from 'ant-design-vue';

import { onMounted, reactive, ref } from 'vue';

import { Page } from '@vben/common-ui';

import { Button, Card, DatePicker, Input, message, Select, Table, Tag } from 'ant-design-vue';

import { exportVerificationLedger, getVerificationLedger } from '#/api/biz/stat';
import { listDictDataByType } from '#/api/system/dict';

const { RangePicker } = DatePicker;

/** 明细状态(dict:delegate_detail_status) */
const STATUS_OPTIONS = [
  { color: 'success', label: '已完检', value: 'completed' },
  { color: 'processing', label: '已受理', value: 'accepted' },
  { color: 'default', label: '已收货', value: 'received' },
  { color: 'default', label: '已派岗', value: 'assigned' },
  { color: 'error', label: '已退回', value: 'returned' },
];
/** 计量确认结论(dict:verify_conclusion) */
const CONFM_OPTIONS = [
  { color: 'success', label: '合格', value: 'qualified' },
  { color: 'warning', label: '限用', value: 'limited' },
  { color: 'warning', label: '准用', value: 'permitted' },
  { color: 'error', label: '不合格', value: 'unqualified' },
];

function tagOf(opts: any[], v?: string) {
  return opts.find((o) => o.value === v);
}

const filters = reactive<{
  area?: string;
  profCode?: string;
  type?: string;
  usageCode?: string;
}>({});
const range = ref<[string, string] | undefined>();

const loading = ref(false);
const exporting = ref(false);
const rows = ref<any[]>([]);
const total = ref(0);
const pageState = reactive({ current: 1, pageSize: 20 });

/** 专业/用途 字典 码→名 */
const majorMap = ref<Record<string, string>>({});
const usageMap = ref<Record<string, string>>({});
const majorOptions = ref<Array<{ label: string; value: string }>>([]);
const usageOptions = ref<Array<{ label: string; value: string }>>([]);

const columns: TableColumnsType = [
  { title: '委托单号', dataIndex: 'orderNo', width: 150, fixed: 'left', ellipsis: true },
  { title: '使用单位', dataIndex: 'orgName', width: 180, ellipsis: true },
  { title: '辖区', dataIndex: 'areaCode', width: 90 },
  { title: '器具名称', dataIndex: 'meterName', width: 140, ellipsis: true },
  { title: '型号', dataIndex: 'model', width: 110, ellipsis: true },
  { title: '测量范围', dataIndex: 'meaRange', width: 160, ellipsis: true },
  { title: '出厂编号', dataIndex: 'facCode', width: 120, ellipsis: true },
  { title: '专业', dataIndex: 'profCode', key: 'profCode', width: 110, ellipsis: true },
  { title: '用途', dataIndex: 'usageCode', key: 'usageCode', width: 110, ellipsis: true },
  { title: '检定机构', dataIndex: 'veriOrgName', width: 160, ellipsis: true },
  { title: '证书编号', dataIndex: 'certiNo', width: 150, ellipsis: true },
  { title: '明细状态', dataIndex: 'detailStatus', key: 'detailStatus', width: 90 },
  { title: '确认结论', dataIndex: 'confmConclusion', key: 'confmConclusion', width: 90 },
  { title: '完检日期', dataIndex: 'caliCpltDate', key: 'caliCpltDate', width: 120 },
  { title: '有效期', dataIndex: 'validDate', key: 'validDate', width: 120 },
];

function queryParams() {
  return {
    type: filters.type,
    profCode: filters.profCode,
    usageCode: filters.usageCode,
    area: filters.area || undefined,
    startDate: range.value?.[0],
    endDate: range.value?.[1],
  };
}

async function load() {
  loading.value = true;
  try {
    const res: any = await getVerificationLedger({
      ...queryParams(),
      page: pageState.current,
      pageSize: pageState.pageSize,
    });
    rows.value = res?.items || [];
    total.value = res?.total || 0;
  } finally {
    loading.value = false;
  }
}

function onSearch() {
  pageState.current = 1;
  load();
}

function onTableChange(pag: any) {
  pageState.current = pag.current;
  pageState.pageSize = pag.pageSize;
  load();
}

async function onExport() {
  const hide = message.loading({
    content: '正在导出检定台账...',
    duration: 0,
    key: 'ledger_export',
  });
  try {
    exporting.value = true;
    const blob = (await exportVerificationLedger(queryParams())) as unknown as Blob;
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `检定台账_${Date.now()}.xlsx`;
    document.body.append(a);
    a.click();
    a.remove();
    URL.revokeObjectURL(url);
    message.success({ content: '导出成功', key: 'ledger_export' });
  } catch {
    hide();
  } finally {
    exporting.value = false;
  }
}

function dateText(v?: string) {
  return v ? String(v).slice(0, 10) : '-';
}

onMounted(async () => {
  const [major, usage] = await Promise.all([
    listDictDataByType('meter_major').catch(() => []),
    listDictDataByType('meter_usage').catch(() => []),
  ]);
  major.forEach((d) => {
    majorMap.value[d.dictValue] = d.dictLabel;
    majorOptions.value.push({ label: d.dictLabel, value: d.dictValue });
  });
  usage.forEach((d) => {
    usageMap.value[d.dictValue] = d.dictLabel;
    usageOptions.value.push({ label: d.dictLabel, value: d.dictValue });
  });
  await load();
});
</script>

<template>
  <Page auto-content-height>
    <Card :bordered="false">
      <div class="mb-4 flex flex-wrap items-center gap-3">
        <Select
          v-model:value="filters.type"
          :options="STATUS_OPTIONS"
          allow-clear
          class="w-36"
          placeholder="明细状态"
        />
        <Select
          v-model:value="filters.profCode"
          :options="majorOptions"
          allow-clear
          show-search
          option-filter-prop="label"
          class="w-40"
          placeholder="专业"
        />
        <Select
          v-model:value="filters.usageCode"
          :options="usageOptions"
          allow-clear
          show-search
          option-filter-prop="label"
          class="w-40"
          placeholder="用途"
        />
        <Input v-model:value="filters.area" allow-clear class="w-32" placeholder="辖区码前缀" />
        <RangePicker
          v-model:value="range"
          value-format="YYYY-MM-DD"
          :placeholder="['完检开始', '完检结束']"
        />
        <Button type="primary" :loading="loading" @click="onSearch">查询</Button>
        <Button :loading="exporting" @click="onExport">导出</Button>
        <span class="text-muted-foreground text-xs">
          数据范围按当前账号自动过滤(超管全部 / 监管本辖区 / 单位本机构)
        </span>
      </div>

      <Table
        :columns="columns"
        :data-source="rows"
        :loading="loading"
        :pagination="{
          current: pageState.current,
          pageSize: pageState.pageSize,
          total,
          showSizeChanger: true,
          showTotal: (t: number) => `共 ${t} 条`,
          size: 'small',
        }"
        row-key="id"
        size="small"
        bordered
        :scroll="{ x: 'max-content', y: 480 }"
        @change="onTableChange"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'profCode'">
            {{ majorMap[record.profCode] ?? record.profCode ?? '-' }}
          </template>
          <template v-else-if="column.key === 'usageCode'">
            {{ usageMap[record.usageCode] ?? record.usageCode ?? '-' }}
          </template>
          <template v-else-if="column.key === 'detailStatus'">
            <Tag
              v-if="tagOf(STATUS_OPTIONS, record.detailStatus)"
              :color="tagOf(STATUS_OPTIONS, record.detailStatus).color"
            >
              {{ tagOf(STATUS_OPTIONS, record.detailStatus).label }}
            </Tag>
            <span v-else>{{ record.detailStatus ?? '-' }}</span>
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
          <template v-else-if="column.key === 'caliCpltDate'">
            {{ dateText(record.caliCpltDate) }}
          </template>
          <template v-else-if="column.key === 'validDate'">
            {{ dateText(record.validDate) }}
          </template>
        </template>
      </Table>
    </Card>
  </Page>
</template>
