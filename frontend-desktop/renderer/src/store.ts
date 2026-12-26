import { reactive } from 'vue'
import * as api from './api'
import type { AppInfo, BridgeError, BridgeResult, UserProfile } from './api'
import { flushLearningProgress } from './progressSync'
import { clearAccountRecovery } from './recoveryCache'

export interface DesktopState {
  profile: UserProfile | null
  info: AppInfo | null
  initialized: boolean
  restoring: boolean
  restoreError: string
}

export const desktopState = reactive<DesktopState>({
  profile: null,
  info: null,
  initialized: false,
  restoring: false,
  restoreError: ''
})

function ensureStudent(profile: UserProfile): UserProfile | null {
  return profile.roles.includes('STUDENT') ? profile : null
}

export async function loadAppInfo(): Promise<void> {
  const result = await api.appInfo()
  if (result.ok) {
    desktopState.info = result.data
  }
}

export async function restoreSession(): Promise<void> {
  desktopState.restoring = true
  desktopState.restoreError = ''
  try {
    const result = await api.restore()
    if (result.ok) {
      if (result.data) {
        const studentProfile = ensureStudent(result.data)
        if (studentProfile) {
          desktopState.profile = studentProfile
        } else {
          await api.logout()
          desktopState.profile = null
          desktopState.restoreError = '仅学生账号可使用桌面学习端，请使用 Web 端登录'
        }
      }
    } else if (result.error.status !== 401) {
      desktopState.restoreError = result.error.message
    }
  } finally {
    desktopState.restoring = false
    desktopState.initialized = true
  }
}

export async function loginAccount(
  username: string,
  password: string
): Promise<BridgeResult<UserProfile>> {
  const result = await api.login({ username, password })
  if (result.ok) {
    desktopState.profile = result.data
    desktopState.restoreError = ''
  }
  return result
}

export async function registerAccount(
  username: string,
  email: string,
  password: string
): Promise<BridgeResult<UserProfile>> {
  const result = await api.register({ username, email, password })
  if (result.ok) {
    desktopState.profile = result.data
    desktopState.restoreError = ''
  }
  return result
}

export async function refreshIdentity(): Promise<BridgeResult<UserProfile>> {
  const result = await api.me()
  if (result.ok) {
    desktopState.profile = result.data
  } else if (result.error.status === 401) {
    desktopState.profile = null
    desktopState.restoreError = '登录状态已失效，请重新登录'
  }
  return result
}

export async function logoutAccount(): Promise<void> {
  const accountId = desktopState.profile?.id
  if (accountId) {
    await flushLearningProgress()
    clearAccountRecovery(accountId)
  }
  await api.logout()
  desktopState.profile = null
}

export function mapAuthError(error: BridgeError, mode: 'login' | 'register'): string {
  if (error.status === 401 && error.code === 'AUTH_BAD_CREDENTIALS') {
    return '用户名或密码错误'
  }
  if (error.status === 401) {
    return '登录状态已失效，请重新登录'
  }
  if (error.status === 403 && error.code === 'DESKTOP_STUDENT_ONLY') {
    return '仅学生账号可使用桌面学习端，请使用 Web 端登录'
  }
  if (error.status === 409) {
    if (error.code === 'AUTH_EMAIL_TAKEN') {
      return '该邮箱已注册'
    }
    if (error.code === 'AUTH_USERNAME_TAKEN') {
      return '该用户名已被使用'
    }
    return '注册信息已存在'
  }
  if (error.status === 400 && error.code === 'VALIDATION_ERROR') {
    return error.message || (mode === 'login' ? '登录信息格式不正确' : '注册信息格式不正确')
  }
  if (error.status === 400) {
    return error.message || '请求参数格式不正确'
  }
  if (error.status === 0) {
    return error.message
  }
  if (error.status >= 500) {
    return error.correlationId
      ? `${error.message}（关联号：${error.correlationId}）`
      : error.message
  }
  return error.message || '操作失败，请重试'
}
