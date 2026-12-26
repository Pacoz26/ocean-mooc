import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import AdminCourseReviewView from '../src/views/AdminCourseReviewView.vue'
import type { AdminCourseDetail, CourseReview, CourseStatus, ReviewStatus } from '../src/api/course'
import { authState, clearSession } from '../src/stores/auth'
import { errorResponse, jsonBody, okResponse } from './test-helpers'

function review(overrides: Partial<CourseReview> = {}): CourseReview {
  return {
    reviewId: 7001,
    courseId: 501,
    submitterId: 11,
    reviewerId: null,
    submittedVersion: 3,
    submittedAt: '2026-12-24T07:00:00Z',
    reviewedAt: null,
    reviewStatus: 'PENDING',
    reviewComment: null,
    ...overrides
  }
}

function detail(status: CourseStatus = 'PENDING_REVIEW', overrides: Partial<AdminCourseDetail> = {}): AdminCourseDetail {
  const latest = review({
    reviewStatus: status === 'PUBLISHED' ? 'APPROVED' : status === 'OFFLINE' ? 'OFFLINE' : status === 'REJECTED' ? 'REJECTED' : 'PENDING',
    reviewerId: status === 'PENDING_REVIEW' ? null : 99,
    reviewedAt: status === 'PENDING_REVIEW' ? null : '2026-12-24T07:30:00Z',
    reviewComment: status === 'OFFLINE' ? '版权原因' : status === 'REJECTED' ? '请修改' : null
  })
  return {
    courseId: 501,
    courseName: '海洋大数据导论',
    coverUrl: 'https://cdn.example.com/cover.png',
    description: '课程简介',
    categoryId: 2,
    categoryName: '海洋科学',
    ownerId: 11,
    teacherName: '教师甲',
    teacherUsername: 'teacher-a',
    status,
    version: 3,
    everPublished: status === 'PUBLISHED' || status === 'OFFLINE',
    firstPublishedAt: status === 'PUBLISHED' || status === 'OFFLINE' ? '2026-12-24T07:30:00Z' : null,
    createdAt: '2026-12-24T05:00:00Z',
    updatedAt: '2026-12-24T07:30:00Z',
    chapters: [
      {
        id: 201,
        title: '第一章',
        sortOrder: 0,
        videos: [
          {
            id: 301,
            chapterId: 201,
            title: '视频一',
            url: 'https://example.com/v1.mp4',
            durationSeconds: 60,
            resourceStatus: 'VALID',
            resourceCheckedAt: '2026-12-24T06:00:00Z',
            resourceCheckedBy: 11,
            sortOrder: 0
          }
        ],
        attachments: [
          {
            id: 401,
            chapterId: 201,
            name: '课件一',
            url: 'https://example.com/a1.pdf',
            resourceStatus: 'VALID',
            resourceCheckedAt: '2026-12-24T06:00:00Z',
            resourceCheckedBy: 11,
            sortOrder: 0
          }
        ]
      }
    ],
    completeness: { complete: true, errors: [] },
    latestReview: latest,
    reviews: [latest],
    ...overrides
  }
}

