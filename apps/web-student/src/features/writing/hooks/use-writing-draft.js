import { useCallback, useEffect, useRef, useState } from 'react'
import { writingDraftApi } from '../api/writing-draft-api.js'
import { proctoringApi } from '../../proctoring/proctoring-api.js'
import {
  clearLocalDraft,
  markLocalDraftSynced,
  readLocalDraft,
  reconcileDraft,
  serializeAnswers,
  writeLocalDraft,
} from '../lib/local-draft-storage.js'
import { countWords } from '../lib/word-count.js'

export const AUTOSAVE_INTERVAL_MS = 30_000

export const SAVE_STATES = {
  NOT_SAVED: 'not_saved',
  SAVING: 'saving',
  SAVED: 'saved',
  ERROR: 'error',
  OFFLINE: 'offline',
}

export function formatSavedTime(iso) {
  if (!iso) return ''
  try {
    return new Intl.DateTimeFormat('en-GB', {
      hour: '2-digit',
      minute: '2-digit',
      second: '2-digit',
      hour12: false,
    }).format(new Date(iso))
  } catch {
    return ''
  }
}

export function formatRemainingTime(totalSeconds) {
  if (typeof totalSeconds !== 'number' || !Number.isFinite(totalSeconds) || totalSeconds < 0) {
    return ''
  }
  const clamped = Math.max(0, Math.floor(totalSeconds))
  const hours = Math.floor(clamped / 3600)
  const minutes = Math.floor((clamped % 3600) / 60)
  const seconds = clamped % 60
  const pad = (n) => String(n).padStart(2, '0')
  if (hours > 0) {
    return `${pad(hours)}:${pad(minutes)}:${pad(seconds)}`
  }
  return `${pad(minutes)}:${pad(seconds)}`
}

