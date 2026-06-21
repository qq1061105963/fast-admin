<script lang="ts" setup>
import type {
  OnActionClickParams,
  VxeTableGridOptions,
} from '#/adapter/vxe-table';
import type { BizConfirmApi } from '#/api/biz/confirm';

import { computed, reactive, ref } from 'vue';

import { Page } from '@vben/common-ui';
import { useUserStore } from '@vben/stores';

import {
  Button,
  DatePicker,
  Input,
  message,
  Modal as AModal,
  Select,
} from 'ant-design-vue';

import { useVbenVxeGrid } from '#/adapter/vxe-table';
import { doBatchConfirm, doConfirm, getConfirmPending } from '#/api/biz/confirm';

import { CONFM_OPTIONS, usePendingColumns, useGridFormSchema } from './data';

const userStore = useUserStore();
const confmMan = computed(
  () => userStore.userInfo?.realName || userStore.userInfo?.username || '',
);

const [Grid, gridApi] = useVbenVxeGrid({
  formOptions: {
    schema: useGridFormSchema(),
    submitOnChange: false,
    submitOnEnter: true,
    collapsed: false,
  },
  gridOptions: {
    columns: usePendingColumns(onActionClick),
    height: 'auto',
    keepSource: true,
    proxyConfig: {
      ajax: {
        query: async ({ page }, formValues) => {
          return await getConfirmPending({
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
  } as VxeTableGridOptions<BizConfirmApi.ConfirmItem>,
});

// ---------- 确认 Modal(单条 / 批量共用) ----------
const modalOpen = ref(false);
const submitting = ref(false);
const mode = ref<'batch' | 'single'>('single');
const targetItem = ref<BizConfirmApi.ConfirmItem>();
const batchIds = ref<string[]>([]);
const formState = reactive<{
  certiNo?: string;
  confmConclusion: string;
  validDate?: string;
}>({ confmConclusion: 'qualified' });

const modalTitle = computed(() =>
  mode.value === 'single'
    ? '计量确认'
    : `批量计量确认(${batchIds.value.length} 条)`,
);

function resetForm() {
  formState.confmConclusion = 'qualified';
  formState.certiNo = undefined;
  formState.validDate = undefined;
}

function onActionClick({ code, row }: OnActionClickParams<BizConfirmApi.ConfirmItem>) {
  if (code === 'confirm') {
    mode.value = 'single';
    targetItem.value = row;
    resetForm();
    formState.certiNo = row.certiNo;
    formState.validDate = row.validDate;
    modalOpen.value = true;
  }
}

function onBatch() {
  const rows = gridApi.grid?.getCheckboxRecords?.() ?? [];
  if (rows.length === 0) {
    message.warning('请先勾选待确认明细');
    return;
  }
  mode.value = 'batch';
  batchIds.value = rows.map((r: any) => r.id);
  resetForm();
  modalOpen.value = true;
}

async function onSubmit() {
  if (!formState.confmConclusion) {
    message.warning('请选择计量确认结论');
    return;
  }
  submitting.value = true;
  try {
    if (mode.value === 'single') {
      await doConfirm({
        itemId: targetItem.value!.id,
        confmConclusion: formState.confmConclusion,
        certiNo: formState.certiNo,
        validDate: formState.validDate,
        confmMan: confmMan.value,
      });
      message.success('计量确认成功');
    } else {
      const res = await doBatchConfirm({
        itemIds: batchIds.value,
        confmConclusion: formState.confmConclusion,
        certiNo: formState.certiNo,
        validDate: formState.validDate,
        confmMan: confmMan.value,
      });
      message.success(
        `批量确认完成:成功 ${res.success} 条${
          res.skipped > 0 ? `,跳过 ${res.skipped} 条(未完检)` : ''
        }`,
      );
    }
    modalOpen.value = false;
    gridApi.query();
  } finally {
    submitting.value = false;
  }
}
</script>

<template>
  <Page auto-content-height>
    <Grid table-title="完检确认 · 待确认">
      <template #toolbar-tools>
        <Button type="primary" @click="onBatch">批量确认</Button>
      </template>
    </Grid>

    <AModal
      v-model:open="modalOpen"
      :title="modalTitle"
      :confirm-loading="submitting"
      ok-text="确认"
      @ok="onSubmit"
    >
      <div class="flex flex-col gap-4 py-2">
        <div class="flex items-center gap-3">
          <span class="w-20 text-right">确认结论</span>
          <Select
            v-model:value="formState.confmConclusion"
            :options="CONFM_OPTIONS"
            class="flex-1"
          />
        </div>
        <div class="flex items-center gap-3">
          <span class="w-20 text-right">证书编号</span>
          <Input
            v-model:value="formState.certiNo"
            allow-clear
            class="flex-1"
            placeholder="可选;批量时统一填写"
          />
        </div>
        <div class="flex items-center gap-3">
          <span class="w-20 text-right">有效期至</span>
          <DatePicker
            v-model:value="formState.validDate"
            value-format="YYYY-MM-DD"
            class="flex-1"
          />
        </div>
        <div
          v-if="formState.confmConclusion === 'unqualified'"
          class="text-warning pl-[5.75rem] text-xs"
        >
          ⚠️ 确认为「不合格」将自动把对应器具置为停用状态。
        </div>
      </div>
    </AModal>
  </Page>
</template>
