import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import AdminReviewsView from '../src/views/AdminReviewsView.vue'
import type { AdminCourseSummary } from '../src/api/course'
import { authState, clearSession } from '../src/stores/auth'
import { okResponse } from './test-helpers'

function summary(overrides: Partial<AdminCourseSummary> = {}): AdminCourseSummary {
  return {
    courseId: 501,
    courseName: '海洋大数据导论',
    teacherName: '教师甲',
    categoryName: '海洋科学',
    status: 'PENDING_REVIEW',
    version: 3,
    submittedAt: '2026-12-24T07:00:00Z',
    reviewId: 7001,
    ...overrides
  }
}

async function mountView(initialPath = '/admin/courses', attach = false) {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      {
        path: '/admin/courses',
        name: 'admin-courses',
        component: AdminReviewsView,
        children: [
          {
            path: ':courseId',
            name: 'admin-course-review',
            component: { template: '<div data-testid="review-detail-stub" />' }
          }
        ]
      },
      { path: '/login', name: 'login', component: { template: '<div />' } }
    ]
  })
  await router.push(initialPath)
  await router.isReady()
  const wrapper = mount(
    { template: '<router-view />' },
    {
      global: { plugins: [router] },
      attachTo: attach ? document.body : undefined
    }
  )
  await flushPromises()
  return { wrapper, router }
}

