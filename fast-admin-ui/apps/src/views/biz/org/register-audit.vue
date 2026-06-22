<script lang="ts" setup>
import type {
  OnActionClickParams,
  VxeTableGridOptions,
} from '#/adapter/vxe-table';
import type { BizOrgApi } from '#/api/biz/org';

import { computed } from 'vue';

import { Page, useVbenDrawer } from '@vben/common-ui';
import { useUserStore } from '@vben/stores';

import { Modal, message } from 'ant-design-vue';

import { useVbenVxeGrid } from '#/adapter/vxe-table';
import { auditOrg, getOrgPage } from '#/api/biz/org';

import Detail from './modules/detail.vue';

// 注册审核:检定机构对企业注册申请单步审核(approved 通过 / rejected 驳回)。
const userStore = useUserStore();
const auditPerson = computed(
  () => userStore.userInfo?.realName || userStore.userInfo?.username || '',
);

const [DetailDrawer, detailDrawerApi] = useVbenDrawer({
  connectedComponent: Detail,
  destroyOnClose: true,
});

const [Grid, gridApi] = useVbenVxeGrid({
  formOptions: {
    schema: [
      {
        component: 'Input',
        fieldName: 'name',
        label: '单位名称',
        componentProps: { allowClear: true, placeholder: '模糊查询' },
      },
      {
        component: 'Input',
        fieldName: 'orgCode',
        label: '信用代码',
        componentProps: { allowClear: true, placeholder: '模糊查询' },
      },
    ],
    submitOnChange: false,
    submitOnEnter: true,
    collapsed: false,
  },
  gridOptions: {
    columns: [
      { field: 'name', title: '单位名称', minWidth: 220, fixed: 'left', showOverflow: 'tooltip' },
      { field: 'orgCode', title: '信用代码', width: 180, showOverflow: 'tooltip' },
      { field: 'areaCode', title: '行政区域', width: 110 },
      { field: 'contact', title: '联系人', width: 100 },
      { field: 'contactPhone', title: '联系电话', width: 130 },
      { field: 'createdAt', title: '申请时间', width: 160 },
      {
        align: 'right',
        cellRender: {
          attrs: { nameField: 'name', nameTitle: '单位', onClick: onActionClick },
          name: 'CellOperation',
          options: [
            { code: 'detail', text: '详情' },
            { code: 'approve', text: '通过' },
            { code: 'reject', text: '驳回', danger: true },
          ],
        },
        field: 'operation',
        fixed: 'right',
        headerAlign: 'center',
        showOverflow: false,
        title: '操作',
        width: 160,
      },
    ],
    height: 'auto',
    keepSource: true,
    proxyConfig: {
      ajax: {
        query: async ({ page }, formValues) => {
          return await getOrgPage({
            page: page.currentPage,
            pageSize: page.pageSize,
            ...formValues,
            auditStatus: 'pending', // 注册审核固定待审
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
  } as VxeTableGridOptions<BizOrgApi.BizOrg>,
});

function onActionClick({ code, row }: OnActionClickParams<BizOrgApi.BizOrg>) {
  switch (code) {
    case 'approve': {
      doAudit(row, 'approved');
      break;
    }
    case 'detail': {
      detailDrawerApi.setData(row).open();
      break;
    }
    case 'reject': {
      doAudit(row, 'rejected');
      break;
    }
  }
}

function doAudit(row: BizOrgApi.BizOrg, status: 'approved' | 'rejected') {
  const pass = status === 'approved';
  Modal.confirm({
    title: pass ? '确认通过该单位注册?' : '确认驳回该单位注册?',
    content: row.name,
    okText: pass ? '通过' : '驳回',
    okType: pass ? 'primary' : 'danger',
    onOk: async () => {
      await auditOrg({
        id: row.id,
        auditStatus: status,
        auditPerson: auditPerson.value,
      });
      message.success(pass ? '已通过' : '已驳回');
      gridApi.query();
    },
  });
}
</script>

<template>
  <Page auto-content-height>
    <DetailDrawer />
    <Grid table-title="注册审核 · 待审企业" />
  </Page>
</template>
