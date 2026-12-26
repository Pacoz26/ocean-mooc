<script setup lang="ts">
import { computed, onMounted, onUnmounted, reactive, ref, watch } from 'vue'
import { RouterLink, onBeforeRouteLeave, useRoute, useRouter } from 'vue-router'
import AppErrorBanner from '../components/AppErrorBanner.vue'
import AppFormField from '../components/AppFormField.vue'
import { ApiError } from '../api/http'
import {
  createAttachment,
  createChapter,
  createVideo,
  deleteAttachment,
  deleteChapter,
  deleteVideo,
  getCourseCompleteness,
  getTeacherCourse,
  listTeacherCategories,
  listTeacherReviews,
  previewTeacherCourse,
  reorderAttachments,
  reorderChapters,
  reorderVideos,
  reviseTeacherCourse,
  submitTeacherCourse,
  updateAttachment,
  updateChapter,
  updateCourse,
  updateVideo,
  type Attachment,
  type Category,
  type Chapter,
  type Completeness,
  type CourseDetail,
  type CourseReview,
  type ResourceStatus,
  type Video
} from '../api/course'
import { authState, clearSession } from '../stores/auth'
import { focusRouteTarget } from '../utils/anchors'
import { apiErrorMessage, isResultUnknown, isVersionConflict } from '../utils/errors'
import {
  completenessLabel,
  courseStatusLabels,
  formatTime,
  normalizeBasicPayload,
  reorderIds,
  resourceStatusLabels,
  validateAttachmentInput,
  validateBasicInfo,
  validateVideoInput
} from '../utils/course'
import { reviewStatusLabels } from '../utils/review'

const route = useRoute()
const router = useRouter()

const courseId = computed(() => Number(route.params.courseId))
const token = computed(() => authState.token)

const course = ref<CourseDetail | null>(null)
const categories = ref<Category[]>([])
const completeness = ref<Completeness | null>(null)
const completenessLoading = ref(false)
const reviews = ref<CourseReview[]>([])
const reviewsLoading = ref(false)
const preview = ref<CourseDetail | null>(null)
const previewLoading = ref(false)

const loading = ref(false)
const busy = ref(false)
const pageError = ref('')
const actionError = ref('')
const notice = ref('')
const conflict = ref(false)
const submitConfirm = ref(false)
const reviseConfirm = ref(false)
const saveState = ref<'idle' | 'saving' | 'saved' | 'error' | 'unknown'>('idle')

const form = reactive({
  courseName: '',
  coverUrl: '',
  description: '',
  categoryId: null as number | null
})
const fieldErrors = reactive({ courseName: '', coverUrl: '', description: '' })
const baseline = ref('')

const newChapterTitle = ref('')
const selectedChapterId = ref<number | null>(null)
const selectedVideoId = ref<number | null>(null)
const selectedAttachmentId = ref<number | null>(null)
const editingChapterId = ref<number | null>(null)
const chapterTitleDraft = ref('')
const deleteChapterConfirmId = ref<number | null>(null)

const videoFormChapterId = ref<number | null>(null)
const newVideoForm = reactive({
  title: '',
  url: '',
  durationSeconds: 60,
  resourceStatus: 'PENDING_CHECK' as ResourceStatus
})
const editingVideoId = ref<number | null>(null)
const videoEditForm = reactive({
  title: '',
  url: '',
  durationSeconds: 60,
  resourceStatus: 'PENDING_CHECK' as ResourceStatus
})
const deleteVideoConfirmId = ref<number | null>(null)

const attachmentFormChapterId = ref<number | null>(null)
const newAttachmentForm = reactive({
  name: '',
  url: '',
  resourceStatus: 'PENDING_CHECK' as ResourceStatus
})
const editingAttachmentId = ref<number | null>(null)
const attachmentEditForm = reactive({
  name: '',
  url: '',
  resourceStatus: 'PENDING_CHECK' as ResourceStatus
})
const deleteAttachmentConfirmId = ref<number | null>(null)

const resourceStatuses: ResourceStatus[] = ['PENDING_CHECK', 'VALID', 'INVALID']

const editable = computed(() => course.value?.status === 'DRAFT')
const structureFrozen = computed(() => Boolean(course.value?.everPublished))
const canRevise = computed(
  () => course.value?.status === 'REJECTED' || course.value?.status === 'OFFLINE'
)
const latestReview = computed(() => reviews.value[0] ?? null)
const latestReviewReason = computed(() => {
  const latest = latestReview.value
  if (!latest) {
    return ''
  }
  if (latest.reviewStatus === 'REJECTED' || latest.reviewStatus === 'OFFLINE') {
    return latest.reviewComment ?? ''
  }
  return ''
})
const selectedChapter = computed(
  () => course.value?.chapters.find((chapter) => chapter.id === selectedChapterId.value) ?? null
)
const enabledCategoryIds = computed(() => new Set(categories.value.map((item) => item.id)))
const currentCategoryDisabled = computed(
  () =>
    Boolean(course.value?.categoryId) &&
    !enabledCategoryIds.value.has(course.value!.categoryId as number)
)

function serializeForm(): string {
  return JSON.stringify({
    courseName: form.courseName,
    coverUrl: form.coverUrl,
    description: form.description,
    categoryId: form.categoryId
  })
}

const basicDirty = computed(() => Boolean(course.value) && serializeForm() !== baseline.value)
const hasUnsavedChanges = computed(
  () =>
    basicDirty.value ||
    editingChapterId.value !== null ||
    newChapterTitle.value.trim() !== '' ||
    editingVideoId.value !== null ||
    (videoFormChapterId.value !== null &&
      (newVideoForm.title.trim() !== '' || newVideoForm.url.trim() !== '')) ||
    editingAttachmentId.value !== null ||
    (attachmentFormChapterId.value !== null &&
      (newAttachmentForm.name.trim() !== '' || newAttachmentForm.url.trim() !== ''))
)

const saveStatusText = computed(() => {
  if (saveState.value === 'saving') {
    return '提交中…'
  }
  if (saveState.value === 'unknown') {
    return '保存结果未知，请刷新核对'
  }
  if (saveState.value === 'error') {
    return '保存失败，输入已保留'
  }
  if (saveState.value === 'saved' && !basicDirty.value) {
    return '已确认保存'
  }
  return basicDirty.value ? '有未保存修改' : '未修改'
})

function handleAuthError(error: unknown): boolean {
  if (error instanceof ApiError && error.status === 401) {
    clearSession()
    void router.replace({ name: 'login', query: { reason: 'expired' } })
    return true
  }
  return false
}

function syncFormFromCourse(detail: CourseDetail): void {
  form.courseName = detail.courseName
  form.coverUrl = detail.coverUrl ?? ''
  form.description = detail.description ?? ''
  form.categoryId = detail.categoryId
  baseline.value = serializeForm()
  fieldErrors.courseName = ''
  fieldErrors.coverUrl = ''
  fieldErrors.description = ''
}

function ensureTreeSelection(): void {
  const chapters = course.value?.chapters ?? []
  if (chapters.length === 0) {
    selectedChapterId.value = null
    selectedVideoId.value = null
    selectedAttachmentId.value = null
    return
  }
  if (!chapters.some((chapter) => chapter.id === selectedChapterId.value)) {
    selectedChapterId.value = chapters[0].id
    selectedVideoId.value = null
    selectedAttachmentId.value = null
  }
  if (
    selectedVideoId.value !== null &&
    !chapters.some((chapter) => chapter.videos.some((video) => video.id === selectedVideoId.value))
  ) {
    selectedVideoId.value = null
  }
  if (
    selectedAttachmentId.value !== null &&
    !chapters.some((chapter) =>
      chapter.attachments.some((attachment) => attachment.id === selectedAttachmentId.value)
    )
  ) {
    selectedAttachmentId.value = null
  }
}

function selectTreeChapter(chapterId: number): void {
  selectedChapterId.value = chapterId
  selectedVideoId.value = null
  selectedAttachmentId.value = null
  actionError.value = ''
}

function selectTreeVideo(chapterId: number, videoId: number): void {
  selectedChapterId.value = chapterId
  selectedVideoId.value = videoId
  selectedAttachmentId.value = null
  actionError.value = ''
}

function selectTreeAttachment(chapterId: number, attachmentId: number): void {
  selectedChapterId.value = chapterId
  selectedAttachmentId.value = attachmentId
  selectedVideoId.value = null
  actionError.value = ''
}

