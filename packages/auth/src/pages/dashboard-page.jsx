import { useState } from 'react'
import { Navigate } from 'react-router'
import { Button } from '@wisefi/ui/components/button'
import { Brand } from '../components/auth-layout.jsx'
import { useAuth } from '../session/auth-provider.jsx'

export function DashboardPage({ portal, children }) {
  const { isSignedIn, signOut } = useAuth()
  const [pending, setPending] = useState(false)
  const [failed, setFailed] = useState(false)

  if (!isSignedIn) return <Navigate replace to="/login" />

  async function handleLogout() {
    if (pending) return
    setPending(true)
    setFailed(false)
    try {
      await signOut()
    } catch {
      setFailed(true)
    } finally {
      setPending(false)
    }
  }

  return (
    <main className="auth-dashboard" data-portal={portal.role}>
      <header className="auth-dashboard-header">
        <Brand compact />
        <Button className="auth-dashboard-logout" variant="outline" onClick={handleLogout} disabled={pending}>
          {pending ? 'Đang đăng xuất…' : 'Đăng xuất'}
        </Button>
      </header>
      <section className="auth-dashboard-content" aria-labelledby="dashboard-title">
        <span className="auth-portal-label">{portal.label}</span>
        <h1 id="dashboard-title">{portal.dashboardTitle}</h1>
        {children}
        <p>Bạn đã đăng nhập vào WiseFi.</p>
        {failed && <p className="auth-message auth-message--error" role="alert">Chưa thể đăng xuất. Vui lòng thử lại.</p>}
      </section>
    </main>
  )
}
