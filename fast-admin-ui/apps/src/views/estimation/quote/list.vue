<script lang="ts" setup>
import type { UploadProps } from 'ant-design-vue';

import type { OnActionClickParams, VxeTableGridOptions } from '#/adapter/vxe-table';
import type { EstimationQuoteApi } from '#/api/estimation/quote';

import { computed, onMounted, onUnmounted, reactive, ref, watch } from 'vue';
import { useRoute, useRouter } from 'vue-router';

import { AccessControl, useAccess } from '@vben/access';
import { Page } from '@vben/common-ui';
import { Plus } from '@vben/icons';

import {
  Alert,
  Button,
  Card,
  Descriptions,
  DescriptionsItem,
  Empty,
  Form,
  FormItem,
  Input,
  InputNumber,
  List,
  ListItem,
  message,
  Modal,
  RadioButton,
  RadioGroup,
  Select,
  SelectOption,
  Space,
  Table,
  TabPane,
  Tabs,
  Tag,
  Textarea,
  Timeline,
  TimelineItem,
  Upload,
} from 'ant-design-vue';

import { useVbenVxeGrid } from '#/adapter/vxe-table';
import {
  analyzeQuote,
  archiveQuoteHistory,
  attachDrawing,
  calculateScheme,
  cancelQuoteAnalysis,
  chooseScheme,
  confirmProcess,
  copyQuoteVersion,
  createQuote,
  deleteCreationDraft,
  deleteQuote,
  deleteUnattachedDrawing,
  exportQuote,
  finalizeQuote,
  getCandidateDrawing,
  getOcrRuntimeStatus,
  getQuoteDetail,
  getQuoteDrawing,
  getQuotePage,
  getQuotePreviewPage,
  getQuoteProgress,
  reviewQuote,
  saveSchemeSteps,
  saveTimeFeedback,
  searchQuoteHistory,
  selectCandidate,
  selectHistoryPart,
  submitQuote,
  updateQuoteFeatures,
  updateQuoteParameters,
  updateSchemeCosts,
  voidQuote,
  withdrawQuote,
} from '#/api/estimation/quote';
import { uploadFile } from '#/api/system/file';

import {
  analysisStatusText,
  createDefaultQuoteStep,
  createDefaultReviewInput,
  formatFeatureMeta,
  formatSchemeSource,
  getOcrRuntimePresentation,
  getProcessConfirmationPresentation,
  getQuoteDetailTaskId,
  hasCurrentFeatureConfirmation,
  hasTimeFeedbackEntry,
  isAnalyzedQuoteModificationAllowed,
  isCurrentProcessConfirmed,
  isFeatureConfirmationAllowed,
  isProcessConfirmationAllowed,
  isTimeFeedbackComplete,
  QUOTE_DETAIL_QUERY_KEY,
  reviewActionText,
  reviewStatusText,
  shouldResumeAnalysisPolling,
  useColumns,
  useGridFormSchema,
} from './data';
import {
  createQuoteWithDrawing,
  createUploadLock,
  formatFileSize,
  runDrawingUploadAfterConfirmation,
  validateDrawingPdf,
} from './file';
import SchemeStepGrid from './scheme-step-grid.vue';

type Detail = EstimationQuoteApi.Detail;
type SchemeDetail = EstimationQuoteApi.SchemeDetail;

const createOpen = ref(false);
const creating = ref(false);
const createDrawingFile = ref<File>();
const createDrawingFileList = ref<NonNullable<UploadProps['fileList']>>([]);
const detailOpen = ref(false);
const detailLoading = ref(false);
const detailLoadFailed = ref(false);
const detailTaskId = ref('');
const detail = ref<Detail>();
const activeSchemeId = ref('');
const route = useRoute();
const router = useRouter();
const detailRouteTaskId = computed(() => getQuoteDetailTaskId(route.params.id));
const isDetailPage = computed(() => Boolean(detailRouteTaskId.value));
const { hasAccessByCodes } = useAccess();
const ocrRuntimeStatus = ref<EstimationQuoteApi.OcrRuntimeStatus>();
const ocrRuntimeLoading = ref(false);
const ocrRuntimeLoadFailed = ref(false);
const uploading = ref(false);
const uploadingFileName = ref('');
const drawingDownloading = ref(false);
const analyzing = ref(false);
const cancellingAnalysis = ref(false);
const saving = ref(false);
const savingFeedback = ref(false);
const parameterOpen = ref(false);
const parameterSaving = ref(false);
const pendingAction = ref('');
const removeStepOpen = ref(false);
const removeStepReason = ref('');
const pendingStepRemoval = ref<{ index: number; item: SchemeDetail }>();
const removedStepsByScheme = reactive<Record<string, Array<{ id: string; reason: string }>>>({});
const previewUrl = ref('');
const previewLoading = ref(false);
const previewLoadFailed = ref(false);
const previewPageNo = ref(1);
const historyOptions = ref<EstimationQuoteApi.HistoryPart[]>([]);
const historySearching = ref(false);
const candidateDrawingLoading = ref('');
const manualHistoryId = ref<string>();
let pollTimer: ReturnType<typeof setInterval> | undefined;
let pollingProgress = false;
let pollingVersion = 0;
let detailRequestVersion = 0;
let historySearchVersion = 0;
let previewRequestVersion = 0;
let previewKey = '';
const drawingUploadLock = createUploadLock();
const createDrawingUploadLock = createUploadLock();

function today() {
  const now = new Date();
  const offset = now.getTimezoneOffset() * 60_000;
  return new Date(now.getTime() - offset).toISOString().slice(0, 10);
}

function defaultCreateForm() {
  return {
    blankWeightKg: undefined as number | undefined,
    customerName: '',
    materialCost: 0,
    materialLossCoefficient: 1,
    drawingRevision: '',
    partName: '',
    partNo: '',
    projectName: '',
    quantity: 1,
    quoteDate: today(),
    quoteType: 'PROCESSING_ONLY',
    expectedDeliveryDate: '',
    remark: '',
  };
}

const createForm = reactive(defaultCreateForm());

const featureForm = reactive({
  blankWeightKg: undefined as number | undefined,
  category: '',
  dimensions: '',
  drawingRevision: '',
  materialCode: '',
  materialCost: 0,
  materialLossCoefficient: 1,
  materialName: '',
  partName: '',
  partNo: '',
  structureFeatures: '',
  surfaceRoughness: '',
  surfaceTreatment: '',
  technicalRequirements: '',
  toleranceRequirements: '',
});

const parameterForm = reactive({
  blankWeightKg: undefined as number | undefined,
  customerName: '',
  materialCost: 0,
  materialLossCoefficient: 1,
  projectName: '',
  quantity: 1,
  quoteDate: today(),
  quoteType: 'PROCESSING_ONLY',
  expectedDeliveryDate: '',
  remark: '',
});

const defaultReviewInput = createDefaultReviewInput();
const reviewOpen = ref(false);
const reviewApproved = ref(defaultReviewInput.approved);
const reviewComment = ref(defaultReviewInput.comment);
const voidOpen = ref(false);
const voidReason = ref('');
const voidTaskId = ref<string>();
const task = computed(() => detail.value?.task);
const visibleSchemes = computed(() =>
  (detail.value?.schemes ?? []).filter((item) => item.scheme.id === activeSchemeId.value),
);
const recognizedResult = computed(() => {
  const value = detail.value?.latestAnalysis;
  if (!value) return undefined;
  return {
    fieldConfidences: value.fieldConfidences,
    fieldSources: value.fieldSources,
  };
});
const featuresManuallyConfirmed = computed(() =>
  detail.value
    ? hasCurrentFeatureConfirmation(detail.value.reviewLogs, detail.value.task.analysisGeneration)
    : false,
);
const canEditReviewState = computed(() =>
  task.value ? ['DRAFT', 'REJECTED'].includes(task.value.reviewStatus) : false,
);
const canEdit = computed(
  () => canEditReviewState.value && task.value?.analysisStatus !== 'ANALYZING',
);
const canConfirmFeatures = computed(() =>
  isFeatureConfirmationAllowed(
    task.value?.reviewStatus,
    hasAccessByCodes(['estimation:quote:edit']),
    task.value?.analysisStatus,
  ),
);
const canModifyAnalyzedQuote = computed(() =>
  isAnalyzedQuoteModificationAllowed(
    task.value?.reviewStatus,
    hasAccessByCodes(['estimation:quote:edit']),
    task.value?.analysisStatus,
  ),
);
const processConfirmationPresentation = computed(() =>
  getProcessConfirmationPresentation(task.value),
);
const canConfirmProcess = computed(() =>
  isProcessConfirmationAllowed(task.value, hasAccessByCodes(['estimation:quote:process:confirm'])),
);
const canEditTimeFeedback = computed(
  () => task.value?.reviewStatus === 'FINALIZED' && hasAccessByCodes(['estimation:feedback:edit']),
);
const canDownloadDrawing = computed(() => hasAccessByCodes(['estimation:quote:drawing:download']));
const ocrRuntimePresentation = computed(() =>
  getOcrRuntimePresentation(
    ocrRuntimeLoading.value,
    ocrRuntimeLoadFailed.value,
    ocrRuntimeStatus.value?.status,
  ),
);
const drawingPreviewPages = computed(() =>
  [...(detail.value?.drawingPreviews ?? [])].sort((left, right) => left.pageNo - right.pageNo),
);
const drawingPreviewMeta = computed(() =>
  drawingPreviewPages.value.find((item) => item.pageNo === previewPageNo.value),
);
const timeFeedbackColumns = [
  { dataIndex: 'seqNo', title: '#', width: 50 },
  { dataIndex: 'processName', title: '工序', width: 140 },
  { dataIndex: 'predictedRunMinutesPerPiece', title: '预测运行分钟/件', width: 145 },
  { dataIndex: 'completedQuantity', title: '实际完成数量', width: 130 },
  { dataIndex: 'predictedRunTotalMinutes', title: '预测运行总分钟', width: 140 },
  { dataIndex: 'actualRunTotalMinutes', title: '实际运行总分钟', width: 145 },
  { dataIndex: 'runErrorRate', title: '运行误差率', width: 110 },
  { dataIndex: 'predictedSetupMinutes', title: '预测准结分钟', width: 125 },
  { dataIndex: 'actualSetupMinutes', title: '实际准结分钟', width: 125 },
  { dataIndex: 'setupErrorRate', title: '准结误差率', width: 110 },
  { dataIndex: 'occurredAt', title: '发生日期', width: 145 },
  { dataIndex: 'remark', title: '备注', width: 180 },
];

