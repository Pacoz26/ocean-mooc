import { request } from './http'
import type { PageData } from './course'

export type QuestionType = 'SINGLE' | 'TRUE_FALSE'

export interface QuizOptionView {
  optionId: string
  text: string
}

export interface TeacherQuestionView {
  questionId: number
  type: QuestionType
  stem: string
  explanation: string | null
  score: number
  options: QuizOptionView[]
  correctOptionIds: string[]
  correctBoolean: boolean | null
}

export interface TeacherQuizView {
  quizId: number
  courseId: number
  chapterId: number
  openAt: string | null
  closeAt: string | null
  questions: TeacherQuestionView[]
}

export interface QuizQuestionInput {
  type: QuestionType
  stem: string
  explanation?: string | null
  score: number
  options?: QuizOptionView[]
  correctOptionIds?: string[]
  correctBoolean?: boolean | null
}

export interface QuizSavePayload {
  openAt: string | null
  closeAt: string | null
  questions: QuizQuestionInput[]
}

export interface SubmissionSummary {
  submissionId: number
  quizId: number
  courseId: number
  chapterId: number
  chapterTitle: string | null
  studentId: number
  studentUsername: string
  studentName: string
  requestId: string
  attemptNumber: number
  submittedAt: string
  score: number
  maxScore: number
}

export interface OptionSnapshot {
  optionId: string
  text: string
  correct: boolean
}

export interface AnswerResult {
  questionId: number
  type: QuestionType
  stem: string
  explanation: string | null
  score: number
  earnedScore: number
  correct: boolean
  selectedOptionId: string | null
  booleanAnswer: boolean | null
  correctOptionId: string | null
  correctBoolean: boolean | null
  options: OptionSnapshot[]
}

export interface SubmissionResult {
  submissionId: number
  quizId: number
  courseId: number
  chapterId: number
  chapterTitle: string | null
  studentId: number
  studentUsername: string
  studentName: string
  requestId: string
  attemptNumber: number
  submittedAt: string
  score: number
  maxScore: number
  answers: AnswerResult[]
}

export interface SubmissionQuery {
  chapterId?: number | null
  quizId?: number | null
  studentId?: number | null
  page?: number
  size?: number
}

function submissionQueryString(query: SubmissionQuery): string {
  const params = new URLSearchParams()
  if (query.chapterId) {
    params.set('chapterId', String(query.chapterId))
  }
  if (query.quizId) {
    params.set('quizId', String(query.quizId))
  }
  if (query.studentId) {
    params.set('studentId', String(query.studentId))
  }
  params.set('page', String(query.page ?? 0))
  params.set('size', String(query.size ?? 20))
  return `?${params.toString()}`
}

export function getTeacherQuiz(
  token: string,
  courseId: number,
  chapterId: number
): Promise<TeacherQuizView | null> {
  return request<TeacherQuizView | null>(
    `/api/v1/teacher/courses/${courseId}/chapters/${chapterId}/quiz`,
    { token }
  )
}

export function saveTeacherQuiz(
  token: string,
  courseId: number,
  chapterId: number,
  payload: QuizSavePayload
): Promise<TeacherQuizView> {
  return request<TeacherQuizView>(
    `/api/v1/teacher/courses/${courseId}/chapters/${chapterId}/quiz`,
    { method: 'PUT', token, body: payload }
  )
}

export function listTeacherSubmissions(
  token: string,
  courseId: number,
  query: SubmissionQuery = {}
): Promise<PageData<SubmissionSummary>> {
  return request<PageData<SubmissionSummary>>(
    `/api/v1/teacher/courses/${courseId}/submissions${submissionQueryString(query)}`,
    { token }
  )
}

export function getTeacherSubmission(
  token: string,
  courseId: number,
  submissionId: number
): Promise<SubmissionResult> {
  return request<SubmissionResult>(
    `/api/v1/teacher/courses/${courseId}/submissions/${submissionId}`,
    { token }
  )
}
