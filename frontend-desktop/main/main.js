import { app, BrowserWindow, ipcMain, safeStorage, shell } from 'electron'
import path from 'node:path'
import { fileURLToPath } from 'node:url'
import { createApiClient, DesktopApiError } from './api-client.js'
import { createAuthService } from './auth-service.js'
import { createNavigationPolicy } from './navigation.js'
import { createSessionStore } from './session-store.js'
import { createStudentService } from './student-service.js'
import { applyZoomInput, nextZoomFactor } from './zoom.js'

// Windows machines with an Indirect Display Driver (AnyViewer/Oray/RDP/VDI)
// can make Electron's sandboxed GPU child exit with STATUS_BREAKPOINT
// (0x80000003) before the window appears. Upstream's working workaround is
// launching without the Chromium sandbox; the renderer loads only the local
// bundle and local API. OCEAN_DESKTOP_KEEP_SANDBOX=1 opts back into the sandbox.
if (process.platform === 'win32' && process.env.OCEAN_DESKTOP_KEEP_SANDBOX !== '1') {
  app.commandLine.appendSwitch('no-sandbox')
}

const __dirname = path.dirname(fileURLToPath(import.meta.url))
const projectRoot = path.resolve(__dirname, '..')
const devServerUrl = process.env.OCEAN_DEV_SERVER_URL ?? ''
const rendererIndexPath = path.join(projectRoot, 'dist', 'renderer', 'index.html')

const navigationPolicy = createNavigationPolicy({ devServerUrl, rendererIndexPath })

let mainWindow = null
let authService = null
let studentService = null

function readAuthorizedVideoConfig() {
  const rawUrl = (process.env.OCEAN_AUTHORIZED_VIDEO_URL ?? '').trim()
  const title = (process.env.OCEAN_AUTHORIZED_VIDEO_TITLE ?? '授权视频示例').trim()
  if (!rawUrl) {
    return { url: '', title, sourceLabel: '未配置授权视频源' }
  }
  try {
    const parsed = new URL(rawUrl)
    if (!['http:', 'https:'].includes(parsed.protocol) || parsed.username || parsed.password) {
      return { url: '', title, sourceLabel: '授权视频源格式无效' }
    }
    return {
      url: parsed.toString(),
      title,
      sourceLabel: `${parsed.protocol}//${parsed.host}${parsed.pathname}`
    }
  } catch {
    return { url: '', title, sourceLabel: '授权视频源格式无效' }
  }
}

function isAllowedDemoCertificateUrl(targetUrl) {
  if (process.env.OCEAN_ALLOW_SELF_SIGNED_DEMO !== 'true') {
    return false
  }
  const videoConfig = readAuthorizedVideoConfig()
  if (!videoConfig.url) {
    return false
  }
  try {
    const target = new URL(targetUrl)
    const configured = new URL(videoConfig.url)
    const loopback = ['localhost', '127.0.0.1', '::1']
    return (
      target.protocol === 'https:' &&
      target.origin === configured.origin &&
      loopback.includes(target.hostname)
    )
  } catch {
    return false
  }
}

function registerCertificatePolicy() {
  app.on('certificate-error', (event, _webContents, url, _error, _certificate, callback) => {
    if (isAllowedDemoCertificateUrl(url)) {
      event.preventDefault()
      callback(true)
      return
    }
    callback(false)
  })
}

function assertCredentialStrings(payload, keys) {
  if (!payload || typeof payload !== 'object') {
    throw new DesktopApiError(400, 'INVALID_INPUT', '请求参数格式不正确')
  }
  for (const key of keys) {
    const value = payload[key]
    if (typeof value !== 'string' || value.length === 0 || value.length > 256) {
      throw new DesktopApiError(400, 'INVALID_INPUT', '请求参数格式不正确')
    }
  }
}

