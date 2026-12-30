import { useEffect, useState } from 'react'
import { WiseFiBadge, WiseFiButton } from '../../dashboard/components/wisefi-primitives.jsx'
import { submissionsApi } from '../api/submissions-api.js'
import './submission-review-page.css'

const STATUS = { pending_review: 'Pending Review', approved: 'Approved', sent: 'Released', ai_processing: 'AI processing' }
const displayScore = (value) => value == null ? '—' : Number(value).toLocaleString('vi-VN', { maximumFractionDigits: 3 })
const ANSWER_STATUS = {
  correct: { label: 'Đúng', tone: 'green' },
  incorrect: { label: 'Sai', tone: 'red' },
  blank: { label: 'Bỏ trống', tone: 'gray' },
  review: { label: 'Cần chấm', tone: 'amber' },
}
const RESPONSE_TYPE = { ESSAY: 'Bài viết', SENTENCE_REWRITE: 'Viết lại câu', WORD_ORDER: 'Sắp xếp câu' }
const isWrittenQuestion = (type) => !['MULTIPLE_CHOICE', 'TRUE_FALSE'].includes(type)

export function SubmissionReviewPage({ classId, assignmentId, attemptId, onBack, onAssignmentLoaded }) {
  const [data, setData] = useState(null)
  const [scores, setScores] = useState({})
  const [confirmedComponentIds, setConfirmedComponentIds] = useState([])
  const [feedbackConfirmed, setFeedbackConfirmed] = useState(false)
  const [comments, setComments] = useState([])
  const [suggestions, setSuggestions] = useState([])
  const [selected, setSelected] = useState(null)
  const [commentText, setCommentText] = useState('')
  const [editingComment, setEditingComment] = useState(null)
  const [generalFeedbackText, setGeneralFeedbackText] = useState('')
  const [editingGeneralComment, setEditingGeneralComment] = useState(null)
  const [generalFeedbackOpen, setGeneralFeedbackOpen] = useState(false)
  const [activeAnswer, setActiveAnswer] = useState('all')
  const [busy, setBusy] = useState(false)
  const [dirty, setDirty] = useState(false)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [correctionMode, setCorrectionMode] = useState(false)
  const [correctionReason, setCorrectionReason] = useState('')
  const [auditEntries, setAuditEntries] = useState([])
  const [auditOpen, setAuditOpen] = useState(false)
  const [auditLoading, setAuditLoading] = useState(false)
  const [reload, setReload] = useState(0)

  function acceptData(next) {
    setData(next)
    setScores(Object.fromEntries(next.components.map((item) => [item.id, item.score ?? item.aiScore ?? ''])))
    setConfirmedComponentIds(next.components.filter((item) => item.confirmed).map((item) => item.id))
    setFeedbackConfirmed(Boolean(next.feedbackConfirmed))
    setComments(next.comments || [])
    setSuggestions(next.suggestions || [])
    setGeneralFeedbackText('')
    setEditingGeneralComment(null)
    setGeneralFeedbackOpen(false)
    setDirty(false)
  }
  useEffect(() => {
    const controller = new AbortController()
    setData(null)
    setError('')
    setSelected(null)
    setActiveAnswer('all')
    submissionsApi.getWorkspace(classId, assignmentId, attemptId, controller.signal).then((next) => {
      if (controller.signal.aborted) return
      acceptData(next)
      onAssignmentLoaded?.({ title: next.assignmentTitle })
    }).catch((err) => {
      if (!controller.signal.aborted) setError(err.status === 404 ? 'Không tìm thấy bài nộp hoặc bạn không có quyền xem.' : 'Không tải được bài nộp. Vui lòng thử lại.')
    })
    return () => controller.abort()
  }, [classId, assignmentId, attemptId, reload, onAssignmentLoaded])
  useEffect(() => {
    if (!dirty) return undefined
    const warn = (event) => { event.preventDefault(); event.returnValue = '' }
    window.addEventListener('beforeunload', warn)
    return () => window.removeEventListener('beforeunload', warn)
  }, [dirty])

  const readOnly = (data?.reviewStatus === 'sent' && !correctionMode) || data?.mode !== 'exam'
  const invalidScore = data?.components.some((item) => scores[item.id] !== '' && (!Number.isFinite(Number(scores[item.id])) || Number(scores[item.id]) < 0 || Number(scores[item.id]) > Number(item.maxScore)))
  const incomplete = data?.components.some((item) => scores[item.id] === '')
  const writtenAnswers = (data?.answers || []).filter((answer) => isWrittenQuestion(answer.type))
  const writtenAnswerIds = new Set(writtenAnswers.map((answer) => answer.id))
  const visibleComponents = data?.components.filter((item) => {
    const answerId = [...writtenAnswerIds].find((id) => item.id === id || item.id.startsWith(`${id}:criterion:`))
    return answerId && (activeAnswer === 'all' || answerId === activeAnswer)
  }) || []
  const visibleIncomplete = visibleComponents.some((item) => scores[item.id] === '')
  const visibleTotal = visibleIncomplete ? null : visibleComponents.reduce((sum, item) => sum + Number(scores[item.id]), 0)
  const visibleMaxTotal = visibleComponents.reduce((sum, item) => sum + Number(item.maxScore), 0)
  const criteriaSections = visibleComponents.reduce((sections, item) => {
    const answerIndex = data.answers.findIndex((answer) =>
      item.id === answer.id || item.id.startsWith(`${answer.id}:criterion:`))
    const answer = data.answers[answerIndex]
    const section = answer?.section || 'Bài thi'
    const topic = answer?.topic || `Câu ${answerIndex + 1}`
    let sectionGroup = sections.find((candidate) => candidate.section === section)
    if (!sectionGroup) {
      sectionGroup = { section, groups: [] }
      sections.push(sectionGroup)
    }
    let topicGroup = sectionGroup.groups.find((candidate) => candidate.topic === topic)
    if (!topicGroup) {
      topicGroup = { topic, items: [] }
      sectionGroup.groups.push(topicGroup)
    }
    topicGroup.items.push({ item, answer, answerIndex })
    return sections
  }, [])
  const pending = suggestions.filter((item) => item.resolution === 'pending').length
  const generalComments = comments.filter((item) => !item.sentenceId)

  async function save(markReviewed = false) {
    if (invalidScore) { setError('Điểm phải nằm trong khoảng từ 0 đến điểm tối đa của tiêu chí.'); return }
    setBusy(true); setError(''); setNotice('')
    try {
      const next = await submissionsApi.saveWorkspace(classId, assignmentId, attemptId, {
        version: data.version,
        scores: Object.fromEntries(data.components.map((item) => [item.id, scores[item.id] === '' ? null : Number(scores[item.id])])),
        comments, suggestions: suggestions.map(({ id, resolution, editedText }) => ({ id, resolution, editedText })), markReviewed,
        confirmedComponentIds, feedbackConfirmed,
      })
      acceptData(next)
      setNotice(markReviewed ? 'Đã duyệt. Bài nộp sẵn sàng công bố.' : 'Đã lưu thay đổi.')
    } catch (err) {
      setError(err.status === 409 ? 'Bài nộp đã thay đổi. Hãy sao chép phần đang sửa rồi tải lại để tránh ghi đè.' : err.status === 400 ? 'Dữ liệu chưa hợp lệ. Kiểm tra điểm, nhận xét và các gợi ý cần duyệt.' : 'Không lưu được thay đổi. Nội dung đang sửa vẫn được giữ lại.')
    } finally { setBusy(false) }
  }
  async function publish() {
    const invalid = data.components.find((item) => scores[item.id] !== '' && (!Number.isFinite(Number(scores[item.id])) || Number(scores[item.id]) < 0 || Number(scores[item.id]) > Number(item.maxScore)))
    if (invalid) {
      setError(invalid.label + " needs a valid score before release.")
      requestAnimationFrame(() => { const target = document.getElementById("release-item-" + invalid.id); target?.focus({ preventScroll: true }); target?.scrollIntoView({ behavior: "smooth", block: "center" }) })
      return
    }
    setBusy(true); setError(''); setNotice('')
    try {
      const saved = await submissionsApi.saveWorkspace(classId, assignmentId, attemptId, {
        version: data.version,
        scores: Object.fromEntries(data.components.map((item) => [item.id, scores[item.id] === '' ? null : Number(scores[item.id])])),
        comments, suggestions: suggestions.map(({ id, resolution, editedText }) => ({ id, resolution, editedText })),
        markReviewed: false, confirmedComponentIds, feedbackConfirmed,
      })
      acceptData(saved)
      await submissionsApi.releaseExamResult(classId, assignmentId, attemptId)
      setData((prev) => ({ ...prev, reviewStatus: 'sent' }))
      setCorrectionMode(false)
      setNotice('Results released and visible to the student.')
    } catch (err) {
      setError(err.firstIncompleteId ? err.message : err.status === 409 ? err.message : 'Could not release this result. Please try again.')
      if (err.firstIncompleteId) {
        const target = document.getElementById("release-item-" + err.firstIncompleteId)
        requestAnimationFrame(() => { target?.focus({ preventScroll: true }); target?.scrollIntoView({ behavior: "smooth", block: "center" }) })
      }
    } finally { setBusy(false) }
  }
  async function saveCorrection() {
    setBusy(true); setError(''); setNotice('')
    try {
      const next = await submissionsApi.correctReleasedWorkspace(classId, assignmentId, attemptId, {
        version: data.version,
        scores: Object.fromEntries(data.components.map((item) => [item.id, scores[item.id] === '' ? null : Number(scores[item.id])])),
        comments, suggestions: suggestions.map(({ id, resolution, editedText }) => ({ id, resolution, editedText })),
        markReviewed: false, confirmedComponentIds, feedbackConfirmed,
        correctionReason,
      })
      acceptData(next); setCorrectionMode(false); setCorrectionReason(''); setNotice('Correction saved and visible to the student.')
    } catch (err) { setError(err.message || 'Could not save the correction.') } finally { setBusy(false) }
  }  function addComment(event) {
    event.preventDefault()
    const text = commentText.trim()
    if (!selected || !text) return
    setComments((prev) => editingComment ? prev.map((item) => item.id === editingComment ? { ...item, text } : item) : [...prev, { id: crypto.randomUUID(), sentenceId: selected, text }])
    setFeedbackConfirmed(true)
    setCommentText(''); setEditingComment(null); setDirty(true); setNotice('Nhận xét đã thêm vào bản nháp. Nhấn Lưu nháp để lưu.')
  }
  async function toggleAudit() {
    if (auditOpen) { setAuditOpen(false); return }
    setAuditLoading(true)
    try {
      const audit = await submissionsApi.getReviewAudit(classId, assignmentId, attemptId)
      setAuditEntries((audit.entries || []).filter((entry) => entry.reason))
      setAuditOpen(true)
    } catch (failure) { setError(failure.message || 'Could not load the audit trail.') }
    finally { setAuditLoading(false) }
  }
  function addGeneralFeedback(event) {
    event.preventDefault()
    const text = generalFeedbackText.trim()
    if (!text) return
    setComments((prev) => editingGeneralComment
      ? prev.map((item) => item.id === editingGeneralComment ? { ...item, text } : item)
      : [...prev, { id: crypto.randomUUID(), sentenceId: null, text }])
    setGeneralFeedbackText('')
    setEditingGeneralComment(null)
    setGeneralFeedbackOpen(false)
    setFeedbackConfirmed(true)
    setDirty(true)
    setNotice('Đã thêm nhận xét chung vào bản nháp.')
  }
  function removeComment(commentId) {
    const next = comments.filter((item) => item.id !== commentId)
    setComments(next)
    if (editingGeneralComment === commentId) {
      setEditingGeneralComment(null)
      setGeneralFeedbackText('')
    }
    if (!suggestions.length) setFeedbackConfirmed(next.length > 0)
    setDirty(true)
  }
  function resolve(id, resolution, editedText) {
    setSuggestions((prev) => prev.map((item) => item.id === id ? { ...item, resolution, editedText: editedText ?? item.editedText } : item))
    setDirty(true)
  }
  if (!data) return <section className="review-message" aria-busy={!error}>{error ? <><p role="alert">{error}</p><WiseFiButton onClick={() => setReload((n) => n + 1)}>Thử lại</WiseFiButton></> : <p role="status">Đang tải bài nộp…</p>}</section>
  return <div className="submission-review">
    <header className="review-context">
      <WiseFiButton variant="outline" onClick={() => { if (!dirty || window.confirm('Bạn có thay đổi chưa lưu. Rời trang?')) onBack() }}>← Danh sách bài nộp</WiseFiButton>
      <strong>{data.studentName}</strong><span>{data.submittedAt ? new Date(data.submittedAt).toLocaleString('vi-VN') : ''}</span>
    </header>
    {error && <div className="review-error" role="alert">{error} <button type="button" onClick={() => { if (!dirty || window.confirm('Tải lại sẽ bỏ thay đổi chưa lưu. Tiếp tục?')) setReload((n) => n + 1) }}>Tải lại</button></div>}
    {notice && <p role="status" className="review-notice">{notice}</p>}
    <div className="review-columns">
      <section className="review-card" aria-label="Bài làm gốc">
        <div className="review-heading"><div><h1>Bài làm của học sinh</h1><p>{data.assignmentTitle}</p></div><div className="review-badges"><WiseFiBadge tone="amber">{STATUS[data.reviewStatus] || data.reviewStatus}</WiseFiBadge>{data.proctorAlertCount > 0 && <WiseFiBadge tone="red">{data.proctorAlertCount} cảnh báo giám sát</WiseFiBadge>}</div></div>
        {writtenAnswers.filter((answer) => activeAnswer === 'all' || activeAnswer === answer.id).map((answer) => {
          const answerIndex = data.answers.findIndex((item) => item.id === answer.id)
          const answerComponents = data.components.filter((item) =>
            item.id === answer.id || item.id.startsWith(`${answer.id}:criterion:`))
          const answerIncomplete = answerComponents.some((item) => scores[item.id] === '')
          const answerScore = answerIncomplete ? null : answerComponents.reduce((sum, item) => sum + Number(scores[item.id]), 0)
          const answerMaxScore = answerComponents.reduce((sum, item) => sum + Number(item.maxScore), 0)
          const result = ANSWER_STATUS[answer.status] || ANSWER_STATUS.review
          const writtenResponse = ['ESSAY', 'SENTENCE_REWRITE', 'WORD_ORDER'].includes(answer.type)
          const wordCount = answer.text?.trim() ? answer.text.trim().split(/\s+/).length : 0
          return <article key={answer.id} className="review-answer">
          <div className="review-answer-summary">
            <div><h2>Câu {answerIndex + 1}</h2><p>{answer.section || 'Bài thi'} · {answer.topic || 'Chủ điểm khác'}</p>{writtenResponse && <small>{RESPONSE_TYPE[answer.type] || 'Câu trả lời tự luận'}{wordCount > 0 ? ` · ${wordCount} từ` : ''}</small>}</div>
            <div className="review-answer-result"><WiseFiBadge tone={result.tone}>{result.label}</WiseFiBadge><strong>Điểm: {displayScore(answerScore)} / {displayScore(answerMaxScore)}</strong></div>
          </div>
          <div className="review-prompt"><strong>Đề bài</strong><p>{answer.prompt}</p></div>
          <div className="review-original"><div className="review-original-heading"><strong className="review-answer-label">Đáp án học sinh</strong><span>Chọn câu trả lời để thêm nhận xét riêng</span></div>{answer.sentences.length ? answer.sentences.map((sentence) => {
            const linked = suggestions.filter((item) => item.sentenceId === sentence.id)
            return <div key={sentence.id} className="review-sentence-wrap"><button type="button" className={`review-sentence ${selected === sentence.id ? 'selected' : ''} ${linked.some((item) => item.resolution === 'pending') ? 'flagged' : ''}`} onClick={() => { setSelected(sentence.id); setEditingComment(null); setCommentText('') }} aria-pressed={selected === sentence.id} aria-label={`${selected === sentence.id ? 'Đang chọn để nhận xét' : 'Chọn để nhận xét'}, câu ${sentence.number}: ${sentence.text}`}><span className="review-number">{sentence.number}</span><span className="review-sentence-text">{sentence.text}</span><span className="review-sentence-action">{selected === sentence.id ? 'Đang chọn' : 'Thêm nhận xét'}</span></button>
              {linked.map((item) => <p className="review-annotation" key={item.id}>{item.topic}: {item.observation}</p>)}
              {comments.filter((item) => item.sentenceId === sentence.id).map((item) => <div className="review-comment" key={item.id}><p>{item.text}</p>{!readOnly && <div><button type="button" disabled={busy} onClick={() => { setSelected(sentence.id); setCommentText(item.text); setEditingComment(item.id) }}>Sửa</button><button type="button" disabled={busy} onClick={() => removeComment(item.id)}>Xóa</button></div>}</div>)}
            </div>
          }) : <p>{answer.text || 'Bài làm trống.'}</p>}</div>
        </article>})}
        {writtenAnswers.length === 0 && <p className="review-message">Không có câu Writing cần chấm lại. Các câu trắc nghiệm được chấm tự động.</p>}
        {selected && !readOnly && <form className="review-comment-editor" onSubmit={addComment}><label htmlFor="sentence-comment">{editingComment ? 'Sửa nhận xét câu đã chọn' : 'Nhận xét câu đã chọn'}</label><textarea id="sentence-comment" value={commentText} onChange={(event) => setCommentText(event.target.value)} maxLength={2000} required rows={3} disabled={busy} /><WiseFiButton type="submit" disabled={busy || !commentText.trim()}>{editingComment ? 'Cập nhật nhận xét' : 'Thêm nhận xét'}</WiseFiButton></form>}
      </section>
      <section className="review-card review-ai" aria-label="Kết quả AI và đánh giá giáo viên">
        <div className="review-heading"><div><h2>Điểm theo tiêu chí</h2><p className="review-structure-hint">{activeAnswer === 'all' ? 'Chỉ hiển thị câu Writing · chọn câu để xem bài làm' : `Tiêu chí của câu ${data.answers.findIndex((answer) => answer.id === activeAnswer) + 1}`}</p></div><div className="review-criteria-toolbar">{activeAnswer !== 'all' && <WiseFiButton variant="outline" onClick={() => { setActiveAnswer('all'); setSelected(null); setEditingComment(null); setCommentText('') }}>Tất cả câu Writing</WiseFiButton>}<WiseFiBadge tone="blue">{activeAnswer === 'all' ? 'Tổng Writing' : 'Câu này'}: {displayScore(visibleTotal)} / {displayScore(visibleMaxTotal)}</WiseFiBadge></div></div>
        {data.legacyTeacherScore != null && data.version === 0 && <p role="note">Tổng điểm giáo viên đã lưu trước đây: {displayScore(data.legacyTeacherScore)}. Điểm từng tiêu chí của lần duyệt cũ không có trong dữ liệu.</p>}
        <div className="review-criteria">
          {criteriaSections.map((section) => {
            const sectionItems = section.groups.flatMap((group) => group.items)
            const sectionIds = sectionItems.map(({ item }) => item.id)
            const sectionQuestionCount = new Set(sectionItems.map(({ answer }) => answer?.id).filter(Boolean)).size
            const allConfirmed = sectionItems.every(({ item }) => confirmedComponentIds.includes(item.id))
            const canConfirm = sectionItems.length > 0 && sectionItems.every(({ item }) => {
              const value = scores[item.id]
              return value !== '' && Number.isFinite(Number(value)) && Number(value) >= 0 && Number(value) <= Number(item.maxScore)
            })
            return <section className="review-criteria-group" key={section.section}>
            <header className="review-criteria-section-header">
              <strong>{section.section}</strong>
              <div className="review-criteria-section-actions">
                <small>{sectionQuestionCount} câu · {sectionItems.filter(({ item }) => confirmedComponentIds.includes(item.id)).length}/{sectionItems.length} điểm đã xác nhận</small>
                <button className={allConfirmed ? 'is-confirmed' : ''} type="button" disabled={readOnly || busy || !canConfirm} aria-pressed={allConfirmed} onClick={() => { setConfirmedComponentIds((prev) => allConfirmed ? prev.filter((id) => !sectionIds.includes(id)) : [...new Set([...prev, ...sectionIds])]); setDirty(true) }}>{allConfirmed ? 'Bỏ xác nhận phần' : 'Xác nhận tất cả điểm'}</button>
              </div>
            </header>
            {section.groups.map((group) => <div className="review-criteria-topic" key={group.topic}><h3>{group.topic}</h3>
            {group.items.map(({ item, answer, answerIndex }) => {
              const rubricCriterion = item.id.includes(':criterion:')
              return <div className="review-criterion" tabIndex="-1" id={`release-item-${item.id}`} key={item.id}>
                <button type="button" className="review-select-answer" aria-pressed={activeAnswer === answer?.id} onClick={() => { if (!answer) return; setActiveAnswer(answer.id); setSelected(null); setEditingComment(null); setCommentText('') }}>
                  <strong>{rubricCriterion ? item.label : `Câu ${answerIndex + 1}`}</strong>
                  {!rubricCriterion && answer?.prompt && <span className="review-criterion-prompt">{answer.prompt}</span>}
                  <span>Điểm AI: {displayScore(item.aiScore)} / {displayScore(item.maxScore)}</span>
                  <small>{activeAnswer === answer?.id ? 'Đang xem bài làm' : 'Chọn để xem bài làm'}</small>
                </button>
                <div className="review-score-controls"><input id={`score-${item.id}`} type="number" min="0" max={item.maxScore} step="0.001" value={scores[item.id] ?? ''} disabled={readOnly || busy || !item.editable} onChange={(event) => { setScores((prev) => ({ ...prev, [item.id]: event.target.value })); setConfirmedComponentIds((prev) => prev.filter((id) => id !== item.id)); setDirty(true) }} aria-invalid={scores[item.id] !== '' && (Number(scores[item.id]) < 0 || Number(scores[item.id]) > item.maxScore)} /><span> / {displayScore(item.maxScore)}</span><label className="review-confirm-score"><input type="checkbox" checked={confirmedComponentIds.includes(item.id)} disabled={readOnly || busy || scores[item.id] === '' || invalidScore} onChange={(event) => { setConfirmedComponentIds((prev) => event.target.checked ? [...prev, item.id] : prev.filter((id) => id !== item.id)); setDirty(true) }} /> Xác nhận điểm</label></div>
              </div>
            })}
            </div>)}
          </section>
          })}
          {!criteriaSections.length && <p className="review-message">Câu này chưa có tiêu chí chấm.</p>}
        </div>
        {invalidScore && <p className="review-error" role="alert">Điểm phải từ 0 đến điểm tối đa của tiêu chí.</p>}
        <div className="review-heading review-section-heading"><h2>Gợi ý sửa lỗi</h2><WiseFiBadge tone={pending ? 'amber' : 'green'}>{pending ? `${pending} cần duyệt` : 'Đã xử lý'}</WiseFiBadge></div>
        {!suggestions.length && <div id="release-item-feedback-empty" tabIndex="-1"><p>AI chưa tạo được gợi ý cho bài này.</p>{comments.length === 0 ? <label><input type="checkbox" checked={feedbackConfirmed} disabled={readOnly || busy} onChange={(event) => { setFeedbackConfirmed(event.target.checked); setDirty(true) }} /> Xác nhận để trống phần feedback</label> : <p role="status">Nhận xét của giáo viên sẽ thay cho gợi ý AI.</p>}</div>}
        {suggestions.map((item) => <article className="review-suggestion" tabIndex="-1" id={`release-item-suggestion:${item.id}`} key={item.id}><div className="review-heading"><WiseFiBadge tone={item.resolution === 'pending' ? 'amber' : 'green'}>{item.topic}</WiseFiBadge><small>{({ pending: 'Cần giáo viên duyệt', accepted: 'Chấp nhận', edited: 'Đã chỉnh sửa', rejected: 'Bỏ qua' })[item.resolution]}</small></div><blockquote>{item.observation}</blockquote><strong>Đề xuất từ AI</strong><p>{item.recommendation}</p>{item.resolution === 'edited' && <label className="review-edit-suggestion">Nội dung giáo viên chỉnh sửa<textarea rows={3} maxLength={2000} value={item.editedText || ''} disabled={readOnly || busy} onChange={(event) => resolve(item.id, 'edited', event.target.value)} /></label>}{!readOnly && <div className="review-actions"><WiseFiButton disabled={busy} variant="soft" onClick={() => resolve(item.id, 'accepted')}>Chấp nhận gợi ý</WiseFiButton><WiseFiButton disabled={busy} variant="outline" onClick={() => resolve(item.id, 'edited', item.editedText || item.recommendation)}>{item.resolution === 'edited' ? 'Tiếp tục chỉnh sửa' : 'Chỉnh sửa gợi ý AI'}</WiseFiButton><WiseFiButton disabled={busy} variant="outline" onClick={() => resolve(item.id, 'rejected')}>Bỏ qua</WiseFiButton></div>}</article>)}
        <section className="review-general-feedback" aria-label="Nhận xét chung của giáo viên">
          <div className="review-general-feedback-heading"><div><h3>Nhận xét chung của giáo viên</h3><p>Có thể bổ sung nhận xét ngoài các gợi ý của AI.</p></div>{!readOnly && <WiseFiButton variant="primary" disabled={busy} onClick={() => { setEditingGeneralComment(null); setGeneralFeedbackText(''); setGeneralFeedbackOpen((open) => !open) }}>{generalFeedbackOpen ? 'Đóng biểu mẫu' : '＋ Bổ sung nhận xét'}</WiseFiButton>}</div>
          {generalComments.map((item) => <article className="review-general-comment" key={item.id}>
            <p>{item.text}</p>
            {!readOnly && <div className="review-actions"><WiseFiButton variant="outline" disabled={busy} onClick={() => { setGeneralFeedbackText(item.text); setEditingGeneralComment(item.id); setGeneralFeedbackOpen(true) }}>Chỉnh sửa nhận xét</WiseFiButton><WiseFiButton variant="outline" disabled={busy} onClick={() => removeComment(item.id)}>Xóa</WiseFiButton></div>}
          </article>)}
          {!readOnly && generalFeedbackOpen && <form onSubmit={addGeneralFeedback}>
            <label htmlFor="general-review-comment">{editingGeneralComment ? 'Chỉnh sửa nhận xét chung' : 'Nhận xét bổ sung'}</label>
            <textarea id="general-review-comment" value={generalFeedbackText} onChange={(event) => setGeneralFeedbackText(event.target.value)} maxLength={4000} rows={3} disabled={busy} />
            <div className="review-actions"><WiseFiButton type="submit" variant="primary" disabled={busy || !generalFeedbackText.trim()}>{editingGeneralComment ? 'Lưu chỉnh sửa' : 'Thêm nhận xét'}</WiseFiButton><WiseFiButton type="button" variant="outline" disabled={busy} onClick={() => { setGeneralFeedbackOpen(false); setGeneralFeedbackText(''); setEditingGeneralComment(null) }}>Hủy</WiseFiButton></div>
          </form>}
          <small>Nhận xét sẽ được lưu cùng kết quả và hiển thị cho học sinh sau khi phát hành.</small>
        </section>
        <footer className="review-footer">
          {data.reviewStatus === 'sent' && !correctionMode ? <><p>Result released.</p><div className="review-actions"><WiseFiButton variant="outline" disabled={auditLoading} onClick={toggleAudit}>{auditLoading ? 'Loading audit…' : auditOpen ? 'Hide correction history' : 'View correction history'}</WiseFiButton><WiseFiButton variant="outline" onClick={() => { setCorrectionMode(true); setCorrectionReason(''); setDirty(false) }}>Edit Scores</WiseFiButton></div></> : data.mode !== 'exam' ? <p>Practice results are read-only.</p> : <>
            <p>{correctionMode ? 'Corrections are audited and keep the result released.' : dirty ? 'Unsaved changes.' : 'Changes are saved.'}</p>
            {correctionMode && <label className="review-correction-reason">Reason for correction<textarea value={correctionReason} onChange={(event) => setCorrectionReason(event.target.value)} maxLength={1000} rows={2} required disabled={busy} /></label>}
            {auditOpen && <section className="review-audit-history" aria-label="Correction audit history"><h3>Correction history</h3>{auditEntries.length ? auditEntries.map((entry) => <article key={entry.id}><p><strong>{entry.target}</strong> · {new Date(entry.changedAt).toLocaleString()}</p><p>{entry.beforeValue == null ? '—' : JSON.stringify(entry.beforeValue)} → {entry.afterValue == null ? '—' : JSON.stringify(entry.afterValue)}</p>{entry.reason && <p>Reason: {entry.reason}</p>}<small>Teacher ID: {entry.teacherId} · Revision {entry.revision}</small></article>) : <p>No audit entries were recorded.</p>}</section>}
            <div className="review-actions">
              {correctionMode ? <><WiseFiButton variant="outline" disabled={busy} onClick={() => { setCorrectionMode(false); setCorrectionReason(''); setReload((n) => n + 1) }}>Cancel correction</WiseFiButton><WiseFiButton variant="primary" disabled={busy || invalidScore || incomplete || !correctionReason.trim()} onClick={saveCorrection}>Save correction</WiseFiButton></> : <><WiseFiButton variant="outline" disabled={busy || invalidScore} onClick={() => save(false)}>{busy ? 'Saving…' : 'Save draft'}</WiseFiButton><WiseFiButton variant="primary" disabled={busy} onClick={publish}>{busy ? 'Checking…' : 'Approve & Release'}</WiseFiButton></>}
            </div>
            {pending > 0 && <small>Resolve every AI feedback suggestion before release.</small>}
          </>}
        </footer>
      </section>
    </div>
  </div>
}
