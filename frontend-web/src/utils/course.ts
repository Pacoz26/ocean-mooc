import type {
  CompletenessError,
  CourseBasicPayload,
  CourseStatus,
  ResourceStatus
} from '../api/course'

export const courseStatusLabels: Record<CourseStatus, string> = {
  DRAFT: '草稿',
  PENDING_REVIEW: '待审核',
  REJECTED: '已驳回',
  PUBLISHED: '已发布',
  OFFLINE: '已下架'
}

export const resourceStatusLabels: Record<ResourceStatus, string> = {
  PENDING_CHECK: '待检查',
  VALID: '有效',
  INVALID: '失效'
}

export function isHttpUrl(value: string): boolean {
  const trimmed = value.trim()
  if (!trimmed || trimmed.length > 512 || /\s/.test(trimmed)) {
    return false
  }
  try {
    const url = new URL(trimmed)
    return (
      (url.protocol === 'http:' || url.protocol === 'https:') &&
      Boolean(url.host) &&
      url.username === '' &&
      url.password === ''
    )
  } catch {
    return false
  }
}

export interface BasicInfoErrors {
  courseName: string
  coverUrl: string
  description: string
}

export function validateBasicInfo(input: {
  courseName: string
  coverUrl: string
  description: string
}): BasicInfoErrors {
  const errors: BasicInfoErrors = { courseName: '', coverUrl: '', description: '' }
  const name = input.courseName.trim()
  if (!name) {
    errors.courseName = '请输入课程标题'
  } else if (name.length > 120) {
    errors.courseName = '课程标题不能超过 120 个字符'
  }
  const cover = input.coverUrl.trim()
  if (cover && !isHttpUrl(cover)) {
    errors.coverUrl = '封面链接必须是 http/https URL，且不超过 512 字符、不含凭据'
  }
  if (input.description.trim().length > 2000) {
    errors.description = '简介不能超过 2000 个字符'
  }
  return errors
}

export function normalizeBasicPayload(input: {
  courseName: string
  coverUrl: string
  description: string
  categoryId: number | null
}): CourseBasicPayload {
  return {
    courseName: input.courseName.trim(),
    coverUrl: input.coverUrl.trim() || null,
    description: input.description.trim() || null,
    categoryId: input.categoryId
  }
}

export function validateVideoInput(input: {
  title: string
  url: string
  durationSeconds: number
}): string {
  if (!input.title.trim()) {
    return '请输入视频标题'
  }
  if (input.title.trim().length > 120) {
    return '视频标题不能超过 120 个字符'
  }
  if (!isHttpUrl(input.url)) {
    return '视频链接必须是 http/https URL，且不超过 512 字符、不含凭据'
  }
  if (!Number.isInteger(input.durationSeconds) || input.durationSeconds <= 0) {
    return '视频时长必须是正整数秒'
  }
  return ''
}

export function validateAttachmentInput(input: { name: string; url: string }): string {
  if (!input.name.trim()) {
    return '请输入课件名称'
  }
  if (input.name.trim().length > 120) {
    return '课件名称不能超过 120 个字符'
  }
  if (!isHttpUrl(input.url)) {
    return '课件链接必须是 http/https URL，且不超过 512 字符、不含凭据'
  }
  return ''
}

export function completenessLabel(error: CompletenessError): string {
  const labels: Record<string, string> = {
    COURSE_NAME_REQUIRED: '缺少课程标题',
    DESCRIPTION_REQUIRED: '缺少课程简介',
    COVER_URL_REQUIRED: '缺少封面链接',
    CATEGORY_REQUIRED: '尚未选择分类',
    CATEGORY_DISABLED: '所选分类已停用，请重新选择启用分类',
    CHAPTER_REQUIRED: '至少需要一个章节',
    VIDEO_REQUIRED: '至少需要一个有效视频',
    VIDEO_DURATION_INVALID: '存在时长不合法的视频',
    VIDEO_NOT_VALID: '存在未确认有效的视频',
    ATTACHMENT_NOT_VALID: '存在未确认有效的课件',
    QUIZ_REQUIRED: '存在尚未配置练习的章节',
    QUIZ_EMPTY: '存在未添加题目的练习',
    QUIZ_TIME_INVALID: '练习开放时间不合法',
    QUIZ_QUESTION_INVALID: '存在题型无效的题目',
    QUIZ_SCORE_INVALID: '题目分值必须大于 0',
    QUIZ_OPTIONS_INVALID: '单选题至少需要 2 个选项',
    QUIZ_ANSWER_INVALID: '题目正确答案配置不合法'
  }
  return labels[error.code] ?? error.message
}

export function formatTime(value: string | null | undefined): string {
  if (!value) {
    return '—'
  }
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) {
    return value
  }
  return date.toLocaleString('zh-CN', { hour12: false })
}

export function reorderIds(
  items: Array<{ id: number }>,
  index: number,
  delta: -1 | 1
): number[] | null {
  const target = index + delta
  if (index < 0 || index >= items.length || target < 0 || target >= items.length) {
    return null
  }
  const ids = items.map((item) => item.id)
  const [moved] = ids.splice(index, 1)
  ids.splice(target, 0, moved)
  return ids
}
