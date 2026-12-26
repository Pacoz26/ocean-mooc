// @vitest-environment node
import { describe, expect, it, vi } from 'vitest'
import { DesktopApiError } from '../main/api-client.js'
import { createStudentService } from '../main/student-service.js'

function sessionStore(token = 'jwt-student') {
  return {
    token,
    loadToken: vi.fn(async function (this: { token: string }) {
      return this.token
    }),
    saveToken: vi.fn(),
    clear: vi.fn(function (this: { token: string }) {
      this.token = ''
    })
  }
}

describe('desktop main student service', () => {
  it('calls student endpoints with bearer tokens and normalized query strings', async () => {
    const session = sessionStore()
    const request = vi.fn(
      async (_path: string, _options: { token?: string; method?: string } = {}) => ({ items: [] })
    )
    const service = createStudentService({
      apiClient: { request },
      sessionStore: session
    })

    await service.categories()
    await service.listCourses({
      keyword: '海洋 数据',
      categoryId: 3,
      sort: 'popular',
      page: 1,
      size: 6
    })
    await service.listCourses({ keyword: '', categoryId: null })
    await service.getCourse(9)
    await service.enroll(9)
    await service.listMyCourses({ page: 0, size: 20 })
    await service.getVideo(11)
    await service.listAttachments(9)

    expect(request.mock.calls.map((call) => call[0])).toEqual([
      '/api/v1/student/categories',
      '/api/v1/student/courses?keyword=%E6%B5%B7%E6%B4%8B+%E6%95%B0%E6%8D%AE&categoryId=3&sort=popular&page=1&size=6',
      '/api/v1/student/courses',
      '/api/v1/student/courses/9',
      '/api/v1/student/courses/9/enrollment',
      '/api/v1/student/enrollments?page=0&size=20',
      '/api/v1/student/videos/11',
      '/api/v1/student/courses/9/attachments'
    ])
    expect(request.mock.calls[0][1]).toMatchObject({ token: 'jwt-student' })
    expect(request.mock.calls[4][1]).toMatchObject({
      method: 'POST',
      token: 'jwt-student'
    })
  })

  it('calls note endpoints with request bodies and note ids', async () => {
    const session = sessionStore()
    const request = vi.fn(
      async (_path: string, _options: { token?: string; method?: string; body?: unknown } = {}) => ({ id: 1 })
    )
    const service = createStudentService({
      apiClient: { request },
      sessionStore: session
    })

    await service.listNotes({ courseId: 9, videoId: 11, keyword: '关 键', page: 0, size: 100 })
    await service.getNote(5)
    await service.getNoteByRequest('req-1')
    await service.createNote({
      requestId: 'req-1',
      courseId: 9,
      videoId: 11,
      timestampSeconds: 12,
      text: '笔记'
    })
    await service.updateNote(5, { timestampSeconds: 12, text: '改', version: 1 })
    await service.deleteNote(5)
    await service.getNotePlaybackTarget(5)

    expect(request.mock.calls.map((call) => [call[0], call[1]?.method ?? 'GET'])).toEqual([
      ['/api/v1/student/notes?courseId=9&videoId=11&keyword=%E5%85%B3+%E9%94%AE&page=0&size=100', 'GET'],
      ['/api/v1/student/notes/5', 'GET'],
      ['/api/v1/student/notes/by-request/req-1', 'GET'],
      ['/api/v1/student/notes', 'POST'],
      ['/api/v1/student/notes/5', 'PUT'],
      ['/api/v1/student/notes/5', 'DELETE'],
      ['/api/v1/student/notes/5/playback-target', 'GET']
    ])
    expect(request.mock.calls[3][1]?.body).toEqual({
      requestId: 'req-1',
      courseId: 9,
      videoId: 11,
      timestampSeconds: 12,
      text: '笔记'
    })
    expect(request.mock.calls[4][1]?.body).toEqual({
      timestampSeconds: 12,
      text: '改',
      version: 1
    })
  })

  it('calls learning session and progress endpoints', async () => {
    const session = sessionStore()
    const request = vi.fn(
      async (_path: string, _options: { token?: string; method?: string; body?: unknown } = {}) => ({})
    )
    const service = createStudentService({
      apiClient: { request },
      sessionStore: session
    })

    await service.createSession({ courseId: 9, videoId: 11 })
    await service.submitProgressEvent({
      sessionId: 71,
      sequence: 2,
      fromSeconds: 15,
      toSeconds: 30,
      positionSeconds: 30,
      activeSeconds: 15,
      playbackRate: 1
    })
    await service.getProgressEvent(71, 2)
    await service.getCourseProgress(9)

    expect(request.mock.calls.map((call) => [call[0], call[1]?.method ?? 'GET'])).toEqual([
      ['/api/v1/student/learning-sessions', 'POST'],
      ['/api/v1/student/progress-events', 'POST'],
      ['/api/v1/student/learning-sessions/71/events/2', 'GET'],
      ['/api/v1/student/courses/9/progress', 'GET']
    ])
    expect(request.mock.calls[0][1]?.body).toEqual({ courseId: 9, videoId: 11 })
    expect(request.mock.calls[1][1]?.body).toEqual({
      sessionId: 71,
      sequence: 2,
      fromSeconds: 15,
      toSeconds: 30,
      positionSeconds: 30,
      activeSeconds: 15,
      playbackRate: 1
    })
  })

  it('calls quiz and submission endpoints with request ids and query strings', async () => {
    const session = sessionStore()
    const request = vi.fn(
      async (_path: string, _options: { token?: string; method?: string; body?: unknown } = {}) => ({})
    )
    const service = createStudentService({
      apiClient: { request },
      sessionStore: session
    })

    await service.getQuiz(301)
    await service.submitQuiz(301, {
      requestId: 'req quiz/1',
      answers: [
        { questionId: 401, selectedOptionId: 'a' },
        { questionId: 402, booleanAnswer: true }
      ]
    })
    await service.listSubmissions({ courseId: 9, quizId: 301, page: 0, size: 20 })
    await service.listSubmissions({})
    await service.getSubmission(501)
    await service.getSubmissionByRequest('req quiz/1')
    await service.getStatistics()

    expect(request.mock.calls.map((call) => [call[0], call[1]?.method ?? 'GET'])).toEqual([
      ['/api/v1/student/quizzes/301', 'GET'],
      ['/api/v1/student/quizzes/301/submissions', 'POST'],
      ['/api/v1/student/submissions?courseId=9&quizId=301&page=0&size=20', 'GET'],
      ['/api/v1/student/submissions', 'GET'],
      ['/api/v1/student/submissions/501', 'GET'],
      ['/api/v1/student/submissions/by-request/req%20quiz%2F1', 'GET'],
      ['/api/v1/student/statistics', 'GET']
    ])
    expect(request.mock.calls[1][1]?.body).toEqual({
      requestId: 'req quiz/1',
      answers: [
        { questionId: 401, selectedOptionId: 'a' },
        { questionId: 402, booleanAnswer: true }
      ]
    })
    expect(request.mock.calls[0][1]).toMatchObject({ token: 'jwt-student' })
  })

  it('rejects without a stored token and clears the session on 401', async () => {
    const request = vi.fn()
    const empty = sessionStore('')
    const withoutToken = createStudentService({
      apiClient: { request },
      sessionStore: empty
    })
    await expect(withoutToken.categories()).rejects.toMatchObject({
      status: 401,
      code: 'AUTH_UNAUTHORIZED'
    })
    expect(request).not.toHaveBeenCalled()

    const expired = sessionStore('old-token')
    const failing = createStudentService({
      apiClient: {
        request: vi.fn().mockRejectedValue(
          new DesktopApiError(401, 'AUTH_UNAUTHORIZED', 'expired')
        )
      },
      sessionStore: expired
    })
    await expect(failing.listCourses()).rejects.toMatchObject({ status: 401 })
    expect(expired.clear).toHaveBeenCalledTimes(1)
  })
})
