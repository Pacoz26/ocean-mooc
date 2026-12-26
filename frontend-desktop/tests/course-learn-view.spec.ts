import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import CourseLearnView from '../renderer/src/views/CourseLearnView.vue'
import { desktopState } from '../renderer/src/store'
import {
  attachment,
  courseDetail,
  courseProgress,
  eventReceipt,
  fail,
  installBridge,
  ok,
  sessionResponse,
  studentProfile
} from './student-bridge'
import type {
  BridgeResult,
  NotePlaybackTarget,
  StudentCourseDetail,
  StudentNote,
  StudentVideoAccess
} from '../renderer/src/api'

const routes = [
  { path: '/', name: 'home', component: { template: '<div />' } },
  { path: '/login', name: 'login', component: { template: '<div />' } },
  { path: '/courses/:courseId', name: 'course-detail', component: { template: '<div />' } },
  { path: '/courses/:courseId/learn', name: 'learn', component: { template: '<div />' } },
  { path: '/courses/:courseId/quiz/:quizId', name: 'quiz', component: { template: '<div />' } }
]

function detailWithVideos(): StudentCourseDetail {
  return courseDetail({
    enrolled: true,
    chapterCount: 2,
    videoCount: 3,
    totalDurationSeconds: 180,
    chapters: [
      {
        id: 10,
        title: '第一章',
        sortOrder: 0,
        videos: [
          { id: 101, title: '视频一', durationSeconds: 60, sortOrder: 0 },
          { id: 102, title: '视频二', durationSeconds: 60, sortOrder: 1 }
        ],
        quizId: 301
      },
      {
        id: 11,
        title: '第二章',
        sortOrder: 1,
        videos: [{ id: 103, title: '视频三', durationSeconds: 60, sortOrder: 0 }],
        quizId: null
      }
    ]
  })
}

function video(id: number, title: string): StudentVideoAccess {
  return {
    id,
    chapterId: id === 103 ? 11 : 10,
    courseId: 1,
    chapterTitle: id === 103 ? '第二章' : '第一章',
    courseName: '海洋数据科学',
    title,
    url: `https://media.example.com/${id}.mp4`,
    durationSeconds: 60,
    resourceStatus: 'VALID'
  }
}

function note(overrides: Partial<StudentNote> = {}): StudentNote {
  return {
    id: 5,
    studentId: 1,
    courseId: 1,
    chapterId: 10,
    videoId: 101,
    videoTitle: '视频一',
    timestampSeconds: 12,
    text: '已有笔记',
    createdAt: '2026-12-24T08:00:00Z',
    updatedAt: '2026-12-24T08:00:00Z',
    version: 2,
    ...overrides
  }
}

async function mountLearn(courseId = 1) {
  const router = createRouter({ history: createMemoryHistory(), routes })
  await router.push(`/courses/${courseId}/learn`)
  await router.isReady()
  return mount(CourseLearnView, { global: { plugins: [router] } })
}

function prepVideo(wrapper: Awaited<ReturnType<typeof mountLearn>>) {
  const el = wrapper.find('[data-testid="learn-video"]').element as HTMLVideoElement
  let time = 0
  Object.defineProperty(el, 'currentTime', {
    configurable: true,
    get: () => time,
    set: (value: number) => {
      time = value
    }
  })
  Object.defineProperty(el, 'duration', { configurable: true, value: 60 })
  Object.defineProperty(el, 'paused', { configurable: true, value: true, writable: true })
  Object.defineProperty(el, 'playbackRate', { configurable: true, value: 1, writable: true })
  el.load = vi.fn()
  el.play = vi.fn(async () => {
    Object.defineProperty(el, 'paused', { configurable: true, value: false })
    el.dispatchEvent(new Event('play'))
  })
  el.pause = vi.fn(() => {
    Object.defineProperty(el, 'paused', { configurable: true, value: true })
    el.dispatchEvent(new Event('pause'))
  })
  return el
}

