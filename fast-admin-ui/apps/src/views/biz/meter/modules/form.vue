<script lang="ts" setup>
import type { Rule } from 'ant-design-vue/es/form';

import type { BizMeterApi } from '#/api/biz/meter';
import type { FormField } from '../data';

import { computed, reactive, ref } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';

import {
  Button,
  Collapse,
  CollapsePanel,
  DatePicker,
  Form,
  FormItem,
  Input,
  InputNumber,
  message,
  Select,
  Upload,
} from 'ant-design-vue';

import type { BizCertApi } from '#/api/biz/cert';

import {
  addCert,
  deleteCert,
  listCertByMeter,
  uploadCertFile,
} from '#/api/biz/cert';
import { getInstitutions } from '#/api/biz/org';
import {
  addMeter,
  getMeterCategories,
  getMeterClasses,
  updateMeter,
} from '#/api/biz/meter';
import { listDictDataByType } from '#/api/system/dict';

import { FORM_SECTIONS } from '../data';

const emit = defineEmits(['success']);

const formRef = ref();
const editId = ref<string>();
const activeKeys = ref<string[]>(['base', 'manage', 'trace', 'cert']);
const submitting = ref(false);
const form = reactive<Record<string, any>>({});
const dictMap = reactive<Record<string, Array<{ dictLabel: string; dictValue: string }>>>({});
// 项别/种别(独立业务表,级联)
const categories = ref<Array<{ code: string; name: string }>>([]);
const allClasses = ref<Array<{ categoryCode: string; code: string; name: string }>>([]);
// 计划送检机构(已审核检定机构)
const institutions = ref<Array<{ id: string; name: string }>>([]);
// 证书:待上传文件 + (编辑时)已有证书 + 待删除已有证书id
const certFiles = ref<File[]>([]);
const existingCerts = ref<BizCertApi.BizCert[]>([]);
const removedCertIds = ref<string[]>([]);

const getTitle = computed(() => (editId.value ? '编辑器具' : '新增器具'));
const notFirst = computed(() => form.isFirstIdentify === 1);
const filteredClasses = computed(() =>
  form.categoryCode
    ? allClasses.value.filter((c) => c.categoryCode === form.categoryCode)
    : allClasses.value,
);

const rules = computed<Record<string, Rule[]>>(() => {
  const r: Record<string, Rule[]> = {};
  for (const section of FORM_SECTIONS) {
    for (const f of section.fields) {
      const list: Rule[] = [];
      if (f.required) {
        list.push({ required: true, message: `${f.label}不能为空`, trigger: 'change' });
      }
      if (f.requiredWhenNotFirst && notFirst.value) {
        list.push({ required: true, message: `${f.label}不能为空`, trigger: 'change' });
      }
      if (f.field === 'facCode') {
        list.push({
          validator: (_r: any, v: string) =>
            !v || (!/[一-龥]/.test(v) && !v.includes(' '))
              ? Promise.resolve()
              : Promise.reject(new Error('出厂编号不能含汉字或空格')),
          trigger: 'blur',
        });
      }
      if (list.length > 0) r[f.field as string] = list;
    }
  }
  return r;
});

async function loadOptions() {
  const types = new Set<string>();
  FORM_SECTIONS.forEach((s) =>
    s.fields.forEach((f) => f.dictType && types.add(f.dictType)),
  );
  await Promise.all([
    ...[...types].map(async (t) => {
      if (!dictMap[t]) {
        try {
          dictMap[t] = (await listDictDataByType(t)) as any;
        } catch {
          dictMap[t] = [];
        }
      }
    }),
    categories.value.length === 0
      ? getMeterCategories().then((d) => (categories.value = d || [])).catch(() => {})
      : Promise.resolve(),
    allClasses.value.length === 0
      ? getMeterClasses().then((d) => (allClasses.value = d || [])).catch(() => {})
      : Promise.resolve(),
    institutions.value.length === 0
      ? getInstitutions().then((d) => (institutions.value = d || [])).catch(() => {})
      : Promise.resolve(),
  ]);
}

function onCategoryChange() {
  // 切项别清种别(级联)
  form.classCode = undefined;
}

function resetForm(data?: BizMeterApi.BizMeter | null) {
  Object.keys(form).forEach((k) => delete form[k]);
  certFiles.value = [];
  existingCerts.value = [];
  removedCertIds.value = [];
  if (data) Object.assign(form, data);
  if (form.transStatus === undefined) form.transStatus = 'pending_accept';
  if (form.isCompulsoryMeter === undefined) form.isCompulsoryMeter = false;
  if (form.isFirstIdentify === undefined) {
    form.isFirstIdentify = data?.validDate || data?.veriMonths ? 1 : 0;
  }
}

async function uploadCerts(meterId: string) {
  for (const file of certFiles.value) {
    try {
      const sf = await uploadCertFile(file, meterId);
      await addCert({
        meterId,
        fileName: sf.originalName || file.name,
        fileId: sf.id,
        certificateUrl: sf.url,
      });
    } catch {
      /* 单个证书失败不阻断 */
    }
  }
}

