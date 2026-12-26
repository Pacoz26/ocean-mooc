<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import QuizResultPanel from '../components/QuizResultPanel.vue'
import {
  studentQuiz,
  studentSubmissionByRequest,
  studentSubmitQuiz,
  type QuizAnswerInput,
  type QuizSubmissionResult,
  type StudentQuizQuestion,
  type StudentQuizView
} from '../api'
import {
  answersDigest,
  buildQuizAnswers,
  formatQuizDateTime,
  formatQuizScore,
  isQuizExpired,
  isQuizSessionExpired,
  isQuizUnconfirmed,
  mapQuizError,
  newQuizRequestId,
  serverNow,
  type QuizSelection
} from '../quiz'
import { desktopState } from '../store'

const route = useRoute()
const router = useRouter()

const courseId = computed(() => Number(route.params.courseId))
const quizId = computed(() => Number(route.params.quizId))
const profileId = computed(() => desktopState.profile?.id ?? 'anonymous')

const quiz = ref<StudentQuizView | null>(null)
const loading = ref(false)
const loadError = ref('')
const closed = ref(false)
const loadedAt = ref(0)
const clockTick = ref(0)

const selection = ref<QuizSelection>({})
const activeQuestionIndex = ref(0)
const submitting = ref(false)
const submitError = ref('')
const notice = ref('')
const confirmMissing = ref<number[] | null>(null)
const result = ref<QuizSubmissionResult | null>(null)
const requestId = ref<string | null>(null)
const requestIdDigest = ref<string | null>(null)

let clockTimer: number | undefined

const pendingKey = computed(
  () => `ocean-mooc:quiz-pending:${profileId.value}:${quizId.value}`
)

const expired = computed(() => {
  void clockTick.value
  if (!quiz.value) {
    return false
  }
  return isQuizExpired(quiz.value, serverNow(quiz.value, loadedAt.value))
})

const answeredCount = computed(() => {
  if (!quiz.value) {
    return 0
  }
  return quiz.value.questions.filter((question) => isAnswered(question)).length
})

const totalScore = computed(() =>
  (quiz.value?.questions ?? []).reduce((sum, question) => sum + Number(question.score || 0), 0)
)

const questionCount = computed(() => quiz.value?.questions.length ?? 0)
const currentIndex = computed(() => {
  if (questionCount.value === 0) {
    return 0
  }
  return Math.min(Math.max(activeQuestionIndex.value, 0), questionCount.value - 1)
})
const activeQuestion = computed<StudentQuizQuestion | null>(
  () => quiz.value?.questions[currentIndex.value] ?? null
)
const isFirstQuestion = computed(() => currentIndex.value <= 0)
const isLastQuestion = computed(
  () => questionCount.value === 0 || currentIndex.value >= questionCount.value - 1
)

function isAnswered(question: StudentQuizQuestion): boolean {
  const entry = selection.value[question.questionId]
  if (!entry) {
    return false
  }
  return question.type === 'SINGLE'
    ? typeof entry.selectedOptionId === 'string'
    : typeof entry.booleanAnswer === 'boolean'
}

function typeLabel(type: string): string {
  return type === 'SINGLE' ? '单选题' : '判断题'
}

function optionLetter(index: number): string {
  return String.fromCharCode(65 + index)
}

function questionProgressPercent(): string {
  if (questionCount.value === 0) {
    return '0%'
  }
  return `${Math.min(Math.max(((currentIndex.value + 1) / questionCount.value) * 100, 0), 100)}%`
}

function readPending(): { requestId: string; answers: QuizAnswerInput[] } | null {
  try {
    const raw = sessionStorage.getItem(pendingKey.value)
    if (!raw) {
      return null
    }
    const parsed = JSON.parse(raw) as {
      requestId?: unknown
      answers?: unknown
    }
    if (
      typeof parsed.requestId !== 'string' ||
      parsed.requestId.trim().length === 0 ||
      !Array.isArray(parsed.answers)
    ) {
      return null
    }
    return {
      requestId: parsed.requestId,
      answers: parsed.answers as QuizAnswerInput[]
    }
  } catch {
    return null
  }
}

function writePending(id: string, answers: QuizAnswerInput[]): void {
  try {
    sessionStorage.setItem(pendingKey.value, JSON.stringify({ requestId: id, answers }))
  } catch {
    // Session storage can be unavailable; in-memory requestId still prevents duplicate submits.
  }
}

