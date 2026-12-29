import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import { WiseFiBadge, WiseFiButton } from '../../dashboard/components/wisefi-primitives.jsx'
import { submissionApi } from '../api/submission-api.js'
import { formatAiError } from '../components/ai-assistant-popover.jsx'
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

export function AiConversationsPage({ onOpenAssignmentResults, onBackToDashboard, onUnauthorized }) {
  const [items, setItems] = useState([])
  const [loadingList, setLoadingList] = useState(true)
  const [listError, setListError] = useState(false)
  const [searchQuery, setSearchQuery] = useState('')
  const [expandedExams, setExpandedExams] = useState({})

  const [selectedSummary, setSelectedSummary] = useState(null)
  const [conversation, setConversation] = useState(null)
  const [loadingConv, setLoadingConv] = useState(false)
  const [convError, setConvError] = useState('')

  const [input, setInput] = useState('')
  const [sending, setSending] = useState(false)
  const [sendError, setSendError] = useState('')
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
      if (!silent && list.length > 0) {
        setSelectedSummary((prev) => prev || list[0])
      }
    } catch (err) {
      if (err?.status === 401) {
        await onUnauthorized?.()
        return
      }
      if (!silent) setListError(true)
    } finally {
      if (!silent) setLoadingList(false)
    }
  }, [onUnauthorized])

  useEffect(() => {
    loadConversations()
  }, [loadConversations])

  const loadSelectedConversation = useCallback(async (summary) => {
    if (!summary) {
      setConversation(null)
      return
    }
    setLoadingConv(true)
    setConvError('')
    setSendError('')
    try {
      const data = await submissionApi.getAiConversation(summary.assignmentId, summary.questionId)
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
    if (selectedSummary) {
      loadSelectedConversation(selectedSummary)
    }
  }, [loadSelectedConversation, selectedSummary])

  useEffect(() => {
    if (scrollRef.current) {
      scrollRef.current.scrollTop = scrollRef.current.scrollHeight
    }
  }, [conversation?.messages, sending])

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
    if (!trimmed || !selectedSummary || sending || loadingConv) return
    setSendError('')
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
          Không thể tải lịch sử hội thoại AI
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

  const hasMobileSelection = Boolean(selectedSummary)

  return (
    <section className="space-y-4 rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] p-4 sm:p-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-[20px] font-bold text-[var(--color-text-primary)]">
            Chủ điểm yếu & AI
          </h1>
          <p className="mt-0.5 text-[13px] text-[var(--color-text-secondary)]">
            Hội thoại được nhóm theo từng bài thi và câu hỏi để bạn dễ tra cứu và tiếp tục hỏi đáp.
          </p>
        </div>
        <WiseFiButton variant="outline" onClick={onBackToDashboard}>
          ← Lớp học của tôi
        </WiseFiButton>
      </div>

      {items.length === 0 ? (
        <div className="rounded-[14px] border border-dashed border-[var(--color-border-default)] bg-[var(--color-bg-canvas)] px-6 py-12 text-center">
          <p className="text-[14px] font-medium text-[var(--color-text-primary)]">
            Bạn chưa có cuộc hội thoại AI nào.
          </p>
          <p className="mt-1 text-[13px] text-[var(--color-text-secondary)]">
            Hãy mở trang kết quả bài làm và chọn “Ask AI assistant” ở câu hỏi bạn muốn tìm hiểu thêm.
          </p>
        </div>
      ) : (
        <div className="grid gap-4 lg:grid-cols-[360px_1fr]">
          {/* Level 1 & Level 2: Exam groups & compact question list */}
          <div
            className={`min-w-0 space-y-3 ${hasMobileSelection ? 'hidden lg:block' : 'block'}`}
          >
            <input
              type="search"
              value={searchQuery}
              onChange={(event) => setSearchQuery(event.target.value)}
              placeholder="Tìm theo bài thi, câu hỏi (q41), chủ điểm…"
              aria-label="Tìm kiếm hội thoại"
              className="w-full rounded-[10px] border border-[var(--color-border-default)] bg-[var(--color-bg-canvas)] px-3 py-2 text-[13px] text-[var(--color-text-primary)] focus:border-[var(--color-action-teacher)] focus:outline-none"
            />

            {groupedExams.length === 0 ? (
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
                            const isActive =
                              selectedSummary?.conversationId === conv.conversationId
                            return (
                              <button
                                key={conv.conversationId}
                                type="button"
                                onClick={() => setSelectedSummary(conv)}
                                className={`flex w-full items-center justify-between gap-2 px-3.5 py-2.5 text-left transition ${
                                  isActive
                                    ? 'bg-[#eff6ff]'
                                    : 'hover:bg-[var(--color-bg-canvas)]'
                                }`}
                              >
                                <div className="min-w-0 space-y-0.5">
                                  <div className="flex flex-wrap items-center gap-1.5">
                                    <span className="text-[12px] font-bold uppercase text-[var(--color-text-teacher)]">
                                      {conv.questionId}
                                    </span>
                                    <span className="truncate text-[12px] text-[var(--color-text-secondary)]">
                                      {conv.topicLabel || conv.questionType}
                                    </span>
                                  </div>
                                  <p className="truncate text-[12px] text-[var(--color-text-muted)]">
                                    {conv.questionPreview}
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
            {!selectedSummary ? (
              <div className="flex min-h-[360px] items-center justify-center p-6 text-center text-[13px] text-[var(--color-text-secondary)]">
                Chọn một câu hỏi ở danh sách bên trái để xem lại và tiếp tục hội thoại.
              </div>
            ) : (
              <>
                <header className="space-y-2 border-b border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-4 py-3.5 rounded-t-[14px]">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <div className="flex flex-wrap items-center gap-2">
                      <button
                        type="button"
                        onClick={() => setSelectedSummary(null)}
                        className="rounded-md border border-[var(--color-border-default)] px-2 py-1 text-xs font-medium text-[var(--color-text-secondary)] lg:hidden"
                      >
                        ← Danh sách
                      </button>
                      <WiseFiBadge tone="blue">{selectedSummary.questionId.toUpperCase()}</WiseFiBadge>
                      <WiseFiBadge tone="gray">
                        {selectedSummary.topicLabel || selectedSummary.questionType}
                      </WiseFiBadge>
                    </div>
                    <WiseFiButton
                      variant="outline"
                      onClick={() => onOpenAssignmentResults?.(selectedSummary.assignmentId)}
                    >
                      Xem kết quả bài làm →
                    </WiseFiButton>
                  </div>
                  <p className="text-[13px] font-medium text-[var(--color-text-primary)]">
                    {conversation?.questionText || selectedSummary.questionPreview}
                  </p>
                  {conversation?.studentAnswer && (
                    <div className="rounded-[8px] border border-[var(--color-border-default)] bg-[var(--color-bg-canvas)] px-3 py-2 text-[12px] text-[var(--color-text-secondary)]">
                      <span className="font-semibold text-[var(--color-text-primary)]">
                        Bài làm của bạn:{' '}
                      </span>
                      <span className="whitespace-pre-wrap">{conversation.studentAnswer}</span>
                    </div>
                  )}
                </header>

                <div
                  ref={scrollRef}
                  className="min-h-[280px] max-h-[480px] flex-1 space-y-3 overflow-y-auto p-4"
                >
                  {loadingConv && (
                    <p role="status" className="text-[13px] text-[var(--color-text-secondary)]">
                      Đang tải lịch sử hội thoại…
                    </p>
                  )}

                  {!loadingConv && convError && (
                    <div role="alert" className="space-y-2 rounded-lg border border-red-200 bg-red-50 p-3 text-[13px] text-red-800">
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
                    (conversation?.messages || []).map((msg) => (
                      <div
                        key={msg.id}
                        className={`flex flex-col gap-1 ${msg.role === 'user' ? 'items-end' : 'items-start'}`}
                      >
                        {msg.offTopic && (
                          <WiseFiBadge tone="amber">Ngoài phạm vi câu hỏi</WiseFiBadge>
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
                    <div role="alert" className="rounded-lg border border-red-200 bg-red-50 p-2.5 text-[12px] text-red-800">
                      {sendError}
                    </div>
                  )}
                </div>

                <form
                  onSubmit={handleSend}
                  className="flex items-center gap-2 border-t border-[var(--color-border-default)] bg-[var(--color-bg-surface)] p-3 rounded-b-[14px]"
                >
                  <input
                    type="text"
                    value={input}
                    maxLength={600}
                    disabled={loadingConv || sending}
                    onChange={(event) => setInput(event.target.value)}
                    placeholder="Hỏi tiếp về câu này (VD: Trả lời bằng tiếng Anh, cho ví dụ khác…)"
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
      )}
    </section>
  )
}
