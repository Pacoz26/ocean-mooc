import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import LearningRecordsView from '../renderer/src/views/LearningRecordsView.vue'
import { desktopState } from '../renderer/src/store'
import { formatActiveDuration, formatPositionClock, formatStatPercent } from '../renderer/src/statistics'
import {
  fail,
  installBridge,
  ok,
  studentCourseStat,
  studentOverview,
  studentProfile
} from './student-bridge'

const routes = [
  { path: '/', name: 'home', component: { template: '<div />' } },
  { path: '/login', name: 'login', component: { template: '<div />' } },
  { path: '/courses/:courseId/learn', name: 'learn', component: { template: '<div />' } },
  { path: '/submissions', name: 'submissions', component: { template: '<div />' } },
  { path: '/records', name: 'records', component: LearningRecordsView }
]

async function mountRecords() {
  const router = createRouter({ history: createMemoryHistory(), routes })
  await router.push('/records')
  await router.isReady()
  const wrapper = mount(LearningRecordsView, { global: { plugins: [router] } })
  await flushPromises()
  return { wrapper, router }
}

describe('desktop learning records view', () => {
  beforeEach(() => {
    desktopState.profile = studentProfile
    desktopState.info = null
    sessionStorage.clear()
    localStorage.clear()
    delete window.oceanApi
  })

  it('shows cumulative active time, course completion, resume position and quiz feedback separately', async () => {
    const bridge = installBridge()
    const published = studentCourseStat()
    const offline = studentCourseStat({
      courseId: 2,
      courseName: '已下架课程',
      status: 'OFFLINE',
      available: false,
      totalDurationSeconds: 120,
      coveredSeconds: 60,
      progressPercent: 50,
      completed: false,
      activeSeconds: 0,
      resume: null,
      noteCount: 0,
      quizzes: [
        {
          quizId: 302,
          chapterId: 20,
          chapterTitle: '下架章节',
          maxScore: 10,
          submissionCount: 0,
          bestScore: null,
          bestPercent: null,
          lastSubmittedAt: null
        }
      ]
    })
    vi.mocked(bridge.student.statistics).mockResolvedValue(
      ok(
        studentOverview({
          courses: [published, offline],
          totalActiveSeconds: 120,
          enrolledCourseCount: 2,
          completedCourseCount: 1,
          totalCoveredSeconds: 180,
          totalCourseDurationSeconds: 240
        })
      )
    )

    const { wrapper } = await mountRecords()
    expect(bridge.student.statistics).toHaveBeenCalledTimes(1)
    expect(wrapper.find('[data-testid="records-total-active"]').text()).toBe('2 分')
    expect(wrapper.find('[data-testid="records-enrolled-count"]').text()).toBe('2')
    expect(wrapper.find('[data-testid="records-completed-count"]').text()).toBe('1')
    expect(wrapper.find('[data-testid="records-total-covered"]').text()).toContain('3 分 / 4 分')

    const course1 = wrapper.find('[data-testid="record-course-1"]')
    expect(course1.text()).toContain('海洋数据科学')
    expect(course1.text()).toContain('已发布')
    expect(course1.find('[data-testid="record-course-progress"]').text()).toBe('完成度 100%')
    expect(course1.text()).toContain('已达标')
    expect(course1.text()).toContain('覆盖 2 分 / 2 分')
    expect(course1.text()).toContain('有效学习 2 分')
    expect(course1.text()).toContain('笔记 3 条')
    expect(course1.find('[data-testid="record-course-resume"]').text()).toContain('视频二 00:55')
    const resumeLink = course1.find('[data-testid="record-resume-link"]')
    expect(resumeLink.exists()).toBe(true)
    expect(resumeLink.attributes('href')).toContain('/courses/1/learn?videoId=402')
    const quiz1 = course1.find('[data-testid="record-quiz-301"]')
    expect(quiz1.text()).toContain('最高分 8 / 10（80%）')
    expect(quiz1.text()).toContain('已提交 2 次')

    const course2 = wrapper.find('[data-testid="record-course-2"]')
    expect(course2.text()).toContain('已下架')
    expect(course2.find('[data-testid="record-unavailable"]').text()).toContain('学习记录保留')
    expect(course2.find('[data-testid="record-course-progress"]').text()).toBe('完成度 50%')
    expect(course2.text()).toContain('未达标')
    expect(course2.find('[data-testid="record-course-resume"]').text()).toContain('尚未播放')
    expect(course2.find('[data-testid="record-resume-link"]').exists()).toBe(false)
    expect(course2.find('[data-testid="record-quiz-302"]').text()).toContain('暂无成绩')
    expect(course2.find('[data-testid="record-quiz-302"]').text()).toContain('已提交 0 次')
  })

  it('shows empty state when no courses were joined', async () => {
    const bridge = installBridge()
    vi.mocked(bridge.student.statistics).mockResolvedValue(
      ok(
        studentOverview({
          courses: [],
          totalActiveSeconds: 0,
          enrolledCourseCount: 0,
          completedCourseCount: 0,
          totalCoveredSeconds: 0,
          totalCourseDurationSeconds: 0
        })
      )
    )
    const { wrapper } = await mountRecords()
    expect(wrapper.find('[data-testid="records-empty"]').exists()).toBe(true)
    expect(wrapper.find('[data-testid="records-empty"]').text()).toContain('暂无学习记录')
    expect(wrapper.find('[data-testid="records-total-active"]').text()).toBe('0 秒')
    expect(wrapper.find('[data-testid="record-course-1"]').exists()).toBe(false)
  })

  it('shows load errors with retry and redirects to login on expired sessions', async () => {
    const bridge = installBridge()
    vi.mocked(bridge.student.statistics)
      .mockResolvedValueOnce(fail(500, 'INTERNAL_ERROR', '服务暂时不可用，请稍后重试'))
      .mockResolvedValueOnce(ok(studentOverview()))
    const { wrapper } = await mountRecords()
    expect(wrapper.find('[data-testid="records-error"]').text()).toContain('服务暂时不可用')
    await wrapper.find('[data-testid="retry-records"]').trigger('click')
    await flushPromises()
    expect(bridge.student.statistics).toHaveBeenCalledTimes(2)
    expect(wrapper.find('[data-testid="records-error"]').exists()).toBe(false)
    expect(wrapper.find('[data-testid="record-course-1"]').exists()).toBe(true)

    vi.mocked(bridge.student.statistics).mockResolvedValueOnce(
      fail(401, 'AUTH_UNAUTHORIZED', '登录状态已失效')
    )
    const expired = await mountRecords()
    await flushPromises()
    expect(expired.router.currentRoute.value.name).toBe('login')
  })

  it('formats durations, positions and missing percentages explicitly', () => {
    expect(formatActiveDuration(0)).toBe('0 秒')
    expect(formatActiveDuration(45)).toBe('45 秒')
    expect(formatActiveDuration(120)).toBe('2 分')
    expect(formatActiveDuration(3661)).toBe('1 小时 1 分 1 秒')
    expect(formatPositionClock(55)).toBe('00:55')
    expect(formatPositionClock(125)).toBe('02:05')
    expect(formatStatPercent(null)).toBe('暂无')
    expect(formatStatPercent(80)).toBe('80%')
  })
})
