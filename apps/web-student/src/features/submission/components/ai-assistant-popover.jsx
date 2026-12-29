import { useEffect, useMemo, useRef, useState } from 'react'
import { WiseFiBadge, WiseFiButton } from '../../dashboard/components/wisefi-primitives.jsx'
import { submissionApi } from '../api/submission-api.js'
import { FormattedMessage } from './formatted-message.jsx'

export function formatAiError(err) {
  if (!err) return 'Không thể kết nối tới máy chủ. Vui lòng thử lại.'
  if (err.name === 'AbortError' || err.status === 504) {
    return 'AI phản hồi quá lâu (hết thời gian chờ). Bạn có thể thử gửi lại.'
  }
  switch (err.status) {
    case 429:
      return 'Dịch vụ AI đã đạt giới hạn lượt gọi hiện tại. Vui lòng thử lại sau ít phút.'
    case 503:
      return 'Trợ lý AI hiện chưa được kích hoạt trên máy chủ.'
    case 400:
    case 422:
      return 'Nội dung câu hỏi chưa hợp lệ. Vui lòng kiểm tra lại.'
    case 409:
      return 'Kết quả bài làm chưa được công bố nên chưa thể sử dụng trợ lý AI.'
    case 500:
    case 502:
      return 'Máy chủ AI đang gặp sự cố tạm thời. Bạn có thể thử gửi lại.'
    default:
      return 'Không thể kết nối tới máy chủ. Vui lòng kiểm tra mạng và thử lại.'
  }
}

function computeDesktopPosition(anchorRect) {
  if (typeof window === 'undefined' || !anchorRect) {
    return { right: 24, bottom: 24 }
  }
  const width = 380
  const height = 460
  const margin = 16
  const vw = window.innerWidth
  const vh = window.innerHeight

  let left = anchorRect.right - width
  if (left < margin) left = margin
  if (left + width > vw - margin) left = Math.max(margin, vw - width - margin)

  let top = anchorRect.bottom + 8
  if (top + height > vh - margin) {
    top = Math.max(margin, anchorRect.top - height - 8)
  }
  return { top, left }
}

