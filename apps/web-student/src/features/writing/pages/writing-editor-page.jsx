import { cn } from '@wisefi/ui/lib/utils'
import { WiseFiBadge, WiseFiButton } from '../../dashboard/components/wisefi-primitives.jsx'
import { formatSavedTime, SAVE_STATES, useWritingDraft } from '../hooks/use-writing-draft.js'
import { evaluateWordCount } from '../lib/word-count.js'

function formatDeadline(iso) {
  if (!iso) return null
  try {
    return new Intl.DateTimeFormat('vi-VN', {
      day: '2-digit',
      month: '2-digit',
      year: 'numeric',
      hour: '2-digit',
      minute: '2-digit',
    }).format(new Date(iso))
  } catch {
    return null
  }
}

function resolveSaveStatusDisplay(saveState, savedAt) {
  switch (saveState) {
    case SAVE_STATES.SAVING:
      return {
        text: 'Saving draft...',
        tone: 'blue',
      }
    case SAVE_STATES.SAVED: {
      const timeLabel = formatSavedTime(savedAt)
      return {
        text: timeLabel ? `Draft saved at ${timeLabel}` : 'Draft saved',
        tone: 'green',
      }
    }
    case SAVE_STATES.OFFLINE:
      return {
        text: "You're offline. Draft will be saved when connection returns.",
        tone: 'amber',
      }
    case SAVE_STATES.ERROR:
      return {
        text: 'Unable to save draft',
        tone: 'red',
      }
    case SAVE_STATES.NOT_SAVED:
    default:
      return {
        text: 'Draft not saved yet',
        tone: 'gray',
      }
  }
}

function resolveWordLimitLabel(minWords, maxWords) {
  const hasMin = typeof minWords === 'number' && Number.isFinite(minWords) && minWords > 0
  const hasMax = typeof maxWords === 'number' && Number.isFinite(maxWords) && maxWords > 0

  if (hasMin && hasMax) {
    return `${minWords}–${maxWords} từ`
  }
  if (hasMin) {
    return `Tối thiểu ${minWords} từ`
  }
  if (hasMax) {
    return `Tối đa ${maxWords} từ`
  }
  return 'Không giới hạn số từ'
}

