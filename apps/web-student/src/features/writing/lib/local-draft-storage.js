const DRAFT_KEY_PREFIX = 'wisefi.writing.draft'

function buildDraftKey(studentId, assignmentId) {
  const normalizedStudent = studentId ?? 'anonymous'
  return `${DRAFT_KEY_PREFIX}.${normalizedStudent}.${assignmentId}`
}

function getStorage() {
  if (typeof window === 'undefined') return null
  try {
    return window.localStorage
  } catch {
    return null
  }
}

export function readLocalDraft(studentId, assignmentId) {
  const storage = getStorage()
  if (!storage || !assignmentId) return null
  try {
    const raw = storage.getItem(buildDraftKey(studentId, assignmentId))
    if (!raw) return null
    const parsed = JSON.parse(raw)
    if (!parsed || typeof parsed.content !== 'string') {
      return null
    }
    return {
      content: parsed.content,
      answers: parsed.answers && typeof parsed.answers === 'object' ? parsed.answers : null,
      baseVersion: typeof parsed.baseVersion === 'number' ? parsed.baseVersion : 0,
      updatedAt: typeof parsed.updatedAt === 'string' ? parsed.updatedAt : null,
      synced: Boolean(parsed.synced),
    }
  } catch {
    return null
  }
}

export function writeLocalDraft(
  studentId,
  assignmentId,
  { content, answers = null, baseVersion = 0, synced = false },
) {
  const storage = getStorage()
  if (!storage || !assignmentId) return
  try {
    const payload = {
      content: typeof content === 'string' ? content : '',
      answers: answers && typeof answers === 'object' ? answers : null,
      baseVersion: typeof baseVersion === 'number' ? baseVersion : 0,
      updatedAt: new Date().toISOString(),
      synced: Boolean(synced),
    }
    storage.setItem(buildDraftKey(studentId, assignmentId), JSON.stringify(payload))
  } catch {
    // Ignore storage quota or private browsing errors so typing is never blocked.
  }
}

export function markLocalDraftSynced(studentId, assignmentId, { content, answers = null, version }) {
  writeLocalDraft(studentId, assignmentId, {
    content,
    answers,
    baseVersion: version,
    synced: true,
  })
}

export function clearLocalDraft(studentId, assignmentId) {
  const storage = getStorage()
  if (!storage || !assignmentId) return
  try {
    storage.removeItem(buildDraftKey(studentId, assignmentId))
  } catch {
    // Ignore storage errors.
  }
}

export function serializeAnswers(answers) {
  if (!answers || typeof answers !== 'object') return '{}'
  const keys = Object.keys(answers)
    .filter((key) => answers[key] != null && String(answers[key]) !== '')
    .sort()
  const sorted = {}
  for (const key of keys) {
    sorted[key] = String(answers[key])
  }
  return JSON.stringify(sorted)
}

/**
 * Reconcile server draft/answers with local recovery copy safely:
 * - Never overwrite a newer server version with an older local copy.
 * - Restore unsynchronized local content/answers only when baseVersion >= serverVersion.
 */
export function reconcileDraft({ serverDraft, localDraft }) {
  const serverVersion = typeof serverDraft?.version === 'number' ? serverDraft.version : 0
  const serverContent = typeof serverDraft?.content === 'string' ? serverDraft.content : ''
  const serverAnswers =
    serverDraft?.answers && typeof serverDraft.answers === 'object' ? serverDraft.answers : {}
  const serverSavedAt = serverDraft?.savedAt || null

  const hasLocalChanges =
    localDraft &&
    !localDraft.synced &&
    (localDraft.baseVersion ?? 0) >= serverVersion &&
    (localDraft.content !== serverContent ||
      (localDraft.answers != null &&
        serializeAnswers(localDraft.answers) !== serializeAnswers(serverAnswers)))

  if (hasLocalChanges) {
    return {
      content: typeof localDraft.content === 'string' ? localDraft.content : serverContent,
      answers: localDraft.answers ? { ...serverAnswers, ...localDraft.answers } : serverAnswers,
      version: serverVersion,
      savedAt: serverSavedAt,
      lastSavedContent: serverContent,
      lastSavedAnswers: serverAnswers,
      restoredFromLocal: true,
      hasUnsavedChanges: true,
    }
  }

  return {
    content: serverContent,
    answers: serverAnswers,
    version: serverVersion,
    savedAt: serverSavedAt,
    lastSavedContent: serverContent,
    lastSavedAnswers: serverAnswers,
    restoredFromLocal: false,
    hasUnsavedChanges: false,
  }
}
