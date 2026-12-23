import { useEffect, useState } from 'react'
import { WiseFiBadge, WiseFiButton } from '../../dashboard/components/wisefi-primitives.jsx'
import { profileApi } from '../api/profile-api.js'

const MIN_PASSWORD_LENGTH = 15
const MAX_PASSWORD_LENGTH = 128

const FIELD_ERROR_MESSAGES = {
  CURRENT_PASSWORD_INCORRECT: 'Mật khẩu hiện tại không đúng.',
  PASSWORD_CONFIRMATION_MISMATCH: 'Xác nhận mật khẩu không khớp với mật khẩu mới.',
  NEW_PASSWORD_SAME_AS_CURRENT: 'Mật khẩu mới phải khác mật khẩu hiện tại.',
}

function mapServerFieldErrors(error) {
  const next = {}
  const fieldErrors = error?.fieldErrors ?? {}
  for (const [field, code] of Object.entries(fieldErrors)) {
    next[field] = FIELD_ERROR_MESSAGES[code] || 'Giá trị không hợp lệ.'
  }
  for (const field of error?.invalidFields ?? []) {
    if (next[field]) continue
    if (field === 'fullName') next.fullName = 'Họ và tên không được để trống (tối đa 200 ký tự).'
    else if (field === 'currentPassword') next.currentPassword = 'Vui lòng nhập mật khẩu hiện tại.'
    else if (field === 'newPassword') {
      next.newPassword = `Mật khẩu mới phải từ ${MIN_PASSWORD_LENGTH} đến ${MAX_PASSWORD_LENGTH} ký tự.`
    } else if (field === 'confirmPassword') {
      next.confirmPassword = 'Vui lòng xác nhận mật khẩu mới.'
    }
  }
  return next
}

function validatePasswordFields({ currentPassword, newPassword, confirmPassword }) {
  const errors = {}
  if (!currentPassword) {
    errors.currentPassword = 'Vui lòng nhập mật khẩu hiện tại.'
  }
  if (!newPassword) {
    errors.newPassword = 'Vui lòng nhập mật khẩu mới.'
  } else if (newPassword.length < MIN_PASSWORD_LENGTH || newPassword.length > MAX_PASSWORD_LENGTH) {
    errors.newPassword = `Mật khẩu mới phải từ ${MIN_PASSWORD_LENGTH} đến ${MAX_PASSWORD_LENGTH} ký tự.`
  } else if (currentPassword && newPassword === currentPassword) {
    errors.newPassword = FIELD_ERROR_MESSAGES.NEW_PASSWORD_SAME_AS_CURRENT
  }
  if (!confirmPassword) {
    errors.confirmPassword = 'Vui lòng xác nhận mật khẩu mới.'
  } else if (newPassword !== confirmPassword) {
    errors.confirmPassword = FIELD_ERROR_MESSAGES.PASSWORD_CONFIRMATION_MISMATCH
  }
  return errors
}

function roleLabel(role) {
  return role === 'teacher' ? 'Giáo viên' : 'Học sinh'
}

