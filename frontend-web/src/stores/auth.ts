import { reactive } from 'vue'
import { loginApi, meApi } from '../api/auth'
import { ApiError } from '../api/http'
import type { Role, UserProfile } from '../api/types'

const TOKEN_KEY = 'ocean-mooc-web-token'

export interface AuthState {
  token: string
  profile: UserProfile | null
  sessionChecked: boolean
  restoring: boolean
  restoringError: string
}

export interface LoginOutcome {
  studentOnly: boolean
  target: string
}

export const authState = reactive<AuthState>({
  token: readStoredToken(),
  profile: null,
  sessionChecked: false,
  restoring: false,
  restoringError: ''
})

function readStoredToken(): string {
  try {
    return window.sessionStorage.getItem(TOKEN_KEY) ?? ''
  } catch {
    return ''
  }
}

function writeStoredToken(token: string): void {
  try {
    if (token) {
      window.sessionStorage.setItem(TOKEN_KEY, token)
    } else {
      window.sessionStorage.removeItem(TOKEN_KEY)
    }
  } catch {
    // Session storage can be unavailable (private mode); the in-memory token still works.
  }
}

function setSession(token: string, profile: UserProfile): void {
  authState.token = token
  authState.profile = profile
  authState.sessionChecked = true
  authState.restoring = false
  authState.restoringError = ''
  writeStoredToken(token)
}

export function clearSession(): void {
  authState.token = ''
  authState.profile = null
  authState.sessionChecked = true
  authState.restoring = false
  authState.restoringError = ''
  writeStoredToken('')
}

export function hasWebAccess(roles: Role[]): boolean {
  return roles.includes('ADMIN') || roles.includes('TEACHER')
}

export function resolveLandingPath(roles: Role[]): string {
  const admin = roles.includes('ADMIN')
  const teacher = roles.includes('TEACHER')
  if (admin && teacher) {
    return '/select-workspace'
  }
  if (admin) {
    return '/admin'
  }
  if (teacher) {
    return '/teacher'
  }
  return '/forbidden'
}

export function canAccessWorkspace(required: Role, roles: Role[] | undefined = authState.profile?.roles): boolean {
  return Boolean(roles?.includes(required))
}

/**
 * Only accepts a redirect target the logged-in profile is actually allowed to open.
 */
export function resolveSafeRedirect(requested: unknown, roles: Role[]): string {
  const landing = resolveLandingPath(roles)
  if (typeof requested !== 'string' || !requested.startsWith('/') || requested.startsWith('//')) {
    return landing
  }
  const path = requested.split('?')[0]
  const allowAdmin = roles.includes('ADMIN')
  const allowTeacher = roles.includes('TEACHER')
  if ((path === '/admin' || path.startsWith('/admin/')) && allowAdmin) {
    return path
  }
  if ((path === '/teacher' || path.startsWith('/teacher/')) && allowTeacher) {
    return path
  }
  if (path === '/select-workspace' && allowAdmin && allowTeacher) {
    return '/select-workspace'
  }
  return landing
}

export async function login(username: string, password: string): Promise<LoginOutcome> {
  const response = await loginApi(username, password)
  const { accessToken, profile } = response
  if (!hasWebAccess(profile.roles)) {
    clearSession()
    return { studentOnly: true, target: '/login' }
  }
  setSession(accessToken, profile)
  return { studentOnly: false, target: resolveLandingPath(profile.roles) }
}

export async function restoreSession(): Promise<UserProfile | null> {
  authState.sessionChecked = true
  if (authState.profile) {
    return authState.profile
  }
  if (!authState.token) {
    authState.restoring = false
    authState.restoringError = ''
    return null
  }
  authState.restoring = true
  authState.restoringError = ''
  try {
    const profile = await meApi(authState.token)
    if (!hasWebAccess(profile.roles)) {
      clearSession()
      return null
    }
    authState.profile = profile
    authState.restoring = false
    return profile
  } catch (error) {
    authState.restoring = false
    if (error instanceof ApiError && error.status === 401) {
      clearSession()
      authState.restoringError = '登录状态已失效，请重新登录'
      authState.sessionChecked = true
    } else {
      authState.restoringError = error instanceof Error ? error.message : '无法恢复会话，请重试'
    }
    return null
  }
}

export async function refreshProfile(): Promise<UserProfile | null> {
  if (!authState.token) {
    return null
  }
  try {
    const profile = await meApi(authState.token)
    if (!hasWebAccess(profile.roles)) {
      clearSession()
      return null
    }
    authState.profile = profile
    return profile
  } catch (error) {
    if (error instanceof ApiError && error.status === 401) {
      clearSession()
      authState.restoringError = '登录状态已失效，请重新登录'
    }
    return null
  }
}

export function logout(): void {
  clearSession()
}
