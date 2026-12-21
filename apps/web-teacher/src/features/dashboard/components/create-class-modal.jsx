import { useState } from 'react'
import { WiseFiBadge, WiseFiButton } from './wisefi-primitives.jsx'

function generateJoinCode(classCode) {
  const prefix = (classCode || 'WF')
    .toUpperCase()
    .replace(/[^A-Z0-9]/g, '')
    .slice(0, 4)
    .padEnd(2, 'X')
  const suffix = Math.random().toString(36).substring(2, 6).toUpperCase()
  return `${prefix}-${suffix}`
}

export function CreateClassModal({ open, onClose, onCreate }) {
  const [code, setCode] = useState('')
  const [name, setName] = useState('')
  const [error, setError] = useState('')

  if (!open) return null

  const handleSubmit = (event) => {
    event.preventDefault()
    const trimmedCode = code.trim().toUpperCase()
    const trimmedName = name.trim()
    if (!trimmedCode || !trimmedName) {
      setError('Vui lòng nhập đầy đủ mã lớp và tên lớp.')
      return
    }
    const newClass = {
      id: Date.now(),
      code: trimmedCode,
      name: trimmedName,
      joinCode: generateJoinCode(trimmedCode),
      studentCount: 0,
      pendingReviewCount: 0,
      activeExamCount: 0,
      averageScore: null,
      publishedCount: 0,
      archived: false,
      assignments: [],
    }
    onCreate(newClass)
    setCode('')
    setName('')
    setError('')
    onClose()
  }

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/35 p-4"
      role="dialog"
      aria-modal="true"
      aria-labelledby="create-class-title"
      onClick={(e) => {
        if (e.target === e.currentTarget) onClose()
      }}
    >
      <div className="w-full max-w-[520px] rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] p-6 shadow-[0px_20px_50px_0px_rgba(15,23,42,0.16)]">
        <div className="flex items-start justify-between gap-4">
          <div className="flex flex-col gap-1.5">
            <WiseFiBadge tone="blue" className="w-fit">
              LỚP HỌC MỚI
            </WiseFiBadge>
            <h2 id="create-class-title" className="text-[20px] font-bold leading-7 text-[var(--color-text-primary)]">
              Tạo lớp học mới
            </h2>
            <p className="text-[13px] text-[var(--color-text-secondary)]">
              Tạo lớp độc lập và nhận mã mời học sinh tham gia.
            </p>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="cursor-pointer rounded-[8px] px-2 py-1 text-[16px] text-[var(--color-text-muted)] hover:bg-[#f1f5f9] hover:text-[var(--color-text-primary)]"
            aria-label="Đóng"
          >
            ✕
          </button>
        </div>

        <form onSubmit={handleSubmit} className="mt-5 flex flex-col gap-4">
          <div className="flex flex-col gap-1.5">
            <label htmlFor="class-code" className="text-[13px] font-medium text-[var(--color-text-primary)]">
              Mã lớp <span className="text-[var(--color-text-danger)]">*</span>
            </label>
            <input
              id="class-code"
              type="text"
              value={code}
              onChange={(e) => {
                setCode(e.target.value)
                setError('')
              }}
              placeholder="Ví dụ: ENG-10A, IELTS-F1, TOEIC-B1"
              className="h-[40px] rounded-[10px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-3.5 text-[14px] text-[var(--color-text-primary)] outline-none transition-colors placeholder:text-[var(--color-text-muted)] focus:border-[var(--color-action-teacher)] focus:ring-2 focus:ring-[#dbeafe]"
              autoFocus
            />
          </div>

          <div className="flex flex-col gap-1.5">
            <label htmlFor="class-name" className="text-[13px] font-medium text-[var(--color-text-primary)]">
              Tên lớp <span className="text-[var(--color-text-danger)]">*</span>
            </label>
            <input
              id="class-name"
              type="text"
              value={name}
              onChange={(e) => {
                setName(e.target.value)
                setError('')
              }}
              placeholder="Ví dụ: Tiếng Anh 10A · HK2"
              className="h-[40px] rounded-[10px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-3.5 text-[14px] text-[var(--color-text-primary)] outline-none transition-colors placeholder:text-[var(--color-text-muted)] focus:border-[var(--color-action-teacher)] focus:ring-2 focus:ring-[#dbeafe]"
            />
          </div>

          {error && (
            <p className="rounded-[8px] bg-[var(--color-bg-danger-soft)] px-3 py-2 text-[13px] font-medium text-[var(--color-text-danger)]">
              {error}
            </p>
          )}

          <div className="mt-2 flex items-center justify-end gap-2.5">
            <WiseFiButton variant="outline" onClick={onClose}>
              Hủy
            </WiseFiButton>
            <WiseFiButton type="submit" variant="primary">
              + Tạo lớp
            </WiseFiButton>
          </div>
        </form>
      </div>
    </div>
  )
}
