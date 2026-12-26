<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import AppErrorBanner from '../components/AppErrorBanner.vue'
import AppPagination from '../components/AppPagination.vue'
import StatisticsBar from '../components/StatisticsBar.vue'
import { ApiError } from '../api/http'
import { getTeacherCourse, type CourseDetail } from '../api/course'
import {
  downloadStatisticsCsv,
  getTeacherStatistics,
  listTeacherCourseStudents,
  type TeacherCourseStatistics,
  type TeacherStudentRow
} from '../api/admin'
import type { PageData } from '../api/course'
import { authState, clearSession } from '../stores/auth'
import { focusRouteTarget } from '../utils/anchors'
import { courseStatusLabels, formatTime } from '../utils/course'
import {
  exportErrorMessage,
  formatDurationSeconds,
  formatPercent,
  formatScoreValue,
  statisticsErrorMessage,
  triggerFileDownload,
  validateAndConvertRange
} from '../utils/admin'

const route = useRoute()
const router = useRouter()
const courseId = computed(() => Number(route.params.courseId))

const course = ref<CourseDetail | null>(null)
const stats = ref<TeacherCourseStatistics | null>(null)
const students = ref<PageData<TeacherStudentRow> | null>(null)
const loadingStats = ref(false)
const loadingStudents = ref(false)
const pageError = ref('')
const actionError = ref('')
const exportConfirmOpen = ref(false)
const exporting = ref(false)
const exportError = ref('')
const exportNotice = ref('')

const fromLocal = ref('')
const toLocal = ref('')
const appliedFrom = ref<string | null>(null)
const appliedTo = ref<string | null>(null)
const keyword = ref('')
const appliedKeyword = ref('')
const page = ref(0)
const size = ref(10)
let statsSequence = 0
let studentsSequence = 0

const rosterItems = computed(() => students.value?.items ?? [])
const timeRangeLabel = computed(() => {
  if (!appliedFrom.value && !appliedTo.value) {
    return '全部时间（未限制区间）'
  }
  return `${appliedFrom.value ? formatTime(appliedFrom.value) : '不限开始'} 至 ${
    appliedTo.value ? formatTime(appliedTo.value) : '不限结束'
  }`
})

function handleAuthError(error: unknown): boolean {
  if (error instanceof ApiError && error.status === 401) {
    clearSession()
    void router.replace({ name: 'login', query: { reason: 'expired' } })
    return true
  }
  return false
}

async function loadStats(): Promise<void> {
  if (!authState.token || !Number.isInteger(courseId.value) || courseId.value <= 0) {
    pageError.value = '课程编号无效'
    return
  }
  const current = ++statsSequence
  loadingStats.value = true
  try {
    const data = await getTeacherStatistics(authState.token, courseId.value, {
      from: appliedFrom.value ?? undefined,
      to: appliedTo.value ?? undefined
    })
    if (current !== statsSequence) {
      return
    }
    stats.value = data
  } catch (error) {
    if (current !== statsSequence) {
      return
    }
    if (!handleAuthError(error)) {
      pageError.value = statisticsErrorMessage(error)
    }
  } finally {
    if (current === statsSequence) {
      loadingStats.value = false
    }
  }
}

async function loadStudents(): Promise<void> {
  if (!authState.token || !Number.isInteger(courseId.value) || courseId.value <= 0) {
    return
  }
  const current = ++studentsSequence
  loadingStudents.value = true
  try {
    const data = await listTeacherCourseStudents(authState.token, courseId.value, {
      from: appliedFrom.value ?? undefined,
      to: appliedTo.value ?? undefined,
      keyword: appliedKeyword.value || undefined,
      page: page.value,
      size: size.value
    })
    if (current !== studentsSequence) {
      return
    }
    students.value = data
    page.value = data.page
    size.value = data.size
  } catch (error) {
    if (current !== studentsSequence) {
      return
    }
    if (!handleAuthError(error)) {
      actionError.value = statisticsErrorMessage(error, '学生名单加载失败，请重试')
    }
  } finally {
    if (current === studentsSequence) {
      loadingStudents.value = false
    }
  }
}

