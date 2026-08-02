<script lang="ts" setup>
import type { BizFeedbackApi } from '#/api/biz/feedback';

import { onMounted, ref } from 'vue';

import { AccessControl } from '@vben/access';
import { Page } from '@vben/common-ui';

import { Badge, Button, Card, Empty, Input, message, Spin } from 'ant-design-vue';

import {
  getCustomerFeedbackThread,
  getFeedbackSenders,
  markFeedbackRead,
  replyFeedback,
} from '#/api/biz/feedback';

const loadingSenders = ref(false);
const loadingThread = ref(false);
const replying = ref(false);
const senders = ref<BizFeedbackApi.Sender[]>([]);
const messages = ref<BizFeedbackApi.Message[]>([]);
const selected = ref<BizFeedbackApi.Sender>();
const replyContent = ref('');

async function loadSenders() {
  loadingSenders.value = true;
  try {
    senders.value = await getFeedbackSenders();
    if (!selected.value && senders.value.length > 0) {
      await selectSender(senders.value[0]!);
    }
  } finally {
    loadingSenders.value = false;
  }
}

async function selectSender(sender: BizFeedbackApi.Sender) {
  selected.value = sender;
  loadingThread.value = true;
  try {
    messages.value = await getCustomerFeedbackThread(sender.orgId);
    await markFeedbackRead(sender.orgId);
    sender.unreadCount = 0;
  } finally {
    loadingThread.value = false;
  }
}

async function onReply() {
  if (!selected.value || !replyContent.value.trim()) {
    message.warning('请输入回复内容');
    return;
  }
  replying.value = true;
  try {
    await replyFeedback(selected.value.orgId, replyContent.value.trim());
    replyContent.value = '';
    message.success('回复已发送');
    await selectSender(selected.value);
    await loadSenders();
  } finally {
    replying.value = false;
  }
}

onMounted(loadSenders);
</script>

<template>
  <Page auto-content-height>
    <div class="grid h-full min-h-0 gap-4 lg:grid-cols-[320px_minmax(0,1fr)]">
      <Card title="反馈单位" :bordered="false" class="min-h-0">
        <Spin :spinning="loadingSenders">
          <Empty v-if="!loadingSenders && senders.length === 0" description="暂无客户反馈" />
          <div v-else class="flex max-h-[calc(100vh-220px)] flex-col gap-2 overflow-y-auto">
            <button
              v-for="sender in senders"
              :key="sender.orgId"
              class="rounded-lg border p-3 text-left transition-colors hover:bg-muted"
              :class="selected?.orgId === sender.orgId ? 'border-primary bg-muted' : ''"
              type="button"
              @click="selectSender(sender)"
            >
              <div class="flex items-center justify-between gap-2 font-medium">
                <span class="truncate">{{ sender.orgName }}</span>
                <Badge v-if="sender.unreadCount" :count="sender.unreadCount" />
              </div>
              <div class="mt-1 truncate text-xs text-muted-foreground">
                {{ sender.latestContent }}
              </div>
              <div class="mt-1 text-xs text-muted-foreground">{{ sender.latestAt }}</div>
            </button>
          </div>
        </Spin>
      </Card>

      <Card :title="selected?.orgName ?? '反馈会话'" :bordered="false" class="min-h-0">
        <Empty v-if="!selected" description="请选择反馈单位" />
        <template v-else>
          <Spin :spinning="loadingThread">
            <div
              class="flex max-h-[calc(100vh-410px)] min-h-64 flex-col gap-3 overflow-y-auto pr-2"
            >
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
          <div class="mt-4 border-t pt-4">
            <Input.TextArea
              v-model:value="replyContent"
              :maxlength="5000"
              :rows="4"
              show-count
              placeholder="输入回复内容"
            />
            <AccessControl type="code" :codes="['biz:feedback:reply']">
              <Button class="mt-3" type="primary" :loading="replying" @click="onReply">
                发送回复
              </Button>
            </AccessControl>
          </div>
        </template>
      </Card>
    </div>
  </Page>
</template>
