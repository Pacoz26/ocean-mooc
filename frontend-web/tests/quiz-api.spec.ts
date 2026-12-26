import { afterEach, describe, expect, it, vi } from 'vitest'
import {
  getTeacherQuiz,
  getTeacherSubmission,
  listTeacherSubmissions,
  saveTeacherQuiz,
  type TeacherQuizView
} from '../src/api/quiz'
import {
  addQuestionOption,
  buildQuizForm,
  createQuestionDraft,
  fromLocalInput,
  nextOptionId,
  switchQuestionType,
  toLocalInput,
  validateQuizForm,
  type QuizFormState
} from '../src/utils/quiz'
import { okResponse } from './test-helpers'

describe('web quiz API client', () => {
  afterEach(() => {
    vi.unstubAllGlobals()
  })

  it('builds teacher quiz, submissions and detail requests', async () => {
    const fetchMock = vi.fn().mockResolvedValue(okResponse(null))
    vi.stubGlobal('fetch', fetchMock)

    await getTeacherQuiz('teacher-token', 101, 201)
    await saveTeacherQuiz('teacher-token', 101, 201, {
      openAt: '2026-12-24T10:00:00.000Z',
      closeAt: null,
      questions: [
        {
          type: 'TRUE_FALSE',
          stem: '海水盐度会影响声速。',
          explanation: null,
          score: 2.5,
          options: [],
          correctOptionIds: [],
          correctBoolean: true
        }
      ]
    })
    await listTeacherSubmissions('teacher-token', 101, {
      chapterId: 201,
      studentId: 11,
      page: 2,
      size: 10
    })
    await listTeacherSubmissions('teacher-token', 101)
    await getTeacherSubmission('teacher-token', 101, 501)

    expect(fetchMock.mock.calls[0][0]).toBe(
      'http://localhost:8080/api/v1/teacher/courses/101/chapters/201/quiz'
    )
    expect(fetchMock.mock.calls[0][1]).toMatchObject({ method: 'GET' })
    expect(fetchMock.mock.calls[1][1]).toMatchObject({ method: 'PUT' })
    expect(JSON.parse(fetchMock.mock.calls[1][1].body as string)).toEqual({
      openAt: '2026-12-24T10:00:00.000Z',
      closeAt: null,
      questions: [
        {
          type: 'TRUE_FALSE',
          stem: '海水盐度会影响声速。',
          explanation: null,
          score: 2.5,
          options: [],
          correctOptionIds: [],
          correctBoolean: true
        }
      ]
    })
    expect(fetchMock.mock.calls[2][0]).toContain(
      '/api/v1/teacher/courses/101/submissions?chapterId=201&studentId=11&page=2&size=10'
    )
    expect(fetchMock.mock.calls[3][0]).toContain(
      '/api/v1/teacher/courses/101/submissions?page=0&size=20'
    )
    expect(fetchMock.mock.calls[4][0]).toBe(
      'http://localhost:8080/api/v1/teacher/courses/101/submissions/501'
    )
    for (const call of fetchMock.mock.calls) {
      expect((call[1].headers as Record<string, string>).Authorization).toBe('Bearer teacher-token')
    }
  })
})