async function loadCourse(): Promise<void> {
  if (!authState.token || !Number.isInteger(courseId.value) || courseId.value <= 0) {
    return
  }
  try {
    course.value = await getTeacherCourse(authState.token, courseId.value)
  } catch (error) {
    if (!handleAuthError(error)) {
      pageError.value = statisticsErrorMessage(error, '课程信息加载失败，请重试')
    }
  }
}

async function loadAll(): Promise<void> {
  pageError.value = ''
  actionError.value = ''
  await loadCourse()
  await Promise.all([loadStats(), loadStudents()])
  if (route.hash) {
    void focusRouteTarget(route.hash, 'roster')
  }
}

function applyFilters(): void {
  actionError.value = ''
  exportError.value = ''
  exportNotice.value = ''
  exportConfirmOpen.value = false
  const range = validateAndConvertRange(fromLocal.value, toLocal.value)
  if (range.error) {
    actionError.value = range.error
    return
  }
  appliedFrom.value = range.from
  appliedTo.value = range.to
  appliedKeyword.value = keyword.value.trim()
  page.value = 0
  void Promise.all([loadStats(), loadStudents()])
}

function resetFilters(): void {
  fromLocal.value = ''
  toLocal.value = ''
  keyword.value = ''
  appliedFrom.value = null
  appliedTo.value = null
  appliedKeyword.value = ''
  page.value = 0
  actionError.value = ''
  exportError.value = ''
  exportNotice.value = ''
  exportConfirmOpen.value = false
  void Promise.all([loadStats(), loadStudents()])
}

function openExportConfirm(): void {
  if (!stats.value) {
    return
  }
  exportError.value = ''
  exportNotice.value = ''
  exportConfirmOpen.value = true
}

function cancelExport(): void {
  if (exporting.value) {
    return
  }
  exportConfirmOpen.value = false
  exportError.value = ''
}

async function confirmExport(): Promise<void> {
  if (exporting.value) {
    return
  }
  if (!authState.token) {
    exportConfirmOpen.value = false
    void router.replace({ name: 'login', query: { reason: 'expired' } })
    return
  }
  exporting.value = true
  exportError.value = ''
  exportNotice.value = ''
  try {
    const download = await downloadStatisticsCsv(authState.token, courseId.value, {
      from: appliedFrom.value ?? undefined,
      to: appliedTo.value ?? undefined,
      keyword: appliedKeyword.value || undefined
    })
    triggerFileDownload(download.blob, download.filename)
    exportNotice.value = download.rowCount > 0
      ? `已导出 ${download.rowCount} 行：${download.filename}`
      : `已导出：${download.filename}`
    exportConfirmOpen.value = false
  } catch (error) {
    if (handleAuthError(error)) {
      exportConfirmOpen.value = false
      exportError.value = '登录状态已失效，请重新登录后再导出'
      return
    }
    exportError.value = exportErrorMessage(error)
  } finally {
    exporting.value = false
  }
}

function searchRoster(): void {
  appliedKeyword.value = keyword.value.trim()
  page.value = 0
  actionError.value = ''
  void loadStudents()
}

function onPage(next: number): void {
  page.value = next
  void loadStudents()
}

function onSize(next: number): void {
  size.value = next
  page.value = 0
  void loadStudents()
}

function quizBestText(row: TeacherStudentRow, index: number): string {
  const quiz = row.quizzes[index]
  if (!quiz || quiz.bestScore === null) {
    return '暂无成绩'
  }
  return `${formatScoreValue(quiz.bestScore)} / ${formatScoreValue(quiz.maxScore)}（${formatPercent(quiz.bestPercent)}）`
}

function statusClass(status: string): string {
  return status.toLowerCase()
}

watch(
  () => route.hash,
  (hash) => {
    if (hash) {
      void focusRouteTarget(hash, 'roster')
    }
  }
)

watch(
  () => route.params.courseId,
  () => {
    fromLocal.value = ''
    toLocal.value = ''
    appliedFrom.value = null
    appliedTo.value = null
    keyword.value = ''
    appliedKeyword.value = ''
    page.value = 0
    exportConfirmOpen.value = false
    exportError.value = ''
    exportNotice.value = ''
    void loadAll()
  }
)

onMounted(() => {
  void loadAll()
})
</script>

