import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import TeacherStatisticsView from '../src/views/TeacherStatisticsView.vue'
import type { CourseDetail } from '../src/api/course'
import type { TeacherCourseStatistics, TeacherStudentRow } from '../src/api/admin'
import { authState, clearSession } from '../src/stores/auth'
import { errorResponse, okResponse } from './test-helpers'

function makeCourse(overrides: Partial<CourseDetail> = {}): CourseDetail {
  return {
    id: 101,
    courseName: '海洋大数据导论',
    coverUrl: null,
    description: null,
    categoryId: 2,
    status: 'PUBLISHED',
    version: 5,
    everPublished: true,
    firstPublishedAt: '2026-12-24T07:00:00Z',
    createdAt: '2026-12-24T05:00:00Z',
    updatedAt: '2026-12-24T07:00:00Z',
    chapters: [],
    ...overrides
  }
}

function statsFixture(overrides: Partial<TeacherCourseStatistics> = {}): TeacherCourseStatistics {
  return {
    courseId: 101,
    courseName: '海洋大数据导论',
    from: null,
    to: null,
    enrolledCount: 2,
    averageProgressPercent: 75,
    completedStudentCount: 1,
    completedRatePercent: 50,
    averageActiveSeconds: 60,
    totalActiveSeconds: 120,
    noteCount: 1,
    quizSubmissionCount: 2,
    quizSubmitterCount: 1,
    averageQuizPercent: 80,
    distribution: [
      { label: '0–60%', minPercent: 0, maxExclusive: 60, studentCount: 1, percentOfStudents: 50 },
      { label: '60–90%', minPercent: 60, maxExclusive: 90, studentCount: 0, percentOfStudents: 0 },
      { label: '90–100%', minPercent: 90, maxExclusive: null, studentCount: 1, percentOfStudents: 50 }
    ],
    chapters: [
      {
        chapterId: 201,
        title: '第一章 基础',
        sortOrder: 0,
        videoCount: 2,
        totalDurationSeconds: 120,
        averageProgressPercent: 100,
        completedStudentCount: 2,
        activeSeconds: 60
      },
      {
        chapterId: 202,
        title: '第二章 进阶',
        sortOrder: 1,
        videoCount: 1,
        totalDurationSeconds: 60,
        averageProgressPercent: 50,
        completedStudentCount: 1,
        activeSeconds: 60
      }
    ],
    quizzes: [
      {
        quizId: 301,
        chapterId: 201,
        chapterTitle: '第一章 基础',
        questionCount: 5,
        maxScore: 10,
        averageScore: 8,
        averagePercent: 80,
        submittedStudentCount: 1,
        enrolledCount: 2,
        submissionCount: 2
      }
    ],
    ...overrides
  }
}

function studentRow(overrides: Partial<TeacherStudentRow> = {}): TeacherStudentRow {
  return {
    studentId: 11,
    username: 'student-a',
    displayName: '学生甲',
    joinedAt: '2026-12-24T08:00:00Z',
    videoCount: 2,
    totalDurationSeconds: 120,
    coveredSeconds: 120,
    progressPercent: 100,
    completed: true,
    activeSeconds: 120,
    noteCount: 1,
    quizzes: [
      {
        quizId: 301,
        chapterTitle: '第一章 基础',
        bestScore: 8,
        maxScore: 10,
        bestPercent: 80,
        submissionCount: 2
      }
    ],
    videos: [
      {
        videoId: 401,
        chapterId: 201,
        title: '视频一',
        durationSeconds: 60,
        coveredSeconds: 60,
        progressPercent: 100,
        completed: true,
        activeSeconds: 60
      },
      {
        videoId: 402,
        chapterId: 201,
        title: '视频二',
        durationSeconds: 60,
        coveredSeconds: 60,
        progressPercent: 100,
        completed: true,
        activeSeconds: 60
      }
    ],
    ...overrides
  }
}

const studentB = studentRow({
  studentId: 12,
  username: 'student-b',
  displayName: '学生乙',
  coveredSeconds: 60,
  progressPercent: 50,
  completed: false,
  activeSeconds: 0,
  noteCount: 0,
  quizzes: [
    {
      quizId: 301,
      chapterTitle: '第一章 基础',
      bestScore: null,
      maxScore: 10,
      bestPercent: null,
      submissionCount: 0
    }
  ],
  videos: [
    {
      videoId: 401,
      chapterId: 201,
      title: '视频一',
      durationSeconds: 60,
      coveredSeconds: 60,
      progressPercent: 100,
      completed: true,
      activeSeconds: 0
    },
    {
      videoId: 402,
      chapterId: 201,
      title: '视频二',
      durationSeconds: 60,
      coveredSeconds: 0,
      progressPercent: 0,
      completed: false,
      activeSeconds: 0
    }
  ]
})

