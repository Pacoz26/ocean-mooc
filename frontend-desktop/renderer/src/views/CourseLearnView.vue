<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import {
  openExternal,
  studentAttachments,
  studentCourse,
  studentCourseProgress,
  studentCreateLearningSession,
  studentCreateNote,
  studentDeleteNote,
  studentNoteByRequest,
  studentNotePlaybackTarget,
  studentNotes,
  studentProgressEvent,
  studentSubmitProgressEvent,
  studentUpdateNote,
  studentVideo,
  type CourseProgressView,
  type StudentAttachmentAccess,
  type StudentCourseDetail,
  type StudentNote,
  type StudentVideoAccess
} from '../api'
import { formatNoteTime, MAX_NOTE_TEXT_LENGTH, newRequestId, validateNoteText } from '../note'
import {
  loadAccountRecovery,
  removePendingEvent,
  removePendingNote,
  upsertPendingEvent,
  upsertPendingNote,
  type PendingProgressEvent,
  type RecoveryEntry
} from '../recoveryCache'
import {
  buildEventPayload,
  isUnconfirmedError,
  mapProgressError,
  registerLearningFlushHandler,
  SerialQueue,
  type LearningSessionRef
} from '../progressSync'
import { desktopState } from '../store'
import { isSessionExpired, mapNoteError, mapStudentError } from '../studentErrors'

interface VideoItem {
  id: number
  title: string
  durationSeconds: number
  chapterId: number
  chapterTitle: string
}

interface NoteDraft {
  mode: 'create' | 'edit'
  noteId?: number
  videoId: number
  timestampSeconds: number
  text: string
  version?: number
}

type SeekSource = 'note' | 'resume' | 'manual'
type SyncStatus = 'idle' | 'syncing' | 'synced' | 'pending' | 'error'

interface PendingSeek {
  videoId: number
  timestamp: number
  source: SeekSource
  noteId?: number
}

interface ActiveSegment {
  videoId: number
  fromSeconds: number
  rate: number
  session: LearningSessionRef
}

const route = useRoute()
const router = useRouter()
const courseId = computed(() => Number(route.params.courseId))
const profile = computed(() => desktopState.profile)
const videoEl = ref<HTMLVideoElement | null>(null)
const videoBox = ref<HTMLElement | null>(null)
const chapterPanel = ref<HTMLElement | null>(null)

const course = ref<StudentCourseDetail | null>(null)
const loadingCourse = ref(false)
const courseError = ref('')
const attachments = ref<StudentAttachmentAccess[]>([])
const attachmentsError = ref('')

const selectedVideoId = ref<number | null>(null)
const media = ref<StudentVideoAccess | null>(null)
const mediaLoading = ref(false)
const mediaError = ref('')
const playMessage = ref('')
const metadataReady = ref(false)
const buffering = ref(false)
const currentTime = ref(0)
const duration = ref(0)
const playbackRate = ref(1)
const paused = ref(true)
let mediaSequence = 0
let courseSequence = 0
let attachmentSequence = 0

const notes = ref<StudentNote[]>([])
const notesLoading = ref(false)
const notesError = ref('')
const noteKeyword = ref('')
const filterVideoId = ref<number | null>(null)
const noteMessage = ref('')
const noteError = ref('')
const savingNote = ref(false)
const draft = ref<NoteDraft | null>(null)
const conflictNeedsRefresh = ref(false)
const pendingDeleteId = ref<number | null>(null)
let noteSequence = 0

const courseProgress = ref<CourseProgressView | null>(null)
const progressLoading = ref(false)
const progressError = ref('')
const syncStatus = ref<SyncStatus>('idle')
const syncMessage = ref('等待播放后创建学习会话')
const recoveryEntries = ref<RecoveryEntry[]>([])
const recoveryBusy = ref(false)
const recoveryMessage = ref('')
const recoveryError = ref('')
const pendingSeek = ref<PendingSeek | null>(null)
const seekMessage = ref('')
const seekError = ref('')
const seekingNoteId = ref<number | null>(null)
const failedSeekNoteId = ref<number | null>(null)
const activeNoteId = ref<number | null>(null)
const syncQueue = new SerialQueue()
let activeSegment: ActiveSegment | null = null
let currentLearningSession: LearningSessionRef | null = null
let syncBlocked = false
let seekSequence = 0
let progressPromise: Promise<void> = Promise.resolve()

const videos = computed<VideoItem[]>(() => {
  const result: VideoItem[] = []
  for (const chapter of course.value?.chapters ?? []) {
    for (const video of chapter.videos) {
      result.push({
        id: video.id,
        title: video.title,
        durationSeconds: video.durationSeconds,
        chapterId: chapter.id,
        chapterTitle: chapter.title
      })
    }
  }
  return result
})
const selectedVideo = computed(
  () => videos.value.find((video) => video.id === selectedVideoId.value) ?? null
)
const draftVideoTitle = computed(() => {
  if (!draft.value) {
    return ''
  }
  return (
    videos.value.find((video) => video.id === draft.value?.videoId)?.title ??
    notes.value.find((note) => note.videoId === draft.value?.videoId)?.videoTitle ??
    `视频 #${draft.value.videoId}`
  )
})
const selectedVideoProgress = computed(
  () =>
    courseProgress.value?.videos.find((video) => video.videoId === selectedVideoId.value) ??
    null
)
function clampedPercent(value: number | null | undefined): string {
  const numeric = Number(value)
  const safe = Number.isFinite(numeric) ? Math.min(Math.max(numeric, 0), 100) : 0
  return `${safe}%`
}

const syncStatusText = computed(() => {
  if (syncStatus.value === 'syncing') {
    return '正在同步学习进度…'
  }
  if (syncStatus.value === 'synced') {
    return syncMessage.value || '进度已同步'
  }
  return syncMessage.value
})

function stopVideo(): void {
  const video = videoEl.value
  if (!video) {
    return
  }
  video.pause()
  video.removeAttribute('src')
  video.load?.()
}

function resetMediaState(): void {
  metadataReady.value = false
  buffering.value = false
  currentTime.value = 0
  duration.value = 0
  paused.value = true
  playbackRate.value = 1
  playMessage.value = ''
}

async function loadCourse(): Promise<void> {
  const current = ++courseSequence
  loadingCourse.value = true
  courseError.value = ''
  if (!Number.isInteger(courseId.value) || courseId.value <= 0) {
    loadingCourse.value = false
    courseError.value = '课程编号格式不正确'
    return
  }
  const response = await studentCourse(courseId.value)
  if (current !== courseSequence) {
    return
  }
  loadingCourse.value = false
  if (!response.ok) {
    if (isSessionExpired(response.error)) {
      await router.replace({ name: 'login' })
      return
    }
    courseError.value = mapStudentError(response.error)
    return
  }
  course.value = response.data
  await loadAttachments()
  const queryVideoId = Number(route.query.videoId)
  const first =
    videos.value.find((video) => video.id === queryVideoId)?.id ??
    videos.value[0]?.id ??
    null
  if (first === null) {
    mediaError.value = '本课程暂无可播放视频。'
    return
  }
  await selectVideo(first)
}

async function loadAttachments(): Promise<void> {
  if (!course.value?.enrolled) {
    attachments.value = []
    attachmentsError.value = ''
    return
  }
  const current = ++attachmentSequence
  attachmentsError.value = ''
  const response = await studentAttachments(courseId.value)
  if (current !== attachmentSequence) {
    return
  }
  if (!response.ok) {
    if (isSessionExpired(response.error)) {
      await router.replace({ name: 'login' })
      return
    }
    attachmentsError.value = mapStudentError(response.error)
    return
  }
  attachments.value = response.data
}

