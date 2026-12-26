import { afterEach, describe, expect, it, vi } from 'vitest'
import {
  approveAdminCourse,
  createCategory,
  createChapter,
  createCourse,
  deleteCategory,
  deleteCourse,
  deleteVideo,
  getAdminCourse,
  getCourseCompleteness,
  getTeacherCourse,
  listAdminCategories,
  listAdminCourses,
  listAdminReviews,
  listTeacherCategories,
  listTeacherCourses,
  listTeacherReviews,
  offlineAdminCourse,
  previewTeacherCourse,
  rejectAdminCourse,
  reorderCategories,
  reorderChapters,
  reviseTeacherCourse,
  submitTeacherCourse,
  updateAttachment,
  updateCategory,
  updateCourse,
  updateVideo
} from '../src/api/course'

function okResponse(data: unknown): Response {
  return {
    ok: true,
    status: 200,
    headers: new Headers(),
    json: async () => ({
      code: 'OK',
      message: 'success',
      data,
      timestamp: '2026-12-24T00:00:00Z'
    })
  } as unknown as Response
}

describe('course and category API client', () => {
  afterEach(() => {
    vi.unstubAllGlobals()
  })

  it('builds admin category list, create, update, reorder and delete requests', async () => {
    const fetchMock = vi
      .fn()
      .mockResolvedValueOnce(okResponse({ items: [], page: 0, size: 100, totalElements: 0, totalPages: 0 }))
      .mockResolvedValueOnce(okResponse({ id: 2, name: '海洋数据' }))
      .mockResolvedValueOnce(okResponse({ id: 2, name: '改名', enabled: false }))
      .mockResolvedValueOnce(okResponse([{ id: 2, sortOrder: 0 }]))
      .mockResolvedValueOnce(okResponse(null))
    vi.stubGlobal('fetch', fetchMock)

    await listAdminCategories('admin-token', 1, 50)
    await createCategory('admin-token', { name: '海洋数据', parentId: 1, sortOrder: 0 })
    await updateCategory('admin-token', 2, { name: '改名', enabled: false })
    await reorderCategories('admin-token', null, [2, 1])
    await deleteCategory('admin-token', 2)

    expect(fetchMock.mock.calls[0][0]).toContain('/api/v1/admin/categories?page=1&size=50')
    expect(fetchMock.mock.calls[1][1]).toMatchObject({ method: 'POST' })
    expect(JSON.parse(fetchMock.mock.calls[1][1].body as string)).toEqual({
      name: '海洋数据',
      parentId: 1,
      sortOrder: 0
    })
    expect(fetchMock.mock.calls[2][1]).toMatchObject({ method: 'PATCH' })
    expect(fetchMock.mock.calls[3][0]).toContain('/api/v1/admin/categories/order')
    expect(JSON.parse(fetchMock.mock.calls[3][1].body as string)).toEqual({
      parentId: null,
      ids: [2, 1]
    })
    expect(fetchMock.mock.calls[4][1]).toMatchObject({ method: 'DELETE' })
    expect((fetchMock.mock.calls[0][1].headers as Record<string, string>).Authorization).toBe(
      'Bearer admin-token'
    )
  })

  it('builds teacher category/course list, preview and completeness requests', async () => {
    const fetchMock = vi
      .fn()
      .mockResolvedValue(okResponse({ items: [], page: 0, size: 100, totalElements: 0, totalPages: 0 }))
    vi.stubGlobal('fetch', fetchMock)

    await listTeacherCategories('teacher-token')
    await listTeacherCourses('teacher-token', 2, 10)
    await getTeacherCourse('teacher-token', 101)
    await previewTeacherCourse('teacher-token', 101)
    await getCourseCompleteness('teacher-token', 101)

    expect(fetchMock.mock.calls[0][0]).toContain('/api/v1/teacher/categories?page=0&size=100')
    expect(fetchMock.mock.calls[1][0]).toContain('/api/v1/teacher/courses?page=2&size=10')
    expect(fetchMock.mock.calls[2][0]).toContain('/api/v1/teacher/courses/101')
    expect(fetchMock.mock.calls[3][0]).toContain('/api/v1/teacher/courses/101/preview')
    expect(fetchMock.mock.calls[4][0]).toContain('/api/v1/teacher/courses/101/completeness')
  })

  it('builds draft, chapter, video and attachment mutation requests', async () => {
    const fetchMock = vi.fn().mockResolvedValue(okResponse({ id: 101, version: 3, chapters: [] }))
    vi.stubGlobal('fetch', fetchMock)

    await createCourse('teacher-token', {
      courseName: '课程',
      coverUrl: null,
      description: null,
      categoryId: null
    })
    await updateCourse('teacher-token', 101, {
      courseName: '课程 2',
      coverUrl: 'https://example.com/c.png',
      description: '简介',
      categoryId: 2,
      version: 1
    })
    await deleteCourse('teacher-token', 101, 3)
    await createChapter('teacher-token', 101, { title: '第一章', courseVersion: 3 })
    await reorderChapters('teacher-token', 101, [2, 1], 4)
    await updateVideo('teacher-token', 101, 201, 301, {
      title: '视频',
      url: 'https://example.com/v.mp4',
      durationSeconds: 60,
      resourceStatus: 'VALID',
      courseVersion: 5
    })
    await deleteVideo('teacher-token', 101, 201, 301, 6)
    await updateAttachment('teacher-token', 101, 201, 401, {
      name: '课件',
      url: 'https://example.com/a.pdf',
      resourceStatus: 'INVALID',
      courseVersion: 7
    })

    expect(fetchMock.mock.calls[0][0]).toContain('/api/v1/teacher/courses')
    expect(fetchMock.mock.calls[1][1]).toMatchObject({ method: 'PUT' })
    expect(JSON.parse(fetchMock.mock.calls[1][1].body as string).version).toBe(1)
    expect(fetchMock.mock.calls[2][0]).toContain('/api/v1/teacher/courses/101?courseVersion=3')
    expect(fetchMock.mock.calls[3][0]).toContain('/api/v1/teacher/courses/101/chapters')
    expect(fetchMock.mock.calls[4][0]).toContain('/api/v1/teacher/courses/101/chapters/order')
    expect(fetchMock.mock.calls[5][0]).toContain('/api/v1/teacher/courses/101/chapters/201/videos/301')
    expect(fetchMock.mock.calls[6][0]).toContain(
      '/api/v1/teacher/courses/101/chapters/201/videos/301?courseVersion=6'
    )
    expect(fetchMock.mock.calls[7][0]).toContain(
      '/api/v1/teacher/courses/101/chapters/201/attachments/401'
    )
  })

  it('builds submit, revise, review history and admin decision requests', async () => {
    const fetchMock = vi.fn().mockResolvedValue(okResponse({ id: 101, reviews: [] }))
    vi.stubGlobal('fetch', fetchMock)

    await submitTeacherCourse('teacher-token', 101, 3)
    await reviseTeacherCourse('teacher-token', 101, 4)
    await listTeacherReviews('teacher-token', 101)
    await listAdminCourses('admin-token', 'PENDING_REVIEW', 1, 30)
    await listAdminCourses('admin-token', 'ALL', 0, 20)
    await getAdminCourse('admin-token', 101)
    await listAdminReviews('admin-token', 101)
    await approveAdminCourse('admin-token', 101, { reviewId: 9, version: 5, comment: 'ok' })
    await rejectAdminCourse('admin-token', 101, { reviewId: 9, version: 5, comment: '修改' })
    await offlineAdminCourse('admin-token', 101, { reviewId: 9, version: 6, comment: '下架' })

    expect(fetchMock.mock.calls[0][0]).toContain('/api/v1/teacher/courses/101/submit')
    expect(fetchMock.mock.calls[0][1]).toMatchObject({ method: 'POST' })
    expect(JSON.parse(fetchMock.mock.calls[0][1].body as string)).toEqual({ version: 3 })
    expect(fetchMock.mock.calls[1][0]).toContain('/api/v1/teacher/courses/101/revise')
    expect(fetchMock.mock.calls[2][0]).toContain('/api/v1/teacher/courses/101/reviews')
    expect(fetchMock.mock.calls[3][0]).toContain(
      '/api/v1/admin/courses?page=1&size=30&status=PENDING_REVIEW'
    )
    expect(fetchMock.mock.calls[4][0]).not.toContain('status=')
    expect(fetchMock.mock.calls[5][0]).toContain('/api/v1/admin/courses/101')
    expect(fetchMock.mock.calls[6][0]).toContain('/api/v1/admin/courses/101/reviews')
    expect(fetchMock.mock.calls[7][0]).toContain('/api/v1/admin/courses/101/approve')
    expect(JSON.parse(fetchMock.mock.calls[7][1].body as string)).toEqual({
      reviewId: 9,
      version: 5,
      comment: 'ok'
    })
    expect(fetchMock.mock.calls[8][0]).toContain('/api/v1/admin/courses/101/reject')
    expect(fetchMock.mock.calls[9][0]).toContain('/api/v1/admin/courses/101/offline')
    expect(JSON.parse(fetchMock.mock.calls[9][1].body as string)).toEqual({
      reviewId: 9,
      version: 6,
      comment: '下架'
    })
  })
})