function resetInlineEditors(): void {
  newChapterTitle.value = ''
  editingChapterId.value = null
  chapterTitleDraft.value = ''
  deleteChapterConfirmId.value = null
  videoFormChapterId.value = null
  editingVideoId.value = null
  deleteVideoConfirmId.value = null
  attachmentFormChapterId.value = null
  editingAttachmentId.value = null
  deleteAttachmentConfirmId.value = null
  submitConfirm.value = false
  reviseConfirm.value = false
}

async function loadReviews(): Promise<void> {
  if (!token.value || !Number.isFinite(courseId.value)) {
    return
  }
  reviewsLoading.value = true
  try {
    reviews.value = await listTeacherReviews(token.value, courseId.value)
  } catch (error) {
    if (!handleAuthError(error)) {
      actionError.value = apiErrorMessage(error, '审核记录加载失败，请重试')
    }
  } finally {
    reviewsLoading.value = false
  }
}

async function loadCourse(applyForm = true): Promise<void> {
  if (!token.value || !Number.isFinite(courseId.value)) {
    pageError.value = '课程编号无效'
    return
  }
  loading.value = true
  pageError.value = ''
  try {
    const [detail, categoryPage, reviewList] = await Promise.all([
      getTeacherCourse(token.value, courseId.value),
      listTeacherCategories(token.value, 0, 100),
      listTeacherReviews(token.value, courseId.value)
    ])
    course.value = detail
    categories.value = categoryPage.items
    reviews.value = reviewList
    if (applyForm) {
      syncFormFromCourse(detail)
    }
    resetInlineEditors()
    ensureTreeSelection()
    actionError.value = ''
    conflict.value = false
    saveState.value = 'idle'
    await refreshCompleteness(true)
    if (route.hash) {
      void focusRouteTarget(route.hash, 'chapters')
    }
  } catch (error) {
    if (!handleAuthError(error)) {
      pageError.value = apiErrorMessage(error, '课程加载失败，请重试')
    }
  } finally {
    loading.value = false
  }
}

async function refreshCompleteness(silent = false): Promise<boolean> {
  if (!token.value || !Number.isFinite(courseId.value)) {
    return false
  }
  completenessLoading.value = true
  try {
    completeness.value = await getCourseCompleteness(token.value, courseId.value)
    return true
  } catch (error) {
    if (!handleAuthError(error) && !silent) {
      actionError.value = apiErrorMessage(error, '完整性检查失败，请重试')
    }
    return false
  } finally {
    completenessLoading.value = false
  }
}

async function onSubmitCheck(): Promise<void> {
  actionError.value = ''
  notice.value = ''
  const checked = await refreshCompleteness(false)
  if (!checked || !completeness.value) {
    return
  }
  if (completeness.value.complete) {
    notice.value = '提交前检查通过：课程满足提交条件。提交审核时后端会再次强制校验完整性。'
  } else {
    notice.value = '提交前检查未通过：请先修复下方列出的草稿完整性问题。'
  }
}

function openSubmitConfirm(): void {
  actionError.value = ''
  notice.value = ''
  if (hasUnsavedChanges.value) {
    actionError.value = '请先保存或放弃未保存的修改，再提交审核。'
    return
  }
  submitConfirm.value = true
}

async function confirmSubmit(): Promise<void> {
  if (!course.value || !token.value || busy.value) {
    return
  }
  submitConfirm.value = false
  busy.value = true
  actionError.value = ''
  notice.value = ''
  try {
    const result = await submitTeacherCourse(token.value, course.value.id, course.value.version)
    course.value = result.course
    syncFormFromCourse(result.course)
    resetInlineEditors()
    conflict.value = false
    saveState.value = 'idle'
    notice.value = '已提交审核，课程进入待审核状态并锁定内容；等待管理员通过或驳回。'
    await loadReviews()
    await refreshCompleteness(true)
  } catch (error) {
    if (handleAuthError(error)) {
      return
    }
    if (isVersionConflict(error)) {
      conflict.value = true
      actionError.value = '课程版本已变化，请刷新最新版本后再提交审核。'
    } else {
      actionError.value = apiErrorMessage(error, '提交审核失败，请重试')
      await refreshCompleteness(true)
    }
  } finally {
    busy.value = false
  }
}

function openReviseConfirm(): void {
  actionError.value = ''
  notice.value = ''
  reviseConfirm.value = true
}

async function confirmRevise(): Promise<void> {
  if (!course.value || !token.value || busy.value) {
    return
  }
  reviseConfirm.value = false
  busy.value = true
  actionError.value = ''
  notice.value = ''
  try {
    const updated = await reviseTeacherCourse(token.value, course.value.id, course.value.version)
    course.value = updated
    syncFormFromCourse(updated)
    resetInlineEditors()
    conflict.value = false
    saveState.value = 'idle'
    notice.value = '已开始修订，课程回到草稿；历史审核记录与意见保留，重新提交会产生新的审核记录。'
    await loadReviews()
    await refreshCompleteness(true)
  } catch (error) {
    if (handleAuthError(error)) {
      return
    }
    if (isVersionConflict(error)) {
      conflict.value = true
      actionError.value = '课程版本已变化，请刷新最新版本后再开始修订。'
    } else {
      actionError.value = apiErrorMessage(error, '开始修订失败，请重试')
    }
  } finally {
    busy.value = false
  }
}

async function mutateCourse(
  action: () => Promise<CourseDetail>,
  successMessage: string
): Promise<boolean> {
  if (busy.value) {
    return false
  }
  busy.value = true
  actionError.value = ''
  notice.value = ''
  try {
    const updated = await action()
    course.value = updated
    ensureTreeSelection()
    notice.value = successMessage
    await refreshCompleteness(true)
    return true
  } catch (error) {
    if (handleAuthError(error)) {
      return false
    }
    if (isVersionConflict(error)) {
      conflict.value = true
      actionError.value = '课程版本已变化，本次修改未保存；请刷新最新版本后重试。'
    } else {
      actionError.value = apiErrorMessage(error, '保存失败，请重试')
    }
    return false
  } finally {
    busy.value = false
  }
}

async function saveBasic(): Promise<void> {
  if (!course.value || !token.value || busy.value) {
    return
  }
  actionError.value = ''
  notice.value = ''
  const errors = validateBasicInfo(form)
  fieldErrors.courseName = errors.courseName
  fieldErrors.coverUrl = errors.coverUrl
  fieldErrors.description = errors.description
  if (errors.courseName || errors.coverUrl || errors.description) {
    saveState.value = 'error'
    return
  }
  busy.value = true
  saveState.value = 'saving'
  try {
    const updated = await updateCourse(token.value, course.value.id, {
      ...normalizeBasicPayload(form),
      version: course.value.version
    })
    course.value = updated
    syncFormFromCourse(updated)
    conflict.value = false
    saveState.value = 'saved'
    notice.value = '课程基本信息已保存（已确认）'
    await refreshCompleteness(true)
  } catch (error) {
    if (handleAuthError(error)) {
      saveState.value = 'error'
      return
    }
    if (isVersionConflict(error)) {
      conflict.value = true
      saveState.value = 'error'
      actionError.value =
        '课程版本已变化：已保留你的输入，请点击“刷新最新版本”后再比对保存。'
    } else if (isResultUnknown(error)) {
      saveState.value = 'unknown'
      actionError.value = '保存结果未知，请刷新课程核对状态后再决定是否重试。'
    } else {
      saveState.value = 'error'
      actionError.value = apiErrorMessage(error, '保存草稿失败')
    }
  } finally {
    busy.value = false
  }
}

function discardBasic(): void {
  if (course.value) {
    syncFormFromCourse(course.value)
    saveState.value = 'idle'
    actionError.value = ''
    conflict.value = false
  }
}

async function addChapter(): Promise<void> {
  if (!course.value || !token.value) {
    return
  }
  const title = newChapterTitle.value.trim()
  if (!title) {
    actionError.value = '请输入章节标题'
    return
  }
  if (title.length > 120) {
    actionError.value = '章节标题不能超过 120 个字符'
    return
  }
  const version = course.value.version
  const id = course.value.id
  const ok = await mutateCourse(
    () => createChapter(token.value, id, { title, courseVersion: version }),
    `已新增章节“${title}”`
  )
  if (ok) {
    newChapterTitle.value = ''
    const chapters = course.value?.chapters ?? []
    if (chapters.length > 0) {
      selectedChapterId.value = chapters[chapters.length - 1].id
      selectedVideoId.value = null
      selectedAttachmentId.value = null
    }
  }
}

function startEditChapter(chapter: Chapter): void {
  editingChapterId.value = chapter.id
  chapterTitleDraft.value = chapter.title
  deleteChapterConfirmId.value = null
  actionError.value = ''
  notice.value = ''
}