async function loadMedia(
  videoId: number,
  target?: { timestamp: number; source: SeekSource; noteId?: number }
): Promise<void> {
  const current = ++mediaSequence
  mediaLoading.value = true
  mediaError.value = ''
  media.value = null
  resetMediaState()
  const response = await studentVideo(videoId)
  if (current !== mediaSequence) {
    return
  }
  mediaLoading.value = false
  if (!response.ok) {
    if (isSessionExpired(response.error)) {
      await router.replace({ name: 'login' })
      return
    }
    mediaError.value = mapStudentError(response.error)
    return
  }
  if (response.data.resourceStatus !== 'VALID') {
    mediaError.value = '视频资源已失效，暂时无法播放，但仍可查看和编辑笔记。'
    return
  }
  await progressPromise
  if (current !== mediaSequence) {
    return
  }
  media.value = response.data
  if (target) {
    pendingSeek.value = {
      videoId,
      timestamp: Math.max(0, target.timestamp),
      source: target.source,
      noteId: target.noteId
    }
  } else if (!pendingSeek.value || pendingSeek.value.videoId !== videoId) {
    const saved = progressForVideo(videoId)
    pendingSeek.value =
      saved && saved.lastPositionSeconds > 0
        ? {
            videoId,
            timestamp: saved.lastPositionSeconds,
            source: 'resume'
          }
        : null
  }
  await nextTick()
  const video = videoEl.value
  if (video) {
    video.src = response.data.url
    video.load()
  }
}

async function selectVideo(
  videoId: number,
  target?: { timestamp: number; source: SeekSource; noteId?: number }
): Promise<void> {
  if (target) {
    pendingSeek.value = {
      videoId,
      timestamp: Math.max(0, target.timestamp),
      source: target.source,
      noteId: target.noteId
    }
  }
  if (selectedVideoId.value === videoId && media.value) {
    if (target && metadataReady.value) {
      seekVideo(target.timestamp, target.source, target.noteId)
    }
    void scrollToActiveChapter()
    return
  }
  finishSegment()
  selectedVideoId.value = videoId
  mediaSequence += 1
  stopVideo()
  if (!target) {
    pendingSeek.value = null
  }
  await loadMedia(videoId, target)
  void scrollToActiveChapter()
}

async function retryMedia(): Promise<void> {
  if (selectedVideoId.value === null) {
    return
  }
  const target =
    pendingSeek.value && pendingSeek.value.videoId === selectedVideoId.value
      ? {
          timestamp: pendingSeek.value.timestamp,
          source: pendingSeek.value.source,
          noteId: pendingSeek.value.noteId
        }
      : undefined
  stopVideo()
  await loadMedia(selectedVideoId.value, target)
}

function progressForVideo(videoId: number) {
  return courseProgress.value?.videos.find((video) => video.videoId === videoId) ?? null
}

async function loadProgress(): Promise<void> {
  progressLoading.value = true
  progressError.value = ''
  const response = await studentCourseProgress(courseId.value)
  progressLoading.value = false
  if (!response.ok) {
    if (isSessionExpired(response.error)) {
      await router.replace({ name: 'login' })
      return
    }
    progressError.value = mapStudentError(response.error)
    return
  }
  courseProgress.value = response.data
}

function loadRecoveryState(): void {
  if (!profile.value) {
    recoveryEntries.value = []
    return
  }
  recoveryEntries.value = loadAccountRecovery(profile.value.id).filter(
    (entry) => entry.courseId === courseId.value
  )
}

function ensureLearningSession(videoId: number): LearningSessionRef {
  if (currentLearningSession && currentLearningSession.videoId === videoId) {
    return currentLearningSession
  }
  const session: LearningSessionRef = {
    videoId,
    sessionId: null,
    nextSequence: 1,
    promise: Promise.resolve(null)
  }
  session.promise = syncQueue.enqueue(async () => {
    const response = await studentCreateLearningSession({
      courseId: courseId.value,
      videoId
    })
    if (!response.ok) {
      if (isSessionExpired(response.error)) {
        await router.replace({ name: 'login' })
        return null
      }
      if (currentLearningSession === session) {
        currentLearningSession = null
      }
      syncStatus.value = 'error'
      syncMessage.value = mapProgressError(response.error)
      return null
    }
    session.sessionId = response.data.sessionId
    if (currentLearningSession === session) {
      syncStatus.value = 'syncing'
      syncMessage.value = '学习会话已创建，等待进度上报'
    }
    return response.data.sessionId
  })
  currentLearningSession = session
  return session
}

function beginSegment(): void {
  if (syncBlocked || !selectedVideoId.value || !metadataReady.value) {
    return
  }
  const video = videoEl.value
  if (!video || video.paused || activeSegment) {
    return
  }
  const session = ensureLearningSession(selectedVideoId.value)
  activeSegment = {
    videoId: selectedVideoId.value,
    fromSeconds: video.currentTime,
    rate: video.playbackRate || playbackRate.value || 1,
    session
  }
}

function finishSegment(): void {
  if (!activeSegment) {
    return
  }
  const segment = activeSegment
  activeSegment = null
  if (syncBlocked) {
    return
  }
  const video = videoEl.value
  const rawTo = video ? video.currentTime : segment.fromSeconds
  const durationBound = media.value?.durationSeconds ?? rawTo
  const toSeconds = Math.min(
    Math.max(Number.isFinite(rawTo) ? rawTo : segment.fromSeconds, segment.fromSeconds),
    durationBound
  )
  const fromSeconds = segment.fromSeconds
  const activeSeconds = Math.round(((toSeconds - fromSeconds) / segment.rate) * 1000) / 1000
  if (activeSeconds <= 0) {
    return
  }
  void syncQueue.enqueue(async () => {
    const sessionId = await segment.session.promise
    if (!sessionId || syncBlocked) {
      return
    }
    const sequence = segment.session.nextSequence
    segment.session.nextSequence += 1
    const payload = buildEventPayload(
      sessionId,
      sequence,
      fromSeconds,
      toSeconds,
      toSeconds,
      activeSeconds,
      segment.rate
    )
    const accountId = profile.value?.id
    if (accountId) {
      const pending: PendingProgressEvent = {
        kind: 'progress',
        accountId,
        ...payload,
        courseId: courseId.value,
        videoId: segment.videoId,
        createdAt: new Date().toISOString()
      }
      upsertPendingEvent(pending)
      loadRecoveryState()
    }
    syncStatus.value = 'syncing'
    syncMessage.value = '正在同步学习进度…'
    const response = await studentSubmitProgressEvent(payload)
    if (!response.ok) {
      if (isSessionExpired(response.error)) {
        if (accountId) {
          removePendingEvent(accountId, sessionId, sequence)
        }
        await router.replace({ name: 'login' })
        return
      }
      if (isUnconfirmedError(response.error)) {
        syncBlocked = true
        syncStatus.value = 'pending'
        syncMessage.value = '进度未同步，已按账号暂存；请先“查回并恢复”再决定重试'
        recoveryMessage.value = ''
        recoveryError.value = ''
        loadRecoveryState()
        return
      }
      if (accountId) {
        removePendingEvent(accountId, sessionId, sequence)
      }
      loadRecoveryState()
      if (response.error.code === 'SESSION_INVALID') {
        if (currentLearningSession === segment.session) {
          currentLearningSession = null
        }
        syncStatus.value = 'error'
        syncMessage.value = mapProgressError(response.error)
      } else {
        syncStatus.value = 'error'
        syncMessage.value = mapProgressError(response.error)
      }
      return
    }
    if (accountId) {
      removePendingEvent(accountId, sessionId, sequence)
    }
    loadRecoveryState()
    syncStatus.value = 'synced'
    syncMessage.value = `进度已同步（事件 #${sequence}）`
    await loadProgress()
  })
}