function clearPending(): void {
  try {
    sessionStorage.removeItem(pendingKey.value)
  } catch {
    // ignore
  }
}

function restoreAnswers(answers: QuizAnswerInput[]): void {
  const restored: QuizSelection = {}
  for (const answer of answers) {
    if (typeof answer.selectedOptionId === 'string') {
      restored[answer.questionId] = { selectedOptionId: answer.selectedOptionId }
    } else if (typeof answer.booleanAnswer === 'boolean') {
      restored[answer.questionId] = { booleanAnswer: answer.booleanAnswer }
    }
  }
  selection.value = restored
}

function handleSessionExpired(): void {
  void router.replace({ name: 'login' })
}

async function replayPending(
  pending: { requestId: string; answers: QuizAnswerInput[] }
): Promise<'resolved' | 'not-found' | 'failed' | 'expired'> {
  const lookup = await studentSubmissionByRequest(pending.requestId)
  if (lookup.ok) {
    result.value = lookup.data
    notice.value = '已按请求标识查回此前交卷结果，未重复记分。'
    clearPending()
    return 'resolved'
  }
  if (isQuizSessionExpired(lookup.error)) {
    handleSessionExpired()
    return 'expired'
  }
  if (lookup.error.status === 404) {
    restoreAnswers(pending.answers)
    requestId.value = pending.requestId
    requestIdDigest.value = answersDigest(pending.answers)
    notice.value = '检测到上次未确认的交卷，已恢复原请求标识与答案；再次交卷将复用同一标识，不会重复记分。'
    return 'not-found'
  }
  restoreAnswers(pending.answers)
  requestId.value = pending.requestId
  requestIdDigest.value = answersDigest(pending.answers)
  notice.value = '上次交卷结果尚未确认，网络恢复后再交卷会先复用原请求标识查回结果。'
  return 'failed'
}

async function load(): Promise<void> {
  if (!Number.isInteger(quizId.value) || quizId.value <= 0) {
    loadError.value = '测验编号无效'
    return
  }
  loading.value = true
  loadError.value = ''
  closed.value = false
  submitError.value = ''
  notice.value = ''
  confirmMissing.value = null
  result.value = null
  try {
    const pending = readPending()
    const response = await studentQuiz(quizId.value)
    if (!response.ok) {
      if (isQuizSessionExpired(response.error)) {
        handleSessionExpired()
        return
      }
      if (response.error.status === 409 && response.error.code === 'QUIZ_STATE_CONFLICT') {
        if (pending) {
          const outcome = await replayPending(pending)
          if (outcome === 'resolved' || outcome === 'expired') {
            return
          }
        }
        closed.value = true
        loadError.value = mapQuizError(response.error)
        return
      }
      loadError.value = mapQuizError(response.error)
      return
    }
    quiz.value = response.data
    loadedAt.value = Date.now()
    selection.value = {}
    activeQuestionIndex.value = 0
    requestId.value = null
    requestIdDigest.value = null
    if (pending) {
      await replayPending(pending)
    }
  } finally {
    loading.value = false
  }
}

function selectSingle(questionId: number, optionId: string): void {
  if (submitting.value || result.value) {
    return
  }
  selection.value = { ...selection.value, [questionId]: { selectedOptionId: optionId } }
  submitError.value = ''
  confirmMissing.value = null
}

function selectBoolean(questionId: number, value: boolean): void {
  if (submitting.value || result.value) {
    return
  }
  selection.value = { ...selection.value, [questionId]: { booleanAnswer: value } }
  submitError.value = ''
  confirmMissing.value = null
}

function selectQuestion(index: number): void {
  if (!quiz.value || index < 0 || index >= quiz.value.questions.length) {
    return
  }
  activeQuestionIndex.value = index
}

function goPreviousQuestion(): void {
  if (isFirstQuestion.value) {
    return
  }
  activeQuestionIndex.value = currentIndex.value - 1
}

function goNextQuestion(): void {
  if (isLastQuestion.value) {
    return
  }
  activeQuestionIndex.value = currentIndex.value + 1
}

