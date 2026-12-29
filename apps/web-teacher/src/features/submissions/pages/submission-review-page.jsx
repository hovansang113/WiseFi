import { useEffect, useState } from 'react'
import { useBlocker } from 'react-router'
import { WiseFiBadge, WiseFiButton } from '../../dashboard/components/wisefi-primitives.jsx'
import { submissionsApi } from '../api/submissions-api.js'
import './submission-review-page.css'

const STATUS = { pending_review: 'Chờ duyệt', approved: 'Đã duyệt', sent: 'Đã công bố', ai_processing: 'Đang xử lý AI' }
const displayScore = (value) => value == null ? '—' : Number(value).toLocaleString('vi-VN', { maximumFractionDigits: 3 })

export function SubmissionReviewPage({ classId, assignmentId, attemptId, onBack, onAssignmentLoaded }) {
  const [data, setData] = useState(null)
  const [scores, setScores] = useState({})
  const [comments, setComments] = useState([])
  const [suggestions, setSuggestions] = useState([])
  const [selected, setSelected] = useState(null)
  const [commentText, setCommentText] = useState('')
  const [editingComment, setEditingComment] = useState(null)
  const [activeAnswer, setActiveAnswer] = useState('all')
  const [busy, setBusy] = useState(false)
  const [dirty, setDirty] = useState(false)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [reload, setReload] = useState(0)
  const blocker = useBlocker(dirty && !busy)

  useEffect(() => {
    if (blocker.state === 'blocked' && window.confirm('Bạn có thay đổi chưa lưu. Rời trang?')) {
      blocker.proceed()
    } else if (blocker.state === 'blocked') {
      blocker.reset()
    }
  }, [blocker])

  function acceptData(next) {
    setData(next)
    setScores(Object.fromEntries(next.components.map((item) => [item.id, item.score ?? item.aiScore ?? ''])))
    setComments(next.comments || [])
    setSuggestions(next.suggestions || [])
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

  const readOnly = data?.reviewStatus === 'sent' || data?.mode !== 'exam'
  const invalidScore = data?.components.some((item) => scores[item.id] !== '' && (!Number.isFinite(Number(scores[item.id])) || Number(scores[item.id]) < 0 || Number(scores[item.id]) > Number(item.maxScore)))
  const incomplete = data?.components.some((item) => scores[item.id] === '')
  const total = incomplete || invalidScore ? null : data?.components.reduce((sum, item) => sum + Number(scores[item.id]), 0)
  const maxTotal = data?.components.reduce((sum, item) => sum + Number(item.maxScore), 0)
  const pending = suggestions.filter((item) => item.resolution === 'pending').length

  async function save(markReviewed = false) {
    if (invalidScore) { setError('Điểm phải nằm trong khoảng từ 0 đến điểm tối đa của tiêu chí.'); return }
    setBusy(true); setError(''); setNotice('')
    try {
      const next = await submissionsApi.saveWorkspace(classId, assignmentId, attemptId, {
        version: data.version,
        scores: Object.fromEntries(Object.entries(scores).filter(([, value]) => value !== '').map(([key, value]) => [key, Number(value)])),
        comments, suggestions: suggestions.map(({ id, resolution, editedText }) => ({ id, resolution, editedText })), markReviewed,
      })
      acceptData(next)
      setNotice(markReviewed ? 'Đã duyệt. Bài nộp sẵn sàng công bố.' : 'Đã lưu thay đổi.')
    } catch (err) {
      setError(err.status === 409 ? 'Bài nộp đã thay đổi. Hãy sao chép phần đang sửa rồi tải lại để tránh ghi đè.' : err.status === 400 ? 'Dữ liệu chưa hợp lệ. Kiểm tra điểm, nhận xét và các gợi ý cần duyệt.' : 'Không lưu được thay đổi. Nội dung đang sửa vẫn được giữ lại.')
    } finally { setBusy(false) }
  }
  async function publish() {
    setBusy(true); setError('')
    try {
      await submissionsApi.releaseExamResult(classId, assignmentId, attemptId)
      setData((prev) => ({ ...prev, reviewStatus: 'sent' }))
      setNotice('Đã công bố kết quả cho học sinh.')
    } catch { setError('Không công bố được kết quả. Vui lòng thử lại.') } finally { setBusy(false) }
  }
  function addComment(event) {
    event.preventDefault()
    const text = commentText.trim()
    if (!selected || !text) return
    setComments((prev) => editingComment ? prev.map((item) => item.id === editingComment ? { ...item, text } : item) : [...prev, { id: crypto.randomUUID(), sentenceId: selected, text }])
    setCommentText(''); setEditingComment(null); setDirty(true); setNotice('Nhận xét đã thêm vào bản nháp. Nhấn Lưu nháp để lưu.')
  }
  function resolve(id, resolution, editedText) {
    setSuggestions((prev) => prev.map((item) => item.id === id ? { ...item, resolution, editedText: editedText ?? item.editedText } : item))
    setDirty(true)
  }
  if (!data) return <section className="review-message" aria-busy={!error}>{error ? <><p role="alert">{error}</p><WiseFiButton onClick={() => setReload((n) => n + 1)}>Thử lại</WiseFiButton></> : <p role="status">Đang tải bài nộp…</p>}</section>
  return <div className="submission-review">
    <nav className="review-tabs" aria-label="Chọn câu trả lời">
      <button type="button" aria-pressed={activeAnswer === 'all'} onClick={() => setActiveAnswer('all')}>Tất cả · {displayScore(total)}/{displayScore(maxTotal)}</button>
      {data.answers.map((answer, index) => <button key={answer.id} type="button" aria-pressed={activeAnswer === answer.id} onClick={() => setActiveAnswer(answer.id)}>Câu {index + 1}</button>)}
    </nav>
    <header className="review-context">
      <WiseFiButton variant="outline" onClick={() => { if (!dirty || window.confirm('Bạn có thay đổi chưa lưu. Rời trang?')) onBack() }}>← Danh sách bài nộp</WiseFiButton>
      <strong>{data.studentName}</strong><span>{data.submittedAt ? new Date(data.submittedAt).toLocaleString('vi-VN') : ''}</span>
    </header>
    {error && <div className="review-error" role="alert">{error} <button type="button" onClick={() => { if (!dirty || window.confirm('Tải lại sẽ bỏ thay đổi chưa lưu. Tiếp tục?')) setReload((n) => n + 1) }}>Tải lại</button></div>}
    {notice && <p role="status" className="review-notice">{notice}</p>}
    <div className="review-columns">
      <section className="review-card" aria-label="Bài làm gốc">
        <div className="review-heading"><div><h1>Bài làm của học sinh</h1><p>{data.assignmentTitle}</p></div><div className="review-badges"><WiseFiBadge tone="amber">{STATUS[data.reviewStatus] || data.reviewStatus}</WiseFiBadge>{data.proctorAlertCount > 0 && <WiseFiBadge tone="red">{data.proctorAlertCount} cảnh báo giám sát</WiseFiBadge>}</div></div>
        {data.answers.filter((answer) => activeAnswer === 'all' || activeAnswer === answer.id).map((answer, index) => <article key={answer.id} className="review-answer">
          <div className="review-prompt"><strong>Đề bài {activeAnswer === 'all' ? index + 1 : ''}</strong><p>{answer.prompt}</p></div>
          <div className="review-original">{answer.sentences.length ? answer.sentences.map((sentence) => {
            const linked = suggestions.filter((item) => item.sentenceId === sentence.id)
            return <div key={sentence.id} className="review-sentence-wrap"><button type="button" className={`review-sentence ${selected === sentence.id ? 'selected' : ''} ${linked.some((item) => item.resolution === 'pending') ? 'flagged' : ''}`} onClick={() => { setSelected(sentence.id); setEditingComment(null); setCommentText('') }} aria-pressed={selected === sentence.id} aria-label={`Câu ${sentence.number}: ${sentence.text}`}><span className="review-number">{sentence.number}</span><span>{sentence.text}</span></button>
              {linked.map((item) => <p className="review-annotation" key={item.id}>{item.topic}: {item.observation}</p>)}
              {comments.filter((item) => item.sentenceId === sentence.id).map((item) => <div className="review-comment" key={item.id}><p>{item.text}</p>{!readOnly && <div><button type="button" disabled={busy} onClick={() => { setSelected(sentence.id); setCommentText(item.text); setEditingComment(item.id) }}>Sửa</button><button type="button" disabled={busy} onClick={() => { setComments((prev) => prev.filter((comment) => comment.id !== item.id)); setDirty(true) }}>Xóa</button></div>}</div>)}
            </div>
          }) : <p>{answer.text || 'Bài làm trống.'}</p>}</div>
        </article>)}
        {selected && !readOnly && <form className="review-comment-editor" onSubmit={addComment}><label htmlFor="sentence-comment">{editingComment ? 'Sửa nhận xét câu đã chọn' : 'Nhận xét câu đã chọn'}</label><textarea id="sentence-comment" value={commentText} onChange={(event) => setCommentText(event.target.value)} maxLength={2000} required rows={3} disabled={busy} /><WiseFiButton type="submit" disabled={busy || !commentText.trim()}>{editingComment ? 'Cập nhật nhận xét' : 'Thêm nhận xét'}</WiseFiButton></form>}
        <div className="review-topics"><strong>Chủ điểm</strong>{(data.topicAnalysis || []).map((topic, index) => <WiseFiBadge key={`${topic.label}-${index}`} tone={topic.incorrect > 0 ? 'amber' : 'green'}>{topic.label} · {topic.correct} đúng / {topic.incorrect} sai</WiseFiBadge>)}</div>
      </section>
      <section className="review-card review-ai" aria-label="Kết quả AI và đánh giá giáo viên">
        <div className="review-heading"><h2>Điểm theo tiêu chí</h2><WiseFiBadge tone="blue">Tổng: {displayScore(total)} / {displayScore(maxTotal)}</WiseFiBadge></div>
        {data.legacyTeacherScore != null && data.version === 0 && <p role="note">Tổng điểm giáo viên đã lưu trước đây: {displayScore(data.legacyTeacherScore)}. Điểm từng tiêu chí của lần duyệt cũ không có trong dữ liệu.</p>}
        <div className="review-criteria">{data.components.map((item) => <div className="review-criterion" key={item.id}><label htmlFor={`score-${item.id}`}><strong>{item.label}</strong><span>AI nháp: {displayScore(item.aiScore)} / {displayScore(item.maxScore)}</span></label><div><input id={`score-${item.id}`} type="number" min="0" max={item.maxScore} step="0.001" value={scores[item.id] ?? ''} disabled={readOnly || busy || !item.editable} onChange={(event) => { setScores((prev) => ({ ...prev, [item.id]: event.target.value })); setDirty(true) }} aria-invalid={scores[item.id] !== '' && (Number(scores[item.id]) < 0 || Number(scores[item.id]) > item.maxScore)} /><span> / {displayScore(item.maxScore)}</span></div></div>)}</div>
        {invalidScore && <p className="review-error" role="alert">Điểm phải từ 0 đến điểm tối đa của tiêu chí.</p>}
        <div className="review-heading review-section-heading"><h2>Gợi ý sửa lỗi</h2><WiseFiBadge tone={pending ? 'amber' : 'green'}>{pending ? `${pending} cần duyệt` : 'Đã xử lý'}</WiseFiBadge></div>
        {!suggestions.length && <p>Chưa có gợi ý AI cho bài nộp này.</p>}
        {suggestions.map((item) => <article className="review-suggestion" key={item.id}><div className="review-heading"><WiseFiBadge tone={item.resolution === 'pending' ? 'amber' : 'green'}>{item.topic}</WiseFiBadge><small>{({ pending: 'Cần giáo viên duyệt', accepted: 'Chấp nhận', edited: 'Đã sửa', rejected: 'Bỏ qua' })[item.resolution]}</small></div><blockquote>{item.observation}</blockquote><strong>Đề xuất sửa</strong><p>{item.recommendation}</p>{item.resolution === 'edited' && <label className="review-edit-suggestion">Nội dung chỉnh sửa<textarea rows={3} maxLength={2000} value={item.editedText || ''} disabled={readOnly || busy} onChange={(event) => resolve(item.id, 'edited', event.target.value)} /></label>}{!readOnly && <div className="review-actions"><WiseFiButton disabled={busy} variant="soft" onClick={() => resolve(item.id, 'accepted')}>Chấp nhận</WiseFiButton><WiseFiButton disabled={busy} variant="outline" onClick={() => resolve(item.id, 'edited', item.editedText || item.recommendation)}>Sửa</WiseFiButton><WiseFiButton disabled={busy} variant="outline" onClick={() => resolve(item.id, 'rejected')}>Bỏ qua</WiseFiButton></div>}</article>)}
        <footer className="review-footer">{readOnly ? <p>{data.reviewStatus === 'sent' ? 'Kết quả đã công bố.' : 'Bài ôn tập chỉ xem kết quả.'}</p> : <><p>{dirty ? 'Có thay đổi chưa lưu.' : 'Các thay đổi đã được lưu.'}</p><div className="review-actions"><WiseFiButton variant="outline" disabled={busy || invalidScore} onClick={() => save(false)}>{busy ? 'Đang lưu…' : 'Lưu nháp'}</WiseFiButton><WiseFiButton variant="primary" disabled={busy || invalidScore || incomplete || pending > 0 || !data.components.length || suggestions.some((item) => item.resolution === 'edited' && !item.editedText?.trim())} onClick={() => save(true)}>Đánh dấu đã duyệt</WiseFiButton>{data.reviewStatus === 'approved' && <WiseFiButton variant="primary" disabled={busy || dirty} onClick={publish}>Công bố kết quả</WiseFiButton>}</div>{pending > 0 && <small>Xử lý hết gợi ý cần duyệt trước khi hoàn tất.</small>}</>}</footer>
      </section>
    </div>
  </div>
}
