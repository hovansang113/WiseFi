import assert from 'node:assert/strict'
import test from 'node:test'
import { writingDraftMockAdapter } from './writing-draft-mock.js'

function installMemorySessionStorage() {
  const store = new Map()
  globalThis.window = {
    sessionStorage: {
      getItem: (key) => (store.has(key) ? store.get(key) : null),
      setItem: (key, value) => store.set(key, String(value)),
      removeItem: (key) => store.delete(key),
    },
  }
}

test('writingDraftMockAdapter supports exam questions, pause/resume timer, save, restore, version conflict, and finalized guard', async () => {
  installMemorySessionStorage()

  const initial = await writingDraftMockAdapter.getDraft(501)
  assert.equal(initial.content, '')
  assert.equal(initial.version, 0)
  assert.equal(initial.remainingSeconds, 1800)
  assert.equal(initial.assignment.minWords, null)
  assert.equal(initial.assignment.maxWords, null)
  assert.equal(initial.assignment.questions.length, 2)
  assert.equal(initial.assignment.questions[0].type, 'MULTIPLE_CHOICE')
  assert.equal(initial.assignment.questions[1].type, 'ESSAY')

  const started = await writingDraftMockAdapter.startAttempt(501)
  assert.equal(started.attemptStatus, 'in_progress')
  assert.equal(started.remainingSeconds, 1800)

  const saved = await writingDraftMockAdapter.saveDraft(501, {
    content: 'My weekend football essay draft.',
    expectedVersion: 0,
    answers: { q1: 'B', q2: 'My weekend football essay draft.' },
    remainingSeconds: 1500,
  })
  assert.equal(saved.version, 1)
  assert.equal(saved.wordCount, 5)
  assert.equal(saved.remainingSeconds, 1500)
  assert.equal(saved.answers.q1, 'B')
  assert.ok(saved.savedAt)

  await writingDraftMockAdapter.pauseAttempt(501, { remainingSeconds: 1450 })
  const resumed = await writingDraftMockAdapter.startAttempt(501)
  assert.equal(resumed.remainingSeconds, 1450)
  assert.equal(resumed.answers.q1, 'B')

  await assert.rejects(
    () =>
      writingDraftMockAdapter.saveDraft(501, {
        content: 'Stale write',
        expectedVersion: 0,
      }),
    (err) => err.status === 409 && err.errorCode === 'VERSION_CONFLICT',
  )

  await assert.rejects(
    () =>
      writingDraftMockAdapter.saveDraft(502, {
        content: 'Cannot edit finalized assignment',
        expectedVersion: 0,
      }),
    (err) => err.status === 409 && err.errorCode === 'SUBMISSION_FINALIZED',
  )
})
