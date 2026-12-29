import { useEffect, useMemo, useState } from 'react'
import { useNavigate } from 'react-router'
import { useNotifications } from '@wisefi/ui/hooks/use-notifications-feed'
import { NOTIFICATION_TYPES } from '@wisefi/ui/lib/notification-presenter'
import { cn } from '@wisefi/ui/lib/utils'
import { AssignmentList } from '../components/assignment-list.jsx'
import { JoinClassPanel } from '../components/join-class-panel.jsx'
import { WiseFiBadge, WiseFiButton } from '../components/wisefi-primitives.jsx'
import { isAssignmentNew } from '../lib/new-items.js'

export function StudentDashboardPage({
  student,
  classes = [],
  recentAssignments = [],
  loading = false,
  initialJoinCode = '',
  recentJoinedClass = null,
  onDismissJoinedBanner,
  onClassJoined,
  onUnauthorized,
  onOpenClass,
  onOpenJoinModal,
}) {
  const [selectedClassId, setSelectedClassId] = useState('all')
  const navigate = useNavigate()
  const notifications = useNotifications()
  const latestNewAssignmentNotice = useMemo(
    () =>
      (notifications?.items || []).find(
        (item) => !item.isRead && item.type === NOTIFICATION_TYPES.ASSIGNMENT_CREATED,
      ) || null,
    [notifications?.items],
  )

  useEffect(() => {
    if (selectedClassId === 'all') return
    const stillExists = classes.some((cls) => String(cls.id) === String(selectedClassId))
    if (!stillExists) {
      setSelectedClassId('all')
    }
  }, [classes, selectedClassId])

  const newAssignmentIds = useMemo(
    () =>
      new Set(
        recentAssignments
          .filter((item) => isAssignmentNew(student?.id, item))
          .map((item) => item.id),
      ),
    [recentAssignments, student?.id],
  )

  const assignmentCountByClass = useMemo(() => {
    const counts = new Map()
    for (const item of recentAssignments) {
      counts.set(item.classroomId, (counts.get(item.classroomId) || 0) + 1)
    }
    return counts
  }, [recentAssignments])

  const selectedClass = useMemo(
    () =>
      selectedClassId === 'all'
        ? null
        : classes.find((cls) => String(cls.id) === String(selectedClassId)) || null,
    [classes, selectedClassId],
  )

  const visibleAssignments = useMemo(() => {
    if (!selectedClass) return recentAssignments
    return recentAssignments.filter((item) => item.classroomId === selectedClass.id)
  }, [recentAssignments, selectedClass])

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
          <WiseFiButton
            variant="primary"
            onClick={onOpenJoinModal}
            className="self-start sm:self-auto"
          >
            + Tham gia lớp
          </WiseFiButton>
        )}
      </div>

      {!loading && latestNewAssignmentNotice && (
        <section
          role="status"
          className="flex flex-col justify-between gap-3 rounded-[14px] border border-[var(--color-border-teacher)] bg-[var(--color-bg-teacher-soft)] px-4 py-3 text-[13px] text-[var(--color-text-teacher)] sm:flex-row sm:items-center"
        >
          <div className="min-w-0 space-y-0.5">
            <p className="font-semibold">{latestNewAssignmentNotice.message}</p>
            {latestNewAssignmentNotice.metadata?.assignmentName && (
              <p className="truncate text-[12px] text-[var(--color-text-secondary)]">
                {[
                  latestNewAssignmentNotice.metadata.classroomCode,
                  latestNewAssignmentNotice.metadata.assignmentName,
                ]
                  .filter(Boolean)
                  .join(' · ')}
              </p>
            )}
          </div>
          <div className="flex shrink-0 items-center gap-2">
            <button
              type="button"
              onClick={() => {
                void notifications?.markNotificationRead?.(latestNewAssignmentNotice.id)
                if (latestNewAssignmentNotice.targetUrl) {
                  navigate(latestNewAssignmentNotice.targetUrl)
                }
              }}
              className="cursor-pointer rounded-[9px] bg-[var(--color-action-teacher)] px-3 py-1.5 text-[12px] font-semibold text-white transition-colors hover:bg-[var(--color-action-teacher-hover)]"
            >
              Xem bài mới →
            </button>
          </div>
        </section>
      )}

      {!loading && classes.length > 0 && recentJoinedClass && (
        <section
          role="status"
          className="flex flex-col justify-between gap-3 rounded-[14px] border border-[#a7f3d0] bg-[var(--color-bg-student-soft)] px-4 py-3 text-[13px] text-[var(--color-text-student)] sm:flex-row sm:items-center"
        >
          <div className="min-w-0 space-y-0.5">
            <p className="font-semibold">
              ✓ Bạn vừa tham gia lớp {recentJoinedClass.name} ({recentJoinedClass.code})
            </p>
            <p className="text-[12px] opacity-90">
              Danh sách lớp và bài được giao đã được cập nhật ngay bên dưới.
            </p>
          </div>
          <div className="flex shrink-0 flex-wrap items-center gap-2">
            <button
              type="button"
              onClick={() => onOpenClass?.(recentJoinedClass.id)}
              className="cursor-pointer rounded-[9px] bg-white px-3 py-1.5 text-[12px] font-semibold text-[var(--color-text-student)] shadow-xs transition-colors hover:bg-white/80"
            >
              Vào lớp →
            </button>
            <button
              type="button"
              onClick={onOpenJoinModal}
              className="cursor-pointer rounded-[9px] border border-[#6ee7b7] px-3 py-1.5 text-[12px] font-semibold text-[var(--color-text-student)] transition-colors hover:bg-white/50"
            >
              + Tham gia thêm lớp
            </button>
            {onDismissJoinedBanner && (
              <button
                type="button"
                onClick={onDismissJoinedBanner}
                className="cursor-pointer px-1.5 py-1 text-[13px] opacity-75 hover:opacity-100"
                aria-label="Ẩn thông báo"
              >
                ✕
              </button>
            )}
          </div>
        </section>
      )}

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
          <JoinClassPanel
            initialCode={initialJoinCode}
            hasEnrolledClasses={false}
            onJoined={onClassJoined}
            onOpenClass={onOpenClass}
            onUnauthorized={onUnauthorized}
          />
        </div>
      )}

      {!loading && classes.length > 0 && (
        <>
          <section aria-labelledby="enrolled-classes-heading" className="space-y-4">
            <div className="flex items-center gap-2">
              <h2
                id="enrolled-classes-heading"
                className="text-[18px] font-semibold text-[var(--color-text-primary)]"
              >
                Lớp đang học
              </h2>
              <WiseFiBadge tone="gray">{classes.length} lớp</WiseFiBadge>
            </div>

            <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
              {classes.map((cls) => {
                const classHasNew = recentAssignments.some(
                  (item) => item.classroomId === cls.id && newAssignmentIds.has(item.id),
                )
                const isFiltered = selectedClass?.id === cls.id

                return (
                  <article
                    key={cls.id}
                    className={cn(
                      'flex flex-col justify-between gap-4 rounded-[16px] border bg-[var(--color-bg-surface)] p-5 transition-colors sm:p-6',
                      isFiltered
                        ? 'border-[var(--color-border-teacher)] shadow-[0px_6px_16px_0px_rgba(37,99,235,0.08)]'
                        : 'border-[var(--color-border-default)] hover:border-[var(--color-border-teacher)]',
                    )}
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

                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <button
                        type="button"
                        onClick={() =>
                          setSelectedClassId((prev) =>
                            String(prev) === String(cls.id) ? 'all' : String(cls.id),
                          )
                        }
                        className={cn(
                          'cursor-pointer rounded-[10px] px-3 py-2 text-[13px] font-semibold transition-colors',
                          isFiltered
                            ? 'bg-[var(--color-bg-teacher-soft)] text-[var(--color-text-teacher)]'
                            : 'text-[var(--color-text-secondary)] hover:bg-[#f1f5f9] hover:text-[var(--color-text-primary)]',
                        )}
                      >
                        {isFiltered ? 'Đang lọc bài lớp này' : 'Lọc bài giao'}
                      </button>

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
            <div className="flex flex-col justify-between gap-3 sm:flex-row sm:items-center">
              <div className="flex items-center gap-2">
                <h2
                  id="assigned-work-heading"
                  className="text-[18px] font-semibold text-[var(--color-text-primary)]"
                >
                  Bài được giao &amp; Kết quả
                </h2>
                <span className="text-[13px] font-medium text-[var(--color-text-secondary)]">
                  ({visibleAssignments.length} bài)
                </span>
              </div>
            </div>

            <div
              className="flex flex-wrap items-center gap-2 pb-1"
              role="tablist"
              aria-label="Lọc bài được giao theo lớp"
            >
              <button
                type="button"
                role="tab"
                aria-selected={selectedClassId === 'all'}
                onClick={() => setSelectedClassId('all')}
                className={cn(
                  'inline-flex min-h-[34px] cursor-pointer items-center gap-1.5 rounded-[12px] border px-3.5 py-1.5 text-[13px] font-semibold transition-colors',
                  selectedClassId === 'all'
                    ? 'border-[var(--color-border-teacher)] bg-[var(--color-bg-teacher-soft)] text-[var(--color-text-teacher)]'
                    : 'border-[var(--color-border-default)] bg-[var(--color-bg-surface)] text-[var(--color-text-secondary)] hover:bg-[#f8fafc] hover:text-[var(--color-text-primary)]',
                )}
              >
                <span>Tất cả lớp</span>
                <span className="text-[12px] opacity-80">({recentAssignments.length})</span>
              </button>

              {classes.map((cls) => {
                const selected = String(selectedClassId) === String(cls.id)
                const classCount = assignmentCountByClass.get(cls.id) ?? cls.totalAssignments ?? 0
                const chipLabel =
                  cls.name && cls.name !== cls.code ? `${cls.code} · ${cls.name}` : cls.code

                return (
                  <button
                    key={cls.id}
                    type="button"
                    role="tab"
                    aria-selected={selected}
                    onClick={() => setSelectedClassId(String(cls.id))}
                    className={cn(
                      'inline-flex max-w-[260px] min-h-[34px] cursor-pointer items-center gap-1.5 rounded-[12px] border px-3.5 py-1.5 text-[13px] font-semibold transition-colors',
                      selected
                        ? 'border-[var(--color-border-teacher)] bg-[var(--color-bg-teacher-soft)] text-[var(--color-text-teacher)]'
                        : 'border-[var(--color-border-default)] bg-[var(--color-bg-surface)] text-[var(--color-text-secondary)] hover:bg-[#f8fafc] hover:text-[var(--color-text-primary)]',
                    )}
                    title={chipLabel}
                  >
                    <span className="truncate">{chipLabel}</span>
                    <span className="shrink-0 text-[12px] opacity-80">({classCount})</span>
                  </button>
                )
              })}
            </div>

            <AssignmentList
              studentId={student?.id}
              items={visibleAssignments}
              showClassCode
              emptyTitle={
                selectedClass
                  ? `Lớp ${selectedClass.name} chưa có bài tập nào`
                  : 'Chưa có bài tập nào được giao'
              }
              emptyDescription={
                selectedClass
                  ? 'Giáo viên chưa giao bài tập cho lớp học này. Bạn có thể chuyển sang xem tất cả các lớp đang tham gia.'
                  : 'Khi giáo viên giao bài mới cho các lớp bạn đã tham gia, danh sách bài sẽ hiển thị tại đây.'
              }
              emptyActionLabel={
                selectedClass && recentAssignments.length > 0 ? 'Xem tất cả lớp' : undefined
              }
              onEmptyAction={
                selectedClass && recentAssignments.length > 0
                  ? () => setSelectedClassId('all')
                  : undefined
              }
            />
          </section>
        </>
      )}
    </div>
  )
}
