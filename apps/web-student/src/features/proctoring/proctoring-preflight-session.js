const sessions = new Map()
const faceConsents = new Set()
const consentListeners = new Set()

function keyFor(assignmentId) {
  return String(assignmentId ?? '')
}

export function retainPreflightSession(assignmentId, stream, faceConsented) {
  const key = keyFor(assignmentId)
  const previous = sessions.get(key)
  if (previous?.timer) clearTimeout(previous.timer)
  previous?.stream?.getTracks?.().forEach((track) => track.stop())
  const session = { stream, timer: null }
  session.timer = setTimeout(() => clearPreflightSession(assignmentId), 120_000)
  sessions.set(key, session)
  setPreflightFaceConsent(assignmentId, faceConsented)
}

export function claimPreflightCamera(assignmentId) {
  const key = keyFor(assignmentId)
  const session = sessions.get(key)
  const stream = session?.stream
  if (!stream?.getVideoTracks?.().some((track) => track.readyState !== 'ended')) return null
  if (session.timer) clearTimeout(session.timer)
  sessions.delete(key)
  return stream
}

export function setPreflightFaceConsent(assignmentId, consented) {
  const key = keyFor(assignmentId)
  if (consented) faceConsents.add(key)
  else faceConsents.delete(key)
  for (const listener of consentListeners) listener(assignmentId, consented)
}

export function subscribePreflightFaceConsent(listener) {
  consentListeners.add(listener)
  return () => consentListeners.delete(listener)
}

export function hasPreflightFaceConsent(assignmentId) {
  return faceConsents.has(keyFor(assignmentId))
}

export function clearPreflightSession(assignmentId, { stopStream = true } = {}) {
  const key = keyFor(assignmentId)
  const session = sessions.get(key)
  if (session?.timer) clearTimeout(session.timer)
  if (stopStream) session?.stream?.getTracks?.().forEach((track) => track.stop())
  sessions.delete(key)
  faceConsents.delete(key)
}
