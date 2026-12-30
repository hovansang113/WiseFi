import assert from 'node:assert/strict'
import test from 'node:test'
import { groupWeakTopicsByCategory } from './weak-topics-grouping.js'

test('groups weak topics into consolidated skill sections and omits empty sections', () => {
  const sections = groupWeakTopicsByCategory([
    { topic: 'time management', explanation: 'Cần luyện thêm phần đọc hiểu về time management.' },
    { topic: 'subject-verb agreement', explanation: 'Chú ý hòa hợp chủ vị.' },
    { topic: 'word form', explanation: 'Cần phân biệt danh từ và tính từ.' },
    { topic: 'wish + past perfect', explanation: 'Ôn lại cấu trúc wish.' },
    { topic: 'essay', explanation: 'Bài viết ngắn chưa đủ số từ.' },
  ])

  assert.deepEqual(
    sections.map((s) => s.category),
    ['Reading', 'Grammar', 'Vocabulary', 'Writing'],
  )
  assert.deepEqual(
    sections.find((s) => s.category === 'Grammar').items.map((i) => i.topic),
    ['subject-verb agreement', 'wish + past perfect'],
  )
  assert.deepEqual(
    sections.find((s) => s.category === 'Vocabulary').items.map((i) => i.topic),
    ['word form'],
  )
})
