import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import AdminAuditLogsView from '../src/views/AdminAuditLogsView.vue'
import type { AuditLogView } from '../src/api/admin'
import { authState, clearSession } from '../src/stores/auth'
import { errorResponse, okResponse } from './test-helpers'

function log(overrides: Partial<AuditLogView> = {}): AuditLogView {
  return {
    id: 1,
    operatorId: 3,
    operatorUsername: 'admin',
    operatorDisplayName: '管理员',
    action: 'REJECT',
    targetType: 'COURSE',
    targetId: 101,
    beforeStatus: 'PENDING_REVIEW',
    afterStatus: 'REJECTED',
    result: 'SUCCESS',
    reason: '请补充授权材料',
    createdAt: '2026-12-24T10:00:00Z',
    ...overrides
  }
}

async function mountLogs(path = '/admin/audit-logs') {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/admin/audit-logs', name: 'admin-audit-logs', component: AdminAuditLogsView },
      { path: '/admin/users', name: 'admin-users', component: { template: '<div />' } },
      { path: '/login', name: 'login', component: { template: '<div />' } }
    ]
  })
  await router.push(path)
  await router.isReady()
  const wrapper = mount(AdminAuditLogsView, { global: { plugins: [router] } })
  await flushPromises()
  return { wrapper, router }
}

