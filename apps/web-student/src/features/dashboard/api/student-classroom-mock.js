import { JOIN_ERROR_CODES, normalizeJoinCode } from '../lib/join-code.js'

const MOCK_STORAGE_KEY = 'wisefi.student.mock.enrolledCodes'
const MOCK_DELAY_MS = 350

const MOCK_CATALOG = {
  'ENG-10A': {
    classroom: {
      id: 101,
      code: 'ENG-10A',
      name: 'Tiếng Anh 10 - Lớp A',
      teacherName: 'Đinh Thị Mừng',
    },
    assignments: [
      {
        id: 501,
        classroomId: 101,
        classroomCode: 'ENG-10A',
        classroomName: 'Tiếng Anh 10 - Lớp A',
        title: 'Unit 4: For a Better Community — Kiểm tra 30 phút',
        mode: 'exam',
        durationSeconds: 1800,
        status: 'not_started',
        attemptId: null,
        score: null,
        assignedAt: '2026-12-20T08:00:00Z',
        dueAt: '2026-12-28T14:00:00Z',
        wordCountMin: 120,
        wordCountMax: 150,
        monitorTab: true,
        recordingRequired: true,
      },
      {
        id: 505,
        classroomId: 101,
        classroomCode: 'ENG-10A',
        classroomName: 'Tiếng Anh 10 - Lớp A',
        title: 'Bài luyện viết nhanh: Volunteering Habits',
        mode: 'practice',
        durationSeconds: null,
        status: 'not_started',
        attemptId: null,
        score: null,
        assignedAt: '2026-12-21T08:00:00Z',
        dueAt: '2026-12-30T16:00:00Z',
        wordCountMin: 60,
        wordCountMax: 100,
        monitorTab: false,
        recordingRequired: false,
      },
      {
        id: 502,
        classroomId: 101,
        classroomCode: 'ENG-10A',
        classroomName: 'Tiếng Anh 10 - Lớp A',
        title: 'Bài luyện viết: My Dream Volunteer Project',
        mode: 'practice',
        durationSeconds: null,
        status: 'results_available',
        attemptId: 9001,
        score: 8.5,
        assignedAt: '2026-12-18T09:30:00Z',
        submittedAt: '2026-12-18T10:15:00Z',
        gradedAt: '2026-12-19T14:20:00Z',
        correctCount: 8,
        incorrectCount: 1,
        blankCount: 0,
        publishedItemResults: {
          essay: {
            feedback: 'Bố cục đoạn văn rõ ràng, lập luận thuyết phục và sử dụng từ nối tự nhiên.',
          },
        },
        publishedTopicAnalysis: [{ topic: 'Coherence & Cohesion' }, { topic: 'Lexical Resource' }],
      },
    ],
  },
  'IELTS-F1': {
    classroom: {
      id: 102,
      code: 'IELTS-F1',
      name: 'IELTS Foundation — Reading & Writing',
      teacherName: 'Lê Thanh Nam',
    },
    assignments: [
      {
        id: 503,
        classroomId: 102,
        classroomCode: 'IELTS-F1',
        classroomName: 'IELTS Foundation — Reading & Writing',
        title: 'Reading Passage 1: Urban Green Spaces',
        mode: 'practice',
        durationSeconds: 1200,
        status: 'in_progress',
        attemptId: 9002,
        score: null,
        assignedAt: '2026-12-21T14:00:00Z',
      },
      {
        id: 504,
        classroomId: 102,
        classroomCode: 'IELTS-F1',
        classroomName: 'IELTS Foundation — Reading & Writing',
        title: 'Mock Test Tuần 3 — Ngữ pháp & Từ vựng học thuật',
        mode: 'exam',
        durationSeconds: 2700,
        status: 'submitted',
        attemptId: 9003,
        score: null,
        assignedAt: '2026-12-19T10:15:00Z',
        submittedAt: '2026-12-19T10:52:00Z',
      },
      {
        id: 506,
        classroomId: 102,
        classroomCode: 'IELTS-F1',
        classroomName: 'IELTS Foundation — Reading & Writing',
        title: 'Timed Writing Task 2 — Technology & Education',
        mode: 'exam',
        durationSeconds: 2400,
        status: 'submitted',
        autoSubmitted: true,
        attemptId: 9004,
        score: null,
        assignedAt: '2026-12-22T08:00:00Z',
        submittedAt: '2026-12-22T08:40:00Z',
        cutoffAt: '2026-12-22T08:40:00Z',
      },
    ],
  },
  'NEW-10B': {
    classroom: {
      id: 103,
      code: 'NEW-10B',
      name: 'Tiếng Anh 10 - Lớp B (Chưa giao bài)',
      teacherName: 'Hồ Văn Sáng',
    },
    assignments: [],
  },
}

