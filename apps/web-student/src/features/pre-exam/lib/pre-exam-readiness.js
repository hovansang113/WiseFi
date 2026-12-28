export function normalizePreExamInfo(apiInfo, fallbackAssignment = null) {
  const source = apiInfo || fallbackAssignment
  if (!source) return null

  const mode = String(source.mode || 'practice').toLowerCase() === 'exam' ? 'exam' : 'practice'
  const cameraRequired = mode === 'exam' && Boolean(source.cameraRequired ?? source.monitorCamera)
  const monitorTab = mode === 'exam' && Boolean(source.monitorTab)
  const monitorFullscreen = mode === 'exam' && Boolean(source.monitorFullscreen)

  return {
    assignmentId: source.assignmentId ?? source.id,
    classroomId: source.classroomId ?? null,
    classroomCode: source.classroomCode || '',
    classroomName: source.classroomName || '',
    teacherName: source.teacherName || '',
    title: source.title || '',
    mode,
    status: source.status || 'not_started',
    durationSeconds: mode === 'exam' ? (source.durationSeconds ?? null) : null,
    assignedAt: source.assignedAt || null,
    scheduledStartAt: mode === 'exam' ? (source.scheduledStartAt ?? source.opensAt ?? null) : null,
    dueAt: source.dueAt || null,
    serverTime: source.serverTime || null,
    lockedBeforeStart: Boolean(mode === 'exam' && source.lockedBeforeStart),
    wordCountMin: source.wordCountMin ?? null,
    wordCountMax: source.wordCountMax ?? null,
    monitorTab,
    cameraRequired,
    monitorCamera: cameraRequired,
    monitorFullscreen,
    attemptId: source.attemptId ?? null,
  }
}

export function formatWordCountRange(wordCountMin, wordCountMax) {
  const hasMin = typeof wordCountMin === 'number' && wordCountMin > 0
  const hasMax = typeof wordCountMax === 'number' && wordCountMax > 0

  if (hasMin && hasMax) {
    if (wordCountMin === wordCountMax) {
      return `Khoảng ${wordCountMin} từ`
    }
    return `${Math.min(wordCountMin, wordCountMax)}–${Math.max(wordCountMin, wordCountMax)} từ`
  }
  if (hasMin) return `Tối thiểu ${wordCountMin} từ`
  if (hasMax) return `Tối đa ${wordCountMax} từ`
  return 'Theo yêu cầu câu hỏi'
}

export function computeCountdownState(scheduledStartAt, nowMs = Date.now()) {
  if (!scheduledStartAt) {
    return {
      locked: false,
      remainingMs: 0,
      days: 0,
      hours: 0,
      minutes: 0,
      seconds: 0,
      formattedClock: '00:00:00',
    }
  }

  const targetMs = Date.parse(scheduledStartAt)
  if (!Number.isFinite(targetMs) || targetMs <= nowMs) {
    return {
      locked: false,
      remainingMs: 0,
      days: 0,
      hours: 0,
      minutes: 0,
      seconds: 0,
      formattedClock: '00:00:00',
    }
  }

  const remainingMs = targetMs - nowMs
  const totalSeconds = Math.ceil(remainingMs / 1000)
  const days = Math.floor(totalSeconds / 86400)
  const hours = Math.floor((totalSeconds % 86400) / 3600)
  const minutes = Math.floor((totalSeconds % 3600) / 60)
  const seconds = totalSeconds % 60

  const pad = (num) => String(num).padStart(2, '0')
  const timePart = `${pad(hours)}:${pad(minutes)}:${pad(seconds)}`

  return {
    locked: true,
    remainingMs,
    days,
    hours,
    minutes,
    seconds,
    formattedClock: days > 0 ? `${days} ngày · ${timePart}` : timePart,
  }
}

