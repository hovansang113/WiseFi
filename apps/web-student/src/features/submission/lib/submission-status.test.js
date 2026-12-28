import assert from 'node:assert/strict'
import test from 'node:test'
import {
  SUBMISSION_HEADLINES,
  WAITING_FOR_TEACHER_MESSAGE,
  buildSubmissionViewModel,
} from './submission-status.js'

test('AC1 & AC2: manual submission displays Successfully Submitted, Waiting for teacher to review results, and hides AI draft scores', () => {
  const vm = buildSubmissionViewModel({
    assignmentId: 504,
    title: 'Mock Test Week 3',
    mode: 'exam',
    submissionState: 'submitted',
    teacherApproved: false,
    autoSubmitted: false,
    submittedAt: '2026-12-24T04:15:00Z',
    publishedScore: 7.9,
    draftScore: 7.9,
    aiScore: 7.9,
    correctCount: 14,
    publishedItemResults: { q1: { draft: 'LEAK' } },
    correctAnswers: { q1: 'A' },
  })

  assert.equal(vm.submissionState, 'submitted')
  assert.equal(vm.headlineStatus, SUBMISSION_HEADLINES.SUBMITTED)
  assert.equal(vm.reviewStatusMessage, WAITING_FOR_TEACHER_MESSAGE)
  assert.equal(vm.submittedAt, '2026-12-24T04:15:00Z')
  assert.equal(vm.publishedScore, null)
  assert.equal(vm.correctCount, null)
  assert.equal(vm.publishedItemResults, null)
  assert.equal(vm.correctAnswers, undefined)
  assert.equal(JSON.stringify(vm).includes('7.9'), false)
  assert.equal(JSON.stringify(vm).includes('LEAK'), false)
})

test("AC3: timed-out auto-submission displays Time's up — Assignment auto-submitted with cutoff timestamp", () => {
  const vm = buildSubmissionViewModel(
    {
      assignmentId: 506,
      title: 'Timed Unit 5 Exam',
      mode: 'exam',
      submissionState: 'auto_submitted',
      autoSubmitted: true,
      teacherApproved: false,
      submittedAt: '2026-12-24T05:00:01Z',
      cutoffAt: '2026-12-24T05:00:00Z',
    },
    null,
  )

  assert.equal(vm.submissionState, 'auto_submitted')
  assert.equal(vm.autoSubmitted, true)
  assert.equal(vm.headlineStatus, "Time's up — Assignment auto-submitted")
  assert.equal(vm.cutoffAt, '2026-12-24T05:00:00Z')
  assert.equal(vm.reviewStatusMessage, WAITING_FOR_TEACHER_MESSAGE)
  assert.equal(vm.publishedScore, null)
})

test('AC4: teacher approval transitions state to Results Available and exposes published details', () => {
  const vm = buildSubmissionViewModel({
    assignmentId: 502,
    title: 'Dream Volunteer Project',
    mode: 'practice',
    submissionState: 'results_available',
    teacherApproved: true,
    submittedAt: '2026-12-23T09:00:00Z',
    gradedAt: '2026-12-24T02:00:00Z',
    publishedScore: 8.5,
    correctCount: 8,
    incorrectCount: 2,
    blankCount: 0,
    publishedItemResults: { q1: { feedback: 'Great job' } },
  })

  assert.equal(vm.submissionState, 'results_available')
  assert.equal(vm.headlineStatus, SUBMISSION_HEADLINES.RESULTS_AVAILABLE)
  assert.equal(vm.teacherApproved, true)
  assert.equal(vm.publishedScore, 8.5)
  assert.equal(vm.correctCount, 8)
  assert.deepEqual(vm.publishedItemResults, { q1: { feedback: 'Great job' } })
})

test('automatic scoring appears immediately and keeps the auto-submit timestamp', () => {
  const automaticResult = {
    score: 5,
    correctCount: 1,
    incorrectCount: 1,
    blankCount: 2,
    gradedAt: '2026-12-24T05:00:01Z',
    analysisStatus: 'queued',
  }
  const vm = buildSubmissionViewModel({
    assignmentId: 506,
    submissionState: 'results_available',
    teacherApproved: false,
    autoSubmitted: true,
    cutoffAt: '2026-12-24T05:00:00Z',
    automaticResult,
    correctAnswers: { q1: 'A' },
  })

  assert.equal(vm.submissionState, 'results_available')
  assert.equal(vm.teacherApproved, false)
  assert.equal(vm.autoSubmitted, true)
  assert.equal(vm.cutoffAt, '2026-12-24T05:00:00Z')
  assert.equal(vm.gradedAt, automaticResult.gradedAt)
  assert.deepEqual(vm.automaticResult, automaticResult)
  assert.deepEqual(vm.correctAnswers, { q1: 'A' })
})
