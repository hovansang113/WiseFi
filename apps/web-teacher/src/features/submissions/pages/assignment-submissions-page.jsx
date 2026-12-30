import { useEffect, useState } from 'react'
import { useNavigate, useSearchParams } from 'react-router'
import { WiseFiBadge, WiseFiButton } from '../../dashboard/components/wisefi-primitives.jsx'
import { submissionsApi } from '../api/submissions-api.js'
import { ExamReviewPanel } from '../components/exam-review-panel.jsx'
import { ExportScoresModal } from '../../progress/components/export-scores-modal.jsx'
import { AdditionalTextUploadDialog } from '../components/additional-text-upload-dialog.jsx'

const STATUS_FILTERS = [
  { id: 'all', label: 'Tất cả', countKey: 'all' },
  { id: 'ai_processing', label: 'Đang xử lý AI', countKey: 'aiProcessing' },
  { id: 'pending_review', label: 'Chờ duyệt', countKey: 'pendingReview' },
  { id: 'flagged_for_review', label: 'Cần xem lại', countKey: 'flaggedForReview' },
  { id: 'approved', label: 'Đã duyệt', countKey: 'approved' },
  { id: 'sent', label: 'Released', countKey: 'sent' },
]

const REVIEW_BADGE_MAP = {
  ai_processing: { tone: 'gray', label: 'Đang xử lý AI' },
  pending_review: { tone: 'amber', label: 'Chờ duyệt' },
  approved: { tone: 'blue', label: 'Đã duyệt' },
  sent: { tone: 'green', label: 'Released' },
}

const PROCTOR_TONE_MAP = {
  normal: 'green',
  warning: 'amber',
  danger: 'red',
}

const VALID_FILTER_IDS = new Set(STATUS_FILTERS.map((item) => item.id))

function formatScorePair(aiDraftScore, teacherScore) {
  const ai = aiDraftScore != null ? Number(aiDraftScore).toFixed(1) : '—'
  const teacher = teacherScore != null ? Number(teacherScore).toFixed(1) : '—'
  return `${ai} / ${teacher}`
}

function formatSubmittedTimestamp(isoString) {
  if (!isoString) return '—'
  const date = new Date(isoString)
  if (Number.isNaN(date.getTime())) return '—'
  const now = new Date()
  const time = date.toLocaleTimeString('vi-VN', { hour: '2-digit', minute: '2-digit' })
  if (date.toDateString() === now.toDateString()) {
    return `Nộp ${time}`
  }
  const day = date.toLocaleDateString('vi-VN', { day: '2-digit', month: '2-digit' })
  return `Nộp ${time} · ${day}`
}

function SubmissionsSkeleton() {
  return (
    <div className="flex flex-col gap-[18px]" aria-busy="true" aria-label="Đang tải danh sách bài nộp">
      <div className="h-[44px] animate-pulse rounded-[10px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)]" />
      <div className="h-[42px] animate-pulse rounded-[12px] bg-[var(--color-bg-subtle)]" />
      <div className="h-[320px] animate-pulse rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)]" />
    </div>
  )
}