export function ProfilePage({
  onBack,
  onProfileUpdated,
  onPasswordChanged,
  onUnauthorized,
}) {
  const [profile, setProfile] = useState(null)
  const [loading, setLoading] = useState(true)
  const [loadError, setLoadError] = useState(false)

  const [fullName, setFullName] = useState('')
  const [profileSaving, setProfileSaving] = useState(false)
  const [profileError, setProfileError] = useState('')
  const [profileSaved, setProfileSaved] = useState(false)

  const [passwordSectionOpen, setPasswordSectionOpen] = useState(false)
  const [currentPassword, setCurrentPassword] = useState('')
  const [newPassword, setNewPassword] = useState('')
  const [confirmPassword, setConfirmPassword] = useState('')
  const [showCurrentPassword, setShowCurrentPassword] = useState(false)
  const [showNewPassword, setShowNewPassword] = useState(false)
  const [showConfirmPassword, setShowConfirmPassword] = useState(false)
  const [passwordSaving, setPasswordSaving] = useState(false)
  const [passwordErrors, setPasswordErrors] = useState({})
  const [passwordGeneralError, setPasswordGeneralError] = useState('')
  const [passwordSaved, setPasswordSaved] = useState(false)

  useEffect(() => {
    let active = true
    setLoading(true)
    setLoadError(false)
    profileApi
      .getProfile()
      .then((data) => {
        if (!active) return
        setProfile(data)
        setFullName(data.fullName || '')
        setLoading(false)
      })
      .catch(async (error) => {
        if (!active) return
        if (error?.status === 401) {
          await onUnauthorized?.()
          return
        }
        setLoadError(true)
        setLoading(false)
      })
    return () => {
      active = false
    }
  }, [onUnauthorized])

  async function handleSaveProfile(event) {
    event.preventDefault()
    if (profileSaving) return
    const trimmed = fullName.trim()
    if (!trimmed) {
      setProfileError('Họ và tên không được để trống.')
      return
    }
    if (trimmed.length > 200) {
      setProfileError('Họ và tên tối đa 200 ký tự.')
      return
    }

    setProfileError('')
    setProfileSaved(false)
    setProfileSaving(true)
    try {
      const updated = await profileApi.updateProfile(trimmed)
      setProfile(updated)
      setFullName(updated.fullName)
      setProfileSaved(true)
      onProfileUpdated?.(updated)
    } catch (error) {
      if (error?.status === 401) {
        await onUnauthorized?.()
        return
      }
      const mapped = mapServerFieldErrors(error)
      setProfileError(mapped.fullName || 'Chưa thể cập nhật hồ sơ. Vui lòng thử lại.')
    } finally {
      setProfileSaving(false)
    }
  }

  async function handleChangePassword(event) {
    event.preventDefault()
    if (passwordSaving) return

    const clientErrors = validatePasswordFields({ currentPassword, newPassword, confirmPassword })
    if (Object.keys(clientErrors).length > 0) {
      setPasswordErrors(clientErrors)
      setPasswordGeneralError('')
      return
    }

    setPasswordErrors({})
    setPasswordGeneralError('')
    setPasswordSaved(false)
    setPasswordSaving(true)
    try {
      await profileApi.changePassword({ currentPassword, newPassword, confirmPassword })
      setCurrentPassword('')
      setNewPassword('')
      setConfirmPassword('')
      setPasswordSaved(true)
      onPasswordChanged?.()
    } catch (error) {
      if (error?.status === 401) {
        await onUnauthorized?.()
        return
      }
      const mapped = mapServerFieldErrors(error)
      if (Object.keys(mapped).length > 0) {
        setPasswordErrors(mapped)
      } else {
        setPasswordGeneralError('Chưa thể đổi mật khẩu. Vui lòng thử lại.')
      }
    } finally {
      setPasswordSaving(false)
    }
  }

  function resetPasswordForm() {
    setPasswordSectionOpen(false)
    setCurrentPassword('')
    setNewPassword('')
    setConfirmPassword('')
    setPasswordErrors({})
    setPasswordGeneralError('')
  }

  if (loading) {
    return (
      <div className="mx-auto w-full max-w-[640px]" aria-busy="true" aria-label="Đang tải hồ sơ">
        <div className="h-[420px] animate-pulse rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)]" />
      </div>
    )
  }

  if (loadError || !profile) {
    return (
      <section className="mx-auto flex w-full max-w-[640px] flex-col items-center justify-center gap-3 rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-6 py-16 text-center">
        <h2 className="text-[18px] font-semibold text-[var(--color-text-primary)]">
          Không thể tải thông tin hồ sơ
        </h2>
        <p className="text-[14px] text-[var(--color-text-secondary)]">
          Vui lòng kiểm tra kết nối máy chủ rồi thử lại.
        </p>
        <WiseFiButton variant="soft" onClick={onBack}>
          ← Quay lại
        </WiseFiButton>
      </section>
    )
  }

  const nameUnchanged = fullName.trim() === (profile.fullName || '').trim()

  return (
    <div className="mx-auto flex w-full max-w-[640px] flex-col gap-4">
      <section className="flex flex-col gap-5 rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] p-6">
        <div className="flex items-start justify-between gap-4">
          <div className="flex flex-col gap-1">
            <p className="text-[11px] font-bold uppercase tracking-[0.4px] text-[var(--color-text-teacher)]">
              TÀI KHOẢN &amp; BẢO MẬT
            </p>
            <h1 className="text-[20px] font-bold leading-7 text-[var(--color-text-primary)]">
              Hồ sơ giáo viên &amp; Đổi mật khẩu
            </h1>
            <p className="text-[13px] text-[var(--color-text-secondary)]">
              Cập nhật thông tin tài khoản và mật khẩu đăng nhập.
            </p>
          </div>
          <WiseFiButton variant="outline" onClick={onBack}>
            Đóng
          </WiseFiButton>
        </div>

        <form onSubmit={handleSaveProfile} className="flex flex-col gap-4" noValidate>
          <div className="flex flex-col gap-1.5">
            <label htmlFor="profile-full-name" className="text-[12px] font-semibold text-[var(--color-text-secondary)]">
              Họ và tên giáo viên
            </label>
            <input
              id="profile-full-name"
              name="fullName"
              type="text"
              value={fullName}
              maxLength={200}
              aria-invalid={Boolean(profileError)}
              onChange={(event) => {
                setFullName(event.target.value)
                setProfileError('')
                setProfileSaved(false)
              }}
              className="w-full rounded-[10px] border border-[var(--color-border-default)] bg-[var(--color-bg-subtle)] px-3 py-[10px] text-[13px] text-[var(--color-text-primary)] outline-none transition-colors focus:border-[var(--color-action-teacher)] focus:bg-[var(--color-bg-surface)] aria-[invalid=true]:border-[var(--color-text-danger)]"
            />
            {profileError && (
              <p className="text-[12px] font-medium text-[var(--color-text-danger)]" role="alert">
                {profileError}
              </p>
            )}
          </div>

          <div className="flex flex-col gap-1.5">
            <label htmlFor="profile-email" className="text-[12px] font-semibold text-[var(--color-text-secondary)]">
              Email
            </label>
            <input
              id="profile-email"
              type="email"
              value={profile.email}
              readOnly
              aria-readonly="true"
              className="w-full cursor-not-allowed rounded-[10px] border border-[var(--color-border-default)] bg-[var(--color-bg-subtle)] px-3 py-[10px] text-[13px] text-[var(--color-text-muted)] outline-none"
            />
          </div>

          <div className="flex flex-col gap-1.5">
            <span className="text-[12px] font-semibold text-[var(--color-text-secondary)]">
              Vai trò hiện tại
            </span>
            <div className="flex items-center justify-between rounded-[10px] border border-[var(--color-border-default)] bg-[var(--color-bg-subtle)] px-3 py-[8px]">
              <span className="text-[13px] font-medium text-[var(--color-text-primary)]">
                {roleLabel(profile.role)}
              </span>
              <WiseFiBadge tone="blue">{roleLabel(profile.role)}</WiseFiBadge>
            </div>
          </div>

          {profileSaved && (
            <p
              className="rounded-[10px] bg-[var(--color-bg-student-soft)] px-3 py-2 text-[13px] font-medium text-[var(--color-text-student)]"
              role="status"
            >
              Đã cập nhật thông tin hồ sơ thành công.
            </p>
          )}

          <div className="flex flex-wrap items-center justify-between gap-2.5 pt-1">
            {!passwordSectionOpen ? (
              <WiseFiButton variant="soft" onClick={() => setPasswordSectionOpen(true)}>
                Đổi mật khẩu
              </WiseFiButton>
            ) : (
              <span />
            )}

            <div className="flex items-center gap-2.5">
              <WiseFiButton
                variant="outline"
                disabled={profileSaving || nameUnchanged}
                onClick={() => {
                  setFullName(profile.fullName || '')
                  setProfileError('')
                  setProfileSaved(false)
                }}
              >
                Hủy
              </WiseFiButton>
              <WiseFiButton type="submit" variant="primary" disabled={profileSaving || nameUnchanged}>
                {profileSaving ? 'Đang lưu…' : 'Lưu thay đổi'}
              </WiseFiButton>
            </div>
          </div>
        </form>

        {passwordSectionOpen && (
          <form
            onSubmit={handleChangePassword}
            className="flex flex-col gap-4 border-t border-[var(--color-border-default)] pt-5"
            noValidate
          >
            <div className="flex flex-col gap-1">
              <h2 className="text-[15px] font-semibold text-[var(--color-text-primary)]">
                Đổi mật khẩu đăng nhập
              </h2>
              <p className="text-[12px] text-[var(--color-text-secondary)]">
                Mật khẩu mới cần tối thiểu {MIN_PASSWORD_LENGTH} ký tự. Sau khi đổi mật khẩu, bạn sẽ cần đăng nhập lại.
              </p>
            </div>

            <div className="flex flex-col gap-1.5">
              <label htmlFor="current-password" className="text-[12px] font-semibold text-[var(--color-text-secondary)]">
                Mật khẩu hiện tại
              </label>
              <div className="relative">
                <input
                  id="current-password"
                  name="currentPassword"
                  type={showCurrentPassword ? 'text' : 'password'}
                  autoComplete="current-password"
                  value={currentPassword}
                  maxLength={MAX_PASSWORD_LENGTH}
                  aria-invalid={Boolean(passwordErrors.currentPassword)}
                  onChange={(event) => {
                    setCurrentPassword(event.target.value)
                    setPasswordErrors((prev) => ({ ...prev, currentPassword: '' }))
                  }}
                  placeholder="Nhập mật khẩu hiện tại"
                  className="w-full rounded-[10px] border border-[var(--color-border-default)] bg-[var(--color-bg-subtle)] py-[10px] pl-3 pr-14 text-[13px] text-[var(--color-text-primary)] outline-none transition-colors focus:border-[var(--color-action-teacher)] focus:bg-[var(--color-bg-surface)] aria-[invalid=true]:border-[var(--color-text-danger)]"
                />
                <button
                  type="button"
                  onClick={() => setShowCurrentPassword((v) => !v)}
                  className="absolute right-3 top-1/2 -translate-y-1/2 cursor-pointer text-[12px] font-medium text-[var(--color-text-secondary)] hover:text-[var(--color-text-primary)]"
                >
                  {showCurrentPassword ? 'Ẩn' : 'Hiện'}
                </button>
              </div>
              {passwordErrors.currentPassword && (
                <p className="text-[12px] font-medium text-[var(--color-text-danger)]" role="alert">
                  {passwordErrors.currentPassword}
                </p>
              )}
            </div>

            <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
              <div className="flex flex-col gap-1.5">
                <label htmlFor="new-password" className="text-[12px] font-semibold text-[var(--color-text-secondary)]">
                  Mật khẩu mới
                </label>
                <div className="relative">
                  <input
                    id="new-password"
                    name="newPassword"
                    type={showNewPassword ? 'text' : 'password'}
                    autoComplete="new-password"
                    value={newPassword}
                    maxLength={MAX_PASSWORD_LENGTH}
                    aria-invalid={Boolean(passwordErrors.newPassword)}
                    onChange={(event) => {
                      setNewPassword(event.target.value)
                      setPasswordErrors((prev) => ({ ...prev, newPassword: '' }))
                    }}
                    placeholder={`Tối thiểu ${MIN_PASSWORD_LENGTH} ký tự`}
                    className="w-full rounded-[10px] border border-[var(--color-border-default)] bg-[var(--color-bg-subtle)] py-[10px] pl-3 pr-14 text-[13px] text-[var(--color-text-primary)] outline-none transition-colors focus:border-[var(--color-action-teacher)] focus:bg-[var(--color-bg-surface)] aria-[invalid=true]:border-[var(--color-text-danger)]"
                  />
                  <button
                    type="button"
                    onClick={() => setShowNewPassword((v) => !v)}
                    className="absolute right-3 top-1/2 -translate-y-1/2 cursor-pointer text-[12px] font-medium text-[var(--color-text-secondary)] hover:text-[var(--color-text-primary)]"
                  >
                    {showNewPassword ? 'Ẩn' : 'Hiện'}
                  </button>
                </div>
                {passwordErrors.newPassword && (
                  <p className="text-[12px] font-medium text-[var(--color-text-danger)]" role="alert">
                    {passwordErrors.newPassword}
                  </p>
                )}
              </div>

              <div className="flex flex-col gap-1.5">
                <label htmlFor="confirm-password" className="text-[12px] font-semibold text-[var(--color-text-secondary)]">
                  Xác nhận mật khẩu mới
                </label>
                <div className="relative">
                  <input
                    id="confirm-password"
                    name="confirmPassword"
                    type={showConfirmPassword ? 'text' : 'password'}
                    autoComplete="new-password"
                    value={confirmPassword}
                    maxLength={MAX_PASSWORD_LENGTH}
                    aria-invalid={Boolean(passwordErrors.confirmPassword)}
                    onChange={(event) => {
                      setConfirmPassword(event.target.value)
                      setPasswordErrors((prev) => ({ ...prev, confirmPassword: '' }))
                    }}
                    placeholder="Nhập lại mật khẩu mới"
                    className="w-full rounded-[10px] border border-[var(--color-border-default)] bg-[var(--color-bg-subtle)] py-[10px] pl-3 pr-14 text-[13px] text-[var(--color-text-primary)] outline-none transition-colors focus:border-[var(--color-action-teacher)] focus:bg-[var(--color-bg-surface)] aria-[invalid=true]:border-[var(--color-text-danger)]"
                  />
                  <button
                    type="button"
                    onClick={() => setShowConfirmPassword((v) => !v)}
                    className="absolute right-3 top-1/2 -translate-y-1/2 cursor-pointer text-[12px] font-medium text-[var(--color-text-secondary)] hover:text-[var(--color-text-primary)]"
                  >
                    {showConfirmPassword ? 'Ẩn' : 'Hiện'}
                  </button>
                </div>
                {passwordErrors.confirmPassword && (
                  <p className="text-[12px] font-medium text-[var(--color-text-danger)]" role="alert">
                    {passwordErrors.confirmPassword}
                  </p>
                )}
              </div>
            </div>

            {passwordSaved && (
              <p
                className="rounded-[10px] bg-[var(--color-bg-student-soft)] px-3 py-2 text-[13px] font-medium text-[var(--color-text-student)]"
                role="status"
              >
                Đã cập nhật mật khẩu thành công.
              </p>
            )}

            {passwordGeneralError && (
              <p
                className="rounded-[10px] bg-[var(--color-bg-danger-soft)] px-3 py-2 text-[13px] font-medium text-[var(--color-text-danger)]"
                role="alert"
              >
                {passwordGeneralError}
              </p>
            )}

            <div className="flex items-center justify-end gap-2.5 pt-1">
              <WiseFiButton variant="outline" disabled={passwordSaving} onClick={resetPasswordForm}>
                Hủy
              </WiseFiButton>
              <WiseFiButton type="submit" variant="primary" disabled={passwordSaving}>
                {passwordSaving ? 'Đang cập nhật…' : 'Lưu mật khẩu mới'}
              </WiseFiButton>
            </div>
          </form>
        )}
      </section>
    </div>
  )
}
