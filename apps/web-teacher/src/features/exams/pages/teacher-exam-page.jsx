import { useEffect, useRef, useState } from 'react'
import { WiseFiBadge, WiseFiButton } from '../../dashboard/components/wisefi-primitives.jsx'
import iconCreate from '../../dashboard/assets/icon-create.svg'
import { examsApi } from '../api/exams-api.js'
import { ExamPreview } from '../components/exam-preview.jsx'
import { ExamSetupForm } from '../components/exam-setup-form.jsx'
import { EXAM_MODES } from '../exam-modes.js'
import './teacher-exam-page.css'

const PAGE_SIZE = 20

function displayError(error) {
  if (error.name === 'AbortError') return 'Máy chủ phản hồi quá lâu. Bạn có thể thử lại.'
  if (error.status === 401) return 'Phiên đăng nhập đã hết hạn. Hãy đăng nhập lại.'
  if (error.status === 413) return 'Tệp vượt quá 5 MB.'
  if (error.invalidFields?.length) return 'Hãy kiểm tra các trường bắt buộc và đáp án của từng câu trước khi lưu.'
  return error.status ? error.message : 'Không thể kết nối máy chủ. Hãy thử lại.'
}

export function TeacherExamPage({
  classes, selectedClass, onSelectClass, classesLoading, classesError, onRetryClasses,
}) {
  const [format, setFormat] = useState('EXAM')
  const [draft, setDraft] = useState(null)
  const [editing, setEditing] = useState(false)
  const [dirty, setDirty] = useState(false)
  const [action, setAction] = useState('')
  const [notice, setNotice] = useState(null)
  const [library, setLibrary] = useState({ loading: true, items: [] })
  const [page, setPage] = useState(0)
  const [refresh, setRefresh] = useState(0)
  const preview = useRef(null)
  const librarySection = useRef(null)
  const feedback = useRef(null)
  const mode = EXAM_MODES[format]

  useEffect(() => {
    const controller = new AbortController()
    setLibrary({ loading: true, items: [] })
    examsApi.list(page, controller.signal).then(
      (items) => { if (!controller.signal.aborted) setLibrary({ items }) },
      (error) => {
        if (!controller.signal.aborted) setLibrary({ error: displayError(error), items: [] })
      },
    )
    return () => controller.abort()
  }, [page, refresh])

  function scrollTo(ref) {
    requestAnimationFrame(() => {
      ref.current?.scrollIntoView({ block: 'start' })
      ref.current?.querySelector('h2')?.focus({ preventScroll: true })
    })
  }

  async function run(operation, work, message) {
    if (action) return
    if ((operation === 'generate' || operation === 'open') && dirty
      && !window.confirm('Bỏ các chỉnh sửa chưa lưu của đề đang mở?')) return
    setAction(operation)
    setNotice(null)
    try {
      const result = await work()
      setDraft(result)
      setDirty(false)
      setEditing(false)
      if (message) setNotice({ message, nearPreview: true })
      if (operation === 'generate' || operation === 'open') scrollTo(preview)
      if (operation === 'save' || operation === 'approve') {
        setRefresh((current) => current + 1)
        setPage(0)
      }
    } catch (error) {
      setNotice({ error: displayError(error), nearPreview: operation === 'save' || operation === 'approve' })
      requestAnimationFrame(() => feedback.current?.scrollIntoView({ block: 'nearest' }))
    } finally {
      setAction('')
    }
  }

  function generate(request, file, customTitle) {
    return run('generate', async () => {
      const result = await examsApi.generate(request, file)
      return customTitle ? { ...result, content: { ...result.content, title: customTitle } } : result
    })
  }

  function renderNotice(nearPreview) {
    if (!notice || notice.nearPreview !== nearPreview) return null
    return (
      <p className={`exam-notice ${notice.error ? 'exam-notice--error' : 'exam-notice--success'}`}
        role={notice.error ? 'alert' : 'status'} ref={feedback}>
        {notice.error || notice.message}
      </p>
    )
  }

  return (
    <div className="exam-workspace">
      <header className="exam-banner">
        <div className="exam-banner-content">
          <span className="exam-banner-icon"><img src={iconCreate} alt="" width="22" height="22" /></span>
          <div>
            <h1>Tạo đề tiếng Anh</h1>
            <p>{mode.label} · {selectedClass && `${selectedClass.displayCode} · `}{mode.description}</p>
          </div>
        </div>
        <WiseFiButton variant="outline" onClick={() => scrollTo(librarySection)}>Đề đã lưu</WiseFiButton>
      </header>

      <ExamSetupForm format={format} onChangeFormat={setFormat} classes={classes} selectedClass={selectedClass}
        onSelectClass={onSelectClass} classesLoading={classesLoading} classesError={classesError}
        onRetryClasses={onRetryClasses} busy={Boolean(action)} generating={action === 'generate'} onGenerate={generate} />
      {action === 'generate' && (
        <p className="exam-notice exam-notice--progress" role="status">
          Đang soạn câu hỏi và đáp án. Đề thi 41 câu có thể cần thêm thời gian.
        </p>
      )}
      {renderNotice(false)}

      {draft && (
        <div className="exam-stack exam-scroll-target" ref={preview}>
          {renderNotice(true)}
          <ExamPreview draft={draft} editing={editing} dirty={dirty} action={action}
            onToggleEditing={() => setEditing((current) => !current)}
            onChange={(content) => {
              setDraft((current) => ({ ...current, content }))
              setDirty(true)
            }}
            onSave={() => run('save', () => examsApi.save(draft), 'Đã lưu bản nháp.')}
            onApprove={() => run('approve', () => examsApi.approve(draft.versionId), 'Đã duyệt đề.')} />
        </div>
      )}

      <section className="exam-panel exam-scroll-target" aria-labelledby="exam-library" ref={librarySection}>
        <div className="exam-panel-heading"><h2 id="exam-library" tabIndex={-1}>Đề đã lưu</h2></div>
        {library.loading && <p className="exam-muted" role="status">Đang tải danh sách đề…</p>}
        {library.error && (
          <div className="exam-actions">
            <p className="exam-muted" role="alert">{library.error}</p>
            <WiseFiButton variant="outline" onClick={() => setRefresh((current) => current + 1)}>Tải lại</WiseFiButton>
          </div>
        )}
        {!library.loading && !library.error && !library.items.length && (
          <p className="exam-muted">{page === 0 ? 'Bạn chưa có đề đã lưu.' : 'Không có thêm đề ở trang này.'}</p>
        )}
        {library.items.length > 0 && (
          <ul className="exam-library">
            {library.items.map((item) => (
              <li key={item.versionId}>
                <button type="button" disabled={Boolean(action)} aria-current={item.versionId === draft?.versionId || undefined}
                  onClick={() => run('open', () => examsApi.get(item.versionId))}>
                  <span>{item.title}</span>
                  <WiseFiBadge tone={item.approvedAt ? 'green' : 'gray'}>
                    {item.approvedAt ? 'Đã duyệt' : 'Bản nháp'}
                  </WiseFiBadge>
                </button>
              </li>
            ))}
          </ul>
        )}
        {(page > 0 || library.items.length === PAGE_SIZE) && (
          <div className="exam-actions exam-actions--end">
            {page > 0 && <WiseFiButton variant="outline" disabled={library.loading}
              onClick={() => setPage((current) => current - 1)}>Trang trước</WiseFiButton>}
            {library.items.length === PAGE_SIZE && (
              <WiseFiButton variant="outline" onClick={() => setPage((current) => current + 1)}>Trang sau</WiseFiButton>
            )}
          </div>
        )}
      </section>
    </div>
  )
}
