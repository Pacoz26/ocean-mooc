import { apiBaseUrl } from '../config'
import { ApiError, request } from './http'
import type { Role } from './types'
import type { PageData } from './course'
import type { CourseStatus } from './course'

export interface AdminUserView {
  id: number
  username: string
  email: string
  displayName: string
  primaryRole: Role
  roles: Role[]
  enabled: boolean
  createdAt: string
  updatedAt: string
}

export interface AdminUserQuery {
  keyword?: string
  role?: Role | ''
  enabled?: 'true' | 'false' | ''
  page?: number
  size?: number
}

export type AuditAction =
  | 'SUBMIT'
  | 'REVISE'
  | 'APPROVE'
  | 'REJECT'
  | 'OFFLINE'
  | 'USER_FREEZE'
  | 'USER_UNFREEZE'
  | 'TEACHER_GRANT'
  | 'TEACHER_REVOKE'
  | 'EXPORT_CSV'

export type AuditResult = 'SUCCESS' | 'FAILURE'

export interface AuditLogView {
  id: number
  operatorId: number
  operatorUsername: string | null
  operatorDisplayName: string | null
  action: AuditAction
  targetType: string
  targetId: number
  beforeStatus: string | null
  afterStatus: string | null
  result: AuditResult
  reason: string | null
  createdAt: string
}

export interface AuditLogQuery {
  operatorId?: string
  action?: AuditAction | ''
  result?: AuditResult | ''
  targetType?: string
  targetId?: string
  from?: string
  to?: string
  page?: number
  size?: number
}

export interface DistributionBucket {
  label: string
  minPercent: number
  maxExclusive: number | null
  studentCount: number
  percentOfStudents: number
}

export interface ChapterStat {
  chapterId: number
  title: string
  sortOrder: number
  videoCount: number
  totalDurationSeconds: number
  averageProgressPercent: number | null
  completedStudentCount: number
  activeSeconds: number
}

export interface QuizStat {
  quizId: number
  chapterId: number
  chapterTitle: string | null
  questionCount: number
  maxScore: number
  averageScore: number | null
  averagePercent: number | null
  submittedStudentCount: number
  enrolledCount: number
  submissionCount: number
}

export interface TeacherCourseStatistics {
  courseId: number
  courseName: string
  from: string | null
  to: string | null
  enrolledCount: number
  averageProgressPercent: number | null
  completedStudentCount: number
  completedRatePercent: number | null
  averageActiveSeconds: number | null
  totalActiveSeconds: number
  noteCount: number
  quizSubmissionCount: number
  quizSubmitterCount: number | null
  averageQuizPercent: number | null
  distribution: DistributionBucket[]
  chapters: ChapterStat[]
  quizzes: QuizStat[]
}

export interface StudentVideoProgress {
  videoId: number
  chapterId: number
  title: string
  durationSeconds: number
  coveredSeconds: number
  progressPercent: number
  completed: boolean
  activeSeconds: number
}

export interface StudentQuizBest {
  quizId: number
  chapterTitle: string | null
  bestScore: number | null
  maxScore: number
  bestPercent: number | null
  submissionCount: number
}

export interface TeacherStudentRow {
  studentId: number
  username: string | null
  displayName: string | null
  joinedAt: string
  videoCount: number
  totalDurationSeconds: number
  coveredSeconds: number
  progressPercent: number
  completed: boolean
  activeSeconds: number
  noteCount: number
  quizzes: StudentQuizBest[]
  videos: StudentVideoProgress[]
}

export interface StatisticsRange {
  from?: string
  to?: string
}

export interface TeacherStudentsQuery extends StatisticsRange {
  keyword?: string
  page?: number
  size?: number
}

function queryString(params: Record<string, string | number | undefined | null>): string {
  const search = new URLSearchParams()
  for (const [key, value] of Object.entries(params)) {
    if (value === undefined || value === null || value === '') {
      continue
    }
    search.set(key, String(value))
  }
  const encoded = search.toString()
  return encoded ? `?${encoded}` : ''
}

export function listAdminUsers(
  token: string,
  query: AdminUserQuery = {}
): Promise<PageData<AdminUserView>> {
  const encoded = queryString({
    keyword: query.keyword,
    role: query.role,
    enabled: query.enabled,
    page: query.page ?? 0,
    size: query.size ?? 20
  })
  return request<PageData<AdminUserView>>(`/api/v1/admin/users${encoded}`, { token })
}

export function setUserEnabled(
  token: string,
  userId: number,
  enabled: boolean,
  reason?: string
): Promise<AdminUserView> {
  return request<AdminUserView>(`/api/v1/admin/users/${userId}/enabled`, {
    method: 'PATCH',
    token,
    body: { enabled, reason: reason?.trim() || undefined }
  })
}

export function grantTeacherRole(
  token: string,
  userId: number,
  reason?: string
): Promise<AdminUserView> {
  return request<AdminUserView>(`/api/v1/admin/users/${userId}/roles/TEACHER`, {
    method: 'PUT',
    token,
    body: { reason: reason?.trim() || undefined }
  })
}

export function revokeTeacherRole(
  token: string,
  userId: number,
  reason?: string
): Promise<AdminUserView> {
  return request<AdminUserView>(`/api/v1/admin/users/${userId}/roles/TEACHER`, {
    method: 'DELETE',
    token,
    body: { reason: reason?.trim() || undefined }
  })
}

