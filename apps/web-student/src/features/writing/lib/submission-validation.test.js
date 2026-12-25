import assert from 'node:assert/strict'
import test from 'node:test'
import { validateExamSubmission } from './submission-validation.js'

const sampleQuestions = [
  {
    id: 'q1',
    type: 'MULTIPLE_CHOICE',
    prompt: 'Choose A or B',
    options: { A: 'Option A', B: 'Option B' },
  },
  {
    id: 'q2',
    type: 'ESSAY',
    prompt: 'Write 5-10 words about your weekend.',
    options: {},
    minWords: 5,
    maxWords: 10,
  },
]

test('blocks submission when a Multiple Choice question is unanswered', () => {
  const result = validateExamSubmission({
    questions: sampleQuestions,
    answers: { q2: 'I played football with my friends.' },
  })
  assert.equal(result.valid, false)
  assert.equal(result.incompleteCount, 1)
  assert.deepEqual(result.questionNumbers, [1])
  assert.equal(result.issues[0].reason, 'unanswered')
})

test('blocks submission when an Essay question is empty', () => {
  const result = validateExamSubmission({
    questions: sampleQuestions,
    answers: { q1: 'A', q2: '   ' },
  })
  assert.equal(result.valid, false)
  assert.equal(result.incompleteCount, 1)
  assert.deepEqual(result.questionNumbers, [2])
  assert.equal(result.issues[0].reason, 'empty')
})

test('blocks submission when an Essay answer violates minWords or maxWords', () => {
  const tooShort = validateExamSubmission({
    questions: sampleQuestions,
    answers: { q1: 'B', q2: 'Too short' },
  })
  assert.equal(tooShort.valid, false)
  assert.deepEqual(tooShort.questionNumbers, [2])
  assert.equal(tooShort.issues[0].reason, 'below_min')

  const tooLong = validateExamSubmission({
    questions: sampleQuestions,
    answers: {
      q1: 'B',
      q2: 'one two three four five six seven eight nine ten eleven',
    },
  })
  assert.equal(tooLong.valid, false)
  assert.deepEqual(tooLong.questionNumbers, [2])
  assert.equal(tooLong.issues[0].reason, 'above_max')
})

test('passes validation when all Multiple Choice and Essay questions satisfy rules', () => {
  const result = validateExamSubmission({
    questions: sampleQuestions,
    answers: { q1: 'A', q2: 'I enjoy reading books every weekend.' },
  })
  assert.equal(result.valid, true)
  assert.equal(result.incompleteCount, 0)
  assert.deepEqual(result.questionNumbers, [])
})

test('max-only 50-word essay allows 1-50 words and blocks 0 or >50 words', () => {
  const maxOnlyQuestions = [
    {
      id: 'q41',
      type: 'ESSAY',
      prompt: 'Write about 50 words.',
      options: {},
      minWords: null,
      maxWords: 50,
    },
  ]

  const empty = validateExamSubmission({ questions: maxOnlyQuestions, answers: { q41: '' } })
  assert.equal(empty.valid, false)
  assert.equal(empty.issues[0].reason, 'empty')

  const twentyWords = Array.from({ length: 20 }, (_, i) => `w${i + 1}`).join(' ')
  assert.equal(validateExamSubmission({ questions: maxOnlyQuestions, answers: { q41: twentyWords } }).valid, true)

  const thirtyNineWords = Array.from({ length: 39 }, (_, i) => `w${i + 1}`).join(' ')
  assert.equal(validateExamSubmission({ questions: maxOnlyQuestions, answers: { q41: thirtyNineWords } }).valid, true)

  const fiftyWords = Array.from({ length: 50 }, (_, i) => `w${i + 1}`).join(' ')
  assert.equal(validateExamSubmission({ questions: maxOnlyQuestions, answers: { q41: fiftyWords } }).valid, true)

  const fiftyOneWords = Array.from({ length: 51 }, (_, i) => `w${i + 1}`).join(' ')
  const over = validateExamSubmission({ questions: maxOnlyQuestions, answers: { q41: fiftyOneWords } })
  assert.equal(over.valid, false)
  assert.equal(over.issues[0].reason, 'above_max')
  assert.match(over.issues[0].message, /51 \/ 50 words - Maximum 50 words allowed\./)
})
