<script lang="ts" setup>
import type { BizStatApi } from '#/api/biz/stat';

import { computed, onMounted, ref } from 'vue';
import { useRouter } from 'vue-router';

import { IconifyIcon } from '@vben/icons';
import { useUserStore } from '@vben/stores';

import { Card, Col, Row, Spin } from 'ant-design-vue';

import { getStatOverview } from '#/api/biz/stat';

const router = useRouter();
const userStore = useUserStore();

const loading = ref(true);
const overview = ref<BizStatApi.Overview>();

/** 角色面板类型(按角色名关键字识别) */
type PanelKey = 'institution' | 'newbie' | 'regulator' | 'super' | 'unit';
const panelKey = computed<PanelKey>(() => {
  const roles = (userStore.userInfo?.roles ?? []) as string[];
  const hit = (kw: string[]) => roles.some((r) => kw.some((k) => r.includes(k)));
  if (hit(['超级', '平台', '系统'])) return 'super';
  if (hit(['监管', '监督', '审核员'])) return 'regulator';
  if (hit(['检定', '科室'])) return 'institution';
  if (hit(['体验', '新用户', '微信'])) return 'newbie';
  return 'unit';
});

const roleName = computed(() => ((userStore.userInfo?.roles ?? []) as string[])[0] || '用户');
const nickname = computed(() => userStore.userInfo?.realName || '您好');

interface StatCard {
  key: keyof BizStatApi.Overview;
  label: string;
  icon: string;
  color: string;
  sub?: { key: keyof BizStatApi.Overview; label: string };
}
interface Action {
  label: string;
  path: string;
  icon: string;
}

/** 4 套面板配置 */
const PANELS: Record<
  PanelKey,
  { actions: Action[]; stats: StatCard[]; subtitle: string; title: string }
> = {
  super: {
    title: '全局运营概览',
    subtitle: '系统管理员视角 · 全量数据',
    stats: [
      { key: 'orgTotal', label: '机构总数', icon: 'carbon:enterprise', color: '#1677ff' },
      {
        key: 'meterTotal',
        label: '器具总数',
        icon: 'carbon:meter',
        color: '#52c41a',
        sub: { key: 'meterInUse', label: '在用' },
      },
      {
        key: 'delegateTotal',
        label: '检校委托',
        icon: 'carbon:document-tasks',
        color: '#722ed1',
        sub: { key: 'delegateCompleted', label: '已完检' },
      },
      {
        key: 'applyTotal',
        label: '强检备案',
        icon: 'carbon:task-approved',
        color: '#fa8c16',
        sub: { key: 'applyPending', label: '待审核' },
      },
      { key: 'certTotal', label: '证书总数', icon: 'carbon:certificate', color: '#13c2c2' },
    ],
    actions: [
      { label: '单位管理', path: '/biz/org', icon: 'carbon:enterprise' },
      { label: '器具台账', path: '/biz/meter', icon: 'carbon:meter' },
      { label: '检校委托', path: '/biz/delegate', icon: 'carbon:document-tasks' },
      { label: '备案管理', path: '/biz/apply', icon: 'carbon:task-approved' },
    ],
  },
  unit: {
    title: '本单位计量器具管理',
    subtitle: '使用单位视角 · 仅本单位数据',
    stats: [
      {
        key: 'meterTotal',
        label: '本单位器具',
        icon: 'carbon:meter',
        color: '#1677ff',
        sub: { key: 'meterInUse', label: '在用' },
      },
      {
        key: 'delegateTotal',
        label: '我的委托',
        icon: 'carbon:document-tasks',
        color: '#722ed1',
        sub: { key: 'delegateCompleted', label: '已完检' },
      },
      {
        key: 'applyTotal',
        label: '我的备案',
        icon: 'carbon:task-approved',
        color: '#fa8c16',
        sub: { key: 'applyPending', label: '待审核' },
      },
    ],
    actions: [
      { label: '发起检校委托', path: '/biz/delegate', icon: 'carbon:document-tasks' },
      { label: '强检备案', path: '/biz/apply', icon: 'carbon:task-approved' },
      { label: '器具台账', path: '/biz/meter', icon: 'carbon:meter' },
      { label: '器具证书', path: '/biz/cert', icon: 'carbon:certificate' },
    ],
  },
  institution: {
    title: '检定业务受理与完检',
    subtitle: '检定机构视角 · 本机构数据',
    stats: [
      {
        key: 'delegateTotal',
        label: '委托单',
        icon: 'carbon:document-tasks',
        color: '#1677ff',
        sub: { key: 'delegateCompleted', label: '已完检' },
      },
      {
        key: 'applyPending',
        label: '待审核备案',
        icon: 'carbon:pending',
        color: '#fa8c16',
        sub: { key: 'applyTotal', label: '备案总数' },
      },
      { key: 'meterTotal', label: '器具数', icon: 'carbon:meter', color: '#52c41a' },
    ],
    actions: [
      { label: '委托受理', path: '/biz/delegate', icon: 'carbon:document-tasks' },
      { label: '强检审核', path: '/biz/apply-audit/pending', icon: 'carbon:task-approved' },
      { label: '器具台账', path: '/biz/stat/ledger', icon: 'carbon:meter' },
      { label: '部门管理', path: '/biz/dept', icon: 'carbon:tree-view-alt' },
    ],
  },
  regulator: {
    title: '辖区计量监管概览',
    subtitle: '监管机构视角 · 本辖区数据',
    stats: [
      { key: 'orgTotal', label: '辖区机构', icon: 'carbon:enterprise', color: '#1677ff' },
      {
        key: 'applyPending',
        label: '待审核备案',
        icon: 'carbon:pending',
        color: '#fa8c16',
        sub: { key: 'applyTotal', label: '备案总数' },
      },
      {
        key: 'meterTotal',
        label: '辖区器具',
        icon: 'carbon:meter',
        color: '#52c41a',
        sub: { key: 'meterInUse', label: '在用' },
      },
    ],
    actions: [
      { label: '强检登记审核', path: '/biz/apply-audit/pending', icon: 'carbon:task-approved' },
      { label: '审核记录', path: '/biz/apply-audit/records', icon: 'carbon:document-view' },
      { label: '检定统计', path: '/biz/stat/report', icon: 'carbon:chart-column' },
      { label: '辖区单位', path: '/biz/org', icon: 'carbon:enterprise' },
    ],
  },
  newbie: {
    title: '欢迎使用计量器具管理系统',
    subtitle: '新用户体验 · 跟着下面三步快速上手',
    stats: [
      { key: 'meterTotal', label: '器具档案', icon: 'carbon:meter', color: '#1677ff' },
      { key: 'delegateTotal', label: '检校委托', icon: 'carbon:document-tasks', color: '#722ed1' },
    ],
    actions: [
      { label: '① 建立器具档案', path: '/biz/meter', icon: 'carbon:add-alt' },
      { label: '② 发起检校委托', path: '/biz/delegate', icon: 'carbon:document-add' },
      { label: '③ 查看器具证书', path: '/biz/cert', icon: 'carbon:certificate' },
    ],
  },
};

