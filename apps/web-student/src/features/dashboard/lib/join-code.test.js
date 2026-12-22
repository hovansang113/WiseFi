import assert from 'node:assert/strict'
import test from 'node:test'
import {
  JOIN_ERROR_CODES,
  getJoinClassErrorMessage,
  normalizeJoinCode,
  resolveJoinErrorCode,
  validateJoinCode,
} from './join-code.js'

test('normalizeJoinCode trims whitespace and uppercases characters', () => {
  assert.equal(normalizeJoinCode('  eng-10a  '), 'ENG-10A')
  assert.equal(normalizeJoinCode('k7m4p9q2'), 'K7M4P9Q2')
  assert.equal(normalizeJoinCode(null), '')
})

test('validateJoinCode rejects blank and malformed inputs and accepts valid class codes', () => {
  const empty = validateJoinCode('   ')
  assert.equal(empty.valid, false)
  assert.equal(empty.errorCode, JOIN_ERROR_CODES.EMPTY_CODE)

  const tooShort = validateJoinCode('AB1')
  assert.equal(tooShort.valid, false)
  assert.equal(tooShort.errorCode, JOIN_ERROR_CODES.INVALID_FORMAT)

  const specialChars = validateJoinCode('ENG@10A')
  assert.equal(specialChars.valid, false)
  assert.equal(specialChars.errorCode, JOIN_ERROR_CODES.INVALID_FORMAT)

  const valid = validateJoinCode('  ielts-f1 ')
  assert.equal(valid.valid, true)
  assert.equal(valid.normalized, 'IELTS-F1')
})

test('resolveJoinErrorCode and getJoinClassErrorMessage map all US-07 edge cases to Vietnamese messages', () => {
  assert.equal(resolveJoinErrorCode({ status: 404 }), JOIN_ERROR_CODES.CODE_NOT_FOUND)
  assert.match(getJoinClassErrorMessage({ status: 404 }), /không tồn tại/i)

  assert.equal(resolveJoinErrorCode({ status: 409 }), JOIN_ERROR_CODES.ALREADY_JOINED)
  assert.match(getJoinClassErrorMessage({ status: 409 }), /đã tham gia/i)

  assert.equal(resolveJoinErrorCode({ status: 410 }), JOIN_ERROR_CODES.CLASS_LOCKED)
  assert.match(getJoinClassErrorMessage({ status: 410 }), /khóa hoặc hết hạn/i)

  assert.equal(resolveJoinErrorCode({ status: 0 }), JOIN_ERROR_CODES.NETWORK_ERROR)
  assert.match(getJoinClassErrorMessage({ status: 0 }), /kết nối máy chủ/i)
})
