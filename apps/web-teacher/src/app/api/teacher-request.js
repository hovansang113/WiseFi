import { apiFetch } from '@wisefi/auth/api-fetch'

const REQUEST_TIMEOUT_MS = 5000
const TEACHER_AUTH_STORAGE_KEY = 'wisefi.auth.teacher'

function getAuthToken() {
  try {
    return window.sessionStorage.getItem(TEACHER_AUTH_STORAGE_KEY)
  } catch {
    return null
  }
}

export async function teacherRequest(path, options = {}, {
  apiRoot = '/api/teacher', timeout = REQUEST_TIMEOUT_MS, responseType = 'json',
} = {}) {
  const controller = new AbortController()
  const timer = setTimeout(() => controller.abort(), timeout)
  const signal = options.signal ? AbortSignal.any([options.signal, controller.signal]) : controller.signal
  try {
    const token = getAuthToken()
    const response = await apiFetch(`${apiRoot}/${path}`, {
      ...options,
      headers: {
        Accept: 'application/json',
        ...(token ? { Authorization: `Bearer ${token}` } : {}),
        ...options.headers,
      },
      signal,
    })
    if (!response.ok) {
      const body = await response.json().catch(() => null)
      const error = new Error(body?.detail || body?.message || `HTTP ${response.status}`)
      error.status = response.status
      error.invalidFields = body?.invalidFields
      error.firstIncompleteId = body?.firstIncompleteId
      throw error
    }
    if (response.status === 204 || responseType === 'none') return null
    return responseType === 'blob' ? await response.blob() : await response.json()
  } finally {
    clearTimeout(timer)
  }
}
