import { useState } from 'react'
import { useNavigate } from 'react-router'
import { isAssignmentNew, markAssignmentSeen } from '../lib/new-items.js'
import { WiseFiBadge, WiseFiButton } from './wisefi-primitives.jsx'

export const STATUS_META = {
  not_started: { label: 'Chờ làm', tone: 'blue' },
  in_progress: { label: 'Đang làm dở', tone: 'amber' },
  submitted: { label: 'Chờ duyệt', tone: 'gray' },
  results_available: { label: 'Đã công bố', tone: 'green' },
  NOT_STARTED: { label: 'Chờ làm', tone: 'blue' },
  IN_PROGRESS: { label: 'Đang làm dở', tone: 'amber' },
  SUBMITTED: { label: 'Chờ duyệt', tone: 'gray' },
  TIMED_OUT: { label: 'Chờ duyệt', tone: 'gray' },
  timed_out: { label: 'Chờ duyệt', tone: 'gray' },
  RESULTS_AVAILABLE: { label: 'Đã công bố', tone: 'green' },
  PUBLISHED: { label: 'Đã công bố', tone: 'green' },
  published: { label: 'Đã công bố', tone: 'green' },
  GRADED: { label: 'Đã công bố', tone: 'green' },
  graded: { label: 'Đã công bố', tone: 'green' },
}

