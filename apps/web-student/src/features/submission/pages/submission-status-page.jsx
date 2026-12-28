import { useCallback, useEffect, useMemo, useState } from 'react'
import { AssessmentFeedback } from '@wisefi/ui/components/assessment-feedback'
import { WiseFiBadge, WiseFiButton } from '../../dashboard/components/wisefi-primitives.jsx'
import { writingDraftApi } from '../../writing/api/writing-draft-api.js'
import { submissionApi } from '../api/submission-api.js'
import {
  SUBMISSION_HEADLINES,
  WAITING_FOR_TEACHER_MESSAGE,
  buildSubmissionViewModel,
} from '../lib/submission-status.js'

function formatDateTime(iso) {
  if (!iso) return '—'
  try {
    return new Intl.DateTimeFormat('vi-VN', {
      day: '2-digit',
      month: '2-digit',
      year: 'numeric',
      hour: '2-digit',
      minute: '2-digit',
      second: '2-digit',
    }).format(new Date(iso))
  } catch {
    return '—'
  }
}

export function SubmissionStatusPage({
  assignmentId,
  initialAssignment = null,
  routeHints = {},
  viewMode = 'confirmation',
  onOpenDetailedResults,
  onOpenPreExam,
  onBackToClass,
  onBackToDashboard,
  onUnauthorized,
}) {
  const [serverData, setServerData] = useState(null)
  const [submittedDraft, setSubmittedDraft] = useState(null)
  const [loading, setLoading] = useState(true)
  const [refreshing, setRefreshing] = useState(false)
  const [fetchError, setFetchError] = useState(null)
  const [showInlineDetails, setShowInlineDetails] = useState(viewMode === 'results')

  useEffect(() => {
    if (viewMode === 'results') {
      setShowInlineDetails(true)
    }
  }, [viewMode])

  const loadStatus = useCallback(
    async ({ silent = false } = {}) => {
      if (!assignmentId) return
      if (silent) {
        setRefreshing(true)
      } else {
        setLoading(true)
      }
      setFetchError(null)
      try {
        const data = await submissionApi.getSubmissionStatus(assignmentId)
        setServerData(data)
      } catch (err) {
        if (err?.status === 401) {
          await onUnauthorized?.()
          return
        }
        if (!silent) {
          setFetchError(err?.status === 404 ? 'not_found' : 'network')
        }
      } finally {
        if (silent) {
          setRefreshing(false)
        } else {
          setLoading(false)
        }
      }
    },
    [assignmentId, onUnauthorized],
  )

  useEffect(() => {
    loadStatus()
  }, [loadStatus])

  useEffect(() => {
    if (!assignmentId) return
    let active = true
    writingDraftApi
      .getDraft(assignmentId)
      .then((data) => {
        if (active) {
          setSubmittedDraft(data)
        }
      })
      .catch(() => {
        // Ignore if draft endpoint is unavailable for this fixture
      })
    return () => {
      active = false
    }
  }, [assignmentId])

  const vm = useMemo(
    () => buildSubmissionViewModel(serverData, initialAssignment, routeHints),
    [initialAssignment, routeHints, serverData],
  )

  const waitingForResult = vm?.submissionState === 'submitted' || vm?.submissionState === 'auto_submitted' ||
    ['queued', 'processing'].includes(vm?.automaticResult?.analysisStatus)
  useEffect(() => {
    if (!waitingForResult) return undefined
    const interval = window.setInterval(() => {
      loadStatus({ silent: true })
    }, 5000)
    return () => window.clearInterval(interval)
  }, [loadStatus, waitingForResult])

  if (loading && !vm) {
    return (
      <div
        className="h-[260px] animate-pulse rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] p-6"
        aria-busy="true"
      />
    )
  }

  if (fetchError === 'network' && !vm) {
    return (
      <section className="flex flex-col items-center justify-center gap-3 rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-6 py-16 text-center">
        <h1 className="text-[18px] font-semibold text-[var(--color-text-primary)]">
          Không thể tải trạng thái bài nộp
        </h1>
        <p className="max-w-[440px] text-[14px] text-[var(--color-text-secondary)]">
          Vui lòng kiểm tra kết nối máy chủ rồi nhấn thử lại.
        </p>
        <div className="flex flex-wrap items-center justify-center gap-2">
          <WiseFiButton variant="outline" onClick={onBackToDashboard}>
            ← Quay lại Lớp học của tôi
          </WiseFiButton>
          <WiseFiButton variant="primary" onClick={() => loadStatus()}>
            Thử lại
          </WiseFiButton>
        </div>
      </section>
    )
  }

  if (fetchError === 'not_found' || !vm) {
    return (
      <section className="flex flex-col items-center justify-center gap-3 rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-6 py-16 text-center">
        <h1 className="text-[18px] font-semibold text-[var(--color-text-primary)]">
          Không tìm thấy bài nộp
        </h1>
        <p className="max-w-[440px] text-[14px] text-[var(--color-text-secondary)]">
          Bài tập không tồn tại hoặc thuộc lớp học bạn chưa tham gia.
        </p>
        <WiseFiButton variant="soft" onClick={onBackToDashboard}>
          ← Quay lại Lớp học của tôi
        </WiseFiButton>
      </section>
    )
  }

  if (vm.submissionState === 'not_submitted') {
    return (
      <section className="flex flex-col items-center justify-center gap-3 rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-6 py-14 text-center">
        <WiseFiBadge tone="blue">Chờ làm</WiseFiBadge>
        <h1 className="text-[20px] font-bold text-[var(--color-text-primary)]">{vm.title}</h1>
        <p className="max-w-[460px] text-[14px] text-[var(--color-text-secondary)]">
          Bạn chưa nộp bài tập này. Hãy kiểm tra thông tin bài trước khi bắt đầu làm bài.
        </p>
        <div className="flex flex-wrap items-center justify-center gap-2 pt-1">
          <WiseFiButton variant="outline" onClick={onBackToDashboard}>
            ← Quay lại Lớp học của tôi
          </WiseFiButton>
          {onOpenPreExam && (
            <WiseFiButton variant="primary" onClick={onOpenPreExam}>
              Xem thông tin bài làm →
            </WiseFiButton>
          )}
        </div>
      </section>
    )
  }

  const isResultsAvailable = vm.teacherApproved
  const automaticResult = vm.automaticResult
  const isAutoSubmitted = vm.autoSubmitted
  const itemEntries = vm.publishedItemResults ? Object.entries(vm.publishedItemResults) : []
  const topicEntries = Array.isArray(vm.publishedTopicAnalysis) ? vm.publishedTopicAnalysis : []

  return (
    <section className="space-y-5 rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] p-5 sm:p-7">
      {/* Header & Primary Submission Banner (AC1, AC3, AC4) */}
      <div className="space-y-2">
        <div className="flex flex-wrap items-center gap-2">
          {automaticResult ? (
            <WiseFiBadge tone="green">Đã chấm tự động</WiseFiBadge>
          ) : isResultsAvailable ? (
            <WiseFiBadge tone="green">{SUBMISSION_HEADLINES.RESULTS_AVAILABLE}</WiseFiBadge>
          ) : isAutoSubmitted ? (
            <WiseFiBadge tone="amber">{SUBMISSION_HEADLINES.AUTO_SUBMITTED}</WiseFiBadge>
          ) : (
            <WiseFiBadge tone="blue">{SUBMISSION_HEADLINES.SUBMITTED}</WiseFiBadge>
          )}
          <WiseFiBadge tone="gray">{vm.mode === 'exam' ? 'Exam' : 'Practice'}</WiseFiBadge>
          {vm.classroomCode && <WiseFiBadge tone="blue">{vm.classroomCode}</WiseFiBadge>}
        </div>

        <h1 className="text-[22px] font-bold leading-[30px] text-[var(--color-text-primary)] sm:text-[24px] sm:leading-[32px]">
          {vm.title}
        </h1>
        <p className="text-[14px] text-[var(--color-text-secondary)]">
          {[
            vm.classroomName ? `Lớp học: ${vm.classroomCode} · ${vm.classroomName}` : null,
            vm.teacherName ? `Giáo viên: ${vm.teacherName}` : null,
          ]
            .filter(Boolean)
            .join(' · ')}
        </p>
      </div>

      {/* Confirmation / Auto-submit / Published Callout */}
      {automaticResult ? (
        <div className="rounded-[14px] border border-[var(--color-border-default)] p-4 sm:p-5">
          {isAutoSubmitted && (
            <p className="mb-4 text-sm font-medium text-amber-800" role="status">
              Hết giờ. Bài đã được nộp tự động lúc {formatDateTime(vm.cutoffAt)}.
            </p>
          )}
          <AssessmentFeedback result={automaticResult} />
        </div>
      ) : isResultsAvailable ? (
        <div
          role="status"
          className="space-y-2 rounded-[14px] border border-[#a7f3d0] bg-[var(--color-bg-student-soft)] p-4 text-[var(--color-text-student)] sm:p-5"
        >
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div>
              <p className="text-[16px] font-bold">{SUBMISSION_HEADLINES.RESULTS_AVAILABLE}</p>
              <p className="mt-0.5 text-[13px] opacity-95">
                Giáo viên đã kiểm duyệt và công bố kết quả chính thức cho bài nộp của bạn.
              </p>
            </div>
            {vm.publishedScore != null && (
              <div className="rounded-[12px] bg-white px-4 py-2 text-right shadow-xs">
                <p className="text-[11px] font-semibold uppercase tracking-wide text-[var(--color-text-secondary)]">
                  Điểm chính thức
                </p>
                <p className="text-[22px] font-bold text-[var(--color-text-student)]">
                  {vm.publishedScore}
                  <span className="text-[13px] font-medium text-[var(--color-text-secondary)]">
                    {' '}
                    / 10
                  </span>
                </p>
              </div>
            )}
          </div>
          {isAutoSubmitted && (
            <p className="text-[12px] font-medium opacity-90">
              Ghi chú nộp bài: {SUBMISSION_HEADLINES.AUTO_SUBMITTED} (Cutoff:{' '}
              {formatDateTime(vm.cutoffAt)})
            </p>
          )}
        </div>
      ) : isAutoSubmitted ? (
        /* AC3: Auto-submitted on timeout with cutoff timestamp */
        <div
          role="status"
          className="space-y-2 rounded-[14px] border border-[#fde68a] bg-[var(--color-bg-warning-soft)] p-4 text-[var(--color-text-warning)] sm:p-5"
        >
          <p className="text-[16px] font-bold">{SUBMISSION_HEADLINES.AUTO_SUBMITTED}</p>
          <p className="text-[13px] leading-[20px]">
            Thời gian làm bài đã kết thúc nên hệ thống tự động thu bài của bạn tại mốc giới hạn (cutoff). Bài làm đã được lưu an toàn và chuyển vào hàng đợi chờ giáo viên duyệt.
          </p>
        </div>
      ) : (
        /* AC1: Manual submission confirmation / Success Screen */
        <div
          role="status"
          data-testid="submission-success-card"
          className="flex items-start gap-4 rounded-[14px] border border-[#a7f3d0] bg-[var(--color-bg-student-soft)] p-4 text-[var(--color-text-student)] sm:p-5"
        >
          <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full bg-[#10b981] text-white">
            <svg
              aria-hidden="true"
              className="h-6 w-6"
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              strokeWidth="2.5"
              strokeLinecap="round"
              strokeLinejoin="round"
            >
              <path d="M20 6 9 17l-5-5" />
            </svg>
          </div>
          <div className="space-y-1">
            <p className="text-[18px] font-bold">Submission Successful!</p>
            <p className="text-[14px] leading-[20px] text-[var(--color-text-primary)]">
              Your exam has been submitted successfully.
            </p>
            <p className="text-[12px] text-[var(--color-text-secondary)]">
              Kết quả sẽ được hiển thị tại trang này ngay sau khi giáo viên hoàn tất kiểm duyệt.
            </p>
          </div>
        </div>
      )}

      {/* Timestamps & Review Status Metadata Grid */}
      <div className="grid grid-cols-1 gap-3 rounded-[14px] bg-[var(--color-bg-canvas)] p-4 sm:grid-cols-3">
        <div className="space-y-1 rounded-[10px] bg-[var(--color-bg-surface)] p-3.5">
          <p className="text-[12px] font-medium text-[var(--color-text-secondary)]">
            Thời điểm nộp bài
          </p>
          <p className="text-[14px] font-semibold text-[var(--color-text-primary)]">
            {formatDateTime(vm.submittedAt)}
          </p>
        </div>

        <div className="space-y-1 rounded-[10px] bg-[var(--color-bg-surface)] p-3.5">
          <p className="text-[12px] font-medium text-[var(--color-text-secondary)]">
            {isAutoSubmitted ? 'Mốc hết giờ (Cutoff Timestamp)' : 'Hình thức ghi nhận'}
          </p>
          <p className="text-[14px] font-semibold text-[var(--color-text-primary)]">
            {isAutoSubmitted ? formatDateTime(vm.cutoffAt) : 'Học sinh chủ động nộp bài'}
          </p>
        </div>

        <div className="space-y-1 rounded-[10px] bg-[var(--color-bg-surface)] p-3.5">
          <p className="text-[12px] font-medium text-[var(--color-text-secondary)]">
            {automaticResult ? 'Thời điểm chấm' : isResultsAvailable ? 'Thời điểm công bố' : 'Trạng thái chấm duyệt'}
          </p>
          <p className="text-[14px] font-semibold text-[var(--color-text-primary)]">
            {isResultsAvailable || automaticResult ? formatDateTime(vm.gradedAt) : WAITING_FOR_TEACHER_MESSAGE}
          </p>
        </div>
      </div>

      {/* AC2: Waiting for teacher review card (Strictly NO AI draft score leaked) */}
      {!isResultsAvailable && !automaticResult && (
        <div className="space-y-3 rounded-[14px] border border-[var(--color-border-default)] bg-[var(--color-bg-canvas)] p-4 sm:p-5">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div className="space-y-0.5">
              <p className="text-[15px] font-semibold text-[var(--color-text-primary)]">
                {WAITING_FOR_TEACHER_MESSAGE}
              </p>
              <p className="text-[13px] text-[var(--color-text-secondary)]">
                Bài làm đang chờ giáo viên xem xét và phê duyệt kết quả. Điểm số và nhận xét chi tiết chỉ được hiển thị sau khi giáo viên chính thức công bố.
              </p>
            </div>
            <WiseFiButton
              variant="outline"
              disabled={refreshing}
              onClick={() => loadStatus({ silent: true })}
            >
              {refreshing ? 'Đang kiểm tra…' : 'Làm mới trạng thái'}
            </WiseFiButton>
          </div>
        </div>
      )}

      {/* AC4: Published Result Details */}
      {isResultsAvailable && showInlineDetails && (
        <div className="space-y-4 rounded-[14px] border border-[var(--color-border-default)] bg-[var(--color-bg-canvas)] p-4 sm:p-5">
          <h2 className="text-[16px] font-semibold text-[var(--color-text-primary)]">
            Chi tiết kết quả đã công bố
          </h2>

          {(vm.correctCount != null || vm.incorrectCount != null || vm.blankCount != null) && (
            <div className="grid grid-cols-3 gap-3">
              <div className="rounded-[10px] bg-[var(--color-bg-surface)] p-3">
                <p className="text-[12px] text-[var(--color-text-secondary)]">Câu đúng</p>
                <p className="text-[16px] font-bold text-[var(--color-text-student)]">
                  {vm.correctCount ?? 0}
                </p>
              </div>
              <div className="rounded-[10px] bg-[var(--color-bg-surface)] p-3">
                <p className="text-[12px] text-[var(--color-text-secondary)]">Câu chưa đúng</p>
                <p className="text-[16px] font-bold text-[var(--color-text-danger)]">
                  {vm.incorrectCount ?? 0}
                </p>
              </div>
              <div className="rounded-[10px] bg-[var(--color-bg-surface)] p-3">
                <p className="text-[12px] text-[var(--color-text-secondary)]">Bỏ trống</p>
                <p className="text-[16px] font-bold text-[var(--color-text-primary)]">
                  {vm.blankCount ?? 0}
                </p>
              </div>
            </div>
          )}

          {itemEntries.length > 0 && (
            <div className="space-y-2">
              <p className="text-[13px] font-semibold text-[var(--color-text-primary)]">
                Nhận xét theo mục bài làm
              </p>
              <div className="space-y-2">
                {itemEntries.map(([itemKey, detail]) => (
                  <div
                    key={itemKey}
                    className="rounded-[10px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-3.5 py-2.5 text-[13px]"
                  >
                    <p className="font-semibold text-[var(--color-text-primary)]">
                      Mục {itemKey.toUpperCase()}
                    </p>
                    <p className="mt-0.5 text-[var(--color-text-secondary)]">
                      {typeof detail === 'object' && detail !== null
                        ? detail.feedback || detail.comment || 'Đã hoàn thành chấm duyệt.'
                        : String(detail)}
                    </p>
                  </div>
                ))}
              </div>
            </div>
          )}

          {topicEntries.length > 0 && (
            <div className="space-y-2">
              <p className="text-[13px] font-semibold text-[var(--color-text-primary)]">
                Chủ điểm kiến thức
              </p>
              <div className="flex flex-wrap gap-2">
                {topicEntries.map((entry, idx) => (
                  <WiseFiBadge key={entry.topic || idx} tone="blue">
                    {entry.topic || `Chủ điểm #${idx + 1}`}
                  </WiseFiBadge>
                ))}
              </div>
            </div>
          )}

          {itemEntries.length === 0 &&
            topicEntries.length === 0 &&
            vm.correctCount == null && (
              <p className="text-[13px] text-[var(--color-text-secondary)]">
                Điểm tổng kết đã được giáo viên xác nhận ({vm.publishedScore ?? '—'} / 10).
              </p>
            )}
        </div>
      )}

      {/* Read-only view of submitted Multiple Choice and Essay answers */}
      {submittedDraft &&
        (submittedDraft.assignment?.questions?.length > 0 || submittedDraft.content) && (
          <div
            data-testid="readonly-submitted-answers"
            className="space-y-4 rounded-[14px] border border-[var(--color-border-default)] bg-[var(--color-bg-canvas)] p-4 sm:p-5"
          >
            <div className="flex flex-wrap items-center justify-between gap-2">
              <h2 className="text-[16px] font-semibold text-[var(--color-text-primary)]">
                Bài làm đã nộp (Chế độ chỉ đọc)
              </h2>
              <WiseFiBadge tone="gray">Read-only</WiseFiBadge>
            </div>

            {submittedDraft.assignment?.questions?.length > 0 ? (
              <div className="space-y-3">
                {submittedDraft.assignment.questions.map((question, index) => {
                  const ans = submittedDraft.answers?.[question.id] ?? ''
                  const optionEntries = question.options ? Object.entries(question.options) : []
                  const isChoice = optionEntries.length > 0
                  const status = automaticResult?.details.items?.[question.id]?.status
                  const gradeLabel = {
                    correct: 'Đúng', incorrect: 'Sai', blank: 'Bỏ trống', review: 'Nhận xét riêng',
                  }[status]
                  return (
                    <div
                      key={question.id}
                      className="space-y-2 rounded-[12px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] p-3.5"
                    >
                      <div className="flex items-center gap-2">
                        <WiseFiBadge tone="blue">Câu {index + 1}</WiseFiBadge>
                        {question.topic && <WiseFiBadge tone="gray">{question.topic}</WiseFiBadge>}
                        {gradeLabel && (
                          <WiseFiBadge tone={status === 'correct' ? 'green' : status === 'incorrect' ? 'red' : 'gray'}>
                            {gradeLabel}
                          </WiseFiBadge>
                        )}
                      </div>
                      <p className="text-[14px] font-medium text-[var(--color-text-primary)]">
                        {question.prompt}
                      </p>
                      {isChoice ? (
                        <div className="grid grid-cols-1 gap-1.5 sm:grid-cols-2">
                          {optionEntries.map(([key, label]) => {
                            const selected = ans === key
                            return (
                              <div
                                key={key}
                                className={`rounded-[8px] border px-3 py-2 text-[13px] ${
                                  selected
                                    ? 'border-[var(--color-action-teacher)] bg-[var(--color-bg-teacher-soft)] font-semibold text-[var(--color-text-primary)]'
                                    : 'border-[var(--color-border-default)] bg-[var(--color-bg-canvas)] text-[var(--color-text-secondary)] opacity-75'
                                }`}
                              >
                                <span className="mr-1.5 font-bold">{key}.</span>
                                {label}
                              </div>
                            )
                          })}
                        </div>
                      ) : (
                        <div className="whitespace-pre-wrap rounded-[8px] border border-[var(--color-border-default)] bg-[var(--color-bg-canvas)] p-3 text-[13px] text-[var(--color-text-secondary)]">
                          {ans || 'Chưa có câu trả lời'}
                        </div>
                      )}
                    </div>
                  )
                })}
              </div>
            ) : (
              <div className="whitespace-pre-wrap rounded-[12px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] p-4 text-[14px] leading-[22px] text-[var(--color-text-secondary)]">
                {submittedDraft.content}
              </div>
            )}
          </div>
        )}

      <div className="flex flex-wrap items-center justify-between gap-3 border-t border-[var(--color-border-default)] pt-4">
        <div className="flex flex-wrap items-center gap-2">
          <WiseFiButton
            variant="primary"
            onClick={() =>
              vm.classroomId ? onBackToClass?.(vm.classroomId) : onBackToDashboard?.()
            }
          >
            Back to Assignments
          </WiseFiButton>
          <WiseFiButton variant="outline" onClick={onBackToDashboard}>
            Tất cả lớp học
          </WiseFiButton>
        </div>

        {isResultsAvailable && !showInlineDetails && (
          <WiseFiButton
            variant="primary"
            onClick={() => {
              setShowInlineDetails(true)
              onOpenDetailedResults?.(vm)
            }}
          >
            Xem chi tiết kết quả →
          </WiseFiButton>
        )}
      </div>
    </section>
  )
}
