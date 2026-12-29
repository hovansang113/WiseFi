import { useEffect, useState } from 'react'
import { cn } from '@wisefi/ui/lib/utils'
import { WiseFiBadge, WiseFiButton } from '../../dashboard/components/wisefi-primitives.jsx'
import { progressApi } from '../api/progress-api.js'

const VIEWED_BADGE_MAP = {
  viewed: { tone: 'green', label: 'Đã xem' },
  not_yet: { tone: 'amber', label: 'Chưa xem' },
  not_available: { tone: 'gray', label: 'Chưa có kết quả' },
}

function getStudentInitials(name) {
  if (!name) return 'HV'
  const parts = String(name).trim().split(/\s+/)
  if (parts.length === 1) return parts[0].slice(0, 2).toUpperCase()
  return `${parts[0][0]}${parts[parts.length - 1][0]}`.toUpperCase()
}

function getScoreClass(score) {
  const value = Number(score)
  if (Number.isNaN(value)) return 'text-[var(--color-text-primary)]'
  if (value < 5) return 'text-[var(--color-text-danger)]'
  if (value < 7) return 'text-[var(--color-text-warning)]'
  return 'text-[var(--color-text-student)]'
}

const FILTER_BUTTON_CLASS = 'cursor-pointer rounded-[12px] border px-3 py-[5px] text-[13px] font-semibold leading-[20px] transition-colors sm:text-[14px]'

function formatDelta(delta) {
  if (delta == null) return '—'
  const value = Number(delta)
  if (Number.isNaN(value) || value === 0) return '0.0'
  if (value > 0) return `↑ +${value.toFixed(1)}`
  return `↓ −${Math.abs(value).toFixed(1)}`
}

function getDeltaClass(delta) {
  if (delta == null) return 'text-[var(--color-text-muted)]'
  const value = Number(delta)
  if (Number.isNaN(value) || value === 0) return 'text-[var(--color-text-secondary)]'
  if (value > 0) return 'text-[var(--color-text-student)]'
  return 'text-[var(--color-text-danger)]'
}

function formatAssignmentScore(item) {
  if (item.averageScore == null) return 'Chưa có điểm'
  return `${Number(item.averageScore).toFixed(1)}/10${item.aiDraftAverage ? ' · AI' : ''}`
}

function ProgressSkeleton() {
  return (
    <div className="flex flex-col gap-[18px]" aria-busy="true" aria-label="Đang tải tiến độ học viên">
      <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
        {[1, 2, 3].map((idx) => (
          <div
            key={idx}
            className="h-[74px] animate-pulse rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)]"
          />
        ))}
      </div>
      <div className="h-[220px] animate-pulse rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)]" />
      <div className="h-[320px] animate-pulse rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)]" />
    </div>
  )
}

