import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import TeacherCourseEditView from '../src/views/TeacherCourseEditView.vue'
import type { Completeness, CourseDetail, CourseReview, CourseSummary } from '../src/api/course'
import { authState, clearSession } from '../src/stores/auth'
import { buttonByText, errorResponse, jsonBody, okResponse } from './test-helpers'

function makeCourse(overrides: Partial<CourseDetail> = {}): CourseDetail {
  return {
    id: 101,
    courseName: '海洋大数据导论',
    coverUrl: 'https://cdn.example.com/cover.png',
    description: '课程简介',
    categoryId: 2,
    status: 'DRAFT',
    version: 2,
    everPublished: false,
    firstPublishedAt: null,
    createdAt: '2026-12-24T05:00:00Z',
    updatedAt: '2026-12-24T06:00:00Z',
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
            resourceStatus: 'PENDING_CHECK',
            resourceCheckedAt: null,
            resourceCheckedBy: null,
            sortOrder: 0
          }
        ],
        attachments: [
          {
            id: 401,
            chapterId: 201,
            name: '课件一',
            url: 'https://example.com/a1.pdf',
            resourceStatus: 'INVALID',
            resourceCheckedAt: null,
            resourceCheckedBy: null,
            sortOrder: 0
          }
        ]
      },
      {
        id: 202,
        title: '第二章',
        sortOrder: 1,
        videos: [],
        attachments: []
      }
    ],
    ...overrides
  }
}

const categoriesPage = {
  items: [
    {
      id: 1,
      name: '海洋科学',
      parentId: null,
      sortOrder: 0,
      enabled: true,
      createdAt: '',
      updatedAt: ''
    },
    {
      id: 2,
      name: '海洋数据',
      parentId: 1,
      sortOrder: 0,
      enabled: true,
      createdAt: '',
      updatedAt: ''
    }
  ],
  page: 0,
  size: 100,
  totalElements: 2,
  totalPages: 1
}

const incomplete: Completeness = {
  complete: false,
  errors: [
    { code: 'VIDEO_NOT_VALID', message: 'Video 301 has not been confirmed valid' },
    { code: 'ATTACHMENT_NOT_VALID', message: 'Attachment 401 has not been confirmed valid' }
  ]
}

async function mountView(initialPath = '/teacher/courses/101', attach = false) {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      {
        path: '/teacher/courses/:courseId',
        name: 'teacher-course-edit',
        component: TeacherCourseEditView
      },
      { path: '/teacher/courses', name: 'teacher-courses', component: { template: '<div />' } },
      {
        path: '/teacher/courses/:courseId/chapters/:chapterId/quiz',
        name: 'teacher-quiz-edit',
        component: { template: '<div />' }
      },
      {
        path: '/teacher/courses/:courseId/submissions',
        name: 'teacher-submissions',
        component: { template: '<div />' }
      },
      {
        path: '/teacher/courses/:courseId/statistics',
        name: 'teacher-statistics',
        component: { template: '<div />' }
      },
      { path: '/login', name: 'login', component: { template: '<div />' } }
    ]
  })
  await router.push(initialPath)
  await router.isReady()
  const wrapper = mount(
    { template: '<router-view />' },
    { global: { plugins: [router] }, attachTo: attach ? document.body : undefined }
  )
  await flushPromises()
  await flushPromises()
  return { wrapper, router }
}