function applyPendingSeek(): void {
  const pending = pendingSeek.value
  if (
    !pending ||
    !metadataReady.value ||
    pending.videoId !== selectedVideoId.value
  ) {
    return
  }
  seekVideo(pending.timestamp, pending.source, pending.noteId)
  pendingSeek.value = null
}

function seekVideo(timestamp: number, source: SeekSource, noteId?: number): void {
  const video = videoEl.value
  if (!video || !metadataReady.value) {
    return
  }
  finishSegment()
  const maxDuration =
    Number.isFinite(video.duration) && video.duration > 0
      ? video.duration
      : duration.value || media.value?.durationSeconds || timestamp
  const bounded = Math.min(Math.max(timestamp, 0), maxDuration)
  video.currentTime = bounded
  currentTime.value = bounded
  if (source === 'note') {
    activeNoteId.value = noteId ?? null
    seekingNoteId.value = null
    failedSeekNoteId.value = null
    seekError.value = ''
    seekMessage.value = `已定位到 ${formatNoteTime(bounded)}`
  } else if (source === 'resume') {
    seekMessage.value = `已恢复到上次位置 ${formatNoteTime(bounded)}`
  }
  if (!video.paused) {
    beginSegment()
  }
}

async function scrollToActiveChapter(): Promise<void> {
  await nextTick()
  const chapterId = selectedVideo.value?.chapterId
  if (chapterId === undefined) {
    return
  }
  const element = chapterPanel.value?.querySelector<HTMLElement>(
    `[data-chapter-id="${chapterId}"]`
  )
  if (element && typeof element.scrollIntoView === 'function') {
    element.scrollIntoView({ block: 'nearest' })
  }
}

function onSelectVideo(videoId: number): void {
  seekSequence += 1
  seekingNoteId.value = null
  seekError.value = ''
  seekMessage.value = ''
  failedSeekNoteId.value = null
  pendingSeek.value = null
  activeNoteId.value = null
  void selectVideo(videoId)
}

async function seekToNote(note: StudentNote): Promise<void> {
  const current = ++seekSequence
  seekingNoteId.value = note.id
  seekError.value = ''
  seekMessage.value = ''
  failedSeekNoteId.value = null
  activeNoteId.value = note.id
  const response = await studentNotePlaybackTarget(note.id)
  if (current !== seekSequence) {
    return
  }
  seekingNoteId.value = null
  if (!response.ok) {
    if (isSessionExpired(response.error)) {
      await router.replace({ name: 'login' })
      return
    }
    failedSeekNoteId.value = note.id
    seekError.value = mapNoteError(response.error)
    return
  }
  const target = response.data
  if (!target.available || !target.media) {
    failedSeekNoteId.value = note.id
    if (target.reason === 'COURSE_UNAVAILABLE') {
      seekError.value = '课程未发布或已下架，资源暂时不可用；笔记文本仍保留。'
    } else if (target.reason === 'ENROLLMENT_REQUIRED') {
      seekError.value = '请先加入课程后再定位视频；笔记文本仍保留。'
    } else {
      seekError.value = '视频资源已失效，暂时无法定位；笔记文本仍保留。'
    }
    return
  }
  const targetTimestamp = target.timestampSeconds
  if (selectedVideoId.value === target.videoId && media.value?.id === target.videoId) {
    if (metadataReady.value) {
      seekVideo(targetTimestamp, 'note', note.id)
    } else {
      pendingSeek.value = {
        videoId: target.videoId,
        timestamp: targetTimestamp,
        source: 'note',
        noteId: note.id
      }
    }
    void scrollToActiveChapter()
  } else {
    await selectVideo(target.videoId, {
      timestamp: targetTimestamp,
      source: 'note',
      noteId: note.id
    })
  }
}

function retrySeek(): void {
  if (failedSeekNoteId.value === null) {
    return
  }
  const note = notes.value.find((item) => item.id === failedSeekNoteId.value)
  if (note) {
    void seekToNote(note)
  }
}

async function recoverPending(): Promise<void> {
  if (!profile.value || recoveryBusy.value) {
    return
  }
  const accountId = profile.value.id
  recoveryBusy.value = true
  recoveryMessage.value = ''
  recoveryError.value = ''
  let recovered = 0
  const errors: string[] = []
  const entries = loadAccountRecovery(accountId).filter(
    (entry) => entry.courseId === courseId.value
  )
  for (const entry of entries) {
    if (entry.kind === 'note') {
      const existing = await studentNoteByRequest(entry.requestId)
      if (existing.ok) {
        removePendingNote(accountId, entry.requestId)
        recovered += 1
        continue
      }
      if (isSessionExpired(existing.error)) {
        recoveryBusy.value = false
        await router.replace({ name: 'login' })
        return
      }
      if (existing.error.status === 404) {
        const created = await studentCreateNote({
          requestId: entry.requestId,
          courseId: entry.courseId,
          videoId: entry.videoId,
          timestampSeconds: entry.timestampSeconds,
          text: entry.text
        })
        if (created.ok) {
          removePendingNote(accountId, entry.requestId)
          recovered += 1
          continue
        }
        if (isSessionExpired(created.error)) {
          recoveryBusy.value = false
          await router.replace({ name: 'login' })
          return
        }
        if (created.error.code === 'REQUEST_CONFLICT') {
          removePendingNote(accountId, entry.requestId)
          errors.push('笔记 requestId 冲突：服务端已有不同内容，已停止重试')
          continue
        }
        if (isUnconfirmedError(created.error)) {
          errors.push('仍有未确认笔记，网络恢复后可再次尝试')
          continue
        }
        removePendingNote(accountId, entry.requestId)
        errors.push(mapNoteError(created.error))
      } else if (isUnconfirmedError(existing.error)) {
        errors.push('仍有未确认笔记，网络恢复后可再次尝试')
      } else {
        removePendingNote(accountId, entry.requestId)
        errors.push(mapNoteError(existing.error))
      }
      continue
    }
    const existing = await studentProgressEvent(entry.sessionId, entry.sequence)
    if (existing.ok) {
      removePendingEvent(accountId, entry.sessionId, entry.sequence)
      recovered += 1
      continue
    }
    if (isSessionExpired(existing.error)) {
      recoveryBusy.value = false
      await router.replace({ name: 'login' })
      return
    }
    if (existing.error.status === 404) {
      const submitted = await studentSubmitProgressEvent({
        sessionId: entry.sessionId,
        sequence: entry.sequence,
        fromSeconds: entry.fromSeconds,
        toSeconds: entry.toSeconds,
        positionSeconds: entry.positionSeconds,
        activeSeconds: entry.activeSeconds,
        playbackRate: entry.playbackRate
      })
      if (submitted.ok) {
        removePendingEvent(accountId, entry.sessionId, entry.sequence)
        recovered += 1
        continue
      }
      if (isSessionExpired(submitted.error)) {
        recoveryBusy.value = false
        await router.replace({ name: 'login' })
        return
      }
      if (submitted.error.code === 'SESSION_INVALID') {
        removePendingEvent(accountId, entry.sessionId, entry.sequence)
        errors.push('学习会话已过期或失效，未补记时长')
        continue
      }
      if (isUnconfirmedError(submitted.error)) {
        errors.push('仍有未确认进度事件，网络恢复后可再次尝试')
        continue
      }
      if (
        submitted.error.code === 'REQUEST_CONFLICT' ||
        submitted.error.code === 'SEQUENCE_CONFLICT'
      ) {
        removePendingEvent(accountId, entry.sessionId, entry.sequence)
        errors.push('进度事件冲突，未重复计入')
        continue
      }
      removePendingEvent(accountId, entry.sessionId, entry.sequence)
      errors.push(mapProgressError(submitted.error))
    } else if (isUnconfirmedError(existing.error)) {
      errors.push('仍有未确认进度事件，网络恢复后可再次尝试')
    } else {
      removePendingEvent(accountId, entry.sessionId, entry.sequence)
      errors.push(mapProgressError(existing.error))
    }
  }
  const remainingProgress = loadAccountRecovery(accountId).some(
    (entry) => entry.kind === 'progress' && entry.courseId === courseId.value
  )
  if (!remainingProgress) {
    syncBlocked = false
    if (recovered > 0) {
      syncStatus.value = 'synced'
      syncMessage.value = `进度已同步（已查回或恢复 ${recovered} 条未确认记录）`
    }
  }
  recoveryBusy.value = false
  recoveryMessage.value = recovered > 0 ? `已查回/恢复 ${recovered} 条未确认记录` : ''
  recoveryError.value = errors.join('；')
  if (recovered > 0) {
    noteError.value = ''
  }
  loadRecoveryState()
  await Promise.all([loadNotes(), loadProgress()])
}