function enforceStudentAccount(profile) {
  if (!profile?.roles?.includes('STUDENT')) {
    authService.logout()
    throw new DesktopApiError(
      403,
      'DESKTOP_STUDENT_ONLY',
      '仅学生账号可使用桌面学习端，请使用教师或管理员 Web 端'
    )
  }
  return profile
}

function toIpcResult(promise) {
  return promise.then(
    (data) => ({ ok: true, data }),
    (error) => {
      if (error instanceof DesktopApiError) {
        return {
          ok: false,
          error: {
            status: error.status,
            code: error.code,
            message: error.message,
            correlationId: error.correlationId
          }
        }
      }
      return {
        ok: false,
        error: { status: 500, code: 'INTERNAL_ERROR', message: '客户端发生未预期错误，请重试' }
      }
    }
  )
}

function requirePositiveId(value, field) {
  if (!Number.isInteger(value) || value <= 0) {
    throw new DesktopApiError(400, 'INVALID_INPUT', `${field} 格式不正确`)
  }
  return value
}

function optionalPositiveId(value, field) {
  if (value === undefined || value === null) {
    return undefined
  }
  return requirePositiveId(value, field)
}

function pageParam(value) {
  if (value === undefined || value === null) {
    return 0
  }
  if (!Number.isInteger(value) || value < 0 || value > 10_000) {
    throw new DesktopApiError(400, 'INVALID_INPUT', 'page 格式不正确')
  }
  return value
}

function sizeParam(value) {
  if (value === undefined || value === null) {
    return 20
  }
  if (!Number.isInteger(value) || value < 1 || value > 100) {
    throw new DesktopApiError(400, 'INVALID_INPUT', 'size 格式不正确')
  }
  return value
}

function optionalKeyword(value) {
  if (value === undefined || value === null) {
    return undefined
  }
  if (typeof value !== 'string' || value.length > 100) {
    throw new DesktopApiError(400, 'INVALID_INPUT', 'keyword 格式不正确')
  }
  return value
}

function optionalSort(value) {
  if (value === undefined || value === null || value === '') {
    return undefined
  }
  if (value !== 'popular' && value !== 'latest') {
    throw new DesktopApiError(400, 'INVALID_INPUT', 'sort 格式不正确')
  }
  return value
}

function noteTextParam(value) {
  if (typeof value !== 'string' || value.length > 5000) {
    throw new DesktopApiError(400, 'INVALID_INPUT', '笔记正文格式不正确')
  }
  return value
}

function timestampParam(value) {
  if (typeof value !== 'number' || !Number.isFinite(value) || value < 0 || value > 1_000_000) {
    throw new DesktopApiError(400, 'INVALID_INPUT', '时间点格式不正确')
  }
  return value
}

function versionParam(value) {
  if (!Number.isInteger(value) || value < 0) {
    throw new DesktopApiError(400, 'INVALID_INPUT', '笔记版本格式不正确')
  }
  return value
}

function requestIdParam(value) {
  if (typeof value !== 'string' || value.trim().length === 0 || value.length > 128) {
    throw new DesktopApiError(400, 'INVALID_INPUT', 'requestId 格式不正确')
  }
  return value
}

function sequenceParam(value) {
  if (!Number.isInteger(value) || value <= 0 || value > 1_000_000_000) {
    throw new DesktopApiError(400, 'INVALID_INPUT', '事件序号格式不正确')
  }
  return value
}

function progressSecondsParam(value, field, max) {
  if (
    typeof value !== 'number' ||
    !Number.isFinite(value) ||
    value < 0 ||
    value > max
  ) {
    throw new DesktopApiError(400, 'INVALID_INPUT', `${field} 格式不正确`)
  }
  return value
}

function playbackRateParam(value) {
  if (typeof value !== 'number' || !Number.isFinite(value) || value < 0.5 || value > 2) {
    throw new DesktopApiError(400, 'INVALID_INPUT', '倍速格式不正确')
  }
  return value
}

