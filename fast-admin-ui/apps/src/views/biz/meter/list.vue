<script lang="ts" setup>
import type {
  OnActionClickParams,
  VxeTableGridOptions,
} from '#/adapter/vxe-table';
import type { BizMeterApi } from '#/api/biz/meter';

import { ref } from 'vue';

import { AccessControl } from '@vben/access';
import { Page, useVbenDrawer } from '@vben/common-ui';
import { Plus } from '@vben/icons';

import { Button, message } from 'ant-design-vue';

import { useVbenVxeGrid } from '#/adapter/vxe-table';
import { deleteMeter, exportMeter, getMeterPage } from '#/api/biz/meter';

import { useColumns, useGridFormSchema } from './data';
import BatchEdit from './modules/batch-edit.vue';
import Cert from './modules/cert.vue';
import Detail from './modules/detail.vue';
import Form from './modules/form.vue';
import Import from './modules/import.vue';
import Print from './modules/print.vue';
import Stat from './modules/stat.vue';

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
const [StatDrawer, statDrawerApi] = useVbenDrawer({
  connectedComponent: Stat,
  destroyOnClose: true,
});
const [ImportDrawer, importDrawerApi] = useVbenDrawer({
  connectedComponent: Import,
  destroyOnClose: true,
});
const [BatchEditDrawer, batchEditDrawerApi] = useVbenDrawer({
  connectedComponent: BatchEdit,
  destroyOnClose: true,
});
const [PrintDrawer, printDrawerApi] = useVbenDrawer({
  connectedComponent: Print,
  destroyOnClose: true,
});

/** 取当前勾选的器具行 */
function selectedRows() {
  return (gridApi.grid?.getCheckboxRecords?.() ?? []) as BizMeterApi.BizMeter[];
}
function selectedIds() {
  return selectedRows().map((r) => r.id);
}
function requireSelection(): null | string[] {
  const ids = selectedIds();
  if (ids.length === 0) {
    message.warning('请先在列表勾选器具');
    return null;
  }
  return ids;
}

function onImport() {
  importDrawerApi.open();
}
function onBatchEdit() {
  const ids = requireSelection();
  if (ids) batchEditDrawerApi.setData({ ids }).open();
}
function onBatchPrint() {
  const ids = requireSelection();
  if (ids) printDrawerApi.setData({ ids }).open();
}

const exporting = ref(false);
async function onExport() {
  const hideLoading = message.loading({
    content: '正在导出器具台账...',
    duration: 0,
    key: 'meter_export',
  });
  try {
    exporting.value = true;
    const params = (await gridApi.formApi?.getValues()) ?? {};
    const blob = (await exportMeter(params)) as unknown as Blob;
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `器具台账_${Date.now()}.xlsx`;
    document.body.append(a);
    a.click();
    a.remove();
    URL.revokeObjectURL(url);
    message.success({ content: '导出成功', key: 'meter_export' });
  } catch {
    hideLoading();
  } finally {
    exporting.value = false;
  }
}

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

/** 占位:打印RFID/二维码(需报表服务+设备规格,下一批) */
function todo(name: string) {
  message.info(`「${name}」功能开发中(需报表服务/设备规格支持)`);
}
</script>

<template>
  <Page auto-content-height>
    <FormDrawer @success="onRefresh" />
    <DetailDrawer />
    <CertDrawer />
    <StatDrawer />
    <ImportDrawer @success="onRefresh" />
    <BatchEditDrawer @success="onRefresh" />
    <PrintDrawer />
    <Grid table-title="器具管理">
      <template #toolbar-tools>
        <div class="flex flex-wrap items-center gap-2">
          <Button @click="statDrawerApi.open()">台账统计</Button>
          <Button :loading="exporting" @click="onExport">导出</Button>
          <Button @click="onImport">导入</Button>
          <Button @click="onBatchEdit">批量修改</Button>
          <Button @click="onBatchPrint">批量打印</Button>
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
