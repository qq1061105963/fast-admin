<script lang="ts" setup>
import { reactive, ref } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';

import { Alert, message, Select } from 'ant-design-vue';

import { batchUpdateMeters, getMeterCategories, getMeterClasses } from '#/api/biz/meter';
import { listDictDataByType } from '#/api/system/dict';

import { ABC_OPTIONS, STRG_FLAG_OPTIONS } from '../data';

const emit = defineEmits<{ success: [] }>();

const ids = ref<string[]>([]);
const submitting = ref(false);
const form = reactive<{
  abcCode?: string;
  categoryCode?: string;
  classCode?: string;
  strgFlag?: string;
  usageCode?: string;
}>({});

const categories = ref<Array<{ code: string; name: string }>>([]);
const classes = ref<Array<{ code: string; name: string }>>([]);
const usages = ref<Array<{ label: string; value: string }>>([]);

async function loadClasses(categoryCode?: string) {
  classes.value = categoryCode ? (await getMeterClasses(categoryCode).catch(() => [])) || [] : [];
}

function onCategoryChange(value: unknown) {
  form.classCode = undefined;
  loadClasses(typeof value === 'string' ? value : undefined);
}

async function onSubmit() {
  const { categoryCode, classCode, usageCode, abcCode, strgFlag } = form;
  if (!categoryCode && !classCode && !usageCode && !abcCode && !strgFlag) {
    message.warning('请至少填写一个要批量修改的字段');
    return;
  }
  submitting.value = true;
  try {
    await batchUpdateMeters({ ids: ids.value, ...form });
    message.success(`已批量修改 ${ids.value.length} 台器具`);
    emit('success');
    drawerApi.close();
  } finally {
    submitting.value = false;
  }
}

const [Drawer, drawerApi] = useVbenDrawer({
  onConfirm: onSubmit,
  async onOpenChange(isOpen) {
    if (!isOpen) return;
    ids.value = drawerApi.getData<{ ids: string[] }>()?.ids ?? [];
    form.categoryCode = undefined;
    form.classCode = undefined;
    form.usageCode = undefined;
    form.abcCode = undefined;
    form.strgFlag = undefined;
    classes.value = [];
    if (categories.value.length === 0) {
      categories.value = (await getMeterCategories().catch(() => [])) || [];
    }
    if (usages.value.length === 0) {
      const list = await listDictDataByType('meter_usage').catch(() => []);
      usages.value = list.map((d) => ({ label: d.dictLabel, value: d.dictValue }));
    }
  },
});
</script>

<template>
  <Drawer :title="`批量修改(${ids.length} 台)`" class="w-[520px]" confirm-text="保存">
    <Alert
      type="warning"
      show-icon
      class="mb-4"
      message="仅填写的字段会被批量覆盖,留空的字段保持不变。"
    />
    <div class="flex flex-col gap-4">
      <div class="flex items-center gap-3">
        <span class="w-20 text-right">器具项别</span>
        <Select
          v-model:value="form.categoryCode"
          :options="categories"
          :field-names="{ label: 'name', value: 'code' }"
          allow-clear
          show-search
          option-filter-prop="name"
          class="flex-1"
          placeholder="不修改则留空"
          @change="onCategoryChange"
        />
      </div>
      <div class="flex items-center gap-3">
        <span class="w-20 text-right">器具种别</span>
        <Select
          v-model:value="form.classCode"
          :options="classes"
          :field-names="{ label: 'name', value: 'code' }"
          :disabled="!form.categoryCode"
          allow-clear
          show-search
          option-filter-prop="name"
          class="flex-1"
          placeholder="先选项别"
        />
      </div>
      <div class="flex items-center gap-3">
        <span class="w-20 text-right">用途</span>
        <Select
          v-model:value="form.usageCode"
          :options="usages"
          allow-clear
          show-search
          option-filter-prop="label"
          class="flex-1"
          placeholder="不修改则留空"
        />
      </div>
      <div class="flex items-center gap-3">
        <span class="w-20 text-right">ABC管理码</span>
        <Select
          v-model:value="form.abcCode"
          :options="ABC_OPTIONS"
          allow-clear
          class="flex-1"
          placeholder="不修改则留空"
        />
      </div>
      <div class="flex items-center gap-3">
        <span class="w-20 text-right">强检判定</span>
        <Select
          v-model:value="form.strgFlag"
          :options="STRG_FLAG_OPTIONS"
          allow-clear
          class="flex-1"
          placeholder="不修改则留空"
        />
      </div>
    </div>
  </Drawer>
</template>
