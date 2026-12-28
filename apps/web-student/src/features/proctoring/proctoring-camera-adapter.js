const STORAGE_KEY = 'wisefi.proctoring.camera-events'
const MAX_STORED_EVENTS = 200
let memoryEvents = []

function isMockEnabled() {
  return import.meta.env.DEV && import.meta.env.VITE_USE_PROCTORING_MOCK === 'true'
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
    // Keep the mock event available in memory when session storage is blocked.
  }
}

function keyFor(assignmentId, attemptId) {
  return `${assignmentId}:${attemptId}`
}

function latestTransition(events, key) {
  return [...events].reverse().find((event) => keyFor(event.assignmentId, event.attemptId) === key)
}

function createEventId() {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
    return crypto.randomUUID()
  }
  return `camera-${Date.now()}-${Math.random().toString(16).slice(2)}`
}

function recordTransition({ assignmentId, attemptId, eventType, observedAt }) {
	if (!assignmentId || attemptId == null) return false
	if (!isMockEnabled()) {
		return proctoringApi.recordEvent({ attemptId, eventType, observedAt }).catch(() => null)
	}

  const events = readEvents()
  const transition = latestTransition(events, keyFor(assignmentId, attemptId))
  if (transition?.eventType === eventType) return false
  if (
    eventType === 'camera_recovered' &&
    !['camera_interrupted', 'camera_stopped'].includes(transition?.eventType)
  ) return false

  events.push({
    clientEventId: createEventId(),
    assignmentId,
    attemptId,
    eventType,
    observedAt: observedAt || new Date().toISOString(),
    source: 'camera',
    recordedLocally: true,
  })
  writeEvents(events)
  return true
}

export const proctoringCameraAdapter = {
  getSnapshot(assignmentId, attemptId) {
		if (!assignmentId || attemptId == null) {
      return { enabled: false, interruptedCount: 0, isInterrupted: false }
    }
		if (!isMockEnabled()) return { enabled: true, interruptedCount: 0, stoppedCount: 0, isInterrupted: false }

    const key = keyFor(assignmentId, attemptId)
    const events = readEvents().filter((event) => keyFor(event.assignmentId, event.attemptId) === key)
    return {
      enabled: true,
      interruptedCount: events.filter((event) => event.eventType === 'camera_interrupted').length,
      stoppedCount: events.filter((event) => event.eventType === 'camera_stopped').length,
      isInterrupted: events.at(-1)?.eventType === 'camera_interrupted',
    }
  },

  recordInterrupted(details) {
    return recordTransition({ ...details, eventType: 'camera_interrupted' })
  },

	recordStarted(details) {
		return recordTransition({ ...details, eventType: 'camera_started' })
	},

  recordRecovered(details) {
    return recordTransition({ ...details, eventType: 'camera_recovered' })
  },

  recordStopped(details) {
    return recordTransition({ ...details, eventType: 'camera_stopped' })
  },
}
import { proctoringApi } from './proctoring-api.js'
