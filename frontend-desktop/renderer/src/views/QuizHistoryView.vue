<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import QuizResultPanel from '../components/QuizResultPanel.vue'
import {
  studentSubmission,
  studentSubmissions,
  type QuizSubmissionResult,
  type QuizSubmissionSummary
} from '../api'
import {
  formatQuizDateTime,
  formatQuizScore,
  isQuizSessionExpired,
  mapQuizError
} from '../quiz'

const route = useRoute()
const router = useRouter()

const items = ref<QuizSubmissionSummary[]>([])
const page = ref(0)
const size = ref(10)
const totalElements = ref(0)
const totalPages = ref(0)
const loading = ref(false)
const listError = ref('')
const detail = ref<QuizSubmissionResult | null>(null)
const detailLoading = ref(false)
const detailError = ref('')
let listSequence = 0
let detailSequence = 0

const courseFilter = computed(() => parsePositive(route.query.courseId))
const quizFilter = computed(() => parsePositive(route.query.quizId))
const selectedSubmissionId = computed(() => parsePositive(route.params.submissionId))

function parsePositive(value: unknown): number | null {
  if (typeof value !== 'string' || !/^\d+$/.test(value)) {
    return null
  }
  const parsed = Number(value)
  return Number.isInteger(parsed) && parsed > 0 ? parsed : null
}

function handleExpired(error: Parameters<typeof isQuizSessionExpired>[0]): boolean {
  if (isQuizSessionExpired(error)) {
    void router.replace({ name: 'login' })
    return true
  }
  return false
}

async function loadList(): Promise<void> {
  const current = ++listSequence
  loading.value = true
  listError.value = ''
  const response = await studentSubmissions({
    courseId: courseFilter.value ?? undefined,
    quizId: quizFilter.value ?? undefined,
    page: page.value,
    size: size.value
  })
  if (current !== listSequence) {
    return
  }
  loading.value = false
  if (!response.ok) {
    if (handleExpired(response.error)) {
      return
    }
    listError.value = mapQuizError(response.error)
    items.value = []
    return
  }
  items.value = response.data.items
  page.value = response.data.page
  size.value = response.data.size
  totalElements.value = response.data.totalElements
  totalPages.value = response.data.totalPages
}

async function loadDetail(submissionId: number): Promise<void> {
  const current = ++detailSequence
  detailLoading.value = true
  detailError.value = ''
  detail.value = null
  const response = await studentSubmission(submissionId)
  if (current !== detailSequence) {
    return
  }
  detailLoading.value = false
  if (!response.ok) {
    if (handleExpired(response.error)) {
      return
    }
    detailError.value = mapQuizError(response.error)
    return
  }
  detail.value = response.data
}

function refreshRouteData(): void {
  void loadList()
  if (selectedSubmissionId.value) {
    void loadDetail(selectedSubmissionId.value)
  } else {
    detail.value = null
    detailError.value = ''
  }
}

function openDetail(submissionId: number): void {
  void router.push({
    name: 'submission-detail',
    params: { submissionId: String(submissionId) },
    query: route.query
  })
}

function backToList(): void {
  void router.push({ name: 'submissions', query: route.query })
}

function clearFilters(): void {
  page.value = 0
  void router.push({ name: 'submissions' })
}

function changePage(next: number): void {
  if (next < 0 || next >= totalPages.value || next === page.value) {
    return
  }
  page.value = next
  void loadList()
}

watch(
  () => [route.query.courseId, route.query.quizId],
  () => {
    if (route.name === 'submissions' || route.name === 'submission-detail') {
      page.value = 0
      void loadList()
    }
  }
)

watch(
  () => route.params.submissionId,
  () => {
    if (selectedSubmissionId.value) {
      void loadDetail(selectedSubmissionId.value)
    } else {
      detailSequence += 1
      detail.value = null
      detailError.value = ''
      detailLoading.value = false
    }
  }
)

onMounted(() => {
  refreshRouteData()
})
</script>

