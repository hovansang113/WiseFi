import { useEffect, useRef, useState } from 'react'
import { cn } from '@wisefi/ui/lib/utils'
import { WiseFiButton } from '../../dashboard/components/wisefi-primitives.jsx'
import { progressApi } from '../api/progress-api.js'

const EXPORT_FORMATS = [
  { id: 'xlsx', label: 'Excel (.xlsx)' },
  { id: 'csv', label: 'CSV (UTF-8)' },
  { id: 'pdf', label: 'Báo cáo PDF (A4)' },
]

export function ExportScoresModal({ open, classId, classCode, assignmentId, onClose }) {
  const [format, setFormat] = useState('xlsx')
  const [summary, setSummary] = useState(null)
  const [loadingSummary, setLoadingSummary] = useState(false)
  const [downloading, setDownloading] = useState(false)
  const [error, setError] = useState('')
  const onCloseRef = useRef(onClose)
  const downloadingRef = useRef(false)
  onCloseRef.current = onClose

  useEffect(() => {
    if (!open || !classId) return undefined
    setFormat('xlsx')
    setError('')
    setLoadingSummary(true)

    const controller = new AbortController()
    progressApi
      .getExportSummary(classId, assignmentId, controller.signal)
      .then((res) => {
        if (!controller.signal.aborted) {
          setSummary(res)
          setLoadingSummary(false)
        }
      })
      .catch((err) => {
        if (!controller.signal.aborted && err?.name !== 'AbortError') {
          setSummary(null)
          setLoadingSummary(false)
        }
      })

    const onKeyDown = (event) => {
      if (event.key === 'Escape' && !downloadingRef.current) {
        onCloseRef.current?.()
      }
    }
    window.addEventListener('keydown', onKeyDown)
    return () => {
      controller.abort()
      window.removeEventListener('keydown', onKeyDown)
    }
  }, [open, classId, assignmentId])

  if (!open) return null

  const displayClassCode = summary?.classCode || classCode || ''
  const scopeText = loadingSummary
    ? 'Đang kiểm tra phạm vi bài đã duyệt & công bố...'
    : summary
      ? `${summary.approvedReleasedCount}/${summary.totalSubmittedCount} bài đã duyệt & công bố · Ẩn hoàn toàn điểm AI nháp chưa duyệt`
      : 'Chỉ xuất các bài đã duyệt & công bố · Ẩn hoàn toàn điểm AI nháp chưa duyệt'

  const handleDownload = async () => {
    if (downloading || !classId) return
    setDownloading(true)
    downloadingRef.current = true
    setError('')
    try {
      await progressApi.exportScores(classId, {
        assignmentId: summary?.assignmentId ?? assignmentId ?? null,
        format,
        classCode: displayClassCode,
      })
      onClose?.()
    } catch (err) {
      setError(err?.message || 'Không thể xuất bảng điểm. Vui lòng thử lại.')
    } finally {
      setDownloading(false)
      downloadingRef.current = false
    }
  }

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/45 p-4"
      role="dialog"
      aria-modal="true"
      aria-labelledby="export-scores-title"
      onClick={(event) => {
        if (event.target === event.currentTarget && !downloading) onClose?.()
      }}
    >
      <div className="w-full max-w-[600px] rounded-[20px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] p-6 shadow-xl">
        <div className="flex items-start justify-between gap-4">
          <div className="min-w-0">
            <p className="text-[12px] font-bold tracking-[0.04em] text-[var(--color-text-teacher)]">
              BÁO CÁO &amp; XUẤT ĐIỂM
            </p>
            <h2
              id="export-scores-title"
              className="mt-1 text-[22px] font-bold leading-7 text-[var(--color-text-primary)]"
            >
              Xuất bảng điểm lớp {displayClassCode}
            </h2>
            <p className="mt-1 text-[14px] leading-5 text-[var(--color-text-secondary)]">
              Chỉ xuất tổng điểm đã được giáo viên duyệt 100%.
            </p>
          </div>
          <WiseFiButton
            variant="outline"
            disabled={downloading}
            onClick={onClose}
            className="shrink-0 px-4 py-2 text-[14px]"
          >
            Đóng
          </WiseFiButton>
        </div>

        <div className="mt-5 flex flex-wrap gap-2.5" role="radiogroup" aria-label="Định dạng tệp xuất">
          {EXPORT_FORMATS.map((item) => {
            const active = format === item.id
            return (
              <button
                key={item.id}
                type="button"
                role="radio"
                aria-checked={active}
                disabled={downloading}
                onClick={() => setFormat(item.id)}
                className={cn(
                  'cursor-pointer rounded-[14px] border px-4 py-2.5 text-[14px] font-semibold transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[var(--color-action-teacher)]',
                  active
                    ? 'border-[var(--color-border-teacher)] bg-[var(--color-bg-teacher-soft)] text-[var(--color-text-teacher)]'
                    : 'border-[var(--color-border-default)] bg-[var(--color-bg-surface)] text-[var(--color-text-primary)] hover:bg-[#f8fafc]',
                )}
              >
                {item.label}
              </button>
            )
          })}
        </div>

        <div className="mt-5">
          <p className="text-[13px] font-semibold text-[var(--color-text-secondary)]">
            Phạm vi xuất dữ liệu
          </p>
          <div className="mt-2 rounded-[14px] border border-[var(--color-border-default)] bg-[#f8fafc] px-4 py-3 text-[14px] font-medium text-[var(--color-text-primary)]">
            {summary?.assignmentTitle && (
              <p className="mb-0.5 text-[13px] font-semibold text-[var(--color-text-teacher)]">
                Bài: {summary.assignmentTitle}
              </p>
            )}
            <p>{scopeText}</p>
          </div>
        </div>

        {error && (
          <p className="mt-3 text-[13px] font-medium text-[var(--color-text-danger)]" role="alert">
            {error}
          </p>
        )}

        <div className="mt-6 flex items-center justify-end gap-2.5">
          <WiseFiButton variant="outline" disabled={downloading} onClick={onClose}>
            Hủy
          </WiseFiButton>
          <WiseFiButton variant="primary" disabled={downloading} onClick={handleDownload}>
            {downloading ? 'Đang xuất tệp...' : 'Tải xuống ngay'}
          </WiseFiButton>
        </div>
      </div>
    </div>
  )
}
