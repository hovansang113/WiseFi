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

async function request(path, options = {}, apiRoot = '/api/teacher') {
  const controller = new AbortController()
  const timer = setTimeout(() => controller.abort(), REQUEST_TIMEOUT_MS)
  try {
    const token = getAuthToken()
    const headers = {
      Accept: 'application/json',
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
      ...options.headers,
    }
    const response = await fetch(`${apiRoot}/${path}`, {
      ...options,
      headers,
      signal: controller.signal,
    })
    if (!response.ok) {
      const body = await response.json().catch(() => null)
      const error = new Error(body?.detail || body?.message || `HTTP ${response.status}`)
      error.status = response.status
      throw error
    }
    return await response.json()
  } finally {
    clearTimeout(timer)
  }
}

export const dashboardApi = {
  getDashboard: () => request('dashboard'),
  getClassDetail: (classId) => request(`classes/${classId}`),
  getClassInviteQr: (classId) => request(`classes/${classId}/invite-qr`),
  createClass: (classroom) => request('classes', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(classroom),
  }, '/api'),
}
