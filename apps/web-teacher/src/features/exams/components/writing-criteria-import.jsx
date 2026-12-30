import { useState } from 'react'
import { WiseFiButton } from '../../dashboard/components/wisefi-primitives.jsx'
import { writingCriteriaApi } from '../api/writing-criteria-api.js'

const MAX_LENGTH = 240
const MAX_FILE_BYTES = 5 * 1024 * 1024

export function WritingCriteriaImport({ onImported }) {
  const [file, setFile] = useState(null)
  const [rows, setRows] = useState([])
  const [operation, setOperation] = useState(null)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const hasPreview = rows.length > 0
  const invalidRows = rows.some(({ text }) => !text.trim() || text.trim().length > MAX_LENGTH)

  function changeFile(event) {
    const selected = event.target.files[0]
    setRows([])
    setNotice('')
    if (selected?.size > MAX_FILE_BYTES) {
      event.target.value = ''
      setFile(null)
      setError('Tệp vượt quá 5 MB.')
      return
    }
    setFile(selected ?? null)
    setError('')
  }

  async function submit(event) {
    event.preventDefault()
    if (!file || operation || invalidRows) return
    const form = event.currentTarget
    setOperation(hasPreview ? 'save' : 'preview')
    setError('')
    setNotice('')
    try {
      if (hasPreview) {
        const { added, skipped } = await writingCriteriaApi.importDescriptions(rows.map(({ text }) => text.trim()))
        const addedMessage = added > 0 ? `Đã thêm ${added} tiêu chí.` : 'Thư viện đã có các tiêu chí này.'
        setNotice(skipped > 0 ? `${addedMessage} Đã bỏ qua ${skipped} mục trùng.` : addedMessage)
        setRows([])
        setFile(null)
        form.reset()
        onImported()
      } else {
        const descriptions = await writingCriteriaApi.previewImport(file)
        setRows(descriptions.map((text, id) => ({ id, text })))
      }
    } catch (failure) {
      const fallback = hasPreview ? 'Không lưu được tiêu chí. Hãy thử lại.' : 'Không đọc được tệp. Hãy thử lại.'
      setError(failure.status === 413 ? 'Tệp vượt quá 5 MB.'
        : [400, 409, 415, 422].includes(failure.status) ? failure.message : fallback)
    } finally {
      setOperation(null)
    }
  }

  return (
    <form className="exam-panel exam-stack" aria-labelledby="import-writing-criteria" onSubmit={submit}>
      <h2 id="import-writing-criteria">Nhập tiêu chí từ tệp</h2>
      <p className="exam-muted" id="writing-criteria-file-help">
        PDF, DOCX, DOC hoặc TXT (UTF-8), tối đa 5 MB. Đặt mỗi tiêu chí trên một dòng để dễ kiểm tra trước khi lưu.
      </p>
      <fieldset className="exam-stack" disabled={Boolean(operation)}>
        <label className="exam-field">
          Tệp tiêu chí
          <input type="file" accept=".pdf,.docx,.doc,.txt" aria-describedby="writing-criteria-file-help"
            className="file:mr-3 file:rounded-md file:border-0 file:bg-[var(--color-bg-teacher-soft)] file:px-3 file:py-1.5"
            onChange={changeFile} />
        </label>
        {hasPreview && (
          <div className="exam-stack">
            <h3>Kiểm tra {rows.length} tiêu chí trước khi lưu</h3>
            <ol className="exam-stack">
              {rows.map((row, index) => {
                const length = row.text.trim().length
                const invalid = length === 0 || length > MAX_LENGTH
                return (
                  <li key={row.id} className="flex items-start gap-3">
                    <label className="exam-field min-w-0 flex-1">
                      Tiêu chí {index + 1}
                      <textarea rows={2} value={row.text} aria-invalid={invalid}
                        aria-describedby={invalid ? `criterion-import-error-${row.id}` : undefined}
                        onChange={(event) => setRows((current) => current.map((item) =>
                          item.id === row.id ? { ...item, text: event.target.value } : item))} />
                      {invalid && <span id={`criterion-import-error-${row.id}`} className="text-red-700">
                        {length === 0 ? 'Nhập nội dung hoặc bỏ mục này.' : `Rút gọn tiêu chí còn tối đa ${MAX_LENGTH} ký tự.`}
                      </span>}
                    </label>
                    <WiseFiButton variant="outline" className="mt-6" aria-label={`Bỏ tiêu chí ${index + 1}`}
                      onClick={() => setRows((current) => current.filter((item) => item.id !== row.id))}>Bỏ</WiseFiButton>
                  </li>
                )
              })}
            </ol>
          </div>
        )}
        <div className="exam-actions exam-actions--end">
          <WiseFiButton type="submit" disabled={!file || invalidRows}>
            {operation === 'preview' ? 'Đang đọc tệp…' : operation === 'save' ? 'Đang lưu…'
              : hasPreview ? 'Lưu vào thư viện' : 'Xem trước'}
          </WiseFiButton>
        </div>
      </fieldset>
      {notice && <p className="exam-notice exam-notice--success" role="status">{notice}</p>}
      {error && <p className="exam-notice exam-notice--error" role="alert">{error}</p>}
    </form>
  )
}
