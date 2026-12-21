import { useState } from 'react'
import { cn } from '@wisefi/ui/lib/utils'
import { WiseFiBadge, WiseFiButton } from '../components/wisefi-primitives.jsx'

const CLASS_TABS = [
  { id: 'assignments', label: 'Bài thi & Bài tập' },
  { id: 'submissions', label: 'Bài nộp & Giám sát' },
  { id: 'grading', label: 'Chấm & Duyệt AI' },
  { id: 'progress', label: 'Tiến độ học viên' },
]

function getBadgeProps(assignment) {
  switch (assignment.status) {
    case 'in_progress':
      return { tone: 'red', label: 'Đang thi' }
    case 'pending_review':
      return { tone: 'amber', label: `Chờ duyệt (${assignment.pendingReviewCount})` }
    case 'published':
      return { tone: 'green', label: `Đã công bố (${assignment.readyCount || assignment.submittedCount})` }
    case 'approved':
      return { tone: 'blue', label: `Đã duyệt (${assignment.readyCount}/${assignment.submittedCount})` }
    default:
      return { tone: 'gray', label: 'Đã giao' }
  }
}

function getActionProps(assignment) {
  switch (assignment.status) {
    case 'in_progress':
      return { variant: 'soft', label: 'Xem bài nộp & Log →' }
    case 'pending_review':
      return { variant: 'primary', label: 'Chấm & Duyệt AI →' }
    case 'published':
      return { variant: 'outline', label: 'Xem bài nộp →' }
    case 'approved':
      return { variant: 'primary', label: 'Xem & Công bố →' }
    default:
      return { variant: 'soft', label: 'Chi tiết →' }
  }
}

function formatDescription(assignment) {
  if (assignment.description) return assignment.description
  if (assignment.status === 'in_progress') {
    const warnings = assignment.proctorWarningCount > 0 ? ` · ${assignment.proctorWarningCount} học sinh có cảnh báo` : ''
    const leaves = assignment.tabLeaveCount > 0 ? ` · ${assignment.tabLeaveCount} lượt rời tab` : ''
    return `Đã nộp: ${assignment.submittedCount}/${assignment.studentCount}${warnings}${leaves}`
  }
  if (assignment.status === 'pending_review') {
    return `AI đã chấm ${assignment.submittedCount}/${assignment.submittedCount} bài · ${assignment.pendingReviewCount} bài nộp chờ giáo viên duyệt`
  }
  if (assignment.status === 'published') {
    const avg = assignment.averageScore != null ? `Điểm TB: ${assignment.averageScore}/10 · ` : ''
    return `${avg}${assignment.readyCount}/${assignment.studentCount} bài nộp đã công bố`
  }
  return `Đã nộp: ${assignment.submittedCount}/${assignment.studentCount}`
}

