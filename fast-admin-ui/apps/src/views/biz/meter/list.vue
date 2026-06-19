<script lang="ts" setup>
import type {
  OnActionClickParams,
  VxeTableGridOptions,
} from '#/adapter/vxe-table';
import type { BizMeterApi } from '#/api/biz/meter';

import { AccessControl } from '@vben/access';
import { Page, useVbenDrawer, useVbenModal } from '@vben/common-ui';
import { Plus } from '@vben/icons';

import { Button, message } from 'ant-design-vue';

import { useVbenVxeGrid } from '#/adapter/vxe-table';
import { deleteMeter, getMeterPage } from '#/api/biz/meter';

import { useColumns, useGridFormSchema } from './data';
import Detail from './modules/detail.vue';
import Form from './modules/form.vue';

const [FormModal, formModalApi] = useVbenModal({
  connectedComponent: Form,
  destroyOnClose: true,
});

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
          return await getMeterPage({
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
  } as VxeTableGridOptions<BizMeterApi.BizMeter>,
});

function onActionClick({ code, row }: OnActionClickParams<BizMeterApi.BizMeter>) {
  switch (code) {
    case 'delete': {
      onDelete(row);
      break;
    }
    case 'detail': {
      detailDrawerApi.setData(row).open();
      break;
    }
    case 'edit': {
      formModalApi.setData(row).open();
      break;
    }
  }
}

function onCreate() {
  formModalApi.setData(null).open();
}

function onDelete(row: BizMeterApi.BizMeter) {
  const hideLoading = message.loading({
    content: `正在删除 ${row.name}...`,
    duration: 0,
    key: 'action_process_msg',
  });
  deleteMeter(row.id)
    .then(() => {
      message.success({
        content: `删除 ${row.name} 成功`,
        key: 'action_process_msg',
      });
      onRefresh();
    })
    .catch(() => {
      hideLoading();
    });
}

function onRefresh() {
  gridApi.query();
}
</script>

<template>
  <Page auto-content-height>
    <FormModal @success="onRefresh" />
    <DetailDrawer />
    <Grid table-title="器具台账">
      <template #toolbar-tools>
        <AccessControl type="code" :codes="['biz:meter:add']">
          <Button type="primary" @click="onCreate">
            <Plus class="size-5" />
            新增器具
          </Button>
        </AccessControl>
      </template>
    </Grid>
  </Page>
</template>