async function saveChapter(chapter: Chapter): Promise<void> {
  if (!course.value || !token.value) {
    return
  }
  const title = chapterTitleDraft.value.trim()
  if (!title) {
    actionError.value = '请输入章节标题'
    return
  }
  const version = course.value.version
  const id = course.value.id
  const ok = await mutateCourse(
    () => updateChapter(token.value, id, chapter.id, { title, courseVersion: version }),
    `章节“${title}”已保存`
  )
  if (ok) {
    editingChapterId.value = null
    chapterTitleDraft.value = ''
  }
}

async function removeChapter(chapter: Chapter): Promise<void> {
  if (!course.value || !token.value) {
    return
  }
  const version = course.value.version
  const id = course.value.id
  const ok = await mutateCourse(
    () => deleteChapter(token.value, id, chapter.id, version),
    `已删除章节“${chapter.title}”`
  )
  if (ok) {
    deleteChapterConfirmId.value = null
  }
}

async function moveChapter(index: number, delta: -1 | 1): Promise<void> {
  if (!course.value || !token.value) {
    return
  }
  const ids = reorderIds(course.value.chapters, index, delta)
  if (!ids) {
    return
  }
  const version = course.value.version
  const id = course.value.id
  await mutateCourse(
    () => reorderChapters(token.value, id, ids, version),
    '章节顺序已保存'
  )
}

function openVideoForm(chapterId: number): void {
  selectedChapterId.value = chapterId
  selectedVideoId.value = null
  selectedAttachmentId.value = null
  videoFormChapterId.value = chapterId
  newVideoForm.title = ''
  newVideoForm.url = ''
  newVideoForm.durationSeconds = 60
  newVideoForm.resourceStatus = 'PENDING_CHECK'
  editingVideoId.value = null
  actionError.value = ''
}

async function addVideo(chapterId: number): Promise<void> {
  if (!course.value || !token.value) {
    return
  }
  const validation = validateVideoInput(newVideoForm)
  if (validation) {
    actionError.value = validation
    return
  }
  const version = course.value.version
  const id = course.value.id
  const payload = {
    title: newVideoForm.title.trim(),
    url: newVideoForm.url.trim(),
    durationSeconds: Number(newVideoForm.durationSeconds),
    resourceStatus: newVideoForm.resourceStatus
  }
  const ok = await mutateCourse(
    () => createVideo(token.value, id, chapterId, { ...payload, courseVersion: version }),
    `已新增视频“${payload.title}”`
  )
  if (ok) {
    videoFormChapterId.value = null
    const chapter = course.value?.chapters.find((item) => item.id === chapterId)
    const videos = chapter?.videos ?? []
    if (videos.length > 0) {
      selectedChapterId.value = chapterId
      selectedVideoId.value = videos[videos.length - 1].id
      selectedAttachmentId.value = null
    }
  }
}

function startEditVideo(video: Video): void {
  selectedChapterId.value = video.chapterId
  selectedVideoId.value = video.id
  selectedAttachmentId.value = null
  editingVideoId.value = video.id
  videoEditForm.title = video.title
  videoEditForm.url = video.url
  videoEditForm.durationSeconds = video.durationSeconds
  videoEditForm.resourceStatus = video.resourceStatus
  videoFormChapterId.value = null
  deleteVideoConfirmId.value = null
  actionError.value = ''
}

async function saveVideo(chapterId: number, video: Video): Promise<void> {
  if (!course.value || !token.value) {
    return
  }
  const validation = validateVideoInput(videoEditForm)
  if (validation) {
    actionError.value = validation
    return
  }
  const version = course.value.version
  const id = course.value.id
  const payload = {
    title: videoEditForm.title.trim(),
    url: videoEditForm.url.trim(),
    durationSeconds: Number(videoEditForm.durationSeconds),
    resourceStatus: videoEditForm.resourceStatus
  }
  const ok = await mutateCourse(
    () =>
      updateVideo(token.value!, id, chapterId, video.id, {
        ...payload,
        courseVersion: version
      }),
    `视频“${payload.title}”已保存`
  )
  if (ok) {
    editingVideoId.value = null
  }
}

async function setVideoStatus(chapterId: number, video: Video, status: ResourceStatus): Promise<void> {
  if (!course.value || !token.value) {
    return
  }
  const version = course.value.version
  const id = course.value.id
  await mutateCourse(
    () =>
      updateVideo(token.value!, id, chapterId, video.id, {
        title: video.title,
        url: video.url,
        durationSeconds: video.durationSeconds,
        resourceStatus: status,
        courseVersion: version
      }),
    `视频“${video.title}”资源状态已更新为${resourceStatusLabels[status]}`
  )
}

function onVideoStatusSelect(chapterId: number, video: Video, event: Event): void {
  const status = (event.target as HTMLSelectElement).value as ResourceStatus
  void setVideoStatus(chapterId, video, status)
}

async function removeVideo(chapterId: number, video: Video): Promise<void> {
  if (!course.value || !token.value) {
    return
  }
  const version = course.value.version
  const id = course.value.id
  const ok = await mutateCourse(
    () => deleteVideo(token.value!, id, chapterId, video.id, version),
    `已删除视频“${video.title}”`
  )
  if (ok) {
    deleteVideoConfirmId.value = null
  }
}

async function moveVideo(chapterId: number, videos: Video[], index: number, delta: -1 | 1): Promise<void> {
  if (!course.value || !token.value) {
    return
  }
  const ids = reorderIds(videos, index, delta)
  if (!ids) {
    return
  }
  const version = course.value.version
  const id = course.value.id
  await mutateCourse(
    () => reorderVideos(token.value!, id, chapterId, ids, version),
    '视频顺序已保存'
  )
}

function openAttachmentForm(chapterId: number): void {
  selectedChapterId.value = chapterId
  selectedAttachmentId.value = null
  selectedVideoId.value = null
  attachmentFormChapterId.value = chapterId
  newAttachmentForm.name = ''
  newAttachmentForm.url = ''
  newAttachmentForm.resourceStatus = 'PENDING_CHECK'
  editingAttachmentId.value = null
  actionError.value = ''
}

async function addAttachment(chapterId: number): Promise<void> {
  if (!course.value || !token.value) {
    return
  }
  const validation = validateAttachmentInput(newAttachmentForm)
  if (validation) {
    actionError.value = validation
    return
  }
  const version = course.value.version
  const id = course.value.id
  const payload = {
    name: newAttachmentForm.name.trim(),
    url: newAttachmentForm.url.trim(),
    resourceStatus: newAttachmentForm.resourceStatus
  }
  const ok = await mutateCourse(
    () => createAttachment(token.value!, id, chapterId, { ...payload, courseVersion: version }),
    `已新增课件“${payload.name}”`
  )
  if (ok) {
    attachmentFormChapterId.value = null
    const chapter = course.value?.chapters.find((item) => item.id === chapterId)
    const attachments = chapter?.attachments ?? []
    if (attachments.length > 0) {
      selectedChapterId.value = chapterId
      selectedAttachmentId.value = attachments[attachments.length - 1].id
      selectedVideoId.value = null
    }
  }
}

function startEditAttachment(attachment: Attachment): void {
  selectedChapterId.value = attachment.chapterId
  selectedAttachmentId.value = attachment.id
  selectedVideoId.value = null
  editingAttachmentId.value = attachment.id
  attachmentEditForm.name = attachment.name
  attachmentEditForm.url = attachment.url
  attachmentEditForm.resourceStatus = attachment.resourceStatus
  attachmentFormChapterId.value = null
  deleteAttachmentConfirmId.value = null
  actionError.value = ''
}

async function saveAttachment(chapterId: number, attachment: Attachment): Promise<void> {
  if (!course.value || !token.value) {
    return
  }
  const validation = validateAttachmentInput(attachmentEditForm)
  if (validation) {
    actionError.value = validation
    return
  }
  const version = course.value.version
  const id = course.value.id
  const payload = {
    name: attachmentEditForm.name.trim(),
    url: attachmentEditForm.url.trim(),
    resourceStatus: attachmentEditForm.resourceStatus
  }
  const ok = await mutateCourse(
    () =>
      updateAttachment(token.value!, id, chapterId, attachment.id, {
        ...payload,
        courseVersion: version
      }),
    `课件“${payload.name}”已保存`
  )
  if (ok) {
    editingAttachmentId.value = null
  }
}

