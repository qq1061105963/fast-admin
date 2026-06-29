<script lang="ts" setup>
import { reactive, ref } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';

import {
  DatePicker,
  Input,
  InputNumber,
  message,
  RadioButton,
  RadioGroup,
  Select,
  Table,
} from 'ant-design-vue';

import {
  createDelegate,
  getDeptsByOrg,
  getSelectableMeters,
} from '#/api/biz/delegate';
import { getInstitutions } from '#/api/biz/org';

interface DrawerCtx {
  onRefresh?: () => void;
}

let onRefresh: (() => void) | undefined;

// ---------- 选项(复刻老 delegate_list.jsp 魔数值)----------
const YESNO = [
  { label: '否', value: '1' },
  { label: '是', value: '2' },
];
const EXT_WAY = [
  { label: '自提', value: '1' },
  { label: '邮寄', value: '2' },
];
const ORDER_TYPE = [
  { label: '逾期未检', value: '1' },
  { label: '即将到期', value: '2' },
];
const CHECK_TYPE = [
  { label: '检定', value: '1' },
  { label: '校准', value: '2' },
  { label: '检测', value: '3' },
];
const INSPE_LOCATION = [
  { label: '自送检', value: '1' },
  { label: '邮寄送检', value: '2' },
  { label: '到现场检', value: '3' },
];
const PAYMENT_WAY = [
  { label: '现金', value: '1' },
  { label: '银行转账', value: '2' },
];

// ---------- 表单(默认值取各选项首项,复刻老表单)----------
function blankForm() {
  return {
    veriOrgId: undefined as string | undefined,
    depNumber: undefined as string | undefined,
    orderType: '1',
    checkType: '1',
    inspeLocation: '1',
    needContract: '1',
    needRepair: '1',
    certiExtWay: '1',
    meterExtWay: '1',
    isUrgent: '1',
    isPackaged: '1',
    toGiveConclusion: '1',
    toGiveValidate: '1',
    paymentWay: '1',
    contactEmail: '',
    contactPerson: '',
    orgAddress: '',
    contactPhone: '',
    mobilePhone: '',
    postCode: '',
    planSendTime: undefined as string | undefined,
    reqCpltTime: undefined as string | undefined,
    remarks: '',
  };
}
const form = reactive(blankForm());
const institOptions = ref<Array<{ label: string; value: string }>>([]);
const deptOptions = ref<Array<{ label: string; value: string }>>([]);
const submitting = ref(false);

// ---------- 器具选择器(三模式)----------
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
  {
    title: '有效期至',
    dataIndex: 'validDate',
    width: 120,
    customRender: ({ text }: any) => (text ? String(text).slice(0, 10) : '-'),
  },
];

async function loadInstitutions() {
  const list = (await getInstitutions()) || [];
  institOptions.value = list.map((o: any) => ({ label: o.name, value: o.id }));
}

async function onVeriOrgChange() {
  form.depNumber = undefined;
  deptOptions.value = [];
  if (!form.veriOrgId) return;
  const list = (await getDeptsByOrg(form.veriOrgId).catch(() => [])) || [];
  deptOptions.value = list.map((d: any) => ({ label: d.name, value: d.id }));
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
  if (!form.veriOrgId) {
    message.warning('请选择检定机构');
    return;
  }
  const required: Array<[string, string]> = [
    ['contactEmail', '邮箱'],
    ['contactPerson', '联系人'],
    ['orgAddress', '单位地址'],
    ['contactPhone', '联系电话'],
    ['mobilePhone', '手机号'],
  ];
  for (const [k, label] of required) {
    if (!(form as any)[k]) {
      message.warning(`请填写${label}`);
      return;
    }
  }
  if (selectedKeys.value.length === 0) {
    message.warning('请至少勾选一台委托器具');
    return;
  }
  if (
    form.planSendTime &&
    form.reqCpltTime &&
    form.planSendTime > form.reqCpltTime
  ) {
    message.warning('预计送出时间不能比要求检出时间晚');
    return;
  }
  submitting.value = true;
  try {
    await createDelegate({ ...form, meterIds: selectedKeys.value });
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
    Object.assign(form, blankForm());
    deptOptions.value = [];
    mode.value = 'any';
    expiringDays.value = 30;
    selectedKeys.value = [];
    pageState.value = { current: 1, pageSize: 10 };
    await Promise.all([loadInstitutions(), loadMeters()]);
  },
});
</script>

