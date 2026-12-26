<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import {
  desktopState,
  loginAccount,
  mapAuthError,
  registerAccount
} from '../store'
import {
  hasErrors,
  validateLogin,
  validateRegister,
  type FieldErrors
} from '../validation'

const router = useRouter()

const tab = ref<'login' | 'register'>('login')
const form = reactive({ username: '', email: '', password: '' })
const errors = reactive<FieldErrors>({})
const submitting = ref(false)
const serverError = ref('')
const correlationId = ref('')

function resetFeedback(): void {
  errors.username = ''
  errors.email = ''
  errors.password = ''
  serverError.value = ''
  correlationId.value = ''
}

function switchTab(next: 'login' | 'register'): void {
  tab.value = next
  resetFeedback()
}

async function onLogin(): Promise<void> {
  resetFeedback()
  Object.assign(errors, validateLogin({ username: form.username, password: form.password }))
  if (hasErrors(errors)) {
    return
  }
  submitting.value = true
  try {
    const result = await loginAccount(form.username, form.password)
    if (result.ok) {
      await router.replace({ name: 'home' })
      return
    }
    serverError.value = mapAuthError(result.error, 'login')
    correlationId.value = result.error.correlationId ?? ''
  } finally {
    submitting.value = false
  }
}

async function onRegister(): Promise<void> {
  resetFeedback()
  Object.assign(
    errors,
    validateRegister({
      username: form.username,
      email: form.email,
      password: form.password
    })
  )
  if (hasErrors(errors)) {
    return
  }
  submitting.value = true
  try {
    const result = await registerAccount(form.username, form.email, form.password)
    if (result.ok) {
      await router.replace({ name: 'home' })
      return
    }
    serverError.value = mapAuthError(result.error, 'register')
    correlationId.value = result.error.correlationId ?? ''
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <div class="login-page">
    <section class="card">
      <header>
        <h1>学生登录</h1>
        <p>使用海大 MOOC 账号登录学习端；仅学生角色可进入学习首页。</p>
      </header>

      <div class="tabs" role="tablist">
        <button
          type="button"
          role="tab"
          data-testid="tab-login"
          :aria-selected="tab === 'login'"
          :class="{ active: tab === 'login' }"
          @click="switchTab('login')"
        >
          登录
        </button>
        <button
          type="button"
          role="tab"
          data-testid="tab-register"
          :aria-selected="tab === 'register'"
          :class="{ active: tab === 'register' }"
          @click="switchTab('register')"
        >
          注册
        </button>
      </div>

      <p v-if="desktopState.restoreError" class="notice" role="alert" data-testid="restore-error">
        {{ desktopState.restoreError }}
      </p>

      <form v-if="tab === 'login'" novalidate data-testid="login-form" @submit.prevent="onLogin">
        <label for="login-username">用户名</label>
        <input
          id="login-username"
          v-model="form.username"
          data-testid="login-username"
          autocomplete="username"
          placeholder="请输入用户名"
        />
        <p v-if="errors.username" class="field-error" role="alert">{{ errors.username }}</p>

        <label for="login-password">密码</label>
        <input
          id="login-password"
          v-model="form.password"
          data-testid="login-password"
          type="password"
          autocomplete="current-password"
          placeholder="请输入密码"
        />
        <p v-if="errors.password" class="field-error" role="alert">{{ errors.password }}</p>

        <p v-if="serverError" class="banner error" role="alert" data-testid="auth-error">
          {{ serverError }}
          <span v-if="correlationId">（关联号：{{ correlationId }}）</span>
        </p>

        <button type="submit" class="primary" :disabled="submitting" data-testid="login-submit">
          {{ submitting ? '登录中…' : '登录' }}
        </button>
      </form>

      <form v-else novalidate data-testid="register-form" @submit.prevent="onRegister">
        <label for="register-username">用户名</label>
        <input
          id="register-username"
          v-model="form.username"
          data-testid="register-username"
          autocomplete="username"
          placeholder="3-64 个字符"
        />
        <p v-if="errors.username" class="field-error" role="alert">{{ errors.username }}</p>

        <label for="register-email">邮箱</label>
        <input
          id="register-email"
          v-model="form.email"
          data-testid="register-email"
          type="email"
          autocomplete="email"
          placeholder="name@oceanmooc.local"
        />
        <p v-if="errors.email" class="field-error" role="alert">{{ errors.email }}</p>

        <label for="register-password">密码</label>
        <input
          id="register-password"
          v-model="form.password"
          data-testid="register-password"
          type="password"
          autocomplete="new-password"
          placeholder="8-72 个字符，UTF-8 ≤72 字节"
        />
        <p v-if="errors.password" class="field-error" role="alert">{{ errors.password }}</p>

        <p v-if="serverError" class="banner error" role="alert" data-testid="auth-error">
          {{ serverError }}
          <span v-if="correlationId">（关联号：{{ correlationId }}）</span>
        </p>

        <button type="submit" class="primary" :disabled="submitting" data-testid="register-submit">
          {{ submitting ? '注册中…' : '注册并进入学习' }}
        </button>
      </form>
    </section>
  </div>
</template>

<style scoped>
.login-page {
  width: 100%;
  min-height: 0;
  display: grid;
  place-items: center;
}

.card {
  width: min(430px, 100%);
  background: var(--surface);
  border: 1px solid var(--border);
  border-radius: var(--radius-lg);
  padding: 1.6rem;
  box-shadow: 0 16px 40px rgba(18, 51, 74, 0.09);
}

h1 {
  margin: 0;
  font-size: 1.2rem;
}

header p {
  margin: 0.3rem 0 1rem;
  color: var(--muted);
  font-size: 0.84rem;
}

.tabs {
  display: flex;
  gap: 0.35rem;
  margin-bottom: 1rem;
  background: #edf2f5;
  padding: 0.25rem;
  border-radius: 8px;
}

.tabs button {
  flex: 1;
  border: 0;
  padding: 0.42rem;
  border-radius: 6px;
  background: transparent;
  color: var(--muted);
  cursor: pointer;
}

.tabs button.active {
  background: #fff;
  color: var(--accent);
  font-weight: 600;
  box-shadow: 0 1px 3px rgba(15, 23, 42, 0.1);
}

form {
  display: flex;
  flex-direction: column;
}

label {
  font-size: 0.85rem;
  font-weight: 600;
  margin-bottom: 0.25rem;
}

input {
  padding: 0.55rem 0.65rem;
  border: 1px solid var(--border-strong);
  border-radius: 6px;
  margin-bottom: 0.25rem;
}

input:focus {
  outline: 2px solid rgba(20, 124, 137, 0.35);
  outline-offset: 1px;
  border-color: var(--accent);
}

.field-error {
  color: var(--danger);
  font-size: 0.78rem;
  margin: 0 0 0.6rem;
}

.notice,
.banner {
  padding: 0.55rem 0.7rem;
  border-radius: 7px;
  font-size: 0.82rem;
  margin: 0 0 0.75rem;
}

.notice {
  background: var(--accent-soft);
  color: var(--accent-strong);
}

.banner.error {
  background: var(--danger-soft);
  border: 1px solid #efc8c2;
  color: var(--danger);
}

.primary {
  min-height: 42px;
  margin-top: 0.6rem;
  padding: 0.6rem;
  border: 0;
  border-radius: var(--radius-sm);
  background: var(--accent);
  color: #fff;
  font-weight: 600;
  cursor: pointer;
}

.primary:hover:not(:disabled) {
  background: var(--accent-strong);
}

.primary:disabled {
  background: #93b4b9;
  cursor: wait;
}
</style>
