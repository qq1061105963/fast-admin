<script lang="ts" setup>
import type { VxeTableGridOptions } from '#/adapter/vxe-table';
import type { EstimationEvaluationApi } from '#/api/estimation/evaluation';

import { ref } from 'vue';

import { Page } from '@vben/common-ui';

import { Alert, Card, Col, Row, Statistic } from 'ant-design-vue';

import { useVbenVxeGrid } from '#/adapter/vxe-table';
import {
  getTimeFeedbackEvaluationPage,
  getTimeFeedbackEvaluationSummary,
} from '#/api/estimation/evaluation';

import {
  formatMinutes,
  formatRate,
  normalizeEvaluationFilters,
  useColumns,
  useGridFormSchema,
} from './data';

const summary = ref<EstimationEvaluationApi.TimeFeedbackSummary>({
  actualRunTotalMinutes: 0,
  actualSetupMinutes: 0,
  completedQuantity: 0,
  feedbackCount: 0,
  predictedRunTotalMinutes: 0,
  predictedSetupMinutes: 0,
  runBiasRate: null,
  runEvaluableCount: 0,
  runMape: null,
  setupBiasRate: null,
  setupEvaluableCount: 0,
  setupMape: null,
  taskCount: 0,
});
let queryVersion = 0;

const [Grid] = useVbenVxeGrid({
  formOptions: {
    collapsed: true,
    schema: useGridFormSchema(),
    submitOnEnter: true,
  },
  gridOptions: {
    columns: useColumns(),
    height: 'auto',
    proxyConfig: {
      ajax: {
        query: async ({ page }, values) => {
          const requestVersion = ++queryVersion;
          const filters = normalizeEvaluationFilters(values);
          const [pageResult, summaryResult] = await Promise.allSettled([
            getTimeFeedbackEvaluationPage({
              ...filters,
              page: page.currentPage,
              pageSize: page.pageSize,
            }),
            getTimeFeedbackEvaluationSummary(filters),
          ]);
          if (summaryResult.status === 'fulfilled' && requestVersion === queryVersion) {
            summary.value = summaryResult.value;
          }
          if (pageResult.status === 'rejected') throw pageResult.reason;
          return pageResult.value;
        },
      },
    },
    rowConfig: { keyField: 'id' },
    toolbarConfig: { custom: true, export: false, refresh: true, search: true, zoom: true },
  } as VxeTableGridOptions<EstimationEvaluationApi.TimeFeedbackRow>,
});
</script>

<template>
  <Page auto-content-height>
    <Alert
      class="mb-4"
      message="本页仅展示已回填实际工时的离线评估结果，不会自动修改工艺、费率、报价规则或预测模型。"
      show-icon
      type="info"
    />

    <Row :gutter="16" class="mb-4">
      <Col :span="6">
        <Card><Statistic title="任务数" :value="summary.taskCount" /></Card>
      </Col>
      <Col :span="6">
        <Card><Statistic title="样本数" :value="summary.feedbackCount" /></Card>
      </Col>
      <Col :span="6">
        <Card><Statistic title="完成数量" :value="summary.completedQuantity" /></Card>
      </Col>
      <Col :span="6">
        <Card>
          <Statistic
            title="可评估样本（运行 / 准结）"
            :value="`${summary.runEvaluableCount} / ${summary.setupEvaluableCount}`"
          />
        </Card>
      </Col>
    </Row>

    <Row :gutter="16" class="mb-4">
      <Col :span="6">
        <Card>
          <Statistic
            title="预测运行总分钟"
            :value="formatMinutes(summary.predictedRunTotalMinutes)"
          />
        </Card>
      </Col>
      <Col :span="6">
        <Card>
          <Statistic title="实际运行总分钟" :value="formatMinutes(summary.actualRunTotalMinutes)" />
        </Card>
      </Col>
      <Col :span="6">
        <Card><Statistic title="运行 Bias" :value="formatRate(summary.runBiasRate)" /></Card>
      </Col>
      <Col :span="6">
        <Card><Statistic title="运行 MAPE" :value="formatRate(summary.runMape)" /></Card>
      </Col>
    </Row>

    <Row :gutter="16" class="mb-4">
      <Col :span="6">
        <Card>
          <Statistic title="预测准结总分钟" :value="formatMinutes(summary.predictedSetupMinutes)" />
        </Card>
      </Col>
      <Col :span="6">
        <Card>
          <Statistic title="实际准结总分钟" :value="formatMinutes(summary.actualSetupMinutes)" />
        </Card>
      </Col>
      <Col :span="6">
        <Card><Statistic title="准结 Bias" :value="formatRate(summary.setupBiasRate)" /></Card>
      </Col>
      <Col :span="6">
        <Card><Statistic title="准结 MAPE" :value="formatRate(summary.setupMape)" /></Card>
      </Col>
    </Row>

    <Card title="实际工时样本台账">
      <Grid table-title="实际工时样本" />
    </Card>
  </Page>
</template>
