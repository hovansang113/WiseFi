import { useCallback, useEffect, useRef, useState } from 'react'
import { writingDraftApi } from '../api/writing-draft-api.js'
import {
  markLocalDraftSynced,
  readLocalDraft,
  reconcileDraft,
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

export function useWritingDraft({
  assignmentId,
  studentId,
  api = writingDraftApi,
  autosaveIntervalMs = AUTOSAVE_INTERVAL_MS,
  onUnauthorized,
}) {
  const [content, setContent] = useState('')
  const [saveState, setSaveState] = useState(SAVE_STATES.NOT_SAVED)
  const [savedAt, setSavedAt] = useState(null)
  const [version, setVersion] = useState(0)
  const [loading, setLoading] = useState(true)
  const [loadError, setLoadError] = useState(null)
  const [serverAssignment, setServerAssignment] = useState(null)
  const [editable, setEditable] = useState(true)
  const [restoredFromLocal, setRestoredFromLocal] = useState(false)

  const latestContentRef = useRef('')
  const lastSavedContentRef = useRef('')
  const versionRef = useRef(0)
  const inFlightRef = useRef(false)
  const editableRef = useRef(true)
  const mountedRef = useRef(true)

  useEffect(() => {
    mountedRef.current = true
    return () => {
      mountedRef.current = false
    }
  }, [])

  const loadDraft = useCallback(async () => {
    if (!assignmentId) return
    setLoading(true)
    setLoadError(null)
    try {
      const serverDraft = await api.getDraft(assignmentId)
      if (!mountedRef.current) return

      const localDraft = readLocalDraft(studentId, assignmentId)
      const reconciled = reconcileDraft({ serverDraft, localDraft })

      latestContentRef.current = reconciled.content
      lastSavedContentRef.current = reconciled.lastSavedContent
      versionRef.current = reconciled.version

      const canEdit = serverDraft?.assignment ? serverDraft.assignment.editable !== false : true
      editableRef.current = canEdit

      setContent(reconciled.content)
      setVersion(reconciled.version)
      setSavedAt(reconciled.savedAt)
      setServerAssignment(serverDraft?.assignment || null)
      setEditable(canEdit)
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
  }, [api, assignmentId, onUnauthorized, studentId])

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

    const snapshotContent = latestContentRef.current
    if (snapshotContent === lastSavedContentRef.current) {
      return true
    }

    inFlightRef.current = true
    setSaveState(SAVE_STATES.SAVING)

    try {
      const response = await api.saveDraft(assignmentId, {
        content: snapshotContent,
        expectedVersion: versionRef.current,
      })

      if (!mountedRef.current) return false

      const nextVersion = typeof response?.version === 'number' ? response.version : versionRef.current + 1
      versionRef.current = nextVersion
      lastSavedContentRef.current = snapshotContent
      setVersion(nextVersion)
      setSavedAt(response?.savedAt || null)
      setRestoredFromLocal(false)

      if (latestContentRef.current === snapshotContent) {
        markLocalDraftSynced(studentId, assignmentId, {
          content: snapshotContent,
          version: nextVersion,
        })
        setSaveState(SAVE_STATES.SAVED)
      } else {
        // Student kept typing during the request; keep local draft unsynced for the next cycle.
        writeLocalDraft(studentId, assignmentId, {
          content: latestContentRef.current,
          baseVersion: nextVersion,
          synced: false,
        })
        setSaveState(SAVE_STATES.SAVED)
      }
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
  }, [api, assignmentId, onUnauthorized, studentId])

  const onChangeContent = useCallback(
    (nextContent) => {
      if (!editableRef.current) return
      latestContentRef.current = nextContent
      setContent(nextContent)

      writeLocalDraft(studentId, assignmentId, {
        content: nextContent,
        baseVersion: versionRef.current,
        synced: nextContent === lastSavedContentRef.current,
      })

      if (typeof navigator !== 'undefined' && navigator.onLine === false) {
        setSaveState(SAVE_STATES.OFFLINE)
      }
    },
    [assignmentId, studentId],
  )

  useEffect(() => {
    if (loading || loadError || !editable) {
      return undefined
    }

    const intervalId = setInterval(() => {
      if (latestContentRef.current !== lastSavedContentRef.current) {
        void saveNow()
      }
    }, autosaveIntervalMs)

    return () => clearInterval(intervalId)
  }, [autosaveIntervalMs, editable, loadError, loading, saveNow])

  useEffect(() => {
    if (typeof window === 'undefined') return undefined

    const handleOnline = () => {
      if (latestContentRef.current !== lastSavedContentRef.current && editableRef.current) {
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
  }, [saveNow, savedAt])

  const wordCount = countWords(content)
  const hasUnsavedChanges = content !== lastSavedContentRef.current

  return {
    content,
    wordCount,
    saveState,
    savedAt,
    version,
    loading,
    loadError,
    serverAssignment,
    editable,
    restoredFromLocal,
    hasUnsavedChanges,
    onChangeContent,
    saveNow,
    reloadDraft: loadDraft,
  }
}
