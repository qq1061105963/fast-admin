<script lang="ts" setup>
import { ref } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';

import {
  Input,
  InputNumber,
  message,
  RadioButton,
  RadioGroup,
  Select,
  Table,
} from 'ant-design-vue';

import { createDelegate, getSelectableMeters } from '#/api/biz/delegate';
import { getInstitutions } from '#/api/biz/org';

interface DrawerCtx {
  onRefresh?: () => void;
}

let onRefresh: (() => void) | undefined;

// ---------- 委托单头 ----------
const veriOrgId = ref<string>();
const checkType = ref<string>();
const inspeLocation = ref<string>();
const remarks = ref<string>();
const institOptions = ref<Array<{ label: string; value: string }>>([]);
const submitting = ref(false);

// ---------- 器具选择器(三模式) ----------
const MODE_OPTIONS = [
  { label: '全部', value: 'any' },
  { label: '逾期未检', value: 'overdue' },
  { label: '即将到期', value: 'expiring' },
];
const mode = ref('any');
const expiringDays = ref(30);
const meterLoading = ref(false);
const meterRows = ref<any[]>([]);
const meterTotal = ref(0);
const pageState = ref({ current: 1, pageSize: 10 });
const selectedKeys = ref<string[]>([]);

const meterColumns = [
  { title: '器具名称', dataIndex: 'name', width: 150, ellipsis: true },
  { title: '型号', dataIndex: 'model', width: 110, ellipsis: true },
  { title: '出厂编号', dataIndex: 'facCode', width: 120, ellipsis: true },
  { title: '有效期至', dataIndex: 'validDate', width: 120, customRender: ({ text }: any) => (text ? String(text).slice(0, 10) : '-') },
];

async function loadInstitutions() {
  const list = (await getInstitutions()) || [];
  institOptions.value = list.map((o: any) => ({ label: o.name, value: o.id }));
}

async function loadMeters() {
  meterLoading.value = true;
  try {
    const res: any = await getSelectableMeters({
      mode: mode.value,
      days: mode.value === 'expiring' ? expiringDays.value : undefined,
      page: pageState.value.current,
      pageSize: pageState.value.pageSize,
    });
    meterRows.value = res?.items || [];
    meterTotal.value = res?.total || 0;
  } finally {
    meterLoading.value = false;
  }
}

function onModeChange() {
  pageState.value.current = 1;
  loadMeters();
}

function onTableChange(pag: any) {
  pageState.value.current = pag.current;
  pageState.value.pageSize = pag.pageSize;
  loadMeters();
}

function onSelectChange(keys: string[]) {
  selectedKeys.value = keys;
}

async function onSubmit() {
  if (!veriOrgId.value) {
    message.warning('请选择检定机构');
    return;
  }
  if (selectedKeys.value.length === 0) {
    message.warning('请至少勾选一台委托器具');
    return;
  }
  submitting.value = true;
  try {
    await createDelegate({
      veriOrgId: veriOrgId.value,
      checkType: checkType.value,
      inspeLocation: inspeLocation.value,
      remarks: remarks.value,
      meterIds: selectedKeys.value,
    });
    message.success(`新建委托单成功(${selectedKeys.value.length} 台)`);
    onRefresh?.();
    drawerApi.close();
  } finally {
    submitting.value = false;
  }
}

const [Drawer, drawerApi] = useVbenDrawer({
  onConfirm: onSubmit,
  async onOpenChange(isOpen) {
    if (!isOpen) return;
    onRefresh = drawerApi.getData<DrawerCtx>()?.onRefresh;
    veriOrgId.value = undefined;
    checkType.value = undefined;
    inspeLocation.value = undefined;
    remarks.value = undefined;
    mode.value = 'any';
    expiringDays.value = 30;
    selectedKeys.value = [];
    pageState.value = { current: 1, pageSize: 10 };
    await Promise.all([loadInstitutions(), loadMeters()]);
  },
});
</script>

<template>
  <Drawer title="新建委托单" class="w-[880px]" confirm-text="提交委托">
    <div class="flex flex-col gap-3">
      <div class="flex items-center gap-3">
        <span class="w-24 text-right">
          <span class="text-red-500">*</span> 检定机构
        </span>
        <Select
          v-model:value="veriOrgId"
          :options="institOptions"
          class="flex-1"
          show-search
          option-filter-prop="label"
          placeholder="选择已审核通过的检定机构"
        />
      </div>
      <div class="flex items-center gap-3">
        <span class="w-24 text-right">检校类型</span>
        <Input v-model:value="checkType" allow-clear class="flex-1" placeholder="可选,如 检定/校准" />
        <span class="w-20 text-right">送检方式</span>
        <Input v-model:value="inspeLocation" allow-clear class="flex-1" placeholder="可选" />
      </div>
      <div class="flex items-start gap-3">
        <span class="w-24 pt-1 text-right">备注</span>
        <Input.TextArea v-model:value="remarks" :rows="2" allow-clear class="flex-1" placeholder="可选" />
      </div>

      <div class="mt-2 flex items-center justify-between">
        <span class="font-medium">
          可委托器具
          <span class="text-muted-foreground text-xs">
            (本机构 · 在用 · 未被占用;已选 {{ selectedKeys.length }} 台)
          </span>
        </span>
        <div class="flex items-center gap-2">
          <RadioGroup v-model:value="mode" button-style="solid" size="small" @change="onModeChange">
            <RadioButton v-for="m in MODE_OPTIONS" :key="m.value" :value="m.value">
              {{ m.label }}
            </RadioButton>
          </RadioGroup>
          <InputNumber
            v-if="mode === 'expiring'"
            v-model:value="expiringDays"
            :min="1"
            :max="365"
            size="small"
            addon-after="天内"
            @change="onModeChange"
          />
        </div>
      </div>

      <Table
        :columns="meterColumns"
        :data-source="meterRows"
        :loading="meterLoading"
        :pagination="{
          current: pageState.current,
          pageSize: pageState.pageSize,
          total: meterTotal,
          showSizeChanger: true,
          size: 'small',
        }"
        :row-selection="{
          selectedRowKeys: selectedKeys,
          preserveSelectedRowKeys: true,
          onChange: onSelectChange,
        }"
        row-key="id"
        size="small"
        :scroll="{ y: 340 }"
        @change="onTableChange"
      />
    </div>
  </Drawer>
</template>