const LOCKED_CODES = new Set(['LOCKED-01', 'EXPIRED-01'])

function createMockError(status, errorCode, detail) {
  const error = new Error(detail)
  error.status = status
  error.errorCode = errorCode
  error.detail = detail
  return error
}

function wait(ms = MOCK_DELAY_MS) {
  return new Promise((resolve) => setTimeout(resolve, ms))
}

function readEnrolledCodes() {
  if (typeof window === 'undefined') return []
  try {
    const raw = window.sessionStorage.getItem(MOCK_STORAGE_KEY)
    if (!raw) return []
    const parsed = JSON.parse(raw)
    return Array.isArray(parsed) ? parsed.filter((code) => MOCK_CATALOG[code]) : []
  } catch {
    return []
  }
}

function writeEnrolledCodes(codes) {
  if (typeof window === 'undefined') return
  try {
    window.sessionStorage.setItem(MOCK_STORAGE_KEY, JSON.stringify(codes))
  } catch {
    // Ignore storage quota errors in mock mode.
  }
}

function buildClassroomSummary(entry) {
  const items = entry.assignments
  const pendingAssignments = items.filter(
    (item) => item.status === 'not_started' || item.status === 'in_progress',
  ).length
  const gradedScores = items
    .filter((item) => item.status === 'results_available' && typeof item.score === 'number')
    .map((item) => item.score)
  const averageScore =
    gradedScores.length > 0
      ? Number((gradedScores.reduce((sum, val) => sum + val, 0) / gradedScores.length).toFixed(1))
      : null
  const hasNewActivity = items.some(
    (item) => item.status === 'not_started' || item.status === 'results_available',
  )

  return {
    ...entry.classroom,
    totalAssignments: items.length,
    pendingAssignments,
    averageScore,
    hasNewActivity,
  }
}

export const studentClassroomMockAdapter = {
  async getDashboard() {
    await wait(220)
    const codes = readEnrolledCodes()
    const entries = codes.map((code) => MOCK_CATALOG[code]).filter(Boolean)
    const classes = entries.map(buildClassroomSummary)
    const recentAssignments = entries
      .flatMap((entry) => entry.assignments)
      .sort((a, b) => new Date(b.assignedAt).getTime() - new Date(a.assignedAt).getTime())

    return {
      student: {
        id: 7,
        fullName: 'Hồ Văn Tiết',
        email: 'tiet.student@wisefi.vn',
        initials: 'HT',
      },
      classes,
      recentAssignments,
    }
  },

  async getClassDetail(classId) {
    await wait(200)
    const numericId = Number(classId)
    const codes = readEnrolledCodes()
    const entry = codes
      .map((code) => MOCK_CATALOG[code])
      .find((candidate) => candidate?.classroom.id === numericId)

    if (!entry) {
      throw createMockError(404, JOIN_ERROR_CODES.CODE_NOT_FOUND, 'Classroom not found.')
    }

    return {
      classroom: buildClassroomSummary(entry),
      assignments: entry.assignments,
    }
  },

  async joinClassByCode(rawCode) {
    await wait()
    const code = normalizeJoinCode(rawCode)

    if (code === 'NET-ERROR') {
      throw createMockError(0, JOIN_ERROR_CODES.NETWORK_ERROR, 'Simulated network failure.')
    }

    if (LOCKED_CODES.has(code)) {
      throw createMockError(410, JOIN_ERROR_CODES.CLASS_LOCKED, 'Classroom is locked or expired.')
    }

    const entry = MOCK_CATALOG[code]
    if (!entry) {
      throw createMockError(404, JOIN_ERROR_CODES.CODE_NOT_FOUND, 'Class join code was not found.')
    }

    const currentCodes = readEnrolledCodes()
    if (currentCodes.includes(code)) {
      throw createMockError(409, JOIN_ERROR_CODES.ALREADY_JOINED, 'Already joined this classroom.')
    }

    writeEnrolledCodes([code, ...currentCodes])
    return { ...entry.classroom }
  },
}
