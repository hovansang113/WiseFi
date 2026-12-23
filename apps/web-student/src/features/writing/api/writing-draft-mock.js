import { countWords } from '../lib/word-count.js'

const MOCK_DRAFTS_KEY = 'wisefi.writing.mock.drafts'

const MOCK_ASSIGNMENT_METADATA = {
  501: {
    id: 501,
    classroomId: 101,
    classroomCode: 'ENG-10A',
    classroomName: 'Tiếng Anh 10 - Lớp A',
    title: 'Unit 4: For a Better Community — Kiểm tra 30 phút',
    prompt:
      'Write a short paragraph (20–60 words) describing what you usually do on weekends with your friends or community and explain why you enjoy it.',
    minWords: 20,
    maxWords: 60,
    mode: 'exam',
    durationSeconds: 1800,
    editable: true,
  },
  502: {
    id: 502,
    classroomId: 101,
    classroomCode: 'ENG-10A',
    classroomName: 'Tiếng Anh 10 - Lớp A',
    title: 'Bài luyện viết: My Dream Volunteer Project',
    prompt:
      'Write a paragraph (50–120 words) about a volunteer project you would like to organize in your neighborhood.',
    minWords: 50,
    maxWords: 120,
    mode: 'practice',
    durationSeconds: null,
    editable: false,
  },
  503: {
    id: 503,
    classroomId: 102,
    classroomCode: 'IELTS-F1',
    classroomName: 'IELTS Foundation — Reading & Writing',
    title: 'Urban Green Spaces — Short Essay',
    prompt:
      'Discuss the benefits of urban green spaces for city residents. Write between 80 and 150 words.',
    minWords: 80,
    maxWords: 150,
    mode: 'practice',
    durationSeconds: 1200,
    editable: true,
  },
}

function readAllMockDrafts() {
  if (typeof window === 'undefined') return {}
  try {
    const raw = window.sessionStorage.getItem(MOCK_DRAFTS_KEY)
    return raw ? JSON.parse(raw) : {}
  } catch {
    return {}
  }
}

function writeAllMockDrafts(drafts) {
  if (typeof window === 'undefined') return
  try {
    window.sessionStorage.setItem(MOCK_DRAFTS_KEY, JSON.stringify(drafts))
  } catch {
    // Ignore storage errors in mock mode.
  }
}

export const writingDraftMockAdapter = {
  async getDraft(assignmentId) {
    const key = String(assignmentId)
    const drafts = readAllMockDrafts()
    const existing = drafts[key] || null
    const assignment = MOCK_ASSIGNMENT_METADATA[Number(assignmentId)] || null

    if (!existing) {
      return {
        draftId: null,
        assignmentId: Number(assignmentId),
        content: '',
        wordCount: 0,
        version: 0,
        savedAt: null,
        assignment,
      }
    }

    return {
      ...existing,
      assignment,
    }
  },

  async saveDraft(assignmentId, { content, expectedVersion }) {
    const key = String(assignmentId)
    const drafts = readAllMockDrafts()
    const existing = drafts[key] || null
    const currentVersion = existing ? existing.version : 0

    if (typeof expectedVersion === 'number' && expectedVersion !== currentVersion) {
      const error = new Error('Draft version conflict.')
      error.status = 409
      error.errorCode = 'VERSION_CONFLICT'
      throw error
    }

    const assignment = MOCK_ASSIGNMENT_METADATA[Number(assignmentId)] || null
    if (assignment && !assignment.editable) {
      const error = new Error('Assignment is already finalized.')
      error.status = 409
      error.errorCode = 'SUBMISSION_FINALIZED'
      throw error
    }

    const nextDraft = {
      draftId: existing?.draftId || Number(assignmentId) * 10,
      assignmentId: Number(assignmentId),
      content,
      wordCount: countWords(content),
      version: currentVersion + 1,
      savedAt: new Date().toISOString(),
    }

    drafts[key] = nextDraft
    writeAllMockDrafts(drafts)

    return {
      ...nextDraft,
      assignment,
    }
  },
}