function baseFetch(state: {
  detail: CourseDetail
  completeness: Completeness
  reviews?: CourseReview[]
  failSave?: boolean
  failChapter?: boolean
  failReorder?: boolean
  failSubmit?: 'version' | 'incomplete'
}) {
  return vi.fn(async (url: string, init?: RequestInit) => {
    const parsed = new URL(String(url))
    const path = parsed.pathname
    const method = init?.method ?? 'GET'
    if (path.endsWith('/api/v1/teacher/categories')) {
      return okResponse(categoriesPage)
    }
    if (path.endsWith('/api/v1/teacher/courses/101/completeness')) {
      return okResponse(state.completeness)
    }
    if (path.endsWith('/api/v1/teacher/courses/101/preview')) {
      return okResponse(state.detail)
    }
    if (path.endsWith('/api/v1/teacher/courses/101/reviews') && method === 'GET') {
      return okResponse(state.reviews ?? [])
    }
    if (path.endsWith('/api/v1/teacher/courses/101/submit') && method === 'POST') {
      if (state.failSubmit === 'version') {
        return errorResponse(409, 'VERSION_CONFLICT', 'Course version conflict')
      }
      if (state.failSubmit === 'incomplete') {
        return errorResponse(409, 'COURSE_STATE_CONFLICT', 'Course is not ready for submission')
      }
      const body = jsonBody(init)
      const nextVersion = Number(body.version) + 1
      state.detail = {
        ...state.detail,
        status: 'PENDING_REVIEW',
        version: nextVersion
      }
      const review: CourseReview = {
        reviewId: 9001,
        courseId: 101,
        submitterId: 1,
        reviewerId: null,
        submittedVersion: nextVersion,
        submittedAt: '2026-12-24T07:00:00Z',
        reviewedAt: null,
        reviewStatus: 'PENDING',
        reviewComment: null
      }
      state.reviews = [review, ...(state.reviews ?? [])]
      return okResponse({ course: state.detail, review })
    }
    if (path.endsWith('/api/v1/teacher/courses/101/revise') && method === 'POST') {
      const body = jsonBody(init)
      state.detail = {
        ...state.detail,
        status: 'DRAFT',
        version: Number(body.version) + 1
      }
      return okResponse(state.detail)
    }
    if (path.endsWith('/api/v1/teacher/courses/101') && method === 'GET') {
      return okResponse(state.detail)
    }
    if (path.endsWith('/api/v1/teacher/courses/101') && method === 'PUT') {
      if (state.failSave) {
        return errorResponse(409, 'VERSION_CONFLICT', 'Course version conflict')
      }
      const body = jsonBody(init)
      state.detail = {
        ...state.detail,
        courseName: String(body.courseName),
        coverUrl: (body.coverUrl as string | null) ?? null,
        description: (body.description as string | null) ?? null,
        categoryId: (body.categoryId as number | null) ?? null,
        version: state.detail.version + 1
      }
      return okResponse(state.detail)
    }
    if (path.endsWith('/api/v1/teacher/courses/101/chapters') && method === 'POST') {
      if (state.failChapter) {
        return errorResponse(500, 'INTERNAL_ERROR', 'Internal server error')
      }
      const body = jsonBody(init)
      const newChapter = {
        id: 299,
        title: String(body.title),
        sortOrder: state.detail.chapters.length,
        videos: [],
        attachments: []
      }
      state.detail = {
        ...state.detail,
        version: state.detail.version + 1,
        chapters: [...state.detail.chapters, newChapter]
      }
      return okResponse(state.detail)
    }
    if (path.endsWith('/api/v1/teacher/courses/101/chapters/order') && method === 'PUT') {
      if (state.failReorder) {
        return errorResponse(500, 'INTERNAL_ERROR', 'Internal server error')
      }
      const ids = jsonBody(init).ids as number[]
      state.detail = {
        ...state.detail,
        version: state.detail.version + 1,
        chapters: ids.map((id, index) => ({
          ...state.detail.chapters.find((chapter) => chapter.id === id)!,
          sortOrder: index
        }))
      }
      return okResponse(state.detail)
    }
    if (path.includes('/videos') && method === 'POST') {
      return okResponse(state.detail)
    }
    return errorResponse(404, 'NOT_FOUND', 'not found')
  })
}

