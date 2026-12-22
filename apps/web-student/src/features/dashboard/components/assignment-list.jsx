import { useNavigate } from 'react-router'
import { isAssignmentNew, markAssignmentSeen } from '../lib/new-items.js'
import { WiseFiBadge, WiseFiButton } from './wisefi-primitives.jsx'

export const STATUS_META = {
  not_started: { label: 'Not Started', tone: 'blue' },
  in_progress: { label: 'In Progress', tone: 'amber' },
  submitted: { label: 'Submitted', tone: 'gray' },
  results_available: { label: 'Results Available', tone: 'green' },
}

function formatDateTime(iso) {
  if (!iso) return ''
  try {
    return new Intl.DateTimeFormat('vi-VN', {
      day: '2-digit',
      month: '2-digit',
      hour: '2-digit',
      minute: '2-digit',
    }).format(new Date(iso))
  } catch {
    return ''
  }
}

export function AssignmentList({ studentId, items, showClassCode = false }) {
  const navigate = useNavigate()

  function handleOpenAssignment(item) {
    markAssignmentSeen(studentId, item)
    if (item.status === 'not_started') {
      const target =
        item.mode === 'exam'
          ? `/assignments/${item.id}/pre-exam`
          : `/assignments/${item.id}/editor`
      navigate(target, { state: { assignment: item } })
    }
  }

  if (items.length === 0) {
    return (
      <div className="rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-6 py-10 text-center">
        <p className="text-[16px] font-semibold text-[var(--color-text-primary)]">Chưa có bài tập nào</p>
        <p className="mt-1 text-[14px] text-[var(--color-text-secondary)]">
          Khi giáo viên giao bài mới, danh sách bài tập sẽ hiển thị tại đây.
        </p>
      </div>
    )
  }

  return (
    <div className="flex flex-col gap-3">
      {items.map((item) => {
        const meta = STATUS_META[item.status] || STATUS_META.not_started
        const isNew = isAssignmentNew(studentId, item)
        const isNotStarted = item.status === 'not_started'
        const modeLabel = item.mode === 'exam' ? 'Exam' : 'Practice'
        const durationLabel = item.durationSeconds
          ? `${Math.ceil(item.durationSeconds / 60)} phút`
          : null

        return (
          <article
            key={item.id}
            onClick={isNotStarted ? () => handleOpenAssignment(item) : undefined}
            className={`flex flex-col justify-between gap-4 rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] p-4 transition-colors sm:flex-row sm:items-center sm:p-5 ${isNotStarted ? 'cursor-pointer hover:border-[var(--color-border-teacher)]' : ''
              }`}
          >
            <div className="min-w-0 space-y-2">
              <div className="flex flex-wrap items-center gap-2">
                <WiseFiBadge tone={meta.tone}>{meta.label}</WiseFiBadge>
                <WiseFiBadge tone="gray">{modeLabel}</WiseFiBadge>
                {showClassCode && item.classroomCode && (
                  <WiseFiBadge tone="gray">{item.classroomCode}</WiseFiBadge>
                )}
                {isNew && <WiseFiBadge tone="solidBlue">New</WiseFiBadge>}
              </div>

              <h3 className="text-[16px] font-semibold leading-[22px] text-[var(--color-text-primary)]">
                {item.title}
              </h3>

              <p className="text-[13px] text-[var(--color-text-secondary)]">
                {[
                  durationLabel ? `Thời lượng: ${durationLabel}` : null,
                  item.assignedAt ? `Giao lúc: ${formatDateTime(item.assignedAt)}` : null,
                  item.status === 'results_available' && item.score != null
                    ? `Điểm: ${item.score}`
                    : null,
                ]
                  .filter(Boolean)
                  .join(' · ')}
              </p>
            </div>

            {isNotStarted && (
              <WiseFiButton
                variant="primary"
                onClick={(event) => {
                  event.stopPropagation()
                  handleOpenAssignment(item)
                }}
              >
                Làm bài →
              </WiseFiButton>
            )}
          </article>
        )
      })}
    </div>
  )
}