export function useWritingDraft({
  assignmentId,
  studentId,
  api = writingDraftApi,
  autosaveIntervalMs = AUTOSAVE_INTERVAL_MS,
  onUnauthorized,
  onAttemptStarted,
  onSubmitted,
}) {
  const [content, setContent] = useState('')
  const [answers, setAnswers] = useState({})
  const [saveState, setSaveState] = useState(SAVE_STATES.NOT_SAVED)
  const [savedAt, setSavedAt] = useState(null)
  const [version, setVersion] = useState(0)
  const [remainingSeconds, setRemainingSeconds] = useState(null)
  const [attemptStatus, setAttemptStatus] = useState(null)
  const [loading, setLoading] = useState(true)
  const [loadError, setLoadError] = useState(null)
  const [submitting, setSubmitting] = useState(false)
  const [submitError, setSubmitError] = useState(null)
  const [timeExpired, setTimeExpired] = useState(false)
  const [submittedAt, setSubmittedAt] = useState(null)
  const [deadlineAt, setDeadlineAt] = useState(null)
  const [serverAssignment, setServerAssignment] = useState(null)
  const [editable, setEditable] = useState(true)
  const [restoredFromLocal, setRestoredFromLocal] = useState(false)

  const latestContentRef = useRef('')
  const latestAnswersRef = useRef({})
  const lastSavedContentRef = useRef('')
  const lastSavedAnswersJsonRef = useRef('{}')
  const versionRef = useRef(0)
  const remainingSecondsRef = useRef(null)
  const targetEndTimeMsRef = useRef(null)
  const debounceSaveTimerRef = useRef(null)
  const modeRef = useRef('practice')
  const inFlightRef = useRef(false)
  const submittingRef = useRef(false)
  const editableRef = useRef(true)
  const pausedRef = useRef(false)
  const mountedRef = useRef(true)
  const attemptIdRef = useRef(null)

  useEffect(() => {
    mountedRef.current = true
    return () => {
      mountedRef.current = false
    }
  }, [])

  const hasUnsavedChangesNow = useCallback(() => {
    return (
      latestContentRef.current !== lastSavedContentRef.current ||
      serializeAnswers(latestAnswersRef.current) !== lastSavedAnswersJsonRef.current
    )
  }, [])

  const loadDraft = useCallback(async () => {
    if (!assignmentId) return
    setLoading(true)
    setLoadError(null)
    try {
      let serverDraft = await api.getDraft(assignmentId)
      if (!mountedRef.current) return
      attemptIdRef.current = serverDraft?.attemptId ?? null

      const canEdit = serverDraft?.assignment ? serverDraft.assignment.editable !== false : true
      if (canEdit && serverDraft?.assignment) {
        serverDraft = await api.startAttempt(assignmentId)
        if (!mountedRef.current) return
        attemptIdRef.current = serverDraft?.attemptId ?? null
        onAttemptStarted?.(serverDraft)
      }

      const localDraft = readLocalDraft(studentId, assignmentId)
      const reconciled = reconcileDraft({ serverDraft, localDraft })

      latestContentRef.current = reconciled.content
      latestAnswersRef.current = reconciled.answers
      lastSavedContentRef.current = reconciled.lastSavedContent
      lastSavedAnswersJsonRef.current = serializeAnswers(reconciled.lastSavedAnswers)
      versionRef.current = reconciled.version

      const nextEditable = serverDraft?.assignment ? serverDraft.assignment.editable !== false : true
      const nextMode = serverDraft?.assignment?.mode || 'practice'
      const nextRemaining =
        typeof serverDraft?.remainingSeconds === 'number' ? serverDraft.remainingSeconds : null

      editableRef.current = nextEditable
      modeRef.current = nextMode
      remainingSecondsRef.current = nextRemaining
      targetEndTimeMsRef.current =
        nextEditable && nextMode === 'exam' && nextRemaining != null
          ? Date.now() + nextRemaining * 1000
          : null
      pausedRef.current = typeof document !== 'undefined' && document.hidden === true

      setContent(reconciled.content)
      setAnswers(reconciled.answers)
      setVersion(reconciled.version)
      setSavedAt(reconciled.savedAt)
      setRemainingSeconds(nextRemaining)
      setAttemptStatus(serverDraft?.attemptStatus || null)
      setSubmittedAt(serverDraft?.submittedAt || null)
      setDeadlineAt(serverDraft?.deadlineAt || null)
      setTimeExpired(false)
      setSubmitError(null)
      setServerAssignment(serverDraft?.assignment || null)
      setEditable(nextEditable)
      setRestoredFromLocal(reconciled.restoredFromLocal)

      if (reconciled.savedAt && !reconciled.hasUnsavedChanges) {
        setSaveState(SAVE_STATES.SAVED)
      } else if (typeof navigator !== 'undefined' && navigator.onLine === false) {
        setSaveState(SAVE_STATES.OFFLINE)
      } else {
        setSaveState(SAVE_STATES.NOT_SAVED)
      }
    } catch (error) {
      if (!mountedRef.current) return
      if (error?.status === 401) {
        await onUnauthorized?.()
        return
      }
      setLoadError(error)
    } finally {
      if (mountedRef.current) {
        setLoading(false)
      }
    }
  }, [api, assignmentId, onAttemptStarted, onUnauthorized, studentId])

  useEffect(() => {
    loadDraft()
  }, [loadDraft])

  const saveNow = useCallback(async () => {
    if (!assignmentId || !editableRef.current || inFlightRef.current) {
      return false
    }

    if (typeof navigator !== 'undefined' && navigator.onLine === false) {
      setSaveState(SAVE_STATES.OFFLINE)
      return false
    }

    if (!hasUnsavedChangesNow()) {
      return true
    }

    const snapshotContent = latestContentRef.current
    const snapshotAnswers = { ...latestAnswersRef.current }
    const snapshotAnswersJson = serializeAnswers(snapshotAnswers)

    inFlightRef.current = true
    setSaveState(SAVE_STATES.SAVING)

    try {
      const response = await api.saveDraft(assignmentId, {
        content: snapshotContent,
        expectedVersion: versionRef.current,
        answers: snapshotAnswers,
        remainingSeconds: remainingSecondsRef.current,
      })

      if (!mountedRef.current) return false

      const nextVersion = typeof response?.version === 'number' ? response.version : versionRef.current + 1
      versionRef.current = nextVersion
      lastSavedContentRef.current = snapshotContent
      lastSavedAnswersJsonRef.current = snapshotAnswersJson
      setVersion(nextVersion)
      setSavedAt(response?.savedAt || null)
      setAttemptStatus(response?.attemptStatus || null)
      setRestoredFromLocal(false)

      if (
        latestContentRef.current === snapshotContent &&
        serializeAnswers(latestAnswersRef.current) === snapshotAnswersJson
      ) {
        markLocalDraftSynced(studentId, assignmentId, {
          content: snapshotContent,
          answers: snapshotAnswers,
          version: nextVersion,
        })
      } else {
        writeLocalDraft(studentId, assignmentId, {
          content: latestContentRef.current,
          answers: latestAnswersRef.current,
          baseVersion: nextVersion,
          synced: false,
        })
      }
      setSaveState(SAVE_STATES.SAVED)
      return true
    } catch (error) {
      if (!mountedRef.current) return false
      if (error?.status === 401) {
        await onUnauthorized?.()
        return false
      }
      if (error?.status === 409 && error?.errorCode === 'SUBMISSION_FINALIZED') {
        editableRef.current = false
        setEditable(false)
      }
      if (typeof navigator !== 'undefined' && navigator.onLine === false) {
        setSaveState(SAVE_STATES.OFFLINE)
      } else {
        setSaveState(SAVE_STATES.ERROR)
      }
      return false
    } finally {
      inFlightRef.current = false
    }
  }, [api, assignmentId, hasUnsavedChangesNow, onUnauthorized, studentId])

  const clearSubmitError = useCallback(() => {
    setSubmitError(null)
  }, [])

  const submitNow = useCallback(
    async ({ timedOut = false, contentSnapshot } = {}) => {
      if (!assignmentId || submittingRef.current) {
        return false
      }
      if (!editableRef.current && !timedOut) {
        return false
      }
      if (debounceSaveTimerRef.current) {
        clearTimeout(debounceSaveTimerRef.current)
        debounceSaveTimerRef.current = null
      }
      submittingRef.current = true
      setSubmitting(true)
      setSubmitError(null)
      try {
        if (modeRef.current === 'exam' && attemptIdRef.current != null) {
          const logsSaved = await proctoringApi.flushBeforeSubmission(attemptIdRef.current, {
            retryFailed: !timedOut,
          })
          if (!logsSaved && !timedOut) {
            throw new Error('Chưa gửi được log giám sát. Vui lòng kiểm tra kết nối rồi nộp lại.')
          }
        }
        const finalRemaining = timedOut ? 0 : remainingSecondsRef.current
        const response = await api.submitAttempt(assignmentId, {
          answers: latestAnswersRef.current,
          content: contentSnapshot ?? latestContentRef.current,
          timedOut,
          remainingSeconds: finalRemaining,
        })
        if (!mountedRef.current) return true
        editableRef.current = false
        setEditable(false)
        setTimeExpired(false)
        setAttemptStatus(response?.attemptStatus || (timedOut ? 'timed_out' : 'submitted'))
        setSubmittedAt(response?.submittedAt || null)
        setDeadlineAt(response?.deadlineAt || null)
        if (typeof response?.remainingSeconds === 'number') {
          remainingSecondsRef.current = response.remainingSeconds
          setRemainingSeconds(response.remainingSeconds)
        }
        clearLocalDraft(studentId, assignmentId)
        onSubmitted?.(response)
        return true
      } catch (error) {
        if (!mountedRef.current) return false
        if (error?.status === 401) {
          await onUnauthorized?.()
          return false
        }
        if (error?.status === 409 && error?.errorCode === 'SUBMISSION_FINALIZED') {
          editableRef.current = false
          setEditable(false)
        }
        setSubmitError(error?.detail || error?.message || 'Không thể nộp bài. Vui lòng thử lại.')
        return false
      } finally {
        submittingRef.current = false
        if (mountedRef.current) {
          setSubmitting(false)
        }
      }
    },
    [api, assignmentId, onSubmitted, onUnauthorized, studentId],
  )

  const persistLocalSnapshot = useCallback(
    (nextContent, nextAnswers) => {
      const synced =
        nextContent === lastSavedContentRef.current &&
        serializeAnswers(nextAnswers) === lastSavedAnswersJsonRef.current
      writeLocalDraft(studentId, assignmentId, {
        content: nextContent,
        answers: nextAnswers,
        baseVersion: versionRef.current,
        synced,
      })
      if (typeof navigator !== 'undefined' && navigator.onLine === false) {
        setSaveState(SAVE_STATES.OFFLINE)
      }
    },
    [assignmentId, studentId],
  )

  const scheduleDebouncedSave = useCallback(() => {
    if (debounceSaveTimerRef.current) {
      clearTimeout(debounceSaveTimerRef.current)
    }
    debounceSaveTimerRef.current = setTimeout(() => {
      if (editableRef.current && hasUnsavedChangesNow()) {
        void saveNow()
      }
    }, 2000)
  }, [hasUnsavedChangesNow, saveNow])

  useEffect(() => {
    return () => {
      if (debounceSaveTimerRef.current) {
        clearTimeout(debounceSaveTimerRef.current)
      }
    }
  }, [])

  const onChangeContent = useCallback(
    (nextContent) => {
      if (!editableRef.current) return
      latestContentRef.current = nextContent
      setContent(nextContent)
      persistLocalSnapshot(nextContent, latestAnswersRef.current)
      scheduleDebouncedSave()
    },
    [persistLocalSnapshot, scheduleDebouncedSave],
  )

  const onChangeAnswer = useCallback(
    (questionId, value) => {
      if (!editableRef.current) return
      const nextAnswers = { ...latestAnswersRef.current, [questionId]: value }
      latestAnswersRef.current = nextAnswers
      setAnswers(nextAnswers)
      persistLocalSnapshot(latestContentRef.current, nextAnswers)
      scheduleDebouncedSave()
    },
    [persistLocalSnapshot, scheduleDebouncedSave],
  )

  // 30-second background auto-save when content or answers changed
  useEffect(() => {
    if (loading || loadError || !editable) {
      return undefined
    }

    const intervalId = setInterval(() => {
      if (hasUnsavedChangesNow()) {
        void saveNow()
      }
    }, autosaveIntervalMs)

    return () => clearInterval(intervalId)
  }, [autosaveIntervalMs, editable, hasUnsavedChangesNow, loadError, loading, saveNow])

  // Real-time countdown timer for exam mode anchored to wall-clock deadline
  useEffect(() => {
    if (
      loading ||
      loadError ||
      !editable ||
      modeRef.current !== 'exam' ||
      remainingSecondsRef.current == null
    ) {
      return undefined
    }

    if (targetEndTimeMsRef.current == null) {
      targetEndTimeMsRef.current = Date.now() + remainingSecondsRef.current * 1000
    }

    const tickId = setInterval(() => {
      if (!editableRef.current || targetEndTimeMsRef.current == null) {
        return
      }
      const next = Math.max(0, Math.round((targetEndTimeMsRef.current - Date.now()) / 1000))
      if (next !== remainingSecondsRef.current) {
        remainingSecondsRef.current = next
        setRemainingSeconds(next)
      }
      if (next === 0) {
        editableRef.current = false
        setEditable(false)
        setTimeExpired(true)
      }
    }, 1000)

    return () => clearInterval(tickId)
  }, [editable, loadError, loading])

  // Pause & checkpoint remainingSeconds + answers when leaving, hiding tab, or unmounting
  useEffect(() => {
    if (loading || loadError || !editable || !assignmentId) {
      return undefined
    }

    const checkpointPause = () => {
      if (!editableRef.current || modeRef.current !== 'exam') return
      void api
        .pauseAttempt(
          assignmentId,
          {
            remainingSeconds: remainingSecondsRef.current,
            answers: latestAnswersRef.current,
          },
          { keepalive: true },
        )
        .catch(() => {})
    }

    const handleVisibilityChange = () => {
      if (document.hidden) {
        pausedRef.current = true
        checkpointPause()
      } else {
        pausedRef.current = false
      }
    }

    const handlePageHide = () => {
      pausedRef.current = true
      checkpointPause()
    }

    document.addEventListener('visibilitychange', handleVisibilityChange)
    window.addEventListener('pagehide', handlePageHide)

    return () => {
      document.removeEventListener('visibilitychange', handleVisibilityChange)
      window.removeEventListener('pagehide', handlePageHide)
      checkpointPause()
    }
  }, [api, assignmentId, editable, loadError, loading])

  useEffect(() => {
    if (typeof window === 'undefined') return undefined

    const handleOnline = () => {
      if (hasUnsavedChangesNow() && editableRef.current) {
        void saveNow()
      } else if (savedAt) {
        setSaveState(SAVE_STATES.SAVED)
      } else {
        setSaveState(SAVE_STATES.NOT_SAVED)
      }
    }

    const handleOffline = () => {
      setSaveState(SAVE_STATES.OFFLINE)
    }

    window.addEventListener('online', handleOnline)
    window.addEventListener('offline', handleOffline)
    return () => {
      window.removeEventListener('online', handleOnline)
      window.removeEventListener('offline', handleOffline)
    }
  }, [hasUnsavedChangesNow, saveNow, savedAt])

  const wordCount = countWords(content)
  const hasUnsavedChanges =
    content !== lastSavedContentRef.current ||
    serializeAnswers(answers) !== lastSavedAnswersJsonRef.current

  return {
    content,
    answers,
    wordCount,
    saveState,
    savedAt,
    version,
    remainingSeconds,
    attemptStatus,
    submittedAt,
    deadlineAt,
    timeExpired,
    loading,
    loadError,
    submitting,
    submitError,
    clearSubmitError,
    serverAssignment,
    editable,
    restoredFromLocal,
    hasUnsavedChanges,
    onChangeContent,
    onChangeAnswer,
    saveNow,
    submitNow,
    reloadDraft: loadDraft,
  }
}
