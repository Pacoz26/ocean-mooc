const { contextBridge, ipcRenderer } = require('electron')

function cleanText(value, maxLength) {
  return typeof value === 'string' && value.length > 0 && value.length <= maxLength ? value : null
}

function cleanId(value) {
  return Number.isInteger(value) && value > 0 ? value : null
}

function cleanPage(value) {
  return Number.isInteger(value) && value >= 0 && value <= 10_000 ? value : undefined
}

function cleanSize(value) {
  return Number.isInteger(value) && value >= 1 && value <= 100 ? value : undefined
}

function cleanOptionalText(value, maxLength) {
  if (value === undefined || value === null) {
    return undefined
  }
  return typeof value === 'string' && value.length <= maxLength ? value : null
}

function cleanTimestamp(value) {
  return typeof value === 'number' && Number.isFinite(value) && value >= 0
    ? value
    : null
}

function cleanVersion(value) {
  return Number.isInteger(value) && value >= 0 ? value : null
}

function cleanRequestId(value) {
  return typeof value === 'string' && value.trim().length > 0 && value.length <= 128
    ? value
    : null
}

function cleanPositiveInt(value, max = 1_000_000_000) {
  return Number.isInteger(value) && value > 0 && value <= max ? value : null
}

function cleanNonNegativeNumber(value, max = 1_000_000) {
  return typeof value === 'number' && Number.isFinite(value) && value >= 0 && value <= max
    ? value
    : null
}

function cleanPlaybackRate(value) {
  return typeof value === 'number' && Number.isFinite(value) && value >= 0.5 && value <= 2
    ? value
    : null
}

function cleanNoteText(value) {
  return typeof value === 'string' && value.length <= 5000 ? value : null
}

function cleanAnswers(value) {
  if (!Array.isArray(value) || value.length > 100) {
    return null
  }
  return value.map((item) => {
    if (!item || typeof item !== 'object') {
      return null
    }
    const entry = { questionId: cleanId(item.questionId) }
    if (item.selectedOptionId !== undefined && item.selectedOptionId !== null) {
      entry.selectedOptionId = cleanText(item.selectedOptionId, 64)
    }
    if (item.booleanAnswer !== undefined && item.booleanAnswer !== null) {
      entry.booleanAnswer = typeof item.booleanAnswer === 'boolean' ? item.booleanAnswer : null
    }
    return entry
  })
}

