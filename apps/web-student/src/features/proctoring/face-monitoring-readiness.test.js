import assert from 'node:assert/strict'
import test from 'node:test'
import {
  getFaceMonitoringReadiness,
  setFaceMonitoringReadiness,
  subscribeFaceMonitoringReadiness,
} from './face-monitoring-readiness.js'

test('face detector readiness updates active exam admission listeners', () => {
  const updates = []
  const unsubscribe = subscribeFaceMonitoringReadiness((assignmentId, attemptId, readiness) => {
    updates.push([assignmentId, attemptId, readiness])
  })

  setFaceMonitoringReadiness(801, 991, false, 'Model load failed', 'error')
  assert.deepEqual(getFaceMonitoringReadiness(801, 991), {
    ready: false,
    detectorReady: false,
    facePresent: true,
    eyesOpen: true,
    status: 'error',
    message: 'Model load failed',
  })
  setFaceMonitoringReadiness(801, 991, true, '', 'face_not_detected')
  assert.deepEqual(getFaceMonitoringReadiness(801, 991), {
    ready: false,
    detectorReady: true,
    facePresent: false,
    eyesOpen: true,
    status: 'face_not_detected',
    message: 'Không nhận diện thấy khuôn mặt. Hãy đưa mặt vào khung hình để tiếp tục bài thi.',
  })
  setFaceMonitoringReadiness(801, 991, true, '', 'monitoring')
  assert.deepEqual(updates, [
    [801, 991, {
      ready: false,
      detectorReady: false,
      facePresent: true,
      eyesOpen: true,
      status: 'error',
      message: 'Model load failed',
    }],
    [801, 991, {
      ready: false,
      detectorReady: true,
      facePresent: false,
      eyesOpen: true,
      status: 'face_not_detected',
      message: 'Không nhận diện thấy khuôn mặt. Hãy đưa mặt vào khung hình để tiếp tục bài thi.',
    }],
    [801, 991, { ready: true, detectorReady: true, facePresent: true, eyesOpen: true, status: 'monitoring', message: '' }],
  ])
  unsubscribe()
})

test('sustained closed eyes update eye state without blocking the active attempt', () => {
  setFaceMonitoringReadiness(802, 992, true, '', 'eyes_closed')
  assert.equal(getFaceMonitoringReadiness(802, 992).ready, true)
  assert.equal(getFaceMonitoringReadiness(802, 992).eyesOpen, false)

  setFaceMonitoringReadiness(802, 992, true, '', 'monitoring')
  assert.equal(getFaceMonitoringReadiness(802, 992).ready, true)
  assert.equal(getFaceMonitoringReadiness(802, 992).eyesOpen, true)
})