<template>
  <section class="history-page" data-testid="quiz-history-page">
    <header class="page-header">
      <div>
        <h1>练习记录</h1>
        <p class="meta">
          本人全部答卷（含已关闭/下架课程的测验）；按提交时间倒序，每次提交单独列出并标明第几次。
        </p>
      </div>
      <div class="head-actions">
        <button type="button" :disabled="loading" data-testid="refresh-history" @click="refreshRouteData">
          {{ loading ? '刷新中…' : '刷新' }}
        </button>
        <RouterLink v-if="courseFilter" :to="{ name: 'learn', params: { courseId: String(courseFilter) } }">
          返回课程学习
        </RouterLink>
      </div>
    </header>

    <p v-if="courseFilter || quizFilter" class="filter-line" data-testid="history-filter">
      当前筛选：<template v-if="courseFilter">课程 #{{ courseFilter }}</template>
      <template v-if="courseFilter && quizFilter"> · </template>
      <template v-if="quizFilter">测验 #{{ quizFilter }}</template>
      <button type="button" data-testid="clear-history-filters" @click="clearFilters">查看全部记录</button>
    </p>

    <div v-if="listError" class="banner error" role="alert" data-testid="history-error">
      {{ listError }}
      <button type="button" data-testid="retry-history" @click="loadList">重试</button>
    </div>

    <section class="card">
      <div class="card-head">
        <h2>我的答卷</h2>
        <span class="meta">共 {{ totalElements }} 条</span>
      </div>

      <p v-if="loading && items.length === 0" class="state" data-testid="history-loading">正在加载练习记录…</p>
      <p v-else-if="items.length === 0" class="state" data-testid="history-empty">
        暂无练习记录。在课程学习页进入章节测验并交卷后，会在这里显示得分与逐题解析。
      </p>

      <ul v-else class="history-list">
        <li
          v-for="item in items"
          :key="item.submissionId"
          class="history-item"
          :class="{ active: selectedSubmissionId === item.submissionId }"
          :data-testid="`history-item-${item.submissionId}`"
        >
          <div>
            <strong>{{ item.chapterTitle || `章节 #${item.chapterId}` }}</strong>
            <div class="meta">
              测验 #{{ item.quizId }} · 第 {{ item.attemptNumber }} 次提交 ·
              {{ formatQuizDateTime(item.submittedAt) }}
            </div>
          </div>
          <div class="item-right">
            <span class="score" data-testid="history-score">
              {{ formatQuizScore(item.score) }} / {{ formatQuizScore(item.maxScore) }}
            </span>
            <button
              type="button"
              :data-testid="`view-history-${item.submissionId}`"
              @click="openDetail(item.submissionId)"
            >查看答卷</button>
          </div>
        </li>
      </ul>

      <div v-if="totalPages > 1" class="pager">
        <button
          type="button"
          :disabled="page <= 0"
          data-testid="history-prev"
          @click="changePage(page - 1)"
        >上一页</button>
        <span>{{ page + 1 }} / {{ totalPages }}</span>
        <button
          type="button"
          :disabled="page >= totalPages - 1"
          data-testid="history-next"
          @click="changePage(page + 1)"
        >下一页</button>
      </div>
    </section>

    <div v-if="detailError" class="banner error" role="alert" data-testid="history-detail-error">
      {{ detailError }}
      <button type="button" data-testid="back-to-history" @click="backToList">返回列表</button>
    </div>

    <section v-if="detailLoading" class="card state" data-testid="history-detail-loading">
      正在加载答卷详情…
    </section>

    <section v-if="detail" class="card" data-testid="history-detail">
      <div class="card-head">
        <h2>答卷 #{{ detail.submissionId }}</h2>
        <button type="button" data-testid="back-to-history" @click="backToList">返回列表</button>
      </div>
      <QuizResultPanel :result="detail" />
    </section>
  </section>
</template>

<style scoped>
.history-page {
  display: flex;
  flex-direction: column;
  gap: 1rem;
}

.page-header {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-start;
  justify-content: space-between;
  gap: 0.75rem;
}

.page-header h1 {
  margin: 0 0 0.25rem;
  font-size: 1.35rem;
}

.page-header a {
  color: var(--accent);
  text-decoration: none;
  font-size: 0.86rem;
}

.head-actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 0.5rem;
}

.meta {
  margin: 0;
  color: var(--muted);
  font-size: 0.8rem;
}

.filter-line {
  margin: 0;
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 0.5rem;
  font-size: 0.84rem;
  color: var(--fg);
}

.card {
  background: #fff;
  border: 1px solid var(--border);
  border-radius: 10px;
  padding: 1rem;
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

.card-head h2 {
  margin: 0;
  font-size: 1rem;
}

.state {
  margin: 0;
  color: var(--muted);
  font-size: 0.88rem;
}

.banner {
  padding: 0.55rem 0.75rem;
  border-radius: 6px;
  font-size: 0.86rem;
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 0.5rem;
}

.banner.error {
  background: var(--danger-soft);
  border: 1px solid #efc8c2;
  color: var(--danger);
}

.history-list {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 0.5rem;
}

.history-item {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 0.5rem;
  padding: 0.65rem 0.75rem;
  border: 1px solid var(--border);
  border-radius: 8px;
}

.history-item.active {
  border-color: var(--accent);
  background: var(--accent-soft);
}

.item-right {
  display: flex;
  align-items: center;
  gap: 0.6rem;
}

.score {
  font-weight: 700;
  color: var(--accent);
}

.pager {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 0.5rem;
  font-size: 0.84rem;
}

button {
  padding: 0.35rem 0.7rem;
  border: 1px solid var(--border-strong);
  border-radius: 6px;
  background: #fff;
  cursor: pointer;
  font: inherit;
}

button:disabled {
  opacity: 0.55;
  cursor: not-allowed;
}
</style>
