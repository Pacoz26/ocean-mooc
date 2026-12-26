<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import AppErrorBanner from '../components/AppErrorBanner.vue'
import AppFormField from '../components/AppFormField.vue'
import { ApiError } from '../api/http'
import { getTeacherCourse, type CourseDetail } from '../api/course'
import { getTeacherQuiz, saveTeacherQuiz, type TeacherQuizView } from '../api/quiz'
import { authState, clearSession } from '../stores/auth'
import {
  addQuestionOption,
  buildQuizForm,
  createQuestionDraft,
  quizErrorMessage,
  removeQuestionOption,
  switchQuestionType,
  validateQuizForm,
  type QuizFieldError,
  type QuizFormState,
  type QuizQuestionDraft
} from '../utils/quiz'
import { courseStatusLabels, formatTime } from '../utils/course'

const route = useRoute()
const router = useRouter()

const courseId = computed(() => Number(route.params.courseId))
const chapterId = computed(() => Number(route.params.chapterId))
const token = computed(() => authState.token)

const course = ref<CourseDetail | null>(null)
const quiz = ref<TeacherQuizView | null>(null)
const form = ref<QuizFormState>({ openAt: '', closeAt: '', questions: [] })
const baseline = ref('')
const loading = ref(false)
const busy = ref(false)
const pageError = ref('')
const actionError = ref('')
const notice = ref('')
const errors = ref<QuizFieldError[]>([])
const showPreview = ref(false)

const chapter = computed(
  () => course.value?.chapters.find((item) => item.id === chapterId.value) ?? null
)
const editable = computed(
  () => course.value?.status === 'DRAFT' && !course.value?.everPublished
)
const dirty = computed(
  () => !!course.value && serializeForm(form.value) !== baseline.value
)
const readonlyReason = computed(() => {
  if (!course.value || editable.value) {
    return ''
  }
  if (course.value.everPublished) {
    return '该课程首次发布后测验配置已冻结，只能查看，不能修改题目、答案、分值或开放期；如需调整，需管理员下架后修订仍不解除测验冻结（需新建课程重新配置）。'
  }
  if (course.value.status === 'PENDING_REVIEW') {
    return '当前课程为“待审核”，测验配置只读；等待管理员通过或驳回后回到草稿再编辑。'
  }
  return `当前课程状态为“${courseStatusLabels[course.value.status]}”，测验配置只读；仅从未发布的草稿可编辑测验。`
})

function serializeForm(value: QuizFormState): string {
  return JSON.stringify({
    openAt: value.openAt,
    closeAt: value.closeAt,
    questions: value.questions.map((question) => ({
      type: question.type,
      stem: question.stem,
      explanation: question.explanation,
      score: question.score,
      options: question.options.map((option) => ({ ...option })),
      correctOptionId: question.correctOptionId,
      correctBoolean: question.correctBoolean
    }))
  })
}

function handleAuthError(error: unknown): boolean {
  if (error instanceof ApiError && error.status === 401) {
    clearSession()
    void router.replace({ name: 'login', query: { reason: 'expired' } })
    return true
  }
  return false
}

async function load(): Promise<void> {
  if (!token.value || !Number.isInteger(courseId.value) || !Number.isInteger(chapterId.value)) {
    pageError.value = '课程或章节编号无效'
    return
  }
  loading.value = true
  pageError.value = ''
  try {
    const [detail, quizView] = await Promise.all([
      getTeacherCourse(token.value, courseId.value),
      getTeacherQuiz(token.value, courseId.value, chapterId.value)
    ])
    course.value = detail
    quiz.value = quizView
    form.value = buildQuizForm(quizView)
    baseline.value = serializeForm(form.value)
    errors.value = []
    actionError.value = ''
    notice.value = ''
  } catch (error) {
    if (!handleAuthError(error)) {
      pageError.value = quizErrorMessage(error, '测验配置加载失败，请重试')
    }
  } finally {
    loading.value = false
  }
}

function onTypeChange(question: QuizQuestionDraft): void {
  switchQuestionType(question, question.type)
}

function addQuestion(type: QuizQuestionDraft['type']): void {
  form.value.questions.push(createQuestionDraft(type))
  errors.value = []
}

function removeQuestion(index: number): void {
  form.value.questions.splice(index, 1)
  errors.value = []
}

function moveQuestion(index: number, delta: -1 | 1): void {
  const target = index + delta
  if (target < 0 || target >= form.value.questions.length) {
    return
  }
  const [item] = form.value.questions.splice(index, 1)
  form.value.questions.splice(target, 0, item)
}

