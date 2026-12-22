import { useState } from 'react'
import { AssignmentList, normalizeAssignmentStatus } from '../components/assignment-list.jsx'
import { WiseFiButton } from '../components/wisefi-primitives.jsx'

const FILTERS = [
  { key: 'all', label: 'Tất cả' },
  { key: 'not_started', label: 'Chờ làm' },
  { key: 'in_progress', label: 'Đang làm dở' },
  { key: 'submitted', label: 'Chờ duyệt' },
  { key: 'results_available', label: 'Đã công bố' },
]

export function ClassDetailPage({
  student,
  classDetail,
  loading = false,
  error = false,
  onRetry,
  onBackToClasses,
}) {
  const [filter, setFilter] = useState('all')

  if (loading) {
    return (
      <div className="h-[180px] animate-pulse rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] p-6" />
    )
  }

  if (error) {
    return (
      <section className="flex flex-col items-center justify-center gap-3 rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-6 py-16 text-center">
        <h2 className="text-[18px] font-semibold text-[var(--color-text-primary)]">
          Không thể tải dữ liệu lớp học
        </h2>
        <p className="max-w-[440px] text-[14px] text-[var(--color-text-secondary)]">
          Đã xảy ra lỗi khi tải thông tin lớp và danh sách bài được giao. Vui lòng thử lại.
        </p>
        <div className="flex flex-wrap items-center justify-center gap-2">
          <WiseFiButton variant="outline" onClick={onBackToClasses}>
            ← Quay lại Lớp học của tôi
          </WiseFiButton>
          {onRetry && (
            <WiseFiButton variant="primary" onClick={onRetry}>
              Thử lại
            </WiseFiButton>
          )}
        </div>
      </section>
    )
  }

  if (!classDetail?.classroom) {
    return (
      <section className="flex flex-col items-center justify-center gap-3 rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-6 py-16 text-center">
        <h2 className="text-[18px] font-semibold text-[var(--color-text-primary)]">
          Không tìm thấy lớp học
        </h2>
        <p className="max-w-[420px] text-[14px] text-[var(--color-text-secondary)]">
          Lớp học không tồn tại hoặc bạn chưa tham gia lớp này.
        </p>
        <WiseFiButton variant="soft" onClick={onBackToClasses}>
          ← Quay lại Lớp học của tôi
        </WiseFiButton>
      </section>
    )
  }

  const { classroom, assignments = [] } = classDetail
  const filteredAssignments =
    filter === 'all'
      ? assignments
      : assignments.filter((item) => normalizeAssignmentStatus(item.status) === filter)

  return (
    <div className="flex flex-col gap-5">
      <div className="space-y-1">
        <h1 className="text-[24px] font-bold leading-[32px] text-[var(--color-text-primary)] sm:text-[26px] sm:leading-[34px]">
          {classroom.code} · {classroom.name}
        </h1>
        <p className="text-[14px] text-[var(--color-text-secondary)]">GV: {classroom.teacherName}</p>
      </div>

      <div
        className="flex flex-wrap items-center gap-2 border-b border-[var(--color-border-default)] pb-3"
        role="tablist"
      >
        {FILTERS.map((tab) => {
          const selected = filter === tab.key
          return (
            <button
              key={tab.key}
              type="button"
              role="tab"
              aria-selected={selected}
              onClick={() => setFilter(tab.key)}
              className={`cursor-pointer rounded-[10px] px-3.5 py-2 text-[13px] font-semibold transition-colors ${
                selected
                  ? 'bg-[var(--color-bg-teacher-soft)] text-[var(--color-text-teacher)]'
                  : 'bg-[var(--color-bg-surface)] text-[var(--color-text-secondary)] hover:bg-[#f1f5f9]'
              }`}
            >
              {tab.label}
            </button>
          )
        })}
      </div>

      <AssignmentList
        studentId={student?.id}
        items={filteredAssignments}
        emptyTitle={
          filter === 'all'
            ? 'Lớp học chưa có bài tập nào'
            : 'Không có bài tập phù hợp bộ lọc'
        }
        emptyDescription={
          filter === 'all'
            ? 'Khi giáo viên giao bài mới cho lớp này, danh sách bài tập sẽ hiển thị tại đây.'
            : 'Hãy chọn trạng thái khác hoặc xem tất cả bài tập trong lớp.'
        }
        emptyActionLabel={filter !== 'all' && assignments.length > 0 ? 'Xem tất cả bài' : undefined}
        onEmptyAction={
          filter !== 'all' && assignments.length > 0 ? () => setFilter('all') : undefined
        }
      />
    </div>
  )
}
