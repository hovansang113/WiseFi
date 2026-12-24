import { createContext, useContext, useEffect, useState } from 'react'
import { authApi } from '../api/auth-api.js'
import { readSession, restoreSession, storeSession } from './session.js'

const AuthContext = createContext(null)

export function AuthProvider({ role, children }) {
  const storageKey = `wisefi.auth.${role}`
  const [{ session, checkingSession }, setAuth] = useState(() => {
    const restored = restoreSession(storageKey, role)
    return { session: restored, checkingSession: Boolean(restored) }
  })

  useEffect(() => {
    if (!checkingSession || !session) return
    let current = true
    authApi.verifySession(role, session.token).then(
      () => {
        if (current) setAuth({ session, checkingSession: false })
      },
      () => {
        if (current) {
          storeSession(storageKey, null)
          setAuth({ session: null, checkingSession: false })
        }
      },
    )
    return () => { current = false }
  }, [checkingSession, role, session, storageKey])

  useEffect(() => {
    if (!session || checkingSession) return
    const timeout = window.setTimeout(() => {
      storeSession(storageKey, null)
      setAuth({ session: null, checkingSession: false })
    }, Math.max(0, session.expiresAt - Date.now()))
    return () => window.clearTimeout(timeout)
  }, [checkingSession, session, storageKey])

  async function signIn(credentials) {
    const { accessToken } = await authApi.login({ ...credentials, portal: role })
    const next = readSession(accessToken)

    if (!next || next.role !== role) {
      if (accessToken) await authApi.logout(accessToken).catch(() => { })
      const error = new Error('The account does not match this portal')
      error.code = next ? 'PORTAL_ROLE_MISMATCH' : 'INVALID_SESSION'
      throw error
    }

    storeSession(storageKey, next)
    setAuth({ session: next, checkingSession: false })
  }

  async function signOut() {
    if (!session) return
    try {
      await authApi.logout(session.token)
    } catch (error) {
      if (error.status !== 401) throw error
    }
    storeSession(storageKey, null)
    setAuth({ session: null, checkingSession: false })
  }

  function clearSession() {
    storeSession(storageKey, null)
    setAuth({ session: null, checkingSession: false })
  }

  return (
    <AuthContext value={{ isSignedIn: Boolean(session), checkingSession, signIn, signOut, clearSession }}>
      {checkingSession ? <p className="auth-session-loading" role="status">Đang kiểm tra phiên…</p> : children}
    </AuthContext>
  )
}

export function useAuth() {
  const auth = useContext(AuthContext)
  if (!auth) throw new Error('useAuth requires AuthProvider')
  return auth
}
