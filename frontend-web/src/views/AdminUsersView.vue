<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import AppErrorBanner from '../components/AppErrorBanner.vue'
import AppPagination from '../components/AppPagination.vue'
import { ApiError } from '../api/http'
import {
  grantTeacherRole,
  listAdminUsers,
  revokeTeacherRole,
  setUserEnabled,
  type AdminUserView
} from '../api/admin'
import type { Role } from '../api/types'
import { authState, clearSession } from '../stores/auth'
import { formatTime } from '../utils/course'
import { roleLabels, userAdminErrorMessage } from '../utils/admin'

type ActionType = 'freeze' | 'unfreeze' | 'grant' | 'revoke'

const router = useRouter()

const keyword = ref('')
const roleFilter = ref<Role | ''>('')
const enabledFilter = ref<'true' | 'false' | ''>('')
const items = ref<AdminUserView[]>([])
const page = ref(0)
const size = ref(20)
const totalElements = ref(0)
const totalPages = ref(0)
const loading = ref(false)
const busy = ref(false)
const loadError = ref('')
const actionError = ref('')
const notice = ref('')
const confirmAction = ref<{ type: ActionType; user: AdminUserView } | null>(null)
const reason = ref('')

const roleOptions: Role[] = ['STUDENT', 'TEACHER', 'ADMIN']

function handleAuthError(error: unknown): boolean {
  if (error instanceof ApiError && error.status === 401) {
    clearSession()
    void router.replace({ name: 'login', query: { reason: 'expired' } })
    return true
  }
  return false
}

async function load(): Promise<void> {
  if (!authState.token) {
    return
  }
  loading.value = true
  loadError.value = ''
  try {
    const data = await listAdminUsers(authState.token, {
      keyword: keyword.value.trim() || undefined,
      role: roleFilter.value,
      enabled: enabledFilter.value,
      page: page.value,
      size: size.value
    })
    items.value = data.items
    totalElements.value = data.totalElements
    totalPages.value = data.totalPages
  } catch (error) {
    if (!handleAuthError(error)) {
      loadError.value = userAdminErrorMessage(error, '用户列表加载失败，请重试')
      items.value = []
    }
  } finally {
    loading.value = false
  }
}

function applyFilters(): void {
  page.value = 0
  actionError.value = ''
  notice.value = ''
  void load()
}

function resetFilters(): void {
  keyword.value = ''
  roleFilter.value = ''
  enabledFilter.value = ''
  page.value = 0
  actionError.value = ''
  notice.value = ''
  void load()
}

function onPage(next: number): void {
  page.value = next
  void load()
}

function onSize(next: number): void {
  size.value = next
  page.value = 0
  void load()
}

function isProtected(user: AdminUserView): boolean {
  return user.id === authState.profile?.id ||
    user.primaryRole === 'ADMIN' ||
    user.roles.includes('ADMIN')
}

function protectionHint(user: AdminUserView): string {
  if (user.id === authState.profile?.id) {
    return '当前登录管理员禁止自改'
  }
  if (user.primaryRole === 'ADMIN' || user.roles.includes('ADMIN')) {
    return '管理员账号受保护'
  }
  return ''
}

function hasTeacher(user: AdminUserView): boolean {
  return user.roles.includes('TEACHER')
}

function openAction(type: ActionType, user: AdminUserView): void {
  actionError.value = ''
  notice.value = ''
  reason.value = ''
  confirmAction.value = { type, user }
}

function closeConfirm(): void {
  if (busy.value) {
    return
  }
  confirmAction.value = null
  reason.value = ''
}

function impactText(type: ActionType, user: AdminUserView): string {
  const name = `${user.displayName}（${user.username}）`
  switch (type) {
    case 'freeze':
      return `冻结 ${name}：现有登录凭证立即失效并被拒绝访问，无法重新登录；课程、学习进度、笔记与答卷保留，解冻后恢复。`
    case 'unfreeze':
      return `解冻 ${name}：恢复登录；冻结前签发且仍在有效期内的 token 会按当前账号状态重新生效。`
    case 'grant':
      return `授予 ${name} TEACHER 角色：其已有 token 会立即按数据库新角色判定可访问教师端；STUDENT 角色保留。`
    case 'revoke':
      return `撤销 ${name} 的 TEACHER 角色：仅移除 TEACHER 并保留 STUDENT；若其名下仍有课程将被拒绝，原有权限保持不变。`
  }
}

