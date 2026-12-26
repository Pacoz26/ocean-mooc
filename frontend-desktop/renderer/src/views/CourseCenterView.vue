<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import {
  studentCategories,
  studentCourses,
  type PageResult,
  type StudentCategory,
  type StudentCourseSummary
} from '../api'
import { isSessionExpired, mapStudentError } from '../studentErrors'

const router = useRouter()
const categories = ref<StudentCategory[]>([])
const categoryError = ref('')
const keyword = ref('')
const selectedCategoryId = ref<number | null>(null)
const sort = ref<'popular' | 'latest'>('popular')
const page = ref(0)
const pageSize = 6
const result = ref<PageResult<StudentCourseSummary> | null>(null)
const loading = ref(false)
const error = ref('')
const failedCovers = ref<Set<number>>(new Set())
let requestSequence = 0
let categorySequence = 0

const totalPages = computed(() => result.value?.totalPages ?? 0)
const items = computed(() => result.value?.items ?? [])

function teacherName(item: StudentCourseSummary): string {
  return item.teacherName || item.teacherUsername || '未命名教师'
}

/**
 * Electron CSP allows images from 'self' and data only. External cover URLs
 * from the API cannot be loaded without relaxing the CSP, so they fall back
 * to the local text placeholder.
 */
function coverSrc(item: StudentCourseSummary): string | null {
  if (!item.coverUrl || failedCovers.value.has(item.id)) {
    return null
  }
  try {
    const parsed = new URL(item.coverUrl, window.location.href)
    if (parsed.protocol !== 'http:' && parsed.protocol !== 'https:') {
      return null
    }
    if (parsed.origin !== window.location.origin) {
      return null
    }
    return parsed.href
  } catch {
    return null
  }
}

function markCoverFailed(courseId: number): void {
  const next = new Set(failedCovers.value)
  next.add(courseId)
  failedCovers.value = next
}

function placeholderTone(courseId: number): string {
  return `tone-${courseId % 4}`
}

async function loadCategories(): Promise<void> {
  const current = ++categorySequence
  categoryError.value = ''
  const response = await studentCategories()
  if (current !== categorySequence) {
    return
  }
  if (!response.ok) {
    if (isSessionExpired(response.error)) {
      await router.replace({ name: 'login' })
      return
    }
    categoryError.value = mapStudentError(response.error)
    return
  }
  categories.value = response.data
}

async function loadCourses(): Promise<void> {
  const current = ++requestSequence
  loading.value = true
  error.value = ''
  const response = await studentCourses({
    keyword: keyword.value.trim() || undefined,
    categoryId: selectedCategoryId.value,
    sort: sort.value,
    page: page.value,
    size: pageSize
  })
  if (current !== requestSequence) {
    return
  }
  loading.value = false
  if (!response.ok) {
    if (isSessionExpired(response.error)) {
      await router.replace({ name: 'login' })
      return
    }
    error.value = mapStudentError(response.error)
    return
  }
  result.value = response.data
}

function selectCategory(categoryId: number | null): void {
  selectedCategoryId.value = categoryId
  page.value = 0
  void loadCourses()
}

function onSearch(): void {
  page.value = 0
  void loadCourses()
}

function onSortChange(): void {
  page.value = 0
  void loadCourses()
}

function goPage(nextPage: number): void {
  if (nextPage < 0 || nextPage >= totalPages.value || loading.value) {
    return
  }
  page.value = nextPage
  void loadCourses()
}

function retryAll(): void {
  void Promise.all([loadCategories(), loadCourses()])
}

onMounted(() => {
  void Promise.all([loadCategories(), loadCourses()])
})

onBeforeUnmount(() => {
  requestSequence += 1
  categorySequence += 1
})
</script>

