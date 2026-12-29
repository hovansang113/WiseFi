import { useEffect, useMemo, useRef, useState } from 'react'
import { WiseFiBadge, WiseFiButton } from '../../dashboard/components/wisefi-primitives.jsx'
import { submissionApi } from '../api/submission-api.js'
import { formatAiError } from './ai-assistant-popover.jsx'
import { FormattedMessage } from './formatted-message.jsx'

const TYPE_LABELS = {
  FILL_IN_THE_BLANK: 'Điền vào chỗ trống',
  SENTENCE_REWRITE: 'Viết lại câu',
}

const EVAL_STATUS = {
  correct: { label: 'Đúng', tone: 'green' },
  partially_correct: { label: 'Đúng một phần', tone: 'amber' },
  incorrect: { label: 'Chưa đúng', tone: 'red' },
}

function draftStorageKey(assignmentId) {
  return `wisefi.aiPracticeDraft.${assignmentId}`
}

function loadDraftAnswers(assignmentId) {
  if (typeof window === 'undefined' || !assignmentId) return {}
  try {
    const raw = window.localStorage.getItem(draftStorageKey(assignmentId))
    return raw ? JSON.parse(raw) : {}
  } catch {
    return {}
  }
}

function saveDraftAnswers(assignmentId, answers) {
  if (typeof window === 'undefined' || !assignmentId) return
  try {
    window.localStorage.setItem(draftStorageKey(assignmentId), JSON.stringify(answers))
  } catch {
    // Ignore storage quota errors
  }
}

function clearDraftAnswers(assignmentId) {
  if (typeof window === 'undefined' || !assignmentId) return
  try {
    window.localStorage.removeItem(draftStorageKey(assignmentId))
  } catch {
    // Ignore storage errors
  }
}

function isQuestionAnswered(q, rawValue) {
  const blankCount = q.type === 'FILL_IN_THE_BLANK' ? Math.max(1, Number(q.blankCount) || 1) : 1
  if (blankCount > 1) {
    const parts = String(rawValue || '').split(' | ')
    return Array.from({ length: blankCount }, (_, i) => String(parts[i] || '').trim()).every(
      (part) => part.length > 0,
    )
  }
  return String(rawValue || '').trim().length > 0
}

