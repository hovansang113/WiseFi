import { useMemo, useState } from 'react'
import { cn } from '@wisefi/ui/lib/utils'
import { WiseFiBadge, WiseFiButton } from '../components/wisefi-primitives.jsx'
import iconPlus from '../assets/icon-plus.svg'

function formatRecentAssignmentSummary(item) {
  const title = `${item.classroomDisplayCode} · ${item.title}`
  if (item.status === 'in_progress') {
    return `${title} (Đang thi · ${item.submittedCount}/${item.studentCount} nộp)`
  }
  if (item.pendingReviewCount > 0) {
    return `${title} (${item.pendingReviewCount} chờ kết quả chấm)`
  }
  if (item.status === 'graded') {
    return `${title} (${item.readyCount}/${item.submittedCount} đã chấm)`
  }
  if (item.status === 'grading_failed') {
    return `${title} (Chấm bài thất bại)`
  }
  return `${title} (${item.submittedCount}/${item.studentCount} nộp)`
}

function DashboardSkeleton() {
  return (
    <div className="flex flex-col gap-4" aria-busy="true" aria-label="Đang tải bảng điều khiển">
      <div className="h-[116px] animate-pulse rounded-[12px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)]" />
      <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
        {[1, 2, 3].map((idx) => (
          <div
            key={idx}
            className="h-[74px] animate-pulse rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)]"
          />
        ))}
      </div>
      <div className="h-[58px] animate-pulse rounded-[12px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)]" />
      <div className="grid grid-cols-1 gap-4 md:grid-cols-2 xl:grid-cols-3">
        {[1, 2, 3].map((idx) => (
          <div
            key={idx}
            className="h-[272px] animate-pulse rounded-[12px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)]"
          />
        ))}
      </div>
    </div>
  )
}

