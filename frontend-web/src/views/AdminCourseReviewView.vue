<script setup lang="ts">
import { computed, nextTick, onMounted, reactive, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import AppErrorBanner from '../components/AppErrorBanner.vue'
import { ApiError } from '../api/http'
import {
  approveAdminCourse,
  getAdminCourse,
  listAdminReviews,
  offlineAdminCourse,
  rejectAdminCourse,
  type AdminCourseDetail,
  type CourseReview
} from '../api/course'
import { authState, clearSession } from '../stores/auth'
import { completenessLabel, courseStatusLabels, formatTime, resourceStatusLabels } from '../utils/course'
import { apiErrorMessage, isVersionConflict } from '../utils/errors'
import { reviewStatusLabels, validateReviewComment } from '../utils/review'

type Decision = 'approve' | 'reject' | 'offline'

const props = withDefaults(defineProps<{ embedded?: boolean }>(), { embedded: false })
const emit = defineEmits<{
  (
    event: 'reviewed',
    payload: {
      courseId: number
      status: string
      version: number
      action?: Decision
      stale?: boolean
    }
  ): void
}>()

const route = useRoute()
const router = useRouter()
const courseId = computed(() => Number(route.params.courseId))
let detailSequence = 0
let viewSequence = 0
const actionSequences = new Map<number, number>()

const detail = ref<AdminCourseDetail | null>(null)
const reviews = ref<CourseReview[]>([])
const loading = ref(false)
const pendingCourses = reactive(new Set<number>())
const busy = computed(() => pendingCourses.has(courseId.value))
const pageError = ref('')
const actionError = ref('')
const notice = ref('')
const fieldError = ref('')
const conflict = ref(false)
const decision = ref<Decision | null>(null)
const comment = ref('')
const confirmButton = ref<HTMLButtonElement | null>(null)
const approveButton = ref<HTMLButtonElement | null>(null)
const rejectButton = ref<HTMLButtonElement | null>(null)
const offlineButton = ref<HTMLButtonElement | null>(null)
let decisionTrigger: HTMLElement | null = null

const latestReview = computed(() => detail.value?.latestReview ?? reviews.value[0] ?? null)
const canReview = computed(() => detail.value?.status === 'PENDING_REVIEW')
const canOffline = computed(() => detail.value?.status === 'PUBLISHED')
const decisionLabel = computed(() => {
  if (decision.value === 'approve') {
    return '通过并发布'
  }
  if (decision.value === 'reject') {
    return '驳回'
  }
  if (decision.value === 'offline') {
    return '下架课程'
  }
  return ''
})

function handleAuthError(error: unknown): boolean {
  if (error instanceof ApiError && error.status === 401) {
    clearSession()
    void router.replace({ name: 'login', query: { reason: 'expired' } })
    return true
  }
  return false
}

function isStateConflict(error: unknown): boolean {
  return (
    isVersionConflict(error) ||
    (error instanceof ApiError && error.status === 409 && error.code === 'COURSE_STATE_CONFLICT')
  )
}

function decisionNotice(kind: Decision): string {
  if (kind === 'approve') {
    return '审核已通过，课程已发布。'
  }
  if (kind === 'reject') {
    return '已驳回，教师将在审核历史中看到意见。'
  }
  return '课程已下架，学习数据与审核历史保留。'
}

async function loadCourse(keepNotice = false): Promise<boolean> {
  const requestedCourseId = courseId.value
  if (!authState.token || !Number.isFinite(requestedCourseId)) {
    pageError.value = '课程编号无效'
    return false
  }
  const current = ++detailSequence
  if (detail.value && detail.value.courseId !== requestedCourseId) {
    detail.value = null
    reviews.value = []
  }
  loading.value = true
  pageError.value = ''
  if (!keepNotice) {
    notice.value = ''
  }
  try {
    const [course, reviewList] = await Promise.all([
      getAdminCourse(authState.token, requestedCourseId),
      listAdminReviews(authState.token, requestedCourseId)
    ])
    if (current !== detailSequence) {
      return false
    }
    detail.value = course
    reviews.value = reviewList
    conflict.value = false
    return true
  } catch (error) {
    if (current !== detailSequence) {
      return false
    }
    if (!handleAuthError(error)) {
      pageError.value = apiErrorMessage(error, '审核课程加载失败，请重试')
    }
    return false
  } finally {
    if (current === detailSequence) {
      loading.value = false
    }
  }
}

async function openDecision(kind: Decision): Promise<void> {
  actionError.value = ''
  notice.value = ''
  fieldError.value = ''
  if (kind === 'reject' || kind === 'offline') {
    fieldError.value = validateReviewComment(comment.value, true)
    if (fieldError.value) {
      return
    }
  } else {
    fieldError.value = validateReviewComment(comment.value, false)
    if (fieldError.value) {
      return
    }
  }
  decisionTrigger =
    kind === 'approve'
      ? approveButton.value
      : kind === 'reject'
        ? rejectButton.value
        : offlineButton.value
  decision.value = kind
  await nextTick()
  confirmButton.value?.focus()
}

function cancelDecision(): void {
  if (busy.value) {
    return
  }
  decision.value = null
  const trigger = decisionTrigger
  decisionTrigger = null
  void nextTick(() => {
    if (trigger?.isConnected) {
      trigger.focus()
    }
  })
}

async function confirmDecision(): Promise<void> {
  const target = detail.value
  if (!target || !authState.token || !decision.value || busy.value) {
    return
  }
  const currentDecision = decision.value
  if (currentDecision === 'reject' || currentDecision === 'offline') {
    fieldError.value = validateReviewComment(comment.value, true)
    if (fieldError.value) {
      return
    }
  }
  const targetCourseId = target.courseId
  const targetVersion = target.version
  const targetReviewId = latestReview.value?.reviewId ?? null
  if (currentDecision !== 'offline' && targetReviewId === null) {
    actionError.value = '缺少当前审核轮次，请刷新后重试。'
    return
  }
  const trimmed = comment.value.trim()
  const viewAtSubmit = viewSequence
  const attempt = (actionSequences.get(targetCourseId) ?? 0) + 1
  actionSequences.set(targetCourseId, attempt)
  pendingCourses.add(targetCourseId)
  actionError.value = ''
  notice.value = ''
  try {
    let result
    if (currentDecision === 'offline') {
      result = await offlineAdminCourse(authState.token, targetCourseId, {
        reviewId: targetReviewId,
        version: targetVersion,
        comment: trimmed
      })
    } else if (currentDecision === 'approve') {
      result = await approveAdminCourse(authState.token, targetCourseId, {
        reviewId: targetReviewId!,
        version: targetVersion,
        comment: trimmed || null
      })
    } else {
      result = await rejectAdminCourse(authState.token, targetCourseId, {
        reviewId: targetReviewId!,
        version: targetVersion,
        comment: trimmed
      })
    }
    if (actionSequences.get(targetCourseId) !== attempt) {
      return
    }
    const sameView = courseId.value === targetCourseId && viewSequence === viewAtSubmit
    if (sameView) {
      detail.value = result.course
      reviews.value = result.course.reviews
      decision.value = null
      comment.value = ''
      fieldError.value = ''
      conflict.value = false
      actionError.value = ''
      notice.value = decisionNotice(currentDecision)
    } else if (courseId.value === targetCourseId) {
      if (
        !detail.value ||
        detail.value.version < result.course.version ||
        detail.value.status !== result.course.status
      ) {
        void loadCourse(true)
      }
      notice.value = decisionNotice(currentDecision)
    }
    emit('reviewed', {
      courseId: result.course.courseId,
      status: result.course.status,
      version: result.course.version,
      action: currentDecision,
      stale: !sameView
    })
  } catch (error) {
    if (handleAuthError(error)) {
      return
    }
    if (actionSequences.get(targetCourseId) !== attempt) {
      return
    }
    const sameView = courseId.value === targetCourseId && viewSequence === viewAtSubmit
    if (!sameView) {
      return
    }
    if (isStateConflict(error)) {
      conflict.value = true
      decision.value = null
      actionError.value =
        '审核状态或课程版本已变化，本次决定未生效；你的意见仍保留，请刷新最新状态后重试。'
    } else {
      actionError.value = apiErrorMessage(error, '审核决定失败，请重试')
    }
    notice.value = ''
  } finally {
    pendingCourses.delete(targetCourseId)
  }
}

async function refreshReview(): Promise<void> {
  const requestedCourseId = courseId.value
  const startedView = viewSequence
  notice.value = ''
  const loaded = await loadCourse(true)
  if (!loaded) {
    return
  }
  if (courseId.value !== requestedCourseId || viewSequence !== startedView) {
    return
  }
  notice.value = '已刷新最新审核状态与版本。'
}

watch(
  () => route.params.courseId,
  () => {
    viewSequence += 1
    detailSequence += 1
    detail.value = null
    reviews.value = []
    loading.value = false
    decision.value = null
    decisionTrigger = null
    comment.value = ''
    fieldError.value = ''
    actionError.value = ''
    conflict.value = false
    notice.value = ''
    void loadCourse()
  }
)

onMounted(() => {
  void loadCourse()
})
</script>

<template>
  <section class="course-review-page" :class="{ embedded: props.embedded }" data-testid="admin-review-detail">
    <header class="page-head">
      <div>
        <RouterLink v-if="!props.embedded" to="/admin/courses" class="back">← 返回课程审核</RouterLink>
        <RouterLink
          v-else
          :to="{ name: 'admin-courses', query: route.query }"
          class="back mobile-back"
          data-testid="review-mobile-back"
        >← 返回待审队列</RouterLink>
        <h2>{{ detail?.courseName ?? '课程审核详情' }}</h2>
        <p v-if="detail" class="head-meta">
          <span class="badge" :class="`status-${detail.status.toLowerCase()}`">
            {{ courseStatusLabels[detail.status] }}
          </span>
          <span>课程 #{{ detail.courseId }}</span>
          <span>版本 v{{ detail.version }}</span>
          <span v-if="detail.everPublished" class="badge frozen">曾发布</span>
          <span>更新于 {{ formatTime(detail.updatedAt) }}</span>
        </p>
      </div>
      <div class="head-actions">
        <button type="button" :disabled="loading || busy" data-testid="refresh-admin-course" @click="refreshReview">
          {{ loading ? '刷新中…' : '刷新课程' }}
        </button>
      </div>
    </header>

    <AppErrorBanner v-if="pageError" :message="pageError" retry-label="重试加载" @retry="loadCourse()" />

    <div v-if="actionError" class="inline-error" role="alert" data-testid="review-action-error">
      <span>{{ actionError }}</span>
      <button type="button" @click="actionError = ''">关闭</button>
    </div>
    <p v-if="notice" class="notice" role="status" data-testid="review-notice">{{ notice }}</p>

    <div v-if="conflict" class="conflict" role="alertdialog" aria-label="审核冲突" data-testid="review-conflict">
      <strong>审核状态或版本已变化</strong>
      <p>你的意见仍保留在下方输入框中，尚未覆盖服务器数据。请刷新最新版本与审核轮次后再决定。</p>
      <button type="button" :disabled="loading || busy" data-testid="refresh-review-conflict" @click="refreshReview">
        刷新最新审核状态
      </button>
    </div>

    <p v-if="loading && !detail" class="state">正在加载审核课程…</p>

    <template v-if="detail">
      <section class="card">
        <h3>课程信息</h3>
        <dl class="meta-grid">
          <dt>教师</dt>
          <dd>{{ detail.teacherName || '—' }}（{{ detail.teacherUsername || '—' }}，ID #{{ detail.ownerId }}）</dd>
          <dt>分类</dt>
          <dd>{{ detail.categoryName || '未选择分类' }}</dd>
          <dt>提交/处理时间</dt>
          <dd>{{ formatTime(detail.latestReview?.submittedAt) }} → {{ formatTime(detail.latestReview?.reviewedAt) }}</dd>
          <dt>首次发布时间</dt>
          <dd>{{ formatTime(detail.firstPublishedAt) }}</dd>
          <dt>封面</dt>
          <dd class="url">{{ detail.coverUrl || '—' }}</dd>
          <dt>简介</dt>
          <dd>{{ detail.description || '—' }}</dd>
        </dl>
        <p v-if="latestReview?.reviewComment" class="latest-comment" data-testid="latest-review-comment">
          最近审核意见（{{ reviewStatusLabels[latestReview.reviewStatus] }}）：
          {{ latestReview.reviewComment }}
        </p>
      </section>

      <section class="card">
        <h3>完整性检查</h3>
        <p v-if="detail.completeness.complete" class="complete-ok" data-testid="admin-completeness-ok">
          完整：分类启用、基本信息完整，所有视频与课件均有效。
        </p>
        <ul v-else class="error-list" data-testid="admin-completeness-errors">
          <li v-for="item in detail.completeness.errors" :key="item.code + item.message">
            <strong>{{ completenessLabel(item) }}</strong>
            <span class="code">{{ item.code }}</span>
          </li>
        </ul>
      </section>

      <section class="card decision-card">
        <h3>审核决定</h3>
        <template v-if="canReview || canOffline">
          <p class="hint">
            <template v-if="canReview">通过后立即发布；驳回必须填写原因。请人工核验视频/课件链接来源与授权。</template>
            <template v-else>下架必须填写原因；下架后学生不可再学习，历史学习数据与审核记录保留。</template>
          </p>
          <label for="review-comment" class="comment-label">
            {{ canReview ? '审核意见（驳回必填，通过可选）' : '下架原因（必填）' }}
            <textarea
              id="review-comment"
              v-model="comment"
              rows="3"
              maxlength="500"
              :disabled="busy"
              data-testid="review-comment"
              placeholder="最多 500 个字符"
            />
          </label>
          <p v-if="fieldError" class="field-error" role="alert" data-testid="review-field-error">{{ fieldError }}</p>
          <div class="row-actions">
            <template v-if="canReview">
              <button
                ref="approveButton"
                type="button"
                class="primary"
                :disabled="busy"
                data-testid="open-approve-confirm"
                @click="openDecision('approve')"
              >
                通过并发布
              </button>
              <button
                ref="rejectButton"
                type="button"
                class="danger"
                :disabled="busy"
                data-testid="open-reject-confirm"
                @click="openDecision('reject')"
              >
                驳回
              </button>
            </template>
            <button
              v-else
              ref="offlineButton"
              type="button"
              class="danger"
              :disabled="busy"
              data-testid="open-offline-confirm"
              @click="openDecision('offline')"
            >
              下架课程
            </button>
          </div>
          <div
            v-if="decision"
            class="confirm"
            role="alertdialog"
            aria-label="确认审核决定"
            data-testid="decision-confirm"
            @keydown.esc="cancelDecision"
          >
            <span>
              确认“{{ decisionLabel }}”？
              <template v-if="decision !== 'approve'">原因：{{ comment.trim() }}</template>
              <template v-else-if="comment.trim()">意见：{{ comment.trim() }}</template>
            </span>
            <button
              ref="confirmButton"
              type="button"
              class="primary"
              :disabled="busy"
              data-testid="confirm-decision"
              @click="confirmDecision"
            >
              {{ busy ? '提交中…' : `确认${decisionLabel}` }}
            </button>
            <button type="button" :disabled="busy" @click="cancelDecision">取消</button>
          </div>
        </template>
        <p v-else class="hint" data-testid="decision-unavailable">
          当前状态为“{{ courseStatusLabels[detail.status] }}”，不可执行通过、驳回或下架。只有待审核课程可通过/驳回，已发布课程可下架。
        </p>
      </section>

      <section class="card">
        <h3>章节、视频与课件（{{ detail.chapters.length }} 章）</h3>
        <p v-if="detail.chapters.length === 0" class="state small">课程暂无章节。</p>
        <article v-for="chapter in detail.chapters" :key="chapter.id" class="chapter">
          <h4>{{ chapter.sortOrder + 1 }}. {{ chapter.title }}</h4>
          <p v-if="chapter.videos.length === 0 && chapter.attachments.length === 0" class="state small">本章节暂无资源。</p>
          <ul v-if="chapter.videos.length" class="resource-list">
            <li v-for="video in chapter.videos" :key="video.id" class="resource-row">
              <strong>视频：{{ video.title }}</strong>
              <span class="badge" :class="`rs-${video.resourceStatus.toLowerCase()}`">
                {{ resourceStatusLabels[video.resourceStatus] }}
              </span>
              <span class="meta">{{ video.durationSeconds }} 秒 · 检查人 #{{ video.resourceCheckedBy ?? '—' }}</span>
              <span class="url">{{ video.url }}</span>
            </li>
          </ul>
          <ul v-if="chapter.attachments.length" class="resource-list">
            <li v-for="attachment in chapter.attachments" :key="attachment.id" class="resource-row">
              <strong>课件：{{ attachment.name }}</strong>
              <span class="badge" :class="`rs-${attachment.resourceStatus.toLowerCase()}`">
                {{ resourceStatusLabels[attachment.resourceStatus] }}
              </span>
              <span class="meta">检查人 #{{ attachment.resourceCheckedBy ?? '—' }}</span>
              <span class="url">{{ attachment.url }}</span>
            </li>
          </ul>
        </article>
      </section>

      <section class="card">
        <h3>审核历史</h3>
        <p v-if="reviews.length === 0" class="state small" data-testid="admin-review-history-empty">尚无审核记录。</p>
        <ul v-else class="review-list" data-testid="admin-review-history">
          <li v-for="review in reviews" :key="review.reviewId" class="review-item" :data-testid="`admin-review-${review.reviewId}`">
            <div class="review-main">
              <strong>审核 #{{ review.reviewId }}</strong>
              <span class="badge" :class="`review-${review.reviewStatus.toLowerCase()}`">
                {{ reviewStatusLabels[review.reviewStatus] }}
              </span>
              <span class="meta">课程版本 v{{ review.submittedVersion }}</span>
            </div>
            <p class="meta">
              提交人 #{{ review.submitterId }} · 提交于 {{ formatTime(review.submittedAt) }}
              <template v-if="review.reviewedAt"> · 处理于 {{ formatTime(review.reviewedAt) }}</template>
              <template v-if="review.reviewerId"> · 处理人 #{{ review.reviewerId }}</template>
            </p>
            <p v-if="review.reviewComment" class="review-comment">意见：{{ review.reviewComment }}</p>
          </li>
        </ul>
      </section>
    </template>
  </section>
</template>

<style scoped>
.course-review-page {
  display: flex;
  flex-direction: column;
  gap: 1rem;
}

.page-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 1rem;
  flex-wrap: wrap;
}

