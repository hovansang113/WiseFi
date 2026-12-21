import { Link, Navigate, useNavigate } from 'react-router'
import { AuthForm, AuthLayout, authApi, useAuth } from '@wisefi/auth'
import { portal } from './portal.js'

export function RegisterPage() {
  const { isSignedIn } = useAuth()
  const navigate = useNavigate()

  if (isSignedIn) return <Navigate replace to="/dashboard" />

  async function handleRegister(details) {
    const account = await authApi.register(details)
    navigate('/login', { replace: true, state: { registered: true, email: account.email } })
  }

  return (
    <AuthLayout portal={portal} title="Đăng ký học tập" description="Tạo tài khoản học sinh để bắt đầu cùng WiseFi.">
      <AuthForm mode="register" portal={portal} onSubmit={handleRegister} />
      <p className="auth-footer">
        Đã có tài khoản? <Link to="/login">Đăng nhập</Link>
      </p>
    </AuthLayout>
  )
}
