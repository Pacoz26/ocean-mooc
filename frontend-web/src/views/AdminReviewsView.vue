<script setup lang="ts">
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import { RouterLink, RouterView, useRoute, useRouter } from 'vue-router'
import AppErrorBanner from '../components/AppErrorBanner.vue'
import AppPagination from '../components/AppPagination.vue'
import { ApiError } from '../api/http'
import {
  listAdminCourses,
  type AdminCourseSummary,
  type CourseStatus
} from '../api/course'
import { authState, clearSession } from '../stores/auth'
import { courseStatusLabels, formatTime } from '../utils/course'
import { apiErrorMessage } from '../utils/errors'

type Filter = 'PENDING_REVIEW' | 'PUBLISHED' | 'OFFLINE' | 'ALL'
type ReviewAction = 'approve' | 'reject' | 'offline'

interface QueryState {
  filter: Filter
  page: number
  size: number
}

interface ReviewedPayload {
  courseId: number
  status: string
  version: number
  action?: ReviewAction
  stale?: boolean
}

const ALLOWED_SIZES = [10, 20, 50, 100] as const
const DEFAULT_SIZE = 20
const MAX_PAGE_OFFSET = 2_147_483_647
const ACTION_LABELS: Record<ReviewAction, string> = {
  approve: '通过并发布',
  reject: '驳回',
  offline: '下架'
}

const route = useRoute()
const router = useRouter()

function parseFilter(value: unknown): Filter {
  const raw = typeof value === 'string' ? value.toUpperCase() : ''
  return raw === 'PUBLISHED' || raw === 'OFFLINE' || raw === 'ALL' || raw === 'PENDING_REVIEW'
    ? raw
    : 'PENDING_REVIEW'
}

function parsePage(value: unknown, size: number): number {
  if (typeof value !== 'string' || !/^\d+$/.test(value)) {
    return 0
  }
  const parsed = Number(value)
  const maxPage = Math.floor(MAX_PAGE_OFFSET / size)
  return Number.isInteger(parsed) && parsed >= 0 && parsed <= maxPage ? parsed : 0
}

function parseSize(value: unknown): number {
  if (typeof value !== 'string' || !/^\d+$/.test(value)) {
    return DEFAULT_SIZE
  }
  const parsed = Number(value)
  return (ALLOWED_SIZES as readonly number[]).includes(parsed) ? parsed : DEFAULT_SIZE
}

function parseQuery(query: Record<string, unknown>): QueryState {
  const size = parseSize(query.size)
  return {
    filter: parseFilter(query.status),
    page: parsePage(query.page, size),
    size
  }
}

function parseCourseId(value: unknown): number | null {
  if (typeof value !== 'string' || !/^\d+$/.test(value)) {
    return null
  }
  const parsed = Number(value)
  return Number.isInteger(parsed) && parsed > 0 ? parsed : null
}

const initialState = parseQuery(route.query)
const filter = ref<Filter>(initialState.filter)
const items = ref<AdminCourseSummary[]>([])
const page = ref(initialState.page)
const size = ref(initialState.size)
const totalElements = ref(0)
const totalPages = ref(0)
const loading = ref(false)
const loadError = ref('')
const queueNotice = ref('')
const queuePanel = ref<HTMLElement | null>(null)
let listSequence = 0

const selectedCourseId = computed(() => parseCourseId(route.params.courseId))
const shareQuery = computed(() => ({
  status: filter.value,
  page: String(page.value),
  size: String(size.value)
}))

const filters: Array<{ value: Filter; label: string }> = [
  { value: 'PENDING_REVIEW', label: '待审核' },
  { value: 'PUBLISHED', label: '已发布' },
  { value: 'OFFLINE', label: '已下架' },
  { value: 'ALL', label: '全部' }
]

const activeFilterLabel = computed(
  () => filters.find((item) => item.value === filter.value)?.label ?? '待审核'
)

const paginationKey = computed(
  () => `${filter.value}-${page.value}-${size.value}-${totalElements.value}`
)

function handleAuthError(error: unknown): boolean {
  if (error instanceof ApiError && error.status === 401) {
    clearSession()
    void router.replace({ name: 'login', query: { reason: 'expired' } })
    return true
  }
  return false
}

