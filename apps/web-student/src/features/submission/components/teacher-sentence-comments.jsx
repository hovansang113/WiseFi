import { useEffect, useState } from 'react'
import { submissionApi } from '../api/submission-api.js'

export function TeacherSentenceComments({ assignmentId }) {
  const [data, setData] = useState(null)
  const [error, setError] = useState(false)
  const [retry, setRetry] = useState(0)
  useEffect(() => {
    const controller = new AbortController()
    setData(null); setError(false)
    submissionApi.getReviewComments(assignmentId, controller.signal).then((value) => {
      if (!controller.signal.aborted) setData(value)
    }).catch(() => { if (!controller.signal.aborted) setError(true) })
    return () => controller.abort()
  }, [assignmentId, retry])
  if (error) return <div role="alert" className="rounded-lg border border-red-200 p-4 text-sm">Không tải được nhận xét giáo viên. <button className="underline" type="button" onClick={() => setRetry((value) => value + 1)}>Thử lại</button></div>
  if (!data) return <p role="status" className="text-sm">Đang tải nhận xét giáo viên…</p>
  if (!data.comments?.length) return null
  const generalComments = data.comments.filter((item) => !item.sentenceId)
  return <section className="space-y-4 rounded-xl border border-[var(--color-border-default)] p-4" aria-label="Nhận xét giáo viên theo câu">
    <h2 className="font-semibold">Nhận xét của giáo viên</h2>
    {generalComments.length > 0 && <div className="space-y-2 rounded-lg bg-[var(--color-bg-student-soft)] p-3">
      <h3 className="text-sm font-semibold">Nhận xét chung</h3>
      {generalComments.map((item) => <p key={item.id} className="whitespace-pre-wrap break-words text-sm">{item.text}</p>)}
    </div>}
    {data.answers.map((answer) => <article key={answer.id} className="space-y-3"><h3 className="whitespace-pre-wrap text-sm font-medium">{answer.prompt}</h3>
      {answer.sentences.map((sentence) => <div key={sentence.id} className="space-y-2"><p className="whitespace-pre-wrap break-words text-sm"><span className="mr-2 text-[var(--color-text-secondary)]">{sentence.number}.</span>{sentence.text}</p>{data.comments.filter((item) => item.sentenceId === sentence.id).map((item) => <p key={item.id} className="ml-5 whitespace-pre-wrap break-words rounded-lg bg-[var(--color-bg-student-soft)] p-3 text-sm">{item.text}</p>)}</div>)}
    </article>)}
  </section>
}
