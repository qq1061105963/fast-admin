<script lang="ts" setup>
import type {
  OnActionClickParams,
  VxeTableGridOptions,
} from '#/adapter/vxe-table';
import type { BizApplyApi } from '#/api/biz/apply';

import { Page, useVbenDrawer } from '@vben/common-ui';

import { useVbenVxeGrid } from '#/adapter/vxe-table';
import { getApplyPage } from '#/api/biz/apply';

import { useAuditColumns } from './data';
import Detail from './modules/detail.vue';

// 强检登记审核 · 待审:固定 auditStatus=pending,复用详情抽屉内的「通过/驳回」单步审核。
const [DetailDrawer, detailDrawerApi] = useVbenDrawer({
  connectedComponent: Detail,
  destroyOnClose: true,
});

const [Grid, gridApi] = useVbenVxeGrid({
  formOptions: {
    schema: [
      {
        component: 'Input',
        fieldName: 'applyNo',
        label: '申请单号',
        componentProps: { allowClear: true, placeholder: '模糊查询' },
      },
    ],
    submitOnChange: false,
    submitOnEnter: true,
    collapsed: false,
  },
  gridOptions: {
    columns: useAuditColumns(onActionClick),
    height: 'auto',
    keepSource: true,
    proxyConfig: {
      ajax: {
        query: async ({ page }, formValues) => {
          return await getApplyPage({
            page: page.currentPage,
            pageSize: page.pageSize,
            ...formValues,
            auditStatus: 'pending', // 待审页固定
          });
        },
      },
    },
    rowConfig: { keyField: 'id' },
    toolbarConfig: {
      custom: true,
      export: false,
      refresh: true,
      search: true,
      zoom: true,
    },
  } as VxeTableGridOptions<BizApplyApi.BizApply>,
});

function onActionClick({ code, row }: OnActionClickParams<BizApplyApi.BizApply>) {
  if (code === 'detail') {
    detailDrawerApi
      .setData({ record: row, onRefresh: () => gridApi.query() })
      .open();
  }
}
</script>

<template>
  <Page auto-content-height>
    <DetailDrawer />
    <Grid table-title="强检登记审核 · 待审" />
  </Page>
</template>
