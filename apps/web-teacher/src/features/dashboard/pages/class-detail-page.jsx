import { useEffect, useState } from 'react'
import { cn } from '@wisefi/ui/lib/utils'
import { WiseFiBadge, WiseFiButton } from '../components/wisefi-primitives.jsx'
import { SubmissionsOverviewTab } from '../../submissions/components/submissions-overview-tab.jsx'
import { AssignmentResults } from '../../submissions/components/assignment-results.jsx'
import { ClassProgressTab } from '../../progress/components/class-progress-tab.jsx'
import { ExportScoresModal } from '../../progress/components/export-scores-modal.jsx'

const CLASS_TABS = [
  { id: 'assignments', label: 'Bài thi & Bài tập' },
  { id: 'submissions', label: 'Bài nộp & Giám sát' },
  { id: 'grading', label: 'Kết quả & Nhận xét AI' },
  { id: 'progress', label: 'Tiến độ học viên' },
  { id: 'info', label: 'Thông tin lớp' },
]

function getBadgeProps(assignment) {
  switch (assignment.status) {
    case 'in_progress':
      return { tone: 'red', label: 'Đang thi' }
    case 'pending_review':
      return { tone: 'amber', label: `Chờ kết quả chấm (${assignment.pendingReviewCount})` }
    case 'graded':
      return { tone: 'green', label: `Đã chấm (${assignment.readyCount}/${assignment.submittedCount})` }
    case 'withdrawn':
      return { tone: 'gray', label: 'Đã thu hồi' }
    case 'grading_failed':
      return { tone: 'red', label: 'Chấm bài thất bại' }
    default:
      return { tone: 'gray', label: 'Đã giao' }
  }
}

function getActionProps(assignment) {
  switch (assignment.status) {
    case 'in_progress':
      return { variant: 'soft', label: 'Xem bài nộp →' }
    case 'pending_review':
      return { variant: 'primary', label: 'Review bài nộp →' }
    case 'graded':
      return { variant: 'outline', label: 'Xem bài nộp →' }
    default:
      return { variant: 'soft', label: 'Chi tiết →' }
  }
}

function formatDescription(assignment) {
  if (assignment.description) return assignment.description
  if (assignment.status === 'withdrawn') return 'Đã thu hồi · Học sinh chưa bắt đầu không thể truy cập bài này.'
  if (assignment.status === 'in_progress') {
    const warnings = assignment.proctorWarningCount > 0 ? ` · ${assignment.proctorWarningCount} học sinh có cảnh báo` : ''
    const leaves = assignment.tabLeaveCount > 0 ? ` · ${assignment.tabLeaveCount} lượt rời tab` : ''
    return `Đã nộp: ${assignment.submittedCount}/${assignment.studentCount}${warnings}${leaves}`
  }
  if (assignment.status === 'pending_review') {
    return `Đã chấm ${assignment.readyCount}/${assignment.submittedCount} bài nộp · ${assignment.pendingReviewCount} bài chờ kết quả chấm`
  }
  if (assignment.status === 'graded') {
    const avg = assignment.averageScore != null ? `Điểm TB: ${assignment.averageScore}/10 · ` : ''
    return `${avg}${assignment.readyCount}/${assignment.submittedCount} bài nộp đã chấm`
  }
  return `Đã nộp: ${assignment.submittedCount}/${assignment.studentCount}`
}