describe('desktop course learn player', () => {
  beforeEach(() => {
    delete window.oceanApi
    localStorage.clear()
    desktopState.profile = null
  })

  it('switches chapter videos, shows buffering/error states, and keeps notes visible on media failure', async () => {
    const bridge = installBridge()
    vi.mocked(bridge.student.course).mockResolvedValue(ok(detailWithVideos()))
    vi.mocked(bridge.student.attachments).mockResolvedValue(ok([attachment({ id: 20 })]))
    vi.mocked(bridge.student.notes).mockResolvedValue(
      ok({ items: [note()], page: 0, size: 100, totalElements: 1, totalPages: 1 })
    )
    vi.mocked(bridge.student.video).mockImplementation(async (id: number) => {
      if (id === 103) {
        return fail(404, 'NOT_FOUND', 'Video not available')
      }
      return ok(video(id, id === 101 ? '视频一' : '视频二'))
    })
    const wrapper = await mountLearn(1)
    await flushPromises()

    expect(bridge.student.video).toHaveBeenCalledWith(101)
    expect(wrapper.find('[data-testid="learn-selected-title"]').text()).toBe('视频一')
    expect(wrapper.find('[data-testid="chapter-tree"]').text()).toContain('第一章')
    expect(wrapper.find('[data-testid="chapter-tree"]').text()).toContain('第二章')
    expect(wrapper.find('[data-testid="learn-attachment-20"]').exists()).toBe(true)
    expect(wrapper.find('[data-testid="note-item-5"]').text()).toContain('已有笔记')

    const videoEl = prepVideo(wrapper)
    await wrapper.find('[data-testid="learn-video"]').trigger('loadedmetadata')
    expect(wrapper.find('[data-testid="learn-duration"]').text()).toBe('01:00')
    await wrapper.find('[data-testid="learn-video"]').trigger('waiting')
    expect(wrapper.find('[data-testid="learn-buffering"]').exists()).toBe(true)
    await wrapper.find('[data-testid="learn-video"]').trigger('canplay')
    expect(wrapper.find('[data-testid="learn-buffering"]').exists()).toBe(false)

    videoEl.currentTime = 12
    await wrapper.find('[data-testid="learn-video"]').trigger('timeupdate')
    expect(wrapper.find('[data-testid="learn-current-time"]').text()).toBe('00:12')
    await wrapper.find('[data-testid="learn-play-toggle"]').trigger('click')
    await flushPromises()
    expect(videoEl.play).toHaveBeenCalledTimes(1)
    await wrapper.find('[data-testid="learn-play-toggle"]').trigger('click')
    expect(videoEl.pause).toHaveBeenCalled()

    await wrapper.find('[data-testid="learn-video-item-102"]').trigger('click')
    await flushPromises()
    expect(bridge.student.video).toHaveBeenCalledWith(102)
    expect(wrapper.find('[data-testid="learn-selected-title"]').text()).toBe('视频二')
    expect(videoEl.load).toHaveBeenCalled()

    await wrapper.find('[data-testid="learn-video-item-103"]').trigger('click')
    await flushPromises()
    expect(wrapper.find('[data-testid="learn-media-error"]').text()).toContain('未发布、已下架或不存在')
    // Notes remain usable even when media loading fails.
    expect(wrapper.find('[data-testid="note-panel"]').exists()).toBe(true)
    expect(wrapper.find('[data-testid="note-item-5"]').text()).toContain('已有笔记')
  })

  it('ignores stale media responses when switching videos quickly', async () => {
    const bridge = installBridge()
    vi.mocked(bridge.student.course).mockResolvedValue(ok(detailWithVideos()))
    vi.mocked(bridge.student.attachments).mockResolvedValue(ok([]))
    vi.mocked(bridge.student.notes).mockResolvedValue(ok({ items: [], page: 0, size: 100, totalElements: 0, totalPages: 0 }))
    const slow = Promise.withResolvers<BridgeResult<StudentVideoAccess>>()
    vi.mocked(bridge.student.video).mockImplementation(async (id: number) => {
      if (id === 101) {
        return ok(video(101, '视频一'))
      }
      if (id === 102) {
        return slow.promise
      }
      return ok(video(103, '视频三'))
    })
    const wrapper = await mountLearn(1)
    await flushPromises()
    await wrapper.find('[data-testid="learn-video-item-102"]').trigger('click')
    await wrapper.find('[data-testid="learn-video-item-103"]').trigger('click')
    await flushPromises()
    expect(wrapper.find('[data-testid="learn-selected-title"]').text()).toBe('视频三')

    slow.resolve(ok(video(102, '视频二')))
    await flushPromises()
    expect(wrapper.find('[data-testid="learn-selected-title"]').text()).toBe('视频三')
  })
})

