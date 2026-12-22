import { useState } from 'react'
import { WiseFiButton } from './wisefi-primitives.jsx'

export function JoinClassPanel({ onClose, isModal = false }) {
  const [code, setCode] = useState('')
  const [notice, setNotice] = useState(null)

  function handleSubmit(event) {
    event.preventDefault()
    const normalized = code.trim().toUpperCase()
    if (!normalized) {
      setNotice({
        type: 'error',
        text: 'Vui lòng nhập mã lớp do giáo viên cung cấp.',
      })
      return
    }
    setNotice({
      type: 'info',
      text: `Đã ghi nhận mã lớp "${normalized}". Chức năng xác thực tham gia lớp (US-07) sẽ hoạt động khi giáo viên tạo lớp (US-04) được kích hoạt.`,
    })
  }

  return (
    <section
      className={
        isModal
          ? 'w-full max-w-[500px] rounded-[12px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] p-6 shadow-[0px_16px_40px_0px_#0f172940]'
          : 'w-full max-w-[600px] rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] p-6'
      }
    >
      <div className="flex items-start justify-between gap-3">
        <div className="space-y-1.5">
          <h2 className="text-[22px] font-bold leading-[30px] text-[var(--color-text-primary)] sm:text-[26px] sm:leading-[34px]">
            Tham gia lớp
          </h2>
          <p className="text-[14px] leading-[21px] text-[var(--color-text-secondary)]">
            Bạn chưa tham gia lớp học nào. Nhập mã lớp do giáo viên cung cấp để xem bài tập và kết quả học tập.
          </p>
        </div>
        {onClose && (
          <WiseFiButton variant="outline" onClick={onClose}>
            Đóng
          </WiseFiButton>
        )}
      </div>

      <form onSubmit={handleSubmit} className="mt-4 space-y-4">
        <div className="space-y-2">
          <label htmlFor="class-join-code" className="block text-[14px] font-semibold text-[var(--color-text-primary)]">
            Mã lớp
          </label>
          <input
            id="class-join-code"
            type="text"
            value={code}
            onChange={(event) => {
              setCode(event.target.value)
              if (notice) setNotice(null)
            }}
            placeholder="Ví dụ: ENG-10A"
            autoComplete="off"
            className="w-full rounded-[12px] border border-[var(--color-border-teacher)] bg-[var(--color-bg-surface)] px-3.5 py-2.5 text-[14px] font-semibold text-[var(--color-text-primary)] placeholder:font-normal placeholder:text-[#94a3b8] focus:border-[var(--color-action-teacher)] focus:outline-none focus:ring-2 focus:ring-[var(--color-action-teacher)]/20"
          />
          <p className="text-[13px] font-medium leading-[18px] text-[var(--color-text-secondary)]">
            Hướng dẫn: Lấy mã lớp từ giáo viên phụ trách (ví dụ: ENG-10A), nhập chính xác rồi nhấn Tham gia lớp.
          </p>
        </div>

        {notice && (
          <p
            role={notice.type === 'error' ? 'alert' : 'status'}
            className={`rounded-[10px] px-3 py-2 text-[13px] font-medium ${notice.type === 'error'
              ? 'bg-[var(--color-bg-danger-soft)] text-[var(--color-text-danger)]'
              : 'bg-[var(--color-bg-teacher-soft)] text-[var(--color-text-teacher)]'
              }`}
          >
            {notice.text}
          </p>
        )}

        <div className="flex flex-wrap items-center justify-end gap-2 pt-1">
          {onClose && (
            <WiseFiButton variant="outline" onClick={onClose}>
              Hủy
            </WiseFiButton>
          )}
          <WiseFiButton type="submit" variant="primary">
            Tham gia lớp
          </WiseFiButton>
        </div>
      </form>
    </section>
  )
}

