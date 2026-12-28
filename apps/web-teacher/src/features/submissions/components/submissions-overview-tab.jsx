import { useEffect, useState } from 'react'
import { WiseFiBadge, WiseFiButton } from '../../dashboard/components/wisefi-primitives.jsx'
import { submissionsApi } from '../api/submissions-api.js'

const STATUS_META = {
  in_progress: { tone: 'red', label: 'Đang thi' },
  ai_processing: { tone: 'gray', label: 'Đang xử lý AI' },
  pending_review: { tone: 'amber', label: 'Chờ duyệt' },
  approved: { tone: 'blue', label: 'Đã duyệt' },
  sent: { tone: 'green', label: 'Đã gửi' },
}

const DISABLED_TOOLTIP = 'Tính năng đang phát triển'

function preventPlaceholderClick(event) {
  event.preventDefault()
}

function formatScorePair(aiDraftScore, teacherScore) {
  const ai = aiDraftScore != null ? Number(aiDraftScore).toFixed(1) : '—'
  const teacher = teacherScore != null ? Number(teacherScore).toFixed(1) : '—'
  return `${ai} / ${teacher}`
}

function formatSubmittedTime(isoString) {
  if (!isoString) return '—'
  const date = new Date(isoString)
  if (Number.isNaN(date.getTime())) return '—'
  return date.toLocaleTimeString('vi-VN', { hour: '2-digit', minute: '2-digit' })
}

function formatAssignmentDescription(item) {
  const parts = [`Đã nộp: ${item.submittedCount}/${item.studentCount}`]
  if (item.proctorWarningCount > 0) {
    parts.push(`${item.proctorWarningCount} học sinh có cảnh báo`)
  }
  if (item.tabLeaveCount > 0) {
    parts.push(`${item.tabLeaveCount} lượt rời tab`)
  }
  if (item.pendingReviewCount > 0) {
    parts.push(`${item.pendingReviewCount} bài chờ giáo viên duyệt`)
  } else if (item.aiProcessingCount > 0) {
    parts.push(`${item.aiProcessingCount} bài đang xử lý AI`)
  } else if (item.canReleaseResults) {
    parts.push('Sẵn sàng công bố kết quả')
  }
  return parts.join(' · ')
}

function getAssignmentBadge(item) {
  if (item.status === 'pending_review') {
    return { tone: 'amber', label: `Chờ duyệt (${item.pendingReviewCount})` }
  }
  if (item.status === 'ai_processing') {
    return { tone: 'gray', label: `Đang xử lý AI (${item.aiProcessingCount})` }
  }
  if (item.status === 'approved') {
    return { tone: 'blue', label: `Đã duyệt (${item.approvedCount})` }
  }
  return STATUS_META[item.status] || { tone: 'gray', label: 'Đã giao' }
}

function OverviewSkeleton() {
  return (
    <div className="flex flex-col gap-4" aria-busy="true" aria-label="Đang tải bài nộp và giám sát">
      <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
        {[1, 2, 3].map((idx) => (
          <div
            key={idx}
            className="h-[74px] animate-pulse rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)]"
          />
        ))}
      </div>
      <div className="h-[112px] animate-pulse rounded-[14px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)]" />
      <div className="h-[220px] animate-pulse rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)]" />
    </div>
  )
}