async function setAttachmentStatus(
  chapterId: number,
  attachment: Attachment,
  status: ResourceStatus
): Promise<void> {
  if (!course.value || !token.value) {
    return
  }
  const version = course.value.version
  const id = course.value.id
  await mutateCourse(
    () =>
      updateAttachment(token.value!, id, chapterId, attachment.id, {
        name: attachment.name,
        url: attachment.url,
        resourceStatus: status,
        courseVersion: version
      }),
    `课件“${attachment.name}”资源状态已更新为${resourceStatusLabels[status]}`
  )
}

function onAttachmentStatusSelect(chapterId: number, attachment: Attachment, event: Event): void {
  const status = (event.target as HTMLSelectElement).value as ResourceStatus
  void setAttachmentStatus(chapterId, attachment, status)
}

async function removeAttachment(chapterId: number, attachment: Attachment): Promise<void> {
  if (!course.value || !token.value) {
    return
  }
  const version = course.value.version
  const id = course.value.id
  const ok = await mutateCourse(
    () => deleteAttachment(token.value!, id, chapterId, attachment.id, version),
    `已删除课件“${attachment.name}”`
  )
  if (ok) {
    deleteAttachmentConfirmId.value = null
  }
}

async function moveAttachment(
  chapterId: number,
  attachments: Attachment[],
  index: number,
  delta: -1 | 1
): Promise<void> {
  if (!course.value || !token.value) {
    return
  }
  const ids = reorderIds(attachments, index, delta)
  if (!ids) {
    return
  }
  const version = course.value.version
  const id = course.value.id
  await mutateCourse(
    () => reorderAttachments(token.value!, id, chapterId, ids, version),
    '课件顺序已保存'
  )
}

async function togglePreview(): Promise<void> {
  if (preview.value) {
    preview.value = null
    return
  }
  if (!token.value || !course.value) {
    return
  }
  previewLoading.value = true
  actionError.value = ''
  try {
    preview.value = await previewTeacherCourse(token.value, course.value.id)
  } catch (error) {
    if (!handleAuthError(error)) {
      actionError.value = apiErrorMessage(error, '本人预览加载失败')
    }
  } finally {
    previewLoading.value = false
  }
}

function onBeforeUnload(event: BeforeUnloadEvent): void {
  if (!hasUnsavedChanges.value) {
    return
  }
  event.preventDefault()
  event.returnValue = ''
}

onBeforeRouteLeave(() => {
  if (!hasUnsavedChanges.value) {
    return true
  }
  return window.confirm('当前页面有未保存的修改，确定离开吗？')
})

watch(
  () => route.params.courseId,
  () => {
    preview.value = null
    void loadCourse(true)
  }
)

watch(
  () => route.hash,
  (hash) => {
    if (hash) {
      void focusRouteTarget(hash, 'chapters')
    }
  }
)

onMounted(() => {
  window.addEventListener('beforeunload', onBeforeUnload)
  void loadCourse(true)
})

onUnmounted(() => {
  window.removeEventListener('beforeunload', onBeforeUnload)
})
</script>

