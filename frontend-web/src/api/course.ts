import { request } from './http'

export interface PageData<T> {
  items: T[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}

export interface Category {
  id: number
  name: string
  parentId: number | null
  sortOrder: number
  enabled: boolean
  createdAt: string
  updatedAt: string
}

export type CourseStatus = 'DRAFT' | 'PENDING_REVIEW' | 'REJECTED' | 'PUBLISHED' | 'OFFLINE'
export type ResourceStatus = 'PENDING_CHECK' | 'VALID' | 'INVALID'

export interface CourseSummary {
  id: number
  courseName: string
  coverUrl: string | null
  categoryId: number | null
  status: CourseStatus
  version: number
  everPublished: boolean
  updatedAt: string
}

export interface Video {
  id: number
  chapterId: number
  title: string
  url: string
  durationSeconds: number
  resourceStatus: ResourceStatus
  resourceCheckedAt: string | null
  resourceCheckedBy: number | null
  sortOrder: number
}

export interface Attachment {
  id: number
  chapterId: number
  name: string
  url: string
  resourceStatus: ResourceStatus
  resourceCheckedAt: string | null
  resourceCheckedBy: number | null
  sortOrder: number
}

export interface Chapter {
  id: number
  title: string
  sortOrder: number
  videos: Video[]
  attachments: Attachment[]
}

export interface CourseDetail {
  id: number
  courseName: string
  coverUrl: string | null
  description: string | null
  categoryId: number | null
  status: CourseStatus
  version: number
  everPublished: boolean
  firstPublishedAt: string | null
  createdAt: string
  updatedAt: string
  chapters: Chapter[]
}

export interface CompletenessError {
  code: string
  message: string
}

export interface Completeness {
  complete: boolean
  errors: CompletenessError[]
}

export interface CourseBasicPayload {
  courseName: string
  coverUrl: string | null
  description: string | null
  categoryId: number | null
}

export interface VideoPayload {
  title: string
  url: string
  durationSeconds: number
  resourceStatus?: ResourceStatus
}

export interface AttachmentPayload {
  name: string
  url: string
  resourceStatus?: ResourceStatus
}

export type ReviewStatus = 'PENDING' | 'APPROVED' | 'REJECTED' | 'OFFLINE'

export interface CourseReview {
  reviewId: number
  courseId: number
  submitterId: number
  reviewerId: number | null
  submittedVersion: number
  submittedAt: string
  reviewedAt: string | null
  reviewStatus: ReviewStatus
  reviewComment: string | null
}

export interface SubmissionResult {
  course: CourseDetail
  review: CourseReview
}

export interface AdminCourseSummary {
  courseId: number
  courseName: string
  teacherName: string | null
  categoryName: string | null
  status: CourseStatus
  version: number
  submittedAt: string | null
  reviewId: number | null
}

export interface AdminCourseDetail {
  courseId: number
  courseName: string
  coverUrl: string | null
  description: string | null
  categoryId: number | null
  categoryName: string | null
  ownerId: number
  teacherName: string | null
  teacherUsername: string | null
  status: CourseStatus
  version: number
  everPublished: boolean
  firstPublishedAt: string | null
  createdAt: string
  updatedAt: string
  chapters: Chapter[]
  completeness: Completeness
  latestReview: CourseReview | null
  reviews: CourseReview[]
}

export interface AdminDecisionResult {
  course: AdminCourseDetail
  review: CourseReview
}

const pageQuery = (page: number, size: number): string =>
  `?page=${encodeURIComponent(page)}&size=${encodeURIComponent(size)}`

export function listAdminCategories(
  token: string,
  page = 0,
  size = 100
): Promise<PageData<Category>> {
  return request<PageData<Category>>(`/api/v1/admin/categories${pageQuery(page, size)}`, { token })
}

export function createCategory(
  token: string,
  payload: { name: string; parentId?: number | null; sortOrder?: number }
): Promise<Category> {
  return request<Category>('/api/v1/admin/categories', {
    method: 'POST',
    token,
    body: payload
  })
}

export function updateCategory(
  token: string,
  id: number,
  payload: { name?: string; enabled?: boolean }
): Promise<Category> {
  return request<Category>(`/api/v1/admin/categories/${id}`, {
    method: 'PATCH',
    token,
    body: payload
  })
}

export function reorderCategories(
  token: string,
  parentId: number | null,
  ids: number[]
): Promise<Category[]> {
  return request<Category[]>('/api/v1/admin/categories/order', {
    method: 'PUT',
    token,
    body: { parentId, ids }
  })
}

export function deleteCategory(token: string, id: number): Promise<void> {
  return request<void>(`/api/v1/admin/categories/${id}`, { method: 'DELETE', token })
}

export function listTeacherCategories(
  token: string,
  page = 0,
  size = 100
): Promise<PageData<Category>> {
  return request<PageData<Category>>(`/api/v1/teacher/categories${pageQuery(page, size)}`, { token })
}

export function listTeacherCourses(
  token: string,
  page = 0,
  size = 20
): Promise<PageData<CourseSummary>> {
  return request<PageData<CourseSummary>>(`/api/v1/teacher/courses${pageQuery(page, size)}`, {
    token
  })
}

export function getTeacherCourse(token: string, courseId: number): Promise<CourseDetail> {
  return request<CourseDetail>(`/api/v1/teacher/courses/${courseId}`, { token })
}

export function previewTeacherCourse(token: string, courseId: number): Promise<CourseDetail> {
  return request<CourseDetail>(`/api/v1/teacher/courses/${courseId}/preview`, { token })
}

export function getCourseCompleteness(token: string, courseId: number): Promise<Completeness> {
  return request<Completeness>(`/api/v1/teacher/courses/${courseId}/completeness`, { token })
}

export function submitTeacherCourse(
  token: string,
  courseId: number,
  version: number
): Promise<SubmissionResult> {
  return request<SubmissionResult>(`/api/v1/teacher/courses/${courseId}/submit`, {
    method: 'POST',
    token,
    body: { version }
  })
}

export function reviseTeacherCourse(
  token: string,
  courseId: number,
  version: number
): Promise<CourseDetail> {
  return request<CourseDetail>(`/api/v1/teacher/courses/${courseId}/revise`, {
    method: 'POST',
    token,
    body: { version }
  })
}

export function listTeacherReviews(token: string, courseId: number): Promise<CourseReview[]> {
  return request<CourseReview[]>(`/api/v1/teacher/courses/${courseId}/reviews`, { token })
}

export function listAdminCourses(
  token: string,
  status: CourseStatus | 'ALL' = 'PENDING_REVIEW',
  page = 0,
  size = 20
): Promise<PageData<AdminCourseSummary>> {
  const statusQuery = status === 'ALL' ? '' : `&status=${encodeURIComponent(status)}`
  return request<PageData<AdminCourseSummary>>(
    `/api/v1/admin/courses?page=${encodeURIComponent(page)}&size=${encodeURIComponent(size)}${statusQuery}`,
    { token }
  )
}

export function getAdminCourse(token: string, courseId: number): Promise<AdminCourseDetail> {
  return request<AdminCourseDetail>(`/api/v1/admin/courses/${courseId}`, { token })
}

export function listAdminReviews(token: string, courseId: number): Promise<CourseReview[]> {
  return request<CourseReview[]>(`/api/v1/admin/courses/${courseId}/reviews`, { token })
}

export function approveAdminCourse(
  token: string,
  courseId: number,
  payload: { reviewId: number; version: number; comment: string | null }
): Promise<AdminDecisionResult> {
  return request<AdminDecisionResult>(`/api/v1/admin/courses/${courseId}/approve`, {
    method: 'POST',
    token,
    body: payload
  })
}

export function rejectAdminCourse(
  token: string,
  courseId: number,
  payload: { reviewId: number; version: number; comment: string }
): Promise<AdminDecisionResult> {
  return request<AdminDecisionResult>(`/api/v1/admin/courses/${courseId}/reject`, {
    method: 'POST',
    token,
    body: payload
  })
}

export function offlineAdminCourse(
  token: string,
  courseId: number,
  payload: { reviewId?: number | null; version: number; comment: string }
): Promise<AdminDecisionResult> {
  return request<AdminDecisionResult>(`/api/v1/admin/courses/${courseId}/offline`, {
    method: 'POST',
    token,
    body: payload
  })
}

export function createCourse(token: string, payload: CourseBasicPayload): Promise<CourseDetail> {
  return request<CourseDetail>('/api/v1/teacher/courses', {
    method: 'POST',
    token,
    body: payload
  })
}

export function updateCourse(
  token: string,
  courseId: number,
  payload: CourseBasicPayload & { version: number }
): Promise<CourseDetail> {
  return request<CourseDetail>(`/api/v1/teacher/courses/${courseId}`, {
    method: 'PUT',
    token,
    body: payload
  })
}

export function deleteCourse(
  token: string,
  courseId: number,
  courseVersion: number
): Promise<void> {
  return request<void>(
    `/api/v1/teacher/courses/${courseId}?courseVersion=${encodeURIComponent(courseVersion)}`,
    { method: 'DELETE', token }
  )
}

export function createChapter(
  token: string,
  courseId: number,
  payload: { title: string; courseVersion: number }
): Promise<CourseDetail> {
  return request<CourseDetail>(`/api/v1/teacher/courses/${courseId}/chapters`, {
    method: 'POST',
    token,
    body: payload
  })
}

export function updateChapter(
  token: string,
  courseId: number,
  chapterId: number,
  payload: { title: string; courseVersion: number }
): Promise<CourseDetail> {
  return request<CourseDetail>(
    `/api/v1/teacher/courses/${courseId}/chapters/${chapterId}`,
    { method: 'PUT', token, body: payload }
  )
}

export function deleteChapter(
  token: string,
  courseId: number,
  chapterId: number,
  courseVersion: number
): Promise<CourseDetail> {
  return request<CourseDetail>(
    `/api/v1/teacher/courses/${courseId}/chapters/${chapterId}?courseVersion=${encodeURIComponent(courseVersion)}`,
    { method: 'DELETE', token }
  )
}

export function reorderChapters(
  token: string,
  courseId: number,
  ids: number[],
  courseVersion: number
): Promise<CourseDetail> {
  return request<CourseDetail>(`/api/v1/teacher/courses/${courseId}/chapters/order`, {
    method: 'PUT',
    token,
    body: { ids, courseVersion }
  })
}

export function createVideo(
  token: string,
  courseId: number,
  chapterId: number,
  payload: VideoPayload & { courseVersion: number }
): Promise<CourseDetail> {
  return request<CourseDetail>(
    `/api/v1/teacher/courses/${courseId}/chapters/${chapterId}/videos`,
    { method: 'POST', token, body: payload }
  )
}

export function updateVideo(
  token: string,
  courseId: number,
  chapterId: number,
  videoId: number,
  payload: VideoPayload & { courseVersion: number }
): Promise<CourseDetail> {
  return request<CourseDetail>(
    `/api/v1/teacher/courses/${courseId}/chapters/${chapterId}/videos/${videoId}`,
    { method: 'PUT', token, body: payload }
  )
}

export function deleteVideo(
  token: string,
  courseId: number,
  chapterId: number,
  videoId: number,
  courseVersion: number
): Promise<CourseDetail> {
  return request<CourseDetail>(
    `/api/v1/teacher/courses/${courseId}/chapters/${chapterId}/videos/${videoId}?courseVersion=${encodeURIComponent(courseVersion)}`,
    { method: 'DELETE', token }
  )
}

export function reorderVideos(
  token: string,
  courseId: number,
  chapterId: number,
  ids: number[],
  courseVersion: number
): Promise<CourseDetail> {
  return request<CourseDetail>(
    `/api/v1/teacher/courses/${courseId}/chapters/${chapterId}/videos/order`,
    { method: 'PUT', token, body: { ids, courseVersion } }
  )
}

export function createAttachment(
  token: string,
  courseId: number,
  chapterId: number,
  payload: AttachmentPayload & { courseVersion: number }
): Promise<CourseDetail> {
  return request<CourseDetail>(
    `/api/v1/teacher/courses/${courseId}/chapters/${chapterId}/attachments`,
    { method: 'POST', token, body: payload }
  )
}

export function updateAttachment(
  token: string,
  courseId: number,
  chapterId: number,
  attachmentId: number,
  payload: AttachmentPayload & { courseVersion: number }
): Promise<CourseDetail> {
  return request<CourseDetail>(
    `/api/v1/teacher/courses/${courseId}/chapters/${chapterId}/attachments/${attachmentId}`,
    { method: 'PUT', token, body: payload }
  )
}

export function deleteAttachment(
  token: string,
  courseId: number,
  chapterId: number,
  attachmentId: number,
  courseVersion: number
): Promise<CourseDetail> {
  return request<CourseDetail>(
    `/api/v1/teacher/courses/${courseId}/chapters/${chapterId}/attachments/${attachmentId}?courseVersion=${encodeURIComponent(courseVersion)}`,
    { method: 'DELETE', token }
  )
}

export function reorderAttachments(
  token: string,
  courseId: number,
  chapterId: number,
  ids: number[],
  courseVersion: number
): Promise<CourseDetail> {
  return request<CourseDetail>(
    `/api/v1/teacher/courses/${courseId}/chapters/${chapterId}/attachments/order`,
    { method: 'PUT', token, body: { ids, courseVersion } }
  )
}
