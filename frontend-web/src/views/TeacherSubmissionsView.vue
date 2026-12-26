<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import AppErrorBanner from '../components/AppErrorBanner.vue'
import AppPagination from '../components/AppPagination.vue'
import { ApiError } from '../api/http'
import { getTeacherCourse, type CourseDetail } from '../api/course'
import {
  getTeacherSubmission,
  listTeacherSubmissions,
  type AnswerResult,
  type SubmissionResult,
  type SubmissionSummary
} from '../api/quiz'
import { authState, clearSession } from '../stores/auth'
import { quizErrorMessage } from '../utils/quiz'
import { courseStatusLabels, formatTime } from '../utils/course'

const route = useRoute()
const router = useRouter()

const courseId = computed(() => Number(route.params.courseId))
const token = computed(() => authState.token)

const course = ref<CourseDetail | null>(null)
const items = ref<SubmissionSummary[]>([])
const page = ref(0)
const size = ref(20)
const totalElements = ref(0)
const totalPages = ref(0)
const chapterFilter = ref<number | null>(null)
const studentFilter = ref('')
const appliedChapterId = ref<number | null>(null)
const appliedStudentId = ref<number | null>(null)
const loading = ref(false)
const pageError = ref('')
const actionError = ref('')
const detail = ref<SubmissionResult | null>(null)
const detailLoading = ref(false)
const detailError = ref('')
let listSequence = 0
let detailSequence = 0

const selectedChapter = computed(
  () => course.value?.chapters.find((item) => item.id === appliedChapterId.value) ?? null
)

function handleAuthError(error: unknown): boolean {
  if (error instanceof ApiError && error.status === 401) {
    clearSession()
    void router.replace({ name: 'login', query: { reason: 'expired' } })
    return true
  }
  return false
}

function parseQueryPositive(value: unknown): number | null {
  if (typeof value !== 'string' || !/^\d+$/.test(value)) {
    return null
  }
  const parsed = Number(value)
  return Number.isInteger(parsed) && parsed > 0 ? parsed : null
}

function parseQueryPage(value: unknown): number {
  if (typeof value !== 'string' || !/^\d+$/.test(value)) {
    return 0
  }
  return Number(value)
}

function parseQuerySize(value: unknown): number {
  const parsed = parseQueryPositive(value)
  return parsed && parsed <= 100 ? parsed : 20
}

function syncQuery(): void {
  const query: Record<string, string> = {}
  if (appliedChapterId.value) {
    query.chapterId = String(appliedChapterId.value)
  }
  if (appliedStudentId.value) {
    query.studentId = String(appliedStudentId.value)
  }
  if (page.value > 0) {
    query.page = String(page.value)
  }
  if (size.value !== 20) {
    query.size = String(size.value)
  }
  const location = { name: 'teacher-submissions', params: { courseId: courseId.value }, query }
  void router.replace(location)
}

async function loadSubmissions(): Promise<void> {
  if (!token.value || !Number.isInteger(courseId.value) || courseId.value <= 0) {
    pageError.value = '课程编号无效'
    return
  }
  const current = ++listSequence
  loading.value = true
  pageError.value = ''
  try {
    const data = await listTeacherSubmissions(token.value, courseId.value, {
      chapterId: appliedChapterId.value,
      studentId: appliedStudentId.value,
      page: page.value,
      size: size.value
    })
    if (current !== listSequence) {
      return
    }
    items.value = data.items
    page.value = data.page
    size.value = data.size
    totalElements.value = data.totalElements
    totalPages.value = data.totalPages
  } catch (error) {
    if (current !== listSequence) {
      return
    }
    if (!handleAuthError(error)) {
      pageError.value = quizErrorMessage(error, '提交记录加载失败，请重试')
      items.value = []
    }
  } finally {
    if (current === listSequence) {
      loading.value = false
    }
  }
}

async function loadCourse(): Promise<void> {
  if (!token.value || !Number.isInteger(courseId.value) || courseId.value <= 0) {
    pageError.value = '课程编号无效'
    return
  }
  try {
    course.value = await getTeacherCourse(token.value, courseId.value)
  } catch (error) {
    if (!handleAuthError(error)) {
      pageError.value = quizErrorMessage(error, '课程信息加载失败，请重试')
    }
  }
}

