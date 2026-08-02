<script lang="ts" setup>
import type { BizDelegateApi, CompleteItemInput } from '#/api/biz/delegate';

import { computed, reactive, ref } from 'vue';

import { useAccess } from '@vben/access';
import { useVbenDrawer } from '@vben/common-ui';

import {
  Modal as AModal,
  Button,
  DatePicker,
  Descriptions,
  DescriptionsItem,
  Input,
  message,
  Popconfirm,
  Select,
  Table,
  Tag,
} from 'ant-design-vue';

import {
  acceptDelegate,
  assignDelegate,
  cloneDelegate,
  completeDelegate,
  getDelegateItems,
  receiveDelegate,
  refuseDelegate,
  removeDelegateItems,
  sendDelegate,
  updateDelegate,
} from '#/api/biz/delegate';
import { getInstitutions } from '#/api/biz/org';

import {
  CHECK_TYPE_OPTIONS,
  CONFM_OPTIONS,
  DETAIL_STATUS_OPTIONS,
  EXT_WAY_OPTIONS,
  INSPE_LOCATION_OPTIONS,
  INSTIT_ROLES,
  optLabel,
  ORDER_STATUS_OPTIONS,
  ORDER_TYPE_OPTIONS,
  PAYMENT_WAY_OPTIONS,
  RECEIVE_STATUS_OPTIONS,
  YESNO_OPTIONS,
} from '../data';

interface DrawerCtx {
  onRefresh?: () => void;
  record: BizDelegateApi.BizDelegate;
}

const data = ref<BizDelegateApi.BizDelegate>();
const items = ref<BizDelegateApi.BizDelegateItem[]>([]);
const loading = ref(false);
const acting = ref(false);
let onRefresh: (() => void) | undefined;

const statusTag = computed(() =>
  ORDER_STATUS_OPTIONS.find((o) => o.value === data.value?.orderStatus),
);
// 动作按归属拆分:
// 「新委托单(created)」= 使用单位侧动作(发送/编辑/克隆/移除器具),对齐老 DelegateMaster;
// 「受理中(sent/received/accepted/assigned)」= 检定机构侧 B6 流程(受理/收货/派岗/完检/退回)。
const { hasAccessByRoles } = useAccess();
/** 当前用户是否检定机构侧角色(B6 受理/收货/派岗/完检/退回 仅其可操作) */
const isInstit = computed(() => hasAccessByRoles(INSTIT_ROLES));
const PROCESSING = new Set(['accepted', 'assigned', 'received', 'sent']);
// 使用单位侧(仅 created)
const canSend = computed(() => data.value?.orderStatus === 'created');
const canEdit = computed(() => data.value?.orderStatus === 'created');
const removable = computed(() => data.value?.orderStatus === 'created');
// 克隆:受理中(processing)不显示
const canClone = computed(() => !PROCESSING.has(data.value?.orderStatus ?? ''));
// 检定机构侧 B6(均不含 created;且仅检定机构角色可操作)
const canAccept = computed(() => isInstit.value && data.value?.orderStatus === 'sent');
const canReceive = computed(() => isInstit.value && data.value?.orderStatus === 'accepted');
const canAssign = computed(
  () => isInstit.value && ['accepted', 'received'].includes(data.value?.orderStatus ?? ''),
);
const canComplete = computed(
  () =>
    isInstit.value && ['accepted', 'assigned', 'received'].includes(data.value?.orderStatus ?? ''),
);
const canRefuse = computed(() => isInstit.value && PROCESSING.has(data.value?.orderStatus ?? ''));

function tagOf(opts: any[], v?: string) {
  return opts.find((o) => o.value === v);
}
function show(v: any) {
  return v === null || v === undefined || v === '' ? '-' : v;
}

