<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import {
  enrollCourse,
  openExternal,
  studentAttachments,
  studentCourse,
  type StudentAttachmentAccess,
  type StudentCourseDetail
} from '../api'
import { isSessionExpired, mapStudentError } from '../studentErrors'

const route = useRoute()
const router = useRouter()
const detail = ref<StudentCourseDetail | null>(null)
const loading = ref(false)
const error = ref('')
const joining = ref(false)
const actionMessage = ref('')
const actionError = ref('')
const attachments = ref<StudentAttachmentAccess[]>([])
const attachmentsLoading = ref(false)
const attachmentsError = ref('')
let detailSequence = 0
let attachmentSequence = 0

const courseId = computed(() => Number(route.params.courseId))
const totalMinutes = computed(() => {
  const seconds = detail.value?.totalDurationSeconds ?? 0
  return Math.round((seconds / 60) * 10) / 10
})

async function loadAttachments(): Promise<void> {
  if (!detail.value?.enrolled) {
    attachments.value = []
    attachmentsError.value = ''
    return
  }
  const current = ++attachmentSequence
  attachmentsLoading.value = true
  attachmentsError.value = ''
  const response = await studentAttachments(courseId.value)
  if (current !== attachmentSequence) {
    return
  }
  attachmentsLoading.value = false
  if (!response.ok) {
    if (isSessionExpired(response.error)) {
      await router.replace({ name: 'login' })
      return
    }
    attachmentsError.value = mapStudentError(response.error)
    return
  }
  attachments.value = response.data
}

async function loadDetail(): Promise<void> {
  const current = ++detailSequence
  loading.value = true
  error.value = ''
  actionError.value = ''
  if (!Number.isInteger(courseId.value) || courseId.value <= 0) {
    loading.value = false
    error.value = '课程编号格式不正确'
    detail.value = null
    return
  }
  const response = await studentCourse(courseId.value)
  if (current !== detailSequence) {
    return
  }
  loading.value = false
  if (!response.ok) {
    if (isSessionExpired(response.error)) {
      await router.replace({ name: 'login' })
      return
    }
    detail.value = null
    error.value = mapStudentError(response.error)
    return
  }
  detail.value = response.data
  await loadAttachments()
}

async function onJoin(): Promise<void> {
  if (joining.value || detail.value?.enrolled) {
    return
  }
  joining.value = true
  actionMessage.value = ''
  actionError.value = ''
  const response = await enrollCourse(courseId.value)
  joining.value = false
  if (!response.ok) {
    if (isSessionExpired(response.error)) {
      await router.replace({ name: 'login' })
      return
    }
    actionError.value = mapStudentError(response.error)
    return
  }
  actionMessage.value = '已加入课程，可查看授权课件。'
  await loadDetail()
}

async function onOpenAttachment(attachment: StudentAttachmentAccess): Promise<void> {
  actionError.value = ''
  const response = await openExternal(attachment.url)
  if (!response.ok) {
    actionError.value = mapStudentError(response.error)
    return
  }
  actionMessage.value = `已通过系统打开授权课件：${attachment.name}`
}

onMounted(() => {
  void loadDetail()
})

watch(
  () => route.params.courseId,
  () => {
    void loadDetail()
  }
)

onBeforeUnmount(() => {
  detailSequence += 1
  attachmentSequence += 1
})
</script>

<template>
  <div class="course-detail" data-testid="course-detail">
    <header class="page-header">
      <div>
        <RouterLink to="/courses" class="back-link" data-testid="back-catalog">返回课程中心</RouterLink>
        <h1>{{ detail?.courseName ?? '课程详情' }}</h1>
        <p v-if="detail">
          教师：{{ detail.teacherName || detail.teacherUsername || '未命名教师' }}
          <span v-if="detail.categoryName"> · {{ detail.categoryName }}</span>
          <span> · {{ detail.enrolledCount }} 人已加入</span>
        </p>
      </div>
      <button type="button" data-testid="refresh-detail" :disabled="loading" @click="loadDetail">
        {{ loading ? '刷新中…' : '刷新' }}
      </button>
    </header>

    <div v-if="error" class="banner error" role="alert" data-testid="course-detail-error">
      {{ error }}
      <button type="button" data-testid="retry-detail" @click="loadDetail">重试</button>
    </div>

    <div v-else-if="loading && !detail" class="empty" data-testid="detail-loading">正在加载课程大纲…</div>

    <template v-else-if="detail">
      <section class="card intro-card">
        <div class="intro-top">
          <div>
            <span v-if="detail.enrolled" class="badge joined" data-testid="detail-enrolled">已加入</span>
            <span v-else class="badge" data-testid="detail-not-joined">未加入</span>
            <span class="outline-summary" data-testid="outline-summary">
              {{ detail.chapterCount }} 章 · {{ detail.videoCount }} 个视频 · 约 {{ totalMinutes }} 分钟
            </span>
          </div>
          <div class="intro-actions">
            <RouterLink
              v-if="detail.enrolled"
              class="learn-link"
              :to="{ name: 'learn', params: { courseId: detail.id } }"
              data-testid="enter-learn"
            >
              进入播放器与笔记
            </RouterLink>
            <button
              v-if="!detail.enrolled"
              type="button"
              class="primary"
              data-testid="join-course"
              :disabled="joining"
              @click="onJoin"
            >
              {{ joining ? '加入中…' : '加入课程' }}
            </button>
          </div>
        </div>
        <p class="description">{{ detail.description || '暂无课程简介' }}</p>
        <p v-if="actionMessage" class="success" role="status" data-testid="detail-action-message">
          {{ actionMessage }}
        </p>
        <p v-if="actionError" class="error" role="alert" data-testid="detail-action-error">
          {{ actionError }}
        </p>
      </section>

      <section class="card outline-card">
        <h2>课程大纲</h2>
        <p v-if="detail.chapters.length === 0" class="hint">该课程暂无章节。</p>
        <div v-for="chapter in detail.chapters" :key="chapter.id" class="chapter">
          <h3>{{ chapter.sortOrder + 1 }}. {{ chapter.title }}</h3>
          <p v-if="chapter.videos.length === 0" class="hint">本章暂无视频。</p>
          <ul v-else>
            <li v-for="video in chapter.videos" :key="video.id">
              <span>{{ video.title }}</span>
              <span class="duration">{{ video.durationSeconds }} 秒</span>
            </li>
          </ul>
        </div>
      </section>

      <section class="card attachment-card" data-testid="attachment-section">
        <h2>授权课件</h2>
        <p v-if="!detail.enrolled" class="hint">加入课程后可查看授权课件入口。</p>
        <div v-else>
          <p v-if="attachmentsLoading" class="hint" data-testid="attachments-loading">正在加载课件…</p>
          <div v-else-if="attachmentsError" class="error" role="alert" data-testid="attachments-error">
            {{ attachmentsError }}
            <button type="button" data-testid="retry-attachments" @click="loadAttachments">重试</button>
          </div>
          <p v-else-if="attachments.length === 0" class="hint" data-testid="attachments-empty">
            本课程暂无授权课件。
          </p>
          <ul v-else class="attachment-list">
            <li v-for="attachment in attachments" :key="attachment.id">
              <div>
                <strong>{{ attachment.name }}</strong>
                <span class="hint">{{ attachment.chapterTitle }}</span>
              </div>
              <button
                type="button"
                :data-testid="`open-attachment-${attachment.id}`"
                @click="onOpenAttachment(attachment)"
              >
                打开课件
              </button>
            </li>
          </ul>
        </div>
      </section>
    </template>
  </div>
