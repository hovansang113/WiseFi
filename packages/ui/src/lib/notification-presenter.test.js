import assert from 'node:assert/strict'
import test from 'node:test'
import {
  NOTIFICATION_TYPES,
  buildNotificationSubtitle,
  extractActorInitials,
  formatRelativeTimeVi,
  formatUnreadBadgeCount,
  groupNotificationsByTime,
} from './notification-presenter.js'

test('formatUnreadBadgeCount hides zero and caps counts over 99 as 99+', () => {
  assert.equal(formatUnreadBadgeCount(0), '')
  assert.equal(formatUnreadBadgeCount(-2), '')
  assert.equal(formatUnreadBadgeCount(7), '7')
  assert.equal(formatUnreadBadgeCount(99), '99')
  assert.equal(formatUnreadBadgeCount(145), '99+')
})

test('formatRelativeTimeVi formats Vietnamese relative durations like Facebook notifications', () => {
  const now = Date.parse('2026-12-29T10:00:00Z')
  assert.equal(formatRelativeTimeVi('2026-12-29T09:59:35Z', now), 'Vừa xong')
  assert.equal(formatRelativeTimeVi('2026-12-29T09:42:00Z', now), '18 phút')
  assert.equal(formatRelativeTimeVi('2026-12-29T07:00:00Z', now), '3 giờ')
  assert.equal(formatRelativeTimeVi('2026-12-27T10:00:00Z', now), '2 ngày')
})

test('groupNotificationsByTime splits notifications into Mới, Hôm nay, and Trước đó buckets', () => {
  const now = Date.parse('2026-12-29T10:00:00Z')
  const sections = groupNotificationsByTime(
    [
      {
        id: 1,
        isRead: false,
        createdAt: '2026-12-29T09:15:00Z',
      },
      {
        id: 2,
        isRead: true,
        createdAt: '2026-12-29T04:00:00Z',
      },
      {
        id: 3,
        isRead: true,
        createdAt: '2026-12-26T08:00:00Z',
      },
    ],
    now,
  )

  assert.deepEqual(
    sections.map((section) => ({ label: section.label, ids: section.items.map((i) => i.id) })),
    [
      { label: 'Mới', ids: [1] },
      { label: 'Hôm nay', ids: [2] },
      { label: 'Trước đó', ids: [3] },
    ],
  )
})

test('extractActorInitials and buildNotificationSubtitle render clear event context', () => {
  const aiItem = {
    type: NOTIFICATION_TYPES.AI_GRADING_READY,
    metadata: { classroomCode: 'ENG-10A', assignmentName: 'Unit 4 Exam', submissionCount: 3 },
  }
  assert.equal(extractActorInitials(aiItem), 'AI')
  assert.equal(buildNotificationSubtitle(aiItem), 'ENG-10A · Unit 4 Exam')

  const teacherItem = {
    type: NOTIFICATION_TYPES.ASSIGNMENT_CREATED,
    metadata: { teacherName: 'Đinh Thị Mừng', classroomCode: 'ENG-10A', assignmentName: 'Quiz 1' },
  }
  assert.equal(extractActorInitials(teacherItem), 'ĐM')

  const studentJoinedItem = {
    type: NOTIFICATION_TYPES.STUDENT_JOINED_CLASS,
    metadata: { classroomCode: 'ENG-10A' },
  }
  assert.equal(extractActorInitials(studentJoinedItem), 'HS')

  const classJoinedItem = {
    type: NOTIFICATION_TYPES.CLASS_JOINED,
    metadata: { classroomCode: 'ENG-10A' },
  }
  assert.equal(extractActorInitials(classJoinedItem), 'EN')
})