export function AiAssistantPopover({
  assignmentId,
  target,
  anchorRect = null,
  onClose,
  onUnauthorized,
}) {
  const [messages, setMessages] = useState([])
  const [convContext, setConvContext] = useState(null)
  const [input, setInput] = useState('')
  const [loading, setLoading] = useState(false)
  const [sending, setSending] = useState(false)
  const [minimized, setMinimized] = useState(false)
  const [error, setError] = useState('')
  const initializedKeyRef = useRef(null)
  const scrollRef = useRef(null)

  const targetKey = target ? `${assignmentId}:${target.questionId}` : null

  useEffect(() => {
    if (!target || !targetKey) return
    if (initializedKeyRef.current === targetKey) return
    initializedKeyRef.current = targetKey

    let active = true
    setMessages([])
    setConvContext(null)
    setInput('')
    setError('')
    setMinimized(false)
    setLoading(true)

    submissionApi
      .askAiAssistant(assignmentId, { questionId: target.questionId })
      .then((res) => {
        if (!active) return
        setMessages(res.messages || [])
        setConvContext(res)
      })
      .catch(async (err) => {
        if (!active) return
        if (err?.status === 401) {
          await onUnauthorized?.()
          return
        }
        setError(formatAiError(err))
      })
      .finally(() => {
        if (active) setLoading(false)
      })

    return () => {
      active = false
    }
  }, [assignmentId, onUnauthorized, target, targetKey])

  useEffect(() => {
    if (scrollRef.current) {
      scrollRef.current.scrollTop = scrollRef.current.scrollHeight
    }
  }, [messages, loading, sending])

  const desktopPos = useMemo(() => computeDesktopPosition(anchorRect), [anchorRect])

  if (!target) return null

  async function retryInitial() {
    if (loading || sending) return
    setError('')
    setLoading(true)
    try {
      const res = await submissionApi.askAiAssistant(assignmentId, {
        questionId: target.questionId,
      })
      setMessages(res.messages || [])
      setConvContext(res)
    } catch (err) {
      if (err?.status === 401) {
        await onUnauthorized?.()
        return
      }
      setError(formatAiError(err))
    } finally {
      setLoading(false)
    }
  }

  async function sendFollowUp(event) {
    event.preventDefault()
    const trimmed = input.trim()
    if (!trimmed || sending || loading) return
    setError('')
    setSending(true)
    const optimistic = { id: `tmp-${Date.now()}`, role: 'user', content: trimmed }
    setMessages((prev) => [...prev, optimistic])
    setInput('')
    try {
      const res = await submissionApi.askAiAssistant(assignmentId, {
        questionId: target.questionId,
        message: trimmed,
      })
      setMessages(res.messages || [])
      setConvContext(res)
    } catch (err) {
      if (err?.status === 401) {
        await onUnauthorized?.()
        return
      }
      setMessages((prev) => prev.filter((item) => item.id !== optimistic.id))
      setInput(trimmed)
      setError(formatAiError(err))
    } finally {
      setSending(false)
    }
  }

  return (
    <>
      <div
        className="fixed inset-0 z-40 bg-slate-900/25 sm:hidden"
        aria-hidden="true"
        onClick={onClose}
      />
      <section
        role="dialog"
        aria-label={`Trợ lý AI cho ${target.label}`}
        style={
          typeof window !== 'undefined' && window.innerWidth >= 640
            ? desktopPos
            : undefined
        }
        className={`fixed inset-x-0 bottom-0 z-50 flex flex-col border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] shadow-xl sm:inset-x-auto sm:bottom-auto sm:w-[380px] sm:rounded-[14px] ${
          minimized
            ? 'rounded-t-[14px]'
            : 'max-h-[82vh] rounded-t-[16px] sm:max-h-[460px]'
        }`}
      >
        <header className="flex items-start justify-between gap-2 border-b border-[var(--color-border-default)] px-3.5 py-2.5">
          <div className="min-w-0 space-y-0.5">
            <div className="flex flex-wrap items-center gap-1.5">
              <span className="text-[13px] font-bold text-[var(--color-text-primary)]">
                ✨ AI Assistant
              </span>
              <WiseFiBadge tone="blue">{target.label}</WiseFiBadge>
              {target.topic && <WiseFiBadge tone="gray">{target.topic}</WiseFiBadge>}
            </div>
            <p className="truncate text-[12px] text-[var(--color-text-secondary)]">
              {target.prompt}
            </p>
          </div>
          <div className="flex shrink-0 items-center gap-1">
            <button
              type="button"
              onClick={() => setMinimized((prev) => !prev)}
              aria-label={minimized ? 'Mở rộng khung chat' : 'Thu nhỏ khung chat'}
              className="rounded-md px-2 py-1 text-xs font-semibold text-[var(--color-text-secondary)] hover:bg-slate-100"
            >
              {minimized ? '▢' : '—'}
            </button>
            <button
              type="button"
              onClick={onClose}
              aria-label="Đóng trợ lý AI"
              className="rounded-md px-2 py-1 text-xs font-semibold text-[var(--color-text-secondary)] hover:bg-slate-100"
            >
              ✕
            </button>
          </div>
        </header>

        {!minimized && (
          <>
            <div className="border-b border-[var(--color-border-default)] bg-[var(--color-bg-canvas)] px-3.5 py-2 text-[12px]">
              <p className="truncate text-[var(--color-text-secondary)]">
                <span className="font-semibold text-[var(--color-text-primary)]">Bài làm: </span>
                {convContext?.studentAnswer || target.studentAnswer || 'Chưa có câu trả lời'}
              </p>
              {(convContext?.correctAnswer || target.correctAnswer) && (
                <p className="truncate text-emerald-800">
                  <span className="font-semibold">Đáp án đúng: </span>
                  {convContext?.correctAnswer || target.correctAnswer}
                </p>
              )}
            </div>

            <div ref={scrollRef} className="min-h-[160px] flex-1 space-y-2.5 overflow-y-auto px-3.5 py-3">
              {loading && (
                <p role="status" className="text-[13px] text-[var(--color-text-secondary)]">
                  AI đang phân tích câu trả lời…
                </p>
              )}

              {!loading && messages.length === 0 && !error && (
                <p className="text-[13px] text-[var(--color-text-secondary)]">
                  Chưa có nội dung hội thoại cho câu hỏi này.
                </p>
              )}

              {messages.map((msg) => (
                <div
                  key={msg.id}
                  className={`flex flex-col gap-1 ${msg.role === 'user' ? 'items-end' : 'items-start'}`}
                >
                  {msg.offTopic && <WiseFiBadge tone="amber">Ngoài phạm vi câu hỏi</WiseFiBadge>}
                  <div
                    className={`max-w-[90%] break-words rounded-[12px] px-3 py-2 ${
                      msg.role === 'user'
                        ? 'bg-[var(--color-action-teacher)] text-white'
                        : 'border border-[var(--color-border-default)] bg-[var(--color-bg-canvas)] text-[var(--color-text-primary)]'
                    }`}
                  >
                    <FormattedMessage content={msg.content} isUser={msg.role === 'user'} />
                  </div>
                </div>
              ))}

              {sending && (
                <p role="status" className="text-[12px] text-[var(--color-text-secondary)]">
                  Đang trả lời…
                </p>
              )}

              {error && (
                <div role="alert" className="space-y-1.5 rounded-lg border border-red-200 bg-red-50 p-2.5 text-[12px] text-red-800">
                  <p>{error}</p>
                  {messages.length === 0 && (
                    <WiseFiButton variant="outline" onClick={retryInitial}>
                      Thử lại
                    </WiseFiButton>
                  )}
                </div>
              )}
            </div>

            <form
              onSubmit={sendFollowUp}
              className="flex items-center gap-2 border-t border-[var(--color-border-default)] p-3"
            >
              <input
                type="text"
                value={input}
                maxLength={600}
                disabled={loading || sending}
                onChange={(event) => setInput(event.target.value)}
                placeholder="Hỏi thêm về câu này…"
                className="min-w-0 flex-1 rounded-[10px] border border-[var(--color-border-default)] bg-white px-3 py-1.5 text-[13px] text-[var(--color-text-primary)] focus:border-[var(--color-action-teacher)] focus:outline-none"
              />
              <WiseFiButton
                type="submit"
                variant="primary"
                disabled={loading || sending || !input.trim()}
              >
                Gửi
              </WiseFiButton>
            </form>
          </>
        )}
      </section>
    </>
  )
}