const [Grid, gridApi] = useVbenVxeGrid({
  formOptions: { collapsed: true, schema: useGridFormSchema(), submitOnEnter: true },
  gridOptions: {
    columns: useColumns(onActionClick),
    height: 'auto',
    keepSource: true,
    proxyConfig: {
      ajax: {
        query: async ({ page }, values) =>
          getQuotePage({ ...values, page: page.currentPage, pageSize: page.pageSize }),
      },
    },
    rowConfig: { keyField: 'id' },
    toolbarConfig: { custom: true, export: false, refresh: true, search: true, zoom: true },
  } as VxeTableGridOptions<EstimationQuoteApi.Task>,
});

function onActionClick({ code, row }: OnActionClickParams<EstimationQuoteApi.Task>) {
  if (code === 'view') openDetail(row.id);
  if (code === 'analyze') openDetail(row.id, true);
  if (code === 'copy') copyCurrent(row.id);
  if (code === 'submit') confirmSubmit(row);
  if (code === 'finalize') confirmFinalize(row);
  if (code === 'export') downloadQuote(row);
  if (code === 'void') openVoid(row.id);
  if (code === 'delete') confirmDelete(row);
}

async function submitCreate() {
  const drawing = createDrawingFile.value;
  if (creating.value || createForm.quantity <= 0 || !drawing) {
    if (!drawing) message.warning('请选择PDF图纸');
    return;
  }
  if (!createDrawingUploadLock.acquire()) return;
  creating.value = true;
  try {
    const id = await createQuoteWithDrawing(
      drawing,
      {
        attachDrawing,
        createQuote: () =>
          createQuote({
            ...createForm,
            customerName: createForm.customerName.trim() || undefined,
            expectedDeliveryDate: createForm.expectedDeliveryDate || undefined,
            materialCost: createForm.materialCost || 0,
            partName: createForm.partName.trim() || undefined,
            partNo: createForm.partNo.trim() || undefined,
            projectName: createForm.projectName.trim() || undefined,
            remark: createForm.remark.trim() || undefined,
          }),
        deleteCreationDraft,
        deleteUnattachedDrawing,
        uploadDrawing: (file, taskId) => uploadFile(file, 'machining_quote_drawing', taskId),
      },
      (scopes) => {
        let target = '已上传文件';
        if (scopes.length === 2) target = '草稿和已上传文件';
        else if (scopes[0] === 'task') target = '草稿';
        message.warning(`创建失败，${target}自动清理失败，请联系管理员处理`);
        if (scopes.includes('task')) refreshGrid();
      },
    );
    createOpen.value = false;
    resetCreateForm();
    message.success('测算任务和PDF图纸已创建');
    refreshGrid();
    await openDetail(id);
  } finally {
    createDrawingUploadLock.release();
    creating.value = false;
  }
}

const beforeCreateDrawingSelect: UploadProps['beforeUpload'] = async (file) => {
  const validationError = await validateDrawingPdf(file as File);
  if (validationError) {
    message.warning(validationError);
    return Upload.LIST_IGNORE;
  }
  createDrawingFile.value = file as File;
  return false;
};

function clearCreateDrawing() {
  createDrawingFile.value = undefined;
  createDrawingFileList.value = [];
}

function resetCreateForm() {
  Object.assign(createForm, defaultCreateForm());
  clearCreateDrawing();
}

const removeCreateDrawing: UploadProps['onRemove'] = () => {
  createDrawingFile.value = undefined;
  return true;
};

async function openDetail(id: string, autoAnalyze = false) {
  if (!isDetailPage.value || detailRouteTaskId.value !== id) {
    await router.push({
      name: 'EstimationQuoteDetail',
      params: { id },
      query: autoAnalyze ? { autoAnalyze: '1' } : undefined,
    });
    return;
  }
  clearPolling();
  clearDrawingPreview();
  const requestVersion = ++detailRequestVersion;
  detailTaskId.value = id;
  detailOpen.value = true;
  detailLoading.value = true;
  detailLoadFailed.value = false;
  detail.value = undefined;
  activeSchemeId.value = '';
  void loadOcrRuntimeStatus(requestVersion);
  try {
    const nextDetail = await getQuoteDetail(id);
    if (requestVersion !== detailRequestVersion || !detailOpen.value) return;
    detail.value = nextDetail;
    syncActiveScheme(nextDetail);
    clearPendingStepRemovals();
    syncFeatureForm();
    syncParameterForm();
    await loadDrawingPreview(id, requestVersion);
    if (requestVersion !== detailRequestVersion || !detailOpen.value) return;
    if (autoAnalyze) await runAnalysis();
    else if (shouldResumeAnalysisPolling(detail.value.task.analysisStatus)) startPolling();
  } catch {
    if (requestVersion === detailRequestVersion && !detail.value) {
      detailLoadFailed.value = true;
    }
  } finally {
    if (requestVersion === detailRequestVersion) detailLoading.value = false;
  }
}

async function loadOcrRuntimeStatus(requestVersion = detailRequestVersion) {
  ocrRuntimeStatus.value = undefined;
  ocrRuntimeLoading.value = true;
  ocrRuntimeLoadFailed.value = false;
  try {
    const nextStatus = await getOcrRuntimeStatus();
    if (requestVersion !== detailRequestVersion || !detailOpen.value) return;
    ocrRuntimeStatus.value = nextStatus;
  } catch {
    if (requestVersion === detailRequestVersion && detailOpen.value) {
      ocrRuntimeLoadFailed.value = true;
    }
  } finally {
    if (requestVersion === detailRequestVersion) ocrRuntimeLoading.value = false;
  }
}

function retryOcrRuntimeStatus() {
  if (!detailOpen.value || ocrRuntimeLoading.value) return;
  void loadOcrRuntimeStatus();
}

async function refreshDetail() {
  const id = task.value?.id;
  const requestVersion = detailRequestVersion;
  if (!id) return;
  const nextDetail = await getQuoteDetail(id);
  if (requestVersion !== detailRequestVersion || !detailOpen.value || task.value?.id !== id) {
    return;
  }
  detail.value = nextDetail;
  syncActiveScheme(nextDetail);
  clearPendingStepRemovals();
  syncFeatureForm();
  syncParameterForm();
  await loadDrawingPreview(id, requestVersion);
}

function syncActiveScheme(nextDetail: Detail) {
  if (nextDetail.schemes.some((item) => item.scheme.id === activeSchemeId.value)) return;
  const selectedSchemeExists = nextDetail.schemes.some(
    (item) => item.scheme.id === nextDetail.task.selectedSchemeId,
  );
  activeSchemeId.value = selectedSchemeExists
    ? (nextDetail.task.selectedSchemeId ?? '')
    : (nextDetail.schemes[0]?.scheme.id ?? '');
}

function syncParameterForm() {
  if (!detail.value) return;
  const value = detail.value.task;
  parameterForm.blankWeightKg = value.blankWeightKg;
  parameterForm.customerName = value.customerName ?? '';
  parameterForm.materialCost = value.materialCost ?? 0;
  parameterForm.materialLossCoefficient = value.materialLossCoefficient ?? 1;
  parameterForm.projectName = value.projectName ?? '';
  parameterForm.quantity = value.quantity;
  parameterForm.quoteDate = value.quoteDate ?? today();
  parameterForm.quoteType = value.quoteType;
  parameterForm.expectedDeliveryDate = value.expectedDeliveryDate ?? '';
  parameterForm.remark = value.remark ?? '';
}

function editParameters() {
  syncParameterForm();
  parameterOpen.value = true;
}

async function saveParameters() {
  if (!task.value || parameterSaving.value || parameterForm.quantity <= 0) return;
  parameterSaving.value = true;
  try {
    await updateQuoteParameters(task.value.id, {
      ...parameterForm,
      customerName: parameterForm.customerName.trim() || undefined,
      expectedDeliveryDate: parameterForm.expectedDeliveryDate || undefined,
      projectName: parameterForm.projectName.trim() || undefined,
      remark: parameterForm.remark.trim() || undefined,
    });
    parameterOpen.value = false;
    message.success('测算参数已更新，请重新计算报价');
    await refreshDetail();
    refreshGrid();
  } finally {
    parameterSaving.value = false;
  }
}

