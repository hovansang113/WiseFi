const STORAGE_KEY = 'wisefi.proctoring.face-events'
const MAX_STORED_EVENTS = 200
let memoryEvents = []

function isMockEnabled() {
  return import.meta.env.DEV && import.meta.env.VITE_USE_PROCTORING_MOCK !== 'false'
}

function keyFor(assignmentId, attemptId) {
  return `${assignmentId}:${attemptId}`
}

function readEvents() {
  if (typeof window === 'undefined') return memoryEvents
  try {
    const value = window.sessionStorage.getItem(STORAGE_KEY)
    const parsed = value ? JSON.parse(value) : memoryEvents
    return Array.isArray(parsed) ? parsed : memoryEvents
  } catch {
    return memoryEvents
  }
}

function writeEvents(events) {
  memoryEvents = events.slice(-MAX_STORED_EVENTS)
  try {
    window.sessionStorage.setItem(STORAGE_KEY, JSON.stringify(memoryEvents))
  } catch {
    // Keep a memory-only event when session storage is blocked.
  }
}

function latestTransition(events, key) {
  return [...events].reverse().find((event) => keyFor(event.assignmentId, event.attemptId) === key)
}

function createEventId() {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
    return crypto.randomUUID()
  }
  return `face-${Date.now()}-${Math.random().toString(16).slice(2)}`
}

function recordTransition({ assignmentId, attemptId, eventType }) {
  if (!isMockEnabled() || !assignmentId || attemptId == null) return false

  const events = readEvents()
  const transition = latestTransition(events, keyFor(assignmentId, attemptId))
  if (transition?.eventType === eventType) return false

  if (eventType === 'face_detected' && transition?.eventType !== 'face_not_detected') return false
  if (eventType === 'face_count_normal' && transition?.eventType !== 'multiple_faces') return false

  events.push({
    clientEventId: createEventId(),
    assignmentId,
    attemptId,
    eventType,
    observedAt: new Date().toISOString(),
    source: 'face_landmarker',
    recordedLocally: true,
  })
  writeEvents(events)
  return true
}

export const proctoringFaceAdapter = {
  get enabled() {
    return isMockEnabled()
  },

  getSnapshot(assignmentId, attemptId) {
    if (!isMockEnabled() || !assignmentId || attemptId == null) {
      return {
        enabled: false,
        faceNotDetectedCount: 0,
        multipleFacesCount: 0,
        isFaceNotDetected: false,
        isMultipleFaces: false,
      }
    }

    const key = keyFor(assignmentId, attemptId)
    const events = readEvents().filter(
      (event) => keyFor(event.assignmentId, event.attemptId) === key,
    )
    const latest = events.at(-1)?.eventType
    return {
      enabled: true,
      faceNotDetectedCount: events.filter((event) => event.eventType === 'face_not_detected').length,
      multipleFacesCount: events.filter((event) => event.eventType === 'multiple_faces').length,
      isFaceNotDetected: latest === 'face_not_detected',
      isMultipleFaces: latest === 'multiple_faces',
    }
  },

  recordFaceNotDetected(details) {
    return recordTransition({ ...details, eventType: 'face_not_detected' })
  },

  recordFaceDetected(details) {
    return recordTransition({ ...details, eventType: 'face_detected' })
  },

  recordMultipleFaces(details) {
    return recordTransition({ ...details, eventType: 'multiple_faces' })
  },

  recordFaceCountNormal(details) {
    return recordTransition({ ...details, eventType: 'face_count_normal' })
  },
}
