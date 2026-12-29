import { useState } from 'react'
import { WiseFiBadge } from '../../dashboard/components/wisefi-primitives.jsx'

const GRADES = {
  correct: { label: 'Đúng', tone: 'green' },
  incorrect: { label: 'Sai', tone: 'red' },
  blank: { label: 'Bỏ trống', tone: 'gray' },
  review: { label: 'Nhận xét riêng', tone: 'gray' },
}

function ChoiceReview({ options, answer, correctAnswer }) {
  return (
    <div className="grid gap-1.5 sm:grid-cols-2">
      {Object.entries(options).map(([key, label]) => {
        const correct = key === correctAnswer
        const selected = key === answer
        let tone = 'border-[var(--color-border-default)] bg-[var(--color-bg-canvas)] text-[var(--color-text-secondary)]'
        if (correct) {
          tone = 'border-emerald-300 bg-emerald-50 text-emerald-900'
        } else if (selected) {
          tone = correctAnswer
            ? 'border-red-200 bg-red-50 text-red-900'
            : 'border-[var(--color-action-teacher)] bg-[var(--color-bg-teacher-soft)] text-[var(--color-text-primary)]'
        }
        return (
          <div key={key} className={`flex flex-wrap items-center justify-between gap-x-3 gap-y-1 rounded-[8px] border px-3 py-2 text-[13px] ${tone}`}>
            <span className={selected || correct ? 'font-semibold' : undefined}>
              <span className="mr-1.5 font-bold">{key}.</span>
              {label}
            </span>
            {(selected || correct) && (
              <span className="text-xs font-medium">
                {correct && selected ? 'Đáp án đúng · Bạn đã chọn' : correct ? 'Đáp án đúng' : 'Bạn đã chọn'}
              </span>
            )}
          </div>
        )
      })}
    </div>
  )
}

function AskAiFloatingButton({ visible, onClick }) {
  return (
    <button
      type="button"
      onClick={(event) => {
        event.stopPropagation()
        onClick(event.currentTarget.getBoundingClientRect())
      }}
      className={`absolute right-3 top-3 z-10 inline-flex items-center gap-1.5 rounded-full border border-[#bfdbfe] bg-white px-3 py-1.5 text-[12px] font-semibold text-[var(--color-text-teacher)] shadow-sm transition-all duration-150 hover:bg-[#eff6ff] focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[var(--color-action-teacher)] ${
        visible
          ? 'pointer-events-auto opacity-100'
          : 'pointer-events-none opacity-0 sm:group-hover:pointer-events-auto sm:group-hover:opacity-100 sm:group-focus-within:pointer-events-auto sm:group-focus-within:opacity-100'
      }`}
    >
      <span aria-hidden="true">✨</span>
      <span>Ask AI assistant</span>
    </button>
  )
}

