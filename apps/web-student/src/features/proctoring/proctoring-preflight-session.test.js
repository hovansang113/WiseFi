import assert from 'node:assert/strict'
import test from 'node:test'
import {
  claimPreflightCamera,
  clearPreflightSession,
  hasPreflightFaceConsent,
  retainPreflightSession,
  setPreflightFaceConsent,
  subscribePreflightFaceConsent,
} from './proctoring-preflight-session.js'

test('preflight camera can be claimed once and carries face consent into the attempt', () => {
  const stream = {
    getVideoTracks: () => [{ readyState: 'live' }],
    getTracks: () => [{ stop() {} }],
  }
  retainPreflightSession(7101, stream, true)

  assert.equal(hasPreflightFaceConsent(7101), true)
  assert.equal(claimPreflightCamera(7101), stream)
  assert.equal(claimPreflightCamera(7101), null)
  assert.equal(hasPreflightFaceConsent(7101), true)
  clearPreflightSession(7101)
  assert.equal(hasPreflightFaceConsent(7101), false)
})

test('clearing an unclaimed preflight stops its camera tracks', () => {
  let stopped = false
  const stream = {
    getVideoTracks: () => [{ readyState: 'live' }],
    getTracks: () => [{ stop() { stopped = true } }],
  }
  retainPreflightSession(7102, stream, false)
  clearPreflightSession(7102)

  assert.equal(stopped, true)
  assert.equal(claimPreflightCamera(7102), null)
})

test('a resumed exam can record face consent before monitoring is restarted', () => {
  const changes = []
  const unsubscribe = subscribePreflightFaceConsent((assignmentId, consented) => {
    changes.push([assignmentId, consented])
  })
  setPreflightFaceConsent(7103, true)
  assert.equal(hasPreflightFaceConsent(7103), true)
  assert.deepEqual(changes, [[7103, true]])
  unsubscribe()
  clearPreflightSession(7103)
})