export function SubmissionsOverviewTab({ classId, onOpenAssignmentSubmissions }) {
  const [data, setData] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(false)
  const [reloadTick, setReloadTick] = useState(0)

  useEffect(() => {
    if (!classId) return undefined
    let active = true
    const controller = new AbortController()
    setLoading(true)
    setError(false)
    submissionsApi
      .getClassOverview(classId, controller.signal)
      .then((res) => {
        if (!active) return
        setData(res)
        setLoading(false)
      })
      .catch((err) => {
        if (!active || err?.name === 'AbortError') return
        setData(null)
        setError(true)
        setLoading(false)
      })
    return () => {
      active = false
      controller.abort()
    }
  }, [classId, reloadTick])

  if (loading) {
    return <OverviewSkeleton />
  }

  if (error || !data) {
    return (
      <div className="flex flex-col items-center justify-center gap-3 rounded-[14px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-6 py-12 text-center">
        <p className="text-[14px] font-medium text-[var(--color-text-secondary)]">
          Không thể tải tổng quan bài nộp và giám sát.
        </p>
        <WiseFiButton variant="soft" onClick={() => setReloadTick((n) => n + 1)}>
          Thử lại
        </WiseFiButton>
      </div>
    )
  }

  const { kpis, assignments = [], preview } = data

  return (
    <div className="flex flex-col gap-[18px]">
      <section className="grid grid-cols-1 gap-4 sm:grid-cols-3" aria-label="Chỉ số bài nộp của lớp">
        <div className="flex flex-col gap-1 rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-4 py-3">
          <p className="text-[13px] font-medium leading-[18px] text-[var(--color-text-secondary)]">
            Bài thi đang mở
          </p>
          <p className="text-[18px] font-semibold leading-[26px] text-[var(--color-text-primary)]">
            {kpis?.openExamCount ?? 0}
          </p>
        </div>
        <div className="flex flex-col gap-1 rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-4 py-3">
          <p className="text-[13px] font-medium leading-[18px] text-[var(--color-text-secondary)]">
            Đã nộp · bài đang thi
          </p>
          <p className="text-[18px] font-semibold leading-[26px] text-[var(--color-text-teacher)]">
            {kpis?.activeExamSubmittedCount ?? 0} lượt
          </p>
        </div>
        <div className="flex flex-col gap-1 rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-4 py-3">
          <p className="text-[13px] font-medium leading-[18px] text-[var(--color-text-secondary)]">
            Bài nộp đã công bố
          </p>
          <p className="text-[18px] font-semibold leading-[26px] text-[var(--color-text-primary)]">
            {kpis?.publishedSubmissionCount ?? 0}
          </p>
        </div>
      </section>

      <div className="flex items-center justify-between">
        <h2 className="text-[18px] font-semibold leading-[26px] text-[var(--color-text-primary)]">
          Bài có lượt nộp
        </h2>
        <span className="text-[13px] font-medium text-[var(--color-text-secondary)]">
          {assignments.length} bài
        </span>
      </div>

      {assignments.length === 0 ? (
        <div className="rounded-[14px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-6 py-12 text-center">
          <p className="text-[14px] font-medium text-[var(--color-text-secondary)]">
            Chưa có bài thi hoặc bài tập nào có lượt nộp trong lớp này.
          </p>
        </div>
      ) : (
        <section className="flex flex-col gap-3" aria-label="Danh sách bài có lượt nộp">
          {assignments.map((item) => {
            const badge = getAssignmentBadge(item)
            const hasPendingReview = item.status === 'pending_review'
            return (
              <article
                key={item.id}
                className="flex flex-col justify-between gap-4 rounded-[14px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-[18px] py-4 shadow-[0px_2px_6px_0px_#0f172a0f] sm:flex-row sm:items-center"
              >
                <div className="flex min-w-0 flex-1 flex-col gap-1.5">
                  <WiseFiBadge tone={badge.tone} className="w-fit">
                    {badge.label}
                  </WiseFiBadge>
                  <h3 className="text-[15px] font-semibold leading-[22px] text-[var(--color-text-primary)]">
                    {item.title}
                  </h3>
                  <p className="text-[13px] font-medium leading-[18px] text-[var(--color-text-secondary)]">
                    {formatAssignmentDescription(item)}
                  </p>
                </div>

                <div className="flex shrink-0 flex-wrap items-center gap-2 self-start sm:self-auto">
                  <WiseFiButton
                    variant="soft"
                    onClick={() => onOpenAssignmentSubmissions?.(item.id)}
                  >
                    Xem bài nộp &amp; Log →
                  </WiseFiButton>
                  {hasPendingReview && (
                    <WiseFiButton
                      variant="primary"
                      aria-disabled="true"
                      title={DISABLED_TOOLTIP}
                      className="cursor-not-allowed"
                      onClick={preventPlaceholderClick}
                    >
                      Chấm &amp; Duyệt AI →
                    </WiseFiButton>
                  )}
                </div>
              </article>
            )
          })}
        </section>
      )}

      {preview && preview.rows?.length > 0 && (
        <section
          className="flex flex-col gap-1.5 rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-[18px] py-[14px]"
          aria-label="Bài nộp mẫu"
        >
          <h3 className="pb-1 text-[16px] font-semibold text-[var(--color-text-primary)]">
            Bài nộp mẫu · {preview.assignmentTitle}
          </h3>
          <div className="overflow-x-auto">
            <div className="min-w-[600px]">
              <div className="grid grid-cols-3 gap-3 rounded-[8px] bg-[#f8fafc] px-3 py-2 text-[11px] font-bold text-[var(--color-text-secondary)]">
                <span>HỌC SINH · MÃ · GIỜ NỘP</span>
                <span>AI NHÁP / ĐIỂM GV</span>
                <span>TRẠNG THÁI / NHẬT KÝ</span>
              </div>
              {preview.rows.map((row) => {
                const statusLabel = STATUS_META[row.reviewStatus]?.label || row.reviewStatus
                return (
                  <div
                    key={row.attemptId}
                    className="grid grid-cols-3 gap-3 rounded-[8px] px-3 py-2 text-[13px] font-medium text-[var(--color-text-primary)] even:bg-[#f8fafc]"
                  >
                    <span className="truncate">
                      {row.studentName} · {row.studentDisplayCode} · {formatSubmittedTime(row.submittedAt)}
                    </span>
                    <span>{formatScorePair(row.aiDraftScore, row.teacherScore)}</span>
                    <span className="truncate">
                      {statusLabel} · {row.proctorLabel}
                    </span>
                  </div>
                )
              })}
            </div>
          </div>
        </section>
      )}
    </div>
  )
}