async function mountStats(initialPath = '/teacher/courses/101/statistics', attach = false) {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      {
        path: '/teacher/courses/:courseId/statistics',
        name: 'teacher-statistics',
        component: TeacherStatisticsView
      },
      {
        path: '/teacher/courses/:courseId',
        name: 'teacher-course-edit',
        component: { template: '<div />' }
      },
      {
        path: '/teacher/courses/:courseId/submissions',
        name: 'teacher-submissions',
        component: { template: '<div />' }
      },
      { path: '/login', name: 'login', component: { template: '<div />' } }
    ]
  })
  await router.push(initialPath)
  await router.isReady()
  const wrapper = mount(TeacherStatisticsView, {
    global: { plugins: [router] },
    attachTo: attach ? document.body : undefined
  })
  await flushPromises()
  return { wrapper, router }
}

function defaultFetch(state: {
  stats: TeacherCourseStatistics
  students: { items: TeacherStudentRow[]; totalElements: number; totalPages: number }
}) {
  return vi.fn(async (url: string, init?: RequestInit) => {
    const method = init?.method ?? 'GET'
    if (String(url).endsWith('/api/v1/teacher/courses/101') && method === 'GET') {
      return okResponse(makeCourse())
    }
    if (String(url).includes('/api/v1/teacher/courses/101/statistics')) {
      return okResponse(state.stats)
    }
    if (String(url).includes('/api/v1/teacher/courses/101/students')) {
      const parsed = new URL(String(url))
      const page = Number(parsed.searchParams.get('page') ?? 0)
      const keyword = parsed.searchParams.get('keyword')
      let items = state.students.items
      if (keyword === 'student-b') {
        items = [studentB]
      } else if (page === 1) {
        items = state.students.items.slice(-1)
      } else {
        items = state.students.items
      }
      return okResponse({
        items,
        page,
        size: 10,
        totalElements: state.students.totalElements,
        totalPages: state.students.totalPages
      })
    }
    return errorResponse(404, 'NOT_FOUND', 'not found')
  })
}