function answersParam(value) {
  if (!Array.isArray(value) || value.length > 100) {
    throw new DesktopApiError(400, 'INVALID_INPUT', '答案列表格式不正确')
  }
  return value.map((item, index) => {
    if (!item || typeof item !== 'object') {
      throw new DesktopApiError(400, 'INVALID_INPUT', `answers[${index}] 格式不正确`)
    }
    const questionId = requirePositiveId(item.questionId, `answers[${index}].questionId`)
    const hasSelected = Object.prototype.hasOwnProperty.call(item, 'selectedOptionId')
    const hasBoolean = Object.prototype.hasOwnProperty.call(item, 'booleanAnswer')
    if (hasSelected === hasBoolean) {
      throw new DesktopApiError(400, 'INVALID_INPUT', `answers[${index}] 必须且只能提供一种答案`)
    }
    if (hasSelected) {
      const selected = item.selectedOptionId
      if (typeof selected !== 'string' || selected.length === 0 || selected.length > 64) {
        throw new DesktopApiError(400, 'INVALID_INPUT', `answers[${index}].selectedOptionId 格式不正确`)
      }
      return { questionId, selectedOptionId: selected }
    }
    if (typeof item.booleanAnswer !== 'boolean') {
      throw new DesktopApiError(400, 'INVALID_INPUT', `answers[${index}].booleanAnswer 格式不正确`)
    }
    return { questionId, booleanAnswer: item.booleanAnswer }
  })
}

