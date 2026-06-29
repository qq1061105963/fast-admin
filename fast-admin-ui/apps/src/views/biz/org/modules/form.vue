<script lang="ts" setup>
import type { BizOrgApi } from '#/api/biz/org';

import { computed, ref } from 'vue';

import { useVbenModal } from '@vben/common-ui';

import { Button } from 'ant-design-vue';

import { useVbenForm } from '#/adapter/form';
import { addOrg, updateOrg } from '#/api/biz/org';

import { useSchema } from '../data';

const emit = defineEmits(['success']);
const formData = ref<BizOrgApi.BizOrg>();
const getTitle = computed(() => {
  return formData.value?.id ? '编辑机构' : '新增机构';
});

const [Form, formApi] = useVbenForm({
  layout: 'vertical',
  schema: useSchema(() => formData.value?.id),
  showDefaultActions: false,
  wrapperClass: 'grid-cols-2',
});

function resetForm() {
  formApi.resetForm();
  formApi.setValues(formData.value || {});
}

const [Modal, modalApi] = useVbenModal({
  async onConfirm() {
    const { valid } = await formApi.validate();
    if (valid) {
      modalApi.lock();
      const data = await formApi.getValues();
      try {
        await (formData.value?.id
          ? updateOrg({ ...data, id: formData.value.id })
          : addOrg(data as Omit<BizOrgApi.BizOrg, 'id'>));
        modalApi.close();
        emit('success');
      } finally {
        modalApi.lock(false);
      }
    }
  },
  onOpenChange(isOpen) {
    if (isOpen) {
      const data = modalApi.getData<BizOrgApi.BizOrg>();
      if (data) {
        formData.value = data;
        formApi.setValues(formData.value);
      }
    }
  },
});
</script>

<template>
  <Modal :title="getTitle" class="w-[800px]">
    <Form class="mx-4" />
    <template #prepend-footer>
      <div class="flex-auto">
        <Button type="primary" danger @click="resetForm"> 重置 </Button>
      </div>
    </template>
  </Modal>
</template>
