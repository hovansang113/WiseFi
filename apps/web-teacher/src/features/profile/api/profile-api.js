import { apiFetch } from '@wisefi/auth/api-fetch'

const REQUEST_TIMEOUT_MS = 5000
const TEACHER_AUTH_STORAGE_KEY = 'wisefi.auth.teacher'

function getAuthToken() {
  if (typeof window === 'undefined') return null
  try {
    return window.sessionStorage.getItem(TEACHER_AUTH_STORAGE_KEY)
  } catch {
    return null
  }
}

async function request(path = '', options = {}) {
  const controller = new AbortController()
  const timer = setTimeout(() => controller.abort(), REQUEST_TIMEOUT_MS)
  try {
    const token = getAuthToken()
    const headers = {
      Accept: 'application/json',
      ...(options.body ? { 'Content-Type': 'application/json' } : {}),
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
      ...options.headers,
    }
    const response = await apiFetch(`/api/users/me${path}`, {
      ...options,
      headers,
      signal: controller.signal,
    })
    if (response.status === 204) return null
    const data = await response.json().catch(() => null)
    if (!response.ok) {
      const error = new Error(data?.detail || `HTTP ${response.status}`)
      error.status = response.status
      error.invalidFields = data?.invalidFields ?? []
      error.fieldErrors = data?.fieldErrors ?? {}
      throw error
    }
    return data
  } finally {
    clearTimeout(timer)
  }
}

export const profileApi = {
  getProfile: () => request(''),
  updateProfile: (fullName) =>
    request('', {
      method: 'PATCH',
      body: JSON.stringify({ fullName }),
    }),
  changePassword: ({ currentPassword, newPassword, confirmPassword }) =>
    request('/password', {
      method: 'POST',
      body: JSON.stringify({ currentPassword, newPassword, confirmPassword }),
    }),
}