export function ClassDetailPage({
  classroom,
  assignments = [],
  activeTab = 'assignments',
  onSelectTab,
  classInfo,
  students = [],
  error = false,
  loading,
  initialTab = 'assignments',
  onBack,
  onRetry,
  onGenerateQr,
  onOpenExam,
  onOpenAssignmentSubmissions,
  onReviewMonitoring,
  onManageAssignment,
}) {
  const [assignmentId, setAssignmentId] = useState(null)
  const [progressAssignmentId, setProgressAssignmentId] = useState(null)
  const [exportOpen, setExportOpen] = useState(false)
  const [qrCodeDataUri, setQrCodeDataUri] = useState(null)
  const [qrLoading, setQrLoading] = useState(false)
  const [qrError, setQrError] = useState(false)
  const [copyState, setCopyState] = useState('idle')
  const [managementTarget, setManagementTarget] = useState(null)
  const [managementDraft, setManagementDraft] = useState(null)
  const [managementError, setManagementError] = useState('')
  const [managementBusy, setManagementBusy] = useState(false)

  const openManagement = (assignment) => {
    setManagementTarget(assignment)
    setManagementDraft({
      monitorCamera: assignment.monitorCamera,
      monitorFullscreen: assignment.monitorFullscreen,
      monitorTab: assignment.monitorTab,
      active: assignment.active,
    })
    setManagementError('')
  }

  const saveManagement = async () => {
    if (!managementTarget || !managementDraft || managementBusy) return
    setManagementBusy(true)
    setManagementError('')
    try {
      await onManageAssignment?.(managementTarget.id, managementDraft)
      setManagementTarget(null)
      setManagementDraft(null)
    } catch (error) {
      setManagementError(error?.status === 409
        ? 'Học sinh đã bắt đầu bài này. Yêu cầu giám sát và trạng thái giao bài đã bị khóa.'
        : 'Không thể lưu thay đổi. Hãy thử lại.')
    } finally {
      setManagementBusy(false)
    }
  }

  useEffect(() => {
    setQrCodeDataUri(null)
    setQrError(false)
    setCopyState('idle')
  }, [classroom?.id])

  const handleGenerateQr = async () => {
    if (qrLoading || !onGenerateQr) return
    setQrLoading(true)
    setQrError(false)
    try {
      setQrCodeDataUri(await onGenerateQr())
    } catch {
      setQrError(true)
    } finally {
      setQrLoading(false)
    }
  }

  const handleCopyCode = async () => {
    if (!classInfo?.joinCode) return
    try {
      await navigator.clipboard.writeText(classInfo.joinCode)
      setCopyState('copied')
    } catch {
      setCopyState('error')
    }
  }

  if (loading) {
    return (
      <div className="flex flex-col gap-4" aria-busy="true" aria-label="Đang tải chi tiết lớp">
        <div className="h-[104px] animate-pulse rounded-[12px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)]" />
        <div className="h-[52px] animate-pulse rounded-[12px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)]" />
        <div className="h-[92px] animate-pulse rounded-[14px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)]" />
      </div>
    )
  }

  if (error) {
    return (
      <div className="flex flex-col items-center justify-center gap-3 rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-6 py-16 text-center">
        <h1 className="text-[18px] font-bold text-[var(--color-text-primary)]">Không thể tải thông tin lớp</h1>
        <p className="text-[14px] text-[var(--color-text-secondary)]">Vui lòng kiểm tra kết nối rồi thử lại.</p>
        <div className="flex gap-2">
          <WiseFiButton variant="soft" onClick={onBack}>Quay lại</WiseFiButton>
          <WiseFiButton variant="primary" onClick={onRetry}>Thử lại</WiseFiButton>
        </div>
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

  const viewingResults = activeTab === 'grading'
  const selectedAssignment = assignments.find((item) => String(item.id) === String(assignmentId)) ||
    assignments[0]

  return (
    <div className="flex flex-col gap-[18px]">
      {classInfo?.replacedLegacyCode && (
        <p className="rounded-[10px] border border-amber-200 bg-amber-50 px-4 py-3 text-[13px] font-medium text-amber-800" role="status">
          Mã mới đã được tạo cho lớp này. Hãy chia sẻ mã mới với học sinh chưa tham gia lớp.
        </p>
      )}
      <section className="flex flex-col justify-between gap-4 rounded-[12px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-6 py-5 sm:flex-row sm:items-center">
        <div className="flex min-w-0 flex-col gap-1.5">
          <div className="flex flex-wrap items-center gap-2.5">
            <h1 className="text-[26px] font-bold leading-[34px] text-[var(--color-text-primary)]">
              {classroom.displayCode}
            </h1>
            {classroom.pendingReviewCount > 0 && (
              <WiseFiBadge tone="amber">{classroom.pendingReviewCount} chờ kết quả chấm</WiseFiBadge>
            )}
            {classroom.joinCode && (
              <WiseFiBadge tone="blue">Mã lớp: {classroom.joinCode}</WiseFiBadge>
            )}
          </div>
          <p className="text-[14px] leading-[21px] text-[var(--color-text-secondary)]">
            {classroom.studentCount} học sinh ·{' '}
            {activeTab === 'progress' ? 'Tiến độ học viên' : 'Quản lý bài thi và bài tập của lớp'}
          </p>
        </div>

        {activeTab === 'progress' ? (
          <WiseFiButton
            variant="primary"
            className="shrink-0 self-start sm:self-auto"
            onClick={() => setExportOpen(true)}
          >
            Xuất bảng điểm (CSV / PDF)
          </WiseFiButton>
        ) : (
          <WiseFiButton variant="primary" className="shrink-0 self-start sm:self-auto"
            disabled={classroom.archived} onClick={onOpenExam}>
            + Tạo đề
          </WiseFiButton>
        )}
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
              onClick={() => onSelectTab(tab.id)}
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

      {activeTab !== 'submissions' && activeTab !== 'progress' && (
        <div className="flex items-center justify-between">
          <h2 className="text-[18px] font-semibold leading-[26px] text-[var(--color-text-primary)]">
            {CLASS_TABS.find((t) => t.id === activeTab)?.label}
          </h2>
          <span className="text-[13px] font-medium text-[var(--color-text-secondary)]">
            {activeTab === 'info' ? `${students.length} học sinh` : `${assignments.length} bài`}
          </span>
        </div>
      )}

      {activeTab === 'submissions' ? (
        <SubmissionsOverviewTab
          classId={classroom.id}
          onOpenAssignmentSubmissions={onOpenAssignmentSubmissions}
        />
      ) : activeTab === 'progress' ? (
        <ClassProgressTab
          classId={classroom.id}
          onSelectedAssignmentChange={setProgressAssignmentId}
        />
      ) : activeTab === 'info' ? (
        <div className="flex flex-col gap-4">
          <section className="grid gap-4 rounded-[14px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] p-5 sm:grid-cols-[minmax(0,1fr)_190px]">
            <div className="grid content-start gap-3 sm:grid-cols-2">
              <div>
                <p className="text-[12px] text-[var(--color-text-muted)]">Tên lớp</p>
                <p className="mt-1 font-semibold text-[var(--color-text-primary)]">{classroom.name}</p>
              </div>
              <div>
                <p className="text-[12px] text-[var(--color-text-muted)]">Môn học / Trình độ</p>
                <p className="mt-1 font-medium text-[var(--color-text-primary)]">{classInfo?.subjectLevel || 'Chưa cập nhật'}</p>
              </div>
              <div>
                <p className="text-[12px] text-[var(--color-text-muted)]">Năm học</p>
                <p className="mt-1 font-medium text-[var(--color-text-primary)]">{classInfo?.academicYear || 'Chưa cập nhật'}</p>
              </div>
              <div>
                <p className="text-[12px] text-[var(--color-text-muted)]">Học kỳ</p>
                <p className="mt-1 font-medium text-[var(--color-text-primary)]">{classInfo?.term || 'Chưa cập nhật'}</p>
              </div>
              <div className="sm:col-span-2">
                <p className="text-[12px] text-[var(--color-text-muted)]">Mã tham gia lớp</p>
                <div className="mt-1 flex flex-wrap items-center gap-3">
                  <p className="font-mono text-[18px] font-bold tracking-[0.12em] text-[var(--color-text-primary)]">{classInfo?.joinCode || 'Chưa có mã'}</p>
                  <WiseFiButton variant="soft" onClick={handleCopyCode} disabled={!classInfo?.joinCode}>
                    {copyState === 'copied' ? 'Đã sao chép' : 'Sao chép mã lớp'}
                  </WiseFiButton>
                </div>
                {copyState === 'error' && <p className="mt-1 text-[12px] text-red-600" role="alert">Không thể sao chép mã lớp.</p>}
              </div>
            </div>
            <div className="flex min-h-[190px] items-center justify-center rounded-[10px] border border-[var(--color-border-default)] bg-white p-3">
              {qrCodeDataUri ? (
                <img className="size-[164px] object-contain" src={qrCodeDataUri} alt={`QR tham gia lớp ${classroom.name}`} />
              ) : (
                <div className="flex flex-col items-center gap-2">
                  <WiseFiButton variant="primary" onClick={handleGenerateQr} disabled={qrLoading}>
                    {qrLoading ? 'Đang tạo QR...' : 'Tạo QR'}
                  </WiseFiButton>
                  {qrError && <p className="text-center text-[12px] text-red-600" role="alert">Tạo QR thất bại. Vui lòng thử lại.</p>}
                </div>
              )}
            </div>
          </section>

          <section className="overflow-hidden rounded-[14px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)]">
            {students.length === 0 ? (
              <p className="px-5 py-12 text-center text-[14px] text-[var(--color-text-secondary)]">Lớp chưa có học sinh tham gia.</p>
            ) : (
              <div className="overflow-x-auto">
                <table className="w-full min-w-[560px] text-left text-[13px]">
                  <thead className="bg-[var(--color-bg-subtle)] text-[var(--color-text-secondary)]">
                    <tr><th className="px-5 py-3 font-semibold">Học sinh</th><th className="px-5 py-3 font-semibold">Email</th><th className="px-5 py-3 font-semibold">Ngày tham gia</th></tr>
                  </thead>
                  <tbody>
                    {students.map((student) => (
                      <tr key={student.id} className="border-t border-[var(--color-border-default)]">
                        <td className="px-5 py-3 font-medium text-[var(--color-text-primary)]">{student.name}</td>
                        <td className="px-5 py-3 text-[var(--color-text-secondary)]">{student.email}</td>
                        <td className="px-5 py-3 text-[var(--color-text-secondary)]">{student.joinedAt ? new Date(student.joinedAt).toLocaleDateString('vi-VN') : '—'}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </section>
        </div>
      ) : assignments.length === 0 ? (
        <div className="rounded-[14px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-6 py-12 text-center">
          <p className="text-[14px] font-medium text-[var(--color-text-secondary)]">
            Lớp này chưa có bài thi hoặc bài tập nào.
          </p>
        </div>
      ) : viewingResults ? (
        <AssignmentResults
          key={`${classroom.id}-${selectedAssignment.id}`}
          classId={classroom.id}
          assignment={selectedAssignment}
          assignments={assignments}
          onSelectAssignment={setAssignmentId}
          onOpenReview={() => onOpenAssignmentSubmissions?.(selectedAssignment.id)}
        />
      ) : (
        <section className="flex flex-col gap-3" aria-label="Danh sách bài thi và bài tập">
          {assignments.map((assignment) => {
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

                <WiseFiButton variant={action.variant} className="shrink-0 self-start sm:self-auto"
                  onClick={() => {
                    if (assignment.status === 'pending_review') {
                      onOpenAssignmentSubmissions?.(assignment.id, { status: 'pending_review' })
                      return
                    }
                    setAssignmentId(assignment.id)
                    onSelectTab('grading')
                  }}>
                  {action.label}
                </WiseFiButton>
                <WiseFiButton variant="outline" className="shrink-0 self-start sm:self-auto"
                  onClick={() => openManagement(assignment)}>
                  Quản lý bài
                </WiseFiButton>
                {assignment.mode === 'exam' && (
                  <WiseFiButton variant="outline" className="shrink-0 self-start sm:self-auto"
                    onClick={() => onReviewMonitoring?.(assignment)}>
                    Xem log giám sát
                  </WiseFiButton>
                )}
              </article>
            )
          })}
        </section>
      )}
      {managementTarget && managementDraft && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-950/40 p-4" onMouseDown={(event) => {
          if (event.target === event.currentTarget && !managementBusy) {
            setManagementTarget(null)
            setManagementDraft(null)
          }
        }}>
          <section role="dialog" aria-modal="true" aria-labelledby="assignment-management-title"
            className="w-full max-w-[560px] space-y-5 rounded-[16px] border border-[var(--color-border-default)] bg-white p-5 shadow-xl sm:p-6">
            <div>
              <h2 id="assignment-management-title" className="text-[18px] font-bold text-[var(--color-text-primary)]">Quản lý bài đã giao</h2>
              <p className="mt-1 text-[14px] text-[var(--color-text-secondary)]">{managementTarget.title}</p>
              <p className="mt-2 text-[13px] text-[var(--color-text-secondary)]">Bạn có thể đổi yêu cầu giám sát hoặc thu hồi bài trước khi học sinh bắt đầu.</p>
            </div>
            {Number(managementTarget.startedAttemptCount) > 0 && (
              <p role="status" className="rounded-[10px] border border-amber-200 bg-amber-50 px-3 py-2.5 text-[13px] text-amber-900">
                Đã có {managementTarget.startedAttemptCount} học sinh bắt đầu. Cấu hình giám sát và trạng thái giao bài đã khóa.
              </p>
            )}
            <div className="space-y-2">
              {[
                ['monitorCamera', 'Yêu cầu camera', 'Học sinh cần bật camera liên tục trong bài thi.'],
                ['monitorFullscreen', 'Yêu cầu toàn màn hình', 'Chặn tiếp tục nếu học sinh thoát khỏi toàn màn hình.'],
                ['monitorTab', 'Theo dõi chuyển tab', 'Ghi nhận khi học sinh rời tab bài thi.'],
              ].map(([key, title, description]) => (
                <label key={key} className="flex items-start gap-3 rounded-[10px] border border-[var(--color-border-default)] p-3">
                  <input type="checkbox" checked={managementDraft[key]} disabled={managementTarget.mode !== 'exam' || managementTarget.startedAttemptCount > 0}
                    onChange={(event) => setManagementDraft((current) => ({ ...current, [key]: event.target.checked }))}
                    className="mt-1 h-4 w-4 accent-blue-600" />
                  <span><strong className="block text-[14px] text-[var(--color-text-primary)]">{title}</strong><small className="text-[12px] text-[var(--color-text-secondary)]">{description}</small></span>
                </label>
              ))}
            </div>
            <label className="flex items-center gap-3 rounded-[10px] border border-[var(--color-border-default)] p-3">
              <input type="checkbox" checked={managementDraft.active} disabled={managementTarget.startedAttemptCount > 0}
                onChange={(event) => setManagementDraft((current) => ({ ...current, active: event.target.checked }))}
                className="h-4 w-4 accent-blue-600" />
              <span><strong className="block text-[14px] text-[var(--color-text-primary)]">Bài đang được giao</strong><small className="text-[12px] text-[var(--color-text-secondary)]">Bỏ chọn để thu hồi và ẩn bài khỏi học sinh chưa bắt đầu. Lịch sử bài nộp và log được giữ lại.</small></span>
            </label>
            {managementError && <p role="alert" className="rounded-[10px] bg-red-50 px-3 py-2.5 text-[13px] text-red-700">{managementError}</p>}
            <div className="flex justify-end gap-2 border-t border-[var(--color-border-default)] pt-4">
              <WiseFiButton variant="outline" disabled={managementBusy} onClick={() => { setManagementTarget(null); setManagementDraft(null) }}>Hủy</WiseFiButton>
              <WiseFiButton variant="primary" disabled={managementBusy || managementTarget.startedAttemptCount > 0} onClick={saveManagement}>
                {managementBusy ? 'Đang lưu…' : 'Lưu thay đổi'}
              </WiseFiButton>
            </div>
          </section>
        </div>
      )}

      <ExportScoresModal
        open={exportOpen}
        classId={classroom.id}
        classCode={classroom.displayCode}
        assignmentId={progressAssignmentId}
        onClose={() => setExportOpen(false)}
      />
    </div>
  )
}
