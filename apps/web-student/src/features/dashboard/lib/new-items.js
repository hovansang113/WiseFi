function getStorageKey(studentId) {
  return `wisefi.student.seen.${studentId}`
}

function readSeenState(studentId) {
  if (!studentId) return { assignments: {}, results: {} }
  try {
    const raw = localStorage.getItem(getStorageKey(studentId))
    if (!raw) return { assignments: {}, results: {} }
    const parsed = JSON.parse(raw)
    return {
      assignments: parsed?.assignments ?? {},
      results: parsed?.results ?? {},
    }
  } catch {
    return { assignments: {}, results: {} }
  }
}

function writeSeenState(studentId, state) {
  if (!studentId) return
  try {
    localStorage.setItem(getStorageKey(studentId), JSON.stringify(state))
  } catch {
    // Ignore storage quota or private browsing errors.
  }
}

export function isAssignmentNew(studentId, item) {
  const seen = readSeenState(studentId)
  if (item.status === 'not_started') {
    return !seen.assignments[item.id]
  }
  if (item.status === 'results_available') {
    return !seen.results[item.id]
  }
  return false
}

export function markAssignmentSeen(studentId, item) {
  const seen = readSeenState(studentId)
  if (item.status === 'not_started') {
    seen.assignments[item.id] = true
  }
  if (item.status === 'results_available') {
    seen.results[item.id] = true
  }
  writeSeenState(studentId, seen)
}