const api = {
  app: {
    getInfo: () => ipcRenderer.invoke('app:info'),
    zoom: (direction) =>
      ipcRenderer.invoke(
        'app:zoom',
        ['in', 'out', 'reset'].includes(direction) ? direction : null
      )
  },
  auth: {
    login: (payload) =>
      ipcRenderer.invoke('auth:login', {
        username: cleanText(payload && payload.username, 128),
        password: cleanText(payload && payload.password, 256)
      }),
    register: (payload) =>
      ipcRenderer.invoke('auth:register', {
        username: cleanText(payload && payload.username, 128),
        email: cleanText(payload && payload.email, 256),
        password: cleanText(payload && payload.password, 256)
      }),
    me: () => ipcRenderer.invoke('auth:me'),
    restore: () => ipcRenderer.invoke('auth:restore'),
    logout: () => ipcRenderer.invoke('auth:logout')
  },
  player: {
    getConfig: () => ipcRenderer.invoke('player:config')
  },
  student: {
    categories: () => ipcRenderer.invoke('student:categories'),
    courses: (payload) =>
      ipcRenderer.invoke('student:courses', {
        keyword: cleanOptionalText(payload && payload.keyword, 100),
        categoryId: cleanId(payload && payload.categoryId),
        sort: cleanOptionalText(payload && payload.sort, 20),
        page: cleanPage(payload && payload.page),
        size: cleanSize(payload && payload.size)
      }),
    course: (courseId) => ipcRenderer.invoke('student:course', cleanId(courseId)),
    enroll: (courseId) => ipcRenderer.invoke('student:enroll', cleanId(courseId)),
    enrollments: (payload) =>
      ipcRenderer.invoke('student:enrollments', {
        page: cleanPage(payload && payload.page),
        size: cleanSize(payload && payload.size)
      }),
    video: (videoId) => ipcRenderer.invoke('student:video', cleanId(videoId)),
    attachments: (courseId) =>
      ipcRenderer.invoke('student:attachments', cleanId(courseId)),
    notes: (payload) =>
      ipcRenderer.invoke('student:notes', {
        courseId: cleanId(payload && payload.courseId),
        videoId: cleanId(payload && payload.videoId),
        keyword: cleanOptionalText(payload && payload.keyword, 100),
        page: cleanPage(payload && payload.page),
        size: cleanSize(payload && payload.size)
      }),
    note: (noteId) => ipcRenderer.invoke('student:note', cleanId(noteId)),
    noteByRequest: (requestId) =>
      ipcRenderer.invoke('student:note:byRequest', cleanRequestId(requestId)),
    createNote: (payload) =>
      ipcRenderer.invoke('student:note:create', {
        requestId: cleanRequestId(payload && payload.requestId),
        courseId: cleanId(payload && payload.courseId),
        videoId: cleanId(payload && payload.videoId),
        timestampSeconds: cleanTimestamp(payload && payload.timestampSeconds),
        text: cleanNoteText(payload && payload.text)
      }),
    updateNote: (payload) =>
      ipcRenderer.invoke('student:note:update', {
        noteId: cleanId(payload && payload.noteId),
        timestampSeconds: cleanTimestamp(payload && payload.timestampSeconds),
        text: cleanNoteText(payload && payload.text),
        version: cleanVersion(payload && payload.version)
      }),
    deleteNote: (noteId) => ipcRenderer.invoke('student:note:delete', cleanId(noteId)),
    notePlaybackTarget: (noteId) =>
      ipcRenderer.invoke('student:note:target', cleanId(noteId)),
    createLearningSession: (payload) =>
      ipcRenderer.invoke('student:session:create', {
        courseId: cleanId(payload && payload.courseId),
        videoId: cleanId(payload && payload.videoId)
      }),
    submitProgressEvent: (payload) =>
      ipcRenderer.invoke('student:progress:event', {
        sessionId: cleanId(payload && payload.sessionId),
        sequence: cleanPositiveInt(payload && payload.sequence),
        fromSeconds: cleanNonNegativeNumber(payload && payload.fromSeconds),
        toSeconds: cleanNonNegativeNumber(payload && payload.toSeconds),
        positionSeconds: cleanNonNegativeNumber(payload && payload.positionSeconds),
        activeSeconds: cleanNonNegativeNumber(payload && payload.activeSeconds, 30),
        playbackRate: cleanPlaybackRate(payload && payload.playbackRate)
      }),
    progressEvent: (sessionId, sequence) =>
      ipcRenderer.invoke(
        'student:progress:event:get',
        cleanId(sessionId),
        cleanPositiveInt(sequence)
      ),
    courseProgress: (courseId) =>
      ipcRenderer.invoke('student:progress:course', cleanId(courseId)),
    quiz: (quizId) => ipcRenderer.invoke('student:quiz:get', cleanId(quizId)),
    submitQuiz: (quizId, payload) =>
      ipcRenderer.invoke('student:quiz:submit', {
        quizId: cleanId(quizId),
        requestId: cleanRequestId(payload && payload.requestId),
        answers: cleanAnswers(payload && payload.answers)
      }),
    submissions: (payload) =>
      ipcRenderer.invoke('student:submissions', {
        courseId: cleanId(payload && payload.courseId),
        quizId: cleanId(payload && payload.quizId),
        page: cleanPage(payload && payload.page),
        size: cleanSize(payload && payload.size)
      }),
    submission: (submissionId) =>
      ipcRenderer.invoke('student:submission', cleanId(submissionId)),
    submissionByRequest: (requestId) =>
      ipcRenderer.invoke(
        'student:submission:byRequest',
        cleanRequestId(requestId)
      ),
    statistics: () => ipcRenderer.invoke('student:statistics')
  },
  system: {
    openExternal: (url) => ipcRenderer.invoke('system:openExternal', cleanText(url, 512))
  }
}

contextBridge.exposeInMainWorld('oceanApi', api)
