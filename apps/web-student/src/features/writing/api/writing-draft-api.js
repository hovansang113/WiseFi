import { writingDraftMockAdapter } from './writing-draft-mock.js'

const REQUEST_TIMEOUT_MS = 5000
const STUDENT_AUTH_STORAGE_KEY = 'wisefi.auth.student'
const USE_MOCK_ADAPTER = import.meta.env?.VITE_USE_CLASS_MOCK === 'true'

export class WritingDraftApiError extends Error {
  constructor(status, errorCode, detail) {
    super(detail || `HTTP ${status}`)
    this.name = 'WritingDraftApiError'
    this.status = status
    this.errorCode = errorCode
    this.detail = detail
  }
}

function getAuthToken() {
  if (typeof window === 'undefined') return null
  try {
    return window.sessionStorage.getItem(STUDENT_AUTH_STORAGE_KEY)
  } catch {
    return null
  }
}

async function requestAssignment(assignmentId, suffix, options = {}) {
  const controller = new AbortController()
  const timer = setTimeout(() => controller.abort(), REQUEST_TIMEOUT_MS)
  try {
    const token = getAuthToken()
    const response = await fetch(`/api/student/assignments/${assignmentId}/${suffix}`, {
      ...options,
      headers: {
        Accept: 'application/json',
        ...(options.body ? { 'Content-Type': 'application/json' } : {}),
        ...(token ? { Authorization: `Bearer ${token}` } : {}),
        ...options.headers,
      },
      signal: options.keepalive ? undefined : controller.signal,
    })

    const body = await response.json().catch(() => null)
    if (!response.ok) {
      throw new WritingDraftApiError(
        response.status,
        body?.errorCode || null,
        body?.detail || body?.message || `HTTP ${response.status}`,
      )
    }
    return body
  } catch (error) {
    if (error instanceof WritingDraftApiError) {
      throw error
    }
    throw new WritingDraftApiError(
      0,
      'NETWORK_ERROR',
      error?.name === 'AbortError' ? 'Request timed out.' : 'Network connection failed.',
    )
  } finally {
    clearTimeout(timer)
  }
}

export const writingDraftApi = {
  isMockMode: USE_MOCK_ADAPTER,

  getDraft(assignmentId) {
    if (USE_MOCK_ADAPTER) {
      return writingDraftMockAdapter.getDraft(assignmentId)
    }
    return requestAssignment(assignmentId, 'draft', { method: 'GET' })
  },

  saveDraft(assignmentId, { content, expectedVersion, answers, remainingSeconds }) {
    if (USE_MOCK_ADAPTER) {
      return writingDraftMockAdapter.saveDraft(assignmentId, {
        content,
        expectedVersion,
        answers,
        remainingSeconds,
      })
    }
    return requestAssignment(assignmentId, 'draft', {
      method: 'PUT',
      body: JSON.stringify({ content, expectedVersion, answers, remainingSeconds }),
    })
  },

  startAttempt(assignmentId) {
    if (USE_MOCK_ADAPTER) {
      return writingDraftMockAdapter.startAttempt(assignmentId)
    }
    return requestAssignment(assignmentId, 'attempt/start', { method: 'POST' })
  },

  pauseAttempt(assignmentId, { remainingSeconds, answers }, { keepalive = false } = {}) {
    if (USE_MOCK_ADAPTER) {
      return writingDraftMockAdapter.pauseAttempt(assignmentId, { remainingSeconds, answers })
    }
    return requestAssignment(assignmentId, 'attempt/pause', {
      method: 'POST',
      keepalive,
      body: JSON.stringify({ remainingSeconds, answers }),
    })
  },

  submitAttempt(assignmentId, { answers, content, timedOut = false, remainingSeconds }) {
    if (USE_MOCK_ADAPTER) {
      return writingDraftMockAdapter.submitAttempt(assignmentId, {
        answers,
        content,
        timedOut,
        remainingSeconds,
      })
    }
    return requestAssignment(assignmentId, 'attempt/submit', {
      method: 'POST',
      body: JSON.stringify({ answers, content, timedOut, remainingSeconds }),
    })
  },
}