<template>
  <div class="course-center" data-testid="course-center">
    <header class="page-header">
      <div>
        <h1>课程中心</h1>
        <p>浏览已发布课程，选择课程查看大纲并加入学习。</p>
      </div>
      <RouterLink to="/home" class="back-link" data-testid="back-home">返回我的学习</RouterLink>
    </header>

    <section class="card filter-card">
      <form class="search-form" @submit.prevent="onSearch">
        <label class="keyword-label">
          <span class="sr-only">搜索课程名称或教师</span>
          <input
            v-model="keyword"
            data-testid="course-keyword"
            type="search"
            maxlength="100"
            placeholder="搜索课程名称、教师姓名"
          />
        </label>
        <button type="submit" class="primary search-button" data-testid="search-courses" :disabled="loading">
          {{ loading ? '查询中…' : '检索' }}
        </button>
        <label class="sort-label">
          <span>排序</span>
          <select v-model="sort" data-testid="course-sort" @change="onSortChange">
            <option value="popular">按热度（选课人数）</option>
            <option value="latest">最新发布</option>
          </select>
        </label>
        <span class="scope-badge" data-testid="course-scope">仅已发布</span>
      </form>

      <p v-if="categoryError" class="error category-error" role="alert" data-testid="category-error">
        {{ categoryError }}
        <button type="button" @click="loadCategories">重试分类</button>
      </p>

      <div class="category-row" aria-label="分类筛选" data-testid="category-filter">
        <button
          type="button"
          data-testid="category-all"
          :class="{ active: selectedCategoryId === null }"
          :aria-pressed="selectedCategoryId === null"
          @click="selectCategory(null)"
        >
          全部分类
        </button>
        <button
          v-for="category in categories"
          :key="category.id"
          type="button"
          :data-testid="`category-${category.id}`"
          :class="{ active: selectedCategoryId === category.id, child: category.parentId !== null }"
          :aria-pressed="selectedCategoryId === category.id"
          @click="selectCategory(category.id)"
        >
          {{ category.parentId !== null ? '└ ' : '' }}{{ category.name }}
        </button>
      </div>
    </section>

    <div class="summary-row">
      <span data-testid="course-total">
        {{ result ? `共 ${result.totalElements} 门已发布课程` : '正在加载课程…' }}
      </span>
      <button type="button" data-testid="refresh-courses" :disabled="loading" @click="loadCourses">
        {{ loading ? '刷新中…' : '刷新' }}
      </button>
    </div>

    <div v-if="error" class="banner error" role="alert" data-testid="course-list-error">
      <span>{{ error }}</span>
      <button type="button" data-testid="retry-courses" @click="retryAll">重试</button>
    </div>

    <div v-else-if="loading && items.length === 0" class="empty" data-testid="course-loading">
      正在加载课程中心…
    </div>
    <div v-else-if="items.length === 0" class="empty" data-testid="course-empty">
      没有符合条件的已发布课程，请调整关键词或分类。
    </div>
    <div v-else class="course-grid" :class="{ stale: loading }" :aria-busy="loading">
      <article
        v-for="item in items"
        :key="item.id"
        class="card course-card"
        :data-testid="`course-card-${item.id}`"
      >
        <div class="cover" :class="placeholderTone(item.id)">
          <img
            v-if="coverSrc(item)"
            :src="coverSrc(item)!"
            :alt="`${item.courseName} 封面`"
            loading="lazy"
            @error="markCoverFailed(item.id)"
          />
          <span v-else class="cover-placeholder">{{ item.courseName }}</span>
        </div>

        <div class="course-body">
          <div class="course-title-row">
            <h2>{{ item.courseName }}</h2>
            <span v-if="item.enrolled" class="badge joined" data-testid="enrolled-badge">已加入</span>
          </div>
          <p class="meta">教师：{{ teacherName(item) }}</p>
          <p class="meta">
            <span>{{ item.categoryName || '未分类' }}</span>
            <span class="meta-dot" aria-hidden="true">·</span>
            <span data-testid="enrolled-count">{{ item.enrolledCount }} 人已加入</span>
          </p>
          <div class="card-footer">
            <RouterLink
              v-if="item.enrolled"
              class="primary-link"
              :to="`/courses/${item.id}/learn`"
              :data-testid="`open-course-${item.id}`"
            >继续学习</RouterLink>
            <RouterLink
              v-else
              class="primary-link"
              :to="{ name: 'course-detail', params: { courseId: item.id } }"
              :data-testid="`open-course-${item.id}`"
            >查看详情</RouterLink>
            <RouterLink
              v-if="item.enrolled"
              class="secondary-link"
              :to="{ name: 'course-detail', params: { courseId: item.id } }"
              :data-testid="`course-detail-${item.id}`"
            >查看详情</RouterLink>
          </div>
        </div>
      </article>
    </div>

    <div v-if="result && totalPages > 1" class="pagination" data-testid="course-pagination">
      <button
        type="button"
        data-testid="prev-page"
        :disabled="page <= 0 || loading"
        @click="goPage(page - 1)"
      >
        上一页
      </button>
      <span data-testid="page-indicator">第 {{ page + 1 }} / {{ totalPages }} 页</span>
      <button
        type="button"
        data-testid="next-page"
        :disabled="page + 1 >= totalPages || loading"
        @click="goPage(page + 1)"
      >
        下一页
      </button>
    </div>
  </div>
