const THREE_HOURS_MS = 3 * 60 * 60 * 1000
const MINUTE_MS = 60 * 1000
const HOUR_MS = 60 * MINUTE_MS
const DAY_MS = 24 * HOUR_MS
const WEEK_MS = 7 * DAY_MS

export const NOTIFICATION_TYPES = {
  ASSIGNMENT_CREATED: 'ASSIGNMENT_CREATED',
  RESULTS_READY: 'RESULTS_READY',
  DEADLINE_REMINDER: 'DEADLINE_REMINDER',
  AI_GRADING_READY: 'AI_GRADING_READY',
  CLASS_JOINED: 'CLASS_JOINED',
  STUDENT_JOINED_CLASS: 'STUDENT_JOINED_CLASS',
  RESULT_UPDATED: 'RESULT_UPDATED',
}

export function formatUnreadBadgeCount(unreadCount) {
  const numeric = Number(unreadCount) || 0
  if (numeric <= 0) return ''
  if (numeric > 99) return '99+'
  return String(numeric)
}

export function formatRelativeTimeVi(isoTimestamp, nowMs = Date.now()) {
  if (!isoTimestamp) return 'Vừa xong'
  const createdMs = Date.parse(isoTimestamp)
  if (!Number.isFinite(createdMs)) return 'Vừa xong'

  const diffMs = Math.max(0, nowMs - createdMs)
  if (diffMs < MINUTE_MS) {
    return 'Vừa xong'
  }
  if (diffMs < HOUR_MS) {
    return `${Math.floor(diffMs / MINUTE_MS)} phút`
  }
  if (diffMs < DAY_MS) {
    return `${Math.floor(diffMs / HOUR_MS)} giờ`
  }
  if (diffMs < WEEK_MS) {
    return `${Math.floor(diffMs / DAY_MS)} ngày`
  }
  return `${Math.floor(diffMs / WEEK_MS)} tuần`
}

function isSameLocalCalendarDay(timestampMs, nowMs) {
  const a = new Date(timestampMs)
  const b = new Date(nowMs)
  return (
    a.getFullYear() === b.getFullYear() &&
    a.getMonth() === b.getMonth() &&
    a.getDate() === b.getDate()
  )
}

export function groupNotificationsByTime(items = [], nowMs = Date.now()) {
  const fresh = []
  const today = []
  const earlier = []

  for (const item of items) {
    const createdMs = Date.parse(item?.createdAt || '')
    const validTime = Number.isFinite(createdMs)
    const ageMs = validTime ? Math.max(0, nowMs - createdMs) : 0

    if (!item?.isRead && ageMs <= THREE_HOURS_MS) {
      fresh.push(item)
    } else if (validTime && (ageMs < DAY_MS || isSameLocalCalendarDay(createdMs, nowMs))) {
      today.push(item)
    } else {
      earlier.push(item)
    }
  }

  const sections = []
  if (fresh.length > 0) {
    sections.push({ id: 'new', label: 'Mới', items: fresh })
  }
  if (today.length > 0) {
    sections.push({ id: 'today', label: 'Hôm nay', items: today })
  }
  if (earlier.length > 0) {
    sections.push({ id: 'earlier', label: 'Trước đó', items: earlier })
  }
  return sections
}

export function extractActorInitials(item) {
  const type = item?.type
  if (type === NOTIFICATION_TYPES.AI_GRADING_READY) {
    return 'AI'
  }
  const teacherName = item?.metadata?.teacherName || ''
  const parts = teacherName.trim().split(/\s+/).filter(Boolean)
  if (parts.length >= 2) {
    return `${parts[0][0]}${parts[parts.length - 1][0]}`.toUpperCase()
  }
  if (parts.length === 1 && parts[0].length >= 2) {
    return parts[0].slice(0, 2).toUpperCase()
  }
  if (type === NOTIFICATION_TYPES.DEADLINE_REMINDER) {
    return '24H'
  }
  if (type === NOTIFICATION_TYPES.STUDENT_JOINED_CLASS) {
    return 'HS'
  }
  if (type === NOTIFICATION_TYPES.CLASS_JOINED) {
    const code = item?.metadata?.classroomCode || ''
    if (code.length >= 2) {
      return code.slice(0, 2).toUpperCase()
    }
    return 'LH'
  }
  return 'WF'
}

export function buildNotificationSubtitle(item) {
  const meta = item?.metadata || {}
  const parts = []
  if (meta.classroomCode) {
    parts.push(meta.classroomCode)
  }
  if (meta.assignmentName) {
    parts.push(meta.assignmentName)
  }
  if (item?.type === NOTIFICATION_TYPES.DEADLINE_REMINDER && meta.dueAt) {
    try {
      const dueFormatted = new Intl.DateTimeFormat('vi-VN', {
        day: '2-digit',
        month: '2-digit',
        hour: '2-digit',
        minute: '2-digit',
      }).format(new Date(meta.dueAt))
      parts.push(`Hạn nộp: ${dueFormatted}`)
    } catch {
      // Ignore malformed timestamp in metadata.
    }
  }
  return parts.join(' · ')
}