describe('web quiz form utilities', () => {
  const serverQuiz: TeacherQuizView = {
    quizId: 301,
    courseId: 101,
    chapterId: 201,
    openAt: '2026-12-24T10:00:00Z',
    closeAt: '2026-12-24T11:00:00Z',
    questions: [
      {
        questionId: 401,
        type: 'SINGLE',
        stem: '海温升高时声速如何变化？',
        explanation: '温度升高时声速增大。',
        score: 4.5,
        options: [
          { optionId: 'a', text: '减小' },
          { optionId: 'b', text: '增大' }
        ],
        correctOptionIds: ['b'],
        correctBoolean: null
      },
      {
        questionId: 402,
        type: 'TRUE_FALSE',
        stem: '海水盐度会影响声速。',
        explanation: null,
        score: 2.5,
        options: [],
        correctOptionIds: [],
        correctBoolean: true
      }
    ]
  }

  it('round-trips UTC instants through local datetime inputs to the minute', () => {
    const local = toLocalInput('2026-12-24T10:00:00Z')
    expect(local).toMatch(/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}$/)
    expect(Date.parse(fromLocalInput(local) as string)).toBe(Date.parse('2026-12-24T10:00:00Z'))
    expect(toLocalInput(null)).toBe('')
    expect(fromLocalInput('')).toBeNull()
    expect(fromLocalInput('not-a-date')).toBeNull()
  })

  it('allocates deterministic unused option ids and switches question types safely', () => {
    expect(nextOptionId([])).toBe('a')
    expect(nextOptionId(['a', 'c'])).toBe('b')
    expect(nextOptionId('abcdefghijklmnopqrstuvwxyz'.split(''))).toBe('opt-27')

    const single = createQuestionDraft('SINGLE')
    addQuestionOption(single)
    expect(single.options.map((option) => option.optionId)).toEqual(['a', 'b', 'c'])
    single.correctOptionId = 'c'
    switchQuestionType(single, 'TRUE_FALSE')
    expect(single.options).toEqual([])
    expect(single.correctOptionId).toBe('')
    expect(single.correctBoolean).toBe(true)
    switchQuestionType(single, 'SINGLE')
    expect(single.options).toHaveLength(2)
    expect(single.correctBoolean).toBeNull()
    expect(single.correctOptionId).toBe('a')
  })

  it('reports empty questions, blank stems, inverted time, invalid score and missing answers', () => {
    const form: QuizFormState = { openAt: '2026-12-24T12:00', closeAt: '2026-12-24T10:00', questions: [] }
    const empty = validateQuizForm(form)
    expect(empty.payload).toBeNull()
    expect(empty.errors.map((item) => item.path)).toEqual(
      expect.arrayContaining(['time', 'questions'])
    )

    const valid = validateQuizForm(buildQuizForm(serverQuiz))
    expect(valid.errors).toEqual([])
    expect(valid.payload).not.toBeNull()
    expect(valid.payload?.openAt).toBe(new Date('2026-12-24T10:00:00Z').toISOString())
    expect(valid.payload?.questions[0]).toMatchObject({
      type: 'SINGLE',
      stem: '海温升高时声速如何变化？',
      explanation: '温度升高时声速增大。',
      score: 4.5,
      options: [
        { optionId: 'a', text: '减小' },
        { optionId: 'b', text: '增大' }
      ],
      correctOptionIds: ['b']
    })
    expect(valid.payload?.questions[1]).toMatchObject({
      type: 'TRUE_FALSE',
      score: 2.5,
      correctBoolean: true
    })

    const broken = buildQuizForm(serverQuiz)
    broken.questions[0].stem = '   '
    broken.questions[0].score = '4.555'
    broken.questions[0].correctOptionId = 'missing'
    broken.questions[1].correctBoolean = null
    const brokenResult = validateQuizForm(broken)
    expect(brokenResult.payload).toBeNull()
    expect(brokenResult.errors.map((item) => item.message).join('|')).toContain('题干不能为空')
    expect(brokenResult.errors.map((item) => item.message).join('|')).toContain('最多 2 位小数')
    expect(brokenResult.errors.map((item) => item.message).join('|')).toContain('请选择一个正确答案')
    expect(brokenResult.errors.map((item) => item.message).join('|')).toContain('判断题的正确答案')

    const blankOption = buildQuizForm(serverQuiz)
    blankOption.questions[0].options[0].text = ''
    const blankOptionResult = validateQuizForm(blankOption)
    expect(blankOptionResult.payload).toBeNull()
    expect(blankOptionResult.errors.map((item) => item.message).join('|')).toContain('选项 a 文本不能为空')
  })
})
