<script lang="ts" setup>
import type {
  OnActionClickParams,
  VxeTableGridOptions,
} from '#/adapter/vxe-table';
import type { BizDelegateApi } from '#/api/biz/delegate';

import { Page, useVbenDrawer } from '@vben/common-ui';

import { Button, Modal, message } from 'ant-design-vue';

import { useVbenVxeGrid } from '#/adapter/vxe-table';
import {
  deleteDelegate,
  getDelegatePage,
  sendDelegate,
} from '#/api/biz/delegate';

import { useColumns, useGridFormSchema, useNewColumns } from '../data';
import Create from './create.vue';
import Detail from './detail.vue';

// 检校委托 4 个二级菜单共用的列表网格:按 statusGroup 过滤;新委托单页(showCreate)额外提供 新建/发送。
const props = defineProps<{
  showCreate?: boolean;
  statusGroup: string;
  tableTitle: string;
}>();

const [DetailDrawer, detailDrawerApi] = useVbenDrawer({
  connectedComponent: Detail,
  destroyOnClose: true,
});
const [CreateDrawer, createDrawerApi] = useVbenDrawer({
  connectedComponent: Create,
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
    columns: props.showCreate
      ? useNewColumns(onActionClick)
      : useColumns(onActionClick),
    height: 'auto',
    keepSource: true,
    proxyConfig: {
      ajax: {
        query: async ({ page }, formValues) => {
          return await getDelegatePage({
            page: page.currentPage,
            pageSize: page.pageSize,
            ...formValues,
            statusGroup: props.statusGroup,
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
      detailDrawerApi
        .setData({ record: row, onRefresh: () => gridApi.query() })
        .open();
      break;
    }
    case 'send': {
      onSend(row);
      break;
    }
  }
}

function onCreate() {
  createDrawerApi.setData({ onRefresh: () => gridApi.query() }).open();
}

function onSend(row: BizDelegateApi.BizDelegate) {
  Modal.confirm({
    title: '确认发送该委托单?',
    content: `${row.orderNo} 发送后将进入受理流程,不可再编辑。`,
    okText: '发送',
    onOk: async () => {
      await sendDelegate(row.id);
      message.success('已发送');
      gridApi.query();
    },
  });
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
    <CreateDrawer v-if="showCreate" />
    <Grid :table-title="tableTitle">
      <template v-if="showCreate" #toolbar-tools>
        <Button type="primary" @click="onCreate">新建委托</Button>
      </template>
    </Grid>
  </Page>
</template>
