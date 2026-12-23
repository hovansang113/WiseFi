import { Link, Navigate, useLocation, useNavigate } from 'react-router'
import { AuthForm } from '../components/auth-form.jsx'
import { AuthLayout } from '../components/auth-layout.jsx'
import { useAuth } from '../session/auth-provider.jsx'

export function LoginPage({ portal, registrationPath }) {
  const { isSignedIn, signIn } = useAuth()
  const { state } = useLocation()
  const navigate = useNavigate()

  if (isSignedIn) return <Navigate replace to="/dashboard" />

  async function handleLogin(credentials) {
    await signIn(credentials)
    navigate('/dashboard', { replace: true })
  }

  return (
    <AuthLayout portal={portal} title={portal.loginTitle} description={portal.loginDescription}>
      {state?.registered && (
        <p className="auth-message auth-message--success" role="status">
          Tạo tài khoản thành công. Bạn có thể đăng nhập ngay.
        </p>
      )}
      {state?.passwordChanged && (
        <p className="auth-message auth-message--success" role="status">
          Đổi mật khẩu thành công. Vui lòng đăng nhập lại bằng mật khẩu mới.
        </p>
      )}
      <AuthForm portal={portal} initialEmail={state?.email} onSubmit={handleLogin} />
      {registrationPath && (
        <p className="auth-footer">
          Chưa có tài khoản? <Link to={registrationPath}>Đăng ký học ngay</Link>
        </p>
      )}
    </AuthLayout>
  )
}
