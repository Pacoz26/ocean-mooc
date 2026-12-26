<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import AppErrorBanner from '../components/AppErrorBanner.vue'
import AppPagination from '../components/AppPagination.vue'
import { ApiError } from '../api/http'
import {
  listAuditLogs,
  type AuditAction,
  type AuditLogView,
  type AuditResult
} from '../api/admin'
import { authState, clearSession } from '../stores/auth'
import { formatTime } from '../utils/course'
import {
  auditActionLabels,
  auditLogErrorMessage,
  auditResultLabels,
  toLocalInput,
  validateAndConvertRange
} from '../utils/admin'

const route = useRoute()
const router = useRouter()

const operatorId = ref('')
const action = ref<AuditAction | ''>('')
const result = ref<AuditResult | ''>('')
const targetType = ref('')
const targetId = ref('')
const fromLocal = ref('')
const toLocal = ref('')
const appliedOperatorId = ref('')
const appliedAction = ref<AuditAction | ''>('')
const appliedResult = ref<AuditResult | ''>('')
const appliedTargetType = ref('')
const appliedTargetId = ref('')
const appliedFrom = ref<string | null>(null)
const appliedTo = ref<string | null>(null)

const items = ref<AuditLogView[]>([])
const page = ref(0)
const size = ref(20)
const totalElements = ref(0)
const totalPages = ref(0)
const loading = ref(false)
const loadError = ref('')
const actionError = ref('')

const actionOptions: AuditAction[] = [
  'SUBMIT',
  'REVISE',
  'APPROVE',
  'REJECT',
  'OFFLINE',
  'USER_FREEZE',
  'USER_UNFREEZE',
  'TEACHER_GRANT',
  'TEACHER_REVOKE',
  'EXPORT_CSV'
]

function handleAuthError(error: unknown): boolean {
  if (error instanceof ApiError && error.status === 401) {
    clearSession()
    void router.replace({ name: 'login', query: { reason: 'expired' } })
    return true
  }
  return false
}

function queryStringValue(value: unknown): string {
  return typeof value === 'string' ? value : ''
}

function isValidAction(value: string): value is AuditAction {
  return (actionOptions as string[]).includes(value)
}

function isValidResult(value: string): value is AuditResult {
  return value === 'SUCCESS' || value === 'FAILURE'
}

async function load(): Promise<void> {
  if (!authState.token) {
    return
  }
  loading.value = true
  loadError.value = ''
  try {
    const data = await listAuditLogs(authState.token, {
      operatorId: appliedOperatorId.value.trim() || undefined,
      action: appliedAction.value,
      result: appliedResult.value,
      targetType: appliedTargetType.value.trim() || undefined,
      targetId: appliedTargetId.value.trim() || undefined,
      from: appliedFrom.value ?? undefined,
      to: appliedTo.value ?? undefined,
      page: page.value,
      size: size.value
    })
    items.value = data.items
    totalElements.value = data.totalElements
    totalPages.value = data.totalPages
  } catch (error) {
    if (!handleAuthError(error)) {
      loadError.value = auditLogErrorMessage(error)
      items.value = []
    }
  } finally {
    loading.value = false
  }
}

function applyFilters(): void {
  actionError.value = ''
  if (operatorId.value.trim() && !/^\d+$/.test(operatorId.value.trim())) {
    actionError.value = '操作者 ID 必须为正整数'
    return
  }
  if (targetId.value.trim() && !/^\d+$/.test(targetId.value.trim())) {
    actionError.value = '对象 ID 必须为正整数'
    return
  }
  const range = validateAndConvertRange(fromLocal.value, toLocal.value)
  if (range.error) {
    actionError.value = range.error
    return
  }
  appliedOperatorId.value = operatorId.value.trim()
  appliedAction.value = action.value
  appliedResult.value = result.value
  appliedTargetType.value = targetType.value.trim()
  appliedTargetId.value = targetId.value.trim()
  appliedFrom.value = range.from
  appliedTo.value = range.to
  page.value = 0
  void load()
}