function discard(): void {
  form.value = buildQuizForm(quiz.value)
  errors.value = []
  actionError.value = ''
  notice.value = ''
}

async function save(): Promise<void> {
  if (!token.value || !editable.value || busy.value) {
    return
  }
  const result = validateQuizForm(form.value)
  errors.value = result.errors
  notice.value = ''
  if (!result.payload) {
    actionError.value = '测验配置校验未通过，请先修正下列问题。'
    return
  }
  busy.value = true
  actionError.value = ''
  try {
    const saved = await saveTeacherQuiz(token.value, courseId.value, chapterId.value, result.payload)
    quiz.value = saved
    form.value = buildQuizForm(saved)
    baseline.value = serializeForm(form.value)
    errors.value = []
    notice.value = `测验配置已保存（${saved.questions.length} 题）。首次发布前可继续修改；发布后配置冻结。`
  } catch (error) {
    if (!handleAuthError(error)) {
      actionError.value = quizErrorMessage(error, '测验配置保存失败，请重试')
    }
  } finally {
    busy.value = false
  }
}

function errorFor(path: string): string {
  return errors.value.find((item) => item.path === path)?.message ?? ''
}

function typeLabel(type: QuizQuestionDraft['type']): string {
  return type === 'SINGLE' ? '单选题' : '判断题'
}

watch(
  () => [route.params.courseId, route.params.chapterId],
  () => {
    void load()
  }
)

onMounted(() => {
  void load()
})
</script>

