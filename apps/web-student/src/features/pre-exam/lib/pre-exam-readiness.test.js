import assert from 'node:assert/strict'
import test from 'node:test'
import {
  computeCountdownState,
  formatWordCountRange,
  normalizePreExamInfo,
  verifyPreExamReadiness,
} from './pre-exam-readiness.js'

test('AC1: normalizePreExamInfo preserves metadata & monitoring flags and strips any question content', () => {
  const normalized = normalizePreExamInfo({
    id: 501,
    classroomId: 101,
    classroomCode: 'ENG-10A',
    classroomName: 'Tiếng Anh 10 - Lớp A',
    title: 'Unit 4 Exam',
    mode: 'exam',
    status: 'not_started',
    durationSeconds: 1800,
    dueAt: '2026-12-26T14:00:00Z',
    wordCountMin: 120,
    wordCountMax: 150,
    monitorTab: true,
    monitorCamera: true,
    monitorFullscreen: true,
    recordingRequired: true,
    questions: [{ prompt: 'MUST NEVER LEAK' }],
    instructions: 'SECRET',
  })

  assert.equal(normalized.mode, 'exam')
  assert.equal(normalized.durationSeconds, 1800)
  assert.equal(normalized.cameraRequired, true)
  assert.equal(normalized.monitorTab, true)
  assert.equal(formatWordCountRange(normalized.wordCountMin, normalized.wordCountMax), '120–150 từ')
  assert.equal('questions' in normalized, false)
  assert.equal('instructions' in normalized, false)
})

test('AC2: Exam requiring camera requests permission, blocks when denied, and releases stream tracks when granted', async () => {
  const examInfo = normalizePreExamInfo({
    assignmentId: 501,
    mode: 'exam',
    cameraRequired: true,
    monitorTab: true,
  })

  const deniedMedia = {
    async getUserMedia() {
      const err = new Error('Permission denied')
      err.name = 'NotAllowedError'
      throw err
    },
  }
  const deniedResult = await verifyPreExamReadiness({ info: examInfo, mediaDevices: deniedMedia })
  assert.equal(deniedResult.allowed, false)
  assert.equal(deniedResult.reason, 'CAMERA_DENIED')
  assert.match(deniedResult.message, /từ chối quyền truy cập camera/i)

  let trackStopped = false
  const grantedMedia = {
    async getUserMedia(constraints) {
      assert.deepEqual(constraints, { video: true, audio: false })
      return {
        getVideoTracks: () => [{ id: 'v1' }],
        getTracks: () => [{ stop: () => { trackStopped = true } }],
      }
    },
  }
  const grantedResult = await verifyPreExamReadiness({ info: examInfo, mediaDevices: grantedMedia })
  assert.equal(grantedResult.allowed, true)
  assert.equal(grantedResult.cameraChecked, true)
  assert.equal(trackStopped, true)
})

test('AC2b: Exam follows teacher camera/fullscreen settings', async () => {
  const examInfo = normalizePreExamInfo({
    assignmentId: 509,
    mode: 'exam',
    monitorCamera: false,
    monitorFullscreen: false,
  })
  assert.equal(examInfo.cameraRequired, false)
  assert.equal(examInfo.monitorFullscreen, false)

  let trackStopped = false
  const stream = {
    getVideoTracks: () => [{ readyState: 'live' }],
    getTracks: () => [{ stop: () => { trackStopped = true } }],
  }
  const result = await verifyPreExamReadiness({
    info: examInfo,
    retainCameraStream: true,
    mediaDevices: { async getUserMedia() { return stream } },
  })
  assert.equal(result.allowed, true)
  assert.equal(result.cameraChecked, false)
  assert.equal(result.stream, undefined)
  assert.equal(trackStopped, false)
})

test('AC3: Exam before scheduled open time computes countdown and blocks access without calling camera', async () => {
  const nowMs = Date.parse('2026-12-24T08:00:00Z')
  const scheduledInfo = normalizePreExamInfo({
    assignmentId: 505,
    mode: 'exam',
    scheduledStartAt: '2026-12-24T09:30:15Z',
    cameraRequired: true,
  })

  const countdown = computeCountdownState(scheduledInfo.scheduledStartAt, nowMs)
  assert.equal(countdown.locked, true)
  assert.equal(countdown.formattedClock, '01:30:15')

  let cameraCalled = false
  const result = await verifyPreExamReadiness({
    info: scheduledInfo,
    nowMs,
    mediaDevices: {
      async getUserMedia() {
        cameraCalled = true
        throw new Error('Should not be called before open time')
      },
    },
  })
  assert.equal(result.allowed, false)
  assert.equal(result.reason, 'NOT_OPEN_YET')
  assert.equal(cameraCalled, false)
})

test('AC4: Practice mode skips camera permission check and allows immediate entry', async () => {
  const practiceInfo = normalizePreExamInfo({
    assignmentId: 502,
    mode: 'practice',
    recordingRequired: true,
    monitorTab: true,
  })

  assert.equal(practiceInfo.cameraRequired, false)
  assert.equal(practiceInfo.monitorTab, false)

  let cameraCalled = false
  const result = await verifyPreExamReadiness({
    info: practiceInfo,
    mediaDevices: {
      async getUserMedia() {
        cameraCalled = true
        throw new Error('Practice must not request camera')
      },
    },
  })
  assert.equal(result.allowed, true)
  assert.equal(result.reason, 'PRACTICE_READY')
  assert.equal(cameraCalled, false)
})
