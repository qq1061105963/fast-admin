<script lang="ts" setup>
import type { BizMeterApi } from '#/api/biz/meter';

import { computed, ref } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';

import { Descriptions, DescriptionsItem, Tag } from 'ant-design-vue';

import type { BizCertApi } from '#/api/biz/cert';

import { downloadSysFile, listCertByMeter } from '#/api/biz/cert';
import { getMeterCategories, getMeterClasses } from '#/api/biz/meter';
import { listDictDataByType } from '#/api/system/dict';

import { STRG_FLAG_OPTIONS, TRANS_STATUS_OPTIONS } from '../data';

const data = ref<BizMeterApi.BizMeter>();
const certs = ref<BizCertApi.BizCert[]>([]);
// 各分类字典 value->label 缓存
const dictMaps = ref<Record<string, Record<string, string>>>({});
// 项别/种别(独立业务表)code->name
const catMap = ref<Record<string, string>>({});
const clsMap = ref<Record<string, string>>({});

const DICTS = [
  'abc_manage_code',
  'meter_major',
  'meter_usage',
  'trace_method',
  'verify_conclusion',
];

function dictLabel(type: string, v?: string) {
  if (!v) return '-';
  return dictMaps.value[type]?.[v] ?? v;
}
function catLabel(v?: string) {
  return v ? (catMap.value[v] ?? v) : '-';
}
function clsLabel(v?: string) {
  return v ? (clsMap.value[v] ?? v) : '-';
}

const transTag = computed(() =>
  TRANS_STATUS_OPTIONS.find((o) => o.value === data.value?.transStatus),
);
const strgTag = computed(() =>
  STRG_FLAG_OPTIONS.find((o) => o.value === data.value?.strgFlag),
);

function show(v: any) {
  return v === null || v === undefined || v === '' ? '-' : v;
}

async function downloadCert(c: BizCertApi.BizCert) {
  if (!c.fileId) return;
  try {
    const blob = (await downloadSysFile(c.fileId)) as unknown as Blob;
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = c.fileName || '证书';
    document.body.append(a);
    a.click();
    a.remove();
    URL.revokeObjectURL(url);
  } catch {
    /* 全局拦截已提示 */
  }
}

const [Drawer, drawerApi] = useVbenDrawer({
  footer: false,
  async onOpenChange(isOpen) {
    if (!isOpen) return;
    data.value = drawerApi.getData<BizMeterApi.BizMeter>();
    certs.value = [];
    if (data.value?.id) {
      listCertByMeter(data.value.id)
        .then((d) => (certs.value = d || []))
        .catch(() => {});
    }
    if (Object.keys(dictMaps.value).length === 0) {
      await Promise.all([
        ...DICTS.map(async (t) => {
          try {
            const list = await listDictDataByType(t);
            dictMaps.value[t] = Object.fromEntries(
              (list || []).map((d: any) => [d.dictValue, d.dictLabel]),
            );
          } catch {
            dictMaps.value[t] = {};
          }
        }),
        getMeterCategories()
          .then((d) => {
            catMap.value = Object.fromEntries(
              (d || []).map((c) => [c.code, c.name]),
            );
          })
          .catch(() => {}),
        getMeterClasses()
          .then((d) => {
            clsMap.value = Object.fromEntries(
              (d || []).map((c) => [c.code, c.name]),
            );
          })
          .catch(() => {}),
      ]);
    }
  },
});
</script>

