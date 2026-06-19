<script lang="ts" setup>
import type { BizOrgApi } from '#/api/biz/org';

import { computed, ref } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';

import { Descriptions, DescriptionsItem, Tag } from 'ant-design-vue';

import { listDictDataByType } from '#/api/system/dict';

import { AUDIT_STATUS_OPTIONS, NATURE_FIELDS } from '../data';

const data = ref<BizOrgApi.BizOrg>();
const industryMap = ref<Record<string, string>>({});

const auditStatusTag = computed(() => {
  return AUDIT_STATUS_OPTIONS.find((o) => o.value === data.value?.auditStatus);
});

const industryLabel = computed(() => {
  const v = data.value?.industryType;
  if (!v) return '-';
  return industryMap.value[v] ?? v;
});

function show(v: any) {
  return v === null || v === undefined || v === '' ? '-' : v;
}

const [Drawer, drawerApi] = useVbenDrawer({
  footer: false,
  async onOpenChange(isOpen) {
    if (!isOpen) return;
    data.value = drawerApi.getData<BizOrgApi.BizOrg>();
    // 行业字典 value->label,失败则展示原始码值
    if (Object.keys(industryMap.value).length === 0) {
      try {
        const list = await listDictDataByType('industry_type');
        industryMap.value = Object.fromEntries(
          (list || []).map((d: any) => [d.dictValue, d.dictLabel]),
        );
      } catch {
        // 忽略,降级展示原始值
      }
    }
  },
});
</script>

<template>
  <Drawer title="机构详情" class="w-[760px]">
    <Descriptions
      v-if="data"
      :column="2"
      bordered
      size="small"
      :label-style="{ width: '120px' }"
    >
      <DescriptionsItem label="单位名称" :span="2">
        {{ show(data.name) }}
      </DescriptionsItem>
      <DescriptionsItem label="单位代码">
        {{ show(data.orgCode) }}
      </DescriptionsItem>
      <DescriptionsItem label="简称">{{ show(data.abbr) }}</DescriptionsItem>
      <DescriptionsItem label="拼音码">
        {{ show(data.symbol) }}
      </DescriptionsItem>
      <DescriptionsItem label="所属行业">{{ industryLabel }}</DescriptionsItem>
      <DescriptionsItem label="行政区域">
        {{ show(data.areaCode) }}
      </DescriptionsItem>
      <DescriptionsItem label="管辖区域">
        {{ show(data.jurisCode) }}
      </DescriptionsItem>
      <DescriptionsItem label="单位状态">
        <Tag v-if="auditStatusTag" :color="auditStatusTag.color">
          {{ auditStatusTag.label }}
        </Tag>
        <span v-else>{{ show(data.auditStatus) }}</span>
      </DescriptionsItem>
      <DescriptionsItem label="数据来源">
        {{ show(data.whereFrom) }}
      </DescriptionsItem>

      <DescriptionsItem label="单位性质" :span="2">
        <Tag
          v-for="n in NATURE_FIELDS"
          :key="n.field"
          :color="data[n.field] ? 'blue' : 'default'"
        >
          {{ n.label }}:{{ data[n.field] ? '是' : '否' }}
        </Tag>
      </DescriptionsItem>

      <DescriptionsItem label="法人代表">
        {{ show(data.legalRepre) }}
      </DescriptionsItem>
      <DescriptionsItem label="联系人">
        {{ show(data.contact) }}
      </DescriptionsItem>
      <DescriptionsItem label="联系电话">
        {{ show(data.contactPhone) }}
      </DescriptionsItem>
      <DescriptionsItem label="单位邮箱">
        {{ show(data.orgEmail) }}
      </DescriptionsItem>
      <DescriptionsItem label="联系地址" :span="2">
        {{ show(data.address) }}
      </DescriptionsItem>
      <DescriptionsItem label="经度">
        {{ show(data.longitude) }}
      </DescriptionsItem>
      <DescriptionsItem label="纬度">
        {{ show(data.latitude) }}
      </DescriptionsItem>

      <DescriptionsItem label="收款单位">
        {{ show(data.payeeOrg) }}
      </DescriptionsItem>
      <DescriptionsItem label="开户银行">
        {{ show(data.bankName) }}
      </DescriptionsItem>
      <DescriptionsItem label="银行账号" :span="2">
        {{ show(data.bankAccount) }}
      </DescriptionsItem>

      <DescriptionsItem label="审核人">
        {{ show(data.auditPerson) }}
      </DescriptionsItem>
      <DescriptionsItem label="审核日期">
        {{ show(data.auditDate) }}
      </DescriptionsItem>
      <DescriptionsItem label="创建时间">
        {{ show(data.createdAt) }}
      </DescriptionsItem>
      <DescriptionsItem label="更新时间">
        {{ show(data.updatedAt) }}
      </DescriptionsItem>

      <DescriptionsItem label="单位简介" :span="2">
        {{ show(data.introduction) }}
      </DescriptionsItem>
    </Descriptions>
  </Drawer>
</template>