function registerIpcHandlers() {
  ipcMain.handle('app:info', () => ({
    ok: true,
    data: {
      name: app.getName(),
      version: app.getVersion(),
      electron: process.versions.electron,
      chrome: process.versions.chrome,
      node: process.versions.node,
      platform: process.platform,
      arch: process.arch
    }
  }))

  ipcMain.handle(
    'app:zoom',
    (_event, direction) =>
      toIpcResult(
        (async () => {
          if (!mainWindow || !['in', 'out', 'reset'].includes(direction)) {
            throw new DesktopApiError(400, 'INVALID_INPUT', '缩放方向格式不正确')
          }
          const next = nextZoomFactor(mainWindow.webContents.getZoomFactor(), direction)
          mainWindow.webContents.setZoomFactor(next)
          return { factor: next }
        })()
      )
  )

  ipcMain.handle(
    'auth:login',
    (_event, payload) =>
      toIpcResult(
        (async () => {
          assertCredentialStrings(payload, ['username', 'password'])
          const profile = await authService.login(payload.username, payload.password)
          return enforceStudentAccount(profile)
        })()
      )
  )

  ipcMain.handle(
    'auth:register',
    (_event, payload) =>
      toIpcResult(
        (async () => {
          assertCredentialStrings(payload, ['username', 'email', 'password'])
          const profile = await authService.register(
            payload.username,
            payload.email,
            payload.password
          )
          return enforceStudentAccount(profile)
        })()
      )
  )

  ipcMain.handle(
    'auth:me',
    () =>
      toIpcResult(
        (async () => enforceStudentAccount(await authService.me()))()
      )
  )

  ipcMain.handle(
    'auth:restore',
    () =>
      toIpcResult(
        (async () => {
          const profile = await authService.restore()
          if (!profile) {
            return null
          }
          return enforceStudentAccount(profile)
        })()
      )
  )

  ipcMain.handle('auth:logout', () => {
    authService.logout()
    return { ok: true, data: null }
  })

  ipcMain.handle('player:config', () => ({ ok: true, data: readAuthorizedVideoConfig() }))

  ipcMain.handle(
    'student:categories',
    () => toIpcResult(studentService.categories())
  )

  ipcMain.handle(
    'student:courses',
    (_event, payload) =>
      toIpcResult(
        (async () => {
          if (!payload || typeof payload !== 'object') {
            throw new DesktopApiError(400, 'INVALID_INPUT', '查询参数格式不正确')
          }
          return studentService.listCourses({
            keyword: optionalKeyword(payload.keyword),
            categoryId: optionalPositiveId(payload.categoryId, 'categoryId'),
            sort: optionalSort(payload.sort),
            page: pageParam(payload.page),
            size: sizeParam(payload.size)
          })
        })()
      )
  )

  ipcMain.handle(
    'student:course',
    (_event, courseId) =>
      toIpcResult(
        (async () => studentService.getCourse(requirePositiveId(courseId, 'courseId')))()
      )
  )

  ipcMain.handle(
    'student:enroll',
    (_event, courseId) =>
      toIpcResult(
        (async () => studentService.enroll(requirePositiveId(courseId, 'courseId')))()
      )
  )

  ipcMain.handle(
    'student:enrollments',
    (_event, payload) =>
      toIpcResult(
        (async () => {
          if (!payload || typeof payload !== 'object') {
            throw new DesktopApiError(400, 'INVALID_INPUT', '查询参数格式不正确')
          }
          return studentService.listMyCourses({
            page: pageParam(payload.page),
            size: sizeParam(payload.size)
          })
        })()
      )
  )

  ipcMain.handle(
    'student:video',
    (_event, videoId) =>
      toIpcResult(
        (async () => studentService.getVideo(requirePositiveId(videoId, 'videoId')))()
      )
  )

  ipcMain.handle(
    'student:attachments',
    (_event, courseId) =>
      toIpcResult(
        (async () => studentService.listAttachments(requirePositiveId(courseId, 'courseId')))()
      )
  )

  ipcMain.handle(
    'student:notes',
    (_event, payload) =>
      toIpcResult(
        (async () => {
          if (!payload || typeof payload !== 'object') {
            throw new DesktopApiError(400, 'INVALID_INPUT', '查询参数格式不正确')
          }
          return studentService.listNotes({
            courseId: requirePositiveId(payload.courseId, 'courseId'),
            videoId: optionalPositiveId(payload.videoId, 'videoId'),
            keyword: optionalKeyword(payload.keyword),
            page: pageParam(payload.page),
            size: sizeParam(payload.size)
          })
        })()
      )
  )

  ipcMain.handle(
    'student:note',
    (_event, noteId) =>
      toIpcResult(
        (async () => studentService.getNote(requirePositiveId(noteId, 'noteId')))()
      )
  )

  ipcMain.handle(
    'student:note:byRequest',
    (_event, requestId) =>
      toIpcResult(
        (async () => studentService.getNoteByRequest(requestIdParam(requestId)))()
      )
  )

  ipcMain.handle(
    'student:note:create',
    (_event, payload) =>
      toIpcResult(
        (async () => {
          if (!payload || typeof payload !== 'object') {
            throw new DesktopApiError(400, 'INVALID_INPUT', '笔记参数格式不正确')
          }
          return studentService.createNote({
            requestId: requestIdParam(payload.requestId),
            courseId: requirePositiveId(payload.courseId, 'courseId'),
            videoId: requirePositiveId(payload.videoId, 'videoId'),
            timestampSeconds: timestampParam(payload.timestampSeconds),
            text: noteTextParam(payload.text)
          })
        })()
      )
  )

  ipcMain.handle(
    'student:note:update',
    (_event, payload) =>
      toIpcResult(
        (async () => {
          if (!payload || typeof payload !== 'object') {
            throw new DesktopApiError(400, 'INVALID_INPUT', '笔记参数格式不正确')
          }
          return studentService.updateNote(
            requirePositiveId(payload.noteId, 'noteId'),
            {
              timestampSeconds: timestampParam(payload.timestampSeconds),
              text: noteTextParam(payload.text),
              version: versionParam(payload.version)
            }
          )
        })()
      )
  )

  ipcMain.handle(
    'student:note:delete',
    (_event, noteId) =>
      toIpcResult(
        (async () => studentService.deleteNote(requirePositiveId(noteId, 'noteId')))()
      )
  )

  ipcMain.handle(
    'student:note:target',
    (_event, noteId) =>
      toIpcResult(
        (async () => studentService.getNotePlaybackTarget(
                requirePositiveId(noteId, 'noteId')
        ))()
      )
  )

  ipcMain.handle(
    'student:session:create',
    (_event, payload) =>
      toIpcResult(
        (async () => {
          if (!payload || typeof payload !== 'object') {
            throw new DesktopApiError(400, 'INVALID_INPUT', '学习会话参数格式不正确')
          }
          return studentService.createSession({
            courseId: requirePositiveId(payload.courseId, 'courseId'),
            videoId: requirePositiveId(payload.videoId, 'videoId')
          })
        })()
      )
  )

  ipcMain.handle(
    'student:progress:event',
    (_event, payload) =>
      toIpcResult(
        (async () => {
          if (!payload || typeof payload !== 'object') {
            throw new DesktopApiError(400, 'INVALID_INPUT', '进度事件参数格式不正确')
          }
          return studentService.submitProgressEvent({
            sessionId: requirePositiveId(payload.sessionId, 'sessionId'),
            sequence: sequenceParam(payload.sequence),
            fromSeconds: progressSecondsParam(payload.fromSeconds, 'fromSeconds', 1_000_000),
            toSeconds: progressSecondsParam(payload.toSeconds, 'toSeconds', 1_000_000),
            positionSeconds: progressSecondsParam(
              payload.positionSeconds,
              'positionSeconds',
              1_000_000
            ),
            activeSeconds: progressSecondsParam(payload.activeSeconds, 'activeSeconds', 30),
            playbackRate: playbackRateParam(payload.playbackRate)
          })
        })()
      )
  )

  ipcMain.handle(
    'student:progress:event:get',
    (_event, sessionId, sequence) =>
      toIpcResult(
        (async () => studentService.getProgressEvent(
          requirePositiveId(sessionId, 'sessionId'),
          sequenceParam(sequence)
        ))()
      )
  )

  ipcMain.handle(
    'student:progress:course',
    (_event, courseId) =>
      toIpcResult(
        (async () => studentService.getCourseProgress(
          requirePositiveId(courseId, 'courseId')
        ))()
      )
  )

  ipcMain.handle(
    'student:quiz:get',
    (_event, quizId) =>
      toIpcResult(
        (async () => studentService.getQuiz(requirePositiveId(quizId, 'quizId')))()
      )
  )

  ipcMain.handle(
    'student:quiz:submit',
    (_event, payload) =>
      toIpcResult(
        (async () => {
          if (!payload || typeof payload !== 'object') {
            throw new DesktopApiError(400, 'INVALID_INPUT', '交卷参数格式不正确')
          }
          return studentService.submitQuiz(requirePositiveId(payload.quizId, 'quizId'), {
            requestId: requestIdParam(payload.requestId),
            answers: answersParam(payload.answers)
          })
        })()
      )
  )

  ipcMain.handle(
    'student:submissions',
    (_event, payload) =>
      toIpcResult(
        (async () => {
          if (!payload || typeof payload !== 'object') {
            throw new DesktopApiError(400, 'INVALID_INPUT', '查询参数格式不正确')
          }
          return studentService.listSubmissions({
            courseId: optionalPositiveId(payload.courseId, 'courseId'),
            quizId: optionalPositiveId(payload.quizId, 'quizId'),
            page: pageParam(payload.page),
            size: sizeParam(payload.size)
          })
        })()
      )
  )

  ipcMain.handle(
    'student:submission',
    (_event, submissionId) =>
      toIpcResult(
        (async () => studentService.getSubmission(
          requirePositiveId(submissionId, 'submissionId')
        ))()
      )
  )

  ipcMain.handle(
    'student:submission:byRequest',
    (_event, requestId) =>
      toIpcResult(
        (async () => studentService.getSubmissionByRequest(requestIdParam(requestId)))()
      )
  )

  ipcMain.handle(
    'student:statistics',
    () => toIpcResult(studentService.getStatistics())
  )

  ipcMain.handle(
    'system:openExternal',
    (_event, rawUrl) =>
      toIpcResult(
        (async () => {
          if (typeof rawUrl !== 'string' || rawUrl.length === 0 || rawUrl.length > 512) {
            throw new DesktopApiError(400, 'INVALID_INPUT', '链接格式不正确')
          }
          let parsed
          try {
            parsed = new URL(rawUrl)
          } catch {
            throw new DesktopApiError(400, 'INVALID_INPUT', '链接格式不正确')
          }
          if (
            !['http:', 'https:'].includes(parsed.protocol) ||
            parsed.username ||
            parsed.password
          ) {
            throw new DesktopApiError(400, 'INVALID_INPUT', '仅支持打开 http/https 链接')
          }
          await shell.openExternal(parsed.toString())
          return true
        })()
      )
  )
}