<template>
  <section class="statistics-page" data-testid="statistics-page">
    <header class="page-head">
      <div>
        <RouterLink
          :to="{ name: 'teacher-course-edit', params: { courseId } }"
          class="back"
          data-testid="statistics-back-course"
        >← 返回课程编辑</RouterLink>
        <h2>课程学情统计</h2>
        <p v-if="course" class="head-meta">
          <strong>{{ course.courseName }}</strong>
          <span class="badge" :class="statusClass(course.status)">{{ courseStatusLabels[course.status] }}</span>
          <span>课程 #{{ course.id }}</span>
          <span>仅课程所有者可查看；不展示笔记正文</span>
        </p>
      </div>
      <div class="head-actions">
        <RouterLink
          :to="{ name: 'teacher-submissions', params: { courseId } }"
          class="link-button"
          data-testid="statistics-to-submissions"
        >查看提交记录</RouterLink>
        <button
          type="button"
          class="primary"
          :disabled="!stats || exporting || loadingStats || loadingStudents"
          data-testid="export-statistics-csv"
          @click="openExportConfirm"
        >导出 CSV</button>
        <button type="button" :disabled="loadingStats || loadingStudents" data-testid="refresh-statistics" @click="loadAll">
          {{ loadingStats || loadingStudents ? '刷新中…' : '刷新学情' }}
        </button>
      </div>
    </header>

    <AppErrorBanner
      v-if="pageError"
      :message="pageError"
      retry-label="重试加载"
      @retry="loadAll"
    />

    <div v-if="actionError" class="inline-error" role="alert" data-testid="statistics-action-error">
      <span>{{ actionError }}</span>
      <button type="button" @click="actionError = ''">关闭</button>
    </div>

    <p v-if="exportNotice" class="notice" role="status" data-testid="export-notice">{{ exportNotice }}</p>

    <section v-if="exportConfirmOpen" class="card export-confirm" data-testid="export-confirm">
      <div class="card-head">
        <h3>确认导出课程学情 CSV</h3>
        <span class="hint">导出行为将记录到管理员操作日志（EXPORT_CSV）</span>
      </div>
      <p class="export-scope" data-testid="export-scope">
        导出范围：<strong>{{ timeRangeLabel }}</strong>；学生筛选：<strong>{{ appliedKeyword || '全部学生' }}</strong>；单次最多 5000 行学生汇总。
      </p>
      <p class="hint">
        文件为 UTF-8（含 BOM）CSV，仅包含课程/学生标识、显示名、加入时间、完成度、覆盖与有效时长、笔记数量和测验最高分摘要；
        不包含笔记正文、密码或 token。未点击“应用筛选”的本地输入不会参与导出。
      </p>
      <div v-if="exportError" class="inline-error" role="alert" data-testid="export-error">
        <span>{{ exportError }}</span>
        <button type="button" @click="exportError = ''">关闭</button>
      </div>
      <div class="form-actions">
        <button
          type="button"
          class="primary"
          :disabled="exporting"
          data-testid="confirm-export-csv"
          @click="confirmExport"
        >{{ exporting ? '正在导出…' : '确认导出' }}</button>
        <button type="button" :disabled="exporting" data-testid="cancel-export-csv" @click="cancelExport">取消</button>
      </div>
    </section>

    <section class="card">
      <div class="filter-grid">
        <label class="field">
          <span>开始时间（本地时区，可留空）</span>
          <input v-model="fromLocal" type="datetime-local" step="60" data-testid="statistics-from" />
        </label>
        <label class="field">
          <span>结束时间（本地时区，可留空）</span>
          <input v-model="toLocal" type="datetime-local" step="60" data-testid="statistics-to" />
        </label>
        <label class="field">
          <span>学生关键词（用户名/显示名）</span>
          <input v-model="keyword" type="text" maxlength="100" placeholder="可选" data-testid="statistics-keyword" />
        </label>
        <div class="filter-actions">
          <button type="button" class="primary" :disabled="loadingStats || loadingStudents" data-testid="apply-statistics-filters" @click="applyFilters">
            应用筛选
          </button>
          <button type="button" :disabled="loadingStats || loadingStudents" data-testid="reset-statistics-filters" @click="resetFilters">
            重置
          </button>
        </div>
      </div>
      <p class="hint" data-testid="statistics-scope-note">
        当前时间范围：{{ timeRangeLabel }}（UTC 半开区间，界面按本地时区输入）。
        名单、个人完成度与完成度分布是<strong>当前快照</strong>；有效学习时长、测验提交与最高分、笔记新增数按该区间过滤。
        平均完成度按全体选课学生个人覆盖率求平均，达标率 = 覆盖 ≥90% 人数 / 选课人数；平均有效时长包含 0 时长学生；无任何提交时测验平均分显示“暂无”，不计为 0 分。
      </p>
    </section>

    <div v-if="loadingStats && !stats" class="card state" data-testid="statistics-loading">正在计算课程学情…</div>

    <template v-if="stats">
      <section class="primary-stats" data-testid="statistics-summary">
        <article class="stat-card primary">
          <span class="stat-label">选课人数</span>
          <strong class="stat-value" data-testid="stat-enrolled">{{ stats.enrolledCount }}</strong>
          <span class="stat-sub">当前选课快照</span>
        </article>
        <article class="stat-card primary">
          <span class="stat-label">平均完成度</span>
          <strong class="stat-value" data-testid="stat-avg-progress">{{ formatPercent(stats.averageProgressPercent) }}</strong>
          <span class="stat-sub">全体选课学生个人覆盖率均值</span>
        </article>
        <article class="stat-card primary">
          <span class="stat-label">人均有效时长</span>
          <strong class="stat-value" data-testid="stat-avg-active">
            {{ stats.averageActiveSeconds === null ? '暂无' : formatDurationSeconds(stats.averageActiveSeconds) }}
          </strong>
          <span class="stat-sub" data-testid="stat-total-active">总有效 {{ formatDurationSeconds(stats.totalActiveSeconds) }}</span>
        </article>
        <article class="stat-card primary">
          <span class="stat-label">练习平均得分率</span>
          <strong class="stat-value" data-testid="stat-quiz-avg">{{ formatPercent(stats.averageQuizPercent) }}</strong>
          <span class="stat-sub">已提交学生按卷面折算后平均；无提交为暂无</span>
        </article>
      </section>

      <section class="secondary-grid" data-testid="statistics-secondary">
        <article class="secondary-card">
          <span class="stat-label">达标率（≥90%）</span>
          <strong data-testid="stat-completed-rate">{{ formatPercent(stats.completedRatePercent) }}</strong>
          <small data-testid="stat-completed-count">达标 {{ stats.completedStudentCount }} 人</small>
        </article>
        <article class="secondary-card">
          <span class="stat-label">区间笔记新增</span>
          <strong data-testid="stat-note-count">{{ stats.noteCount }}</strong>
          <small>仅统计数量，不返回笔记正文</small>
        </article>
        <article class="secondary-card">
          <span class="stat-label">测验提交</span>
          <strong>{{ stats.quizSubmitterCount === null ? '暂无' : `${stats.quizSubmitterCount} 人` }}</strong>
          <small data-testid="stat-quiz-submitters">
            提交学生 {{ stats.quizSubmitterCount ?? 0 }} 人 · 提交 {{ stats.quizSubmissionCount }} 次
          </small>
        </article>
      </section>

      <div class="chart-grid">
        <section class="card chart-card">
          <div class="card-head">
            <h3>各章平均完成度</h3>
            <span class="hint">以 0–100% 为量尺，按章节顺序</span>
          </div>
          <p v-if="stats.chapters.length === 0" class="state" data-testid="chapter-bars-empty">
            该课程暂无章节，暂无法绘制章节完成度。
          </p>
          <div v-else class="bar-list" data-testid="chapter-bars">
            <StatisticsBar
              v-for="(chapter, index) in stats.chapters"
              :key="chapter.chapterId"
              :label="`第 ${index + 1} 章 ${chapter.title}`"
              :percent="chapter.averageProgressPercent"
              :value-text="formatPercent(chapter.averageProgressPercent)"
              :detail="`达标 ${chapter.completedStudentCount} 人 · 有效时长 ${formatDurationSeconds(chapter.activeSeconds)}`"
              :tone="chapter.averageProgressPercent !== null && chapter.averageProgressPercent >= 90 ? 'success' : 'accent'"
              :testid="`chapter-bar-${chapter.chapterId}`"
            />
          </div>
          <details class="table-details" :open="stats.chapters.length <= 3">
            <summary>章节明细表</summary>
            <p v-if="stats.chapters.length === 0" class="state">该课程暂无章节。</p>
            <div v-else class="table-wrap">
              <table class="data-table" data-testid="statistics-chapters">
                <thead>
                  <tr>
                    <th>章节</th>
                    <th>视频数</th>
                    <th>总时长</th>
                    <th>平均完成度</th>
                    <th>达标人数</th>
                    <th>有效时长</th>
                  </tr>
                </thead>
                <tbody>
                  <tr v-for="chapter in stats.chapters" :key="chapter.chapterId">
                    <td>{{ chapter.sortOrder + 1 }}. {{ chapter.title }}</td>
                    <td>{{ chapter.videoCount }}</td>
                    <td>{{ formatDurationSeconds(chapter.totalDurationSeconds) }}</td>
                    <td>{{ formatPercent(chapter.averageProgressPercent) }}</td>
                    <td>{{ chapter.completedStudentCount }}</td>
                    <td>{{ formatDurationSeconds(chapter.activeSeconds) }}</td>
                  </tr>
                </tbody>
              </table>
            </div>
          </details>
        </section>

        <section class="card chart-card">
          <div class="card-head">
            <h3>学生完成度分布</h3>
            <span class="hint">区间：[0,60%)、[60%,90%)、[90%,100%]</span>
          </div>
          <div class="bar-list distribution-bars" data-testid="distribution-bars">
            <StatisticsBar
              v-for="bucket in stats.distribution"
              :key="bucket.label"
              :label="bucket.label"
              :percent="bucket.percentOfStudents"
              :value-text="`${bucket.studentCount} 人 · ${formatPercent(bucket.percentOfStudents, '0%')}`"
              :tone="bucket.minPercent >= 90 ? 'success' : bucket.minPercent >= 60 ? 'accent' : 'muted'"
              :testid="`distribution-bar-${bucket.label}`"
            />
          </div>
          <details class="table-details" open>
            <summary>分布明细表</summary>
            <div class="table-wrap">
              <table class="data-table" data-testid="statistics-distribution">
                <thead>
                  <tr>
                    <th>完成度区间</th>
                    <th>学生人数</th>
                    <th>占选课学生比例</th>
                  </tr>
                </thead>
                <tbody>
                  <tr v-for="bucket in stats.distribution" :key="bucket.label">
                    <td>{{ bucket.label }}</td>
                    <td>{{ bucket.studentCount }}</td>
                    <td>{{ formatPercent(bucket.percentOfStudents, '0%') }}</td>
                  </tr>
                </tbody>
              </table>
            </div>
          </details>
        </section>
      </div>

      <section class="card">
        <div class="card-head">
          <h3>章节测验反馈</h3>
          <span class="hint">按每人每测验最高分统计；区间过滤提交与最高分；无提交显示暂无</span>
        </div>
        <p v-if="stats.quizzes.length === 0" class="state" data-testid="statistics-quizzes-empty">该课程暂无章节测验。</p>
        <table v-else class="data-table" data-testid="statistics-quizzes">
          <thead>
            <tr>
              <th>章节测验</th>
              <th>题数</th>
              <th>满分</th>
              <th>平均分</th>
              <th>平均得分率</th>
              <th>提交人数 / 选课人数</th>
              <th>提交次数</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="quiz in stats.quizzes" :key="quiz.quizId">
              <td>{{ quiz.chapterTitle || `章节 #${quiz.chapterId}` }} · quiz #{{ quiz.quizId }}</td>
              <td>{{ quiz.questionCount }}</td>
              <td>{{ formatScoreValue(quiz.maxScore) }}</td>
              <td data-testid="quiz-average-score">{{ formatScoreValue(quiz.averageScore, '暂无') }}</td>
              <td>{{ formatPercent(quiz.averagePercent) }}</td>
              <td>{{ quiz.submittedStudentCount }} / {{ quiz.enrolledCount }}</td>
              <td>{{ quiz.submissionCount }}</td>
            </tr>
          </tbody>
        </table>
      </section>

      <section class="card" id="roster" tabindex="-1" data-testid="statistics-roster-section">
        <div class="card-head">
          <h3>选课名单与个人详情</h3>
          <div class="roster-search">
            <input
              v-model="keyword"
              type="text"
              maxlength="100"
              placeholder="按用户名/显示名搜索"
              data-testid="roster-keyword"
              @keyup.enter="searchRoster"
            />
            <button type="button" :disabled="loadingStudents" data-testid="roster-search" @click="searchRoster">
              {{ loadingStudents ? '查询中…' : '搜索名单' }}
            </button>
          </div>
        </div>
        <p class="hint">翻页或搜索仅刷新名单，不改变上方汇总；笔记仅显示数量，不返回正文。</p>

        <p v-if="loadingStudents && rosterItems.length === 0" class="state">正在加载选课学生…</p>
        <p v-else-if="rosterItems.length === 0" class="state" data-testid="statistics-roster-empty">
          {{ stats.enrolledCount === 0 ? '暂无选课学生，无法计算平均完成度与平均时长。' : '没有符合关键词的选课学生。' }}
        </p>

        <div v-else class="table-wrap">
          <table class="data-table" data-testid="statistics-roster">
            <thead>
              <tr>
                <th>学生</th>
                <th>加入时间</th>
                <th>完成度</th>
                <th>有效时长</th>
                <th>笔记数</th>
                <th>测验最高分</th>
                <th>逐视频完成度</th>
              </tr>
            </thead>
            <tbody>
              <tr
                v-for="row in rosterItems"
                :key="row.studentId"
                :data-testid="`roster-row-${row.studentId}`"
              >
                <td>
                  <strong>{{ row.displayName || row.username || `学生 #${row.studentId}` }}</strong>
                  <div class="meta">{{ row.username }} · ID #{{ row.studentId }}</div>
                </td>
                <td>{{ formatTime(row.joinedAt) }}</td>
                <td>
                  <strong>{{ formatPercent(row.progressPercent, '0%') }}</strong>
                  <div>
                    <span class="badge" :class="row.completed ? 'ok' : 'warn'">
                      {{ row.completed ? '已达标' : '未达标' }}
                    </span>
                  </div>
                  <div class="meta">{{ formatDurationSeconds(row.coveredSeconds) }} / {{ formatDurationSeconds(row.totalDurationSeconds) }}</div>
                </td>
                <td>{{ formatDurationSeconds(row.activeSeconds) }}</td>
                <td>{{ row.noteCount }}</td>
                <td>
                  <div v-if="row.quizzes.length === 0" class="meta">本课暂无测验</div>
                  <div
                    v-for="(quiz, quizIndex) in row.quizzes"
                    :key="quiz.quizId"
                    class="quiz-line"
                    :data-testid="`roster-quiz-${row.studentId}-${quiz.quizId}`"
                  >
                    {{ quiz.chapterTitle || `quiz #${quiz.quizId}` }}：{{ quizBestText(row, quizIndex) }}
                    <span class="meta">（{{ quiz.submissionCount }} 次）</span>
                  </div>
                </td>
                <td>
                  <ul class="video-list">
                    <li v-for="video in row.videos" :key="video.videoId">
                      {{ video.title }}：{{ formatPercent(video.progressPercent, '0%') }}
                      <span class="meta">（{{ formatDurationSeconds(video.coveredSeconds) }} / {{ formatDurationSeconds(video.durationSeconds) }}，有效 {{ formatDurationSeconds(video.activeSeconds) }}）</span>
                    </li>
                  </ul>
                </td>
              </tr>
            </tbody>
          </table>
        </div>

        <AppPagination
          v-if="(students?.totalElements ?? 0) > 0"
          :page="page"
          :size="size"
          :total-elements="students?.totalElements ?? 0"
          :total-pages="students?.totalPages ?? 0"
          @update:page="onPage"
          @update:size="onSize"
        />
      </section>
    </template>
  </section>
