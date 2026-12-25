import { useEffect, useState } from 'react'
import { proctoringTabAdapter } from './proctoring-tab-adapter.js'

export function useExamTabMonitoring({ assignmentId, attemptId, enabled }) {
  const [requiresResume, setRequiresResume] = useState(false)
  const [snapshot, setSnapshot] = useState(() =>
    proctoringTabAdapter.getSnapshot(assignmentId, attemptId),
  )

  useEffect(() => {
    if (!enabled || !assignmentId || attemptId == null) {
      setSnapshot(proctoringTabAdapter.getSnapshot(assignmentId, attemptId))
      setRequiresResume(false)
      return undefined
    }

    setRequiresResume(document.visibilityState === 'hidden')

    function syncFromDocument() {
      if (document.visibilityState === 'hidden') {
        setRequiresResume(true)
        if (proctoringTabAdapter.isMockEnabled) {
          proctoringTabAdapter.recordHidden({ assignmentId, attemptId })
        }
      } else if (proctoringTabAdapter.isMockEnabled) {
        proctoringTabAdapter.recordVisible({ assignmentId, attemptId })
      }
      const localSnapshot = proctoringTabAdapter.getSnapshot(assignmentId, attemptId)
      setSnapshot({ ...localSnapshot, enabled: true })
    }

    if (document.visibilityState === 'hidden' && proctoringTabAdapter.isMockEnabled) {
      proctoringTabAdapter.recordHidden({ assignmentId, attemptId })
    }
    const localSnapshot = proctoringTabAdapter.getSnapshot(assignmentId, attemptId)
    setSnapshot({ ...localSnapshot, enabled: true })
    document.addEventListener('visibilitychange', syncFromDocument)

    return () => document.removeEventListener('visibilitychange', syncFromDocument)
  }, [assignmentId, attemptId, enabled])

  return {
    ...snapshot,
    enabled: Boolean(enabled && assignmentId && attemptId != null),
    localLoggingEnabled: proctoringTabAdapter.isMockEnabled,
    requiresResume,
    resume: () => setRequiresResume(false),
  }
}
