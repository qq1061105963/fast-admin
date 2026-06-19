<script lang="ts" setup>
import type {
  OnActionClickParams,
  VxeTableGridOptions,
} from '#/adapter/vxe-table';
import type { BizDelegateApi } from '#/api/biz/delegate';

import { Page, useVbenDrawer } from '@vben/common-ui';

import { message } from 'ant-design-vue';

import { useVbenVxeGrid } from '#/adapter/vxe-table';
import { deleteDelegate, getDelegatePage } from '#/api/biz/delegate';

import { useColumns, useGridFormSchema } from './data';
import Detail from './modules/detail.vue';

const [DetailDrawer, detailDrawerApi] = useVbenDrawer({
  connectedComponent: Detail,
  destroyOnClose: true,
});

const [Grid, gridApi] = useVbenVxeGrid({
  formOptions: {
    schema: useGridFormSchema(),
    submitOnChange: false,
    submitOnEnter: true,
    collapsed: false,
  },
  gridOptions: {
    columns: useColumns(onActionClick),
    height: 'auto',
    keepSource: true,
    proxyConfig: {
      ajax: {
        query: async ({ page }, formValues) => {
          return await getDelegatePage({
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
  } as VxeTableGridOptions<BizDelegateApi.BizDelegate>,
});

function onActionClick({
  code,
  row,
}: OnActionClickParams<BizDelegateApi.BizDelegate>) {
  switch (code) {
    case 'delete': {
      onDelete(row);
      break;
    }
    case 'detail': {
      detailDrawerApi.setData({ record: row, onRefresh: () => gridApi.query() }).open();
      break;
    }
  }
}

function onDelete(row: BizDelegateApi.BizDelegate) {
  const hideLoading = message.loading({
    content: `正在删除 ${row.orderNo}...`,
    duration: 0,
    key: 'action_process_msg',
  });
  deleteDelegate(row.id)
    .then(() => {
      message.success({
        content: `删除 ${row.orderNo} 成功`,
        key: 'action_process_msg',
      });
      gridApi.query();
    })
    .catch(() => {
      hideLoading();
    });
}
</script>

<template>
  <Page auto-content-height>
    <DetailDrawer />
    <Grid table-title="检定委托" />
  </Page>
</template>
