<script setup lang="ts">
import { computed, ref } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import { authState, logout } from '../stores/auth'

const router = useRouter()
const loggingOut = ref(false)
const roles = computed(() => authState.profile?.roles ?? [])

async function onLogout(): Promise<void> {
  loggingOut.value = true
  logout()
  await router.replace({ name: 'login' })
  loggingOut.value = false
}
</script>

<template>
  <div class="select-page">
    <div class="panel">
      <h1>选择工作台</h1>
      <p class="who">
        {{ authState.profile?.displayName }}（{{ authState.profile?.username }}）拥有多个 Web 角色：
        {{ roles.join(' / ') }}
      </p>
      <div class="choices">
        <RouterLink v-if="roles.includes('TEACHER')" to="/teacher" class="choice">
          <strong>教师工作台</strong>
          <span>课程、章节、出题与学情</span>
        </RouterLink>
        <RouterLink v-if="roles.includes('ADMIN')" to="/admin" class="choice">
          <strong>管理员工作台</strong>
          <span>分类、审核、用户与操作日志</span>
        </RouterLink>
      </div>
      <button type="button" :disabled="loggingOut" @click="onLogout">退出登录</button>
    </div>
  </div>
</template>

<style scoped>
.select-page {
  min-height: 100vh;
  display: grid;
  place-items: center;
  padding: 2rem 1rem;
}

.panel {
  width: min(560px, 100%);
  background: var(--surface);
  border: 1px solid var(--border);
  border-radius: var(--radius-lg);
  padding: 1.75rem;
  box-shadow: var(--shadow);
}

h1 {
  margin: 0 0 0.5rem;
  font-size: 1.3rem;
}

.who {
  margin: 0 0 1.25rem;
  color: var(--muted);
  font-size: 0.9rem;
}

.choices {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(200px, 1fr));
  gap: 0.9rem;
  margin-bottom: 1.25rem;
}

.choice {
  display: flex;
  flex-direction: column;
  gap: 0.3rem;
  padding: 1rem;
  border: 1px solid var(--border-strong);
  border-radius: 10px;
  text-decoration: none;
  color: inherit;
}

.choice:hover {
  border-color: var(--accent);
  background: var(--accent-soft);
}

.choice strong {
  color: var(--accent-strong);
}

.choice span {
  color: var(--muted);
  font-size: 0.82rem;
}

button {
  padding: 0.45rem 0.85rem;
  border: 1px solid #cbd5e1;
  border-radius: 6px;
  background: #fff;
  cursor: pointer;
}
</style>
