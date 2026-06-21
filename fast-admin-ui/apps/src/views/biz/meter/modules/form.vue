<script lang="ts" setup>
import type { Rule } from 'ant-design-vue/es/form';

import type { BizMeterApi } from '#/api/biz/meter';
import type { FormField } from '../data';

import { computed, reactive, ref } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';

import {
  Collapse,
  CollapsePanel,
  DatePicker,
  Form,
  FormItem,
  Input,
  InputNumber,
  message,
  Select,
} from 'ant-design-vue';

import { addMeter, updateMeter } from '#/api/biz/meter';
import { listDictDataByType } from '#/api/system/dict';

import { FORM_SECTIONS } from '../data';

const emit = defineEmits(['success']);

const formRef = ref();
const editId = ref<string>();
const activeKeys = ref<string[]>(['base', 'manage', 'trace']);
const submitting = ref(false);
const form = reactive<Record<string, any>>({});
// 字典选项缓存:dictType -> options
const dictMap = reactive<Record<string, Array<{ dictLabel: string; dictValue: string }>>>({});

const getTitle = computed(() => (editId.value ? '编辑器具' : '新增器具'));
/** 非首次检定时,有效期/周期必填 */
const notFirst = computed(() => form.isFirstIdentify === 1);

/** 动态校验规则 */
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

async function loadDicts() {
  const types = new Set<string>();
  FORM_SECTIONS.forEach((s) =>
    s.fields.forEach((f) => f.dictType && types.add(f.dictType)),
  );
  await Promise.all(
    [...types].map(async (t) => {
      if (!dictMap[t]) {
        try {
          dictMap[t] = (await listDictDataByType(t)) as any;
        } catch {
          dictMap[t] = [];
        }
      }
    }),
  );
}

function resetForm(data?: BizMeterApi.BizMeter | null) {
  Object.keys(form).forEach((k) => delete form[k]);
  if (data) Object.assign(form, data);
  // 默认值
  if (form.transStatus === undefined) form.transStatus = 'pending_accept';
  if (form.isCompulsoryMeter === undefined) form.isCompulsoryMeter = false;
  if (form.isFirstIdentify === undefined) {
    form.isFirstIdentify = data?.validDate || data?.veriMonths ? 1 : 0;
  }
}

const [Drawer, drawerApi] = useVbenDrawer({
  class: 'w-[860px]',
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
      delete payload.isFirstIdentify; // 仅前端联动用
      await (editId.value
        ? updateMeter({ ...payload, id: editId.value })
        : addMeter(payload as Omit<BizMeterApi.BizMeter, 'id'>));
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
    await loadDicts();
    const data = drawerApi.getData<BizMeterApi.BizMeter | null>();
    editId.value = data?.id;
    resetForm(data);
    activeKeys.value = ['base', 'manage', 'trace'];
  },
});

function isShown(f: FormField) {
  // 有效期/周期 仅"非首次检定"时显示(对齐老系统联动)
  if ((f.field === 'validDate' || f.field === 'veriMonths') && !notFirst.value) {
    return false;
  }
  return true;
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
                <Select
                  v-else-if="f.type === 'dict'"
                  v-model:value="form[f.field]"
                  :options="dictMap[f.dictType!]"
                  :field-names="{ label: 'dictLabel', value: 'dictValue' }"
                  allow-clear
                  show-search
                  option-filter-prop="dictLabel"
                />
              </FormItem>
            </template>
          </div>
        </CollapsePanel>
      </Collapse>
    </Form>
  </Drawer>
</template>
