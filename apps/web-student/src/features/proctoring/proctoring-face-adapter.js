const STORAGE_KEY = 'wisefi.proctoring.face-events'
const MAX_STORED_EVENTS = 200
let memoryEvents = []

function isMockEnabled() {
  return import.meta.env.DEV && import.meta.env.VITE_USE_PROCTORING_MOCK === 'true'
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

function latestTransition(events, key, eventTypes) {
  return [...events].reverse().find((event) =>
    keyFor(event.assignmentId, event.attemptId) === key && eventTypes.includes(event.eventType))
}

const TRANSITION_TYPES = {
  face_not_detected: ['face_not_detected', 'face_detected'],
  face_detected: ['face_not_detected', 'face_detected'],
  multiple_faces: ['multiple_faces', 'face_count_normal'],
  face_count_normal: ['multiple_faces', 'face_count_normal'],
  eyes_closed: ['eyes_closed', 'eyes_opened'],
  eyes_opened: ['eyes_closed', 'eyes_opened'],
  eyes_not_detected: ['eyes_not_detected', 'eyes_detected'],
  eyes_detected: ['eyes_not_detected', 'eyes_detected'],
  head_turned_away: ['head_turned_away', 'head_returned'],
  head_returned: ['head_turned_away', 'head_returned'],
  gaze_away: ['gaze_away', 'gaze_returned'],
  gaze_returned: ['gaze_away', 'gaze_returned'],
}

const RECOVERY_EVENT = {
  face_detected: 'face_not_detected',
  face_count_normal: 'multiple_faces',
  eyes_opened: 'eyes_closed',
  eyes_detected: 'eyes_not_detected',
  head_returned: 'head_turned_away',
  gaze_returned: 'gaze_away',
}

function createEventId() {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
    return crypto.randomUUID()
  }
  return `face-${Date.now()}-${Math.random().toString(16).slice(2)}`
}

function recordTransition({ assignmentId, attemptId, eventType, signal }) {
	if (!assignmentId || attemptId == null) return false
	if (!isMockEnabled()) {
		return proctoringApi.recordEvent({ attemptId, eventType, signal }).catch(() => null)
	}

  const events = readEvents()
  const eventKey = keyFor(assignmentId, attemptId)
  const transition = latestTransition(events, eventKey, TRANSITION_TYPES[eventType] || [eventType])
  if (transition?.eventType === eventType) return false
  const expectedRecovery = RECOVERY_EVENT[eventType]
  if (expectedRecovery && transition?.eventType !== expectedRecovery) return false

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
	get isMockEnabled() {
		return isMockEnabled()
	},

  get enabled() {
		return true
  },

  getSnapshot(assignmentId, attemptId) {
		if (!assignmentId || attemptId == null) {
      return {
        enabled: false,
        faceNotDetectedCount: 0,
        multipleFacesCount: 0,
        isFaceNotDetected: false,
        isMultipleFaces: false,
      }
    }
		if (!isMockEnabled()) {
			return { enabled: true, faceNotDetectedCount: 0, multipleFacesCount: 0,
				isFaceNotDetected: false, isMultipleFaces: false }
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

	recordFaceNotDetected(details, signal) {
		return recordTransition({ ...details, signal, eventType: 'face_not_detected' })
  },

  recordFaceDetected(details) {
    return recordTransition({ ...details, eventType: 'face_detected' })
  },

	recordMultipleFaces(details, signal) {
		return recordTransition({ ...details, signal, eventType: 'multiple_faces' })
  },

  recordFaceCountNormal(details) {
    return recordTransition({ ...details, eventType: 'face_count_normal' })
  },

	recordHeadTurnedAway(details, signal) {
		return recordTransition({ ...details, signal, eventType: 'head_turned_away' })
	},

	recordHeadReturned(details, signal) {
		return recordTransition({ ...details, signal, eventType: 'head_returned' })
	},

	recordGazeAway(details, signal) {
		return recordTransition({ ...details, signal, eventType: 'gaze_away' })
	},

	recordGazeReturned(details, signal) {
		return recordTransition({ ...details, signal, eventType: 'gaze_returned' })
	},

	recordEyesClosed(details) {
		return recordTransition({ ...details, eventType: 'eyes_closed' })
	},

	recordEyesOpened(details) {
		return recordTransition({ ...details, eventType: 'eyes_opened' })
	},

	recordEyesNotDetected(details) {
		return recordTransition({ ...details, eventType: 'eyes_not_detected' })
	},

	recordEyesDetected(details) {
		return recordTransition({ ...details, eventType: 'eyes_detected' })
	},
}
import { proctoringApi } from './proctoring-api.js'