export function ClassDetailPage({
  classroom,
  assignments = [],
  loading,
  onBack,
}) {
  const [activeTab, setActiveTab] = useState('assignments')

  if (loading) {
    return (
      <div className="flex flex-col gap-4" aria-busy="true" aria-label="Đang tải chi tiết lớp">
        <div className="h-[104px] animate-pulse rounded-[12px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)]" />
        <div className="h-[52px] animate-pulse rounded-[12px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)]" />
        <div className="h-[92px] animate-pulse rounded-[14px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)]" />
      </div>
    )
  }

  if (!classroom) {
    return (
      <div className="flex flex-col items-center justify-center gap-3 rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-6 py-16 text-center">
        <h1 className="text-[20px] font-bold text-[var(--color-text-primary)]">Không tìm thấy lớp học</h1>
        <p className="text-[14px] text-[var(--color-text-secondary)]">
          Lớp học này không tồn tại hoặc bạn chưa được phân công phụ trách.
        </p>
        <WiseFiButton variant="soft" onClick={onBack}>
          ← Quay lại Danh sách lớp
        </WiseFiButton>
      </div>
    )
  }

  const filteredAssignments =
    activeTab === 'grading'
      ? assignments.filter((a) => a.pendingReviewCount > 0)
      : assignments

  return (
    <div className="flex flex-col gap-[18px]">
      <section className="flex flex-col justify-between gap-4 rounded-[12px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-6 py-5 sm:flex-row sm:items-center">
        <div className="flex min-w-0 flex-col gap-1.5">
          <div className="flex flex-wrap items-center gap-2.5">
            <h1 className="text-[26px] font-bold leading-[34px] text-[var(--color-text-primary)]">
              {classroom.code}
            </h1>
            {classroom.pendingReviewCount > 0 && (
              <WiseFiBadge tone="amber">{classroom.pendingReviewCount} chờ duyệt</WiseFiBadge>
            )}
            {classroom.joinCode && (
              <WiseFiBadge tone="blue">Mã lớp: {classroom.joinCode}</WiseFiBadge>
            )}
          </div>
          <p className="text-[14px] leading-[21px] text-[var(--color-text-secondary)]">
            {classroom.studentCount} học sinh · Quản lý bài thi và bài tập của lớp
          </p>
        </div>

        <WiseFiButton variant="primary" className="shrink-0 self-start sm:self-auto">
          + Tạo đề &amp; Giao bài
        </WiseFiButton>
      </section>

      <div
        className="flex flex-wrap gap-2 rounded-[12px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-2 py-1.5 sm:flex-nowrap"
        role="tablist"
        aria-label="Điều hướng trong lớp"
      >
        {CLASS_TABS.map((tab) => {
          const isActive = activeTab === tab.id
          return (
            <button
              key={tab.id}
              type="button"
              role="tab"
              aria-selected={isActive}
              onClick={() => setActiveTab(tab.id)}
              className={cn(
                'flex flex-1 cursor-pointer items-center justify-center whitespace-nowrap rounded-[8px] px-3 py-[10px] text-[14px] font-semibold leading-[20px] transition-colors',
                isActive
                  ? 'bg-[var(--color-bg-teacher-soft)] text-[var(--color-text-teacher)]'
                  : 'text-[var(--color-text-secondary)] hover:bg-[#f8fafc]',
              )}
            >
              {tab.label}
            </button>
          )
        })}
      </div>

      <div className="flex items-center justify-between">
        <h2 className="text-[18px] font-semibold leading-[26px] text-[var(--color-text-primary)]">
          {CLASS_TABS.find((t) => t.id === activeTab)?.label}
        </h2>
        <span className="text-[13px] font-medium text-[var(--color-text-secondary)]">
          {filteredAssignments.length} bài
        </span>
      </div>

      {filteredAssignments.length === 0 ? (
        <div className="rounded-[14px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-6 py-12 text-center">
          <p className="text-[14px] font-medium text-[var(--color-text-secondary)]">
            {activeTab === 'grading'
              ? 'Không có bài nộp nào đang chờ duyệt trong lớp này.'
              : 'Lớp này chưa có bài thi hoặc bài tập nào.'}
          </p>
        </div>
      ) : (
        <section className="flex flex-col gap-3" aria-label="Danh sách bài thi và bài tập">
          {filteredAssignments.map((assignment) => {
            const badge = getBadgeProps(assignment)
            const action = getActionProps(assignment)
            return (
              <article
                key={assignment.id}
                className="flex flex-col justify-between gap-4 rounded-[14px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-[18px] py-4 shadow-[0px_2px_6px_0px_#0f172a0f] sm:flex-row sm:items-center"
              >
                <div className="flex min-w-0 flex-1 flex-col gap-1.5">
                  <WiseFiBadge tone={badge.tone} className="w-fit">
                    {badge.label}
                  </WiseFiBadge>
                  <h3 className="text-[15px] font-semibold leading-[22px] text-[var(--color-text-primary)]">
                    {assignment.title}
                  </h3>
                  <p className="text-[13px] font-medium leading-[18px] text-[var(--color-text-secondary)]">
                    {formatDescription(assignment)}
                  </p>
                </div>

                <WiseFiButton variant={action.variant} className="shrink-0 self-start sm:self-auto">
                  {action.label}
                </WiseFiButton>
              </article>
            )
          })}
        </section>
      )}
    </div>
  )
}