</template>

<style scoped>
.course-center {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.page-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 1rem;
}

.page-header h1 {
  margin: 0;
  font-size: 1.65rem;
  line-height: 1.25;
}

.page-header p {
  margin: 0.2rem 0 0;
  color: var(--muted);
  font-size: 0.9rem;
}

.back-link {
  font-size: 0.85rem;
  text-decoration: none;
  white-space: nowrap;
}

.card {
  background: var(--surface);
  border: 1px solid var(--border);
  border-radius: var(--radius);
  box-shadow: var(--shadow);
}

.filter-card {
  padding: 14px 16px;
}

.search-form {
  display: flex;
  gap: 10px;
  align-items: center;
  flex-wrap: wrap;
}

.keyword-label {
  flex: 1 1 320px;
  min-width: 220px;
  margin: 0;
}

.search-form input,
.search-form select {
  min-height: 40px;
  padding: 0.48rem 0.8rem;
  border: 1px solid var(--border-strong);
  border-radius: 8px;
  background: #fff;
}

.search-form input {
  width: 100%;
}

.search-form input::placeholder {
  color: #8b9daa;
}

.search-form button,
.summary-row button,
.pagination button,
.error button,
.category-error button {
  min-height: 38px;
  padding: 0.42rem 0.85rem;
  border: 1px solid var(--border-strong);
  border-radius: 8px;
  background: #fff;
  cursor: pointer;
  font-size: 0.84rem;
}

.search-form button.primary {
  background: var(--accent);
  border-color: var(--accent);
  color: #fff;
  min-width: 92px;
  font-weight: 600;
}

.search-form button.primary:hover:not(:disabled) {
  background: var(--accent-strong);
}

.search-form button:disabled {
  opacity: 0.6;
}

.sort-label {
  display: flex;
  align-items: center;
  gap: 8px;
  color: var(--muted);
  font-size: 0.82rem;
  white-space: nowrap;
}

.scope-badge {
  display: inline-flex;
  align-items: center;
  min-height: 34px;
  padding: 0.2rem 0.85rem;
  border-radius: 999px;
  background: var(--accent-soft);
  color: var(--accent-strong);
  font-size: 0.8rem;
  font-weight: 600;
  white-space: nowrap;
}

.category-row {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
  margin-top: 12px;
}

.category-row button {
  min-height: 32px;
  padding: 0.25rem 0.72rem;
  border: 1px solid var(--border);
  border-radius: 999px;
  background: #f8fbfc;
  color: #365062;
  cursor: pointer;
  font-size: 0.8rem;
}

.category-row button:hover {
  border-color: #a8c6cc;
  background: #f0f8f8;
}

.category-row button.child {
  padding-left: 0.9rem;
}