function createMainWindow() {
  const window = new BrowserWindow({
    width: 1180,
    height: 800,
    minWidth: 960,
    minHeight: 640,
    title: '海大 MOOC 学生端',
    autoHideMenuBar: true,
    webPreferences: {
      preload: path.join(projectRoot, 'preload', 'preload.cjs'),
      contextIsolation: true,
      nodeIntegration: false,
      sandbox: true,
      webSecurity: true,
      allowRunningInsecureContent: false
    }
  })

  window.webContents.setWindowOpenHandler(({ url }) => {
    console.warn('Blocked window open:', url)
    return { action: 'deny' }
  })

  window.webContents.on('will-navigate', (event, url) => {
    if (!navigationPolicy.isAllowed(url)) {
      event.preventDefault()
      console.warn('Blocked navigation:', url)
    }
  })

  window.webContents.on('will-redirect', (event, url) => {
    if (!navigationPolicy.isAllowed(url)) {
      event.preventDefault()
      console.warn('Blocked navigation:', url)
    }
  })

  window.webContents.on('before-input-event', (event, input) => {
    if (input.type !== 'keyDown') {
      return
    }
    const factor = applyZoomInput(window, input)
    if (factor !== null) {
      event.preventDefault()
    }
  })

  if (devServerUrl) {
    window.loadURL(devServerUrl)
  } else {
    window.loadFile(rendererIndexPath)
  }

  window.on('closed', () => {
    mainWindow = null
  })

  return window
}