describe('TeacherStatisticsView', () => {
  beforeEach(() => {
    clearSession()
    authState.token = 'teacher-token'
    authState.sessionChecked = true
    authState.profile = {
      id: 2,
      username: 'teacher',
      email: 'teacher@oceanmooc.local',
      role: 'TEACHER',
      displayName: '教师',
      roles: ['TEACHER']
    }
  })

  afterEach(() => {
    vi.unstubAllGlobals()
    clearSession()
  })

  it('focuses the roster section when opened through the roster deep link', async () => {
    vi.stubGlobal(
      'fetch',
      defaultFetch({
        stats: statsFixture(),
        students: { items: [studentRow(), studentB], totalElements: 2, totalPages: 1 }
      })
    )
    const { wrapper } = await mountStats('/teacher/courses/101/statistics#roster', true)
    await flushPromises()
    const roster = wrapper.find('#roster').element as HTMLElement
    expect(roster.getAttribute('tabindex')).toBe('-1')
    expect(roster.getAttribute('data-testid')).toBe('statistics-roster-section')
    expect(document.activeElement).toBe(roster)
    wrapper.unmount()
  })

  it('renders hand-calculated summary, distribution, chapters, quizzes and roster details', async () => {
    const fetchMock = defaultFetch({
      stats: statsFixture(),
      students: { items: [studentRow(), studentB], totalElements: 2, totalPages: 1 }
    })
    vi.stubGlobal('fetch', fetchMock)

    const { wrapper } = await mountStats()
    expect(wrapper.find('[data-testid="stat-enrolled"]').text()).toBe('2')
    expect(wrapper.find('[data-testid="stat-avg-progress"]').text()).toBe('75%')
    expect(wrapper.find('[data-testid="stat-completed-rate"]').text()).toBe('50%')
    expect(wrapper.find('[data-testid="stat-completed-count"]').text()).toContain('达标 1 人')
    expect(wrapper.find('[data-testid="stat-avg-active"]').text()).toBe('1 分')
    expect(wrapper.find('[data-testid="stat-total-active"]').text()).toContain('2 分')
    expect(wrapper.find('[data-testid="stat-note-count"]').text()).toBe('1')
    expect(wrapper.find('[data-testid="stat-quiz-avg"]').text()).toBe('80%')
    expect(wrapper.find('[data-testid="stat-quiz-submitters"]').text()).toContain('提交学生 1 人')
    expect(wrapper.find('[data-testid="stat-quiz-submitters"]').text()).toContain('提交 2 次')

    const distribution = wrapper.find('[data-testid="statistics-distribution"]').text()
    expect(distribution).toContain('0–60%')
    expect(distribution).toContain('90–100%')
    const chapterBars = wrapper.find('[data-testid="chapter-bars"]').text()
    expect(chapterBars).toContain('第一章 基础')
    expect(chapterBars).toContain('第二章 进阶')
    expect(wrapper.find('[data-testid="chapter-bar-201"] .bar-fill').attributes('style')).toContain(
      'width: 100%'
    )
    expect(wrapper.find('[data-testid="chapter-bar-202"] .bar-fill').attributes('style')).toContain(
      'width: 50%'
    )
    const distributionBars = wrapper.find('[data-testid="distribution-bars"]').text()
    expect(distributionBars).toContain('1 人 · 50%')
    expect(
      wrapper.find('[data-testid="distribution-bar-90–100%"] .bar-fill').attributes('style')
    ).toContain('width: 50%')
    const chapters = wrapper.find('[data-testid="statistics-chapters"]').text()
    expect(chapters).toContain('第一章 基础')
    expect(chapters).toContain('第二章 进阶')
    expect(chapters).toContain('100%')
    expect(chapters).toContain('50%')
    const quizzes = wrapper.find('[data-testid="statistics-quizzes"]').text()
    expect(quizzes).toContain('第一章 基础')
    expect(quizzes).toContain('8')
    expect(quizzes).toContain('1 / 2')
    expect(quizzes).toContain('80%')

    const rowA = wrapper.find('[data-testid="roster-row-11"]').text()
    expect(rowA).toContain('学生甲')
    expect(rowA).toContain('100%')
    expect(rowA).toContain('已达标')
    expect(rowA).toContain('2 分')
    expect(rowA).toContain('8 / 10（80%）')
    expect(rowA).toContain('视频一')
    expect(rowA).toContain('视频二')
    const rowB = wrapper.find('[data-testid="roster-row-12"]').text()
    expect(rowB).toContain('学生乙')
    expect(rowB).toContain('50%')
    expect(rowB).toContain('未达标')
    expect(rowB).toContain('暂无成绩')
    expect(wrapper.find('[data-testid="statistics-scope-note"]').text()).toContain('当前快照')
    expect(wrapper.text()).not.toContain('A的笔记正文SECRET')
    expect(fetchMock.mock.calls.some((call) => String(call[0]).includes('/students?page=0&size=10'))).toBe(true)
  })

  it('applies UTC range filters, keeps summary stable on roster paging and searches the roster only', async () => {
    const fetchMock = defaultFetch({
      stats: statsFixture({ from: '2026-12-25T00:00:00Z', to: '2026-12-26T00:00:00Z' }),
      students: { items: [studentRow(), studentB], totalElements: 21, totalPages: 2 }
    })
    vi.stubGlobal('fetch', fetchMock)

    const { wrapper } = await mountStats()
    const statsCalls = () =>
      fetchMock.mock.calls.filter((call) => String(call[0]).includes('/statistics')).length
    const statsBefore = statsCalls()

    await wrapper.find('[data-testid="statistics-from"]').setValue('2026-12-26T10:00')
    await wrapper.find('[data-testid="statistics-to"]').setValue('2026-12-25T10:00')
    await wrapper.find('[data-testid="apply-statistics-filters"]').trigger('click')
    expect(wrapper.find('[data-testid="statistics-action-error"]').text()).toContain('结束时间必须晚于开始时间')
    expect(statsCalls()).toBe(statsBefore)

    await wrapper.find('[data-testid="statistics-from"]').setValue('2026-12-25T08:00')
    await wrapper.find('[data-testid="statistics-to"]').setValue('2026-12-26T08:00')
    await wrapper.find('[data-testid="apply-statistics-filters"]').trigger('click')
    await flushPromises()
    const fromIso = new Date('2026-12-25T08:00').toISOString()
    const toIso = new Date('2026-12-26T08:00').toISOString()
    const statsCall = fetchMock.mock.calls.filter((call) => String(call[0]).includes('/statistics')).at(-1)
    const statsUrl = new URL(String(statsCall?.[0]))
    expect(statsUrl.searchParams.get('from')).toBe(fromIso)
    expect(statsUrl.searchParams.get('to')).toBe(toIso)
    const studentsCall = fetchMock.mock.calls.filter((call) => String(call[0]).includes('/students')).at(-1)
    const studentsUrl = new URL(String(studentsCall?.[0]))
    expect(studentsUrl.searchParams.get('from')).toBe(fromIso)
    expect(studentsUrl.searchParams.get('to')).toBe(toIso)
    expect(studentsUrl.searchParams.get('page')).toBe('0')

    const statsAfterApply = statsCalls()
    const next = wrapper.findAll('button').find((button) => button.text().trim() === '下一页')
    expect(next).toBeDefined()
    await next!.trigger('click')
    await flushPromises()
    expect(statsCalls()).toBe(statsAfterApply)
    const lastStudentsUrl = new URL(
      String(fetchMock.mock.calls.filter((call) => String(call[0]).includes('/students')).at(-1)?.[0])
    )
    expect(lastStudentsUrl.searchParams.get('page')).toBe('1')

    await wrapper.find('[data-testid="roster-keyword"]').setValue('student-b')
    await wrapper.find('[data-testid="roster-search"]').trigger('click')
    await flushPromises()
    expect(statsCalls()).toBe(statsAfterApply)
    const searchUrl = new URL(
      String(fetchMock.mock.calls.filter((call) => String(call[0]).includes('/students')).at(-1)?.[0])
    )
    expect(searchUrl.searchParams.get('keyword')).toBe('student-b')
    expect(searchUrl.searchParams.get('page')).toBe('0')
    expect(wrapper.find('[data-testid="roster-row-12"]').exists()).toBe(true)
    expect(wrapper.find('[data-testid="roster-row-11"]').exists()).toBe(false)

    await wrapper.find('[data-testid="reset-statistics-filters"]').trigger('click')
    await flushPromises()
    const resetStatsUrl = new URL(
      String(fetchMock.mock.calls.filter((call) => String(call[0]).includes('/statistics')).at(-1)?.[0])
    )
    expect(resetStatsUrl.searchParams.get('from')).toBeNull()
  })

  it('shows 暂无 for zero enrollment and reports load errors', async () => {
    const fetchMock = defaultFetch({
      stats: statsFixture({
        enrolledCount: 0,
        averageProgressPercent: null,
        completedStudentCount: 0,
        completedRatePercent: null,
        averageActiveSeconds: null,
        totalActiveSeconds: 0,
        noteCount: 0,
        quizSubmissionCount: 0,
        quizSubmitterCount: null,
        averageQuizPercent: null,
        distribution: [
          { label: '0–60%', minPercent: 0, maxExclusive: 60, studentCount: 0, percentOfStudents: 0 },
          { label: '60–90%', minPercent: 60, maxExclusive: 90, studentCount: 0, percentOfStudents: 0 },
          { label: '90–100%', minPercent: 90, maxExclusive: null, studentCount: 0, percentOfStudents: 0 }
        ],
        chapters: [
          {
            chapterId: 201,
            title: '第一章 基础',
            sortOrder: 0,
            videoCount: 2,
            totalDurationSeconds: 120,
            averageProgressPercent: null,
            completedStudentCount: 0,
            activeSeconds: 0
          }
        ],
        quizzes: []
      }),
      students: { items: [], totalElements: 0, totalPages: 0 }
    })
    vi.stubGlobal('fetch', fetchMock)

    const { wrapper } = await mountStats()
    expect(wrapper.find('[data-testid="stat-enrolled"]').text()).toBe('0')
    expect(wrapper.find('[data-testid="stat-avg-progress"]').text()).toBe('暂无')
    expect(wrapper.find('[data-testid="stat-completed-rate"]').text()).toBe('暂无')
    expect(wrapper.find('[data-testid="stat-avg-active"]').text()).toBe('暂无')
    expect(wrapper.find('[data-testid="stat-quiz-avg"]').text()).toBe('暂无')
    expect(wrapper.find('[data-testid="chapter-bars"]').text()).toContain('暂无')
    expect(wrapper.find('[data-testid="distribution-bars"]').text()).toContain('0 人 · 0%')
    expect(wrapper.find('[data-testid="statistics-quizzes-empty"]').exists()).toBe(true)
    expect(wrapper.find('[data-testid="statistics-roster-empty"]').text()).toContain('暂无选课学生')

    vi.mocked(fetchMock).mockImplementation(async (url: string) => {
      if (String(url).endsWith('/api/v1/teacher/courses/101')) {
        return okResponse(makeCourse())
      }
      if (String(url).includes('/statistics')) {
        return errorResponse(404, 'NOT_FOUND', 'Course not found')
      }
      return okResponse({ items: [], page: 0, size: 10, totalElements: 0, totalPages: 0 })
    })
    const errorMount = await mountStats()
    expect(errorMount.wrapper.text()).toContain('课程不存在或无权查看')
  })

  it('confirms export scope, downloads CSV on success and recovers from non-CSV responses', async () => {
    let exportMode: 'ok' | 'invalid' | 'fail500' = 'ok'
    const downloads: { filename: string; href: string; blob: Blob }[] = []
    const createdBlobs: Blob[] = []
    const createDescriptor = Object.getOwnPropertyDescriptor(URL, 'createObjectURL')
    const revokeDescriptor = Object.getOwnPropertyDescriptor(URL, 'revokeObjectURL')
    Object.defineProperty(URL, 'createObjectURL', {
      value: vi.fn((blob: Blob) => {
        createdBlobs.push(blob)
        return 'blob:mock-export'
      }),
      configurable: true,
      writable: true
    })
    Object.defineProperty(URL, 'revokeObjectURL', {
      value: vi.fn(),
      configurable: true,
      writable: true
    })
    const clickSpy = vi.spyOn(HTMLElement.prototype, 'click').mockImplementation(function (
      this: HTMLElement
    ) {
      downloads.push({
        filename: this.getAttribute('download') ?? '',
        href: this.getAttribute('href') ?? '',
        blob: createdBlobs.at(-1) as Blob
      })
    })
    try {
      const fetchMock = vi.fn(async (url: string, _init?: RequestInit) => {
        const value = String(url)
        if (value.includes('/statistics/export')) {
          if (exportMode === 'invalid') {
            return okResponse({ unexpected: true })
          }
          if (exportMode === 'fail500') {
            return errorResponse(500, 'INTERNAL_ERROR', 'Internal error')
          }
          return new Response('\uFEFF课程ID,学生ID\r\n101,11\r\n101,12\r\n', {
            status: 200,
            headers: {
              'Content-Type': 'text/csv;charset=UTF-8',
              'Content-Disposition':
                'attachment; filename="course-101-students-20261224T101112Z.csv"',
              'X-Export-Rows': '2'
            }
          })
        }
        if (value.endsWith('/api/v1/teacher/courses/101')) {
          return okResponse(makeCourse())
        }
        if (value.includes('/statistics')) {
          return okResponse(statsFixture())
        }
        return okResponse({ items: [studentB], page: 0, size: 10, totalElements: 1, totalPages: 1 })
      })
      vi.stubGlobal('fetch', fetchMock)

      const { wrapper } = await mountStats()
      await wrapper.find('[data-testid="statistics-from"]').setValue('2026-12-25T08:00')
      await wrapper.find('[data-testid="statistics-to"]').setValue('2026-12-26T08:00')
      await wrapper.find('[data-testid="statistics-keyword"]').setValue('student-b')
      await wrapper.find('[data-testid="apply-statistics-filters"]').trigger('click')
      await flushPromises()

      await wrapper.find('[data-testid="export-statistics-csv"]').trigger('click')
      expect(wrapper.find('[data-testid="export-confirm"]').exists()).toBe(true)
      expect(wrapper.find('[data-testid="export-scope"]').text()).toContain('student-b')
      expect(wrapper.find('[data-testid="export-scope"]').text()).toContain('最多 5000 行')

      await wrapper.find('[data-testid="cancel-export-csv"]').trigger('click')
      expect(wrapper.find('[data-testid="export-confirm"]').exists()).toBe(false)
      expect(clickSpy).not.toHaveBeenCalled()

      await wrapper.find('[data-testid="export-statistics-csv"]').trigger('click')
      await wrapper.find('[data-testid="confirm-export-csv"]').trigger('click')
      await flushPromises()
      const exportCall = fetchMock.mock.calls.find((call) =>
        String(call[0]).includes('/statistics/export')
      )
      expect(exportCall).toBeDefined()
      const exportUrl = new URL(String(exportCall?.[0]))
      expect(exportUrl.searchParams.get('from')).toBe(new Date('2026-12-25T08:00').toISOString())
      expect(exportUrl.searchParams.get('to')).toBe(new Date('2026-12-26T08:00').toISOString())
      expect(exportUrl.searchParams.get('keyword')).toBe('student-b')
      expect(exportCall?.[1]?.headers).toMatchObject({
        Authorization: 'Bearer teacher-token',
        Accept: 'text/csv, application/json'
      })
      expect(downloads).toHaveLength(1)
      expect(downloads[0].filename).toBe('course-101-students-20261224T101112Z.csv')
      expect(downloads[0].href).toBe('blob:mock-export')
      expect(downloads[0].blob.size).toBeGreaterThan(0)
      expect(wrapper.find('[data-testid="export-notice"]').text()).toContain(
        '已导出 2 行：course-101-students-20261224T101112Z.csv'
      )
      expect(wrapper.find('[data-testid="export-confirm"]').exists()).toBe(false)

      exportMode = 'invalid'
      await wrapper.find('[data-testid="export-statistics-csv"]').trigger('click')
      await wrapper.find('[data-testid="confirm-export-csv"]').trigger('click')
      await flushPromises()
      expect(wrapper.find('[data-testid="export-error"]').text()).toContain(
        '服务器返回的不是 CSV 文件，已取消下载'
      )
      expect(downloads).toHaveLength(1)

      exportMode = 'fail500'
      await wrapper.find('[data-testid="confirm-export-csv"]').trigger('click')
      await flushPromises()
      expect(wrapper.find('[data-testid="export-error"]').text()).toContain('导出失败，请稍后重试')
      expect(downloads).toHaveLength(1)

      exportMode = 'ok'
      await wrapper.find('[data-testid="confirm-export-csv"]').trigger('click')
      await flushPromises()
      expect(downloads).toHaveLength(2)
      expect(wrapper.find('[data-testid="export-confirm"]').exists()).toBe(false)
      expect(wrapper.find('[data-testid="export-notice"]').text()).toContain('已导出 2 行')
    } finally {
      clickSpy.mockRestore()
      if (createDescriptor) {
        Object.defineProperty(URL, 'createObjectURL', createDescriptor)
      } else {
        Reflect.deleteProperty(URL, 'createObjectURL')
      }
      if (revokeDescriptor) {
        Object.defineProperty(URL, 'revokeObjectURL', revokeDescriptor)
      } else {
        Reflect.deleteProperty(URL, 'revokeObjectURL')
      }
    }
  })

  it('redirects to login on expired export token without saving a file', async () => {
    const clickSpy = vi.spyOn(HTMLElement.prototype, 'click')
    try {
      vi.stubGlobal(
        'fetch',
        vi.fn(async (url: string) => {
          const value = String(url)
          if (value.includes('/statistics/export')) {
            return errorResponse(401, 'AUTH_UNAUTHORIZED', 'Unauthorized')
          }
          if (value.endsWith('/api/v1/teacher/courses/101')) {
            return okResponse(makeCourse())
          }
          if (value.includes('/statistics')) {
            return okResponse(statsFixture())
          }
          return okResponse({ items: [studentRow()], page: 0, size: 10, totalElements: 1, totalPages: 1 })
        })
      )
      const { wrapper, router } = await mountStats()
      await wrapper.find('[data-testid="export-statistics-csv"]').trigger('click')
      await wrapper.find('[data-testid="confirm-export-csv"]').trigger('click')
      await flushPromises()
      expect(router.currentRoute.value.name).toBe('login')
      expect(router.currentRoute.value.query.reason).toBe('expired')
      expect(wrapper.find('[data-testid="export-confirm"]').exists()).toBe(false)
      expect(clickSpy).not.toHaveBeenCalled()
    } finally {
      clickSpy.mockRestore()
    }
  })
})
