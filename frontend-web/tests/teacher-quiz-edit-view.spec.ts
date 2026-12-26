import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import TeacherQuizEditView from '../src/views/TeacherQuizEditView.vue'
import type { CourseDetail } from '../src/api/course'
import type { TeacherQuizView } from '../src/api/quiz'
import { authState, clearSession } from '../src/stores/auth'
import { errorResponse, jsonBody, okResponse } from './test-helpers'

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
        title: '第一章 测验章节',
        sortOrder: 0,
        videos: [],
        attachments: []
      }
    ],
    ...overrides
  }
}

const savedQuiz: TeacherQuizView = {
  quizId: 301,
  courseId: 101,
  chapterId: 201,
  openAt: new Date('2026-12-24T10:00').toISOString(),
  closeAt: new Date('2026-12-24T11:00').toISOString(),
  questions: [
    {
      questionId: 401,
      type: 'SINGLE',
      stem: '海温升高时声速如何变化？',
      explanation: '温度升高时声速增大。',
      score: 4.5,
      options: [
        { optionId: 'a', text: '减小' },
        { optionId: 'b', text: '增大' }
      ],
      correctOptionIds: ['b'],
      correctBoolean: null
    },
    {
      questionId: 402,
      type: 'TRUE_FALSE',
      stem: '海水盐度会影响声速。',
      explanation: '盐度变化会改变声速。',
      score: 2.5,
      options: [],
      correctOptionIds: [],
      correctBoolean: true
    }
  ]
}

async function mountQuizEdit() {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/teacher/courses', name: 'teacher-courses', component: { template: '<div />' } },
      {
        path: '/teacher/courses/:courseId',
        name: 'teacher-course-edit',
        component: { template: '<div />' }
      },
      {
        path: '/teacher/courses/:courseId/chapters/:chapterId/quiz',
        name: 'teacher-quiz-edit',
        component: TeacherQuizEditView
      },
      {
        path: '/teacher/courses/:courseId/submissions',
        name: 'teacher-submissions',
        component: { template: '<div />' }
      },
      { path: '/login', name: 'login', component: { template: '<div />' } }
    ]
  })
  await router.push('/teacher/courses/101/chapters/201/quiz')
  await router.isReady()
  const wrapper = mount(TeacherQuizEditView, { global: { plugins: [router] } })
  await flushPromises()
  return { wrapper, router }
}

