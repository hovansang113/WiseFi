const EYE_LANDMARKS = Object.freeze({
  left: { outer: 33, inner: 133, upper: [159, 158], lower: [145, 153] },
  right: { outer: 263, inner: 362, upper: [386, 385], lower: [374, 380] },
})

export const DEFAULT_EYE_OPEN_RATIO = 0.16

function distance(first, second) {
  return Math.hypot(first.x - second.x, first.y - second.y)
}

function isPoint(point) {
  return point && Number.isFinite(point.x) && Number.isFinite(point.y)
}

function measureEyeOpenRatio(landmarks, eye) {
  const outer = landmarks[eye.outer]
  const inner = landmarks[eye.inner]
  const upper = eye.upper.map((index) => landmarks[index])
  const lower = eye.lower.map((index) => landmarks[index])
  if (![outer, inner, ...upper, ...lower].every(isPoint)) return null

  const width = distance(outer, inner)
  if (width < 0.01) return null
  return (distance(upper[0], lower[0]) + distance(upper[1], lower[1])) / (2 * width)
}

export function detectEyeOpenness(landmarks, threshold = DEFAULT_EYE_OPEN_RATIO) {
  if (!Array.isArray(landmarks) || landmarks.length < 478) return null
  const leftEyeRatio = measureEyeOpenRatio(landmarks, EYE_LANDMARKS.left)
  const rightEyeRatio = measureEyeOpenRatio(landmarks, EYE_LANDMARKS.right)
  if (leftEyeRatio == null || rightEyeRatio == null) return null
  return {
    leftEyeRatio,
    rightEyeRatio,
    bothEyesOpen: leftEyeRatio >= threshold && rightEyeRatio >= threshold,
  }
}
