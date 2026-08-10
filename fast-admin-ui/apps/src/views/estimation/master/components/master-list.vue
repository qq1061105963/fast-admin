<script lang="ts" setup>
import type { UploadProps } from 'ant-design-vue';

import type { VbenFormSchema } from '#/adapter/form';
import type { OnActionClickParams, VxeTableGridOptions } from '#/adapter/vxe-table';
import type { EstimationMasterApi } from '#/api/estimation/master';

import { computed, h, reactive, ref } from 'vue';

import { AccessControl } from '@vben/access';
import { Page } from '@vben/common-ui';
import { Plus } from '@vben/icons';

import {
  Alert,
  Button,
  DatePicker,
  Form,
  FormItem,
  Input,
  InputNumber,
  message,
  Modal,
  Popconfirm,
  Select,
  SelectOption,
  Space,
  Switch,
  Table,
  Textarea,
  Upload,
} from 'ant-design-vue';
import dayjs from 'dayjs';

import { useVbenVxeGrid } from '#/adapter/vxe-table';
import {
  attachHistoryDrawing,
  deleteHistoryImportFile,
  deleteMaster,
  deleteUnattachedHistoryDrawing,
  detachHistoryDrawing,
  getHistoryDrawing,
  getHistorySteps,
  getMasterPage,
  importHistory,
  saveHistorySteps,
  saveMaster,
} from '#/api/estimation/master';
import { uploadFile } from '#/api/system/file';

import { createUploadLock, validateHistoryDrawing } from '../../quote/file';
import {
  buildPricingRulePayload,
  createHistoryImportWarningDialog,
  preparePricingRuleForm,
  roundingModeOptions,
} from '../data';

const props = defineProps<{ title: string; type: EstimationMasterApi.MasterType }>();
const authCode = computed(() =>
  props.type === 'history' ? 'estimation:history:manage' : 'estimation:master:manage',
);
const modalOpen = ref(false);
const submitting = ref(false);
const deletingId = ref('');
const historyStepOpen = ref(false);
const historyPartId = ref('');
const historySteps = ref<EstimationMasterApi.HistoryStep[]>([]);
const historyStepLoading = ref(false);
const historyStepLoadFailed = ref(false);
const historyStepSaving = ref(false);
const importingHistory = ref(false);
const historyDrawingOpen = ref(false);
const historyDrawingPart = ref<EstimationMasterApi.HistoryPartRow>();
const historyDrawingUploading = ref(false);
const historyDrawingViewing = ref(false);
const historyDrawingDetaching = ref(false);
const historyDrawingFileName = ref('');
const form = reactive<Record<string, any>>({});
let historyStepRequestVersion = 0;
const historyDrawingUploadLock = createUploadLock();

const fieldConfig: Record<EstimationMasterApi.MasterType, Array<[string, string]>> = {
  history: [
    ['partNo', '零件号'],
    ['drawingRevision', '图纸版次'],
    ['partName', '零件名称'],
    ['category', '分类'],
    ['materialCode', '材料编码'],
    ['dimensions', '尺寸'],
    ['sourceNo', '来源单号'],
    ['historicalPrice', '历史未税价'],
    ['enabled', '启用'],
  ],
  material: [
    ['materialCode', '材料编码'],
    ['materialName', '材料名称'],
    ['materialState', '状态/形态'],
    ['specification', '规格'],
    ['unit', '计价单位'],
    ['density', '密度'],
    ['untaxedPrice', '未税单价'],
    ['supplier', '供应商'],
    ['effectiveFrom', '生效日期'],
    ['effectiveTo', '失效日期'],
    ['version', '版本'],
    ['status', '状态'],
  ],
  process: [
    ['code', '工序编码'],
    ['name', '工序名称'],
    ['category', '加工分类'],
    ['machineClass', '设备分类'],
    ['defaultEquipmentCode', '默认设备'],
    ['enabled', '启用'],
    ['remark', '备注'],
  ],
  rate: [
    ['equipmentCode', '设备编码'],
    ['equipmentName', '设备名称'],
    ['machineClass', '设备分类'],
    ['runRate', '运行费率/小时'],
    ['setupRate', '准备费率/小时'],
    ['effectiveFrom', '生效日期'],
    ['effectiveTo', '失效日期'],
    ['version', '版本'],
    ['status', '状态'],
  ],
  rule: [
    ['code', '规则编码'],
    ['name', '规则名称'],
    ['processCoefficient', '加工系数'],
    ['riskRate', '风险率（小数）'],
    ['managementRate', '管理费率（小数）'],
    ['profitRate', '利润率（小数）'],
    ['minimumCharge', '最低收费'],
    ['roundingMode', '舍入方式'],
    ['version', '版本'],
    ['status', '状态'],
    ['effectiveFrom', '生效日期'],
    ['effectiveTo', '失效日期'],
  ],
};

