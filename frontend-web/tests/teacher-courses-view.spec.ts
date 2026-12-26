import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import TeacherCoursesView from '../src/views/TeacherCoursesView.vue'
import { authState, clearSession } from '../src/stores/auth'
import { errorResponse, jsonBody, okResponse } from './test-helpers'

const courseSummary = {
  id: 101,
  courseName: '海洋大数据导论',
  coverUrl: 'https://cdn.example.com/cover.png',
  categoryId: 2,
  status: 'DRAFT' as const,
  version: 3,
  everPublished: false,
  updatedAt: '2026-12-24T06:00:00Z'
}

async function mountView(select?: string) {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/teacher/courses', name: 'teacher-courses', component: TeacherCoursesView },
      {
        path: '/teacher/courses/:courseId',
        name: 'teacher-course-edit',
        component: { template: '<div data-testid="edit-route" />' }
      },
      {
        path: '/teacher/courses/:courseId/statistics',
        name: 'teacher-statistics',
        component: { template: '<div data-testid="statistics-route" />' }
      }
    ]
  })
  await router.push(select ? `/teacher/courses?select=${select}` : '/teacher/courses')
  await router.isReady()
  const wrapper = mount(TeacherCoursesView, { global: { plugins: [router] } })
  await flushPromises()
  return { wrapper, router }
}

describe('TeacherCoursesView', () => {
  beforeEach(() => {
    clearSession()
    authState.token = 'teacher-token'
    authState.sessionChecked = true
  })

  afterEach(() => {
    vi.unstubAllGlobals()
    clearSession()
  })

  it('lists own courses with enabled categories and navigates to the created draft', async () => {
    let created = false
    const fetchMock = vi.fn(async (url: string, init?: RequestInit) => {
      const method = init?.method ?? 'GET'
      if (String(url).includes('/api/v1/teacher/categories')) {
        return okResponse({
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
        })
      }
      if (String(url).includes('/api/v1/teacher/courses') && method === 'GET') {
        const items = created ? [...[], { ...courseSummary, id: 102, courseName: '新建课程' }] : [courseSummary]
        return okResponse({ items, page: 0, size: 20, totalElements: items.length, totalPages: 1 })
      }
      if (String(url).endsWith('/api/v1/teacher/courses') && method === 'POST') {
        created = true
        const body = jsonBody(init)
        return okResponse({ ...courseSummary, id: 102, courseName: body.courseName, version: 0 })
      }
      return errorResponse(404, 'NOT_FOUND', 'not found')
    })
    vi.stubGlobal('fetch', fetchMock)

    const { wrapper, router } = await mountView()
    expect(wrapper.text()).toContain('海洋大数据导论')
    expect(wrapper.text()).toContain('海洋数据')
    expect(wrapper.text()).toContain('草稿')

    await wrapper.find('[data-testid="new-course-name"]').setValue('新建课程')
    await wrapper.find('[data-testid="new-course-cover"]').setValue('javascript:alert(1)')
    await wrapper.find('form.create-card').trigger('submit')
    await flushPromises()
    expect(wrapper.text()).toContain('http/https')
    expect(fetchMock.mock.calls.some((call) => call[1]?.method === 'POST')).toBe(false)

    await wrapper.find('[data-testid="new-course-cover"]').setValue('https://cdn.example.com/new.png')
    await wrapper.find('[data-testid="new-course-description"]').setValue('新课程简介')
    await wrapper.find('[data-testid="new-course-category"]').setValue('2')
    await wrapper.find('form.create-card').trigger('submit')
    await flushPromises()

    const postCall = fetchMock.mock.calls.find((call) => call[1]?.method === 'POST')
    expect(jsonBody(postCall?.[1])).toEqual({
      courseName: '新建课程',
      coverUrl: 'https://cdn.example.com/new.png',
      description: '新课程简介',
      categoryId: 2
    })
    expect(router.currentRoute.value.path).toBe('/teacher/courses/102')
  })

  it.each([
    ['chapters', '/teacher/courses/101', '#chapters'],
    ['quiz', '/teacher/courses/101', '#quiz-config'],
    ['roster', '/teacher/courses/101/statistics', '#roster'],
    ['statistics', '/teacher/courses/101/statistics', ''],
    [undefined, '/teacher/courses/101', '']
  ])('routes selection for intent %s to the requested target', async (select, expectedPath, expectedHash) => {
    const fetchMock = vi.fn(async (url: string) => {
      if (String(url).includes('/api/v1/teacher/categories')) {
        return okResponse({ items: [], page: 0, size: 100, totalElements: 0, totalPages: 0 })
      }
      return okResponse({ items: [courseSummary], page: 0, size: 20, totalElements: 1, totalPages: 1 })
    })
    vi.stubGlobal('fetch', fetchMock)
    const { wrapper, router } = await mountView(select)
    if (select) {
      expect(wrapper.find('[data-testid="course-intent-hint"]').text()).toContain('请选择一门课程')
    }
    await wrapper.find('[data-testid="open-course-101"]').trigger('click')
    await flushPromises()
    expect(router.currentRoute.value.path).toBe(expectedPath)
    expect(router.currentRoute.value.hash).toBe(expectedHash)
  })

  it('does not guess a course when the teacher owns none for an intent', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn(async (url: string) => {
        if (String(url).includes('/api/v1/teacher/categories')) {
          return okResponse({ items: [], page: 0, size: 100, totalElements: 0, totalPages: 0 })
        }
        return okResponse({ items: [], page: 0, size: 20, totalElements: 0, totalPages: 0 })
      })
    )
    const { wrapper, router } = await mountView('statistics')
    expect(wrapper.find('[data-testid="courses-empty"]').exists()).toBe(true)
    expect(wrapper.find('[data-testid="course-intent-hint"]').text()).toContain('学情统计')
    expect(router.currentRoute.value.fullPath).toBe('/teacher/courses?select=statistics')
  })

  it('shows load error with retry and preserves the create form on server failure', async () => {
    let failList = true
    const fetchMock = vi.fn(async (url: string, init?: RequestInit) => {
      const method = init?.method ?? 'GET'
      if (String(url).includes('/api/v1/teacher/categories')) {
        return okResponse({ items: [], page: 0, size: 100, totalElements: 0, totalPages: 0 })
      }
      if (method === 'GET') {
        if (failList) {
          return errorResponse(500, 'INTERNAL_ERROR', 'Internal server error', {
            'X-Correlation-Id': 'corr-list'
          })
        }
        return okResponse({ items: [], page: 0, size: 20, totalElements: 0, totalPages: 0 })
      }
      if (method === 'POST') {
        return errorResponse(400, 'VALIDATION_ERROR', 'courseName: invalid')
      }
      return okResponse(null)
    })
    vi.stubGlobal('fetch', fetchMock)

    const { wrapper } = await mountView()
    expect(wrapper.text()).toContain('corr-list')
    failList = false
    await wrapper.find('.error-banner button').trigger('click')
    await flushPromises()
    expect(wrapper.find('[data-testid="courses-empty"]').exists()).toBe(true)

    await wrapper.find('[data-testid="new-course-name"]').setValue('保留的输入')
    await wrapper.find('form.create-card').trigger('submit')
    await flushPromises()
    expect(wrapper.find<HTMLInputElement>('[data-testid="new-course-name"]').element.value).toBe(
      '保留的输入'
    )
    expect(wrapper.text()).toContain('courseName: invalid')
  })
})