function actionLabel(type: ActionType): string {
  switch (type) {
    case 'freeze':
      return '确认冻结'
    case 'unfreeze':
      return '确认解冻'
    case 'grant':
      return '确认授权教师'
    case 'revoke':
      return '确认撤销教师'
  }
}

async function submitConfirm(): Promise<void> {
  if (!confirmAction.value || !authState.token || busy.value) {
    return
  }
  const { type, user } = confirmAction.value
  busy.value = true
  actionError.value = ''
  notice.value = ''
  try {
    const trimmedReason = reason.value.trim() || undefined
    let updated: AdminUserView
    if (type === 'freeze' || type === 'unfreeze') {
      updated = await setUserEnabled(authState.token, user.id, type === 'unfreeze', trimmedReason)
    } else if (type === 'grant') {
      updated = await grantTeacherRole(authState.token, user.id, trimmedReason)
    } else {
      updated = await revokeTeacherRole(authState.token, user.id, trimmedReason)
    }
    const labels: Record<ActionType, string> = {
      freeze: '已冻结',
      unfreeze: '已解冻',
      grant: '已授予 TEACHER',
      revoke: '已撤销 TEACHER'
    }
    notice.value = `${labels[type]}：${updated.displayName}（${updated.username}），当前角色 ${updated.roles.join(' / ')}，状态 ${updated.enabled ? '启用' : '已冻结'}。`
    confirmAction.value = null
    reason.value = ''
    await load()
  } catch (error) {
    if (!handleAuthError(error)) {
      actionError.value = userAdminErrorMessage(error)
    }
    // Restore from server state after a rejected/concurrent change.
    confirmAction.value = null
    reason.value = ''
    await load()
  } finally {
    busy.value = false
  }
}

function roleLabel(role: Role): string {
  return roleLabels[role]
}

onMounted(() => {
  void load()
})
</script>