const itemColumns = [
  { title: '器具名称', dataIndex: 'meterName', key: 'meterName', width: 150, ellipsis: true },
  { title: '型号', dataIndex: 'meterModel', key: 'meterModel', width: 100, ellipsis: true },
  { title: '出厂编号', dataIndex: 'meterFacCode', key: 'meterFacCode', width: 120, ellipsis: true },
  { title: '明细状态', dataIndex: 'detailStatus', key: 'detailStatus', width: 90 },
  { title: '收货', dataIndex: 'receiveStatus', key: 'receiveStatus', width: 80 },
  { title: '确认结论', dataIndex: 'confmConclusion', key: 'confmConclusion', width: 90 },
  { title: '证书编号', dataIndex: 'certiNo', key: 'certiNo', width: 160, ellipsis: true },
  { title: '有效期', dataIndex: 'validDate', key: 'validDate', width: 120 },
  { title: '检校结论原文', dataIndex: 'caliRstText', key: 'caliRstText', ellipsis: true },
];

// ---------- 阶段3:编辑委托单头 ----------
const editOpen = ref(false);
const institutions = ref<Array<{ id: string; name: string }>>([]);
const editForm = reactive<{
  checkType?: string;
  inspeLocation?: string;
  remarks?: string;
  veriOrgId?: string;
}>({});

async function openEdit() {
  if (institutions.value.length === 0) {
    institutions.value = (await getInstitutions().catch(() => [])) || [];
  }
  editForm.veriOrgId = data.value?.veriOrgId;
  editForm.checkType = (data.value as any)?.checkType;
  editForm.inspeLocation = data.value?.inspeLocation;
  editForm.remarks = data.value?.remarks;
  editOpen.value = true;
}

async function submitEdit() {
  acting.value = true;
  try {
    await updateDelegate({ id: data.value!.id, ...editForm });
    message.success('编辑成功');
    editOpen.value = false;
    onRefresh?.();
    drawerApi.close();
  } finally {
    acting.value = false;
  }
}

// ---------- 阶段3:克隆 ----------
function onClone() {
  AModal.confirm({
    title: '克隆委托单',
    content: '将复制本单的器具明细生成一张新的「新委托单」,是否继续?',
    onOk: async () => {
      await cloneDelegate(data.value!.id);
      message.success('已克隆为新委托单');
      onRefresh?.();
      drawerApi.close();
    },
  });
}

// ---------- 阶段3:移除器具(明细勾选) ----------
const selectedRowKeys = ref<string[]>([]);
const rowSelection = computed(() =>
  removable.value
    ? {
        selectedRowKeys: selectedRowKeys.value,
        onChange: (keys: Array<number | string>) => {
          selectedRowKeys.value = keys.map(String);
        },
      }
    : undefined,
);

function cellValue(
  record: Record<string, any>,
  dataIndex?: number | readonly (number | string)[] | string,
) {
  if (dataIndex === undefined) return '-';
  let value: any = record;
  if (Array.isArray(dataIndex)) {
    for (const key of dataIndex) value = value?.[key];
  } else {
    value = record[dataIndex as number | string];
  }
  return value ?? '-';
}
function onRemoveItems() {
  const meterIds = items.value
    .filter((it) => selectedRowKeys.value.includes(it.id))
    .map((it) => it.meterId!)
    .filter(Boolean);
  if (meterIds.length === 0) {
    message.warning('请先在下方明细中勾选要移除的器具');
    return;
  }
  AModal.confirm({
    title: '移除器具',
    content: `将从本委托单移除 ${meterIds.length} 台器具并释放其占用,是否继续?`,
    onOk: async () => {
      await removeDelegateItems(data.value!.id, meterIds);
      message.success('已移除并释放器具');
      selectedRowKeys.value = [];
      await reload();
      onRefresh?.();
    },
  });
}

async function reload() {
  if (!data.value?.id) return;
  loading.value = true;
  try {
    items.value = (await getDelegateItems(data.value.id)) || [];
  } finally {
    loading.value = false;
  }
}

async function runAction(fn: () => Promise<any>, okMsg: string) {
  if (!data.value?.id) return;
  acting.value = true;
  try {
    await fn();
    message.success(okMsg);
    // 重新拉详情状态(简单起见用本地刷新 items + 通知父表刷新)
    await reload();
    onRefresh?.();
    // 同步抽屉内主表状态(从父表 record 不可知新状态,直接关闭让用户重看)
    drawerApi.close();
  } catch {
    /* 全局拦截已提示 */
  } finally {
    acting.value = false;
  }
}

