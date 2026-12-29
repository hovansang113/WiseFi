import { useEffect, useState } from 'react'
import { FACE_SIGNAL_CONFIG } from './face-signal-config.js'
import { proctoringFaceAdapter } from './proctoring-face-adapter.js'
import { proctoringApi } from './proctoring-api.js'
import { detectEyeOpenness } from './face-eye-detection.js'

const MAX_FRAME_GAP_MS = 1_500

function averageLandmarks(landmarks, indexes) {
  const points = indexes.map((index) => landmarks[index]).filter(Boolean)
  if (points.length !== indexes.length) return null
  return {
    x: points.reduce((sum, point) => sum + point.x, 0) / points.length,
    y: points.reduce((sum, point) => sum + point.y, 0) / points.length,
  }
}

function getDirectionalSignals(landmarks) {
  if (!Array.isArray(landmarks) || landmarks.length < 478) return null
  const leftEye = landmarks[33]
  const rightEye = landmarks[263]
  const nose = landmarks[1]
  if (!leftEye || !rightEye || !nose) return null
  const eyeWidth = Math.abs(rightEye.x - leftEye.x)
  if (eyeWidth < 0.01) return null
  const eyeCenterX = (leftEye.x + rightEye.x) / 2
  const headTurnRatio = (nose.x - eyeCenterX) / eyeWidth

  const irisLeft = averageLandmarks(landmarks, [468, 469, 470, 471, 472])
  const irisRight = averageLandmarks(landmarks, [473, 474, 475, 476, 477])
  const leftInner = landmarks[133]
  const rightInner = landmarks[362]
  const leftUpper = landmarks[159]
  const leftLower = landmarks[145]
  const rightUpper = landmarks[386]
  const rightLower = landmarks[374]
  if (!irisLeft || !irisRight || !leftInner || !rightInner || !leftUpper || !leftLower || !rightUpper || !rightLower) {
    return { headTurnRatio, gazeAwayRatio: null }
  }

  const leftWidth = Math.abs(leftInner.x - leftEye.x)
  const rightWidth = Math.abs(rightEye.x - rightInner.x)
  const horizontalLeft = leftWidth > 0.001
    ? (irisLeft.x - (leftEye.x + leftInner.x) / 2) / leftWidth
    : 0
  const horizontalRight = rightWidth > 0.001
    ? (irisRight.x - (rightEye.x + rightInner.x) / 2) / rightWidth
    : 0
  const leftHeight = Math.abs(leftLower.y - leftUpper.y)
  const rightHeight = Math.abs(rightLower.y - rightUpper.y)
  const verticalLeft = leftHeight > 0.001
    ? (irisLeft.y - (leftUpper.y + leftLower.y) / 2) / leftHeight
    : 0
  const verticalRight = rightHeight > 0.001
    ? (irisRight.y - (rightUpper.y + rightLower.y) / 2) / rightHeight
    : 0
  return {
    headTurnRatio,
    gazeAwayRatio: Math.max(Math.abs(horizontalLeft), Math.abs(horizontalRight), Math.abs(verticalLeft), Math.abs(verticalRight)),
  }
}

function captureJpeg(video) {
  if (!video.videoWidth || !video.videoHeight) return Promise.resolve(null)
  const width = Math.min(video.videoWidth, 1280)
  const height = Math.round((video.videoHeight / video.videoWidth) * width)
  const canvas = document.createElement('canvas')
  canvas.width = width
  canvas.height = height
  const context = canvas.getContext('2d', { alpha: false })
  if (!context) return Promise.resolve(null)
  context.drawImage(video, 0, 0, width, height)
  return new Promise((resolve) => canvas.toBlob(resolve, 'image/jpeg', 0.76))
}

