import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import AdminCategoriesView from '../src/views/AdminCategoriesView.vue'
import type { Category } from '../src/api/course'
import { authState, clearSession } from '../src/stores/auth'
import { buttonByText, errorResponse, jsonBody, okResponse } from './test-helpers'

function category(overrides: Partial<Category> = {}): Category {
  return {
    id: 1,
    name: '海洋科学',
    parentId: null,
    sortOrder: 0,
    enabled: true,
    createdAt: '2026-12-24T00:00:00Z',
    updatedAt: '2026-12-24T00:00:00Z',
    ...overrides
  }
}

function page(items: Category[]) {
  return { items, page: 0, size: 100, totalElements: items.length, totalPages: 1 }
}

async function mountView() {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/admin/categories', name: 'admin-categories', component: AdminCategoriesView },
      { path: '/login', name: 'login', component: { template: '<div />' } }
    ]
  })
  await router.push('/admin/categories')
  await router.isReady()
  const wrapper = mount(AdminCategoriesView, { global: { plugins: [router] } })
  await flushPromises()
  return { wrapper, router }
}

describe('AdminCategoriesView', () => {
  beforeEach(() => {
    clearSession()
    authState.token = 'admin-token'
    authState.sessionChecked = true
  })

  afterEach(() => {
    vi.unstubAllGlobals()
    clearSession()
  })

  it('loads the tree and creates a root category from the API', async () => {
    let items = [
      category(),
      category({ id: 2, name: '海洋数据', parentId: 1, sortOrder: 0 })
    ]
    const fetchMock = vi.fn(async (url: string, init?: RequestInit) => {
      if (String(url).includes('/api/v1/admin/categories') && (init?.method ?? 'GET') === 'GET') {
        return okResponse(page(items))
      }
      if (init?.method === 'POST') {
        const body = jsonBody(init)
        const created = category({
          id: 3,
          name: String(body.name),
          parentId: (body.parentId as number | null) ?? null,
          sortOrder: 1
        })
        items = [...items, created]
        return okResponse(created)
      }
      return okResponse(null)
    })
    vi.stubGlobal('fetch', fetchMock)

    const { wrapper } = await mountView()
    expect(wrapper.text()).toContain('海洋科学')
    expect(wrapper.text()).toContain('海洋数据')

    await wrapper.find('[data-testid="new-root-name"]').setValue('新根分类')
    await wrapper.find('form.create-root').trigger('submit')
    await flushPromises()

    const postCall = fetchMock.mock.calls.find((call) => call[1]?.method === 'POST')
    expect(postCall).toBeTruthy()
    expect(jsonBody(postCall?.[1])).toEqual({ name: '新根分类' })
    expect(wrapper.text()).toContain('新根分类')
  })

  it('saves sibling reorder through PUT and keeps the old order when it fails', async () => {
    let items = [
      category({ id: 1, name: '甲', sortOrder: 0 }),
      category({ id: 2, name: '乙', sortOrder: 1 })
    ]
    let failReorder = false
    const fetchMock = vi.fn(async (url: string, init?: RequestInit) => {
      const method = init?.method ?? 'GET'
      if (String(url).includes('/order') && method === 'PUT') {
        if (failReorder) {
          return errorResponse(500, 'INTERNAL_ERROR', 'Internal server error', {
            'X-Correlation-Id': 'corr-reorder'
          })
        }
        const body = jsonBody(init)
        const ids = body.ids as number[]
        items = ids.map((id, index) => ({
          ...items.find((item) => item.id === id)!,
          sortOrder: index
        }))
        return okResponse(items)
      }
      if (method === 'GET') {
        return okResponse(page(items))
      }
      return okResponse(null)
    })
    vi.stubGlobal('fetch', fetchMock)

    const { wrapper } = await mountView()
    const rootRows = () => wrapper.findAll('.node.root')
    expect(rootRows().map((row) => row.text())).toEqual([
      expect.stringContaining('甲'),
      expect.stringContaining('乙')
    ])

    await buttonByText(rootRows()[0], '下移').trigger('click')
    await flushPromises()

    const putCall = fetchMock.mock.calls.find((call) => call[1]?.method === 'PUT')
    expect(jsonBody(putCall?.[1])).toEqual({ parentId: null, ids: [2, 1] })
    expect(rootRows().map((row) => row.text())).toEqual([
      expect.stringContaining('乙'),
      expect.stringContaining('甲')
    ])

    // Refreshing reloads persisted server order rather than resetting locally.
    await wrapper.find('[data-testid="refresh-categories"]').trigger('click')
    await flushPromises()
    expect(rootRows().map((row) => row.text())).toEqual([
      expect.stringContaining('乙'),
      expect.stringContaining('甲')
    ])

    failReorder = true
    await buttonByText(rootRows()[0], '下移').trigger('click')
    await flushPromises()
    expect(wrapper.text()).toContain('服务暂时不可用')
    expect(rootRows().map((row) => row.text())).toEqual([
      expect.stringContaining('乙'),
      expect.stringContaining('甲')
    ])
  })

  it('shows in-use feedback and keeps the category when deletion returns 409', async () => {
    const items = [
      category({ id: 1, name: '海洋科学' }),
      category({ id: 2, name: '海洋数据', parentId: 1 })
    ]
    const fetchMock = vi.fn(async (url: string, init?: RequestInit) => {
      const method = init?.method ?? 'GET'
      if (String(url).includes('/api/v1/admin/categories') && method === 'GET') {
        return okResponse(page(items))
      }
      if (method === 'DELETE') {
        return errorResponse(409, 'CATEGORY_IN_USE', 'Category is referenced by courses')
      }
      return okResponse(null)
    })
    vi.stubGlobal('fetch', fetchMock)

    const { wrapper } = await mountView()
    const child = wrapper.find('.node.child')
    await buttonByText(child, '删除').trigger('click')
    await buttonByText(wrapper.find('.node.child'), '确认删除').trigger('click')
    await flushPromises()

    expect(wrapper.text()).toContain('正在被课程使用')
    expect(wrapper.text()).toContain('海洋数据')
    expect(wrapper.find('.node.child').exists()).toBe(true)
  })

  it('disables, renames and deletes an unused category with server confirmation', async () => {
    let items = [category({ id: 1, name: '待维护分类' })]
    const fetchMock = vi.fn(async (url: string, init?: RequestInit) => {
      const method = init?.method ?? 'GET'
      if (method === 'GET') {
        return okResponse(page(items))
      }
      if (method === 'PATCH') {
        const id = Number(String(url).split('/').pop())
        const body = jsonBody(init)
        items = items.map((item) =>
          item.id === id ? { ...item, ...(body as Partial<Category>) } : item
        )
        return okResponse(items.find((item) => item.id === id))
      }
      if (method === 'DELETE') {
        const id = Number(String(url).split('/').pop())
        items = items.filter((item) => item.id !== id)
        return okResponse(null)
      }
      return okResponse(null)
    })
    vi.stubGlobal('fetch', fetchMock)

    const { wrapper } = await mountView()
    await buttonByText(wrapper.find('.node.root'), '停用').trigger('click')
    await flushPromises()
    expect(wrapper.text()).toContain('已停用')
    expect(wrapper.find('[data-testid="disabled-badge"]').text()).toBe('已停用')

    await buttonByText(wrapper.find('.node.root'), '重命名').trigger('click')
    await wrapper.find('[data-testid="rename-input"]').setValue('已重命名分类')
    await buttonByText(wrapper.find('.node.root'), '保存名称').trigger('click')
    await flushPromises()
    expect(wrapper.text()).toContain('已重命名分类')

    await buttonByText(wrapper.find('.node.root'), '删除').trigger('click')
    await buttonByText(wrapper.find('.node.root'), '确认删除').trigger('click')
    await flushPromises()
    expect(wrapper.find('[data-testid="categories-empty"]').exists()).toBe(true)
  })
})