function playbackTarget(overrides: Partial<NotePlaybackTarget> = {}): NotePlaybackTarget {
  return {
    noteId: 5,
    courseId: 1,
    chapterId: 10,
    videoId: 101,
    videoTitle: '视频一',
    timestampSeconds: 25.5,
    text: '已有笔记',
    available: true,
    reason: null,
    media: video(101, '视频一'),
    ...overrides
  }
}

describe('desktop timestamp notes', () => {
  beforeEach(() => {
    delete window.oceanApi
    localStorage.clear()
    desktopState.profile = null
  })

  it('locks video/time on click, keeps draft ownership across source switches, and validates text', async () => {
    const bridge = installBridge()
    vi.mocked(bridge.student.course).mockResolvedValue(ok(detailWithVideos()))
    vi.mocked(bridge.student.attachments).mockResolvedValue(ok([]))
    vi.mocked(bridge.student.notes).mockResolvedValue(ok({ items: [], page: 0, size: 100, totalElements: 0, totalPages: 0 }))
    vi.mocked(bridge.student.video).mockImplementation(async (id: number) =>
      ok(video(id, id === 101 ? '视频一' : id === 102 ? '视频二' : '视频三'))
    )
    vi.mocked(bridge.student.createNote).mockResolvedValue(ok(note({ id: 9, text: '12秒笔记' })))

    const wrapper = await mountLearn(1)
    await flushPromises()
    const videoEl = prepVideo(wrapper)
    await wrapper.find('[data-testid="learn-video"]').trigger('loadedmetadata')
    videoEl.currentTime = 12
    await wrapper.find('[data-testid="learn-video"]').trigger('timeupdate')

    await wrapper.find('[data-testid="new-note"]').trigger('click')
    expect(wrapper.find('[data-testid="draft-lock-label"]').text()).toContain('视频一')
    expect(wrapper.find('[data-testid="draft-lock-label"]').text()).toContain('00:12')

    // Time moves on; the draft timestamp stays at the click moment.
    videoEl.currentTime = 30
    await wrapper.find('[data-testid="learn-video"]').trigger('timeupdate')
    expect(wrapper.find('[data-testid="draft-lock-label"]').text()).toContain('00:12')
    await wrapper.find('[data-testid="note-textarea"]').setValue('12秒笔记')
    await wrapper.find('[data-testid="save-note"]').trigger('click')
    await flushPromises()
    expect(bridge.student.createNote).toHaveBeenCalledWith({
      requestId: expect.any(String),
      courseId: 1,
      videoId: 101,
      timestampSeconds: 12,
      text: '12秒笔记'
    })
    expect(wrapper.find('[data-testid="note-message"]').text()).toContain('笔记已保存')

    // Blank text is blocked before calling the API.
    await wrapper.find('[data-testid="new-note"]').trigger('click')
    await wrapper.find('[data-testid="save-note"]').trigger('click')
    expect(wrapper.find('[data-testid="note-error"]').text()).toContain('不能为空')
    expect(bridge.student.createNote).toHaveBeenCalledTimes(1)

    // Switching video keeps the draft bound to the original video.
    await wrapper.find('[data-testid="note-textarea"]').setValue('切视频草稿')
    await wrapper.find('[data-testid="learn-video-item-102"]').trigger('click')
    await flushPromises()
    await wrapper.find('[data-testid="save-note"]').trigger('click')
    await flushPromises()
    expect(bridge.student.createNote).toHaveBeenLastCalledWith(
      expect.objectContaining({ videoId: 101, text: '切视频草稿' })
    )
  })

  it('filters notes, confirms deletion, and preserves draft on version conflict', async () => {
    const bridge = installBridge()
    vi.mocked(bridge.student.course).mockResolvedValue(ok(detailWithVideos()))
    vi.mocked(bridge.student.attachments).mockResolvedValue(ok([]))
    vi.mocked(bridge.student.video).mockResolvedValue(ok(video(101, '视频一')))
    vi.mocked(bridge.student.notes).mockResolvedValue(
      ok({ items: [note()], page: 0, size: 100, totalElements: 1, totalPages: 1 })
    )
    vi.mocked(bridge.student.updateNote).mockResolvedValueOnce(
      fail(409, 'VERSION_CONFLICT', 'Note version conflict')
    )
    vi.mocked(bridge.student.updateNote).mockResolvedValue(ok(note({ text: '我的草稿', version: 4 })))
    vi.mocked(bridge.student.deleteNote).mockResolvedValue(ok(null))

    const wrapper = await mountLearn(1)
    await flushPromises()

    await wrapper.find('[data-testid="note-keyword"]').setValue('已有')
    await wrapper.find('[data-testid="apply-note-filter"]').trigger('click')
    await flushPromises()
    expect(bridge.student.notes).toHaveBeenLastCalledWith(
      expect.objectContaining({ courseId: 1, keyword: '已有', videoId: undefined })
    )
    await wrapper.find('[data-testid="note-video-filter"]').setValue(101)
    await wrapper.find('[data-testid="note-video-filter"]').trigger('change')
    await flushPromises()
    expect(bridge.student.notes).toHaveBeenLastCalledWith(
      expect.objectContaining({ videoId: 101 })
    )

    // Edit -> conflict keeps the draft text; refresh updates version then save succeeds.
    await wrapper.find('[data-testid="edit-note-5"]').trigger('click')
    await wrapper.find('[data-testid="note-textarea"]').setValue('我的草稿')
    await wrapper.find('[data-testid="save-note"]').trigger('click')
    await flushPromises()
    expect(wrapper.find('[data-testid="note-error"]').text()).toContain('其他窗口')
    expect((wrapper.find('[data-testid="note-textarea"]').element as HTMLTextAreaElement).value).toBe('我的草稿')
    expect(wrapper.find('[data-testid="refresh-conflict-note"]').exists()).toBe(true)
    vi.mocked(bridge.student.notes).mockResolvedValue(
      ok({ items: [note({ text: '服务器最新', version: 3 })], page: 0, size: 100, totalElements: 1, totalPages: 1 })
    )
    await wrapper.find('[data-testid="refresh-conflict-note"]').trigger('click')
    await flushPromises()
    await wrapper.find('[data-testid="save-note"]').trigger('click')
    await flushPromises()
    expect(bridge.student.updateNote).toHaveBeenLastCalledWith({
      noteId: 5,
      timestampSeconds: 12,
      text: '我的草稿',
      version: 3
    })

    // Delete requires confirmation; cancel keeps the note.
    await wrapper.find('[data-testid="delete-note-5"]').trigger('click')
    expect(wrapper.find('[data-testid="confirm-delete-note-5"]').exists()).toBe(true)
    await wrapper.find('[data-testid="cancel-delete-note-5"]').trigger('click')
    expect(bridge.student.deleteNote).not.toHaveBeenCalled()
    await wrapper.find('[data-testid="delete-note-5"]').trigger('click')
    await wrapper.find('[data-testid="confirm-delete-note-5"]').trigger('click')
    await flushPromises()
    expect(bridge.student.deleteNote).toHaveBeenCalledWith(5)
    expect(wrapper.find('[data-testid="note-message"]').text()).toContain('笔记已删除')
  })
})

