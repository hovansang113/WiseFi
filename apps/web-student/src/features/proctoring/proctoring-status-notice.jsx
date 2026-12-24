import { ProctoringCameraControl } from './proctoring-camera-control.jsx'

export function ProctoringStatusNotice({ monitoring }) {
  if (!monitoring?.enabled) return null

  return (
    <aside
      aria-live="polite"
      className="rounded-[10px] border border-[var(--color-border-student,#a7f3d0)] bg-[var(--color-bg-student-soft,#ecfdf5)] px-3 py-2.5 text-[13px] text-[var(--color-text-student,#065f46)]"
    >
      <p className="font-semibold">Chế độ giám sát tab đang bật (bản thử nghiệm)</p>
      <p className="mt-1">
        Tín hiệu rời tab được lưu cục bộ trong phiên trình duyệt này, chưa gửi lên máy chủ. Giáo viên
        cần xem xét ngữ cảnh; tín hiệu không tự kết luận vi phạm.
        {monitoring.eventCount > 0 && ` Đã ghi nhận ${monitoring.eventCount} lượt rời tab.`}
      </p>
      <ProctoringCameraControl camera={monitoring.camera} />
    </aside>
  )
}
