import { DesktopApiError } from './api-client.js'

function queryString(params) {
  const query = new URLSearchParams()
  for (const [key, value] of Object.entries(params)) {
    if (value !== undefined && value !== null && value !== '') {
      query.set(key, String(value))
    }
  }
  const encoded = query.toString()
  return encoded ? `?${encoded}` : ''
}

export function createStudentService({ apiClient, sessionStore }) {
  async function authenticated(path, options = {}) {
    const token = await sessionStore.loadToken()
    if (!token) {
      throw new DesktopApiError(401, 'AUTH_UNAUTHORIZED', '请先登录')
    }
    try {
      return await apiClient.request(path, { ...options, token })
    } catch (error) {
      if (error instanceof DesktopApiError && error.status === 401) {
        sessionStore.clear()
      }
      throw error
    }
  }

  return {
    categories() {
      return authenticated('/api/v1/student/categories')
    },
    listCourses(params = {}) {
      return authenticated(`/api/v1/student/courses${queryString({
        keyword: params.keyword,
        categoryId: params.categoryId,
        sort: params.sort,
        page: params.page,
        size: params.size
      })}`)
    },
    getCourse(courseId) {
      return authenticated(`/api/v1/student/courses/${courseId}`)
    },
    enroll(courseId) {
      return authenticated(`/api/v1/student/courses/${courseId}/enrollment`, {
        method: 'POST'
      })
    },
    listMyCourses(params = {}) {
      return authenticated(`/api/v1/student/enrollments${queryString({
        page: params.page,
        size: params.size
      })}`)
    },
    getVideo(videoId) {
      return authenticated(`/api/v1/student/videos/${videoId}`)
    },
    listAttachments(courseId) {
      return authenticated(`/api/v1/student/courses/${courseId}/attachments`)
    },
    listNotes(params = {}) {
      return authenticated(`/api/v1/student/notes${queryString({
        courseId: params.courseId,
        videoId: params.videoId,
        keyword: params.keyword,
        page: params.page,
        size: params.size
      })}`)
    },
    getNote(noteId) {
      return authenticated(`/api/v1/student/notes/${noteId}`)
    },
    getNoteByRequest(requestId) {
      return authenticated(`/api/v1/student/notes/by-request/${encodeURIComponent(requestId)}`)
    },
    createNote(body) {
      return authenticated('/api/v1/student/notes', { method: 'POST', body })
    },
    updateNote(noteId, body) {
      return authenticated(`/api/v1/student/notes/${noteId}`, { method: 'PUT', body })
    },
    deleteNote(noteId) {
      return authenticated(`/api/v1/student/notes/${noteId}`, { method: 'DELETE' })
    },
    getNotePlaybackTarget(noteId) {
      return authenticated(`/api/v1/student/notes/${noteId}/playback-target`)
    },
    createSession(body) {
      return authenticated('/api/v1/student/learning-sessions', { method: 'POST', body })
    },
    submitProgressEvent(body) {
      return authenticated('/api/v1/student/progress-events', { method: 'POST', body })
    },
    getProgressEvent(sessionId, sequence) {
      return authenticated(
        `/api/v1/student/learning-sessions/${sessionId}/events/${sequence}`
      )
    },
    getCourseProgress(courseId) {
      return authenticated(`/api/v1/student/courses/${courseId}/progress`)
    },
    getQuiz(quizId) {
      return authenticated(`/api/v1/student/quizzes/${quizId}`)
    },
    submitQuiz(quizId, body) {
      return authenticated(`/api/v1/student/quizzes/${quizId}/submissions`, {
        method: 'POST',
        body
      })
    },
    listSubmissions(params = {}) {
      return authenticated(`/api/v1/student/submissions${queryString({
        courseId: params.courseId,
        quizId: params.quizId,
        page: params.page,
        size: params.size
      })}`)
    },
    getSubmission(submissionId) {
      return authenticated(`/api/v1/student/submissions/${submissionId}`)
    },
    getSubmissionByRequest(requestId) {
      return authenticated(
        `/api/v1/student/submissions/by-request/${encodeURIComponent(requestId)}`
      )
    },
    getStatistics() {
      return authenticated('/api/v1/student/statistics')
    }
  }
}