<template>
  <section class="admin-users" data-testid="admin-users-page">
    <header class="page-head">
      <div>
        <h2>用户与角色</h2>
        <p class="meta">
          管理员可冻结/解冻学生或教师、授予或撤销 TEACHER；权限始终按数据库角色实时判定。系统不提供创建管理员入口。
        </p>
      </div>
      <div class="head-actions">
        <RouterLink to="/admin/audit-logs" class="link-button" data-testid="users-to-audit">
          查看操作日志
        </RouterLink>
        <button type="button" :disabled="loading" data-testid="refresh-users" @click="load">
          {{ loading ? '刷新中…' : '刷新列表' }}
        </button>
      </div>
    </header>

    <AppErrorBanner
      v-if="loadError"
      :message="loadError"
      retry-label="重试加载"
      @retry="load"
    />

    <div v-if="actionError" class="inline-error" role="alert" data-testid="user-action-error">
      <span>{{ actionError }}</span>
      <button type="button" @click="actionError = ''">关闭</button>
    </div>
    <p v-if="notice" class="notice" role="status" data-testid="user-action-notice">{{ notice }}</p>

    <div
      v-if="confirmAction"
      class="confirm-panel"
      role="alertdialog"
      aria-label="确认用户操作"
      data-testid="user-action-confirm"
    >
      <div>
        <strong>{{ actionLabel(confirmAction.type) }} · {{ confirmAction.user.username }}</strong>
        <p>{{ impactText(confirmAction.type, confirmAction.user) }}</p>
        <label class="reason-field">
          操作原因（可选，记入审计日志）
          <input
            v-model="reason"
            type="text"
            maxlength="500"
            :disabled="busy"
            placeholder="例如：课程调整 / 助教授权"
            data-testid="user-action-reason"
          />
        </label>
      </div>
      <div class="confirm-actions">
        <button type="button" class="primary" :disabled="busy" data-testid="confirm-user-action" @click="submitConfirm">
          {{ busy ? '提交中…' : actionLabel(confirmAction.type) }}
        </button>
        <button type="button" :disabled="busy" data-testid="cancel-user-action" @click="closeConfirm">
          取消
        </button>
      </div>
    </div>

    <section class="card">
      <div class="filter-grid">
        <label class="field">
          <span>搜索用户名 / 显示名 / 邮箱</span>
          <input
            v-model="keyword"
            type="text"
            maxlength="100"
            placeholder="输入关键词"
            data-testid="filter-user-keyword"
            @keyup.enter="applyFilters"
          />
        </label>
        <label class="field">
          <span>角色</span>
          <select v-model="roleFilter" data-testid="filter-user-role">
            <option value="">全部角色</option>
            <option v-for="role in roleOptions" :key="role" :value="role">{{ roleLabel(role) }}（{{ role }}）</option>
          </select>
        </label>
        <label class="field">
          <span>状态</span>
          <select v-model="enabledFilter" data-testid="filter-user-enabled">
            <option value="">全部状态</option>
            <option value="true">启用</option>
            <option value="false">已冻结</option>
          </select>
        </label>
        <div class="filter-actions">
          <button type="button" class="primary" :disabled="loading" data-testid="apply-user-filters" @click="applyFilters">
            应用筛选
          </button>
          <button type="button" :disabled="loading" data-testid="reset-user-filters" @click="resetFilters">
            重置
          </button>
        </div>
      </div>
      <p class="hint">
        保护规则：当前登录管理员不可修改自身；管理员账号不可冻结、不可授予/撤销角色；教师名下仍有课程时撤销 TEACHER 会被拒绝（409）并记录失败审计。
      </p>
    </section>

    <section class="card">
      <div class="card-head">
        <h3>用户列表</h3>
        <span class="meta">共 {{ totalElements }} 个账号</span>
      </div>

      <p v-if="loading && items.length === 0" class="state">正在加载用户…</p>
      <p v-else-if="items.length === 0" class="state" data-testid="users-empty">
        没有符合条件的用户。请调整关键词、角色或状态筛选。
      </p>

      <div v-else class="table-wrap">
        <table class="user-table" data-testid="users-table">
          <thead>
            <tr>
              <th>ID</th>
              <th>用户</th>
              <th>邮箱</th>
              <th>已授权角色</th>
              <th>状态</th>
              <th>操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="user in items" :key="user.id" :data-testid="`user-row-${user.id}`">
              <td>#{{ user.id }}</td>
              <td>
                <strong>{{ user.displayName }}</strong>
                <div class="meta">{{ user.username }} · 主角色 {{ roleLabel(user.primaryRole) }}</div>
              </td>
              <td>{{ user.email }}</td>
              <td>
                <span
                  v-for="role in user.roles"
                  :key="role"
                  class="role-chip"
                  :class="role.toLowerCase()"
                  :data-testid="`user-role-${user.id}-${role}`"
                >
                  {{ roleLabel(role) }}（{{ role }}）
                </span>
              </td>
              <td>
                <span class="badge" :class="user.enabled ? 'enabled' : 'frozen'" :data-testid="`user-status-${user.id}`">
                  {{ user.enabled ? '启用' : '已冻结' }}
                </span>
                <div class="meta">创建于 {{ formatTime(user.createdAt) }}</div>
              </td>
              <td class="actions-cell">
                <template v-if="isProtected(user)">
                  <span class="meta" :data-testid="`user-protected-${user.id}`">{{ protectionHint(user) }}</span>
                </template>
                <template v-else>
                  <button
                    v-if="user.enabled"
                    type="button"
                    class="danger"
                    :disabled="loading || busy"
                    :data-testid="`freeze-user-${user.id}`"
                    @click="openAction('freeze', user)"
                  >冻结</button>
                  <button
                    v-else
                    type="button"
                    :disabled="loading || busy"
                    :data-testid="`unfreeze-user-${user.id}`"
                    @click="openAction('unfreeze', user)"
                  >解冻</button>
                  <button
                    v-if="hasTeacher(user)"
                    type="button"
                    :disabled="loading || busy"
                    :data-testid="`revoke-teacher-${user.id}`"
                    @click="openAction('revoke', user)"
                  >撤销教师</button>
                  <button
                    v-else
                    type="button"
                    :disabled="loading || busy"
                    :data-testid="`grant-teacher-${user.id}`"
                    @click="openAction('grant', user)"
                  >授权教师</button>
                </template>
              </td>
            </tr>
          </tbody>
        </table>
      </div>

      <AppPagination
        v-if="totalElements > 0"
        :page="page"
        :size="size"
        :total-elements="totalElements"
        :total-pages="totalPages"
        @update:page="onPage"
        @update:size="onSize"
      />
    </section>
  </section>
</template>

<style scoped>
.admin-users {
  display: flex;
  flex-direction: column;
  gap: 1rem;
}

.page-head {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-start;
  justify-content: space-between;
  gap: 0.75rem;
}

.page-head h2 {
  margin: 0 0 0.25rem;
}

.meta {
  margin: 0;
  color: var(--muted);
  font-size: 0.8rem;
}