export function TeacherDashboardPage({
  teacher,
  classes,
  recentAssignments,
  stats,
  loading,
  onOpenClass,
  onOpenCreateClass,
  onOpenExam,
  onOpenRecentTarget,
}) {
  const [filter, setFilter] = useState('active')

  const activeClasses = useMemo(() => classes.filter((c) => !c.archived), [classes])
  const archivedClasses = useMemo(() => classes.filter((c) => c.archived), [classes])

  const visibleClasses = useMemo(() => {
    if (filter === 'empty_demo') return []
    if (filter === 'archived') return archivedClasses
    return activeClasses
  }, [activeClasses, archivedClasses, filter])

  const isEmptyState = filter === 'empty_demo' || (filter === 'active' && classes.length === 0)

  if (loading) {
    return <DashboardSkeleton />
  }

  const teacherName = teacher?.fullName || 'Giáo viên'
  const totalStudents = activeClasses.reduce((sum, c) => sum + (c.studentCount || 0), 0)
  const pendingReviewCount = activeClasses.reduce((sum, c) => sum + (c.pendingReviewCount || 0), 0)
  const gradedAssignmentCount =
    stats?.gradedAssignmentCount ??
    activeClasses.reduce((sum, c) => sum + (c.gradedAssignmentCount || 0), 0)

  const recentSummaryText =
    recentAssignments.length > 0
      ? recentAssignments.slice(0, 2).map(formatRecentAssignmentSummary).join('   |   ')
      : 'Chưa có bài thi/bài tập nào được giao gần đây'

  return (
    <div className="flex flex-col gap-4">
      <section className="flex flex-col justify-between gap-4 rounded-[12px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-6 py-5 sm:flex-row sm:items-center">
        <div className="flex min-w-0 flex-col gap-1.5">
          <p className="text-[14px] font-semibold leading-[20px] text-[var(--color-text-teacher)]">
            Xin chào, GV {teacherName}
          </p>
          <h1 className="text-[26px] font-bold leading-[34px] text-[var(--color-text-primary)]">
            Quản trị Lớp học &amp; Bài thi
          </h1>
          <p className="text-[14px] leading-[21px] text-[var(--color-text-secondary)]">
            {isEmptyState
              ? 'Chưa có lớp học nào · Tạo lớp đầu tiên để mời học sinh và giao bài'
              : `${activeClasses.length} lớp đang dạy · ${totalStudents} học sinh`}
          </p>
        </div>

        <div className="flex shrink-0 flex-wrap items-center gap-[10px]">
          <WiseFiButton variant="outline" onClick={onOpenExam}>
            Tạo đề
          </WiseFiButton>
          <WiseFiButton variant="primary" onClick={onOpenCreateClass}>
            + Tạo lớp mới
          </WiseFiButton>
        </div>
      </section>

      {isEmptyState ? (
        <section className="flex min-h-[460px] flex-col items-center justify-center gap-3.5 rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-6 py-16 text-center">
          <WiseFiBadge tone="blue">LỚP HỌC · BẮT ĐẦU</WiseFiBadge>
          <h2 className="text-[22px] font-bold leading-tight text-[var(--color-text-primary)]">
            Chưa có lớp học nào
          </h2>
          <p className="text-[14px] font-medium text-[var(--color-text-teacher)]">
            Create your first class
          </p>
          <p className="max-w-[520px] text-[14px] leading-[21px] text-[var(--color-text-secondary)]">
            Tạo lớp học đầu tiên (ENG-10A, IELTS-F1, TOEIC-B1...), thiết lập Rubric mặc định và lấy mã lớp mời học sinh.
          </p>
          <div className="mt-1 flex flex-wrap items-center justify-center gap-3">
            <WiseFiButton variant="primary" onClick={onOpenCreateClass}>
              + Tạo lớp mới
            </WiseFiButton>
            {classes.length > 0 && (
              <WiseFiButton variant="outline" onClick={() => setFilter('active')}>
                Xem danh sách lớp
              </WiseFiButton>
            )}
          </div>
        </section>
      ) : (
        <>
          <section className="grid grid-cols-1 gap-4 sm:grid-cols-3" aria-label="Thống kê nhanh">
            <div className="flex flex-col gap-1 rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-4 py-3">
              <p className="text-[13px] font-medium leading-[18px] text-[var(--color-text-secondary)]">
                Lớp đang dạy
              </p>
              <p className="text-[18px] font-semibold leading-[26px] text-[var(--color-text-primary)]">
                {activeClasses.length}
              </p>
            </div>

            <div className="flex items-center justify-between rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-4 py-3">
              <div className="flex flex-col gap-1">
                <p className="text-[13px] font-medium leading-[18px] text-[var(--color-text-secondary)]">
                  Bài nộp chờ kết quả chấm
                </p>
                <p className="text-[18px] font-semibold leading-[26px] text-[var(--color-text-warning)]">
                  {pendingReviewCount}
                </p>
              </div>
              {pendingReviewCount > 0 && (
                <WiseFiBadge tone="amber" className="shrink-0">
                  Chờ kết quả
                </WiseFiBadge>
              )}
            </div>

            <div className="flex flex-col gap-1 rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-4 py-3">
              <p className="text-[13px] font-medium leading-[18px] text-[var(--color-text-secondary)]">
                Bài thi/bài tập có kết quả chấm
              </p>
              <p className="text-[18px] font-semibold leading-[26px] text-[var(--color-text-student)]">
                {gradedAssignmentCount}
              </p>
            </div>
          </section>

          <section className="flex flex-col justify-between gap-3 rounded-[12px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-4 py-[10px] lg:flex-row lg:items-center">
            <div className="flex min-w-0 flex-wrap items-center gap-[10px]">
              <WiseFiBadge tone="blue" className="shrink-0">
                Bài gần đây
              </WiseFiBadge>
              <p className="truncate text-[13px] font-medium text-[var(--color-text-primary)]">
                {recentSummaryText}
              </p>
            </div>
            <WiseFiButton
              variant="soft"
              className="shrink-0 self-start lg:self-auto"
              onClick={() => {
                const targetClassId = recentAssignments[0]?.classroomId || activeClasses[0]?.id
                if (targetClassId) onOpenRecentTarget?.(targetClassId)
              }}
            >
              Xem bài nộp &amp; Log →
            </WiseFiButton>
          </section>

          <div className="flex flex-col justify-between gap-3 sm:flex-row sm:items-center">
            <h2 className="text-[18px] font-semibold leading-[26px] text-[var(--color-text-primary)]">
              Lớp học của tôi
            </h2>
            <div className="flex flex-wrap items-center gap-2">
              <button
                type="button"
                onClick={() => setFilter('active')}
                className={cn(
                  'inline-flex h-[32px] cursor-pointer items-center justify-center rounded-[12px] border px-[14px] text-[12px] font-semibold transition-colors',
                  filter === 'active'
                    ? 'border-[var(--color-border-teacher)] bg-[var(--color-bg-teacher-soft)] text-[var(--color-text-teacher)]'
                    : 'border-[var(--color-border-default)] bg-[var(--color-bg-surface)] text-[var(--color-text-primary)] hover:bg-[#f8fafc]',
                )}
              >
                Đang hoạt động ({activeClasses.length})
              </button>
              <button
                type="button"
                onClick={() => setFilter('archived')}
                className={cn(
                  'inline-flex h-[32px] cursor-pointer items-center justify-center rounded-[12px] border px-[14px] text-[12px] font-semibold transition-colors',
                  filter === 'archived'
                    ? 'border-[var(--color-border-teacher)] bg-[var(--color-bg-teacher-soft)] text-[var(--color-text-teacher)]'
                    : 'border-[var(--color-border-default)] bg-[var(--color-bg-surface)] text-[var(--color-text-primary)] hover:bg-[#f8fafc]',
                )}
              >
                Đã lưu trữ ({archivedClasses.length})
              </button>
              <button
                type="button"
                onClick={() => setFilter('empty_demo')}
                className={cn(
                  'inline-flex h-[32px] cursor-pointer items-center justify-center rounded-[12px] border px-[14px] text-[12px] font-semibold transition-colors',
                  filter === 'empty_demo'
                    ? 'border-[var(--color-border-teacher)] bg-[var(--color-bg-teacher-soft)] text-[var(--color-text-teacher)]'
                    : 'border-[var(--color-border-default)] bg-[var(--color-bg-surface)] text-[var(--color-text-primary)] hover:bg-[#f8fafc]',
                )}
              >
                Mẫu chưa có lớp
              </button>
            </div>
          </div>

          {filter === 'archived' && archivedClasses.length === 0 ? (
            <div className="rounded-[12px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] p-10 text-center">
              <p className="text-[14px] font-medium text-[var(--color-text-secondary)]">
                Chưa có lớp học nào được lưu trữ.
              </p>
            </div>
          ) : (
            <section
              className="grid grid-cols-1 gap-4 md:grid-cols-2 xl:grid-cols-3"
              aria-label="Danh sách lớp học"
            >
              {visibleClasses.map((cls) => (
                <article
                  key={cls.id}
                  onClick={() => onOpenClass(cls.id)}
                  role="button"
                  tabIndex={0}
                  onKeyDown={(e) => {
                    if (e.key === 'Enter' || e.key === ' ') {
                      e.preventDefault()
                      onOpenClass(cls.id)
                    }
                  }}
                  className="flex h-[272px] cursor-pointer flex-col justify-between rounded-[12px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-[18px] py-4 shadow-[0px_2px_6px_0px_#0f172a0f] transition-all hover:border-[var(--color-border-teacher)] hover:shadow-[0px_6px_16px_0px_rgba(37,99,235,0.08)] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[var(--color-action-teacher)]"
                >
                  <div className="flex items-center justify-between gap-2">
                    <WiseFiBadge tone="blue">{cls.displayCode}</WiseFiBadge>
                    <WiseFiBadge tone={cls.pendingReviewCount > 0 ? 'amber' : 'gray'}>
                      {cls.pendingReviewCount} chờ kết quả chấm
                    </WiseFiBadge>
                  </div>

                  <div className="flex flex-col gap-1">
                    <h3 className="truncate text-[16px] font-semibold leading-[26px] text-[var(--color-text-primary)]">
                      {cls.name}
                    </h3>
                    <p className="text-[14px] leading-[21px] text-[var(--color-text-secondary)]">
                      {cls.studentCount} học sinh
                    </p>
                  </div>

                  <div className="h-px w-full bg-[var(--color-border-default)]" />

                  <div className="flex items-center gap-3">
                    <div className="flex flex-1 flex-col gap-0.5">
                      <span className="text-[13px] font-medium leading-[18px] text-[var(--color-text-secondary)]">
                        Đang thi
                      </span>
                      <span className="text-[18px] font-semibold leading-[26px] text-[var(--color-text-primary)]">
                        {cls.activeExamCount}
                      </span>
                    </div>
                    <div className="flex flex-1 flex-col gap-0.5">
                      <span className="text-[13px] font-medium leading-[18px] text-[var(--color-text-secondary)]">
                        Điểm TB
                      </span>
                      <span className="text-[18px] font-semibold leading-[26px] text-[var(--color-text-primary)]">
                        {cls.averageScore != null ? `${cls.averageScore}/10` : '—'}
                      </span>
                    </div>
                  </div>

                  <p className="text-[13px] font-medium leading-[18px] text-[var(--color-text-secondary)]">
                    {cls.gradedAssignmentCount} bài có kết quả chấm
                  </p>

                  <div className="flex items-center gap-[10px]">
                    <WiseFiButton
                      variant="soft"
                      className="h-[36px] flex-1 px-4 text-[13px]"
                      onClick={(e) => {
                        e.stopPropagation()
                        onOpenClass(cls.id)
                      }}
                    >
                      Vào lớp →
                    </WiseFiButton>
                    <WiseFiButton
                      variant="outline"
                      className="h-[36px] w-[96px] shrink-0 px-3 text-[13px]"
                      onClick={(e) => {
                        e.stopPropagation()
                      }}
                    >
                      Thao tác
                    </WiseFiButton>
                  </div>
                </article>
              ))}

              <button
                type="button"
                onClick={onOpenCreateClass}
                className="flex h-[272px] cursor-pointer flex-col items-center justify-center gap-[10px] rounded-[12px] border-[1.5px] border-dashed border-[var(--color-border-teacher)] bg-[var(--color-bg-subtle)] p-5 transition-colors hover:bg-[#e8eff8] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[var(--color-action-teacher)]"
              >
                <span className="flex size-[44px] items-center justify-center rounded-full bg-[var(--color-bg-teacher-soft)]">
                  <img src={iconPlus} alt="" className="size-5" width={20} height={20} />
                </span>
                <span className="text-[15px] font-semibold text-[var(--color-text-teacher)]">
                  Tạo lớp học mới
                </span>
                <span className="text-center text-[12px] leading-[18px] text-[var(--color-text-muted)]">
                  Thiết lập môn học, Rubric mặc định
                  <br />
                  và tạo mã mời học sinh
                </span>
              </button>
            </section>
          )}
        </>
      )}
    </div>
  )
}