<template>
  <section class="course-edit">
    <header class="page-head">
      <div>
        <RouterLink to="/teacher/courses" class="back">← 返回课程列表</RouterLink>
        <h2>{{ course?.courseName ?? '编辑课程草稿' }}</h2>
        <p v-if="course" class="head-meta">
          <span class="badge" :class="course.status.toLowerCase()">{{ courseStatusLabels[course.status] }}</span>
          <span>版本 v{{ course.version }}</span>
          <span v-if="course.everPublished" class="badge frozen">曾发布·结构冻结</span>
          <span>更新于 {{ formatTime(course.updatedAt) }}</span>
        </p>
      </div>
      <div class="head-actions">
        <RouterLink
          v-if="course"
          :to="{ name: 'teacher-statistics', params: { courseId: course.id } }"
          class="header-link"
          data-testid="course-statistics-link"
        >学情统计</RouterLink>
        <RouterLink
          v-if="course"
          :to="{ name: 'teacher-submissions', params: { courseId: course.id } }"
          class="header-link"
          data-testid="course-submissions-link"
        >提交与得分</RouterLink>
        <button type="button" :disabled="loading || busy" @click="loadCourse(true)">
          {{ loading ? '刷新中…' : '刷新课程' }}
        </button>
        <button type="button" :disabled="previewLoading || !course" data-testid="toggle-preview" @click="togglePreview">
          {{ preview ? '收起预览' : previewLoading ? '预览加载中…' : '本人预览' }}
        </button>
      </div>
    </header>

    <AppErrorBanner
      v-if="pageError"
      :message="pageError"
      retry-label="重试加载"
      @retry="loadCourse(true)"
    />

    <div v-if="actionError" class="inline-error" role="alert" data-testid="course-action-error">
      <span>{{ actionError }}</span>
      <button type="button" @click="actionError = ''">关闭</button>
    </div>
    <p v-if="notice" class="notice" role="status" data-testid="course-notice">{{ notice }}</p>

    <div v-if="conflict" class="conflict" role="alertdialog" aria-label="版本冲突">
      <strong>检测到版本冲突</strong>
      <p>你的输入仍保留在表单中，尚未覆盖服务器数据。请刷新最新版本后再比对保存。</p>
      <button type="button" :disabled="loading || busy" data-testid="refresh-conflict" @click="loadCourse(true)">
        刷新最新版本（丢弃本地修改）
      </button>
    </div>

    <p v-if="course && !editable" class="readonly-banner" data-testid="readonly-banner">
      <template v-if="course.status === 'PENDING_REVIEW'">
        当前状态为“待审核”，课程内容已锁定，不能编辑；等待管理员通过或驳回。
      </template>
      <template v-else-if="course.status === 'REJECTED'">
        当前状态为“已驳回”，课程内容只读；查看驳回意见后点击“开始修订”回到草稿。
      </template>
      <template v-else-if="course.status === 'PUBLISHED'">
        当前状态为“已发布”，课程内容只读；如需修改，需由管理员下架后开始修订。
      </template>
      <template v-else>
        当前状态为“已下架”，课程内容只读；查看下架原因后点击“开始修订”回到草稿。
      </template>
    </p>
    <p v-else-if="structureFrozen" class="frozen-banner" data-testid="frozen-banner">
      首次发布后的结构已冻结：不能增删/排序章节、视频、课件或修改视频时长；仍可替换同长度视频链接并更新资源状态。
    </p>

    <div v-if="loading && !course" class="state">正在加载课程草稿…</div>

    <template v-if="course">
      <div class="edit-layout">
        <div class="edit-main">
      <section class="card basic-card">
        <div class="card-head">
          <h3>基本信息</h3>
          <span class="save-state" data-testid="save-state">{{ saveStatusText }}</span>
        </div>
        <form novalidate @submit.prevent="saveBasic">
          <AppFormField field-id="edit-course-name" label="课程标题" :error="fieldErrors.courseName" required>
            <input
              id="edit-course-name"
              v-model="form.courseName"
              maxlength="120"
              :disabled="!editable || busy"
              data-testid="edit-course-name"
            />
          </AppFormField>
          <div class="grid">
            <AppFormField field-id="edit-course-cover" label="封面链接" :error="fieldErrors.coverUrl" hint="仅接受 http/https，≤512 字符">
              <input
                id="edit-course-cover"
                v-model="form.coverUrl"
                maxlength="512"
                :disabled="!editable || busy"
                data-testid="edit-course-cover"
              />
            </AppFormField>
            <AppFormField field-id="edit-course-category" label="启用分类" hint="来自管理员维护的启用分类">
              <select
                id="edit-course-category"
                v-model="form.categoryId"
                :disabled="!editable || busy"
                data-testid="edit-course-category"
              >
                <option :value="null">暂不选择分类</option>
                <option v-for="category in categories" :key="category.id" :value="category.id">
                  {{ category.parentId ? '└ ' : '' }}{{ category.name }}
                </option>
              </select>
            </AppFormField>
          </div>
          <p v-if="currentCategoryDisabled" class="warn" data-testid="disabled-category-warning">
            当前课程分类已停用，完整性检查不会通过，请重新选择一个启用分类并保存。
          </p>
          <AppFormField field-id="edit-course-description" label="课程简介" :error="fieldErrors.description">
            <textarea
              id="edit-course-description"
              v-model="form.description"
              rows="4"
              maxlength="2000"
              :disabled="!editable || busy"
              data-testid="edit-course-description"
            />
          </AppFormField>
          <div class="form-actions">
            <button
              type="submit"
              class="primary"
              :disabled="!editable || busy || !basicDirty"
              data-testid="save-course"
            >
              {{ saveState === 'saving' ? '保存中…' : '保存草稿' }}
            </button>
            <button type="button" :disabled="busy || !basicDirty" data-testid="discard-course" @click="discardBasic">
              放弃修改
            </button>
          </div>
        </form>
      </section>

      <section class="card completeness-card">
        <div class="card-head">
          <h3>提交前检查与提交审核</h3>
          <div class="head-actions">
            <button
              type="button"
              :disabled="completenessLoading || busy"
              data-testid="check-completeness"
              @click="onSubmitCheck"
            >
              {{ completenessLoading ? '检查中…' : '提交前检查' }}
            </button>
            <button
              v-if="editable"
              type="button"
              class="primary"
              :disabled="busy || completenessLoading"
              data-testid="open-submit-confirm"
              @click="openSubmitConfirm"
            >
              提交审核
            </button>
          </div>
        </div>
        <p class="hint">
          提交前检查只做预检，不改变课程状态；点击“提交审核”后后端会再次强制校验分类、基本信息与所有视频/课件是否有效，通过后进入待审核并锁定内容。教师不可撤回审核。
        </p>
        <div v-if="submitConfirm" class="confirm" data-testid="submit-confirm">
          <span>确认提交审核？提交后课程进入待审核并锁定内容。</span>
          <button type="button" class="primary" :disabled="busy" data-testid="confirm-submit" @click="confirmSubmit">
            确认提交审核
          </button>
          <button type="button" :disabled="busy" @click="submitConfirm = false">取消</button>
        </div>
        <p v-if="completeness?.complete" class="complete-ok" data-testid="completeness-ok">
          满足提交条件：分类启用、基本信息完整，且所有视频/课件均已确认有效。
        </p>
        <ul v-else-if="completeness?.errors?.length" class="error-list" data-testid="completeness-errors">
          <li v-for="item in completeness.errors" :key="item.code + item.message">
            <strong>{{ completenessLabel(item) }}</strong>
            <span class="code">{{ item.code }}</span>
          </li>
        </ul>
        <p v-else class="hint">尚未检查或暂无完整性错误。</p>
        <p v-if="completeness && !completeness.complete" class="invalid-hint">
          失效或待检查资源会在下方章节树中以红色/黄色标签标出；“失效”资源需替换链接并保存后再重新标记有效。
        </p>
      </section>

      <section class="card review-card" data-testid="review-card">
        <div class="card-head">
          <h3>审核与修订</h3>
          <span v-if="reviewsLoading" class="hint">记录加载中…</span>
        </div>
        <p v-if="latestReviewReason" class="invalid-hint" data-testid="latest-review-reason">
          <template v-if="latestReview?.reviewStatus === 'REJECTED'">最新驳回意见：</template>
          <template v-else>最新下架原因：</template>
          {{ latestReviewReason }}
        </p>
        <div v-if="canRevise" class="form-actions">
          <button
            type="button"
            class="primary"
            :disabled="busy"
            data-testid="open-revise-confirm"
            @click="openReviseConfirm"
          >
            开始修订
          </button>
        </div>
        <div v-if="reviseConfirm" class="confirm" data-testid="revise-confirm">
          <span>
            {{
              course?.status === 'OFFLINE'
                ? '确认开始修订？课程回到草稿后仍需重新提交审核；首次发布过的视频集合与时长保持冻结。'
                : '确认开始修订？课程回到草稿，历史审核意见保留，重新提交会产生新的审核记录。'
            }}
          </span>
          <button type="button" class="primary" :disabled="busy" data-testid="confirm-revise" @click="confirmRevise">
            确认开始修订
          </button>
          <button type="button" :disabled="busy" @click="reviseConfirm = false">取消</button>
        </div>
        <details class="review-details" :open="reviews.length <= 2">
          <summary>审核历史（{{ reviews.length }}）</summary>
          <p v-if="reviews.length === 0" class="state small" data-testid="review-history-empty">尚无审核记录。</p>
          <ul v-else class="review-list" data-testid="review-history">
            <li v-for="review in reviews" :key="review.reviewId" class="review-item" :data-testid="`review-item-${review.reviewId}`">
              <div class="review-main">
                <strong>审核 #{{ review.reviewId }}</strong>
                <span class="badge" :class="`review-${review.reviewStatus.toLowerCase()}`">
                  {{ reviewStatusLabels[review.reviewStatus] }}
                </span>
                <span class="meta">提交版本 v{{ review.submittedVersion }}</span>
              </div>
              <p class="meta">
                提交人 #{{ review.submitterId }} · 提交于 {{ formatTime(review.submittedAt) }}
                <template v-if="review.reviewedAt"> · 处理于 {{ formatTime(review.reviewedAt) }}</template>
                <template v-if="review.reviewerId"> · 处理人 #{{ review.reviewerId }}</template>
              </p>
              <p v-if="review.reviewComment" class="review-comment">意见：{{ review.reviewComment }}</p>
            </li>
          </ul>
        </details>
      </section>

      <section class="card tree-card" id="chapters" tabindex="-1">
        <div class="card-head">
          <h3>
            章节资源编辑
            <template v-if="selectedChapter"> · {{ selectedChapter.title }}</template>
          </h3>
          <span class="hint">在右侧目录选择章节/资源；视频可标记有效或失效，排序失败时保持原顺序并提示错误。</span>
        </div>

        <p v-if="course.chapters.length === 0" class="state" data-testid="chapters-empty">
          暂无章节。请先添加章节，再录入视频（秒数）与课件外链。
        </p>

        <article
          v-for="(chapter, chapterIndex) in course.chapters"
          v-show="selectedChapterId === chapter.id"
          :key="chapter.id"
          class="chapter"
          :data-testid="`chapter-${chapter.id}`"
        >
          <header class="chapter-head">
            <template v-if="editingChapterId === chapter.id">
              <input
                v-model="chapterTitleDraft"
                class="inline-input"
                maxlength="120"
                :disabled="busy"
                data-testid="chapter-title-input"
              />
              <div class="row-actions">
                <button type="button" class="primary" :disabled="busy" data-testid="save-chapter-title" @click="saveChapter(chapter)">
                  保存章节
                </button>
                <button type="button" :disabled="busy" @click="editingChapterId = null">取消</button>
              </div>
            </template>
            <template v-else>
              <div class="chapter-title">
                <span class="order">#{{ chapterIndex + 1 }}</span>
                <strong>{{ chapter.title }}</strong>
                <span class="meta">序号 {{ chapter.sortOrder }}</span>
                <RouterLink
                  :id="selectedChapter?.id === chapter.id ? 'quiz-config' : undefined"
                  :to="{ name: 'teacher-quiz-edit', params: { courseId: course.id, chapterId: chapter.id } }"
                  class="chapter-link"
                  :data-testid="`chapter-quiz-link-${chapter.id}`"
                >测验配置</RouterLink>
                <RouterLink
                  :to="{ name: 'teacher-submissions', params: { courseId: course.id }, query: { chapterId: String(chapter.id) } }"
                  class="chapter-link"
                  :data-testid="`chapter-submissions-link-${chapter.id}`"
                >提交记录</RouterLink>
              </div>
              <div class="row-actions">
                <button
                  type="button"
                  :disabled="!editable || structureFrozen || busy || chapterIndex === 0"
                  @click="moveChapter(chapterIndex, -1)"
                >上移</button>
                <button
                  type="button"
                  :disabled="!editable || structureFrozen || busy || chapterIndex === course.chapters.length - 1"
                  @click="moveChapter(chapterIndex, 1)"
                >下移</button>
                <button type="button" :disabled="!editable || busy" @click="startEditChapter(chapter)">重命名</button>
                <button
                  type="button"
                  :disabled="!editable || structureFrozen || busy"
                  @click="deleteChapterConfirmId = chapter.id"
                >删除</button>
              </div>
            </template>
          </header>
          <div v-if="deleteChapterConfirmId === chapter.id" class="confirm">
            <span>确认删除章节“{{ chapter.title }}”及其视频/课件？</span>
            <button type="button" class="danger" :disabled="busy" @click="removeChapter(chapter)">确认删除章节</button>
            <button type="button" :disabled="busy" @click="deleteChapterConfirmId = null">取消</button>
          </div>

          <!-- Videos -->
          <section class="resource-block">
            <div class="subhead">
              <h4>视频（{{ chapter.videos.length }}）</h4>
              <button
                type="button"
                :disabled="!editable || structureFrozen || busy"
                data-testid="open-add-video"
                @click="openVideoForm(chapter.id)"
              >添加视频</button>
            </div>
            <p v-if="chapter.videos.length === 0" class="state small">本章节暂无视频。</p>
            <ul v-else class="resource-list">
              <li v-for="(video, videoIndex) in chapter.videos" :key="video.id" class="resource-row">
                <template v-if="editingVideoId === video.id">
                  <div class="edit-grid">
                    <label>标题<input v-model="videoEditForm.title" maxlength="120" :disabled="busy" /></label>
                    <label>视频链接<input v-model="videoEditForm.url" maxlength="512" :disabled="busy" /></label>
                    <label>
                      时长（秒）
                      <input
                        v-model.number="videoEditForm.durationSeconds"
                        type="number"
                        min="1"
                        :disabled="busy || structureFrozen"
                      />
                    </label>
                    <label>
                      资源状态
                      <select v-model="videoEditForm.resourceStatus" :disabled="busy">
                        <option v-for="status in resourceStatuses" :key="status" :value="status">
                          {{ resourceStatusLabels[status] }}
                        </option>
                      </select>
                    </label>
                  </div>
                  <div class="row-actions">
                    <button type="button" class="primary" :disabled="busy" data-testid="save-video" @click="saveVideo(chapter.id, video)">
                      保存视频
                    </button>
                    <button type="button" :disabled="busy" @click="editingVideoId = null">取消</button>
                  </div>
                </template>
                <template v-else>
                  <div class="resource-main">
                    <div class="resource-title">
                      <strong>{{ video.title }}</strong>
                      <span class="badge" :class="`rs-${video.resourceStatus.toLowerCase()}`">
                        {{ resourceStatusLabels[video.resourceStatus] }}
                      </span>
                      <span class="meta">{{ video.durationSeconds }} 秒</span>
                    </div>
                    <p class="url">{{ video.url }}</p>
                  </div>
                  <div class="row-actions">
                    <button
                      type="button"
                      :disabled="!editable || structureFrozen || busy || videoIndex === 0"
                      @click="moveVideo(chapter.id, chapter.videos, videoIndex, -1)"
                    >上移</button>
                    <button
                      type="button"
                      :disabled="!editable || structureFrozen || busy || videoIndex === chapter.videos.length - 1"
                      @click="moveVideo(chapter.id, chapter.videos, videoIndex, 1)"
                    >下移</button>
                    <button type="button" :disabled="!editable || busy" @click="startEditVideo(video)">编辑</button>
                    <select
                      :value="video.resourceStatus"
                      :disabled="!editable || busy"
                      :aria-label="`标记 ${video.title} 资源状态`"
                      data-testid="video-status-select"
                      @change="onVideoStatusSelect(chapter.id, video, $event)"
                    >
                      <option v-for="status in resourceStatuses" :key="status" :value="status">
                        {{ resourceStatusLabels[status] }}
                      </option>
                    </select>
                    <button
                      type="button"
                      :disabled="!editable || structureFrozen || busy"
                      @click="deleteVideoConfirmId = video.id"
                    >删除</button>
                  </div>
                  <div v-if="deleteVideoConfirmId === video.id" class="confirm">
                    <span>确认删除视频“{{ video.title }}”？</span>
                    <button type="button" class="danger" :disabled="busy" @click="removeVideo(chapter.id, video)">确认删除视频</button>
                    <button type="button" :disabled="busy" @click="deleteVideoConfirmId = null">取消</button>
                  </div>
                </template>
              </li>
            </ul>

            <form
              v-if="videoFormChapterId === chapter.id"
              class="add-form"
              @submit.prevent="addVideo(chapter.id)"
            >
              <strong>新增视频</strong>
              <div class="edit-grid">
                <label>标题<input v-model="newVideoForm.title" maxlength="120" data-testid="new-video-title" /></label>
                <label>视频链接<input v-model="newVideoForm.url" maxlength="512" data-testid="new-video-url" /></label>
                <label>
                  时长（秒）
                  <input v-model.number="newVideoForm.durationSeconds" type="number" min="1" data-testid="new-video-duration" />
                </label>
                <label>
                  资源状态
                  <select v-model="newVideoForm.resourceStatus" data-testid="new-video-status">
                    <option v-for="status in resourceStatuses" :key="status" :value="status">
                      {{ resourceStatusLabels[status] }}
                    </option>
                  </select>
                </label>
              </div>
              <div class="row-actions">
                <button type="submit" class="primary" :disabled="busy" data-testid="submit-new-video">保存视频</button>
                <button type="button" :disabled="busy" @click="videoFormChapterId = null">取消</button>
              </div>
            </form>
          </section>

          <!-- Attachments -->
          <section class="resource-block">
            <div class="subhead">
              <h4>课件（{{ chapter.attachments.length }}）</h4>
              <button
                type="button"
                :disabled="!editable || structureFrozen || busy"
                data-testid="open-add-attachment"
                @click="openAttachmentForm(chapter.id)"
              >添加课件</button>
            </div>
            <p v-if="chapter.attachments.length === 0" class="state small">本章节暂无课件。</p>
            <ul v-else class="resource-list">
              <li v-for="(attachment, attachmentIndex) in chapter.attachments" :key="attachment.id" class="resource-row">
                <template v-if="editingAttachmentId === attachment.id">
                  <div class="edit-grid">
                    <label>名称<input v-model="attachmentEditForm.name" maxlength="120" :disabled="busy" /></label>
                    <label>外链<input v-model="attachmentEditForm.url" maxlength="512" :disabled="busy" /></label>
                    <label>
                      资源状态
                      <select v-model="attachmentEditForm.resourceStatus" :disabled="busy">
                        <option v-for="status in resourceStatuses" :key="status" :value="status">
                          {{ resourceStatusLabels[status] }}
                        </option>
                      </select>
                    </label>
                  </div>
                  <div class="row-actions">
                    <button type="button" class="primary" :disabled="busy" data-testid="save-attachment" @click="saveAttachment(chapter.id, attachment)">
                      保存课件
                    </button>
                    <button type="button" :disabled="busy" @click="editingAttachmentId = null">取消</button>
                  </div>
                </template>
                <template v-else>
                  <div class="resource-main">
                    <div class="resource-title">
                      <strong>{{ attachment.name }}</strong>
                      <span class="badge" :class="`rs-${attachment.resourceStatus.toLowerCase()}`">
                        {{ resourceStatusLabels[attachment.resourceStatus] }}
                      </span>
                    </div>
                    <p class="url">{{ attachment.url }}</p>
                  </div>
                  <div class="row-actions">
                    <button
                      type="button"
                      :disabled="!editable || structureFrozen || busy || attachmentIndex === 0"
                      @click="moveAttachment(chapter.id, chapter.attachments, attachmentIndex, -1)"
                    >上移</button>
                    <button
                      type="button"
                      :disabled="!editable || structureFrozen || busy || attachmentIndex === chapter.attachments.length - 1"
                      @click="moveAttachment(chapter.id, chapter.attachments, attachmentIndex, 1)"
                    >下移</button>
                    <button type="button" :disabled="!editable || busy" @click="startEditAttachment(attachment)">编辑</button>
                    <select
                      :value="attachment.resourceStatus"
                      :disabled="!editable || busy"
                      :aria-label="`标记 ${attachment.name} 资源状态`"
                      data-testid="attachment-status-select"
                      @change="onAttachmentStatusSelect(chapter.id, attachment, $event)"
                    >
                      <option v-for="status in resourceStatuses" :key="status" :value="status">
                        {{ resourceStatusLabels[status] }}
                      </option>
                    </select>
                    <button
                      type="button"
                      :disabled="!editable || structureFrozen || busy"
                      @click="deleteAttachmentConfirmId = attachment.id"
                    >删除</button>
                  </div>
                  <div v-if="deleteAttachmentConfirmId === attachment.id" class="confirm">
                    <span>确认删除课件“{{ attachment.name }}”？</span>
                    <button type="button" class="danger" :disabled="busy" @click="removeAttachment(chapter.id, attachment)">确认删除课件</button>
                    <button type="button" :disabled="busy" @click="deleteAttachmentConfirmId = null">取消</button>
                  </div>
                </template>
              </li>
            </ul>

            <form
              v-if="attachmentFormChapterId === chapter.id"
              class="add-form"
              @submit.prevent="addAttachment(chapter.id)"
            >
              <strong>新增课件</strong>
              <div class="edit-grid">
                <label>名称<input v-model="newAttachmentForm.name" maxlength="120" data-testid="new-attachment-name" /></label>
                <label>外链<input v-model="newAttachmentForm.url" maxlength="512" data-testid="new-attachment-url" /></label>
                <label>
                  资源状态
                  <select v-model="newAttachmentForm.resourceStatus" data-testid="new-attachment-status">
                    <option v-for="status in resourceStatuses" :key="status" :value="status">
                      {{ resourceStatusLabels[status] }}
                    </option>
                  </select>
                </label>
              </div>
              <div class="row-actions">
                <button type="submit" class="primary" :disabled="busy" data-testid="submit-new-attachment">保存课件</button>
                <button type="button" :disabled="busy" @click="attachmentFormChapterId = null">取消</button>
              </div>
            </form>
          </section>
        </article>

      </section>

      <section v-if="preview" class="card preview-card" data-testid="preview-panel">
        <div class="card-head">
          <h3>本人预览（只读）</h3>
          <span class="badge">{{ preview.chapters.length }} 章 · {{ preview.chapters.reduce((n, c) => n + c.videos.length, 0) }} 视频 · {{ preview.chapters.reduce((n, c) => n + c.attachments.length, 0) }} 课件</span>
        </div>
        <p class="hint">{{ preview.description || '暂无简介' }}</p>
        <p v-if="preview.coverUrl" class="url">封面：{{ preview.coverUrl }}</p>
        <div v-for="chapter in preview.chapters" :key="`preview-${chapter.id}`" class="preview-chapter">
          <h4>{{ chapter.sortOrder + 1 }}. {{ chapter.title }}</h4>
          <ul>
            <li v-for="video in chapter.videos" :key="`pv-${video.id}`">
              视频：{{ video.title }}（{{ video.durationSeconds }} 秒，{{ resourceStatusLabels[video.resourceStatus] }}）— {{ video.url }}
            </li>
            <li v-for="attachment in chapter.attachments" :key="`pa-${attachment.id}`">
              课件：{{ attachment.name }}（{{ resourceStatusLabels[attachment.resourceStatus] }}）— {{ attachment.url }}
            </li>
          </ul>
        </div>
      </section>
        </div>

        <aside class="card chapter-tree-card" aria-label="章节与资源目录" data-testid="course-chapter-tree">
          <div class="card-head">
            <h3>章节与资源</h3>
            <span class="hint">{{ course.chapters.length }} 章</span>
          </div>
          <p class="hint tree-intro">选择章节后在左侧编辑视频、课件并进入测验配置。</p>
          <p v-if="course.chapters.length === 0" class="state small">暂无章节，可在下方新增第一章。</p>
          <div v-else class="tree-list" role="tree" aria-label="章节目录">
            <div v-for="(chapter, chapterIndex) in course.chapters" :key="`tree-${chapter.id}`" class="tree-group">
              <button
                type="button"
                class="tree-chapter"
                :class="{ active: selectedChapterId === chapter.id }"
                :aria-current="selectedChapterId === chapter.id ? 'true' : undefined"
                :data-testid="`tree-chapter-${chapter.id}`"
                @click="selectTreeChapter(chapter.id)"
              >
                <span class="tree-order">第{{ chapterIndex + 1 }}章</span>
                <span class="tree-title">{{ chapter.title }}</span>
                <small>{{ chapter.videos.length }} 视频</small>
              </button>
              <ul v-if="selectedChapterId === chapter.id" class="tree-resources">
                <li v-for="(video, videoIndex) in chapter.videos" :key="`tree-video-${video.id}`">
                  <button
                    type="button"
                    class="tree-resource"
                    :class="{ active: selectedVideoId === video.id }"
                    :data-testid="`tree-video-${video.id}`"
                    @click="selectTreeVideo(chapter.id, video.id)"
                  >
                    <span>视频 {{ chapterIndex + 1 }}.{{ videoIndex + 1 }} {{ video.title }}</span>
                    <small :class="`rs-${video.resourceStatus.toLowerCase()}`">{{ resourceStatusLabels[video.resourceStatus] }}</small>
                  </button>
                </li>
                <li v-for="(attachment, attachmentIndex) in chapter.attachments" :key="`tree-attachment-${attachment.id}`">
                  <button
                    type="button"
                    class="tree-resource"
                    :class="{ active: selectedAttachmentId === attachment.id }"
                    :data-testid="`tree-attachment-${attachment.id}`"
                    @click="selectTreeAttachment(chapter.id, attachment.id)"
                  >
                    <span>课件 {{ chapterIndex + 1 }}.{{ attachmentIndex + 1 }} {{ attachment.name }}</span>
                    <small :class="`rs-${attachment.resourceStatus.toLowerCase()}`">{{ resourceStatusLabels[attachment.resourceStatus] }}</small>
                  </button>
                </li>
              </ul>
            </div>
          </div>

          <form
            v-if="editable && !structureFrozen"
            class="add-chapter tree-add"
            @submit.prevent="addChapter"
          >
            <label for="new-chapter-title">新增章 / 节</label>
            <input
              id="new-chapter-title"
              v-model="newChapterTitle"
              maxlength="120"
              placeholder="章节标题"
              :disabled="busy"
              data-testid="new-chapter-title"
            />
            <button type="submit" class="primary" :disabled="busy" data-testid="add-chapter-button">
              {{ busy ? '保存中…' : '新增章 / 节' }}
            </button>
          </form>
          <p v-else-if="editable && structureFrozen" class="hint">首次发布后不可新增章节。</p>
        </aside>
      </div>
    </template>
  </section>