</template>

<style scoped>
.course-detail {
  min-width: 0;
}

.page-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 1rem;
  margin-bottom: 1rem;
}

.page-header h1 {
  margin: 0.35rem 0 0;
  font-size: 1.35rem;
}

.page-header p {
  margin: 0.2rem 0 0;
  color: var(--muted);
  font-size: 0.86rem;
}

.back-link {
  font-size: 0.84rem;
}

.page-header button,
.banner button,
.error button,
.attachment-list button,
.intro-card .primary {
  padding: 0.42rem 0.75rem;
  border: 1px solid var(--border-strong);
  border-radius: 6px;
  background: #fff;
  cursor: pointer;
  font-size: 0.82rem;
}

.intro-card .primary {
  background: var(--accent);
  border-color: var(--accent);
  color: #fff;
}

.intro-actions {
  display: flex;
  gap: 0.5rem;
  align-items: center;
}

.learn-link {
  padding: 0.42rem 0.75rem;
  border: 1px solid var(--accent);
  border-radius: 6px;
  background: var(--accent);
  color: #fff;
  text-decoration: none;
  font-size: 0.82rem;
}

.card {
  background: #fff;
  border: 1px solid var(--border);
  border-radius: 12px;
  padding: 1rem 1.1rem;
  margin-bottom: 0.8rem;
}

.card h2 {
  margin: 0 0 0.7rem;
  font-size: 1rem;
}

.intro-top {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 0.8rem;
  flex-wrap: wrap;
}

.badge {
  padding: 0.2rem 0.55rem;
  border-radius: 999px;
  background: #edf2f5;
  color: var(--muted);
  font-size: 0.74rem;
}

.badge.joined {
  background: var(--success-soft);
  color: var(--success);
}

.outline-summary {
  margin-left: 0.45rem;
  color: var(--muted);
  font-size: 0.83rem;
}

.description {
  margin: 0.75rem 0 0;
  color: var(--fg);
  font-size: 0.88rem;
  white-space: pre-wrap;
}

.chapter {
  border-top: 1px dashed var(--border);
  padding-top: 0.7rem;
  margin-top: 0.7rem;
}

.chapter:first-of-type {
  border-top: 0;
  padding-top: 0;
  margin-top: 0;
}

.chapter h3 {
  margin: 0 0 0.4rem;
  font-size: 0.92rem;
}

.chapter ul,
.attachment-list {
  list-style: none;
  padding: 0;
  margin: 0;
  display: flex;
  flex-direction: column;
  gap: 0.4rem;
}

.chapter li {
  display: flex;
  justify-content: space-between;
  gap: 0.75rem;
  padding: 0.45rem 0.6rem;
  border: 1px solid var(--border);
  border-radius: 7px;
  font-size: 0.84rem;
}

.duration {
  color: var(--muted);
  white-space: nowrap;
}

.attachment-list li {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 0.75rem;
  padding: 0.55rem 0.65rem;
  border: 1px solid var(--border);
  border-radius: 7px;
  font-size: 0.85rem;
}

.attachment-list li div {
  display: flex;
  flex-direction: column;
  gap: 0.15rem;
}

.hint {
  color: var(--muted);
  font-size: 0.82rem;
  margin: 0.25rem 0;
}

.empty {
  padding: 2rem 1rem;
  text-align: center;
  color: var(--muted);
  background: #fff;
  border: 1px dashed var(--border-strong);
  border-radius: 12px;
  font-size: 0.88rem;
}

.banner.error {
  background: var(--danger-soft);
  border: 1px solid #efc8c2;
  color: var(--danger);
  border-radius: 8px;
  padding: 0.65rem 0.8rem;
  font-size: 0.85rem;
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.success {
  margin-top: 0.65rem;
  color: var(--success);
  font-size: 0.83rem;
}

.error {
  margin-top: 0.55rem;
  color: var(--danger);
  font-size: 0.83rem;
}
</style>