describe('TeacherQuizEditView', () => {
  beforeEach(() => {
    clearSession()
    authState.token = 'teacher-token'
    authState.sessionChecked = true
  })

  afterEach(() => {
    vi.unstubAllGlobals()
    clearSession()
  })

  it('validates blank questions and inverted time locally without sending PUT', async () => {
    const fetchMock = vi.fn(async (url: string, init?: RequestInit) => {
      if (String(url).endsWith('/api/v1/teacher/courses/101') && (init?.method ?? 'GET') === 'GET') {
        return okResponse(makeCourse())
      }
      if (String(url).endsWith('/chapters/201/quiz') && (init?.method ?? 'GET') === 'GET') {
        return okResponse(null)
      }
      return errorResponse(404, 'NOT_FOUND', 'not found')
    })
    vi.stubGlobal('fetch', fetchMock)

    const { wrapper } = await mountQuizEdit()
    expect(wrapper.find('[data-testid="quiz-empty"]').exists()).toBe(true)

    await wrapper.find('[data-testid="add-single-question"]').trigger('click')
    await wrapper.find('[data-testid="add-true-false-question"]').trigger('click')
    await wrapper.find('[data-testid="quiz-open-at"]').setValue('2026-12-24T12:00')
    await wrapper.find('[data-testid="quiz-close-at"]').setValue('2026-12-24T10:00')
    await wrapper.find('[data-testid="save-quiz"]').trigger('click')
    await flushPromises()

    const errors = wrapper.find('[data-testid="quiz-validation-errors"]').text()
    expect(errors).toContain('结束时间必须晚于开始时间')
    expect(errors).toContain('第 1 题：题干不能为空')
    expect(errors).toContain('第 2 题：题干不能为空')
    expect(wrapper.find('[data-testid="quiz-action-error"]').text()).toContain('校验未通过')
    expect(fetchMock.mock.calls.some((call) => call[1]?.method === 'PUT')).toBe(false)
  })

  it('saves a mixed quiz with UTC conversion and reopens consistently', async () => {
    let stored: TeacherQuizView | null = null
    const fetchMock = vi.fn(async (url: string, init?: RequestInit) => {
      const method = init?.method ?? 'GET'
      if (String(url).endsWith('/api/v1/teacher/courses/101') && method === 'GET') {
        return okResponse(makeCourse())
      }
      if (String(url).endsWith('/chapters/201/quiz') && method === 'GET') {
        return okResponse(stored)
      }
      if (String(url).endsWith('/chapters/201/quiz') && method === 'PUT') {
        const body = jsonBody(init) as unknown as TeacherQuizView
        stored = {
          ...body,
          quizId: 301,
          courseId: 101,
          chapterId: 201,
          questions: body.questions.map((question, index) => ({
            ...question,
            questionId: 401 + index
          })) as TeacherQuizView['questions']
        }
        return okResponse(stored)
      }
      return errorResponse(404, 'NOT_FOUND', 'not found')
    })
    vi.stubGlobal('fetch', fetchMock)

    const { wrapper } = await mountQuizEdit()
    await wrapper.find('[data-testid="quiz-open-at"]').setValue('2026-12-24T10:00')
    await wrapper.find('[data-testid="quiz-close-at"]').setValue('2026-12-24T11:00')
    await wrapper.find('[data-testid="add-single-question"]').trigger('click')
    await wrapper.find('[data-testid="add-true-false-question"]').trigger('click')

    await wrapper.find('[data-testid="question-score-0"]').setValue('4.5')
    await wrapper.find('[data-testid="question-stem-0"]').setValue('海温升高时声速如何变化？')
    await wrapper.find('[data-testid="question-explanation-0"]').setValue('温度升高时声速增大。')
    await wrapper.find('[data-testid="option-text-0-0"]').setValue('减小')
    await wrapper.find('[data-testid="option-text-0-1"]').setValue('增大')
    await wrapper.find('[data-testid="option-correct-0-1"]').setValue(true)

    await wrapper.find('[data-testid="question-score-1"]').setValue('2.5')
    await wrapper.find('[data-testid="question-stem-1"]').setValue('海水盐度会影响声速。')
    await wrapper.find('[data-testid="question-explanation-1"]').setValue('盐度变化会改变声速。')

    // Preview must not expose explanation/answers.
    await wrapper.find('[data-testid="toggle-quiz-preview"]').trigger('click')
    const preview = wrapper.find('[data-testid="quiz-preview"]').text()
    expect(preview).toContain('海温升高时声速如何变化？')
    expect(preview).toContain('增大')
    expect(preview).not.toContain('温度升高时声速增大')
    expect(preview).not.toContain('标准答案')

    await wrapper.find('[data-testid="save-quiz"]').trigger('click')
    await flushPromises()

    const putCall = fetchMock.mock.calls.find((call) => call[1]?.method === 'PUT')
    const payload = jsonBody(putCall?.[1]) as {
      openAt: string | null
      closeAt: string | null
      questions: Array<Record<string, unknown>>
    }
    expect(Date.parse(payload.openAt as string)).toBe(new Date('2026-12-24T10:00').getTime())
    expect(Date.parse(payload.closeAt as string)).toBe(new Date('2026-12-24T11:00').getTime())
    expect(payload.questions[0]).toMatchObject({
      type: 'SINGLE',
      stem: '海温升高时声速如何变化？',
      explanation: '温度升高时声速增大。',
      score: 4.5,
      options: [
        { optionId: 'a', text: '减小' },
        { optionId: 'b', text: '增大' }
      ],
      correctOptionIds: ['b']
    })
    expect(payload.questions[1]).toMatchObject({
      type: 'TRUE_FALSE',
      score: 2.5,
      correctBoolean: true
    })
    expect(wrapper.find('[data-testid="quiz-notice"]').text()).toContain('测验配置已保存（2 题）')
    expect(wrapper.find('[data-testid="quiz-save-state"]').text()).toBe('与服务器一致')
    expect(wrapper.find('[data-testid="question-stem-0"]').element).toHaveProperty(
      'value',
      '海温升高时声速如何变化？'
    )

    // Reopen with persisted server data: same times and answers.
    const reopened = await mountQuizEdit()
    expect(
      (reopened.wrapper.find('[data-testid="question-stem-1"]').element as HTMLTextAreaElement).value
    ).toBe('海水盐度会影响声速。')
    expect(
      (
        reopened.wrapper
          .find('[data-testid="option-correct-0-1"]')
          .element as HTMLInputElement
      ).checked
    ).toBe(true)
    expect(
      (reopened.wrapper.find('[data-testid="question-score-0"]').element as HTMLInputElement).value
    ).toBe('4.5')
    expect(reopened.wrapper.find('[data-testid="quiz-save-state"]').text()).toBe('与服务器一致')
  })

  it('renders quiz configuration read-only after first publication', async () => {
    const publishedCourse = makeCourse({
      status: 'PUBLISHED',
      everPublished: true,
      firstPublishedAt: '2026-12-24T07:00:00Z'
    })
    const fetchMock = vi.fn(async (url: string, init?: RequestInit) => {
      const method = init?.method ?? 'GET'
      if (String(url).endsWith('/api/v1/teacher/courses/101') && method === 'GET') {
        return okResponse(publishedCourse)
      }
      if (String(url).endsWith('/chapters/201/quiz') && method === 'GET') {
        return okResponse(savedQuiz)
      }
      return errorResponse(404, 'NOT_FOUND', 'not found')
    })
    vi.stubGlobal('fetch', fetchMock)

    const { wrapper } = await mountQuizEdit()
    expect(wrapper.find('[data-testid="quiz-readonly-banner"]').text()).toContain('冻结')
    expect(wrapper.find('[data-testid="save-quiz"]').attributes('disabled')).toBeDefined()
    expect(wrapper.find('[data-testid="add-single-question"]').attributes('disabled')).toBeDefined()
    expect(wrapper.find('[data-testid="quiz-open-at"]').attributes('disabled')).toBeDefined()
    expect(wrapper.find('[data-testid="question-stem-0"]').attributes('disabled')).toBeDefined()

    await wrapper.find('[data-testid="save-quiz"]').trigger('click')
    await flushPromises()
    expect(fetchMock.mock.calls.some((call) => call[1]?.method === 'PUT')).toBe(false)
  })

  it('shows a server conflict message when the course is no longer an editable draft', async () => {
    const fetchMock = vi.fn(async (url: string, init?: RequestInit) => {
      const method = init?.method ?? 'GET'
      if (String(url).endsWith('/api/v1/teacher/courses/101') && method === 'GET') {
        return okResponse(makeCourse())
      }
      if (String(url).endsWith('/chapters/201/quiz') && method === 'GET') {
        return okResponse(savedQuiz)
      }
      if (String(url).endsWith('/chapters/201/quiz') && method === 'PUT') {
        return errorResponse(409, 'COURSE_STATE_CONFLICT', 'Quiz can only be edited while the course is a never-published draft')
      }
      return errorResponse(404, 'NOT_FOUND', 'not found')
    })
    vi.stubGlobal('fetch', fetchMock)

    const { wrapper } = await mountQuizEdit()
    await wrapper.find('[data-testid="question-stem-0"]').setValue('已修改题干')
    await wrapper.find('[data-testid="save-quiz"]').trigger('click')
    await flushPromises()

    expect(wrapper.find('[data-testid="quiz-action-error"]').text()).toContain('测验配置只读')
    expect(fetchMock.mock.calls.some((call) => call[1]?.method === 'PUT')).toBe(true)
  })
})
