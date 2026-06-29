<script lang="ts" setup>
import type { MeterPrintVo } from '#/api/biz/meter';

import { ref } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';

import { Button, Empty, Spin } from 'ant-design-vue';
import QRCode from 'qrcode';

import { printMeters } from '#/api/biz/meter';

const CONFM_LABEL: Record<string, string> = {
  limited: '限用',
  permitted: '准用',
  qualified: '合格',
  unqualified: '不合格',
};

const loading = ref(false);
const list = ref<MeterPrintVo[]>([]);
// 二维码 data-URL(按 list 下标对齐);本地生成,无需外部报表服务
const qrList = ref<string[]>([]);

/** 为每台器具生成二维码:编码 器具唯一码(metCode),回退自编号(devCode) */
async function genQrCodes() {
  qrList.value = await Promise.all(
    list.value.map((m) => {
      const content = m.metCode || m.devCode || '';
      return content
        ? QRCode.toDataURL(content, { margin: 1, width: 120 }).catch(() => '')
        : Promise.resolve('');
    }),
  );
}

function confmText(v?: string) {
  return v ? (CONFM_LABEL[v] ?? v) : '-';
}
function fmtDate(v?: string) {
  return v ? String(v).slice(0, 10) : '-';
}

/** 用临时 iframe 打印,避免污染全局打印样式 */
function onPrint() {
  if (list.value.length === 0) return;
  const cards = list.value
    .map(
      (m, i) => `
      <div class="card">
        <div class="title">${m.name ?? ''}</div>
        <div class="body">
          <table>
            <tr><td>自编号</td><td>${m.devCode ?? '-'}</td><td>器具唯一码</td><td>${m.metCode ?? '-'}</td></tr>
            <tr><td>规格型号</td><td>${m.model ?? '-'}</td><td>测量范围</td><td>${m.meaRange ?? '-'}</td></tr>
            <tr><td>准确度</td><td>${m.accuracy ?? '-'}</td><td>制造厂商</td><td>${m.facName ?? '-'}</td></tr>
            <tr><td>证书编号</td><td>${m.certiNo ?? '-'}</td><td>检定结论</td><td>${confmText(m.confmConclusion)}</td></tr>
            <tr><td>有效期至</td><td colspan="3">${fmtDate(m.validDate)}</td></tr>
          </table>
          ${qrList.value[i] ? `<img class="qr" src="${qrList.value[i]}" alt="二维码" />` : ''}
        </div>
      </div>`,
    )
    .join('');
  const html = `<!DOCTYPE html><html><head><meta charset="utf-8"><title>器具标签打印</title>
    <style>
      body{font-family:'Microsoft YaHei',sans-serif;margin:0;padding:12px;}
      .card{border:1px solid #333;border-radius:6px;padding:10px 12px;margin:0 0 10px;page-break-inside:avoid;}
      .title{font-size:15px;font-weight:bold;margin-bottom:6px;text-align:center;}
      .body{display:flex;align-items:center;gap:10px;}
      table{flex:1;border-collapse:collapse;font-size:12px;}
      td{border:1px solid #999;padding:4px 6px;}
      td:nth-child(odd){background:#f5f5f5;width:90px;white-space:nowrap;}
      .qr{width:90px;height:90px;flex-shrink:0;}
    </style></head><body>${cards}</body></html>`;

  const iframe = document.createElement('iframe');
  iframe.style.position = 'fixed';
  iframe.style.right = '0';
  iframe.style.bottom = '0';
  iframe.style.width = '0';
  iframe.style.height = '0';
  iframe.style.border = '0';
  document.body.append(iframe);
  const doc = iframe.contentWindow?.document;
  if (doc) {
    doc.open();
    doc.write(html);
    doc.close();
    iframe.contentWindow?.focus();
    setTimeout(() => {
      iframe.contentWindow?.print();
      setTimeout(() => iframe.remove(), 1000);
    }, 300);
  }
}

const [Drawer, drawerApi] = useVbenDrawer({
  footer: false,
  async onOpenChange(isOpen) {
    if (!isOpen) return;
    const ids = drawerApi.getData<{ ids: string[] }>()?.ids ?? [];
    list.value = [];
    qrList.value = [];
    if (ids.length === 0) return;
    loading.value = true;
    try {
      list.value = (await printMeters(ids)) || [];
      await genQrCodes();
    } finally {
      loading.value = false;
    }
  },
});
</script>

<template>
  <Drawer title="批量打印预览" class="w-[760px]">
    <div class="mb-3 flex items-center justify-between">
      <span class="text-muted-foreground text-sm">共 {{ list.length }} 台器具</span>
      <Button type="primary" :disabled="list.length === 0" @click="onPrint">
        打印
      </Button>
    </div>
    <Spin :spinning="loading">
      <Empty v-if="!loading && list.length === 0" description="无可打印数据" />
      <div v-else class="grid grid-cols-2 gap-3">
        <div
          v-for="(m, i) in list"
          :key="i"
          class="rounded border p-3 text-xs"
        >
          <div class="mb-1 text-center text-sm font-bold">{{ m.name }}</div>
          <div class="flex items-center gap-2">
            <div class="flex-1">
              <div>自编号:{{ m.devCode ?? '-' }}</div>
              <div>规格型号:{{ m.model ?? '-' }}</div>
              <div>测量范围:{{ m.meaRange ?? '-' }}</div>
              <div>证书编号:{{ m.certiNo ?? '-' }}</div>
              <div>检定结论:{{ confmText(m.confmConclusion) }}</div>
              <div>有效期至:{{ fmtDate(m.validDate) }}</div>
            </div>
            <img
              v-if="qrList[i]"
              :src="qrList[i]"
              alt="二维码"
              class="h-16 w-16 flex-shrink-0"
            />
          </div>
        </div>
      </div>
    </Spin>
  </Drawer>
</template>
