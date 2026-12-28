import { useEffect, useState } from 'react'
import { proctorReviewApi } from '../api/proctor-review-api.js'

const EVENT_LABELS = {
  tab_hidden: 'Rời tab bài thi',
  tab_visible: 'Quay lại tab bài thi',
  focus_lost: 'Mất focus cửa sổ bài thi',
  focus_returned: 'Quay lại cửa sổ bài thi',
  share_granted: 'Bắt đầu chia sẻ màn hình',
  share_stopped: 'Dừng chia sẻ màn hình',
  share_interrupted: 'Chia sẻ màn hình bị gián đoạn',
  camera_started: 'Camera đã bật',
  camera_stopped: 'Camera đã tắt',
  camera_interrupted: 'Camera bị gián đoạn',
  camera_recovered: 'Camera đã khôi phục',
  fullscreen_exited: 'Thoát toàn màn hình',
  fullscreen_entered: 'Vào toàn màn hình',
  face_not_detected: 'Không nhận diện thấy mặt',
  face_detected: 'Đã nhận diện lại khuôn mặt',
  head_turned_away: 'Quay mặt khỏi camera',
  head_returned: 'Quay mặt về camera',
  gaze_away: 'Hướng nhìn lệch khỏi màn hình',
  gaze_returned: 'Hướng nhìn trở lại màn hình',
  multiple_faces: 'Phát hiện nhiều người',
  face_count_normal: 'Số khuôn mặt trở lại bình thường',
  eyes_closed: 'Không phát hiện mắt mở liên tục',
  eyes_opened: 'Đã phát hiện mắt mở trở lại',
  eyes_not_detected: 'Không nhận diện rõ mắt',
  eyes_detected: 'Đã nhận diện lại mắt',
}

const EVENT_OPTIONS = Object.entries(EVENT_LABELS)
const LOG_GROUPS = [
  { id: 'tab', label: 'Chuyển tab / cửa sổ', types: ['tab_hidden', 'tab_visible', 'focus_lost', 'focus_returned'] },
  { id: 'fullscreen', label: 'Toàn màn hình', types: ['fullscreen_exited', 'fullscreen_entered'] },
  { id: 'camera', label: 'Camera', types: ['camera_started', 'camera_stopped', 'camera_interrupted', 'camera_recovered'] },
  { id: 'face', label: 'Khuôn mặt, mắt và hướng nhìn', types: [
    'face_not_detected', 'face_detected', 'head_turned_away', 'head_returned', 'gaze_away', 'gaze_returned',
    'multiple_faces', 'face_count_normal', 'eyes_closed', 'eyes_opened', 'eyes_not_detected', 'eyes_detected',
  ] },
  { id: 'screen', label: 'Chia sẻ màn hình', types: ['share_granted', 'share_stopped', 'share_interrupted'] },
]

function formatDate(value) {
  if (!value) return 'Không có thời điểm'
  return new Intl.DateTimeFormat('vi-VN', { dateStyle: 'medium', timeStyle: 'short' }).format(new Date(value))
}

function toIso(value) {
  return value ? new Date(value).toISOString() : undefined
}

function eventCountFor(summary, eventType) {
  return summary?.eventCounts?.find((item) => item.eventType === eventType)?.eventCount || 0
}

function groupCount(summary, group) {
  return group.types.reduce((total, eventType) => total + eventCountFor(summary, eventType), 0)
}