describe('E-SEEK note seeking', () => {
  beforeEach(() => {
    delete window.oceanApi
    localStorage.clear()
    desktopState.profile = null
  })

  it('re-fetches authorization, switches video, waits metadata, seeks within 1s, highlights chapter, and retries unavailable targets', async () => {
    const bridge = installBridge()
    vi.mocked(bridge.student.course).mockResolvedValue(ok(detailWithVideos()))
    vi.mocked(bridge.student.attachments).mockResolvedValue(ok([]))
    vi.mocked(bridge.student.notes).mockResolvedValue(
      ok({
        items: [note({ id: 5, videoId: 103, videoTitle: '视频三', timestampSeconds: 25.5, text: '跨章定位笔记' })],
        page: 0,
        size: 100,
        totalElements: 1,
        totalPages: 1
      })
    )
    vi.mocked(bridge.student.video).mockImplementation(async (id: number) =>
      ok(video(id, id === 101 ? '视频一' : id === 102 ? '视频二' : '视频三'))
    )
    vi.mocked(bridge.student.notePlaybackTarget)
      .mockResolvedValueOnce(
        ok(playbackTarget({ noteId: 5, videoId: 103, available: false, reason: 'COURSE_UNAVAILABLE', media: null }))
      )
      .mockResolvedValue(
        ok(
          playbackTarget({
            noteId: 5,
            videoId: 103,
            chapterId: 11,
            videoTitle: '视频三',
            timestampSeconds: 25.5,
            media: video(103, '视频三')
          })
        )
      )

    const wrapper = await mountLearn(1)
    await flushPromises()
    const videoEl = prepVideo(wrapper)
    await wrapper.find('[data-testid="learn-video"]').trigger('loadedmetadata')

    await wrapper.find('[data-testid="seek-note-5"]').trigger('click')
    await flushPromises()
    expect(wrapper.find('[data-testid="note-item-5"]').text()).toContain('跨章定位笔记')
    expect(wrapper.find('[data-testid="seek-error"]').text()).toContain('保留')
    expect(wrapper.find('[data-testid="retry-seek"]').exists()).toBe(true)
    expect(bridge.student.video).not.toHaveBeenCalledWith(103)

    await wrapper.find('[data-testid="retry-seek"]').trigger('click')
    await flushPromises()
    expect(bridge.student.notePlaybackTarget).toHaveBeenCalledTimes(2)
    expect(bridge.student.video).toHaveBeenCalledWith(103)
    expect(wrapper.find('[data-testid="learn-selected-title"]').text()).toBe('视频三')
    expect(wrapper.find('[data-testid="learn-chapter-11"]').classes()).toContain('active')

    await wrapper.find('[data-testid="learn-video"]').trigger('loadedmetadata')
    await flushPromises()
    expect(Math.abs(videoEl.currentTime - 25.5)).toBeLessThanOrEqual(1)
    expect(wrapper.find('[data-testid="seek-message"]').text()).toContain('00:25')
    expect(wrapper.find('[data-testid="note-item-5"]').text()).toContain('跨章定位笔记')
  })

  it('ignores stale playback-target responses when clicking notes quickly', async () => {
    const bridge = installBridge()
    vi.mocked(bridge.student.course).mockResolvedValue(ok(detailWithVideos()))
    vi.mocked(bridge.student.attachments).mockResolvedValue(ok([]))
    vi.mocked(bridge.student.notes).mockResolvedValue(
      ok({
        items: [
          note({ id: 5, videoId: 102, videoTitle: '视频二', timestampSeconds: 10, text: '笔记A' }),
          note({ id: 6, videoId: 103, videoTitle: '视频三', timestampSeconds: 20, text: '笔记B' })
        ],
        page: 0,
        size: 100,
        totalElements: 2,
        totalPages: 2
      })
    )
    vi.mocked(bridge.student.video).mockImplementation(async (id: number) =>
      ok(video(id, id === 101 ? '视频一' : id === 102 ? '视频二' : '视频三'))
    )
    const slow = Promise.withResolvers<BridgeResult<NotePlaybackTarget>>()
    vi.mocked(bridge.student.notePlaybackTarget).mockImplementation(async (noteId: number) => {
      if (noteId === 5) {
        return slow.promise
      }
      return ok(
        playbackTarget({
          noteId: 6,
          videoId: 103,
          chapterId: 11,
          videoTitle: '视频三',
          timestampSeconds: 20,
          media: video(103, '视频三')
        })
      )
    })

    const wrapper = await mountLearn(1)
    await flushPromises()
    prepVideo(wrapper)
    await wrapper.find('[data-testid="learn-video"]').trigger('loadedmetadata')

    await wrapper.find('[data-testid="seek-note-5"]').trigger('click')
    await wrapper.find('[data-testid="seek-note-6"]').trigger('click')
    await flushPromises()
    expect(wrapper.find('[data-testid="learn-selected-title"]').text()).toBe('视频三')

    slow.resolve(
      ok(
        playbackTarget({
          noteId: 5,
          videoId: 102,
          videoTitle: '视频二',
          timestampSeconds: 10,
          media: video(102, '视频二')
        })
      )
    )
    await flushPromises()
    expect(wrapper.find('[data-testid="learn-selected-title"]').text()).toBe('视频三')
  })
})

