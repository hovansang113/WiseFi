import { useEffect, useRef } from 'react'
import { cn } from '@wisefi/ui/lib/utils'
import { useJoinClass } from '../hooks/use-join-class.js'
import { JOIN_ERROR_CODES } from '../lib/join-code.js'
import { WiseFiBadge, WiseFiButton } from './wisefi-primitives.jsx'

export function JoinClassPanel({
  onClose,
  onJoined,
  onOpenClass,
  onUnauthorized,
  onBusyChange,
  initialCode = '',
  hasEnrolledClasses = false,
  isModal = false,
}) {
  const inputRef = useRef(null)
  const onCloseRef = useRef(onClose)
  onCloseRef.current = onClose

  const {
    code,
    updateCode,
    submitting,
    error,
    joinedClasses,
    lastJoined,
    submitJoin,
  } = useJoinClass({
    initialCode,
    onJoined,
    onUnauthorized,
  })

  useEffect(() => {
    onBusyChange?.(submitting)
  }, [onBusyChange, submitting])

  useEffect(() => {
    if (!isModal && !initialCode) return undefined
    const focusTimer = window.setTimeout(() => {
      inputRef.current?.focus()
    }, 0)
    return () => window.clearTimeout(focusTimer)
  }, [isModal, initialCode])

  useEffect(() => {
    if (!isModal || !onCloseRef.current) return undefined
    const handleKeyDown = (event) => {
      if (event.key === 'Escape' && !submitting) {
        onCloseRef.current?.()
      }
    }
    window.addEventListener('keydown', handleKeyDown)
    return () => window.removeEventListener('keydown', handleKeyDown)
  }, [isModal, submitting])

  async function handleFormSubmit(event) {
    const joined = await submitJoin(event)
    if (joined && isModal) {
      window.setTimeout(() => inputRef.current?.focus(), 0)
    }
  }

  const showEmptyIntro = !hasEnrolledClasses && joinedClasses.length === 0
  const isNetworkError = error?.errorCode === JOIN_ERROR_CODES.NETWORK_ERROR

  return (
    <section
      className={cn(
        'w-full border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] p-5 sm:p-6',
        isModal
          ? 'max-w-[520px] rounded-[16px] shadow-[0px_16px_40px_0px_#0f172940]'
          : 'max-w-[620px] rounded-[16px]',
      )}
    >
      <div className="flex items-start justify-between gap-3">
        <div className="min-w-0 space-y-1.5">
          <WiseFiBadge tone="blue" className="w-fit">
            {showEmptyIntro ? 'LỚP HỌC · BẮT ĐẦU' : 'THAM GIA LỚP MỚI'}
          </WiseFiBadge>
          <h2
            id={isModal ? 'join-class-modal-title' : undefined}
            className="text-[22px] font-bold leading-[30px] text-[var(--color-text-primary)] sm:text-[24px] sm:leading-[32px]"
          >
            Tham gia lớp
          </h2>
          <p className="text-[14px] leading-[21px] text-[var(--color-text-secondary)]">
            {showEmptyIntro
              ? 'Bạn chưa tham gia lớp học nào. Nhập mã lớp do giáo viên cung cấp để xem bài tập và kết quả học tập.'
              : 'Nhập mã lớp do giáo viên cung cấp. Bạn có thể tham gia nhiều lớp liên tiếp ngay tại đây.'}
          </p>
        </div>

        {onClose && (
          <button
            type="button"
            onClick={onClose}
            disabled={submitting}
            className="inline-flex size-8 shrink-0 cursor-pointer items-center justify-center rounded-[8px] text-[15px] text-[var(--color-text-muted)] transition-colors hover:bg-[#f1f5f9] hover:text-[var(--color-text-primary)] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[var(--color-action-teacher)] disabled:pointer-events-none disabled:opacity-50"
            aria-label="Đóng hộp thoại tham gia lớp"
          >
            ✕
          </button>
        )}
      </div>

      {lastJoined && (
        <div
          role="status"
          className="mt-4 space-y-2.5 rounded-[12px] border border-[#a7f3d0] bg-[var(--color-bg-student-soft)] px-3.5 py-3 text-[13px] text-[var(--color-text-student)]"
        >
          <div className="flex flex-wrap items-center justify-between gap-2">
            <p className="font-semibold">
              ✓ Đã tham gia lớp {lastJoined.name} ({lastJoined.code})
            </p>
            {onOpenClass && (
              <button
                type="button"
                onClick={() => {
                  onClose?.()
                  onOpenClass(lastJoined.id)
                }}
                className="cursor-pointer text-[13px] font-semibold underline underline-offset-2 hover:opacity-80"
              >
                Vào lớp ngay →
              </button>
            )}
          </div>

          {joinedClasses.length > 1 && (
            <div className="flex flex-wrap items-center gap-1.5 pt-0.5">
              <span className="text-[12px] font-medium">Đã thêm ({joinedClasses.length}):</span>
              {joinedClasses.map((cls) => (
                <span
                  key={cls.id}
                  className="inline-flex items-center rounded-full bg-white/80 px-2.5 py-0.5 text-[11px] font-semibold text-[var(--color-text-student)]"
                >
                  {cls.code}
                </span>
              ))}
            </div>
          )}

          <p className="text-[12px] opacity-90">
            Danh sách lớp đã được cập nhật. Bạn có thể nhập tiếp mã lớp khác hoặc đóng cửa sổ này.
          </p>
        </div>
      )}

      <form onSubmit={handleFormSubmit} className="mt-4 space-y-4" noValidate>
        <div className="space-y-2">
          <label
            htmlFor={isModal ? 'modal-class-join-code' : 'class-join-code'}
            className="block text-[14px] font-semibold text-[var(--color-text-primary)]"
          >
            Mã lớp <span className="text-[var(--color-text-danger)]">*</span>
          </label>
          <input
            ref={inputRef}
            id={isModal ? 'modal-class-join-code' : 'class-join-code'}
            type="text"
            value={code}
            disabled={submitting}
            maxLength={24}
            onChange={(event) => updateCode(event.target.value.toUpperCase())}
            placeholder="Ví dụ: ENG-10A hoặc K7M4P9Q2"
            autoComplete="off"
            spellCheck={false}
            aria-invalid={Boolean(error)}
            aria-describedby={error ? 'join-class-error' : 'join-class-hint'}
            className={cn(
              'w-full rounded-[12px] border bg-[var(--color-bg-surface)] px-3.5 py-2.5 font-mono text-[14px] font-semibold tracking-[0.04em] text-[var(--color-text-primary)] transition-colors placeholder:font-sans placeholder:font-normal placeholder:tracking-normal placeholder:text-[#94a3b8] focus:outline-none focus:ring-2 disabled:cursor-not-allowed disabled:bg-[var(--color-bg-subtle)] disabled:opacity-70',
              error
                ? 'border-[var(--color-text-danger)] focus:border-[var(--color-text-danger)] focus:ring-[var(--color-text-danger)]/20'
                : 'border-[var(--color-border-teacher)] focus:border-[var(--color-action-teacher)] focus:ring-[var(--color-action-teacher)]/20',
            )}
          />
          <p
            id="join-class-hint"
            className="text-[13px] font-medium leading-[18px] text-[var(--color-text-secondary)]"
          >
            Hướng dẫn: Lấy mã lớp từ giáo viên phụ trách (ví dụ: ENG-10A), hệ thống tự động viết hoa và bỏ khoảng trắng thừa.
          </p>
        </div>

        {error && (
          <div
            id="join-class-error"
            role="alert"
            className="flex flex-col gap-2 rounded-[10px] border border-[#fecaca] bg-[var(--color-bg-danger-soft)] px-3.5 py-2.5 text-[13px] font-medium text-[var(--color-text-danger)] sm:flex-row sm:items-center sm:justify-between"
          >
            <span>{error.message}</span>
            {isNetworkError && (
              <button
                type="submit"
                disabled={submitting}
                className="shrink-0 cursor-pointer self-start rounded-[8px] border border-[#fca5a5] bg-white px-2.5 py-1 text-[12px] font-semibold text-[var(--color-text-danger)] hover:bg-[#fef2f2] disabled:opacity-50 sm:self-auto"
              >
                Thử lại
              </button>
            )}
          </div>
        )}

        <div className="flex flex-wrap items-center justify-end gap-2 pt-1">
          {onClose && (
            <WiseFiButton variant="outline" onClick={onClose} disabled={submitting}>
              {joinedClasses.length > 0 ? 'Hoàn tất' : 'Hủy'}
            </WiseFiButton>
          )}
          <WiseFiButton type="submit" variant="primary" disabled={submitting}>
            {submitting ? (
              <span className="inline-flex items-center gap-2">
                <span
                  className="size-3.5 animate-spin rounded-full border-2 border-white/40 border-t-white"
                  aria-hidden="true"
                />
                Đang tham gia…
              </span>
            ) : joinedClasses.length > 0 ? (
              '+ Tham gia lớp tiếp theo'
            ) : (
              'Tham gia lớp'
            )}
          </WiseFiButton>
        </div>
      </form>
    </section>
  )
}