function buildState(initial: AdminCourseDetail = detail()) {
  const state = { course: initial, reviews: [initial.latestReview!] }
  const fetchMock = vi.fn(async (url: string, init?: RequestInit) => {
    const path = new URL(String(url)).pathname
    const method = init?.method ?? 'GET'
    if (path.endsWith('/api/v1/admin/courses/501/reviews') && method === 'GET') {
      return okResponse(state.reviews)
    }
    if (path.endsWith('/api/v1/admin/courses/501') && method === 'GET') {
      return okResponse(state.course)
    }
    if (method === 'POST') {
      const body = jsonBody(init)
      const kind = path.endsWith('/approve') ? 'APPROVED' : path.endsWith('/reject') ? 'REJECTED' : 'OFFLINE'
      const previous = state.reviews[0]
      const updatedReview: CourseReview = {
        ...previous,
        reviewerId: 99,
        reviewedAt: '2026-12-24T08:00:00Z',
        reviewStatus: kind as ReviewStatus,
        reviewComment: (body.comment as string | null) ?? null
      }
      const nextStatus: CourseStatus =
        kind === 'APPROVED' ? 'PUBLISHED' : kind === 'REJECTED' ? 'REJECTED' : 'OFFLINE'
      if (kind === 'OFFLINE') {
        updatedReview.reviewId = previous.reviewId + 100
        updatedReview.submittedVersion = state.course.version
      }
      state.reviews = [updatedReview, ...state.reviews]
      state.course = {
        ...state.course,
        status: nextStatus,
        version: state.course.version + 1,
        everPublished: state.course.everPublished || kind === 'APPROVED',
        firstPublishedAt: state.course.firstPublishedAt ?? (kind === 'APPROVED' ? '2026-12-24T08:00:00Z' : null),
        latestReview: updatedReview,
        reviews: state.reviews
      }
      return okResponse({ course: state.course, review: updatedReview })
    }
    return errorResponse(404, 'NOT_FOUND', 'not found')
  })
  return { state, fetchMock }
}

async function mountView(courseId = 501, attach = false) {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/admin/courses', name: 'admin-courses', component: { template: '<div />' } },
      { path: '/admin/courses/:courseId', name: 'admin-course-review', component: AdminCourseReviewView },
      { path: '/login', name: 'login', component: { template: '<div />' } }
    ]
  })
  await router.push(`/admin/courses/${courseId}`)
  await router.isReady()
  const wrapper = mount(
    { template: '<router-view />' },
    { global: { plugins: [router] }, attachTo: attach ? document.body : undefined }
  )
  await flushPromises()
  await flushPromises()
  return { wrapper, router }
}

function pendingCourse(courseId: number, courseName: string, reviewId: number): AdminCourseDetail {
  const latest = review({ reviewId, courseId, submittedVersion: 3 })
  return detail('PENDING_REVIEW', {
    courseId,
    courseName,
    version: 3,
    latestReview: latest,
    reviews: [latest]
  })
}

function nextDecision(
  course: AdminCourseDetail,
  kind: 'APPROVED' | 'REJECTED' | 'OFFLINE',
  comment: string | null
): AdminCourseDetail {
  const updated: CourseReview = {
    ...course.latestReview!,
    reviewerId: 99,
    reviewedAt: '2026-12-24T08:00:00Z',
    reviewStatus: kind,
    reviewComment: comment
  }
  const status: CourseStatus =
    kind === 'APPROVED' ? 'PUBLISHED' : kind === 'REJECTED' ? 'REJECTED' : 'OFFLINE'
  return {
    ...course,
    status,
    version: course.version + 1,
    everPublished: course.everPublished || kind === 'APPROVED',
    firstPublishedAt:
      course.firstPublishedAt ?? (kind === 'APPROVED' ? '2026-12-24T08:00:00Z' : null),
    latestReview: updated,
    reviews: [updated, ...course.reviews]
  }
}

function multiCourseFetch(
  courses: Record<number, AdminCourseDetail>,
  onPost?: (
    courseId: number,
    action: 'approve' | 'reject' | 'offline',
    body: Record<string, unknown>,
    complete: () => Response
  ) => Promise<Response> | Response
) {
  return vi.fn(async (url: string, init?: RequestInit) => {
    const path = new URL(String(url)).pathname
    const method = init?.method ?? 'GET'
    const match = path.match(/\/api\/v1\/admin\/courses\/(\d+)(\/reviews|\/(approve|reject|offline))?$/)
    if (!match) {
      return errorResponse(404, 'NOT_FOUND', 'not found')
    }
    const courseId = Number(match[1])
    const course = courses[courseId]
    if (!course) {
      return errorResponse(404, 'NOT_FOUND', 'course not found')
    }
    if (method === 'GET' && match[2] === '/reviews') {
      return okResponse(course.reviews)
    }
    if (method === 'GET' && !match[2]) {
      return okResponse(course)
    }
    if (method === 'POST' && match[3]) {
      const action = match[3] as 'approve' | 'reject' | 'offline'
      const body = jsonBody(init)
      const complete = () => {
        const kind =
          action === 'approve' ? 'APPROVED' : action === 'reject' ? 'REJECTED' : 'OFFLINE'
        const updated = nextDecision(courses[courseId], kind, (body.comment as string | null) ?? null)
        courses[courseId] = updated
        return okResponse({ course: updated, review: updated.latestReview })
      }
      return onPost ? onPost(courseId, action, body, complete) : complete()
    }
    return errorResponse(404, 'NOT_FOUND', 'not found')
  })
}