async function flushForExit(): Promise<void> {
  finishSegment()
  await syncQueue.idle()
}

function onBeforeUnload(): void {
  finishSegment()
}

function syncVideoReadings(): void {
  const video = videoEl.value
  if (!video) {
    return
  }
  currentTime.value = video.currentTime
  if (Number.isFinite(video.duration) && video.duration > 0) {
    duration.value = video.duration
  }
  playbackRate.value = video.playbackRate
  paused.value = video.paused
}

function onLoadedMetadata(): void {
  const video = videoEl.value
  if (!video) {
    return
  }
  metadataReady.value = true
  buffering.value = false
  mediaError.value = ''
  syncVideoReadings()
  if (duration.value <= 0 && media.value) {
    duration.value = media.value.durationSeconds
  }
  applyPendingSeek()
}

function onTimeUpdate(): void {
  syncVideoReadings()
  const video = videoEl.value
  if (
    !video ||
    video.paused ||
    !activeSegment ||
    activeSegment.videoId !== selectedVideoId.value
  ) {
    return
  }
  const rate = activeSegment.rate || 1
  const active = (video.currentTime - activeSegment.fromSeconds) / rate
  if (active >= 15) {
    finishSegment()
    beginSegment()
  }
}

function onPlay(): void {
  paused.value = false
  buffering.value = false
  beginSegment()
}

function onPause(): void {
  paused.value = true
  finishSegment()
}

function onEnded(): void {
  paused.value = true
  finishSegment()
  syncVideoReadings()
}

function onWaiting(): void {
  if (media.value) {
    buffering.value = true
  }
}

function onCanPlay(): void {
  buffering.value = false
}

function onMediaError(): void {
  if (!selectedVideoId.value) {
    return
  }
  finishSegment()
  const video = videoEl.value
  metadataReady.value = false
  buffering.value = false
  mediaError.value = video?.error
    ? `视频加载失败（错误码 ${video.error.code}），资源可能失效或网络中断，请重试或切换视频；笔记仍可查看。`
    : '视频加载失败，资源可能失效或网络中断，请重试；笔记仍可查看。'
}

async function toggleFullscreen(): Promise<void> {
  const target = videoBox.value
  if (!target) {
    return
  }
  try {
    if (document.fullscreenElement) {
      await document.exitFullscreen()
    } else if (typeof target.requestFullscreen === 'function') {
      await target.requestFullscreen()
    } else {
      playMessage.value = '当前环境不支持全屏播放'
    }
  } catch {
    playMessage.value = '无法切换全屏，请重试'
  }
}

async function togglePlay(): Promise<void> {
  const video = videoEl.value
  if (!video || !metadataReady.value) {
    playMessage.value = '视频元数据尚未就绪，暂不能播放'
    return
  }
  playMessage.value = ''
  try {
    if (video.paused) {
      await video.play()
    } else {
      video.pause()
    }
    syncVideoReadings()
  } catch {
    playMessage.value = '播放失败，请重试或切换视频'
  }
}

function onSeekInput(event: Event): void {
  const video = videoEl.value
  const target = Number((event.target as HTMLInputElement).value)
  if (!Number.isFinite(target)) {
    return
  }
  if (!video || !metadataReady.value) {
    playMessage.value = '视频元数据尚未就绪，暂不能拖动'
    return
  }
  const bounded = Math.min(Math.max(target, 0), duration.value || target)
  seekVideo(bounded, 'manual')
}

function onRateChange(): void {
  const video = videoEl.value
  if (!video) {
    return
  }
  finishSegment()
  video.playbackRate = playbackRate.value
  syncVideoReadings()
  if (!video.paused) {
    beginSegment()
  }
}

async function onOpenAttachment(attachment: StudentAttachmentAccess): Promise<void> {
  noteError.value = ''
  const response = await openExternal(attachment.url)
  if (!response.ok) {
    noteError.value = mapStudentError(response.error)
    return
  }
  noteMessage.value = `已通过系统打开授权课件：${attachment.name}`
}

async function loadNotes(): Promise<void> {
  const current = ++noteSequence
  notesLoading.value = true
  notesError.value = ''
  const response = await studentNotes({
    courseId: courseId.value,
    videoId: filterVideoId.value ?? undefined,
    keyword: noteKeyword.value.trim() || undefined,
    page: 0,
    size: 100
  })
  if (current !== noteSequence) {
    return
  }
  notesLoading.value = false
  if (!response.ok) {
    if (isSessionExpired(response.error)) {
      await router.replace({ name: 'login' })
      return
    }
    notesError.value = mapNoteError(response.error)
    return
  }
  notes.value = response.data.items
}

function startCreateNote(): void {
  if (selectedVideoId.value === null) {
    noteError.value = '请先选择视频'
    return
  }
  const video = videoEl.value
  const captured = video ? video.currentTime : currentTime.value
  draft.value = {
    mode: 'create',
    videoId: selectedVideoId.value,
    timestampSeconds: Math.max(0, Number(captured.toFixed(3))),
    text: ''
  }
  noteError.value = ''
  conflictNeedsRefresh.value = false
  noteMessage.value = ''
}

function startEditNote(note: StudentNote): void {
  draft.value = {
    mode: 'edit',
    noteId: note.id,
    videoId: note.videoId,
    timestampSeconds: note.timestampSeconds,
    text: note.text,
    version: note.version
  }
  noteError.value = ''
  conflictNeedsRefresh.value = false
  noteMessage.value = ''
}

function cancelDraft(): void {
  draft.value = null
  noteError.value = ''
  conflictNeedsRefresh.value = false
}

async function saveDraft(): Promise<void> {
  if (!draft.value || savingNote.value) {
    return
  }
  const validation = validateNoteText(draft.value.text)
  if (validation) {
    noteError.value = validation
    return
  }
  savingNote.value = true
  noteError.value = ''
  noteMessage.value = ''
  const currentDraft = draft.value
  const accountId = profile.value?.id
  const requestId =
    currentDraft.mode === 'create' ? newRequestId() : undefined
  if (currentDraft.mode === 'create' && accountId && requestId) {
    upsertPendingNote({
      kind: 'note',
      accountId,
      requestId,
      courseId: courseId.value,
      videoId: currentDraft.videoId,
      timestampSeconds: currentDraft.timestampSeconds,
      text: currentDraft.text,
      createdAt: new Date().toISOString()
    })
    loadRecoveryState()
  }
  const response =
    currentDraft.mode === 'create' && requestId
      ? await studentCreateNote({
          requestId,
          courseId: courseId.value,
          videoId: currentDraft.videoId,
          timestampSeconds: currentDraft.timestampSeconds,
          text: currentDraft.text
        })
      : await studentUpdateNote({
          noteId: currentDraft.noteId as number,
          timestampSeconds: currentDraft.timestampSeconds,
          text: currentDraft.text,
          version: currentDraft.version as number
        })
  savingNote.value = false
  if (!response.ok) {
    if (isSessionExpired(response.error)) {
      if (currentDraft.mode === 'create' && accountId && requestId) {
        removePendingNote(accountId, requestId)
      }
      await router.replace({ name: 'login' })
      return
    }
    if (
      currentDraft.mode === 'create' &&
      isUnconfirmedError(response.error)
    ) {
      draft.value = null
      recoveryMessage.value = ''
      recoveryError.value = ''
      loadRecoveryState()
      noteError.value =
        '保存结果未确认，已按当前账号暂存；可点击“查回并恢复”先查询再决定重试。'
      return
    }
    if (currentDraft.mode === 'create' && accountId && requestId) {
      removePendingNote(accountId, requestId)
      loadRecoveryState()
    }
    conflictNeedsRefresh.value =
      response.error.status === 409 && response.error.code === 'VERSION_CONFLICT'
    noteError.value = mapNoteError(response.error)
    return
  }
  if (currentDraft.mode === 'create' && accountId && requestId) {
    removePendingNote(accountId, requestId)
    loadRecoveryState()
  }
  noteMessage.value = currentDraft.mode === 'create' ? '笔记已保存' : '笔记已更新'
  draft.value = null
  conflictNeedsRefresh.value = false
  await loadNotes()
}

