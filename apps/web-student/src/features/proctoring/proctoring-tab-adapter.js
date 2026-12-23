const STORAGE_KEY = 'wisefi.proctoring.tab-events'
const MAX_STORED_EVENTS = 200
let memoryEvents = []

function isMockEnabled() {
  return import.meta.env.DEV && import.meta.env.VITE_USE_PROCTORING_MOCK !== 'false'
}

function isBrowser() {
  return typeof window !== 'undefined' && typeof document !== 'undefined'
}

function createEventId() {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
    return crypto.randomUUID()
  }
  return `tab-${Date.now()}-${Math.random().toString(16).slice(2)}`
}

function readEvents() {
  if (!isBrowser()) return memoryEvents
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
  if (!isBrowser()) return
  try {
    window.sessionStorage.setItem(STORAGE_KEY, JSON.stringify(memoryEvents))
  } catch {
    // Keep a memory-only record so the notice does not claim a transition was persisted.
  }
}

function attemptKey(assignmentId, attemptId) {
  return `${assignmentId}:${attemptId}`
}

function makeEvent({ assignmentId, attemptId, eventType, observedAt, relatedEventId }) {
  return {
    clientEventId: createEventId(),
    assignmentId,
    attemptId: attemptId ?? null,
    eventType,
    observedAt,
    relatedEventId: relatedEventId || null,
    source: 'visibility',
    recordedLocally: true,
  }
}

function latestTransition(events, key) {
  return [...events].reverse().find((event) => attemptKey(event.assignmentId, event.attemptId) === key)
}

export const proctoringTabAdapter = {
  get isMockEnabled() {
    return isMockEnabled()
  },

  getSnapshot(assignmentId, attemptId) {
    if (!isMockEnabled() || !assignmentId || attemptId == null) {
      return { enabled: false, eventCount: 0, isTabHidden: false }
    }

    const key = attemptKey(assignmentId, attemptId)
    const events = readEvents().filter((event) => attemptKey(event.assignmentId, event.attemptId) === key)
    return {
      enabled: true,
      eventCount: events.filter((event) => event.eventType === 'tab_hidden').length,
      isTabHidden: events.at(-1)?.eventType === 'tab_hidden',
    }
  },

  recordHidden({ assignmentId, attemptId, observedAt = new Date().toISOString() }) {
    if (!isMockEnabled() || !assignmentId || attemptId == null) return false

    const events = readEvents()
    const transition = latestTransition(events, attemptKey(assignmentId, attemptId))
    if (transition?.eventType === 'tab_hidden') return false

    events.push(makeEvent({ assignmentId, attemptId, eventType: 'tab_hidden', observedAt }))
    writeEvents(events)
    return true
  },

  recordVisible({ assignmentId, attemptId, observedAt = new Date().toISOString() }) {
    if (!isMockEnabled() || !assignmentId || attemptId == null) return false

    const events = readEvents()
    const transition = latestTransition(events, attemptKey(assignmentId, attemptId))
    if (transition?.eventType !== 'tab_hidden') return false

    events.push(makeEvent({
      assignmentId,
      attemptId,
      eventType: 'tab_visible',
      observedAt,
      relatedEventId: transition.clientEventId,
    }))
    writeEvents(events)
    return true
  },
}
