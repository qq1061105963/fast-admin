<script lang="ts" setup>
import type { TableColumnsType } from 'ant-design-vue';

import type { BizMemberApi } from '#/api/biz/member';

import { onMounted, reactive, ref } from 'vue';

import { AccessControl } from '@vben/access';
import { Page } from '@vben/common-ui';

import {
  Button,
  Card,
  Form,
  FormItem,
  Input,
  message,
  Modal,
  Popconfirm,
  Select,
  Space,
  Table,
  Tag,
} from 'ant-design-vue';

import {
  addMember,
  deleteMember,
  getMemberDepartments,
  getMemberPage,
  getMemberRoles,
  updateMember,
} from '#/api/biz/member';

const STATUS_OPTIONS = [
  { color: 'success', label: '正常', value: 0 },
  { color: 'warning', label: '冻结', value: 1 },
  { color: 'error', label: '锁定', value: 2 },
];

const filters = reactive<{ nickname?: string; status?: number; username?: string }>({});
const loading = ref(false);
const rows = ref<BizMemberApi.Member[]>([]);
const total = ref(0);
const pageState = reactive({ current: 1, pageSize: 20 });

const roleOptions = ref<Array<{ label: string; value: string }>>([]);
const deptOptions = ref<Array<{ label: string; value: string }>>([]);

const modalOpen = ref(false);
const saving = ref(false);
const editingId = ref<string>();
const form = reactive<BizMemberApi.MemberSave>(blankForm());

const columns: TableColumnsType<BizMemberApi.Member> = [
  { dataIndex: 'username', fixed: 'left', title: '用户名', width: 150 },
  { dataIndex: 'nickname', title: '姓名', width: 130 },
  { dataIndex: 'deptName', title: '部门', width: 150 },
  { dataIndex: 'phone', title: '手机号', width: 140 },
  { dataIndex: 'email', ellipsis: true, title: '邮箱', width: 200 },
  { dataIndex: 'roleNames', key: 'roles', title: '角色', width: 230 },
  { dataIndex: 'status', key: 'status', title: '状态', width: 90 },
  { dataIndex: 'createdAt', title: '创建时间', width: 180 },
  { fixed: 'right', key: 'operation', title: '操作', width: 150 },
];

function blankForm(): BizMemberApi.MemberSave {
  return {
    deptId: undefined,
    email: '',
    nickname: '',
    password: '',
    phone: '',
    roleIds: [],
    status: 0,
    username: '',
  };
}

function statusOption(value: number) {
  return STATUS_OPTIONS.find((item) => item.value === value);
}

async function load() {
  loading.value = true;
  try {
    const result: any = await getMemberPage({
      ...filters,
      page: pageState.current,
      pageSize: pageState.pageSize,
    });
    rows.value = result?.items ?? [];
    total.value = result?.total ?? 0;
  } finally {
    loading.value = false;
  }
}

async function loadOptions() {
  const [roles, departments] = await Promise.all([getMemberRoles(), getMemberDepartments()]);
  roleOptions.value = roles.map((item) => ({
    label: item.name,
    value: item.id,
  }));
  deptOptions.value = departments.map((item) => ({
    label: item.name,
    value: item.id,
  }));
}

function onSearch() {
  pageState.current = 1;
  load();
}

function onReset() {
  filters.username = undefined;
  filters.nickname = undefined;
  filters.status = undefined;
  onSearch();
}

function onTableChange(pagination: any) {
  pageState.current = pagination.current;
  pageState.pageSize = pagination.pageSize;
  load();
}

function openCreate() {
  editingId.value = undefined;
  Object.assign(form, blankForm());
  modalOpen.value = true;
}

function openEdit(tableRecord: Record<string, any>) {
  const record = tableRecord as BizMemberApi.Member;
  editingId.value = record.id;
  Object.assign(form, blankForm(), {
    deptId: record.deptId,
    email: record.email,
    nickname: record.nickname,
    phone: record.phone,
    roleIds: [...(record.roleIds ?? [])],
    status: record.status,
    username: record.username,
  });
  modalOpen.value = true;
}

async function onSave() {
  if (!form.username.trim()) {
    message.warning('请输入用户名');
    return;
  }
  if (!editingId.value && (!form.password || form.password.length < 6)) {
    message.warning('初始密码不能少于 6 位');
    return;
  }
  if (form.password && form.password.length < 6) {
    message.warning('新密码不能少于 6 位');
    return;
  }
  if (form.roleIds.length === 0) {
    message.warning('请至少选择一个角色');
    return;
  }
  saving.value = true;
  try {
    if (editingId.value) {
      await updateMember({ ...form, id: editingId.value });
      message.success('用户修改成功');
    } else {
      await addMember(form);
      message.success('用户新增成功');
    }
    modalOpen.value = false;
    await load();
  } finally {
    saving.value = false;
  }
}