<template>
  <section class="quiz-edit">
    <header class="page-head">
      <div>
        <RouterLink
          :to="{ name: 'teacher-course-edit', params: { courseId } }"
          class="back"
          data-testid="quiz-back-course"
        >
          ← 返回课程编辑
        </RouterLink>
        <h2>章节测验配置</h2>
        <p v-if="course" class="head-meta">
          <strong>{{ course.courseName }}</strong>
          <span>· 章节：{{ chapter?.title ?? `#${chapterId}` }}</span>
          <span class="badge" :class="course.status.toLowerCase()">
            {{ courseStatusLabels[course.status] }}
          </span>
          <span>版本 v{{ course.version }}</span>
          <span v-if="course.everPublished" class="badge frozen">曾发布·测验冻结</span>
        </p>
      </div>
      <div class="head-actions">
        <RouterLink
          :to="{ name: 'teacher-submissions', params: { courseId }, query: { chapterId: String(chapterId) } }"
          class="link-button"
          data-testid="quiz-to-submissions"
        >查看提交记录</RouterLink>
        <button type="button" :disabled="loading || busy" data-testid="refresh-quiz" @click="load">
          {{ loading ? '刷新中…' : '刷新测验' }}
        </button>
      </div>
    </header>

    <AppErrorBanner
      v-if="pageError"
      :message="pageError"
      retry-label="重试加载"
      @retry="load"
    />

    <div v-if="actionError" class="inline-error" role="alert" data-testid="quiz-action-error">
      <span>{{ actionError }}</span>
      <button type="button" @click="actionError = ''">关闭</button>
    </div>
    <p v-if="notice" class="notice" role="status" data-testid="quiz-notice">{{ notice }}</p>

    <p v-if="course && !editable" class="readonly-banner" data-testid="quiz-readonly-banner">
      {{ readonlyReason }}
    </p>

    <div v-if="loading && !course" class="state">正在加载测验配置…</div>

    <template v-if="course">
      <section class="card">
        <div class="card-head">
          <h3>开放期与总览</h3>
          <span class="save-state" data-testid="quiz-save-state">
            {{ busy ? '保存中…' : dirty ? '有未保存修改' : quiz ? '与服务器一致' : '尚未配置' }}
          </span>
        </div>
        <p class="hint">
          开放时间以服务器 UTC 判定，区间为 <code>openAt &lt;= 服务器时间 &lt; closeAt</code>；界面按本地时区输入，保存时换算为 UTC。留空表示该端点不限制。
        </p>
        <div class="time-grid">
          <AppFormField
            field-id="quiz-open-at"
            label="开放开始时间（本地时区，可留空）"
            :error="errorFor('openAt') || errorFor('time')"
          >
            <input
              id="quiz-open-at"
              v-model="form.openAt"
              type="datetime-local"
              step="60"
              :disabled="!editable || busy"
              data-testid="quiz-open-at"
            />
          </AppFormField>
          <AppFormField
            field-id="quiz-close-at"
            label="开放结束时间（本地时区，可留空）"
            :error="errorFor('closeAt')"
          >
            <input
              id="quiz-close-at"
              v-model="form.closeAt"
              type="datetime-local"
              step="60"
              :disabled="!editable || busy"
              data-testid="quiz-close-at"
            />
          </AppFormField>
        </div>
        <p class="hint">
          当前：{{ form.questions.length }} 题，卷面总分
          {{ form.questions.reduce((sum, item) => sum + (Number(item.score) || 0), 0).toFixed(2) }} 分。
          <template v-if="quiz">测验编号 #{{ quiz.quizId }} · 最近保存的题目数 {{ quiz.questions.length }}。</template>
          <template v-else>尚未保存过配置，首次保存后生成测验编号。</template>
        </p>
      </section>

      <section class="card">
        <div class="card-head">
          <h3>题目列表</h3>
          <div class="row-actions">
            <button
              type="button"
              :disabled="!editable || busy || form.questions.length >= 100"
              data-testid="add-single-question"
              @click="addQuestion('SINGLE')"
            >添加单选题</button>
            <button
              type="button"
              :disabled="!editable || busy || form.questions.length >= 100"
              data-testid="add-true-false-question"
              @click="addQuestion('TRUE_FALSE')"
            >添加判断题</button>
          </div>
        </div>

        <ul v-if="errors.length" class="error-list" role="alert" data-testid="quiz-validation-errors">
          <li v-for="(item, index) in errors" :key="`${item.path}-${index}`">{{ item.message }}</li>
        </ul>

        <p v-if="form.questions.length === 0" class="state" data-testid="quiz-empty">
          暂无题目。点击“添加单选题”或“添加判断题”开始出题；至少 1 题才能保存并提交审核。
        </p>

        <article
          v-for="(question, qIndex) in form.questions"
          :key="question.localKey"
          class="question-card"
          :data-testid="`quiz-question-${qIndex}`"
        >
          <header class="question-head">
            <div class="question-title">
              <strong>第 {{ qIndex + 1 }} 题</strong>
              <span class="meta">{{ typeLabel(question.type) }}</span>
              <span v-if="question.questionId" class="meta">questionId #{{ question.questionId }}</span>
              <span v-else class="meta">尚未保存</span>
            </div>
            <div class="row-actions">
              <button
                type="button"
                :disabled="!editable || busy || qIndex === 0"
                @click="moveQuestion(qIndex, -1)"
              >上移</button>
              <button
                type="button"
                :disabled="!editable || busy || qIndex === form.questions.length - 1"
                @click="moveQuestion(qIndex, 1)"
              >下移</button>
              <button
                type="button"
                class="danger"
                :disabled="!editable || busy"
                :data-testid="`remove-question-${qIndex}`"
                @click="removeQuestion(qIndex)"
              >删除题目</button>
            </div>
          </header>

          <div class="question-grid">
            <label class="field">
              <span>题型</span>
              <select
                v-model="question.type"
                :disabled="!editable || busy"
                :data-testid="`question-type-${qIndex}`"
                @change="onTypeChange(question)"
              >
                <option value="SINGLE">单选题（SINGLE）</option>
                <option value="TRUE_FALSE">判断题（TRUE_FALSE）</option>
              </select>
              <span v-if="errorFor(`${question.localKey}.type`)" class="field-error">
                {{ errorFor(`${question.localKey}.type`) }}
              </span>
            </label>
            <label class="field">
              <span>分值（正数，最多 2 位小数）</span>
              <input
                v-model="question.score"
                type="text"
                inputmode="decimal"
                maxlength="8"
                :disabled="!editable || busy"
                :data-testid="`question-score-${qIndex}`"
                placeholder="例如 4.5"
              />
              <span v-if="errorFor(`${question.localKey}.score`)" class="field-error">
                {{ errorFor(`${question.localKey}.score`) }}
              </span>
            </label>
          </div>

          <label class="field">
            <span>题干 <span class="required">*</span></span>
            <textarea
              v-model="question.stem"
              rows="3"
              maxlength="2000"
              :disabled="!editable || busy"
              :data-testid="`question-stem-${qIndex}`"
              placeholder="输入题干，最多 2000 字符"
            />
            <span v-if="errorFor(`${question.localKey}.stem`)" class="field-error">
              {{ errorFor(`${question.localKey}.stem`) }}
            </span>
          </label>

          <template v-if="question.type === 'SINGLE'">
            <div class="options-head">
              <span>选项与唯一正确答案</span>
              <button
                type="button"
                :disabled="!editable || busy || question.options.length >= 20"
                :data-testid="`add-option-${qIndex}`"
                @click="addQuestionOption(question)"
              >添加选项</button>
            </div>
            <ul class="option-list">
              <li
                v-for="(option, oIndex) in question.options"
                :key="option.optionId"
                class="option-row"
              >
                <label class="correct-radio">
                  <input
                    v-model="question.correctOptionId"
                    type="radio"
                    :name="`correct-${question.localKey}`"
                    :value="option.optionId"
                    :disabled="!editable || busy"
                    :data-testid="`option-correct-${qIndex}-${oIndex}`"
                  />
                  正确
                </label>
                <span class="option-id">{{ option.optionId }}</span>
                <input
                  v-model="option.text"
                  type="text"
                  maxlength="1000"
                  :disabled="!editable || busy"
                  :aria-label="`第 ${qIndex + 1} 题选项 ${option.optionId} 文本`"
                  :data-testid="`option-text-${qIndex}-${oIndex}`"
                  placeholder="选项文本"
                />
                <button
                  type="button"
                  :disabled="!editable || busy || question.options.length <= 2"
                  :data-testid="`remove-option-${qIndex}-${oIndex}`"
                  @click="removeQuestionOption(question, option.optionId)"
                >删除</button>
              </li>
            </ul>
            <span v-if="errorFor(`${question.localKey}.correct`)" class="field-error">
              {{ errorFor(`${question.localKey}.correct`) }}
            </span>
            <span v-if="errorFor(`${question.localKey}.options`)" class="field-error">
              {{ errorFor(`${question.localKey}.options`) }}
            </span>
            <span
              v-for="option in question.options"
              :key="`err-${option.optionId}`"
              v-show="errorFor(`${question.localKey}.option.${option.optionId}`)"
              class="field-error"
            >{{ errorFor(`${question.localKey}.option.${option.optionId}`) }}</span>
          </template>

          <template v-else>
            <div class="tf-row">
              <span>标准答案 <span class="required">*</span></span>
              <label class="correct-radio">
                <input
                  v-model="question.correctBoolean"
                  type="radio"
                  :name="`tf-${question.localKey}`"
                  :value="true"
                  :disabled="!editable || busy"
                  :data-testid="`tf-correct-true-${qIndex}`"
                />
                正确（true）
              </label>
              <label class="correct-radio">
                <input
                  v-model="question.correctBoolean"
                  type="radio"
                  :name="`tf-${question.localKey}`"
                  :value="false"
                  :disabled="!editable || busy"
                  :data-testid="`tf-correct-false-${qIndex}`"
                />
                错误（false）
              </label>
            </div>
            <span v-if="errorFor(`${question.localKey}.correct`)" class="field-error">
              {{ errorFor(`${question.localKey}.correct`) }}
            </span>
          </template>

          <label class="field">
            <span>解析（可选，交卷后展示）</span>
            <textarea
              v-model="question.explanation"
              rows="2"
              maxlength="4000"
              :disabled="!editable || busy"
              :data-testid="`question-explanation-${qIndex}`"
              placeholder="为什么这是正确答案，最多 4000 字符"
            />
            <span v-if="errorFor(`${question.localKey}.explanation`)" class="field-error">
              {{ errorFor(`${question.localKey}.explanation`) }}
            </span>
          </label>
        </article>

        <div class="form-actions">
          <button
            type="button"
            class="primary"
            :disabled="!editable || busy"
            data-testid="save-quiz"
            @click="save"
          >
            {{ busy ? '保存中…' : '保存测验配置' }}
          </button>
          <button
            type="button"
            :disabled="!editable || busy || !dirty"
            data-testid="discard-quiz"
            @click="discard"
          >放弃修改</button>
          <button
            type="button"
            :disabled="loading"
            data-testid="toggle-quiz-preview"
            @click="showPreview = !showPreview"
          >{{ showPreview ? '收起学生视角预览' : '学生视角预览' }}</button>
        </div>
      </section>

      <section v-if="showPreview" class="card preview-card" data-testid="quiz-preview">
        <div class="card-head">
          <h3>学生视角预览（不含答案与解析）</h3>
          <span class="hint">预览仅展示学生取题时可见的题干、题型、分值与选项。</span>
        </div>
        <p v-if="form.questions.length === 0" class="state small">暂无题目可预览。</p>
        <ol v-else class="preview-list">
          <li v-for="(question, qIndex) in form.questions" :key="`p-${question.localKey}`">
            <p class="preview-stem">
              <strong>{{ qIndex + 1 }}.</strong>
              <span>[{{ typeLabel(question.type) }} · {{ question.score || '?' }} 分]</span>
              {{ question.stem || '（题干未填写）' }}
            </p>
            <ul v-if="question.type === 'SINGLE'" class="preview-options">
              <li v-for="option in question.options" :key="option.optionId">
                {{ option.optionId }}. {{ option.text || '（选项文本未填写）' }}
              </li>
            </ul>
            <p v-else class="preview-options">判断：正确 / 错误</p>
          </li>
        </ol>
      </section>
    </template>
  </section>