export function SubmittedAnswers({
  draft,
  itemResults,
  correctAnswers = {},
  canAskAi = false,
  activeQuestionId = null,
  onAskAi = null,
}) {
  const [tappedQuestionId, setTappedQuestionId] = useState(null)
  const questions = draft?.assignment?.questions ?? []
  if (!questions.length && !draft?.content) return null

  return (
    <section
      data-testid="readonly-submitted-answers"
      className="space-y-4 rounded-[14px] border border-[var(--color-border-default)] bg-[var(--color-bg-canvas)] p-4 sm:p-5"
    >
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h2 className="text-[16px] font-semibold text-[var(--color-text-primary)]">Bài làm đã nộp</h2>
        {canAskAi && (
          <p className="text-[12px] text-[var(--color-text-secondary)]">
            Di chuột hoặc chạm vào câu trả lời để hỏi AI
          </p>
        )}
      </div>
      {questions.length ? (
        <div className="space-y-3">
          {questions.map((question, index) => {
            const answer = draft.answers?.[question.id] ?? ''
            const correctAnswer = Object.hasOwn(correctAnswers, question.id) ? correctAnswers[question.id] : null
            const itemStatus = itemResults?.[question.id]?.status
            const grade = GRADES[itemStatus]
            const hasContext = Boolean(canAskAi && onAskAi && (itemStatus || correctAnswer || answer))
            const isSelected = activeQuestionId === question.id || tappedQuestionId === question.id

            return (
              <article
                key={question.id}
                tabIndex={hasContext ? 0 : undefined}
                onClick={() => {
                  if (!hasContext) return
                  setTappedQuestionId((prev) => (prev === question.id ? null : question.id))
                }}
                onMouseLeave={() => {
                  if (tappedQuestionId === question.id) setTappedQuestionId(null)
                }}
                className={`group relative space-y-2 rounded-[12px] border bg-[var(--color-bg-surface)] p-3.5 transition ${
                  activeQuestionId === question.id
                    ? 'border-[var(--color-action-teacher)] ring-2 ring-[#bfdbfe]'
                    : 'border-[var(--color-border-default)] hover:border-[#cbd5e1]'
                }`}
              >
                {hasContext && (
                  <AskAiFloatingButton
                    visible={isSelected}
                    onClick={(anchorRect) =>
                      onAskAi(
                        {
                          questionId: question.id,
                          label: `Câu ${index + 1}`,
                          topic: question.topic || itemResults?.[question.id]?.topic || '',
                          prompt: question.prompt,
                          studentAnswer:
                            question.options && answer
                              ? `${answer}. ${question.options[answer] ?? ''}`
                              : answer,
                          correctAnswer:
                            question.options && correctAnswer
                              ? `${correctAnswer}. ${question.options[correctAnswer] ?? ''}`
                              : correctAnswer,
                          status: itemStatus || null,
                        },
                        anchorRect,
                      )
                    }
                  />
                )}
                <div className={`flex flex-wrap items-center gap-2 ${hasContext ? 'pr-28 sm:pr-32' : ''}`}>
                  <WiseFiBadge tone="blue">Câu {index + 1}</WiseFiBadge>
                  {question.topic && <WiseFiBadge tone="gray">{question.topic}</WiseFiBadge>}
                  {grade && <WiseFiBadge tone={grade.tone}>{grade.label}</WiseFiBadge>}
                </div>
                <p className="text-[14px] font-medium text-[var(--color-text-primary)]">{question.prompt}</p>
                {question.options && Object.keys(question.options).length > 0 ? (
                  <ChoiceReview options={question.options} answer={answer} correctAnswer={correctAnswer} />
                ) : (
                  <div className={`grid gap-2 text-[13px] ${correctAnswer ? 'sm:grid-cols-2' : ''}`}>
                    <div className="rounded-[8px] border border-[var(--color-border-default)] bg-[var(--color-bg-canvas)] p-3 text-[var(--color-text-secondary)]">
                      <p className="font-semibold">Câu trả lời của bạn</p>
                      <p className="mt-1 whitespace-pre-wrap">{answer || 'Chưa có câu trả lời'}</p>
                    </div>
                    {correctAnswer && (
                      <div className="rounded-[8px] border border-emerald-300 bg-emerald-50 p-3 text-emerald-900">
                        <p className="font-semibold">Đáp án đúng</p>
                        <p className="mt-1 whitespace-pre-wrap">{correctAnswer}</p>
                      </div>
                    )}
                  </div>
                )}
              </article>
            )
          })}
        </div>
      ) : (
        <div
          tabIndex={canAskAi && onAskAi ? 0 : undefined}
          onClick={() => {
            if (!canAskAi || !onAskAi) return
            setTappedQuestionId((prev) => (prev === 'writing' ? null : 'writing'))
          }}
          className={`group relative whitespace-pre-wrap rounded-[12px] border bg-[var(--color-bg-surface)] p-4 text-[14px] leading-[22px] text-[var(--color-text-secondary)] ${
            activeQuestionId === 'writing'
              ? 'border-[var(--color-action-teacher)] ring-2 ring-[#bfdbfe]'
              : 'border-[var(--color-border-default)]'
          }`}
        >
          {canAskAi && onAskAi && (
            <AskAiFloatingButton
              visible={activeQuestionId === 'writing' || tappedQuestionId === 'writing'}
              onClick={(anchorRect) =>
                onAskAi(
                  {
                    questionId: 'writing',
                    label: 'Bài viết',
                    topic: 'Viết',
                    prompt: draft.assignment?.instructions || 'Bài luyện viết',
                    studentAnswer: draft.content,
                    correctAnswer: null,
                    status: 'review',
                  },
                  anchorRect,
                )
              }
            />
          )}
          <div className={canAskAi && onAskAi ? 'pt-7 sm:pt-0 sm:pr-32' : ''}>{draft.content}</div>
        </div>
      )}
    </section>
  )
}
