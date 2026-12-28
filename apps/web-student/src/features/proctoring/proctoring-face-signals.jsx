import { useEffect, useState } from 'react'
import { FACE_SIGNAL_CONFIG } from './face-signal-config.js'
import {
  hasPreflightFaceConsent,
  setPreflightFaceConsent,
  subscribePreflightFaceConsent,
} from './proctoring-preflight-session.js'
import { useExamFaceMonitoring } from './use-exam-face-monitoring.js'
import { setFaceMonitoringReadiness } from './face-monitoring-readiness.js'

const FACE_STATUS_LABELS = {
  idle: 'Chưa bật kiểm tra khuôn mặt',
  loading: 'Đang tải bộ nhận diện…',
  monitoring: 'Đang theo dõi tín hiệu khuôn mặt',
  face_not_detected: 'Không nhận diện thấy mặt liên tục đủ ngưỡng',
  multiple_faces: 'Nhận diện nhiều hơn một khuôn mặt liên tục đủ ngưỡng',
  head_turned_away: 'Phát hiện quay mặt khỏi camera liên tục đủ ngưỡng',
  gaze_away: 'Phát hiện nhìn lệch khỏi màn hình liên tục đủ ngưỡng',
  eyes_closed: 'Không phát hiện mắt mở liên tục đủ ngưỡng',
  eyes_not_detected: 'Không nhận diện rõ hai mắt liên tục đủ ngưỡng',
  error: 'Bộ nhận diện khuôn mặt gặp lỗi kỹ thuật',
}

export function ProctoringFaceSignals({ camera, videoRef }) {
  const attemptKey = `${camera.assignmentId ?? ''}:${camera.attemptId ?? ''}`
  const [consentedAttemptKey, setConsentedAttemptKey] = useState(() =>
    hasPreflightFaceConsent(camera.assignmentId) ? attemptKey : '',
  )
  const consented = consentedAttemptKey === attemptKey

  useEffect(() => subscribePreflightFaceConsent((assignmentId, nextConsented) => {
    if (String(assignmentId) !== String(camera.assignmentId)) return
    setConsentedAttemptKey(nextConsented ? attemptKey : '')
  }), [attemptKey, camera.assignmentId])
  const monitoring = useExamFaceMonitoring({
    assignmentId: camera.assignmentId,
    attemptId: camera.attemptId,
    enabled: camera.enabled && camera.status === 'active',
    consented,
    stream: camera.stream,
    videoRef,
  })

  useEffect(() => {
    setFaceMonitoringReadiness(
      camera.assignmentId,
      camera.attemptId,
      monitoring.ready,
      monitoring.message,
      monitoring.status,
    )
  }, [camera.assignmentId, camera.attemptId, monitoring.message, monitoring.ready, monitoring.status])

  if (!FACE_SIGNAL_CONFIG.enabled || !camera.enabled || camera.status !== 'active') return null

  return (
    <div className="mt-3 rounded-[8px] border border-[var(--color-border-default)] bg-white p-3">
      <label className="flex cursor-pointer items-start gap-2 text-[12px] font-semibold text-[var(--color-text-primary)]">
        <input
          type="checkbox"
          checked={consented}
          disabled={camera.required && consented}
          onChange={(event) => {
            if (camera.required && !event.target.checked) return
            setPreflightFaceConsent(camera.assignmentId, event.target.checked)
            setConsentedAttemptKey(event.target.checked ? attemptKey : '')
          }}
          className="mt-0.5"
        />
        <span>Cho phép kiểm tra tín hiệu khuôn mặt trong bài thi</span>
      </label>
      <p className="mt-2 text-[12px] leading-5 text-[var(--color-text-secondary)]">
        Khi bật, khung hình được xử lý trên thiết bị để kiểm tra mặt, mắt mở/nhắm và hướng nhìn; không ghi hoặc gửi video. MediaPipe tải runtime
        và model từ máy chủ bên ngoài, đồng thời gửi số liệu sử dụng và hiệu năng tới Google. Tín
        hiệu được gửi để giáo viên xem xét, không tự kết luận gian lận. Khi phát hiện nhiều mặt,
        hệ thống gửi tối đa ba ảnh tĩnh riêng tư; không ghi hoặc gửi video.
      </p>
      {consented && (
        <p aria-live="polite" className="mt-2 text-[12px] text-[var(--color-text-secondary)]">
          {FACE_STATUS_LABELS[monitoring.status] || FACE_STATUS_LABELS.error}
          {monitoring.faceNotDetectedCount > 0 &&
            ` · ${monitoring.faceNotDetectedCount} lượt không nhận diện thấy mặt`}
          {monitoring.multipleFacesCount > 0 &&
            ` · ${monitoring.multipleFacesCount} lượt nhiều khuôn mặt`}
          {monitoring.message && ` · ${monitoring.message}`}
        </p>
      )}
    </div>
  )
}
