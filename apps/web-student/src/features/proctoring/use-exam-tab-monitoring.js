import { useEffect, useState } from 'react'
import { proctoringTabAdapter } from './proctoring-tab-adapter.js'

export function useExamTabMonitoring({ assignmentId, attemptId, enabled }) {
  const [snapshot, setSnapshot] = useState(() =>
    proctoringTabAdapter.getSnapshot(assignmentId, attemptId),
  )

  useEffect(() => {
    if (!enabled || !proctoringTabAdapter.isMockEnabled || !assignmentId || attemptId == null) {
      setSnapshot(proctoringTabAdapter.getSnapshot(assignmentId, attemptId))
      return undefined
    }

    function syncFromDocument() {
      if (document.visibilityState === 'hidden') {
        proctoringTabAdapter.recordHidden({ assignmentId, attemptId })
      } else {
        proctoringTabAdapter.recordVisible({ assignmentId, attemptId })
      }
      setSnapshot(proctoringTabAdapter.getSnapshot(assignmentId, attemptId))
    }

    if (document.visibilityState === 'hidden') {
      proctoringTabAdapter.recordHidden({ assignmentId, attemptId })
    }
    setSnapshot(proctoringTabAdapter.getSnapshot(assignmentId, attemptId))
    document.addEventListener('visibilitychange', syncFromDocument)

    return () => document.removeEventListener('visibilitychange', syncFromDocument)
  }, [assignmentId, attemptId, enabled])

  return snapshot
}