function EvidenceList({ assignmentId, eventId, count }) {
  const [items, setItems] = useState(null)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')
  const [activeImage, setActiveImage] = useState(null)

  async function loadEvidence() {
    if (loading) return
    setLoading(true)
    setError('')
    try {
      setItems(await proctorReviewApi.getEvidence(assignmentId, eventId))
    } catch {
      setError('Không tải được danh sách ảnh bằng chứng. Hãy thử lại sau.')
    } finally {
      setLoading(false)
    }
  }

  async function openEvidence(evidence) {
    setError('')
    try {
      const access = await proctorReviewApi.getEvidenceAccess(assignmentId, eventId, evidence.id)
      setActiveImage({ ...evidence, url: access.url, expiresAt: access.expiresAt })
    } catch (requestError) {
      setError(requestError?.status === 503
        ? 'Dịch vụ ảnh bằng chứng hiện chưa sẵn sàng.'
        : 'Không thể mở ảnh bằng chứng. Quyền truy cập có thể đã hết hạn.')
    }
  }

  return (
    <div className="mt-3 border-t border-[var(--color-border-default)] pt-3">
      {!items && (
        <button type="button" onClick={loadEvidence} disabled={loading}
          className="rounded-lg border border-[var(--color-border-default)] px-3 py-2 text-[12px] font-semibold text-[var(--color-text-primary)] disabled:opacity-60">
          {loading ? 'Đang tải ảnh...' : `Xem ${count} ảnh bằng chứng`}
        </button>
      )}
      {items && items.length === 0 && <p className="text-[12px] text-[var(--color-text-secondary)]">Không có ảnh bằng chứng.</p>}
      {items?.length > 0 && (
        <div className="flex flex-wrap gap-2">
          {items.map((evidence) => (
            <button key={evidence.id} type="button" onClick={() => openEvidence(evidence)}
              className="rounded-lg border border-[var(--color-border-default)] px-3 py-2 text-[12px] font-semibold text-[var(--color-text-primary)]">
              Mở ảnh {evidence.evidenceNo || ''}
            </button>
          ))}
        </div>
      )}
      {error && <p role="alert" className="mt-2 text-[12px] font-medium text-red-700">{error}</p>}
      {activeImage?.url && (
        <div className="mt-3">
          <img src={activeImage.url} alt="Ảnh tĩnh bằng chứng của sự kiện giám sát" loading="lazy"
            referrerPolicy="no-referrer" className="max-h-[420px] max-w-full rounded-lg border border-[var(--color-border-default)] object-contain" />
          <p className="mt-1 text-[11px] text-[var(--color-text-muted)]">
            Ảnh chỉ hiển thị trong thời gian truy cập ngắn hạn; không có video được lưu.
          </p>
        </div>
      )}
    </div>
  )
}

function EventCard({ event, assignmentId }) {
  const eventLabel = EVENT_LABELS[event.eventType] || 'Tín hiệu giám sát'
  return (
    <article className="rounded-xl border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] p-4">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div className="min-w-0">
          <h2 className="font-semibold text-[var(--color-text-primary)]">{eventLabel}</h2>
          <p className="mt-1 text-[13px] text-[var(--color-text-secondary)]">
            {event.studentName || 'Học sinh'} · Lượt thi #{event.attemptId}
          </p>
        </div>
        <time className="shrink-0 text-[12px] text-[var(--color-text-secondary)]" dateTime={event.receivedAt}>
          {formatDate(event.receivedAt)}
        </time>
      </div>
      <dl className="mt-3 grid gap-2 text-[12px] sm:grid-cols-3">
        <div><dt className="text-[var(--color-text-muted)]">Thời điểm quan sát</dt><dd className="mt-0.5 text-[var(--color-text-primary)]">{formatDate(event.observedAt)}</dd></div>
        {event.durationMs != null && <div><dt className="text-[var(--color-text-muted)]">Thời lượng tín hiệu</dt><dd className="mt-0.5 text-[var(--color-text-primary)]">{(event.durationMs / 1000).toFixed(1)} giây</dd></div>}
        {event.signal && Object.keys(event.signal).length > 0 && <div><dt className="text-[var(--color-text-muted)]">Thông số giới hạn</dt><dd className="mt-0.5 text-[var(--color-text-primary)]">{Object.entries(event.signal).map(([key, value]) => `${key}: ${value}`).join(' · ')}</dd></div>}
      </dl>
      {event.evidenceCount > 0 && <EvidenceList assignmentId={assignmentId} eventId={event.id} count={event.evidenceCount} />}
    </article>
  )
}