function onSubmitClick(): void {
  if (!quiz.value || submitting.value || result.value) {
    return
  }
  submitError.value = ''
  if (quiz.value.questions.length === 0) {
    submitError.value = '当前测验暂无题目，无法交卷。'
    return
  }
  const built = buildQuizAnswers(quiz.value, selection.value)
  if (built.invalid.length > 0) {
    submitError.value = built.invalid.join('；')
    return
  }
  if (built.missing.length > 0) {
    confirmMissing.value = built.missing.map(
      (question) => quiz.value!.questions.findIndex((item) => item.questionId === question.questionId) + 1
    )
    return
  }
  confirmMissing.value = null
  void doSubmit()
}

function cancelMissingSubmit(): void {
  confirmMissing.value = null
}

async function doSubmit(): Promise<void> {
  if (!quiz.value || submitting.value) {
    return
  }
  confirmMissing.value = null
  const built = buildQuizAnswers(quiz.value, selection.value)
  if (built.invalid.length > 0) {
    submitError.value = built.invalid.join('；')
    return
  }
  const digest = answersDigest(built.answers)
  if (!requestId.value || requestIdDigest.value !== digest) {
    requestId.value = newQuizRequestId()
    requestIdDigest.value = digest
  }
  const currentRequestId = requestId.value as string
  const answers = built.answers
  writePending(currentRequestId, answers)
  submitting.value = true
  submitError.value = ''
  notice.value = ''
  try {
    let response = await studentSubmitQuiz(quizId.value, { requestId: currentRequestId, answers })
    if (!response.ok && isQuizUnconfirmed(response.error)) {
      const lookup = await studentSubmissionByRequest(currentRequestId)
      if (lookup.ok) {
        response = lookup
        notice.value = '交卷响应曾超时或断网，已按请求标识查回原结果，未重复记分。'
      } else if (isQuizSessionExpired(lookup.error)) {
        handleSessionExpired()
        return
      } else if (lookup.error.status === 404) {
        submitError.value =
          '网络异常，交卷结果尚未确认；请保持答案不变后再次点击“交卷”，将复用同一请求标识重试，不会重复记分。'
        return
      } else {
        submitError.value = `${mapQuizError(response.error)} 查回交卷结果失败，请稍后重试。`
        return
      }
    }
    if (response.ok) {
      result.value = response.data
      clearPending()
      requestId.value = null
      requestIdDigest.value = null
      return
    }
    if (isQuizSessionExpired(response.error)) {
      handleSessionExpired()
      return
    }
    if (response.error.status === 409 && response.error.code === 'REQUEST_CONFLICT') {
      requestId.value = null
      requestIdDigest.value = null
      clearPending()
      submitError.value =
        '本次请求标识已用于不同答案，已重置请求标识；请核对答案后重新交卷（不会覆盖已提交答卷）。'
      return
    }
    if (response.error.status === 409 && response.error.code === 'QUIZ_STATE_CONFLICT') {
      clearPending()
      submitError.value = `${mapQuizError(response.error)}；你的作答仍保留在页面上，可查看练习记录。`
      return
    }
    clearPending()
    submitError.value = mapQuizError(response.error)
  } finally {
    submitting.value = false
  }
}

function retryAgain(): void {
  result.value = null
  selection.value = {}
  activeQuestionIndex.value = 0
  notice.value = ''
  submitError.value = ''
  confirmMissing.value = null
  requestId.value = null
  requestIdDigest.value = null
  closed.value = false
  void load()
}

watch(
  () => [route.params.courseId, route.params.quizId],
  () => {
    void load()
  }
)

onMounted(() => {
  clockTimer = window.setInterval(() => {
    clockTick.value += 1
  }, 1000)
  void load()
})

onUnmounted(() => {
  if (clockTimer !== undefined) {
    window.clearInterval(clockTimer)
  }
})
</script>

