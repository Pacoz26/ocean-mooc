import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import AdminUsersView from '../src/views/AdminUsersView.vue'
import type { AdminUserView } from '../src/api/admin'
import { authState, clearSession } from '../src/stores/auth'
import { errorResponse, jsonBody, okResponse } from './test-helpers'

function user(overrides: Partial<AdminUserView> = {}): AdminUserView {
  return {
    id: 11,
    username: 'student-a',
    email: 'student-a@oceanmooc.local',
    displayName: '学生甲',
    primaryRole: 'STUDENT',
    roles: ['STUDENT'],
    enabled: true,
    createdAt: '2026-12-24T08:00:00Z',
    updatedAt: '2026-12-24T08:00:00Z',
    ...overrides
  }
}

const selfAdmin = user({
  id: 1,
  username: 'admin',
  displayName: '管理员',
  primaryRole: 'ADMIN',
  roles: ['ADMIN']
})
const otherAdmin = user({
  id: 2,
  username: 'admin2',
  displayName: '管理员乙',
  primaryRole: 'ADMIN',
  roles: ['ADMIN']
})
const teacher = user({
  id: 12,
  username: 'teacher-a',
  displayName: '教师甲',
  primaryRole: 'TEACHER',
  roles: ['TEACHER']
})
const frozenStudent = user({
  id: 13,
  username: 'student-frozen',
  displayName: '冻结学生',
  enabled: false
})

function pageOf(items: AdminUserView[], totalPages = 1) {
  return {
    items,
    page: 0,
    size: 20,
    totalElements: items.length,
    totalPages
  }
}

async function mountUsers() {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/admin/users', name: 'admin-users', component: AdminUsersView },
      { path: '/admin/audit-logs', name: 'admin-audit-logs', component: { template: '<div />' } },
      { path: '/login', name: 'login', component: { template: '<div />' } }
    ]
  })
  await router.push('/admin/users')
  await router.isReady()
  const wrapper = mount(AdminUsersView, { global: { plugins: [router] } })
  await flushPromises()
  return { wrapper, router }
}

