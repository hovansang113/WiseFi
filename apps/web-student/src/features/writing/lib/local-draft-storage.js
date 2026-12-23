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
      baseVersion: typeof parsed.baseVersion === 'number' ? parsed.baseVersion : 0,
      updatedAt: typeof parsed.updatedAt === 'string' ? parsed.updatedAt : null,
      synced: Boolean(parsed.synced),
    }
  } catch {
    return null
  }
}

export function writeLocalDraft(studentId, assignmentId, { content, baseVersion = 0, synced = false }) {
  const storage = getStorage()
  if (!storage || !assignmentId) return
  try {
    const payload = {
      content: typeof content === 'string' ? content : '',
      baseVersion: typeof baseVersion === 'number' ? baseVersion : 0,
      updatedAt: new Date().toISOString(),
      synced: Boolean(synced),
    }
    storage.setItem(buildDraftKey(studentId, assignmentId), JSON.stringify(payload))
  } catch {
    // Ignore storage quota or private browsing errors so typing is never blocked.
  }
}

export function markLocalDraftSynced(studentId, assignmentId, { content, version }) {
  writeLocalDraft(studentId, assignmentId, {
    content,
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

/**
 * Reconcile server draft with local recovery copy safely:
 * - Never overwrite a newer server version with an older local copy.
 * - Restore unsynchronized local content only when its baseVersion >= serverVersion.
 */
export function reconcileDraft({ serverDraft, localDraft }) {
  const serverVersion = typeof serverDraft?.version === 'number' ? serverDraft.version : 0
  const serverContent = typeof serverDraft?.content === 'string' ? serverDraft.content : ''
  const serverSavedAt = serverDraft?.savedAt || null

  if (
    localDraft &&
    !localDraft.synced &&
    typeof localDraft.content === 'string' &&
    (localDraft.baseVersion ?? 0) >= serverVersion &&
    localDraft.content !== serverContent
  ) {
    return {
      content: localDraft.content,
      version: serverVersion,
      savedAt: serverSavedAt,
      lastSavedContent: serverContent,
      restoredFromLocal: true,
      hasUnsavedChanges: true,
    }
  }

  return {
    content: serverContent,
    version: serverVersion,
    savedAt: serverSavedAt,
    lastSavedContent: serverContent,
    restoredFromLocal: false,
    hasUnsavedChanges: false,
  }
}
