import { ApiError } from '../api/http'
import type {
  QuestionType,
  QuizQuestionInput,
  QuizSavePayload,
  TeacherQuizView
} from '../api/quiz'

export interface QuizOptionDraft {
  optionId: string
  text: string
}

export interface QuizQuestionDraft {
  localKey: string
  questionId: number | null
  type: QuestionType
  stem: string
  explanation: string
  score: string
  options: QuizOptionDraft[]
  correctOptionId: string
  correctBoolean: boolean | null
}

export interface QuizFormState {
  openAt: string
  closeAt: string
  questions: QuizQuestionDraft[]
}

export interface QuizFieldError {
  path: string
  message: string
}

let draftSequence = 0

function nextLocalKey(): string {
  draftSequence += 1
  return `draft-${draftSequence}`
}

export function nextOptionId(existing: string[]): string {
  const used = new Set(existing)
  for (let code = 97; code <= 122; code += 1) {
    const letter = String.fromCharCode(code)
    if (!used.has(letter)) {
      return letter
    }
  }
  let index = existing.length + 1
  while (used.has(`opt-${index}`)) {
    index += 1
  }
  return `opt-${index}`
}

function pad(value: number): string {
  return value < 10 ? `0${value}` : String(value)
}

export function toLocalInput(iso: string | null): string {
  if (!iso) {
    return ''
  }
  const date = new Date(iso)
  if (Number.isNaN(date.getTime())) {
    return ''
  }
  const year = date.getFullYear()
  const month = pad(date.getMonth() + 1)
  const day = pad(date.getDate())
  const hour = pad(date.getHours())
  const minute = pad(date.getMinutes())
  return `${year}-${month}-${day}T${hour}:${minute}`
}

export function fromLocalInput(value: string): string | null {
  const trimmed = value.trim()
  if (!trimmed) {
    return null
  }
  const date = new Date(trimmed)
  if (Number.isNaN(date.getTime())) {
    return null
  }
  return date.toISOString()
}

export function createQuestionDraft(type: QuestionType): QuizQuestionDraft {
  if (type === 'SINGLE') {
    return {
      localKey: nextLocalKey(),
      questionId: null,
      type,
      stem: '',
      explanation: '',
      score: '5',
      options: [
        { optionId: 'a', text: '' },
        { optionId: 'b', text: '' }
      ],
      correctOptionId: 'a',
      correctBoolean: null
    }
  }
  return {
    localKey: nextLocalKey(),
    questionId: null,
    type,
    stem: '',
    explanation: '',
    score: '5',
    options: [],
    correctOptionId: '',
    correctBoolean: true
  }
}

export function buildQuizForm(quiz: TeacherQuizView | null): QuizFormState {
  if (!quiz) {
    return { openAt: '', closeAt: '', questions: [] }
  }
  return {
    openAt: toLocalInput(quiz.openAt),
    closeAt: toLocalInput(quiz.closeAt),
    questions: quiz.questions.map((question) => ({
      localKey: nextLocalKey(),
      questionId: question.questionId,
      type: question.type,
      stem: question.stem,
      explanation: question.explanation ?? '',
      score: String(question.score),
      options: question.options.map((option) => ({ ...option })),
      correctOptionId: question.correctOptionIds[0] ?? '',
      correctBoolean: question.correctBoolean
    }))
  }
}

export function switchQuestionType(question: QuizQuestionDraft, type: QuestionType): void {
  question.type = type
  if (type === 'SINGLE') {
    question.correctBoolean = null
    if (question.options.length < 2) {
      const first = nextOptionId(question.options.map((option) => option.optionId))
      question.options.push({ optionId: first, text: '' })
      const second = nextOptionId(question.options.map((option) => option.optionId))
      question.options.push({ optionId: second, text: '' })
    }
    if (!question.options.some((option) => option.optionId === question.correctOptionId)) {
      question.correctOptionId = question.options[0]?.optionId ?? ''
    }
  } else {
    question.options = []
    question.correctOptionId = ''
    if (question.correctBoolean === null) {
      question.correctBoolean = true
    }
  }
}

export function addQuestionOption(question: QuizQuestionDraft): void {
  const optionId = nextOptionId(question.options.map((option) => option.optionId))
  question.options.push({ optionId, text: '' })
  if (!question.correctOptionId) {
    question.correctOptionId = optionId
  }
}

export function removeQuestionOption(question: QuizQuestionDraft, optionId: string): void {
  if (question.options.length <= 2) {
    return
  }
  question.options = question.options.filter((option) => option.optionId !== optionId)
  if (question.correctOptionId === optionId) {
    question.correctOptionId = question.options[0]?.optionId ?? ''
  }
}

