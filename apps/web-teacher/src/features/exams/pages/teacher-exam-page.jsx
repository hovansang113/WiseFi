import { useEffect, useRef, useState } from 'react'
import { WiseFiBadge, WiseFiButton } from '../../dashboard/components/wisefi-primitives.jsx'
import iconCreate from '../../dashboard/assets/icon-create.svg'
import { examsApi } from '../api/exams-api.js'
import { ExamPreview } from '../components/exam-preview.jsx'
import { ExamSetupForm } from '../components/exam-setup-form.jsx'
import { EXAM_MODES } from '../exam-modes.js'
import './teacher-exam-page.css'

const PAGE_SIZE = 20

function localDateTimeMinimum() {
  const date = new Date(Date.now() + 60_000)
  const pad = (value) => String(value).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}T${pad(date.getHours())}:${pad(date.getMinutes())}`
}

function getMockAssignedClassIds(assignments, versionId) {
  return (assignments[versionId] || []).flatMap((entry) => entry.classroomIds)
}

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
  const [toast, setToast] = useState(null)
  const [library, setLibrary] = useState({ loading: true, items: [] })
  const [page, setPage] = useState(0)
  const [refresh, setRefresh] = useState(0)
  const [mockAssignments, setMockAssignments] = useState({})
  const [assignmentTarget, setAssignmentTarget] = useState(null)
  const preview = useRef(null)
  const librarySection = useRef(null)
  const feedback = useRef(null)
  const mode = EXAM_MODES[format]

  useEffect(() => {
    if (!toast) return undefined
    const timer = window.setTimeout(() => setToast(null), 6000)
    return () => window.clearTimeout(timer)
  }, [toast])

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

  function assignExam(request) {
    if (!assignmentTarget || action) return
    const versionId = assignmentTarget.versionId
    const existing = mockAssignments[versionId] || []
    const alreadyAssigned = new Set(existing.flatMap((entry) => entry.classroomIds))
    const newClassIds = request.classroomIds.filter((classId) => !alreadyAssigned.has(classId))
    if (!newClassIds.length) return
    setMockAssignments((current) => ({
      ...current,
      [versionId]: [...(current[versionId] || []), { ...request, classroomIds: newClassIds }],
    }))
    setAssignmentTarget(null)
    setNotice(null)
    setToast({
      message: `Đã giao đề cho ${newClassIds.length} lớp (mô phỏng). Chưa lưu lên máy chủ.`,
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
            {library.items.map((item) => {
              const assignedClassIds = getMockAssignedClassIds(mockAssignments, item.versionId)
              const allClassesAssigned = classes.length > 0 && assignedClassIds.length >= classes.length
              return (
                <li className="exam-library-row" key={item.versionId}>
                  <button className="exam-library-open" type="button" disabled={Boolean(action)} aria-current={item.versionId === draft?.versionId || undefined}
                    onClick={() => run('open', () => examsApi.get(item.versionId))}>
                    <span>{item.title}</span>
                    <WiseFiBadge tone={item.approvedAt ? 'green' : 'gray'}>
                      {item.approvedAt ? 'Đã duyệt' : 'Bản nháp'}
                    </WiseFiBadge>
                  </button>
                  {item.approvedAt && <>
                    {assignedClassIds.length > 0 && (
                      <span className="exam-library-mock-status">Mô phỏng · {assignedClassIds.length} lớp</span>
                    )}
                    <WiseFiButton className="exam-library-assign" type="button" variant="soft"
                      disabled={Boolean(action) || allClassesAssigned}
                      onClick={() => setAssignmentTarget(item)}>
                      {allClassesAssigned ? 'Đã giao tất cả' : assignedClassIds.length ? 'Giao thêm' : 'Giao bài'}
                    </WiseFiButton>
                  </>}
                </li>
              )
            })}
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
      {assignmentTarget && <AssignExamDialog exam={assignmentTarget} classes={classes} classesLoading={classesLoading}
        classesError={classesError} assignedClassIds={getMockAssignedClassIds(mockAssignments, assignmentTarget.versionId)}
        busy={Boolean(action)} onRetryClasses={onRetryClasses}
        onCancel={() => { if (!action) setAssignmentTarget(null) }} onSubmit={assignExam} />}
      {toast && <div className="exam-toast" role="status" aria-live="polite">
        <span className="exam-toast-mark" aria-hidden="true">✓</span>
        <p>{toast.message}</p>
        <button type="button" aria-label="Đóng thông báo" onClick={() => setToast(null)}>×</button>
      </div>}
    </div>
  )
}

function AssignExamDialog({ exam, classes, classesLoading, classesError, assignedClassIds, busy, onRetryClasses, onCancel, onSubmit }) {
  const dialog = useRef(null)
  const [mode, setMode] = useState('EXAM')
  const [selectedClassIds, setSelectedClassIds] = useState([])
  const [classError, setClassError] = useState('')
  const isExam = mode === 'EXAM'
  const availableClasses = classes.filter((classroom) => !assignedClassIds.includes(classroom.id))
  const allClassesSelected = availableClasses.length > 0
    && availableClasses.every((classroom) => selectedClassIds.includes(classroom.id))

  useEffect(() => {
    if (!dialog.current?.open) dialog.current?.showModal()
  }, [])

  function submit(event) {
    event.preventDefault()
    const fields = new FormData(event.currentTarget)
    if (selectedClassIds.length === 0) {
      setClassError('Chọn ít nhất một lớp để giao đề.')
      return
    }
    setClassError('')
    const dueAtValue = fields.get('dueAt')
    onSubmit({
      classroomIds: selectedClassIds,
      mode,
      durationMinutes: isExam ? Number(fields.get('durationMinutes')) : null,
      monitorTab: isExam && fields.has('monitorTab'),
      recordingRequired: isExam && fields.has('recordingRequired'),
      dueAt: dueAtValue ? new Date(dueAtValue).toISOString() : null,
      rubric: fields.get('rubric'),
    })
  }

  return (
    <dialog ref={dialog} className="exam-assignment-dialog" aria-labelledby="assign-exam-title"
      onCancel={(event) => { if (busy) event.preventDefault() }}
      onClose={onCancel}>
        <header className="exam-assignment-heading">
          <div>
            <span className="exam-assignment-eyebrow">PHÂN PHỐI ĐỀ</span>
            <h2 id="assign-exam-title">Giao đề cho lớp</h2>
            <p>{exam.title}</p>
          </div>
          <button type="button" className="exam-assignment-close" aria-label="Đóng" autoFocus disabled={busy} onClick={onCancel}>×</button>
        </header>
        <p className="exam-assignment-mock-note" role="note">
          Bản mô phỏng: thao tác này chưa lưu lên máy chủ và học sinh chưa thấy đề.
        </p>
        <form onSubmit={submit} className="exam-stack">
          <fieldset className="exam-stack" disabled={busy}>
            <div className="exam-assignment-section">
              <div className="exam-assignment-section-heading">
                <div><h3>Chế độ làm bài</h3><p>Chọn cách học sinh sẽ làm đề này.</p></div>
              </div>
              <div className="exam-assignment-modes">
                <label className={isExam ? 'is-selected' : ''}>
                  <input type="radio" name="mode" value="EXAM" checked={isExam} onChange={() => setMode('EXAM')} />
                  <span><strong>Exam</strong><small>Có giới hạn thời gian</small></span>
                </label>
                <label className={!isExam ? 'is-selected' : ''}>
                  <input type="radio" name="mode" value="PRACTICE" checked={!isExam} onChange={() => setMode('PRACTICE')} />
                  <span><strong>Practice</strong><small>Luyện tập tự do</small></span>
                </label>
              </div>
            </div>
            {isExam && <>
              <div className="exam-assignment-section">
                <div className="exam-assignment-section-heading">
                  <div><h3>Thiết lập Exam</h3><p>Thời lượng bắt buộc; giám sát là tuỳ chọn.</p></div>
                </div>
                <label className="exam-field">Thời lượng (phút)
                  <input name="durationMinutes" type="number" min="1" max="600" required defaultValue="60" />
                </label>
                <div className="exam-assignment-options">
                  <label><input name="monitorTab" type="checkbox" /> <span><strong>Theo dõi rời tab</strong><small>Ghi nhận khi học sinh chuyển khỏi bài thi.</small></span></label>
                  <label><input name="recordingRequired" type="checkbox" /> <span><strong>Yêu cầu camera</strong><small>Học sinh cần bật camera khi làm bài.</small></span></label>
                </div>
              </div>
            </>}
            <fieldset className="exam-assignment-classes">
              <div className="exam-assignment-section-heading">
                <div><h3>Chọn lớp <span aria-hidden="true">*</span></h3><p>{selectedClassIds.length} lớp được chọn</p></div>
                {availableClasses.length > 1 && <button type="button" className="exam-assignment-text-button"
                  onClick={() => { setSelectedClassIds(allClassesSelected ? [] : availableClasses.map((classroom) => classroom.id)); setClassError('') }}>
                  {allClassesSelected ? 'Bỏ chọn tất cả' : 'Chọn tất cả'}
                </button>}
              </div>
              {classesLoading && <p className="exam-muted" role="status">Đang tải lớp…</p>}
              {classesError && <div className="exam-actions"><p className="exam-muted" role="alert">{classesError}</p>
                <WiseFiButton type="button" variant="outline" onClick={onRetryClasses}>Tải lại lớp</WiseFiButton></div>}
              {!classesLoading && !classesError && classes.length === 0 && <p className="exam-muted">Bạn chưa có lớp để giao đề.</p>}
              {classes.map((classroom) => {
                const assigned = assignedClassIds.includes(classroom.id)
                return (
                  <label key={classroom.id}>
                    <input name="classIds" type="checkbox" value={classroom.id}
                      checked={assigned || selectedClassIds.includes(classroom.id)} disabled={assigned}
                      onChange={(event) => {
                        setSelectedClassIds((current) => event.target.checked
                          ? [...current, classroom.id]
                          : current.filter((id) => id !== classroom.id))
                        setClassError('')
                      }} />
                    <span className="exam-assignment-class-name">
                      <strong>{classroom.displayCode || classroom.name}</strong>
                      {classroom.displayCode && classroom.name && <small>{classroom.name}</small>}
                    </span>
                    <small>{assigned ? 'Đã giao (mô phỏng)' : `${classroom.studentCount} học viên`}</small>
                  </label>
                )
              })}
              {classError && <p className="exam-notice exam-notice--error" role="alert">{classError}</p>}
            </fieldset>
            <div className="exam-assignment-settings-grid">
              <label className="exam-field">Hạn nộp <small>Không bắt buộc</small>
                <input name="dueAt" type="datetime-local" min={localDateTimeMinimum()} />
              </label>
              <label className="exam-field">Rubric <span aria-hidden="true">*</span>
                <select name="rubric" required defaultValue="GENERAL">
                  <option value="GENERAL">Rubric tổng quát</option>
                  <option value="KNOWLEDGE">Kiến thức và hiểu bài</option>
                  <option value="SKILLS">Kỹ năng vận dụng</option>
                </select>
              </label>
            </div>
          </fieldset>
          <footer className="exam-assignment-actions">
            <WiseFiButton type="button" variant="outline" disabled={busy} onClick={onCancel}>Hủy</WiseFiButton>
            <WiseFiButton type="submit" disabled={busy || classesLoading || Boolean(classesError) || selectedClassIds.length === 0}>
              {busy ? 'Đang giao…' : `Assign to Classes${selectedClassIds.length ? ` · ${selectedClassIds.length}` : ''}`}
            </WiseFiButton>
          </footer>
        </form>
    </dialog>
  )
}
