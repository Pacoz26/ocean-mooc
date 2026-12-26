import { vi } from 'vitest'
import type {
  AppInfo,
  BridgeResult,
  CourseProgressView,
  OceanApi,
  PageResult,
  ProgressEventReceipt,
  ProgressSession,
  QuizSubmissionResult,
  QuizSubmissionSummary,
  StudentAttachmentAccess,
  StudentCategory,
  StudentCourseDetail,
  StudentCourseStat,
  StudentCourseSummary,
  StudentEnrollmentResult,
  StudentMyCourse,
  StudentOverview,
  StudentQuizView
} from '../renderer/src/api'

export function ok<T>(data: T): BridgeResult<T> {
  return { ok: true, data }
}

export function fail<T>(
  status: number,
  code: string,
  message: string
): BridgeResult<T> {
  return { ok: false, error: { status, code, message } }
}

export const studentProfile = {
  id: 1,
  username: 'student',
  email: 'student@oceanmooc.local',
  role: 'STUDENT' as const,
  displayName: '学生甲',
  roles: ['STUDENT' as const]
}

export const appInfo: AppInfo = {
  name: 'ocean-mooc-desktop',
  version: '0.1.0',
  electron: '45.8.2',
  chrome: '156.0.8078.159',
  node: '24.24.0',
  platform: 'win32',
  arch: 'x64'
}

export function category(id: number, name: string, parentId: number | null = null): StudentCategory {
  return { id, name, parentId, sortOrder: id }
}

export function courseSummary(overrides: Partial<StudentCourseSummary> = {}): StudentCourseSummary {
  return {
    id: 1,
    courseName: '海洋数据科学',
    teacherName: '张老师',
    teacherUsername: 'teacher-zhang',
    categoryId: 2,
    categoryName: '海洋数据',
    coverUrl: null,
    enrolled: false,
    enrolledCount: 0,
    firstPublishedAt: '2026-12-24T07:00:00Z',
    ...overrides
  }
}

export function courseDetail(overrides: Partial<StudentCourseDetail> = {}): StudentCourseDetail {
  return {
    id: 1,
    courseName: '海洋数据科学',
    teacherName: '张老师',
    teacherUsername: 'teacher-zhang',
    categoryId: 2,
    categoryName: '海洋数据',
    coverUrl: null,
    description: '课程简介',
    enrolled: false,
    enrolledCount: 0,
    firstPublishedAt: '2026-12-24T07:00:00Z',
    chapterCount: 1,
    videoCount: 1,
    totalDurationSeconds: 60,
    chapters: [
      {
        id: 10,
        title: '第一章',
        sortOrder: 0,
        videos: [{ id: 100, title: '视频一', durationSeconds: 60, sortOrder: 0 }],
        quizId: null
      }
    ],
    ...overrides
  }
}

export function enrollmentResult(overrides: Partial<StudentEnrollmentResult> = {}): StudentEnrollmentResult {
  return {
    id: 5,
    studentId: 1,
    courseId: 1,
    joinedAt: '2026-12-24T08:00:00Z',
    ...overrides
  }
}

export function myCourse(overrides: Partial<StudentMyCourse> = {}): StudentMyCourse {
  return {
    courseId: 1,
    courseName: '海洋数据科学',
    teacherName: '张老师',
    categoryId: 2,
    categoryName: '海洋数据',
    coverUrl: null,
    status: 'PUBLISHED',
    available: true,
    joinedAt: '2026-12-24T08:00:00Z',
    ...overrides
  }
}

export function attachment(overrides: Partial<StudentAttachmentAccess> = {}): StudentAttachmentAccess {
  return {
    id: 20,
    chapterId: 10,
    chapterTitle: '第一章',
    name: '第一章课件',
    url: 'https://example.com/slides.pdf',
    resourceStatus: 'VALID',
    sortOrder: 0,
    ...overrides
  }
}

export function emptyPage<T>(): PageResult<T> {
  return { items: [], page: 0, size: 20, totalElements: 0, totalPages: 0 }
}

export function courseProgress(overrides: Partial<CourseProgressView> = {}): CourseProgressView {
  return {
    courseId: 1,
    courseName: '海洋数据科学',
    videoCount: 1,
    totalDurationSeconds: 60,
    coveredSeconds: 0,
    progressPercent: 0,
    completed: false,
    activeSeconds: 0,
    completionThresholdPercent: 90,
    videos: [
      {
        videoId: 101,
        chapterId: 10,
        title: '视频一',
        durationSeconds: 60,
        coveredSeconds: 0,
        progressPercent: 0,
        completed: false,
        lastPositionSeconds: 0,
        activeSeconds: 0,
        updatedAt: null
      }
    ],
    ...overrides
  }
}

