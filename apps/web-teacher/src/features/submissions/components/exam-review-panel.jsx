import { useEffect, useState } from 'react'
import { AssessmentFeedback } from '@wisefi/ui/components/assessment-feedback'
import { WiseFiButton } from '../../dashboard/components/wisefi-primitives.jsx'
import { submissionsApi } from '../api/submissions-api.js'

const ANSWER_STATUS = { correct: 'Đúng', incorrect: 'Sai', blank: 'Bỏ trống', review: 'Cần xem lại' }

export function ExamReviewPanel({ classId, assignmentId, attemptId, isExam, onChanged }) {
  const [review, setReview] = useState(null)
  const [editedScore, setEditedScore] = useState(null)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [refresh, setRefresh] = useState(0)

  useEffect(() => {
    const controller = new AbortController()
    const load = () => submissionsApi.getExamReview(classId, assignmentId, attemptId, controller.signal)
      .then(setReview)
      .catch(() => {
        if (!controller.signal.aborted) setError('Không tải được bài nộp. Vui lòng thử lại.')
      })
    load()
    return () => controller.abort()
  }, [classId, assignmentId, attemptId, refresh])

  const waiting = review?.reviewStatus === 'ai_processing' || review?.automaticResult?.analysisStatus === 'queued'
  useEffect(() => {
    if (!waiting) return undefined
    const timer = window.setInterval(() => setRefresh((value) => value + 1), 5000)
    return () => window.clearInterval(timer)
  }, [waiting])

  const score = editedScore ?? review?.teacherScore ?? review?.aiDraftScore ?? ''

  async function saveResult(publish) {
    setBusy(true)
    setError('')
    try {
      if (publish) {
        await submissionsApi.releaseExamResult(classId, assignmentId, attemptId)
      } else {
        await submissionsApi.approveExamResult(classId, assignmentId, attemptId, Number(score))
      }
      setEditedScore(null)
      setRefresh((value) => value + 1)
      onChanged()
    } catch {
      setError('Không lưu được thay đổi. Hãy tải lại bài nộp và thử lại.')
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="col-span-full space-y-4 border-t border-slate-200 pt-4">
      {error && (
        <div className="flex flex-wrap items-center gap-2 text-sm text-red-700">
          <p role="alert">{error}</p>
          <WiseFiButton variant="outline" onClick={() => {
            setError('')
            setRefresh((value) => value + 1)
          }}>Tải lại</WiseFiButton>
        </div>
      )}
      {!review && !error && <p role="status" className="text-sm">Đang tải bài nộp…</p>}
      {review && (
        <>
          {review.writingCriteria?.length > 0 && (
            <section className="space-y-2 rounded-lg border border-slate-200 p-3 text-sm">
              <h3 className="font-semibold">Tiêu chí chấm bài viết</h3>
              <ul className="list-disc space-y-1 pl-5">
                {review.writingCriteria.map((criterion, index) => <li key={index}>{criterion}</li>)}
              </ul>
            </section>
          )}
          {review.automaticResult && <AssessmentFeedback result={review.automaticResult} />}
          <details className="rounded-lg border border-slate-200 p-3">
            <summary className="cursor-pointer text-sm font-semibold">Đối chiếu bài làm và đáp án</summary>
            <ol className="mt-3 space-y-3">
              {review.answers.map((item, index) => (
                <li key={index} className="space-y-1 border-t border-slate-200 pt-3 text-sm">
                  <p className="whitespace-pre-wrap font-medium">{index + 1}. {item.prompt}</p>
                  {item.status && <p className="text-slate-600">{ANSWER_STATUS[item.status]}</p>}
                  <p className="whitespace-pre-wrap break-words"><strong>Học sinh trả lời </strong>{item.answer || 'Bỏ trống'}</p>
                  {item.expectedAnswer && <p className="whitespace-pre-wrap break-words text-emerald-800"><strong>Đáp án đúng </strong>{item.expectedAnswer}</p>}
                </li>
              ))}
            </ol>
          </details>
          {review.aiDraftScore != null && <p className="text-sm">Điểm đề xuất <strong>{review.aiDraftScore}/10</strong></p>}
          {!isExam ? null : review.reviewStatus === 'sent' ? (
            <p className="text-sm font-semibold text-emerald-800">Đã công bố{review.teacherScore != null && ` · ${review.teacherScore}/10`}</p>
          ) : review.reviewStatus === 'ai_processing' ? (
            <p className="text-sm">Bài nộp đang chờ có bản chấm.</p>
          ) : (
            <form className="flex flex-wrap items-end gap-3" onSubmit={(event) => {
              event.preventDefault()
              saveResult(false)
            }}>
              <label className="grid gap-1 text-sm font-semibold">
                Điểm giáo viên (0–10)
                <input className="w-28 rounded-lg border border-slate-300 px-3 py-2" type="number" min="0" max="10"
                  step="0.1" required value={score} onChange={(event) => setEditedScore(event.target.value)} />
              </label>
              <WiseFiButton type="submit" variant="primary" disabled={busy}>Duyệt điểm</WiseFiButton>
              {review.reviewStatus === 'approved' && (
                <WiseFiButton type="button" variant="outline" disabled={busy || editedScore != null}
                  onClick={() => saveResult(true)}>Công bố kết quả</WiseFiButton>
              )}
            </form>
          )}
        </>
      )}
    </div>
  )
}
