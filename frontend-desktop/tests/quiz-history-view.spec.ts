import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import QuizHistoryView from '../renderer/src/views/QuizHistoryView.vue'
import { desktopState } from '../renderer/src/store'
import {
  emptyPage,
  fail,
  installBridge,
  ok,
  studentProfile,
  submissionResult,
  submissionSummary
} from './student-bridge'

const routes = [
  { path: '/', name: 'home', component: { template: '<div />' } },
  { path: '/login', name: 'login', component: { template: '<div />' } },
  { path: '/courses/:courseId/learn', name: 'learn', component: { template: '<div />' } },
  { path: '/submissions', name: 'submissions', component: QuizHistoryView },
  {
    path: '/submissions/:submissionId',
    name: 'submission-detail',
    component: QuizHistoryView
  }
]

async function mountHistory(path = '/submissions') {
  const router = createRouter({ history: createMemoryHistory(), routes })
  await router.push(path)
  await router.isReady()
  const wrapper = mount(QuizHistoryView, { global: { plugins: [router] } })
  await flushPromises()
  return { wrapper, router }
}

describe('desktop quiz history view', () => {
  beforeEach(() => {
    desktopState.profile = studentProfile
    desktopState.info = null
    sessionStorage.clear()
    localStorage.clear()
    delete window.oceanApi
  })

  it('lists own submissions with attempts and opens the selected snapshot detail', async () => {
    const bridge = installBridge()
    vi.mocked(bridge.student.submissions).mockResolvedValue(
      ok({
        items: [
          submissionSummary(),
          submissionSummary({
            submissionId: 502,
            attemptNumber: 1,
            score: 10,
            maxScore: 10,
            submittedAt: '2026-12-24T09:00:00Z',
            chapterTitle: '第二章'
          })
        ],
        page: 0,
        size: 10,
        totalElements: 2,
        totalPages: 1
      })
    )
    const { wrapper, router } = await mountHistory('/submissions?courseId=1&quizId=301')

    expect(bridge.student.submissions).toHaveBeenCalledWith({
      courseId: 1,
      quizId: 301,
      page: 0,
      size: 10
    })
    expect(wrapper.find('[data-testid="history-filter"]').text()).toContain('课程 #1')
    expect(wrapper.find('[data-testid="history-filter"]').text()).toContain('测验 #301')
    const first = wrapper.find('[data-testid="history-item-501"]')
    expect(first.text()).toContain('第一章')
    expect(first.text()).toContain('第 2 次提交')
    expect(first.text()).toContain('2.5 / 10')
    const second = wrapper.find('[data-testid="history-item-502"]')
    expect(second.text()).toContain('第 1 次提交')
    expect(second.text()).toContain('10 / 10')

    await wrapper.find('[data-testid="view-history-501"]').trigger('click')
    await flushPromises()

    expect(bridge.student.submission).toHaveBeenCalledWith(501)
    expect(router.currentRoute.value.path).toBe('/submissions/501')
    expect(wrapper.find('[data-testid="history-detail"]').exists()).toBe(true)
    expect(wrapper.find('[data-testid="history-detail"]').text()).toContain('答卷 #501')
    expect(wrapper.find('[data-testid="result-selected-answer"]').text()).toContain('a. 减小')
    expect(wrapper.find('[data-testid="result-correct-answer"]').text()).toContain('b. 增大')
    expect(wrapper.find('[data-testid="history-detail"]').text()).toContain('温度升高时声速增大')

    await wrapper.find('[data-testid="back-to-history"]').trigger('click')
    await flushPromises()
    expect(router.currentRoute.value.path).toBe('/submissions')
    expect(wrapper.find('[data-testid="history-detail"]').exists()).toBe(false)
  })

  it('shows empty state, clears filters and paginates', async () => {
    const bridge = installBridge()
    vi.mocked(bridge.student.submissions).mockResolvedValue(ok(emptyPage()))
    const empty = await mountHistory()
    expect(empty.wrapper.find('[data-testid="history-empty"]').exists()).toBe(true)
    expect(empty.wrapper.text()).toContain('暂无练习记录')

    vi.mocked(bridge.student.submissions).mockImplementation(async (params = {}) =>
      ok({
        items: [submissionSummary()],
        page: params.page ?? 0,
        size: 10,
        totalElements: 11,
        totalPages: 2
      })
    )
    const paged = await mountHistory('/submissions?courseId=1')
    expect(paged.wrapper.find('[data-testid="history-next"]').exists()).toBe(true)
    await paged.wrapper.find('[data-testid="history-next"]').trigger('click')
    await flushPromises()
    expect(vi.mocked(bridge.student.submissions).mock.calls.at(-1)?.[0]).toMatchObject({
      courseId: 1,
      page: 1,
      size: 10
    })

    await paged.wrapper.find('[data-testid="clear-history-filters"]').trigger('click')
    await flushPromises()
    expect(paged.router.currentRoute.value.fullPath).toBe('/submissions')
    expect(vi.mocked(bridge.student.submissions).mock.calls.at(-1)?.[0]).toEqual({
      courseId: undefined,
      quizId: undefined,
      page: 0,
      size: 10
    })
  })

  it('shows list and detail errors and handles an initial detail route', async () => {
    const bridge = installBridge()
    vi.mocked(bridge.student.submissions).mockResolvedValueOnce(
      fail(500, 'INTERNAL_ERROR', '服务暂时不可用，请稍后重试')
    )
    vi.mocked(bridge.student.submission).mockResolvedValueOnce(
      ok(submissionResult({ submissionId: 501 }))
    )
    const initial = await mountHistory('/submissions/501')
    expect(bridge.student.submission).toHaveBeenCalledWith(501)
    expect(initial.wrapper.find('[data-testid="history-detail"]').exists()).toBe(true)
    expect(initial.wrapper.find('[data-testid="history-error"]').text()).toContain('服务暂时不可用')

    vi.mocked(bridge.student.submissions).mockResolvedValueOnce(
      ok({ items: [submissionSummary()], page: 0, size: 10, totalElements: 1, totalPages: 1 })
    )
    vi.mocked(bridge.student.submission).mockResolvedValueOnce(
      fail(404, 'NOT_FOUND', 'Submission not found')
    )
    const missing = await mountHistory('/submissions/501')
    expect(missing.wrapper.find('[data-testid="history-detail-error"]').text()).toContain('不可访问')
    expect(missing.wrapper.find('[data-testid="history-detail"]').exists()).toBe(false)
  })
})