const numberFields = new Set([
  'density',
  'historicalPrice',
  'managementRate',
  'minimumCharge',
  'processCoefficient',
  'profitRate',
  'riskRate',
  'runRate',
  'setupRate',
  'untaxedPrice',
]);
const dateFields = new Set(['effectiveFrom', 'effectiveTo']);
const boolFields = new Set(['enabled']);
const longFields = new Set(['remark']);
const ruleRatioFields = new Set(['managementRate', 'processCoefficient', 'profitRate', 'riskRate']);

function querySchema(): VbenFormSchema[] {
  return [
    { component: 'Input', fieldName: 'keyword', label: '关键词' },
    ...(props.type === 'process' || props.type === 'history'
      ? []
      : [
          {
            component: 'Select',
            componentProps: {
              allowClear: true,
              options: [
                { label: '生效', value: 'ACTIVE' },
                { label: '草稿', value: 'DRAFT' },
                { label: '停用', value: 'INACTIVE' },
              ],
            },
            fieldName: 'status',
            label: '状态',
          } as VbenFormSchema,
        ]),
  ];
}

function columns() {
  const value = fieldConfig[props.type]
    .filter(([field]) => !['effectiveTo', 'remark', 'ruleJson'].includes(field))
    .map(([field, title]) => ({
      field,
      minWidth: field === 'name' || field.endsWith('Name') ? 150 : 115,
      title,
    }));
  return [
    ...value,
    {
      align: 'center',
      cellRender: {
        attrs: { nameField: fieldConfig[props.type][0]![0], onClick: onActionClick },
        name: 'CellOperation',
        options: [
          { authCode: authCode.value, code: 'edit', text: '编辑' },
          ...(props.type === 'history'
            ? [
                { authCode: authCode.value, code: 'steps', text: '工序' },
                { authCode: authCode.value, code: 'drawing', text: '图纸' },
              ]
            : []),
          { authCode: authCode.value, code: 'delete', danger: true, text: '删除' },
        ],
      },
      field: 'operation',
      fixed: 'right',
      title: '操作',
      width: props.type === 'history' ? 230 : 130,
    },
  ];
}

const [Grid, gridApi] = useVbenVxeGrid({
  formOptions: { collapsed: true, schema: querySchema(), submitOnEnter: true },
  gridOptions: {
    columns: columns(),
    height: 'auto',
    keepSource: true,
    proxyConfig: {
      ajax: {
        query: async ({ page }, values) =>
          getMasterPage(props.type, { ...values, page: page.currentPage, pageSize: page.pageSize }),
      },
    },
    rowConfig: { keyField: 'id' },
    toolbarConfig: { custom: true, export: false, refresh: true, search: true, zoom: true },
  } as VxeTableGridOptions,
});

function onActionClick({ code, row }: OnActionClickParams) {
  if (code === 'edit') openForm(row);
  if (code === 'steps') openHistorySteps(row.id);
  if (code === 'drawing') openHistoryDrawing(row as EstimationMasterApi.HistoryPartRow);
  if (code === 'delete') confirmRemove(row.id);
}

function openForm(row?: Record<string, any>) {
  for (const key of Object.keys(form)) delete form[key];
  const source = row ? { ...row } : { enabled: true, status: 'ACTIVE' };
  Object.assign(form, props.type === 'rule' ? preparePricingRuleForm(source) : source);
  for (const key of dateFields) if (form[key]) form[key] = dayjs(form[key]);
  modalOpen.value = true;
}

async function submitForm() {
  if (submitting.value) return;
  const payload: Record<string, any> =
    props.type === 'rule' ? buildPricingRulePayload(form) : { ...form };
  for (const key of dateFields)
    if (payload[key]) payload[key] = dayjs(payload[key]).format('YYYY-MM-DD');
  submitting.value = true;
  try {
    await saveMaster(props.type, payload);
    message.success('保存成功');
    modalOpen.value = false;
    gridApi.query();
  } finally {
    submitting.value = false;
  }
}