.back {
  display: inline-block;
  font-size: 0.82rem;
  text-decoration: none;
  margin-bottom: 0.35rem;
}

.page-head h2 {
  margin: 0 0 0.25rem;
  font-size: 1.15rem;
}

.head-meta {
  margin: 0;
  display: flex;
  align-items: center;
  gap: 0.5rem;
  flex-wrap: wrap;
  color: var(--muted);
  font-size: 0.8rem;
}

.head-actions,
.row-actions {
  display: flex;
  align-items: center;
  gap: 0.4rem;
  flex-wrap: wrap;
}

button {
  padding: 0.38rem 0.64rem;
  border: 1px solid var(--border-strong);
  border-radius: 6px;
  background: #fff;
  cursor: pointer;
  font-size: 0.82rem;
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

.card {
  border: 1px solid var(--border);
  border-radius: 10px;
  background: #fff;
  padding: 0.9rem 1rem;
  display: flex;
  flex-direction: column;
  gap: 0.55rem;
}

.card h3 {
  margin: 0;
  font-size: 0.98rem;
}

.meta-grid {
  display: grid;
  grid-template-columns: 120px 1fr;
  gap: 0.35rem 0.65rem;
  margin: 0;
  font-size: 0.84rem;
}

.meta-grid dt {
  color: var(--muted);
}

.meta-grid dd {
  margin: 0;
  word-break: break-word;
}

.url {
  color: var(--muted);
  font-size: 0.78rem;
  word-break: break-all;
}

.meta {
  color: var(--muted);
  font-size: 0.78rem;
}

.badge {
  display: inline-block;
  padding: 0.1rem 0.45rem;
  border-radius: 999px;
  background: var(--border);
  color: var(--fg);
  font-size: 0.74rem;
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
  background: var(--border);
  color: var(--muted);
}

.badge.review-pending {
  background: var(--warn-soft);
  color: #8a4f16;
}

.badge.review-approved {
  background: var(--success-soft);
  color: var(--success);
}

.badge.review-rejected {
  background: var(--danger-soft);
  color: var(--danger);
}

.badge.review-offline {
  background: var(--border);
  color: var(--muted);
}

.badge.rs-valid {
  background: var(--success-soft);
  color: var(--success);
}

.badge.rs-invalid {
  background: var(--danger-soft);
  color: var(--danger);
}

.badge.rs-pending_check {
  background: var(--warn-soft);
  color: #8a4f16;
}

.hint {
  margin: 0;
  color: var(--muted);
  font-size: 0.82rem;
}

.complete-ok {
  margin: 0;
  color: var(--success);
  font-size: 0.86rem;
}

.error-list {
  margin: 0;
  padding-left: 1.1rem;
  color: var(--danger);
  font-size: 0.84rem;
}

.error-list .code {
  margin-left: 0.35rem;
  color: var(--muted);
  font-size: 0.74rem;
}

.comment-label {
  display: flex;
  flex-direction: column;
  gap: 0.3rem;
  font-size: 0.82rem;
  color: var(--fg);
}

.comment-label textarea {
  width: 100%;
  padding: 0.45rem 0.55rem;
  border: 1px solid var(--border-strong);
  border-radius: 6px;
  font: inherit;
  resize: vertical;
}

.field-error,
.inline-error {
  margin: 0;
  color: var(--danger);
  font-size: 0.82rem;
}

.inline-error {
  display: flex;
  justify-content: space-between;
  gap: 0.6rem;
  padding: 0.55rem 0.75rem;
  border: 1px solid #efc8c2;
  background: var(--danger-soft);
  border-radius: 8px;
}

.notice {
  margin: 0;
  padding: 0.6rem 0.8rem;
  border-radius: 8px;
  background: var(--success-soft);
  border: 1px solid #b9dfd2;
  color: var(--success);
  font-size: 0.86rem;
}

.conflict {
  border: 1px solid #ecd2b3;
  background: var(--warn-soft);
  border-radius: 8px;
  padding: 0.65rem 0.8rem;
  display: flex;
  flex-direction: column;
  gap: 0.4rem;
  font-size: 0.84rem;
}

.confirm {
  display: flex;
  align-items: center;
  gap: 0.45rem;
  flex-wrap: wrap;
  padding: 0.55rem 0.65rem;
  border: 1px solid #efc8c2;
  background: var(--danger-soft);
  border-radius: 8px;
  font-size: 0.82rem;
}

.latest-comment {
  margin: 0;
  padding: 0.5rem 0.65rem;
  border-radius: 6px;
  background: var(--danger-soft);
  color: var(--danger);
  font-size: 0.84rem;
}

.chapter {
  border-top: 1px solid var(--border);
  padding-top: 0.5rem;
}

.chapter h4 {
  margin: 0 0 0.35rem;
  font-size: 0.9rem;
}

.resource-list,
.review-list {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 0.45rem;
}

.resource-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 0.45rem;
  padding: 0.45rem 0.55rem;
  border: 1px solid var(--border);
  border-radius: 8px;
  font-size: 0.82rem;
}

.review-item {
  border: 1px solid var(--border);
  border-radius: 8px;
  padding: 0.5rem 0.65rem;
  display: flex;
  flex-direction: column;
  gap: 0.25rem;
}

.review-main {
  display: flex;
  align-items: center;
  gap: 0.45rem;
  flex-wrap: wrap;
  font-size: 0.86rem;
}

.review-item p {
  margin: 0;
}

.review-comment {
  color: var(--fg);
  font-size: 0.84rem;
}

.state {
  color: var(--muted);
  font-size: 0.9rem;
}

.state.small {
  margin: 0;
  font-size: 0.82rem;
}

.course-review-page.embedded {
  gap: 12px;
}

.course-review-page.embedded .page-head h2 {
  font-size: 1.25rem;
}

.mobile-back {
  display: none;
}

@media (max-width: 900px) {
  .course-review-page.embedded .mobile-back {
    display: inline-block;
  }

  .course-review-page.embedded .page-head {
    align-items: flex-start;
  }
}
</style>
