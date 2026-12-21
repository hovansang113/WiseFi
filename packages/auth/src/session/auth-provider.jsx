import { createContext, useContext, useEffect, useState } from 'react'
import { authApi } from '../api/auth-api.js'
import { readSession, restoreSession, storeSession } from './session.js'

const AuthContext = createContext(null)

export function AuthProvider({ role, children }) {
  const storageKey = `wisefi.auth.${role}`
  const [session, setSession] = useState(() => restoreSession(storageKey, role))

  useEffect(() => {
    if (!session) return
    const timeout = window.setTimeout(() => {
      storeSession(storageKey, null)
      setSession(null)
    }, Math.max(0, session.expiresAt - Date.now()))
    return () => window.clearTimeout(timeout)
  }, [session, storageKey])

  async function signIn(credentials) {
    const { accessToken } = await authApi.login(credentials)
    const next = readSession(accessToken)

    if (!next || next.role !== role) {
      if (accessToken) await authApi.logout(accessToken).catch(() => {})
      const error = new Error('The account does not match this portal')
      error.code = next ? 'PORTAL_ROLE_MISMATCH' : 'INVALID_SESSION'
      throw error
    }

    storeSession(storageKey, next)
    setSession(next)
  }

  async function signOut() {
    if (!session) return
    try {
      await authApi.logout(session.token)
    } catch (error) {
      if (error.status !== 401) throw error
    }
    storeSession(storageKey, null)
    setSession(null)
  }

  return (
    <AuthContext value={{ isSignedIn: Boolean(session), signIn, signOut }}>
      {children}
    </AuthContext>
  )
}

export function useAuth() {
  const auth = useContext(AuthContext)
  if (!auth) throw new Error('useAuth requires AuthProvider')
  return auth
}
