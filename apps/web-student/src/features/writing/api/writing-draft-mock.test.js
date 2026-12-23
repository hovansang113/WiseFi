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

test('writingDraftMockAdapter supports save, restore, version conflict, and finalized guard', async () => {
  installMemorySessionStorage()

  const initial = await writingDraftMockAdapter.getDraft(501)
  assert.equal(initial.content, '')
  assert.equal(initial.version, 0)
  assert.equal(initial.assignment.minWords, 20)
  assert.equal(initial.assignment.maxWords, 60)

  const saved = await writingDraftMockAdapter.saveDraft(501, {
    content: 'My weekend football essay draft.',
    expectedVersion: 0,
  })
  assert.equal(saved.version, 1)
  assert.equal(saved.wordCount, 5)
  assert.ok(saved.savedAt)

  const restored = await writingDraftMockAdapter.getDraft(501)
  assert.equal(restored.content, 'My weekend football essay draft.')
  assert.equal(restored.version, 1)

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
