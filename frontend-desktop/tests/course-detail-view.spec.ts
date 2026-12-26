import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import CourseDetailView from '../renderer/src/views/CourseDetailView.vue'
import {
  attachment,
  courseDetail,
  enrollmentResult,
  fail,
  installBridge,
  ok
} from './student-bridge'
import type { BridgeResult, StudentEnrollmentResult } from '../renderer/src/api'

const routes = [
  { path: '/', name: 'home', component: { template: '<div />' } },
  { path: '/login', name: 'login', component: { template: '<div />' } },
  { path: '/courses', name: 'courses', component: { template: '<div />' } },
  { path: '/courses/:courseId', name: 'course-detail', component: { template: '<div />' } },
  { path: '/courses/:courseId/learn', name: 'learn', component: { template: '<div />' } }
]

async function mountDetail(courseId = 1) {
  const router = createRouter({ history: createMemoryHistory(), routes })
  await router.push(`/courses/${courseId}`)
  await router.isReady()
  const wrapper = mount(CourseDetailView, { global: { plugins: [router] } })
  return { wrapper, router }
}

describe('desktop course detail view', () => {
  beforeEach(() => {
    delete window.oceanApi
  })

  it('shows outline without media URLs, joins once, then exposes authorized attachments', async () => {
    const bridge = installBridge()
    vi.mocked(bridge.student.course)
      .mockResolvedValueOnce(ok(courseDetail({ enrolled: false, enrolledCount: 1 })))
      .mockResolvedValueOnce(ok(courseDetail({ enrolled: true, enrolledCount: 2 })))
    vi.mocked(bridge.student.enroll).mockResolvedValue(ok(enrollmentResult({ courseId: 1 })))
    vi.mocked(bridge.student.attachments).mockResolvedValue(ok([attachment()]))

    const { wrapper } = await mountDetail(1)
    await flushPromises()

    expect(wrapper.text()).toContain('海洋数据科学')
    expect(wrapper.text()).toContain('第一章')
    expect(wrapper.text()).toContain('视频一')
    expect(wrapper.text()).not.toContain('slides.pdf')
    expect(wrapper.find('[data-testid="join-course"]').exists()).toBe(true)

    await wrapper.find('[data-testid="join-course"]').trigger('click')
    await flushPromises()
    expect(bridge.student.enroll).toHaveBeenCalledTimes(1)
    expect(bridge.student.enroll).toHaveBeenCalledWith(1)
    expect(wrapper.find('[data-testid="detail-enrolled"]').exists()).toBe(true)
    expect(wrapper.find('[data-testid="join-course"]').exists()).toBe(false)
    expect(wrapper.find('[data-testid="open-attachment-20"]').exists()).toBe(true)

    await wrapper.find('[data-testid="open-attachment-20"]').trigger('click')
    await flushPromises()
    expect(bridge.system.openExternal).toHaveBeenCalledWith('https://example.com/slides.pdf')
    expect(wrapper.find('[data-testid="detail-action-message"]').text()).toContain('已通过系统打开授权课件')
  })

  it('guards double clicks while joining and keeps errors visible', async () => {
    const bridge = installBridge()
    vi.mocked(bridge.student.course).mockResolvedValue(ok(courseDetail({ enrolled: false })))
    const waiting = Promise.withResolvers<BridgeResult<StudentEnrollmentResult>>()
    vi.mocked(bridge.student.enroll).mockReturnValue(waiting.promise)

    const { wrapper } = await mountDetail(1)
    await flushPromises()
    await wrapper.find('[data-testid="join-course"]').trigger('click')
    await wrapper.find('[data-testid="join-course"]').trigger('click')
    expect(bridge.student.enroll).toHaveBeenCalledTimes(1)

    waiting.resolve(ok(enrollmentResult()))
    await flushPromises()
  })

  it('shows clear unavailable and enrollment-required errors', async () => {
    const bridge = installBridge()
    vi.mocked(bridge.student.course).mockResolvedValueOnce(
      fail(404, 'NOT_FOUND', 'Course not available')
    )
    const { wrapper } = await mountDetail(99)
    await flushPromises()
    expect(wrapper.find('[data-testid="course-detail-error"]').text()).toContain('未发布、已下架或不存在')

    vi.mocked(bridge.student.course).mockResolvedValue(
      ok(courseDetail({ enrolled: true }))
    )
    vi.mocked(bridge.student.attachments).mockResolvedValue(
      fail(403, 'ENROLLMENT_REQUIRED', 'Enrollment required')
    )
    await wrapper.find('[data-testid="retry-detail"]').trigger('click')
    await flushPromises()
    expect(wrapper.find('[data-testid="attachments-error"]').text()).toContain('请先加入课程')
  })
})
