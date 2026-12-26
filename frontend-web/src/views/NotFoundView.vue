<script setup lang="ts">
import { RouterLink } from 'vue-router'
</script>

<template>
  <div class="not-found">
    <div class="panel">
      <span class="code">404</span>
      <h1>页面不存在</h1>
      <p>请检查链接是否正确，或返回登录页。</p>
      <RouterLink to="/login">返回登录</RouterLink>
    </div>
  </div>
</template>

<style scoped>
.not-found {
  min-height: 100vh;
  display: grid;
  place-items: center;
  padding: 2rem 1rem;
  background: var(--bg);
}

.panel {
  width: min(420px, 100%);
  background: var(--surface);
  border: 1px solid var(--border);
  border-radius: var(--radius-lg);
  padding: 1.75rem;
  text-align: center;
  box-shadow: var(--shadow);
}

.code {
  font-size: 2rem;
  font-weight: 700;
  color: var(--muted);
}

h1 {
  margin: 0.25rem 0 0.5rem;
  font-size: 1.2rem;
}

p {
  color: var(--muted);
  font-size: 0.9rem;
}
</style>