async function remove(id: string) {
  if (deletingId.value) return;
  deletingId.value = id;
  try {
    await deleteMaster(props.type, id);
    message.success('删除成功');
    gridApi.query();
  } finally {
    deletingId.value = '';
  }
}

function confirmRemove(id: string) {
  if (deletingId.value) return;
  Modal.confirm({
    content: `删除后该条${props.title}数据将不可继续使用。`,
    okButtonProps: { danger: true },
    okText: '删除',
    onOk: () => remove(id),
    title: `确认删除${props.title}？`,
  });
}

async function openHistorySteps(id: string) {
  const requestVersion = ++historyStepRequestVersion;
  historyPartId.value = id;
  historySteps.value = [];
  historyStepLoading.value = true;
  historyStepLoadFailed.value = false;
  historyStepOpen.value = true;
  try {
    const steps = await getHistorySteps(id);
    if (
      requestVersion === historyStepRequestVersion &&
      historyStepOpen.value &&
      historyPartId.value === id
    ) {
      historySteps.value = steps;
    }
  } catch {
    if (requestVersion === historyStepRequestVersion) historyStepLoadFailed.value = true;
  } finally {
    if (requestVersion === historyStepRequestVersion) historyStepLoading.value = false;
  }
}

function closeHistorySteps() {
  historyStepRequestVersion += 1;
  historyStepOpen.value = false;
  historyPartId.value = '';
  historySteps.value = [];
  historyStepLoading.value = false;
  historyStepLoadFailed.value = false;
}

function addHistoryStep() {
  if (historyStepLoading.value || historyStepSaving.value) return;
  historySteps.value.push({
    processName: '',
    runMinutes: 0,
    seqNo: historySteps.value.length + 1,
    setupMinutes: 0,
  });
}

function removeHistoryStep(index: number) {
  if (historyStepSaving.value) return;
  historySteps.value.splice(index, 1);
  historySteps.value.forEach((step, stepIndex) => (step.seqNo = stepIndex + 1));
}

async function submitHistorySteps() {
  if (!historyPartId.value || historyStepLoading.value || historyStepSaving.value) return;
  historyStepSaving.value = true;
  try {
    await saveHistorySteps(historyPartId.value, historySteps.value);
    message.success('历史工序已保存');
    closeHistorySteps();
  } finally {
    historyStepSaving.value = false;
  }
}

function openHistoryDrawing(row: EstimationMasterApi.HistoryPartRow) {
  historyDrawingPart.value = row;
  historyDrawingFileName.value = '';
  historyDrawingViewing.value = false;
  historyDrawingDetaching.value = false;
  historyDrawingOpen.value = true;
}

async function viewHistoryDrawing() {
  const part = historyDrawingPart.value;
  if (!part?.id || !part.hasDrawing || historyDrawingViewing.value) return;
  historyDrawingViewing.value = true;
  try {
    const blob = (await getHistoryDrawing(part.id)) as unknown as Blob;
    const url = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.rel = 'noopener noreferrer';
    link.target = '_blank';
    document.body.append(link);
    link.click();
    link.remove();
    window.setTimeout(() => URL.revokeObjectURL(url), 60_000);
  } finally {
    historyDrawingViewing.value = false;
  }
}

const beforeHistoryDrawingUpload: UploadProps['beforeUpload'] = async (file) => {
  const part = historyDrawingPart.value;
  if (
    !part?.id ||
    historyDrawingUploading.value ||
    historyDrawingDetaching.value ||
    !historyDrawingUploadLock.acquire()
  ) {
    return Upload.LIST_IGNORE;
  }
  historyDrawingUploading.value = true;
  let uploadedId: string | undefined;
  try {
    const validationError = await validateHistoryDrawing(file as File);
    if (validationError) {
      message.warning(validationError);
      return Upload.LIST_IGNORE;
    }
    const uploaded = await uploadFile(file as File, 'machining_history_drawing', part.id);
    uploadedId = uploaded.id;
    await attachHistoryDrawing(part.id, uploaded.id);
    part.hasDrawing = true;
    historyDrawingFileName.value = file.name;
    message.success('历史零件图纸已关联');
    gridApi.query();
  } catch (error) {
    if (uploadedId) {
      try {
        await deleteUnattachedHistoryDrawing(part.id, uploadedId);
      } catch {
        message.warning('图纸关联失败，且已上传文件自动清理失败，请联系管理员处理');
      }
    }
    throw error;
  } finally {
    historyDrawingUploadLock.release();
    historyDrawingUploading.value = false;
  }
  return false;
};

