import { useEffect, useState } from 'react'
import { proctoringTabAdapter } from './proctoring-tab-adapter.js'
import { recordFocusTransition, recordFullscreenTransition, recordTabVisibilityTransition } from './proctoring-tab-events.js'

export function useExamTabMonitoring({ assignmentId, attemptId, enabled, recordEvents = true, requireFullscreen = false }) {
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

    setRequiresResume(
      (recordEvents && document.visibilityState === 'hidden') || (requireFullscreen && !document.fullscreenElement),
    )
    let focusLossTimer

    function requireResume() {
      setRequiresResume(true)
      setResumeError('')
    }

    function syncFromDocument() {
      if (document.visibilityState === 'hidden') {
        if (recordEvents) {
          requireResume()
          recordTabVisibilityTransition({ adapter: proctoringTabAdapter, assignmentId, attemptId, hidden: true })
        }
      } else if (recordEvents) {
        recordTabVisibilityTransition({ adapter: proctoringTabAdapter, assignmentId, attemptId, hidden: false })
      }
      const localSnapshot = getSnapshot()
      setSnapshot({ ...localSnapshot, enabled: true })
    }

    function syncFromFullscreen() {
      if (!requireFullscreen) return
      if (!document.fullscreenElement) {
        requireResume()
        recordFullscreenTransition({ adapter: proctoringTabAdapter, assignmentId, attemptId, exited: true })
      } else {
        recordFullscreenTransition({ adapter: proctoringTabAdapter, assignmentId, attemptId, exited: false })
      }
    }

    function onWindowBlur() {
      requireResume()
      if (recordEvents && document.visibilityState !== 'hidden') {
        window.clearTimeout(focusLossTimer)
        focusLossTimer = window.setTimeout(() => {
          if (document.visibilityState !== 'hidden') {
            recordFocusTransition({ adapter: proctoringTabAdapter, assignmentId, attemptId, lost: true })
          }
        }, 250)
      }
    }

    function onWindowFocus() {
      window.clearTimeout(focusLossTimer)
      if (recordEvents && document.visibilityState !== 'hidden') {
        recordFocusTransition({ adapter: proctoringTabAdapter, assignmentId, attemptId, lost: false })
      }
    }

    if (recordEvents && document.visibilityState === 'hidden') {
      recordTabVisibilityTransition({ adapter: proctoringTabAdapter, assignmentId, attemptId, hidden: true })
    }
    const localSnapshot = getSnapshot()
    setSnapshot({ ...localSnapshot, enabled: true })
    document.addEventListener('visibilitychange', syncFromDocument)
    document.addEventListener('fullscreenchange', syncFromFullscreen)
    if (recordEvents || requireFullscreen) window.addEventListener('blur', onWindowBlur)
    if (recordEvents) window.addEventListener('focus', onWindowFocus)

    return () => {
      document.removeEventListener('visibilitychange', syncFromDocument)
      document.removeEventListener('fullscreenchange', syncFromFullscreen)
      if (recordEvents || requireFullscreen) window.removeEventListener('blur', onWindowBlur)
      if (recordEvents) window.removeEventListener('focus', onWindowFocus)
      window.clearTimeout(focusLossTimer)
    }
  }, [assignmentId, attemptId, enabled, recordEvents, requireFullscreen])

  async function resume() {
    setResumeError('')
    if (requireFullscreen && !document.fullscreenElement) {
      const fullscreenTarget = document.documentElement
      if (typeof fullscreenTarget?.requestFullscreen !== 'function') {
        setResumeError('Trình duyệt này không hỗ trợ chế độ toàn màn hình.')
        return
      }
      try {
        await fullscreenTarget.requestFullscreen()
        if (!document.fullscreenElement) {
          setResumeError('Trình duyệt chưa xác nhận chế độ toàn màn hình. Hãy thử lại để tiếp tục làm bài.')
          return
        }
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
    eventRecordingRequested: Boolean(recordEvents || requireFullscreen),
    localLoggingEnabled: Boolean((recordEvents || requireFullscreen) && proctoringTabAdapter.isMockEnabled),
    requiresResume,
    resumeError,
    resume,
  }
}