async function loadDrawingPreview(
  expectedTaskId = task.value?.id,
  requestVersion = detailRequestVersion,
  requestedPageNo = previewPageNo.value,
) {
  const currentTask = task.value;
  const pages = drawingPreviewPages.value;
  if (!expectedTaskId || !currentTask?.hasDrawing || pages.length === 0) {
    clearDrawingPreview();
    return;
  }
  const page = pages.find((item) => item.pageNo === requestedPageNo) ?? pages[0];
  if (!page) {
    clearDrawingPreview();
    return;
  }
  previewPageNo.value = page.pageNo;
  const nextKey = [expectedTaskId, page.analysisGeneration, page.pageNo].join(':');
  if (previewKey === nextKey && previewUrl.value) return;

  const previewVersion = ++previewRequestVersion;
  previewLoading.value = true;
  previewLoadFailed.value = false;
  try {
    const blob = (await getQuotePreviewPage(expectedTaskId, page.pageNo)) as unknown as Blob;
    if (
      previewVersion !== previewRequestVersion ||
      requestVersion !== detailRequestVersion ||
      !detailOpen.value ||
      task.value?.id !== expectedTaskId
    ) {
      return;
    }
    if (previewUrl.value) URL.revokeObjectURL(previewUrl.value);
    previewUrl.value = URL.createObjectURL(blob);
    previewKey = nextKey;
  } catch {
    if (previewVersion === previewRequestVersion && requestVersion === detailRequestVersion) {
      previewLoadFailed.value = true;
    }
  } finally {
    if (previewVersion === previewRequestVersion) previewLoading.value = false;
  }
}

function clearDrawingPreview() {
  previewRequestVersion += 1;
  previewLoading.value = false;
  previewLoadFailed.value = false;
  previewKey = '';
  previewPageNo.value = 1;
  if (previewUrl.value) URL.revokeObjectURL(previewUrl.value);
  previewUrl.value = '';
}

function changeDrawingPreviewPage(pageNo: unknown) {
  if (typeof pageNo !== 'number' || !task.value || previewLoading.value) return;
  loadDrawingPreview(task.value.id, detailRequestVersion, pageNo);
}

function syncFeatureForm() {
  if (!detail.value) return;
  const value = detail.value.task;
  featureForm.category = value.category ?? '';
  featureForm.blankWeightKg = value.blankWeightKg;
  featureForm.dimensions = value.dimensions ?? '';
  featureForm.drawingRevision = value.drawingRevision ?? '';
  featureForm.materialCode = value.materialCode ?? '';
  featureForm.materialCost = value.materialCost ?? 0;
  featureForm.materialLossCoefficient = value.materialLossCoefficient ?? 1;
  featureForm.materialName = value.materialName ?? '';
  featureForm.partName = value.partName ?? '';
  featureForm.partNo = value.partNo ?? '';
  featureForm.structureFeatures = value.structureFeatures ?? '';
  featureForm.surfaceRoughness = value.surfaceRoughness ?? '';
  featureForm.surfaceTreatment = value.surfaceTreatment ?? '';
  featureForm.technicalRequirements = value.technicalRequirements ?? '';
  featureForm.toleranceRequirements = value.toleranceRequirements ?? '';
}

function featureMeta(field: string) {
  const source = recognizedResult.value?.fieldSources?.[field];
  const confidence = recognizedResult.value?.fieldConfidences?.[field];
  return formatFeatureMeta(featuresManuallyConfirmed.value ?? false, source, confidence);
}

async function downloadDrawing() {
  if (
    !task.value ||
    !detail.value?.drawingFile ||
    !canDownloadDrawing.value ||
    drawingDownloading.value
  ) {
    return;
  }
  drawingDownloading.value = true;
  try {
    const blob = (await getQuoteDrawing(task.value.id)) as unknown as Blob;
    const url = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = detail.value.drawingFile.originalName;
    link.click();
    URL.revokeObjectURL(url);
  } finally {
    drawingDownloading.value = false;
  }
}

const beforeUpload: UploadProps['beforeUpload'] = async (file) => {
  const currentTask = task.value;
  if (!currentTask || !drawingUploadLock.acquire()) return Upload.LIST_IGNORE;
  let uploadedId: string | undefined;
  let attached = false;
  try {
    const validationError = await validateDrawingPdf(file as File);
    if (validationError) {
      message.warning(validationError);
      return Upload.LIST_IGNORE;
    }
    const uploadedDrawing = await runDrawingUploadAfterConfirmation(
      currentTask.hasDrawing,
      confirmDrawingReplacement,
      async () => {
        uploading.value = true;
        uploadingFileName.value = file.name;
        const uploaded = await uploadFile(file as File, 'machining_quote_drawing', currentTask.id);
        uploadedId = uploaded.id;
        await attachDrawing(currentTask.id, uploaded.id);
        attached = true;
        message.success('PDF图纸上传成功');
        await refreshDetail();
        refreshGrid();
      },
    );
    if (!uploadedDrawing) return Upload.LIST_IGNORE;
  } catch (error) {
    if (uploadedId && !attached) {
      try {
        await deleteUnattachedDrawing(currentTask.id, uploadedId);
      } catch {
        message.warning('图纸关联失败，且已上传文件自动清理失败，请联系管理员处理');
      }
    }
    throw error;
  } finally {
    drawingUploadLock.release();
    uploading.value = false;
    uploadingFileName.value = '';
  }
  return false;
};

function confirmDrawingReplacement() {
  return new Promise<boolean>((resolve) => {
    let settled = false;
    const finish = (confirmed: boolean) => {
      if (settled) return;
      settled = true;
      resolve(confirmed);
    };
    Modal.confirm({
      cancelText: '取消',
      content: '替换后，原有的分析、候选、方案和金额都会失效，需要重新分析并报价。',
      okText: '确认替换',
      okType: 'danger',
      onCancel: () => finish(false),
      onOk: () => finish(true),
      title: '确认替换PDF图纸？',
    });
  });
}

async function runAnalysis() {
  if (!task.value || analyzing.value) return;
  analyzing.value = true;
  try {
    await analyzeQuote(task.value.id);
    message.success('分析任务已提交');
    await refreshDetail();
    startPolling();
  } finally {
    analyzing.value = false;
  }
}

async function cancelAnalysis() {
  if (!task.value || cancellingAnalysis.value) return;
  cancellingAnalysis.value = true;
  try {
    await cancelQuoteAnalysis(task.value.id);
    clearPolling();
    message.success('图纸分析已取消');
    await refreshDetail();
    refreshGrid();
  } finally {
    cancellingAnalysis.value = false;
  }
}

function startPolling() {
  clearPolling();
  if (!task.value) return;
  const id = task.value.id;
  const version = pollingVersion;
  pollTimer = setInterval(async () => {
    if (pollingProgress || version !== pollingVersion) return;
    pollingProgress = true;
    try {
      const progress = await getQuoteProgress(id);
      if (version !== pollingVersion || !detailOpen.value || detail.value?.task.id !== id) {
        return;
      }
      detail.value.task = progress;
      if (progress.analysisStatus !== 'ANALYZING') {
        clearPolling();
        await refreshDetail();
        refreshGrid();
        if (progress.analysisStatus === 'FAILED') message.error('图纸分析失败，请查看原因');
        else message.success('图纸分析完成');
      }
    } catch {
      // 临时失败时保留下一轮轮询，统一交由请求层记录错误。
    } finally {
      if (version === pollingVersion) pollingProgress = false;
    }
  }, 2000);
}

function clearPolling() {
  if (pollTimer) clearInterval(pollTimer);
  pollTimer = undefined;
  pollingProgress = false;
  pollingVersion += 1;
}

function closeDetail() {
  detailRequestVersion += 1;
  historySearchVersion += 1;
  detailLoading.value = false;
  detailLoadFailed.value = false;
  detailTaskId.value = '';
  detail.value = undefined;
  activeSchemeId.value = '';
  ocrRuntimeStatus.value = undefined;
  ocrRuntimeLoading.value = false;
  ocrRuntimeLoadFailed.value = false;
  historyOptions.value = [];
  historySearching.value = false;
  manualHistoryId.value = undefined;
  clearPolling();
  clearDrawingPreview();
  void router.push({ name: 'EstimationQuote' });
}

async function saveFeatures() {
  if (!task.value || saving.value) return;
  const partNo = featureForm.partNo.trim();
  if (!partNo) {
    message.warning('请填写零件号');
    return;
  }
  saving.value = true;
  try {
    await updateQuoteFeatures(task.value.id, { ...featureForm, partNo });
    message.success('识别结果已人工确认');
    await refreshDetail();
    refreshGrid();
  } finally {
    saving.value = false;
  }
}

function predictedRunTotal(item: Record<string, any>) {
  if (item.predictedRunTotalMinutes !== null && item.predictedRunTotalMinutes !== undefined) {
    return Number(item.predictedRunTotalMinutes);
  }
  if (item.completedQuantity === null || item.completedQuantity === undefined) return undefined;
  return Number(item.predictedRunMinutesPerPiece || 0) * item.completedQuantity;
}

function formatErrorRate(value?: null | number) {
  return value === null || value === undefined ? '-' : `${(Number(value) * 100).toFixed(2)}%`;
}

async function saveActualTime() {
  if (!task.value || !detail.value || !canEditTimeFeedback.value || savingFeedback.value) return;
  const entered = detail.value.timeFeedback.items.filter((item) => hasTimeFeedbackEntry(item));
  if (entered.length === 0) {
    message.warning('请至少填写一道工序的实际工时');
    return;
  }
  if (entered.some((item) => !isTimeFeedbackComplete(item))) {
    message.warning('已填写工序必须同时填写完成数量、实际运行总分钟和实际准结分钟');
    return;
  }
  savingFeedback.value = true;
  try {
    await saveTimeFeedback(
      task.value.id,
      entered.map((item) => ({
        actualRunTotalMinutes: Number(item.actualRunTotalMinutes),
        actualSetupMinutes: Number(item.actualSetupMinutes),
        completedQuantity: Number(item.completedQuantity),
        occurredAt: item.occurredAt || undefined,
        remark: item.remark?.trim() || undefined,
        stepId: item.stepId,
      })),
    );
    message.success('实际工时已保存，预测误差已重新计算');
    await refreshDetail();
  } finally {
    savingFeedback.value = false;
  }
}