<template>
  <section class="quiz-page" data-testid="quiz-page">
    <header class="page-header">
      <div>
        <RouterLink :to="{ name: 'learn', params: { courseId } }" data-testid="quiz-back-learn">
          ← 返回课程学习
        </RouterLink>
        <h1>{{ quiz?.courseName || '章节测验' }}</h1>
        <p v-if="quiz" class="meta">
          {{ quiz.chapterTitle || `章节 #${quiz.chapterId}` }} · quiz #{{ quiz.quizId }} · 题数
          {{ quiz.questions.length }} · 卷面 {{ formatQuizScore(totalScore) }} 分
        </p>
      </div>
      <div class="head-actions">
        <button type="button" :disabled="loading" data-testid="refresh-quiz" @click="load">
          {{ loading ? '刷新中…' : '刷新测验' }}
        </button>
        <RouterLink
          :to="{ name: 'submissions', query: { courseId: String(courseId), quizId: String(quizId) } }"
          data-testid="quiz-history-link"
        >练习记录</RouterLink>
      </div>
    </header>

    <div v-if="notice" class="banner info" role="status" data-testid="quiz-notice">{{ notice }}</div>

    <div v-if="loading && !quiz" class="card state" data-testid="quiz-loading">正在加载测验…</div>

    <div v-if="loadError" class="card closed-card" data-testid="quiz-error">
      <h2>{{ closed ? '测验暂不可作答' : '测验加载失败' }}</h2>
      <p role="alert" data-testid="quiz-error-text">{{ loadError }}</p>
      <div class="row-actions">
        <button type="button" data-testid="retry-quiz" @click="load">重新加载</button>
        <RouterLink
          :to="{ name: 'submissions', query: { courseId: String(courseId), quizId: String(quizId) } }"
          data-testid="closed-history-link"
        >查看我的练习记录</RouterLink>
        <RouterLink :to="{ name: 'learn', params: { courseId } }">返回课程学习</RouterLink>
      </div>
    </div>

    <template v-if="result">
      <div class="card">
        <QuizResultPanel :result="result" />
        <div class="result-actions">
          <button type="button" class="primary" data-testid="retry-quiz" @click="retryAgain">
            再练一次
          </button>
          <RouterLink
            :to="{ name: 'submissions', query: { courseId: String(courseId), quizId: String(quizId) } }"
            data-testid="result-history-link"
          >查看我的练习记录</RouterLink>
          <RouterLink :to="{ name: 'learn', params: { courseId } }">返回课程学习</RouterLink>
        </div>
      </div>
    </template>

    <template v-else-if="quiz && !closed">
      <div v-if="expired" class="banner warn" role="alert" data-testid="quiz-expired-hint">
        已超过本次测验截止时间（{{ formatQuizDateTime(quiz.closeAt) }}）。继续交卷将由服务端拒绝；已作答内容仍保留，可查看练习记录。
      </div>

      <div v-if="confirmMissing" class="confirm-panel" role="alertdialog" data-testid="quiz-missing-confirm">
        <div>
          <strong>还有 {{ confirmMissing.length }} 题未作答（第 {{ confirmMissing.join('、') }} 题）。</strong>
          <p>确认交卷？未作答题目按 0 分计，提交后不能修改答案；仍可再次练习并产生新的提交记录。</p>
        </div>
        <div class="confirm-actions">
          <button
            type="button"
            class="primary"
            :disabled="submitting"
            data-testid="confirm-submit-quiz"
            @click="doSubmit"
          >确认交卷</button>
          <button type="button" :disabled="submitting" data-testid="cancel-missing-submit" @click="cancelMissingSubmit">
            返回作答
          </button>
        </div>
      </div>

      <div v-if="submitError" class="banner error" role="alert" data-testid="quiz-submit-error">
        {{ submitError }}
      </div>

      <div v-if="quiz.questions.length === 0" class="card state" data-testid="quiz-empty">
        <strong>本测验暂无题目</strong>
        <p>当前没有可作答的题目，无法交卷；请联系教师检查章节测验配置。</p>
      </div>

      <template v-else>
        <div class="quiz-layout">
          <div class="question-column">
            <article
              v-if="activeQuestion"
              :id="`quiz-q-${activeQuestion.questionId}`"
              class="card question-card"
              :data-testid="`quiz-question-${currentIndex}`"
              :aria-label="`第 ${currentIndex + 1} 题，共 ${questionCount} 题`"
            >
              <header class="question-head">
                <div class="question-title">
                  <span class="question-counter" aria-live="polite">
                    第 {{ currentIndex + 1 }} 题 / 共 {{ questionCount }} 题
                  </span>
                  <span class="badge type-badge">
                    {{ typeLabel(activeQuestion.type) }} · {{ formatQuizScore(activeQuestion.score) }} 分
                  </span>
                </div>
                <span class="badge" :class="isAnswered(activeQuestion) ? 'done' : 'todo'">
                  {{ isAnswered(activeQuestion) ? '已作答' : '未作答' }}
                </span>
              </header>

              <div
                class="question-progress"
                role="progressbar"
                aria-label="题目进度"
                aria-valuemin="0"
                aria-valuemax="100"
                :aria-valuenow="Math.round(((currentIndex + 1) / questionCount) * 100)"
              >
                <span :style="{ width: questionProgressPercent() }"></span>
              </div>

              <p class="stem">{{ activeQuestion.stem }}</p>

              <div
                v-if="activeQuestion.type === 'SINGLE'"
                class="options"
                role="radiogroup"
                :aria-label="`第 ${currentIndex + 1} 题选项`"
              >
                <label
                  v-for="(option, oIndex) in activeQuestion.options"
                  :key="option.optionId"
                  class="option-row"
                  :class="{
                    selected: selection[activeQuestion.questionId]?.selectedOptionId === option.optionId
                  }"
                >
                  <input
                    type="radio"
                    :name="`quiz-q-${activeQuestion.questionId}`"
                    :checked="selection[activeQuestion.questionId]?.selectedOptionId === option.optionId"
                    :disabled="submitting"
                    :data-testid="`quiz-option-${currentIndex}-${oIndex}`"
                    @change="selectSingle(activeQuestion.questionId, option.optionId)"
                  />
                  <span class="option-id" aria-hidden="true">{{ optionLetter(oIndex) }}</span>
                  <span>{{ option.text }}</span>
                </label>
              </div>

              <div
                v-else
                class="options"
                role="radiogroup"
                :aria-label="`第 ${currentIndex + 1} 题判断`"
              >
                <label
                  class="option-row"
                  :class="{ selected: selection[activeQuestion.questionId]?.booleanAnswer === true }"
                >
                  <input
                    type="radio"
                    :name="`quiz-q-${activeQuestion.questionId}`"
                    :checked="selection[activeQuestion.questionId]?.booleanAnswer === true"
                    :disabled="submitting"
                    :data-testid="`quiz-tf-true-${currentIndex}`"
                    @change="selectBoolean(activeQuestion.questionId, true)"
                  />
                  <span>正确</span>
                </label>
                <label
                  class="option-row"
                  :class="{ selected: selection[activeQuestion.questionId]?.booleanAnswer === false }"
                >
                  <input
                    type="radio"
                    :name="`quiz-q-${activeQuestion.questionId}`"
                    :checked="selection[activeQuestion.questionId]?.booleanAnswer === false"
                    :disabled="submitting"
                    :data-testid="`quiz-tf-false-${currentIndex}`"
                    @change="selectBoolean(activeQuestion.questionId, false)"
                  />
                  <span>错误</span>
                </label>
              </div>

              <footer class="question-actions">
                <button
                  type="button"
                  data-testid="quiz-prev"
                  :disabled="isFirstQuestion || submitting"
                  @click="goPreviousQuestion"
                >上一题</button>
                <span class="question-actions-hint">
                  {{ isLastQuestion ? '已是最后一题' : '作答不丢失，可随时切题' }}
                </span>
                <button
                  type="button"
                  data-testid="quiz-next"
                  :disabled="isLastQuestion || submitting"
                  @click="goNextQuestion"
                >下一题</button>
                <button
                  type="button"
                  class="primary"
                  data-testid="submit-quiz"
                  :disabled="submitting"
                  @click="onSubmitClick"
                >{{ submitting ? '交卷中…' : '交卷' }}</button>
              </footer>
            </article>
          </div>

          <aside class="card answer-sheet" data-testid="answer-sheet">
            <h2>答题进度</h2>
            <p class="progress-text" data-testid="answered-count">
              已作答 {{ answeredCount }} / {{ questionCount }} 题
            </p>
            <div class="sheet-grid">
              <button
                v-for="(question, index) in quiz.questions"
                :key="question.questionId"
                type="button"
                class="sheet-item"
                :class="{
                  current: currentIndex === index,
                  answered: isAnswered(question),
                  unanswered: !isAnswered(question)
                }"
                :aria-current="currentIndex === index ? 'true' : undefined"
                :data-testid="`sheet-question-${index}`"
                @click="selectQuestion(index)"
              >
                {{ index + 1 }}
                <small>
                  {{ currentIndex === index ? '当前' : isAnswered(question) ? '已答' : '未答' }}
                </small>
              </button>
            </div>
            <div class="sheet-legend" aria-label="答题卡图例">
              <span><i class="dot current"></i>当前</span>
              <span><i class="dot answered"></i>已答</span>
              <span><i class="dot unanswered"></i>未答</span>
            </div>
            <div class="feedback-note">
              <strong>提交后反馈</strong>
              <span>整卷提交后显示得分、正确答案与解析；作答中不提前显示答案。</span>
            </div>
            <p class="meta">
              开放时间：{{ formatQuizDateTime(quiz.openAt) }} 至 {{ formatQuizDateTime(quiz.closeAt) }}
              （以服务器时间为准，界面按本地时区显示）
            </p>
            <p class="meta">
              服务端时间：{{ formatQuizDateTime(quiz.serverTime) }} · 提交后由后端判分并保存快照
            </p>
            <p class="meta">已答错或未答均按后端规则计分；提交后可在练习记录查看逐题解析。</p>
          </aside>
        </div>
      </template>
    </template>
  </section>