function locationFor(query: Record<string, string>) {
  const selected = selectedCourseId.value
  if (selected !== null) {
    return { name: 'admin-course-review', params: { courseId: selected }, query }
  }
  return { name: 'admin-courses', query }
}

function syncQuery(mode: 'push' | 'replace' = 'push'): void {
  const target = locationFor(shareQuery.value)
  if (mode === 'push') {
    void router.push(target)
  } else {
    void router.replace(target)
  }
}

function queryMatchesState(query: Record<string, unknown>): boolean {
  return (
    query.status === filter.value &&
    query.page === String(page.value) &&
    query.size === String(size.value)
  )
}

async function load(attempt = 0): Promise<void> {
  if (!authState.token) {
    return
  }
  const current = ++listSequence
  const requestedFilter = filter.value
  const requestedPage = page.value
  const requestedSize = size.value
  loading.value = true
  loadError.value = ''
  try {
    const result = await listAdminCourses(
      authState.token,
      requestedFilter,
      requestedPage,
      requestedSize
    )
    if (current !== listSequence) {
      return
    }
    const responseTotalElements = Number.isFinite(result.totalElements) ? result.totalElements : 0
    const responseTotalPages = Number.isFinite(result.totalPages) ? result.totalPages : 0
    const lastPage = responseTotalPages > 0 ? responseTotalPages - 1 : 0
    if (requestedPage > lastPage) {
      const targetPage = lastPage
      filter.value = requestedFilter
      page.value = targetPage
      size.value = requestedSize
      if (attempt < 1) {
        syncQuery('replace')
        void load(attempt + 1)
        return
      }
      items.value = result.items
      totalElements.value = responseTotalElements
      totalPages.value = responseTotalPages
      syncQuery('replace')
      return
    }
    filter.value = requestedFilter
    page.value = requestedPage
    size.value = requestedSize
    items.value = result.items
    totalElements.value = responseTotalElements
    totalPages.value = responseTotalPages
  } catch (error) {
    if (current !== listSequence) {
      return
    }
    if (!handleAuthError(error)) {
      loadError.value = apiErrorMessage(error, '审核队列加载失败，请重试')
    }
  } finally {
    if (current === listSequence) {
      loading.value = false
    }
  }
}

function applyState(
  nextFilter: Filter,
  nextPage: number,
  nextSize: number,
  mode: 'push' | 'replace' = 'push'
): void {
  queueNotice.value = ''
  filter.value = nextFilter
  page.value = nextPage
  size.value = nextSize
  syncQuery(mode)
  void load()
}

function switchFilter(next: Filter): void {
  if (filter.value === next) {
    return
  }
  applyState(next, 0, size.value, 'push')
}

function onPage(next: number): void {
  if (!Number.isInteger(next) || next < 0 || next === page.value) {
    return
  }
  applyState(filter.value, next, size.value, 'push')
}

function onSize(next: number): void {
  if (!(ALLOWED_SIZES as readonly number[]).includes(next) || next === size.value) {
    return
  }
  applyState(filter.value, 0, next, 'push')
}

function statusLabel(status: CourseStatus): string {
  return courseStatusLabels[status]
}

function onDetailReviewed(payload?: ReviewedPayload): void {
  if (payload?.stale) {
    const action = payload.action ? ACTION_LABELS[payload.action] ?? '更新' : '更新'
    queueNotice.value = `课程 #${payload.courseId} 的审核结果已同步：${action}（v${payload.version}）`
  } else {
    queueNotice.value = ''
  }
  void load()
}

watch(
  () => route.query,
  (query) => {
    const next = parseQuery(query)
    if (
      next.filter === filter.value &&
      next.page === page.value &&
      next.size === size.value
    ) {
      return
    }
    queueNotice.value = ''
    filter.value = next.filter
    page.value = next.page
    size.value = next.size
    void load()
  }
)

watch(selectedCourseId, async (next, prev) => {
  if (next !== null || prev === null) {
    return
  }
  await nextTick()
  const target = queuePanel.value?.querySelector(
    `[data-testid="open-course-${prev}"]`
  ) as HTMLElement | null
  if (target) {
    target.focus()
    return
  }
  const first = queuePanel.value?.querySelector('.detail-link') as HTMLElement | null
  first?.focus()
})

