import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import TeacherSubmissionsView from '../src/views/TeacherSubmissionsView.vue'
import type { CourseDetail } from '../src/api/course'
import type { SubmissionResult, SubmissionSummary } from '../src/api/quiz'
import { authState, clearSession } from '../src/stores/auth'
import { errorResponse, okResponse } from './test-helpers'

function makeCourse(overrides: Partial<CourseDetail> = {}): CourseDetail {
  return {
    id: 101,
    courseName: '海洋大数据导论',
    coverUrl: null,
    description: null,
    categoryId: 2,
    status: 'PUBLISHED',
    version: 5,
    everPublished: true,
    firstPublishedAt: '2026-12-24T07:00:00Z',
    createdAt: '2026-12-24T05:00:00Z',
    updatedAt: '2026-12-24T07:00:00Z',
    chapters: [
      { id: 201, title: '第一章 测验章节', sortOrder: 0, videos: [], attachments: [] },
      { id: 202, title: '第二章 应用', sortOrder: 1, videos: [], attachments: [] }
    ],
    ...overrides
  }
}

function summary(overrides: Partial<SubmissionSummary> = {}): SubmissionSummary {
  return {
    submissionId: 501,
    quizId: 301,
    courseId: 101,
    chapterId: 201,
    chapterTitle: '第一章 测验章节',
    studentId: 11,
    studentUsername: 'student-a',
    studentName: '学生甲',
    requestId: 'req-partial',
    attemptNumber: 2,
    submittedAt: '2026-12-24T10:06:00Z',
    score: 2.5,
    maxScore: 10,
    ...overrides
  }
}

function result(overrides: Partial<SubmissionResult> = {}): SubmissionResult {
  return {
    submissionId: 501,
    quizId: 301,
    courseId: 101,
    chapterId: 201,
    chapterTitle: '第一章 测验章节',
    studentId: 11,
    studentUsername: 'student-a',
    studentName: '学生甲',
    requestId: 'req-partial',
    attemptNumber: 2,
    submittedAt: '2026-12-24T10:06:00Z',
    score: 2.5,
    maxScore: 10,
    answers: [
      {
        questionId: 401,
        type: 'SINGLE',
        stem: '海温升高时声速如何变化？',
        explanation: '温度升高时声速增大。',
        score: 4.5,
        earnedScore: 0,
        correct: false,
        selectedOptionId: 'a',
        booleanAnswer: null,
        correctOptionId: 'b',
        correctBoolean: null,
        options: [
          { optionId: 'a', text: '减小', correct: false },
          { optionId: 'b', text: '增大', correct: true }
        ]
      },
      {
        questionId: 402,
        type: 'TRUE_FALSE',
        stem: '海水盐度会影响声速。',
        explanation: '盐度变化会改变声速。',
        score: 2.5,
        earnedScore: 2.5,
        correct: true,
        selectedOptionId: null,
        booleanAnswer: true,
        correctOptionId: null,
        correctBoolean: true,
        options: []
      }
    ],
    ...overrides
  }
}

async function mountView(path = '/teacher/courses/101/submissions') {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      {
        path: '/teacher/courses/:courseId/submissions',
        name: 'teacher-submissions',
        component: TeacherSubmissionsView
      },
      {
        path: '/teacher/courses/:courseId',
        name: 'teacher-course-edit',
        component: { template: '<div />' }
      },
      {
        path: '/teacher/courses/:courseId/chapters/:chapterId/quiz',
        name: 'teacher-quiz-edit',
        component: { template: '<div />' }
      },
      { path: '/login', name: 'login', component: { template: '<div />' } }
    ]
  })
  await router.push(path)
  await router.isReady()
  const wrapper = mount(TeacherSubmissionsView, { global: { plugins: [router] } })
  await flushPromises()
  return { wrapper, router }
}