</template>

<style scoped>
.quiz-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.page-header {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-start;
  justify-content: space-between;
  gap: 0.75rem;
}

.page-header h1 {
  margin: 0.2rem 0;
  font-size: 1.55rem;
  line-height: 1.3;
}

.page-header a {
  color: var(--accent-strong);
  text-decoration: none;
  font-size: 0.86rem;
}

.head-actions,
.row-actions,
.result-actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 0.5rem;
}

.meta {
  margin: 0;
  color: var(--muted);
  font-size: 0.8rem;
  line-height: 1.55;
}

.card {
  background: var(--surface);
  border: 1px solid var(--border);
  border-radius: var(--radius);
  box-shadow: var(--shadow);
  padding: 16px;
  display: flex;
  flex-direction: column;
  gap: 12px;
  min-width: 0;
}

.state {
  color: var(--muted);
}

.state strong {
  color: var(--fg);
}

.state p {
  margin: 0;
}

.closed-card h2 {
  margin: 0;
  font-size: 1.05rem;
}

.banner {
  padding: 0.55rem 0.75rem;
  border-radius: var(--radius-sm);
  font-size: 0.86rem;
}

.banner.info {
  background: var(--success-soft);
  color: var(--success);
}

.banner.warn {
  background: var(--warn-soft);
  border: 1px solid #ecd2b3;
  color: #8a4f16;
}

