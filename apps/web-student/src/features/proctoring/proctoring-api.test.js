import test from 'node:test'
import assert from 'node:assert/strict'
import { proctoringApi } from './proctoring-api.js'

function installBrowser(fetchImpl) {
  const previousWindow = globalThis.window
  const previousFetch = globalThis.fetch
  const previousCustomEvent = globalThis.CustomEvent
  globalThis.window = {
    sessionStorage: { getItem: () => 'test-token' },
    dispatchEvent: () => {},
    setTimeout,
  }
  globalThis.fetch = fetchImpl
  globalThis.CustomEvent = class {
    constructor(type, options) {
      this.type = type
      this.detail = options.detail
    }
  }
  return () => {
    globalThis.window = previousWindow
    globalThis.fetch = previousFetch
    globalThis.CustomEvent = previousCustomEvent
  }
}

const savedResponse = { ok: true, json: async () => ({ id: 42 }) }

test('submission waits for an in-flight monitoring event', async () => {
  let completeRequest
  const restore = installBrowser(() => new Promise((resolve) => { completeRequest = resolve }))
  try {
    const delivery = proctoringApi.recordEvent({ attemptId: 91001, eventType: 'camera_started' })
    let flushFinished = false
    const flush = proctoringApi.flushBeforeSubmission(91001).then((result) => {
      flushFinished = true
      return result
    })
    await Promise.resolve()
    assert.equal(flushFinished, false)
    completeRequest(savedResponse)
    await delivery
    assert.equal(await flush, true)
  } finally {
    restore()
  }
})

test('submission retries a failed event with the same idempotency key', async () => {
  const eventIds = []
  const restore = installBrowser((_path, options) => {
    eventIds.push(JSON.parse(options.body).clientEventId)
    return eventIds.length <= 3
      ? Promise.reject(new Error('offline'))
      : Promise.resolve(savedResponse)
  })
  try {
    await assert.rejects(proctoringApi.recordEvent({ attemptId: 91002, eventType: 'fullscreen_exited' }))
    assert.equal(await proctoringApi.flushBeforeSubmission(91002), true)
    assert.equal(eventIds.length, 4)
    assert.equal(new Set(eventIds).size, 1)
  } finally {
    restore()
  }
})

test('submission waits for an evidence upload workflow', async () => {
  let finishUpload
  const workflow = new Promise((resolve) => { finishUpload = resolve })
  proctoringApi.trackEvidenceWorkflow(91003, workflow)
  let flushFinished = false
  const flush = proctoringApi.flushBeforeSubmission(91003).then((result) => {
    flushFinished = true
    return result
  })
  await Promise.resolve()
  assert.equal(flushFinished, false)
  finishUpload()
  assert.equal(await flush, true)
})
