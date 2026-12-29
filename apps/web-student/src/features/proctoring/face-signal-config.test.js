import test from 'node:test'
import assert from 'node:assert/strict'
import { FACE_SIGNAL_CONFIG } from './face-signal-config.js'

test('head turn and gaze away use a four second default threshold', () => {
  assert.equal(FACE_SIGNAL_CONFIG.headTurnThresholdMs, 4_000)
  assert.equal(FACE_SIGNAL_CONFIG.gazeAwayThresholdMs, 4_000)
})
