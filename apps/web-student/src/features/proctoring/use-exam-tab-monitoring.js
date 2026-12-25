import { useEffect, useState } from 'react'
import { proctoringTabAdapter } from './proctoring-tab-adapter.js'

export function useExamTabMonitoring({ assignmentId, attemptId, enabled, recordEvents = true }) {
  const [requiresResume, setRequiresResume] = useState(false)
  const [resumeError, setResumeError] = useState('')
  const [snapshot, setSnapshot] = useState(() =>
    recordEvents
      ? proctoringTabAdapter.getSnapshot(assignmentId, attemptId)
      : { enabled: false, eventCount: 0, isTabHidden: false },
  )

  function getSnapshot() {
    return recordEvents
      ? proctoringTabAdapter.getSnapshot(assignmentId, attemptId)
      : { enabled: false, eventCount: 0, isTabHidden: false }
  }

  useEffect(() => {
    if (!enabled || !assignmentId || attemptId == null) {
      setSnapshot(getSnapshot())
      setRequiresResume(false)
      setResumeError('')
      return undefined
    }

    setRequiresResume(document.visibilityState === 'hidden' || !document.fullscreenElement)

    function requireResume() {
      setRequiresResume(true)
      setResumeError('')
    }

    function syncFromDocument() {
      if (document.visibilityState === 'hidden') {
        requireResume()
        if (recordEvents && proctoringTabAdapter.isMockEnabled) {
          proctoringTabAdapter.recordHidden({ assignmentId, attemptId })
        }
      } else if (recordEvents && proctoringTabAdapter.isMockEnabled) {
        proctoringTabAdapter.recordVisible({ assignmentId, attemptId })
      }
      const localSnapshot = getSnapshot()
      setSnapshot({ ...localSnapshot, enabled: true })
    }

    function syncFromFullscreen() {
      if (!document.fullscreenElement) requireResume()
    }

    if (
      document.visibilityState === 'hidden' &&
      recordEvents &&
      proctoringTabAdapter.isMockEnabled
    ) {
      proctoringTabAdapter.recordHidden({ assignmentId, attemptId })
    }
    const localSnapshot = getSnapshot()
    setSnapshot({ ...localSnapshot, enabled: true })
    document.addEventListener('visibilitychange', syncFromDocument)
    document.addEventListener('fullscreenchange', syncFromFullscreen)
    window.addEventListener('blur', requireResume)

    return () => {
      document.removeEventListener('visibilitychange', syncFromDocument)
      document.removeEventListener('fullscreenchange', syncFromFullscreen)
      window.removeEventListener('blur', requireResume)
    }
  }, [assignmentId, attemptId, enabled, recordEvents])

  async function resume() {
    setResumeError('')
    if (!document.fullscreenElement) {
      const fullscreenTarget = document.documentElement
      if (typeof fullscreenTarget?.requestFullscreen !== 'function') {
        setResumeError('Trình duyệt này không hỗ trợ chế độ toàn màn hình.')
        return
      }
      try {
        await fullscreenTarget.requestFullscreen()
      } catch {
        setResumeError('Chưa thể bật toàn màn hình. Hãy thử lại để tiếp tục làm bài.')
        return
      }
    }
    setRequiresResume(false)
  }

  return {
    ...snapshot,
    enabled: Boolean(enabled && assignmentId && attemptId != null),
    eventRecordingRequested: Boolean(recordEvents),
    localLoggingEnabled: Boolean(recordEvents && proctoringTabAdapter.isMockEnabled),
    requiresResume,
    resumeError,
    resume,
  }
}
