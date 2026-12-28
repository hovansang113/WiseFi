const STORAGE_KEY = 'wisefi.proctoring.tab-events'
const MAX_STORED_EVENTS = 200
let memoryEvents = []

function isMockEnabled() {
  return import.meta.env.DEV && import.meta.env.VITE_USE_PROCTORING_MOCK === 'true'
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

function makeEvent({ assignmentId, attemptId, eventType, observedAt, durationMs, relatedEventId }) {
  return {
    clientEventId: createEventId(),
    assignmentId,
    attemptId: attemptId ?? null,
    eventType,
    observedAt,
    durationMs: Number.isFinite(durationMs) ? durationMs : null,
    relatedEventId: relatedEventId || null,
    source: 'visibility',
    recordedLocally: true,
  }
}

function latestTransition(events, key, eventTypes) {
  return [...events].reverse().find((event) =>
    attemptKey(event.assignmentId, event.attemptId) === key && eventTypes.includes(event.eventType))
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

  recordHidden({ assignmentId, attemptId, observedAt = new Date().toISOString(), durationMs }) {
    if (!assignmentId || attemptId == null) return false
    if (!isMockEnabled()) {
      return proctoringApi.recordEvent({ attemptId, eventType: 'tab_hidden', observedAt, durationMs }).catch(() => null)
    }

    const events = readEvents()
    const transition = latestTransition(events, attemptKey(assignmentId, attemptId), ['tab_hidden', 'tab_visible'])
    if (transition?.eventType === 'tab_hidden') return false

    events.push(makeEvent({ assignmentId, attemptId, eventType: 'tab_hidden', observedAt, durationMs }))
    writeEvents(events)
    return true
  },

  recordVisible({ assignmentId, attemptId, observedAt = new Date().toISOString(), durationMs }) {
    if (!assignmentId || attemptId == null) return false
    if (!isMockEnabled()) {
      return proctoringApi.recordEvent({ attemptId, eventType: 'tab_visible', observedAt, durationMs }).catch(() => null)
    }

    const events = readEvents()
    const transition = latestTransition(events, attemptKey(assignmentId, attemptId), ['tab_hidden', 'tab_visible'])
    if (transition?.eventType !== 'tab_hidden') return false

    events.push(makeEvent({
      assignmentId,
      attemptId,
      eventType: 'tab_visible',
      observedAt,
      durationMs,
      relatedEventId: transition.clientEventId,
    }))
    writeEvents(events)
    return true
  },

  recordFullscreenExited({ assignmentId, attemptId, observedAt = new Date().toISOString(), durationMs }) {
    if (!assignmentId || attemptId == null) return false
    if (!isMockEnabled()) {
      return proctoringApi.recordEvent({ attemptId, eventType: 'fullscreen_exited', observedAt, durationMs }).catch(() => null)
    }
    const events = readEvents()
    if (latestTransition(events, attemptKey(assignmentId, attemptId), ['fullscreen_exited', 'fullscreen_entered'])?.eventType === 'fullscreen_exited') return false
    events.push(makeEvent({ assignmentId, attemptId, eventType: 'fullscreen_exited', observedAt, durationMs }))
    writeEvents(events)
    return true
  },

  recordFullscreenEntered({ assignmentId, attemptId, observedAt = new Date().toISOString(), durationMs }) {
    if (!assignmentId || attemptId == null) return false
    if (!isMockEnabled()) {
      return proctoringApi.recordEvent({ attemptId, eventType: 'fullscreen_entered', observedAt, durationMs }).catch(() => null)
    }
    const events = readEvents()
    if (latestTransition(events, attemptKey(assignmentId, attemptId), ['fullscreen_exited', 'fullscreen_entered'])?.eventType !== 'fullscreen_exited') return false
    events.push(makeEvent({ assignmentId, attemptId, eventType: 'fullscreen_entered', observedAt, durationMs }))
    writeEvents(events)
    return true
  },

  recordFocusLost({ assignmentId, attemptId, observedAt = new Date().toISOString(), durationMs }) {
    if (!assignmentId || attemptId == null) return false
    if (!isMockEnabled()) {
      return proctoringApi.recordEvent({ attemptId, eventType: 'focus_lost', observedAt, durationMs }).catch(() => null)
    }
    const events = readEvents()
    if (latestTransition(events, attemptKey(assignmentId, attemptId), ['focus_lost', 'focus_returned'])?.eventType === 'focus_lost') return false
    events.push(makeEvent({ assignmentId, attemptId, eventType: 'focus_lost', observedAt, durationMs }))
    writeEvents(events)
    return true
  },

  recordFocusReturned({ assignmentId, attemptId, observedAt = new Date().toISOString(), durationMs }) {
    if (!assignmentId || attemptId == null) return false
    if (!isMockEnabled()) {
      return proctoringApi.recordEvent({ attemptId, eventType: 'focus_returned', observedAt, durationMs }).catch(() => null)
    }
    const events = readEvents()
    if (latestTransition(events, attemptKey(assignmentId, attemptId), ['focus_lost', 'focus_returned'])?.eventType !== 'focus_lost') return false
    events.push(makeEvent({ assignmentId, attemptId, eventType: 'focus_returned', observedAt, durationMs }))
    writeEvents(events)
    return true
  },
}
import { proctoringApi } from './proctoring-api.js'
