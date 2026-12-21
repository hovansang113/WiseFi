export function readSession(token) {
  try {
    // These claims inform the UI. The API validates JWTs and enforces access.
    const [, payload] = token.split('.')
    const { role, exp } = JSON.parse(atob(payload.replaceAll('-', '+').replaceAll('_', '/')))
    const expiresAt = exp * 1000
    if (Number.isFinite(expiresAt) && expiresAt > Date.now()) {
      return { token, role, expiresAt }
    }
  } catch {
    // Missing, malformed, or stale storage can be treated as signed out.
  }
  return null
}

export function restoreSession(storageKey, expectedRole) {
  try {
    const restored = readSession(sessionStorage.getItem(storageKey))
    if (restored?.role === expectedRole) return restored
    sessionStorage.removeItem(storageKey)
  } catch {
    // The portal can run with an in-memory session when browser storage is blocked.
  }
  return null
}

export function storeSession(storageKey, session) {
  try {
    if (session) sessionStorage.setItem(storageKey, session.token)
    else sessionStorage.removeItem(storageKey)
  } catch {
    // In-memory state remains available.
  }
}