function applyFilters(): void {
  appliedChapterId.value = chapterFilter.value
  const raw = studentFilter.value.trim()
  if (raw && !/^\d+$/.test(raw)) {
    actionError.value = '学生编号必须为正整数'
    return
  }
  const parsed = raw ? Number(raw) : null
  if (parsed !== null && (!Number.isInteger(parsed) || parsed <= 0)) {
    actionError.value = '学生编号必须为正整数'
    return
  }
  actionError.value = ''
  appliedStudentId.value = parsed
  page.value = 0
  detail.value = null
  detailError.value = ''
  syncQuery()
  void loadSubmissions()
}

function resetFilters(): void {
  chapterFilter.value = null
  studentFilter.value = ''
  appliedChapterId.value = null
  appliedStudentId.value = null
  page.value = 0
  actionError.value = ''
  detail.value = null
  detailError.value = ''
  syncQuery()
  void loadSubmissions()
}

function onPageChange(next: number): void {
  page.value = next
  syncQuery()
  void loadSubmissions()
}

function onSizeChange(next: number): void {
  size.value = next
  page.value = 0
  syncQuery()
  void loadSubmissions()
}

async function openDetail(submissionId: number): Promise<void> {
  if (!token.value || detailLoading.value) {
    return
  }
  const current = ++detailSequence
  detailLoading.value = true
  detailError.value = ''
  detail.value = null
  try {
    const data = await getTeacherSubmission(token.value, courseId.value, submissionId)
    if (current !== detailSequence) {
      return
    }
    detail.value = data
  } catch (error) {
    if (current !== detailSequence) {
      return
    }
    if (!handleAuthError(error)) {
      detailError.value = quizErrorMessage(error, '答卷详情加载失败，请重试')
    }
  } finally {
    if (current === detailSequence) {
      detailLoading.value = false
    }
  }
}

function closeDetail(): void {
  detail.value = null
  detailError.value = ''
  detailSequence += 1
  detailLoading.value = false
}

function formatScore(value: number): string {
  const numeric = Number(value)
  if (!Number.isFinite(numeric)) {
    return '0'
  }
  return numeric.toFixed(2).replace(/\.?0+$/, '')
}

function typeLabel(type: string): string {
  return type === 'SINGLE' ? '单选题' : '判断题'
}

function booleanText(value: boolean | null): string {
  if (value === null) {
    return '未作答'
  }
  return value ? '正确' : '错误'
}

function selectedAnswerText(answer: AnswerResult): string {
  if (answer.type === 'TRUE_FALSE') {
    return booleanText(answer.booleanAnswer)
  }
  if (!answer.selectedOptionId) {
    return '未作答'
  }
  const matched = answer.options.find((option) => option.optionId === answer.selectedOptionId)
  return matched ? `${matched.optionId}. ${matched.text}` : answer.selectedOptionId
}

function correctAnswerText(answer: AnswerResult): string {
  if (answer.type === 'TRUE_FALSE') {
    return booleanText(answer.correctBoolean)
  }
  if (!answer.correctOptionId) {
    return '—'
  }
  const matched = answer.options.find((option) => option.optionId === answer.correctOptionId)
  return matched ? `${matched.optionId}. ${matched.text}` : answer.correctOptionId
}

onMounted(() => {
  const query = route.query
  const chapter = parseQueryPositive(query.chapterId)
  const student = parseQueryPositive(query.studentId)
  chapterFilter.value = chapter
  appliedChapterId.value = chapter
  studentFilter.value = student ? String(student) : ''
  appliedStudentId.value = student
  page.value = parseQueryPage(query.page)
  size.value = parseQuerySize(query.size)
  void loadCourse()
  void loadSubmissions()
})

watch(
  () => route.params.courseId,
  () => {
    closeDetail()
    page.value = 0
    appliedChapterId.value = null
    appliedStudentId.value = null
    chapterFilter.value = null
    studentFilter.value = ''
    void loadCourse()
    void loadSubmissions()
  }
)
</script>