export function AssignmentSubmissionsPage({ classId, assignmentId, onBack, onAssignmentLoaded }) {
  const navigate = useNavigate()
  const [searchParams, setSearchParams] = useSearchParams()
  const rawStatus = searchParams.get('status') || 'all'
  const activeStatus = VALID_FILTER_IDS.has(rawStatus) ? rawStatus : 'all'

  const [data, setData] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(false)
  const [reloadTick, setReloadTick] = useState(0)
  const [publishing, setPublishing] = useState(false)
  const [publishError, setPublishError] = useState(false)
  const [publishResult, setPublishResult] = useState(null)
  const [exportOpen, setExportOpen] = useState(false)
  const [uploadOpen, setUploadOpen] = useState(false)

  function refreshSubmissions() {
    setReloadTick((value) => value + 1)
  }

  async function publishAll() {
    setPublishing(true)
    setPublishError(false)
    try {
      const result = await submissionsApi.releaseApprovedExamResults(classId, assignmentId); setPublishResult(result)
      refreshSubmissions()
    } catch {
      setPublishError(true)
    } finally {
      setPublishing(false)
    }
  }

  useEffect(() => {
    if (!classId || !assignmentId) return undefined
    let active = true
    const controller = new AbortController()
    setLoading(true)
    setError(false)
    submissionsApi
      .getAssignmentSubmissions(classId, assignmentId, activeStatus, controller.signal)
      .then((res) => {
        if (!active) return
        setData(res)
        onAssignmentLoaded?.(res.assignment)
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
  }, [classId, assignmentId, activeStatus, reloadTick, onAssignmentLoaded])

  const handleSelectStatus = (nextStatus) => {
    if (nextStatus === activeStatus) return
    setSearchParams(nextStatus === 'all' ? {} : { status: nextStatus }, { replace: true })
  }

  if (loading && !data) {
    return <SubmissionsSkeleton />
  }

  if (error || !data) {
    return (
      <div className="flex flex-col items-center justify-center gap-3 rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-6 py-16 text-center">
        <h1 className="text-[18px] font-bold text-[var(--color-text-primary)]">
          Không thể tải danh sách bài nộp
        </h1>
        <p className="text-[14px] text-[var(--color-text-secondary)]">
          Bài tập không tồn tại hoặc bạn không có quyền xem dữ liệu của lớp này.
        </p>
        <div className="flex gap-2">
          <WiseFiButton variant="soft" onClick={onBack}>
            ← Quay lại lớp
          </WiseFiButton>
          <WiseFiButton variant="primary" onClick={() => setReloadTick((n) => n + 1)}>
            Thử lại
          </WiseFiButton>
        </div>
      </div>
    )
  }

  const { assignment, counts, canReleaseResults, allSent, submissions = [] } = data
  const activeFilterLabel = STATUS_FILTERS.find((item) => item.id === activeStatus)?.label || 'Tất cả'

  return (
    <div className="flex flex-col gap-[18px]">
      <div className="rounded-[10px] border border-[#e2e8f0] bg-[var(--color-bg-surface)] px-[18px] py-3 text-[13px] font-medium text-[var(--color-text-secondary)]">
        Tín hiệu giám sát khi làm bài chỉ dùng để giáo viên tham khảo, không ảnh hưởng điểm số.
      </div>

      {publishResult && <p role="status" className="text-sm text-[var(--color-text-secondary)]">Released {publishResult.releasedCount} reviewed submissions. {publishResult.skippedCount > 0 ? `${publishResult.skippedCount} remain pending review.` : "No unfinished submissions were skipped."}</p>}
      {publishError && <p role="alert" className="text-sm text-red-700">Không công bố được kết quả. Vui lòng thử lại.</p>}
      {assignment.mode === 'exam' && canReleaseResults && (
        <section
          className="flex flex-col justify-between gap-4 rounded-[14px] border border-[var(--color-border-teacher)] bg-[var(--color-bg-teacher-soft)] px-5 py-4 sm:flex-row sm:items-center"
          aria-label="Sẵn sàng công bố kết quả"
        >
          <div className="flex flex-col gap-1">
            <h2 className="text-[15px] font-semibold text-[var(--color-text-primary)]">
              Release all fully verified submissions
            </h2>
            <p className="text-[13px] text-[var(--color-text-secondary)]">
              Học sinh sẽ thấy điểm và nhận xét sau khi bạn công bố kết quả cho cả lớp.
            </p>
          </div>
          <WiseFiButton
            variant="primary"
            disabled={publishing}
            className="shrink-0 self-start sm:self-auto"
            onClick={publishAll}
          >
            {publishing ? 'Releasing…' : 'Release All Reviewed →'}
          </WiseFiButton>
        </section>
      )}

      {!canReleaseResults && allSent && (
        <div className="flex items-center justify-between rounded-[12px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-5 py-3 text-[13px] font-medium text-[var(--color-text-secondary)]">
          <span>Đã gửi kết quả cho toàn bộ {counts.sent} bài nộp trong đợt này.</span>
          <WiseFiBadge tone="green">Hoàn tất trả bài</WiseFiBadge>
        </div>
      )}

      <div className="flex flex-wrap items-center gap-2" role="group" aria-label="Lọc theo trạng thái bài nộp">
        {STATUS_FILTERS.map((filter) => {
          const isActive = activeStatus === filter.id
          const count = counts?.[filter.countKey] ?? 0
          return (
            <WiseFiButton
              key={filter.id}
              variant={isActive ? 'soft' : 'outline'}
              aria-pressed={isActive}
              onClick={() => handleSelectStatus(filter.id)}
            >
              {filter.label} ({count})
            </WiseFiButton>
          )
        })}
      </div>

      <section
        className="flex flex-col gap-3 rounded-[16px] border border-[#e2e8f0] bg-[var(--color-bg-surface)] p-5 shadow-[0px_2px_6px_0px_#0f172a0f]"
        aria-label="Bảng danh sách bài nộp"
        aria-busy={loading}
      >
        <div className="flex flex-wrap items-center justify-between gap-2">
          <h1 className="text-[16px] font-bold text-[var(--color-text-primary)]">
            {assignment.title}
          </h1>
          <div className="flex flex-wrap items-center gap-2">
            {assignment.mode === 'exam' && <WiseFiButton variant="outline" onClick={() => setUploadOpen(true)}>Upload Additional Text Submissions</WiseFiButton>}
            <WiseFiBadge tone="green">
              Đã nộp {assignment.submittedCount}/{assignment.studentCount}
            </WiseFiBadge>
            <WiseFiButton
              variant="outline"
              className="px-3.5 py-1.5 text-[13px]"
              onClick={() => setExportOpen(true)}
            >
              Xuất bảng điểm
            </WiseFiButton>
          </div>
        </div>

        <div className="hidden grid-cols-[minmax(200px,1.4fr)_130px_130px_170px_170px] items-center gap-3 rounded-[10px] bg-[#f8fafc] px-[14px] py-[10px] text-[11px] font-bold text-[var(--color-text-muted)] md:grid">
          <span>HỌC SINH</span>
          <span>TRẠNG THÁI</span>
          <span>AI NHÁP / ĐIỂM GV</span>
          <span>GIÁM SÁT</span>
          <span className="text-right">THAO TÁC</span>
        </div>

        {submissions.length === 0 ? (
          <div className="rounded-[12px] border border-dashed border-[var(--color-border-default)] px-6 py-12 text-center">
            <p className="text-[14px] font-medium text-[var(--color-text-secondary)]">
              {activeStatus === 'all'
                ? 'Chưa có học sinh nào nộp bài.'
                : `Không có bài nộp nào ở trạng thái "${activeFilterLabel}".`}
            </p>
          </div>
        ) : (
          <div className="flex flex-col gap-3">
            {submissions.map((item) => {
              const statusBadge = REVIEW_BADGE_MAP[item.reviewStatus] || REVIEW_BADGE_MAP.ai_processing
              const proctorTone = PROCTOR_TONE_MAP[item.proctorAlert?.level] || 'green'
              const isPendingReview = item.reviewStatus === 'pending_review'
              return (
                <article
                  key={item.attemptId}
                  className="grid grid-cols-1 items-center gap-3 rounded-[12px] border border-[#e2e8f0] bg-[var(--color-bg-surface)] p-[14px] md:grid-cols-[minmax(200px,1.4fr)_130px_130px_170px_170px]"
                >
                  <div className="flex min-w-0 flex-col gap-0.5">
                    <p className="truncate text-[14px] font-bold text-[var(--color-text-primary)]">
                      {item.studentName}
                    </p>
                    <p className="truncate text-[12px] text-[var(--color-text-muted)]">
                      {item.studentDisplayCode} · {formatSubmittedTimestamp(item.submittedAt)}
                    </p>
                  </div>

                  <div>
                    <WiseFiBadge tone={statusBadge.tone}>{statusBadge.label}</WiseFiBadge>
                  </div>

                  <p className="text-[14px] font-bold text-[var(--color-text-teacher)]">
                    {formatScorePair(item.aiDraftScore, item.teacherScore)}
                  </p>

                  <div>
                    <WiseFiBadge tone={proctorTone}>
                      {item.proctorAlert?.count > 0 ? `${item.proctorAlert.count} cảnh báo · ${item.proctorAlert.label}` : item.proctorAlert?.label || 'Bình thường'}
                    </WiseFiBadge>
                  </div>

                  <div className="flex md:justify-end">
                    <WiseFiButton
                      variant={isPendingReview ? 'primary' : 'soft'}
                      onClick={() => navigate(`/classes/${classId}/assignments/${assignmentId}/submissions/${item.attemptId}/review`)}
                    >
                      {isPendingReview ? 'Chấm & Duyệt AI →' : 'Xem bài nộp →'}
                    </WiseFiButton>
                  </div>
                </article>
              )
            })}
          </div>
        )}
      </section>
      <ExportScoresModal
        open={exportOpen}
        classId={classId}
        assignmentId={assignmentId}
        onClose={() => setExportOpen(false)}
      />
      {uploadOpen && <AdditionalTextUploadDialog classId={classId} assignmentId={assignmentId} onClose={() => setUploadOpen(false)} onComplete={refreshSubmissions} />}
    </div>
  )
}