async function refreshAfterConflict(): Promise<void> {
  if (!draft.value || draft.value.mode !== 'edit') {
    return
  }
  await loadNotes()
  const latest = notes.value.find((note) => note.id === draft.value?.noteId)
  if (!latest) {
    noteError.value = '该笔记已不存在，无法合并草稿。'
    return
  }
  draft.value.version = latest.version
  conflictNeedsRefresh.value = false
  noteError.value = '已刷新最新版本，草稿仍保留，请确认内容后再次保存。'
}

function askDelete(noteId: number): void {
  pendingDeleteId.value = noteId
  noteError.value = ''
  noteMessage.value = ''
}

async function confirmDelete(noteId: number): Promise<void> {
  const response = await studentDeleteNote(noteId)
  if (!response.ok) {
    if (isSessionExpired(response.error)) {
      await router.replace({ name: 'login' })
      return
    }
    noteError.value = mapNoteError(response.error)
    return
  }
  pendingDeleteId.value = null
  if (draft.value?.mode === 'edit' && draft.value.noteId === noteId) {
    draft.value = null
  }
  noteMessage.value = '笔记已删除'
  await loadNotes()
}

onMounted(() => {
  progressPromise = loadProgress()
  void Promise.all([loadCourse(), loadNotes(), progressPromise])
  loadRecoveryState()
  window.addEventListener('beforeunload', onBeforeUnload)
  registerLearningFlushHandler(flushForExit)
})

onBeforeUnmount(() => {
  mediaSequence += 1
  courseSequence += 1
  attachmentSequence += 1
  noteSequence += 1
  seekSequence += 1
  window.removeEventListener('beforeunload', onBeforeUnload)
  registerLearningFlushHandler(null)
  finishSegment()
  stopVideo()
})
</script>

