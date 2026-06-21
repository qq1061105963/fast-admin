<script lang="ts" setup>
import type {
  OnActionClickParams,
  VxeTableGridOptions,
} from '#/adapter/vxe-table';
import type { BizMeterApi } from '#/api/biz/meter';

import { AccessControl } from '@vben/access';
import { Page, useVbenDrawer } from '@vben/common-ui';
import { Plus } from '@vben/icons';

import { Button, message, Tooltip } from 'ant-design-vue';

import { useVbenVxeGrid } from '#/adapter/vxe-table';
import { deleteMeter, getMeterPage } from '#/api/biz/meter';

import { useColumns, useGridFormSchema } from './data';
import Cert from './modules/cert.vue';
import Detail from './modules/detail.vue';
import Form from './modules/form.vue';

const [FormDrawer, formDrawerApi] = useVbenDrawer({
  connectedComponent: Form,
  destroyOnClose: true,
});
const [DetailDrawer, detailDrawerApi] = useVbenDrawer({
  connectedComponent: Detail,
  destroyOnClose: true,
});
const [CertDrawer, certDrawerApi] = useVbenDrawer({
  connectedComponent: Cert,
  destroyOnClose: true,
});

function onDetail(row: BizMeterApi.BizMeter) {
  detailDrawerApi.setData(row).open();
}

const [Grid, gridApi] = useVbenVxeGrid({
  formOptions: {
    schema: useGridFormSchema(),
    submitOnChange: false,
    submitOnEnter: true,
    collapsed: false,
  },
  gridEvents: {
    cellClick: ({ column, row }: any) => {
      if (column?.field === 'name') onDetail(row);
    },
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
    case 'cert': {
      certDrawerApi.setData({ meterId: row.id, name: row.name }).open();
      break;
    }
    case 'delete': {
      onDelete(row);
      break;
    }
    case 'detail': {
      onDetail(row);
      break;
    }
    case 'edit': {
      formDrawerApi.setData(row).open();
      break;
    }
  }
}

function onCreate() {
  formDrawerApi.setData(null).open();
}

function onDelete(row: BizMeterApi.BizMeter) {
  const hideLoading = message.loading({
    content: `正在删除 ${row.name}...`,
    duration: 0,
    key: 'action_process_msg',
  });
  deleteMeter(row.id)
    .then(() => {
      message.success({ content: `删除 ${row.name} 成功`, key: 'action_process_msg' });
      onRefresh();
    })
    .catch(() => hideLoading());
}

function onRefresh() {
  gridApi.query();
}

/** 占位:导入/导出/批量修改/批量打印/RFID/二维码/台账统计(需后端/报表服务,下一批) */
function todo(name: string) {
  message.info(`「${name}」功能开发中(需后端/报表服务支持)`);
}
</script>

<template>
  <Page auto-content-height>
    <FormDrawer @success="onRefresh" />
    <DetailDrawer />
    <CertDrawer />
    <Grid table-title="器具台账">
      <template #toolbar-tools>
        <div class="flex flex-wrap items-center gap-2">
          <Tooltip title="器具台账分类/状态统计">
            <Button @click="todo('台账统计')">台账统计</Button>
          </Tooltip>
          <Button @click="todo('导入')">导入</Button>
          <Button @click="todo('导出')">导出</Button>
          <Button @click="todo('批量修改')">批量修改</Button>
          <Button @click="todo('批量打印')">批量打印</Button>
          <Button @click="todo('打印RFID')">打印RFID</Button>
          <Button @click="todo('打印二维码')">打印二维码</Button>
          <AccessControl type="code" :codes="['biz:meter:add']">
            <Button type="primary" @click="onCreate">
              <Plus class="size-5" />
              新增器具
            </Button>
          </AccessControl>
        </div>
      </template>
    </Grid>
  </Page>
</template>
