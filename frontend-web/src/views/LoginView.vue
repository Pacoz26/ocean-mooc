<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import AppErrorBanner from '../components/AppErrorBanner.vue'
import AppFormField from '../components/AppFormField.vue'
import TestDataBanner from '../components/TestDataBanner.vue'
import { ApiError } from '../api/http'
import {
  authState,
  login,
  resolveLandingPath,
  resolveSafeRedirect,
  restoreSession
} from '../stores/auth'

const router = useRouter()
const route = useRoute()

const form = reactive({ username: '', password: '' })
const fieldErrors = reactive({ username: '', password: '' })
const submitting = ref(false)
const errorMessage = ref('')
const correlationId = ref('')
const studentOnly = ref(false)
const retryingRestore = ref(false)

const expiredNotice = computed(
  () => route.query.reason === 'expired' || Boolean(authState.restoringError)
)
const restoreFailure = computed(() =>
  authState.token && !authState.profile && authState.restoringError ? authState.restoringError : ''
)

function validate(): boolean {
  fieldErrors.username = form.username.trim().length === 0 ? '请输入用户名' : ''
  // Passwords are never trimmed; only check for an empty value.
  fieldErrors.password = form.password.length === 0 ? '请输入密码' : ''
  return !fieldErrors.username && !fieldErrors.password
}

async function onSubmit(): Promise<void> {
  errorMessage.value = ''
  correlationId.value = ''
  studentOnly.value = false
  if (!validate()) {
    return
  }
  submitting.value = true
  try {
    const outcome = await login(form.username, form.password)
    if (outcome.studentOnly) {
      studentOnly.value = true
      form.password = ''
      return
    }
    const requested = Array.isArray(route.query.redirect)
      ? route.query.redirect[0]
      : route.query.redirect
    const target = resolveSafeRedirect(requested, authState.profile?.roles ?? [])
    await router.replace(target)
  } catch (error) {
    if (error instanceof ApiError) {
      correlationId.value = error.correlationId ?? ''
      if (error.status === 401 && error.code === 'AUTH_BAD_CREDENTIALS') {
        errorMessage.value = '用户名或密码错误'
      } else if (error.status === 0) {
        errorMessage.value = error.message
      } else if (error.status === 403) {
        errorMessage.value =
          error.code === 'AUTH_FORBIDDEN'
            ? '当前账号无权访问 Web 工作台'
            : '登录请求被服务器拒绝(403)，请检查账号角色或后端 CORS 来源白名单配置。'
      } else {
        errorMessage.value = error.message || '登录失败，请重试'
      }
    } else {
      errorMessage.value = '登录失败，请重试'
    }
  } finally {
    submitting.value = false
  }
}

async function onRetryRestore(): Promise<void> {
  retryingRestore.value = true
  try {
    const profile = await restoreSession()
    if (profile) {
      await router.replace(resolveLandingPath(profile.roles))
    }
  } finally {
    retryingRestore.value = false
  }
}
</script>

<template>
  <div class="login-page">
    <TestDataBanner />
    <div class="panel">
      <header>
        <span class="mark">海</span>
        <div>
          <h1>海大 MOOC</h1>
          <p>教师与管理端登录</p>
        </div>
      </header>

      <p v-if="expiredNotice" class="notice" role="status">
        登录状态已失效或会话已过期，请重新登录。
      </p>

      <AppErrorBanner
        v-if="restoreFailure"
        :message="restoreFailure"
        retry-label="重试恢复会话"
        @retry="onRetryRestore"
      />
      <p v-if="retryingRestore" class="hint">正在恢复会话…</p>

      <form novalidate @submit.prevent="onSubmit">
        <AppFormField field-id="login-username" label="用户名" :error="fieldErrors.username" required>
          <input
            id="login-username"
            v-model="form.username"
            name="username"
            autocomplete="username"
            placeholder="请输入用户名"
            :aria-invalid="Boolean(fieldErrors.username)"
          />
        </AppFormField>

        <AppFormField field-id="login-password" label="密码" :error="fieldErrors.password" required>
          <input
            id="login-password"
            v-model="form.password"
            name="password"
            type="password"
            autocomplete="current-password"
            placeholder="请输入密码"
            :aria-invalid="Boolean(fieldErrors.password)"
          />
        </AppFormField>

        <AppErrorBanner
          v-if="errorMessage"
          :message="errorMessage"
          :correlation-id="correlationId || undefined"
          retry-label="重试登录"
          @retry="onSubmit"
        />

        <div v-if="studentOnly" class="student-only" role="status">
          <strong>学生账号请使用桌面端</strong>
          <p>教师与管理端仅对教师、管理员角色开放。请打开 Ocean MOOC Windows 客户端完成登录与学习。</p>
        </div>

        <button class="submit" type="submit" :disabled="submitting">
          {{ submitting ? '登录中…' : '登录' }}
        </button>
      </form>

      <p class="footnote">账号由受控流程建立；遇到权限问题请联系管理员。</p>
    </div>
  </div>
</template>

<style scoped>
.login-page {
  min-height: 100vh;
  display: grid;
  place-items: center;
  padding: 2rem 1rem;
  background: linear-gradient(135deg, #e7f2f4 0%, var(--bg) 55%, #eaf3ef 100%);
}

.panel {
  width: min(430px, 100%);
  background: var(--surface);
  border: 1px solid var(--border);
  border-radius: var(--radius-lg);
  padding: 1.75rem;
  box-shadow: 0 18px 45px rgba(18, 51, 74, 0.1);
}

header {
  display: flex;
  align-items: center;
  gap: 0.85rem;
  margin-bottom: 1.25rem;
}

.mark {
  display: grid;
  place-items: center;
  width: 42px;
  height: 42px;
  border-radius: 11px;
  background: var(--accent);
  color: #fff;
  font-weight: 700;
  font-size: 1.15rem;
}

h1 {
  margin: 0;
  font-size: 1.3rem;
}

header p {
  margin: 0.15rem 0 0;
  color: var(--muted);
  font-size: 0.85rem;
}

.notice {
  padding: 0.6rem 0.75rem;
  border-radius: var(--radius-sm);
  background: var(--accent-soft);
  color: var(--accent-strong);
  font-size: 0.85rem;
}

.student-only {
  padding: 0.75rem 0.85rem;
  border-radius: var(--radius-sm);
  background: var(--warn-soft);
  border: 1px solid #ecd2b3;
  color: #8a4f16;
  margin-bottom: 1rem;
  font-size: 0.86rem;
}

.student-only p {
  margin: 0.25rem 0 0;
}

.submit {
  width: 100%;
  min-height: 42px;
  padding: 0.65rem;
  border: 0;
  border-radius: var(--radius-sm);
  background: var(--accent);
  color: #fff;
  font-weight: 600;
  cursor: pointer;
}

.submit:hover:not(:disabled) {
  background: var(--accent-strong);
}

.submit:disabled {
  background: #93b4b9;
  cursor: wait;
}

.footnote {
  margin: 1.1rem 0 0;
  text-align: center;
  color: #8396a4;
  font-size: 0.78rem;
}

.hint {
  color: var(--muted);
  font-size: 0.84rem;
}
</style>
