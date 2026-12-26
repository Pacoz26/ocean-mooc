import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import CourseCenterView from '../renderer/src/views/CourseCenterView.vue'
import {
  category,
  courseSummary,
  emptyPage,
  fail,
  installBridge,
  ok
} from './student-bridge'
import type { BridgeResult, PageResult, StudentCourseSummary } from '../renderer/src/api'

const routes = [
  { path: '/', name: 'home', component: { template: '<div />' } },
  { path: '/login', name: 'login', component: { template: '<div />' } },
  { path: '/courses', name: 'courses', component: { template: '<div />' } },
  { path: '/courses/:courseId', name: 'course-detail', component: { template: '<div />' } }
]

async function mountCenter() {
  const router = createRouter({ history: createMemoryHistory(), routes })
  await router.push('/courses')
  await router.isReady()
  const wrapper = mount(CourseCenterView, { global: { plugins: [router] } })
  return { wrapper, router }
}

function page(items: StudentCourseSummary[], overrides: Partial<PageResult<StudentCourseSummary>> = {}) {
  return {
    items,
    page: 0,
    size: 6,
    totalElements: items.length,
    totalPages: 1,
    ...overrides
  }
}

function deferred<T>() {
  return Promise.withResolvers<T>()
}

describe('desktop course center view', () => {
  beforeEach(() => {
    delete window.oceanApi
  })

  it('lists cards, searches, filters by category, changes sort and paginates', async () => {
    const bridge = installBridge()
    const courseA = courseSummary({ id: 1, courseName: '海洋观测', enrolled: false, enrolledCount: 0 })
    const courseB = courseSummary({ id: 2, courseName: '海洋应用', enrolled: true, enrolledCount: 2 })
    vi.mocked(bridge.student.categories).mockResolvedValue(
      ok([category(1, '海洋科学'), category(2, '海洋数据', 1)])
    )
    vi.mocked(bridge.student.courses).mockImplementation(async (params = {}) => {
      if (params.page === 1) {
        return ok(page([courseB], { page: 1, totalPages: 2, totalElements: 3 }))
      }
      if (params.sort === 'latest') {
        return ok(page([courseB, courseA], { totalPages: 2, totalElements: 3 }))
      }
      if (params.keyword === '应用') {
        return ok(page([courseB]))
      }
      if (params.categoryId === 2) {
        return ok(page([courseB]))
      }
      return ok(page([courseA, courseB], { totalPages: 2, totalElements: 3 }))
    })

    const { wrapper } = await mountCenter()
    await flushPromises()

    expect(bridge.student.categories).toHaveBeenCalledTimes(1)
    expect(bridge.student.courses).toHaveBeenCalledWith({
      keyword: undefined,
      categoryId: null,
      sort: 'popular',
      page: 0,
      size: 6
    })
    expect(wrapper.find('[data-testid="course-total"]').text()).toContain('3')
    expect(wrapper.findAll('[data-testid^="course-card-"]')).toHaveLength(2)
    expect(wrapper.find('[data-testid="course-card-2"] [data-testid="enrolled-badge"]').exists()).toBe(true)
    expect(wrapper.find('[data-testid="course-card-2"] [data-testid="enrolled-count"]').text()).toContain('2')
    expect(wrapper.find('[data-testid="course-card-1"] .cover-placeholder').text()).toContain('海洋观测')
    expect(wrapper.find('[data-testid="open-course-1"]').attributes('href')).toContain('/courses/1')
    expect(wrapper.find('[data-testid="open-course-1"]').text()).toBe('查看详情')
    expect(wrapper.find('[data-testid="open-course-2"]').attributes('href')).toContain('/courses/2/learn')
    expect(wrapper.find('[data-testid="open-course-2"]').text()).toBe('继续学习')

    await wrapper.find('[data-testid="course-keyword"]').setValue('  应用  ')
    await wrapper.find('form').trigger('submit')
    await flushPromises()
    expect(bridge.student.courses).toHaveBeenLastCalledWith(
      expect.objectContaining({ keyword: '应用', categoryId: null, page: 0 })
    )
    expect(wrapper.findAll('[data-testid^="course-card-"]')).toHaveLength(1)

    await wrapper.find('[data-testid="category-2"]').trigger('click')
    await flushPromises()
    expect(bridge.student.courses).toHaveBeenLastCalledWith(
      expect.objectContaining({ categoryId: 2, page: 0, keyword: '应用' })
    )

    await wrapper.find('[data-testid="course-sort"]').setValue('latest')
    await wrapper.find('[data-testid="course-sort"]').trigger('change')
    await flushPromises()
    expect(bridge.student.courses).toHaveBeenLastCalledWith(
      expect.objectContaining({ sort: 'latest', page: 0 })
    )

    await wrapper.find('[data-testid="next-page"]').trigger('click')
    await flushPromises()
    expect(bridge.student.courses).toHaveBeenLastCalledWith(
      expect.objectContaining({ sort: 'latest', page: 1 })
    )
    expect(wrapper.find('[data-testid="page-indicator"]').text()).toContain('2 / 2')
  })

  it('ignores a stale slow response after a newer search wins', async () => {
    const bridge = installBridge()
    vi.mocked(bridge.student.categories).mockResolvedValue(ok([category(1, '分类一'), category(2, '分类二')]))
    const initial = page([courseSummary({ id: 1, courseName: '初始课程' })])
    const stale = page([courseSummary({ id: 1, courseName: '过期慢响应' })])
    const latest = page([courseSummary({ id: 2, courseName: '最新快响应' })])
    const slow = deferred<BridgeResult<PageResult<StudentCourseSummary>>>()
    let call = 0
    vi.mocked(bridge.student.courses).mockImplementation(async () => {
      call += 1
      if (call === 1) {
        return ok(initial)
      }
      if (call === 2) {
        return slow.promise
      }
      return ok(latest)
    })

    const { wrapper } = await mountCenter()
    await flushPromises()
    expect(wrapper.text()).toContain('初始课程')

    await wrapper.find('[data-testid="course-keyword"]').setValue('slow')
    await wrapper.find('form').trigger('submit')
    await wrapper.find('[data-testid="category-2"]').trigger('click')
    await flushPromises()
    expect(wrapper.text()).toContain('最新快响应')

    slow.resolve(ok(stale))
    await flushPromises()
    expect(wrapper.text()).toContain('最新快响应')
    expect(wrapper.text()).not.toContain('过期慢响应')
  })

  it('shows empty and error states with retry', async () => {
    const bridge = installBridge()
    vi.mocked(bridge.student.categories).mockResolvedValue(ok([]))
    vi.mocked(bridge.student.courses)
      .mockResolvedValueOnce(fail(500, 'INTERNAL_ERROR', '服务暂时不可用'))
      .mockResolvedValueOnce(ok(emptyPage<StudentCourseSummary>()))

    const { wrapper } = await mountCenter()
    await flushPromises()
    expect(wrapper.find('[data-testid="course-list-error"]').text()).toContain('服务暂时不可用')

    await wrapper.find('[data-testid="retry-courses"]').trigger('click')
    await flushPromises()
    expect(wrapper.find('[data-testid="course-empty"]').exists()).toBe(true)
  })
})
