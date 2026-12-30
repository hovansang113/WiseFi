import { useRef, useState } from 'react'
import { Link } from 'react-router'
import { WiseFiButton } from '../../dashboard/components/wisefi-primitives.jsx'
import { writingCriteriaApi } from '../api/writing-criteria-api.js'
import { WritingCriteriaImport } from '../components/writing-criteria-import.jsx'
import { useWritingCriteria } from '../hooks/use-writing-criteria.js'
import './teacher-exam-page.css'

export function WritingCriteriaPage() {
  const library = useWritingCriteria()
  const [editing, setEditing] = useState(null)
  const [description, setDescription] = useState('')
  const [saving, setSaving] = useState(false)
  const [deletingId, setDeletingId] = useState(null)
  const [actionError, setActionError] = useState('')
  const [notice, setNotice] = useState('')
  const editor = useRef(null)
  const busy = saving || deletingId !== null

  function selectCriterion(item) {
    setEditing(item)
    setDescription(item?.description ?? '')
    setNotice('')
    setActionError('')
    editor.current?.focus()
  }

  async function saveCriterion(event) {
    event.preventDefault()
    const text = description.trim()
    if (!text || busy) return
    setSaving(true)
    setNotice('')
    setActionError('')
    try {
      await writingCriteriaApi.save(text, editing?.id)
      setDescription('')
      setEditing(null)
      setNotice(editing ? 'Đã cập nhật tiêu chí.' : 'Đã thêm tiêu chí vào thư viện.')
      library.reload()
    } catch (error) {
      setActionError(error.status === 409 ? 'Tiêu chí này đã có trong thư viện.' : 'Không lưu được tiêu chí. Hãy thử lại.')
    } finally {
      setSaving(false)
    }
  }

  async function removeCriterion(item) {
    if (busy || !window.confirm(`Xóa tiêu chí này khỏi thư viện?\n\n${item.description}`)) return
    setDeletingId(item.id)
    setNotice('')
    setActionError('')
    try {
      await writingCriteriaApi.remove(item.id).catch((error) => {
        if (error.status !== 404) throw error
      })
      if (editing?.id === item.id) {
        setEditing(null)
        setDescription('')
      }
      setNotice('Đã xóa tiêu chí khỏi thư viện.')
      library.reload()
    } catch {
      setActionError('Không xóa được tiêu chí. Hãy thử lại.')
    } finally {
      setDeletingId(null)
    }
  }

  return (
    <div className="exam-workspace">
      <header className="exam-banner">
        <div>
          <h1>Thư viện tiêu chí</h1>
          <p>Lưu tiêu chí chấm bài viết để dùng lại khi tạo đề.</p>
        </div>
        <Link className="exam-link shrink-0" to="/exams">Tạo đề</Link>
      </header>
      <form className="exam-panel exam-stack" onSubmit={saveCriterion}>
        <label className="exam-field">
          {editing ? 'Chỉnh sửa tiêu chí' : 'Tiêu chí mới'}
          <textarea ref={editor} rows={2} maxLength={240} required disabled={busy} value={description}
            placeholder="Ví dụ: Dùng đúng thì và chia động từ đúng chủ ngữ."
            onChange={(event) => setDescription(event.target.value)} />
        </label>
        <div className="exam-actions exam-actions--end">
          {editing && <WiseFiButton variant="outline" disabled={busy} onClick={() => selectCriterion(null)}>Hủy</WiseFiButton>}
          <WiseFiButton type="submit" disabled={busy || !description.trim() || description.trim() === editing?.description}>
            {saving ? 'Đang lưu…' : editing ? 'Lưu thay đổi' : 'Thêm tiêu chí'}
          </WiseFiButton>
        </div>
        {notice && <p className="exam-notice exam-notice--success" role="status">{notice}</p>}
        {actionError && <p className="exam-notice exam-notice--error" role="alert">{actionError}</p>}
      </form>
      <WritingCriteriaImport onImported={library.reload} />
      <section className="exam-panel exam-stack" aria-labelledby="saved-writing-criteria">
        <h2 id="saved-writing-criteria">Tiêu chí đã lưu</h2>
        {library.loading && <p className="exam-muted" role="status">Đang tải tiêu chí…</p>}
        {library.error && (
          <div className="exam-actions">
            <p className="exam-muted" role="alert">Không tải được tiêu chí.</p>
            <WiseFiButton variant="outline" onClick={library.reload}>Tải lại</WiseFiButton>
          </div>
        )}
        {!library.loading && !library.error && library.items.length === 0 && <p className="exam-muted">Bạn chưa lưu tiêu chí nào.</p>}
        {library.items.length > 0 && (
          <ul className="divide-y divide-[var(--color-border-default)]">
            {library.items.map((item) => (
              <li key={item.id} className="flex flex-wrap items-center justify-between gap-3 py-3">
                <p className="min-w-0 whitespace-pre-wrap break-words">{item.description}</p>
                <div className="flex shrink-0 items-center gap-2">
                  <WiseFiButton variant="outline" disabled={busy} onClick={() => selectCriterion(item)}>Sửa</WiseFiButton>
                  <WiseFiButton variant="outline" className="text-red-700" disabled={busy} onClick={() => removeCriterion(item)}>
                    {deletingId === item.id ? 'Đang xóa…' : 'Xóa'}
                  </WiseFiButton>
                </div>
              </li>
            ))}
          </ul>
        )}
      </section>
    </div>
  )
}
