import assert from 'node:assert/strict'
import test from 'node:test'
import { recordFocusTransition, recordFullscreenTransition, recordTabVisibilityTransition } from './proctoring-tab-events.js'

test('sends tab hidden and visible transitions through adapter in live mode', () => {
  const received = []
  const adapter = {
    recordHidden: (details) => { received.push(['hidden', details]); return Promise.resolve(true) },
    recordVisible: (details) => { received.push(['visible', details]); return Promise.resolve(true) },
  }

  recordTabVisibilityTransition({ adapter, assignmentId: 45, attemptId: 91, hidden: true })
  recordTabVisibilityTransition({ adapter, assignmentId: 45, attemptId: 91, hidden: false })

  assert.deepEqual(received.map(([type]) => type), ['hidden', 'visible'])
  assert.equal(received[0][1].assignmentId, 45)
  assert.equal(received[0][1].attemptId, 91)
  assert.equal(typeof received[1][1].durationMs, 'number')
})

test('records durations for focus loss and fullscreen exit intervals', () => {
  const received = []
  const adapter = {
    recordFocusLost: (details) => { received.push(['focus_lost', details]) },
    recordFocusReturned: (details) => { received.push(['focus_returned', details]) },
    recordFullscreenExited: (details) => { received.push(['fullscreen_exited', details]) },
    recordFullscreenEntered: (details) => { received.push(['fullscreen_entered', details]) },
  }
  recordFocusTransition({ adapter, assignmentId: 46, attemptId: 92, lost: true, observedAt: '2026-12-28T08:00:00Z' })
  recordFocusTransition({ adapter, assignmentId: 46, attemptId: 92, lost: false, observedAt: '2026-12-28T08:00:02Z' })
  recordFullscreenTransition({ adapter, assignmentId: 46, attemptId: 92, exited: true, observedAt: '2026-12-28T08:01:00Z' })
  recordFullscreenTransition({ adapter, assignmentId: 46, attemptId: 92, exited: false, observedAt: '2026-12-28T08:01:04Z' })

  assert.equal(received[1][1].durationMs, 2_000)
  assert.equal(received[3][1].durationMs, 4_000)
})

test('does not record visibility transitions without an active assignment attempt', () => {
  let calls = 0
  const adapter = {
    recordHidden: () => { calls += 1 },
    recordVisible: () => { calls += 1 },
  }
  assert.equal(recordTabVisibilityTransition({ adapter, assignmentId: 45, attemptId: null, hidden: true }), false)
  assert.equal(calls, 0)
})