.head-actions,
.filter-actions,
.confirm-actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 0.5rem;
}

.link-button {
  padding: 0.4rem 0.75rem;
  border: 1px solid var(--border-strong);
  border-radius: 6px;
  background: #fff;
  color: var(--accent-strong);
  text-decoration: none;
  font-size: 0.86rem;
}

.card {
  background: #fff;
  border: 1px solid var(--border);
  border-radius: 10px;
  padding: 1rem 1.1rem;
  display: flex;
  flex-direction: column;
  gap: 0.75rem;
}

.card-head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 0.5rem;
}

.card-head h3 {
  margin: 0;
  font-size: 1rem;
}

.filter-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(190px, 1fr));
  gap: 0.75rem;
  align-items: end;
}

.field {
  display: flex;
  flex-direction: column;
  gap: 0.3rem;
  font-size: 0.85rem;
  font-weight: 600;
}

.field input,
.field select {
  width: 100%;
  padding: 0.45rem 0.55rem;
  border: 1px solid var(--border-strong);
  border-radius: 6px;
  font: inherit;
  font-weight: 400;
  background: #fff;
}

.hint {
  margin: 0;
  color: var(--muted);
  font-size: 0.82rem;
}

.notice {
  margin: 0;
  padding: 0.55rem 0.75rem;
  border-radius: 6px;
  background: var(--success-soft);
  color: var(--success);
  font-size: 0.86rem;
}

.inline-error {
  display: flex;
  justify-content: space-between;
  gap: 0.75rem;
  padding: 0.55rem 0.75rem;
  border-radius: 6px;
  background: var(--danger-soft);
  color: var(--danger);
  font-size: 0.86rem;
}

.confirm-panel {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-start;
  justify-content: space-between;
  gap: 0.85rem;
  padding: 0.85rem 1rem;
  border: 1px solid #ecd2b3;
  border-radius: 8px;
  background: var(--warn-soft);
  color: #6d3d10;
  font-size: 0.86rem;
}

.confirm-panel p {
  margin: 0.3rem 0 0.5rem;
}

.reason-field {
  display: flex;
  flex-direction: column;
  gap: 0.25rem;
  font-size: 0.8rem;
  font-weight: 600;
}

.reason-field input {
  padding: 0.4rem 0.55rem;
  border: 1px solid var(--border-strong);
  border-radius: 6px;
  font: inherit;
  font-weight: 400;
  min-width: 260px;
  background: #fff;
}

.state {
  margin: 0;
  padding: 0.75rem;
  color: var(--muted);
  font-size: 0.88rem;
}

.table-wrap {
  overflow-x: auto;
}

.user-table {
  width: 100%;
  border-collapse: collapse;
  font-size: 0.85rem;
}

.user-table th,
.user-table td {
  padding: 0.55rem 0.5rem;
  border-bottom: 1px solid var(--border);
  text-align: left;
  vertical-align: top;
}

.user-table th {
  color: var(--muted);
  background: var(--info-soft);
  font-weight: 600;
}

.actions-cell {
  display: flex;
  flex-wrap: wrap;
  gap: 0.4rem;
  align-items: center;
}

.role-chip {
  display: inline-block;
  margin: 0 0.25rem 0.25rem 0;
  padding: 0.1rem 0.45rem;
  border-radius: 999px;
  font-size: 0.74rem;
  background: var(--border);
  color: var(--fg);
}

.role-chip.student {
  background: var(--accent-soft);
  color: var(--accent-strong);
}

.role-chip.teacher {
  background: #f2effa;
  color: #5b3f8f;
}

.role-chip.admin {
  background: var(--warn-soft);
  color: #8a4f16;
}

.badge {
  display: inline-block;
  padding: 0.1rem 0.45rem;
  border-radius: 999px;
  font-size: 0.74rem;
}

.badge.enabled {
  background: var(--success-soft);
  color: var(--success);
}

.badge.frozen {
  background: var(--danger-soft);
  color: var(--danger);
}

button {
  padding: 0.38rem 0.7rem;
  border: 1px solid var(--border-strong);
  border-radius: 6px;
  background: #fff;
  cursor: pointer;
  font: inherit;
}

button.primary {
  background: var(--accent);
  border-color: var(--accent);
  color: #fff;
}

button.danger {
  border-color: #efc8c2;
  color: var(--danger);
}

button:disabled {
  opacity: 0.55;
  cursor: not-allowed;
}
</style>
