import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '../src/api/http'
import type { AuthResponse, UserProfile } from '../src/api/types'
import {
  authState,
  clearSession,
  login,
  logout,
  refreshProfile,
  resolveLandingPath,
  resolveSafeRedirect,
  restoreSession
} from '../src/stores/auth'

function okResponse(data: unknown): Response {
  return {
    ok: true,
    status: 200,
    headers: new Headers(),
    json: async () => ({
      code: 'OK',
      message: 'success',
      data,
      timestamp: '2026-12-22T00:00:00Z'
    })
  } as unknown as Response
}

function errorResponse(status: number, code: string, message: string): Response {
  return {
    ok: false,
    status,
    headers: new Headers(),
    json: async () => ({ code, message, data: null, timestamp: '2026-12-22T00:00:00Z' })
  } as unknown as Response
}

function profile(overrides: Partial<UserProfile> = {}): UserProfile {
  return {
    id: 1,
    username: 'teacher',
    email: 'teacher@oceanmooc.local',
    role: 'TEACHER',
    displayName: 'teacher',
    roles: ['TEACHER'],
    ...overrides
  }
}

describe('auth store', () => {
  beforeEach(() => {
    sessionStorage.clear()
    clearSession()
  })

  afterEach(() => {
    vi.unstubAllGlobals()
    sessionStorage.clear()
  })

  it('logs in a teacher, stores the token in this tab, and lands on /teacher', async () => {
    const payload: AuthResponse = { accessToken: 'teacher-token', profile: profile() }
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(okResponse(payload)))

    const outcome = await login('teacher', 'Teacher@12345')

    expect(outcome).toEqual({ studentOnly: false, target: '/teacher' })
    expect(authState.token).toBe('teacher-token')
    expect(authState.profile?.displayName).toBe('teacher')
    expect(sessionStorage.getItem('ocean-mooc-web-token')).toBe('teacher-token')
  })

  it('routes an admin to /admin and a dual-role user to workspace selection', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn().mockResolvedValue(
        okResponse({
          accessToken: 'admin-token',
          profile: profile({ username: 'admin', role: 'ADMIN', roles: ['ADMIN'] })
        })
      )
    )
    expect((await login('admin', 'Admin@12345')).target).toBe('/admin')

    clearSession()
    vi.stubGlobal(
      'fetch',
      vi.fn().mockResolvedValue(
        okResponse({
          accessToken: 'dual-token',
          profile: profile({ roles: ['STUDENT', 'TEACHER', 'ADMIN'] })
        })
      )
    )
    expect((await login('dual', 'Dual@12345')).target).toBe('/select-workspace')
  })

  it('shows desktop-only outcome for a student-only account and stores nothing', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn().mockResolvedValue(
        okResponse({
          accessToken: 'student-token',
          profile: profile({ username: 'student', role: 'STUDENT', roles: ['STUDENT'] })
        })
      )
    )

    const outcome = await login('student', 'Student@12345')

    expect(outcome.studentOnly).toBe(true)
    expect(authState.token).toBe('')
    expect(authState.profile).toBeNull()
    expect(sessionStorage.getItem('ocean-mooc-web-token')).toBeNull()
  })

  it('restores session via /api/auth/me and clears it on 401', async () => {
    sessionStorage.setItem('ocean-mooc-web-token', 'stored-token')
    authState.token = 'stored-token'
    authState.sessionChecked = false
    const fetchMock = vi.fn().mockResolvedValue(okResponse(profile()))
    vi.stubGlobal('fetch', fetchMock)

    const restored = await restoreSession()
    expect(restored?.username).toBe('teacher')
    expect(fetchMock.mock.calls[0][0]).toContain('/api/auth/me')

    clearSession()
    sessionStorage.setItem('ocean-mooc-web-token', 'expired-token')
    authState.token = 'expired-token'
    authState.sessionChecked = false
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(errorResponse(401, 'AUTH_UNAUTHORIZED', 'Authentication required')))

    const expired = await restoreSession()
    expect(expired).toBeNull()
    expect(authState.token).toBe('')
    expect(authState.restoringError).toContain('重新登录')
    expect(sessionStorage.getItem('ocean-mooc-web-token')).toBeNull()
  })

  it('keeps the stored token on a network restore failure so the user can retry', async () => {
    sessionStorage.setItem('ocean-mooc-web-token', 'stored-token')
    authState.token = 'stored-token'
    authState.sessionChecked = false
    vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new TypeError('offline')))

    const restored = await restoreSession()

    expect(restored).toBeNull()
    expect(authState.token).toBe('stored-token')
    expect(authState.restoringError).toBeTruthy()
  })

  it('clears session on logout and after a 401 refresh', async () => {
    sessionStorage.setItem('ocean-mooc-web-token', 'token')
    authState.token = 'token'
    authState.profile = profile()
    logout()
    expect(authState.profile).toBeNull()
    expect(sessionStorage.getItem('ocean-mooc-web-token')).toBeNull()

    authState.token = 'token'
    authState.profile = profile()
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(errorResponse(401, 'AUTH_UNAUTHORIZED', 'Authentication required')))
    expect(await refreshProfile()).toBeNull()
    expect(authState.profile).toBeNull()
    expect(authState.token).toBe('')
  })

  it('limits redirect targets to routes granted to the profile roles', () => {
    expect(resolveLandingPath(['TEACHER'])).toBe('/teacher')
    expect(resolveLandingPath(['ADMIN'])).toBe('/admin')
    expect(resolveLandingPath(['ADMIN', 'TEACHER'])).toBe('/select-workspace')
    expect(resolveLandingPath(['STUDENT'])).toBe('/forbidden')

    expect(resolveSafeRedirect('/admin', ['TEACHER'])).toBe('/teacher')
    expect(resolveSafeRedirect('/admin?x=1', ['ADMIN'])).toBe('/admin')
    expect(resolveSafeRedirect('/teacher', ['TEACHER'])).toBe('/teacher')
    expect(resolveSafeRedirect('/select-workspace', ['TEACHER'])).toBe('/teacher')
    expect(resolveSafeRedirect('/select-workspace', ['ADMIN', 'TEACHER'])).toBe('/select-workspace')
    expect(resolveSafeRedirect('/teacher/courses/12', ['TEACHER'])).toBe('/teacher/courses/12')
    expect(resolveSafeRedirect('/admin/categories', ['ADMIN'])).toBe('/admin/categories')
    expect(resolveSafeRedirect('/teacher/courses/12', ['ADMIN'])).toBe('/admin')
    expect(resolveSafeRedirect('/admin/categories', ['TEACHER'])).toBe('/teacher')
    expect(resolveSafeRedirect('https://evil.example/admin', ['ADMIN'])).toBe('/admin')
    expect(resolveSafeRedirect('//evil.example', ['TEACHER'])).toBe('/teacher')
  })

  it('surfaces server error code for bad credentials without creating a session', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn().mockResolvedValue(errorResponse(401, 'AUTH_BAD_CREDENTIALS', 'Invalid username or password'))
    )

    const error = await login('teacher', 'wrong').catch((reason: unknown) => reason)
    expect(error).toBeInstanceOf(ApiError)
    expect((error as ApiError).status).toBe(401)
    expect(authState.profile).toBeNull()
  })
})
