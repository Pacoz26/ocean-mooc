import { beforeEach, describe, expect, it, vi } from 'vitest'
import {
  desktopState,
  loginAccount,
  logoutAccount,
  mapAuthError,
  refreshIdentity,
  registerAccount,
  restoreSession
} from '../renderer/src/store'
import type { BridgeResult, UserProfile } from '../renderer/src/api'

const student: UserProfile = {
  id: 2,
  username: 'student',
  email: 'student@oceanmooc.local',
  role: 'STUDENT',
  displayName: 'student',
  roles: ['STUDENT']
}

function ok<T>(data: T): BridgeResult<T> {
  return { ok: true, data }
}

function fail<T>(status: number, code: string, message: string): BridgeResult<T> {
  return { ok: false, error: { status, code, message } }
}

function installBridge(overrides: Partial<Window['oceanApi']> = {}): void {
  window.oceanApi = {
    app: { getInfo: vi.fn() },
    auth: {
      login: vi.fn().mockResolvedValue(ok(student)),
      register: vi.fn().mockResolvedValue(ok(student)),
      me: vi.fn().mockResolvedValue(ok(student)),
      restore: vi.fn().mockResolvedValue(ok(student)),
      logout: vi.fn().mockResolvedValue(ok(null))
    },
    player: { getConfig: vi.fn() },
    ...overrides
  } as unknown as Window['oceanApi']
}

describe('desktop renderer store', () => {
  beforeEach(() => {
    desktopState.profile = null
    desktopState.initialized = false
    desktopState.restoring = false
    desktopState.restoreError = ''
    desktopState.info = null
    delete window.oceanApi
  })

  it('logs in a student and exposes the profile', async () => {
    installBridge()
    const result = await loginAccount('student', 'Student@12345')
    expect(result.ok).toBe(true)
    expect(desktopState.profile?.username).toBe('student')
    expect(desktopState.restoreError).toBe('')
  })

  it('registers a student and enters the home state', async () => {
    installBridge()
    const result = await registerAccount('newstudent', 'new@oceanmooc.local', 'NewStudent@12345')
    expect(result.ok).toBe(true)
    expect(desktopState.profile?.roles).toEqual(['STUDENT'])
    expect(window.oceanApi?.auth.register).toHaveBeenCalledWith({
      username: 'newstudent',
      email: 'new@oceanmooc.local',
      password: 'NewStudent@12345'
    })
  })

  it('restores a stored session through the main bridge', async () => {
    installBridge()
    await restoreSession()
    expect(desktopState.profile?.username).toBe('student')
    expect(desktopState.initialized).toBe(true)
    expect(desktopState.restoreError).toBe('')
  })

  it('clears the cached profile when a stored session is disabled (401)', async () => {
    desktopState.profile = student
    installBridge({
      auth: {
        login: vi.fn(),
        register: vi.fn(),
        me: vi.fn().mockResolvedValue(fail(401, 'AUTH_UNAUTHORIZED', 'Authentication required')),
        restore: vi.fn(),
        logout: vi.fn().mockResolvedValue(ok(null))
      } as unknown as NonNullable<Window['oceanApi']>['auth']
    } as Partial<NonNullable<Window['oceanApi']>>)

    const result = await refreshIdentity()
    expect(result.ok).toBe(false)
    expect(desktopState.profile).toBeNull()
    expect(desktopState.restoreError).toContain('重新登录')
  })

  it('clears profile on logout', async () => {
    desktopState.profile = student
    installBridge()
    await logoutAccount()
    expect(desktopState.profile).toBeNull()
    expect(window.oceanApi?.auth.logout).toHaveBeenCalledTimes(1)
  })

  it('maps 409 email conflicts and non-student/Credential errors for the UI', () => {
    expect(mapAuthError({ status: 409, code: 'AUTH_EMAIL_TAKEN', message: 'Email is already registered' }, 'register')).toBe('该邮箱已注册')
    expect(mapAuthError({ status: 401, code: 'AUTH_BAD_CREDENTIALS', message: 'Invalid username or password' }, 'login')).toBe('用户名或密码错误')
    expect(mapAuthError({ status: 403, code: 'DESKTOP_STUDENT_ONLY', message: 'blocked' }, 'login')).toContain('仅学生账号')
    expect(mapAuthError({ status: 500, code: 'INTERNAL_ERROR', message: '服务暂时不可用', correlationId: 'cid-1' }, 'login')).toContain('cid-1')
  })
})
