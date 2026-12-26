<script setup lang="ts">
import { computed } from 'vue'
import { RouterLink } from 'vue-router'
import { authState, resolveLandingPath } from '../stores/auth'

const homePath = computed(() =>
  authState.profile ? resolveLandingPath(authState.profile.roles) : '/login'
)
</script>

<template>
  <div class="forbidden-page">
    <div class="panel" role="alert">
      <span class="code">403</span>
      <h1>无权访问该工作台</h1>
      <p>当前账号的角色不允许访问此页面，页面不会展示或请求该工作台的数据。</p>
      <p v-if="authState.profile" class="current">
        当前账号：{{ authState.profile.displayName }}（{{ authState.profile.roles.join(' / ') }}）
      </p>
      <div class="actions">
        <RouterLink :to="homePath" class="primary">
          {{ authState.profile ? '返回我的工作台' : '前往登录' }}
        </RouterLink>
        <RouterLink v-if="authState.profile" to="/login" class="secondary">重新登录</RouterLink>
      </div>
    </div>
  </div>
</template>

<style scoped>
.forbidden-page {
  min-height: 100vh;
  display: grid;
  place-items: center;
  padding: 2rem 1rem;
  background: var(--bg);
}

.panel {
  width: min(480px, 100%);
  background: var(--surface);
  border: 1px solid #efc8c2;
  border-radius: var(--radius-lg);
  padding: 1.75rem;
  text-align: center;
  box-shadow: var(--shadow);
}

.code {
  display: inline-block;
  font-size: 2rem;
  font-weight: 700;
  color: var(--danger);
}

h1 {
  margin: 0.25rem 0 0.6rem;
  font-size: 1.2rem;
}

p {
  margin: 0 0 0.5rem;
  color: var(--muted);
  font-size: 0.9rem;
}

.current {
  color: var(--muted);
  font-size: 0.82rem;
}

.actions {
  margin-top: 1.1rem;
  display: flex;
  justify-content: center;
  gap: 0.75rem;
  flex-wrap: wrap;
}

.primary,
.secondary {
  min-height: 38px;
  display: inline-flex;
  align-items: center;
  padding: 0.45rem 0.9rem;
  border-radius: var(--radius-sm);
  text-decoration: none;
  font-size: 0.88rem;
}

.primary {
  background: var(--accent);
  color: #fff;
}

.secondary {
  border: 1px solid var(--border-strong);
  color: var(--fg);
}
</style>
