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

// 审核记录查询:默认查「审核通过」,可切换其它已审状态;详情抽屉对已审单不显示审核按钮(只读)。
const RECORD_STATUS_OPTIONS = [
  { label: '审核通过', value: 'passed' },
  { label: '撤销/未通过', value: 'rejected_or_cancelled' },
  { label: '已通过', value: 'approved' },
  { label: '已驳回', value: 'rejected' },
];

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
      {
        component: 'Select',
        fieldName: 'auditStatus',
        label: '审核状态',
        defaultValue: 'passed',
        componentProps: { allowClear: true, options: RECORD_STATUS_OPTIONS },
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
    <Grid table-title="审核记录查询" />
  </Page>
</template>