<template>
  <Drawer title="器具详情" class="w-[780px]">
    <Descriptions
      v-if="data"
      :column="2"
      bordered
      size="small"
      :label-style="{ width: '110px' }"
    >
      <DescriptionsItem label="器具名称" :span="2">
        {{ show(data.name) }}
      </DescriptionsItem>
      <DescriptionsItem label="器具编码">{{ show(data.metCode) }}</DescriptionsItem>
      <DescriptionsItem label="设备编号">{{ show(data.devCode) }}</DescriptionsItem>
      <DescriptionsItem label="出厂编号">{{ show(data.facCode) }}</DescriptionsItem>
      <DescriptionsItem label="型号">{{ show(data.model) }}</DescriptionsItem>
      <DescriptionsItem label="测量范围">{{ show(data.meaRange) }}</DescriptionsItem>
      <DescriptionsItem label="准确度">{{ show(data.accuracy) }}</DescriptionsItem>
      <DescriptionsItem label="生产单位" :span="2">{{ show(data.facName) }}</DescriptionsItem>

      <DescriptionsItem label="器具项别">{{ catLabel(data.categoryCode) }}</DescriptionsItem>
      <DescriptionsItem label="器具种别">{{ clsLabel(data.classCode) }}</DescriptionsItem>
      <DescriptionsItem label="ABC管理码">{{ dictLabel('abc_manage_code', data.abcCode) }}</DescriptionsItem>
      <DescriptionsItem label="器具专业">{{ dictLabel('meter_major', data.profCode) }}</DescriptionsItem>
      <DescriptionsItem label="器具用途">{{ dictLabel('meter_usage', data.usageCode) }}</DescriptionsItem>
      <DescriptionsItem label="溯源方式">{{ dictLabel('trace_method', data.tracedWay) }}</DescriptionsItem>

      <DescriptionsItem label="流转状态">
        <Tag v-if="transTag" :color="transTag.color">{{ transTag.label }}</Tag>
        <span v-else>{{ show(data.transStatus) }}</span>
      </DescriptionsItem>
      <DescriptionsItem label="强检判定">
        <Tag v-if="strgTag" :color="strgTag.color">{{ strgTag.label }}</Tag>
        <span v-else>{{ show(data.strgFlag) }}</span>
      </DescriptionsItem>
      <DescriptionsItem label="是否强检器具">{{ data.isCompulsoryMeter ? '是' : '否' }}</DescriptionsItem>
      <DescriptionsItem label="被委托引用">{{ data.quote ? '是' : '否' }}</DescriptionsItem>
      <DescriptionsItem label="确认结论">{{ dictLabel('verify_conclusion', data.confmConclusion) }}</DescriptionsItem>
      <DescriptionsItem label="检定周期(月)">{{ show(data.veriMonths) }}</DescriptionsItem>
      <DescriptionsItem label="有效期">{{ show(data.validDate) }}</DescriptionsItem>
      <DescriptionsItem label="证书编号">{{ show(data.certiNo) }}</DescriptionsItem>

      <DescriptionsItem label="持有人">{{ show(data.owner) }}</DescriptionsItem>
      <DescriptionsItem label="持有人电话">{{ show(data.ownerPhone) }}</DescriptionsItem>
      <DescriptionsItem label="管理部门">{{ show(data.manageDept) }}</DescriptionsItem>
      <DescriptionsItem label="使用部门">{{ show(data.useDept) }}</DescriptionsItem>
      <DescriptionsItem label="数据来源">{{ show(data.whereFrom) }}</DescriptionsItem>
      <DescriptionsItem label="创建时间">{{ show(data.createdAt) }}</DescriptionsItem>
    </Descriptions>

    <!-- 证书 -->
    <div class="mt-4">
      <div class="mb-2 font-medium">证书({{ certs.length }})</div>
      <div
        v-for="c in certs"
        :key="c.id"
        class="flex items-center justify-between rounded border px-3 py-1.5 text-sm"
      >
        <span class="truncate">{{ c.fileName }}</span>
        <a v-if="c.fileId" @click="downloadCert(c)">下载</a>
        <span v-else class="text-muted-foreground text-xs">文件待搬运</span>
      </div>
      <div v-if="certs.length === 0" class="text-muted-foreground text-sm">
        暂无证书
      </div>
    </div>
  </Drawer>
</template>