describe('AdminReviewsView', () => {
  beforeEach(() => {
    clearSession()
    authState.token = 'admin-token'
    authState.sessionChecked = true
  })

  afterEach(() => {
    vi.unstubAllGlobals()
    clearSession()
  })

  it('loads the pending queue and switches status filters with server queries', async () => {
    const fetchMock = vi.fn(async (url: string) => {
      const parsed = new URL(String(url))
      const status = parsed.searchParams.get('status')
      const items =
        status === 'PUBLISHED'
          ? [summary({ courseId: 502, courseName: '已发布课程', status: 'PUBLISHED' })]
          : status === null
            ? [summary({ courseId: 503, courseName: '全部课程', status: 'DRAFT' })]
            : [summary()]
      return okResponse({ items, page: 0, size: 20, totalElements: items.length, totalPages: 1 })
    })
    vi.stubGlobal('fetch', fetchMock)

    const { wrapper } = await mountView()
    expect(wrapper.find('[data-testid="admin-course-list"]').text()).toContain('海洋大数据导论')
    expect(fetchMock.mock.calls[0][0]).toContain('status=PENDING_REVIEW')

    await wrapper.find('[data-testid="filter-PUBLISHED"]').trigger('click')
    await flushPromises()
    expect(wrapper.text()).toContain('已发布课程')
    expect(String(fetchMock.mock.calls.at(-1)?.[0])).toContain('status=PUBLISHED')

    await wrapper.find('[data-testid="filter-ALL"]').trigger('click')
    await flushPromises()
    expect(wrapper.text()).toContain('全部课程')
    expect(String(fetchMock.mock.calls.at(-1)?.[0])).not.toContain('status=')
  })

  it('shows an empty state when no course matches the filter', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn(async () => okResponse({ items: [], page: 0, size: 20, totalElements: 0, totalPages: 0 }))
    )
    const { wrapper } = await mountView()
    expect(wrapper.find('[data-testid="admin-courses-empty"]').exists()).toBe(true)
  })

  it('restores page and size from the URL and persists them across refresh and history', async () => {
    const allItems = Array.from({ length: 41 }, (_, index) =>
      summary({
        courseId: 501 + index,
        courseName: `课程 ${index + 1}`,
        status: 'PENDING_REVIEW'
      })
    )
    const fetchMock = vi.fn(async (url: string) => {
      const parsed = new URL(String(url))
      const page = Number(parsed.searchParams.get('page') ?? 0)
      const size = Number(parsed.searchParams.get('size') ?? 20)
      const start = page * size
      return okResponse({
        items: allItems.slice(start, start + size),
        page,
        size,
        totalElements: allItems.length,
        totalPages: Math.ceil(allItems.length / size)
      })
    })
    vi.stubGlobal('fetch', fetchMock)
    const { wrapper, router } = await mountView('/admin/courses?status=ALL&page=2&size=10')

    expect(fetchMock.mock.calls[0][0]).toContain('page=2&size=10')
    expect(String(fetchMock.mock.calls[0][0])).not.toContain('status=')
    expect(wrapper.text()).toContain('课程 21')
    expect(wrapper.text()).toContain('第 21-30 条，共 41 条')
    expect(router.currentRoute.value.query).toMatchObject({ status: 'ALL', page: '2', size: '10' })

    await wrapper.find('[data-testid="refresh-admin-courses"]').trigger('click')
    await flushPromises()
    expect(fetchMock.mock.calls.at(-1)?.[0]).toContain('page=2&size=10')

    const nextButton = wrapper
      .findAll('.pagination button')
      .find((button) => button.text() === '下一页')
    expect(nextButton).toBeDefined()
    await nextButton!.trigger('click')
    await flushPromises()
    expect(router.currentRoute.value.query.page).toBe('3')
    expect(fetchMock.mock.calls.at(-1)?.[0]).toContain('page=3&size=10')
    expect(wrapper.text()).toContain('课程 31')

    router.back()
    await flushPromises()
    await flushPromises()
    expect(router.currentRoute.value.query.page).toBe('2')
    expect(fetchMock.mock.calls.at(-1)?.[0]).toContain('page=2&size=10')
    expect(wrapper.text()).toContain('课程 21')
  })

  it('falls back to the last valid page when trailing records disappear', async () => {
    let totalElements = 41
    const requestedPages: number[] = []
    const allItems = Array.from({ length: 41 }, (_, index) =>
      summary({
        courseId: 601 + index,
        courseName: `分页课程 ${index + 1}`,
        status: 'PENDING_REVIEW'
      })
    )
    const fetchMock = vi.fn(async (url: string) => {
      const parsed = new URL(String(url))
      const page = Number(parsed.searchParams.get('page') ?? 0)
      const size = Number(parsed.searchParams.get('size') ?? 20)
      requestedPages.push(page)
      const start = page * size
      return okResponse({
        items: allItems.slice(start, Math.min(start + size, totalElements)),
        page,
        size,
        totalElements,
        totalPages: Math.ceil(totalElements / size)
      })
    })
    vi.stubGlobal('fetch', fetchMock)
    const { wrapper, router } = await mountView('/admin/courses?status=ALL&page=4&size=10')

    expect(wrapper.text()).toContain('分页课程 41')
    expect(wrapper.text()).toContain('5 / 5')
    totalElements = 40
    await wrapper.find('[data-testid="refresh-admin-courses"]').trigger('click')
    await flushPromises()
    await flushPromises()

    expect(router.currentRoute.value.query).toMatchObject({ page: '3', size: '10', status: 'ALL' })
    expect(wrapper.text()).toContain('分页课程 31')
    expect(wrapper.text()).toContain('第 31-40 条，共 40 条')
    expect(wrapper.text()).toContain('4 / 4')
    expect(requestedPages).toEqual([4, 4, 3])
  })

  it('normalizes illegal page, size and status parameters and keeps filter deep links', async () => {
    const fetchMock = vi.fn(async (url: string) => {
      const parsed = new URL(String(url))
      const page = Number(parsed.searchParams.get('page') ?? 0)
      const size = Number(parsed.searchParams.get('size') ?? 20)
      const status = parsed.searchParams.get('status') ?? 'PENDING_REVIEW'
      return okResponse({
        items: [summary({ status: status as AdminCourseSummary['status'] })],
        page,
        size,
        totalElements: 1,
        totalPages: 1
      })
    })
    vi.stubGlobal('fetch', fetchMock)
    const { wrapper, router } = await mountView('/admin/courses?status=BAD&page=-3&size=999')

    expect(router.currentRoute.value.query).toMatchObject({
      status: 'PENDING_REVIEW',
      page: '0',
      size: '20'
    })
    expect(fetchMock.mock.calls[0][0]).toContain('page=0&size=20&status=PENDING_REVIEW')

    await wrapper.find('[data-testid="filter-PUBLISHED"]').trigger('click')
    await flushPromises()
    expect(router.currentRoute.value.query).toMatchObject({
      status: 'PUBLISHED',
      page: '0',
      size: '20'
    })
    expect(fetchMock.mock.calls.at(-1)?.[0]).toContain('status=PUBLISHED')
  })

  it('normalizes page values beyond the server int range and duplicate or malformed pages', async () => {
    const cases = [
      'page=2147483648',
      'page=2147483647',
      'page=214748365',
      'page=999999999999999',
      'page=9007199254740992',
      'page=-3',
      'page=abc',
      'page=',
      'page=1&page=2'
    ]
    for (const query of cases) {
      const fetchMock = vi.fn(async (url: string) => {
        const parsed = new URL(String(url))
        return okResponse({
          items: [summary({ status: 'PUBLISHED' })],
          page: Number(parsed.searchParams.get('page') ?? 0),
          size: Number(parsed.searchParams.get('size') ?? 20),
          totalElements: 1,
          totalPages: 1
        })
      })
      vi.stubGlobal('fetch', fetchMock)
      const { wrapper, router } = await mountView(`/admin/courses?status=ALL&${query}&size=10`)

      expect(router.currentRoute.value.query).toMatchObject({
        status: 'ALL',
        page: '0',
        size: '10'
      })
      expect(fetchMock).toHaveBeenCalledTimes(1)
      expect(String(fetchMock.mock.calls[0]?.[0])).toContain('page=0&size=10')
      expect(wrapper.text()).toContain('海洋大数据导论')
      wrapper.unmount()
    }
  })

  it('accepts the int page upper bound and falls back when it exceeds the last page', async () => {
    const requestedPages: number[] = []
    const fetchMock = vi.fn(async (url: string) => {
      const parsed = new URL(String(url))
      const page = Number(parsed.searchParams.get('page') ?? 0)
      requestedPages.push(page)
      return okResponse({
        items: page === 1 ? [summary({ courseName: '末页课程' })] : [],
        page,
        size: 10,
        totalElements: 11,
        totalPages: 2
      })
    })
    vi.stubGlobal('fetch', fetchMock)
    const { wrapper, router } = await mountView('/admin/courses?status=ALL&page=214748364&size=10')
    await flushPromises()
    await flushPromises()

    expect(requestedPages).toEqual([214748364, 1])
    expect(router.currentRoute.value.query).toMatchObject({
      status: 'ALL',
      page: '1',
      size: '10'
    })
    expect(wrapper.text()).toContain('末页课程')
  })

  it('uses a keyboard-readable pressed button group for filters', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn(async () => {
        return okResponse({ items: [summary()], page: 0, size: 20, totalElements: 1, totalPages: 1 })
      })
    )
    const { wrapper } = await mountView()
    const group = wrapper.find('[role="group"][aria-label="课程状态筛选"]')
    expect(group.exists()).toBe(true)
    expect(wrapper.find('[role="tab"]').exists()).toBe(false)
    expect(wrapper.find('[data-testid="filter-PENDING_REVIEW"]').attributes('aria-pressed')).toBe(
      'true'
    )
    expect(wrapper.find('[data-testid="filter-PUBLISHED"]').attributes('aria-pressed')).toBe(
      'false'
    )

    await wrapper.find('[data-testid="filter-PUBLISHED"]').trigger('click')
    await flushPromises()
    expect(wrapper.find('[data-testid="filter-PENDING_REVIEW"]').attributes('aria-pressed')).toBe(
      'false'
    )
    expect(wrapper.find('[data-testid="filter-PUBLISHED"]').attributes('aria-pressed')).toBe('true')
  })

  it('returns focus to the selected queue row after returning from detail', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn(async () => {
        return okResponse({ items: [summary()], page: 0, size: 20, totalElements: 1, totalPages: 1 })
      })
    )
    const { wrapper, router } = await mountView('/admin/courses?status=PENDING_REVIEW&page=0&size=20', true)
    await router.push('/admin/courses/501?status=PENDING_REVIEW&page=0&size=20')
    await flushPromises()
    await router.push('/admin/courses?status=PENDING_REVIEW&page=0&size=20')
    await flushPromises()
    expect(document.activeElement).toBe(
      wrapper.find('[data-testid="open-course-501"]').element as HTMLElement
    )
    wrapper.unmount()
  })
})