export function sessionResponse(overrides: Partial<ProgressSession> = {}): ProgressSession {
  return {
    sessionId: 71,
    courseId: 1,
    videoId: 101,
    status: 'ACTIVE',
    createdAt: '2026-12-24T08:00:00Z',
    lastActivityAt: '2026-12-24T08:00:00Z',
    expiresAt: '2026-12-24T08:10:00Z',
    ...overrides
  }
}

export function quizView(overrides: Partial<StudentQuizView> = {}): StudentQuizView {
  return {
    quizId: 301,
    courseId: 1,
    chapterId: 10,
    chapterTitle: '第一章',
    courseName: '海洋数据科学',
    openAt: '2026-12-24T10:00:00Z',
    closeAt: '2026-12-24T11:00:00Z',
    serverTime: '2026-12-24T10:05:00Z',
    questions: [
      {
        questionId: 401,
        type: 'SINGLE',
        stem: '海温升高时声速如何变化？',
        score: 4.5,
        options: [
          { optionId: 'a', text: '减小' },
          { optionId: 'b', text: '增大' },
          { optionId: 'c', text: '不变' }
        ]
      },
      {
        questionId: 402,
        type: 'TRUE_FALSE',
        stem: '海水盐度会影响声速。',
        score: 2.5,
        options: []
      },
      {
        questionId: 403,
        type: 'SINGLE',
        stem: '采集数据前应先做什么？',
        score: 3,
        options: [
          { optionId: 'x', text: '校准传感器' },
          { optionId: 'y', text: '直接删除' }
        ]
      }
    ],
    ...overrides
  }
}

export function studentCourseStat(
  overrides: Partial<StudentCourseStat> = {}
): StudentCourseStat {
  return {
    courseId: 1,
    courseName: '海洋数据科学',
    teacherName: '张老师',
    status: 'PUBLISHED',
    available: true,
    joinedAt: '2026-12-24T08:00:00Z',
    chapterCount: 1,
    videoCount: 2,
    totalDurationSeconds: 120,
    coveredSeconds: 120,
    progressPercent: 100,
    completed: true,
    activeSeconds: 120,
    resume: {
      videoId: 402,
      chapterId: 10,
      videoTitle: '视频二',
      positionSeconds: 55,
      updatedAt: '2026-12-24T10:20:00Z'
    },
    quizzes: [
      {
        quizId: 301,
        chapterId: 10,
        chapterTitle: '第一章',
        maxScore: 10,
        submissionCount: 2,
        bestScore: 8,
        bestPercent: 80,
        lastSubmittedAt: '2026-12-24T10:06:00Z'
      }
    ],
    noteCount: 3,
    ...overrides
  }
}

export function studentOverview(overrides: Partial<StudentOverview> = {}): StudentOverview {
  const courses = overrides.courses ?? [studentCourseStat()]
  return {
    studentId: 1,
    username: 'student',
    displayName: '学生甲',
    totalActiveSeconds: courses.reduce((sum, item) => sum + item.activeSeconds, 0),
    enrolledCourseCount: courses.length,
    completedCourseCount: courses.filter((item) => item.completed).length,
    totalCoveredSeconds: courses.reduce((sum, item) => sum + item.coveredSeconds, 0),
    totalCourseDurationSeconds: courses.reduce((sum, item) => sum + item.totalDurationSeconds, 0),
    ...overrides,
    courses
  }
}

export function submissionResult(
  overrides: Partial<QuizSubmissionResult> = {}
): QuizSubmissionResult {
  return {
    submissionId: 501,
    quizId: 301,
    courseId: 1,
    chapterId: 10,
    chapterTitle: '第一章',
    studentId: 1,
    studentUsername: 'student',
    studentName: '学生甲',
    requestId: 'req-quiz-1',
    attemptNumber: 2,
    submittedAt: '2026-12-24T10:06:00Z',
    score: 2.5,
    maxScore: 10,
    answers: [
      {
        questionId: 401,
        type: 'SINGLE',
        stem: '海温升高时声速如何变化？',
        explanation: '温度升高时声速增大。',
        score: 4.5,
        earnedScore: 0,
        correct: false,
        selectedOptionId: 'a',
        booleanAnswer: null,
        correctOptionId: 'b',
        correctBoolean: null,
        options: [
          { optionId: 'a', text: '减小', correct: false },
          { optionId: 'b', text: '增大', correct: true },
          { optionId: 'c', text: '不变', correct: false }
        ]
      },
      {
        questionId: 402,
        type: 'TRUE_FALSE',
        stem: '海水盐度会影响声速。',
        explanation: '盐度变化会改变声速。',
        score: 2.5,
        earnedScore: 2.5,
        correct: true,
        selectedOptionId: null,
        booleanAnswer: true,
        correctOptionId: null,
        correctBoolean: true,
        options: []
      }
    ],
    ...overrides
  }
}

