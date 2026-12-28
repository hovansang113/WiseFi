import { useEffect, useState } from 'react'
import { ProctoringCameraControl } from './proctoring-camera-control.jsx'
import {
  hasPreflightFaceConsent,
  setPreflightFaceConsent,
} from './proctoring-preflight-session.js'

export function ProctoringStatusNotice({ monitoring }) {
  const [deliveryError, setDeliveryError] = useState('')
  const [resumeFaceConsent, setResumeFaceConsent] = useState(() =>
    hasPreflightFaceConsent(monitoring?.camera?.assignmentId),
  )
  const [resumeConsentError, setResumeConsentError] = useState('')

  useEffect(() => {
    function handleDelivery(event) {
      setDeliveryError(event.detail?.status === 'failed'
        ? 'Không gửi được log giám sát sau khi thử lại. Hãy kiểm tra kết nối mạng; log này chưa được lưu trên máy chủ.'
        : '')
    }
    window.addEventListener('wisefi:proctoring-event-delivery', handleDelivery)
    return () => window.removeEventListener('wisefi:proctoring-event-delivery', handleDelivery)
  }, [])

  if (!monitoring?.enabled) return null

  async function resumeMonitoring() {
    if (monitoring.camera?.required && !resumeFaceConsent) {
      setResumeConsentError('Hãy đồng ý kiểm tra khuôn mặt trước khi khôi phục giám sát và tiếp tục bài thi.')
      return
    }
    setResumeConsentError('')
    if (monitoring.camera?.required) {
      setPreflightFaceConsent(monitoring.camera.assignmentId, true)
    }
    await monitoring.resume()
  }

  return (
    <>
      <aside
        aria-live="polite"
        className="rounded-[10px] border border-[var(--color-border-student,#a7f3d0)] bg-[var(--color-bg-student-soft,#ecfdf5)] px-3 py-2.5 text-[13px] text-[var(--color-text-student,#065f46)]"
      >
        <p className="font-semibold">Giám sát bài thi đang bật</p>
        <p className="mt-1">
          {monitoring.localLoggingEnabled
            ? 'Tín hiệu rời tab hiện được lưu cục bộ trong phiên trình duyệt này.'
            : monitoring.eventRecordingRequested
              ? 'Tín hiệu giám sát đang được gửi lên máy chủ.'
              : 'Bài thi này không ghi nhật ký sự kiện rời tab.'}{' '}
          {monitoring.requiresResume && 'Bài làm đang tạm khóa đến khi các yêu cầu giám sát được khôi phục.'}
          {monitoring.eventCount > 0 && ` Đã ghi nhận ${monitoring.eventCount} lượt rời tab.`}
        </p>
        {deliveryError && <p role="alert" className="mt-1 font-semibold">{deliveryError}</p>}
        <ProctoringCameraControl camera={monitoring.camera} />
      </aside>
      {monitoring.requiresResume && (
        <div
          role="dialog"
          aria-modal="true"
          aria-labelledby="proctoring-resume-title"
          className="fixed inset-0 z-[100] flex items-center justify-center bg-slate-950/75 p-4"
        >
          <section className="w-full max-w-md rounded-2xl bg-white p-6 text-center shadow-2xl">
            <h2 id="proctoring-resume-title" className="text-lg font-bold text-slate-900">
              Bài thi đang tạm khóa
            </h2>
            <p className="mt-2 text-sm text-slate-600">
              Hãy quay lại bài thi, bật camera nếu được yêu cầu và vào lại toàn màn hình để tiếp tục.
            </p>
            {monitoring.resumeError && (
              <p role="alert" className="mt-3 text-sm font-medium text-red-700">
                {monitoring.resumeError}
              </p>
            )}
            {monitoring.camera?.required && (
              <label className="mt-4 flex cursor-pointer items-start gap-2 rounded-lg border border-slate-200 p-3 text-left text-xs leading-5 text-slate-700">
                <input
                  type="checkbox"
                  checked={resumeFaceConsent}
                  onChange={(event) => {
                    setResumeFaceConsent(event.target.checked)
                    setPreflightFaceConsent(monitoring.camera.assignmentId, event.target.checked)
                    setResumeConsentError('')
                  }}
                  className="mt-1"
                />
                <span>
                  Tôi đồng ý tiếp tục phân tích tín hiệu khuôn mặt trên thiết bị; sự kiện được gửi cho giáo viên và ảnh tĩnh chỉ được gửi khi phát hiện nhiều người. Không ghi video.
                </span>
              </label>
            )}
            {resumeConsentError && <p role="alert" className="mt-2 text-sm font-medium text-red-700">{resumeConsentError}</p>}
            {monitoring.resumeActionRequired && (
              <button
                type="button"
                autoFocus
                onClick={resumeMonitoring}
                className="mt-5 rounded-lg bg-blue-700 px-4 py-2.5 text-sm font-semibold text-white hover:bg-blue-800 focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-700"
              >
                Khôi phục giám sát và tiếp tục
              </button>
            )}
          </section>
        </div>
      )}
    </>
  )
}