const [Drawer, drawerApi] = useVbenDrawer({
  class: 'w-[880px]',
  async onConfirm() {
    try {
      await formRef.value?.validate();
    } catch {
      message.warning('请检查必填项');
      return;
    }
    submitting.value = true;
    drawerApi.setState({ confirmLoading: true });
    try {
      const payload = { ...form };
      delete payload.isFirstIdentify;
      if (editId.value) {
        await updateMeter({ ...payload, id: editId.value });
        // 证书:删除移除的 + 上传新增的
        for (const cid of removedCertIds.value) {
          try {
            await deleteCert(cid);
          } catch {
            /* ignore */
          }
        }
        if (certFiles.value.length > 0) await uploadCerts(editId.value);
      } else {
        const res = await addMeter(payload as Omit<BizMeterApi.BizMeter, 'id'>);
        const newId = res?.id;
        if (newId && certFiles.value.length > 0) await uploadCerts(newId);
      }
      message.success(editId.value ? '修改成功' : '新增成功');
      drawerApi.close();
      emit('success');
    } finally {
      submitting.value = false;
      drawerApi.setState({ confirmLoading: false });
    }
  },
  async onOpenChange(isOpen) {
    if (!isOpen) return;
    await loadOptions();
    const data = drawerApi.getData<BizMeterApi.BizMeter | null>();
    editId.value = data?.id;
    resetForm(data);
    activeKeys.value = ['base', 'manage', 'trace', 'cert'];
    // 编辑:加载已有证书
    if (editId.value) {
      try {
        existingCerts.value = (await listCertByMeter(editId.value)) || [];
      } catch {
        existingCerts.value = [];
      }
    }
  },
});

/** 移除一个已有证书(标记待删,提交时删) */
function removeExistingCert(cert: BizCertApi.BizCert) {
  if (cert.id) removedCertIds.value.push(cert.id);
  existingCerts.value = existingCerts.value.filter((c) => c.id !== cert.id);
}

function isShown(f: FormField) {
  if ((f.field === 'validDate' || f.field === 'veriMonths') && !notFirst.value) {
    return false;
  }
  return true;
}

/** Upload before-upload:收集文件,阻止自动上传 */
function beforeCert(file: File) {
  certFiles.value.push(file);
  return false;
}
function removeCert(file: any) {
  const i = certFiles.value.findIndex((f) => f === file || f.name === file.name);
  if (i >= 0) certFiles.value.splice(i, 1);
}
</script>

<template>
  <Drawer :title="getTitle">
    <Form
      ref="formRef"
      :model="form"
      :rules="rules"
      layout="vertical"
      class="px-2"
    >
      <Collapse v-model:activeKey="activeKeys" :bordered="false">
        <CollapsePanel
          v-for="section in FORM_SECTIONS"
          :key="section.key"
          :header="section.title"
        >
          <div class="grid grid-cols-1 gap-x-4 md:grid-cols-3">
            <template v-for="f in section.fields" :key="f.field">
              <FormItem
                v-if="isShown(f)"
                :label="f.label"
                :name="f.field"
                :help="f.help"
              >
                <Input
                  v-if="f.type === 'input'"
                  v-model:value="form[f.field]"
                  allow-clear
                />
                <InputNumber
                  v-else-if="f.type === 'number'"
                  v-model:value="form[f.field]"
                  class="w-full"
                />
                <DatePicker
                  v-else-if="f.type === 'date'"
                  v-model:value="form[f.field]"
                  value-format="YYYY-MM-DD"
                  class="w-full"
                />
                <Select
                  v-else-if="f.type === 'select'"
                  v-model:value="form[f.field]"
                  :options="f.options"
                  allow-clear
                />
                <!-- 项别(级联源) -->
                <Select
                  v-else-if="f.type === 'category'"
                  v-model:value="form.categoryCode"
                  :options="categories"
                  :field-names="{ label: 'name', value: 'code' }"
                  allow-clear
                  show-search
                  option-filter-prop="name"
                  @change="onCategoryChange"
                />
                <!-- 种别(按项别级联) -->
                <Select
                  v-else-if="f.type === 'class'"
                  v-model:value="form.classCode"
                  :options="filteredClasses"
                  :field-names="{ label: 'name', value: 'code' }"
                  allow-clear
                  show-search
                  option-filter-prop="name"
                />
                <Select
                  v-else-if="f.type === 'dict'"
                  v-model:value="form[f.field]"
                  :options="dictMap[f.dictType!]"
                  :field-names="{ label: 'dictLabel', value: 'dictValue' }"
                  allow-clear
                  show-search
                  option-filter-prop="dictLabel"
                />
                <!-- 计划送检机构(已审核检定机构) -->
                <Select
                  v-else-if="f.type === 'institution'"
                  v-model:value="form.veriOrgId"
                  :options="institutions"
                  :field-names="{ label: 'name', value: 'id' }"
                  allow-clear
                  show-search
                  option-filter-prop="name"
                />
              </FormItem>
            </template>
          </div>
        </CollapsePanel>

        <!-- 证书(新增/编辑均可;参考老系统建档证书) -->
        <CollapsePanel key="cert" header="证书">
          <!-- 编辑时:已有证书列表(可移除) -->
          <div v-if="editId && existingCerts.length > 0" class="mb-3">
            <div class="mb-1 text-sm font-medium">已有证书</div>
            <div
              v-for="c in existingCerts"
              :key="c.id"
              class="flex items-center justify-between rounded border px-3 py-1.5 text-sm"
            >
              <span class="truncate">{{ c.fileName }}</span>
              <a class="text-red-500" @click="removeExistingCert(c)">移除</a>
            </div>
          </div>
          <Upload
            :before-upload="beforeCert"
            :file-list="certFiles as any"
            accept=".pdf,.jpg,.jpeg,.png"
            multiple
            @remove="removeCert"
          >
            <Button>选择证书文件</Button>
          </Upload>
          <div class="text-muted-foreground mt-2 text-xs">
            保存后自动上传并关联(存入 sys_file,bizType=meter_cert);一器具可多证书。
          </div>
        </CollapsePanel>
      </Collapse>
    </Form>
  </Drawer>
</template>