onMounted(() => {
  if (!queryMatchesState(route.query)) {
    syncQuery('replace')
  }
  void load()
})
</script>

<template>
  <section class="reviews-page">
    <header class="page-head">
      <div>
        <h2>课程审核</h2>
        <p>审核教师提交的课程资料、资源与发布申请；选择左侧课程查看详情并处理。</p>
      </div>
      <button type="button" :disabled="loading" data-testid="refresh-admin-courses" @click="load()">
        {{ loading ? '刷新中…' : '刷新队列' }}
      </button>
    </header>

    <AppErrorBanner v-if="loadError" :message="loadError" retry-label="重试加载" @retry="load()" />
    <p v-if="queueNotice" class="notice" role="status" data-testid="queue-review-notice">{{ queueNotice }}</p>

    <div class="review-workspace" :class="{ 'has-detail': selectedCourseId !== null }">
      <section ref="queuePanel" class="card queue-panel" data-testid="admin-review-queue">
        <div class="queue-head">
          <div>
            <h3>待审队列</h3>
            <p class="hint">当前筛选：{{ activeFilterLabel }} · 共 {{ totalElements }} 门</p>
          </div>
          <span class="count-badge" data-testid="admin-course-count">{{ totalElements }}</span>
        </div>

        <div class="filter-tabs" role="group" aria-label="课程状态筛选">
          <button
            v-for="item in filters"
            :key="item.value"
            type="button"
            :aria-pressed="filter === item.value"
            :class="{ active: filter === item.value }"
            :data-testid="`filter-${item.value}`"
            @click="switchFilter(item.value)"
          >
            {{ item.label }}
          </button>
        </div>

        <p v-if="loading && items.length === 0" class="state">正在加载课程审核队列…</p>
        <p v-else-if="!loading && !loadError && items.length === 0" class="state" data-testid="admin-courses-empty">
          当前筛选下暂无课程。
        </p>

        <ul v-else class="course-list" data-testid="admin-course-list" :class="{ stale: loading }">
          <li
            v-for="item in items"
            :key="item.courseId"
            class="course-row"
            :class="{ selected: selectedCourseId === item.courseId }"
            :data-testid="`admin-course-row-${item.courseId}`"
          >
            <RouterLink
              :to="{ name: 'admin-course-review', params: { courseId: item.courseId }, query: shareQuery }"
              class="course-link"
              :aria-current="selectedCourseId === item.courseId ? 'page' : undefined"
            >
              <span class="course-name">{{ item.courseName }}</span>
              <span class="course-meta">
                {{ item.teacherName || '未命名教师' }} · {{ formatTime(item.submittedAt) }}
              </span>
              <span class="course-meta">分类：{{ item.categoryName || '未分类' }} · 版本 v{{ item.version }}</span>
            </RouterLink>
            <div class="row-foot">
              <span class="badge" :class="`status-${item.status.toLowerCase()}`">
                {{ statusLabel(item.status) }}
              </span>
              <RouterLink
                :to="{ name: 'admin-course-review', params: { courseId: item.courseId }, query: shareQuery }"
                class="detail-link"
                :data-testid="`open-course-${item.courseId}`"
              >查看详情</RouterLink>
            </div>
          </li>
        </ul>

        <AppPagination
          :key="paginationKey"
          :page="page"
          :size="size"
          :total-elements="totalElements"
          :total-pages="totalPages"
          @update:page="onPage"
          @update:size="onSize"
        />
      </section>

      <section class="detail-panel">
        <RouterView v-slot="{ Component }">
          <component :is="Component" v-if="Component" @reviewed="onDetailReviewed" />
          <div v-else class="card detail-empty" data-testid="admin-review-empty-selection">
            <h3>选择课程查看审核详情</h3>
            <p class="hint">从左侧队列选择课程，查看课程信息、章节资源、完整性检查、审核历史与审核意见。</p>
          </div>
        </RouterView>
      </section>
    </div>
  </section>
</template>

<style scoped>
.reviews-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.notice {
  margin: 0;
  padding: 0.6rem 0.8rem;
  border-radius: 8px;
  background: var(--success-soft);
  border: 1px solid #b9dfd2;
  color: var(--success);
  font-size: 0.85rem;
}

.page-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 1rem;
}