</template>

<style scoped>
.statistics-page {
  display: flex;
  flex-direction: column;
  gap: 1rem;
}

#roster {
  scroll-margin-top: 88px;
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

.head-actions,
.filter-actions,
.roster-search {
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
.roster-search input {
  padding: 0.42rem 0.55rem;
  border: 1px solid var(--border-strong);
  border-radius: 6px;
  font: inherit;
  font-weight: 400;
  background: #fff;
}

.roster-search input {
  min-width: 220px;
}

.hint {
  margin: 0;
  color: var(--muted);
  font-size: 0.82rem;
  line-height: 1.5;
}

.meta {
  margin: 0;
  color: var(--muted);
  font-size: 0.78rem;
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

.summary-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(170px, 1fr));
  gap: 0.75rem;
}

.stat-card {
  background: #fff;
  border: 1px solid var(--border);
  border-radius: 10px;
  padding: 0.85rem 1rem;
  display: flex;
  flex-direction: column;
  gap: 0.25rem;
}

.stat-label {
  color: var(--muted);
  font-size: 0.8rem;
}

.stat-value {
  font-size: 1.3rem;
  color: var(--accent);
}

.stat-sub {
  color: var(--muted);
  font-size: 0.78rem;
}

.data-table {
  width: 100%;
  border-collapse: collapse;
  font-size: 0.85rem;
}