function mapCameraReadinessError(error) {
  switch (error?.name) {
    case 'NotAllowedError':
    case 'SecurityError':
    case 'PermissionDeniedError':
      return {
        reason: 'CAMERA_DENIED',
        title: 'Chưa được cấp quyền Camera — Không thể bắt đầu bài thi',
        message:
          'Bài thi này yêu cầu bật camera giám sát. Bạn đã từ chối quyền truy cập camera, vui lòng mở cài đặt quyền trên thanh địa chỉ trình duyệt, chọn "Cho phép" (Allow) cho Camera rồi nhấn lại Start Assignment.',
      }
    case 'NotFoundError':
    case 'DevicesNotFoundError':
      return {
        reason: 'CAMERA_NOT_FOUND',
        title: 'Không tìm thấy thiết bị Camera',
        message:
          'Hệ thống không phát hiện camera trên thiết bị của bạn. Vui lòng kết nối hoặc bật camera trước khi nhấn Start Assignment.',
      }
    case 'NotReadableError':
    case 'TrackStartError':
    case 'AbortError':
      return {
        reason: 'CAMERA_BUSY',
        title: 'Camera đang bận hoặc gặp sự cố',
        message:
          'Không thể truy cập camera (có thể đang được ứng dụng khác sử dụng). Hãy đóng các ứng dụng đang dùng camera rồi thử lại.',
      }
    default:
      return {
        reason: 'CAMERA_ERROR',
        title: 'Không thể xác minh Camera',
        message:
          'Đã xảy ra sự cố khi kiểm tra camera trước giờ thi. Vui lòng kiểm tra quyền trình duyệt và thiết bị rồi thử lại.',
      }
  }
}

export async function verifyPreExamReadiness({
  info,
  nowMs = Date.now(),
  mediaDevices = typeof navigator !== 'undefined' ? navigator.mediaDevices : undefined,
  retainCameraStream = false,
}) {
  if (!info) {
    return {
      allowed: false,
      reason: 'MISSING_ASSIGNMENT',
      title: 'Không tìm thấy thông tin bài tập',
      message: 'Vui lòng tải lại trang rồi thử lại.',
      cameraChecked: false,
    }
  }

  const countdown = computeCountdownState(info.scheduledStartAt, nowMs)
  if (info.mode === 'exam' && countdown.locked) {
    return {
      allowed: false,
      reason: 'NOT_OPEN_YET',
      title: 'Chưa tới giờ mở đề',
      message: 'Bài thi chưa mở. Vui lòng chờ đến đúng giờ thi theo đồng hồ đếm ngược.',
      cameraChecked: false,
    }
  }

  if (info.mode !== 'exam' || !info.cameraRequired) {
    return {
      allowed: true,
      reason: info.mode === 'practice' ? 'PRACTICE_READY' : 'EXAM_READY',
      title: '',
      message: '',
      cameraChecked: false,
    }
  }

  const getUserMedia = mediaDevices?.getUserMedia
  if (typeof getUserMedia !== 'function') {
    return {
      allowed: false,
      reason: 'CAMERA_UNAVAILABLE',
      title: 'Trình duyệt không hỗ trợ truy cập Camera',
      message:
        'Bài thi này yêu cầu camera giám sát nhưng trình duyệt không hỗ trợ hoặc chưa chạy trên kết nối bảo mật (HTTPS/localhost).',
      cameraChecked: false,
    }
  }

  let stream = null
  let keepStream = false
  try {
    stream = await getUserMedia.call(mediaDevices, { video: true, audio: false })
    const videoTracks = typeof stream?.getVideoTracks === 'function' ? stream.getVideoTracks() : []
    if (videoTracks.length === 0) {
      return {
        allowed: false,
        reason: 'CAMERA_NO_TRACK',
        title: 'Không nhận được tín hiệu hình ảnh từ Camera',
        message: 'Vui lòng kiểm tra lại thiết bị camera của bạn rồi nhấn Start Assignment.',
        cameraChecked: false,
      }
    }
    keepStream = retainCameraStream
    return {
      allowed: true,
      reason: 'CAMERA_GRANTED',
      title: '',
      message: '',
      cameraChecked: true,
      stream: retainCameraStream ? stream : undefined,
    }
  } catch (error) {
    const mapped = mapCameraReadinessError(error)
    return {
      allowed: false,
      ...mapped,
      cameraChecked: false,
    }
  } finally {
    if (!keepStream && stream && typeof stream.getTracks === 'function') {
      stream.getTracks().forEach((track) => track.stop())
    }
  }
}