async function chooseCandidate(candidateId: string) {
  if (!task.value || pendingAction.value) return;
  pendingAction.value = `candidate:${candidateId}`;
  try {
    await selectCandidate(task.value.id, candidateId);
    message.success('历史零件已选择');
    await refreshDetail();
  } finally {
    pendingAction.value = '';
  }
}

async function viewCandidateDrawing(candidateId: string) {
  if (!task.value || !canDownloadDrawing.value || candidateDrawingLoading.value) return;
  candidateDrawingLoading.value = candidateId;
  try {
    const blob = (await getCandidateDrawing(task.value.id, candidateId)) as unknown as Blob;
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
    candidateDrawingLoading.value = '';
  }
}

async function searchHistory(keyword = '') {
  const requestVersion = ++historySearchVersion;
  historySearching.value = true;
  try {
    const options = await searchQuoteHistory(keyword);
    if (requestVersion === historySearchVersion && detailOpen.value) {
      historyOptions.value = options;
    }
  } finally {
    if (requestVersion === historySearchVersion) historySearching.value = false;
  }
}

async function chooseManualHistory() {
  if (!task.value || !manualHistoryId.value || pendingAction.value) return;
  pendingAction.value = 'history-select';
  try {
    await selectHistoryPart(task.value.id, manualHistoryId.value);
    message.success('已人工指定历史零件并重建方案');
    manualHistoryId.value = undefined;
    await refreshDetail();
  } finally {
    pendingAction.value = '';
  }
}

function addStep(item: SchemeDetail) {
  item.steps.push(createDefaultQuoteStep(item.steps.length + 1));
}

async function saveCosts(item: SchemeDetail) {
  if (pendingAction.value) return;
  pendingAction.value = `${item.scheme.id}:costs`;
  try {
    await updateSchemeCosts(item.scheme.id, {
      inspectionAmount: item.scheme.inspectionAmount || 0,
      otherAmount: item.scheme.otherAmount || 0,
      outsourcingAmount: item.scheme.outsourcingAmount || 0,
      toolingAmount: item.scheme.toolingAmount || 0,
    });
    message.success('方案费用已保存，请重新计算报价');
    await refreshDetail();
  } finally {
    pendingAction.value = '';
  }
}

function requestRemoveStep(item: SchemeDetail, index: number) {
  const step = item.steps[index];
  if (!step?.id) {
    removeStep(item, index);
    return;
  }
  pendingStepRemoval.value = { index, item };
  removeStepReason.value = '';
  removeStepOpen.value = true;
}

function clearPendingStepRemovals() {
  for (const key of Object.keys(removedStepsByScheme)) delete removedStepsByScheme[key];
  removeStepOpen.value = false;
  removeStepReason.value = '';
  pendingStepRemoval.value = undefined;
}

function confirmRemoveStep() {
  const pending = pendingStepRemoval.value;
  const reason = removeStepReason.value.trim();
  if (!pending || !reason) {
    message.warning('请填写删除原因');
    return;
  }
  const step = pending.item.steps[pending.index];
  if (!step?.id) return;
  (removedStepsByScheme[pending.item.scheme.id] ??= []).push({ id: step.id, reason });
  removeStep(pending.item, pending.index);
  removeStepOpen.value = false;
  pendingStepRemoval.value = undefined;
}

function removeStep(item: SchemeDetail, index: number) {
  item.steps.splice(index, 1);
  item.steps.forEach((step, i) => (step.seqNo = i + 1));
}

async function saveSteps(item: SchemeDetail) {
  if (pendingAction.value) return;
  if (item.steps.some((step) => !step.processName.trim())) {
    message.warning('请填写所有工序名称');
    return;
  }
  if (item.steps.some((step) => !step.id && !step.changeReason?.trim())) {
    message.warning('新增工序必须填写调整原因');
    return;
  }
  pendingAction.value = `${item.scheme.id}:save`;
  try {
    await saveSchemeSteps(item.scheme.id, item.steps, removedStepsByScheme[item.scheme.id] ?? []);
    delete removedStepsByScheme[item.scheme.id];
    message.success('工序已保存');
    await refreshDetail();
  } finally {
    pendingAction.value = '';
  }
}

async function calculate(item: SchemeDetail) {
  if (pendingAction.value) return;
  pendingAction.value = `${item.scheme.id}:calculate`;
  try {
    await calculateScheme(item.scheme.id);
    message.success('工时与加工费已计算');
    await refreshDetail();
  } finally {
    pendingAction.value = '';
  }
}

async function selectSchemeValue(schemeId: string) {
  if (!task.value || pendingAction.value) return;
  pendingAction.value = `scheme-select:${schemeId}`;
  try {
    await chooseScheme(task.value.id, schemeId);
    message.success('报价方案已选择');
    await refreshDetail();
  } finally {
    pendingAction.value = '';
  }
}

async function switchScheme(schemeId: string) {
  activeSchemeId.value = schemeId;
  if (!canModifyAnalyzedQuote.value || task.value?.selectedSchemeId === schemeId) return;
  await selectSchemeValue(schemeId);
}

function requestProcessConfirmation() {
  const currentTask = task.value;
  const schemeId = currentTask?.selectedSchemeId;
  if (!currentTask || !schemeId || pendingAction.value || !canConfirmProcess.value) return;
  const schemeName =
    detail.value?.schemes.find((item) => item.scheme.id === schemeId)?.scheme.name ??
    '当前报价方案';
  Modal.confirm({
    content: `确认“${schemeName}”的工序、工时和计价系数？确认后方可提交审核。`,
    okText: '确认工艺',
    onOk: async () => {
      if (pendingAction.value) return;
      pendingAction.value = 'process-confirm';
      try {
        await confirmProcess(currentTask.id, schemeId);
        message.success('工艺方案已确认');
        await refreshDetail();
        refreshGrid();
      } finally {
        pendingAction.value = '';
      }
    },
    title: '工艺确认',
  });
}

function submitForReview() {
  if (!task.value) return;
  confirmSubmit(task.value);
}

async function withdrawReview() {
  if (!task.value || pendingAction.value) return;
  pendingAction.value = 'withdraw';
  try {
    await withdrawQuote(task.value.id);
    message.success('报价已撤回，可继续修改');
    await refreshDetail();
    refreshGrid();
  } finally {
    pendingAction.value = '';
  }
}

async function submitReview() {
  if (!task.value || pendingAction.value) return;
  if (!reviewApproved.value && !reviewComment.value.trim()) {
    message.warning('驳回时必须填写原因');
    return;
  }
  pendingAction.value = 'review';
  try {
    await reviewQuote(task.value.id, reviewApproved.value, reviewComment.value.trim() || undefined);
    reviewOpen.value = false;
    message.success(reviewApproved.value ? '报价审核通过' : '报价已驳回');
    await refreshDetail();
    refreshGrid();
  } finally {
    pendingAction.value = '';
  }
}

function openReview() {
  const nextInput = createDefaultReviewInput();
  reviewApproved.value = nextInput.approved;
  reviewComment.value = nextInput.comment;
  reviewOpen.value = true;
}

function finalizeCurrent() {
  if (!task.value) return;
  confirmFinalize(task.value);
}

async function archiveHistory() {
  if (!task.value || pendingAction.value) return;
  pendingAction.value = 'archive';
  try {
    await archiveQuoteHistory(task.value.id);
    message.success('已沉淀为历史零件及工序样本');
  } finally {
    pendingAction.value = '';
  }
}

function voidCurrent() {
  if (!task.value) return;
  openVoid(task.value.id);
}

function openVoid(id: string) {
  voidTaskId.value = id;
  voidReason.value = '';
  voidOpen.value = true;
}

async function submitVoid() {
  const id = voidTaskId.value;
  if (!id || pendingAction.value || !voidReason.value.trim()) {
    message.warning('请输入作废原因');
    return;
  }
  pendingAction.value = 'void';
  try {
    await voidQuote(id, voidReason.value.trim());
    voidOpen.value = false;
    voidTaskId.value = undefined;
    message.success('正式报价已作废');
    if (task.value?.id === id) await refreshDetail();
    refreshGrid();
  } finally {
    pendingAction.value = '';
  }
}

async function copyCurrent(id: string) {
  if (pendingAction.value) return;
  pendingAction.value = `copy:${id}`;
  try {
    const copiedId = await copyQuoteVersion(id);
    message.success('已复制为新的草稿版本');
    refreshGrid();
    await openDetail(copiedId);
  } finally {
    pendingAction.value = '';
  }
}

function confirmDelete(row: EstimationQuoteApi.Task) {
  Modal.confirm({
    content: `删除草稿 ${row.taskNo}？`,
    okButtonProps: { danger: true },
    okText: '删除',
    onOk: async () => {
      await deleteQuote(row.id);
      message.success('草稿已删除');
      refreshGrid();
    },
    title: '删除草稿',
  });
}

function confirmSubmit(row: EstimationQuoteApi.Task) {
  if (pendingAction.value) return;
  if (!isCurrentProcessConfirmed(row)) {
    message.warning('请先完成当前报价方案的工艺确认');
    return;
  }
  Modal.confirm({
    content: `提交报价 ${row.taskNo} 进入审核？`,
    okText: '提交审核',
    onOk: async () => {
      if (pendingAction.value) return;
      pendingAction.value = 'submit';
      try {
        await submitQuote(row.id);
        message.success('报价已提交审核');
        refreshGrid();
        if (task.value?.id === row.id) await refreshDetail();
      } finally {
        pendingAction.value = '';
      }
    },
    title: '提交审核',
  });
}