function confirmDetachHistoryDrawing() {
  const part = historyDrawingPart.value;
  if (!part?.id || !part.hasDrawing || historyDrawingDetaching.value) return;
  const partId = part.id;
  Modal.confirm({
    content: '解除关联后，未被其他业务引用的文件将同时删除。',
    okButtonProps: { danger: true },
    okText: '移除',
    onOk: async () => {
      if (historyDrawingDetaching.value) return;
      historyDrawingDetaching.value = true;
      try {
        await detachHistoryDrawing(partId);
        const currentPart = historyDrawingPart.value;
        if (currentPart && currentPart.id === partId) {
          currentPart.hasDrawing = false;
          historyDrawingFileName.value = '';
        }
        message.success('历史零件图纸已移除');
        gridApi.query();
      } finally {
        historyDrawingDetaching.value = false;
      }
    },
    title: '确认移除历史零件图纸？',
  });
}

const beforeHistoryImport: UploadProps['beforeUpload'] = async (file) => {
  if (importingHistory.value) return Upload.LIST_IGNORE;
  if (!file.name.toLowerCase().endsWith('.xlsx')) {
    message.warning('请选择 .xlsx 格式的 Excel 文件');
    return Upload.LIST_IGNORE;
  }
  if (file.size > 20 * 1024 * 1024) {
    message.warning('Excel 文件不能超过20MB');
    return Upload.LIST_IGNORE;
  }
  importingHistory.value = true;
  let uploadedId: string | undefined;
  try {
    const uploaded = await uploadFile(file as File, 'machining_history_import');
    uploadedId = uploaded.id;
    const report = await importHistory(uploaded.id);
    message.success(
      `导入完成：${report.partCount}个零件，${report.stepCount}道工序，跳过${report.skippedRows}行`,
    );
    const warningDialog = createHistoryImportWarningDialog(report.warnings);
    if (warningDialog) {
      Modal.warning({
        content: h('div', { style: { whiteSpace: 'pre-wrap' } }, warningDialog.content),
        title: warningDialog.title,
      });
    }
    gridApi.query();
  } catch (error) {
    if (uploadedId) {
      try {
        await deleteHistoryImportFile(uploadedId);
      } catch {
        message.warning('导入失败，且已上传文件自动清理失败，请联系管理员处理');
      }
    }
    throw error;
  } finally {
    importingHistory.value = false;
  }
  return false;
};

const historyColumns = [
  { dataIndex: 'seqNo', title: '#', width: 50 },
  { dataIndex: 'processName', title: '工序', width: 150 },
  { dataIndex: 'machineClass', title: '设备分类', width: 120 },
  { dataIndex: 'equipmentCode', title: '设备编码', width: 120 },
  { dataIndex: 'runMinutes', title: '运行分钟/件', width: 120 },
  { dataIndex: 'setupMinutes', title: '准备分钟/批', width: 120 },
  { dataIndex: 'historicalUnitPrice', title: '历史单价', width: 110 },
  { dataIndex: 'operation', title: '操作', width: 70 },
];
</script>

