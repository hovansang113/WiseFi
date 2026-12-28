const hiddenSince = new Map()
const fullscreenExitedSince = new Map()
const focusLostSince = new Map()

function key(assignmentId, attemptId) {
  return `${assignmentId}:${attemptId}`
}

function elapsedSince(map, eventKey, now) {
  const startedAt = map.get(eventKey)
  map.delete(eventKey)
  return startedAt == null ? undefined : Math.max(0, Date.parse(now) - startedAt)
}

export function recordTabVisibilityTransition({ adapter, assignmentId, attemptId, hidden, observedAt = new Date().toISOString() }) {
  if (!assignmentId || attemptId == null) return false
  const eventKey = key(assignmentId, attemptId)
  const details = { assignmentId, attemptId, observedAt }
  if (hidden) hiddenSince.set(eventKey, Date.parse(observedAt))
  else details.durationMs = elapsedSince(hiddenSince, eventKey, observedAt)
  return hidden ? adapter.recordHidden(details) : adapter.recordVisible(details)
}

export function recordFullscreenTransition({ adapter, assignmentId, attemptId, exited, observedAt = new Date().toISOString() }) {
  if (!assignmentId || attemptId == null) return false
  const eventKey = key(assignmentId, attemptId)
  const details = { assignmentId, attemptId, observedAt }
  if (exited) fullscreenExitedSince.set(eventKey, Date.parse(observedAt))
  else details.durationMs = elapsedSince(fullscreenExitedSince, eventKey, observedAt)
  return exited ? adapter.recordFullscreenExited(details) : adapter.recordFullscreenEntered(details)
}

export function recordFocusTransition({ adapter, assignmentId, attemptId, lost, observedAt = new Date().toISOString() }) {
  if (!assignmentId || attemptId == null) return false
  const eventKey = key(assignmentId, attemptId)
  const details = { assignmentId, attemptId, observedAt }
  if (lost) focusLostSince.set(eventKey, Date.parse(observedAt))
  else details.durationMs = elapsedSince(focusLostSince, eventKey, observedAt)
  return lost ? adapter.recordFocusLost(details) : adapter.recordFocusReturned(details)
}
