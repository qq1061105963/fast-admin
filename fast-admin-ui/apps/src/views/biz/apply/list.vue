<script lang="ts" setup>
import type {
  OnActionClickParams,
  VxeTableGridOptions,
} from '#/adapter/vxe-table';
import type { BizApplyApi } from '#/api/biz/apply';

import { Page, useVbenDrawer } from '@vben/common-ui';

import { Button, message } from 'ant-design-vue';

import { useVbenVxeGrid } from '#/adapter/vxe-table';
import { deleteApply, getApplyPage } from '#/api/biz/apply';

import { useColumns, useGridFormSchema } from './data';
import Create from './modules/create.vue';
import Detail from './modules/detail.vue';

const [DetailDrawer, detailDrawerApi] = useVbenDrawer({
  connectedComponent: Detail,
  destroyOnClose: true,
});

const [CreateDrawer, createDrawerApi] = useVbenDrawer({
  connectedComponent: Create,
  destroyOnClose: true,
});

function onCreate() {
  createDrawerApi.setData({ onRefresh: () => gridApi.query() }).open();
}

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
  switch (code) {
    case 'delete': {
      onDelete(row);
      break;
    }
    case 'detail': {
      detailDrawerApi
        .setData({ record: row, onRefresh: () => gridApi.query() })
        .open();
      break;
    }
  }
}

function onDelete(row: BizApplyApi.BizApply) {
  const hideLoading = message.loading({
    content: `正在删除 ${row.applyNo}...`,
    duration: 0,
    key: 'action_process_msg',
  });
  deleteApply(row.id)
    .then(() => {
      message.success({
        content: `删除 ${row.applyNo} 成功`,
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
    <CreateDrawer />
    <Grid table-title="备案管理">
      <template #toolbar-tools>
        <Button type="primary" @click="onCreate">备案登记</Button>
      </template>
    </Grid>
  </Page>
</template>
