import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import HomeView from '../renderer/src/views/HomeView.vue'
import { upsertPendingNote } from '../renderer/src/recoveryCache'
import { desktopState } from '../renderer/src/store'
import { installBridge, myCourse, ok, studentProfile } from './student-bridge'

const routes = [
  { path: '/', name: 'home', component: { template: '<div />' } },
  { path: '/login', name: 'login', component: { template: '<div />' } },
  { path: '/courses', name: 'courses', component: { template: '<div />' } },
  { path: '/courses/:courseId', name: 'course-detail', component: { template: '<div />' } },
  { path: '/courses/:courseId/learn', name: 'learn', component: { template: '<div />' } },
  { path: '/player', name: 'player', component: { template: '<div />' } }
]

async function mountHome() {
  const router = createRouter({ history: createMemoryHistory(), routes })
  await router.push('/home')
  await router.isReady()
  return mount(HomeView, { global: { plugins: [router] } })
}

describe('desktop home my courses', () => {
  beforeEach(() => {
    desktopState.profile = studentProfile
    desktopState.info = null
    localStorage.clear()
    delete window.oceanApi
  })

  it('lists enrolled courses with offline hint and refresh keeps server state', async () => {
    const bridge = installBridge()
    const published = myCourse({ courseId: 1, courseName: '海洋数据科学', status: 'PUBLISHED', available: true })
    const offline = myCourse({
      courseId: 2,
      courseName: '已下架课程',
      status: 'OFFLINE',
      available: false
    })
    vi.mocked(bridge.student.enrollments).mockResolvedValue(
      ok({ items: [published, offline], page: 0, size: 20, totalElements: 2, totalPages: 1 })
    )

    const wrapper = await mountHome()
    await flushPromises()

    expect(bridge.student.enrollments).toHaveBeenCalledWith({ page: 0, size: 20 })
    expect(wrapper.find('[data-testid="my-course-1"]').text()).toContain('海洋数据科学')
    expect(wrapper.find('[data-testid="my-course-2"]').text()).toContain('已下架')
    expect(wrapper.find('[data-testid="my-course-2"] [data-testid="offline-hint"]').text()).toContain(
      '已保存的学习数据保留'
    )
    expect(wrapper.find('[data-testid="my-course-detail-2"]').exists()).toBe(true)

    await wrapper.find('[data-testid="refresh-my-courses"]').trigger('click')
    await flushPromises()
    expect(bridge.student.enrollments).toHaveBeenCalledTimes(2)
  })

  it('shows empty state when the student has not joined any course', async () => {
    installBridge()
    const wrapper = await mountHome()
    await flushPromises()
    expect(wrapper.find('[data-testid="my-courses-empty"]').exists()).toBe(true)
    expect(wrapper.find('[data-testid="enter-catalog"]').exists()).toBe(true)
  })

  it('shows an account-scoped recovery hint after restart without leaking other accounts', async () => {
    installBridge()
    upsertPendingNote({
      kind: 'note',
      accountId: studentProfile.id,
      requestId: 'req-home-1',
      courseId: 1,
      videoId: 101,
      timestampSeconds: 12,
      text: '断网暂存笔记',
      createdAt: '2026-12-24T08:00:00Z'
    })
    const wrapper = await mountHome()
    await flushPromises()
    expect(wrapper.find('[data-testid="recovery-hint"]').text()).toContain('1 条当前账号未确认')
    expect(wrapper.find('[data-testid="open-recovery-course"]').exists()).toBe(true)
    wrapper.unmount()

    desktopState.profile = { ...studentProfile, id: 2, username: 'student2' }
    const other = await mountHome()
    await flushPromises()
    expect(other.find('[data-testid="recovery-hint"]').exists()).toBe(false)
  })
})
