<script setup lang="ts">
import { computed, ref } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import AppErrorBanner from './AppErrorBanner.vue'
import { authState, refreshProfile } from '../stores/auth'

const props = defineProps<{
  workspace: 'teacher' | 'admin'
  heading: string
  description: string
  modules: Array<{ label: string; to: string; description: string }>
}>()

const router = useRouter()
const refreshing = ref(false)
const refreshedAt = ref('')
const failed = ref(false)

const profile = computed(() => authState.profile)

async function onRefreshIdentity(): Promise<void> {
  refreshing.value = true
  failed.value = false
  try {
    const profileValue = await refreshProfile()
    if (!profileValue) {
      await router.replace({ name: 'login', query: { reason: 'expired' } })
      return
    }
    refreshedAt.value = new Date().toLocaleTimeString('zh-CN', { hour12: false })
  } catch {
    failed.value = true
  } finally {
    refreshing.value = false
  }
}
</script>

<template>
  <section class="summary">
    <div class="card intro">
      <div class="intro-head">
        <div>
          <h2>{{ props.heading }}</h2>
          <p>{{ props.description }}</p>
        </div>
        <span class="workspace-pill">{{ props.workspace === 'admin' ? '管理员' : '教师' }}端</span>
      </div>
      <div class="module-grid" aria-label="已实现功能入口">
        <RouterLink
          v-for="module in props.modules"
          :key="module.label"
          :to="module.to"
          class="module-card"
        >
          <strong>{{ module.label }}</strong>
          <span>{{ module.description }}</span>
        </RouterLink>
      </div>
    </div>

    <div class="card account-card">
      <div class="account-head">
        <h3>当前身份</h3>
        <button type="button" :disabled="refreshing" data-testid="refresh-identity" @click="onRefreshIdentity">
          {{ refreshing ? '刷新中…' : '刷新身份' }}
        </button>
      </div>
      <dl v-if="profile">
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
          <dt>主角色（兼容字段）</dt>
          <dd data-testid="profile-role">{{ profile.role }}</dd>
        </div>
        <div>
          <dt>已授权角色</dt>
          <dd data-testid="profile-roles">{{ profile.roles.join(' / ') }}</dd>
        </div>
      </dl>
      <AppErrorBanner
        v-if="failed"
        message="刷新身份失败，请检查网络后重试"
        retry-label="重试刷新"
        @retry="onRefreshIdentity"
      />
      <span v-if="refreshedAt" class="refreshed" role="status" data-testid="refresh-message">
        已于 {{ refreshedAt }} 从 /api/auth/me 确认
      </span>
    </div>
  </section>
</template>

<style scoped>
.summary {
  display: grid;
  grid-template-columns: minmax(0, 1.55fr) minmax(280px, 1fr);
  gap: 16px;
  align-items: start;
}

@media (max-width: 920px) {
  .summary {
    grid-template-columns: 1fr;
  }
}

.card {
  background: var(--surface);
  border: 1px solid var(--border);
  border-radius: var(--radius);
  box-shadow: var(--shadow);
  padding: 18px 20px;
}

.intro-head {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  align-items: flex-start;
}

.intro h2 {
  margin: 0 0 4px;
  font-size: 1.25rem;
}

.intro p {
  margin: 0;
  color: var(--muted);
  font-size: 0.88rem;
}

.workspace-pill {
  padding: 0.18rem 0.65rem;
  border-radius: 999px;
  background: var(--accent-soft);
  color: var(--accent-strong);
  font-size: 0.76rem;
  font-weight: 600;
  white-space: nowrap;
}

.module-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(180px, 1fr));
  gap: 10px;
  margin-top: 16px;
}

.module-card {
  display: flex;
  flex-direction: column;
  gap: 3px;
  padding: 12px;
  border: 1px solid var(--border);
  border-radius: 8px;
  background: #f8fbfc;
  color: inherit;
  text-decoration: none;
}

.module-card:hover {
  border-color: #a8cdd1;
  background: var(--accent-soft);
  color: inherit;
}

.module-card strong {
  color: #234252;
  font-size: 0.9rem;
}

.module-card span {
  color: var(--muted);
  font-size: 0.78rem;
  line-height: 1.45;
}

.account-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
  margin-bottom: 10px;
}

.account-card h3 {
  margin: 0;
  font-size: 1rem;
}

.account-head button {
  min-height: 34px;
  padding: 0.35rem 0.65rem;
  border: 1px solid var(--border-strong);
  border-radius: var(--radius-sm);
  background: #fff;
  cursor: pointer;
  font-size: 0.8rem;
}

.account-head button:hover:not(:disabled) {
  border-color: #9cb8c2;
  background: #f6fafb;
}

dl {
  margin: 0 0 10px;
  display: grid;
  gap: 8px;
}

dl div {
  display: flex;
  justify-content: space-between;
  gap: 1rem;
  font-size: 0.84rem;
  border-bottom: 1px dashed var(--border);
  padding-bottom: 6px;
}

dt {
  color: var(--muted);
  white-space: nowrap;
}

dd {
  margin: 0;
  text-align: right;
  word-break: break-all;
}

.refreshed {
  color: var(--success);
  font-size: 0.78rem;
}
</style>
