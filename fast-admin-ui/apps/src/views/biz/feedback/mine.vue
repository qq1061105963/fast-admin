<script lang="ts" setup>
import type { BizFeedbackApi } from '#/api/biz/feedback';

import { onMounted, reactive, ref } from 'vue';

import { AccessControl } from '@vben/access';
import { Page } from '@vben/common-ui';

import { Button, Card, Empty, Form, FormItem, Input, message, Spin } from 'ant-design-vue';

import { getMyFeedbackThread, markFeedbackRead, sendFeedback } from '#/api/biz/feedback';

const loading = ref(false);
const sending = ref(false);
const messages = ref<BizFeedbackApi.Message[]>([]);
const form = reactive({ contactName: '', contactPhone: '', content: '' });

async function load() {
  loading.value = true;
  try {
    messages.value = await getMyFeedbackThread();
    const peer = messages.value.find((item) => !item.own)?.senderOrgId;
    if (peer) await markFeedbackRead(peer);
  } finally {
    loading.value = false;
  }
}

async function onSend() {
  if (!form.content.trim()) {
    message.warning('请输入反馈内容');
    return;
  }
  sending.value = true;
  try {
    await sendFeedback({ ...form, content: form.content.trim() });
    form.content = '';
    message.success('反馈已提交');
    await load();
  } finally {
    sending.value = false;
  }
}

onMounted(load);
</script>

<template>
  <Page auto-content-height>
    <div class="grid h-full gap-4 lg:grid-cols-[minmax(0,1fr)_360px]">
      <Card title="与检定支持机构的反馈记录" :bordered="false" class="min-h-0">
        <Spin :spinning="loading">
          <Empty v-if="!loading && messages.length === 0" description="暂无反馈记录" />
          <div v-else class="flex max-h-[calc(100vh-250px)] flex-col gap-3 overflow-y-auto pr-2">
            <div
              v-for="item in messages"
              :key="item.id"
              class="flex"
              :class="item.own ? 'justify-end' : 'justify-start'"
            >
              <div
                class="max-w-[75%] rounded-lg px-4 py-3"
                :class="item.own ? 'bg-primary text-primary-foreground' : 'bg-muted'"
              >
                <div class="mb-1 text-xs opacity-70">
                  {{ item.senderOrgName }} · {{ item.createdAt }}
                </div>
                <div class="whitespace-pre-wrap break-words">{{ item.content }}</div>
              </div>
            </div>
          </div>
        </Spin>
      </Card>

      <Card title="提交反馈" :bordered="false">
        <Form layout="vertical" :model="form">
          <FormItem label="反馈人">
            <Input v-model:value="form.contactName" allow-clear :maxlength="50" />
          </FormItem>
          <FormItem label="联系电话">
            <Input v-model:value="form.contactPhone" allow-clear :maxlength="20" />
          </FormItem>
          <FormItem label="反馈内容" required>
            <Input.TextArea
              v-model:value="form.content"
              :maxlength="5000"
              :rows="8"
              show-count
              placeholder="请描述遇到的问题或建议"
            />
          </FormItem>
          <AccessControl type="code" :codes="['biz:feedback:send']">
            <Button type="primary" block :loading="sending" @click="onSend"> 提交反馈 </Button>
          </AccessControl>
        </Form>
      </Card>
    </div>
  </Page>
</template>