<template>
  <Drawer title="新建委托单" class="w-[960px]" confirm-text="提交委托">
    <div class="flex flex-col gap-4">
      <!-- 检定信息 -->
      <div class="text-sm font-medium text-primary">检定信息</div>
      <div class="grid grid-cols-3 gap-x-4 gap-y-3">
        <label class="flex items-center gap-2">
          <span class="w-24 text-right"><span class="text-red-500">*</span>检定机构</span>
          <Select
            v-model:value="form.veriOrgId"
            :options="institOptions"
            class="flex-1"
            show-search
            option-filter-prop="label"
            placeholder="选择检定机构"
            @change="onVeriOrgChange"
          />
        </label>
        <label class="flex items-center gap-2">
          <span class="w-24 text-right">检定单位部门</span>
          <Select
            v-model:value="form.depNumber"
            :options="deptOptions"
            class="flex-1"
            allow-clear
            placeholder="先选检定机构"
          />
        </label>
        <label class="flex items-center gap-2">
          <span class="w-24 text-right">委托单类型</span>
          <Select v-model:value="form.orderType" :options="ORDER_TYPE" class="flex-1" />
        </label>
        <label class="flex items-center gap-2">
          <span class="w-24 text-right">送检类型</span>
          <Select v-model:value="form.checkType" :options="CHECK_TYPE" class="flex-1" />
        </label>
        <label class="flex items-center gap-2">
          <span class="w-24 text-right">送检方式</span>
          <Select v-model:value="form.inspeLocation" :options="INSPE_LOCATION" class="flex-1" />
        </label>
        <label class="flex items-center gap-2">
          <span class="w-24 text-right">付款方式</span>
          <Select v-model:value="form.paymentWay" :options="PAYMENT_WAY" class="flex-1" />
        </label>
      </div>

      <!-- 联系信息 -->
      <div class="text-sm font-medium text-primary">联系信息</div>
      <div class="grid grid-cols-3 gap-x-4 gap-y-3">
        <label class="flex items-center gap-2">
          <span class="w-24 text-right"><span class="text-red-500">*</span>邮箱</span>
          <Input v-model:value="form.contactEmail" class="flex-1" allow-clear />
        </label>
        <label class="flex items-center gap-2">
          <span class="w-24 text-right"><span class="text-red-500">*</span>联系人</span>
          <Input v-model:value="form.contactPerson" class="flex-1" allow-clear />
        </label>
        <label class="flex items-center gap-2">
          <span class="w-24 text-right"><span class="text-red-500">*</span>联系电话</span>
          <Input v-model:value="form.contactPhone" class="flex-1" allow-clear />
        </label>
        <label class="flex items-center gap-2">
          <span class="w-24 text-right"><span class="text-red-500">*</span>手机号</span>
          <Input v-model:value="form.mobilePhone" class="flex-1" allow-clear />
        </label>
        <label class="flex items-center gap-2">
          <span class="w-24 text-right"><span class="text-red-500">*</span>单位地址</span>
          <Input v-model:value="form.orgAddress" class="flex-1" allow-clear />
        </label>
        <label class="flex items-center gap-2">
          <span class="w-24 text-right">邮编</span>
          <Input v-model:value="form.postCode" class="flex-1" allow-clear />
        </label>
      </div>

      <!-- 时间与选项 -->
      <div class="text-sm font-medium text-primary">时间与选项</div>
      <div class="grid grid-cols-3 gap-x-4 gap-y-3">
        <label class="flex items-center gap-2">
          <span class="w-24 text-right">预计送出时间</span>
          <DatePicker
            v-model:value="form.planSendTime"
            value-format="YYYY-MM-DD"
            class="flex-1"
          />
        </label>
        <label class="flex items-center gap-2">
          <span class="w-24 text-right">要求检出时间</span>
          <DatePicker
            v-model:value="form.reqCpltTime"
            value-format="YYYY-MM-DD"
            class="flex-1"
          />
        </label>
        <label class="flex items-center gap-2">
          <span class="w-24 text-right">是否需要合同</span>
          <Select v-model:value="form.needContract" :options="YESNO" class="flex-1" />
        </label>
        <label class="flex items-center gap-2">
          <span class="w-24 text-right">是否需要调修</span>
          <Select v-model:value="form.needRepair" :options="YESNO" class="flex-1" />
        </label>
        <label class="flex items-center gap-2">
          <span class="w-24 text-right">是否需要加快</span>
          <Select v-model:value="form.isUrgent" :options="YESNO" class="flex-1" />
        </label>
        <label class="flex items-center gap-2">
          <span class="w-24 text-right">是否包装箱存放</span>
          <Select v-model:value="form.isPackaged" :options="YESNO" class="flex-1" />
        </label>
        <label class="flex items-center gap-2">
          <span class="w-24 text-right">证书提取方式</span>
          <Select v-model:value="form.certiExtWay" :options="EXT_WAY" class="flex-1" />
        </label>
        <label class="flex items-center gap-2">
          <span class="w-24 text-right">器具提取方式</span>
          <Select v-model:value="form.meterExtWay" :options="EXT_WAY" class="flex-1" />
        </label>
        <label class="flex items-center gap-2">
          <span class="w-24 text-right">是否出具结论</span>
          <Select v-model:value="form.toGiveConclusion" :options="YESNO" class="flex-1" />
        </label>
        <label class="flex items-center gap-2">
          <span class="w-24 text-right">出具复校准日期</span>
          <Select v-model:value="form.toGiveValidate" :options="YESNO" class="flex-1" />
        </label>
        <label class="col-span-3 flex items-start gap-2">
          <span class="w-24 pt-1 text-right">订单备注</span>
          <Input.TextArea v-model:value="form.remarks" :rows="2" class="flex-1" allow-clear />
        </label>
      </div>

      <!-- 委托器具 -->
      <div class="flex items-center justify-between">
        <span class="text-sm font-medium text-primary">
          <span class="text-red-500">*</span>委托器具
          <span class="text-muted-foreground text-xs">
            (本机构·在用·未占用;已选 {{ selectedKeys.length }} 台)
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
        :scroll="{ y: 300 }"
        @change="onTableChange"
      />
    </div>
  </Drawer>
</template>