</template>

<style scoped>
.course-edit {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.page-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 1rem;
  flex-wrap: wrap;
}

.back {
  display: inline-block;
  font-size: 0.82rem;
  text-decoration: none;
  margin-bottom: 0.35rem;
}

.header-link,
.chapter-link {
  min-height: 32px;
  display: inline-flex;
  align-items: center;
  padding: 0.35rem 0.65rem;
  border: 1px solid var(--border-strong);
  border-radius: var(--radius-sm);
  background: #fff;
  color: var(--accent-strong);
  text-decoration: none;
  font-size: 0.8rem;
  white-space: nowrap;
}

.header-link:hover,
.chapter-link:hover {
  background: var(--accent-soft);
  border-color: #a8cdd1;
}

.page-head h2 {
  margin: 0 0 0.25rem;
  font-size: 1.5rem;
  line-height: 1.3;
}

.head-meta {
  margin: 0;
  display: flex;
  align-items: center;
  gap: 0.5rem;
  flex-wrap: wrap;
  color: var(--muted);
  font-size: 0.8rem;
}

.head-actions,
.row-actions,
.form-actions {
  display: flex;
  align-items: center;
  gap: 0.4rem;
  flex-wrap: wrap;
}

button {
  min-height: 34px;
  padding: 0.35rem 0.65rem;
  border: 1px solid var(--border-strong);
  border-radius: var(--radius-sm);
  background: #fff;
  cursor: pointer;
  font-size: 0.82rem;
}

