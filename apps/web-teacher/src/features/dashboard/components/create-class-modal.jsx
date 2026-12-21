import { useEffect, useRef, useState } from 'react'
import { WiseFiBadge, WiseFiButton } from './wisefi-primitives.jsx'

const INITIAL_FORM = {
  name: '',
  subjectLevel: '',
  academicYear: '',
  term: '',
  submissionRule: 'flexible',
  defaultRubric: 'general',
}

const FIELD_CLASS =
  'h-[42px] w-full rounded-[10px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-3.5 text-[14px] text-[var(--color-text-primary)] outline-none transition-colors placeholder:text-[var(--color-text-muted)] focus:border-[var(--color-action-teacher)] focus:ring-2 focus:ring-[#dbeafe]'

function FormField({ id, label, required = false, children }) {
  return (
    <div className="flex min-w-0 flex-col gap-1.5">
      <label htmlFor={id} className="text-[13px] font-medium text-[var(--color-text-primary)]">
        {label} {required && <span className="text-[var(--color-text-danger)]">*</span>}
      </label>
      {children}
    </div>
  )
}

function ModalHeader({ title, description, stepLabel, onClose }) {
  return (
    <div className="flex items-start justify-between gap-4 border-b border-[var(--color-border-default)] pb-5">
      <div className="flex min-w-0 flex-col gap-1.5">
        <WiseFiBadge tone="blue" className="w-fit">{stepLabel}</WiseFiBadge>
        <h2 id="create-class-title" className="text-[20px] font-bold leading-7 text-[var(--color-text-primary)]">
          {title}
        </h2>
        <p className="text-[13px] leading-5 text-[var(--color-text-secondary)]">{description}</p>
      </div>
      <button
        type="button"
        onClick={onClose}
        className="cursor-pointer rounded-[8px] px-2 py-1 text-[16px] text-[var(--color-text-muted)] hover:bg-[#f1f5f9] hover:text-[var(--color-text-primary)] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[var(--color-action-teacher)]"
        aria-label="Đóng"
      >
        ✕
      </button>
    </div>
  )
}