const panel = computed(() => PANELS[panelKey.value]);

function val(key: keyof BizStatApi.Overview): number {
  return overview.value?.[key] ?? 0;
}
function go(path: string) {
  router.push(path);
}

onMounted(async () => {
  try {
    overview.value = await getStatOverview();
  } finally {
    loading.value = false;
  }
});
</script>

<template>
  <div class="p-4">
    <!-- 欢迎条 -->
    <div class="bg-primary/5 mb-4 rounded-lg p-5">
      <div class="text-xl font-semibold">{{ nickname }},{{ panel.title }}</div>
      <div class="text-muted-foreground mt-1 text-sm">
        当前角色:{{ roleName }} · {{ panel.subtitle }}
      </div>
    </div>

    <Spin :spinning="loading">
      <!-- 统计卡片 -->
      <Row :gutter="[16, 16]">
        <Col v-for="s in panel.stats" :key="s.key" :lg="6" :md="8" :sm="8" :xs="12">
          <Card :bordered="false" class="h-full">
            <div class="flex items-center gap-3">
              <div
                class="flex size-11 items-center justify-center rounded-lg"
                :style="{ background: `${s.color}1a`, color: s.color }"
              >
                <IconifyIcon :icon="s.icon" class="text-2xl" />
              </div>
              <div class="min-w-0">
                <div class="text-muted-foreground truncate text-xs">
                  {{ s.label }}
                </div>
                <div class="text-2xl font-semibold leading-tight">
                  {{ val(s.key).toLocaleString() }}
                </div>
                <div v-if="s.sub" class="text-muted-foreground mt-0.5 truncate text-xs">
                  {{ s.sub.label }} {{ val(s.sub.key).toLocaleString() }}
                </div>
              </div>
            </div>
          </Card>
        </Col>
      </Row>

      <!-- 快捷入口 -->
      <Card :bordered="false" class="mt-4" title="快捷操作">
        <div class="flex flex-wrap gap-3">
          <div
            v-for="a in panel.actions"
            :key="a.path"
            class="hover:border-primary hover:text-primary flex cursor-pointer items-center gap-2 rounded-lg border px-4 py-3 transition-colors"
            @click="go(a.path)"
          >
            <IconifyIcon :icon="a.icon" class="text-xl" />
            <span>{{ a.label }}</span>
          </div>
        </div>
      </Card>
    </Spin>
  </div>
</template>