function onSend() {
  runAction(() => sendDelegate(data.value!.id), '已发送');
}
function onAccept() {
  runAction(() => acceptDelegate(data.value!.id), '受理成功');
}
function onReceive() {
  runAction(() => receiveDelegate(data.value!.id), '收货核对完成');
}
function onAssign() {
  runAction(() => assignDelegate(data.value!.id), '已派岗');
}
function onRefuse() {
  runAction(() => refuseDelegate(data.value!.id, '列表退回'), '已退回');
}

// ---------- 完检 Modal ----------
const completeOpen = ref(false);
const completeRows = reactive<CompleteItemInput[]>([]);
const completeCols = [
  { title: '器具ID', dataIndex: 'meterId', key: 'meterId', width: 220, ellipsis: true },
  { title: '确认结论', dataIndex: 'confmConclusion', key: 'confmConclusion', width: 130 },
  { title: '证书编号', dataIndex: 'certiNo', key: 'certiNo', width: 180 },
  { title: '有效期', dataIndex: 'validDate', key: 'validDate', width: 160 },
];

function openComplete() {
  completeRows.length = 0;
  items.value
    .filter((it) => it.detailStatus === 'accepted')
    .forEach((it) =>
      completeRows.push({
        meterId: it.meterId!,
        confmConclusion: 'qualified',
        certiNo: it.certiNo,
        validDate: it.validDate,
      }),
    );
  if (completeRows.length === 0) {
    message.warning('没有可完检的明细(需先受理)');
    return;
  }
  completeOpen.value = true;
}

async function submitComplete() {
  acting.value = true;
  try {
    await completeDelegate(data.value!.id, [...completeRows]);
    message.success(`完检 ${completeRows.length} 条`);
    completeOpen.value = false;
    await reload();
    onRefresh?.();
    drawerApi.close();
  } catch {
    /* 全局拦截已提示 */
  } finally {
    acting.value = false;
  }
}

const [Drawer, drawerApi] = useVbenDrawer({
  footer: false,
  async onOpenChange(isOpen) {
    if (!isOpen) return;
    const ctx = drawerApi.getData<DrawerCtx>();
    data.value = ctx?.record;
    onRefresh = ctx?.onRefresh;
    items.value = [];
    selectedRowKeys.value = [];
    await reload();
  },
});
</script>

