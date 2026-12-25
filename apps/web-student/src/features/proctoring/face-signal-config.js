const MIN_THRESHOLD_MS = 1_000
const MAX_THRESHOLD_MS = 30_000

function readThreshold(value, fallback) {
  const parsed = Number(value)
  if (!Number.isFinite(parsed) || parsed <= 0) return fallback
  return Math.min(MAX_THRESHOLD_MS, Math.max(MIN_THRESHOLD_MS, parsed))
}

export const FACE_SIGNAL_CONFIG = Object.freeze({
  enabled:
    import.meta.env.DEV && import.meta.env.VITE_ENABLE_PROCTORING_FACE_SIGNALS === 'true',
  frameIntervalMs: 500,
  absenceThresholdMs: readThreshold(import.meta.env.VITE_PROCTOR_FACE_ABSENCE_MS, 5_000),
  multipleFacesThresholdMs: readThreshold(import.meta.env.VITE_PROCTOR_MULTIPLE_FACES_MS, 5_000),
  wasmBaseUrl: 'https://cdn.jsdelivr.net/npm/@mediapipe/tasks-vision@1.5.0/wasm',
  modelAssetPath:
    'https://storage.googleapis.com/mediapipe-models/face_landmarker/face_landmarker/float16/1/face_landmarker.task',
})