async function onDelete(tableRecord: Record<string, any>) {
  const record = tableRecord as BizMemberApi.Member;
  await deleteMember(record.id);
  message.success(`已删除用户 ${record.username}`);
  if (rows.value.length === 1 && pageState.current > 1) {
    pageState.current -= 1;
  }
  await load();
}

onMounted(async () => {
  await Promise.all([load(), loadOptions()]);
});
</script>

<template>
  <Page auto-content-height>
    <Card :bordered="false">
      <div class="mb-4 flex flex-wrap items-center gap-3">
        <Input
          v-model:value="filters.username"
          allow-clear
          class="w-48"
          placeholder="用户名"
          @press-enter="onSearch"
        />
        <Input
          v-model:value="filters.nickname"
          allow-clear
          class="w-48"
          placeholder="姓名"
          @press-enter="onSearch"
        />
        <Select
          v-model:value="filters.status"
          :options="STATUS_OPTIONS"
          allow-clear
          class="w-32"
          placeholder="状态"
        />
        <Button type="primary" :loading="loading" @click="onSearch"> 查询 </Button>
        <Button @click="onReset">重置</Button>
        <AccessControl type="code" :codes="['biz:member:add']">
          <Button class="ml-auto" type="primary" @click="openCreate"> 新增用户 </Button>
        </AccessControl>
      </div>

      <Table
        :columns="columns"
        :data-source="rows"
        :loading="loading"
        :pagination="{
          current: pageState.current,
          pageSize: pageState.pageSize,
          total,
          showSizeChanger: true,
          showTotal: (value: number) => `共 ${value} 个用户`,
        }"
        :scroll="{ x: 1350, y: 500 }"
        row-key="id"
        size="small"
        @change="onTableChange"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'roles'">
            <Space :size="[4, 4]" wrap>
              <Tag v-for="role in record.roleNames" :key="role" color="blue">
                {{ role }}
              </Tag>
            </Space>
          </template>
          <template v-else-if="column.key === 'status'">
            <Tag :color="statusOption(record.status)?.color">
              {{ statusOption(record.status)?.label ?? record.status }}
            </Tag>
          </template>
          <template v-else-if="column.key === 'operation'">
            <Space>
              <AccessControl type="code" :codes="['biz:member:edit']">
                <Button type="link" size="small" @click="openEdit(record)"> 编辑 </Button>
              </AccessControl>
              <AccessControl type="code" :codes="['biz:member:delete']">
                <Popconfirm
                  v-if="!record.currentUser"
                  :title="`确认删除用户 ${record.username}？`"
                  @confirm="onDelete(record)"
                >
                  <Button danger type="link" size="small">删除</Button>
                </Popconfirm>
              </AccessControl>
            </Space>
          </template>
        </template>
      </Table>
    </Card>

    <Modal
      v-model:open="modalOpen"
      :confirm-loading="saving"
      :title="editingId ? '编辑用户' : '新增用户'"
      ok-text="保存"
      width="680px"
      @ok="onSave"
    >
      <Form :model="form" layout="vertical" class="grid grid-cols-2 gap-x-4">
        <FormItem label="用户名" required>
          <Input v-model:value="form.username" :disabled="Boolean(editingId)" />
        </FormItem>
        <FormItem :label="editingId ? '重置密码' : '初始密码'" :required="!editingId">
          <Input.Password
            v-model:value="form.password"
            :placeholder="editingId ? '留空表示不修改' : '至少 6 位'"
          />
        </FormItem>
        <FormItem label="姓名">
          <Input v-model:value="form.nickname" allow-clear />
        </FormItem>
        <FormItem label="部门">
          <Select
            v-model:value="form.deptId"
            :options="deptOptions"
            allow-clear
            show-search
            option-filter-prop="label"
            placeholder="可不选"
          />
        </FormItem>
        <FormItem label="手机号">
          <Input v-model:value="form.phone" allow-clear />
        </FormItem>
        <FormItem label="邮箱">
          <Input v-model:value="form.email" allow-clear />
        </FormItem>
        <FormItem label="状态">
          <Select v-model:value="form.status" :options="STATUS_OPTIONS" />
        </FormItem>
        <FormItem label="角色" required>
          <Select
            v-model:value="form.roleIds"
            :options="roleOptions"
            mode="multiple"
            option-filter-prop="label"
            placeholder="仅显示本单位可授予角色"
          />
        </FormItem>
      </Form>
    </Modal>
  </Page>
</template>
