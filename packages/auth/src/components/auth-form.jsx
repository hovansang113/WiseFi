import { useState } from 'react'
import { Button } from '@wisefi/ui/components/button'
import { isApiPreview } from '../api/api-fetch.js'

const fieldLabels = { fullName: 'họ và tên', email: 'email', password: 'mật khẩu' }

function errorMessage(error, isRegistration) {
  if (error.status === 403 || error.code === 'PORTAL_ROLE_MISMATCH') {
    return 'Tài khoản này thuộc cổng WiseFi khác. Hãy đăng nhập đúng cổng.'
  }
  if (error.status === 401) return 'Email hoặc mật khẩu chưa đúng.'
  if (error.status === 409 && isRegistration) return 'Email này đã được đăng ký. Hãy đăng nhập hoặc dùng email khác.'
  if (error.status === 400) {
    const fields = (error.invalidFields ?? []).map((field) => fieldLabels[field]).filter(Boolean)
    return fields.length ? `Vui lòng kiểm tra lại ${fields.join(', ')}.` : 'Vui lòng kiểm tra lại thông tin đã nhập.'
  }
  return 'Chưa thể kết nối với WiseFi. Vui lòng thử lại.'
}

export function AuthForm({ mode = 'login', portal, initialEmail = '', onSubmit }) {
  const isRegistration = mode === 'register'
  const [showPassword, setShowPassword] = useState(false)
  const [pending, setPending] = useState(false)
  const [error, setError] = useState(null)

  async function handleSubmit(event) {
    event.preventDefault()
    if (pending || isApiPreview) return
    const form = new FormData(event.currentTarget)
    const credentials = {
      email: form.get('email').trim(),
      password: form.get('password'),
    }
    if (isRegistration) credentials.fullName = form.get('fullName').trim()

    setError(null)
    setPending(true)
    try {
      await onSubmit(credentials)
    } catch (failure) {
      setError(failure)
    } finally {
      setPending(false)
    }
  }

  const invalidFields = error?.invalidFields ?? []

  return (
    <form className="auth-form" onSubmit={handleSubmit} aria-busy={pending}>
      {isApiPreview && (
        <p className="auth-message" role="status">Bản xem giao diện. Tài khoản sẽ dùng được sau khi kết nối máy chủ WiseFi.</p>
      )}
      {isRegistration && (
        <div className="auth-field">
          <label htmlFor="auth-full-name">Họ và tên</label>
          <input id="auth-full-name" name="fullName" placeholder="Nguyễn Văn An" autoComplete="name"
            required readOnly={isApiPreview} maxLength={200} aria-invalid={invalidFields.includes('fullName')} />
        </div>
      )}

      <div className="auth-field">
        <label htmlFor="auth-email">{portal.emailLabel}</label>
        <input id="auth-email" name="email" type="email" placeholder={portal.emailExample}
          defaultValue={initialEmail} autoComplete="username" required readOnly={isApiPreview} maxLength={254}
          aria-invalid={invalidFields.includes('email')} />
      </div>

      <div className="auth-field">
        <label htmlFor="auth-password">Mật khẩu</label>
        <div className="auth-password">
          <input id="auth-password" name="password" type={showPassword ? 'text' : 'password'}
            placeholder={isRegistration ? 'Tối thiểu 15 ký tự' : 'Nhập mật khẩu'}
            autoComplete={isRegistration ? 'new-password' : 'current-password'}
            required readOnly={isApiPreview} minLength={isRegistration ? 15 : undefined} maxLength={128}
            aria-invalid={invalidFields.includes('password')} />
          <button className="auth-password-toggle" type="button"
            aria-label={showPassword ? 'Ẩn mật khẩu' : 'Hiện mật khẩu'}
            aria-controls="auth-password" onClick={() => setShowPassword((visible) => !visible)}>
            <span className={showPassword ? 'auth-eye auth-eye--visible' : 'auth-eye'} aria-hidden="true" />
          </button>
        </div>
      </div>

      {!isRegistration && (
        <details className="auth-recovery">
          <summary>Quên mật khẩu?</summary>
          <p>{portal.recoveryHint}</p>
        </details>
      )}

      {error && <p className="auth-message auth-message--error" role="alert">{errorMessage(error, isRegistration)}</p>}

      <Button className="auth-submit" type="submit" disabled={pending || isApiPreview}>
        {pending ? 'Đang xử lý…' : isRegistration ? 'Tạo tài khoản' : 'Đăng nhập'}
        {!pending && <span aria-hidden="true">→</span>}
      </Button>
    </form>
  )
}
