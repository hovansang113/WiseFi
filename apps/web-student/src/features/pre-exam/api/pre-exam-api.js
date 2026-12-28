import { apiFetch } from '@wisefi/auth/api-fetch'
import { studentClassroomMockAdapter } from '../../dashboard/api/student-classroom-mock.js'
import { normalizePreExamInfo } from '../lib/pre-exam-readiness.js'

const REQUEST_TIMEOUT_MS = 5000
const STUDENT_AUTH_STORAGE_KEY = 'wisefi.auth.student'
const USE_MOCK_ADAPTER = import.meta.env.VITE_USE_CLASS_MOCK === 'true'

function getAuthToken() {
  if (typeof window === 'undefined') return null
  try {
    return window.sessionStorage.getItem(STUDENT_AUTH_STORAGE_KEY)
  } catch {
    return null
  }
}

async function fetchPreExamFromServer(assignmentId) {
  const controller = new AbortController()
  const timer = setTimeout(() => controller.abort(), REQUEST_TIMEOUT_MS)
  try {
    const token = getAuthToken()
    const response = await apiFetch(`/api/student/assignments/${assignmentId}/pre-exam`, {
      headers: {
        Accept: 'application/json',
        ...(token ? { Authorization: `Bearer ${token}` } : {}),
      },
      signal: controller.signal,
    })
    if (!response.ok) {
      const error = new Error(`HTTP ${response.status}`)
      error.status = response.status
      throw error
    }
    const data = await response.json()
    return normalizePreExamInfo(data)
  } finally {
    clearTimeout(timer)
  }
}

async function fetchPreExamFromMock(assignmentId) {
  const dashboard = await studentClassroomMockAdapter.getDashboard()
  const matched = dashboard.recentAssignments.find(
    (item) => String(item.id) === String(assignmentId),
  )
  if (!matched) {
    const error = new Error('Assignment not found.')
    error.status = 404
    throw error
  }
  const classroom = dashboard.classes.find((cls) => cls.id === matched.classroomId)
  return normalizePreExamInfo({
    ...matched,
    assignmentId: matched.id,
    teacherName: classroom?.teacherName || '',
    serverTime: new Date().toISOString(),
  })
}

export const preExamApi = {
  getPreExamInfo(assignmentId) {
    if (USE_MOCK_ADAPTER) {
      return fetchPreExamFromMock(assignmentId)
    }
    return fetchPreExamFromServer(assignmentId)
  },
}
