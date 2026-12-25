import { useEffect, useState } from 'react'
import { FACE_SIGNAL_CONFIG } from './face-signal-config.js'
import { proctoringFaceAdapter } from './proctoring-face-adapter.js'

const MAX_FRAME_GAP_MS = 1_500

export function useExamFaceMonitoring({
  assignmentId,
  attemptId,
  enabled,
  consented,
  stream,
  videoRef,
}) {
  const [snapshot, setSnapshot] = useState(() =>
    proctoringFaceAdapter.getSnapshot(assignmentId, attemptId),
  )
  const [status, setStatus] = useState('idle')
  const [message, setMessage] = useState('')

  useEffect(() => {
    setSnapshot(proctoringFaceAdapter.getSnapshot(assignmentId, attemptId))
    setStatus('idle')
    setMessage('')

    if (
      !FACE_SIGNAL_CONFIG.enabled ||
      !proctoringFaceAdapter.enabled ||
      !enabled ||
      !consented ||
      !stream
    ) {
      return undefined
    }

    const video = videoRef.current
    if (!video) {
      setStatus('error')
      setMessage('Không tìm thấy preview camera để bắt đầu kiểm tra khuôn mặt.')
      return undefined
    }

    let cancelled = false
    let animationFrameId = 0
    let landmarker = null
    let lastInferenceAt = 0
    let lastVideoTime = -1
    let absenceStartedAt = null
    let multipleFacesStartedAt = null
    let absenceReported = false
    let multipleFacesReported = false
    let currentSignal = 'monitoring'

    const setSignalStatus = (nextStatus) => {
      if (currentSignal === nextStatus) return
      currentSignal = nextStatus
      setStatus(nextStatus)
    }

    const resetContinuityWindow = () => {
      absenceStartedAt = null
      multipleFacesStartedAt = null
      lastInferenceAt = 0
      lastVideoTime = -1
    }

    const closeLandmarker = () => {
      if (!landmarker) return
      try {
        landmarker.close()
      } catch {
        // The task may already have been closed after an inference error.
      }
      landmarker = null
    }

    const details = { assignmentId, attemptId }

    const processFaceCount = (faceCount, observedAt) => {
      if (faceCount === 0) {
        absenceStartedAt ??= observedAt
        if (
          !absenceReported &&
          observedAt - absenceStartedAt >= FACE_SIGNAL_CONFIG.absenceThresholdMs
        ) {
          proctoringFaceAdapter.recordFaceNotDetected(details)
          setSnapshot(proctoringFaceAdapter.getSnapshot(assignmentId, attemptId))
          absenceReported = true
          setSignalStatus('face_not_detected')
        }
      } else {
        if (absenceReported) {
          proctoringFaceAdapter.recordFaceDetected(details)
          setSnapshot(proctoringFaceAdapter.getSnapshot(assignmentId, attemptId))
          absenceReported = false
          setSignalStatus('monitoring')
        }
        absenceStartedAt = null
      }

      if (faceCount >= 2) {
        multipleFacesStartedAt ??= observedAt
        if (
          !multipleFacesReported &&
          observedAt - multipleFacesStartedAt >= FACE_SIGNAL_CONFIG.multipleFacesThresholdMs
        ) {
          proctoringFaceAdapter.recordMultipleFaces(details)
          setSnapshot(proctoringFaceAdapter.getSnapshot(assignmentId, attemptId))
          multipleFacesReported = true
          setSignalStatus('multiple_faces')
        }
      } else {
        if (multipleFacesReported) {
          proctoringFaceAdapter.recordFaceCountNormal(details)
          setSnapshot(proctoringFaceAdapter.getSnapshot(assignmentId, attemptId))
          multipleFacesReported = false
          setSignalStatus('monitoring')
        }
        multipleFacesStartedAt = null
      }

      if (faceCount > 0 && faceCount < 2 && !absenceReported && !multipleFacesReported) {
        setSignalStatus('monitoring')
      }
    }

    const failMonitoring = (error) => {
      if (cancelled) return
      cancelled = true
      window.cancelAnimationFrame(animationFrameId)
      closeLandmarker()
      setStatus('error')
      setMessage(
        error instanceof Error
          ? 'Không thể chạy nhận diện khuôn mặt. Không ghi nhận lỗi kỹ thuật này là sự kiện vắng mặt.'
          : 'Nhận diện khuôn mặt gặp lỗi kỹ thuật; không ghi nhận là sự kiện vắng mặt.',
      )
    }

    const processFrame = () => {
      if (cancelled) return
      animationFrameId = window.requestAnimationFrame(processFrame)

      if (document.visibilityState === 'hidden' || video.readyState < HTMLMediaElement.HAVE_CURRENT_DATA) {
        resetContinuityWindow()
        return
      }

      const now = performance.now()
      if (lastInferenceAt && now - lastInferenceAt > MAX_FRAME_GAP_MS) {
        absenceStartedAt = null
        multipleFacesStartedAt = null
      }
      if (
        now - lastInferenceAt < FACE_SIGNAL_CONFIG.frameIntervalMs ||
        video.currentTime === lastVideoTime
      ) {
        return
      }

      lastInferenceAt = now
      lastVideoTime = video.currentTime
      try {
        const result = landmarker.detectForVideo(video, now)
        if (!Array.isArray(result?.faceLandmarks)) {
          throw new Error('Face Landmarker returned an invalid result.')
        }
        processFaceCount(result.faceLandmarks.length, now)
      } catch (error) {
        failMonitoring(error)
      }
    }

    const track = stream.getVideoTracks()[0]
    const resetAfterTrackChange = () => resetContinuityWindow()
    track?.addEventListener('mute', resetAfterTrackChange)
    track?.addEventListener('unmute', resetAfterTrackChange)
    track?.addEventListener('ended', resetAfterTrackChange)

    const start = async () => {
      setStatus('loading')
      const { FaceLandmarker, FilesetResolver } = await import('@mediapipe/tasks-vision')
      if (cancelled) return

      const vision = await FilesetResolver.forVisionTasks(FACE_SIGNAL_CONFIG.wasmBaseUrl)
      if (cancelled) return

      const createdLandmarker = await FaceLandmarker.createFromOptions(vision, {
        baseOptions: { modelAssetPath: FACE_SIGNAL_CONFIG.modelAssetPath },
        runningMode: 'VIDEO',
        numFaces: 2,
        minFaceDetectionConfidence: 0.5,
        minFacePresenceConfidence: 0.5,
        minTrackingConfidence: 0.5,
        outputFaceBlendshapes: false,
        outputFacialTransformationMatrixes: false,
      })
      if (cancelled) {
        createdLandmarker.close()
        return
      }

      landmarker = createdLandmarker
      setStatus('monitoring')
      animationFrameId = window.requestAnimationFrame(processFrame)
    }

    void start().catch(failMonitoring)

    return () => {
      cancelled = true
      window.cancelAnimationFrame(animationFrameId)
      track?.removeEventListener('mute', resetAfterTrackChange)
      track?.removeEventListener('unmute', resetAfterTrackChange)
      track?.removeEventListener('ended', resetAfterTrackChange)
      closeLandmarker()
    }
  }, [assignmentId, attemptId, consented, enabled, stream, videoRef])

  return { ...snapshot, status, message }
}