describe('E-SYNC progress and E-REC recovery', () => {
  beforeEach(() => {
    delete window.oceanApi
    localStorage.clear()
    desktopState.profile = null
  })

  it('restores last position, reports periodic/pause/seek/rate events, and shows synced only after confirmation', async () => {
    desktopState.profile = studentProfile
    const bridge = installBridge()
    vi.mocked(bridge.student.course).mockResolvedValue(ok(detailWithVideos()))
    vi.mocked(bridge.student.attachments).mockResolvedValue(ok([]))
    vi.mocked(bridge.student.notes).mockResolvedValue(ok({ items: [], page: 0, size: 100, totalElements: 0, totalPages: 0 }))
    vi.mocked(bridge.student.video).mockResolvedValue(ok(video(101, '视频一')))
    vi.mocked(bridge.student.courseProgress).mockResolvedValue(
      ok(
        courseProgress({
          videos: [
            {
              videoId: 101,
              chapterId: 10,
              title: '视频一',
              durationSeconds: 60,
              coveredSeconds: 12,
              progressPercent: 20,
              completed: false,
              lastPositionSeconds: 12,
              activeSeconds: 12,
              updatedAt: '2026-12-24T08:00:00Z'
            }
          ]
        })
      )
    )
    vi.mocked(bridge.student.createLearningSession).mockResolvedValue(ok(sessionResponse()))
    vi.mocked(bridge.student.submitProgressEvent).mockResolvedValue(ok(eventReceipt()))

    const wrapper = await mountLearn(1)
    await flushPromises()
    const videoEl = prepVideo(wrapper)
    await wrapper.find('[data-testid="learn-video"]').trigger('loadedmetadata')
    await flushPromises()
    expect(Math.abs(videoEl.currentTime - 12)).toBeLessThanOrEqual(0.001)
    expect(wrapper.find('[data-testid="seek-message"]').text()).toContain('恢复到上次位置')

    videoEl.currentTime = 0
    await wrapper.find('[data-testid="learn-video"]').trigger('timeupdate')
    await wrapper.find('[data-testid="learn-play-toggle"]').trigger('click')
    await flushPromises()
    expect(bridge.student.createLearningSession).toHaveBeenCalledWith({
      courseId: 1,
      videoId: 101
    })

    videoEl.currentTime = 15
    await wrapper.find('[data-testid="learn-video"]').trigger('timeupdate')
    await flushPromises()
    expect(bridge.student.submitProgressEvent).toHaveBeenNthCalledWith(1, {
      sessionId: 71,
      sequence: 1,
      fromSeconds: 0,
      toSeconds: 15,
      positionSeconds: 15,
      activeSeconds: 15,
      playbackRate: 1
    })

    videoEl.currentTime = 20
    const seek = wrapper.find('[data-testid="learn-seek"]')
    ;(seek.element as HTMLInputElement).value = '30'
    await seek.trigger('input')
    await flushPromises()
    expect(bridge.student.submitProgressEvent).toHaveBeenNthCalledWith(2, {
      sessionId: 71,
      sequence: 2,
      fromSeconds: 15,
      toSeconds: 20,
      positionSeconds: 20,
      activeSeconds: 5,
      playbackRate: 1
    })
    expect(videoEl.currentTime).toBe(30)

    videoEl.currentTime = 35
    await wrapper.find('[data-testid="learn-play-toggle"]').trigger('click')
    await flushPromises()
    expect(bridge.student.submitProgressEvent).toHaveBeenNthCalledWith(3, {
      sessionId: 71,
      sequence: 3,
      fromSeconds: 30,
      toSeconds: 35,
      positionSeconds: 35,
      activeSeconds: 5,
      playbackRate: 1
    })
    expect(wrapper.find('[data-testid="sync-status"]').text()).toContain('进度已同步')

    await wrapper.find('[data-testid="learn-play-toggle"]').trigger('click')
    await flushPromises()
    await wrapper.find('[data-testid="learn-rate"]').setValue('1.5')
    await flushPromises()
    videoEl.currentTime = 50
    await wrapper.find('[data-testid="learn-play-toggle"]').trigger('click')
    await flushPromises()
    expect(bridge.student.submitProgressEvent).toHaveBeenNthCalledWith(4, {
      sessionId: 71,
      sequence: 4,
      fromSeconds: 35,
      toSeconds: 50,
      positionSeconds: 50,
      activeSeconds: 10,
      playbackRate: 1.5
    })
  })

  it('sends progress events strictly serially', async () => {
    desktopState.profile = studentProfile
    const bridge = installBridge()
    vi.mocked(bridge.student.course).mockResolvedValue(ok(detailWithVideos()))
    vi.mocked(bridge.student.attachments).mockResolvedValue(ok([]))
    vi.mocked(bridge.student.notes).mockResolvedValue(ok({ items: [], page: 0, size: 100, totalElements: 0, totalPages: 0 }))
    vi.mocked(bridge.student.video).mockResolvedValue(ok(video(101, '视频一')))
    vi.mocked(bridge.student.createLearningSession).mockResolvedValue(ok(sessionResponse()))
    const first = Promise.withResolvers<BridgeResult<never>>()
    vi.mocked(bridge.student.submitProgressEvent)
      .mockImplementationOnce(() => first.promise as never)
      .mockResolvedValue(ok(eventReceipt({ sequence: 2 })))

    const wrapper = await mountLearn(1)
    await flushPromises()
    const videoEl = prepVideo(wrapper)
    await wrapper.find('[data-testid="learn-video"]').trigger('loadedmetadata')
    await wrapper.find('[data-testid="learn-play-toggle"]').trigger('click')
    await flushPromises()
    videoEl.currentTime = 15
    await wrapper.find('[data-testid="learn-video"]').trigger('timeupdate')
    videoEl.currentTime = 20
    await wrapper.find('[data-testid="learn-play-toggle"]').trigger('click')
    await flushPromises()
    expect(bridge.student.submitProgressEvent).toHaveBeenCalledTimes(1)

    first.resolve(ok(eventReceipt()) as never)
    await flushPromises()
    expect(bridge.student.submitProgressEvent).toHaveBeenCalledTimes(2)
    expect(bridge.student.submitProgressEvent).toHaveBeenNthCalledWith(
      2,
      expect.objectContaining({ sequence: 2, fromSeconds: 15, toSeconds: 20, activeSeconds: 5 })
    )
  })

  it('caches unconfirmed progress, queries the server result before retrying, and avoids double counting', async () => {
    desktopState.profile = studentProfile
    const bridge = installBridge()
    vi.mocked(bridge.student.course).mockResolvedValue(ok(detailWithVideos()))
    vi.mocked(bridge.student.attachments).mockResolvedValue(ok([]))
    vi.mocked(bridge.student.notes).mockResolvedValue(ok({ items: [], page: 0, size: 100, totalElements: 0, totalPages: 0 }))
    vi.mocked(bridge.student.video).mockResolvedValue(ok(video(101, '视频一')))
    vi.mocked(bridge.student.createLearningSession).mockResolvedValue(ok(sessionResponse()))
    vi.mocked(bridge.student.submitProgressEvent)
      .mockResolvedValueOnce(fail(0, 'NETWORK_ERROR', '无法连接服务器'))
      .mockResolvedValue(ok(eventReceipt()))
    vi.mocked(bridge.student.progressEvent).mockResolvedValue(
      ok(eventReceipt({ replayed: true, fromSeconds: 0, toSeconds: 10, positionSeconds: 10, activeSeconds: 10 }))
    )

    const wrapper = await mountLearn(1)
    await flushPromises()
    const videoEl = prepVideo(wrapper)
    await wrapper.find('[data-testid="learn-video"]').trigger('loadedmetadata')
    await wrapper.find('[data-testid="learn-play-toggle"]').trigger('click')
    await flushPromises()
    videoEl.currentTime = 10
    await wrapper.find('[data-testid="learn-play-toggle"]').trigger('click')
    await flushPromises()
    expect(wrapper.find('[data-testid="sync-status"]').text()).toContain('进度未同步')
    expect(wrapper.find('[data-testid="recovery-panel"]').exists()).toBe(true)

    await wrapper.find('[data-testid="recover-pending"]').trigger('click')
    await flushPromises()
    expect(bridge.student.progressEvent).toHaveBeenCalledWith(71, 1)
    expect(bridge.student.submitProgressEvent).toHaveBeenCalledTimes(1)
    expect(wrapper.find('[data-testid="recovery-message"]').text()).toContain('查回')
    expect(wrapper.find('[data-testid="recovery-panel"]').exists()).toBe(false)
    expect(wrapper.find('[data-testid="sync-status"]').text()).toContain('进度已同步')
  })

  it('does not backfill active time for an expired session and keeps pending notes per account across restart', async () => {
    desktopState.profile = studentProfile
    const bridge = installBridge()
    vi.mocked(bridge.student.course).mockResolvedValue(ok(detailWithVideos()))
    vi.mocked(bridge.student.attachments).mockResolvedValue(ok([]))
    vi.mocked(bridge.student.notes).mockResolvedValue(ok({ items: [], page: 0, size: 100, totalElements: 0, totalPages: 0 }))
    vi.mocked(bridge.student.video).mockResolvedValue(ok(video(101, '视频一')))
    vi.mocked(bridge.student.createLearningSession).mockResolvedValue(ok(sessionResponse()))
    vi.mocked(bridge.student.submitProgressEvent)
      .mockResolvedValueOnce(fail(0, 'NETWORK_ERROR', '无法连接服务器'))
      .mockResolvedValueOnce(fail(409, 'SESSION_INVALID', 'Learning session is expired'))
    vi.mocked(bridge.student.progressEvent).mockResolvedValue(fail(404, 'NOT_FOUND', 'missing'))
    vi.mocked(bridge.student.createNote).mockResolvedValueOnce(fail(0, 'NETWORK_ERROR', '无法连接服务器'))
    vi.mocked(bridge.student.noteByRequest).mockResolvedValue(
      ok(note({ id: 99, text: '断网笔记' }))
    )
    vi.mocked(bridge.student.courseProgress).mockResolvedValue(ok(courseProgress()))

    const first = await mountLearn(1)
    await flushPromises()
    const videoEl = prepVideo(first)
    await first.find('[data-testid="learn-video"]').trigger('loadedmetadata')
    await first.find('[data-testid="learn-play-toggle"]').trigger('click')
    await flushPromises()
    videoEl.currentTime = 10
    await first.find('[data-testid="learn-play-toggle"]').trigger('click')
    await flushPromises()

    videoEl.currentTime = 12
    await first.find('[data-testid="learn-video"]').trigger('timeupdate')
    await first.find('[data-testid="new-note"]').trigger('click')
    await first.find('[data-testid="note-textarea"]').setValue('断网笔记')
    await first.find('[data-testid="save-note"]').trigger('click')
    await flushPromises()
    expect(first.find('[data-testid="note-error"]').text()).toContain('未确认')
    expect(first.find('[data-testid="recovery-panel"]').exists()).toBe(true)
    const requestId = vi.mocked(bridge.student.createNote).mock.calls[0][0].requestId
    expect(requestId).toBeTruthy()
    first.unmount()

    // Another account must not see or recover the first account's cached text.
    desktopState.profile = { ...studentProfile, id: 2, username: 'student2', displayName: '学生乙' }
    const other = await mountLearn(1)
    await flushPromises()
    expect(other.find('[data-testid="recovery-panel"]').exists()).toBe(false)
    other.unmount()

    desktopState.profile = studentProfile
    const second = await mountLearn(1)
    await flushPromises()
    expect(second.find('[data-testid="recovery-panel"]').text()).toContain('未确认笔记')
    await second.find('[data-testid="recover-pending"]').trigger('click')
    await flushPromises()
    expect(bridge.student.noteByRequest).toHaveBeenCalledWith(requestId)
    // Expired event is queried, rejected with SESSION_INVALID, and not backfilled.
    expect(bridge.student.progressEvent).toHaveBeenCalledWith(71, 1)
    expect(second.find('[data-testid="recovery-error"]').text()).toContain('过期')
    expect(second.find('[data-testid="recovery-panel"]').exists()).toBe(false)
    expect(bridge.student.submitProgressEvent).toHaveBeenCalledTimes(2)
    expect(bridge.student.createNote).toHaveBeenCalledTimes(1)
  })
})

describe('F-STUDENT chapter quiz entry', () => {
  beforeEach(() => {
    desktopState.profile = studentProfile
    desktopState.info = null
    localStorage.clear()
    delete window.oceanApi
  })

  it('links chapters with a configured quiz to the desktop quiz page', async () => {
    const bridge = installBridge()
    vi.mocked(bridge.student.course).mockResolvedValue(ok(detailWithVideos()))
    vi.mocked(bridge.student.attachments).mockResolvedValue(ok([]))
    vi.mocked(bridge.student.notes).mockResolvedValue(
      ok({ items: [], page: 0, size: 100, totalElements: 0, totalPages: 0 })
    )
    vi.mocked(bridge.student.video).mockResolvedValue(ok(video(101, '视频一')))

    const wrapper = await mountLearn(1)
    await flushPromises()

    const link = wrapper.find('[data-testid="learn-chapter-quiz-10"]')
    expect(link.exists()).toBe(true)
    expect(link.text()).toBe('进入本章测验')
    expect(link.attributes('href')).toContain('/courses/1/quiz/301')
    expect(wrapper.find('[data-testid="learn-chapter-quiz-11"]').exists()).toBe(false)
  })
})