<template>
  <Drawer title="委托单详情" class="w-[900px]">
    <Descriptions v-if="data" :column="3" bordered size="small" :label-style="{ width: '108px' }">
      <DescriptionsItem label="委托单号">{{ show(data.orderNo) }}</DescriptionsItem>
      <DescriptionsItem label="状态">
        <Tag v-if="statusTag" :color="statusTag.color">{{ statusTag.label }}</Tag>
        <span v-else>{{ show(data.orderStatus) }}</span>
      </DescriptionsItem>
      <DescriptionsItem label="检定机构">{{ show(data.veriOrgName) }}</DescriptionsItem>
      <DescriptionsItem label="委托类型">
        {{ optLabel(ORDER_TYPE_OPTIONS, data.orderType) }}
      </DescriptionsItem>
      <DescriptionsItem label="送检类型">
        {{ optLabel(CHECK_TYPE_OPTIONS, data.checkType) }}
      </DescriptionsItem>
      <DescriptionsItem label="送检方式">
        {{ optLabel(INSPE_LOCATION_OPTIONS, data.inspeLocation) }}
      </DescriptionsItem>
      <DescriptionsItem label="联系人">{{ show(data.contactPerson) }}</DescriptionsItem>
      <DescriptionsItem label="联系电话">{{ show(data.contactPhone) }}</DescriptionsItem>
      <DescriptionsItem label="手机号">{{ show(data.mobilePhone) }}</DescriptionsItem>
      <DescriptionsItem label="邮箱">{{ show(data.contactEmail) }}</DescriptionsItem>
      <DescriptionsItem label="邮编">{{ show(data.postCode) }}</DescriptionsItem>
      <DescriptionsItem label="付款方式">
        {{ optLabel(PAYMENT_WAY_OPTIONS, data.paymentWay) }}
      </DescriptionsItem>
      <DescriptionsItem label="单位地址" :span="3">{{ show(data.orgAddress) }}</DescriptionsItem>
      <DescriptionsItem label="预计送出时间">{{ show(data.planSendTime) }}</DescriptionsItem>
      <DescriptionsItem label="要求检出时间">{{ show(data.reqCpltTime) }}</DescriptionsItem>
      <DescriptionsItem label="送检日期">{{ show(data.inspeDate) }}</DescriptionsItem>
      <DescriptionsItem label="受理时间">{{ show(data.acceptTime) }}</DescriptionsItem>
      <DescriptionsItem label="派岗时间">{{ show(data.sendTime) }}</DescriptionsItem>
      <DescriptionsItem label="完成时间">{{ show(data.cpltTime) }}</DescriptionsItem>
      <DescriptionsItem label="是否需要合同">
        {{ optLabel(YESNO_OPTIONS, data.needContract) }}
      </DescriptionsItem>
      <DescriptionsItem label="是否需要调修">
        {{ optLabel(YESNO_OPTIONS, data.needRepair) }}
      </DescriptionsItem>
      <DescriptionsItem label="是否需要加快">
        {{ optLabel(YESNO_OPTIONS, data.isUrgent) }}
      </DescriptionsItem>
      <DescriptionsItem label="包装箱存放">
        {{ optLabel(YESNO_OPTIONS, data.isPackaged) }}
      </DescriptionsItem>
      <DescriptionsItem label="出具结论">
        {{ optLabel(YESNO_OPTIONS, data.toGiveConclusion) }}
      </DescriptionsItem>
      <DescriptionsItem label="出具复校准日期">
        {{ optLabel(YESNO_OPTIONS, data.toGiveValidate) }}
      </DescriptionsItem>
      <DescriptionsItem label="证书提取方式">
        {{ optLabel(EXT_WAY_OPTIONS, data.certiExtWay) }}
      </DescriptionsItem>
      <DescriptionsItem label="器具提取方式">
        {{ optLabel(EXT_WAY_OPTIONS, data.meterExtWay) }}
      </DescriptionsItem>
      <DescriptionsItem label="数据来源">{{ show(data.whereFrom) }}</DescriptionsItem>
      <DescriptionsItem label="退回原因" :span="3">{{ show(data.refuseReason) }}</DescriptionsItem>
      <DescriptionsItem label="备注" :span="3">{{ show(data.remarks) }}</DescriptionsItem>
    </Descriptions>

    <!-- 工作流操作 -->
    <div class="my-3 flex flex-wrap gap-2">
      <!-- 使用单位侧(新委托单 created):发送/编辑/克隆/移除器具 -->
      <Popconfirm
        v-if="canSend"
        title="发送该委托单?发送后进入受理流程,不可再编辑"
        @confirm="onSend"
      >
        <Button type="primary" :loading="acting">发送</Button>
      </Popconfirm>
      <!-- 检定机构侧 B6 流程 -->
      <Popconfirm v-if="canAccept" title="受理该委托单全部明细?" @confirm="onAccept">
        <Button type="primary" :loading="acting">受理</Button>
      </Popconfirm>
      <Button v-if="canReceive" :loading="acting" @click="onReceive">收货核对</Button>
      <Button v-if="canAssign" :loading="acting" @click="onAssign">派岗</Button>
      <Button v-if="canComplete" type="primary" :loading="acting" @click="openComplete">
        完检
      </Button>
      <Popconfirm v-if="canRefuse" title="退回该委托单(释放器具)?" @confirm="onRefuse">
        <Button danger :loading="acting">退回</Button>
      </Popconfirm>
      <!-- 阶段3 操作栏 -->
      <Button v-if="canEdit" :loading="acting" @click="openEdit">编辑</Button>
      <Button v-if="canClone" :loading="acting" @click="onClone">克隆</Button>
    </div>

    <div class="mb-2 mt-2 flex items-center justify-between">
      <span class="font-medium">器具明细({{ items.length }})</span>
      <Button
        v-if="removable"
        danger
        size="small"
        :disabled="selectedRowKeys.length === 0"
        @click="onRemoveItems"
      >
        移除选中器具{{ selectedRowKeys.length > 0 ? `(${selectedRowKeys.length})` : '' }}
      </Button>
    </div>
    <Table
      :columns="itemColumns"
      :data-source="items"
      :loading="loading"
      :pagination="false"
      :row-selection="rowSelection"
      row-key="id"
      size="small"
      :scroll="{ y: 320 }"
    >
      <template #bodyCell="{ column, record }">
        <template v-if="column.key === 'detailStatus'">
          <Tag
            v-if="tagOf(DETAIL_STATUS_OPTIONS, record.detailStatus)"
            :color="tagOf(DETAIL_STATUS_OPTIONS, record.detailStatus).color"
          >
            {{ tagOf(DETAIL_STATUS_OPTIONS, record.detailStatus).label }}
          </Tag>
          <span v-else>-</span>
        </template>
        <template v-else-if="column.key === 'receiveStatus'">
          <Tag
            v-if="tagOf(RECEIVE_STATUS_OPTIONS, record.receiveStatus)"
            :color="tagOf(RECEIVE_STATUS_OPTIONS, record.receiveStatus).color"
          >
            {{ tagOf(RECEIVE_STATUS_OPTIONS, record.receiveStatus).label }}
          </Tag>
          <span v-else>-</span>
        </template>
        <template v-else-if="column.key === 'confmConclusion'">
          <Tag
            v-if="tagOf(CONFM_OPTIONS, record.confmConclusion)"
            :color="tagOf(CONFM_OPTIONS, record.confmConclusion).color"
          >
            {{ tagOf(CONFM_OPTIONS, record.confmConclusion).label }}
          </Tag>
          <span v-else>-</span>
        </template>
        <template v-else>
          {{ cellValue(record, column.dataIndex) }}
        </template>
      </template>
    </Table>

    <!-- 完检 Modal -->
    <AModal
      v-model:open="completeOpen"
      title="完检"
      width="760px"
      :confirm-loading="acting"
      ok-text="提交完检"
      @ok="submitComplete"
    >
      <Table
        :columns="completeCols"
        :data-source="completeRows"
        :pagination="false"
        row-key="meterId"
        size="small"
        :scroll="{ y: 360 }"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'confmConclusion'">
            <Select
              v-model:value="record.confmConclusion"
              :options="CONFM_OPTIONS"
              size="small"
              class="w-full"
            />
          </template>
          <template v-else-if="column.key === 'certiNo'">
            <Input v-model:value="record.certiNo" size="small" placeholder="证书编号" />
          </template>
          <template v-else-if="column.key === 'validDate'">
            <DatePicker
              v-model:value="record.validDate"
              value-format="YYYY-MM-DD"
              size="small"
              class="w-full"
            />
          </template>
          <template v-else>
            {{ cellValue(record, column.dataIndex) }}
          </template>
        </template>
      </Table>
    </AModal>

    <!-- 阶段3:编辑委托单头 Modal -->
    <AModal
      v-model:open="editOpen"
      title="编辑委托单"
      width="520px"
      :confirm-loading="acting"
      ok-text="保存"
      @ok="submitEdit"
    >
      <div class="flex flex-col gap-4 py-2">
        <div class="flex items-center gap-3">
          <span class="w-24 text-right">检定单位</span>
          <Select
            v-model:value="editForm.veriOrgId"
            :options="institutions"
            :field-names="{ label: 'name', value: 'id' }"
            allow-clear
            show-search
            option-filter-prop="name"
            class="flex-1"
            placeholder="已审核检定机构"
          />
        </div>
        <div class="flex items-center gap-3">
          <span class="w-24 text-right">检校类型</span>
          <Input v-model:value="editForm.checkType" allow-clear class="flex-1" />
        </div>
        <div class="flex items-center gap-3">
          <span class="w-24 text-right">检定地点</span>
          <Input v-model:value="editForm.inspeLocation" allow-clear class="flex-1" />
        </div>
        <div class="flex items-start gap-3">
          <span class="w-24 text-right leading-8">备注</span>
          <Input.TextArea v-model:value="editForm.remarks" :rows="3" allow-clear class="flex-1" />
        </div>
      </div>
    </AModal>
  </Drawer>
</template>