<template>
  <Page auto-content-height>
    <Grid :table-title="title">
      <template #toolbar-tools>
        <AccessControl type="code" :codes="[authCode]">
          <Upload
            v-if="type === 'history'"
            accept=".xlsx"
            :before-upload="beforeHistoryImport"
            :disabled="importingHistory"
            :show-upload-list="false"
          >
            <Button :loading="importingHistory">导入 Excel</Button>
          </Upload>
          <Button type="primary" @click="openForm()"> <Plus class="size-5" />新增 </Button>
        </AccessControl>
      </template>
    </Grid>
    <Modal
      v-model:open="modalOpen"
      :confirm-loading="submitting"
      :title="`维护${title}`"
      :width="760"
      @ok="submitForm"
    >
      <Form layout="vertical">
        <div class="grid grid-cols-2 gap-x-4">
          <FormItem v-for="[field, label] in fieldConfig[type]" :key="field" :label="label">
            <Switch v-if="boolFields.has(field)" v-model:checked="form[field]" />
            <DatePicker
              v-else-if="dateFields.has(field)"
              v-model:value="form[field]"
              class="w-full"
            />
            <InputNumber
              v-else-if="numberFields.has(field)"
              v-model:value="form[field]"
              :min="field === 'processCoefficient' ? 0.000001 : 0"
              :precision="ruleRatioFields.has(field) ? 6 : 4"
              class="w-full"
            />
            <Textarea v-else-if="longFields.has(field)" v-model:value="form[field]" :rows="4" />
            <Select v-else-if="field === 'status'" v-model:value="form[field]">
              <SelectOption value="ACTIVE">生效</SelectOption>
              <SelectOption value="DRAFT">草稿</SelectOption>
              <SelectOption value="INACTIVE">停用</SelectOption>
            </Select>
            <Select v-else-if="field === 'roundingMode'" v-model:value="form[field]">
              <SelectOption
                v-for="option in roundingModeOptions"
                :key="option.value"
                :value="option.value"
              >
                {{ option.label }}
              </SelectOption>
            </Select>
            <Input v-else v-model:value="form[field]" />
          </FormItem>
        </div>
      </Form>
    </Modal>
    <Modal
      v-model:open="historyStepOpen"
      :confirm-loading="historyStepSaving"
      :ok-button-props="{ disabled: historyStepLoading || historyStepLoadFailed }"
      title="历史工序工时"
      :width="1050"
      @cancel="closeHistorySteps"
      @ok="submitHistorySteps"
    >
      <Alert
        v-if="historyStepLoadFailed"
        class="mb-3"
        message="历史工序加载失败"
        show-icon
        type="error"
      >
        <template #action>
          <Button @click="openHistorySteps(historyPartId)">重新加载</Button>
        </template>
      </Alert>
      <Button
        class="mb-3"
        :disabled="historyStepLoading || historyStepLoadFailed"
        @click="addHistoryStep"
      >
        增加工序
      </Button>
      <Table
        :columns="historyColumns"
        :data-source="historySteps"
        :loading="historyStepLoading"
        :pagination="false"
        row-key="seqNo"
        size="small"
      >
        <template #bodyCell="{ column, record, index }">
          <Input v-if="column.dataIndex === 'processName'" v-model:value="record.processName" />
          <Input
            v-else-if="column.dataIndex === 'machineClass'"
            v-model:value="record.machineClass"
          />
          <Input
            v-else-if="column.dataIndex === 'equipmentCode'"
            v-model:value="record.equipmentCode"
          />
          <InputNumber
            v-else-if="column.dataIndex === 'runMinutes'"
            v-model:value="record.runMinutes"
            :min="0"
            :precision="4"
          />
          <InputNumber
            v-else-if="column.dataIndex === 'setupMinutes'"
            v-model:value="record.setupMinutes"
            :min="0"
            :precision="4"
          />
          <InputNumber
            v-else-if="column.dataIndex === 'historicalUnitPrice'"
            v-model:value="record.historicalUnitPrice"
            :min="0"
            :precision="4"
          />
          <Popconfirm
            v-else-if="column.dataIndex === 'operation'"
            title="删除？"
            @confirm="removeHistoryStep(index)"
          >
            <Button danger type="link">删除</Button>
          </Popconfirm>
        </template>
      </Table>
    </Modal>
    <Modal v-model:open="historyDrawingOpen" :footer="null" title="历史零件图纸">
      <div v-if="historyDrawingPart" class="space-y-4">
        <div>
          {{ historyDrawingPart.partNo }} {{ historyDrawingPart.partName || '' }}：
          {{ historyDrawingPart.hasDrawing ? '已关联图纸' : '尚未关联图纸' }}
        </div>
        <div v-if="historyDrawingFileName" class="text-sm text-gray-500">
          本次上传：{{ historyDrawingFileName }}
        </div>
        <Space wrap>
          <Upload
            accept=".pdf,.jpg,.jpeg,.png,application/pdf,image/jpeg,image/png"
            :before-upload="beforeHistoryDrawingUpload"
            :disabled="historyDrawingUploading || historyDrawingDetaching"
            :show-upload-list="false"
          >
            <Button :disabled="historyDrawingDetaching" :loading="historyDrawingUploading">
              {{ historyDrawingPart.hasDrawing ? '替换图纸' : '上传图纸' }}
            </Button>
          </Upload>
          <AccessControl
            v-if="historyDrawingPart.hasDrawing"
            type="code"
            :codes="['estimation:quote:drawing:download']"
          >
            <Button :loading="historyDrawingViewing" @click="viewHistoryDrawing"> 查看图纸 </Button>
          </AccessControl>
          <Button
            v-if="historyDrawingPart.hasDrawing"
            danger
            :loading="historyDrawingDetaching"
            @click="confirmDetachHistoryDrawing"
          >
            移除图纸
          </Button>
        </Space>
      </div>
    </Modal>
  </Page>
</template>
