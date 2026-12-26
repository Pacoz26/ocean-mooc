export type Role = 'STUDENT' | 'TEACHER' | 'ADMIN'

export interface UserProfile {
  id: number
  username: string
  email: string
  role: Role
  displayName: string
  roles: Role[]
}

export interface AppInfo {
  name: string
  version: string
  electron: string
  chrome: string
  node: string
  platform: string
  arch: string
}

export interface PlayerConfig {
  url: string
  title: string
  sourceLabel: string
}

export type CourseStatus = 'DRAFT' | 'PENDING_REVIEW' | 'REJECTED' | 'PUBLISHED' | 'OFFLINE'
export type ResourceStatus = 'PENDING_CHECK' | 'VALID' | 'INVALID'

export interface PageResult<T> {
  items: T[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}

export interface StudentCategory {
  id: number
  name: string
  parentId: number | null
  sortOrder: number
}

export interface StudentCourseSummary {
  id: number
  courseName: string
  teacherName: string | null
  teacherUsername: string | null
  categoryId: number | null
  categoryName: string | null
  coverUrl: string | null
  enrolled: boolean
  enrolledCount: number
  firstPublishedAt: string | null
}

export interface StudentVideoOutline {
  id: number
  title: string
  durationSeconds: number
  sortOrder: number
}

export interface StudentChapterOutline {
  id: number
  title: string
  sortOrder: number
  videos: StudentVideoOutline[]
  quizId: number | null
}

export interface StudentCourseDetail {
  id: number
  courseName: string
  teacherName: string | null
  teacherUsername: string | null
  categoryId: number | null
  categoryName: string | null
  coverUrl: string | null
  description: string | null
  enrolled: boolean
  enrolledCount: number
  firstPublishedAt: string | null
  chapterCount: number
  videoCount: number
  totalDurationSeconds: number
  chapters: StudentChapterOutline[]
}

export interface StudentEnrollmentResult {
  id: number
  studentId: number
  courseId: number
  joinedAt: string
}

export interface StudentMyCourse {
  courseId: number
  courseName: string
  teacherName: string | null
  categoryId: number | null
  categoryName: string | null
  coverUrl: string | null
  status: CourseStatus
  available: boolean
  joinedAt: string
}

export interface StudentVideoAccess {
  id: number
  chapterId: number
  courseId: number
  chapterTitle: string
  courseName: string
  title: string
  url: string
  durationSeconds: number
  resourceStatus: ResourceStatus
}

export interface StudentAttachmentAccess {
  id: number
  chapterId: number
  chapterTitle: string
  name: string
  url: string
  resourceStatus: ResourceStatus
  sortOrder: number
}

export interface StudentCourseQuery {
  keyword?: string
  categoryId?: number | null
  sort?: 'popular' | 'latest'
  page?: number
  size?: number
}

export interface StudentNote {
  id: number
  studentId: number
  courseId: number
  chapterId: number
  videoId: number
  videoTitle: string | null
  timestampSeconds: number
  text: string
  createdAt: string
  updatedAt: string
  version: number
}

export interface StudentNoteQuery {
  courseId: number
  videoId?: number | null
  keyword?: string
  page?: number
  size?: number
}

export interface StudentNoteCreate {
  requestId: string
  courseId: number
  videoId: number
  timestampSeconds: number
  text: string
}

export interface StudentNoteUpdate {
  noteId: number
  timestampSeconds: number
  text: string
  version: number
}

export interface ProgressSession {
  sessionId: number
  courseId: number
  videoId: number
  status: string
  createdAt: string
  lastActivityAt: string
  expiresAt: string
}

export interface ProgressEventPayload {
  sessionId: number
  sequence: number
  fromSeconds: number
  toSeconds: number
  positionSeconds: number
  activeSeconds: number
  playbackRate: number
}

export interface ProgressEventReceipt extends ProgressEventPayload {
  eventId: number
  courseId: number
  videoId: number
  receivedAt: string
  replayed: boolean
}

export interface VideoProgressView {
  videoId: number
  chapterId: number
  title: string
  durationSeconds: number
  coveredSeconds: number
  progressPercent: number
  completed: boolean
  lastPositionSeconds: number
  activeSeconds: number
  updatedAt: string | null
}

export interface CourseProgressView {
  courseId: number
  courseName: string
  videoCount: number
  totalDurationSeconds: number
  coveredSeconds: number
  progressPercent: number
  completed: boolean
  activeSeconds: number
  completionThresholdPercent: number
  videos: VideoProgressView[]
}

export type QuestionType = 'SINGLE' | 'TRUE_FALSE'

export interface StudentQuizOption {
  optionId: string
  text: string
}

export interface StudentQuizQuestion {
  questionId: number
  type: QuestionType
  stem: string
  score: number
  options: StudentQuizOption[]
}

export interface StudentQuizView {
  quizId: number
  courseId: number
  chapterId: number
  chapterTitle: string | null
  courseName: string
  openAt: string | null
  closeAt: string | null
  serverTime: string
  questions: StudentQuizQuestion[]
}

export interface QuizAnswerInput {
  questionId: number
  selectedOptionId?: string
  booleanAnswer?: boolean
}

export interface QuizSubmissionCreate {
  requestId: string
  answers: QuizAnswerInput[]
}

export interface QuizOptionSnapshot {
  optionId: string
  text: string
  correct: boolean
}

export interface QuizAnswerResult {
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
  options: QuizOptionSnapshot[]
}

export interface QuizSubmissionResult {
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
  answers: QuizAnswerResult[]
}

export interface QuizSubmissionSummary {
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

export interface QuizSubmissionQuery {
  courseId?: number
  quizId?: number
  page?: number
  size?: number
}

export interface StudentResumeInfo {
  videoId: number
  chapterId: number
  videoTitle: string
  positionSeconds: number
  updatedAt: string
}

export interface StudentQuizFeedback {
  quizId: number
  chapterId: number
  chapterTitle: string | null
  maxScore: number
  submissionCount: number
  bestScore: number | null
  bestPercent: number | null
  lastSubmittedAt: string | null
}

export interface StudentCourseStat {
  courseId: number
  courseName: string
  teacherName: string | null
  status: CourseStatus
  available: boolean
  joinedAt: string
  chapterCount: number
  videoCount: number
  totalDurationSeconds: number
  coveredSeconds: number
  progressPercent: number
  completed: boolean
  activeSeconds: number
  resume: StudentResumeInfo | null
  quizzes: StudentQuizFeedback[]
  noteCount: number
}

export interface StudentOverview {
  studentId: number
  username: string
  displayName: string
  totalActiveSeconds: number
  enrolledCourseCount: number
  completedCourseCount: number
  totalCoveredSeconds: number
  totalCourseDurationSeconds: number
  courses: StudentCourseStat[]
}

export interface NotePlaybackTarget {
  noteId: number
  courseId: number
  chapterId: number
  videoId: number
  videoTitle: string | null
  timestampSeconds: number
  text: string
  available: boolean
  reason: 'COURSE_UNAVAILABLE' | 'ENROLLMENT_REQUIRED' | 'VIDEO_UNAVAILABLE' | null
  media: StudentVideoAccess | null
}

export interface BridgeError {
  status: number
  code: string
  message: string
  correlationId?: string
}

export type BridgeResult<T> = { ok: true; data: T } | { ok: false; error: BridgeError }

export interface OceanApi {
  app: { getInfo(): Promise<BridgeResult<AppInfo>> }
  auth: {
    login(payload: { username: string; password: string }): Promise<BridgeResult<UserProfile>>
    register(payload: {
      username: string
      email: string
      password: string
    }): Promise<BridgeResult<UserProfile>>
    me(): Promise<BridgeResult<UserProfile>>
    restore(): Promise<BridgeResult<UserProfile | null>>
    logout(): Promise<BridgeResult<null>>
  }
  player: { getConfig(): Promise<BridgeResult<PlayerConfig>> }
  student: {
    categories(): Promise<BridgeResult<StudentCategory[]>>
    courses(params?: StudentCourseQuery): Promise<BridgeResult<PageResult<StudentCourseSummary>>>
    course(courseId: number): Promise<BridgeResult<StudentCourseDetail>>
    enroll(courseId: number): Promise<BridgeResult<StudentEnrollmentResult>>
    enrollments(params?: { page?: number; size?: number }): Promise<BridgeResult<PageResult<StudentMyCourse>>>
    video(videoId: number): Promise<BridgeResult<StudentVideoAccess>>
    attachments(courseId: number): Promise<BridgeResult<StudentAttachmentAccess[]>>
    notes(params: StudentNoteQuery): Promise<BridgeResult<PageResult<StudentNote>>>
    note(noteId: number): Promise<BridgeResult<StudentNote>>
    noteByRequest(requestId: string): Promise<BridgeResult<StudentNote>>
    createNote(payload: StudentNoteCreate): Promise<BridgeResult<StudentNote>>
    updateNote(payload: StudentNoteUpdate): Promise<BridgeResult<StudentNote>>
    deleteNote(noteId: number): Promise<BridgeResult<null>>
    notePlaybackTarget(noteId: number): Promise<BridgeResult<NotePlaybackTarget>>
    createLearningSession(payload: {
      courseId: number
      videoId: number
    }): Promise<BridgeResult<ProgressSession>>
    submitProgressEvent(
      payload: ProgressEventPayload
    ): Promise<BridgeResult<ProgressEventReceipt>>
    progressEvent(
      sessionId: number,
      sequence: number
    ): Promise<BridgeResult<ProgressEventReceipt>>
    courseProgress(courseId: number): Promise<BridgeResult<CourseProgressView>>
    quiz(quizId: number): Promise<BridgeResult<StudentQuizView>>
    submitQuiz(
      quizId: number,
      payload: QuizSubmissionCreate
    ): Promise<BridgeResult<QuizSubmissionResult>>
    submissions(
      params?: QuizSubmissionQuery
    ): Promise<BridgeResult<PageResult<QuizSubmissionSummary>>>
    submission(submissionId: number): Promise<BridgeResult<QuizSubmissionResult>>
    submissionByRequest(requestId: string): Promise<BridgeResult<QuizSubmissionResult>>
    statistics(): Promise<BridgeResult<StudentOverview>>
  }
  system: {
    openExternal(url: string): Promise<BridgeResult<boolean>>
  }
}

declare global {
  interface Window {
    oceanApi?: OceanApi
  }
}

function unavailable<T>(): BridgeResult<T> {
  return {
    ok: false,
    error: {
      status: 0,
      code: 'BRIDGE_UNAVAILABLE',
      message: '桌面桥接不可用，请重新启动客户端'
    }
  }
}

export async function appInfo(): Promise<BridgeResult<AppInfo>> {
  if (!window.oceanApi) {
    return unavailable()
  }
  return window.oceanApi.app.getInfo()
}

export async function login(payload: { username: string; password: string }) {
  if (!window.oceanApi) {
    return unavailable<UserProfile>()
  }
  return window.oceanApi.auth.login(payload)
}

export async function register(payload: {
  username: string
  email: string
  password: string
}) {
  if (!window.oceanApi) {
    return unavailable<UserProfile>()
  }
  return window.oceanApi.auth.register(payload)
}

export async function me() {
  if (!window.oceanApi) {
    return unavailable<UserProfile>()
  }
  return window.oceanApi.auth.me()
}

export async function restore() {
  if (!window.oceanApi) {
    return unavailable<UserProfile | null>()
  }
  return window.oceanApi.auth.restore()
}

export async function logout() {
  if (!window.oceanApi) {
    return { ok: true, data: null } as BridgeResult<null>
  }
  return window.oceanApi.auth.logout()
}

export async function playerConfig() {
  if (!window.oceanApi) {
    return unavailable<PlayerConfig>()
  }
  return window.oceanApi.player.getConfig()
}

export async function studentCategories() {
  if (!window.oceanApi) {
    return unavailable<StudentCategory[]>()
  }
  return window.oceanApi.student.categories()
}

export async function studentCourses(params: StudentCourseQuery = {}) {
  if (!window.oceanApi) {
    return unavailable<PageResult<StudentCourseSummary>>()
  }
  return window.oceanApi.student.courses(params)
}

export async function studentCourse(courseId: number) {
  if (!window.oceanApi) {
    return unavailable<StudentCourseDetail>()
  }
  return window.oceanApi.student.course(courseId)
}

export async function enrollCourse(courseId: number) {
  if (!window.oceanApi) {
    return unavailable<StudentEnrollmentResult>()
  }
  return window.oceanApi.student.enroll(courseId)
}

export async function myCourses(params: { page?: number; size?: number } = {}) {
  if (!window.oceanApi) {
    return unavailable<PageResult<StudentMyCourse>>()
  }
  return window.oceanApi.student.enrollments(params)
}

export async function studentVideo(videoId: number) {
  if (!window.oceanApi) {
    return unavailable<StudentVideoAccess>()
  }
  return window.oceanApi.student.video(videoId)
}

export async function studentAttachments(courseId: number) {
  if (!window.oceanApi) {
    return unavailable<StudentAttachmentAccess[]>()
  }
  return window.oceanApi.student.attachments(courseId)
}

export async function openExternal(url: string) {
  if (!window.oceanApi) {
    return unavailable<boolean>()
  }
  return window.oceanApi.system.openExternal(url)
}

export async function studentNotes(params: StudentNoteQuery) {
  if (!window.oceanApi) {
    return unavailable<PageResult<StudentNote>>()
  }
  return window.oceanApi.student.notes(params)
}

export async function studentNote(noteId: number) {
  if (!window.oceanApi) {
    return unavailable<StudentNote>()
  }
  return window.oceanApi.student.note(noteId)
}

export async function studentNoteByRequest(requestId: string) {
  if (!window.oceanApi) {
    return unavailable<StudentNote>()
  }
  return window.oceanApi.student.noteByRequest(requestId)
}

export async function studentCreateNote(payload: StudentNoteCreate) {
  if (!window.oceanApi) {
    return unavailable<StudentNote>()
  }
  return window.oceanApi.student.createNote(payload)
}

export async function studentUpdateNote(payload: StudentNoteUpdate) {
  if (!window.oceanApi) {
    return unavailable<StudentNote>()
  }
  return window.oceanApi.student.updateNote(payload)
}

export async function studentDeleteNote(noteId: number) {
  if (!window.oceanApi) {
    return unavailable<null>()
  }
  return window.oceanApi.student.deleteNote(noteId)
}

export async function studentNotePlaybackTarget(noteId: number) {
  if (!window.oceanApi) {
    return unavailable<NotePlaybackTarget>()
  }
  return window.oceanApi.student.notePlaybackTarget(noteId)
}

export async function studentCreateLearningSession(payload: {
  courseId: number
  videoId: number
}) {
  if (!window.oceanApi) {
    return unavailable<ProgressSession>()
  }
  return window.oceanApi.student.createLearningSession(payload)
}

export async function studentSubmitProgressEvent(payload: ProgressEventPayload) {
  if (!window.oceanApi) {
    return unavailable<ProgressEventReceipt>()
  }
  return window.oceanApi.student.submitProgressEvent(payload)
}

export async function studentProgressEvent(sessionId: number, sequence: number) {
  if (!window.oceanApi) {
    return unavailable<ProgressEventReceipt>()
  }
  return window.oceanApi.student.progressEvent(sessionId, sequence)
}

export async function studentCourseProgress(courseId: number) {
  if (!window.oceanApi) {
    return unavailable<CourseProgressView>()
  }
  return window.oceanApi.student.courseProgress(courseId)
}

export async function studentQuiz(quizId: number) {
  if (!window.oceanApi) {
    return unavailable<StudentQuizView>()
  }
  return window.oceanApi.student.quiz(quizId)
}

export async function studentSubmitQuiz(quizId: number, payload: QuizSubmissionCreate) {
  if (!window.oceanApi) {
    return unavailable<QuizSubmissionResult>()
  }
  return window.oceanApi.student.submitQuiz(quizId, payload)
}

export async function studentSubmissions(params: QuizSubmissionQuery = {}) {
  if (!window.oceanApi) {
    return unavailable<PageResult<QuizSubmissionSummary>>()
  }
  return window.oceanApi.student.submissions(params)
}

export async function studentSubmission(submissionId: number) {
  if (!window.oceanApi) {
    return unavailable<QuizSubmissionResult>()
  }
  return window.oceanApi.student.submission(submissionId)
}

export async function studentSubmissionByRequest(requestId: string) {
  if (!window.oceanApi) {
    return unavailable<QuizSubmissionResult>()
  }
  return window.oceanApi.student.submissionByRequest(requestId)
}

export async function studentStatistics() {
  if (!window.oceanApi) {
    return unavailable<StudentOverview>()
  }
  return window.oceanApi.student.statistics()
}
