import assert from 'node:assert/strict'
import test from 'node:test'
import { countWords, evaluateWordCount } from './word-count.js'

test('countWords handles empty, whitespace, multiline, and pasted text accurately', () => {
  assert.equal(countWords(''), 0)
  assert.equal(countWords('   \n\t  '), 0)
  assert.equal(countWords(null), 0)
  assert.equal(countWords('Hello'), 1)
  assert.equal(countWords('  On   weekends,\nI   play\tfootball.  '), 5)
})

test('evaluateWordCount returns below_min, within_range, above_max, and neutral states', () => {
  assert.deepEqual(evaluateWordCount(0, 20, 60), { status: 'below_min', isValid: false })
  assert.deepEqual(evaluateWordCount(19, 20, 60), { status: 'below_min', isValid: false })
  assert.deepEqual(evaluateWordCount(20, 20, 60), { status: 'within_range', isValid: true })
  assert.deepEqual(evaluateWordCount(44, 20, 60), { status: 'within_range', isValid: true })
  assert.deepEqual(evaluateWordCount(60, 20, 60), { status: 'within_range', isValid: true })
  assert.deepEqual(evaluateWordCount(61, 20, 60), { status: 'above_max', isValid: false })
  assert.deepEqual(evaluateWordCount(15, null, null), { status: 'neutral', isValid: true })
})
