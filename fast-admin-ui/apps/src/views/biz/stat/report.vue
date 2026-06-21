<script lang="ts" setup>
import type { BizStatApi } from '#/api/biz/stat';

import { computed, onMounted, ref } from 'vue';

import { Page } from '@vben/common-ui';

import {
  Button,
  Card,
  DatePicker,
  RadioButton,
  RadioGroup,
  Table,
  Tag,
} from 'ant-design-vue';

import { getVerificationReport } from '#/api/biz/stat';
import { listDictDataByType } from '#/api/system/dict';

const { RangePicker } = DatePicker;

type Dimension = BizStatApi.ReportDimension;

const DIMENSIONS: Array<{ label: string; value: Dimension }> = [
  { label: '按辖区', value: 'district' },
  { label: '按单位', value: 'organization' },
  { label: '按器具名称', value: 'meter_name' },
];

const dimension = ref<Dimension>('district');
const range = ref<[string, string] | undefined>();
const loading = ref(false);
const rows = ref<BizStatApi.VerificationReportRow[]>([]);

/** 字典 码→名 映射(meter_major 专业 / meter_usage 用途) */
const majorMap = ref<Record<string, string>>({});
const usageMap = ref<Record<string, string>>({});

/** 当前维度细分用哪个字典:辖区/单位=专业;器具名称=用途 */
const breakdownMap = computed(() =>
  dimension.value === 'meter_name' ? usageMap.value : majorMap.value,
);
const breakdownTitle = computed(() =>
  dimension.value === 'meter_name' ? '用途细分' : '专业细分',
);
const firstColTitle = computed(() => {
  switch (dimension.value) {
    case 'meter_name': {
      return '器具名称';
    }
    case 'organization': {
      return '单位';
    }
    default: {
      return '辖区';
    }
  }
});

/** 数据中出现过的细分码(按字典顺序优先,未知码置后) */
const breakdownCodes = computed<string[]>(() => {
  const set = new Set<string>();
  rows.value.forEach((r) =>
    Object.keys(r.breakdown ?? {}).forEach((c) => set.add(c)),
  );
  const dictOrder = Object.keys(breakdownMap.value);
  return [...set].sort((a, b) => {
    const ia = dictOrder.indexOf(a);
    const ib = dictOrder.indexOf(b);
    if (ia === -1 && ib === -1) return a.localeCompare(b);
    if (ia === -1) return 1;
    if (ib === -1) return -1;
    return ia - ib;
  });
});

function codeLabel(code: string) {
  if (code === 'unknown') return '未分类';
  return breakdownMap.value[code] ?? code;
}

const columns = computed(() => {
  const base: any[] = [
    { title: firstColTitle.value, dataIndex: 'name', key: 'name', width: 180, fixed: 'left' },
    { title: '件数', dataIndex: 'total', key: 'total', width: 90, align: 'right' },
    { title: '合格', dataIndex: 'qualified', key: 'qualified', width: 80, align: 'right' },
    { title: '不合格', dataIndex: 'unqualified', key: 'unqualified', width: 80, align: 'right' },
    { title: '合格率', dataIndex: 'qualificationRate', key: 'rate', width: 90, align: 'right' },
    { title: '站内', dataIndex: 'innerVerify', key: 'innerVerify', width: 80, align: 'right' },
    { title: '站外', dataIndex: 'outerVerify', key: 'outerVerify', width: 80, align: 'right' },
  ];
  const breakdown = breakdownCodes.value.map((code) => ({
    title: codeLabel(code),
    key: `bd_${code}`,
    width: 90,
    align: 'right' as const,
    customRender: ({ record }: any) => record.breakdown?.[code] ?? 0,
  }));
  return breakdown.length > 0
    ? [
        ...base,
        {
          title: breakdownTitle.value,
          children: breakdown,
        },
      ]
    : base;
});

