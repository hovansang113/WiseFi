import { ProctoringCameraControl } from './proctoring-camera-control.jsx'

export function ProctoringStatusNotice({ monitoring }) {
  if (!monitoring?.enabled) return null

  return (
    <>
      <aside
        aria-live="polite"
        className="rounded-[10px] border border-[var(--color-border-student,#a7f3d0)] bg-[var(--color-bg-student-soft,#ecfdf5)] px-3 py-2.5 text-[13px] text-[var(--color-text-student,#065f46)]"
      >
        <p className="font-semibold">Kiểm soát tab và toàn màn hình đang bật</p>
        <p className="mt-1">
          {monitoring.localLoggingEnabled
            ? 'Tín hiệu rời tab được lưu cục bộ trong phiên trình duyệt này, chưa gửi lên máy chủ.'
            : monitoring.eventRecordingRequested
              ? 'Sự kiện rời tab chưa được ghi lên máy chủ.'
              : 'Bài thi này không ghi nhật ký sự kiện rời tab.'}{' '}
          Giao diện bài thi sẽ tạm khóa khi bạn rời tab và mở lại khi bạn xác nhận tiếp tục.
          {monitoring.eventCount > 0 && ` Đã ghi nhận ${monitoring.eventCount} lượt rời tab.`}
        </p>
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
              Bạn đã rời tab, chuyển sang ứng dụng khác hoặc thoát toàn màn hình. Hãy quay lại và
              vào toàn màn hình để tiếp tục.
            </p>
            {monitoring.resumeError && (
              <p role="alert" className="mt-3 text-sm font-medium text-red-700">
                {monitoring.resumeError}
              </p>
            )}
            <button
              type="button"
              autoFocus
              onClick={monitoring.resume}
              className="mt-5 rounded-lg bg-blue-700 px-4 py-2.5 text-sm font-semibold text-white hover:bg-blue-800 focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-700"
            >
              Tiếp tục làm bài
            </button>
          </section>
        </div>
      )}
    </>
  )
}