</template>

<style scoped>
.quiz-edit {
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

.head-actions,
.row-actions,
.form-actions {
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

.save-state {
  font-size: 0.8rem;
  color: var(--muted);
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

.readonly-banner {
  margin: 0;
  padding: 0.6rem 0.8rem;
  border-radius: 6px;
  background: var(--accent-soft);
  border: 1px solid var(--accent-soft);
  color: var(--accent-strong);
  font-size: 0.86rem;
}

.state {
  margin: 0;
  padding: 0.75rem;
  color: var(--muted);
  font-size: 0.88rem;
}

.state.small {
  padding: 0.25rem 0;
  font-size: 0.82rem;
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
.badge.offline {
  background: var(--danger-soft);
  color: var(--danger);
}

.badge.frozen {
  background: #f2effa;
  color: #5b3f8f;
}

.time-grid,
.question-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(220px, 1fr));
  gap: 0.9rem;
}

.field {
  display: flex;
  flex-direction: column;
  gap: 0.3rem;
  font-size: 0.86rem;
  font-weight: 600;
}

.field input,
.field select,
.field textarea,
.option-row input[type='text'] {
  width: 100%;
  padding: 0.45rem 0.55rem;
  border: 1px solid var(--border-strong);
  border-radius: 6px;
  font: inherit;
  font-weight: 400;
  background: #fff;
}

.field textarea {
  resize: vertical;
}

.required {
  color: var(--danger);
}

.field-error {
  color: var(--danger);
  font-size: 0.78rem;
  font-weight: 400;
}

.error-list {
  margin: 0;
  padding: 0.5rem 0.75rem 0.5rem 1.4rem;
  border-radius: 6px;
  background: var(--danger-soft);
  color: var(--danger);
  font-size: 0.84rem;
}

.question-card {
  border: 1px solid var(--border);
  border-radius: 8px;
  padding: 0.85rem;
  display: flex;
  flex-direction: column;
  gap: 0.65rem;
  background: #fbfdfd;
}

.question-head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 0.5rem;
}

.question-title {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 0.5rem;
}

.meta {
  color: var(--muted);
  font-size: 0.78rem;
}

.options-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.5rem;
  font-size: 0.86rem;
  font-weight: 600;
}

.option-list {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 0.45rem;
}

.option-row {
  display: flex;
  align-items: center;
  gap: 0.5rem;
}

.option-id {
  min-width: 2.2rem;
  text-align: center;
  font-size: 0.78rem;
  color: var(--muted);
  background: #edf3f5;
  border-radius: 4px;
  padding: 0.15rem 0.3rem;
}

.correct-radio {
  display: inline-flex;
  align-items: center;
  gap: 0.25rem;
  font-size: 0.82rem;
  font-weight: 500;
  white-space: nowrap;
}

.tf-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 0.75rem;
  font-size: 0.86rem;
  font-weight: 600;
}

.preview-card {
  background: var(--info-soft);
}

.preview-list {
  margin: 0;
  padding-left: 1.2rem;
  display: flex;
  flex-direction: column;
  gap: 0.5rem;
  font-size: 0.86rem;
}

.preview-stem {
  margin: 0;
}

.preview-options {
  margin: 0.2rem 0 0;
  padding-left: 1.1rem;
  color: var(--muted);
}

.form-actions {
  padding-top: 0.25rem;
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

button.danger {
  border-color: #efc8c2;
  color: var(--danger);
}

button:disabled {
  opacity: 0.55;
  cursor: not-allowed;
}
</style>
