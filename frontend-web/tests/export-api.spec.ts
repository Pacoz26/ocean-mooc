import { afterEach, describe, expect, it, vi } from 'vitest'
import {
  downloadStatisticsCsv,
  parseDownloadFilename,
  sanitizeDownloadFilename
} from '../src/api/admin'
import { ApiError } from '../src/api/http'
import { exportErrorMessage } from '../src/utils/admin'

function readBlob(blob: Blob): Promise<string> {
  return new Promise((resolve, reject) => {
    const reader = new FileReader()
    reader.onload = () => resolve(String(reader.result ?? ''))
    reader.onerror = () => reject(reader.error ?? new Error('blob read failed'))
    reader.readAsText(blob, 'utf-8')
  })
}

describe('web CSV export client', () => {
  afterEach(() => {
    vi.unstubAllGlobals()
    vi.restoreAllMocks()
  })

  it('requests CSV with auth and filter query, then parses filename and row count', async () => {
    const fetchMock = vi.fn(async (_url: string, _init?: RequestInit) =>
      new Response('\uFEFF课程ID,学生ID\r\n101,11\r\n', {
        status: 200,
        headers: {
          'Content-Type': 'text/csv;charset=UTF-8',
          'Content-Disposition': 'attachment; filename="course-101-students.csv"',
          'X-Export-Rows': '1'
        }
      })
    )
    vi.stubGlobal('fetch', fetchMock)

    const download = await downloadStatisticsCsv('teacher-token', 101, {
      from: '2026-12-25T00:00:00Z',
      to: '2026-12-26T00:00:00Z',
      keyword: '张 三'
    })

    expect(download.filename).toBe('course-101-students.csv')
    expect(download.rowCount).toBe(1)
    expect(await readBlob(download.blob)).toContain('课程ID,学生ID')
    const [url, requestInit] = fetchMock.mock.calls[0]
    const parsed = new URL(String(url))
    expect(parsed.pathname).toBe('/api/v1/teacher/courses/101/statistics/export')
    expect(parsed.searchParams.get('from')).toBe('2026-12-25T00:00:00Z')
    expect(parsed.searchParams.get('to')).toBe('2026-12-26T00:00:00Z')
    expect(parsed.searchParams.get('keyword')).toBe('张 三')
    expect(requestInit?.headers).toMatchObject({
      Accept: 'text/csv, application/json',
      Authorization: 'Bearer teacher-token'
    })
    expect(requestInit?.method).toBe('GET')
  })

  it('throws structured errors for JSON failures and non-CSV success responses', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn(async () =>
        new Response(
          JSON.stringify({
            code: 'AUTH_FORBIDDEN',
            message: 'Forbidden',
            data: null,
            timestamp: '2026-12-24T10:00:00Z'
          }),
          {
            status: 403,
            headers: {
              'Content-Type': 'application/json',
              'X-Correlation-Id': 'corr-403'
            }
          }
        )
      )
    )
    await expect(downloadStatisticsCsv('token', 101)).rejects.toMatchObject({
      status: 403,
      code: 'AUTH_FORBIDDEN',
      correlationId: 'corr-403'
    })

    vi.stubGlobal(
      'fetch',
      vi.fn(async () => new Response(JSON.stringify({ code: 'OK', data: {} }), {
        status: 200,
        headers: { 'Content-Type': 'application/json' }
      }))
    )
    await expect(downloadStatisticsCsv('token', 101)).rejects.toMatchObject({
      status: 200,
      code: 'INVALID_EXPORT_RESPONSE'
    })

    vi.stubGlobal(
      'fetch',
      vi.fn(async () => new Response('', {
        status: 200,
        headers: { 'Content-Type': 'text/csv;charset=UTF-8' }
      }))
    )
    await expect(downloadStatisticsCsv('token', 101)).rejects.toMatchObject({
      code: 'INVALID_EXPORT_RESPONSE'
    })
  })

  it('parses RFC 5987 filenames and sanitizes unsafe path characters', () => {
    expect(
      parseDownloadFilename(
        "attachment; filename*=UTF-8''%E5%AD%A6%E6%83%85%202026.csv",
        'fallback.csv'
      )
    ).toBe('学情 2026.csv')
    expect(
      parseDownloadFilename(
        'attachment; filename="../../evil\\name.csv"',
        'fallback.csv'
      )
    ).toBe('_.._evil_name.csv')
    expect(sanitizeDownloadFilename('...')).toBe('download.csv')
    expect(sanitizeDownloadFilename('a/b\\c:d*.csv')).toBe('a_b_c_d_.csv')
    expect(parseDownloadFilename(null, 'course-1-students.csv')).toBe(
      'course-1-students.csv'
    )
  })

  it('maps export errors to user-facing Chinese messages', () => {
    expect(exportErrorMessage(new ApiError(401, 'AUTH_UNAUTHORIZED', 'x'))).toContain(
      '登录状态已失效'
    )
    expect(exportErrorMessage(new ApiError(404, 'NOT_FOUND', 'x'))).toContain(
      '课程不存在或无权导出'
    )
    expect(
      exportErrorMessage(new ApiError(400, 'VALIDATION_ERROR', 'export exceeds 5000 student rows'))
    ).toContain('5000')
    expect(
      exportErrorMessage(new ApiError(200, 'INVALID_EXPORT_RESPONSE', 'x'))
    ).toContain('不是 CSV 文件')
    expect(
      exportErrorMessage(new ApiError(500, 'INTERNAL_ERROR', 'x', 'cid-1'))
    ).toContain('关联号：cid-1')
    expect(exportErrorMessage(new Error('boom'))).toBe('boom')
  })
})