describe('AdminAuditLogsView', () => {
  beforeEach(() => {
    clearSession()
    authState.token = 'admin-token'
    authState.sessionChecked = true
    authState.profile = {
      id: 3,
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

  it('reads deep-linked filters and renders actor, action, object, result, time and reason', async () => {
    const fetchMock = vi.fn(async (url: string) => {
      if (String(url).includes('/api/v1/admin/audit-logs')) {
        return okResponse({
          items: [
            log({
              id: 7,
              action: 'USER_FREEZE',
              targetType: 'USER',
              targetId: 13,
              beforeStatus: 'ENABLED',
              afterStatus: 'DISABLED',
              result: 'FAILURE',
              reason: 'Administrators cannot modify their own account'
            }),
            log({ id: 8 })
          ],
          page: 0,
          size: 20,
          totalElements: 2,
          totalPages: 1
        })
      }
      return errorResponse(404, 'NOT_FOUND', 'not found')
    })
    vi.stubGlobal('fetch', fetchMock)

    const { wrapper } = await mountLogs(
      '/admin/audit-logs?action=USER_FREEZE&result=FAILURE&targetType=USER&targetId=13&operatorId=3'
    )
    expect(fetchMock.mock.calls[0][0]).toContain(
      '/api/v1/admin/audit-logs?operatorId=3&action=USER_FREEZE&result=FAILURE&targetType=USER&targetId=13&page=0&size=20'
    )
    expect((wrapper.find('[data-testid="filter-audit-action"]').element as HTMLSelectElement).value).toBe(
      'USER_FREEZE'
    )
    const row7 = wrapper.find('[data-testid="audit-row-7"]')
    expect(row7.text()).toContain('管理员 / admin · #3')
    expect(row7.text()).toContain('冻结用户')
    expect(row7.text()).toContain('USER #13')
    expect(row7.text()).toContain('ENABLED → DISABLED')
    expect(row7.find('[data-testid="audit-result-7"]').text()).toBe('失败')
    expect(row7.text()).toContain('Administrators cannot modify their own account')
    const row8 = wrapper.find('[data-testid="audit-row-8"]')
    expect(row8.text()).toContain('驳回')
    expect(row8.text()).toContain('COURSE #101')
    expect(row8.text()).toContain('请补充授权材料')
    expect(row8.find('[data-testid="audit-result-8"]').text()).toBe('成功')
  })

  it('applies filters with UTC conversion, validates inputs and paginates', async () => {
    const fetchMock = vi.fn(async (url: string) => {
      if (String(url).includes('/api/v1/admin/audit-logs')) {
        const hasPage1 = String(url).includes('page=1')
        return okResponse({
          items: [log({ id: hasPage1 ? 9 : 1 })],
          page: hasPage1 ? 1 : 0,
          size: 20,
          totalElements: 21,
          totalPages: 2
        })
      }
      return errorResponse(404, 'NOT_FOUND', 'not found')
    })
    vi.stubGlobal('fetch', fetchMock)

    const { wrapper } = await mountLogs()
    expect(wrapper.find('[data-testid="audit-row-1"]').exists()).toBe(true)

    await wrapper.find('[data-testid="filter-audit-operator"]').setValue('abc')
    await wrapper.find('[data-testid="apply-audit-filters"]').trigger('click')
    expect(wrapper.find('[data-testid="audit-filter-error"]').text()).toContain('操作者 ID 必须为正整数')
    expect(fetchMock).toHaveBeenCalledTimes(1)

    await wrapper.find('[data-testid="filter-audit-operator"]').setValue('3')
    await wrapper.find('[data-testid="filter-audit-target-id"]').setValue('101')
    await wrapper.find('[data-testid="filter-audit-action"]').setValue('REJECT')
    await wrapper.find('[data-testid="filter-audit-result"]').setValue('SUCCESS')
    await wrapper.find('[data-testid="filter-audit-target-type"]').setValue('COURSE')
    await wrapper.find('[data-testid="filter-audit-from"]').setValue('2026-12-25T10:00')
    await wrapper.find('[data-testid="filter-audit-to"]').setValue('2026-12-24T10:00')
    await wrapper.find('[data-testid="apply-audit-filters"]').trigger('click')
    expect(wrapper.find('[data-testid="audit-filter-error"]').text()).toContain('结束时间必须晚于开始时间')
    expect(fetchMock).toHaveBeenCalledTimes(1)

    await wrapper.find('[data-testid="filter-audit-from"]').setValue('2026-12-24T10:00')
    await wrapper.find('[data-testid="filter-audit-to"]').setValue('2026-12-25T10:00')
    await wrapper.find('[data-testid="apply-audit-filters"]').trigger('click')
    await flushPromises()
    const fromIso = new Date('2026-12-24T10:00').toISOString()
    const toIso = new Date('2026-12-25T10:00').toISOString()
    const query = new URLSearchParams({
      operatorId: '3',
      action: 'REJECT',
      result: 'SUCCESS',
      targetType: 'COURSE',
      targetId: '101',
      from: fromIso,
      to: toIso,
      page: '0',
      size: '20'
    }).toString()
    expect(fetchMock.mock.calls[1][0]).toContain(`/api/v1/admin/audit-logs?${query}`)
    expect(wrapper.find('[data-testid="audit-filter-error"]').exists()).toBe(false)

    const next = wrapper.findAll('button').find((button) => button.text().trim() === '下一页')
    expect(next).toBeDefined()
    await next!.trigger('click')
    await flushPromises()
    expect(fetchMock.mock.calls[2][0]).toContain('page=1')
    expect(wrapper.find('[data-testid="audit-row-9"]').exists()).toBe(true)

    await wrapper.find('[data-testid="reset-audit-filters"]').trigger('click')
    await flushPromises()
    expect(fetchMock.mock.calls[3][0]).toBe(
      'http://localhost:8080/api/v1/admin/audit-logs?page=0&size=20'
    )
  })

  it('shows empty state and load error', async () => {
    const fetchMock = vi.fn()
      .mockResolvedValueOnce(
        okResponse({ items: [], page: 0, size: 20, totalElements: 0, totalPages: 0 })
      )
      .mockResolvedValueOnce(errorResponse(403, 'AUTH_FORBIDDEN', 'Forbidden'))
    vi.stubGlobal('fetch', fetchMock)

    const { wrapper } = await mountLogs()
    expect(wrapper.find('[data-testid="audit-empty"]').exists()).toBe(true)

    await wrapper.find('[data-testid="refresh-audit-logs"]').trigger('click')
    await flushPromises()
    expect(wrapper.text()).toContain('仅管理员可查看操作日志')
  })
})