<template>
  <section class="submissions-page">
    <header class="page-head">
      <div>
        <RouterLink
          :to="{ name: 'teacher-course-edit', params: { courseId } }"
          class="back"
          data-testid="submissions-back-course"
        >← 返回课程编辑</RouterLink>
        <h2>章节测验提交与得分</h2>
        <p v-if="course" class="head-meta">
          <strong>{{ course.courseName }}</strong>
          <span class="badge" :class="course.status.toLowerCase()">
            {{ courseStatusLabels[course.status] }}
          </span>
          <span>版本 v{{ course.version }}</span>
          <span>仅可查看本人课程答卷；重复练习按 attemptNumber 区分</span>
        </p>
      </div>
      <div class="head-actions">
        <RouterLink
          v-if="selectedChapter"
          :to="{ name: 'teacher-quiz-edit', params: { courseId, chapterId: selectedChapter.id } }"
          class="link-button"
          data-testid="submissions-to-quiz"
        >查看该章节测验配置</RouterLink>
        <button type="button" :disabled="loading" data-testid="refresh-submissions" @click="loadSubmissions">
          {{ loading ? '刷新中…' : '刷新列表' }}
        </button>
      </div>
    </header>

    <AppErrorBanner
      v-if="pageError"
      :message="pageError"
      retry-label="重试加载"
      @retry="loadSubmissions"
    />

    <div v-if="actionError" class="inline-error" role="alert" data-testid="submissions-action-error">
      <span>{{ actionError }}</span>
      <button type="button" @click="actionError = ''">关闭</button>
    </div>

    <section class="card filter-card">
      <h3>筛选</h3>
      <div class="filter-grid">
        <label class="field">
          <span>章节</span>
          <select v-model="chapterFilter" data-testid="filter-chapter">
            <option :value="null">全部章节</option>
            <option v-for="chapter in course?.chapters ?? []" :key="chapter.id" :value="chapter.id">
              {{ chapter.sortOrder + 1 }}. {{ chapter.title }}
            </option>
          </select>
        </label>
        <label class="field">
          <span>学生编号（可选）</span>
          <input
            v-model="studentFilter"
            type="text"
            inputmode="numeric"
            maxlength="10"
            placeholder="例如 12"
            data-testid="filter-student"
          />
        </label>
        <div class="filter-actions">
          <button type="button" class="primary" :disabled="loading" data-testid="apply-filters" @click="applyFilters">
            应用筛选
          </button>
          <button type="button" :disabled="loading" data-testid="reset-filters" @click="resetFilters">
            重置
          </button>
        </div>
      </div>
      <p class="hint">
        列表按提交时间倒序；同一学生同一测验多次提交会分别列出，并显示第几次提交。关闭或下架后历史答卷仍可查看。
      </p>
    </section>

    <section class="card">
      <div class="card-head">
        <h3>提交列表</h3>
        <span class="hint">共 {{ totalElements }} 条提交</span>
      </div>

      <p v-if="loading && items.length === 0" class="state">正在加载提交记录…</p>
      <p v-else-if="items.length === 0" class="state" data-testid="submissions-empty">
        暂无提交记录。当前筛选条件下没有学生交卷；若尚未发布测验或学生未选课，提交列表会保持为空。
      </p>

      <div v-else class="table-wrap">
        <table class="submission-table" data-testid="submissions-table">
          <thead>
            <tr>
              <th>学生</th>
              <th>章节 / 测验</th>
              <th>次数</th>
              <th>提交时间</th>
              <th>得分 / 满分</th>
              <th>操作</th>
            </tr>
          </thead>
          <tbody>
            <tr
              v-for="item in items"
              :key="item.submissionId"
              :data-testid="`submission-row-${item.submissionId}`"
              :class="{ selected: detail?.submissionId === item.submissionId }"
            >
              <td>
                <strong>{{ item.studentName }}</strong>
                <div class="meta">{{ item.studentUsername }} · ID #{{ item.studentId }}</div>
              </td>
              <td>
                <div>{{ item.chapterTitle || `章节 #${item.chapterId}` }}</div>
                <div class="meta">quiz #{{ item.quizId }} · 章节 #{{ item.chapterId }}</div>
              </td>
              <td>第 {{ item.attemptNumber }} 次</td>
              <td>{{ formatTime(item.submittedAt) }}</td>
              <td>
                <strong>{{ formatScore(item.score) }}</strong> / {{ formatScore(item.maxScore) }}
              </td>
              <td>
                <button
                  type="button"
                  :data-testid="`view-submission-${item.submissionId}`"
                  @click="openDetail(item.submissionId)"
                >查看逐题快照</button>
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
        @update:page="onPageChange"
        @update:size="onSizeChange"
      />
    </section>

    <div v-if="detailError" class="inline-error" role="alert" data-testid="submission-detail-error">
      <span>{{ detailError }}</span>
      <button type="button" @click="detailError = ''">关闭</button>
    </div>

    <section v-if="detailLoading" class="card" data-testid="submission-detail-loading">
      <p class="state">正在加载答卷详情…</p>
    </section>

    <section v-if="detail" class="card detail-card" data-testid="submission-detail">
      <div class="card-head">
        <div>
          <h3>答卷 #{{ detail.submissionId }} · {{ detail.studentName }}（{{ detail.studentUsername }}）</h3>
          <p class="hint">
            {{ detail.chapterTitle || `章节 #${detail.chapterId}` }} · quiz #{{ detail.quizId }} ·
            第 {{ detail.attemptNumber }} 次提交 · 提交于 {{ formatTime(detail.submittedAt) }}
          </p>
        </div>
        <button type="button" data-testid="close-detail" @click="closeDetail">关闭详情</button>
      </div>
      <p class="score-line" data-testid="detail-score">
        得分 <strong>{{ formatScore(detail.score) }}</strong> / {{ formatScore(detail.maxScore) }}
        <span class="meta">· 逐题快照来自提交时保存的题目与评分内容，不受后续题目变更影响</span>
      </p>

      <article
        v-for="(answer, index) in detail.answers"
        :key="answer.questionId"
        class="answer-card"
        :data-testid="`detail-answer-${index}`"
      >
        <header class="answer-head">
          <div>
            <strong>第 {{ index + 1 }} 题</strong>
            <span class="meta">{{ typeLabel(answer.type) }} · questionId #{{ answer.questionId }}</span>
          </div>
          <div class="answer-score">
            <span class="badge" :class="answer.correct ? 'ok' : 'bad'">
              {{ answer.correct ? '正确' : '错误' }}
            </span>
            <span>得分 {{ formatScore(answer.earnedScore) }} / {{ formatScore(answer.score) }}</span>
          </div>
        </header>
        <p class="stem">{{ answer.stem }}</p>
        <ul v-if="answer.options.length" class="snapshot-options">
          <li
            v-for="option in answer.options"
            :key="option.optionId"
            :class="{
              correct: option.correct,
              selected: option.optionId === answer.selectedOptionId
            }"
          >
            <span class="option-id">{{ option.optionId }}</span>
            <span>{{ option.text }}</span>
            <span v-if="option.correct" class="mark">✓ 正确答案</span>
            <span v-if="option.optionId === answer.selectedOptionId" class="mark selected-mark">
              学生选择
            </span>
          </li>
        </ul>
        <dl class="answer-meta">
          <div>
            <dt>学生作答</dt>
            <dd data-testid="student-answer">{{ selectedAnswerText(answer) }}</dd>
          </div>
          <div>
            <dt>标准答案</dt>
            <dd data-testid="correct-answer">{{ correctAnswerText(answer) }}</dd>
          </div>
        </dl>
        <p class="explanation">
          <strong>解析：</strong>{{ answer.explanation || '（未填写解析）' }}
        </p>
      </article>
    </section>
  </section>