const gotLock = app.requestSingleInstanceLock()
if (!gotLock) {
  app.quit()
} else {
  app.on('second-instance', () => {
    if (mainWindow) {
      if (mainWindow.isMinimized()) {
        mainWindow.restore()
      }
      mainWindow.focus()
    }
  })

  app.whenReady().then(() => {
    const apiClient = createApiClient({
      baseUrl: process.env.OCEAN_API_BASE_URL ?? 'http://localhost:8080'
    })
    const sessionStore = createSessionStore({
      filePath: path.join(app.getPath('userData'), 'session.json'),
      safeStorage
    })
    authService = createAuthService({ apiClient, sessionStore })
    studentService = createStudentService({ apiClient, sessionStore })
    registerCertificatePolicy()
    registerIpcHandlers()
    console.log('API origin:', apiClient.baseUrl.origin)
    const videoConfig = readAuthorizedVideoConfig()
    console.log('Authorized video source:', videoConfig.url ? videoConfig.sourceLabel : '(not configured)')
    mainWindow = createMainWindow()

    app.on('activate', () => {
      if (BrowserWindow.getAllWindows().length === 0) {
        mainWindow = createMainWindow()
      }
    })
  })

  app.on('window-all-closed', () => {
    if (process.platform !== 'darwin') {
      app.quit()
    }
  })
}