describe('AdminUsersView', () => {
  beforeEach(() => {
    clearSession()
    authState.token = 'admin-token'
    authState.sessionChecked = true
    authState.profile = {
      id: 1,
      username: 'admin',
      email: 'admin@oceanmooc.local',
      role: 'ADMIN',
      displayName: '管理员',
      roles: ['ADMIN']
    }
  })

  afterEach(() => {
    vi.unstubAllGlobals()
    clearSession()
  })

  it('lists users, protects self/admin accounts and applies filters', async () => {
    const fetchMock = vi.fn(async (url: string, init?: RequestInit) => {
      if (String(url).includes('/api/v1/admin/users') && (init?.method ?? 'GET') === 'GET') {
        return okResponse(pageOf([selfAdmin, otherAdmin, user(), teacher, frozenStudent]))
      }
      return errorResponse(404, 'NOT_FOUND', 'not found')
    })
    vi.stubGlobal('fetch', fetchMock)

    const { wrapper } = await mountUsers()
    expect(wrapper.find('[data-testid="user-row-1"]').text()).toContain('管理员')
    expect(wrapper.find('[data-testid="user-protected-1"]').text()).toContain('禁止自改')
    expect(wrapper.find('[data-testid="freeze-user-1"]').exists()).toBe(false)
    expect(wrapper.find('[data-testid="user-protected-2"]').text()).toContain('管理员账号受保护')
    expect(wrapper.find('[data-testid="freeze-user-2"]').exists()).toBe(false)

    const row11 = wrapper.find('[data-testid="user-row-11"]')
    expect(row11.text()).toContain('学生甲')
    expect(row11.text()).toContain('学生（STUDENT）')
    expect(wrapper.find('[data-testid="freeze-user-11"]').exists()).toBe(true)
    expect(wrapper.find('[data-testid="grant-teacher-11"]').exists()).toBe(true)
    expect(wrapper.find('[data-testid="freeze-user-12"]').exists()).toBe(true)
    expect(wrapper.find('[data-testid="revoke-teacher-12"]').exists()).toBe(true)
    expect(wrapper.find('[data-testid="unfreeze-user-13"]').exists()).toBe(true)
    expect(wrapper.find('[data-testid="user-status-13"]').text()).toBe('已冻结')

    await wrapper.find('[data-testid="filter-user-keyword"]').setValue('张')
    await wrapper.find('[data-testid="filter-user-role"]').setValue('STUDENT')
    await wrapper.find('[data-testid="filter-user-enabled"]').setValue('false')
    await wrapper.find('[data-testid="apply-user-filters"]').trigger('click')
    await flushPromises()
    expect(fetchMock.mock.calls[1][0]).toContain(
      '/api/v1/admin/users?keyword=%E5%BC%A0&role=STUDENT&enabled=false&page=0&size=20'
    )

    await wrapper.find('[data-testid="reset-user-filters"]').trigger('click')
    await flushPromises()
    expect(fetchMock.mock.calls[2][0]).toBe(
      'http://localhost:8080/api/v1/admin/users?page=0&size=20'
    )
  })

  it('confirms and freezes a user with an audit reason, then reloads server state', async () => {
    let frozen = false
    const fetchMock = vi.fn(async (url: string, init?: RequestInit) => {
      const method = init?.method ?? 'GET'
      if (String(url).includes('/api/v1/admin/users') && method === 'GET') {
        const list = [selfAdmin, user({ enabled: !frozen })]
        return okResponse(pageOf(list))
      }
      if (String(url).endsWith('/api/v1/admin/users/11/enabled') && method === 'PATCH') {
        const body = jsonBody(init)
        expect(body).toEqual({ enabled: false, reason: '违反课程规范' })
        frozen = true
        return okResponse(user({ enabled: false }))
      }
      return errorResponse(404, 'NOT_FOUND', 'not found')
    })
    vi.stubGlobal('fetch', fetchMock)

    const { wrapper } = await mountUsers()
    await wrapper.find('[data-testid="freeze-user-11"]').trigger('click')
    const confirm = wrapper.find('[data-testid="user-action-confirm"]')
    expect(confirm.exists()).toBe(true)
    expect(confirm.text()).toContain('现有登录凭证立即失效')
    expect(confirm.text()).toContain('学习进度、笔记与答卷保留')

    await wrapper.find('[data-testid="user-action-reason"]').setValue('违反课程规范')
    await wrapper.find('[data-testid="confirm-user-action"]').trigger('click')
    await flushPromises()

    const patchCall = fetchMock.mock.calls.find((call) => call[1]?.method === 'PATCH')
    expect((patchCall?.[1]?.headers as Record<string, string>).Authorization).toBe(
      'Bearer admin-token'
    )
    expect(wrapper.find('[data-testid="user-action-confirm"]').exists()).toBe(false)
    expect(wrapper.find('[data-testid="user-action-notice"]').text()).toContain('已冻结')
    expect(wrapper.find('[data-testid="user-status-11"]').text()).toBe('已冻结')
    expect(wrapper.find('[data-testid="unfreeze-user-11"]').exists()).toBe(true)
    const listCalls = fetchMock.mock.calls.filter(
      (call) => String(call[0]).includes('/admin/users') && (call[1]?.method ?? 'GET') === 'GET'
    )
    expect(listCalls.length).toBeGreaterThanOrEqual(2)
  })

  it('grants teacher role and restores the UI when revoking a teacher with courses is rejected', async () => {
    let granted = false
    const fetchMock = vi.fn(async (url: string, init?: RequestInit) => {
      const method = init?.method ?? 'GET'
      if (String(url).includes('/api/v1/admin/users') && method === 'GET') {
        return okResponse(
          pageOf([
            selfAdmin,
            granted ? user({ roles: ['STUDENT', 'TEACHER'], primaryRole: 'STUDENT' }) : user(),
            teacher
          ])
        )
      }
      if (String(url).endsWith('/api/v1/admin/users/11/roles/TEACHER') && method === 'PUT') {
        expect(jsonBody(init)).toEqual({ reason: '助教' })
        granted = true
        return okResponse(user({ roles: ['STUDENT', 'TEACHER'], primaryRole: 'STUDENT' }))
      }
      if (String(url).endsWith('/api/v1/admin/users/12/roles/TEACHER') && method === 'DELETE') {
        return errorResponse(
          409,
          'USER_STATE_CONFLICT',
          'Cannot revoke TEACHER while the user still owns courses'
        )
      }
      return errorResponse(404, 'NOT_FOUND', 'not found')
    })
    vi.stubGlobal('fetch', fetchMock)

    const { wrapper } = await mountUsers()

    await wrapper.find('[data-testid="grant-teacher-11"]').trigger('click')
    expect(wrapper.find('[data-testid="user-action-confirm"]').text()).toContain('STUDENT 角色保留')
    await wrapper.find('[data-testid="user-action-reason"]').setValue('助教')
    await wrapper.find('[data-testid="confirm-user-action"]').trigger('click')
    await flushPromises()
    expect(wrapper.find('[data-testid="user-action-notice"]').text()).toContain('已授予 TEACHER')
    expect(wrapper.find('[data-testid="revoke-teacher-11"]').exists()).toBe(true)

    await wrapper.find('[data-testid="revoke-teacher-12"]').trigger('click')
    expect(wrapper.find('[data-testid="user-action-confirm"]').text()).toContain('名下仍有课程将被拒绝')
    await wrapper.find('[data-testid="confirm-user-action"]').trigger('click')
    await flushPromises()

    expect(wrapper.find('[data-testid="user-action-confirm"]').exists()).toBe(false)
    expect(wrapper.find('[data-testid="user-action-error"]').text()).toContain('仍有课程')
    // Server state is reloaded after failure: teacher still shows the revoke action.
    expect(wrapper.find('[data-testid="revoke-teacher-12"]').exists()).toBe(true)
    const listCalls = fetchMock.mock.calls.filter(
      (call) => String(call[0]).includes('/admin/users') && (call[1]?.method ?? 'GET') === 'GET'
    )
    expect(listCalls.length).toBeGreaterThanOrEqual(3)
  })
})
