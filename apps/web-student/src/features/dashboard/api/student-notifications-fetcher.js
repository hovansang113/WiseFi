import { apiFetch } from '@wisefi/auth/api-fetch'

const USE_MOCK_ADAPTER = import.meta.env.VITE_USE_CLASS_MOCK === 'true'
const MOCK_NOTIFICATIONS_KEY = 'wisefi.student.mock.notifications'

function buildDefaultMockNotifications() {
  const now = Date.now()
  return [
    {
      id: 7001,
      recipientId: 7,
      role: 'student',
      type: 'ASSIGNMENT_CREATED',
      title: 'Bài tập mới được giao',
      message: 'You have a new assignment from Đinh Thị Mừng',
      metadata: {
        teacherName: 'Đinh Thị Mừng',
        assignmentName: 'Unit 4: For a Better Community — Kiểm tra 30 phút',
        assignmentId: 501,
        classroomId: 101,
        classroomCode: 'ENG-10A',
      },
      targetUrl: '/assignments/501/pre-exam',
      isRead: false,
      createdAt: new Date(now - 45 * 60 * 1000).toISOString(),
    },
    {
      id: 7002,
      recipientId: 7,
      role: 'student',
      type: 'RESULTS_READY',
      title: 'Kết quả bài làm đã sẵn sàng',
      message: 'Results for Bài luyện viết: My Dream Volunteer Project are ready',
      metadata: {
        teacherName: 'Đinh Thị Mừng',
        assignmentName: 'Bài luyện viết: My Dream Volunteer Project',
        assignmentId: 502,
        submissionId: 9001,
        classroomId: 101,
        classroomCode: 'ENG-10A',
      },
      targetUrl: '/assignments/502/results',
      isRead: false,
      createdAt: new Date(now - 5 * 60 * 60 * 1000).toISOString(),
    },
    {
      id: 7003,
      recipientId: 7,
      role: 'student',
      type: 'DEADLINE_REMINDER',
      title: 'Sắp đến hạn nộp bài',
      message:
        'Deadline reminder: Reading Passage 1: Urban Green Spaces is due within 24 hours',
      metadata: {
        teacherName: 'Lê Thanh Nam',
        assignmentName: 'Reading Passage 1: Urban Green Spaces',
        assignmentId: 503,
        classroomId: 102,
        classroomCode: 'IELTS-F1',
        dueAt: new Date(now + 12 * 60 * 60 * 1000).toISOString(),
      },
      targetUrl: '/assignments/503/editor',
      isRead: true,
      createdAt: new Date(now - 28 * 60 * 60 * 1000).toISOString(),
    },
  ]
}

function readMockStore() {
  if (typeof window === 'undefined') return buildDefaultMockNotifications()
  try {
    const raw = window.sessionStorage.getItem(MOCK_NOTIFICATIONS_KEY)
    if (!raw) {
      const initial = buildDefaultMockNotifications()
      window.sessionStorage.setItem(MOCK_NOTIFICATIONS_KEY, JSON.stringify(initial))
      return initial
    }
    const parsed = JSON.parse(raw)
    return Array.isArray(parsed) ? parsed : buildDefaultMockNotifications()
  } catch {
    return buildDefaultMockNotifications()
  }
}

function writeMockStore(items) {
  if (typeof window === 'undefined') return
  try {
    window.sessionStorage.setItem(MOCK_NOTIFICATIONS_KEY, JSON.stringify(items))
  } catch {
    // Ignore storage quota errors in mock mode.
  }
}

function jsonResponse(body, status = 200) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { 'Content-Type': 'application/json' },
  })
}

export async function studentNotificationFetcher(path, options = {}) {
  if (!USE_MOCK_ADAPTER) {
    return apiFetch(path, options)
  }

  const method = String(options.method || 'GET').toUpperCase()
  const url = new URL(path, 'http://localhost')
  const items = readMockStore()

  if (method === 'GET' && url.pathname === '/api/notifications') {
    const filter = url.searchParams.get('filter') || 'all'
    const limit = Math.max(1, Number(url.searchParams.get('limit')) || 20)
    const filtered = filter === 'unread' ? items.filter((item) => !item.isRead) : items
    const unreadCount = items.filter((item) => !item.isRead).length
    return jsonResponse({
      unreadCount,
      hasMore: filtered.length > limit,
      items: filtered.slice(0, limit),
    })
  }

  if (method === 'PATCH' && url.pathname === '/api/notifications/read-all') {
    let updatedCount = 0
    const next = items.map((item) => {
      if (!item.isRead) {
        updatedCount += 1
        return { ...item, isRead: true }
      }
      return item
    })
    writeMockStore(next)
    return jsonResponse({ updatedCount, unreadCount: 0 })
  }

  const singleReadMatch = url.pathname.match(/^\/api\/notifications\/(\d+)\/read$/)
  if (method === 'PATCH' && singleReadMatch) {
    const id = Number(singleReadMatch[1])
    let target = null
    const next = items.map((item) => {
      if (item.id === id) {
        target = { ...item, isRead: true }
        return target
      }
      return item
    })
    if (!target) {
      return jsonResponse({ detail: 'Not found' }, 404)
    }
    writeMockStore(next)
    const unreadCount = next.filter((item) => !item.isRead).length
    return jsonResponse({ notification: target, unreadCount })
  }

  return jsonResponse({ detail: 'Unsupported mock endpoint' }, 404)
}