<template>
  <div class="learn-page" data-testid="learn-page">
    <header class="page-header">
      <div>
        <RouterLink :to="{ name: 'course-detail', params: { courseId } }" data-testid="back-detail">
          ← 返回课程详情
        </RouterLink>
        <h1>{{ course?.courseName ?? '课程学习' }}</h1>
        <p v-if="course">
          课程学习 · 教师：{{ course.teacherName || course.teacherUsername || '未命名教师' }}
          <template v-if="course.categoryName"> · {{ course.categoryName }}</template>
        </p>
      </div>
      <button type="button" data-testid="refresh-learn" :disabled="loadingCourse" @click="loadCourse">
        {{ loadingCourse ? '刷新中…' : '刷新课程' }}
      </button>
    </header>

    <div v-if="courseError" class="banner error" role="alert" data-testid="learn-course-error">
      <span>{{ courseError }}</span>
      <button type="button" data-testid="retry-learn-course" @click="loadCourse">重试</button>
    </div>

    <div class="learn-layout">
      <main class="main-column">
        <section class="card player-card">
          <div class="player-head">
            <div class="player-title">
              <strong data-testid="learn-selected-title">{{ selectedVideo?.title ?? '未选择视频' }}</strong>
              <span v-if="media" class="hint">{{ media.chapterTitle }} · {{ media.durationSeconds }} 秒</span>
            </div>
          </div>

          <div ref="videoBox" class="video-box">
            <video
              ref="videoEl"
              data-testid="learn-video"
              playsinline
              preload="metadata"
              @loadedmetadata="onLoadedMetadata"
              @timeupdate="onTimeUpdate"
              @play="onPlay"
              @pause="onPause"
              @ended="onEnded"
              @waiting="onWaiting"
              @stalled="onWaiting"
              @canplay="onCanPlay"
              @playing="onCanPlay"
              @ratechange="syncVideoReadings"
              @error="onMediaError"
            />
            <p v-if="mediaLoading" class="overlay" data-testid="learn-media-loading">正在加载授权视频…</p>
            <p v-if="buffering" class="overlay" data-testid="learn-buffering">缓冲中，请稍候…</p>
          </div>

          <div v-if="mediaError" class="banner error" role="alert" data-testid="learn-media-error">
            <span>{{ mediaError }}</span>
            <button type="button" data-testid="learn-retry-media" @click="retryMedia">重试加载</button>
          </div>
          <p v-if="playMessage" class="error" role="alert" data-testid="learn-play-message">
            {{ playMessage }}
          </p>

          <div class="controls">
            <button type="button" class="play-button" data-testid="learn-play-toggle" @click="togglePlay">
              {{ paused ? '播放' : '暂停' }}
            </button>
            <span class="time" data-testid="learn-current-time">{{ formatNoteTime(currentTime) }}</span>
            <input
              type="range"
              min="0"
              :max="duration || 0"
              step="0.1"
              :value="currentTime"
              :disabled="!metadataReady"
              data-testid="learn-seek"
              aria-label="播放进度"
              @input="onSeekInput"
            />
            <span class="time" data-testid="learn-duration">{{ formatNoteTime(duration) }}</span>
            <label class="rate-label">
              倍速
              <select v-model.number="playbackRate" data-testid="learn-rate" @change="onRateChange">
                <option :value="0.5">0.5x</option>
                <option :value="1">1x</option>
                <option :value="1.5">1.5x</option>
                <option :value="2">2x</option>
              </select>
            </label>
            <button type="button" class="fullscreen-button" data-testid="learn-fullscreen" @click="toggleFullscreen">
              全屏
            </button>
          </div>

          <details class="attachment-block" data-testid="learn-attachments" :open="attachments.length > 0">
            <summary>
              <span>授权课件</span>
              <span class="attachment-count">{{ attachments.length }} 份</span>
            </summary>
            <p v-if="attachmentsError" class="error" role="alert">{{ attachmentsError }}</p>
            <p v-else-if="attachments.length === 0" class="hint">本课程暂无授权课件。</p>
            <ul v-else>
              <li v-for="attachment in attachments" :key="attachment.id">
                <span>{{ attachment.name }}（{{ attachment.chapterTitle }}）</span>
                <button
                  type="button"
                  :data-testid="`learn-attachment-${attachment.id}`"
                  @click="onOpenAttachment(attachment)"
                >
                  打开课件
                </button>
              </li>
            </ul>
          </details>
        </section>

        <section class="card progress-card" data-testid="progress-panel">
          <div class="progress-head">
            <h2>学习进度</h2>
            <button
              type="button"
              data-testid="refresh-progress"
              :disabled="progressLoading"
              @click="loadProgress"
            >
              {{ progressLoading ? '刷新中…' : '刷新进度' }}
            </button>
          </div>
          <p v-if="progressError" class="error" role="alert" data-testid="progress-error">
            {{ progressError }}
          </p>
          <template v-if="courseProgress">
            <div class="progress-block">
              <div class="progress-label">
                <span>课程完成度</span>
                <strong>{{ courseProgress.progressPercent }}%</strong>
              </div>
              <div
                class="progress-track"
                role="progressbar"
                aria-label="课程完成度"
                aria-valuemin="0"
                aria-valuemax="100"
                :aria-valuenow="courseProgress.progressPercent"
              >
                <span :style="{ width: clampedPercent(courseProgress.progressPercent) }"></span>
              </div>
              <p class="hint" data-testid="course-progress-summary">
                课程去重覆盖 {{ courseProgress.coveredSeconds }} / {{ courseProgress.totalDurationSeconds }} 秒
                · 完成度 {{ courseProgress.progressPercent }}%
                · 完成阈值 {{ courseProgress.completionThresholdPercent }}%
                · {{ courseProgress.completed ? '已达标' : '未达标' }}
                · 有效学习 {{ formatNoteTime(courseProgress.activeSeconds) }}
              </p>
            </div>
            <div class="progress-block secondary">
              <div class="progress-label">
                <span>当前视频覆盖</span>
                <strong>{{ selectedVideoProgress?.progressPercent ?? 0 }}%</strong>
              </div>
              <div
                class="progress-track thin"
                role="progressbar"
                aria-label="当前视频完成度"
                aria-valuemin="0"
                aria-valuemax="100"
                :aria-valuenow="selectedVideoProgress?.progressPercent ?? 0"
              >
                <span :style="{ width: clampedPercent(selectedVideoProgress?.progressPercent ?? 0) }"></span>
              </div>
              <p class="hint" data-testid="video-progress-summary">
                当前视频去重覆盖 {{ selectedVideoProgress?.progressPercent ?? 0 }}%
                · 覆盖 {{ selectedVideoProgress?.coveredSeconds ?? 0 }} 秒
                · 有效学习 {{ formatNoteTime(selectedVideoProgress?.activeSeconds ?? 0) }}
                · 上次位置 {{ formatNoteTime(selectedVideoProgress?.lastPositionSeconds ?? 0) }}
              </p>
            </div>
          </template>
          <p v-else-if="progressLoading" class="hint" data-testid="progress-loading">
            正在加载学习进度
          </p>
          <p class="sync-status" :class="syncStatus" role="status" data-testid="sync-status">
            {{ syncStatusText }}
          </p>
          <p v-if="seekMessage" class="success" role="status" data-testid="seek-message">
            {{ seekMessage }}
          </p>
          <p v-if="seekError" class="error" role="alert" data-testid="seek-error">
            {{ seekError }}
            <button
              v-if="failedSeekNoteId !== null"
              type="button"
              data-testid="retry-seek"
              @click="retrySeek"
            >
              重试定位
            </button>
          </p>
          <details class="technical-details">
            <summary>同步与恢复详情</summary>
            <p class="hint">
              播放位置仅用于续播；完成度由服务端合并有效观看区间得出，拖动跳过不计入。同步状态以服务端确认事件为准。
            </p>
            <div v-if="recoveryEntries.length > 0" class="recovery-panel" data-testid="recovery-panel">
              <strong>
                发现 {{ recoveryEntries.length }} 条当前账号未确认记录（重启/断网后保留，不会跨账号显示）
              </strong>
              <ul>
                <li v-for="entry in recoveryEntries" :key="entry.kind === 'note' ? entry.requestId : `${entry.sessionId}-${entry.sequence}`">
                  <template v-if="entry.kind === 'note'">
                    未确认笔记：{{ formatNoteTime(entry.timestampSeconds) }} · {{ entry.text.slice(0, 80) }}
                  </template>
                  <template v-else>
                    未确认进度：事件 #{{ entry.sequence }} · {{ entry.fromSeconds }}–{{ entry.toSeconds }} 秒 · 有效 {{ entry.activeSeconds }} 秒
                  </template>
                </li>
              </ul>
              <button
                type="button"
                class="primary"
                data-testid="recover-pending"
                :disabled="recoveryBusy"
                @click="recoverPending"
              >
                {{ recoveryBusy ? '正在查回…' : '查回并恢复（先查询结果再决定重试）' }}
              </button>
            </div>
            <p v-if="recoveryMessage" class="success" role="status" data-testid="recovery-message">
              {{ recoveryMessage }}
            </p>
            <p v-if="recoveryError" class="error" role="alert" data-testid="recovery-error">
              {{ recoveryError }}
            </p>
          </details>
        </section>
      </main>

      <div class="side-column">
        <aside ref="chapterPanel" class="card chapter-panel" data-testid="chapter-tree">
          <div class="side-head">
            <h2>章节目录</h2>
            <span class="hint">{{ videos.length }} 个视频</span>
          </div>
          <p v-if="videos.length === 0" class="hint">暂无可播放视频。</p>
          <div
            v-for="chapter in course?.chapters ?? []"
            :key="chapter.id"
            class="chapter-group"
            :class="{ active: selectedVideo?.chapterId === chapter.id }"
            :data-chapter-id="chapter.id"
            :data-testid="`learn-chapter-${chapter.id}`"
          >
            <h3>{{ chapter.sortOrder + 1 }}. {{ chapter.title }}</h3>
            <button
              v-for="video in chapter.videos"
              :key="video.id"
              type="button"
              class="video-item"
              :class="{ active: selectedVideoId === video.id }"
              :aria-current="selectedVideoId === video.id ? 'true' : undefined"
              :data-testid="`learn-video-item-${video.id}`"
              @click="onSelectVideo(video.id)"
            >
              <span>{{ video.title }}</span>
              <small>{{ formatNoteTime(video.durationSeconds) }}</small>
            </button>
            <RouterLink
              v-if="chapter.quizId"
              :to="{ name: 'quiz', params: { courseId, quizId: chapter.quizId } }"
              class="chapter-quiz-link"
              :data-testid="`learn-chapter-quiz-${chapter.id}`"
            >进入本章测验</RouterLink>
          </div>
        </aside>

        <section class="card note-card" data-testid="note-panel">
          <div class="note-head">
            <h2>时间戳笔记</h2>
            <button
              type="button"
              class="primary"
              data-testid="new-note"
              :disabled="selectedVideoId === null"
              @click="startCreateNote"
            >
              记笔记 N（当前 {{ formatNoteTime(currentTime) }}）
            </button>
          </div>

          <div class="filter-row">
            <input
              v-model="noteKeyword"
              data-testid="note-keyword"
              type="search"
              maxlength="100"
              placeholder="按文本筛选笔记"
              aria-label="按文本筛选笔记"
            />
            <select v-model="filterVideoId" data-testid="note-video-filter" aria-label="按视频筛选笔记" @change="loadNotes">
              <option :value="null">全部视频</option>
              <option v-for="video in videos" :key="video.id" :value="video.id">
                {{ video.title }}
              </option>
            </select>
            <button type="button" data-testid="apply-note-filter" @click="loadNotes">筛选</button>
          </div>

          <div v-if="draft" class="note-draft" data-testid="note-draft">
            <div class="draft-head">
              <strong>{{ draft.mode === 'create' ? '新建笔记' : '编辑笔记' }}</strong>
              <span class="lock" data-testid="draft-lock-label">
                锁定：{{ draftVideoTitle }} · {{ formatNoteTime(draft.timestampSeconds) }}
              </span>
            </div>
            <p
              v-if="draft.videoId !== selectedVideoId"
              class="hint draft-hint"
              data-testid="draft-video-hint"
            >
              草稿仍绑定原视频与锁定时刻；切换视频不会改变保存位置。
            </p>
            <textarea
              v-model="draft.text"
              data-testid="note-textarea"
              :maxlength="MAX_NOTE_TEXT_LENGTH"
              rows="4"
              placeholder="记录此刻的知识点（纯文本）"
            />
            <div class="draft-meta">
              <span class="hint">{{ draft.text.length }} / {{ MAX_NOTE_TEXT_LENGTH }}</span>
              <div class="draft-actions">
                <button
                  v-if="conflictNeedsRefresh"
                  type="button"
                  data-testid="refresh-conflict-note"
                  @click="refreshAfterConflict"
                >
                  刷新最新笔记
                </button>
                <button
                  type="button"
                  class="primary"
                  data-testid="save-note"
                  :disabled="savingNote"
                  @click="saveDraft"
                >
                  {{
                    savingNote
                      ? '保存中…'
                      : draft.mode === 'create'
                        ? `保存 ${formatNoteTime(draft.timestampSeconds)} 的笔记`
                        : '保存修改'
                  }}
                </button>
                <button type="button" data-testid="cancel-note" @click="cancelDraft">取消</button>
              </div>
            </div>
          </div>

          <p v-if="noteError" class="error" role="alert" data-testid="note-error">{{ noteError }}</p>
          <p v-if="noteMessage" class="success" role="status" data-testid="note-message">
            {{ noteMessage }}
          </p>

          <div v-if="notesError" class="error" role="alert" data-testid="notes-list-error">
            {{ notesError }}
            <button type="button" data-testid="retry-notes" @click="loadNotes">重试</button>
          </div>
          <p v-else-if="notesLoading && notes.length === 0" class="hint" data-testid="notes-loading">
            正在加载笔记…
          </p>
          <p v-else-if="notes.length === 0" class="hint notes-empty" data-testid="notes-empty">
            暂无符合条件的笔记。
          </p>
          <div v-else class="note-list">
            <article
              v-for="note in notes"
              :key="note.id"
              class="note-item"
              :class="{ active: activeNoteId === note.id }"
              :data-testid="`note-item-${note.id}`"
            >
              <div class="note-item-head">
                <button
                  type="button"
                  class="timestamp-button"
                  :data-testid="`seek-note-${note.id}`"
                  :disabled="seekingNoteId === note.id"
                  :aria-label="`定位到 ${formatNoteTime(note.timestampSeconds)}`"
                  @click="seekToNote(note)"
                >
                  {{ seekingNoteId === note.id ? '定位中…' : formatNoteTime(note.timestampSeconds) }}
                </button>
                <span class="hint note-video-meta">
                  {{ note.videoTitle || `视频 #${note.videoId}` }} · v{{ note.version }}
                </span>
              </div>
              <p class="note-text">{{ note.text }}</p>
              <div class="note-actions">
                <template v-if="pendingDeleteId === note.id">
                  <span class="hint">确认删除这条笔记？</span>
                  <button
                    type="button"
                    class="danger"
                    :data-testid="`confirm-delete-note-${note.id}`"
                    @click="confirmDelete(note.id)"
                  >
                    确认删除
                  </button>
                  <button
                    type="button"
                    :data-testid="`cancel-delete-note-${note.id}`"
                    @click="pendingDeleteId = null"
                  >
                    取消
                  </button>
                </template>
                <template v-else>
                  <button
                    type="button"
                    :data-testid="`edit-note-${note.id}`"
                    @click="startEditNote(note)"
                  >
                    编辑
                  </button>
                  <button
                    type="button"
                    :data-testid="`delete-note-${note.id}`"
                    @click="askDelete(note.id)"
                  >
                    删除
                  </button>
                </template>
              </div>
            </article>
          </div>
        </section>
      </div>
    </div>
  </div>
