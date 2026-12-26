import { flushPromises, mount, type VueWrapper } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import QuizView from '../renderer/src/views/QuizView.vue'
import { desktopState } from '../renderer/src/store'
import {
  fail,
  installBridge,
  ok,
  quizView,
  studentProfile,
  submissionResult
} from './student-bridge'

const routes = [
  { path: '/', name: 'home', component: { template: '<div />' } },
  { path: '/login', name: 'login', component: { template: '<div />' } },
  { path: '/courses/:courseId/learn', name: 'learn', component: { template: '<div />' } },
  {
    path: '/courses/:courseId/quiz/:quizId',
    name: 'quiz',
    component: QuizView
  },
  { path: '/submissions', name: 'submissions', component: { template: '<div />' } }
]

async function mountQuiz(quizId = 301) {
  const router = createRouter({ history: createMemoryHistory(), routes })
  await router.push(`/courses/1/quiz/${quizId}`)
  await router.isReady()
  const wrapper = mount(QuizView, { global: { plugins: [router] } })
  await flushPromises()
  return { wrapper, router }
}

async function selectAll(wrapper: VueWrapper) {
  await wrapper.find('[data-testid="quiz-option-0-1"]').setValue(true)
  await wrapper.find('[data-testid="quiz-next"]').trigger('click')
  await wrapper.find('[data-testid="quiz-tf-true-1"]').setValue(true)
  await wrapper.find('[data-testid="quiz-next"]').trigger('click')
  await wrapper.find('[data-testid="quiz-option-2-0"]').setValue(true)
}