</template>

<style scoped>
.submissions-page {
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
  margin: 0.25rem 0;
}

.back {
  color: var(--accent);
  text-decoration: none;
  font-size: 0.88rem;
}

.head-meta {
  margin: 0;
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 0.5rem;
  color: var(--muted);
  font-size: 0.85rem;
}

.head-actions {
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
  font-size: 0.88rem;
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

.hint {
  margin: 0;
  color: var(--muted);
  font-size: 0.83rem;
}

.state {
  margin: 0;
  padding: 0.75rem;
  color: var(--muted);
  font-size: 0.88rem;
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

.filter-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(200px, 1fr));
  gap: 0.75rem;
  align-items: end;
}

.field {
  display: flex;
  flex-direction: column;
  gap: 0.3rem;
  font-size: 0.86rem;
  font-weight: 600;
}

.field select,
.field input {
  width: 100%;
  padding: 0.45rem 0.55rem;
  border: 1px solid var(--border-strong);
  border-radius: 6px;
  font: inherit;
  font-weight: 400;
  background: #fff;
}

.filter-actions {
  display: flex;
  gap: 0.5rem;
}

.filter-card h3 {
  margin: 0;
  font-size: 1rem;
}

.table-wrap {
  overflow-x: auto;
}

.submission-table {
  width: 100%;
  border-collapse: collapse;
  font-size: 0.86rem;
}