.page-head h2 {
  margin: 0 0 0.25rem;
  font-size: 1.55rem;
  line-height: 1.3;
}

.page-head p {
  margin: 0;
  color: var(--muted);
  font-size: 0.88rem;
}

.review-workspace {
  display: grid;
  grid-template-columns: minmax(320px, 410px) minmax(0, 1fr);
  gap: 16px;
  align-items: start;
}

.card {
  background: var(--surface);
  border: 1px solid var(--border);
  border-radius: var(--radius);
  box-shadow: var(--shadow);
}

.queue-panel {
  padding: 16px;
  display: flex;
  flex-direction: column;
  gap: 12px;
  min-width: 0;
}

.queue-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 0.75rem;
}

.queue-head h3 {
  margin: 0 0 3px;
  font-size: 1.06rem;
}

.count-badge {
  min-width: 34px;
  height: 28px;
  display: inline-grid;
  place-items: center;
  padding: 0 0.55rem;
  border-radius: 999px;
  background: var(--accent-soft);
  color: var(--accent-strong);
  font-size: 0.82rem;
  font-weight: 700;
}

.filter-tabs {
  display: flex;
  gap: 6px;
  flex-wrap: wrap;
}

button {
  min-height: 36px;
  padding: 0.38rem 0.7rem;
  border: 1px solid var(--border-strong);
  border-radius: var(--radius-sm);
  background: #fff;
  cursor: pointer;
  font-size: 0.82rem;
}

button:hover:not(:disabled) {
  border-color: #9cb8c2;
  background: #f6fafb;
}

button.active {
  background: var(--accent);
  border-color: var(--accent);
  color: #fff;
  font-weight: 600;
}

button:disabled {
  opacity: 0.55;
}

.state {
  color: var(--muted);
  font-size: 0.88rem;
  margin: 0;
}

.hint {
  margin: 0;
  color: var(--muted);
  font-size: 0.8rem;
  line-height: 1.5;
}

.course-list {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 10px;
  transition: opacity 0.15s ease;
}

.course-list.stale {
  opacity: 0.58;
}

.course-row {
  border: 1px solid var(--border);
  border-radius: 9px;
  padding: 12px;
  background: #f8fafb;
  display: flex;
  flex-direction: column;
  gap: 8px;
  transition: border-color 0.15s ease, background 0.15s ease;
}

.course-row:hover {
  border-color: #b5cdd4;
  background: #fff;
}

.course-row.selected {
  border-color: var(--accent);
  background: var(--accent-soft);
  box-shadow: inset 3px 0 0 var(--accent);
}

.course-link {
  display: flex;
  flex-direction: column;
  gap: 3px;
  color: inherit;
  text-decoration: none;
}

.course-link:hover {
  color: inherit;
}

.course-name {
  font-size: 1.02rem;
  font-weight: 700;
  color: #1b3446;
  overflow-wrap: anywhere;
}

.course-meta {
  color: var(--muted);
  font-size: 0.78rem;
  line-height: 1.45;
  overflow-wrap: anywhere;
}

.row-foot {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 0.5rem;
}

.badge {
  padding: 0.14rem 0.52rem;
  border-radius: 999px;
  background: #e7f0f4;
  color: #345a6e;
  font-size: 0.74rem;
  white-space: nowrap;
}

.badge.status-pending_review {
  background: var(--warn-soft);
  color: #8a4f16;
}

.badge.status-published {
  background: var(--success-soft);
  color: var(--success);
}

.badge.status-rejected {
  background: var(--danger-soft);
  color: var(--danger);
}

.badge.status-offline {
  background: #e9eff2;
  color: #4b6170;
}

.detail-link {
  font-size: 0.8rem;
  color: var(--accent-strong);
  text-decoration: none;
  font-weight: 600;
}

.detail-panel {
  min-width: 0;
}

.detail-empty {
  padding: 38px 24px;
  text-align: center;
}

.detail-empty h3 {
  margin: 0 0 6px;
  font-size: 1.06rem;
}

@media (max-width: 900px) {
  .review-workspace {
    grid-template-columns: 1fr;
  }

  .review-workspace.has-detail .queue-panel {
    display: none;
  }

  .review-workspace:not(.has-detail) .detail-panel {
    display: none;
  }
}
</style>
