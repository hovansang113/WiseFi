import { useCallback, useEffect, useState } from 'react'
import { WiseFiBadge, WiseFiButton } from '../../dashboard/components/wisefi-primitives.jsx'
import { submissionApi } from '../api/submission-api.js'
import { groupWeakTopicsByCategory } from '../lib/weak-topics-grouping.js'

export function WeakTopicsPage({ onStartPractice, onBackToDashboard, onUnauthorized }) {
  const [exams, setExams] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(false)

  const loadWeakTopics = useCallback(async () => {
    setLoading(true)
    setError(false)
    try {
      const data = await submissionApi.getWeakTopics()
      setExams(Array.isArray(data?.exams) ? data.exams : [])
    } catch (err) {
      if (err?.status === 401) {
        await onUnauthorized?.()
        return
      }
      setError(true)
    } finally {
      setLoading(false)
    }
  }, [onUnauthorized])

  useEffect(() => {
    loadWeakTopics()
  }, [loadWeakTopics])

  if (loading) {
    return (
      <div
        className="h-[240px] animate-pulse rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] p-6"
        aria-busy="true"
      />
    )
  }

  if (error) {
    return (
      <section className="flex flex-col items-center justify-center gap-3 rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-6 py-14 text-center">
        <h1 className="text-[18px] font-semibold text-[var(--color-text-primary)]">
          Không thể tải danh sách chủ điểm yếu
        </h1>
        <p className="text-[14px] text-[var(--color-text-secondary)]">
          Vui lòng kiểm tra kết nối máy chủ rồi thử lại.
        </p>
        <WiseFiButton variant="primary" onClick={loadWeakTopics}>
          Thử lại
        </WiseFiButton>
      </section>
    )
  }

  return (
    <section className="space-y-5 rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] p-5 sm:p-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-[20px] font-bold text-[var(--color-text-primary)]">
            Chủ điểm yếu & AI
          </h1>
          <p className="mt-0.5 text-[13px] text-[var(--color-text-secondary)]">
            Tóm tắt các chủ điểm cần cải thiện theo từng bài thi đã công bố kết quả.
          </p>
        </div>
        <WiseFiButton variant="outline" onClick={onBackToDashboard}>
          ← Lớp học của tôi
        </WiseFiButton>
      </div>

      {exams.length === 0 ? (
        <div className="rounded-[14px] border border-dashed border-[var(--color-border-default)] bg-[var(--color-bg-canvas)] px-6 py-12 text-center">
          <p className="text-[14px] font-medium text-[var(--color-text-primary)]">
            Chưa ghi nhận chủ điểm yếu nào từ các bài đã công bố.
          </p>
          <p className="mt-1 text-[13px] text-[var(--color-text-secondary)]">
            Sau khi hoàn thành bài làm và được công bố kết quả, hệ thống sẽ tổng hợp các chủ điểm cần ôn tập theo từng bài tại đây.
          </p>
        </div>
      ) : (
        <div className="space-y-3">
          {exams.map((exam) => {
            const topics = Array.isArray(exam.weakTopics) ? exam.weakTopics : []
            return (
              <details
                key={exam.assignmentId}
                className="group rounded-[14px] border border-[var(--color-border-default)] bg-[var(--color-bg-canvas)] p-4 sm:p-5"
              >
                <summary className="flex cursor-pointer list-none flex-col justify-between gap-3 sm:flex-row sm:items-start [&::-webkit-details-marker]:hidden">
                  <div className="flex min-w-0 flex-1 items-start gap-2.5">
                    <svg
                      aria-hidden="true"
                      viewBox="0 0 12 12"
                      fill="currentColor"
                      className="mt-1.5 size-2.5 shrink-0 text-slate-900 transition-transform duration-150 group-open:rotate-90"
                    >
                      <path d="M3 2l6 4-6 4V2z" />
                    </svg>
                    <div className="min-w-0 flex-1 space-y-2">
                      <div className="space-y-1">
                        <div className="flex flex-wrap items-center gap-2">
                          {exam.classroomCode && (
                            <WiseFiBadge tone="blue">{exam.classroomCode}</WiseFiBadge>
                          )}
                          {exam.classroomName && (
                            <span className="text-[12px] text-[var(--color-text-secondary)]">
                              {exam.classroomName}
                            </span>
                          )}
                        </div>
                        <h2 className="text-[16px] font-bold text-[var(--color-text-primary)]">
                          {exam.assignmentTitle}
                        </h2>
                      </div>

                      {topics.length > 0 && (
                        <div className="flex flex-wrap items-center gap-1.5">
                          {topics.map((item) => (
                            <WiseFiBadge key={item.topic} tone="amber">
                              {item.topic}
                            </WiseFiBadge>
                          ))}
                        </div>
                      )}

                      {exam.summary && (
                        <p className="text-[13px] leading-[20px] text-[var(--color-text-secondary)]">
                          {exam.summary}
                        </p>
                      )}
                    </div>
                  </div>

                  {onStartPractice && (
                    <WiseFiButton
                      variant="primary"
                      className="shrink-0 self-start"
                      onClick={(event) => {
                        event.preventDefault()
                        event.stopPropagation()
                        onStartPractice(exam)
                      }}
                    >
                      Ôn tập cùng AI
                    </WiseFiButton>
                  )}
                </summary>

                {topics.length > 0 && (
                  <div className="mt-4 border-t border-[var(--color-border-default)] pt-4">
                    <div className="space-y-4 rounded-[12px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] p-4 sm:p-5">
                      {groupWeakTopicsByCategory(topics).map(({ category, items }) => (
                        <section key={category} className="space-y-1.5">
                          <h3 className="text-[13px] font-bold text-[var(--color-text-primary)]">
                            {category}
                          </h3>
                          <ul className="list-disc space-y-1.5 pl-5 text-[12px] leading-[18px] text-[var(--color-text-secondary)]">
                            {items.map((item) => (
                              <li key={item.topic}>
                                <span className="font-semibold text-[var(--color-text-primary)]">
                                  {item.topic}:{' '}
                                </span>
                                <span>{item.explanation}</span>
                                {item.recommendation && (
                                  <span className="text-[var(--color-text-muted)]">
                                    {' '}
                                    (Gợi ý: {item.recommendation})
                                  </span>
                                )}
                              </li>
                            ))}
                          </ul>
                        </section>
                      ))}
                    </div>
                  </div>
                )}
              </details>
            )
          })}
        </div>
      )}
    </section>
  )
}
