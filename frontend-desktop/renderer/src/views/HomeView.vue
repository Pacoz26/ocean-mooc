<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import { myCourses, type CourseStatus, type PageResult, type StudentMyCourse } from '../api'
import { loadAccountRecovery, type RecoveryEntry } from '../recoveryCache'
import { desktopState, logoutAccount, refreshIdentity } from '../store'
import { isSessionExpired, mapStudentError } from '../studentErrors'

const router = useRouter()
const profile = computed(() => desktopState.profile)
const info = computed(() => desktopState.info)
const refreshing = ref(false)
const refreshMessage = ref('')
const refreshError = ref('')
const myResult = ref<PageResult<StudentMyCourse> | null>(null)
const myLoading = ref(false)
const myError = ref('')
const myPage = ref(0)
const mySize = 20
const recoveryEntries = ref<RecoveryEntry[]>([])

const statusLabels: Record<CourseStatus, string> = {
  DRAFT: '草稿',
  PENDING_REVIEW: '待审核',
  REJECTED: '已驳回',
  PUBLISHED: '已发布',
  OFFLINE: '已下架'
}

const myItems = computed(() => myResult.value?.items ?? [])

async function loadMyCourses(): Promise<void> {
  myLoading.value = true
  myError.value = ''
  const response = await myCourses({ page: myPage.value, size: mySize })
  myLoading.value = false
  if (!response.ok) {
    if (isSessionExpired(response.error)) {
      await router.replace({ name: 'login' })
      return
    }
    myError.value = mapStudentError(response.error)
    return
  }
  myResult.value = response.data
}

function goMyPage(nextPage: number): void {
  myPage.value = nextPage
  void loadMyCourses()
}

async function onRefresh(): Promise<void> {
  refreshing.value = true
  refreshMessage.value = ''
  refreshError.value = ''
  try {
    const result = await refreshIdentity()
    if (result.ok) {
      refreshMessage.value = '身份已通过 /api/auth/me 重新确认'
    } else if (result.error.status === 401 || result.error.status === 403) {
      await router.replace({ name: 'login' })
    } else {
      refreshError.value = result.error.message
    }
  } finally {
    refreshing.value = false
  }
}

async function onLogout(): Promise<void> {
  await logoutAccount()
  await router.replace({ name: 'login' })
}

function refreshRecoveryEntries(): void {
  recoveryEntries.value = profile.value ? loadAccountRecovery(profile.value.id) : []
}

onMounted(() => {
  refreshRecoveryEntries()
  void loadMyCourses()
})
</script>

