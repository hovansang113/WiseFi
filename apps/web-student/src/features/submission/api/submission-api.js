import { apiFetch } from '@wisefi/auth/api-fetch'
import { studentClassroomMockAdapter } from '../../dashboard/api/student-classroom-mock.js'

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

async function fetchSubmissionFromServer(assignmentId) {
  const controller = new AbortController()
  const timer = setTimeout(() => controller.abort(), REQUEST_TIMEOUT_MS)
  try {
    const token = getAuthToken()
    const response = await apiFetch(`/api/student/assignments/${assignmentId}/submission`, {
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
    return await response.json()
  } finally {
    clearTimeout(timer)
  }
}

async function fetchSubmissionFromMock(assignmentId) {
  const dashboard = await studentClassroomMockAdapter.getDashboard()
  const matched = dashboard.recentAssignments.find(
    (item) => String(item.id) === String(assignmentId),
  )
  if (!matched) {
    const error = new Error('Assignment submission not found.')
    error.status = 404
    throw error
  }
  const classroom = dashboard.classes.find((cls) => cls.id === matched.classroomId)
  const teacherApproved = matched.status === 'results_available'
  const autoSubmitted = Boolean(matched.autoSubmitted || matched.status === 'timed_out')
  const isSubmitted =
    teacherApproved || autoSubmitted || matched.status === 'submitted'

  return {
    assignmentId: matched.id,
    classroomId: matched.classroomId,
    classroomCode: matched.classroomCode,
    classroomName: matched.classroomName,
    teacherName: classroom?.teacherName || '',
    title: matched.title,
    mode: matched.mode,
    attemptId: matched.attemptId,
    submissionState: !isSubmitted
      ? 'not_submitted'
      : teacherApproved
        ? 'results_available'
        : autoSubmitted
          ? 'auto_submitted'
          : 'submitted',
    autoSubmitted,
    teacherApproved,
    submittedAt: matched.submittedAt || matched.assignedAt || null,
    cutoffAt: matched.cutoffAt || matched.dueAt || null,
    gradedAt: teacherApproved ? matched.gradedAt || '2026-12-23T15:00:00Z' : null,
    publishedScore: teacherApproved ? matched.score : null,
    correctCount: teacherApproved ? (matched.correctCount ?? null) : null,
    incorrectCount: teacherApproved ? (matched.incorrectCount ?? null) : null,
    blankCount: teacherApproved ? (matched.blankCount ?? null) : null,
    publishedItemResults: teacherApproved ? (matched.publishedItemResults ?? null) : null,
    publishedTopicAnalysis: teacherApproved ? (matched.publishedTopicAnalysis ?? null) : null,
  }
}

export const submissionApi = {
  async getReviewComments(assignmentId, signal) {
    const token = getAuthToken()
    const response = await apiFetch(`/api/student/assignments/${assignmentId}/review-comments`, {
      headers: { Accept: 'application/json', ...(token ? { Authorization: `Bearer ${token}` } : {}) }, signal,
    })
    if (!response.ok) {
      const error = new Error('Không tải được nhận xét giáo viên.')
      error.status = response.status
      throw error
    }
    return response.json()
  },
  getSubmissionStatus(assignmentId) {
    if (USE_MOCK_ADAPTER) {
      return fetchSubmissionFromMock(assignmentId)
    }
    return fetchSubmissionFromServer(assignmentId)
  },
  async getAiConversation(assignmentId, questionId) {
    const token = getAuthToken()
    const response = await apiFetch(
      `/api/student/assignments/${assignmentId}/ai-assistant/${encodeURIComponent(questionId)}`,
      {
        headers: {
          Accept: 'application/json',
          ...(token ? { Authorization: `Bearer ${token}` } : {}),
        },
      },
    )
    if (response.status === 404) return null
    if (!response.ok) {
      const error = new Error(`HTTP ${response.status}`)
      error.status = response.status
      throw error
    }
    return await response.json()
  },
  async askAiAssistant(assignmentId, { questionId, message = '', regenerate = false }) {
    const token = getAuthToken()
    const response = await apiFetch(`/api/student/assignments/${assignmentId}/ai-assistant`, {
      method: 'POST',
      headers: {
        Accept: 'application/json',
        'Content-Type': 'application/json',
        ...(token ? { Authorization: `Bearer ${token}` } : {}),
      },
      body: JSON.stringify({
        questionId,
        message: message || null,
        regenerate: Boolean(regenerate),
      }),
    })
    if (!response.ok) {
      const error = new Error(`HTTP ${response.status}`)
      error.status = response.status
      throw error
    }
    return await response.json()
  },
  async submitAiPractice(assignmentId, answers) {
    const token = getAuthToken()
    const response = await apiFetch(`/api/student/assignments/${assignmentId}/ai-practice/submit`, {
      method: 'POST',
      headers: {
        Accept: 'application/json',
        'Content-Type': 'application/json',
        ...(token ? { Authorization: `Bearer ${token}` } : {}),
      },
      body: JSON.stringify({ answers }),
    })
    if (!response.ok) {
      const error = new Error(`HTTP ${response.status}`)
      error.status = response.status
      throw error
    }
    return await response.json()
  },
  async listAiConversations() {
    const token = getAuthToken()
    const response = await apiFetch('/api/student/ai-conversations', {
      headers: {
        Accept: 'application/json',
        ...(token ? { Authorization: `Bearer ${token}` } : {}),
      },
    })
    if (!response.ok) {
      const error = new Error(`HTTP ${response.status}`)
      error.status = response.status
      throw error
    }
    return await response.json()
  },
  async getWeakTopics() {
    const token = getAuthToken()
    const response = await apiFetch('/api/student/weak-topics', {
      headers: {
        Accept: 'application/json',
        ...(token ? { Authorization: `Bearer ${token}` } : {}),
      },
    })
    if (!response.ok) {
      const error = new Error(`HTTP ${response.status}`)
      error.status = response.status
      throw error
    }
    return await response.json()
  },
  async askGeneralLearning({ message, history = [] }) {
    const token = getAuthToken()
    const response = await apiFetch('/api/student/ai-learning/ask', {
      method: 'POST',
      headers: {
        Accept: 'application/json',
        'Content-Type': 'application/json',
        ...(token ? { Authorization: `Bearer ${token}` } : {}),
      },
      body: JSON.stringify({ message, history }),
    })
    if (!response.ok) {
      const error = new Error(`HTTP ${response.status}`)
      error.status = response.status
      throw error
    }
    return await response.json()
  },
}