.banner.error {
  background: var(--danger-soft);
  border: 1px solid #efc8c2;
  color: #8d1c14;
}

.quiz-layout {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 280px;
  gap: 16px;
  align-items: start;
}

@media (max-width: 960px) {
  .quiz-layout {
    grid-template-columns: 1fr;
  }
}

.question-column {
  display: flex;
  flex-direction: column;
  gap: 12px;
  min-width: 0;
}

.question-card {
  gap: 16px;
}

.question-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.6rem;
  flex-wrap: wrap;
}

.question-title {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.question-counter {
  font-size: 1.08rem;
  font-weight: 700;
  color: #1d3547;
}

.badge {
  padding: 0.16rem 0.55rem;
  border-radius: 999px;
  font-size: 0.74rem;
  white-space: nowrap;
}

.type-badge {
  background: var(--accent-soft);
  color: var(--accent-strong);
  font-weight: 600;
}

.badge.done {
  background: var(--success-soft);
  color: var(--success);
}

.badge.todo {
  background: #edf2f5;
  color: #526777;
}

.question-progress {
  height: 6px;
  background: #e6edf0;
  border-radius: 999px;
  overflow: hidden;
}

.question-progress span {
  display: block;
  height: 100%;
  background: var(--accent);
  border-radius: inherit;
  transition: width 0.18s ease;
}

.stem {
  margin: 4px 0 0;
  font-size: 1.08rem;
  font-weight: 600;
  line-height: 1.65;
  overflow-wrap: anywhere;
}

.options {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.option-row {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  min-height: 46px;
  padding: 11px 13px;
  border: 1px solid var(--border);
  border-radius: 8px;
  cursor: pointer;
  font-size: 0.92rem;
  background: #fff;
  transition: border-color 0.15s ease, background 0.15s ease;
}

.option-row:hover {
  border-color: #a8c6cc;
  background: #f8fbfc;
}

.option-row.selected {
  border-color: var(--accent);
  background: var(--accent-soft);
}

.option-row input {
  margin: 0.25rem 0 0;
  accent-color: var(--accent);
  flex-shrink: 0;
}

.option-id {
  min-width: 24px;
  height: 24px;
  display: inline-grid;
  place-items: center;
  font-size: 0.78rem;
  font-weight: 700;
  color: #345163;
  background: #edf3f5;
  border-radius: 5px;
  flex-shrink: 0;
}

.option-row.selected .option-id {
  background: #cde5e7;
  color: var(--accent-strong);
}

.question-actions {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 10px;
  flex-wrap: wrap;
  padding-top: 14px;
  border-top: 1px solid #e8eef1;
}

.question-actions-hint {
  margin-right: auto;
  color: var(--muted);
  font-size: 0.8rem;
}

.answer-sheet {
  position: sticky;
  top: 88px;
}

.answer-sheet h2 {
  margin: 0;
  font-size: 1.02rem;
}

.progress-text {
  margin: 0;
  font-weight: 700;
  font-size: 0.9rem;
  color: #35536a;
}

.sheet-grid {
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
  gap: 7px;
}

.sheet-item {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 1px;
  min-height: 44px;
  padding: 0.3rem 0.15rem;
  border: 1px solid var(--border);
  border-radius: 7px;
  background: #fff;
  cursor: pointer;
  font-size: 0.86rem;
  font-weight: 600;
}

.sheet-item small {
  font-size: 0.62rem;
  font-weight: 400;
  color: var(--muted);
}

.sheet-item.answered {
  border-color: #9dcfc6;
  background: var(--success-soft);
  color: var(--success);
}

.sheet-item.current {
  border-color: var(--accent);
  background: var(--accent);
  color: #fff;
  box-shadow: 0 0 0 2px #d5eaec;
}

.sheet-item.current small {
  color: #e5f5f6;
}

.sheet-item.unanswered:not(.current) {
  background: #f7f9fa;
  color: #5b6d7b;
}

.sheet-legend {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
  font-size: 0.72rem;
  color: var(--muted);
}

.sheet-legend span {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.dot {
  display: inline-block;
  width: 8px;
  height: 8px;
  border-radius: 50%;
}

.dot.current {
  background: var(--accent);
}

.dot.answered {
  background: #6eb5a1;
}

.dot.unanswered {
  background: #cdd7dc;
}

.feedback-note {
  display: flex;
  flex-direction: column;
  gap: 3px;
  padding-top: 10px;
  border-top: 1px solid #e8eef1;
  font-size: 0.8rem;
  color: var(--muted);
}

.feedback-note strong {
  color: #31495b;
}

.submit-button {
  width: 100%;
  padding: 0.55rem 0.75rem;
}

.confirm-panel {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 0.75rem;
  padding: 0.8rem 0.9rem;
  border: 1px solid #efc8c2;
  border-radius: var(--radius-sm);
  background: var(--danger-soft);
  color: #7f1d1d;
  font-size: 0.86rem;
}

.confirm-panel p {
  margin: 0.25rem 0 0;
}

.confirm-actions {
  display: flex;
  gap: 0.5rem;
  flex-wrap: wrap;
}

.result-actions {
  padding-top: 0.5rem;
  border-top: 1px solid #e8eef1;
}

button {
  min-height: 36px;
  padding: 0.4rem 0.8rem;
  border: 1px solid var(--border-strong);
  border-radius: var(--radius-sm);
  background: #fff;
  cursor: pointer;
  font: inherit;
  font-size: 0.84rem;
}

button:hover:not(:disabled) {
  border-color: #9cb8c2;
  background: #f6fafb;
}

button.primary {
  background: var(--accent);
  border-color: var(--accent);
  color: #fff;
  font-weight: 600;
}

button.primary:hover:not(:disabled) {
  background: var(--accent-strong);
}

button:disabled {
  opacity: 0.48;
}

@media (max-width: 640px) {
  .page-header h1 {
    font-size: 1.3rem;
  }

  .card {
    padding: 13px;
  }

  .answer-sheet {
    position: static;
  }

  .sheet-grid {
    grid-template-columns: repeat(6, minmax(0, 1fr));
  }

  .question-actions-hint {
    display: none;
  }

  .question-actions button {
    flex: 1 1 auto;
  }
}
</style>