<template>
  <div class="home" v-if="profile">
    <header class="page-header">
      <div>
        <h1>我的学习</h1>
        <p>欢迎回来，{{ profile.displayName }}</p>
      </div>
      <span class="session-badge" data-testid="session-status">会话已恢复并经服务端确认</span>
    </header>

    <div v-if="recoveryEntries.length > 0" class="recovery-hint" data-testid="recovery-hint">
      <strong>发现 {{ recoveryEntries.length }} 条当前账号未确认的学习记录</strong>
      <span>上次保存/上报未收到结果；进入课程学习页可先查询再恢复，不会跨账号显示。</span>
      <RouterLink
        v-if="recoveryEntries[0]"
        :to="{ name: 'learn', params: { courseId: recoveryEntries[0].courseId } }"
        data-testid="open-recovery-course"
      >
        前往恢复
      </RouterLink>
    </div>

    <div class="grid">
      <section class="card">
        <h2>学习入口</h2>
        <p>在课程中心搜索已发布课程、查看大纲并加入课程；加入后可在我的课程查看授权课件入口。</p>
        <div class="actions">
          <RouterLink to="/courses" class="primary" data-testid="enter-catalog">进入课程中心</RouterLink>
          <RouterLink to="/player" data-testid="enter-player">进入视频播放器</RouterLink>
          <button type="button" :disabled="refreshing" data-testid="refresh-identity" @click="onRefresh">
            {{ refreshing ? '刷新中…' : '刷新身份' }}
          </button>
          <button type="button" data-testid="home-logout" @click="onLogout">退出登录</button>
        </div>
        <p v-if="refreshMessage" class="success" role="status" data-testid="refresh-message">
          {{ refreshMessage }}
        </p>
        <p v-if="refreshError" class="error" role="alert">{{ refreshError }}</p>
      </section>

      <section id="account" class="card account-card">
        <h2>账号信息</h2>
        <dl>
          <div>
            <dt>显示名</dt>
            <dd data-testid="profile-display-name">{{ profile.displayName }}</dd>
          </div>
          <div>
            <dt>用户名</dt>
            <dd data-testid="profile-username">{{ profile.username }}</dd>
          </div>
          <div>
            <dt>邮箱</dt>
            <dd data-testid="profile-email">{{ profile.email }}</dd>
          </div>
          <div>
            <dt>已授权角色</dt>
            <dd data-testid="profile-roles">{{ profile.roles.join(' / ') }}</dd>
          </div>
          <div>
            <dt>客户端版本</dt>
            <dd>{{ info?.version }} / Electron {{ info?.electron }} / Chromium {{ info?.chrome }}</dd>
          </div>
        </dl>
      </section>
    </div>

    <section class="card my-courses" data-testid="my-courses-section">
      <div class="section-head">
        <div>
          <h2>我的课程</h2>
          <p v-if="myResult">共 {{ myResult.totalElements }} 门已加入课程</p>
        </div>
        <button type="button" data-testid="refresh-my-courses" :disabled="myLoading" @click="loadMyCourses">
          {{ myLoading ? '刷新中…' : '刷新' }}
        </button>
      </div>

      <div v-if="myError" class="error" role="alert" data-testid="my-courses-error">
        {{ myError }}
        <button type="button" data-testid="retry-my-courses" @click="loadMyCourses">重试</button>
      </div>
      <p v-else-if="myLoading && myItems.length === 0" class="hint" data-testid="my-courses-loading">
        正在加载我的课程…
      </p>
      <p v-else-if="myItems.length === 0" class="hint" data-testid="my-courses-empty">
        还没有加入课程，去课程中心浏览已发布课程。
      </p>
      <div v-else class="course-list">
        <article
          v-for="item in myItems"
          :key="item.courseId"
          class="my-course"
          :data-testid="`my-course-${item.courseId}`"
        >
          <div class="course-main">
            <div class="course-title-row">
              <strong>{{ item.courseName }}</strong>
              <span
                class="status"
                :class="{ offline: !item.available }"
                :data-testid="`my-course-status-${item.courseId}`"
              >
                {{ statusLabels[item.status] }}
              </span>
            </div>
            <p class="meta">
              教师：{{ item.teacherName || '未命名教师' }}
              <span v-if="item.categoryName"> · {{ item.categoryName }}</span>
            </p>
            <p v-if="!item.available" class="offline-hint" data-testid="offline-hint">
              课程已下架或暂不可学习，已保存的学习数据保留；可查看课程基本信息，资源暂不可用。
            </p>
          </div>
          <RouterLink
            :to="{ name: 'course-detail', params: { courseId: item.courseId } }"
            :data-testid="`my-course-detail-${item.courseId}`"
          >
            {{ item.available ? '查看课程 / 授权课件' : '查看状态' }}
          </RouterLink>
        </article>
      </div>

      <div
        v-if="myResult && myResult.totalPages > 1"
        class="pagination"
        data-testid="my-courses-pagination"
      >
        <button
          type="button"
          data-testid="my-prev-page"
          :disabled="myPage <= 0 || myLoading"
          @click="goMyPage(myPage - 1)"
        >
          上一页
        </button>
        <span>第 {{ myPage + 1 }} / {{ myResult.totalPages }} 页</span>
        <button
          type="button"
          data-testid="my-next-page"
          :disabled="myPage + 1 >= myResult.totalPages || myLoading"
          @click="goMyPage(myPage + 1)"
        >
          下一页
        </button>
      </div>
    </section>
  </div>
</template>

<style scoped>
.home {
  max-width: 1040px;
}

.page-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 1rem;
  margin-bottom: 1.25rem;
}

.page-header h1 {
  margin: 0;
  font-size: 1.35rem;
}

.page-header p {
  margin: 0.15rem 0 0;
  color: var(--muted);
  font-size: 0.88rem;
}

