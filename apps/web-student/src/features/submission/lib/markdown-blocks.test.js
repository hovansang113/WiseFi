import assert from 'node:assert/strict'
import test from 'node:test'
import { parseInlineTokens, parseMarkdownBlocks } from './markdown-blocks.js'

test('parses bold, italic, and inline code without leaving raw markers', () => {
  const tokens = parseInlineTokens('Sau `in`, dùng **learning** thay vì *learn*.')
  assert.deepEqual(tokens, [
    { type: 'text', value: 'Sau ' },
    { type: 'code', value: 'in' },
    { type: 'text', value: ', dùng ' },
    { type: 'bold', value: 'learning' },
    { type: 'text', value: ' thay vì ' },
    { type: 'italic', value: 'learn' },
    { type: 'text', value: '.' },
  ])
})

test('parses headings, numbered lists, bullet lists, and paragraphs', () => {
  const input = [
    '## Giải thích lỗi',
    '',
    '**Cách cải thiện**:',
    '1. **Cấu trúc**: Ngắn gọn.',
    '2. **Lý do**: Thêm ví dụ.',
    '',
    '- She is interested in learning English.',
    '- He enjoys studying abroad.',
  ].join('\n')

  const blocks = parseMarkdownBlocks(input)
  assert.equal(blocks.length, 4)
  assert.deepEqual(blocks[0], { type: 'heading', level: 2, text: 'Giải thích lỗi' })
  assert.deepEqual(blocks[1], { type: 'paragraph', lines: ['**Cách cải thiện**:'] })
  assert.deepEqual(blocks[2], {
    type: 'ol',
    items: ['**Cấu trúc**: Ngắn gọn.', '**Lý do**: Thêm ví dụ.'],
  })
  assert.deepEqual(blocks[3], {
    type: 'ul',
    items: ['She is interested in learning English.', 'He enjoys studying abroad.'],
  })
})
