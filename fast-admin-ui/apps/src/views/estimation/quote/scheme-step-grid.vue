<script lang="ts" setup>
import type { VxeTableGridOptions } from '#/adapter/vxe-table';
import type { EstimationQuoteApi } from '#/api/estimation/quote';

import { Button, Input, InputNumber, Tag } from 'ant-design-vue';

import { useVbenVxeGrid } from '#/adapter/vxe-table';

import { useQuoteStepColumns } from './data';

const props = defineProps<{
  editable: boolean;
  steps: EstimationQuoteApi.Step[];
}>();
const emit = defineEmits<{ remove: [index: number] }>();

const [StepGrid] = useVbenVxeGrid<EstimationQuoteApi.Step>({
  gridOptions: {
    columns: useQuoteStepColumns(),
    height: 320,
    keepSource: true,
    pagerConfig: {
      enabled: false,
    },
    rowConfig: { keyField: 'seqNo' },
    showOverflow: false,
  } as VxeTableGridOptions<EstimationQuoteApi.Step>,
  showSearchForm: false,
});

function requestRemove(row: EstimationQuoteApi.Step) {
  let index = props.steps.indexOf(row);
  if (index === -1) index = props.steps.findIndex((item) => item.seqNo === row.seqNo);
  if (index !== -1) emit('remove', index);
}
</script>

<template>
  <StepGrid :table-data="steps">
    <template #processName="{ row }">
      <Input v-model:value="row.processName" :disabled="!editable" />
    </template>
    <template #equipmentCode="{ row }">
      <Input v-model:value="row.equipmentCode" :disabled="!editable" />
    </template>
    <template #machineClass="{ row }">
      <Input v-model:value="row.machineClass" :disabled="!editable" />
    </template>
    <template #runMinutes="{ row }">
      <InputNumber
        v-model:value="row.runMinutes"
        class="w-full"
        :disabled="!editable"
        :min="0"
        :precision="4"
      />
    </template>
    <template #setupMinutes="{ row }">
      <InputNumber
        v-model:value="row.setupMinutes"
        class="w-full"
        :disabled="!editable"
        :min="0"
        :precision="4"
      />
    </template>
    <template #materialCoefficient="{ row }">
      <InputNumber
        v-model:value="row.materialCoefficient"
        class="w-full"
        :disabled="!editable"
        :min="0.000001"
        :precision="6"
      />
    </template>
    <template #difficultyCoefficient="{ row }">
      <InputNumber
        v-model:value="row.difficultyCoefficient"
        class="w-full"
        :disabled="!editable"
        :min="0.000001"
        :precision="6"
      />
    </template>
    <template #adjustmentCoefficient="{ row }">
      <InputNumber
        v-model:value="row.adjustmentCoefficient"
        class="w-full"
        :disabled="!editable"
        :min="0.000001"
        :precision="6"
      />
    </template>
    <template #changeRuleCode="{ row }">
      <Input v-model:value="row.changeRuleCode" :disabled="!editable" placeholder="可选" />
    </template>
    <template #runRate="{ row }">
      {{ row.runRate == null ? '重算后确定' : `¥${Number(row.runRate).toFixed(2)}` }}
    </template>
    <template #setupRate="{ row }">
      {{ row.setupRate == null ? '重算后确定' : `¥${Number(row.setupRate).toFixed(2)}` }}
    </template>
    <template #runCost="{ row }"> ¥{{ Number(row.runCost || 0).toFixed(2) }} </template>
    <template #setupCost="{ row }"> ¥{{ Number(row.setupCost || 0).toFixed(2) }} </template>
    <template #rateVersion="{ row }">{{ row.rateVersion || '-' }}</template>
    <template #sourceType="{ row }">
      <Tag>{{ row.sourceType || '-' }}</Tag>
    </template>
    <template #confidence="{ row }">
      {{ row.confidence == null ? '-' : `${(Number(row.confidence) * 100).toFixed(0)}%` }}
    </template>
    <template #amount="{ row }"> ¥{{ Number(row.amount || 0).toFixed(2) }} </template>
    <template #changeReason="{ row }">
      <Input v-model:value="row.changeReason" :disabled="!editable" />
    </template>
    <template #operation="{ row }">
      <Button v-if="editable" danger size="small" type="link" @click="requestRemove(row)">
        删除
      </Button>
    </template>
  </StepGrid>
</template>