export function ClassProgressTab({ classId, onSelectedAssignmentChange }) {
  const [selectedAssignmentId, setSelectedAssignmentId] = useState(null)
  const [filter, setFilter] = useState('all')
  const [sort, setSort] = useState('default')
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
    progressApi
      .getClassProgress(classId, { assignmentId: selectedAssignmentId, filter, sort }, controller.signal)
      .then((res) => {
        if (!active) return
        setData(res)
        onSelectedAssignmentChange?.(res?.selectedAssignment?.id ?? null)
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
  }, [classId, selectedAssignmentId, filter, sort, reloadTick])

  if (loading && !data) {
    return <ProgressSkeleton />
  }

  if (error || !data) {
    return (
      <div className="flex flex-col items-center justify-center gap-3 rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-6 py-12 text-center">
        <p className="text-[14px] font-medium text-[var(--color-text-secondary)]">
          Không thể tải tiến độ học viên của lớp.
        </p>
        <WiseFiButton variant="soft" onClick={() => setReloadTick((tick) => tick + 1)}>
          Thử lại
        </WiseFiButton>
      </div>
    )
  }

  const kpis = data.kpis
  const assignments = data.assignments || []
  const selectedAssignment = data.selectedAssignment
  const students = data.students || []

  const handleSelectAll = () => {
    setFilter('all')
    setSort('default')
  }

  const handleToggleStruggling = () => {
    setFilter((current) => (current === 'struggling' ? 'all' : 'struggling'))
  }

  const handleToggleScoreSort = () => {
    setSort((current) => (current === 'score_asc' ? 'default' : 'score_asc'))
  }

  const handleToggleWeakSort = () => {
    setSort((current) => (current === 'weak_topics_desc' ? 'default' : 'weak_topics_desc'))
  }

  const allActive = filter === 'all' && sort === 'default'
  const filterButtons = [
    { id: 'all', label: 'Tất cả', active: allActive, onClick: handleSelectAll },
    { id: 'struggling', label: 'Cần hỗ trợ', active: filter === 'struggling', onClick: handleToggleStruggling },
    { id: 'score_asc', label: 'Điểm thấp trước ↑', active: sort === 'score_asc', onClick: handleToggleScoreSort },
    { id: 'weak_topics_desc', label: 'Nhiều chủ điểm yếu ↓', active: sort === 'weak_topics_desc', onClick: handleToggleWeakSort },
  ]

  return (
    <div className="flex flex-col gap-[18px]" aria-busy={loading}>
      <section className="grid grid-cols-1 gap-4 sm:grid-cols-3" aria-label="Chỉ số lớp">
        <div className="flex flex-col gap-1 rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-4 py-3">
          <p className="text-[13px] font-medium leading-[18px] text-[var(--color-text-secondary)]">
            Điểm TB các bài
          </p>
          <p className="text-[18px] font-semibold leading-[26px] text-[var(--color-text-primary)]">
            {kpis?.classAverageScore != null ? `${Number(kpis.classAverageScore).toFixed(1)}/10` : '—'}
          </p>
        </div>
        <div className="flex flex-col gap-1 rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-4 py-3">
          <p className="text-[13px] font-medium leading-[18px] text-[var(--color-text-secondary)]">
            Học viên cần hỗ trợ
          </p>
          <p className="text-[18px] font-semibold leading-[26px] text-[var(--color-text-teacher)]">
            {kpis?.strugglingStudentCount ?? 0}
          </p>
        </div>
        <div className="flex flex-col gap-1 rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-4 py-3">
          <p className="text-[13px] font-medium leading-[18px] text-[var(--color-text-secondary)]">
            Bài đã công bố
          </p>
          <p className="text-[18px] font-semibold leading-[26px] text-[var(--color-text-primary)]">
            {kpis?.publishedAssignmentCount ?? 0}
          </p>
        </div>
      </section>

      <div className="flex items-center justify-between gap-3">
        <h2 className="text-[18px] font-semibold leading-[26px] text-[var(--color-text-primary)]">
          Tiến độ theo bài
        </h2>
        <span className="text-[13px] font-medium leading-[18px] text-[var(--color-text-secondary)]">
          {assignments.length} bài
        </span>
      </div>

      <section
        className="flex flex-col gap-1.5 rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-[18px] py-[14px]"
        aria-label="Điểm TB và xu hướng theo bài"
      >
        <h3 className="pb-1 text-[16px] font-semibold leading-[22px] text-[var(--color-text-primary)]">
          Điểm TB và xu hướng so với bài cùng loại trước đó
        </h3>
        {assignments.length === 0 ? (
          <p className="py-8 text-center text-[14px] font-medium text-[var(--color-text-secondary)]">
            Lớp này chưa có bài thi hoặc bài tập nào.
          </p>
        ) : (
          <div className="overflow-x-auto">
            <div className="min-w-[560px]">
              <div className="grid grid-cols-[minmax(0,2fr)_130px_110px] gap-3 rounded-[8px] bg-[#f8fafc] px-3 py-2 text-[11px] font-bold text-[var(--color-text-secondary)]">
                <span>BÀI THI / BÀI TẬP</span>
                <span>ĐIỂM TB</span>
                <span>XU HƯỚNG</span>
              </div>
              {assignments.map((item) => {
                const isSelected = item.id === selectedAssignment?.id
                return (
                  <button
                    key={item.id}
                    type="button"
                    aria-pressed={isSelected}
                    onClick={() => setSelectedAssignmentId(item.id)}
                    className={cn(
                      'grid w-full cursor-pointer grid-cols-[minmax(0,2fr)_130px_110px] items-center gap-3 rounded-[8px] px-3 py-2.5 text-left text-[13px] font-medium transition-colors',
                      isSelected
                        ? 'bg-[var(--color-bg-teacher-soft)] font-semibold text-[var(--color-text-teacher)]'
                        : 'text-[var(--color-text-primary)] even:bg-[#f8fafc] hover:bg-[#eff6ff]/60',
                    )}
                  >
                    <span className="truncate">{item.title}</span>
                    <span>{formatAssignmentScore(item)}</span>
                    <span className={cn('font-semibold', getDeltaClass(item.scoreDelta))}>
                      {formatDelta(item.scoreDelta)}
                    </span>
                  </button>
                )
              })}
            </div>
          </div>
        )}
      </section>

      <section
        className="flex flex-col gap-3 rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-[18px] py-[14px]"
        aria-label="Tiến độ học viên"
      >
        <div className="flex flex-col justify-between gap-3 lg:flex-row lg:items-center">
          <div className="min-w-0">
            <h3 className="text-[16px] font-semibold leading-[22px] text-[var(--color-text-primary)]">
              Tiến độ học viên
              {selectedAssignment ? ` · ${selectedAssignment.strugglingCount} cần hỗ trợ` : ''}
            </h3>
            <p className="mt-0.5 text-[12px] leading-[18px] text-[var(--color-text-muted)]">
              {selectedAssignment
                ? `Bài đang xem: ${selectedAssignment.title} · Dữ liệu tự ôn luyện chỉ đọc`
                : 'Dữ liệu tự ôn luyện chỉ đọc'}
            </p>
          </div>
          <div className="flex flex-wrap gap-2">
            {filterButtons.map((button) => (
              <button
                key={button.id}
                type="button"
                aria-pressed={button.active}
                onClick={button.onClick}
                className={cn(
                  FILTER_BUTTON_CLASS,
                  button.active
                    ? 'border-[var(--color-border-teacher)] bg-[var(--color-bg-teacher-soft)] text-[var(--color-text-teacher)]'
                    : 'border-[var(--color-border-default)] bg-[var(--color-bg-surface)] text-[var(--color-text-primary)] hover:bg-[#f8fafc]',
                )}
              >
                {button.label}
              </button>
            ))}
          </div>
        </div>

        {!selectedAssignment ? (
          <p className="rounded-[10px] border border-[var(--color-border-default)] bg-[#f8fafc] px-4 py-8 text-center text-[13px] font-medium text-[var(--color-text-secondary)]">
            Chọn một bài trong bảng phía trên để xem tiến độ học viên.
          </p>
        ) : students.length === 0 ? (
          <p className="rounded-[10px] border border-[var(--color-border-default)] bg-[#f8fafc] px-4 py-8 text-center text-[13px] font-medium text-[var(--color-text-secondary)]">
            Không có học viên phù hợp với bộ lọc.
          </p>
        ) : (
          <div className="overflow-x-auto">
            <div className="min-w-[860px]">
              <div className="grid grid-cols-[minmax(190px,1.3fr)_150px_minmax(190px,1.4fr)_minmax(140px,1fr)_minmax(190px,1.2fr)] gap-3 rounded-[8px] bg-[#f8fafc] px-3 py-2 text-[11px] font-bold tracking-[0.02em] text-[var(--color-text-secondary)]">
                <span>HỌC VIÊN</span>
                <span>ĐIỂM &amp; XU HƯỚNG</span>
                <span>CHỦ ĐIỂM</span>
                <span>TỰ ÔN LUYỆN</span>
                <span>TRẠNG THÁI</span>
              </div>
              <div className="divide-y divide-[var(--color-border-default)]/60">
                {students.map((student) => {
                  const viewedBadge = VIEWED_BADGE_MAP[student.viewedStatus] || VIEWED_BADGE_MAP.not_available
                  const componentScores = student.componentScores || []
                  const weakTopics = student.weakTopics || []
                  const weakTopicSet = new Set(weakTopics)
                  const extraWeakTopics = weakTopics.filter(
                    (topic) => !componentScores.some((c) => c.label === topic),
                  )
                  const hasScore = student.totalScore != null
                  const hasStatus = student.weakTopicCount > 0 || hasScore
                  return (
                    <div
                      key={student.studentId}
                      className="grid grid-cols-[minmax(190px,1.3fr)_150px_minmax(190px,1.4fr)_minmax(140px,1fr)_minmax(190px,1.2fr)] items-center gap-3 px-3 py-3 text-[13px] font-medium text-[var(--color-text-primary)] transition-colors hover:bg-[#f8fafc]"
                    >
                      <div className="flex min-w-0 items-center gap-2.5">
                        <span
                          aria-hidden="true"
                          className="flex h-8 w-8 shrink-0 items-center justify-center rounded-full bg-[var(--color-bg-teacher-soft)] text-[11px] font-bold text-[var(--color-text-teacher)]"
                        >
                          {getStudentInitials(student.studentName)}
                        </span>
                        <div className="min-w-0">
                          <p className="truncate font-semibold text-[var(--color-text-primary)]">
                            {student.studentName}
                          </p>
                          <p className="text-[12px] text-[var(--color-text-muted)]">
                            {student.studentDisplayCode}
                          </p>
                        </div>
                      </div>

                      <div className="min-w-0 tabular-nums">
                        {hasScore ? (
                          <div className="flex items-baseline gap-1.5 whitespace-nowrap">
                            <span className={cn('text-[14px] font-bold', getScoreClass(student.totalScore))}>
                              {Number(student.totalScore).toFixed(1)}
                              <span className="text-[12px] font-medium text-[var(--color-text-muted)]">/10</span>
                            </span>
                            <span className={cn('text-[12px] font-semibold', getDeltaClass(student.scoreDelta))}>
                              {formatDelta(student.scoreDelta)}
                            </span>
                          </div>
                        ) : (
                          <span className="text-[12px] text-[var(--color-text-muted)]">Chưa nộp</span>
                        )}
                      </div>

                      <div className="flex min-w-0 flex-wrap items-center gap-1">
                        {componentScores.length > 0 ? (
                          componentScores.map((component, idx) => {
                            const isWeak = weakTopicSet.has(component.label)
                            return (
                              <span
                                key={`${component.label}-${idx}`}
                                className={cn(
                                  'rounded-[6px] border px-2 py-0.5 text-[12px] tabular-nums',
                                  isWeak
                                    ? 'border-transparent bg-[var(--color-bg-warning-soft)] text-[var(--color-text-warning)]'
                                    : 'border-[var(--color-border-default)] bg-[#f8fafc] text-[var(--color-text-primary)]',
                                )}
                                title={isWeak ? `Chủ điểm cần ôn: ${component.label}` : component.label}
                              >
                                {component.label}: {component.correct}/{component.total}
                              </span>
                            )
                          })
                        ) : (
                          <span className="text-[var(--color-text-muted)]">—</span>
                        )}
                        {extraWeakTopics.length > 0 && (
                          <span
                            className="truncate text-[12px] text-[var(--color-text-warning)]"
                            title={extraWeakTopics.join(', ')}
                          >
                            Yếu: {extraWeakTopics.join(', ')}
                          </span>
                        )}
                      </div>

                      <div className="min-w-0 tabular-nums">
                        {student.weakTopicCount > 0 ? (
                          <div>
                            <p className="text-[13px] font-medium text-[var(--color-text-primary)]">
                              {student.completedWeakTopicCount}/{student.weakTopicCount} chủ điểm
                            </p>
                            <p className="text-[12px] text-[var(--color-text-muted)]">
                              {student.selfPracticeCorrectCount} lượt đúng
                            </p>
                          </div>
                        ) : hasScore ? (
                          <span className="text-[12px] text-[var(--color-text-secondary)]">0 chủ điểm yếu</span>
                        ) : (
                          <span className="text-[var(--color-text-muted)]">—</span>
                        )}
                      </div>

                      <div className="flex flex-wrap items-center gap-1.5">
                        {hasStatus ? (
                          <WiseFiBadge tone={student.needsSupport ? 'red' : 'green'}>
                            {student.needsSupport ? 'Cần hỗ trợ' : 'Theo kịp'}
                          </WiseFiBadge>
                        ) : (
                          <span className="text-[var(--color-text-muted)]">—</span>
                        )}
                        {student.viewedStatus === 'not_available' ? (
                          <span className="text-[12px] text-[var(--color-text-muted)]">
                            {viewedBadge.label}
                          </span>
                        ) : (
                          <WiseFiBadge tone={viewedBadge.tone}>{viewedBadge.label}</WiseFiBadge>
                        )}
                      </div>
                    </div>
                  )
                })}
              </div>
            </div>
          </div>
        )}
      </section>
    </div>
  )
}