export function normalizeAssignmentStatus(status) {
  switch (String(status ?? '').trim().toUpperCase()) {
    case 'NOT_STARTED':
      return 'not_started'
    case 'IN_PROGRESS':
      return 'in_progress'
    case 'SUBMITTED':
    case 'TIMED_OUT':
      return 'submitted'
    case 'RESULTS_AVAILABLE':
    case 'PUBLISHED':
    case 'GRADED':
      return 'results_available'
    default:
      return 'not_started'
  }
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

function resolveAssignmentAction(item) {
  switch (normalizeAssignmentStatus(item.status)) {
    case 'in_progress':
      return {
        label: 'Tiếp tục làm bài →',
        variant: 'soft',
        target: `/assignments/${item.id}/editor`,
      }
    case 'results_available':
      return {
        label: 'Xem kết quả →',
        variant: 'soft',
        target: `/assignments/${item.id}/results`,
      }
    case 'submitted':
      return {
        label: 'Xem chi tiết →',
        variant: 'outline',
        target: `/assignments/${item.id}/submitted`,
      }
    case 'not_started':
    default:
      return {
        label: 'Làm bài →',
        variant: 'primary',
        target: `/assignments/${item.id}/pre-exam`,
      }
  }
}

export function AssignmentList({
  studentId,
  items,
  showClassCode = false,
  emptyTitle = 'Chưa có bài tập nào',
  emptyDescription = 'Khi giáo viên giao bài mới, danh sách bài tập sẽ hiển thị tại đây.',
  emptyActionLabel,
  onEmptyAction,
}) {
  const navigate = useNavigate()
  const [fullscreenError, setFullscreenError] = useState('')
  const [openingAssignmentId, setOpeningAssignmentId] = useState(null)

  async function handleOpenAssignment(item) {
    if (openingAssignmentId === item.id) return
    markAssignmentSeen(studentId, item)
    const action = resolveAssignmentAction(item)

    const isResumingExam =
      item.mode === 'exam' &&
      item.monitorFullscreen === true &&
      normalizeAssignmentStatus(item.status) === 'in_progress' &&
      action.target.endsWith('/editor')

    if (isResumingExam && !document.fullscreenElement) {
      setFullscreenError('')
      setOpeningAssignmentId(item.id)
      const fullscreenTarget = document.documentElement
      if (typeof fullscreenTarget?.requestFullscreen !== 'function') {
        setFullscreenError(
          'Trình duyệt này không hỗ trợ toàn màn hình. Hãy mở bài thi bằng trình duyệt được hỗ trợ.',
        )
        setOpeningAssignmentId(null)
        return
      }

      try {
        await fullscreenTarget.requestFullscreen()
      } catch {
        setFullscreenError(
          'Chưa thể bật toàn màn hình. Hãy thử lại để tiếp tục làm bài thi.',
        )
        setOpeningAssignmentId(null)
        return
      }
    }

    navigate(action.target, { state: { assignment: item } })
  }

  if (items.length === 0) {
    return (
      <div className="flex flex-col items-center justify-center gap-2 rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-6 py-10 text-center">
        <p className="text-[16px] font-semibold text-[var(--color-text-primary)]">{emptyTitle}</p>
        <p className="max-w-[460px] text-[14px] text-[var(--color-text-secondary)]">
          {emptyDescription}
        </p>
        {emptyActionLabel && onEmptyAction && (
          <div className="pt-2">
            <WiseFiButton variant="outline" onClick={onEmptyAction}>
              {emptyActionLabel}
            </WiseFiButton>
          </div>
        )}
      </div>
    )
  }

  return (
    <div className="flex flex-col gap-3">
      {fullscreenError && (
        <p
          role="alert"
          className="rounded-[10px] border border-red-200 bg-red-50 px-3 py-2 text-[13px] text-red-800"
        >
          {fullscreenError}
        </p>
      )}
      {items.map((item) => {
        const normalizedStatus = normalizeAssignmentStatus(item.status)
        const meta = STATUS_META[item.status] || STATUS_META[normalizedStatus] || STATUS_META.not_started
        const action = resolveAssignmentAction(item)
        const isNew = isAssignmentNew(studentId, item)
        const modeLabel = item.mode === 'exam' ? 'Exam' : 'Practice'
        const durationLabel = item.durationSeconds
          ? `${Math.ceil(item.durationSeconds / 60)} phút`
          : null
        const dueTimestamp = item.dueAt || item.deadlineAt
        const showClassNameMeta =
          showClassCode && item.classroomName && item.classroomName !== item.classroomCode

        return (
          <article
            key={item.id}
            onClick={() => handleOpenAssignment(item)}
            role="button"
            tabIndex={0}
            onKeyDown={(event) => {
              if (event.key === 'Enter' || event.key === ' ') {
                event.preventDefault()
                handleOpenAssignment(item)
              }
            }}
            className="flex cursor-pointer flex-col justify-between gap-4 rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] p-4 transition-colors hover:border-[var(--color-border-teacher)] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[var(--color-action-teacher)] sm:flex-row sm:items-center sm:p-5"
          >
            <div className="min-w-0 space-y-2">
              <div className="flex flex-wrap items-center gap-2">
                <WiseFiBadge tone={meta.tone}>{meta.label}</WiseFiBadge>
                <WiseFiBadge tone="gray">{modeLabel}</WiseFiBadge>
                {showClassCode && item.classroomCode && (
                  <WiseFiBadge tone="blue">{item.classroomCode}</WiseFiBadge>
                )}
                {isNew && <WiseFiBadge tone="solidBlue">New</WiseFiBadge>}
              </div>

              <h3 className="text-[16px] font-semibold leading-[22px] text-[var(--color-text-primary)]">
                {item.title}
              </h3>

              <p className="text-[13px] text-[var(--color-text-secondary)]">
                {[
                  showClassNameMeta ? `Lớp: ${item.classroomName}` : null,
                  durationLabel ? `Thời lượng: ${durationLabel}` : null,
                  dueTimestamp ? `Hạn nộp: ${formatDateTime(dueTimestamp)}` : null,
                  item.assignedAt ? `Giao lúc: ${formatDateTime(item.assignedAt)}` : null,
                  normalizedStatus === 'results_available' && item.score != null
                    ? `Điểm: ${item.score}`
                    : null,
                ]
                  .filter(Boolean)
                  .join(' · ')}
              </p>
            </div>

            <WiseFiButton
              variant={action.variant}
              className="shrink-0 self-start sm:self-auto"
              onClick={(event) => {
                event.stopPropagation()
                handleOpenAssignment(item)
              }}
            >
              {action.label}
            </WiseFiButton>
          </article>
        )
      })}
    </div>
  )
}
