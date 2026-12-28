const AUTH_STORAGE_KEY = 'wisefi.auth.student'
const pendingByAttempt = new Map()
const failedByAttempt = new Map()

function attemptKey(attemptId) {
  return String(attemptId)
}

function addToMap(map, key, value) {
  const items = map.get(key) || new Set()
  items.add(value)
  map.set(key, items)
  return items
}

function trackPending(attemptId, delivery, onFailure) {
  const key = attemptKey(attemptId)
  const pending = addToMap(pendingByAttempt, key, delivery)
  delivery.then(
    () => {
      pending.delete(delivery)
      if (pending.size === 0) pendingByAttempt.delete(key)
    },
    () => {
      pending.delete(delivery)
      if (pending.size === 0) pendingByAttempt.delete(key)
      onFailure?.(key)
    },
  )
  return delivery
}

function getToken() {
  if (typeof window === 'undefined') return null
  try {
    return window.sessionStorage.getItem(AUTH_STORAGE_KEY)
  } catch {
    return null
  }
}

async function request(path, options = {}) {
  const token = getToken()
  const response = await fetch(path, {
    ...options,
    headers: {
      Accept: 'application/json',
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
      ...options.headers,
    },
  })
  if (!response.ok) {
    const error = new Error(`Proctoring request failed (${response.status}).`)
    error.status = response.status
    throw error
  }
  return response.json()
}

function createEventId() {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') return crypto.randomUUID()
  return `proctor-${Date.now()}-${Math.random().toString(16).slice(2)}`
}

function announceDelivery(status, eventType, eventId = null) {
  if (typeof window === 'undefined') return
  window.dispatchEvent(new CustomEvent('wisefi:proctoring-event-delivery', {
    detail: { status, eventType, eventId },
  }))
}

function wait(ms) {
  return new Promise((resolve) => window.setTimeout(resolve, ms))
}

async function recordEventWithRetry(attemptId, body) {
  const path = `/api/student/attempts/${attemptId}/proctor-events`
  let lastError
  for (let attempt = 0; attempt < 3; attempt += 1) {
    try {
      const response = await request(path, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(body),
        signal: AbortSignal.timeout(5_000),
      })
      announceDelivery('saved', body.eventType, response.id)
      return response
    } catch (error) {
      lastError = error
      if (attempt < 2) await wait(250 * (attempt + 1))
    }
  }
  announceDelivery('failed', body.eventType)
  throw lastError
}

export const proctoringApi = {
  recordEvent({ attemptId, eventType, observedAt, durationMs, signal }) {
    const body = {
      clientEventId: createEventId(),
      eventType,
      observedAt: observedAt || new Date().toISOString(),
      ...(Number.isFinite(durationMs) ? { durationMs } : {}),
      ...(signal ? { signal } : {}),
    }
    const delivery = recordEventWithRetry(attemptId, body)
    return trackPending(attemptId, delivery, (key) => addToMap(failedByAttempt, key, body))
  },

  trackEvidenceWorkflow(attemptId, workflow) {
    return trackPending(attemptId, workflow)
  },

  async flushBeforeSubmission(attemptId, { retryFailed = true } = {}) {
    if (attemptId == null) return true
    const key = attemptKey(attemptId)
    await Promise.allSettled([...(pendingByAttempt.get(key) || [])])
    if (retryFailed) {
      const failed = [...(failedByAttempt.get(key) || [])]
      for (const body of failed) {
        try {
          await recordEventWithRetry(attemptId, body)
          failedByAttempt.get(key)?.delete(body)
        } catch {
          // Keep the original event ID available for another submission attempt.
        }
      }
      if (failedByAttempt.get(key)?.size === 0) failedByAttempt.delete(key)
    }
    await Promise.allSettled([...(pendingByAttempt.get(key) || [])])
    return !pendingByAttempt.get(key)?.size && !failedByAttempt.get(key)?.size
  },

  uploadEvidence({ attemptId, eventId, blob }) {
    const body = new FormData()
    body.append('file', blob, `evidence-${eventId}.jpg`)
    return request(`/api/student/attempts/${attemptId}/proctor-events/${eventId}/evidence`, {
      method: 'POST',
      body,
    })
  },
}