</template>

<style scoped>
.learn-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
  min-width: 0;
}

.page-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 1rem;
}

.page-header h1 {
  margin: 0.25rem 0 0;
  font-size: 1.55rem;
  line-height: 1.3;
}

.page-header p {
  margin: 0.2rem 0 0;
  color: var(--muted);
  font-size: 0.86rem;
}

.page-header a {
  font-size: 0.84rem;
  text-decoration: none;
}

.page-header > button,
.note-head button,
.filter-row button,
.draft-actions button,
.error button,
.controls button,
.attachment-block button,
.note-actions button,
.progress-head button,
.recovery-panel button {
  min-height: 34px;
  padding: 0.35rem 0.7rem;
  border: 1px solid var(--border-strong);
  border-radius: var(--radius-sm);
  background: #fff;
  cursor: pointer;
  font-size: 0.8rem;
}

button:hover:not(:disabled) {
  border-color: #9cb8c2;
  background: #f6fafb;
}

button:disabled {
  opacity: 0.55;
}

.primary {
  background: var(--accent) !important;
  border-color: var(--accent) !important;
  color: #fff;
}

.primary:hover:not(:disabled) {
  background: var(--accent-strong) !important;
}

.danger {
  color: var(--danger);
  border-color: #efc8c2 !important;
  background: var(--danger-soft) !important;
}

.learn-layout {
  display: grid;
  grid-template-columns: minmax(0, 2fr) minmax(310px, 1fr);
  gap: 16px;
  align-items: start;
}

@media (max-width: 1100px) {
  .learn-layout {
    grid-template-columns: 1fr;
  }
}

.main-column,
.side-column {
  display: flex;
  flex-direction: column;
  gap: 16px;
  min-width: 0;
}

.card {
  background: var(--surface);
  border: 1px solid var(--border);
  border-radius: var(--radius);
  box-shadow: var(--shadow);
  padding: 16px;
  min-width: 0;
}

.player-head {
  display: flex;
  justify-content: space-between;
  gap: 0.75rem;
  align-items: baseline;
  margin-bottom: 10px;
  font-size: 0.95rem;
}

.player-title {
  display: flex;
  align-items: baseline;
  gap: 10px;
  flex-wrap: wrap;
  min-width: 0;
}

.player-title strong {
  font-size: 1.05rem;
  overflow-wrap: anywhere;
}

.video-box {
  position: relative;
  background: #0f2634;
  border-radius: 8px;
  overflow: hidden;
  aspect-ratio: 16 / 9;
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
}

.video-box video {
  width: 100%;
  height: 100%;
  object-fit: contain;
  background: #0a1a24;
  display: block;
}

.overlay {
  position: absolute;
  inset: auto 0 0 0;
  margin: 0;
  padding: 0.4rem 0.65rem;
  background: rgba(15, 38, 52, 0.78);
  color: #e2eef3;
  font-size: 0.78rem;
}

.controls {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-top: 12px;
  flex-wrap: wrap;
}

.controls .play-button {
  min-width: 68px;
  font-weight: 600;
  background: var(--accent-soft);
  border-color: #a8cdd1;
  color: var(--accent-strong);
}

.controls input[type='range'] {
  flex: 1 1 160px;
  min-width: 120px;
  accent-color: var(--accent);
}

.time {
  font-variant-numeric: tabular-nums;
  font-size: 0.8rem;
  color: #42586a;
  min-width: 42px;
}

.rate-label {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 0.8rem;
  color: var(--muted);
  white-space: nowrap;
}

.rate-label select,
.filter-row select,
.filter-row input {
  min-height: 34px;
  padding: 0.3rem 0.5rem;
  border: 1px solid var(--border-strong);
  border-radius: var(--radius-sm);
  background: #fff;
  font-size: 0.8rem;
}

.attachment-block {
  margin-top: 12px;
  border-top: 1px solid #e8eef1;
  padding-top: 10px;
  font-size: 0.82rem;
}

.attachment-block summary {
  display: flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
  font-weight: 600;
  color: #344c5e;
}

.attachment-count {
  color: var(--muted);
  font-size: 0.76rem;
  font-weight: 400;
}

