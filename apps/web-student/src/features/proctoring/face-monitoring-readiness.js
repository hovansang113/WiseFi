const readinessByAttempt = new Map()
const listeners = new Set()

function keyFor(assignmentId, attemptId) {
  return `${assignmentId ?? ''}:${attemptId ?? ''}`
}

export function getFaceMonitoringReadiness(assignmentId, attemptId) {
  return readinessByAttempt.get(keyFor(assignmentId, attemptId)) || {
    ready: false,
    detectorReady: false,
    facePresent: false,
    eyesOpen: false,
    status: 'idle',
    message: '',
  }
}

export function setFaceMonitoringReadiness(assignmentId, attemptId, detectorReady, message = '', status = 'idle') {
  const key = keyFor(assignmentId, attemptId)
  const facePresent = status !== 'face_not_detected'
  const eyesOpen = status !== 'eyes_closed' && status !== 'eyes_not_detected'
  const value = {
    ready: detectorReady && facePresent,
    detectorReady,
    facePresent,
    eyesOpen,
    status,
    message: facePresent
      ? eyesOpen
        ? message
        : status === 'eyes_closed'
          ? 'Hệ thống không nhận diện thấy mắt mở đủ lâu. Hãy mở mắt và nhìn vào camera để tiếp tục.'
          : 'Không nhận diện rõ hai mắt. Hãy bỏ vật che và nhìn thẳng vào camera để tiếp tục.'
      : 'Không nhận diện thấy khuôn mặt. Hãy đưa mặt vào khung hình để tiếp tục bài thi.',
  }
  readinessByAttempt.set(key, value)
  for (const listener of listeners) listener(assignmentId, attemptId, value)
}

export function subscribeFaceMonitoringReadiness(listener) {
  listeners.add(listener)
  return () => listeners.delete(listener)
}