button:hover:not(:disabled) {
  border-color: #9cb8c2;
  background: #f6fafb;
}

button.primary {
  background: var(--accent);
  border-color: var(--accent);
  color: #fff;
  font-weight: 600;
}

button.primary:hover:not(:disabled) {
  background: var(--accent-strong);
}

button.danger {
  border-color: #efc8c2;
  color: var(--danger);
  background: var(--danger-soft);
}

button:disabled {
  opacity: 0.5;
}

.edit-layout {
  display: grid;
  grid-template-columns: minmax(0, 2fr) minmax(300px, 1fr);
  gap: 16px;
  align-items: start;
}

.edit-main {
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

.card-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 0.75rem;
  flex-wrap: wrap;
  margin-bottom: 10px;
}

.card-head h3 {
  margin: 0;
  font-size: 1.02rem;
}

.hint,
.meta,
.code {
  color: var(--muted);
  font-size: 0.8rem;
}

.save-state {
  font-size: 0.8rem;
  color: var(--accent-strong);
  font-weight: 600;
}

.notice {
  margin: 0;
  padding: 0.65rem 0.85rem;
  border-radius: var(--radius-sm);
  background: var(--success-soft);
  border: 1px solid #b9dfd2;
  color: var(--success);
  font-size: 0.86rem;
}

.inline-error {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 0.75rem;
  padding: 0.65rem 0.85rem;
  border-radius: var(--radius-sm);
  background: var(--danger-soft);
  border: 1px solid #efc8c2;
  color: #8d1c14;
  font-size: 0.85rem;
}

.conflict {
  padding: 0.8rem 0.9rem;
  border-radius: var(--radius-sm);
  background: var(--warn-soft);
  border: 1px solid #ecd2b3;
  color: #8a4f16;
  font-size: 0.86rem;
}

.conflict p {
  margin: 0.3rem 0 0.6rem;
}

.readonly-banner,
.frozen-banner,
.warn {
  margin: 0;
  padding: 0.65rem 0.85rem;
  border-radius: var(--radius-sm);
  font-size: 0.84rem;
}

