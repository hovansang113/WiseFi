import { useRef, useState } from 'react'
import { WiseFiButton } from '../../dashboard/components/wisefi-primitives.jsx'
import iconDocument from '../../dashboard/assets/icon-submissions.svg'
import { EXAM_MODES } from '../exam-modes.js'
import { ExamListeningFields, isValidListeningFile, LISTENING_FILE_ERROR } from './exam-listening-fields.jsx'
import { ExamWritingCriteria } from './exam-writing-criteria.jsx'

const LEVELS = ['A1', 'A2', 'B1', 'B2', 'C1', 'C2']
const MAX_FILE_SIZE = 5 * 1024 * 1024

export function ExamSetupForm({
  format, onChangeFormat, classes, selectedClass, onSelectClass, classesLoading, classesError,
  onRetryClasses, busy, generating, onGenerate, writingLibrary,
}) {
  const [file, setFile] = useState(null)
  const [listeningFile, setListeningFile] = useState(null)
  const [writingCriteria, setWritingCriteria] = useState([])
  const [fileError, setFileError] = useState('')
  const [formError, setFormError] = useState('')
  const [dragging, setDragging] = useState(false)
  const fileInput = useRef(null)
  const isExam = format === 'EXAM'

  function selectFile(candidate) {
    setDragging(false)
    setFormError('')
    if (!candidate) return
    if (!candidate.size || candidate.size > MAX_FILE_SIZE || !/\.(pdf|docx?)$/i.test(candidate.name)) {
      setFileError('Hãy chọn một tệp PDF, DOCX hoặc DOC có nội dung, tối đa 5 MB.')
      setFile(null)
      fileInput.current.value = ''
      return
    }
    setFile(candidate)
    setFileError('')
  }

  function removeFile() {
    setFile(null)
    setFileError('')
    fileInput.current.value = ''
  }

  function submit(event) {
    event.preventDefault()
    if (busy || fileError) return
    const fields = new FormData(event.currentTarget)
    const prompt = fields.get('prompt').trim()
    if (!prompt && !file) {
      setFormError('Nhập yêu cầu hoặc chọn tài liệu để tạo đề.')
      return
    }
    if (isExam && !isValidListeningFile(listeningFile)) {
      setFormError(LISTENING_FILE_ERROR)
      return
    }
    setFormError('')
    const duration = fields.get('duration')
    onGenerate({
      format,
      level: fields.get('level'),
      prompt,
      ...(isExam ? {} : { questionCount: Number(fields.get('questionCount')) }),
      templateOptions: {
        ...(selectedClass ? { className: (selectedClass.displayCode || selectedClass.name).slice(0, 100) } : {}),
        centerName: fields.get('centerName').trim(),
        ...(isExam
          ? {
              examCode: fields.get('examCode').trim(),
              essayWordCount: Number(fields.get('essayWords')),
              writingCriteria: writingCriteria.map((criterion) => criterion.trim()).filter(Boolean),
            }
          : duration ? { durationMinutes: Number(duration) } : {}),
      },
    }, {
      file,
      title: fields.get('title').trim(),
      listening: isExam ? { file: listeningFile, maxPlays: Number(fields.get('listeningMaxPlays')) } : null,
    })
  }

  return (
    <form onSubmit={submit} className="exam-stack">
      <section className="exam-panel" aria-labelledby="exam-setup">
        <div className="exam-panel-heading">
          <h2 id="exam-setup">Chọn lớp &amp; thiết lập đề</h2>
          <p>Lớp được chọn sẽ hiện trên đề.</p>
        </div>
        <fieldset className="exam-stack" disabled={busy}>
          <div className="exam-grid exam-grid--setup">
            <label className="exam-field">Lớp ghi trên đề
              <select value={selectedClass?.id ?? ''} disabled={classesLoading}
                onChange={(event) => onSelectClass(event.target.value)}>
                <option value="">{classesLoading ? 'Đang tải lớp…' : 'Chọn lớp (không bắt buộc)'}</option>
                {classes.map((classroom) => (
                  <option value={classroom.id} key={classroom.id}>
                    {classroom.displayCode} · {classroom.studentCount} học viên
                  </option>
                ))}
              </select>
            </label>
            <label className="exam-field">Trình độ CEFR
              <select name="level" defaultValue="A2">
                {LEVELS.map((level) => <option key={level}>{level}</option>)}
              </select>
            </label>
            <label className="exam-field">Tên trung tâm
              <input name="centerName" maxLength={120} placeholder="Tên trung tâm (không bắt buộc)" />
            </label>
          </div>
          {classesError && (
            <p className="exam-muted" role="status">Không tải được danh sách lớp.{' '}
              <button type="button" className="exam-link" onClick={onRetryClasses}>Tải lại lớp</button>
            </p>
          )}
          <label className="exam-field">Tiêu đề đề
            <input name="title" maxLength={160} placeholder="Ví dụ: Unit 4 — Weekend Activities" />
          </label>
          <fieldset className="exam-modes">
            <legend className="exam-label">Chế độ</legend>
            <div className="exam-grid">
              {Object.entries(EXAM_MODES).map(([mode, details]) => (
                <label className="exam-mode" key={mode}>
                  <input type="radio" name="format" value={mode} checked={format === mode}
                    onChange={() => {
                      setListeningFile(null)
                      setFormError('')
                      onChangeFormat(mode)
                    }} />
                  <span><strong>{details.label}</strong><span>{details.description}</span></span>
                </label>
              ))}
            </div>
          </fieldset>
          {isExam ? (
            <div className="exam-grid" key="exam-settings">
              <label className="exam-field">Mã đề
                <input name="examCode" maxLength={40} placeholder="Ví dụ: ENG-01" />
              </label>
              <label className="exam-field">Số từ phần bài viết
                <input name="essayWords" type="number" min="30" max="300" defaultValue="100" required />
              </label>
            </div>
          ) : (
            <div className="exam-grid" key="practice-settings">
              <label className="exam-field">Số câu ôn tập
                <input name="questionCount" type="number" min="3" max="20" defaultValue="3" required />
              </label>
              <label className="exam-field">Thời gian dự kiến (phút)
                <input name="duration" type="number" min="1" max="300" placeholder="Không bắt buộc" />
              </label>
            </div>
          )}
          {isExam && <ExamWritingCriteria criteria={writingCriteria} onChange={setWritingCriteria} library={writingLibrary} />}
        </fieldset>
      </section>

      <section className="exam-panel" aria-labelledby="exam-source">
        <div className="exam-panel-heading">
          <h2 id="exam-source">Nội dung nguồn</h2>
          <p>Nhập yêu cầu, tải tài liệu hoặc kết hợp cả hai.</p>
        </div>
        <fieldset className="exam-stack" disabled={busy}>
          <div className="exam-grid">
            <label className="exam-field">Yêu cầu của giáo viên
              <textarea name="prompt" rows={5} maxLength={2000} onChange={() => setFormError('')}
                placeholder="Ví dụ: Tạo đề về hoạt động cuối tuần, tập trung vào thì hiện tại đơn." />
            </label>
            <div className="exam-field">
              <span>Tài liệu tham khảo</span>
              <label className={`exam-upload${dragging ? ' exam-upload--dragging' : ''}`}
                onDragOver={(event) => { event.preventDefault(); if (!busy) setDragging(true) }}
                onDragLeave={() => setDragging(false)}
                onDrop={(event) => {
                  event.preventDefault()
                  if (!busy) selectFile(event.dataTransfer.files[0])
                }}>
                <input ref={fileInput} className="sr-only" type="file" accept=".pdf,.docx,.doc"
                  aria-label="Tài liệu tham khảo" aria-describedby="exam-upload-help"
                  onChange={(event) => selectFile(event.target.files[0])} />
                <span className="exam-upload-icon"><img src={iconDocument} alt="" width="20" height="20" /></span>
                <strong>{file ? 'Đổi tệp' : 'Chọn tệp hoặc kéo thả vào đây'}</strong>
                <span id="exam-upload-help">PDF, DOCX, DOC · tối đa 5 MB</span>
              </label>
              {file && <div className="exam-file"><span>{file.name}</span>
                <button type="button" className="exam-link" onClick={removeFile}>Bỏ tệp</button>
              </div>}
            </div>
          </div>
          {isExam && (
            <div className="exam-stimulus exam-stack">
              <strong>Phần nghe</strong>
              <p className="exam-muted">Tệp được lưu cùng đề để học sinh nghe khi làm bài.</p>
              <ExamListeningFields file={listeningFile} required
                onFileChange={(value) => {
                  setListeningFile(value)
                  setFormError('')
                }} />
            </div>
          )}
          {(fileError || formError) && <p className="exam-notice exam-notice--error" role="alert">{fileError || formError}</p>}
          <div className="exam-actions exam-actions--end">
            <WiseFiButton type="submit" disabled={Boolean(fileError)}>
              {generating ? 'Đang tạo đề…' : 'Tạo đề bằng AI'}
            </WiseFiButton>
          </div>
        </fieldset>
      </section>
    </form>
  )
}