.submission-table th,
.submission-table td {
  padding: 0.55rem 0.5rem;
  border-bottom: 1px solid var(--border);
  text-align: left;
  vertical-align: top;
}

.submission-table th {
  color: var(--muted);
  font-weight: 600;
  background: var(--info-soft);
}

.submission-table tr.selected td {
  background: var(--accent-soft);
}

.meta {
  color: var(--muted);
  font-size: 0.78rem;
}

.badge {
  padding: 0.1rem 0.45rem;
  border-radius: 999px;
  font-size: 0.75rem;
  background: var(--border);
  color: var(--fg);
}

.badge.draft {
  background: var(--warn-soft);
  color: #8a4f16;
}

.badge.published {
  background: var(--success-soft);
  color: var(--success);
}

.badge.rejected,
.badge.offline,
.badge.bad {
  background: var(--danger-soft);
  color: var(--danger);
}

.badge.ok {
  background: var(--success-soft);
  color: var(--success);
}

.detail-card {
  border-color: var(--accent-soft);
}

.score-line {
  margin: 0;
  font-size: 0.9rem;
}

.answer-card {
  border: 1px solid var(--border);
  border-radius: 8px;
  padding: 0.8rem;
  display: flex;
  flex-direction: column;
  gap: 0.5rem;
  background: #fbfdfd;
}

.answer-head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 0.5rem;
}

.answer-score {
  display: flex;
  align-items: center;
  gap: 0.5rem;
  font-size: 0.82rem;
}

.stem {
  margin: 0;
  font-weight: 600;
}

.snapshot-options {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 0.35rem;
}

.snapshot-options li {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 0.5rem;
  padding: 0.35rem 0.5rem;
  border: 1px solid var(--border);
  border-radius: 6px;
  font-size: 0.84rem;
}

.snapshot-options li.correct {
  border-color: #b9dfd2;
  background: var(--success-soft);
}

.snapshot-options li.selected {
  box-shadow: inset 3px 0 0 var(--accent);
}

.option-id {
  min-width: 2rem;
  text-align: center;
  font-size: 0.76rem;
  color: var(--muted);
  background: #edf3f5;
  border-radius: 4px;
  padding: 0.1rem 0.25rem;
}

.mark {
  font-size: 0.74rem;
  color: var(--success);
  font-weight: 600;
}

.selected-mark {
  color: var(--accent);
}

.answer-meta {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(200px, 1fr));
  gap: 0.5rem;
  margin: 0;
  font-size: 0.84rem;
}

.answer-meta dt {
  color: var(--muted);
  font-size: 0.78rem;
}

.answer-meta dd {
  margin: 0.1rem 0 0;
  font-weight: 600;
}

.explanation {
  margin: 0;
  font-size: 0.84rem;
  color: var(--fg);
}

button {
  padding: 0.4rem 0.75rem;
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
