import { useEffect, useState } from 'react'
import { AssessmentFeedback } from '@wisefi/ui/components/assessment-feedback'
import { WiseFiButton } from '../../dashboard/components/wisefi-primitives.jsx'
import { teacherSubmissionApi } from '../api/teacher-submission-api.js'
import { ExportScoresModal } from '../../progress/components/export-scores-modal.jsx'

const formatScore = new Intl.NumberFormat('vi-VN', { maximumFractionDigits: 2 })

export function AssignmentResults({ classId, assignment, assignments, onSelectAssignment, onOpenReview }) {
  const [rows, setRows] = useState(null)
  const [error, setError] = useState(false)
  const [reload, setReload] = useState(0)
  const [exportOpen, setExportOpen] = useState(false)
  const assignmentId = assignment?.id
  const waiting = rows?.some((row) => row.gradingStatus === 'queued' ||
    ['queued', 'processing'].includes(row.automaticResult?.analysisStatus))

  useEffect(() => {
    if (!assignmentId) return undefined
    const controller = new AbortController()
    teacherSubmissionApi.getResults(classId, assignmentId, controller.signal)
      .then((data) => {
        setRows(data)
        setError(false)
      })
      .catch(() => {
        if (!controller.signal.aborted) setError(true)
      })
    return () => controller.abort()
  }, [classId, assignmentId, reload])

  useEffect(() => {
    if (!waiting) return undefined
    const timer = window.setInterval(() => setReload((value) => value + 1), 10000)
    return () => window.clearInterval(timer)
  }, [waiting])

  return (
    <section className="space-y-4 rounded-[14px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] p-4 sm:p-5">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <label className="grid min-w-0 gap-1 text-sm font-medium">
          Bài thi hoặc bài tập
          <select
            value={assignmentId ?? ''}
            onChange={(event) => onSelectAssignment(event.target.value)}
            className="rounded-lg border border-slate-300 bg-white px-3 py-2"
          >
            {!assignmentId && <option value="">Chọn bài để xem kết quả</option>}
            {assignments.map((item) => <option key={item.id} value={item.id}>{item.title}</option>)}
          </select>
        </label>
        {assignmentId && (
          <div className="flex flex-wrap items-center gap-2">
            <WiseFiButton variant="primary" onClick={onOpenReview}>
              Mở review bài nộp →
            </WiseFiButton>
            <WiseFiButton variant="outline" onClick={() => setExportOpen(true)}>
              Xuất bảng điểm
            </WiseFiButton>
            <WiseFiButton variant="outline" onClick={() => setReload((value) => value + 1)}>
              Làm mới
            </WiseFiButton>
          </div>
        )}
      </div>
      {error && <p role="alert" className="text-sm text-red-700">Không tải được kết quả. Hãy thử làm mới.</p>}
      {assignmentId && rows === null && !error && <p role="status" className="text-sm text-slate-600">Đang tải bài nộp…</p>}
      {rows?.length === 0 && <p className="text-sm text-slate-600">Chưa có học sinh nộp bài này.</p>}
      {rows?.map((row) => {
        const result = row.automaticResult
        const score = row.publishedScore ?? result?.score
        const weakTopics = result?.details.topics.filter((topic) => topic.incorrect > 0)
        return (
          <details key={row.studentId} className="rounded-lg border border-slate-200 p-3 sm:p-4">
            <summary className="cursor-pointer space-y-1 text-sm">
              <span className="font-semibold text-slate-900">{row.studentName}</span>
              {score != null && <span className="ml-3 font-semibold text-slate-800">{formatScore.format(score)}/10</span>}
              {result && <span className="ml-3 text-slate-600">{result.correctCount} đúng · {result.incorrectCount} sai · {result.blankCount} bỏ trống</span>}
              {weakTopics?.length > 0 && (
                <p className="text-amber-900">Cần cải thiện {weakTopics.map((topic) => topic.label).join(', ')}</p>
              )}
            </summary>
            <div className="mt-4 border-t border-slate-200 pt-4">
              {result ? <AssessmentFeedback result={result} /> : (
                <p className="text-sm text-slate-600">
                  {row.gradingStatus === 'failed' ? 'Chưa chấm được bài nộp này.' :
                    row.publishedScore != null ? 'Điểm đã công bố.' : 'Bài nộp đang chờ kết quả.'}
                </p>
              )}
            </div>
          </details>
        )
      })}
      <ExportScoresModal
        open={exportOpen}
        classId={classId}
        assignmentId={assignmentId}
        onClose={() => setExportOpen(false)}
      />
    </section>
  )
}