/** 合计行 */
const totals = computed(() => {
  const t = {
    total: 0,
    qualified: 0,
    unqualified: 0,
    innerVerify: 0,
    outerVerify: 0,
    breakdown: {} as Record<string, number>,
  };
  rows.value.forEach((r) => {
    t.total += r.total;
    t.qualified += r.qualified;
    t.unqualified += r.unqualified;
    t.innerVerify += r.innerVerify;
    t.outerVerify += r.outerVerify;
    Object.entries(r.breakdown ?? {}).forEach(([c, n]) => {
      t.breakdown[c] = (t.breakdown[c] ?? 0) + n;
    });
  });
  return t;
});
const totalRate = computed(() =>
  totals.value.total === 0
    ? 0
    : Math.round((totals.value.qualified / totals.value.total) * 10_000) / 100,
);

function rateColor(rate: number) {
  if (rate >= 95) return 'success';
  if (rate >= 80) return 'warning';
  return 'error';
}

async function load() {
  loading.value = true;
  try {
    rows.value = await getVerificationReport({
      dimension: dimension.value,
      startDate: range.value?.[0],
      endDate: range.value?.[1],
    });
  } finally {
    loading.value = false;
  }
}

function onDimensionChange() {
  load();
}

onMounted(async () => {
  const [major, usage] = await Promise.all([
    listDictDataByType('meter_major').catch(() => []),
    listDictDataByType('meter_usage').catch(() => []),
  ]);
  major.forEach((d) => (majorMap.value[d.dictValue] = d.dictLabel));
  usage.forEach((d) => (usageMap.value[d.dictValue] = d.dictLabel));
  await load();
});
</script>

<template>
  <Page auto-content-height>
    <Card :bordered="false">
      <!-- 筛选区 -->
      <div class="mb-4 flex flex-wrap items-center gap-4">
        <RadioGroup
          v-model:value="dimension"
          button-style="solid"
          @change="onDimensionChange"
        >
          <RadioButton
            v-for="d in DIMENSIONS"
            :key="d.value"
            :value="d.value"
          >
            {{ d.label }}
          </RadioButton>
        </RadioGroup>
        <RangePicker
          v-model:value="range"
          value-format="YYYY-MM-DD"
          :placeholder="['完检开始', '完检结束']"
          @change="load"
        />
        <Button type="primary" :loading="loading" @click="load">查询</Button>
        <span class="text-muted-foreground text-xs">
          数据范围按当前账号自动过滤(超管全部 / 监管本辖区 / 单位本机构)
        </span>
      </div>

      <Table
        :columns="columns"
        :data-source="rows"
        :loading="loading"
        :pagination="false"
        row-key="key"
        size="small"
        bordered
        :scroll="{ x: 'max-content', y: 460 }"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'rate'">
            <Tag :color="rateColor(record.qualificationRate)">
              {{ record.qualificationRate }}%
            </Tag>
          </template>
        </template>

        <template #summary>
          <Table.Summary fixed>
            <Table.Summary.Row>
              <Table.Summary.Cell :index="0">
                <span class="font-medium">合计</span>
              </Table.Summary.Cell>
              <Table.Summary.Cell :index="1" align="right">
                {{ totals.total }}
              </Table.Summary.Cell>
              <Table.Summary.Cell :index="2" align="right">
                {{ totals.qualified }}
              </Table.Summary.Cell>
              <Table.Summary.Cell :index="3" align="right">
                {{ totals.unqualified }}
              </Table.Summary.Cell>
              <Table.Summary.Cell :index="4" align="right">
                <Tag :color="rateColor(totalRate)">{{ totalRate }}%</Tag>
              </Table.Summary.Cell>
              <Table.Summary.Cell :index="5" align="right">
                {{ totals.innerVerify }}
              </Table.Summary.Cell>
              <Table.Summary.Cell :index="6" align="right">
                {{ totals.outerVerify }}
              </Table.Summary.Cell>
              <Table.Summary.Cell
                v-for="(code, i) in breakdownCodes"
                :key="code"
                :index="7 + i"
                align="right"
              >
                {{ totals.breakdown[code] ?? 0 }}
              </Table.Summary.Cell>
            </Table.Summary.Row>
          </Table.Summary>
        </template>
      </Table>
    </Card>
  </Page>
</template>
