import { STATUS_META } from '../components/assignment-list.jsx'
import { WiseFiBadge, WiseFiButton } from '../components/wisefi-primitives.jsx'
import { ProctoringStatusNotice } from '../../proctoring/proctoring-status-notice.jsx'

const SCREEN_LABELS = {
  'pre-exam': {
    heading: 'Thông tin bài thi trước khi làm (Pre-exam)',
    note: 'Màn hình Pre-exam chi tiết thuộc phạm vi US-26.',
  },
  editor: {
    heading: 'Không gian viết bài trực tuyến (Writing Editor)',
    note: 'Trình soạn thảo bài viết và tự động lưu nháp thuộc phạm vi US-08.',
  },
  results: {
    heading: 'Kết quả & Nhận xét chi tiết',
    note: 'Màn hình xem điểm thành phần và nhận xét thuộc phạm vi US-15.',
  },
  detail: {
    heading: 'Chi tiết bài tập đã nộp',
    note: 'Bài nộp đang chờ chấm điểm và kiểm duyệt từ giáo viên.',
  },
}

export function AssignmentHandoffPage({
  assignment,
  targetScreen = 'detail',
  tabMonitoring,
  loading = false,
  onBackToClass,
  onBackToDashboard,
}) {
  if (loading) {
    return (
      <div className="h-[180px] animate-pulse rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] p-6" />
    )
  }

  if (!assignment) {
    return (
      <section className="flex flex-col items-center justify-center gap-3 rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-6 py-16 text-center">
        <h1 className="text-[18px] font-semibold text-[var(--color-text-primary)]">
          Không tìm thấy bài tập
        </h1>
        <p className="max-w-[440px] text-[14px] text-[var(--color-text-secondary)]">
          Bài tập này không tồn tại hoặc thuộc lớp học bạn chưa tham gia.
        </p>
        <WiseFiButton variant="soft" onClick={onBackToDashboard}>
          ← Quay lại Lớp học của tôi
        </WiseFiButton>
      </section>
    )
  }

  const meta = STATUS_META[assignment.status] || STATUS_META.not_started
  const screenInfo = SCREEN_LABELS[targetScreen] || SCREEN_LABELS.detail
  const modeLabel = assignment.mode === 'exam' ? 'Exam' : 'Practice'
  const durationLabel = assignment.durationSeconds
    ? `${Math.ceil(assignment.durationSeconds / 60)} phút`
    : 'Không giới hạn thời gian'

  return (
    <section className="space-y-5 rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] p-5 sm:p-6">
      <div className="space-y-2">
        <div className="flex flex-wrap items-center gap-2">
          <WiseFiBadge tone={meta.tone}>{meta.label}</WiseFiBadge>
          <WiseFiBadge tone="gray">{modeLabel}</WiseFiBadge>
          {assignment.classroomCode && (
            <WiseFiBadge tone="blue">{assignment.classroomCode}</WiseFiBadge>
          )}
        </div>
        <h1 className="text-[22px] font-bold leading-[30px] text-[var(--color-text-primary)] sm:text-[24px] sm:leading-[32px]">
          {assignment.title}
        </h1>
        {assignment.classroomName && (
          <p className="text-[14px] text-[var(--color-text-secondary)]">
            Lớp học: {assignment.classroomCode} · {assignment.classroomName}
          </p>
        )}
      </div>

      <div className="grid grid-cols-1 gap-3 rounded-[12px] bg-[var(--color-bg-canvas)] p-4 sm:grid-cols-3">
        <div className="space-y-1">
          <p className="text-[12px] font-medium text-[var(--color-text-secondary)]">Hình thức</p>
          <p className="text-[14px] font-semibold text-[var(--color-text-primary)]">
            {assignment.mode === 'exam' ? 'Bài kiểm tra (Exam)' : 'Bài luyện tập (Practice)'}
          </p>
        </div>
        <div className="space-y-1">
          <p className="text-[12px] font-medium text-[var(--color-text-secondary)]">Thời lượng</p>
          <p className="text-[14px] font-semibold text-[var(--color-text-primary)]">
            {durationLabel}
          </p>
        </div>
        <div className="space-y-1">
          <p className="text-[12px] font-medium text-[var(--color-text-secondary)]">Kết quả</p>
          <p className="text-[14px] font-semibold text-[var(--color-text-primary)]">
            {assignment.status === 'results_available' && assignment.score != null
              ? `${assignment.score} điểm`
              : meta.label}
          </p>
        </div>
      </div>

      {assignment.mode === 'exam' && targetScreen === 'editor' && (
        <ProctoringStatusNotice monitoring={tabMonitoring} />
      )}

      <div className="flex flex-wrap items-center justify-between gap-3 border-t border-[var(--color-border-default)] pt-4">
        <div className="space-y-0.5">
          <p className="text-[13px] font-semibold text-[var(--color-text-primary)]">
            {screenInfo.heading}
          </p>
          <p className="text-[13px] text-[var(--color-text-secondary)]">
            {screenInfo.note}
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          {assignment.classroomId && (
            <WiseFiButton variant="soft" onClick={() => onBackToClass(assignment.classroomId)}>
              ← Về lớp {assignment.classroomCode || ''}
            </WiseFiButton>
          )}
          <WiseFiButton variant="outline" onClick={onBackToDashboard}>
            Tất cả lớp học
          </WiseFiButton>
        </div>
      </div>
    </section>
  )
}