export function WritingEditorPage({
  assignmentId,
  assignment: routeAssignment,
  student,
  loadingAssignment = false,
  onBackToClass,
  onBackToDashboard,
  onUnauthorized,
}) {
  const {
    content,
    wordCount,
    saveState,
    savedAt,
    loading: loadingDraft,
    loadError,
    serverAssignment,
    editable,
    restoredFromLocal,
    hasUnsavedChanges,
    onChangeContent,
    saveNow,
    reloadDraft,
  } = useWritingDraft({
    assignmentId,
    studentId: student?.id,
    onUnauthorized,
  })

  const assignment = serverAssignment
    ? { ...routeAssignment, ...serverAssignment }
    : routeAssignment || null

  if ((loadingAssignment && !assignment) || loadingDraft) {
    return (
      <div className="grid grid-cols-1 gap-5 lg:grid-cols-12">
        <div className="h-[260px] animate-pulse rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] p-6 lg:col-span-4" />
        <div className="h-[420px] animate-pulse rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] p-6 lg:col-span-8" />
      </div>
    )
  }

  if (loadError) {
    const isForbidden = loadError.status === 403
    return (
      <section className="flex flex-col items-center justify-center gap-3 rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-6 py-16 text-center">
        <h1 className="text-[18px] font-semibold text-[var(--color-text-primary)]">
          {isForbidden ? 'Bạn không có quyền truy cập bài tập này' : 'Không thể tải bản nháp'}
        </h1>
        <p className="max-w-[460px] text-[14px] text-[var(--color-text-secondary)]">
          {isForbidden
            ? 'Vui lòng kiểm tra lại lớp học bạn đã tham gia.'
            : 'Đã xảy ra lỗi khi kết nối máy chủ. Bạn có thể thử tải lại.'}
        </p>
        <div className="flex flex-wrap items-center justify-center gap-2">
          {!isForbidden && (
            <WiseFiButton variant="primary" onClick={reloadDraft}>
              Thử lại
            </WiseFiButton>
          )}
          <WiseFiButton variant="outline" onClick={onBackToDashboard}>
            ← Quay lại Lớp học của tôi
          </WiseFiButton>
        </div>
      </section>
    )
  }

  const title = assignment?.title || `Bài viết #${assignmentId}`
  const prompt =
    assignment?.prompt ||
    assignment?.instructions ||
    assignment?.description ||
    'Hãy viết bài của bạn vào khung soạn thảo bên cạnh. Hệ thống sẽ tự động lưu nháp mỗi 30 giây.'
  const minWords = assignment?.minWords ?? null
  const maxWords = assignment?.maxWords ?? null
  const deadlineLabel = formatDeadline(assignment?.deadlineAt || assignment?.dueAt)
  const wordLimitLabel = resolveWordLimitLabel(minWords, maxWords)
  const wordEval = evaluateWordCount(wordCount, minWords, maxWords)
  const saveStatus = resolveSaveStatusDisplay(saveState, savedAt)

  const wordCounterTone =
    wordEval.status === 'below_min' || wordEval.status === 'above_max'
      ? 'red'
      : wordEval.status === 'within_range'
        ? 'green'
        : 'gray'

  const wordCounterText = (() => {
    const base =
      typeof maxWords === 'number' && maxWords > 0 ? `${wordCount} / ${maxWords} từ` : `${wordCount} từ`
    if (wordEval.status === 'below_min') {
      return `${base} (Chưa đạt tối thiểu ${minWords} từ)`
    }
    if (wordEval.status === 'above_max') {
      return `${base} (Vượt quá tối đa ${maxWords} từ)`
    }
    if (wordEval.status === 'within_range') {
      return `${base} (Hợp lệ)`
    }
    return base
  })()

  return (
    <div className="flex flex-col gap-5">
      <section className="flex flex-col justify-between gap-3 rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-5 py-4 sm:flex-row sm:items-center">
        <div className="min-w-0 space-y-1">
          <div className="flex flex-wrap items-center gap-2">
            {assignment?.classroomCode && (
              <WiseFiBadge tone="blue">{assignment.classroomCode}</WiseFiBadge>
            )}
            <WiseFiBadge tone="gray">
              {assignment?.mode === 'exam' ? 'Exam' : 'Practice'}
            </WiseFiBadge>
            {deadlineLabel && (
              <WiseFiBadge tone="amber">Hạn nộp: {deadlineLabel}</WiseFiBadge>
            )}
          </div>
          <h1 className="truncate text-[20px] font-bold leading-[28px] text-[var(--color-text-primary)] sm:text-[22px]">
            {title}
          </h1>
        </div>

        <div className="flex flex-wrap items-center gap-2 shrink-0">
          <WiseFiBadge tone={saveStatus.tone} data-testid="draft-save-status">
            {saveStatus.text}
          </WiseFiBadge>
          {assignment?.classroomId && (
            <WiseFiButton variant="soft" onClick={() => onBackToClass(assignment.classroomId)}>
              ← Về lớp {assignment.classroomCode || ''}
            </WiseFiButton>
          )}
        </div>
      </section>

      {!editable && (
        <div
          role="status"
          className="rounded-[12px] border border-[#fed7aa] bg-[var(--color-bg-warning-soft)] px-4 py-3 text-[13px] font-medium text-[var(--color-text-warning)]"
        >
          Bài tập này đã được nộp hoặc hết thời gian làm bài nên bản nháp đang ở chế độ chỉ đọc.
        </div>
      )}

      {restoredFromLocal && (
        <div
          role="status"
          className="rounded-[12px] border border-[var(--color-border-teacher)] bg-[var(--color-bg-teacher-soft)] px-4 py-3 text-[13px] font-medium text-[var(--color-text-teacher)]"
        >
          Đã khôi phục nội dung chưa đồng bộ từ trình duyệt. Hệ thống sẽ tự động lưu lên máy chủ.
        </div>
      )}

      <div className="grid grid-cols-1 gap-5 lg:grid-cols-12">
        <aside className="flex flex-col gap-4 rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] p-5 lg:col-span-4">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <h2 className="text-[16px] font-semibold text-[var(--color-text-primary)]">Đề bài</h2>
            <WiseFiBadge tone="blue" data-testid="word-limit-badge">
              {wordLimitLabel}
            </WiseFiBadge>
          </div>

          <p className="whitespace-pre-wrap text-[14px] leading-[22px] text-[var(--color-text-secondary)]">
            {prompt}
          </p>

          {(minWords != null || maxWords != null) && (
            <div className="grid grid-cols-2 gap-3 rounded-[12px] bg-[var(--color-bg-canvas)] p-3.5 text-[13px]">
              <div>
                <p className="text-[12px] text-[var(--color-text-muted)]">Số từ tối thiểu</p>
                <p className="font-semibold text-[var(--color-text-primary)]">
                  {minWords != null ? `${minWords} từ` : 'Không yêu cầu'}
                </p>
              </div>
              <div>
                <p className="text-[12px] text-[var(--color-text-muted)]">Số từ tối đa</p>
                <p className="font-semibold text-[var(--color-text-primary)]">
                  {maxWords != null ? `${maxWords} từ` : 'Không giới hạn'}
                </p>
              </div>
            </div>
          )}
        </aside>

        <section className="flex flex-col gap-4 rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] p-5 lg:col-span-8">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <h2 className="text-[16px] font-semibold text-[var(--color-text-primary)]">
              Bài làm của {student?.fullName || 'Học sinh'}
            </h2>
            <WiseFiBadge
              tone={wordCounterTone}
              data-testid="live-word-counter"
              aria-live="polite"
            >
              {wordCounterText}
            </WiseFiBadge>
          </div>

          <textarea
            aria-label="Nội dung bài viết"
            value={content}
            onChange={(event) => onChangeContent(event.target.value)}
            readOnly={!editable}
            placeholder="Bắt đầu viết bài của bạn tại đây..."
            rows={14}
            className={cn(
              'min-h-[320px] w-full resize-y rounded-[12px] border bg-[var(--color-bg-surface)] p-4 text-[15px] leading-[24px] text-[var(--color-text-primary)] placeholder:text-[var(--color-text-muted)] focus:outline-none focus:ring-2',
              wordEval.isValid
                ? 'border-[var(--color-border-default)] focus:border-[var(--color-action-teacher)] focus:ring-[var(--color-action-teacher)]/20'
                : 'border-[var(--color-text-danger)] focus:border-[var(--color-text-danger)] focus:ring-[var(--color-text-danger)]/20',
              !editable && 'cursor-not-allowed bg-[var(--color-bg-canvas)] text-[var(--color-text-secondary)]',
            )}
          />

          <div className="flex flex-wrap items-center justify-between gap-3 border-t border-[var(--color-border-default)] pt-3">
            <p className="text-[12px] text-[var(--color-text-muted)]">
              Tự động lưu mỗi 30 giây khi có thay đổi
              {hasUnsavedChanges ? ' · Có thay đổi chưa lưu' : ''}
            </p>
            <div className="flex items-center gap-2">
              <WiseFiButton
                variant="outline"
                disabled={!editable || saveState === SAVE_STATES.SAVING || !hasUnsavedChanges}
                onClick={() => void saveNow()}
              >
                {saveState === SAVE_STATES.SAVING ? 'Đang lưu...' : 'Lưu nháp'}
              </WiseFiButton>
            </div>
          </div>
        </section>
      </div>
    </div>
  )
}
