import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import { STATUS_META, normalizeAssignmentStatus } from '../../dashboard/components/assignment-list.jsx'
import { WiseFiBadge, WiseFiButton } from '../../dashboard/components/wisefi-primitives.jsx'
import { preExamApi } from '../api/pre-exam-api.js'
import { retainPreflightSession } from '../../proctoring/proctoring-preflight-session.js'
import { verifyCameraFace } from '../../proctoring/verify-camera-face.js'
import { FACE_SIGNAL_CONFIG } from '../../proctoring/face-signal-config.js'
import {
  computeCountdownState,
  formatWordCountRange,
  normalizePreExamInfo,
  verifyPreExamReadiness,
} from '../lib/pre-exam-readiness.js'

function formatFullDateTime(iso) {
  if (!iso) return 'Không giới hạn'
  try {
    return new Intl.DateTimeFormat('vi-VN', {
      day: '2-digit',
      month: '2-digit',
      year: 'numeric',
      hour: '2-digit',
      minute: '2-digit',
    }).format(new Date(iso))
  } catch {
    return 'Không giới hạn'
  }
}

export function PreExamPage({
  assignmentId,
  initialAssignment = null,
  onStartEditor,
  onOpenSubmission,
  onBackToClass,
  onBackToDashboard,
  onUnauthorized,
}) {
  const [serverInfo, setServerInfo] = useState(null)
  const [loading, setLoading] = useState(true)
  const [fetchError, setFetchError] = useState(null)
  const [checkingReadiness, setCheckingReadiness] = useState(false)
  const [readinessBlock, setReadinessBlock] = useState(null)
  const [faceCheckConsented, setFaceCheckConsented] = useState(false)
  const [preflightOpen, setPreflightOpen] = useState(false)
  const [preflightStream, setPreflightStream] = useState(null)
  const [preflightChecks, setPreflightChecks] = useState(null)
  const [clockOffsetMs, setClockOffsetMs] = useState(0)
  const [nowMs, setNowMs] = useState(() => Date.now())
  const checkingRef = useRef(false)
  const unlockedReloadedRef = useRef(false)
  const previewRef = useRef(null)
  const preflightStreamRef = useRef(null)
  preflightStreamRef.current = preflightStream

  const loadInfo = useCallback(async () => {
    if (!assignmentId) return
    setLoading(true)
    setFetchError(null)
    try {
      const data = await preExamApi.getPreExamInfo(assignmentId)
      setServerInfo(data)
      if (data?.serverTime) {
        const parsedServerMs = Date.parse(data.serverTime)
        if (Number.isFinite(parsedServerMs)) {
          setClockOffsetMs(parsedServerMs - Date.now())
        }
      }
    } catch (err) {
      if (err?.status === 401) {
        await onUnauthorized?.()
        return
      }
      setFetchError(err?.status === 404 ? 'not_found' : 'network')
    } finally {
      setLoading(false)
    }
  }, [assignmentId, onUnauthorized])

  useEffect(() => {
    unlockedReloadedRef.current = false
    setReadinessBlock(null)
    loadInfo()
  }, [loadInfo])

  const info = useMemo(
    () => normalizePreExamInfo(serverInfo, initialAssignment),
    [initialAssignment, serverInfo],
  )

  const effectiveNowMs = nowMs + clockOffsetMs
  const countdown = useMemo(
    () => computeCountdownState(info?.scheduledStartAt, effectiveNowMs),
    [effectiveNowMs, info?.scheduledStartAt],
  )

  useEffect(() => {
    if (!info?.scheduledStartAt) return undefined
    const timer = window.setInterval(() => {
      setNowMs(Date.now())
    }, 1000)
    return () => window.clearInterval(timer)
  }, [info?.scheduledStartAt])

  useEffect(() => {
    if (
      serverInfo?.lockedBeforeStart &&
      !countdown.locked &&
      !unlockedReloadedRef.current
    ) {
      unlockedReloadedRef.current = true
      loadInfo()
    }
  }, [countdown.locked, loadInfo, serverInfo?.lockedBeforeStart])

  useEffect(() => {
    if (!previewRef.current || !preflightStream) return
    previewRef.current.srcObject = preflightStream
    void previewRef.current.play().catch(() => {})
  }, [preflightOpen, preflightStream])

  useEffect(() => () => {
    preflightStreamRef.current?.getTracks?.().forEach((track) => track.stop())
  }, [])

  async function runPreflightChecks() {
    if (!info || checkingRef.current) return
    checkingRef.current = true
    setCheckingReadiness(true)
    setReadinessBlock(null)
    let acquiredStream = null
    const checks = {
      camera: info.cameraRequired ? 'checking' : 'not_required',
      face: info.cameraRequired ? 'checking' : 'not_required',
      fullscreen: info.monitorFullscreen ? 'checking' : 'not_required',
      tab: info.monitorTab ? 'ready' : 'not_required',
    }
    setPreflightChecks(checks)

    try {
      if (info.cameraRequired && !faceCheckConsented) {
        checks.camera = 'blocked'
        checks.face = 'blocked'
        setReadinessBlock({
          reason: 'FACE_CHECK_CONSENT_REQUIRED',
          title: 'Cần đồng ý kiểm tra khuôn mặt trước khi thi',
          message: 'Đọc thông tin giám sát và tích chọn đồng ý để tiếp tục.',
        })
        setPreflightChecks({ ...checks })
        return
      }
      if (info.cameraRequired && !FACE_SIGNAL_CONFIG.enabled) {
        checks.camera = 'blocked'
        checks.face = 'blocked'
        setReadinessBlock({
          reason: 'FACE_CHECK_DISABLED',
          title: 'Giám sát khuôn mặt hiện không khả dụng',
          message: 'Bài thi yêu cầu giám sát khuôn mặt nhưng tính năng này đang bị tắt. Hãy báo giáo viên hoặc quản trị viên.',
        })
        setPreflightChecks({ ...checks })
        return
      }

      if (info.monitorFullscreen) {
        if (document.fullscreenElement) {
          checks.fullscreen = 'ready'
        } else if (typeof document.documentElement?.requestFullscreen !== 'function') {
          checks.fullscreen = 'blocked'
          setReadinessBlock({
            reason: 'FULLSCREEN_UNAVAILABLE',
            title: 'Trình duyệt không hỗ trợ chế độ toàn màn hình',
            message: 'Hãy mở bài thi bằng trình duyệt được hỗ trợ rồi thử lại.',
          })
        } else {
          try {
            await document.documentElement.requestFullscreen()
            checks.fullscreen = document.fullscreenElement ? 'ready' : 'blocked'
            if (checks.fullscreen === 'blocked') throw new Error('Fullscreen did not become active')
          } catch {
            checks.fullscreen = 'blocked'
            setReadinessBlock({
              reason: 'FULLSCREEN_DENIED',
              title: 'Chưa thể bật chế độ toàn màn hình',
              message: 'Cho phép trình duyệt vào chế độ toàn màn hình rồi chạy kiểm tra lại.',
            })
          }
        }
      }

      const readiness = await verifyPreExamReadiness({
        info,
        nowMs: Date.now() + clockOffsetMs,
        retainCameraStream: info.cameraRequired,
      })
      if (!readiness.allowed) {
        if (info.cameraRequired) checks.camera = 'blocked'
        setReadinessBlock(readiness)
        setPreflightChecks({ ...checks, face: info.cameraRequired ? 'blocked' : 'not_required' })
        return
      }
      acquiredStream = readiness.stream || null
      if (info.cameraRequired) checks.camera = 'ready'

      if (info.cameraRequired) {
        const faceReadiness = await verifyCameraFace(acquiredStream)
        if (!faceReadiness.ready) {
          acquiredStream?.getTracks?.().forEach((track) => track.stop())
          acquiredStream = null
          checks.face = 'blocked'
          setReadinessBlock({
            reason: faceReadiness.reason,
            title: faceReadiness.reason === 'FACE_NOT_DETECTED'
              ? 'Chưa nhận diện được khuôn mặt'
              : faceReadiness.reason === 'EYES_CLOSED' || faceReadiness.reason === 'EYES_NOT_DETECTED'
                ? 'Chưa xác minh được cả hai mắt'
                : 'Kiểm tra khuôn mặt chưa sẵn sàng',
            message: faceReadiness.message,
          })
          setPreflightChecks({ ...checks })
          return
        }
        checks.face = 'ready'
      }

      preflightStream?.getTracks?.().forEach((track) => track.stop())
      setPreflightStream(acquiredStream)
      acquiredStream = null
      setPreflightChecks({ ...checks })
      if (checks.fullscreen === 'blocked') {
        setReadinessBlock((current) => current || {
          reason: 'FULLSCREEN_REQUIRED',
          title: 'Cần bật toàn màn hình để vào bài',
          message: 'Bật toàn màn hình rồi chạy kiểm tra lại trước khi vào làm bài.',
        })
      }
    } catch {
      acquiredStream?.getTracks?.().forEach((track) => track.stop())
      setReadinessBlock({
        reason: 'MONITORING_SETUP_FAILED',
        title: 'Không thể thiết lập giám sát',
        message: 'Camera hoặc chế độ toàn màn hình chưa sẵn sàng. Hãy kiểm tra thiết bị và thử lại.',
      })
      setPreflightChecks({ ...checks, camera: info.cameraRequired ? 'blocked' : 'not_required' })
    } finally {
      checkingRef.current = false
      setCheckingReadiness(false)
    }
  }

  function handleEnterExam() {
    if (!info || !preflightChecks || checkingReadiness) return
    const ready = Object.values(preflightChecks).every((status) => status === 'ready' || status === 'not_required')
    if (!ready) return
    if (info.cameraRequired) {
      retainPreflightSession(info.assignmentId, preflightStream, faceCheckConsented)
      preflightStreamRef.current = null
      setPreflightStream(null)
    }
    onStartEditor?.(info, { cameraReadinessVerified: info.cameraRequired })
  }

  function closePreflight() {
    preflightStream?.getTracks?.().forEach((track) => track.stop())
    setPreflightStream(null)
    setPreflightChecks(null)
    setReadinessBlock(null)
    setPreflightOpen(false)
    if (document.fullscreenElement) void document.exitFullscreen?.().catch(() => {})
  }

  if (loading && !info) {
    return (
      <div
        className="h-[280px] animate-pulse rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] p-6"
        aria-busy="true"
      />
    )
  }

  if (fetchError === 'network' && !info) {
    return (
      <section className="flex flex-col items-center justify-center gap-3 rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-6 py-16 text-center">
        <h1 className="text-[18px] font-semibold text-[var(--color-text-primary)]">
          Không thể tải thông tin bài tập
        </h1>
        <p className="max-w-[440px] text-[14px] text-[var(--color-text-secondary)]">
          Vui lòng kiểm tra kết nối mạng và thử tải lại thông tin trước khi làm bài.
        </p>
        <div className="flex flex-wrap items-center justify-center gap-2">
          <WiseFiButton variant="outline" onClick={onBackToDashboard}>
            ← Quay lại Lớp học của tôi
          </WiseFiButton>
          <WiseFiButton variant="primary" onClick={loadInfo}>
            Thử lại
          </WiseFiButton>
        </div>
      </section>
    )
  }

  if (fetchError === 'not_found' || !info) {
    return (
      <section className="flex flex-col items-center justify-center gap-3 rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-6 py-16 text-center">
        <h1 className="text-[18px] font-semibold text-[var(--color-text-primary)]">
          Không tìm thấy bài tập
        </h1>
        <p className="max-w-[440px] text-[14px] text-[var(--color-text-secondary)]">
          Bài tập không tồn tại hoặc thuộc lớp học bạn chưa tham gia.
        </p>
        <WiseFiButton variant="soft" onClick={onBackToDashboard}>
          ← Quay lại Lớp học của tôi
        </WiseFiButton>
      </section>
    )
  }

  const normalizedStatus = normalizeAssignmentStatus(info.status)
  const statusMeta = STATUS_META[info.status] || STATUS_META[normalizedStatus] || STATUS_META.not_started
  const isExam = info.mode === 'exam'
  const isLockedBeforeStart = isExam && countdown.locked

  // AC3: Exam not yet open -> show ONLY schedule & countdown timer, NEVER expose exam content or details
  if (isLockedBeforeStart) {
    const pad = (val) => String(val).padStart(2, '0')
    return (
      <section className="space-y-6 rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] p-5 sm:p-7">
        <div className="space-y-2">
          <div className="flex flex-wrap items-center gap-2">
            <WiseFiBadge tone="amber">Chưa tới giờ mở đề</WiseFiBadge>
            <WiseFiBadge tone="gray">Exam</WiseFiBadge>
            {info.classroomCode && <WiseFiBadge tone="blue">{info.classroomCode}</WiseFiBadge>}
          </div>
          <h1 className="text-[22px] font-bold leading-[30px] text-[var(--color-text-primary)] sm:text-[24px] sm:leading-[32px]">
            Lịch thi đã lên lịch
          </h1>
          <p className="text-[14px] text-[var(--color-text-secondary)]">
            {[
              info.classroomName ? `Lớp: ${info.classroomCode} · ${info.classroomName}` : null,
              info.teacherName ? `GV: ${info.teacherName}` : null,
            ]
              .filter(Boolean)
              .join(' · ')}
          </p>
        </div>

        <div className="rounded-[14px] border border-[var(--color-border-teacher)] bg-[var(--color-bg-teacher-soft)] p-5 text-center sm:p-6">
          <p className="text-[12px] font-semibold uppercase tracking-[0.08em] text-[var(--color-text-teacher)]">
            Đồng hồ đếm ngược đến giờ mở đề
          </p>
          <div
            className="mt-3 flex flex-wrap items-center justify-center gap-2.5 sm:gap-3"
            role="timer"
            aria-live="off"
            aria-label={`Còn ${countdown.formattedClock} tới giờ mở đề`}
          >
            {countdown.days > 0 && (
              <div className="min-w-[74px] rounded-[12px] border border-[var(--color-border-teacher)] bg-white px-3 py-2.5">
                <p className="font-mono text-[22px] font-bold text-[var(--color-text-primary)]">
                  {pad(countdown.days)}
                </p>
                <p className="text-[11px] font-medium text-[var(--color-text-secondary)]">Ngày</p>
              </div>
            )}
            <div className="min-w-[74px] rounded-[12px] border border-[var(--color-border-teacher)] bg-white px-3 py-2.5">
              <p className="font-mono text-[22px] font-bold text-[var(--color-text-primary)]">
                {pad(countdown.hours)}
              </p>
              <p className="text-[11px] font-medium text-[var(--color-text-secondary)]">Giờ</p>
            </div>
            <div className="min-w-[74px] rounded-[12px] border border-[var(--color-border-teacher)] bg-white px-3 py-2.5">
              <p className="font-mono text-[22px] font-bold text-[var(--color-text-primary)]">
                {pad(countdown.minutes)}
              </p>
              <p className="text-[11px] font-medium text-[var(--color-text-secondary)]">Phút</p>
            </div>
            <div className="min-w-[74px] rounded-[12px] border border-[var(--color-border-teacher)] bg-white px-3 py-2.5">
              <p className="font-mono text-[22px] font-bold text-[var(--color-text-primary)]">
                {pad(countdown.seconds)}
              </p>
              <p className="text-[11px] font-medium text-[var(--color-text-secondary)]">Giây</p>
            </div>
          </div>

          <div className="mt-4 grid grid-cols-1 gap-2 text-[13px] text-[var(--color-text-secondary)] sm:grid-cols-2">
            <p>
              <span className="font-semibold text-[var(--color-text-primary)]">Giờ mở đề: </span>
              {formatFullDateTime(info.scheduledStartAt)}
            </p>
            <p>
              <span className="font-semibold text-[var(--color-text-primary)]">Hạn đóng đề: </span>
              {formatFullDateTime(info.dueAt)}
            </p>
          </div>
        </div>

        <p className="rounded-[12px] bg-[var(--color-bg-canvas)] px-4 py-3 text-[13px] text-[var(--color-text-secondary)]">
          Nội dung câu hỏi và chủ đề bài thi được bảo mật tuyệt đối trước giờ mở đề. Nút bắt đầu sẽ tự động kích hoạt khi đồng hồ đếm ngược kết thúc.
        </p>

        <div className="flex flex-wrap items-center justify-between gap-3 border-t border-[var(--color-border-default)] pt-4">
          <WiseFiButton
            variant="outline"
            onClick={() =>
              info.classroomId ? onBackToClass?.(info.classroomId) : onBackToDashboard?.()
            }
          >
            ← Quay lại lớp học
          </WiseFiButton>
          <WiseFiButton variant="primary" disabled>
            Start Assignment
          </WiseFiButton>
        </div>
      </section>
    )
  }

  const durationLabel =
    isExam && info.durationSeconds
      ? `${Math.ceil(info.durationSeconds / 60)} phút`
      : 'Không giới hạn thời gian'
  const dueLabel = info.dueAt ? formatFullDateTime(info.dueAt) : 'Không giới hạn hạn nộp'
  const wordCountLabel = formatWordCountRange(info.wordCountMin, info.wordCountMax)
  const isSubmittedOrGraded =
    normalizedStatus === 'submitted' || normalizedStatus === 'results_available'

  if (preflightOpen) {
    const checkRows = [
      ['camera', 'Quyền truy cập camera', info.cameraRequired ? 'Cho phép camera và giữ luồng hình ảnh hoạt động trong lúc làm bài.' : 'Bài này không yêu cầu camera.'],
      ['face', 'Khuôn mặt và mắt', info.cameraRequired ? 'Kiểm tra camera nhìn thấy một khuôn mặt và hai mắt mở.' : 'Không yêu cầu kiểm tra khuôn mặt.'],
      ['fullscreen', 'Chế độ toàn màn hình', info.monitorFullscreen ? 'Cần bật toàn màn hình trước khi vào bài.' : 'Bài này không yêu cầu toàn màn hình.'],
      ['tab', 'Theo dõi tab bài thi', info.monitorTab ? 'Sự kiện rời tab hoặc mất focus sẽ được ghi nhận trong lúc làm bài.' : 'Không bật theo dõi rời tab cho bài này.'],
    ]
    const labels = { idle: 'Chưa kiểm tra', ready: 'Đạt', checking: 'Đang kiểm tra', blocked: 'Chưa đạt', not_required: 'Không yêu cầu' }
    const canEnter = Boolean(preflightChecks) && Object.values(preflightChecks).every((status) => status === 'ready' || status === 'not_required')

    return (
      <section className="space-y-5 rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] p-5 sm:p-7" aria-labelledby="preflight-title">
        <div className="flex flex-wrap items-start justify-between gap-3">
          <div>
            <p className="text-[12px] font-semibold uppercase tracking-[0.08em] text-[var(--color-text-teacher)]">Kiểm tra thiết bị</p>
            <h1 id="preflight-title" className="mt-1 text-[22px] font-bold text-[var(--color-text-primary)]">Sẵn sàng vào bài thi?</h1>
            <p className="mt-1 text-[14px] text-[var(--color-text-secondary)]">Kiểm tra camera và các yêu cầu giám sát trước khi bắt đầu.</p>
          </div>
          <WiseFiButton variant="outline" onClick={closePreflight}>Quay lại thông tin bài</WiseFiButton>
        </div>

        <div className="grid gap-4 lg:grid-cols-[minmax(0,1.15fr)_minmax(320px,0.85fr)]">
          <div className="overflow-hidden rounded-[16px] border border-[#263345] bg-[#101820]">
            <div className="relative flex aspect-video items-center justify-center bg-[radial-gradient(ellipse_at_center,#263747_0%,#101820_72%)]">
              {preflightStream ? (
                <video ref={previewRef} autoPlay muted playsInline className="h-full w-full scale-x-[-1] object-cover" aria-label="Xem trước camera dạng gương" />
              ) : (
                <div className="mx-auto max-w-[300px] px-5 text-center text-white">
                  <div className="mx-auto mb-3 flex h-14 w-14 items-center justify-center rounded-full bg-white/10 text-2xl" aria-hidden="true">◉</div>
                  <p className="text-[15px] font-semibold">Camera chưa được kết nối</p>
                  <p className="mt-1 text-[13px] leading-5 text-white/70">Nhấn nút kiểm tra để cấp quyền và xem trước hình ảnh.</p>
                </div>
              )}
              <div className="absolute bottom-3 left-3 rounded-full bg-black/60 px-3 py-1.5 text-[12px] font-medium text-white">{preflightStream ? 'Xem trước trực tiếp · Không ghi video' : 'Xem trước camera'}</div>
            </div>
            <div className="flex items-center justify-between gap-3 px-4 py-3 text-[13px] text-white/80">
              <span>{info.cameraRequired ? 'Camera sẽ hoạt động trong suốt bài thi.' : 'Camera không bắt buộc cho bài này.'}</span>
              {preflightStream && <span className="rounded-full bg-emerald-400/15 px-2.5 py-1 text-emerald-300">● Đang hoạt động</span>}
            </div>
          </div>

          <div className="space-y-3 rounded-[16px] border border-[var(--color-border-default)] p-4 sm:p-5">
            <div><h2 className="text-[16px] font-semibold text-[var(--color-text-primary)]">Điều kiện vào làm bài</h2><p className="mt-1 text-[13px] text-[var(--color-text-secondary)]">Mọi yêu cầu bắt buộc cần đạt trước khi nút vào bài được mở.</p></div>
            <ul className="divide-y divide-[var(--color-border-default)]">
              {checkRows.map(([key, title, description]) => {
                const status = preflightChecks?.[key] || 'idle'
                const tone = status === 'ready' ? 'text-emerald-700 bg-emerald-50' : status === 'blocked' ? 'text-red-700 bg-red-50' : status === 'not_required' ? 'text-[var(--color-text-secondary)] bg-[var(--color-bg-canvas)]' : 'text-blue-700 bg-blue-50'
                return (
                  <li key={key} className="flex items-start justify-between gap-3 py-3 first:pt-1 last:pb-1">
                    <div><p className="text-[14px] font-semibold text-[var(--color-text-primary)]">{title}</p><p className="mt-0.5 text-[12px] leading-[18px] text-[var(--color-text-secondary)]">{description}</p></div>
                    <span className={'shrink-0 rounded-full px-2.5 py-1 text-[11px] font-semibold ' + tone} aria-live="polite">{labels[status]}</span>
                  </li>
                )
              })}
            </ul>
            {info.cameraRequired && <label className="flex cursor-pointer items-start gap-2 rounded-[10px] border border-[var(--color-border-default)] bg-[var(--color-bg-canvas)] p-3 text-[12px] leading-[18px] text-[var(--color-text-secondary)]"><input type="checkbox" checked={faceCheckConsented} onChange={(event) => setFaceCheckConsented(event.target.checked)} className="mt-1 h-4 w-4 shrink-0 accent-blue-600" /><span>Tôi đồng ý bật camera và phân tích tín hiệu khuôn mặt, mắt, hướng nhìn trong khi thi. Hình ảnh được xử lý để ghi nhận sự kiện; chỉ ảnh tĩnh khi phát hiện nhiều người có thể được gửi cho giáo viên. Hệ thống không ghi hoặc lưu video. Mô hình nhận diện được tải từ máy chủ bên ngoài; dữ liệu sử dụng và hiệu năng có thể được gửi tới Google.</span></label>}
            {readinessBlock && <div role="alert" className="space-y-1 rounded-[10px] border border-[#fecaca] bg-[var(--color-bg-danger-soft)] p-3 text-[12px] text-[var(--color-text-danger)]"><p className="font-semibold">{readinessBlock.title}</p><p className="leading-5">{readinessBlock.message}</p></div>}
            <div className="flex flex-col gap-2 pt-1 sm:flex-row"><WiseFiButton variant="outline" disabled={checkingReadiness} onClick={runPreflightChecks}>{checkingReadiness ? 'Đang kiểm tra…' : preflightChecks ? 'Kiểm tra lại' : 'Kiểm tra camera & thiết bị'}</WiseFiButton><WiseFiButton variant="primary" disabled={!canEnter || checkingReadiness} onClick={handleEnterExam}>Vào làm bài</WiseFiButton></div>
          </div>
        </div>
        <p className="text-[12px] leading-5 text-[var(--color-text-secondary)]">Nếu camera bị từ chối hoặc không nhận diện được khuôn mặt, bài thi sẽ chưa mở. Bạn có thể chỉnh quyền camera rồi kiểm tra lại.</p>
      </section>
    )
  }

  return (
    <section className="space-y-5 rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] p-5 sm:p-7">
      <div className="space-y-2">
        <div className="flex flex-wrap items-center gap-2">
          <WiseFiBadge tone={statusMeta.tone}>{statusMeta.label}</WiseFiBadge>
          <WiseFiBadge tone="gray">{isExam ? 'Exam' : 'Practice'}</WiseFiBadge>
          {info.classroomCode && <WiseFiBadge tone="blue">{info.classroomCode}</WiseFiBadge>}
        </div>
        <h1 className="text-[22px] font-bold leading-[30px] text-[var(--color-text-primary)] sm:text-[24px] sm:leading-[32px]">
          {info.title}
        </h1>
        <p className="text-[14px] text-[var(--color-text-secondary)]">
          {[
            info.classroomName ? `Lớp học: ${info.classroomCode} · ${info.classroomName}` : null,
            info.teacherName ? `Giáo viên: ${info.teacherName}` : null,
          ]
            .filter(Boolean)
            .join(' · ')}
        </p>
      </div>

      {/* AC1: Mode (Exam/Practice), Duration, Due date, Word count range */}
      <div className="grid grid-cols-1 gap-3 rounded-[14px] bg-[var(--color-bg-canvas)] p-4 sm:grid-cols-2 lg:grid-cols-4">
        <div className="space-y-1 rounded-[10px] bg-[var(--color-bg-surface)] p-3.5">
          <p className="text-[12px] font-medium text-[var(--color-text-secondary)]">Loại bài</p>
          <p className="text-[14px] font-semibold text-[var(--color-text-primary)]">
            {isExam ? 'Exam (Bài kiểm tra)' : 'Practice (Luyện tập)'}
          </p>
        </div>
        <div className="space-y-1 rounded-[10px] bg-[var(--color-bg-surface)] p-3.5">
          <p className="text-[12px] font-medium text-[var(--color-text-secondary)]">Thời lượng</p>
          <p className="text-[14px] font-semibold text-[var(--color-text-primary)]">
            {durationLabel}
          </p>
        </div>
        <div className="space-y-1 rounded-[10px] bg-[var(--color-bg-surface)] p-3.5">
          <p className="text-[12px] font-medium text-[var(--color-text-secondary)]">Hạn nộp</p>
          <p className="text-[14px] font-semibold text-[var(--color-text-primary)]">{dueLabel}</p>
        </div>
        <div className="space-y-1 rounded-[10px] bg-[var(--color-bg-surface)] p-3.5">
          <p className="text-[12px] font-medium text-[var(--color-text-secondary)]">Khoảng số từ</p>
          <p className="text-[14px] font-semibold text-[var(--color-text-primary)]">
            {wordCountLabel}
          </p>
        </div>
      </div>

      {/* AC1 / AC2 / AC4: Monitoring Rules (Exam) vs Practice immediate access */}
      {isExam ? (
        <div className="space-y-3 rounded-[14px] border border-[var(--color-border-teacher)] bg-[var(--color-bg-teacher-soft)]/60 p-4 sm:p-5">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <h2 className="text-[15px] font-semibold text-[var(--color-text-primary)]">
              Quy chế giám sát phòng thi (Exam)
            </h2>
            <WiseFiBadge tone={info.cameraRequired || info.monitorTab || info.monitorFullscreen ? 'blue' : 'gray'}>
              {info.cameraRequired || info.monitorTab || info.monitorFullscreen ? 'Có giám sát' : 'Tiêu chuẩn'}
            </WiseFiBadge>
          </div>

          <ul className="space-y-2 text-[13px] leading-[20px] text-[var(--color-text-secondary)]">
            <li className="flex items-start gap-2">
              <span className="mt-0.5 font-bold text-[var(--color-text-teacher)]">•</span>
              <span>
                <strong className="text-[var(--color-text-primary)]">Camera giám sát: </strong>
                {info.cameraRequired
                  ? 'Bắt buộc cấp quyền Camera trước khi vào bài thi. Nếu từ chối quyền Camera, hệ thống sẽ chặn truy cập vào bài làm.'
                  : 'Không yêu cầu bật Camera đối với bài kiểm tra này.'}
              </span>
            </li>
            <li className="flex items-start gap-2">
              <span className="mt-0.5 font-bold text-[var(--color-text-teacher)]">•</span>
              <span>
                <strong className="text-[var(--color-text-primary)]">Toàn màn hình: </strong>
                {info.monitorFullscreen
                  ? 'Cần giữ chế độ toàn màn hình trong khi làm bài. Nếu thoát, bài làm sẽ tạm khóa đến khi bạn vào lại.'
                  : 'Không yêu cầu toàn màn hình cho bài thi này.'}
              </span>
            </li>
            <li className="flex items-start gap-2">
              <span className="mt-0.5 font-bold text-[var(--color-text-teacher)]">•</span>
              <span>
                <strong className="text-[var(--color-text-primary)]">Giám sát chuyển Tab: </strong>
                {info.monitorTab
                  ? 'Hệ thống ghi nhận lúc tab/cửa sổ bài thi mất focus và thời lượng đến khi quay lại. Trình duyệt không cung cấp tên ứng dụng bên ngoài hoặc nội dung màn hình.'
                  : 'Không bật theo dõi rời tab cho bài kiểm tra này.'}
              </span>
            </li>
            <li className="flex items-start gap-2">
              <span className="mt-0.5 font-bold text-[var(--color-text-teacher)]">•</span>
              <span>
                <strong className="text-[var(--color-text-primary)]">Tự động thu bài: </strong>
                Đồng hồ tính giờ bắt đầu ngay khi vào bài làm và tự động nộp khi hết thời lượng quy định.
              </span>
            </li>
          </ul>

        </div>
      ) : (
        <div className="rounded-[14px] border border-[#a7f3d0] bg-[var(--color-bg-student-soft)] px-4 py-3.5 text-[13px] leading-[20px] text-[var(--color-text-student)]">
          <p className="font-semibold">Chế độ Luyện tập (Practice) — Sẵn sàng làm bài ngay</p>
          <p className="mt-0.5 opacity-95">
            Bài luyện tập không yêu cầu cấp quyền Camera và không giới hạn giám sát tab. Nhấn{' '}
            <strong>Start Assignment</strong> để vào không gian làm bài ngay.
          </p>
        </div>
      )}

      {/* AC2: Camera denial / error block & reminder */}
      {readinessBlock && (
        <div
          role="alert"
          className="space-y-1.5 rounded-[12px] border border-[#fecaca] bg-[var(--color-bg-danger-soft)] px-4 py-3.5 text-[13px] text-[var(--color-text-danger)]"
        >
          <p className="font-semibold">{readinessBlock.title}</p>
          <p className="leading-[19px]">{readinessBlock.message}</p>
        </div>
      )}

      <div className="flex flex-wrap items-center justify-between gap-3 border-t border-[var(--color-border-default)] pt-4">
        <div className="flex flex-wrap items-center gap-2">
          {info.classroomId && (
            <WiseFiButton variant="outline" onClick={() => onBackToClass?.(info.classroomId)}>
              ← Về lớp {info.classroomCode || ''}
            </WiseFiButton>
          )}
          <WiseFiButton variant="outline" onClick={onBackToDashboard}>
            Tất cả lớp học
          </WiseFiButton>
        </div>

        {isSubmittedOrGraded ? (
          <WiseFiButton variant="soft" onClick={() => onOpenSubmission?.(info)}>
            Xem trạng thái bài nộp →
          </WiseFiButton>
        ) : (
          <WiseFiButton
            variant="primary"
            disabled={checkingReadiness}
            onClick={() => { setPreflightChecks(null); setReadinessBlock(null); setPreflightOpen(true) }}
          >
            {checkingReadiness ? 'Đang kiểm tra giám sát…' : 'Kiểm tra trước khi làm'}
          </WiseFiButton>
        )}
      </div>
    </section>
  )
}
