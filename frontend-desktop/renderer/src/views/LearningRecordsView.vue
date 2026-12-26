<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import { studentStatistics, type StudentCourseStat, type StudentOverview } from '../api'
import { formatQuizDateTime } from '../quiz'
import { desktopState } from '../store'
import { isSessionExpired, mapStudentError } from '../studentErrors'
import {
  courseStatusText,
  formatActiveDuration,
  formatPositionClock,
  formatStatPercent,
  formatStatScore
} from '../statistics'

const router = useRouter()

const overview = ref<StudentOverview | null>(null)
const loading = ref(false)
const loadError = ref('')

async function load(): Promise<void> {
  loading.value = true
  loadError.value = ''
  const response = await studentStatistics()
  loading.value = false
  if (!response.ok) {
    if (isSessionExpired(response.error)) {
      await router.replace({ name: 'login' })
      return
    }
    loadError.value = mapStudentError(response.error)
    return
  }
  overview.value = response.data
}

function quizResultText(quiz: StudentCourseStat['quizzes'][number]): string {
  if (quiz.bestScore === null) {
    return '暂无成绩'
  }
  return `最高分 ${formatStatScore(quiz.bestScore)} / ${formatStatScore(quiz.maxScore)}（${formatStatPercent(
    quiz.bestPercent
  )}）`
}

onMounted(() => {
  void load()
})
</script>

<template>
  <section class="records-page" data-testid="learning-records-page">
    <header class="page-header">
      <div>
        <h1>学习记录</h1>
        <p class="meta">
          显示当前账号累计有效学习时长、课程覆盖完成度、续播位置与练习反馈；完成度按覆盖秒数计算（≥90% 达标），与观看位置、有效时长和测验得分分开统计。
        </p>
      </div>
      <div class="head-actions">
        <button type="button" :disabled="loading" data-testid="refresh-records" @click="load">
          {{ loading ? '刷新中…' : '刷新记录' }}
        </button>
      </div>
    </header>

    <div v-if="loadError" class="banner error" role="alert" data-testid="records-error">
      {{ loadError }}
      <button type="button" data-testid="retry-records" @click="load">重试</button>
    </div>

    <p v-if="loading && !overview" class="card state" data-testid="records-loading">正在加载学习记录…</p>

    <template v-if="overview">
      <section class="summary-grid" data-testid="records-summary">
        <article class="card stat-card">
          <span class="stat-label">累计有效学习时长</span>
          <strong class="stat-value" data-testid="records-total-active">
            {{ formatActiveDuration(overview.totalActiveSeconds) }}
          </strong>
          <span class="stat-sub">仅统计已确认的播放事件，不含暂停/拖尾</span>
        </article>
        <article class="card stat-card">
          <span class="stat-label">已加入课程</span>
          <strong class="stat-value" data-testid="records-enrolled-count">
            {{ overview.enrolledCourseCount }}
          </strong>
          <span class="stat-sub">含已下架但保留学习数据的课程</span>
        </article>
        <article class="card stat-card">
          <span class="stat-label">已完成课程（≥90%）</span>
          <strong class="stat-value" data-testid="records-completed-count">
            {{ overview.completedCourseCount }}
          </strong>
          <span class="stat-sub">按课程覆盖比例，不以最高播放位置代替</span>
        </article>
        <article class="card stat-card">
          <span class="stat-label">累计观看覆盖</span>
          <strong class="stat-value" data-testid="records-total-covered">
            {{ formatActiveDuration(overview.totalCoveredSeconds) }} /
            {{ formatActiveDuration(overview.totalCourseDurationSeconds) }}
          </strong>
          <span class="stat-sub">去重后的有效观看区间覆盖</span>
        </article>
      </section>

      <p v-if="overview.courses.length === 0" class="card state" data-testid="records-empty">
        暂无学习记录。在课程中心加入课程并播放授权视频后，这里会显示有效学习时长、课程完成度、续播位置与练习反馈。
      </p>

      <section v-else class="course-list">
        <article
          v-for="course in overview.courses"
          :key="course.courseId"
          class="card course-card"
          :data-testid="`record-course-${course.courseId}`"
        >
          <header class="course-head">
            <div>
              <h2>{{ course.courseName }}</h2>
              <p class="meta">
                教师：{{ course.teacherName || '未命名教师' }} · 加入于 {{ formatQuizDateTime(course.joinedAt) }} ·
                {{ course.chapterCount }} 章 · {{ course.videoCount }} 个视频
              </p>
            </div>
            <span class="badge" :class="course.status.toLowerCase()">
              {{ courseStatusText(course.status) }}
            </span>
          </header>

          <p v-if="!course.available" class="banner warn" data-testid="record-unavailable">
            课程已下架或暂不可学习，已保存的学习记录保留；可查看统计但资源暂不可用。
          </p>

          <div class="progress-block">
            <div class="progress-head">
              <strong data-testid="record-course-progress">
                完成度 {{ formatStatPercent(course.progressPercent, '0%') }}
              </strong>
              <span class="badge" :class="course.completed ? 'ok' : 'todo'">
                {{ course.completed ? '已达标' : '未达标' }}
              </span>
            </div>
            <div class="progress-bar" aria-hidden="true">
              <span :style="{ width: `${Math.min(100, Math.max(0, course.progressPercent))}%` }"></span>
            </div>
            <p class="meta" data-testid="record-course-coverage">
              覆盖 {{ formatActiveDuration(course.coveredSeconds) }} / {{ formatActiveDuration(course.totalDurationSeconds) }}
              · 有效学习 {{ formatActiveDuration(course.activeSeconds) }} · 笔记 {{ course.noteCount }} 条
            </p>
          </div>

          <div class="resume-block" data-testid="record-course-resume">
            <template v-if="course.resume">
              <span>
                <strong>续播位置：</strong>{{ course.resume.videoTitle }}
                {{ formatPositionClock(course.resume.positionSeconds) }}
                <span class="meta">（记录于 {{ formatQuizDateTime(course.resume.updatedAt) }}）</span>
              </span>
              <RouterLink
                v-if="course.available"
                :to="{ name: 'learn', params: { courseId: course.courseId }, query: { videoId: String(course.resume.videoId) } }"
                data-testid="record-resume-link"
              >继续学习</RouterLink>
            </template>
            <span v-else class="meta">尚未播放该课程视频。</span>
          </div>

          <div class="quiz-block">
            <h3>练习反馈</h3>
            <p v-if="course.quizzes.length === 0" class="meta">本课程暂无章节测验。</p>
            <ul v-else class="quiz-list">
              <li
                v-for="quiz in course.quizzes"
                :key="quiz.quizId"
                :data-testid="`record-quiz-${quiz.quizId}`"
              >
                <div>
                  <strong>{{ quiz.chapterTitle || `章节 #${quiz.chapterId}` }}</strong>
                  <span class="meta"> · quiz #{{ quiz.quizId }}</span>
                  <div class="meta">
                    {{ quizResultText(quiz) }} · 已提交 {{ quiz.submissionCount }} 次
                    <template v-if="quiz.lastSubmittedAt">
                      · 最近 {{ formatQuizDateTime(quiz.lastSubmittedAt) }}
                    </template>
                  </div>
                </div>
                <RouterLink
                  :to="{ name: 'submissions', query: { courseId: String(course.courseId), quizId: String(quiz.quizId) } }"
                >查看答卷</RouterLink>
              </li>
            </ul>
          </div>
        </article>
      </section>
    </template>
  </section>