describe('desktop quiz view', () => {
  beforeEach(() => {
    desktopState.profile = studentProfile
    desktopState.info = null
    sessionStorage.clear()
    localStorage.clear()
    delete window.oceanApi
  })

  it('renders questions without answers/explanation and tracks answered count', async () => {
    const bridge = installBridge()
    const { wrapper } = await mountQuiz()
    await flushPromises()

    expect(bridge.student.quiz).toHaveBeenCalledWith(301)
    const body = wrapper.text()
    expect(body).toContain('海温升高时声速如何变化？')
    expect(body).toContain('第 1 题 / 共 3 题')
    expect(body).not.toContain('海水盐度会影响声速。')
    expect(body).not.toContain('采集数据前应先做什么？')
    expect(body).not.toContain('温度升高时声速增大')
    expect(body).not.toContain('盐度变化会改变声速')
    expect(wrapper.find('[data-testid="quiz-result"]').exists()).toBe(false)
    expect(wrapper.find('[data-testid="answered-count"]').text()).toBe('已作答 0 / 3 题')
    expect(wrapper.find('[data-testid="quiz-question-0"]').exists()).toBe(true)
    expect(wrapper.find('[data-testid="quiz-question-1"]').exists()).toBe(false)
    expect(wrapper.find('[data-testid="quiz-prev"]').attributes('disabled')).toBeDefined()

    await wrapper.find('[data-testid="quiz-option-0-1"]').setValue(true)
    expect(wrapper.find('[data-testid="answered-count"]').text()).toBe('已作答 1 / 3 题')
    expect(
      wrapper.find('[data-testid="sheet-question-0"]').classes().includes('answered')
    ).toBe(true)
    expect(
      wrapper.find('[data-testid="sheet-question-0"]').classes().includes('current')
    ).toBe(true)

    await wrapper.find('[data-testid="quiz-next"]').trigger('click')
    expect(wrapper.find('[data-testid="quiz-question-0"]').exists()).toBe(false)
    expect(wrapper.find('[data-testid="quiz-question-1"]').exists()).toBe(true)
    expect(wrapper.text()).toContain('海水盐度会影响声速。')
    expect(wrapper.text()).not.toContain('海温升高时声速如何变化？')
    await wrapper.find('[data-testid="quiz-tf-true-1"]').setValue(true)
    expect(wrapper.find('[data-testid="answered-count"]').text()).toBe('已作答 2 / 3 题')
    expect(
      wrapper.find('[data-testid="sheet-question-2"]').classes().includes('answered')
    ).toBe(false)

    await wrapper.find('[data-testid="sheet-question-0"]').trigger('click')
    expect(wrapper.find('[data-testid="quiz-question-0"]').exists()).toBe(true)
    expect(
      (wrapper.find('[data-testid="quiz-option-0-1"]').element as HTMLInputElement).checked
    ).toBe(true)
    await wrapper.find('[data-testid="quiz-next"]').trigger('click')
    await wrapper.find('[data-testid="quiz-next"]').trigger('click')
    expect(wrapper.find('[data-testid="quiz-next"]').attributes('disabled')).toBeDefined()
    expect(bridge.student.submitQuiz).not.toHaveBeenCalled()
  })

  it('confirms missing answers and submits only answered questions', async () => {
    const bridge = installBridge()
    vi.mocked(bridge.student.submitQuiz).mockResolvedValue(
      ok(submissionResult({ score: 10, maxScore: 10, attemptNumber: 1 }))
    )
    const { wrapper } = await mountQuiz()

    await wrapper.find('[data-testid="quiz-option-0-1"]').setValue(true)
    await wrapper.find('[data-testid="submit-quiz"]').trigger('click')
    expect(wrapper.find('[data-testid="quiz-missing-confirm"]').exists()).toBe(true)
    expect(wrapper.find('[data-testid="quiz-missing-confirm"]').text()).toContain('第 2、3 题')
    expect(bridge.student.submitQuiz).not.toHaveBeenCalled()

    await wrapper.find('[data-testid="cancel-missing-submit"]').trigger('click')
    expect(wrapper.find('[data-testid="quiz-missing-confirm"]').exists()).toBe(false)

    await wrapper.find('[data-testid="quiz-next"]').trigger('click')
    await wrapper.find('[data-testid="quiz-tf-true-1"]').setValue(true)
    await wrapper.find('[data-testid="submit-quiz"]').trigger('click')
    expect(wrapper.find('[data-testid="quiz-missing-confirm"]').text()).toContain('第 3 题')
    await wrapper.find('[data-testid="confirm-submit-quiz"]').trigger('click')
    await flushPromises()

    expect(bridge.student.submitQuiz).toHaveBeenCalledTimes(1)
    const [quizId, payload] = vi.mocked(bridge.student.submitQuiz).mock.calls[0]
    expect(quizId).toBe(301)
    expect(payload.requestId.length).toBeGreaterThan(0)
    expect(payload.answers).toEqual([
      { questionId: 401, selectedOptionId: 'b' },
      { questionId: 402, booleanAnswer: true }
    ])
    expect(wrapper.find('[data-testid="quiz-result"]').exists()).toBe(true)
    expect(wrapper.find('[data-testid="result-score"]').text().replace(/\s+/g, ' ')).toBe('10 / 10')
    expect(wrapper.find('[data-testid="result-attempt"]').text()).toBe('第 1 次提交')
    expect(wrapper.text()).toContain('温度升高时声速增大')
    expect(wrapper.find('[data-testid="quiz-question-0"]').exists()).toBe(false)
    expect(sessionStorage.length).toBe(0)
  })

  it('looks up unknown submission by requestId and reuses the same requestId on retry', async () => {
    const bridge = installBridge()
    vi.mocked(bridge.student.submitQuiz).mockResolvedValueOnce(
      fail(0, 'TIMEOUT', '请求超时，请重试')
    )
    vi.mocked(bridge.student.submissionByRequest).mockResolvedValueOnce(
      fail(404, 'NOT_FOUND', 'Submission not found')
    )
    const { wrapper } = await mountQuiz()
    await selectAll(wrapper)

    await wrapper.find('[data-testid="submit-quiz"]').trigger('click')
    await flushPromises()

    expect(wrapper.find('[data-testid="quiz-submit-error"]').text()).toContain('尚未确认')
    expect(wrapper.find('[data-testid="quiz-submit-error"]').text()).toContain('复用同一请求标识')
    const firstRequestId = vi.mocked(bridge.student.submitQuiz).mock.calls[0][1].requestId
    expect(bridge.student.submissionByRequest).toHaveBeenCalledWith(firstRequestId)
    expect(wrapper.find('[data-testid="quiz-result"]').exists()).toBe(false)

    vi.mocked(bridge.student.submitQuiz).mockResolvedValueOnce(
      ok(submissionResult({ score: 10, maxScore: 10, attemptNumber: 1 }))
    )
    await wrapper.find('[data-testid="submit-quiz"]').trigger('click')
    await flushPromises()

    expect(bridge.student.submitQuiz).toHaveBeenCalledTimes(2)
    expect(vi.mocked(bridge.student.submitQuiz).mock.calls[1][1].requestId).toBe(firstRequestId)
    expect(wrapper.find('[data-testid="quiz-result"]').exists()).toBe(true)
    expect(sessionStorage.length).toBe(0)
  })

  it('recovers an unconfirmed submission directly via by-request after timeout', async () => {
    const bridge = installBridge()
    vi.mocked(bridge.student.submitQuiz).mockResolvedValue(
      fail(0, 'NETWORK_ERROR', '无法连接服务器，请检查网络后重试')
    )
    vi.mocked(bridge.student.submissionByRequest).mockResolvedValue(
      ok(submissionResult({ score: 10, maxScore: 10, attemptNumber: 1 }))
    )
    const { wrapper } = await mountQuiz()
    await selectAll(wrapper)

    await wrapper.find('[data-testid="submit-quiz"]').trigger('click')
    await flushPromises()

    expect(bridge.student.submitQuiz).toHaveBeenCalledTimes(1)
    expect(bridge.student.submissionByRequest).toHaveBeenCalledWith(
      vi.mocked(bridge.student.submitQuiz).mock.calls[0][1].requestId
    )
    expect(wrapper.find('[data-testid="quiz-result"]').exists()).toBe(true)
    expect(wrapper.find('[data-testid="quiz-notice"]').text()).toContain('查回原结果')
    expect(wrapper.find('[data-testid="quiz-submit-error"]').exists()).toBe(false)
  })

  it('resets the requestId after REQUEST_CONFLICT and shows closed-state submit errors', async () => {
    const bridge = installBridge()
    vi.mocked(bridge.student.submitQuiz).mockResolvedValueOnce(
      fail(409, 'REQUEST_CONFLICT', 'requestId already used with a different payload')
    )
    const { wrapper } = await mountQuiz()
    await selectAll(wrapper)
    await wrapper.find('[data-testid="submit-quiz"]').trigger('click')
    await flushPromises()
    expect(wrapper.find('[data-testid="quiz-submit-error"]').text()).toContain('重置请求标识')
    const firstRequestId = vi.mocked(bridge.student.submitQuiz).mock.calls[0][1].requestId

    vi.mocked(bridge.student.submitQuiz).mockResolvedValueOnce(
      fail(409, 'QUIZ_STATE_CONFLICT', 'Course is not available')
    )
    await wrapper.find('[data-testid="submit-quiz"]').trigger('click')
    await flushPromises()
    const secondRequestId = vi.mocked(bridge.student.submitQuiz).mock.calls[1][1].requestId
    expect(secondRequestId).not.toBe(firstRequestId)
    expect(wrapper.find('[data-testid="quiz-submit-error"]').text()).toContain('截止时间')
    expect(wrapper.find('[data-testid="quiz-question-2"]').exists()).toBe(true)
    expect(wrapper.find('[data-testid="quiz-question-0"]').exists()).toBe(false)
  })

  it('shows closed and enrollment errors on load, and an expiry hint on boundary', async () => {
    const bridge = installBridge()
    vi.mocked(bridge.student.quiz).mockResolvedValueOnce(
      fail(409, 'QUIZ_STATE_CONFLICT', 'Course is not available')
    )
    const closed = await mountQuiz()
    expect(closed.wrapper.find('[data-testid="quiz-error-text"]').text()).toContain('截止时间')
    expect(closed.wrapper.find('[data-testid="closed-history-link"]').exists()).toBe(true)

    vi.mocked(bridge.student.quiz).mockResolvedValueOnce(
      fail(403, 'ENROLLMENT_REQUIRED', 'Enrollment required to access course resources')
    )
    const forbidden = await mountQuiz()
    expect(forbidden.wrapper.find('[data-testid="quiz-error-text"]').text()).toContain('请先加入课程')

    vi.mocked(bridge.student.quiz).mockResolvedValueOnce(
      ok(quizView({ serverTime: '2026-12-24T11:00:00Z', closeAt: '2026-12-24T11:00:00Z' }))
    )
    const expired = await mountQuiz()
    expect(expired.wrapper.find('[data-testid="quiz-expired-hint"]').exists()).toBe(true)
  })

  it('restores an unconfirmed pending requestId and answers on reload', async () => {
    const bridge = installBridge()
    sessionStorage.setItem(
      'ocean-mooc:quiz-pending:1:301',
      JSON.stringify({
        requestId: 'req-pending-1',
        answers: [{ questionId: 401, selectedOptionId: 'b' }]
      })
    )
    vi.mocked(bridge.student.submissionByRequest).mockResolvedValueOnce(
      fail(404, 'NOT_FOUND', 'Submission not found')
    )
    const { wrapper } = await mountQuiz()
    await flushPromises()

    expect(bridge.student.submissionByRequest).toHaveBeenCalledWith('req-pending-1')
    expect(wrapper.find('[data-testid="quiz-notice"]').text()).toContain('恢复原请求标识')
    expect(wrapper.find('[data-testid="answered-count"]').text()).toBe('已作答 1 / 3 题')
    expect(
      (wrapper.find('[data-testid="quiz-option-0-1"]').element as HTMLInputElement).checked
    ).toBe(true)

    await wrapper.find('[data-testid="submit-quiz"]').trigger('click')
    expect(wrapper.find('[data-testid="quiz-missing-confirm"]').exists()).toBe(true)
    await wrapper.find('[data-testid="confirm-submit-quiz"]').trigger('click')
    await flushPromises()
    expect(vi.mocked(bridge.student.submitQuiz).mock.calls[0][1].requestId).toBe('req-pending-1')
    expect(vi.mocked(bridge.student.submitQuiz).mock.calls[0][1].answers).toEqual([
      { questionId: 401, selectedOptionId: 'b' }
    ])
  })

  it('shows an explicit empty state and blocks submission when a quiz has zero questions', async () => {
    const bridge = installBridge()
    vi.mocked(bridge.student.quiz).mockResolvedValue(ok(quizView({ questions: [] })))
    const { wrapper } = await mountQuiz()

    expect(wrapper.find('[data-testid="quiz-empty"]').text()).toContain('暂无题目')
    expect(wrapper.find('[data-testid="quiz-question-0"]').exists()).toBe(false)
    expect(wrapper.find('[data-testid="submit-quiz"]').exists()).toBe(false)
    expect(wrapper.find('[data-testid="answer-sheet"]').exists()).toBe(false)
    expect(bridge.student.submitQuiz).not.toHaveBeenCalled()
  })

  it('resolves a pending submission found by requestId on reload without reopening old answers', async () => {
    const bridge = installBridge()
    sessionStorage.setItem(
      'ocean-mooc:quiz-pending:1:301',
      JSON.stringify({
        requestId: 'req-pending-2',
        answers: [{ questionId: 401, selectedOptionId: 'b' }]
      })
    )
    vi.mocked(bridge.student.submissionByRequest).mockResolvedValueOnce(
      ok(submissionResult({ requestId: 'req-pending-2', score: 10, maxScore: 10 }))
    )
    const { wrapper } = await mountQuiz()
    await flushPromises()

    expect(wrapper.find('[data-testid="quiz-result"]').exists()).toBe(true)
    expect(wrapper.find('[data-testid="quiz-notice"]').text()).toContain('查回')
    expect(sessionStorage.length).toBe(0)
  })
})