describe('TeacherCourseEditView', () => {
  beforeEach(() => {
    clearSession()
    authState.token = 'teacher-token'
    authState.sessionChecked = true
  })

  afterEach(() => {
    vi.unstubAllGlobals()
    vi.restoreAllMocks()
    clearSession()
  })

  it('focuses the requested chapters and quiz targets after async load', async () => {
    const state = { detail: makeCourse(), completeness: incomplete }
    vi.stubGlobal('fetch', baseFetch(state))

    const chaptersView = await mountView('/teacher/courses/101#chapters', true)
    await flushPromises()
    const chapters = chaptersView.wrapper.find('#chapters').element as HTMLElement
    expect(chapters.getAttribute('tabindex')).toBe('-1')
    expect(document.activeElement).toBe(chapters)
    chaptersView.wrapper.unmount()

    const quizView = await mountView('/teacher/courses/101#quiz-config', true)
    await flushPromises()
    const quizLink = quizView.wrapper.find('#quiz-config').element as HTMLElement
    expect(quizLink.getAttribute('data-testid')).toBe('chapter-quiz-link-201')
    expect(document.activeElement).toBe(quizLink)
    quizView.wrapper.unmount()
  })

  it('preserves basic-info input on version conflict and refreshes only after confirmation', async () => {
    const state = { detail: makeCourse(), completeness: incomplete, failSave: true }
    const fetchMock = baseFetch(state)
    vi.stubGlobal('fetch', fetchMock)

    const { wrapper } = await mountView()
    expect(wrapper.find<HTMLInputElement>('[data-testid="edit-course-name"]').element.value).toBe(
      '海洋大数据导论'
    )
    expect(wrapper.text()).toContain('未确认有效')

    await wrapper.find('[data-testid="edit-course-name"]').setValue('本地未保存标题')
    expect(wrapper.find('[data-testid="save-state"]').text()).toContain('有未保存修改')
    await wrapper.find('.basic-card form').trigger('submit')
    await flushPromises()

    expect(wrapper.find<HTMLInputElement>('[data-testid="edit-course-name"]').element.value).toBe(
      '本地未保存标题'
    )
    expect(wrapper.text()).toContain('课程版本已变化')
    expect(wrapper.text()).toContain('已保留你的输入')
    expect(wrapper.find('[data-testid="course-notice"]').exists()).toBe(false)

    state.failSave = false
    state.detail = makeCourse({ courseName: '服务器最新标题', version: 3 })
    await wrapper.find('[data-testid="refresh-conflict"]').trigger('click')
    await flushPromises()
    expect(wrapper.find<HTMLInputElement>('[data-testid="edit-course-name"]').element.value).toBe(
      '服务器最新标题'
    )
    expect(wrapper.text()).not.toContain('课程版本已变化')

    await wrapper.find('[data-testid="edit-course-name"]').setValue('保存成功标题')
    await wrapper.find('.basic-card form').trigger('submit')
    await flushPromises()
    const putCalls = fetchMock.mock.calls.filter((call) => call[1]?.method === 'PUT')
    expect(putCalls.length).toBe(2)
    expect(jsonBody(putCalls[1][1]).version).toBe(3)
    expect(wrapper.find('[data-testid="course-notice"]').text()).toContain('已确认')
    expect(wrapper.find('[data-testid="save-state"]').text()).toBe('已确认保存')
  })

  it('does not report a failed chapter save as successful and keeps the chapter input', async () => {
    const state = { detail: makeCourse(), completeness: incomplete, failChapter: true }
    const fetchMock = baseFetch(state)
    vi.stubGlobal('fetch', fetchMock)

    const { wrapper } = await mountView()
    await wrapper.find('[data-testid="new-chapter-title"]').setValue('尚未保存的章节')
    await wrapper.find('form.add-chapter').trigger('submit')
    await flushPromises()
    await flushPromises()

    expect(wrapper.find<HTMLInputElement>('[data-testid="new-chapter-title"]').element.value).toBe(
      '尚未保存的章节'
    )
    expect(wrapper.text()).not.toContain('尚未保存的章节\n')
    expect(wrapper.find('[data-testid="course-notice"]').exists()).toBe(false)
    expect(wrapper.text()).toContain('服务暂时不可用')

    state.failChapter = false
    await wrapper.find('form.add-chapter').trigger('submit')
    await flushPromises()
    await flushPromises()
    expect(wrapper.text()).toContain('尚未保存的章节')
    expect(wrapper.find('[data-testid="course-notice"]').text()).toContain('已新增章节')
    expect(wrapper.find<HTMLInputElement>('[data-testid="new-chapter-title"]').element.value).toBe('')
  })

  it('rolls back visual chapter order on reorder failure, rejects bad video URL, checks completeness and preview', async () => {
    const state = { detail: makeCourse(), completeness: incomplete, failReorder: true }
    const fetchMock = baseFetch(state)
    vi.stubGlobal('fetch', fetchMock)

    const { wrapper } = await mountView()
    const chapterTitles = () =>
      wrapper.findAll('.chapter .chapter-title strong').map((node) => node.text())
    expect(chapterTitles()).toEqual(['第一章', '第二章'])

    await buttonByText(wrapper.find('[data-testid="chapter-201"]'), '下移').trigger('click')
    await flushPromises()
    expect(wrapper.text()).toContain('服务暂时不可用')
    expect(chapterTitles()).toEqual(['第一章', '第二章'])

    state.failReorder = false
    await buttonByText(wrapper.find('[data-testid="chapter-201"]'), '下移').trigger('click')
    await flushPromises()
    expect(chapterTitles()).toEqual(['第二章', '第一章'])

    await buttonByText(wrapper.find('[data-testid="chapter-201"]'), '添加视频').trigger('click')
    await wrapper.find('[data-testid="new-video-title"]').setValue('坏链接视频')
    await wrapper.find('[data-testid="new-video-url"]').setValue('javascript:alert(1)')
    await wrapper.find('form.add-form').trigger('submit')
    await flushPromises()
    expect(wrapper.text()).toContain('http/https')
    expect(fetchMock.mock.calls.some((call) => String(call[0]).includes('/videos') && call[1]?.method === 'POST')).toBe(false)

    state.completeness = { complete: true, errors: [] }
    await wrapper.find('[data-testid="check-completeness"]').trigger('click')
    await flushPromises()
    expect(wrapper.find('[data-testid="completeness-ok"]').exists()).toBe(true)
    expect(wrapper.find('[data-testid="course-notice"]').text()).toContain('提交审核时后端会再次强制校验')
    expect(wrapper.text()).toContain('草稿')

    await wrapper.find('[data-testid="toggle-preview"]').trigger('click')
    await flushPromises()
    expect(wrapper.find('[data-testid="preview-panel"]').exists()).toBe(true)
    expect(wrapper.find('[data-testid="preview-panel"]').text()).toContain('第一章')
    expect(wrapper.find('[data-testid="preview-panel"]').text()).toContain('视频一')
  })

  it('submits draft only after confirmation, blocks unsaved changes and locks the course', async () => {
    const state = { detail: makeCourse(), completeness: { complete: true, errors: [] } }
    const fetchMock = baseFetch(state)
    vi.stubGlobal('fetch', fetchMock)
    const { wrapper } = await mountView()

    await wrapper.find('[data-testid="edit-course-name"]').setValue('未保存标题')
    await wrapper.find('[data-testid="open-submit-confirm"]').trigger('click')
    await flushPromises()
    expect(wrapper.find('[data-testid="submit-confirm"]').exists()).toBe(false)
    expect(wrapper.find('[data-testid="course-action-error"]').exists()).toBe(true)
    expect(wrapper.text()).toContain('请先保存或放弃未保存的修改')

    await wrapper.find('[data-testid="edit-course-name"]').setValue('海洋大数据导论')
    await wrapper.find('[data-testid="open-submit-confirm"]').trigger('click')
    await flushPromises()
    expect(wrapper.find('[data-testid="submit-confirm"]').exists()).toBe(true)

    await wrapper.find('[data-testid="confirm-submit"]').trigger('click')
    await flushPromises()
    await flushPromises()
    const submitCalls = fetchMock.mock.calls.filter(
      (call) => String(call[0]).endsWith('/api/v1/teacher/courses/101/submit') && call[1]?.method === 'POST'
    )
    expect(submitCalls.length).toBe(1)
    expect(jsonBody(submitCalls[0][1]).version).toBe(2)
    expect(wrapper.find('[data-testid="readonly-banner"]').text()).toContain('待审核')
    expect(wrapper.find('[data-testid="open-submit-confirm"]').exists()).toBe(false)
    expect(wrapper.find('[data-testid="new-chapter-title"]').exists()).toBe(false)
    expect(wrapper.find('[data-testid="review-history"]').text()).toContain('审核 #9001')
    expect(wrapper.find('[data-testid="review-history"]').text()).toContain('待审核')
    expect(wrapper.find('[data-testid="course-notice"]').text()).toContain('已提交审核')
  })

  it('shows rejection reason, starts revision and preserves history', async () => {
    const rejected: CourseReview = {
      reviewId: 8002,
      courseId: 101,
      submitterId: 1,
      reviewerId: 9,
      submittedVersion: 3,
      submittedAt: '2026-12-24T06:00:00Z',
      reviewedAt: '2026-12-24T06:30:00Z',
      reviewStatus: 'REJECTED',
      reviewComment: '请更换失效视频'
    }
    const state = {
      detail: makeCourse({ status: 'REJECTED', version: 4 }),
      completeness: incomplete,
      reviews: [rejected]
    }
    const fetchMock = baseFetch(state)
    vi.stubGlobal('fetch', fetchMock)
    const { wrapper } = await mountView()

    expect(wrapper.find('[data-testid="latest-review-reason"]').text()).toContain('请更换失效视频')
    expect(wrapper.find<HTMLInputElement>('[data-testid="edit-course-name"]').element.disabled).toBe(true)
    await wrapper.find('[data-testid="open-revise-confirm"]').trigger('click')
    expect(wrapper.find('[data-testid="revise-confirm"]').exists()).toBe(true)
    await wrapper.find('[data-testid="confirm-revise"]').trigger('click')
    await flushPromises()
    await flushPromises()
    const reviseCalls = fetchMock.mock.calls.filter(
      (call) => String(call[0]).endsWith('/api/v1/teacher/courses/101/revise') && call[1]?.method === 'POST'
    )
    expect(reviseCalls.length).toBe(1)
    expect(jsonBody(reviseCalls[0][1]).version).toBe(4)
    expect(wrapper.find<HTMLInputElement>('[data-testid="edit-course-name"]').element.disabled).toBe(false)
    expect(wrapper.find('[data-testid="review-history"]').text()).toContain('请更换失效视频')
    expect(wrapper.find('[data-testid="course-notice"]').text()).toContain('已开始修订')
  })

  it('keeps input and offers refresh when submit hits a version conflict', async () => {
    const state = {
      detail: makeCourse({ version: 6 }),
      completeness: { complete: true, errors: [] },
      failSubmit: 'version' as const
    }
    vi.stubGlobal('fetch', baseFetch(state))
    const { wrapper } = await mountView()
    await wrapper.find('[data-testid="open-submit-confirm"]').trigger('click')
    await wrapper.find('[data-testid="confirm-submit"]').trigger('click')
    await flushPromises()
    expect(wrapper.find('[data-testid="course-notice"]').exists()).toBe(false)
    expect(wrapper.find('[data-testid="refresh-conflict"]').exists()).toBe(true)
    expect(wrapper.text()).toContain('课程版本已变化')
    expect(wrapper.find('[data-testid="open-submit-confirm"]').exists()).toBe(true)
  })

  it('shows frozen banner and disables structural actions after first publication', async () => {
    const state = {
      detail: makeCourse({ everPublished: true, version: 5 }),
      completeness: incomplete
    }
    vi.stubGlobal('fetch', baseFetch(state))

    const { wrapper } = await mountView()
    expect(wrapper.find('[data-testid="frozen-banner"]').text()).toContain('结构已冻结')
    expect(wrapper.find('[data-testid="new-chapter-title"]').exists()).toBe(false)
    expect(
      wrapper.find('[data-testid="open-add-video"]').attributes('disabled')
    ).toBeDefined()
    expect(
      buttonByText(wrapper.find('[data-testid="chapter-201"]'), '删除').attributes('disabled')
    ).toBeDefined()
    expect(
      buttonByText(wrapper.find('[data-testid="chapter-201"]'), '下移').attributes('disabled')
    ).toBeDefined()
    // Marking a resource invalid is still possible after publication while in DRAFT revision.
    expect(wrapper.find('[data-testid="video-status-select"]').attributes('disabled')).toBeUndefined()
    expect(wrapper.find('[data-testid="course-submissions-link"]').attributes('href')).toContain(
      '/teacher/courses/101/submissions'
    )
    expect(wrapper.find('[data-testid="course-statistics-link"]').attributes('href')).toContain(
      '/teacher/courses/101/statistics'
    )
    expect(wrapper.find('[data-testid="chapter-quiz-link-201"]').attributes('href')).toContain(
      '/teacher/courses/101/chapters/201/quiz'
    )
    expect(
      wrapper.find('[data-testid="chapter-submissions-link-201"]').attributes('href')
    ).toContain('/teacher/courses/101/submissions?chapterId=201')
  })
})