function resetFilters(): void {
  operatorId.value = ''
  action.value = ''
  result.value = ''
  targetType.value = ''
  targetId.value = ''
  fromLocal.value = ''
  toLocal.value = ''
  appliedOperatorId.value = ''
  appliedAction.value = ''
  appliedResult.value = ''
  appliedTargetType.value = ''
  appliedTargetId.value = ''
  appliedFrom.value = null
  appliedTo.value = null
  actionError.value = ''
  page.value = 0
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

function targetSummary(log: AuditLogView): string {
  const changes: string[] = []
  if (log.beforeStatus) {
    changes.push(log.beforeStatus)
  }
  if (log.afterStatus) {
    changes.push(log.afterStatus)
  }
  const chain = changes.length ? `（${changes.join(' → ')}）` : ''
  return `${log.targetType} #${log.targetId}${chain}`
}

function operatorSummary(log: AuditLogView): string {
  const name = log.operatorDisplayName || log.operatorUsername || '未知操作者'
  const username = log.operatorUsername && log.operatorUsername !== name ? ` / ${log.operatorUsername}` : ''
  return `${name}${username} · #${log.operatorId}`
}

onMounted(() => {
  const query = route.query
  const queryAction = queryStringValue(query.action).toUpperCase()
  const queryResult = queryStringValue(query.result).toUpperCase()
  operatorId.value = queryStringValue(query.operatorId)
  action.value = isValidAction(queryAction) ? queryAction : ''
  result.value = isValidResult(queryResult) ? queryResult : ''
  targetType.value = queryStringValue(query.targetType)
  targetId.value = queryStringValue(query.targetId)
  fromLocal.value = query.from ? toLocalInput(queryStringValue(query.from)) : ''
  toLocal.value = query.to ? toLocalInput(queryStringValue(query.to)) : ''
  appliedOperatorId.value = operatorId.value
  appliedAction.value = action.value
  appliedResult.value = result.value
  appliedTargetType.value = targetType.value
  appliedTargetId.value = targetId.value
  appliedFrom.value = query.from ? queryStringValue(query.from) : null
  appliedTo.value = query.to ? queryStringValue(query.to) : null
  page.value = Math.max(0, Number(queryStringValue(query.page)) || 0)
  void load()
})
</script>

<template>
  <section class="audit-logs" data-testid="audit-logs-page">
    <header class="page-head">
      <div>
        <h2>操作日志</h2>
        <p class="meta">
          按操作者、动作、对象、结果与时间范围查询审计记录；失败记录单独标记且不随业务回滚丢失。仅显示标识、状态与原因，不含 token、密码或正文。
        </p>
      </div>
      <div class="head-actions">
        <RouterLink to="/admin/users" class="link-button" data-testid="audit-to-users">用户与角色</RouterLink>
        <button type="button" :disabled="loading" data-testid="refresh-audit-logs" @click="load">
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

    <div v-if="actionError" class="inline-error" role="alert" data-testid="audit-filter-error">
      <span>{{ actionError }}</span>
      <button type="button" @click="actionError = ''">关闭</button>
    </div>

    <section class="card">
      <div class="filter-grid">
        <label class="field">
          <span>操作者 ID</span>
          <input v-model="operatorId" type="text" inputmode="numeric" placeholder="例如 3" data-testid="filter-audit-operator" />
        </label>
        <label class="field">
          <span>动作</span>
          <select v-model="action" data-testid="filter-audit-action">
            <option value="">全部动作</option>
            <option v-for="item in actionOptions" :key="item" :value="item">
              {{ auditActionLabels[item] }}（{{ item }}）
            </option>
          </select>
        </label>
        <label class="field">
          <span>结果</span>
          <select v-model="result" data-testid="filter-audit-result">
            <option value="">全部结果</option>
            <option value="SUCCESS">{{ auditResultLabels.SUCCESS }}（SUCCESS）</option>
            <option value="FAILURE">{{ auditResultLabels.FAILURE }}（FAILURE）</option>
          </select>
        </label>
        <label class="field">
          <span>对象类型</span>
          <select v-model="targetType" data-testid="filter-audit-target-type">
            <option value="">全部对象</option>
            <option value="COURSE">课程（COURSE）</option>
            <option value="USER">用户（USER）</option>
          </select>
        </label>
        <label class="field">
          <span>对象 ID</span>
          <input v-model="targetId" type="text" inputmode="numeric" placeholder="例如 12" data-testid="filter-audit-target-id" />
        </label>
        <label class="field">
          <span>开始时间（本地时区，可留空）</span>
          <input v-model="fromLocal" type="datetime-local" step="60" data-testid="filter-audit-from" />
        </label>
        <label class="field">
          <span>结束时间（本地时区，可留空）</span>
          <input v-model="toLocal" type="datetime-local" step="60" data-testid="filter-audit-to" />
        </label>
        <div class="filter-actions">
          <button type="button" class="primary" :disabled="loading" data-testid="apply-audit-filters" @click="applyFilters">
            应用筛选
          </button>
          <button type="button" :disabled="loading" data-testid="reset-audit-filters" @click="resetFilters">
            重置
          </button>
        </div>
      </div>
      <p class="hint">时间区间按本地时区输入并换算为 UTC 半开区间 <code>[from, to)</code>。</p>
    </section>

    <section class="card">
      <div class="card-head">
        <h3>日志列表</h3>
        <span class="meta">共 {{ totalElements }} 条记录</span>
      </div>

      <p v-if="loading && items.length === 0" class="state">正在加载操作日志…</p>
      <p v-else-if="items.length === 0" class="state" data-testid="audit-empty">
        暂无符合条件的操作日志。
      </p>

      <div v-else class="table-wrap">
        <table class="audit-table" data-testid="audit-table">
          <thead>
            <tr>
              <th>时间</th>
              <th>操作者</th>
              <th>动作</th>
              <th>对象</th>
              <th>结果</th>
              <th>原因</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="log in items" :key="log.id" :data-testid="`audit-row-${log.id}`">
              <td>{{ formatTime(log.createdAt) }}</td>
              <td>{{ operatorSummary(log) }}</td>
              <td>{{ auditActionLabels[log.action] }} <span class="meta">{{ log.action }}</span></td>
              <td>{{ targetSummary(log) }}</td>
              <td>
                <span class="badge" :class="log.result === 'SUCCESS' ? 'ok' : 'bad'" :data-testid="`audit-result-${log.id}`">
                  {{ auditResultLabels[log.result] }}
                </span>
              </td>
              <td>{{ log.reason || '—' }}</td>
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
.audit-logs {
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
.filter-actions {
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
  color: var(--accent);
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
  grid-template-columns: repeat(auto-fit, minmax(170px, 1fr));
  gap: 0.7rem;
  align-items: end;
}

.field {
  display: flex;
  flex-direction: column;
  gap: 0.3rem;
  font-size: 0.84rem;
  font-weight: 600;
}

.field input,
.field select {
  width: 100%;
  padding: 0.42rem 0.55rem;
  border: 1px solid var(--border-strong);
  border-radius: 6px;
  font: inherit;
  font-weight: 400;
  background: #fff;
}

.hint {
  margin: 0;
  color: var(--muted);
  font-size: 0.8rem;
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

.state {
  margin: 0;
  padding: 0.75rem;
  color: var(--muted);
  font-size: 0.88rem;
}

.table-wrap {
  overflow-x: auto;
}

.audit-table {
  width: 100%;
  border-collapse: collapse;
  font-size: 0.85rem;
}

.audit-table th,
.audit-table td {
  padding: 0.55rem 0.5rem;
  border-bottom: 1px solid var(--border);
  text-align: left;
  vertical-align: top;
}

.audit-table th {
  background: var(--info-soft);
  color: var(--muted);
  font-weight: 600;
}

.badge {
  display: inline-block;
  padding: 0.1rem 0.45rem;
  border-radius: 999px;
  font-size: 0.74rem;
  white-space: nowrap;
}

.badge.ok {
  background: var(--success-soft);
  color: var(--success);
}

.badge.bad {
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

button:disabled {
  opacity: 0.55;
  cursor: not-allowed;
}
</style>