// At most one multiple-faces event (with a single evidence image) per 3 seconds.
const MULTIPLE_FACES_EVIDENCE_INTERVAL_MS = 3_000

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
  const [ready, setReady] = useState(false)

  useEffect(() => {
    setSnapshot(proctoringFaceAdapter.getSnapshot(assignmentId, attemptId))
    setStatus('idle')
    setMessage('')
    setReady(false)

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
    let headTurnStartedAt = null
    let gazeAwayStartedAt = null
    let eyesClosedStartedAt = null
    let eyesNotDetectedStartedAt = null
    let eyesClosedReported = false
    let eyesNotDetectedReported = false
    let absenceReported = false
    let multipleFacesReported = false
    let lastMultipleFacesEventAt = -Infinity
    let headTurnReported = false
    let gazeAwayReported = false
    let currentSignal = 'monitoring'

    const setSignalStatus = (nextStatus) => {
      const faceStatusTakesPriority = nextStatus === 'face_not_detected' || nextStatus === 'face_detected'
      const effectiveStatus = faceStatusTakesPriority
        ? nextStatus
        : eyesClosedReported
        ? 'eyes_closed'
        : eyesNotDetectedReported
          ? 'eyes_not_detected'
          : nextStatus
      if (currentSignal === effectiveStatus) return
      currentSignal = effectiveStatus
      setStatus(effectiveStatus)
    }

    const resetContinuityWindow = () => {
      absenceStartedAt = null
      multipleFacesStartedAt = null
      headTurnStartedAt = null
      gazeAwayStartedAt = null
      eyesClosedStartedAt = null
      eyesNotDetectedStartedAt = null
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

    const uploadEvidence = async (eventId) => {
      if (proctoringFaceAdapter.isMockEnabled || !eventId) return
      try {
        if (cancelled) return
        const blob = await captureJpeg(video)
        if (!blob || blob.size > 5 * 1024 * 1024) return
        await proctoringApi.uploadEvidence({ attemptId, eventId, blob })
      } catch (error) {
        setMessage(error?.status === 503
          ? 'Sự kiện đã được ghi; ảnh chờ cấu hình Cloudinary.'
          : 'Sự kiện đã được ghi nhưng ảnh bằng chứng chưa tải lên được.')
      }
    }

    const processDirection = (landmarks, observedAt) => {
      if (landmarks.length !== 1) {
        headTurnStartedAt = null
        gazeAwayStartedAt = null
        return
      }
      const metrics = getDirectionalSignals(landmarks[0])
      if (!metrics) return
      const headTurned = Math.abs(metrics.headTurnRatio) >= FACE_SIGNAL_CONFIG.headTurnRatio
      const gazeAway = metrics.gazeAwayRatio != null && metrics.gazeAwayRatio >= FACE_SIGNAL_CONFIG.gazeAwayRatio
      const yaw = Math.max(-90, Math.min(90, metrics.headTurnRatio * 90))
      const gazeScore = metrics.gazeAwayRatio == null ? undefined : Math.max(0, Math.min(1, metrics.gazeAwayRatio))
      const signal = { yaw, ...(gazeScore == null ? {} : { gazeScore }), faceCount: 1 }

      if (headTurned) {
        headTurnStartedAt ??= observedAt
        if (!headTurnReported && observedAt - headTurnStartedAt >= FACE_SIGNAL_CONFIG.headTurnThresholdMs) {
          proctoringFaceAdapter.recordHeadTurnedAway(details, signal)
          headTurnReported = true
          setSignalStatus('head_turned_away')
        }
      } else {
        if (headTurnReported) {
          proctoringFaceAdapter.recordHeadReturned(details, signal)
          setSignalStatus('monitoring')
        }
        headTurnReported = false
        headTurnStartedAt = null
      }

      if (gazeAway) {
        gazeAwayStartedAt ??= observedAt
        if (!gazeAwayReported && observedAt - gazeAwayStartedAt >= FACE_SIGNAL_CONFIG.gazeAwayThresholdMs) {
          proctoringFaceAdapter.recordGazeAway(details, signal)
          gazeAwayReported = true
          setSignalStatus('gaze_away')
        }
      } else {
        if (gazeAwayReported) {
          proctoringFaceAdapter.recordGazeReturned(details, signal)
          setSignalStatus('monitoring')
        }
        gazeAwayReported = false
        gazeAwayStartedAt = null
      }
    }

    const processEyeState = (landmarks, observedAt) => {
      if (landmarks.length !== 1) {
        eyesNotDetectedStartedAt = null
        eyesClosedStartedAt = null
        return
      }

      const eyes = detectEyeOpenness(landmarks[0], FACE_SIGNAL_CONFIG.eyeOpenRatio)
      if (!eyes) {
        eyesClosedStartedAt = null
        eyesNotDetectedStartedAt ??= observedAt
        if (!eyesNotDetectedReported && observedAt - eyesNotDetectedStartedAt >= FACE_SIGNAL_CONFIG.eyeClosedThresholdMs) {
          proctoringFaceAdapter.recordEyesNotDetected(details)
          eyesNotDetectedReported = true
          setSignalStatus('eyes_not_detected')
        }
        return
      }

      if (eyesNotDetectedReported) {
        proctoringFaceAdapter.recordEyesDetected(details)
        eyesNotDetectedReported = false
        setSignalStatus('monitoring')
      }
      eyesNotDetectedStartedAt = null

      if (!eyes.bothEyesOpen) {
        eyesClosedStartedAt ??= observedAt
        if (observedAt - eyesClosedStartedAt >= FACE_SIGNAL_CONFIG.eyeClosedThresholdMs) {
          if (!eyesClosedReported) {
            proctoringFaceAdapter.recordEyesClosed(details)
            eyesClosedReported = true
            setSignalStatus('eyes_closed')
          }
        }
        return
      }

      if (eyesClosedReported) {
        proctoringFaceAdapter.recordEyesOpened(details)
        eyesClosedReported = false
      }
      eyesClosedStartedAt = null
      if (!eyesNotDetectedReported && !eyesClosedReported) setSignalStatus('monitoring')
    }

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
          observedAt - multipleFacesStartedAt >= FACE_SIGNAL_CONFIG.multipleFacesThresholdMs &&
          observedAt - lastMultipleFacesEventAt >= MULTIPLE_FACES_EVIDENCE_INTERVAL_MS
        ) {
          lastMultipleFacesEventAt = observedAt
          const eventRequest = proctoringFaceAdapter.recordMultipleFaces(details, { faceCount: Math.min(faceCount, 2) })
          if (eventRequest && typeof eventRequest.then === 'function') {
            const evidenceWorkflow = eventRequest.then((event) => uploadEvidence(event?.id))
            void proctoringApi.trackEvidenceWorkflow(attemptId, evidenceWorkflow).catch(() => null)
          }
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
      setReady(false)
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
        headTurnStartedAt = null
        gazeAwayStartedAt = null
          eyesClosedStartedAt = null
          eyesNotDetectedStartedAt = null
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
        processDirection(result.faceLandmarks, now)
        processEyeState(result.faceLandmarks, now)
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
      setReady(true)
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

  return { ...snapshot, status, message, ready }
}
