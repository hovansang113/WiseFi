import { apiFetch } from '@wisefi/auth/api-fetch'
import { dashboardApi } from './dashboard-api.js'
import { studentClassroomMockAdapter } from './student-classroom-mock.js'
import { JOIN_ERROR_CODES, normalizeJoinCode } from '../lib/join-code.js'

const REQUEST_TIMEOUT_MS = 5000
const STUDENT_AUTH_STORAGE_KEY = 'wisefi.auth.student'
const USE_MOCK_ADAPTER = import.meta.env.VITE_USE_CLASS_MOCK === 'true'

export class StudentClassroomApiError extends Error {
  constructor(status, errorCode, detail) {
    super(detail || `HTTP ${status}`)
    this.name = 'StudentClassroomApiError'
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

async function postStudentJson(path, payload) {
  const controller = new AbortController()
  const timer = setTimeout(() => controller.abort(), REQUEST_TIMEOUT_MS)
  try {
    const token = getAuthToken()
    const response = await apiFetch(`/api/student/${path}`, {
      method: 'POST',
      headers: {
        Accept: 'application/json',
        'Content-Type': 'application/json',
        ...(token ? { Authorization: `Bearer ${token}` } : {}),
      },
      body: JSON.stringify(payload),
      signal: controller.signal,
    })

    const body = await response.json().catch(() => null)
    if (!response.ok) {
      throw new StudentClassroomApiError(
        response.status,
        body?.errorCode || null,
        body?.detail || body?.message || `HTTP ${response.status}`,
      )
    }
    return body
  } catch (error) {
    if (error instanceof StudentClassroomApiError) {
      throw error
    }
    throw new StudentClassroomApiError(
      0,
      JOIN_ERROR_CODES.NETWORK_ERROR,
      error?.name === 'AbortError' ? 'Request timed out.' : 'Network connection failed.',
    )
  } finally {
    clearTimeout(timer)
  }
}

export const studentClassroomApi = {
  isMockMode: USE_MOCK_ADAPTER,

  getDashboard() {
    if (USE_MOCK_ADAPTER) {
      return studentClassroomMockAdapter.getDashboard()
    }
    return dashboardApi.getDashboard()
  },

  getClassDetail(classId) {
    if (USE_MOCK_ADAPTER) {
      return studentClassroomMockAdapter.getClassDetail(classId)
    }
    return dashboardApi.getClassDetail(classId)
  },

  joinClassByCode(rawCode) {
    const code = normalizeJoinCode(rawCode)
    if (USE_MOCK_ADAPTER) {
      return studentClassroomMockAdapter.joinClassByCode(code)
    }
    return postStudentJson('classes/join', { code })
  },
}