describe('AdminCourseReviewView', () => {
  beforeEach(() => {
    clearSession()
    authState.token = 'admin-token'
    authState.sessionChecked = true
  })

  afterEach(() => {
    vi.unstubAllGlobals()
    vi.restoreAllMocks()
    clearSession()
  })

  it('shows course resources and approves a pending course after confirmation', async () => {
    const { fetchMock } = buildState()
    vi.stubGlobal('fetch', fetchMock)
    const { wrapper } = await mountView()

    expect(wrapper.text()).toContain('海洋大数据导论')
    expect(wrapper.text()).toContain('https://example.com/v1.mp4')
    expect(wrapper.find('[data-testid="admin-completeness-ok"]').exists()).toBe(true)
    expect(wrapper.find('[data-testid="admin-review-history"]').text()).toContain('待审核')

    await wrapper.find('[data-testid="review-comment"]').setValue('资源核验通过')
    await wrapper.find('[data-testid="open-approve-confirm"]').trigger('click')
    expect(wrapper.find('[data-testid="decision-confirm"]').exists()).toBe(true)
    await wrapper.find('[data-testid="confirm-decision"]').trigger('click')
    await flushPromises()
    await flushPromises()

    const postCall = fetchMock.mock.calls.find((call) => call[1]?.method === 'POST')
    expect(postCall).toBeTruthy()
    expect(String(postCall?.[0])).toContain('/api/v1/admin/courses/501/approve')
    expect(jsonBody(postCall?.[1])).toEqual({
      reviewId: 7001,
      version: 3,
      comment: '资源核验通过'
    })
    expect(wrapper.find('[data-testid="review-notice"]').text()).toContain('审核已通过')
    expect(wrapper.find('[data-testid="decision-unavailable"]').exists()).toBe(false)
    expect(wrapper.find('[data-testid="open-offline-confirm"]').exists()).toBe(true)
    expect(wrapper.find('[data-testid="admin-review-history"]').text()).toContain('已通过')
  })

  it('requires a reject reason and does not call the API when empty', async () => {
    const { fetchMock } = buildState()
    vi.stubGlobal('fetch', fetchMock)
    const { wrapper } = await mountView()

    await wrapper.find('[data-testid="open-reject-confirm"]').trigger('click')
    await flushPromises()
    expect(wrapper.find('[data-testid="review-field-error"]').text()).toContain('请填写原因')
    expect(wrapper.find('[data-testid="decision-confirm"]').exists()).toBe(false)
    expect(fetchMock.mock.calls.some((call) => call[1]?.method === 'POST')).toBe(false)

    await wrapper.find('[data-testid="review-comment"]').setValue('请更换失效视频')
    await wrapper.find('[data-testid="open-reject-confirm"]').trigger('click')
    await wrapper.find('[data-testid="confirm-decision"]').trigger('click')
    await flushPromises()
    await flushPromises()
    const postCall = fetchMock.mock.calls.find((call) => call[1]?.method === 'POST')
    expect(String(postCall?.[0])).toContain('/reject')
    expect(jsonBody(postCall?.[1]).comment).toBe('请更换失效视频')
    expect(wrapper.find('[data-testid="review-notice"]').text()).toContain('已驳回')
    expect(wrapper.find('[data-testid="decision-unavailable"]').exists()).toBe(true)
  })

  it('requires an offline reason, keeps input on version conflict and refreshes before retry', async () => {
    const initial = detail('PUBLISHED')
    const { state, fetchMock } = buildState(initial)
    let failOfflineOnce = true
    const original = fetchMock.getMockImplementation()!
    fetchMock.mockImplementation(async (url: string, init?: RequestInit) => {
      if (String(url).endsWith('/offline') && failOfflineOnce) {
        failOfflineOnce = false
        return errorResponse(409, 'VERSION_CONFLICT', 'Course version conflict')
      }
      return original(url, init)
    })
    vi.stubGlobal('fetch', fetchMock)
    const { wrapper } = await mountView()

    await wrapper.find('[data-testid="open-offline-confirm"]').trigger('click')
    await flushPromises()
    expect(wrapper.find('[data-testid="review-field-error"]').text()).toContain('请填写原因')

    await wrapper.find('[data-testid="review-comment"]').setValue('版权原因')
    await wrapper.find('[data-testid="open-offline-confirm"]').trigger('click')
    await wrapper.find('[data-testid="confirm-decision"]').trigger('click')
    await flushPromises()
    expect(wrapper.find('[data-testid="review-conflict"]').exists()).toBe(true)
    expect(wrapper.find<HTMLTextAreaElement>('[data-testid="review-comment"]').element.value).toBe('版权原因')
    expect(state.course.status).toBe('PUBLISHED')

    state.course = { ...state.course, version: state.course.version + 1 }
    await wrapper.find('[data-testid="refresh-review-conflict"]').trigger('click')
    await flushPromises()
    expect(wrapper.find('[data-testid="review-conflict"]').exists()).toBe(false)
    await wrapper.find('[data-testid="open-offline-confirm"]').trigger('click')
    await wrapper.find('[data-testid="confirm-decision"]').trigger('click')
    await flushPromises()
    await flushPromises()
    const offlineCall = fetchMock.mock.calls
      .filter((call) => String(call[0]).endsWith('/offline') && call[1]?.method === 'POST')
      .at(-1)
    expect(jsonBody(offlineCall?.[1])).toEqual({
      reviewId: 7001,
      version: 4,
      comment: '版权原因'
    })
    expect(wrapper.find('[data-testid="review-notice"]').text()).toContain('课程已下架')
    expect(wrapper.find('[data-testid="admin-review-history"]').text()).toContain('已下架')
  })

  it('shows conflict and keeps comment when approval races to a different status', async () => {
    const { fetchMock } = buildState()
    const original = fetchMock.getMockImplementation()!
    fetchMock.mockImplementation(async (url: string, init?: RequestInit) => {
      if (String(url).endsWith('/approve')) {
        return errorResponse(409, 'COURSE_STATE_CONFLICT', 'Only PENDING_REVIEW courses can be approved')
      }
      return original(url, init)
    })
    vi.stubGlobal('fetch', fetchMock)
    const { wrapper } = await mountView()

    await wrapper.find('[data-testid="review-comment"]').setValue('通过意见')
    await wrapper.find('[data-testid="open-approve-confirm"]').trigger('click')
    await wrapper.find('[data-testid="confirm-decision"]').trigger('click')
    await flushPromises()
    expect(wrapper.find('[data-testid="review-conflict"]').exists()).toBe(true)
    expect(wrapper.find('[data-testid="review-notice"]').exists()).toBe(false)
    expect(wrapper.find<HTMLTextAreaElement>('[data-testid="review-comment"]').element.value).toBe('通过意见')
    expect(wrapper.find('[data-testid="review-action-error"]').text()).toContain('审核状态或课程版本已变化')
  })

  it('keeps B detail when A approval resolves late after switching', async () => {
    const courses = {
      501: pendingCourse(501, '课程A', 7001),
      502: pendingCourse(502, '课程B', 7101)
    }
    let releaseA!: () => void
    const fetchMock = multiCourseFetch(courses, (courseId, action, _body, complete) => {
      if (courseId === 501 && action === 'approve') {
        const gate = Promise.withResolvers<Response>()
        releaseA = () => gate.resolve(complete())
        return gate.promise
      }
      return complete()
    })
    vi.stubGlobal('fetch', fetchMock)
    const { wrapper, router } = await mountView(501)

    await wrapper.find('[data-testid="review-comment"]').setValue('A 通过')
    await wrapper.find('[data-testid="open-approve-confirm"]').trigger('click')
    await flushPromises()
    await wrapper.find('[data-testid="confirm-decision"]').trigger('click')
    await flushPromises()
    await router.push('/admin/courses/502')
    await flushPromises()

    expect(wrapper.text()).toContain('课程B')
    expect(wrapper.find('[data-testid="review-notice"]').exists()).toBe(false)
    expect(wrapper.find('[data-testid="review-action-error"]').exists()).toBe(false)
    expect(wrapper.find('[data-testid="open-approve-confirm"]').attributes('disabled')).toBeUndefined()

    releaseA()
    await flushPromises()
    await flushPromises()
    expect(wrapper.text()).toContain('课程B')
    expect(wrapper.text()).not.toContain('课程A')
    expect(wrapper.find('[data-testid="review-notice"]').exists()).toBe(false)
    expect(wrapper.find('[data-testid="open-approve-confirm"]').exists()).toBe(true)
    const reviewed = wrapper.findComponent(AdminCourseReviewView).emitted('reviewed')
    expect(reviewed?.at(-1)?.[0]).toMatchObject({
      courseId: 501,
      status: 'PUBLISHED',
      action: 'approve',
      stale: true
    })
    const postCall = fetchMock.mock.calls.find((call) => String(call[0]).endsWith('/501/approve'))
    expect(jsonBody(postCall?.[1])).toEqual({ reviewId: 7001, version: 3, comment: 'A 通过' })
  })

  it('refreshes A when returning to it before A late approval resolves', async () => {
    const courses = {
      501: pendingCourse(501, '课程A', 7001),
      502: pendingCourse(502, '课程B', 7101)
    }
    let releaseA!: () => void
    const fetchMock = multiCourseFetch(courses, (courseId, action, _body, complete) => {
      if (courseId === 501 && action === 'approve') {
        const gate = Promise.withResolvers<Response>()
        releaseA = () => gate.resolve(complete())
        return gate.promise
      }
      return complete()
    })
    vi.stubGlobal('fetch', fetchMock)
    const { wrapper, router } = await mountView(501)

    await wrapper.find('[data-testid="open-approve-confirm"]').trigger('click')
    await flushPromises()
    await wrapper.find('[data-testid="confirm-decision"]').trigger('click')
    await flushPromises()
    await router.push('/admin/courses/502')
    await flushPromises()
    await router.push('/admin/courses/501')
    await flushPromises()
    expect(wrapper.text()).toContain('课程A')
    expect(courses[501].status).toBe('PENDING_REVIEW')

    releaseA()
    await flushPromises()
    await flushPromises()
    await flushPromises()
    expect(wrapper.text()).toContain('课程A')
    expect(wrapper.find('[data-testid="review-notice"]').text()).toContain('审核已通过')
    expect(wrapper.find('[data-testid="open-offline-confirm"]').exists()).toBe(true)
    const reviewed = wrapper.findComponent(AdminCourseReviewView).emitted('reviewed')
    expect(reviewed?.at(-1)?.[0]).toMatchObject({ courseId: 501, stale: true })
  })

  it.each([
    ['409 conflict', () => errorResponse(409, 'VERSION_CONFLICT', 'conflict')],
    ['500 error', () => errorResponse(500, 'INTERNAL_ERROR', 'failed')]
  ])('isolates A late %s from B', async (_label, makeError) => {
    const courses = {
      501: pendingCourse(501, '课程A', 7001),
      502: pendingCourse(502, '课程B', 7101)
    }
    let releaseA!: () => void
    const fetchMock = multiCourseFetch(courses, (courseId, action, _body, complete) => {
      if (courseId === 501 && action === 'approve') {
        const gate = Promise.withResolvers<Response>()
        releaseA = () => gate.resolve(makeError())
        return gate.promise
      }
      return complete()
    })
    vi.stubGlobal('fetch', fetchMock)
    const { wrapper, router } = await mountView(501)

    await wrapper.find('[data-testid="open-approve-confirm"]').trigger('click')
    await flushPromises()
    await wrapper.find('[data-testid="confirm-decision"]').trigger('click')
    await flushPromises()
    await router.push('/admin/courses/502')
    await flushPromises()
    releaseA()
    await flushPromises()

    expect(wrapper.text()).toContain('课程B')
    expect(wrapper.find('[data-testid="review-conflict"]').exists()).toBe(false)
    expect(wrapper.find('[data-testid="review-action-error"]').exists()).toBe(false)
    expect(wrapper.find('[data-testid="review-notice"]').exists()).toBe(false)
    expect(wrapper.find('[data-testid="open-approve-confirm"]').attributes('disabled')).toBeUndefined()
  })

  it('allows B independent conflict refresh and retry while A is pending', async () => {
    const courses = {
      501: pendingCourse(501, '课程A', 7001),
      502: pendingCourse(502, '课程B', 7101)
    }
    let releaseA!: () => void
    let failBOnce = true
    const fetchMock = multiCourseFetch(courses, (courseId, action, _body, complete) => {
      if (courseId === 501 && action === 'approve') {
        const gate = Promise.withResolvers<Response>()
        releaseA = () => gate.resolve(complete())
        return gate.promise
      }
      if (courseId === 502 && action === 'approve' && failBOnce) {
        failBOnce = false
        return errorResponse(409, 'VERSION_CONFLICT', 'conflict')
      }
      return complete()
    })
    vi.stubGlobal('fetch', fetchMock)
    const { wrapper, router } = await mountView(501)

    await wrapper.find('[data-testid="open-approve-confirm"]').trigger('click')
    await flushPromises()
    await wrapper.find('[data-testid="confirm-decision"]').trigger('click')
    await flushPromises()
    await router.push('/admin/courses/502')
    await flushPromises()

    await wrapper.find('[data-testid="review-comment"]').setValue('B 通过')
    await wrapper.find('[data-testid="open-approve-confirm"]').trigger('click')
    await flushPromises()
    await wrapper.find('[data-testid="confirm-decision"]').trigger('click')
    await flushPromises()
    expect(wrapper.find('[data-testid="review-conflict"]').exists()).toBe(true)
    expect(wrapper.find<HTMLTextAreaElement>('[data-testid="review-comment"]').element.value).toBe('B 通过')

    await wrapper.find('[data-testid="refresh-review-conflict"]').trigger('click')
    await flushPromises()
    expect(wrapper.find('[data-testid="review-conflict"]').exists()).toBe(false)
    await wrapper.find('[data-testid="open-approve-confirm"]').trigger('click')
    await flushPromises()
    await wrapper.find('[data-testid="confirm-decision"]').trigger('click')
    await flushPromises()
    await flushPromises()
    expect(wrapper.find('[data-testid="review-notice"]').text()).toContain('审核已通过')
    expect(wrapper.find('[data-testid="open-offline-confirm"]').exists()).toBe(true)

    releaseA()
    await flushPromises()
    await flushPromises()
    expect(wrapper.text()).toContain('课程B')
    expect(wrapper.find('[data-testid="review-notice"]').text()).toContain('审核已通过')
    expect(wrapper.find('[data-testid="open-offline-confirm"]').exists()).toBe(true)
    const bPosts = fetchMock.mock.calls.filter(
      (call) => String(call[0]).endsWith('/502/approve') && call[1]?.method === 'POST'
    )
    expect(bPosts.length).toBe(2)
    for (const call of bPosts) {
      expect(jsonBody(call[1])).toEqual({ reviewId: 7101, version: 3, comment: 'B 通过' })
    }
  })

  it('does not claim refresh success when detail GET fails, preserves comment and recovers', async () => {
    const { state, fetchMock } = buildState()
    const original = fetchMock.getMockImplementation()!
    let failDetail = false
    fetchMock.mockImplementation(async (url: string, init?: RequestInit) => {
      const path = new URL(String(url)).pathname
      if (
        failDetail &&
        (path.endsWith('/api/v1/admin/courses/501') || path.endsWith('/api/v1/admin/courses/501/reviews'))
      ) {
        return errorResponse(500, 'INTERNAL_ERROR', 'detail failed', {
          'X-Correlation-Id': 'corr-refresh'
        })
      }
      return original(url, init)
    })
    vi.stubGlobal('fetch', fetchMock)
    const { wrapper } = await mountView()
    await wrapper.find('[data-testid="review-comment"]').setValue('保留意见')
    failDetail = true
    await wrapper.find('[data-testid="refresh-admin-course"]').trigger('click')
    await flushPromises()

    expect(wrapper.find('[data-testid="review-notice"]').exists()).toBe(false)
    expect(wrapper.text()).toContain('corr-refresh')
    expect(wrapper.find<HTMLTextAreaElement>('[data-testid="review-comment"]').element.value).toBe('保留意见')

    failDetail = false
    state.course = { ...state.course }
    await wrapper.find('[data-testid="refresh-admin-course"]').trigger('click')
    await flushPromises()
    expect(wrapper.find('[data-testid="review-notice"]').text()).toContain('已刷新最新审核状态与版本')
    expect(wrapper.find<HTMLTextAreaElement>('[data-testid="review-comment"]').element.value).toBe('保留意见')
  })

  it('ignores a late A refresh response after switching to B', async () => {
    const courses = {
      501: pendingCourse(501, '课程A', 7001),
      502: pendingCourse(502, '课程B', 7101)
    }
    const baseFetch = multiCourseFetch(courses)
    let holdA = false
    const releases: Array<() => void> = []
    const fetchMock = vi.fn(async (url: string, init?: RequestInit) => {
      const path = new URL(String(url)).pathname
      const method = init?.method ?? 'GET'
      if (
        holdA &&
        method === 'GET' &&
        (path.endsWith('/api/v1/admin/courses/501') || path.endsWith('/api/v1/admin/courses/501/reviews'))
      ) {
        const gate = Promise.withResolvers<Response>()
        releases.push(() => gate.resolve(baseFetch(url, init)))
        return gate.promise
      }
      return baseFetch(url, init)
    })
    vi.stubGlobal('fetch', fetchMock)
    const { wrapper, router } = await mountView(501)
    holdA = true
    await wrapper.find('[data-testid="refresh-admin-course"]').trigger('click')
    await router.push('/admin/courses/502')
    await flushPromises()
    for (const release of releases.splice(0)) {
      release()
    }
    await flushPromises()

    expect(wrapper.text()).toContain('课程B')
    expect(wrapper.find('[data-testid="review-notice"]').exists()).toBe(false)
  })

  it('focuses confirmation and returns focus to cancel trigger', async () => {
    const { fetchMock } = buildState()
    vi.stubGlobal('fetch', fetchMock)
    const { wrapper } = await mountView(501, true)
    const trigger = wrapper.find('[data-testid="open-approve-confirm"]').element as HTMLElement
    await wrapper.find('[data-testid="open-approve-confirm"]').trigger('click')
    await flushPromises()
    const confirm = wrapper.find('[data-testid="confirm-decision"]').element as HTMLElement
    expect(document.activeElement).toBe(confirm)

    await wrapper.find('[data-testid="decision-confirm"]').trigger('keydown', { key: 'Escape' })
    await flushPromises()
    expect(wrapper.find('[data-testid="decision-confirm"]').exists()).toBe(false)
    expect(document.activeElement).toBe(trigger)
    wrapper.unmount()
  })
})