</template>

<style scoped>
.records-page {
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

.meta {
  margin: 0;
  color: var(--muted);
  font-size: 0.8rem;
}

.head-actions {
  display: flex;
  gap: 0.5rem;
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

.summary-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(180px, 1fr));
  gap: 0.75rem;
}

.stat-card {
  gap: 0.25rem;
}

.stat-label {
  color: var(--muted);
  font-size: 0.8rem;
}

.stat-value {
  font-size: 1.25rem;
  color: var(--accent);
}

.stat-sub {
  color: var(--muted);
  font-size: 0.75rem;
}

.state {
  margin: 0;
  color: var(--muted);
  font-size: 0.88rem;
}

.banner {
  padding: 0.55rem 0.75rem;
  border-radius: 6px;
  font-size: 0.84rem;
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

.banner.warn {
  background: var(--warn-soft);
  border: 1px solid #ecd2b3;
  color: #8a4f16;
}

.course-list {
  display: flex;
  flex-direction: column;
  gap: 0.85rem;
}

.course-head {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-start;
  justify-content: space-between;
  gap: 0.5rem;
}

.course-head h2 {
  margin: 0 0 0.15rem;
  font-size: 1.05rem;
}

.badge {
  display: inline-block;
  padding: 0.1rem 0.45rem;
  border-radius: 999px;
  font-size: 0.74rem;
  background: var(--border);
  color: var(--fg);
  white-space: nowrap;
}

.badge.published,
.badge.ok {
  background: var(--success-soft);
  color: var(--success);
}

.badge.offline,
.badge.rejected {
  background: var(--danger-soft);
  color: var(--danger);
}

.badge.draft,
.badge.pending_review,
.badge.todo {
  background: var(--warn-soft);
  color: #8a4f16;
}

.progress-block {
  display: flex;
  flex-direction: column;
  gap: 0.3rem;
}

.progress-head {
  display: flex;
  align-items: center;
  gap: 0.5rem;
}

.progress-bar {
  height: 8px;
  border-radius: 999px;
  background: var(--border);
  overflow: hidden;
}

.progress-bar span {
  display: block;
  height: 100%;
  background: var(--accent);
  border-radius: 999px;
}

.resume-block {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 0.5rem;
  padding: 0.55rem 0.65rem;
  border-radius: 8px;
  background: var(--info-soft);
  font-size: 0.85rem;
}

.resume-block a,
.quiz-list a {
  color: var(--accent);
  text-decoration: none;
  font-size: 0.84rem;
}

.quiz-block h3 {
  margin: 0 0 0.4rem;
  font-size: 0.92rem;
}

.quiz-list {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 0.45rem;
}

.quiz-list li {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 0.5rem;
  padding: 0.5rem 0.6rem;
  border: 1px solid var(--border);
  border-radius: 8px;
  font-size: 0.85rem;
}

button {
  padding: 0.38rem 0.7rem;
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
