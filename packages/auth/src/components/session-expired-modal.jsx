export function SessionExpiredModal({ open, onRelogin }) {
  if (!open) return null

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-[#0f172a]/45 p-4 backdrop-blur-[2px]"
      role="dialog"
      aria-modal="true"
      aria-labelledby="session-expired-title"
    >
      <div className="flex w-full max-w-[440px] flex-col gap-4 rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] p-6 shadow-[0px_20px_50px_0px_rgba(15,23,42,0.18)]">
        <div className="flex flex-col gap-2">
          <span className="inline-flex w-fit items-center rounded-full bg-[var(--color-bg-warning-soft)] px-3 py-[5px] text-[12px] font-semibold leading-[16px] text-[var(--color-text-warning)]">
            PHIÊN ĐĂNG NHẬP HẾT HẠN
          </span>
          <h2
            id="session-expired-title"
            className="text-[20px] font-bold leading-7 text-[var(--color-text-primary)]"
          >
            Phiên đăng nhập đã hết hạn
          </h2>
          <p className="text-[14px] leading-[21px] text-[var(--color-text-secondary)]">
            Mật khẩu của bạn đã được cập nhật thành công. Vì lý do bảo mật, vui lòng đăng nhập lại bằng mật khẩu mới.
          </p>
        </div>

        <div className="flex justify-end pt-1">
          <button
            type="button"
            onClick={onRelogin}
            className="inline-flex cursor-pointer items-center justify-center rounded-[12px] bg-[var(--color-action-teacher)] px-[18px] py-[10px] text-[14px] font-semibold leading-[20px] text-[var(--color-text-on-accent)] transition-colors hover:bg-[var(--color-action-teacher-hover)] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[var(--color-action-teacher)] focus-visible:ring-offset-2"
            autoFocus
          >
            Đăng nhập lại →
          </button>
        </div>
      </div>
    </div>
  )
}