export function submissionSummary(
  overrides: Partial<QuizSubmissionSummary> = {}
): QuizSubmissionSummary {
  return {
    submissionId: 501,
    quizId: 301,
    courseId: 1,
    chapterId: 10,
    chapterTitle: '第一章',
    studentId: 1,
    studentUsername: 'student',
    studentName: '学生甲',
    requestId: 'req-quiz-1',
    attemptNumber: 2,
    submittedAt: '2026-12-24T10:06:00Z',
    score: 2.5,
    maxScore: 10,
    ...overrides
  }
}

export function eventReceipt(
  overrides: Partial<ProgressEventReceipt> = {}
): ProgressEventReceipt {
  return {
    eventId: 81,
    sessionId: 71,
    courseId: 1,
    videoId: 101,
    sequence: 1,
    fromSeconds: 0,
    toSeconds: 15,
    positionSeconds: 15,
    activeSeconds: 15,
    playbackRate: 1,
    receivedAt: '2026-12-24T08:00:15Z',
    replayed: false,
    ...overrides
  }
}

export function installBridge(overrides: Partial<OceanApi> = {}): OceanApi {
  const bridge: OceanApi = {
    app: { getInfo: vi.fn().mockResolvedValue(ok(appInfo)) },
    auth: {
      login: vi.fn().mockResolvedValue(ok(studentProfile)),
      register: vi.fn().mockResolvedValue(ok(studentProfile)),
      me: vi.fn().mockResolvedValue(ok(studentProfile)),
      restore: vi.fn().mockResolvedValue(ok(studentProfile)),
      logout: vi.fn().mockResolvedValue(ok(null))
    },
    player: {
      getConfig: vi.fn().mockResolvedValue(
        ok({ url: '', title: '授权视频', sourceLabel: '未配置授权视频源' })
      )
    },
    student: {
      categories: vi.fn().mockResolvedValue(ok([])),
      courses: vi.fn().mockResolvedValue(ok(emptyPage<StudentCourseSummary>())),
      course: vi.fn().mockResolvedValue(ok(courseDetail())),
      enroll: vi.fn().mockResolvedValue(ok(enrollmentResult())),
      enrollments: vi.fn().mockResolvedValue(ok(emptyPage<StudentMyCourse>())),
      video: vi.fn(),
      attachments: vi.fn().mockResolvedValue(ok([])),
      notes: vi.fn().mockResolvedValue(ok(emptyPage())),
      note: vi.fn(),
      noteByRequest: vi.fn(),
      createNote: vi.fn(),
      updateNote: vi.fn(),
      deleteNote: vi.fn().mockResolvedValue(ok(null)),
      notePlaybackTarget: vi.fn(),
      createLearningSession: vi.fn().mockResolvedValue(ok(sessionResponse())),
      submitProgressEvent: vi.fn().mockResolvedValue(ok(eventReceipt())),
      progressEvent: vi.fn().mockResolvedValue(ok(eventReceipt({ replayed: true }))),
      courseProgress: vi.fn().mockResolvedValue(ok(courseProgress())),
      quiz: vi.fn().mockResolvedValue(ok(quizView())),
      submitQuiz: vi.fn().mockResolvedValue(ok(submissionResult())),
      submissions: vi.fn().mockResolvedValue(ok(emptyPage())),
      submission: vi.fn().mockResolvedValue(ok(submissionResult())),
      submissionByRequest: vi.fn().mockResolvedValue(ok(submissionResult())),
      statistics: vi.fn().mockResolvedValue(ok(studentOverview()))
    },
    system: {
      openExternal: vi.fn().mockResolvedValue(ok(true))
    },
    ...overrides
  }
  window.oceanApi = bridge
  return bridge
}