function confirmFinalize(row: EstimationQuoteApi.Task) {
  if (pendingAction.value) return;
  Modal.confirm({
    content: `将报价 ${row.taskNo} 定稿？定稿后不能直接修改。`,
    okText: '确认定稿',
    onOk: async () => {
      if (pendingAction.value) return;
      pendingAction.value = 'finalize';
      try {
        await finalizeQuote(row.id);
        message.success('正式报价已定稿并保存快照');
        refreshGrid();
        if (task.value?.id === row.id) await refreshDetail();
      } finally {
        pendingAction.value = '';
      }
    },
    title: '正式定稿',
  });
}

async function downloadQuote(row: EstimationQuoteApi.Task) {
  if (pendingAction.value) return;
  pendingAction.value = `export:${row.id}`;
  try {
    const blob = (await exportQuote(row.id)) as unknown as Blob;
    const url = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = `${row.taskNo}-加工报价.csv`;
    link.click();
    URL.revokeObjectURL(url);
  } finally {
    pendingAction.value = '';
  }
}

function refreshGrid() {
  if (!isDetailPage.value) gridApi.query();
}

watch(
  detailRouteTaskId,
  (id) => {
    if (!id) return;
    const autoAnalyze = route.query.autoAnalyze === '1';
    void openDetail(id, autoAnalyze).finally(() => {
      if (!autoAnalyze || detailRouteTaskId.value !== id) return;
      const { autoAnalyze: _autoAnalyze, ...query } = route.query;
      void router.replace({ query });
    });
  },
  { immediate: true },
);

onMounted(() => {
  if (isDetailPage.value) return;
  const id = getQuoteDetailTaskId(route.query[QUOTE_DETAIL_QUERY_KEY]);
  if (id) void openDetail(id);
});

onUnmounted(() => {
  clearPolling();
  clearDrawingPreview();
});
</script>

