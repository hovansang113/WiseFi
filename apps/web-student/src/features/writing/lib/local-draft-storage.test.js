import assert from 'node:assert/strict'
import test from 'node:test'
import {
  clearLocalDraft,
  markLocalDraftSynced,
  readLocalDraft,
  reconcileDraft,
  writeLocalDraft,
} from './local-draft-storage.js'

function installMemoryLocalStorage() {
  const store = new Map()
  globalThis.window = {
    localStorage: {
      getItem: (key) => (store.has(key) ? store.get(key) : null),
      setItem: (key, value) => store.set(key, String(value)),
      removeItem: (key) => store.delete(key),
    },
  }
  return store
}

test('local draft storage scopes by student and assignment and never stores credentials', () => {
  const store = installMemoryLocalStorage()
  writeLocalDraft(7, 501, { content: 'Draft for 7', baseVersion: 1, synced: false })
  writeLocalDraft(8, 501, { content: 'Draft for 8', baseVersion: 1, synced: false })

  assert.equal(readLocalDraft(7, 501).content, 'Draft for 7')
  assert.equal(readLocalDraft(8, 501).content, 'Draft for 8')

  const raw = store.get('wisefi.writing.draft.7.501')
  assert.equal(raw.includes('token'), false)

  markLocalDraftSynced(7, 501, { content: 'Draft for 7', version: 2 })
  assert.equal(readLocalDraft(7, 501).synced, true)
  assert.equal(readLocalDraft(7, 501).baseVersion, 2)

  clearLocalDraft(7, 501)
  assert.equal(readLocalDraft(7, 501), null)
})

test('reconcileDraft restores newer unsynced local draft but never overwrites newer server version', () => {
  const restored = reconcileDraft({
    serverDraft: { content: 'Saved v1', version: 1, savedAt: '2026-12-23T03:00:00Z' },
    localDraft: { content: 'Unsaved typing after v1', baseVersion: 1, synced: false },
  })
  assert.equal(restored.content, 'Unsaved typing after v1')
  assert.equal(restored.restoredFromLocal, true)
  assert.equal(restored.hasUnsavedChanges, true)

  const serverWins = reconcileDraft({
    serverDraft: { content: 'Newer server v3', version: 3, savedAt: '2026-12-23T03:05:00Z' },
    localDraft: { content: 'Stale local v1', baseVersion: 1, synced: false },
  })
  assert.equal(serverWins.content, 'Newer server v3')
  assert.equal(serverWins.restoredFromLocal, false)
  assert.equal(serverWins.hasUnsavedChanges, false)
})