.readonly-banner {
  background: var(--info-soft);
  border: 1px solid #c8dbe4;
  color: #28546a;
}

.frozen-banner {
  background: #f2effa;
  border: 1px solid #d9d0ef;
  color: #5b3f8f;
}

.warn {
  margin: 0 0 0.75rem;
  background: var(--warn-soft);
  border: 1px solid #ecd2b3;
  color: #8a4f16;
}

.grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(220px, 1fr));
  gap: 0 1rem;
}

textarea,
input,
select {
  min-height: 36px;
  padding: 0.42rem 0.55rem;
  border: 1px solid var(--border-strong);
  border-radius: var(--radius-sm);
  background: #fff;
}

textarea {
  width: 100%;
  resize: vertical;
}

.inline-input {
  min-width: 220px;
}

.badge {
  border-radius: 999px;
  padding: 0.08rem 0.52rem;
  font-size: 0.72rem;
  background: #e7f0f4;
  color: #345a6e;
  white-space: nowrap;
}

.badge.draft {
  background: var(--warn-soft);
  color: #8a4f16;
}

.badge.published {
  background: var(--success-soft);
  color: var(--success);
}

.badge.pending_review {
  background: var(--warn-soft);
  color: #8a4f16;
}

.badge.rejected,
.badge.offline,
.badge.rs-invalid {
  background: var(--danger-soft);
  color: var(--danger);
}

.badge.frozen {
  background: #f2effa;
  color: #5b3f8f;
}

.badge.rs-valid {
  background: var(--success-soft);
  color: var(--success);
}

.badge.rs-pending_check {
  background: var(--warn-soft);
  color: #8a4f16;
}

.complete-ok {
  margin: 0;
  color: var(--success);
  font-size: 0.88rem;
}

.error-list {
  margin: 0.4rem 0;
  padding-left: 1.1rem;
  color: var(--danger);
  font-size: 0.84rem;
  display: grid;
  gap: 0.25rem;
}

.error-list li {
  display: flex;
  justify-content: space-between;
  gap: 0.75rem;
}

.invalid-hint {
  margin: 0.4rem 0 0;
  color: #8a4f16;
  font-size: 0.8rem;
}

.state {
  color: var(--muted);
  font-size: 0.88rem;
}

.state.small {
  font-size: 0.82rem;
  margin: 0.3rem 0;
}

.chapter {
  border: 1px solid var(--border);
  border-radius: 8px;
  padding: 12px;
  margin-bottom: 12px;
  background: #fff;
}

.chapter:last-child {
  margin-bottom: 0;
}

.chapter-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 0.75rem;
  flex-wrap: wrap;
}

.chapter-title {
  display: flex;
  align-items: center;
  gap: 0.5rem;
  flex-wrap: wrap;
}

.order {
  color: var(--accent-strong);
  font-weight: 700;
  font-size: 0.82rem;
}

.resource-block {
  margin-top: 12px;
  padding-top: 10px;
  border-top: 1px solid #edf2f4;
}

.subhead {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 0.4rem;
}

.subhead h4 {
  margin: 0;
  font-size: 0.88rem;
}

.resource-list {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.resource-row {
  border: 1px solid #e4ecf0;
  border-radius: 8px;
  padding: 9px 10px;
  display: flex;
  flex-direction: column;
  gap: 0.4rem;
}

.resource-main {
  display: flex;
  justify-content: space-between;
  gap: 0.75rem;
  flex-wrap: wrap;
}

.resource-title {
  display: flex;
  align-items: center;
  gap: 0.45rem;
  flex-wrap: wrap;
}

.url {
  margin: 0.25rem 0 0;
  color: var(--muted);
  font-size: 0.78rem;
  word-break: break-all;
}

.confirm {
  margin-top: 0.45rem;
  padding: 0.55rem 0.65rem;
  border-radius: var(--radius-sm);
  background: var(--danger-soft);
  border: 1px solid #efc8c2;
  color: #8d1c14;
  font-size: 0.82rem;
  display: flex;
  align-items: center;
  gap: 0.5rem;
  flex-wrap: wrap;
}

.edit-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(180px, 1fr));
  gap: 0.55rem;
  width: 100%;
}

.edit-grid label {
  display: flex;
  flex-direction: column;
  gap: 0.25rem;
  font-size: 0.8rem;
  color: #405669;
}

.add-form,
.add-chapter {
  margin-top: 0.65rem;
  padding: 0.7rem;
  border-radius: 8px;
  background: #f6fafb;
  border: 1px solid #d8e5ea;
  display: flex;
  flex-direction: column;
  gap: 0.5rem;
}

.add-chapter {
  flex-direction: row;
  align-items: center;
  flex-wrap: wrap;
}

.add-chapter label {
  font-size: 0.84rem;
  font-weight: 600;
}

.add-chapter input {
  flex: 1 1 180px;
  min-width: 0;
}

.review-details {
  border-top: 1px solid #e8eef1;
  padding-top: 8px;
}

.review-details summary {
  cursor: pointer;
  color: #405669;
  font-size: 0.82rem;
  font-weight: 600;
}

.review-list {
  list-style: none;
  margin: 8px 0 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.review-item {
  border: 1px solid #e4ecf0;
  border-radius: 8px;
  padding: 8px 10px;
  display: flex;
  flex-direction: column;
  gap: 0.25rem;
  font-size: 0.82rem;
}

.review-main {
  display: flex;
  align-items: center;
  gap: 0.45rem;
  flex-wrap: wrap;
}

.review-item p {
  margin: 0;
}

.review-comment {
  color: #31475a;
}

#chapters,
#quiz-config {
  scroll-margin-top: 88px;
}

.chapter-tree-card {
  position: sticky;
  top: 88px;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.tree-intro {
  margin: 0;
}

.tree-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
  max-height: 420px;
  overflow-y: auto;
  padding-right: 2px;
}

.tree-group {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.tree-chapter {
  width: 100%;
  min-height: 44px;
  display: grid;
  grid-template-columns: auto minmax(0, 1fr) auto;
  align-items: center;
  gap: 8px;
  text-align: left;
  padding: 8px 10px;
  border: 1px solid var(--border);
  border-left: 3px solid transparent;
  border-radius: 7px;
  background: #fff;
  color: #334c5f;
}

.tree-chapter:hover {
  background: #f5fafb;
  border-color: #b7d2d8;
}

.tree-chapter.active {
  background: var(--accent-soft);
  border-color: #a8cdd1;
  border-left-color: var(--accent);
  color: var(--accent-strong);
  font-weight: 700;
}

.tree-order {
  font-size: 0.72rem;
  color: var(--muted);
  white-space: nowrap;
}

.tree-chapter.active .tree-order {
  color: var(--accent-strong);
}

.tree-title {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.tree-chapter small {
  color: var(--muted);
  font-size: 0.7rem;
  font-weight: 400;
  white-space: nowrap;
}

.tree-resources {
  list-style: none;
  margin: 0 0 4px 14px;
  padding: 0 0 0 10px;
  border-left: 1px solid #dbe6ea;
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.tree-resource {
  width: 100%;
  min-height: 32px;
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
  padding: 5px 7px;
  border: 1px solid transparent;
  border-radius: 5px;
  background: transparent;
  color: #405669;
  text-align: left;
  font-size: 0.78rem;
}

.tree-resource:hover {
  background: #f4f9fa;
}

.tree-resource.active {
  background: var(--accent-soft);
  border-color: #b7d2d8;
  color: var(--accent-strong);
  font-weight: 600;
}

.tree-resource span {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.tree-resource small {
  font-size: 0.68rem;
  white-space: nowrap;
}

.tree-resource small.rs-valid {
  color: var(--success);
}

.tree-resource small.rs-invalid {
  color: var(--danger);
}

.tree-resource small.rs-pending_check {
  color: #8a4f16;
}

.tree-add {
  margin-top: 2px;
  flex-direction: column;
  align-items: stretch;
}

.tree-add input {
  flex: 0 0 auto;
  width: 100%;
  min-height: 38px;
}

.tree-add button {
  width: 100%;
}

.preview-chapter h4 {
  margin: 0.6rem 0 0.25rem;
  font-size: 0.88rem;
}

.preview-chapter ul {
  margin: 0;
  padding-left: 1.1rem;
  color: var(--muted);
  font-size: 0.82rem;
  word-break: break-all;
}

@media (max-width: 1020px) {
  .edit-layout {
    grid-template-columns: 1fr;
  }

  .chapter-tree-card {
    position: static;
  }
}

@media (max-width: 640px) {
  .card {
    padding: 13px;
  }

  .page-head h2 {
    font-size: 1.3rem;
  }
}
</style>