export function validateQuizForm(form: QuizFormState): {
  errors: QuizFieldError[]
  payload: QuizSavePayload | null
} {
  const errors: QuizFieldError[] = []
  let openAt: string | null = null
  let closeAt: string | null = null

  if (form.openAt.trim()) {
    openAt = fromLocalInput(form.openAt)
    if (!openAt) {
      errors.push({ path: 'openAt', message: '开始时间格式无效' })
    }
  }
  if (form.closeAt.trim()) {
    closeAt = fromLocalInput(form.closeAt)
    if (!closeAt) {
      errors.push({ path: 'closeAt', message: '结束时间格式无效' })
    }
  }
  if (openAt && closeAt && new Date(openAt).getTime() >= new Date(closeAt).getTime()) {
    errors.push({ path: 'time', message: '结束时间必须晚于开始时间（按本地时区换算为 UTC 后比较）' })
  }

  if (form.questions.length === 0) {
    errors.push({ path: 'questions', message: '至少需要 1 道题目' })
  }

  const inputs: QuizQuestionInput[] = []
  form.questions.forEach((question, index) => {
    const prefix = `第 ${index + 1} 题`
    const stem = question.stem.trim()
    if (!stem) {
      errors.push({ path: `${question.localKey}.stem`, message: `${prefix}：题干不能为空` })
    } else if (stem.length > 2000) {
      errors.push({ path: `${question.localKey}.stem`, message: `${prefix}：题干不能超过 2000 字符` })
    }
    const explanation = question.explanation.trim()
    if (explanation.length > 4000) {
      errors.push({
        path: `${question.localKey}.explanation`,
        message: `${prefix}：解析不能超过 4000 字符`
      })
    }

    const scoreText = question.score.trim()
    const scoreValue = Number(scoreText)
    const scoreValid =
      /^\d+(\.\d{1,2})?$/.test(scoreText) &&
      Number.isFinite(scoreValue) &&
      scoreValue > 0 &&
      scoreValue <= 9999.99
    if (!scoreValid) {
      errors.push({
        path: `${question.localKey}.score`,
        message: `${prefix}：分值必须为正数且最多 2 位小数（≤9999.99）`
      })
    }

    if (question.type === 'SINGLE') {
      if (question.options.length < 2) {
        errors.push({
          path: `${question.localKey}.options`,
          message: `${prefix}：单选题至少需要 2 个选项`
        })
      }
      const seen = new Set<string>()
      question.options.forEach((option) => {
        if (seen.has(option.optionId)) {
          errors.push({
            path: `${question.localKey}.options`,
            message: `${prefix}：选项标识重复`
          })
        }
        seen.add(option.optionId)
        const text = option.text.trim()
        if (!text) {
          errors.push({
            path: `${question.localKey}.option.${option.optionId}`,
            message: `${prefix}：选项 ${option.optionId} 文本不能为空`
          })
        } else if (text.length > 1000) {
          errors.push({
            path: `${question.localKey}.option.${option.optionId}`,
            message: `${prefix}：选项 ${option.optionId} 文本不能超过 1000 字符`
          })
        }
      })
      if (!seen.has(question.correctOptionId)) {
        errors.push({
          path: `${question.localKey}.correct`,
          message: `${prefix}：请选择一个正确答案`
        })
      }
      inputs.push({
        type: 'SINGLE',
        stem,
        explanation: explanation || null,
        score: scoreValue,
        options: question.options.map((option) => ({
          optionId: option.optionId,
          text: option.text.trim()
        })),
        correctOptionIds: [question.correctOptionId]
      })
    } else {
      if (question.correctBoolean === null) {
        errors.push({
          path: `${question.localKey}.correct`,
          message: `${prefix}：请选择判断题的正确答案`
        })
      }
      inputs.push({
        type: 'TRUE_FALSE',
        stem,
        explanation: explanation || null,
        score: scoreValue,
        options: [],
        correctOptionIds: [],
        correctBoolean: question.correctBoolean
      })
    }
  })

  if (errors.length > 0) {
    return { errors, payload: null }
  }
  return { errors, payload: { openAt, closeAt, questions: inputs } }
}

export function quizErrorMessage(error: unknown, fallback = '测验操作失败，请重试'): string {
  if (!(error instanceof ApiError)) {
    return error instanceof Error && error.message ? error.message : fallback
  }
  switch (error.code) {
    case 'COURSE_STATE_CONFLICT':
      return '课程已不是从未发布草稿（待审核、已发布、已下架或曾发布），测验配置只读，请刷新课程。'
    case 'VALIDATION_ERROR':
      return error.message || '测验配置不符合要求，请检查后重试。'
    case 'NOT_FOUND':
      return '课程、章节或答卷不存在，或无权访问。'
    case 'AUTH_FORBIDDEN':
      return '当前账号无权查看或修改该课程测验。'
    case 'TIMEOUT':
    case 'NETWORK_ERROR':
      return error.message
    default:
      if (error.status === 401) {
        return '登录状态已失效，请重新登录。'
      }
      if (error.status === 403) {
        return '当前账号无权执行此操作。'
      }
      if (error.status === 404) {
        return '请求的资源不存在或无权访问。'
      }
      if (error.status >= 500) {
        return `服务暂时不可用，请稍后重试${error.correlationId ? `（关联号：${error.correlationId}）` : ''}`
      }
      return error.message || fallback
  }
}