<template>
  <Page auto-content-height>
    <Grid v-if="!isDetailPage" table-title="工时测算与加工报价">
      <template #toolbar-tools>
        <AccessControl type="code" :codes="['estimation:quote:add']">
          <Button type="primary" @click="createOpen = true">
            <Plus class="size-5" />新建测算
          </Button>
        </AccessControl>
      </template>
    </Grid>

    <Modal
      v-model:open="createOpen"
      :confirm-loading="creating"
      :ok-button-props="{ disabled: !createDrawingFile }"
      ok-text="创建并上传"
      title="新建工时测算"
      @cancel="clearCreateDrawing"
      @ok="submitCreate"
    >
      <Form layout="vertical">
        <div class="grid grid-cols-1 gap-x-4 sm:grid-cols-2">
          <FormItem label="客户"><Input v-model:value="createForm.customerName" /></FormItem>
          <FormItem label="项目"><Input v-model:value="createForm.projectName" /></FormItem>
          <FormItem label="零件号"><Input v-model:value="createForm.partNo" /></FormItem>
          <FormItem label="图纸版次"><Input v-model:value="createForm.drawingRevision" /></FormItem>
          <FormItem label="零件名称"><Input v-model:value="createForm.partName" /></FormItem>
          <FormItem label="加工数量" required>
            <InputNumber v-model:value="createForm.quantity" :min="1" class="w-full" />
          </FormItem>
          <FormItem label="报价类型" required>
            <Select v-model:value="createForm.quoteType">
              <SelectOption value="PROCESSING_ONLY">仅加工费</SelectOption>
              <SelectOption value="PROCESSING_WITH_MATERIAL">加工费+材料费</SelectOption>
            </Select>
          </FormItem>
          <FormItem label="报价日期" required>
            <Input v-model:value="createForm.quoteDate" type="date" />
          </FormItem>
          <FormItem label="期望交期">
            <Input v-model:value="createForm.expectedDeliveryDate" type="date" />
          </FormItem>
          <template v-if="createForm.quoteType === 'PROCESSING_WITH_MATERIAL'">
            <FormItem label="单件毛坯重量(kg)">
              <InputNumber
                v-model:value="createForm.blankWeightKg"
                :min="0"
                :precision="6"
                class="w-full"
              />
            </FormItem>
            <FormItem label="材料损耗系数">
              <InputNumber
                v-model:value="createForm.materialLossCoefficient"
                :min="0.000001"
                :precision="6"
                class="w-full"
              />
            </FormItem>
            <FormItem label="整批手工材料成本">
              <InputNumber
                v-model:value="createForm.materialCost"
                :min="0"
                :precision="4"
                class="w-full"
              />
            </FormItem>
          </template>
        </div>
        <FormItem label="备注"><Textarea v-model:value="createForm.remark" :rows="3" /></FormItem>
        <FormItem label="PDF图纸" required>
          <Upload
            v-model:file-list="createDrawingFileList"
            accept=".pdf,application/pdf"
            :before-upload="beforeCreateDrawingSelect"
            :disabled="creating"
            :max-count="1"
            @remove="removeCreateDrawing"
          >
            <Button :disabled="creating">选择PDF</Button>
          </Upload>
          <div v-if="createDrawingFile" class="mt-1 text-sm text-gray-500">
            {{ createDrawingFile.name }} · {{ formatFileSize(createDrawingFile.size) }}
          </div>
        </FormItem>
      </Form>
    </Modal>

    <Modal
      v-model:open="parameterOpen"
      :confirm-loading="parameterSaving"
      title="修改测算参数"
      @ok="saveParameters"
    >
      <Form layout="vertical">
        <div class="grid grid-cols-1 gap-x-4 sm:grid-cols-2">
          <FormItem label="客户"><Input v-model:value="parameterForm.customerName" /></FormItem>
          <FormItem label="项目"><Input v-model:value="parameterForm.projectName" /></FormItem>
          <FormItem label="加工数量" required>
            <InputNumber v-model:value="parameterForm.quantity" :min="1" class="w-full" />
          </FormItem>
          <FormItem label="报价类型" required>
            <Select v-model:value="parameterForm.quoteType">
              <SelectOption value="PROCESSING_ONLY">仅加工费</SelectOption>
              <SelectOption value="PROCESSING_WITH_MATERIAL">加工费+材料费</SelectOption>
            </Select>
          </FormItem>
          <FormItem label="报价日期" required>
            <Input v-model:value="parameterForm.quoteDate" type="date" />
          </FormItem>
          <FormItem label="期望交期">
            <Input v-model:value="parameterForm.expectedDeliveryDate" type="date" />
          </FormItem>
          <template v-if="parameterForm.quoteType === 'PROCESSING_WITH_MATERIAL'">
            <FormItem label="单件毛坯重量(kg)">
              <InputNumber
                v-model:value="parameterForm.blankWeightKg"
                :min="0"
                :precision="6"
                class="w-full"
              />
            </FormItem>
            <FormItem label="材料损耗系数">
              <InputNumber
                v-model:value="parameterForm.materialLossCoefficient"
                :min="0.000001"
                :precision="6"
                class="w-full"
              />
            </FormItem>
            <FormItem label="整批手工材料成本">
              <InputNumber
                v-model:value="parameterForm.materialCost"
                :min="0"
                :precision="4"
                class="w-full"
              />
            </FormItem>
          </template>
        </div>
        <FormItem label="备注">
          <Textarea v-model:value="parameterForm.remark" :rows="3" />
        </FormItem>
      </Form>
    </Modal>

    <div v-if="isDetailPage" class="h-full overflow-auto rounded-lg bg-card p-4">
      <div class="mb-4 flex flex-wrap items-center justify-between gap-3">
        <Space>
          <Button @click="closeDetail">返回列表</Button>
          <span class="text-lg font-semibold">测算报价工作区</span>
        </Space>
        <Button :disabled="!detailTaskId" @click="openDetail(detailTaskId)">刷新</Button>
      </div>
      <div v-if="detailLoading" class="p-8 text-center">加载中...</div>
      <Alert
        v-else-if="detailLoadFailed"
        message="测算详情加载失败"
        description="请检查网络后重新加载当前任务。"
        show-icon
        type="error"
      >
        <template #action>
          <Button :disabled="!detailTaskId" @click="openDetail(detailTaskId)">重新加载</Button>
        </template>
      </Alert>
      <template v-else-if="detail && task">
        <div
          class="mb-5 flex flex-wrap items-center justify-between gap-4 rounded-lg bg-gray-50 p-3"
        >
          <Space size="middle" wrap>
            <Tag color="blue">{{ task.taskNo }}</Tag>
            <Tag>{{ analysisStatusText[task.analysisStatus] }}</Tag>
            <Tag>{{ reviewStatusText[task.reviewStatus] }}</Tag>
            <Tag :color="processConfirmationPresentation.color">
              {{ processConfirmationPresentation.text }}
            </Tag>
            <span>数量：{{ task.quantity }} 件</span>
            <strong v-if="task.finalAmount != null">
              正式未税单价：¥{{ Number(task.finalUnitAmount || 0).toFixed(2) }} / 总价：¥{{
                Number(task.finalAmount).toFixed(2)
              }}
            </strong>
          </Space>
          <Space size="middle" wrap>
            <AccessControl v-if="canEdit" type="code" :codes="['estimation:quote:edit']">
              <Button @click="editParameters">修改数量/报价参数</Button>
            </AccessControl>
            <AccessControl type="code" :codes="['estimation:quote:add']">
              <Upload
                v-if="canEdit"
                accept=".pdf,application/pdf"
                :before-upload="beforeUpload"
                :disabled="uploading"
                :show-upload-list="false"
              >
                <Button :loading="uploading">
                  {{ task.hasDrawing ? '替换PDF' : '上传PDF' }}
                </Button>
              </Upload>
              <span v-if="uploadingFileName" class="text-sm text-gray-500">
                正在上传：{{ uploadingFileName }}
              </span>
            </AccessControl>
            <AccessControl
              v-if="canEditReviewState"
              type="code"
              :codes="['estimation:quote:analyze']"
            >
              <Button
                :disabled="!task.hasDrawing || task.analysisStatus === 'ANALYZING'"
                :loading="analyzing || task.analysisStatus === 'ANALYZING'"
                @click="runAnalysis"
              >
                分析图纸
              </Button>
              <Button
                v-if="task.analysisStatus === 'ANALYZING'"
                danger
                :loading="cancellingAnalysis"
                @click="cancelAnalysis"
              >
                取消分析
              </Button>
            </AccessControl>
            <AccessControl
              v-if="canEditReviewState"
              type="code"
              :codes="['estimation:quote:process:confirm']"
            >
              <Button
                :disabled="!canConfirmProcess"
                :loading="pendingAction === 'process-confirm'"
                @click="requestProcessConfirmation"
              >
                确认工艺
              </Button>
            </AccessControl>
            <AccessControl type="code" :codes="['estimation:quote:edit']">
              <Button
                v-if="canEdit"
                :disabled="
                  task.analysisStatus !== 'ANALYZED' ||
                  !task.selectedSchemeId ||
                  !isCurrentProcessConfirmed(task)
                "
                :loading="pendingAction === 'submit'"
                type="primary"
                @click="submitForReview"
              >
                提交审核
              </Button>
              <Button
                v-if="task.reviewStatus === 'PENDING_REVIEW'"
                :loading="pendingAction === 'withdraw'"
                @click="withdrawReview"
              >
                撤回
              </Button>
            </AccessControl>
            <AccessControl type="code" :codes="['estimation:quote:review']">
              <Button v-if="task.reviewStatus === 'PENDING_REVIEW'" @click="openReview">
                审核
              </Button>
            </AccessControl>
            <AccessControl type="code" :codes="['estimation:quote:finalize']">
              <Button
                v-if="task.reviewStatus === 'APPROVED'"
                :loading="pendingAction === 'finalize'"
                type="primary"
                @click="finalizeCurrent"
              >
                定稿
              </Button>
            </AccessControl>
            <AccessControl type="code" :codes="['estimation:quote:void']">
              <Button v-if="task.reviewStatus === 'FINALIZED'" danger @click="voidCurrent">
                作废
              </Button>
            </AccessControl>
            <AccessControl type="code" :codes="['estimation:quote:add']">
              <Button
                v-if="task.reviewStatus === 'FINALIZED'"
                :loading="pendingAction === `copy:${task.id}`"
                @click="copyCurrent(task.id)"
              >
                复制新版本
              </Button>
            </AccessControl>
            <AccessControl type="code" :codes="['estimation:quote:export']">
              <Button
                v-if="task.reviewStatus === 'FINALIZED'"
                :loading="pendingAction === `export:${task.id}`"
                @click="downloadQuote(task)"
              >
                导出报价
              </Button>
            </AccessControl>
            <AccessControl type="code" :codes="['estimation:history:manage']">
              <Button
                v-if="task.reviewStatus === 'FINALIZED'"
                :loading="pendingAction === 'archive'"
                @click="archiveHistory"
              >
                沉淀历史样本
              </Button>
            </AccessControl>
          </Space>
        </div>

        <Alert
          v-if="task.analysisStatus === 'NEED_CONFIRM'"
          class="mb-4"
          message="图纸关键字段置信度不足，请人工补录并确认后再报价。"
          show-icon
          type="warning"
        />
        <Alert
          v-if="task.analysisStatus === 'FAILED'"
          class="mb-4"
          :message="detail.latestAnalysis?.errorMessage || '图纸分析失败'"
          show-icon
          type="error"
        />

        <Descriptions bordered class="mb-5" size="small" :column="{ xs: 1, sm: 2, lg: 3, xl: 4 }">
          <DescriptionsItem label="客户">{{ task.customerName || '-' }}</DescriptionsItem>
          <DescriptionsItem label="项目">{{ task.projectName || '-' }}</DescriptionsItem>
          <DescriptionsItem label="零件号">{{ task.partNo || '-' }}</DescriptionsItem>
          <DescriptionsItem label="零件名称">{{ task.partName || '-' }}</DescriptionsItem>
          <DescriptionsItem label="材料">{{ task.materialName || '-' }}</DescriptionsItem>
          <DescriptionsItem label="尺寸">{{ task.dimensions || '-' }}</DescriptionsItem>
          <DescriptionsItem label="报价日期">{{ task.quoteDate || '-' }}</DescriptionsItem>
          <DescriptionsItem label="期望交期">
            {{ task.expectedDeliveryDate || '-' }}
          </DescriptionsItem>
          <DescriptionsItem label="分析提供方">
            {{ detail.latestAnalysis?.provider || '-' }}
          </DescriptionsItem>
          <DescriptionsItem label="提供方版本">
            {{ detail.latestAnalysis?.providerVersion || '-' }}
          </DescriptionsItem>
          <DescriptionsItem label="分析批次">
            {{ task.analysisGeneration == null ? '-' : task.analysisGeneration }}
          </DescriptionsItem>
          <DescriptionsItem label="置信度">
            {{
              detail.latestAnalysis
                ? `${(Number(detail.latestAnalysis.confidence) * 100).toFixed(0)}%`
                : '-'
            }}
          </DescriptionsItem>
          <DescriptionsItem label="本地OCR" :span="{ xs: 1, sm: 2, lg: 3, xl: 4 }">
            <Space size="small" wrap>
              <Tag :color="ocrRuntimePresentation.color">
                {{ ocrRuntimePresentation.text }}
              </Tag>
              <span v-if="ocrRuntimeLoadFailed">OCR状态获取失败，请检查网络后重试。</span>
              <span v-else-if="ocrRuntimeLoading">正在检查本地OCR运行环境...</span>
              <span v-else>{{ ocrRuntimeStatus?.message || '-' }}</span>
              <span v-if="ocrRuntimeStatus?.runtimeVersion">
                Tesseract {{ ocrRuntimeStatus.runtimeVersion }}
              </span>
              <Button
                v-if="ocrRuntimePresentation.retryable"
                size="small"
                type="link"
                @click="retryOcrRuntimeStatus"
              >
                重试
              </Button>
            </Space>
          </DescriptionsItem>
        </Descriptions>

        <Tabs>
          <TabPane key="drawing" tab="图纸预览">
            <Descriptions
              v-if="detail.drawingFile"
              bordered
              class="mb-4"
              size="small"
              :column="{ xs: 1, sm: 2, lg: 3 }"
            >
              <DescriptionsItem label="文件名">
                {{ detail.drawingFile.originalName }}
              </DescriptionsItem>
              <DescriptionsItem label="文件大小">
                {{ formatFileSize(detail.drawingFile.size) }}
              </DescriptionsItem>
              <DescriptionsItem label="操作">
                <AccessControl type="code" :codes="['estimation:quote:drawing:download']">
                  <Button :loading="drawingDownloading" size="small" @click="downloadDrawing">
                    下载原图
                  </Button>
                </AccessControl>
              </DescriptionsItem>
              <DescriptionsItem label="分析预览" :span="{ xs: 1, sm: 2, lg: 3 }">
                <template v-if="detail.drawingPreviews.length > 0">
                  已安全生成 {{ detail.drawingPreviews.length }} /
                  {{ detail.drawingPreviews[0]?.pageCount }} 页
                </template>
                <span v-else>尚未生成</span>
              </DescriptionsItem>
              <DescriptionsItem label="SHA-256" :span="{ xs: 1, sm: 2, lg: 3 }">
                <span class="break-all font-mono">{{ detail.drawingFile.hash || '-' }}</span>
              </DescriptionsItem>
            </Descriptions>
            <template v-if="drawingPreviewPages.length > 0">
              <Space class="mb-3" wrap>
                <span>预览页</span>
                <Select
                  v-model:value="previewPageNo"
                  class="w-28"
                  :disabled="previewLoading"
                  @change="changeDrawingPreviewPage"
                >
                  <SelectOption
                    v-for="page in drawingPreviewPages"
                    :key="page.pageNo"
                    :value="page.pageNo"
                  >
                    第 {{ page.pageNo }} 页
                  </SelectOption>
                </Select>
                <span v-if="drawingPreviewMeta" class="text-sm text-gray-500">
                  {{ drawingPreviewMeta.width }} × {{ drawingPreviewMeta.height }} ·
                  {{ formatFileSize(drawingPreviewMeta.size) }}
                </span>
              </Space>
              <div v-if="previewLoading" class="p-8 text-center">预览加载中...</div>
              <Alert
                v-else-if="previewLoadFailed"
                message="当前页预览加载失败"
                show-icon
                type="error"
              >
                <template #action>
                  <Button @click="changeDrawingPreviewPage(previewPageNo)">重新加载</Button>
                </template>
              </Alert>
              <div v-else-if="previewUrl" class="max-h-[720px] overflow-auto bg-gray-100 p-3">
                <img
                  :alt="`PDF图纸第${previewPageNo}页预览`"
                  class="mx-auto max-w-full"
                  :src="previewUrl"
                />
              </div>
            </template>
            <Empty
              v-else
              :description="task.hasDrawing ? '分析后生成逐页安全预览' : '请先上传PDF图纸'"
            />
          </TabPane>
          <TabPane key="features" tab="基础识别">
            <Form :disabled="!canConfirmFeatures" layout="vertical">
              <div class="grid grid-cols-1 gap-x-4 md:grid-cols-2 xl:grid-cols-3">
                <FormItem :extra="featureMeta('partNo')" label="零件号" required>
                  <Input v-model:value="featureForm.partNo" />
                </FormItem>
                <FormItem :extra="featureMeta('drawingRevision')" label="图纸版次">
                  <Input v-model:value="featureForm.drawingRevision" />
                </FormItem>
                <FormItem :extra="featureMeta('partName')" label="零件名称">
                  <Input v-model:value="featureForm.partName" />
                </FormItem>
                <FormItem label="零件分类"><Input v-model:value="featureForm.category" /></FormItem>
                <FormItem :extra="featureMeta('materialCode')" label="材料编码">
                  <Input v-model:value="featureForm.materialCode" />
                </FormItem>
                <FormItem label="材料名称">
                  <Input v-model:value="featureForm.materialName" />
                </FormItem>
                <FormItem :extra="featureMeta('dimensions')" label="外形尺寸">
                  <Input v-model:value="featureForm.dimensions" />
                </FormItem>
                <FormItem label="单件毛坯重量(kg)">
                  <InputNumber
                    v-model:value="featureForm.blankWeightKg"
                    :min="0"
                    :precision="6"
                    class="w-full"
                  />
                </FormItem>
                <FormItem label="材料损耗系数">
                  <InputNumber
                    v-model:value="featureForm.materialLossCoefficient"
                    :min="0.000001"
                    :precision="6"
                    class="w-full"
                  />
                </FormItem>
                <FormItem label="整批手工材料成本">
                  <InputNumber
                    v-model:value="featureForm.materialCost"
                    :min="0"
                    :precision="4"
                    class="w-full"
                  />
                </FormItem>
              </div>
              <div class="grid grid-cols-1 gap-x-4 md:grid-cols-2">
                <FormItem :extra="featureMeta('toleranceRequirements')" label="公差要求">
                  <Input v-model:value="featureForm.toleranceRequirements" />
                </FormItem>
                <FormItem :extra="featureMeta('surfaceRoughness')" label="表面粗糙度">
                  <Input v-model:value="featureForm.surfaceRoughness" />
                </FormItem>
                <FormItem :extra="featureMeta('surfaceTreatment')" label="表面处理">
                  <Input v-model:value="featureForm.surfaceTreatment" />
                </FormItem>
                <FormItem :extra="featureMeta('structureFeatures')" label="结构特征">
                  <Input v-model:value="featureForm.structureFeatures" />
                </FormItem>
              </div>
              <FormItem :extra="featureMeta('technicalRequirements')" label="技术要求">
                <Textarea v-model:value="featureForm.technicalRequirements" :rows="4" />
              </FormItem>
              <AccessControl
                v-if="canConfirmFeatures"
                type="code"
                :codes="['estimation:quote:edit']"
              >
                <Button type="primary" :loading="saving" @click="saveFeatures"> 人工确认 </Button>
              </AccessControl>
            </Form>
          </TabPane>

          <TabPane key="candidates" tab="相似零件">
            <Space v-if="canModifyAnalyzedQuote" class="mb-4" wrap>
              <Select
                v-model:value="manualHistoryId"
                class="w-full sm:w-[420px]"
                :filter-option="false"
                :loading="historySearching"
                placeholder="按零件号、名称或来源搜索并人工指定"
                show-search
                @focus="searchHistory('')"
                @search="searchHistory"
              >
                <SelectOption v-for="part in historyOptions" :key="part.id" :value="part.id">
                  {{ part.partNo }} {{ part.partName || '' }} ·
                  {{ part.materialCode || '未填材料' }}
                </SelectOption>
              </Select>
              <Button
                type="primary"
                :disabled="!manualHistoryId"
                :loading="pendingAction === 'history-select'"
                @click="chooseManualHistory"
              >
                指定历史零件
              </Button>
            </Space>
            <Empty
              v-if="detail.candidates.length === 0"
              description="暂无历史候选，可直接人工编制工艺"
            />
            <List v-else bordered :data-source="detail.candidates">
              <template #renderItem="{ item }">
                <ListItem>
                  <template #actions>
                    <Button
                      v-if="item.historyPart?.hasDrawing && canDownloadDrawing"
                      :loading="candidateDrawingLoading === item.candidate.id"
                      @click="viewCandidateDrawing(item.candidate.id)"
                    >
                      查看历史图纸
                    </Button>
                    <Button
                      v-if="canModifyAnalyzedQuote"
                      :loading="pendingAction === `candidate:${item.candidate.id}`"
                      :type="item.candidate.selected ? 'primary' : 'default'"
                      @click="chooseCandidate(item.candidate.id)"
                    >
                      {{ item.candidate.selected ? '已选择' : '选择' }}
                    </Button>
                  </template>
                  <div class="w-full">
                    <Space wrap>
                      <Tag>Top {{ item.candidate.rankNo }}</Tag>
                      <strong>
                        {{ item.historyPart?.partNo || item.candidate.historyPartId }}
                        {{ item.historyPart?.partName || '' }}
                      </strong>
                      <span>材料：{{ item.historyPart?.materialCode || '-' }}</span>
                      <span>图纸版次：{{ item.historyPart?.drawingRevision || '-' }}</span>
                      <span>尺寸：{{ item.historyPart?.dimensions || '-' }}</span>
                      <span>
                        历史价：{{
                          item.historyPart?.historicalPrice == null
                            ? '-'
                            : `¥${Number(item.historyPart.historicalPrice).toFixed(2)}`
                        }}
                      </span>
                      <span>价格来源：{{ item.historyPart?.sourceNo || '-' }}</span>
                      <span> 相似度 {{ (Number(item.candidate.score) * 100).toFixed(0) }}% </span>
                    </Space>
                    <div class="mt-2 text-sm text-gray-500">
                      {{ item.candidate.reasonSnapshot || '无匹配说明' }}；历史工序
                      {{ item.historySteps.length }} 道
                    </div>
                    <Space v-if="item.historySteps.length > 0" class="mt-2" size="small" wrap>
                      <Tag
                        v-for="step in item.historySteps"
                        :key="`${item.candidate.id}-${step.seqNo}`"
                      >
                        {{ step.seqNo }}. {{ step.processName }}（运行
                        {{ step.runMinutes || 0 }} 分钟/件，准备
                        {{ step.setupMinutes || 0 }} 分钟/批）
                      </Tag>
                    </Space>
                  </div>
                </ListItem>
              </template>
            </List>
          </TabPane>

          <TabPane key="schemes" tab="方案与工时">
            <div class="mb-6 rounded-lg border border-solid border-gray-200 bg-gray-50 p-4">
              <RadioGroup
                :value="activeSchemeId"
                button-style="solid"
                :disabled="Boolean(pendingAction)"
                @change="switchScheme($event.target.value)"
              >
                <RadioButton
                  v-for="item in detail.schemes"
                  :key="item.scheme.id"
                  :disabled="item.scheme.status !== 'CALCULATED'"
                  :value="item.scheme.id"
                >
                  {{ item.scheme.name }}
                </RadioButton>
              </RadioGroup>
            </div>
            <Card
              v-for="item in visibleSchemes"
              :key="item.scheme.id"
              class="mb-6"
              :title="item.scheme.name"
            >
              <div
                class="mb-5 flex flex-col gap-4 rounded-lg bg-gray-50 p-4 2xl:flex-row 2xl:items-center 2xl:justify-between"
              >
                <div class="grid flex-1 gap-x-6 gap-y-3 sm:grid-cols-2 xl:grid-cols-4">
                  <div>
                    <div class="text-xs text-gray-500">运行工时</div>
                    <strong>{{ item.scheme.totalRunMinutes || 0 }} 分钟/批</strong>
                  </div>
                  <div>
                    <div class="text-xs text-gray-500">准备工时</div>
                    <strong>{{ item.scheme.totalSetupMinutes || 0 }} 分钟/批</strong>
                  </div>
                  <div>
                    <div class="text-xs text-gray-500">加工费 / 材料费</div>
                    <strong>
                      ¥{{ Number(item.scheme.processingAmount || 0).toFixed(2) }} / ¥{{
                        Number(item.scheme.materialAmount || 0).toFixed(2)
                      }}
                    </strong>
                  </div>
                  <div>
                    <div class="text-xs text-gray-500">未税单价 / 总价</div>
                    <strong>
                      ¥{{ Number(item.scheme.unitUntaxedAmount || 0).toFixed(2) }} / ¥{{
                        Number(item.scheme.untaxedAmount || 0).toFixed(2)
                      }}
                    </strong>
                  </div>
                </div>
                <div v-if="canModifyAnalyzedQuote" class="flex flex-wrap gap-2">
                  <Button @click="addStep(item)">增加工序</Button>
                  <Button
                    :loading="pendingAction === `${item.scheme.id}:save`"
                    @click="saveSteps(item)"
                  >
                    保存工序
                  </Button>
                  <Button
                    type="primary"
                    :loading="pendingAction === `${item.scheme.id}:calculate`"
                    @click="calculate(item)"
                  >
                    计算报价
                  </Button>
                </div>
              </div>
              <Descriptions
                bordered
                class="mb-5"
                size="small"
                :column="{ xs: 1, sm: 2, lg: 3, xl: 4 }"
              >
                <DescriptionsItem label="历史来源">
                  {{ formatSchemeSource(item.scheme) }}
                </DescriptionsItem>
                <DescriptionsItem label="基础工序费">
                  ¥{{ Number(item.scheme.baseProcessAmount || 0).toFixed(2) }}
                </DescriptionsItem>
                <DescriptionsItem label="外协费">
                  <InputNumber
                    v-model:value="item.scheme.outsourcingAmount"
                    class="w-full min-w-[120px]"
                    :disabled="!canModifyAnalyzedQuote"
                    :min="0"
                    :precision="4"
                  />
                </DescriptionsItem>
                <DescriptionsItem label="工装刀具分摊">
                  <InputNumber
                    v-model:value="item.scheme.toolingAmount"
                    class="w-full min-w-[120px]"
                    :disabled="!canModifyAnalyzedQuote"
                    :min="0"
                    :precision="4"
                  />
                </DescriptionsItem>
                <DescriptionsItem label="检验费">
                  <InputNumber
                    v-model:value="item.scheme.inspectionAmount"
                    class="w-full min-w-[120px]"
                    :disabled="!canModifyAnalyzedQuote"
                    :min="0"
                    :precision="4"
                  />
                </DescriptionsItem>
                <DescriptionsItem label="其他费用">
                  <InputNumber
                    v-model:value="item.scheme.otherAmount"
                    class="w-full min-w-[120px]"
                    :disabled="!canModifyAnalyzedQuote"
                    :min="0"
                    :precision="4"
                  />
                </DescriptionsItem>
                <DescriptionsItem label="风险费">
                  ¥{{ Number(item.scheme.riskAmount || 0).toFixed(2) }}
                </DescriptionsItem>
                <DescriptionsItem label="管理费">
                  ¥{{ Number(item.scheme.managementAmount || 0).toFixed(2) }}
                </DescriptionsItem>
                <DescriptionsItem label="利润">
                  ¥{{ Number(item.scheme.profitAmount || 0).toFixed(2) }}
                </DescriptionsItem>
                <DescriptionsItem label="规则/材料版本">
                  <span class="break-words">
                    {{ item.scheme.ruleVersion || '-' }} /
                    {{ item.scheme.materialPriceVersion || '-' }}
                  </span>
                </DescriptionsItem>
                <DescriptionsItem v-if="canModifyAnalyzedQuote" label="费用操作">
                  <Button
                    :loading="pendingAction === `${item.scheme.id}:costs`"
                    @click="saveCosts(item)"
                  >
                    保存费用
                  </Button>
                </DescriptionsItem>
              </Descriptions>
              <div class="overflow-hidden rounded-lg border border-solid border-gray-200">
                <SchemeStepGrid
                  :editable="canModifyAnalyzedQuote"
                  :steps="item.steps"
                  @remove="requestRemoveStep(item, $event)"
                />
              </div>
            </Card>
          </TabPane>

          <TabPane key="time-feedback" tab="实际工时">
            <Alert
              v-if="task.reviewStatus !== 'FINALIZED'"
              class="mb-4"
              message="报价定稿后才可回填实际工时；反馈仅用于预测评估，不会自动修改历史工艺或费率。"
              show-icon
              type="info"
            />
            <Descriptions
              bordered
              class="mb-4"
              size="small"
              :column="{ xs: 1, sm: 2, lg: 3, xl: 4 }"
            >
              <DescriptionsItem label="已覆盖工序">
                {{ detail.timeFeedback.summary.feedbackCount }} /
                {{ detail.timeFeedback.summary.stepCount }}
              </DescriptionsItem>
              <DescriptionsItem label="覆盖率">
                {{ formatErrorRate(detail.timeFeedback.summary.coverageRate) }}
              </DescriptionsItem>
              <DescriptionsItem label="预测/实际运行总分钟">
                {{ Number(detail.timeFeedback.summary.predictedRunTotalMinutes || 0).toFixed(2) }} /
                {{ Number(detail.timeFeedback.summary.actualRunTotalMinutes || 0).toFixed(2) }}
              </DescriptionsItem>
              <DescriptionsItem label="运行误差率">
                {{ formatErrorRate(detail.timeFeedback.summary.runErrorRate) }}
              </DescriptionsItem>
              <DescriptionsItem label="预测/实际准结分钟">
                {{ Number(detail.timeFeedback.summary.predictedSetupMinutes || 0).toFixed(2) }} /
                {{ Number(detail.timeFeedback.summary.actualSetupMinutes || 0).toFixed(2) }}
              </DescriptionsItem>
              <DescriptionsItem label="准结误差率">
                {{ formatErrorRate(detail.timeFeedback.summary.setupErrorRate) }}
              </DescriptionsItem>
            </Descriptions>
            <Empty
              v-if="detail.timeFeedback.items.length === 0"
              description="当前定稿方案暂无可回填工序"
            />
            <template v-else>
              <Table
                :columns="timeFeedbackColumns"
                :data-source="detail.timeFeedback.items"
                :pagination="false"
                row-key="stepId"
                size="small"
                :scroll="{ x: 1500 }"
              >
                <template #bodyCell="{ column, record }">
                  <InputNumber
                    v-if="column.dataIndex === 'completedQuantity'"
                    v-model:value="record.completedQuantity"
                    :disabled="!canEditTimeFeedback"
                    :min="1"
                    :precision="0"
                    class="w-full"
                  />
                  <span v-else-if="column.dataIndex === 'predictedRunTotalMinutes'">
                    {{ predictedRunTotal(record)?.toFixed(2) || '-' }}
                  </span>
                  <InputNumber
                    v-else-if="column.dataIndex === 'actualRunTotalMinutes'"
                    v-model:value="record.actualRunTotalMinutes"
                    :disabled="!canEditTimeFeedback"
                    :min="0"
                    :precision="4"
                    class="w-full"
                  />
                  <InputNumber
                    v-else-if="column.dataIndex === 'actualSetupMinutes'"
                    v-model:value="record.actualSetupMinutes"
                    :disabled="!canEditTimeFeedback"
                    :min="0"
                    :precision="4"
                    class="w-full"
                  />
                  <span v-else-if="column.dataIndex === 'runErrorRate'">
                    {{ formatErrorRate(record.runErrorRate) }}
                  </span>
                  <span v-else-if="column.dataIndex === 'setupErrorRate'">
                    {{ formatErrorRate(record.setupErrorRate) }}
                  </span>
                  <Input
                    v-else-if="column.dataIndex === 'occurredAt'"
                    v-model:value="record.occurredAt"
                    :disabled="!canEditTimeFeedback"
                    type="date"
                  />
                  <Input
                    v-else-if="column.dataIndex === 'remark'"
                    v-model:value="record.remark"
                    :disabled="!canEditTimeFeedback"
                    :maxlength="1000"
                  />
                  <span v-else-if="column.dataIndex === 'predictedRunMinutesPerPiece'">
                    {{ Number(record.predictedRunMinutesPerPiece || 0).toFixed(4) }}
                  </span>
                  <span v-else-if="column.dataIndex === 'predictedSetupMinutes'">
                    {{ Number(record.predictedSetupMinutes || 0).toFixed(4) }}
                  </span>
                </template>
              </Table>
              <AccessControl type="code" :codes="['estimation:feedback:edit']">
                <Button
                  v-if="task.reviewStatus === 'FINALIZED'"
                  class="mt-4"
                  :loading="savingFeedback"
                  type="primary"
                  @click="saveActualTime"
                >
                  保存实际工时
                </Button>
              </AccessControl>
            </template>
          </TabPane>

          <TabPane key="audit" tab="审核记录">
            <Empty v-if="detail.reviewLogs.length === 0" description="暂无审核记录" />
            <Timeline v-else>
              <TimelineItem v-for="log in detail.reviewLogs" :key="log.id">
                {{ log.createdAt }} · {{ reviewActionText[log.action] || log.action }} · 操作人：{{
                  log.operatorId || '-'
                }}
                <template v-if="log.fromStatus !== log.toStatus">
                  · {{ reviewStatusText[log.fromStatus || ''] || log.fromStatus || '-' }} →
                  {{ reviewStatusText[log.toStatus || ''] || log.toStatus || '-' }}
                </template>
                <br />{{ log.comment || '' }}
              </TimelineItem>
            </Timeline>
          </TabPane>
        </Tabs>
      </template>
    </div>

    <Modal v-model:open="removeStepOpen" title="删除工序" @ok="confirmRemoveStep">
      <Form layout="vertical">
        <FormItem label="删除原因" required>
          <Textarea
            v-model:value="removeStepReason"
            :rows="3"
            placeholder="说明图纸差异或人工判断依据"
          />
        </FormItem>
      </Form>
    </Modal>
    <Modal
      v-model:open="reviewOpen"
      :confirm-loading="pendingAction === 'review'"
      title="审核加工报价"
      @ok="submitReview"
    >
      <Form layout="vertical">
        <FormItem label="审核结果">
          <RadioGroup v-model:value="reviewApproved">
            <Radio :value="true">通过</Radio><Radio :value="false">驳回</Radio>
          </RadioGroup>
        </FormItem>
        <FormItem label="审核意见" :required="!reviewApproved">
          <Textarea v-model:value="reviewComment" :rows="4" />
        </FormItem>
      </Form>
    </Modal>
    <Modal
      v-model:open="voidOpen"
      :confirm-loading="pendingAction === 'void'"
      title="作废正式报价"
      @ok="submitVoid"
    >
      <Form layout="vertical">
        <FormItem label="作废原因" required>
          <Textarea v-model:value="voidReason" :rows="4" />
        </FormItem>
      </Form>
    </Modal>
  </Page>
</template>
