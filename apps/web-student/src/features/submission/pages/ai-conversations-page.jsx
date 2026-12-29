import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import { WiseFiBadge, WiseFiButton } from '../../dashboard/components/wisefi-primitives.jsx'
import { submissionApi } from '../api/submission-api.js'
import { formatAiError } from '../components/ai-assistant-popover.jsx'
import { AiPracticeWorksheet } from '../components/ai-practice-worksheet.jsx'
import { FormattedMessage } from '../components/formatted-message.jsx'

function formatActivityTime(iso) {
  if (!iso) return '—'
  try {
    const date = new Date(iso)
    const now = new Date()
    if (date.toDateString() === now.toDateString()) {
      return date.toLocaleTimeString('vi-VN', { hour: '2-digit', minute: '2-digit' })
    }
    return date.toLocaleDateString('vi-VN', { day: '2-digit', month: '2-digit' })
  } catch {
    return '—'
  }
}

export function AiConversationsPage({
  initialTarget = null,
  initialTopic = '',
  onOpenAssignmentResults,
  onBackToDashboard,
  onUnauthorized,
}) {
  const [items, setItems] = useState([])
  const [loadingList, setLoadingList] = useState(true)
  const [listError, setListError] = useState(false)
  const [searchQuery, setSearchQuery] = useState('')
  const [expandedExams, setExpandedExams] = useState({})

  const [mode, setMode] = useState(initialTopic ? 'general' : 'question') // 'question' | 'general'
  const [selectedSummary, setSelectedSummary] = useState(null)
  const [conversation, setConversation] = useState(null)
  const [loadingConv, setLoadingConv] = useState(false)
  const [convError, setConvError] = useState('')

  const [generalMessages, setGeneralMessages] = useState([])
  const [input, setInput] = useState(initialTopic ? `Giải thích giúp mình về chủ điểm "${initialTopic}" và cho ví dụ.` : '')
  const [sending, setSending] = useState(false)
  const [regenerating, setRegenerating] = useState(false)
  const [sendError, setSendError] = useState('')
  const handledInitialTargetRef = useRef(null)
  const scrollRef = useRef(null)

  const loadConversations = useCallback(async ({ silent = false } = {}) => {
    if (!silent) {
      setLoadingList(true)
      setListError(false)
    }
    try {
      const data = await submissionApi.listAiConversations()
      const list = Array.isArray(data) ? data : []
      setItems(list)
      setExpandedExams((prev) => {
        if (Object.keys(prev).length > 0) return prev
        const initial = {}
        for (const item of list) {
          initial[String(item.assignmentId)] = true
        }
        return initial
      })
      if (!silent && !initialTarget && !initialTopic && list.length > 0) {
        setSelectedSummary((prev) => prev || list[0])
      }
      return list
    } catch (err) {
      if (err?.status === 401) {
        await onUnauthorized?.()
        return []
      }
      if (!silent) setListError(true)
      return []
    } finally {
      if (!silent) setLoadingList(false)
    }
  }, [initialTarget, initialTopic, onUnauthorized])

  useEffect(() => {
    loadConversations()
  }, [loadConversations])

  // Seamless handoff from "Ask AI assistant" on Điểm số & Nhận xét
  useEffect(() => {
    if (!initialTarget?.assignmentId || !initialTarget?.questionId) return
    const key = `${initialTarget.assignmentId}:${initialTarget.questionId}`
    if (handledInitialTargetRef.current === key) return
    handledInitialTargetRef.current = key

    let active = true
    setMode('question')
    setLoadingConv(true)
    setConvError('')
    setSendError('')
    setExpandedExams((prev) => ({ ...prev, [String(initialTarget.assignmentId)]: true }))
    setSelectedSummary({
      assignmentId: initialTarget.assignmentId,
      questionId: initialTarget.questionId,
      assignmentTitle: initialTarget.assignmentTitle || '',
      topicLabel: '',
      questionType: initialTarget.questionType || '',
      questionPreview: initialTarget.prompt || '',
    })

    submissionApi
      .askAiAssistant(initialTarget.assignmentId, { questionId: initialTarget.questionId })
      .then((res) => {
        if (!active) return
        setConversation(res)
        setSelectedSummary((prev) => ({
          ...(prev || {}),
          conversationId: res.conversationId,
          assignmentId: res.assignmentId,
          questionId: res.questionId,
          topicLabel: res.topicLabel,
          questionType: res.questionType,
          questionPreview: res.questionPreview,
        }))
        loadConversations({ silent: true })
      })
      .catch(async (err) => {
        if (!active) return
        if (err?.status === 401) {
          await onUnauthorized?.()
          return
        }
        setConvError(formatAiError(err))
      })
      .finally(() => {
        if (active) setLoadingConv(false)
      })

    return () => {
      active = false
    }
  }, [initialTarget, loadConversations, onUnauthorized])

  const loadSelectedConversation = useCallback(async (summary) => {
    if (!summary || !summary.conversationId) {
      return
    }
    setLoadingConv(true)
    setConvError('')
    setSendError('')
    try {
      let data = await submissionApi.getAiConversation(summary.assignmentId, summary.questionId)
      const isAllowedWorksheet = (ws) =>
        ws &&
        Array.isArray(ws.questions) &&
        ws.questions.length > 0 &&
        ws.questions.every((q) => q.type === 'FILL_IN_THE_BLANK' || q.type === 'SENTENCE_REWRITE')
      if (
        summary.questionId === '__practice__' &&
        (!data || !data.worksheet || (!data.evaluation && !isAllowedWorksheet(data.worksheet)))
      ) {
        data = await submissionApi.askAiAssistant(summary.assignmentId, {
          questionId: '__practice__',
          regenerate: Boolean(data?.worksheet && !data.evaluation),
        })
      }
      setConversation(data)
    } catch (err) {
      if (err?.status === 401) {
        await onUnauthorized?.()
        return
      }
      setConvError(formatAiError(err))
    } finally {
      setLoadingConv(false)
    }
  }, [onUnauthorized])

  useEffect(() => {
    if (mode === 'question' && selectedSummary?.conversationId) {
      loadSelectedConversation(selectedSummary)
    }
  }, [loadSelectedConversation, mode, selectedSummary])

  useEffect(() => {
    if (scrollRef.current) {
      scrollRef.current.scrollTop = scrollRef.current.scrollHeight
    }
  }, [conversation?.messages, generalMessages, sending])

  const groupedExams = useMemo(() => {
    const query = searchQuery.trim().toLowerCase()
    const groups = new Map()

    for (const item of items) {
      const matches =
        !query ||
        String(item.assignmentTitle || '').toLowerCase().includes(query) ||
        String(item.classroomCode || '').toLowerCase().includes(query) ||
        String(item.questionId || '').toLowerCase().includes(query) ||
        String(item.topicLabel || '').toLowerCase().includes(query) ||
        String(item.questionType || '').toLowerCase().includes(query)
      if (!matches) continue

      const key = String(item.assignmentId)
      if (!groups.has(key)) {
        groups.set(key, {
          assignmentId: item.assignmentId,
          classroomCode: item.classroomCode,
          assignmentTitle: item.assignmentTitle,
          latestUpdatedAt: item.updatedAt,
          questions: [],
        })
      }
      const group = groups.get(key)
      group.questions.push(item)
      if (item.updatedAt && (!group.latestUpdatedAt || item.updatedAt > group.latestUpdatedAt)) {
        group.latestUpdatedAt = item.updatedAt
      }
    }

    return [...groups.values()]
  }, [items, searchQuery])

  async function handleSend(event) {
    event.preventDefault()
    const trimmed = input.trim()
    if (!trimmed || sending || loadingConv) return
    setSendError('')

    if (mode === 'general') {
      setSending(true)
      const optimistic = { id: `gen-u-${Date.now()}`, role: 'user', content: trimmed, offTopic: false }
      const history = generalMessages.slice(-6).map((m) => ({ role: m.role, content: m.content }))
      setGeneralMessages((prev) => [...prev, optimistic])
      setInput('')
      try {
        const res = await submissionApi.askGeneralLearning({ message: trimmed, history })
        setGeneralMessages((prev) => [
          ...prev,
          { id: `gen-a-${Date.now()}`, role: 'assistant', content: res.answer, offTopic: Boolean(res.offTopic) },
        ])
      } catch (err) {
        if (err?.status === 401) {
          await onUnauthorized?.()
          return
        }
        setGeneralMessages((prev) => prev.filter((m) => m.id !== optimistic.id))
        setInput(trimmed)
        setSendError(formatAiError(err))
      } finally {
        setSending(false)
      }
      return
    }

    if (!selectedSummary) return
    setSending(true)
    const optimistic = {
      id: `tmp-${Date.now()}`,
      role: 'user',
      content: trimmed,
      offTopic: false,
    }
    setConversation((prev) =>
      prev
        ? { ...prev, messages: [...(prev.messages || []), optimistic] }
        : prev,
    )
    setInput('')

    try {
      const updated = await submissionApi.askAiAssistant(selectedSummary.assignmentId, {
        questionId: selectedSummary.questionId,
        message: trimmed,
      })
      setConversation(updated)
      setItems((prev) =>
        prev.map((item) =>
          item.conversationId === updated.conversationId
            ? {
                ...item,
                messageCount: updated.messages?.length ?? item.messageCount,
                updatedAt: updated.updatedAt,
              }
            : item,
        ),
      )
    } catch (err) {
      if (err?.status === 401) {
        await onUnauthorized?.()
        return
      }
      setConversation((prev) =>
        prev
          ? {
              ...prev,
              messages: (prev.messages || []).filter((msg) => msg.id !== optimistic.id),
            }
          : prev,
      )
      setInput(trimmed)
      setSendError(formatAiError(err))
    } finally {
      setSending(false)
    }
  }

  if (loadingList) {
    return (
      <div
        className="h-[260px] animate-pulse rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] p-6"
        aria-busy="true"
      />
    )
  }

  if (listError) {
    return (
      <section className="flex flex-col items-center justify-center gap-3 rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-6 py-14 text-center">
        <h1 className="text-[18px] font-semibold text-[var(--color-text-primary)]">
          Không thể tải không gian Hướng dẫn học
        </h1>
        <p className="text-[14px] text-[var(--color-text-secondary)]">
          Vui lòng kiểm tra kết nối máy chủ rồi thử lại.
        </p>
        <WiseFiButton variant="primary" onClick={() => loadConversations()}>
          Thử lại
        </WiseFiButton>
      </section>
    )
  }

  const hasMobileSelection = mode === 'general' || Boolean(selectedSummary)
  const activeMessages = mode === 'general' ? generalMessages : conversation?.messages || []

  return (
    <section className="space-y-4 rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] p-4 sm:p-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-[20px] font-bold text-[var(--color-text-primary)]">
            Hướng dẫn học
          </h1>
          <p className="mt-0.5 text-[13px] text-[var(--color-text-secondary)]">
            Hỏi đáp cùng AI về ngữ pháp, từ vựng, câu hỏi bài thi và xem lại lịch sử hội thoại.
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <WiseFiButton
            variant="primary"
            onClick={() => {
              setMode('general')
              setSelectedSummary(null)
              setConvError('')
              setSendError('')
            }}
          >
            + Hội thoại mới
          </WiseFiButton>
          <WiseFiButton variant="outline" onClick={onBackToDashboard}>
            ← Lớp học của tôi
          </WiseFiButton>
        </div>
      </div>

      <div className="grid gap-4 lg:grid-cols-[360px_1fr]">
        {/* Level 1 & Level 2: Exam groups & compact question list */}
        <div className={`min-w-0 space-y-3 ${hasMobileSelection ? 'hidden lg:block' : 'block'}`}>
          <input
            type="search"
            value={searchQuery}
            onChange={(event) => setSearchQuery(event.target.value)}
            placeholder="Tìm theo bài thi, câu hỏi (q41), chủ điểm…"
            aria-label="Tìm kiếm hội thoại"
            className="w-full rounded-[10px] border border-[var(--color-border-default)] bg-[var(--color-bg-canvas)] px-3 py-2 text-[13px] text-[var(--color-text-primary)] focus:border-[var(--color-action-teacher)] focus:outline-none"
          />

          {items.length === 0 ? (
            <div className="rounded-[12px] border border-dashed border-[var(--color-border-default)] bg-[var(--color-bg-canvas)] p-4 text-[13px] text-[var(--color-text-secondary)]">
              Chưa có lịch sử hội thoại theo câu hỏi. Bạn có thể bắt đầu hội thoại mới hoặc nhấn “Ask AI assistant” trong trang kết quả.
            </div>
          ) : groupedExams.length === 0 ? (
            <p className="rounded-[12px] border border-[var(--color-border-default)] bg-[var(--color-bg-canvas)] p-4 text-[13px] text-[var(--color-text-secondary)]">
              Không tìm thấy hội thoại phù hợp.
            </p>
          ) : (
            <div className="space-y-2.5">
              {groupedExams.map((group) => {
                const key = String(group.assignmentId)
                const isExpanded = searchQuery.trim() ? true : Boolean(expandedExams[key])
                return (
                  <div
                    key={key}
                    className="overflow-hidden rounded-[12px] border border-[var(--color-border-default)] bg-[var(--color-bg-canvas)]"
                  >
                    <button
                      type="button"
                      aria-expanded={isExpanded}
                      onClick={() =>
                        setExpandedExams((prev) => ({ ...prev, [key]: !prev[key] }))
                      }
                      className="flex w-full items-center justify-between gap-2 px-3.5 py-2.5 text-left hover:bg-slate-100/70"
                    >
                      <div className="min-w-0">
                        <div className="flex flex-wrap items-center gap-1.5">
                          {group.classroomCode && (
                            <WiseFiBadge tone="blue">{group.classroomCode}</WiseFiBadge>
                          )}
                          <span className="truncate text-[13px] font-bold text-[var(--color-text-primary)]">
                            {group.assignmentTitle}
                          </span>
                        </div>
                        <p className="mt-0.5 text-[11px] text-[var(--color-text-muted)]">
                          {group.questions.length} câu hỏi · Cập nhật {formatActivityTime(group.latestUpdatedAt)}
                        </p>
                      </div>
                      <span className="shrink-0 text-xs font-semibold text-[var(--color-text-secondary)]">
                        {isExpanded ? '▾' : '▸'}
                      </span>
                    </button>

                    {isExpanded && (
                      <div className="divide-y divide-[var(--color-border-default)] border-t border-[var(--color-border-default)] bg-[var(--color-bg-surface)]">
                        {group.questions.map((conv) => {
                          const isPractice =
                            conv.questionId === '__practice__' || conv.questionType === 'PRACTICE'
                          const isActive =
                            mode === 'question' &&
                            selectedSummary?.conversationId === conv.conversationId
                          return (
                            <button
                              key={conv.conversationId}
                              type="button"
                              onClick={() => {
                                setMode('question')
                                setSelectedSummary(conv)
                              }}
                              className={`flex w-full items-center justify-between gap-2 px-3.5 py-2.5 text-left transition ${
                                isActive
                                  ? 'bg-[#eff6ff]'
                                  : 'hover:bg-[var(--color-bg-canvas)]'
                              }`}
                            >
                              <div className="min-w-0 space-y-0.5">
                                <div className="flex flex-wrap items-center gap-1.5">
                                  <span
                                    className={`text-[12px] font-bold ${
                                      isPractice
                                        ? 'text-emerald-700'
                                        : 'uppercase text-[var(--color-text-teacher)]'
                                    }`}
                                  >
                                    {isPractice ? 'Ôn tập cùng AI' : conv.questionId}
                                  </span>
                                  {!isPractice && (
                                    <span className="truncate text-[12px] text-[var(--color-text-secondary)]">
                                      {conv.topicLabel || conv.questionType}
                                    </span>
                                  )}
                                </div>
                                <p className="truncate text-[12px] text-[var(--color-text-muted)]">
                                  {isPractice
                                    ? `Bài kiểm tra gốc: ${conv.assignmentTitle || group.assignmentTitle}`
                                    : conv.questionPreview}
                                </p>
                              </div>
                              <div className="shrink-0 text-right text-[11px] text-[var(--color-text-muted)]">
                                <p className="font-semibold text-[var(--color-text-primary)]">
                                  {conv.messageCount} tin
                                </p>
                                <p>{formatActivityTime(conv.updatedAt)}</p>
                              </div>
                            </button>
                          )
                        })}
                      </div>
                    )}
                  </div>
                )
              })}
            </div>
          )}
        </div>

        {/* Level 3: Conversation Workspace */}
        <div
          className={`min-w-0 flex-col rounded-[14px] border border-[var(--color-border-default)] bg-[var(--color-bg-canvas)] ${
            hasMobileSelection ? 'flex' : 'hidden lg:flex'
          }`}
        >
          {mode === 'question' && !selectedSummary ? (
            <div className="flex min-h-[360px] flex-col items-center justify-center gap-3 p-6 text-center text-[13px] text-[var(--color-text-secondary)]">
              <p>Chọn một câu hỏi ở danh sách bên trái hoặc bắt đầu một cuộc hội thoại học tập mới.</p>
              <WiseFiButton variant="primary" onClick={() => setMode('general')}>
                + Bắt đầu hội thoại mới
              </WiseFiButton>
            </div>
          ) : (
            <>
              <header className="space-y-2 rounded-t-[14px] border-b border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-4 py-3.5">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div className="flex flex-wrap items-center gap-2">
                    <button
                      type="button"
                      onClick={() => {
                        setMode('question')
                        setSelectedSummary(null)
                      }}
                      className="rounded-md border border-[var(--color-border-default)] px-2 py-1 text-xs font-medium text-[var(--color-text-secondary)] lg:hidden"
                    >
                      ← Danh sách
                    </button>
                    {mode === 'general' ? (
                      <WiseFiBadge tone="blue">Hội thoại học tập mới</WiseFiBadge>
                    ) : selectedSummary.questionId === '__practice__' ||
                      selectedSummary.questionType === 'PRACTICE' ? (
                      <WiseFiBadge tone="green">Ôn tập cá nhân hóa</WiseFiBadge>
                    ) : (
                      <>
                        <WiseFiBadge tone="blue">
                          {selectedSummary.questionId.toUpperCase()}
                        </WiseFiBadge>
                        {(selectedSummary.topicLabel || selectedSummary.questionType) && (
                          <WiseFiBadge tone="gray">
                            {selectedSummary.topicLabel || selectedSummary.questionType}
                          </WiseFiBadge>
                        )}
                      </>
                    )}
                  </div>
                  {mode === 'question' && selectedSummary?.assignmentId && (
                    <WiseFiButton
                      variant="outline"
                      onClick={() => onOpenAssignmentResults?.(selectedSummary.assignmentId)}
                    >
                      Xem kết quả bài làm →
                    </WiseFiButton>
                  )}
                </div>

                {mode === 'general' ? (
                  <p className="text-[13px] text-[var(--color-text-secondary)]">
                    Đặt câu hỏi về ngữ pháp, từ vựng, cách viết câu hoặc kỹ năng làm bài tiếng Anh.
                  </p>
                ) : selectedSummary.questionId === '__practice__' ||
                  selectedSummary.questionType === 'PRACTICE' ? (
                  <div className="space-y-0.5 text-[13px]">
                    <p className="font-semibold text-[var(--color-text-primary)]">
                      Bài kiểm tra gốc: {selectedSummary.assignmentTitle || 'Bài thi đã công bố'}
                    </p>
                    {(conversation?.topicLabel || selectedSummary.topicLabel || '').startsWith('Trình độ ') && (
                      <p className="text-[12px] text-[var(--color-text-secondary)]">
                        {conversation?.topicLabel || selectedSummary.topicLabel}
                      </p>
                    )}
                  </div>
                ) : (
                  <>
                    <p className="text-[13px] font-medium text-[var(--color-text-primary)]">
                      {conversation?.questionText || selectedSummary.questionPreview}
                    </p>
                    {conversation?.studentAnswer &&
                      selectedSummary.questionId !== '__practice__' &&
                      selectedSummary.questionType !== 'PRACTICE' && (
                        <div className="rounded-[8px] border border-[var(--color-border-default)] bg-[var(--color-bg-canvas)] px-3 py-2 text-[12px] text-[var(--color-text-secondary)]">
                          <span className="font-semibold text-[var(--color-text-primary)]">
                            Bài làm của bạn:{' '}
                          </span>
                          <span className="whitespace-pre-wrap">{conversation.studentAnswer}</span>
                        </div>
                      )}
                  </>
                )}
              </header>

              <div
                ref={scrollRef}
                className="min-h-[280px] max-h-[640px] flex-1 space-y-3 overflow-y-auto p-4"
              >
                {loadingConv && (
                  <p role="status" className="text-[13px] text-[var(--color-text-secondary)]">
                    AI đang tải ngữ cảnh và tạo bài luyện tập…
                  </p>
                )}

                {!loadingConv && convError && (
                  <div
                    role="alert"
                    className="space-y-2 rounded-lg border border-red-200 bg-red-50 p-3 text-[13px] text-red-800"
                  >
                    <p>{convError}</p>
                    <WiseFiButton
                      variant="outline"
                      onClick={() => loadSelectedConversation(selectedSummary)}
                    >
                      Thử lại
                    </WiseFiButton>
                  </div>
                )}

                {!loadingConv &&
                  !convError &&
                  mode === 'question' &&
                  (selectedSummary?.questionId === '__practice__' ||
                    selectedSummary?.questionType === 'PRACTICE') &&
                  conversation?.worksheet && (
                    <AiPracticeWorksheet
                      assignmentId={selectedSummary.assignmentId}
                      worksheet={conversation.worksheet}
                      evaluation={conversation.evaluation}
                      regenerating={regenerating}
                      onEvaluated={(updated) => setConversation(updated)}
                      onRegenerate={async () => {
                        setRegenerating(true)
                        setSendError('')
                        try {
                          const refreshed = await submissionApi.askAiAssistant(
                            selectedSummary.assignmentId,
                            { questionId: '__practice__', regenerate: true },
                          )
                          setConversation(refreshed)
                        } catch (err) {
                          if (err?.status === 401) {
                            await onUnauthorized?.()
                            return
                          }
                          setSendError(formatAiError(err))
                        } finally {
                          setRegenerating(false)
                        }
                      }}
                      onUnauthorized={onUnauthorized}
                    />
                  )}

                {!loadingConv && !convError && activeMessages.length === 0 && !conversation?.worksheet && (
                  <p className="text-[13px] text-[var(--color-text-secondary)]">
                    Hãy nhập câu hỏi bên dưới để bắt đầu trao đổi với trợ lý AI WiseFi.
                  </p>
                )}

                {!loadingConv &&
                  !convError &&
                  !(
                    mode === 'question' &&
                    (selectedSummary?.questionId === '__practice__' ||
                      selectedSummary?.questionType === 'PRACTICE') &&
                    conversation?.worksheet &&
                    !conversation?.evaluation
                  ) &&
                  activeMessages.map((msg) => (
                    <div
                      key={msg.id}
                      className={`flex flex-col gap-1 ${msg.role === 'user' ? 'items-end' : 'items-start'}`}
                    >
                      {msg.offTopic && (
                        <WiseFiBadge tone="amber">Ngoài phạm vi bài học</WiseFiBadge>
                      )}
                      <div
                        className={`max-w-[90%] break-words rounded-[12px] px-3.5 py-2.5 ${
                          msg.role === 'user'
                            ? 'bg-[var(--color-action-teacher)] text-white'
                            : 'border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] text-[var(--color-text-primary)]'
                        }`}
                      >
                        <FormattedMessage content={msg.content} isUser={msg.role === 'user'} />
                      </div>
                    </div>
                  ))}

                {sending && (
                  <p role="status" className="text-[12px] text-[var(--color-text-secondary)]">
                    AI đang xử lý câu hỏi của bạn…
                  </p>
                )}

                {sendError && (
                  <div
                    role="alert"
                    className="rounded-lg border border-red-200 bg-red-50 p-2.5 text-[12px] text-red-800"
                  >
                    {sendError}
                  </div>
                )}
              </div>

              <form
                onSubmit={handleSend}
                className="flex items-center gap-2 rounded-b-[14px] border-t border-[var(--color-border-default)] bg-[var(--color-bg-surface)] p-3"
              >
                <input
                  type="text"
                  value={input}
                  maxLength={600}
                  disabled={loadingConv || sending}
                  onChange={(event) => setInput(event.target.value)}
                  placeholder="Hỏi AI (VD: Giải thích đơn giản hơn, trả lời bằng tiếng Anh, cho ví dụ khác…)"
                  className="min-w-0 flex-1 rounded-[10px] border border-[var(--color-border-default)] bg-white px-3 py-2 text-[13px] text-[var(--color-text-primary)] focus:border-[var(--color-action-teacher)] focus:outline-none"
                />
                <WiseFiButton
                  type="submit"
                  variant="primary"
                  disabled={loadingConv || sending || !input.trim()}
                >
                  {sending ? 'Đang gửi…' : 'Gửi'}
                </WiseFiButton>
              </form>
            </>
          )}
        </div>
      </div>
    </section>
  )
}
