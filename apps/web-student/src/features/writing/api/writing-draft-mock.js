import { countWords } from '../lib/word-count.js'

const MOCK_DRAFTS_KEY = 'wisefi.writing.mock.drafts'

const MOCK_ASSIGNMENT_METADATA = {
  501: {
    id: 501,
    classroomId: 101,
    classroomCode: 'ENG-10A',
    classroomName: 'Tiếng Anh 10 - Lớp A',
    title: 'Unit 4: For a Better Community — Kiểm tra 30 phút',
    instructions: 'Complete all questions below.',
    prompt:
      'Write a short paragraph describing what you usually do on weekends with your friends or community and explain why you enjoy it.',
    minWords: null,
    maxWords: null,
    mode: 'exam',
    durationSeconds: 1800,
    editable: true,
    questions: [
      {
        id: 'q1',
        type: 'MULTIPLE_CHOICE',
        prompt: 'Choose the best option: She ____ to school every day.',
        topic: 'Grammar',
        points: 1,
        options: { A: 'go', B: 'goes', C: 'going', D: 'gone' },
      },
      {
        id: 'q2',
        type: 'ESSAY',
        prompt:
          'Write a short paragraph describing what you usually do on weekends with your friends or community and explain why you enjoy it.',
        topic: 'Writing',
        points: 5,
        options: {},
        minWords: null,
        maxWords: null,
      },
    ],
    sections: [],
  },
  502: {
    id: 502,
    classroomId: 101,
    classroomCode: 'ENG-10A',
    classroomName: 'Tiếng Anh 10 - Lớp A',
    title: 'Bài luyện viết: My Dream Volunteer Project',
    instructions: '',
    prompt:
      'Write a paragraph (50–120 words) about a volunteer project you would like to organize in your neighborhood.',
    minWords: 50,
    maxWords: 120,
    mode: 'practice',
    durationSeconds: null,
    editable: false,
    questions: [],
    sections: [],
  },
  503: {
    id: 503,
    classroomId: 102,
    classroomCode: 'IELTS-F1',
    classroomName: 'IELTS Foundation — Reading & Writing',
    title: 'Urban Green Spaces — Short Essay',
    instructions: '',
    prompt:
      'Discuss the benefits of urban green spaces for city residents. Write between 80 and 150 words.',
    minWords: 80,
    maxWords: 150,
    mode: 'practice',
    durationSeconds: 1200,
    editable: true,
    questions: [],
    sections: [],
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
        attemptId: null,
        attemptStatus: null,
        remainingSeconds: assignment?.mode === 'exam' ? assignment.durationSeconds : null,
        submittedAt: null,
        deadlineAt: null,
        answers: {},
        assignment,
      }
    }

    return {
      ...existing,
      assignment,
    }
  },

  async startAttempt(assignmentId) {
    const key = String(assignmentId)
    const drafts = readAllMockDrafts()
    const existing = drafts[key] || null
    const assignment = MOCK_ASSIGNMENT_METADATA[Number(assignmentId)] || null

    if (existing?.attemptStatus === 'in_progress') {
      return { ...existing, assignment }
    }

    const next = {
      draftId: existing?.draftId || null,
      assignmentId: Number(assignmentId),
      content: existing?.content || '',
      wordCount: existing?.wordCount || 0,
      version: existing?.version || 0,
      savedAt: existing?.savedAt || null,
      attemptId: existing?.attemptId || Number(assignmentId) * 100,
      attemptStatus: 'in_progress',
      remainingSeconds:
        existing?.remainingSeconds ??
        (assignment?.mode === 'exam' ? assignment.durationSeconds : null),
      submittedAt: existing?.submittedAt || null,
      deadlineAt:
        existing?.deadlineAt ||
        (assignment?.mode === 'exam' && assignment?.durationSeconds
          ? new Date(Date.now() + assignment.durationSeconds * 1000).toISOString()
          : null),
      answers: existing?.answers || {},
    }
    drafts[key] = next
    writeAllMockDrafts(drafts)
    return { ...next, assignment }
  },

  async saveDraft(assignmentId, { content, expectedVersion, answers, remainingSeconds }) {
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
      attemptId: existing?.attemptId || Number(assignmentId) * 100,
      attemptStatus: 'in_progress',
      remainingSeconds:
        typeof remainingSeconds === 'number'
          ? remainingSeconds
          : (existing?.remainingSeconds ??
            (assignment?.mode === 'exam' ? assignment.durationSeconds : null)),
      submittedAt: existing?.submittedAt || null,
      deadlineAt: existing?.deadlineAt || null,
      answers: answers || existing?.answers || {},
    }

    drafts[key] = nextDraft
    writeAllMockDrafts(drafts)

    return {
      ...nextDraft,
      assignment,
    }
  },

  async pauseAttempt(assignmentId, { remainingSeconds, answers }) {
    const key = String(assignmentId)
    const drafts = readAllMockDrafts()
    const existing = drafts[key] || {}
    const assignment = MOCK_ASSIGNMENT_METADATA[Number(assignmentId)] || null
    const next = {
      ...existing,
      assignmentId: Number(assignmentId),
      remainingSeconds:
        typeof remainingSeconds === 'number' ? remainingSeconds : existing.remainingSeconds,
      answers: answers || existing.answers || {},
    }
    drafts[key] = next
    writeAllMockDrafts(drafts)
    return { ...next, assignment }
  },

  async submitAttempt(assignmentId, { answers, content, timedOut, remainingSeconds }) {
    const key = String(assignmentId)
    const drafts = readAllMockDrafts()
    const existing = drafts[key] || {}
    const baseAssignment = MOCK_ASSIGNMENT_METADATA[Number(assignmentId)] || null
    const nowIso = new Date().toISOString()
    const nextContent = typeof content === 'string' ? content : (existing.content || '')
    const next = {
      ...existing,
      assignmentId: Number(assignmentId),
      content: nextContent,
      wordCount: countWords(nextContent),
      attemptStatus: timedOut ? 'timed_out' : 'submitted',
      remainingSeconds: timedOut ? 0 : (remainingSeconds ?? existing.remainingSeconds ?? 0),
      submittedAt: timedOut ? (existing.deadlineAt || nowIso) : nowIso,
      deadlineAt: existing.deadlineAt || null,
      answers: answers || existing.answers || {},
    }
    drafts[key] = next
    writeAllMockDrafts(drafts)
    return {
      ...next,
      assignment: baseAssignment ? { ...baseAssignment, editable: false } : null,
    }
  },
}
