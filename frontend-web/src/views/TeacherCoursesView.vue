<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import AppErrorBanner from '../components/AppErrorBanner.vue'
import AppFormField from '../components/AppFormField.vue'
import AppPagination from '../components/AppPagination.vue'
import { ApiError } from '../api/http'
import {
  createCourse,
  listTeacherCategories,
  listTeacherCourses,
  type Category,
  type CourseSummary
} from '../api/course'
import { authState, clearSession } from '../stores/auth'
import { apiErrorMessage } from '../utils/errors'
import {
  courseStatusLabels,
  formatTime,
  normalizeBasicPayload,
  validateBasicInfo
} from '../utils/course'

const route = useRoute()
const router = useRouter()

const courses = ref<CourseSummary[]>([])
const categories = ref<Category[]>([])
const page = ref(0)
const size = ref(20)
const totalElements = ref(0)
const totalPages = ref(0)
const loading = ref(false)
const busy = ref(false)
const loadError = ref('')
const actionError = ref('')
const notice = ref('')

const createForm = reactive({
  courseName: '',
  coverUrl: '',
  description: '',
  categoryId: '' as number | ''
})
const fieldErrors = reactive({ courseName: '', coverUrl: '', description: '' })

const categoryMap = computed(() => new Map(categories.value.map((item) => [item.id, item])))
const selectIntent = computed(() => String(route.query.select ?? ''))
const intentHint = computed(() => {
  const intent = selectIntent.value
  if (intent === 'chapters') {
    return '请选择一门课程进入章节与资源编辑。'
  }
  if (intent === 'quiz') {
    return '请选择一门课程，再选择章节配置练习。'
  }
  if (intent === 'roster') {
    return '请选择一门课程查看学生名单与个人详情。'
  }
  if (intent === 'statistics') {
    return '请选择一门课程查看学情统计。'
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

async function loadCourses(): Promise<void> {
  if (!authState.token) {
    return
  }
  loading.value = true
  loadError.value = ''
  try {
    const result = await listTeacherCourses(authState.token, page.value, size.value)
    courses.value = result.items
    totalElements.value = result.totalElements
    totalPages.value = result.totalPages
  } catch (error) {
    if (!handleAuthError(error)) {
      loadError.value = apiErrorMessage(error, '课程列表加载失败，请重试')
    }
  } finally {
    loading.value = false
  }
}

async function loadCategories(): Promise<void> {
  if (!authState.token) {
    return
  }
  try {
    const result = await listTeacherCategories(authState.token, 0, 100)
    categories.value = result.items
  } catch (error) {
    if (!handleAuthError(error)) {
      actionError.value = apiErrorMessage(error, '启用分类加载失败，请重试')
    }
  }
}

async function refreshAll(): Promise<void> {
  await Promise.all([loadCourses(), loadCategories()])
}

async function onCreate(): Promise<void> {
  if (busy.value || !authState.token) {
    return
  }
  actionError.value = ''
  notice.value = ''
  const errors = validateBasicInfo(createForm)
  fieldErrors.courseName = errors.courseName
  fieldErrors.coverUrl = errors.coverUrl
  fieldErrors.description = errors.description
  if (errors.courseName || errors.coverUrl || errors.description) {
    return
  }
  busy.value = true
  try {
    const created = await createCourse(
      authState.token,
      normalizeBasicPayload({
        courseName: createForm.courseName,
        coverUrl: createForm.coverUrl,
        description: createForm.description,
        categoryId: createForm.categoryId === '' ? null : Number(createForm.categoryId)
      })
    )
    notice.value = `草稿“${created.courseName}”已创建`
    await router.push(`/teacher/courses/${created.id}`)
  } catch (error) {
    if (!handleAuthError(error)) {
      actionError.value = apiErrorMessage(error, '创建课程草稿失败')
    }
  } finally {
    busy.value = false
  }
}

function onPage(pageValue: number): void {
  page.value = pageValue
  void loadCourses()
}

function onSize(sizeValue: number): void {
  size.value = sizeValue
  page.value = 0
  void loadCourses()
}

function openCourse(course: CourseSummary): void {
  const courseId = course.id
  if (selectIntent.value === 'chapters') {
    void router.push({ name: 'teacher-course-edit', params: { courseId }, hash: '#chapters' })
    return
  }
  if (selectIntent.value === 'quiz') {
    void router.push({ name: 'teacher-course-edit', params: { courseId }, hash: '#quiz-config' })
    return
  }
  if (selectIntent.value === 'roster') {
    void router.push({ name: 'teacher-statistics', params: { courseId }, hash: '#roster' })
    return
  }
  if (selectIntent.value === 'statistics') {
    void router.push({ name: 'teacher-statistics', params: { courseId } })
    return
  }
  void router.push({ name: 'teacher-course-edit', params: { courseId } })
}

onMounted(() => {
  void refreshAll()
})
</script>

<template>
  <section class="courses-page">
    <header class="page-head">
      <div>
        <h2>课程管理</h2>
        <p>只显示当前教师拥有的课程；新建课程先保存为草稿，再维护章节、视频与课件。</p>
      </div>
      <button type="button" :disabled="loading || busy" @click="refreshAll">
        {{ loading ? '刷新中…' : '刷新' }}
      </button>
    </header>

    <p v-if="intentHint" class="intent-hint" role="status" data-testid="course-intent-hint">{{ intentHint }}</p>

    <AppErrorBanner
      v-if="loadError"
      :message="loadError"
      retry-label="重试加载"
      @retry="loadCourses"
    />
    <AppErrorBanner
      v-if="actionError"
      :message="actionError"
      retry-label="刷新分类与列表"
      @retry="refreshAll"
    />
    <p v-if="notice" class="notice" role="status">{{ notice }}</p>

    <form class="create-card" novalidate @submit.prevent="onCreate">
      <h3>新建课程草稿</h3>
      <div class="grid">
        <AppFormField field-id="new-course-name" label="课程标题" :error="fieldErrors.courseName" required>
          <input
            id="new-course-name"
            v-model="createForm.courseName"
            maxlength="120"
            placeholder="例如：海洋大数据导论"
            data-testid="new-course-name"
          />
        </AppFormField>
        <AppFormField field-id="new-course-cover" label="封面链接" :error="fieldErrors.coverUrl">
          <input
            id="new-course-cover"
            v-model="createForm.coverUrl"
            maxlength="512"
            placeholder="https://…（可稍后填写）"
            data-testid="new-course-cover"
          />
        </AppFormField>
        <AppFormField field-id="new-course-category" label="启用分类" hint="仅显示管理员启用的分类">
          <select
            id="new-course-category"
            v-model="createForm.categoryId"
            data-testid="new-course-category"
          >
            <option value="">暂不选择分类</option>
            <option v-for="category in categories" :key="category.id" :value="category.id">
              {{ category.parentId ? '└ ' : '' }}{{ category.name }}
            </option>
          </select>
        </AppFormField>
        <AppFormField field-id="new-course-description" label="课程简介" :error="fieldErrors.description">
          <textarea
            id="new-course-description"
            v-model="createForm.description"
            rows="3"
            maxlength="2000"
            placeholder="课程简介（可稍后填写）"
            data-testid="new-course-description"
          />
        </AppFormField>
      </div>
      <div class="form-actions">
        <button type="submit" class="primary" :disabled="busy" data-testid="create-course-button">
          {{ busy ? '创建中…' : '创建草稿并进入编辑' }}
        </button>
      </div>
    </form>

    <div class="list-card">
      <div class="list-head">
        <h3>我的课程</h3>
        <span class="count">共 {{ totalElements }} 门</span>
      </div>

      <p v-if="loading && courses.length === 0" class="state">正在加载课程…</p>
      <p v-else-if="!loading && courses.length === 0" class="state" data-testid="courses-empty">
        暂无课程草稿，先在上方创建第一门课程。
      </p>
      <ul v-else class="course-list">
        <li v-for="course in courses" :key="course.id" class="course-row" :data-testid="`course-row-${course.id}`">
          <div class="course-main">
            <div class="title-line">
              <strong>{{ course.courseName }}</strong>
              <span class="badge" :class="course.status.toLowerCase()">{{ courseStatusLabels[course.status] }}</span>
              <span v-if="course.everPublished" class="badge frozen">曾发布·结构冻结</span>
            </div>
            <p class="meta">
              分类：{{ course.categoryId ? categoryMap.get(course.categoryId)?.name ?? `#${course.categoryId}` : '未分类' }}
              · 版本 v{{ course.version }}
              · 更新于 {{ formatTime(course.updatedAt) }}
            </p>
            <p v-if="course.coverUrl" class="cover">{{ course.coverUrl }}</p>
          </div>
          <button
            type="button"
            class="primary"
            :data-testid="`open-course-${course.id}`"
            @click="openCourse(course)"
          >
            {{ course.status === 'DRAFT' ? '编辑草稿' : '查看课程' }}
          </button>
        </li>
      </ul>

      <AppPagination
        :page="page"
        :size="size"
        :total-elements="totalElements"
        :total-pages="totalPages"
        @update:page="onPage"
        @update:size="onSize"
      />
    </div>
  </section>
</template>

<style scoped>
.courses-page {
  display: flex;
  flex-direction: column;
  gap: 1rem;
}

.page-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 1rem;
}

.page-head h2,
h3 {
  margin: 0 0 0.25rem;
  font-size: 1.05rem;
}

.page-head p {
  margin: 0;
  color: var(--muted);
  font-size: 0.86rem;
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

.intent-hint {
  margin: 0;
  padding: 0.6rem 0.85rem;
  border-radius: var(--radius-sm);
  border: 1px solid #b7d2d8;
  background: var(--accent-soft);
  color: var(--accent-strong);
  font-size: 0.86rem;
}

.create-card,
.list-card {
  background: #fff;
  border: 1px solid var(--border);
  border-radius: 12px;
  padding: 1rem 1.1rem;
}

.grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(240px, 1fr));
  gap: 0 1rem;
}

.form-actions {
  display: flex;
  justify-content: flex-end;
}

textarea {
  width: 100%;
  padding: 0.55rem 0.65rem;
  border: 1px solid var(--border-strong);
  border-radius: 6px;
  resize: vertical;
}

button {
  padding: 0.42rem 0.75rem;
  border: 1px solid var(--border-strong);
  border-radius: 6px;
  background: #fff;
  cursor: pointer;
  font-size: 0.84rem;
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

.list-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.count {
  color: var(--muted);
  font-size: 0.82rem;
}

.state {
  color: var(--muted);
  font-size: 0.9rem;
}

.course-list {
  list-style: none;
  margin: 0.75rem 0 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 0.65rem;
}

.course-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 1rem;
  border: 1px solid var(--border);
  border-radius: 10px;
  padding: 0.75rem 0.85rem;
}

.course-main {
  min-width: 0;
}

.title-line {
  display: flex;
  align-items: center;
  gap: 0.5rem;
  flex-wrap: wrap;
}

.badge {
  border-radius: 999px;
  padding: 0.05rem 0.5rem;
  font-size: 0.74rem;
  background: var(--accent-soft);
  color: var(--accent-strong);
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

.meta,
.cover {
  margin: 0.3rem 0 0;
  color: var(--muted);
  font-size: 0.8rem;
  word-break: break-all;
}
</style>
