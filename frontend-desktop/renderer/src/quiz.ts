import type {
  BridgeError,
  QuizAnswerInput,
  QuizAnswerResult,
  StudentQuizQuestion,
  StudentQuizView
} from './api'

export interface QuizSelectionEntry {
  selectedOptionId?: string
  booleanAnswer?: boolean
}

export type QuizSelection = Record<number, QuizSelectionEntry>

export function newQuizRequestId(): string {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
    return crypto.randomUUID()
  }
  const random = Math.random().toString(36).slice(2, 12)
  return `quiz-${Date.now()}-${random}`
}

export function buildQuizAnswers(
  quiz: StudentQuizView,
  selection: QuizSelection
): { answers: QuizAnswerInput[]; missing: StudentQuizQuestion[]; invalid: string[] } {
  const answers: QuizAnswerInput[] = []
  const missing: StudentQuizQuestion[] = []
  const invalid: string[] = []
  for (const question of quiz.questions) {
    const entry = selection[question.questionId]
    if (question.type === 'SINGLE') {
      if (!entry || entry.selectedOptionId === undefined) {
        missing.push(question)
        continue
      }
      if (!question.options.some((option) => option.optionId === entry.selectedOptionId)) {
        invalid.push(`第 ${question.questionId} 题选择的选项不属于本题`)
        continue
      }
      answers.push({ questionId: question.questionId, selectedOptionId: entry.selectedOptionId })
    } else {
      if (!entry || typeof entry.booleanAnswer !== 'boolean') {
        missing.push(question)
        continue
      }
      answers.push({ questionId: question.questionId, booleanAnswer: entry.booleanAnswer })
    }
  }
  return { answers, missing, invalid }
}

export function answersDigest(answers: QuizAnswerInput[]): string {
  const normalized = [...answers]
    .sort((left, right) => left.questionId - right.questionId)
    .map((answer) => ({
      questionId: answer.questionId,
      selectedOptionId: answer.selectedOptionId ?? null,
      booleanAnswer: answer.booleanAnswer ?? null
    }))
  return JSON.stringify(normalized)
}

function pad(value: number): string {
  return value < 10 ? `0${value}` : String(value)
}

export function formatQuizDateTime(iso: string | null): string {
  if (!iso) {
    return '不限'
  }
  const date = new Date(iso)
  if (Number.isNaN(date.getTime())) {
    return iso
  }
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(
    date.getHours()
  )}:${pad(date.getMinutes())}`
}

export function formatQuizScore(value: number): string {
  const numeric = Number(value)
  if (!Number.isFinite(numeric)) {
    return '0'
  }
  return numeric.toFixed(2).replace(/\.?0+$/, '')
}

export function isQuizExpired(quiz: StudentQuizView, now: number): boolean {
  if (!quiz.closeAt) {
    return false
  }
  const closeAt = Date.parse(quiz.closeAt)
  return Number.isFinite(closeAt) && now >= closeAt
}

export function serverNow(quiz: StudentQuizView, loadedAtMs: number): number {
  const serverTime = Date.parse(quiz.serverTime)
  if (!Number.isFinite(serverTime)) {
    return Date.now()
  }
  return serverTime + (Date.now() - loadedAtMs)
}

export function mapQuizError(error: BridgeError): string {
  if (error.status === 401) {
    return '登录状态已失效，请重新登录'
  }
  if (error.status === 403 && error.code === 'ENROLLMENT_REQUIRED') {
    return '请先加入课程后再参加本章测验'
  }
  if (error.status === 403) {
    return '当前账号无权访问该测验'
  }
  if (error.status === 404) {
    return '测验不存在或已不可访问'
  }
  if (error.status === 409 && error.code === 'QUIZ_STATE_CONFLICT') {
    return '测验尚未开放、已过截止时间或课程已下架，暂不可作答'
  }
  if (error.status === 409 && error.code === 'REQUEST_CONFLICT') {
    return '本次请求标识已用于不同答案，已为你生成新的请求标识，请重新确认交卷'
  }
  if (error.status === 0 || error.code === 'TIMEOUT' || error.code === 'NETWORK_ERROR') {
    return error.message || '无法连接服务器，交卷结果尚未确认，请查询后再重试'
  }
  if (error.status === 400) {
    return error.message || '答题数据格式不正确'
  }
  if (error.status >= 500) {
    return error.correlationId
      ? `${error.message || '服务暂时不可用，请稍后重试'}（关联号：${error.correlationId}）`
      : error.message || '服务暂时不可用，请稍后重试'
  }
  return error.message || '操作失败，请重试'
}

export function isQuizSessionExpired(error: BridgeError): boolean {
  return error.status === 401
}

export function isQuizUnconfirmed(error: BridgeError): boolean {
  return error.status === 0 || error.code === 'TIMEOUT' || error.code === 'NETWORK_ERROR'
}

export function answerOptionText(answer: QuizAnswerResult, optionId: string | null): string {
  if (!optionId) {
    return '未作答'
  }
  const matched = answer.options.find((option) => option.optionId === optionId)
  return matched ? `${matched.optionId}. ${matched.text}` : optionId
}

export function booleanAnswerText(value: boolean | null): string {
  if (value === null) {
    return '未作答'
  }
  return value ? '正确' : '错误'
}

export function selectedAnswerText(answer: QuizAnswerResult): string {
  if (answer.type === 'TRUE_FALSE') {
    return booleanAnswerText(answer.booleanAnswer)
  }
  return answerOptionText(answer, answer.selectedOptionId)
}

export function correctAnswerText(answer: QuizAnswerResult): string {
  if (answer.type === 'TRUE_FALSE') {
    return booleanAnswerText(answer.correctBoolean)
  }
  return answerOptionText(answer, answer.correctOptionId)
}
