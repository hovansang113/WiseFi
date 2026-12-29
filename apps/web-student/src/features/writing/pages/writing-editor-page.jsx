import { useState } from 'react'
import { cn } from '@wisefi/ui/lib/utils'
import { WiseFiBadge, WiseFiButton } from '../../dashboard/components/wisefi-primitives.jsx'
import { ProctoringStatusNotice } from '../../proctoring/proctoring-status-notice.jsx'
import { ListeningPlayer } from '../components/listening-player.jsx'
import {
  formatRemainingTime,
  formatSavedTime,
  SAVE_STATES,
  useWritingDraft,
} from '../hooks/use-writing-draft.js'
import { validateExamSubmission } from '../lib/submission-validation.js'
import { countWords, evaluateWordCount } from '../lib/word-count.js'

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
        text: 'Saving...',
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
        text: 'Save failed',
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
    if (minWords === maxWords) {
      return `Khoảng ${minWords} từ`
    }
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
  tabMonitoring,
  loadingAssignment = false,
  onBackToClass,
  onBackToDashboard,
  onUnauthorized,
  onDraftLoaded,
  onSubmitted,
}) {
  const {
    content,
    answers,
    wordCount,
    saveState,
    savedAt,
    remainingSeconds,
    attemptStatus,
    submittedAt,
    deadlineAt,
    timeExpired,
    loading: loadingDraft,
    loadError,
    submitting,
    submitError,
    clearSubmitError,
    serverAssignment,
    editable,
    restoredFromLocal,
    hasUnsavedChanges,
    onChangeContent,
    onChangeAnswer,
    saveNow,
    submitNow,
    reloadDraft,
  } = useWritingDraft({
    assignmentId,
    studentId: student?.id,
    onUnauthorized,
    onDraftLoaded,
    onSubmitted,
  })

  const [validationResult, setValidationResult] = useState(null)
  const [confirmDialogOpen, setConfirmDialogOpen] = useState(false)

  const assignment = serverAssignment
    ? { ...routeAssignment, ...serverAssignment }
    : routeAssignment || null

  if ((loadingAssignment && !assignment) || loadingDraft) {
    return (
      <div className="space-y-5">
        <div className="h-[88px] animate-pulse rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] p-6" />
        <div className="h-[420px] animate-pulse rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] p-6" />
      </div>
    )
  }

  if (loadError) {
    const isForbidden = loadError.status === 403
    return (
      <section className="flex flex-col items-center justify-center gap-3 rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-6 py-16 text-center">
        <h1 className="text-[18px] font-semibold text-[var(--color-text-primary)]">
          {isForbidden ? 'Bạn không có quyền truy cập bài tập này' : 'Không thể tải bài làm'}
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

  const title = assignment?.title || `Bài tập #${assignmentId}`
  const isExamMode = assignment?.mode === 'exam'
  const monitoringPaused = isExamMode && Boolean(tabMonitoring?.requiresResume)
  const canEdit = editable && !monitoringPaused
  const questions = Array.isArray(assignment?.questions) ? assignment.questions : []
  const sections = Array.isArray(assignment?.sections) ? assignment.sections : []
  const hasTeacherQuestions = questions.length > 0

  const deadlineLabel = formatDeadline(assignment?.deadlineAt || assignment?.dueAt)
  const remainingLabel =
    isExamMode && remainingSeconds != null ? formatRemainingTime(remainingSeconds) : null
  const durationLabel =
    isExamMode && assignment?.durationSeconds
      ? `${Math.ceil(assignment.durationSeconds / 60)} phút`
      : null
  const saveStatus = resolveSaveStatusDisplay(saveState, savedAt)

  // Word counter applies only to standalone writing practice assignments (not Exam workflow)
  const showWordCounter = !isExamMode && !hasTeacherQuestions
  const minWords = showWordCounter ? (assignment?.minWords ?? assignment?.wordCountMin ?? null) : null
  const maxWords = showWordCounter ? (assignment?.maxWords ?? assignment?.wordCountMax ?? null) : null
  const wordLimitLabel = resolveWordLimitLabel(minWords, maxWords)
  const wordEval = evaluateWordCount(wordCount, minWords, maxWords)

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

  const prompt =
    assignment?.prompt ||
    assignment?.instructions ||
    assignment?.description ||
    'Hãy hoàn thành bài làm của bạn bên dưới. Hệ thống tự động lưu mỗi 30 giây.'

  const findSectionStartingAt = (questionNumber) =>
    sections.find((sec) => sec.firstQuestion === questionNumber)

  const issueByQuestionNumber = new Map(
    (validationResult?.issues || []).map((issue) => [issue.questionNumber, issue]),
  )

  const scrollToQuestion = (questionNumber) => {
    if (typeof document === 'undefined') return
    const target =
      document.getElementById(`exam-question-${questionNumber}`) ||
      document.getElementById('standalone-writing-editor')
    if (target) {
      target.scrollIntoView({ behavior: 'smooth', block: 'center' })
    }
  }

  const handleRequestSubmit = () => {
    if (!canEdit) return
    clearSubmitError?.()
    const result = validateExamSubmission({
      questions,
      answers,
      content,
      minWords,
      maxWords,
    })
    if (!result.valid) {
      setValidationResult(result)
      if (result.questionNumbers.length > 0) {
        scrollToQuestion(result.questionNumbers[0])
      }
      return
    }
    setValidationResult(null)
    setConfirmDialogOpen(true)
  }

  const handleConfirmManualSubmit = async () => {
    if (!canEdit) return
    const ok = await submitNow({ timedOut: false, contentSnapshot: content })
    if (ok) {
      setConfirmDialogOpen(false)
    }
  }

  const handleAnswerChange = (questionId, value) => {
    if (!canEdit) return
    onChangeAnswer(questionId, value)
    if (validationResult) {
      setValidationResult(null)
    }
  }

  const handleContentChange = (value) => {
    if (!canEdit) return
    onChangeContent(value)
    if (validationResult) {
      setValidationResult(null)
    }
  }

  return (
    <div className="flex flex-col gap-5">
      <section
        data-testid="exam-sticky-header"
        className="sticky top-[var(--student-header-offset,0px)] z-10 flex flex-col justify-between gap-3 rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-5 py-4 shadow-xs sm:flex-row sm:items-center"
      >
        <div className="min-w-0 space-y-1">
          <div className="flex flex-wrap items-center gap-2">
            {assignment?.classroomCode && (
              <WiseFiBadge tone="blue">{assignment.classroomCode}</WiseFiBadge>
            )}
            <WiseFiBadge tone="gray">{isExamMode ? 'Exam' : 'Practice'}</WiseFiBadge>
            {durationLabel && <WiseFiBadge tone="gray">Thời lượng: {durationLabel}</WiseFiBadge>}
            {deadlineLabel && <WiseFiBadge tone="amber">Hạn nộp: {deadlineLabel}</WiseFiBadge>}
          </div>
          <h1 className="truncate text-[20px] font-bold leading-[28px] text-[var(--color-text-primary)] sm:text-[22px]">
            {title}
          </h1>
        </div>

        <div className="flex flex-wrap items-center gap-2 shrink-0">
          {remainingLabel && (
            <WiseFiBadge
              tone={remainingSeconds <= 300 ? 'red' : 'blue'}
              className="min-w-[116px] justify-center text-center tabular-nums"
              data-testid="exam-countdown-timer"
              aria-live="off"
            >
              Còn lại {remainingLabel}
            </WiseFiBadge>
          )}
          <WiseFiBadge
            tone={saveStatus.tone}
            className="min-w-[196px] justify-center text-center tabular-nums"
            data-testid="draft-save-status"
          >
            {saveStatus.text}
          </WiseFiBadge>
          {assignment?.classroomId && (
            <WiseFiButton variant="soft" onClick={() => onBackToClass(assignment.classroomId)}>
              ← Về lớp {assignment.classroomCode || ''}
            </WiseFiButton>
          )}
          {canEdit && (
            <WiseFiButton
              variant="primary"
              disabled={submitting || monitoringPaused}
              onClick={handleRequestSubmit}
              data-testid="submit-exam-button"
            >
              {submitting ? 'Đang nộp...' : 'Nộp bài →'}
            </WiseFiButton>
          )}
        </div>
      </section>

      {isExamMode && tabMonitoring && <ProctoringStatusNotice monitoring={tabMonitoring} />}

      {!editable && !timeExpired && (
        <div
          role="status"
          data-testid="readonly-submission-banner"
          className="flex flex-wrap items-center justify-between gap-3 rounded-[12px] border border-[#fed7aa] bg-[var(--color-bg-warning-soft)] px-4 py-3 text-[13px] font-medium text-[var(--color-text-warning)]"
        >
          <div className="space-y-0.5">
            <p>Bài tập này đã được nộp hoặc hết thời gian làm bài nên đang ở chế độ chỉ đọc.</p>
            {submittedAt && (
              <p className="text-[12px] opacity-90">
                Thời gian nộp chính thức: {formatDeadline(submittedAt)}
                {attemptStatus === 'timed_out' && deadlineAt
                  ? ` · Mốc hết giờ (Cutoff): ${formatDeadline(deadlineAt)}`
                  : ''}
              </p>
            )}
          </div>
          <WiseFiButton
            variant="outline"
            onClick={() =>
              assignment?.classroomId
                ? onBackToClass(assignment.classroomId)
                : onBackToDashboard()
            }
          >
            Back to Assignments
          </WiseFiButton>
        </div>
      )}

      {submitError && (
        <div
          role="alert"
          className="rounded-[12px] border border-[var(--color-text-danger)] bg-[#fef2f2] px-4 py-3 text-[13px] font-medium text-[var(--color-text-danger)]"
        >
          {submitError}
        </div>
      )}

      {validationResult && !validationResult.valid && (
        <div
          role="alert"
          data-testid="submission-validation-error"
          className="space-y-2.5 rounded-[12px] border border-[var(--color-text-danger)] bg-[#fef2f2] px-4 py-3.5 text-[13px] text-[var(--color-text-danger)]"
        >
          <p className="font-semibold">
            Không thể nộp bài: còn {validationResult.incompleteCount} câu hỏi chưa hoàn thành hoặc chưa đạt yêu cầu (Câu{' '}
            {validationResult.questionNumbers.join(', ')}).
          </p>
          <div className="flex flex-wrap items-center gap-2">
            <span className="text-[12px] font-medium">Chuyển nhanh đến câu cần sửa:</span>
            {validationResult.questionNumbers.map((qNum) => (
              <button
                key={qNum}
                type="button"
                onClick={() => scrollToQuestion(qNum)}
                className="cursor-pointer rounded-[8px] border border-[var(--color-text-danger)] bg-white px-2.5 py-1 text-[12px] font-semibold text-[var(--color-text-danger)] hover:bg-[#fee2e2]"
              >
                Câu {qNum}
              </button>
            ))}
          </div>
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

      {hasTeacherQuestions ? (
        <section className="flex flex-col gap-5 rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] p-5 sm:p-6">
          {assignment?.instructions && (
            <div className="rounded-[12px] bg-[var(--color-bg-canvas)] px-4 py-3 text-[14px] text-[var(--color-text-secondary)]">
              <strong className="text-[var(--color-text-primary)]">Hướng dẫn: </strong>
              {assignment.instructions}
            </div>
          )}

          <div className="flex flex-col gap-6">
            {questions.map((question, index) => {
              const questionNumber = index + 1
              const section = findSectionStartingAt(questionNumber)
              const currentAnswer = answers[question.id] ?? ''
              const optionEntries = question.options ? Object.entries(question.options) : []
              const isChoice = optionEntries.length > 0

              return (
                <div key={question.id} className="flex flex-col gap-4">
                  {section && (
                    <div className="space-y-2 rounded-[12px] border border-[var(--color-border-default)] bg-[var(--color-bg-canvas)] p-4">
                      {section.part && (
                        <p className="text-[12px] font-bold uppercase tracking-[0.06em] text-[var(--color-text-teacher)]">
                          {section.part}
                        </p>
                      )}
                      {section.title && (
                        <h2 className="text-[15px] font-semibold text-[var(--color-text-primary)]">
                          {section.title}
                        </h2>
                      )}
                      {section.readingPassage && (
                        <p className="whitespace-pre-wrap rounded-[10px] bg-[var(--color-bg-surface)] p-3.5 text-[14px] leading-[22px] text-[var(--color-text-primary)]">
                          {section.readingPassage}
                        </p>
                      )}
                      {section.listening && (
                        <ListeningPlayer key={assignmentId} assignmentId={assignmentId}
                          enabled={canEdit && !timeExpired && !submitting && attemptStatus === 'in_progress'}
                          stopOnHidden={Boolean(assignment.monitorTab)} />
                      )}
                    </div>
                  )}

                  <article
                    id={`exam-question-${questionNumber}`}
                    className={cn(
                      'scroll-mt-[170px] space-y-3 rounded-[14px] border bg-[var(--color-bg-surface)] p-4 sm:p-5',
                      issueByQuestionNumber.has(questionNumber)
                        ? 'border-[var(--color-text-danger)] ring-1 ring-[var(--color-text-danger)]/30'
                        : 'border-[var(--color-border-default)]',
                    )}
                  >
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <div className="flex flex-wrap items-center gap-2">
                        <WiseFiBadge tone="blue">Câu {questionNumber}</WiseFiBadge>
                        {question.topic && <WiseFiBadge tone="gray">{question.topic}</WiseFiBadge>}
                        {!isChoice && (question.minWords != null || question.maxWords != null) && (
                          <WiseFiBadge tone="gray">
                            {resolveWordLimitLabel(question.minWords, question.maxWords)}
                          </WiseFiBadge>
                        )}
                      </div>
                      <div className="flex items-center gap-2">
                        {!isChoice && (question.type === 'ESSAY' || question.minWords != null || question.maxWords != null) && (() => {
                          const wc = countWords(currentAnswer)
                          const ev = evaluateWordCount(wc, question.minWords, question.maxWords)
                          const tone =
                            ev.status === 'below_min' || ev.status === 'above_max'
                              ? 'red'
                              : ev.status === 'within_range'
                                ? 'green'
                                : 'gray'
                          const counterLabel =
                            question.maxWords != null
                              ? ev.status === 'above_max'
                                ? `${wc} / ${question.maxWords} words - Maximum ${question.maxWords} words allowed.`
                                : `${wc} / ${question.maxWords} words`
                              : `${wc} từ`
                          return (
                            <WiseFiBadge tone={tone} className="tabular-nums">
                              {counterLabel}
                            </WiseFiBadge>
                          )
                        })()}
                        {question.points != null && (
                          <span className="text-[12px] font-semibold text-[var(--color-text-secondary)]">
                            {question.points} điểm
                          </span>
                        )}
                      </div>
                    </div>

                    {issueByQuestionNumber.has(questionNumber) && (
                      <p className="text-[12px] font-semibold text-[var(--color-text-danger)]">
                        {issueByQuestionNumber.get(questionNumber).message}
                      </p>
                    )}

                    <p className="whitespace-pre-wrap text-[15px] font-medium leading-[23px] text-[var(--color-text-primary)]">
                      {question.prompt}
                    </p>

                    {question.hint && (
                      <p className="text-[13px] italic text-[var(--color-text-muted)]">
                        Gợi ý: {question.hint}
                      </p>
                    )}

                    {isChoice ? (
                      <div className="grid grid-cols-1 gap-2 sm:grid-cols-2">
                        {optionEntries.map(([optionKey, optionLabel]) => {
                          const selected = currentAnswer === optionKey
                          return (
                            <label
                              key={optionKey}
                              className={cn(
                                'flex cursor-pointer items-start gap-3 rounded-[12px] border px-3.5 py-2.5 text-[14px] transition-colors',
                                selected
                                  ? 'border-[var(--color-action-teacher)] bg-[var(--color-bg-teacher-soft)] text-[var(--color-text-primary)]'
                                  : 'border-[var(--color-border-default)] bg-[var(--color-bg-surface)] text-[var(--color-text-secondary)] hover:bg-[#f8fafc]',
                                !canEdit && 'cursor-not-allowed opacity-75',
                              )}
                            >
                              <input
                                type="radio"
                                name={`question-${question.id}`}
                                value={optionKey}
                                checked={selected}
                                disabled={!canEdit}
                                onChange={() => handleAnswerChange(question.id, optionKey)}
                                className="mt-1 accent-[var(--color-action-teacher)]"
                              />
                              <span>
                                <strong className="mr-1.5 text-[var(--color-text-primary)]">
                                  {optionKey}.
                                </strong>
                                {optionLabel}
                              </span>
                            </label>
                          )
                        })}
                      </div>
                    ) : (
                      <textarea
                        aria-label={`Câu trả lời câu ${questionNumber}`}
                        value={currentAnswer}
                        onChange={(event) => handleAnswerChange(question.id, event.target.value)}
                        readOnly={!canEdit}
                        placeholder="Nhập câu trả lời của bạn tại đây..."
                        rows={question.type === 'ESSAY' ? 8 : 2}
                        className={cn(
                          'w-full resize-y rounded-[12px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] p-3.5 text-[15px] leading-[24px] text-[var(--color-text-primary)] placeholder:text-[var(--color-text-muted)] focus:border-[var(--color-action-teacher)] focus:outline-none focus:ring-2 focus:ring-[var(--color-action-teacher)]/20',
                          !canEdit &&
                            'cursor-not-allowed bg-[var(--color-bg-canvas)] text-[var(--color-text-secondary)]',
                        )}
                      />
                    )}
                  </article>
                </div>
              )
            })}
          </div>

          <div className="flex flex-wrap items-center justify-between gap-3 border-t border-[var(--color-border-default)] pt-4">
            <p className="text-[12px] text-[var(--color-text-muted)]">
              Tự động lưu mỗi 30 giây khi có thay đổi
              {hasUnsavedChanges ? ' · Có thay đổi chưa lưu' : ''}
            </p>
            <div className="flex flex-wrap items-center gap-2">
              <WiseFiButton
                variant="outline"
                disabled={!canEdit || saveState === SAVE_STATES.SAVING || !hasUnsavedChanges}
                onClick={() => void saveNow()}
              >
                {saveState === SAVE_STATES.SAVING ? 'Đang lưu...' : 'Lưu nháp'}
              </WiseFiButton>
              {canEdit && (
                <WiseFiButton
                  variant="primary"
                  disabled={submitting || monitoringPaused}
                  onClick={handleRequestSubmit}
                >
                  {submitting ? 'Đang nộp...' : 'Nộp bài →'}
                </WiseFiButton>
              )}
            </div>
          </div>
        </section>
      ) : (
        <div className="grid grid-cols-1 gap-5 lg:grid-cols-12">
          <aside className="flex flex-col gap-4 rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] p-5 lg:col-span-4">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <h2 className="text-[16px] font-semibold text-[var(--color-text-primary)]">Đề bài</h2>
              {showWordCounter && (
                <WiseFiBadge tone="blue" data-testid="word-limit-badge">
                  {wordLimitLabel}
                </WiseFiBadge>
              )}
            </div>

            <p className="whitespace-pre-wrap text-[14px] leading-[22px] text-[var(--color-text-secondary)]">
              {prompt}
            </p>

            {showWordCounter && (minWords != null || maxWords != null) && (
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
              {showWordCounter && (
                <WiseFiBadge
                  tone={wordCounterTone}
                  data-testid="live-word-counter"
                  aria-live="polite"
                >
                  {wordCounterText}
                </WiseFiBadge>
              )}
            </div>

            <textarea
              id="standalone-writing-editor"
              aria-label="Nội dung bài viết"
              value={content}
              onChange={(event) => handleContentChange(event.target.value)}
              readOnly={!canEdit}
              placeholder="Bắt đầu viết bài của bạn tại đây..."
              rows={14}
              className={cn(
                'min-h-[320px] w-full resize-y rounded-[12px] border bg-[var(--color-bg-surface)] p-4 text-[15px] leading-[24px] text-[var(--color-text-primary)] placeholder:text-[var(--color-text-muted)] focus:outline-none focus:ring-2',
                !showWordCounter || wordEval.isValid
                  ? 'border-[var(--color-border-default)] focus:border-[var(--color-action-teacher)] focus:ring-[var(--color-action-teacher)]/20'
                  : 'border-[var(--color-text-danger)] focus:border-[var(--color-text-danger)] focus:ring-[var(--color-text-danger)]/20',
                !canEdit &&
                  'cursor-not-allowed bg-[var(--color-bg-canvas)] text-[var(--color-text-secondary)]',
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
                  disabled={!canEdit || saveState === SAVE_STATES.SAVING || !hasUnsavedChanges}
                  onClick={() => void saveNow()}
                >
                  {saveState === SAVE_STATES.SAVING ? 'Đang lưu...' : 'Lưu nháp'}
                </WiseFiButton>
                {canEdit && (
                  <WiseFiButton
                    variant="primary"
                    disabled={submitting || monitoringPaused}
                    onClick={handleRequestSubmit}
                  >
                    {submitting ? 'Đang nộp...' : 'Nộp bài →'}
                  </WiseFiButton>
                )}
              </div>
            </div>
          </section>
        </div>
      )}

      {confirmDialogOpen && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-[#0f1729]/45 p-4"
          role="dialog"
          aria-modal="true"
          aria-labelledby="confirm-submit-dialog-title"
          data-testid="confirm-submit-dialog"
        >
          <div className="w-full max-w-[440px] space-y-4 rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] p-6 shadow-xl">
            <h2
              id="confirm-submit-dialog-title"
              className="text-[18px] font-bold text-[var(--color-text-primary)]"
            >
              Confirm Submission
            </h2>
            <p className="text-[14px] leading-[22px] text-[var(--color-text-secondary)]">
              Are you sure you want to submit your exam? You will not be able to edit your answers after submission.
            </p>
            <div className="flex flex-wrap items-center justify-end gap-2 pt-2">
              <WiseFiButton
                variant="outline"
                disabled={submitting || monitoringPaused}
                onClick={() => setConfirmDialogOpen(false)}
              >
                Cancel
              </WiseFiButton>
              <WiseFiButton
                variant="primary"
                disabled={submitting || monitoringPaused}
                onClick={() => void handleConfirmManualSubmit()}
              >
                {submitting ? 'Đang nộp...' : 'Confirm Submission'}
              </WiseFiButton>
            </div>
          </div>
        </div>
      )}

      {timeExpired && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-[#0f1729]/55 p-4"
          role="dialog"
          aria-modal="true"
          aria-labelledby="time-expired-dialog-title"
          data-testid="time-expired-dialog"
        >
          <div className="w-full max-w-[440px] space-y-4 rounded-[16px] border border-[#fde68a] bg-[var(--color-bg-surface)] p-6 shadow-xl">
            <div className="flex items-center gap-2">
              <WiseFiBadge tone="amber">Hết giờ làm bài</WiseFiBadge>
            </div>
            <h2
              id="time-expired-dialog-title"
              className="text-[18px] font-bold text-[var(--color-text-primary)]"
            >
              Hết thời gian làm bài
            </h2>
            <p className="text-[14px] leading-[22px] text-[var(--color-text-secondary)]">
              Time is up! Your exam time has ended. Please confirm your submission.
            </p>
            <div className="flex flex-wrap items-center justify-end gap-2 pt-2">
              <WiseFiButton
                variant="primary"
                disabled={submitting}
                onClick={() => void submitNow({ timedOut: true, contentSnapshot: content })}
              >
                {submitting ? 'Đang nộp...' : 'Confirm Submission'}
              </WiseFiButton>
            </div>
          </div>
        </div>
      )}
    </div>
  )
}
