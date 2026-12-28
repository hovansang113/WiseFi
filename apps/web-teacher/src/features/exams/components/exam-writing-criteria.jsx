import { useState } from 'react'
import { WiseFiButton } from '../../dashboard/components/wisefi-primitives.jsx'

const MAX_CRITERIA = 8

export function ExamWritingCriteria({ criteria = [], onChange, library }) {
  const [selectedId, setSelectedId] = useState('')
  const items = library?.items ?? []
  const options = items.filter((item) => !criteria.includes(item.description))
  const selected = options.find((item) => String(item.id) === selectedId)

  function renderPicker() {
    if (criteria.length >= MAX_CRITERIA) return <p className="exam-muted">Đề đã có tối đa {MAX_CRITERIA} tiêu chí.</p>
    if (library?.loading) return <p className="exam-muted" role="status">Đang tải thư viện tiêu chí…</p>
    if (library?.error) {
      return (
        <div className="exam-actions">
          <p className="exam-muted" role="alert">Không tải được thư viện tiêu chí.</p>
          <WiseFiButton variant="outline" onClick={library.reload}>Thử lại</WiseFiButton>
        </div>
      )
    }
    if (!options.length) {
      return <p className="exam-muted">{items.length ? 'Bạn đã thêm tất cả tiêu chí trong thư viện.' : 'Thư viện chưa có tiêu chí.'}</p>
    }
    return (
      <div className="flex flex-wrap items-end gap-2">
        <label className="exam-field min-w-56 flex-1">
          Chọn từ thư viện
          <select value={selected ? selectedId : ''} onChange={(event) => setSelectedId(event.target.value)}>
            <option value="">Chọn tiêu chí</option>
            {options.map((item) => <option key={item.id} value={item.id}>{item.description}</option>)}
          </select>
        </label>
        <WiseFiButton variant="outline" disabled={!selected} onClick={() => {
          if (selected) onChange([...criteria, selected.description])
          setSelectedId('')
        }}>Thêm vào đề</WiseFiButton>
      </div>
    )
  }

  return (
    <fieldset className="exam-stimulus exam-stack">
      <legend className="font-semibold">Tiêu chí chấm bài viết</legend>
      {onChange ? (
        <>
          {criteria.length > 0 && (
            <ul className="space-y-2">
              {criteria.map((criterion, index) => (
                <li className="flex items-center justify-between gap-3" key={index}>
                  <span className="min-w-0 break-words">{criterion}</span>
                  <WiseFiButton variant="outline" aria-label={`Bỏ tiêu chí ${index + 1} khỏi đề`}
                    onClick={() => onChange(criteria.filter((_, position) => position !== index))}>Bỏ khỏi đề</WiseFiButton>
                </li>
              ))}
            </ul>
          )}
          {renderPicker()}
        </>
      ) : criteria.length > 0 ? (
        <ul className="list-disc space-y-1 pl-5">
          {criteria.map((criterion, index) => <li key={index}>{criterion}</li>)}
        </ul>
      ) : <p className="exam-muted">AI sẽ dùng tiêu chí chấm bài viết mặc định.</p>}
    </fieldset>
  )
}
