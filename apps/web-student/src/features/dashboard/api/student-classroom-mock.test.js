import assert from 'node:assert/strict'
import test from 'node:test'
import { studentClassroomMockAdapter } from './student-classroom-mock.js'
import { JOIN_ERROR_CODES } from '../lib/join-code.js'

function installMemorySessionStorage() {
  const store = new Map()
  globalThis.window = {
    sessionStorage: {
      getItem: (key) => (store.has(key) ? store.get(key) : null),
      setItem: (key, value) => store.set(key, String(value)),
      removeItem: (key) => store.delete(key),
    },
  }
}

test('mock adapter supports consecutive joins, duplicate rejection, locked class, network error, and unknown code', async () => {
  installMemorySessionStorage()

  const initialDashboard = await studentClassroomMockAdapter.getDashboard()
  assert.equal(initialDashboard.classes.length, 0)

  const first = await studentClassroomMockAdapter.joinClassByCode('  eng-10a ')
  assert.equal(first.code, 'ENG-10A')

  const second = await studentClassroomMockAdapter.joinClassByCode('ielts-f1')
  assert.equal(second.code, 'IELTS-F1')

  const afterJoinDashboard = await studentClassroomMockAdapter.getDashboard()
  assert.equal(afterJoinDashboard.classes.length, 2)
  assert.equal(afterJoinDashboard.recentAssignments.length, 4)

  await assert.rejects(
    () => studentClassroomMockAdapter.joinClassByCode('ENG-10A'),
    (err) => err.status === 409 && err.errorCode === JOIN_ERROR_CODES.ALREADY_JOINED,
  )

  await assert.rejects(
    () => studentClassroomMockAdapter.joinClassByCode('LOCKED-01'),
    (err) => err.status === 410 && err.errorCode === JOIN_ERROR_CODES.CLASS_LOCKED,
  )

  await assert.rejects(
    () => studentClassroomMockAdapter.joinClassByCode('NET-ERROR'),
    (err) => err.status === 0 && err.errorCode === JOIN_ERROR_CODES.NETWORK_ERROR,
  )

  await assert.rejects(
    () => studentClassroomMockAdapter.joinClassByCode('UNKNOWN9'),
    (err) => err.status === 404 && err.errorCode === JOIN_ERROR_CODES.CODE_NOT_FOUND,
  )
})