export function listAuditLogs(
  token: string,
  query: AuditLogQuery = {}
): Promise<PageData<AuditLogView>> {
  const encoded = queryString({
    operatorId: query.operatorId,
    action: query.action,
    result: query.result,
    targetType: query.targetType,
    targetId: query.targetId,
    from: query.from,
    to: query.to,
    page: query.page ?? 0,
    size: query.size ?? 20
  })
  return request<PageData<AuditLogView>>(`/api/v1/admin/audit-logs${encoded}`, { token })
}

export function getTeacherStatistics(
  token: string,
  courseId: number,
  range: StatisticsRange = {}
): Promise<TeacherCourseStatistics> {
  const encoded = queryString({ from: range.from, to: range.to })
  return request<TeacherCourseStatistics>(
    `/api/v1/teacher/courses/${courseId}/statistics${encoded}`,
    { token }
  )
}

export function listTeacherCourseStudents(
  token: string,
  courseId: number,
  query: TeacherStudentsQuery = {}
): Promise<PageData<TeacherStudentRow>> {
  const encoded = queryString({
    from: query.from,
    to: query.to,
    keyword: query.keyword,
    page: query.page ?? 0,
    size: query.size ?? 20
  })
  return request<PageData<TeacherStudentRow>>(
    `/api/v1/teacher/courses/${courseId}/students${encoded}`,
    { token }
  )
}

export interface CsvExportQuery {
  from?: string
  to?: string
  keyword?: string
}

export interface CsvDownload {
  blob: Blob
  filename: string
  rowCount: number
}

export function sanitizeDownloadFilename(name: string): string {
  const cleaned = name
    .replace(/[\\/:*?"<>|\u0000-\u001f]/g, '_')
    .trim()
    .replace(/^\.+/, '')
  return cleaned.slice(0, 128) || 'download.csv'
}

export function parseDownloadFilename(
  disposition: string | null,
  fallback: string
): string {
  if (!disposition) {
    return sanitizeDownloadFilename(fallback)
  }
  const star = /filename\*\s*=\s*UTF-8''([^;]+)/i.exec(disposition)
  if (star) {
    try {
      const decoded = decodeURIComponent(star[1].trim().replace(/^"|"$/g, ''))
      if (decoded) {
        return sanitizeDownloadFilename(decoded)
      }
    } catch {
      // Fall back to the plain filename parameter below.
    }
  }
  const plain = /filename\s*=\s*"([^"]+)"|filename\s*=\s*([^;]+)/i.exec(disposition)
  const raw = plain ? (plain[1] ?? plain[2] ?? '').trim() : ''
  return sanitizeDownloadFilename(raw || fallback)
}

function exportQueryString(query: CsvExportQuery): string {
  const search = new URLSearchParams()
  if (query.from) {
    search.set('from', query.from)
  }
  if (query.to) {
    search.set('to', query.to)
  }
  if (query.keyword) {
    search.set('keyword', query.keyword)
  }
  const encoded = search.toString()
  return encoded ? `?${encoded}` : ''
}

function exportFallbackMessage(status: number): string {
  if (status === 401) {
    return '登录状态已失效，请重新登录'
  }
  if (status === 403) {
    return '没有权限执行此操作'
  }
  if (status === 404) {
    return '请求的资源不存在'
  }
  if (status >= 500) {
    return '服务暂时不可用，请稍后重试'
  }
  return '导出请求失败，请重试'
}

export async function downloadStatisticsCsv(
  token: string,
  courseId: number,
  query: CsvExportQuery = {}
): Promise<CsvDownload> {
  const controller = new AbortController()
  const timer = window.setTimeout(() => controller.abort(), 30_000)
  const fallback = `course-${courseId}-students.csv`
  let response: Response
  try {
    response = await fetch(
      `${apiBaseUrl}/api/v1/teacher/courses/${courseId}/statistics/export${exportQueryString(query)}`,
      {
        method: 'GET',
        headers: {
          Accept: 'text/csv, application/json',
          ...(token ? { Authorization: `Bearer ${token}` } : {})
        },
        signal: controller.signal
      }
    )
  } catch {
    if (controller.signal.aborted) {
      throw new ApiError(0, 'TIMEOUT', '导出请求超时，请重试')
    }
    throw new ApiError(0, 'NETWORK_ERROR', '网络不可用，请检查连接后重试')
  } finally {
    window.clearTimeout(timer)
  }

  const contentType = (response.headers.get('content-type') ?? '').toLowerCase()
  if (!response.ok) {
    const correlationId = response.headers.get('X-Correlation-Id') ?? undefined
    let code = 'HTTP_ERROR'
    let message = exportFallbackMessage(response.status)
    try {
      const envelope = (await response.json()) as {
        code?: string
        message?: string
      }
      if (envelope && typeof envelope.code === 'string') {
        code = envelope.code
      }
      if (envelope && typeof envelope.message === 'string' && envelope.message) {
        message = envelope.message
      }
    } catch {
      // Keep the status fallback when the error body is not JSON.
    }
    throw new ApiError(response.status, code, message, correlationId)
  }
  if (!contentType.startsWith('text/csv')) {
    throw new ApiError(
      response.status,
      'INVALID_EXPORT_RESPONSE',
      '服务器返回的不是 CSV 文件，已取消下载'
    )
  }
  const blob = await response.blob()
  if (blob.size === 0) {
    throw new ApiError(
      response.status,
      'INVALID_EXPORT_RESPONSE',
      '导出的 CSV 文件为空，已取消下载'
    )
  }
  const filename = parseDownloadFilename(
    response.headers.get('content-disposition'),
    fallback
  )
  const rowHeader = response.headers.get('X-Export-Rows')
  const rowCount = rowHeader && /^\d+$/.test(rowHeader) ? Number(rowHeader) : 0
  return { blob, filename, rowCount }
}

export type { CourseStatus }
