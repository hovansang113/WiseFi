import { WiseFiBadge, WiseFiButton } from '../../dashboard/components/wisefi-primitives.jsx'
import { ExamContentField } from './exam-content-field.jsx'
import { ExamListeningAudio } from './exam-listening-audio.jsx'
import { ExamPracticeNotes } from './exam-practice-notes.jsx'
import { ExamQuestion } from './exam-question.jsx'
import { ExamWritingCriteria } from './exam-writing-criteria.jsx'
import { EXAM_MODES } from '../exam-modes.js'

const scoreFormatter = new Intl.NumberFormat('vi-VN', { maximumFractionDigits: 2 })

export function ExamPreview({ draft, editing, dirty, action, onToggleEditing, onChange, onSave, onApprove, onSaveListening, writingLibrary }) {
  const { content, versionId, approvedAt, sourceName, listeningAudio } = draft
  const { layout, questions } = content
  const header = layout?.header
  const practice = layout?.format === 'PRACTICE'
  const parts = new Map()
  for (const [index, section] of (layout?.sections ?? []).entries()) {
    const sections = parts.get(section.part) ?? []
    sections.push({ section, index })
    parts.set(section.part, sections)
  }

  function changeLayout(changes) {
    onChange({ ...content, layout: { ...layout, ...changes } })
  }

  function changeSection(index, field, value) {
    changeLayout({ sections: layout.sections.map((section, position) =>
      position === index ? { ...section, [field]: value } : section) })
  }

  function renderQuestion(question, index) {
    return (
      <ExamQuestion key={index} question={question} number={index + 1} practice={practice} editing={editing}
        onChange={(value) => onChange({
          ...content,
          questions: questions.map((item, position) => position === index ? value : item),
        })} />
    )
  }

  function submit(event) {
    event.preventDefault()
    if (!action && !approvedAt && (!versionId || dirty)) onSave()
  }

  return (
    <form className="exam-panel exam-preview" onSubmit={submit} aria-labelledby="exam-preview-title"
      onInvalid={(event) => {
        for (let detail = event.target.closest('details'); detail; detail = detail.parentElement.closest('details')) {
          detail.open = true
        }
      }}>
      <div className="exam-preview-toolbar">
        <div className="exam-actions">
          <h2 id="exam-preview-title" tabIndex={-1}>Xem trước đề</h2>
          <WiseFiBadge tone={approvedAt ? 'green' : versionId ? 'blue' : 'gray'}>
            {approvedAt ? 'Đã duyệt' : dirty && versionId ? 'Có sửa đổi' : versionId ? 'Bản nháp' : 'Chưa lưu'}
          </WiseFiBadge>
        </div>
        {!approvedAt && (
          <div className="exam-actions">
            <WiseFiButton variant="outline" aria-pressed={editing} disabled={Boolean(action)} onClick={onToggleEditing}>
              {editing ? 'Xem bản đề' : 'Chỉnh sửa đề'}
            </WiseFiButton>
            <WiseFiButton type="submit" variant="soft" disabled={Boolean(action) || (Boolean(versionId) && !dirty)}>
              {action === 'save' ? 'Đang lưu…' : 'Lưu nháp'}
            </WiseFiButton>
            {versionId && (
              <WiseFiButton disabled={Boolean(action) || dirty || (layout?.format === 'EXAM' && !listeningAudio)}
                onClick={onApprove}>
                {action === 'approve' ? 'Đang duyệt…' : 'Duyệt đề'}
              </WiseFiButton>
            )}
          </div>
        )}
      </div>

      <fieldset className="exam-paper-header" disabled={Boolean(action)}>
        {header?.centerName && <p className="exam-center-name">{header.centerName}</p>}
        {editing ? (
          <ExamContentField label="Tiêu đề của đề" value={content.title} editing maxLength={160}
            onChange={(title) => onChange({ ...content, title })} />
        ) : <h3>{content.title}</h3>}
        <div className="exam-metadata">
          {layout && <span>{EXAM_MODES[layout.format].label}</span>}
          {header?.className && <span>Lớp {header.className}</span>}
          {header?.level && <span>{header.level}</span>}
          {header?.examCode && <span>Mã đề {header.examCode}</span>}
          <span>{questions.length} câu</span>
          {header?.durationMinutes && <span>{header.durationMinutes} phút</span>}
          {layout?.totalPoints != null && <span>{scoreFormatter.format(layout.totalPoints)} điểm</span>}
        </div>
        {sourceName && <p className="exam-source-name">Nguồn · {sourceName}</p>}
        {(content.instructions || editing) && (
          <ExamContentField label="Hướng dẫn làm bài" hideLabel={!editing} value={content.instructions}
            editing={editing} optional maxLength={1000} rows={2}
            onChange={(instructions) => onChange({ ...content, instructions })} />
        )}
        {layout && (
          <p className="exam-candidate">Họ và tên: ____________________ <span>Ngày: ____ / ____ / ______</span></p>
        )}
      </fieldset>

      <fieldset className="exam-stack" disabled={Boolean(action)}>
        {practice && <ExamPracticeNotes layout={layout} editing={editing} onChange={changeLayout} />}
        {layout?.format === 'EXAM' && (
          <ExamWritingCriteria criteria={layout.writingCriteria} library={writingLibrary}
            onChange={editing ? (writingCriteria) => changeLayout({ writingCriteria }) : undefined} />
        )}
        {Array.from(parts, ([part, groups]) => (
          <section className="exam-part" key={part}>
            <div className="exam-part-heading">
              <h3>{part}</h3>
              {!practice && (
                <span>{scoreFormatter.format(groups.reduce((sum, item) => sum + item.section.points, 0))} điểm</span>
              )}
            </div>
            {groups.map(({ section, index }) => (
              <details className="exam-section" key={section.code} open={index === 0}>
                <summary>
                  <span>{section.title}</span>
                  <small>Câu {section.firstQuestion}
                    {section.lastQuestion !== section.firstQuestion && `–${section.lastQuestion}`}
                    {section.wordCount && ` · ${section.wordCount} từ`}
                  </small>
                </summary>
                <div className="exam-section-body">
                  {section.readingPassage != null && (
                    <div className="exam-stimulus">
                      <ExamContentField label="Đoạn đọc" value={section.readingPassage} editing={editing}
                        maxLength={4000} rows={5} onChange={(value) => changeSection(index, 'readingPassage', value)} />
                    </div>
                  )}
                  {section.listeningScript != null && (
                    <>
                      <ExamListeningAudio key={`${versionId}:${listeningAudio?.fileName}:${listeningAudio?.maxPlays}`}
                        versionId={versionId} audio={listeningAudio} approved={Boolean(approvedAt)}
                        onSave={onSaveListening} />
                      <details className="exam-stimulus exam-listening">
                        <summary>Kịch bản nghe dành cho giáo viên</summary>
                        <ExamContentField label="Kịch bản nghe" hideLabel value={section.listeningScript} editing={editing}
                          maxLength={4000} rows={5} onChange={(value) => changeSection(index, 'listeningScript', value)} />
                      </details>
                    </>
                  )}
                  {questions.slice(section.firstQuestion - 1, section.lastQuestion)
                    .map((question, offset) => renderQuestion(question, section.firstQuestion - 1 + offset))}
                </div>
              </details>
            ))}
          </section>
        ))}
        {!layout && questions.map(renderQuestion)}
      </fieldset>
    </form>
  )
}