.attachment-block ul {
  list-style: none;
  margin: 10px 0 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.attachment-block li {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 0.5rem;
  font-size: 0.8rem;
  border: 1px solid #e4ecf0;
  border-radius: var(--radius-sm);
  padding: 0.45rem 0.55rem;
  overflow-wrap: anywhere;
}

.progress-head,
.side-head,
.note-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 0.75rem;
  margin-bottom: 10px;
}

.progress-head h2,
.chapter-panel h2,
.note-card h2 {
  margin: 0;
  font-size: 1.02rem;
}

.progress-block {
  display: flex;
  flex-direction: column;
  gap: 6px;
  margin-bottom: 12px;
}

.progress-block.secondary {
  padding-top: 10px;
  border-top: 1px solid #edf2f4;
}

.progress-label {
  display: flex;
  justify-content: space-between;
  align-items: baseline;
  gap: 0.75rem;
  font-size: 0.86rem;
  color: #405669;
}

.progress-label strong {
  color: var(--accent-strong);
  font-size: 1rem;
}

.progress-track {
  height: 8px;
  background: #e7edf0;
  border-radius: 999px;
  overflow: hidden;
}

.progress-track.thin {
  height: 6px;
}

.progress-track span {
  display: block;
  height: 100%;
  border-radius: inherit;
  background: var(--accent);
  transition: width 0.2s ease;
}

.sync-status {
  margin: 8px 0 0;
  padding: 0.4rem 0.6rem;
  border-radius: var(--radius-sm);
  font-size: 0.8rem;
  background: var(--info-soft);
  color: #426071;
}

.sync-status.synced {
  background: var(--success-soft);
  color: var(--success);
}

.sync-status.syncing {
  background: var(--accent-soft);
  color: var(--accent-strong);
}

.sync-status.pending,
.sync-status.error {
  background: var(--danger-soft);
  color: var(--danger);
}

.technical-details {
  margin-top: 10px;
  border-top: 1px solid #e8eef1;
  padding-top: 8px;
}

.technical-details summary {
  cursor: pointer;
  color: var(--muted);
  font-size: 0.8rem;
}

.recovery-panel {
  margin-top: 8px;
  padding: 0.65rem 0.75rem;
  border: 1px solid #ecd2b3;
  border-radius: var(--radius-sm);
  background: var(--warn-soft);
  font-size: 0.8rem;
  display: flex;
  flex-direction: column;
  gap: 0.4rem;
}

.recovery-panel ul {
  margin: 0;
  padding-left: 1.1rem;
}

.chapter-panel {
  max-height: 300px;
  overflow-y: auto;
}

.side-head .hint {
  margin: 0;
}

.chapter-group {
  border-left: 3px solid transparent;
  padding: 2px 4px 4px 8px;
  border-radius: 4px;
}

.chapter-group + .chapter-group {
  margin-top: 8px;
}

.chapter-group.active {
  border-left-color: var(--accent);
  background: #f3f9f9;
}

.chapter-group h3 {
  margin: 6px 0 4px;
  font-size: 0.82rem;
  color: #405669;
  overflow-wrap: anywhere;
}

.video-item {
  width: 100%;
  display: flex;
  justify-content: space-between;
  gap: 0.4rem;
  padding: 0.42rem 0.5rem;
  border: 1px solid transparent;
  border-radius: var(--radius-sm);
  background: transparent;
  text-align: left;
  cursor: pointer;
  font-size: 0.8rem;
  color: #344c5e;
}

.video-item + .video-item {
  margin-top: 2px;
}

.video-item.active {
  background: var(--accent-soft);
  border-color: #a8cdd1;
  color: var(--accent-strong);
  font-weight: 700;
}

.video-item span {
  overflow-wrap: anywhere;
}

.video-item small {
  color: var(--muted);
  white-space: nowrap;
}

.chapter-quiz-link {
  display: block;
  margin-top: 5px;
  padding: 0.36rem 0.45rem;
  border: 1px solid #a8cdd1;
  border-radius: var(--radius-sm);
  background: var(--accent-soft);
  color: var(--accent-strong);
  text-align: center;
  font-size: 0.78rem;
  font-weight: 600;
  text-decoration: none;
}

.chapter-quiz-link:hover {
  background: #d3e9eb;
}

.note-card {
  display: flex;
  flex-direction: column;
}

.note-head button {
  white-space: nowrap;
}

.filter-row {
  display: flex;
  gap: 6px;
  flex-wrap: wrap;
  margin-bottom: 10px;
}

.filter-row input {
  flex: 1 1 140px;
  min-width: 120px;
}

.filter-row select {
  flex: 1 1 120px;
  min-width: 110px;
}

.note-draft {
  border: 1px solid #b8d5d8;
  background: #f5fbfb;
  border-radius: 8px;
  padding: 10px;
  margin-bottom: 10px;
}

.draft-head {
  display: flex;
  justify-content: space-between;
  gap: 8px;
  flex-wrap: wrap;
  font-size: 0.82rem;
  margin-bottom: 6px;
}

.lock {
  color: var(--accent-strong);
  font-size: 0.78rem;
  font-weight: 600;
}

.draft-hint {
  margin: 0 0 6px;
  color: #8a5a1f;
}

.note-draft textarea {
  width: 100%;
  resize: vertical;
  min-height: 88px;
  border: 1px solid var(--border-strong);
  border-radius: var(--radius-sm);
  padding: 0.5rem 0.6rem;
  font: inherit;
  font-size: 0.84rem;
  background: #fff;
}

.draft-meta {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 0.5rem;
  flex-wrap: wrap;
  margin-top: 6px;
}

.draft-actions {
  display: flex;
  gap: 6px;
  flex-wrap: wrap;
}

.note-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
  max-height: 360px;
  overflow-y: auto;
  padding-right: 2px;
}

.note-item {
  border: 1px solid #e4ecf0;
  border-radius: 8px;
  padding: 9px 10px;
  background: #fff;
}

.note-item.active {
  border-color: #9fc8cc;
  background: #f4fbfb;
}

.note-item-head {
  display: flex;
  justify-content: space-between;
  gap: 0.5rem;
  align-items: center;
}

.timestamp-button {
  min-height: 26px;
  padding: 0.1rem 0.45rem !important;
  border-color: #b8d5d8 !important;
  border-radius: 999px !important;
  background: var(--accent-soft) !important;
  color: var(--accent-strong) !important;
  font-size: 0.76rem !important;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
}

.note-video-meta {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.note-text {
  margin: 6px 0 8px;
  white-space: pre-wrap;
  word-break: break-word;
  overflow-wrap: anywhere;
  font-size: 0.84rem;
  color: #31475a;
}

.note-actions {
  display: flex;
  gap: 6px;
  align-items: center;
  flex-wrap: wrap;
}

.notes-empty {
  padding: 8px 0;
}

.hint {
  color: var(--muted);
  font-size: 0.78rem;
  margin: 0.2rem 0;
  line-height: 1.55;
}

.success {
  color: var(--success);
  font-size: 0.8rem;
  margin: 0.4rem 0;
}

.error {
  color: var(--danger);
  font-size: 0.8rem;
  margin: 0.4rem 0;
}

.banner.error {
  background: var(--danger-soft);
  border: 1px solid #efc8c2;
  color: #8d1c14;
  border-radius: var(--radius-sm);
  padding: 0.55rem 0.7rem;
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 0.5rem;
  margin: 0.5rem 0;
}

@media (max-width: 640px) {
  .page-header {
    flex-direction: column;
  }

  .page-header h1 {
    font-size: 1.3rem;
  }

  .card {
    padding: 13px;
  }

  .controls {
    gap: 7px;
  }

  .note-head {
    align-items: flex-start;
    flex-direction: column;
  }

  .note-head button {
    width: 100%;
  }
}
</style>