.session-badge {
  padding: 0.3rem 0.6rem;
  border-radius: 999px;
  background: var(--success-soft);
  color: var(--success);
  font-size: 0.76rem;
}

.recovery-hint {
  display: flex;
  align-items: center;
  gap: 0.65rem;
  flex-wrap: wrap;
  margin-bottom: 1rem;
  padding: 0.65rem 0.8rem;
  border: 1px solid #ecd2b3;
  border-radius: 8px;
  background: var(--warn-soft);
  color: #8a4f16;
  font-size: 0.82rem;
}

.recovery-hint a {
  margin-left: auto;
  padding: 0.35rem 0.6rem;
  border-radius: 6px;
  background: var(--warn);
  color: #fff;
  text-decoration: none;
}

.grid {
  display: grid;
  grid-template-columns: minmax(0, 1.35fr) minmax(0, 1fr);
  gap: 1rem;
}

@media (max-width: 900px) {
  .grid {
    grid-template-columns: 1fr;
  }
}

.card {
  background: #fff;
  border: 1px solid var(--border);
  border-radius: 12px;
  padding: 1.25rem;
}

.card h2 {
  margin: 0 0 0.6rem;
  font-size: 1rem;
}

.card p {
  color: var(--muted);
  font-size: 0.88rem;
}

.actions {
  display: flex;
  gap: 0.6rem;
  flex-wrap: wrap;
  margin-top: 1rem;
}

.actions a,
.actions button,
.section-head button,
.course-list a,
.error button,
.pagination button {
  padding: 0.45rem 0.8rem;
  border: 1px solid var(--border-strong);
  border-radius: 6px;
  background: #fff;
  color: var(--fg);
  text-decoration: none;
  cursor: pointer;
  font-size: 0.85rem;
}

.actions .primary {
  background: var(--accent);
  border-color: var(--accent);
  color: #fff;
}

.success {
  margin-top: 0.75rem;
  color: var(--success);
  font-size: 0.82rem;
}

.error {
  margin-top: 0.75rem;
  color: var(--danger);
  font-size: 0.82rem;
}

dl {
  margin: 0;
  display: grid;
  gap: 0.45rem;
}

dl div {
  display: flex;
  justify-content: space-between;
  gap: 0.75rem;
  border-bottom: 1px dashed var(--border);
  padding-bottom: 0.35rem;
  font-size: 0.84rem;
}

dt {
  color: var(--muted);
}

dd {
  margin: 0;
  text-align: right;
  word-break: break-all;
}

.my-courses {
  margin-top: 1rem;
}

.section-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 0.75rem;
  margin-bottom: 0.6rem;
}

.section-head h2 {
  margin-bottom: 0.15rem;
}

.section-head p {
  margin: 0;
  color: var(--muted);
  font-size: 0.8rem;
}

.course-list {
  display: flex;
  flex-direction: column;
  gap: 0.55rem;
}

.my-course {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 0.8rem;
  padding: 0.65rem 0.75rem;
  border: 1px solid var(--border);
  border-radius: 8px;
}

.course-main {
  min-width: 0;
}

.course-title-row {
  display: flex;
  align-items: center;
  gap: 0.5rem;
  flex-wrap: wrap;
}

.status {
  padding: 0.12rem 0.45rem;
  border-radius: 999px;
  background: var(--success-soft);
  color: var(--success);
  font-size: 0.7rem;
}

.status.offline {
  background: var(--danger-soft);
  color: var(--danger);
}

.meta {
  margin: 0.25rem 0 0;
  color: var(--muted);
  font-size: 0.8rem;
}

.offline-hint {
  margin: 0.25rem 0 0;
  color: var(--warn);
  font-size: 0.78rem;
}

#account {
  scroll-margin-top: 88px;
}

.hint {
  color: var(--muted);
  font-size: 0.84rem;
  margin: 0.2rem 0;
}

.pagination {
  display: flex;
  gap: 0.7rem;
  align-items: center;
  justify-content: center;
  margin-top: 0.8rem;
  font-size: 0.82rem;
}

.pagination button:disabled {
  opacity: 0.45;
  cursor: not-allowed;
}
</style>
