import { afterEach, describe, expect, it, vi } from 'vitest'
import {
  getTeacherStatistics,
  grantTeacherRole,
  listAdminUsers,
  listAuditLogs,
  listTeacherCourseStudents,
  revokeTeacherRole,
  setUserEnabled
} from '../src/api/admin'
import { ApiError } from '../src/api/http'
import {
  formatDurationSeconds,
  formatPercent,
  formatScoreValue,
  toLocalInput,
  userAdminErrorMessage,
  validateAndConvertRange
} from '../src/utils/admin'
import { okResponse } from './test-helpers'

describe('web G admin and statistics API client', () => {
  afterEach(() => {
    vi.unstubAllGlobals()
  })

  it('builds admin user requests for list, freeze/unfreeze and teacher role changes with reasons', async () => {
    const fetchMock = vi.fn().mockResolvedValue(okResponse({}))
    vi.stubGlobal('fetch', fetchMock)

    await listAdminUsers('admin-token', {
      keyword: '张',
      role: 'STUDENT',
      enabled: 'true',
      page: 2,
      size: 10
    })
    await listAdminUsers('admin-token')
    await setUserEnabled('admin-token', 11, false, ' 冻结原因 ')
    await setUserEnabled('admin-token', 11, true, '   ')
    await grantTeacherRole('admin-token', 12, '助教')
    await revokeTeacherRole('admin-token', 12)

    expect(fetchMock.mock.calls[0][0]).toContain(
      '/api/v1/admin/users?keyword=%E5%BC%A0&role=STUDENT&enabled=true&page=2&size=10'
    )
    expect(fetchMock.mock.calls[1][0]).toBe(
      'http://localhost:8080/api/v1/admin/users?page=0&size=20'
    )
    expect(fetchMock.mock.calls[2][1]).toMatchObject({ method: 'PATCH' })
    expect(JSON.parse(fetchMock.mock.calls[2][1].body as string)).toEqual({
      enabled: false,
      reason: '冻结原因'
    })
    expect(JSON.parse(fetchMock.mock.calls[3][1].body as string)).toEqual({
      enabled: true
    })
    expect(fetchMock.mock.calls[4][1]).toMatchObject({ method: 'PUT' })
    expect(JSON.parse(fetchMock.mock.calls[4][1].body as string)).toEqual({ reason: '助教' })
    expect(fetchMock.mock.calls[5][1]).toMatchObject({ method: 'DELETE' })
    expect(JSON.parse(fetchMock.mock.calls[5][1].body as string)).toEqual({})
    for (const call of fetchMock.mock.calls) {
      expect((call[1].headers as Record<string, string>).Authorization).toBe('Bearer admin-token')
    }
  })

  it('builds audit log and teacher statistics requests with optional filters', async () => {
    const fetchMock = vi.fn().mockResolvedValue(okResponse({}))
    vi.stubGlobal('fetch', fetchMock)

    await listAuditLogs('admin-token', {
      operatorId: '3',
      action: 'REJECT',
      result: 'SUCCESS',
      targetType: 'COURSE',
      targetId: '101',
      from: '2026-12-24T00:00:00.000Z',
      to: '2026-12-25T00:00:00.000Z',
      page: 1,
      size: 50
    })
    await listAuditLogs('admin-token')
    await getTeacherStatistics('teacher-token', 101, {
      from: '2026-12-24T00:00:00.000Z',
      to: '2026-12-25T00:00:00.000Z'
    })
    await getTeacherStatistics('teacher-token', 101)
    await listTeacherCourseStudents('teacher-token', 101, {
      from: '2026-12-24T00:00:00.000Z',
      keyword: '张 三',
      page: 2,
      size: 10
    })

    expect(fetchMock.mock.calls[0][0]).toContain(
      '/api/v1/admin/audit-logs?operatorId=3&action=REJECT&result=SUCCESS&targetType=COURSE&targetId=101&from=2026-12-24T00%3A00%3A00.000Z&to=2026-12-25T00%3A00%3A00.000Z&page=1&size=50'
    )
    expect(fetchMock.mock.calls[1][0]).toContain('/api/v1/admin/audit-logs?page=0&size=20')
    expect(fetchMock.mock.calls[2][0]).toContain(
      '/api/v1/teacher/courses/101/statistics?from=2026-12-24T00%3A00%3A00.000Z&to=2026-12-25T00%3A00%3A00.000Z'
    )
    expect(fetchMock.mock.calls[3][0]).toBe(
      'http://localhost:8080/api/v1/teacher/courses/101/statistics'
    )
    expect(fetchMock.mock.calls[4][0]).toContain(
      '/api/v1/teacher/courses/101/students?from=2026-12-24T00%3A00%3A00.000Z&keyword=%E5%BC%A0+%E4%B8%89&page=2&size=10'
    )
  })
})

describe('web G admin utilities', () => {
  it('formats durations, percentages, scores and validates local-to-UTC ranges', () => {
    expect(formatDurationSeconds(0)).toBe('0 秒')
    expect(formatDurationSeconds(45)).toBe('45 秒')
    expect(formatDurationSeconds(120)).toBe('2 分')
    expect(formatDurationSeconds(3661)).toBe('1 小时 1 分 1 秒')
    expect(formatPercent(null)).toBe('暂无')
    expect(formatPercent(85.5)).toBe('85.5%')
    expect(formatPercent(50, '0%')).toBe('50%')
    expect(formatScoreValue(null)).toBe('暂无')
    expect(formatScoreValue(8)).toBe('8')
    expect(formatScoreValue(4.5)).toBe('4.5')

    const invalidRange = validateAndConvertRange('2026-12-25T10:00', '2026-12-24T10:00')
    expect(invalidRange.error).toContain('结束时间必须晚于开始时间')
    const blankRange = validateAndConvertRange('', '')
    expect(blankRange).toEqual({ error: '', from: null, to: null })
    const valid = validateAndConvertRange('2026-12-24T10:00', '')
    expect(valid.error).toBe('')
    expect(Date.parse(valid.from as string)).toBe(new Date('2026-12-24T10:00').getTime())
    expect(toLocalInput('2026-12-24T10:00:00Z')).toMatch(/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}$/)
    expect(validateAndConvertRange('bad', '').error).toContain('开始时间格式无效')
  })

  it('maps server protection conflicts to Chinese messages', () => {
    const self = new ApiError(409, 'USER_STATE_CONFLICT', 'Administrators cannot modify their own account')
    const admin = new ApiError(409, 'USER_STATE_CONFLICT', 'ADMIN accounts cannot be modified')
    const owns = new ApiError(
      409,
      'USER_STATE_CONFLICT',
      'Cannot revoke TEACHER while the user still owns courses'
    )
    const noTeacher = new ApiError(409, 'USER_STATE_CONFLICT', 'User does not have the TEACHER role')
    expect(userAdminErrorMessage(self)).toContain('自身账号')
    expect(userAdminErrorMessage(admin)).toContain('管理员账号受保护')
    expect(userAdminErrorMessage(owns)).toContain('仍有课程')
    expect(userAdminErrorMessage(noTeacher)).toContain('没有教师角色')
    expect(userAdminErrorMessage(new ApiError(404, 'NOT_FOUND', 'User not found'))).toContain('用户不存在')
    expect(userAdminErrorMessage(new ApiError(403, 'AUTH_FORBIDDEN', 'Forbidden'))).toContain('仅管理员')
  })
})
