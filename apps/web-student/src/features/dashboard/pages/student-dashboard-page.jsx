import { AssignmentList } from '../components/assignment-list.jsx'
import { JoinClassPanel } from '../components/join-class-panel.jsx'
import { WiseFiBadge, WiseFiButton } from '../components/wisefi-primitives.jsx'
import { isAssignmentNew } from '../lib/new-items.js'

export function StudentDashboardPage({
  student,
  classes = [],
  recentAssignments = [],
  loading = false,
  onOpenClass,
  onOpenJoinModal,
}) {
  const newAssignmentIds = new Set(
    recentAssignments.filter((item) => isAssignmentNew(student?.id, item)).map((item) => item.id),
  )

  return (
    <div className="flex flex-col gap-5">
      <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-center">
        <div className="space-y-1">
          <h1 className="text-[24px] font-bold leading-[32px] text-[var(--color-text-primary)] sm:text-[26px] sm:leading-[34px]">
            Lớp học của tôi
          </h1>
          <p className="text-[14px] leading-[21px] text-[var(--color-text-secondary)]">
            Chọn lớp để xem bài được giao, kết quả và gợi ý luyện tập dành cho bạn.
          </p>
        </div>
        {classes.length > 0 && (
          <WiseFiButton variant="primary" onClick={onOpenJoinModal} className="self-start sm:self-auto">
            + Tham gia lớp
          </WiseFiButton>
        )}
      </div>

      {loading && (
        <div className="grid grid-cols-1 gap-4 md:grid-cols-2" aria-busy="true">
          {[0, 1].map((idx) => (
            <div
              key={idx}
              className="h-[220px] animate-pulse rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] p-6"
            />
          ))}
        </div>
      )}

      {!loading && classes.length === 0 && (
        <div className="flex justify-center pt-2">
          <JoinClassPanel />
        </div>
      )}

      {!loading && classes.length > 0 && (
        <>
          <section aria-labelledby="enrolled-classes-heading" className="space-y-4">
            <div className="flex items-center gap-2">
              <h2 id="enrolled-classes-heading" className="text-[18px] font-semibold text-[var(--color-text-primary)]">
                Lớp đang học
              </h2>
              <WiseFiBadge tone="gray">{classes.length} lớp</WiseFiBadge>
            </div>

            <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
              {classes.map((cls) => {
                const classHasNew = recentAssignments.some(
                  (item) => item.classroomId === cls.id && newAssignmentIds.has(item.id),
                )
                return (
                  <article
                    key={cls.id}
                    className="flex flex-col justify-between gap-4 rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] p-5 sm:p-6"
                  >
                    <div className="space-y-4">
                      <div className="flex items-start justify-between gap-3">
                        <div className="min-w-0 space-y-1">
                          <h3 className="truncate text-[18px] font-semibold leading-[26px] text-[var(--color-text-primary)]">
                            {cls.name}
                          </h3>
                          <p className="truncate text-[14px] text-[var(--color-text-secondary)]">
                            Giáo viên: {cls.teacherName}
                          </p>
                        </div>
                        <div className="flex shrink-0 items-center gap-1.5">
                          {classHasNew && <WiseFiBadge tone="solidBlue">New</WiseFiBadge>}
                          <WiseFiBadge tone="blue">{cls.code}</WiseFiBadge>
                        </div>
                      </div>

                      <div className="grid grid-cols-3 gap-3 rounded-[12px] bg-[var(--color-bg-canvas)] p-3">
                        <div className="min-w-0 space-y-1">
                          <p className="text-[12px] font-medium text-[var(--color-text-secondary)] sm:text-[13px]">
                            Bài cần làm
                          </p>
                          <p className="text-[14px] font-semibold text-[var(--color-text-primary)]">
                            {cls.pendingAssignments} bài
                          </p>
                        </div>
                        <div className="min-w-0 space-y-1">
                          <p className="text-[12px] font-medium text-[var(--color-text-secondary)] sm:text-[13px]">
                            Tổng số bài
                          </p>
                          <p className="text-[14px] font-semibold text-[var(--color-text-primary)]">
                            {cls.totalAssignments} bài
                          </p>
                        </div>
                        <div className="min-w-0 space-y-1">
                          <p className="text-[12px] font-medium text-[var(--color-text-secondary)] sm:text-[13px]">
                            Điểm TB
                          </p>
                          <p className="text-[14px] font-semibold text-[var(--color-text-primary)]">
                            {cls.averageScore != null ? `${cls.averageScore}` : '—'}
                          </p>
                        </div>
                      </div>
                    </div>

                    <div className="flex justify-end">
                      <WiseFiButton variant="soft" onClick={() => onOpenClass?.(cls.id)}>
                        Vào lớp →
                      </WiseFiButton>
                    </div>
                  </article>
                )
              })}
            </div>
          </section>

          <section aria-labelledby="assigned-work-heading" className="space-y-3 pt-2">
            <div className="flex items-center justify-between gap-2">
              <h2 id="assigned-work-heading" className="text-[18px] font-semibold text-[var(--color-text-primary)]">
                Bài được giao &amp; Kết quả
              </h2>
              <span className="text-[13px] font-medium text-[var(--color-text-secondary)]">
                {recentAssignments.length} bài
              </span>
            </div>
            <AssignmentList studentId={student?.id} items={recentAssignments} showClassCode />
          </section>
        </>
      )}
    </div>
  )
}