export function AiPracticeWorksheet({
  assignmentId,
  worksheet,
  evaluation,
  onEvaluated,
  onRegenerate,
  regenerating = false,
  onUnauthorized,
}) {
  const [answers, setAnswers] = useState(() => loadDraftAnswers(assignmentId))
  const [validationFailed, setValidationFailed] = useState(false)
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState('')
  const formRef = useRef(null)

  useEffect(() => {
    setValidationFailed(false)
    if (evaluation?.submittedAnswers) {
      setAnswers(evaluation.submittedAnswers)
      return
    }
    setAnswers(loadDraftAnswers(assignmentId))
  }, [assignmentId, evaluation, worksheet?.title])

  const questions = worksheet?.questions || []
  const answeredCount = useMemo(
    () => questions.filter((q) => isQuestionAnswered(q, answers[q.id])).length,
    [answers, questions],
  )

  const evalMap = useMemo(() => {
    const map = new Map()
    for (const item of evaluation?.items || []) {
      map.set(item.questionId, item)
    }
    return map
  }, [evaluation])

  if (!worksheet || questions.length === 0) return null

  const updateAnswer = (questionId, value) => {
    setAnswers((prev) => {
      const next = { ...prev, [questionId]: value }
      saveDraftAnswers(assignmentId, next)
      return next
    })
  }

  const updateBlankAnswer = (questionId, blankCount, blankIndex, value) => {
    const current = String(answers[questionId] || '').split(' | ')
    const nextParts = Array.from({ length: blankCount }, (_, i) =>
      i === blankIndex ? value : String(current[i] || ''),
    )
    updateAnswer(questionId, nextParts.join(' | '))
  }

  async function handleSubmitAll(event) {
    event.preventDefault()
    if (submitting || evaluation) return

    const firstUnanswered = questions.find((q) => !isQuestionAnswered(q, answers[q.id]))
    if (firstUnanswered) {
      setValidationFailed(true)
      setError(`Vui lòng hoàn thành tất cả các câu hỏi (${answeredCount}/${questions.length} câu đã trả lời).`)
      if (formRef.current) {
        const el = formRef.current.querySelector(`[data-question-id="${firstUnanswered.id}"]`)
        if (el && typeof el.scrollIntoView === 'function') {
          el.scrollIntoView({ behavior: 'smooth', block: 'center' })
        }
      }
      return
    }

    setValidationFailed(false)
    setError('')
    setSubmitting(true)
    try {
      const payload = {}
      for (const q of questions) {
        payload[q.id] = String(answers[q.id] || '').trim()
      }
      const updated = await submissionApi.submitAiPractice(assignmentId, payload)
      clearDraftAnswers(assignmentId)
      onEvaluated?.(updated)
    } catch (err) {
      if (err?.status === 401) {
        await onUnauthorized?.()
        return
      }
      setError(formatAiError(err))
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-2 rounded-[12px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-4 py-3">
        <div className="min-w-0 space-y-0.5">
          <h3 className="text-[15px] font-bold text-[var(--color-text-primary)]">
            Ôn tập cá nhân hóa
          </h3>
          <p className="text-[12px] text-[var(--color-text-secondary)]">
            {evaluation
              ? `Đã hoàn thành ${questions.length} câu luyện tập`
              : `${answeredCount}/${questions.length} câu đã trả lời`}
          </p>
        </div>

        {evaluation && onRegenerate && (
          <WiseFiButton
            type="button"
            variant="outline"
            disabled={regenerating}
            onClick={() => {
              clearDraftAnswers(assignmentId)
              setAnswers({})
              onRegenerate()
            }}
          >
            {regenerating ? 'Đang tạo bộ mới…' : 'Tạo bộ bài tập mới'}
          </WiseFiButton>
        )}
      </div>

      {!evaluation ? (
        <form ref={formRef} onSubmit={handleSubmitAll} className="space-y-3" noValidate>
          {questions.map((q, index) => {
            const value = answers[q.id] || ''
            const answered = isQuestionAnswered(q, value)
            const showMissing = validationFailed && !answered
            const blankCount =
              q.type === 'FILL_IN_THE_BLANK' ? Math.max(1, Number(q.blankCount) || 1) : 1
            const blankParts = blankCount > 1 ? String(value).split(' | ') : []
            const isRewrite = q.type === 'SENTENCE_REWRITE'
            const hasInlineParenHint = !isRewrite && /\([^)]+\)/.test(q.prompt || '')

            return (
              <article
                key={q.id}
                data-question-id={q.id}
                className={`space-y-2.5 rounded-[12px] border bg-[var(--color-bg-surface)] p-3.5 sm:p-4 ${
                  showMissing
                    ? 'border-red-400 ring-1 ring-red-300'
                    : 'border-[var(--color-border-default)]'
                }`}
              >
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div className="flex flex-wrap items-center gap-1.5">
                    <WiseFiBadge tone="blue">Câu {index + 1}</WiseFiBadge>
                    <WiseFiBadge tone="gray">{TYPE_LABELS[q.type] || q.type}</WiseFiBadge>
                  </div>
                  {showMissing && (
                    <span className="text-[11px] font-semibold text-red-700">
                      Chưa trả lời
                    </span>
                  )}
                </div>

                {q.instruction && (
                  <p className="text-[12px] font-medium text-[var(--color-text-secondary)]">
                    {q.instruction}
                  </p>
                )}

                <p className="whitespace-pre-wrap text-[14px] font-medium text-[var(--color-text-primary)]">
                  {q.prompt}
                </p>

                {q.hint && !hasInlineParenHint && (
                  <p className="rounded-[8px] border border-sky-200 bg-sky-50/70 px-3 py-1.5 text-[12px] text-sky-900">
                    <span className="font-semibold">Gợi ý: </span>
                    {q.hint}
                  </p>
                )}

                {isRewrite ? (
                  <div className="space-y-1.5">
                    {q.starter && (
                      <p className="text-[12px] font-medium text-[var(--color-text-secondary)]">
                        Bắt đầu với:{' '}
                        <span className="rounded bg-slate-100 px-1.5 py-0.5 font-semibold text-[var(--color-text-primary)]">
                          {q.starter} …
                        </span>
                      </p>
                    )}
                    <textarea
                      rows={2}
                      value={value}
                      disabled={submitting}
                      onChange={(event) => updateAnswer(q.id, event.target.value)}
                      placeholder={
                        q.starter ? `${q.starter} …` : 'Viết lại câu bằng tiếng Anh…'
                      }
                      className="w-full rounded-[8px] border border-[var(--color-border-default)] bg-white px-3 py-2 text-[13px] text-[var(--color-text-primary)] focus:border-[var(--color-action-teacher)] focus:outline-none"
                    />
                  </div>
                ) : blankCount > 1 ? (
                  <div className="grid gap-2 sm:grid-cols-2">
                    {Array.from({ length: blankCount }, (_, blankIdx) => (
                      <label key={blankIdx} className="space-y-1 text-[12px] text-[var(--color-text-secondary)]">
                        <span className="font-medium">Chỗ trống {blankIdx + 1}</span>
                        <input
                          type="text"
                          value={blankParts[blankIdx] || ''}
                          disabled={submitting}
                          onChange={(event) =>
                            updateBlankAnswer(q.id, blankCount, blankIdx, event.target.value)
                          }
                          placeholder={`Nhập đáp án chỗ trống ${blankIdx + 1}…`}
                          className="w-full rounded-[8px] border border-[var(--color-border-default)] bg-white px-3 py-2 text-[13px] text-[var(--color-text-primary)] focus:border-[var(--color-action-teacher)] focus:outline-none"
                        />
                      </label>
                    ))}
                  </div>
                ) : (
                  <input
                    type="text"
                    value={value}
                    disabled={submitting}
                    onChange={(event) => updateAnswer(q.id, event.target.value)}
                    placeholder="Nhập từ hoặc cụm từ còn thiếu…"
                    className="w-full rounded-[8px] border border-[var(--color-border-default)] bg-white px-3 py-2 text-[13px] text-[var(--color-text-primary)] focus:border-[var(--color-action-teacher)] focus:outline-none"
                  />
                )}
              </article>
            )
          })}

          {error && (
            <div role="alert" className="rounded-lg border border-red-200 bg-red-50 p-3 text-[13px] text-red-800">
              {error}
            </div>
          )}

          <div className="flex flex-wrap items-center justify-between gap-3 rounded-[12px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-4 py-3">
            <p className="text-[13px] text-[var(--color-text-secondary)]">
              {submitting
                ? 'AI đang chấm và giải thích toàn bộ bài luyện tập…'
                : `${answeredCount}/${questions.length} câu đã trả lời`}
            </p>
            <WiseFiButton type="submit" variant="primary" disabled={submitting}>
              {submitting ? 'Đang chấm bài…' : 'Nộp bài'}
            </WiseFiButton>
          </div>
        </form>
      ) : (
        <div className="space-y-4">
          <section className="space-y-3 rounded-[12px] border border-emerald-200 bg-emerald-50/50 p-4 text-[13px]">
            <h4 className="text-[15px] font-bold text-[var(--color-text-primary)]">
              Tổng kết bài luyện tập
            </h4>
            <p className="leading-[20px] text-[var(--color-text-primary)]">
              {evaluation.overallPerformance}
            </p>
            {evaluation.strongTopics?.length > 0 && (
              <div className="flex flex-wrap items-center gap-1.5">
                <span className="font-semibold text-emerald-900">Nắm vững:</span>
                {evaluation.strongTopics.map((t) => (
                  <WiseFiBadge key={t} tone="green">{t}</WiseFiBadge>
                ))}
              </div>
            )}
            {evaluation.weakTopics?.length > 0 && (
              <div className="flex flex-wrap items-center gap-1.5">
                <span className="font-semibold text-amber-900">Cần luyện thêm:</span>
                {evaluation.weakTopics.map((t) => (
                  <WiseFiBadge key={t} tone="amber">{t}</WiseFiBadge>
                ))}
              </div>
            )}
            {evaluation.suggestions?.length > 0 && (
              <ul className="list-disc space-y-1 pl-5 text-[12px] text-[var(--color-text-secondary)]">
                {evaluation.suggestions.map((s, idx) => (
                  <li key={idx}>{s}</li>
                ))}
              </ul>
            )}
          </section>

          <div className="space-y-2.5">
            {questions.map((q, index) => {
              const fb = evalMap.get(q.id)
              const badge = EVAL_STATUS[fb?.status] || EVAL_STATUS.incorrect
              const submitted = fb?.studentAnswer || evaluation.submittedAnswers?.[q.id] || ''
              return (
                <details
                  key={q.id}
                  open
                  className="group rounded-[12px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] p-3.5"
                >
                  <summary className="flex cursor-pointer list-none items-start justify-between gap-2 [&::-webkit-details-marker]:hidden">
                    <div className="flex min-w-0 flex-1 items-start gap-2">
                      <svg
                        aria-hidden="true"
                        viewBox="0 0 12 12"
                        fill="currentColor"
                        className="mt-1.5 size-2.5 shrink-0 text-slate-900 transition-transform duration-150 group-open:rotate-90"
                      >
                        <path d="M3 2l6 4-6 4V2z" />
                      </svg>
                      <div className="min-w-0 flex-1 space-y-1">
                        <div className="flex flex-wrap items-center gap-1.5">
                          <WiseFiBadge tone="blue">Câu {index + 1}</WiseFiBadge>
                          <WiseFiBadge tone={badge.tone}>{badge.label}</WiseFiBadge>
                          <WiseFiBadge tone="gray">{TYPE_LABELS[q.type] || q.type}</WiseFiBadge>
                        </div>
                        <p className="text-[13px] font-medium text-[var(--color-text-primary)]">
                          {q.prompt}
                        </p>
                      </div>
                    </div>
                  </summary>

                  <div className="mt-3 space-y-2 border-t border-[var(--color-border-default)] pt-3 text-[13px]">
                    <p className="text-[var(--color-text-secondary)]">
                      <span className="font-semibold text-[var(--color-text-primary)]">Bài làm của bạn: </span>
                      {submitted || 'Bỏ trống'}
                    </p>
                    {fb?.correctAnswer && (
                      <p className="text-emerald-800">
                        <span className="font-semibold">Đáp án / Gợi ý chuẩn: </span>
                        {fb.correctAnswer}
                      </p>
                    )}
                    {fb?.explanation && (
                      <div className="rounded-[8px] bg-[var(--color-bg-canvas)] p-2.5 text-[var(--color-text-primary)]">
                        <FormattedMessage content={fb.explanation} />
                      </div>
                    )}
                    {fb?.examples?.length > 0 && (
                      <div className="space-y-1 text-[12px] text-[var(--color-text-secondary)]">
                        <p className="font-semibold text-[var(--color-text-primary)]">Ví dụ tiếng Anh:</p>
                        <ul className="list-disc space-y-0.5 pl-4">
                          {fb.examples.map((ex, exIdx) => (
                            <li key={exIdx}>{ex}</li>
                          ))}
                        </ul>
                      </div>
                    )}
                  </div>
                </details>
              )
            })}
          </div>
        </div>
      )}
    </div>
  )
}