.data-table th,
.data-table td {
  padding: 0.5rem;
  border-bottom: 1px solid var(--border);
  text-align: left;
  vertical-align: top;
}

.data-table th {
  background: var(--info-soft);
  color: var(--muted);
  font-weight: 600;
}

.table-wrap {
  overflow-x: auto;
}

.state {
  margin: 0;
  padding: 0.5rem 0;
  color: var(--muted);
  font-size: 0.88rem;
}

.badge {
  display: inline-block;
  padding: 0.1rem 0.45rem;
  border-radius: 999px;
  font-size: 0.74rem;
  background: var(--border);
  color: var(--fg);
}

.badge.ok {
  background: var(--success-soft);
  color: var(--success);
}

.badge.warn {
  background: var(--warn-soft);
  color: #8a4f16;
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
.badge.offline {
  background: var(--danger-soft);
  color: var(--danger);
}

.quiz-line {
  font-size: 0.82rem;
}

.video-list {
  margin: 0;
  padding-left: 1rem;
  display: flex;
  flex-direction: column;
  gap: 0.25rem;
  font-size: 0.82rem;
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

.notice {
  padding: 0.65rem 0.85rem;
  border: 1px solid #b9dfd2;
  border-radius: 8px;
  background: var(--success-soft);
  color: var(--success);
  margin: 0 0 1rem;
}

.export-confirm {
  margin-bottom: 1rem;
}

.export-scope {
  margin: 0.35rem 0 0.5rem;
}

.primary-stats {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
}

.stat-card.primary {
  min-height: 126px;
  justify-content: space-between;
  padding: 18px 20px;
}

.stat-card.primary .stat-value {
  font-size: 1.55rem;
  line-height: 1.25;
}

.secondary-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
}

.secondary-card {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 12px 16px;
  background: var(--surface);
  border: 1px solid var(--border);
  border-radius: var(--radius);
}

.secondary-card strong {
  color: var(--accent-strong);
  font-size: 1.16rem;
  line-height: 1.3;
}

.secondary-card small {
  color: var(--muted);
  font-size: 0.76rem;
  line-height: 1.45;
}

.chart-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
  align-items: start;
}

.chart-card {
  min-height: 260px;
}

.bar-list {
  display: flex;
  flex-direction: column;
  gap: 15px;
  max-height: 430px;
  overflow-y: auto;
  padding-right: 3px;
}

.distribution-bars {
  gap: 22px;
  padding-top: 6px;
}

.table-details {
  margin-top: 8px;
  padding-top: 8px;
  border-top: 1px solid var(--border);
}

.table-details summary {
  cursor: pointer;
  color: var(--muted);
  font-size: 0.82rem;
  margin-bottom: 8px;
}

@media (max-width: 1080px) {
  .primary-stats {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 960px) {
  .chart-grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 640px) {
  .primary-stats,
  .secondary-grid {
    grid-template-columns: 1fr;
  }
}
</style>
