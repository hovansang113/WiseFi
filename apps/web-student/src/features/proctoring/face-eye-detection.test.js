import assert from 'node:assert/strict'
import test from 'node:test'
import { detectEyeOpenness } from './face-eye-detection.js'

function makeLandmarks({ leftOpen = true, rightOpen = true } = {}) {
  const landmarks = Array.from({ length: 478 }, () => ({ x: 0, y: 0 }))
  const setEye = (outer, inner, upper, lower, open) => {
    landmarks[outer] = { x: 0, y: 0 }
    landmarks[inner] = { x: 1, y: 0 }
    const gap = open ? 0.2 : 0.01
    landmarks[upper[0]] = { x: 0.3, y: -gap / 2 }
    landmarks[lower[0]] = { x: 0.3, y: gap / 2 }
    landmarks[upper[1]] = { x: 0.7, y: -gap / 2 }
    landmarks[lower[1]] = { x: 0.7, y: gap / 2 }
  }
  setEye(33, 133, [159, 158], [145, 153], leftOpen)
  setEye(263, 362, [386, 385], [374, 380], rightOpen)
  return landmarks
}

test('detects both eyes open from Face Landmarker eye contours', () => {
  assert.deepEqual(detectEyeOpenness(makeLandmarks()), {
    leftEyeRatio: 0.2,
    rightEyeRatio: 0.2,
    bothEyesOpen: true,
  })
})

test('reports eyes closed when either eye remains below the open threshold', () => {
  const result = detectEyeOpenness(makeLandmarks({ leftOpen: false }))
  assert.equal(result.bothEyesOpen, false)
  assert.ok(result.leftEyeRatio < 0.16)
})

test('returns unknown when eye contour landmarks are unavailable', () => {
  const landmarks = makeLandmarks()
  landmarks[145] = undefined
  assert.equal(detectEyeOpenness(landmarks), null)
})