export function TeacherProctorReviewPage({ assignmentId, assignmentTitle, className, onBack }) {
  const [page, setPage] = useState(0)
  const [studentId, setStudentId] = useState('')
  const [eventType, setEventType] = useState('')
  const [from, setFrom] = useState('')
  const [to, setTo] = useState('')
  const [result, setResult] = useState(null)
  const [summary, setSummary] = useState(null)
  const [students, setStudents] = useState([])
  const [expandedGroup, setExpandedGroup] = useState('')
  const [showTimeline, setShowTimeline] = useState(false)
  const [hasEvidence, setHasEvidence] = useState(false)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [lastUpdated, setLastUpdated] = useState(null)

  useEffect(() => {
    const controller = new AbortController()
    let active = true
    let refreshTimer
    setLoading(true)
    setError('')
    async function refresh() {
      try {
        const [events, statusRows, counts] = await Promise.all([
          showTimeline
            ? proctorReviewApi.getEvents({ assignmentId, page, eventType, studentId, hasEvidence, from: toIso(from), to: toIso(to), signal: controller.signal })
            : Promise.resolve(null),
          proctorReviewApi.getStudentStatuses(assignmentId, controller.signal),
          proctorReviewApi.getSummary(assignmentId, studentId, controller.signal),
        ])
        if (!active) return
        setResult(events)
        setStudents(statusRows)
        setSummary(counts)
        setLastUpdated(new Date())
        setError('')
        setLoading(false)
      } catch (requestError) {
        if (!active || requestError?.name === 'AbortError') return
        setError(requestError?.status === 503
          ? 'Chức năng xem giám sát đang tạm tắt.'
          : 'Không thể tải nhật ký giám sát. Hãy kiểm tra kết nối và thử lại.')
        setLoading(false)
      } finally {
        if (active) refreshTimer = window.setTimeout(refresh, 5000)
      }
    }
    refresh()
    return () => {
      active = false
      window.clearTimeout(refreshTimer)
      controller.abort()
    }
  }, [assignmentId, eventType, from, hasEvidence, page, showTimeline, studentId, to])

  function updateFilter(setter, value) {
    setter(value)
    setPage(0)
    setShowTimeline(true)
    setHasEvidence(false)
  }

  function selectStudent(value) {
    setStudentId(value)
    setPage(0)
    setEventType('')
    setHasEvidence(false)
    setShowTimeline(false)
    setExpandedGroup('')
  }

  function openEventType(type) {
    setEventType(type)
    setHasEvidence(false)
    setPage(0)
    setShowTimeline(true)
  }

  function openEvidenceEvents() {
    setEventType('multiple_faces')
    setHasEvidence(true)
    setPage(0)
    setShowTimeline(true)
  }

  function cameraLabel(status) {
    if (status === 'active') return 'Camera đang hoạt động'
    if (status === 'inactive') return 'Camera bị ngắt'
    if (status === 'not_required') return 'Assignment không yêu cầu camera'
    return 'Chưa có trạng thái camera'
  }

  function attemptLabel(status) {
    return ({
      awaiting_permission: 'Chờ kiểm tra trước thi',
      in_progress: 'Đang làm bài',
      submitted: 'Đã nộp bài',
      timed_out: 'Hết giờ',
    })[status] || 'Chưa bắt đầu'
  }

  return (
    <section className="flex flex-col gap-4">
      <header className="rounded-xl border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] p-5">
        <button type="button" onClick={onBack} className="mb-3 text-[13px] font-semibold text-[var(--color-text-teacher)] hover:underline">← Quay lại lớp</button>
        <p className="text-[12px] font-semibold uppercase tracking-wide text-[var(--color-text-muted)]">{className || 'Lớp học'}</p>
        <h1 className="mt-1 text-xl font-bold text-[var(--color-text-primary)]">Nhật ký giám sát</h1>
        <p className="mt-1 text-[14px] text-[var(--color-text-secondary)]">{assignmentTitle || `Bài thi #${assignmentId}`}</p>
        <p className="mt-3 rounded-lg bg-[var(--color-bg-subtle)] px-3 py-2 text-[12px] text-[var(--color-text-secondary)]">
          Đây là các tín hiệu để giáo viên xem xét, không phải kết luận vi phạm tự động.
        </p>
      </header>

      <section className="rounded-xl border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] p-4" aria-label="Trạng thái giám sát theo học sinh">
        <div className="mb-3 flex flex-wrap items-center justify-between gap-2">
          <div>
            <h2 className="font-semibold text-[var(--color-text-primary)]">Học sinh trong lớp</h2>
            <p className="text-[12px] text-[var(--color-text-secondary)]">Trạng thái được làm mới tự động mỗi 5 giây.</p>
          </div>
          {lastUpdated && <time className="text-[11px] text-[var(--color-text-muted)]">Cập nhật {formatDate(lastUpdated)}</time>}
        </div>
        <div className="mb-3">
          <button type="button" onClick={() => selectStudent('')} aria-pressed={!studentId}
            className={`rounded-lg border px-3 py-2 text-[12px] font-semibold ${!studentId ? 'border-blue-300 bg-blue-50 text-blue-800' : 'border-[var(--color-border-default)] text-[var(--color-text-secondary)]'}`}>
            Cả lớp
          </button>
        </div>
        {students.length ? <div className="grid gap-2 sm:grid-cols-2 lg:grid-cols-3">
          {students.map((student) => (
            <button key={student.studentId} type="button" onClick={() => selectStudent(String(student.studentId))}
              aria-pressed={studentId === String(student.studentId)}
              className={`rounded-lg border p-3 text-left ${studentId === String(student.studentId) ? 'border-blue-400 bg-blue-50' : 'border-[var(--color-border-default)]'}`}>
              <span className="block truncate text-[13px] font-semibold text-[var(--color-text-primary)]">{student.studentName}</span>
              <span className="mt-1 block text-[12px] text-[var(--color-text-secondary)]">{cameraLabel(student.cameraStatus)}</span>
              <span className="mt-1 block text-[12px] text-[var(--color-text-secondary)]">{student.anomalyCount} tín hiệu bất thường · {attemptLabel(student.attemptStatus)}</span>
            </button>
          ))}
        </div> : !loading && <p className="text-[13px] text-[var(--color-text-secondary)]">Chưa có học sinh trong lớp.</p>}
      </section>

      <section className="rounded-xl border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] p-4" aria-label="Tổng hợp nhật ký giám sát">
        <div className="mb-3 flex flex-wrap items-end justify-between gap-2">
          <div>
            <h2 className="font-semibold text-[var(--color-text-primary)]">Tổng hợp số lần</h2>
            <p className="text-[12px] text-[var(--color-text-secondary)]">
              {studentId
                ? `Toàn thời gian · ${students.find((student) => String(student.studentId) === studentId)?.studentName || 'học sinh đã chọn'}`
                : 'Toàn thời gian · Toàn bộ học sinh trong assignment'}
            </p>
            <p className="text-[11px] text-[var(--color-text-muted)]">Bộ lọc ngày bên dưới chỉ áp dụng cho danh sách chi tiết.</p>
          </div>
          <span className="rounded-full bg-[var(--color-bg-subtle)] px-3 py-1 text-[12px] font-semibold text-[var(--color-text-secondary)]">
            {summary?.totalEventCount || 0} tín hiệu · {summary?.totalEvidenceCount || 0} ảnh
          </span>
        </div>
        <div className="grid gap-2 sm:grid-cols-2 lg:grid-cols-3">
          {LOG_GROUPS.map((group) => {
            const count = groupCount(summary, group)
            const expanded = expandedGroup === group.id
            return (
              <div key={group.id} className="rounded-lg border border-[var(--color-border-default)] p-3">
                <div className="flex items-center justify-between gap-2">
                  <div>
                    <h3 className="text-[13px] font-semibold text-[var(--color-text-primary)]">{group.label}</h3>
                    <p className="mt-1 text-[12px] text-[var(--color-text-secondary)]">{count} lần</p>
                  </div>
                  <button type="button" aria-expanded={expanded} onClick={() => setExpandedGroup(expanded ? '' : group.id)}
                    className="shrink-0 rounded-lg border border-[var(--color-border-default)] px-3 py-2 text-[12px] font-semibold text-[var(--color-text-primary)]">
                    {expanded ? 'Thu gọn' : 'Chi tiết'}
                  </button>
                </div>
                {expanded && (
                  <div className="mt-3 border-t border-[var(--color-border-default)] pt-2">
                    {group.types.some((type) => eventCountFor(summary, type) > 0) ? group.types
                      .filter((type) => eventCountFor(summary, type) > 0)
                      .map((type) => (
                        <button key={type} type="button" onClick={() => openEventType(type)}
                          className="flex w-full items-center justify-between gap-2 rounded-md px-2 py-2 text-left text-[12px] text-[var(--color-text-secondary)] hover:bg-[var(--color-bg-subtle)]">
                          <span>{EVENT_LABELS[type]}</span>
                          <span className="font-semibold text-[var(--color-text-primary)]">{eventCountFor(summary, type)}</span>
                        </button>
                      )) : <p className="px-2 py-2 text-[12px] text-[var(--color-text-muted)]">Chưa có tín hiệu.</p>}
                  </div>
                )}
              </div>
            )
          })}
          <div className="rounded-lg border border-[var(--color-border-default)] p-3">
            <div className="flex items-center justify-between gap-2">
              <div>
                <h3 className="text-[13px] font-semibold text-[var(--color-text-primary)]">Ảnh bằng chứng</h3>
                <p className="mt-1 text-[12px] text-[var(--color-text-secondary)]">{summary?.totalEvidenceCount || 0} ảnh</p>
              </div>
              <button type="button" aria-expanded={expandedGroup === 'evidence'}
                onClick={() => setExpandedGroup(expandedGroup === 'evidence' ? '' : 'evidence')}
                className="shrink-0 rounded-lg border border-[var(--color-border-default)] px-3 py-2 text-[12px] font-semibold text-[var(--color-text-primary)]">
                {expandedGroup === 'evidence' ? 'Thu gọn' : 'Chi tiết'}
              </button>
            </div>
            {expandedGroup === 'evidence' && (
              <div className="mt-3 border-t border-[var(--color-border-default)] pt-3">
                <p className="mb-2 text-[12px] text-[var(--color-text-secondary)]">Ảnh tĩnh được đính kèm với sự kiện phát hiện nhiều khuôn mặt.</p>
                <button type="button" disabled={!summary?.totalEvidenceCount} onClick={openEvidenceEvents}
                  className="rounded-lg border border-[var(--color-border-default)] px-3 py-2 text-[12px] font-semibold text-[var(--color-text-primary)] disabled:opacity-50">
                  Mở danh sách ảnh ({summary?.totalEvidenceCount || 0})
                </button>
              </div>
            )}
          </div>
        </div>
      </section>

      <form className="grid gap-3 rounded-xl border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] p-4 sm:grid-cols-3"
        onSubmit={(event) => { event.preventDefault(); setPage(0); setShowTimeline(true); setHasEvidence(false) }}>
        <label className="flex flex-col gap-1 text-[12px] font-medium text-[var(--color-text-secondary)]">
          Loại tín hiệu
          <select value={eventType} onChange={(event) => updateFilter(setEventType, event.target.value)} className="rounded-lg border border-[var(--color-border-default)] bg-white px-3 py-2 text-[13px] text-[var(--color-text-primary)]">
            <option value="">Tất cả tín hiệu</option>
            {EVENT_OPTIONS.map(([value, label]) => <option key={value} value={value}>{label}</option>)}
          </select>
        </label>
        <label className="flex flex-col gap-1 text-[12px] font-medium text-[var(--color-text-secondary)]">
          Từ thời điểm
          <input type="datetime-local" value={from} onChange={(event) => updateFilter(setFrom, event.target.value)} className="rounded-lg border border-[var(--color-border-default)] bg-white px-3 py-2 text-[13px] text-[var(--color-text-primary)]" />
        </label>
        <label className="flex flex-col gap-1 text-[12px] font-medium text-[var(--color-text-secondary)]">
          Đến thời điểm
          <input type="datetime-local" value={to} onChange={(event) => updateFilter(setTo, event.target.value)} className="rounded-lg border border-[var(--color-border-default)] bg-white px-3 py-2 text-[13px] text-[var(--color-text-primary)]" />
        </label>
      </form>

      {error && <p role="alert" className="rounded-lg border border-red-200 bg-red-50 p-3 text-[13px] font-medium text-red-800">{error}</p>}
      {showTimeline && <div className="flex items-center justify-between rounded-lg border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-4 py-3">
        <div>
          <h2 className="text-[13px] font-semibold text-[var(--color-text-primary)]">{hasEvidence ? 'Chi tiết ảnh bằng chứng' : EVENT_LABELS[eventType] || 'Chi tiết nhật ký'}</h2>
          <p className="text-[12px] text-[var(--color-text-secondary)]">{result?.totalElements || 0} mục</p>
        </div>
        <button type="button" onClick={() => { setShowTimeline(false); setHasEvidence(false); setEventType(''); setPage(0) }}
          className="rounded-lg border border-[var(--color-border-default)] px-3 py-2 text-[12px] font-semibold">Đóng chi tiết</button>
      </div>}
      {!showTimeline ? null : loading ? (
        <div className="rounded-xl border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] p-8 text-center text-[13px] text-[var(--color-text-secondary)]" aria-busy="true">Đang tải sự kiện…</div>
      ) : result?.content?.length ? (
        <div className="flex flex-col gap-3">
          {result.content.map((event) => <EventCard key={event.id} event={event} assignmentId={assignmentId} />)}
          <div className="flex items-center justify-between rounded-xl border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-4 py-3 text-[13px]">
            <span className="text-[var(--color-text-secondary)]">{result.totalElements} sự kiện · Trang {result.number + 1} / {Math.max(1, result.totalPages)}</span>
            <div className="flex gap-2">
              <button type="button" disabled={result.first} onClick={() => setPage((current) => Math.max(0, current - 1))} className="rounded-lg border border-[var(--color-border-default)] px-3 py-2 disabled:opacity-50">Trước</button>
              <button type="button" disabled={result.last} onClick={() => setPage((current) => current + 1)} className="rounded-lg border border-[var(--color-border-default)] px-3 py-2 disabled:opacity-50">Sau</button>
            </div>
          </div>
        </div>
      ) : !error ? (
        <div className="rounded-xl border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-5 py-12 text-center">
          <h2 className="font-semibold text-[var(--color-text-primary)]">Chưa có sự kiện giám sát</h2>
          <p className="mt-1 text-[13px] text-[var(--color-text-secondary)]">Các tín hiệu đã ghi nhận sẽ xuất hiện tại đây.</p>
        </div>
      ) : null}
    </section>
  )
}