export function CreateClassModal({ open, onClose, onCreate }) {
  const [step, setStep] = useState('details')
  const [form, setForm] = useState(INITIAL_FORM)
  const [created, setCreated] = useState(null)
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const [copied, setCopied] = useState(false)
  const nameInputRef = useRef(null)
  const onCloseRef = useRef(onClose)
  const busyRef = useRef(false)
  onCloseRef.current = onClose

  useEffect(() => {
    if (!open) return undefined
    setStep('details')
    setForm(INITIAL_FORM)
    setCreated(null)
    setError('')
    setCopied(false)
    const focusTimer = window.setTimeout(() => nameInputRef.current?.focus(), 0)
    const onKeyDown = (event) => {
      if (event.key === 'Escape' && !busyRef.current) onCloseRef.current()
    }
    window.addEventListener('keydown', onKeyDown)
    return () => {
      window.clearTimeout(focusTimer)
      window.removeEventListener('keydown', onKeyDown)
    }
  }, [open])

  if (!open) return null

  const update = (key, value) => {
    setForm((current) => ({ ...current, [key]: value }))
    setError('')
  }

  const handleSubmit = async (event) => {
    event.preventDefault()
    const payload = { ...form, name: form.name.trim(), subjectLevel: form.subjectLevel.trim() }
    if (!payload.name || payload.name.length > 100) {
      setError('Tên lớp cần có từ 1 đến 100 ký tự.')
      return
    }

    setBusy(true)
    busyRef.current = true
    setError('')
    try {
      const result = await onCreate(payload)
      setCreated(result)
      setStep('invite')
    } catch (failure) {
      setError(failure?.message || 'Chưa thể tạo lớp. Vui lòng thử lại.')
    } finally {
      busyRef.current = false
      setBusy(false)
    }
  }

  const copyCode = async () => {
    if (!created?.joinCode) return
    try {
      await navigator.clipboard.writeText(created.joinCode)
      setCopied(true)
      window.setTimeout(() => setCopied(false), 1800)
    } catch {
      setError('Không thể sao chép mã lớp. Hãy chọn và sao chép thủ công.')
    }
  }

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center overflow-y-auto bg-slate-900/40 p-3 sm:p-5"
      role="presentation"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget && !busy) onClose()
      }}
    >
      {step === 'details' ? (
        <section
          className="my-auto flex max-h-[calc(100vh-24px)] w-full max-w-[650px] flex-col overflow-hidden rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] p-5 shadow-[0px_20px_50px_0px_rgba(15,23,42,0.2)] sm:max-h-[calc(100vh-40px)] sm:p-6"
          role="dialog"
          aria-modal="true"
          aria-labelledby="create-class-title"
        >
          <ModalHeader
            stepLabel="THIẾT LẬP LỚP HỌC"
            title="Tạo lớp mới"
            description="Thiết lập lớp và cách học sinh tham gia. Bạn có thể cập nhật sau."
            onClose={onClose}
          />

          <form onSubmit={handleSubmit} className="min-h-0 flex-1 overflow-y-auto pt-4">
            <section className="border-b border-[var(--color-border-default)] pb-5">
              <div className="mb-3 flex items-start gap-3">
                <span className="flex size-7 shrink-0 items-center justify-center rounded-[7px] bg-[var(--color-bg-teacher-soft)] text-[11px] font-bold text-[var(--color-text-teacher)]">01</span>
                <div>
                  <h3 className="text-[14px] font-semibold text-[var(--color-text-primary)]">Thông tin lớp</h3>
                  <p className="mt-0.5 text-[12px] text-[var(--color-text-muted)]">Tên lớp, môn học và thời gian học.</p>
                </div>
              </div>
              <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 sm:pl-10">
                <div className="sm:col-span-2">
                  <FormField id="new-class-name" label="Tên lớp" required>
                    <input
                      ref={nameInputRef}
                      id="new-class-name"
                      className={FIELD_CLASS}
                      value={form.name}
                      onChange={(event) => update('name', event.target.value)}
                      placeholder="Ví dụ: Tiếng Anh 7A"
                      maxLength={100}
                      required
                    />
                  </FormField>
                </div>
                <FormField id="new-class-subject" label="Môn học / Trình độ">
                  <input
                    id="new-class-subject"
                    className={FIELD_CLASS}
                    value={form.subjectLevel}
                    onChange={(event) => update('subjectLevel', event.target.value)}
                    placeholder="Ví dụ: Tiếng Anh · Khối 7"
                    maxLength={100}
                  />
                </FormField>
                <FormField id="new-class-year" label="Năm học" required>
                  <input
                    id="new-class-year"
                    className={FIELD_CLASS}
                    value={form.academicYear}
                    onChange={(event) => update('academicYear', event.target.value)}
                    placeholder="Ví dụ: 2026–2027"
                    maxLength={20}
                    required
                  />
                </FormField>
                <FormField id="new-class-term" label="Học kỳ" required>
                  <select id="new-class-term" className={FIELD_CLASS} value={form.term} onChange={(event) => update('term', event.target.value)} required>
                    <option value="">Chọn học kỳ</option>
                    <option value="Học kỳ 1">Học kỳ 1</option>
                    <option value="Học kỳ 2">Học kỳ 2</option>
                    <option value="Cả năm">Cả năm</option>
                  </select>
                </FormField>
              </div>
            </section>

            <section className="border-b border-[var(--color-border-default)] py-5">
              <div className="mb-3 flex items-start gap-3">
                <span className="flex size-7 shrink-0 items-center justify-center rounded-[7px] bg-[var(--color-bg-teacher-soft)] text-[11px] font-bold text-[var(--color-text-teacher)]">02</span>
                <div>
                  <h3 className="text-[14px] font-semibold text-[var(--color-text-primary)]">Nộp bài và rubric</h3>
                  <p className="mt-0.5 text-[12px] text-[var(--color-text-muted)]">Chọn quy tắc mặc định cho lớp học.</p>
                </div>
              </div>
              <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 sm:pl-10">
                <FormField id="new-class-submission-rule" label="Quy tắc nộp bài">
                  <select id="new-class-submission-rule" className={FIELD_CLASS} value={form.submissionRule} onChange={(event) => update('submissionRule', event.target.value)}>
                    <option value="flexible">Cho phép học sinh nộp lại</option>
                    <option value="one_attempt">Chỉ nộp một lần</option>
                  </select>
                </FormField>
                <FormField id="new-class-rubric" label="Rubric mặc định">
                  <select id="new-class-rubric" className={FIELD_CLASS} value={form.defaultRubric} onChange={(event) => update('defaultRubric', event.target.value)}>
                    <option value="general">Rubric tổng quát (mặc định)</option>
                    <option value="knowledge">Kiến thức và hiểu bài</option>
                    <option value="skills">Kỹ năng vận dụng</option>
                  </select>
                </FormField>
              </div>
            </section>

            <section className="py-5">
              <div className="mb-3 flex items-start gap-3">
                <span className="flex size-7 shrink-0 items-center justify-center rounded-[7px] bg-[var(--color-bg-teacher-soft)] text-[11px] font-bold text-[var(--color-text-teacher)]">03</span>
                <div>
                  <h3 className="text-[14px] font-semibold text-[var(--color-text-primary)]">Mời học sinh</h3>
                  <p className="mt-0.5 text-[12px] text-[var(--color-text-muted)]">Mã lớp và QR sẽ được tạo sau khi lưu lớp.</p>
                </div>
              </div>
              <fieldset className="grid grid-cols-1 gap-2 sm:grid-cols-3 sm:pl-10">
                <legend className="sr-only">Cách mời học sinh</legend>
                <label className="flex min-h-[42px] cursor-pointer items-center gap-2 rounded-[9px] border border-[var(--color-border-teacher)] bg-[var(--color-bg-teacher-soft)] px-3 text-[12px] font-semibold text-[var(--color-text-teacher)]">
                  <input type="radio" name="invite-method" value="code" defaultChecked className="accent-[var(--color-action-teacher)]" />
                  Mã lớp + QR
                </label>
                <label className="flex min-h-[42px] cursor-not-allowed items-center gap-2 rounded-[9px] border border-[var(--color-border-default)] bg-[var(--color-bg-subtle)] px-3 text-[12px] text-[var(--color-text-muted)]" title="Sắp có">
                  <input type="radio" name="invite-method" value="link" disabled />
                  Link mời · sắp có
                </label>
                <label className="flex min-h-[42px] cursor-not-allowed items-center gap-2 rounded-[9px] border border-[var(--color-border-default)] bg-[var(--color-bg-subtle)] px-3 text-[12px] text-[var(--color-text-muted)]" title="Sắp có">
                  <input type="radio" name="invite-method" value="email" disabled />
                  CSV / Email · sắp có
                </label>
              </fieldset>
            </section>

            {error && <p className="mb-3 rounded-[8px] bg-[var(--color-bg-danger-soft)] px-3 py-2 text-[13px] font-medium text-[var(--color-text-danger)]" role="alert">{error}</p>}

            <div className="sticky bottom-0 -mx-5 flex items-center justify-end gap-2.5 border-t border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-5 pt-4 sm:-mx-6 sm:px-6">
              <WiseFiButton variant="outline" onClick={onClose} disabled={busy}>Hủy</WiseFiButton>
              <WiseFiButton type="submit" variant="primary" disabled={busy || !form.name.trim() || !form.academicYear.trim() || !form.term}>
                {busy ? 'Đang tạo…' : '+ Tạo lớp'}
              </WiseFiButton>
            </div>
          </form>
        </section>
      ) : (
        <section
          className="relative my-auto w-full max-w-[440px] rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] p-6 shadow-[0px_20px_50px_0px_rgba(15,23,42,0.2)] sm:p-7"
          role="dialog"
          aria-modal="true"
          aria-labelledby="create-class-title"
        >
          <ModalHeader
            stepLabel="ĐÃ TẠO LỚP"
            title="Mời học sinh vào lớp"
            description="Học sinh quét mã QR hoặc nhập mã lớp để tham gia."
            onClose={onClose}
          />
          <h3 className="mt-5 text-center text-[17px] font-semibold text-[var(--color-text-primary)]">{created?.name}</h3>
          <div className="mt-4 flex flex-col items-center gap-4 rounded-[12px] border border-[var(--color-border-default)] bg-[var(--color-bg-subtle)] p-4 sm:flex-row sm:justify-center">
            <div className="flex size-[164px] shrink-0 items-center justify-center rounded-[10px] border border-[var(--color-border-default)] bg-white p-2">
              {created?.qrCodeDataUri ? (
                <img className="size-full object-contain" src={created.qrCodeDataUri} alt={`QR mời học sinh vào lớp ${created.name}`} />
              ) : (
                <p className="px-2 text-center text-[12px] text-[var(--color-text-danger)]" role="alert">Chưa nhận được mã QR từ máy chủ.</p>
              )}
            </div>
            <div className="flex min-w-[155px] flex-col items-center gap-2">
              <span className="text-[11px] font-semibold tracking-[0.12em] text-[var(--color-text-muted)]">MÃ LỚP</span>
              <strong className="font-mono text-[20px] font-bold tracking-[0.12em] text-[var(--color-text-primary)]">{created?.joinCode}</strong>
              <WiseFiButton variant="outline" onClick={copyCode}>
                {copied ? '✓ Đã sao chép' : 'Sao chép mã lớp'}
              </WiseFiButton>
              {error && <p className="text-center text-[12px] text-[var(--color-text-danger)]" role="alert">{error}</p>}
            </div>
          </div>
          <WiseFiButton className="mt-5 w-full" onClick={onClose}>Xong</WiseFiButton>
        </section>
      )}
    </div>
  )
}