.category-row button.active {
  background: var(--accent-soft);
  border-color: #8fc3c8;
  color: var(--accent-strong);
  font-weight: 700;
}

.summary-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  color: var(--muted);
  font-size: 0.84rem;
}

.course-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
  align-items: stretch;
  transition: opacity 0.15s ease;
}

.course-grid.stale {
  opacity: 0.55;
}

@media (max-width: 1180px) {
  .course-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 760px) {
  .course-grid {
    grid-template-columns: 1fr;
  }

  .page-header {
    flex-direction: column;
  }
}

.course-card {
  display: flex;
  flex-direction: column;
  padding: 14px;
  gap: 12px;
  min-width: 0;
  transition: box-shadow 0.15s ease, transform 0.15s ease;
}

.course-card:hover {
  box-shadow: 0 4px 18px rgba(18, 51, 74, 0.1);
  transform: translateY(-1px);
}

.cover {
  aspect-ratio: 2 / 1;
  width: 100%;
  border-radius: 8px;
  overflow: hidden;
  display: grid;
  place-items: center;
  background: #dcecef;
  color: #1e4e5a;
}

.cover.tone-0 {
  background: #d9e9ec;
}

.cover.tone-1 {
  background: #dce8df;
}

.cover.tone-2 {
  background: #ece5d8;
}

.cover.tone-3 {
  background: #e2e6f0;
}

.cover img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.cover-placeholder {
  padding: 0.75rem;
  text-align: center;
  font-size: 1.45rem;
  font-weight: 700;
  line-height: 1.35;
  color: #234753;
  overflow-wrap: anywhere;
  display: -webkit-box;
  -webkit-line-clamp: 3;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.course-body {
  display: flex;
  flex-direction: column;
  flex: 1;
  min-width: 0;
  gap: 6px;
}

.course-title-row {
  display: flex;
  gap: 8px;
  align-items: flex-start;
  justify-content: space-between;
}

.course-card h2 {
  margin: 0;
  font-size: 1.16rem;
  line-height: 1.4;
  word-break: break-word;
  overflow-wrap: anywhere;
}

.badge.joined {
  padding: 0.16rem 0.55rem;
  border-radius: 999px;
  background: var(--success-soft);
  color: var(--success);
  font-size: 0.7rem;
  font-weight: 600;
  white-space: nowrap;
  margin-top: 0.15rem;
}

.meta {
  margin: 0;
  color: var(--muted);
  font-size: 0.82rem;
  line-height: 1.55;
  overflow-wrap: anywhere;
}

.meta-dot {
  margin: 0 6px;
}

.card-footer {
  margin-top: auto;
  padding-top: 10px;
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.primary-link,
.secondary-link {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-height: 40px;
  border-radius: 8px;
  text-decoration: none;
  font-size: 0.88rem;
  font-weight: 600;
}

.primary-link {
  flex: 1 1 150px;
  background: var(--accent);
  color: #fff;
  padding: 0.45rem 1rem;
}

.primary-link:hover {
  background: var(--accent-strong);
  color: #fff;
}

.secondary-link {
  color: var(--accent-strong);
  padding: 0.35rem 0.3rem;
}

.empty {
  padding: 2.5rem 1rem;
  text-align: center;
  color: var(--muted);
  background: var(--surface);
  border: 1px dashed var(--border-strong);
  border-radius: var(--radius);
  font-size: 0.9rem;
}

.banner.error {
  background: var(--danger-soft);
  border: 1px solid #efc8c2;
  color: #8d1c14;
  border-radius: var(--radius-sm);
  padding: 0.65rem 0.85rem;
  font-size: 0.85rem;
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 0.75rem;
}

.error {
  color: var(--danger);
  font-size: 0.82rem;
  margin: 0.55rem 0 0;
}

.pagination {
  display: flex;
  gap: 0.75rem;
  align-items: center;
  justify-content: center;
  margin-top: 4px;
  font-size: 0.84rem;
}

.pagination button:disabled {
  opacity: 0.45;
}
</style>