describe('TeacherSubmissionsView', () => {
  beforeEach(() => {
    clearSession()
    authState.token = 'teacher-token'
    authState.sessionChecked = true
  })

  afterEach(() => {
    vi.unstubAllGlobals()
    clearSession()
  })

  it('lists submissions with attempts and renders the selected snapshot detail', async () => {
    const fetchMock = vi.fn(async (url: string, init?: RequestInit) => {
      const method = init?.method ?? 'GET'
      if (String(url).endsWith('/api/v1/teacher/courses/101') && method === 'GET') {
        return okResponse(makeCourse())
      }
      if (String(url).includes('/api/v1/teacher/courses/101/submissions?') && method === 'GET') {
        return okResponse({
          items: [
            summary(),
            summary({
              submissionId: 502,
              studentId: 12,
              studentUsername: 'student-b',
              studentName: '学生乙',
              attemptNumber: 1,
              score: 10,
              requestId: 'req-full'
            })
          ],
          page: 0,
          size: 20,
          totalElements: 2,
          totalPages: 1
        })
      }
      if (String(url).endsWith('/api/v1/teacher/courses/101/submissions/501') && method === 'GET') {
        return okResponse(result())
      }
      return errorResponse(404, 'NOT_FOUND', 'not found')
    })
    vi.stubGlobal('fetch', fetchMock)

    const { wrapper } = await mountView()
    expect(fetchMock.mock.calls.some((call) => String(call[0]).includes('/submissions?page=0&size=20'))).toBe(true)
    const row1 = wrapper.find('[data-testid="submission-row-501"]').text()
    expect(row1).toContain('学生甲')
    expect(row1).toContain('student-a')
    expect(row1).toContain('第 2 次')
    expect(row1).toContain('2.5')
    expect(row1).toContain('第一章 测验章节')
    const row2 = wrapper.find('[data-testid="submission-row-502"]').text()
    expect(row2).toContain('学生乙')
    expect(row2).toContain('第 1 次')
    expect(row2).toContain('10')
    expect(wrapper.find('[data-testid="submission-detail"]').exists()).toBe(false)

    await wrapper.find('[data-testid="view-submission-501"]').trigger('click')
    await flushPromises()

    const detail = wrapper.find('[data-testid="submission-detail"]')
    expect(detail.exists()).toBe(true)
    expect(detail.text()).toContain('答卷 #501')
    expect(detail.text()).toContain('学生甲')
    expect(detail.text()).toContain('第 2 次提交')
    expect(wrapper.find('[data-testid="detail-score"]').text()).toContain('2.5')
    expect(wrapper.find('[data-testid="detail-score"]').text()).toContain('10')
    expect(detail.text()).toContain('海温升高时声速如何变化？')
    expect(detail.text()).toContain('海水盐度会影响声速。')
    expect(detail.find('[data-testid="student-answer"]').text()).toContain('a. 减小')
    expect(detail.find('[data-testid="correct-answer"]').text()).toContain('b. 增大')
    expect(detail.text()).toContain('温度升高时声速增大。')
    expect(detail.text()).toContain('✓ 正确答案')
    expect(detail.text()).toContain('学生选择')
    expect(detail.text()).toContain('正确')
    expect(detail.text()).toContain('错误')
  })

  it('filters by chapter/student, paginates and shows empty state', async () => {
    let lastQuery = ''
    const fetchMock = vi.fn(async (url: string, init?: RequestInit) => {
      const method = init?.method ?? 'GET'
      if (String(url).endsWith('/api/v1/teacher/courses/101') && method === 'GET') {
        return okResponse(makeCourse())
      }
      if (String(url).includes('/api/v1/teacher/courses/101/submissions?')) {
        lastQuery = String(url)
        if (lastQuery.includes('chapterId=202')) {
          return okResponse({ items: [], page: 0, size: 20, totalElements: 0, totalPages: 0 })
        }
        const page = /page=(\d+)/.exec(lastQuery)?.[1] ?? '0'
        return okResponse({
          items: [summary({ submissionId: 501, score: 2.5 })],
          page: Number(page),
          size: 20,
          totalElements: 21,
          totalPages: 2
        })
      }
      return errorResponse(404, 'NOT_FOUND', 'not found')
    })
    vi.stubGlobal('fetch', fetchMock)

    const { wrapper } = await mountView()
    expect(wrapper.find('[data-testid="submission-row-501"]').exists()).toBe(true)

    await wrapper.find('[data-testid="filter-student"]').setValue('abc')
    await wrapper.find('[data-testid="apply-filters"]').trigger('click')
    await flushPromises()
    expect(wrapper.find('[data-testid="submissions-action-error"]').text()).toContain('学生编号必须为正整数')
    expect(fetchMock.mock.calls.some((call) => String(call[0]).includes('studentId=abc'))).toBe(false)

    await wrapper.find('[data-testid="filter-student"]').setValue('11')
    await wrapper.find('[data-testid="filter-chapter"]').setValue('201')
    await wrapper.find('[data-testid="apply-filters"]').trigger('click')
    await flushPromises()
    expect(lastQuery).toContain('chapterId=201')
    expect(lastQuery).toContain('studentId=11')
    expect(lastQuery).toContain('page=0')
    expect(wrapper.find('[data-testid="submissions-to-quiz"]').exists()).toBe(true)

    await wrapper.find('[data-testid="filter-chapter"]').setValue('202')
    await wrapper.find('[data-testid="apply-filters"]').trigger('click')
    await flushPromises()
    expect(wrapper.find('[data-testid="submissions-empty"]').exists()).toBe(true)
    expect(wrapper.text()).toContain('暂无提交记录')

    // Reset to unfiltered and paginate.
    await wrapper.find('[data-testid="reset-filters"]').trigger('click')
    await flushPromises()
    expect(lastQuery).toContain('page=0')
    expect(lastQuery).not.toContain('chapterId=')
    const nextButton = wrapper.findAll('button').find((button) => button.text().trim() === '下一页')
    expect(nextButton).toBeDefined()
    await nextButton!.trigger('click')
    await flushPromises()
    expect(lastQuery).toContain('page=1')
  })

  it('shows a detail error for a missing or unauthorized submission', async () => {
    const fetchMock = vi.fn(async (url: string, init?: RequestInit) => {
      const method = init?.method ?? 'GET'
      if (String(url).endsWith('/api/v1/teacher/courses/101') && method === 'GET') {
        return okResponse(makeCourse())
      }
      if (String(url).includes('/api/v1/teacher/courses/101/submissions?')) {
        return okResponse({
          items: [summary({ submissionId: 501 })],
          page: 0,
          size: 20,
          totalElements: 1,
          totalPages: 1
        })
      }
      if (String(url).endsWith('/submissions/501')) {
        return errorResponse(404, 'NOT_FOUND', 'Submission not found')
      }
      return errorResponse(404, 'NOT_FOUND', 'not found')
    })
    vi.stubGlobal('fetch', fetchMock)

    const { wrapper } = await mountView()
    await wrapper.find('[data-testid="view-submission-501"]').trigger('click')
    await flushPromises()
    expect(wrapper.find('[data-testid="submission-detail-error"]').text()).toContain('不存在')
    expect(wrapper.find('[data-testid="submission-detail"]').exists()).toBe(false)
  })
})
