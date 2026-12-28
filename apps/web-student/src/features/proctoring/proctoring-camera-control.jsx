import { useEffect, useRef } from 'react'
import { ProctoringFaceSignals } from './proctoring-face-signals.jsx'

const STATUS_LABELS = {
  idle: 'Chưa kết nối camera',
  requesting: 'Đang chờ quyền camera…',
  active: 'Camera đang hoạt động',
  stopped: 'Camera đã tắt',
  interrupted: 'Camera bị gián đoạn',
  denied: 'Chưa được cấp quyền camera',
  unavailable: 'Không có camera hoặc trình duyệt chưa hỗ trợ',
  error: 'Camera gặp sự cố',
}

export function ProctoringCameraControl({ camera }) {
  const videoRef = useRef(null)

  useEffect(() => {
    const video = videoRef.current
    if (!video) return undefined

    video.srcObject = camera.stream || null
    return () => {
      video.srcObject = null
    }
  }, [camera.stream])

  if (!camera?.enabled) return null

  return (
    <section className="mt-3 rounded-[10px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] p-3">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <p className="text-[13px] font-semibold text-[var(--color-text-primary)]">
            Camera: {STATUS_LABELS[camera.status] || STATUS_LABELS.error}
          </p>
          <p className="mt-1 text-[12px] text-[var(--color-text-secondary)]">
            Camera không thu âm hoặc gửi video. Chỉ ảnh tĩnh bằng chứng khi phát hiện nhiều người mới được gửi lên máy chủ.
          </p>
        </div>
        {camera.status === 'active' ? (
          camera.required ? (
            <span className="rounded-[8px] border border-emerald-200 bg-emerald-50 px-3 py-2 text-[12px] font-semibold text-emerald-800">
              Bắt buộc duy trì
            </span>
          ) : (
          <button
            type="button"
            onClick={camera.stopCamera}
            className="rounded-[8px] border border-[var(--color-border-default)] bg-white px-3 py-2 text-[12px] font-semibold text-[var(--color-text-primary)]"
          >
            Tắt camera
          </button>
          )
        ) : (
          <button
            type="button"
            onClick={camera.requestCamera}
            disabled={camera.status === 'requesting'}
            className="rounded-[8px] bg-[var(--color-action-primary,#2563eb)] px-3 py-2 text-[12px] font-semibold text-white disabled:cursor-wait disabled:opacity-60"
          >
            {camera.status === 'requesting'
              ? 'Đang kết nối…'
              : camera.status === 'stopped'
                ? 'Bật camera lại'
                : 'Cho phép camera'}
          </button>
        )}
      </div>
      {camera.message && (
        <p aria-live="polite" className="mt-2 text-[12px] text-[var(--color-text-secondary)]">
          {camera.message}
        </p>
      )}
      {camera.stream && (
        <video
          ref={videoRef}
          autoPlay
          muted
          playsInline
          aria-label="Xem trước camera trong bài thi"
          className="mt-3 aspect-video w-full max-w-[360px] scale-x-[-1] rounded-[8px] bg-slate-900 object-cover"
        />
      )}
      <ProctoringFaceSignals camera={camera} videoRef={videoRef} />
      {camera.interruptedCount > 0 && (
        <p className="mt-2 text-[12px] text-[var(--color-text-secondary)]">
          Đã ghi nhận {camera.interruptedCount} lần gián đoạn camera trong phiên trình duyệt này.
        </p>
      )}
      {camera.stoppedCount > 0 && (
        <p className="mt-2 text-[12px] text-[var(--color-text-secondary)]">
          Đã ghi nhận {camera.stoppedCount} lần camera được tắt thủ công trong phiên trình duyệt này.
        </p>
      )}
    </section>
  )
}
