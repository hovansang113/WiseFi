import { useEffect, useMemo, useRef, useState } from 'react'
import { cn } from '../lib/utils.js'
import {
  NOTIFICATION_TYPES,
  buildNotificationSubtitle,
  extractActorInitials,
  formatRelativeTimeVi,
  formatUnreadBadgeCount,
  groupNotificationsByTime,
} from '../lib/notification-presenter.js'

function BellSvg({ active }) {
  return (
    <svg
      viewBox="0 0 24 24"
      className={cn(
        'size-[19px] transition-colors',
        active
          ? 'fill-[#1877f2] text-[#1877f2]'
          : 'fill-current text-[var(--color-text-primary)] dark:text-[#e4e6eb]',
      )}
      aria-hidden="true"
    >
      <path d="M12 2a7 7 0 0 0-7 7v3.528c0 .623-.218 1.226-.617 1.705L3.16 15.698A1.5 1.5 0 0 0 4.312 18h15.376a1.5 1.5 0 0 0 1.152-2.302l-1.223-1.465A2.667 2.667 0 0 1 19 12.528V9a7 7 0 0 0-7-7Zm-2.874 17.5a3 3 0 0 0 5.748 0H9.126Z" />
    </svg>
  )
}

function EventTypeBadge({ type }) {
  switch (type) {
    case NOTIFICATION_TYPES.RESULTS_READY:
    case NOTIFICATION_TYPES.RESULT_UPDATED:
      return (
        <span
          className="absolute -bottom-0.5 -right-0.5 flex size-[22px] items-center justify-center rounded-full bg-[#16a34a] text-white ring-2 ring-[var(--color-bg-surface)] dark:ring-[#242526]"
          aria-hidden="true"
        >
          <svg viewBox="0 0 16 16" className="size-3 fill-none stroke-current stroke-[2.2]">
            <path d="M3.5 8.5 6.5 11.5 12.5 4.5" strokeLinecap="round" strokeLinejoin="round" />
          </svg>
        </span>
      )
    case NOTIFICATION_TYPES.DEADLINE_REMINDER:
      return (
        <span
          className="absolute -bottom-0.5 -right-0.5 flex size-[22px] items-center justify-center rounded-full bg-[#f59e0b] text-white ring-2 ring-[var(--color-bg-surface)] dark:ring-[#242526]"
          aria-hidden="true"
        >
          <svg viewBox="0 0 16 16" className="size-3 fill-none stroke-current stroke-[2]">
            <circle cx="8" cy="8" r="5.5" />
            <path d="M8 5.2v3l2 1.3" strokeLinecap="round" strokeLinejoin="round" />
          </svg>
        </span>
      )
    case NOTIFICATION_TYPES.AI_GRADING_READY:
      return (
        <span
          className="absolute -bottom-0.5 -right-0.5 flex size-[22px] items-center justify-center rounded-full bg-[#7c3aed] text-white ring-2 ring-[var(--color-bg-surface)] dark:ring-[#242526]"
          aria-hidden="true"
        >
          <svg viewBox="0 0 16 16" className="size-3 fill-current">
            <path d="M8 1.5 9.6 6.4 14.5 8 9.6 9.6 8 14.5 6.4 9.6 1.5 8 6.4 6.4 8 1.5Z" />
          </svg>
        </span>
      )
    case NOTIFICATION_TYPES.CLASS_JOINED:
    case NOTIFICATION_TYPES.STUDENT_JOINED_CLASS:
      return (
        <span
          className="absolute -bottom-0.5 -right-0.5 flex size-[22px] items-center justify-center rounded-full bg-[#0891b2] text-white ring-2 ring-[var(--color-bg-surface)] dark:ring-[#242526]"
          aria-hidden="true"
        >
          <svg viewBox="0 0 16 16" className="size-3 fill-none stroke-current stroke-[1.9]">
            <circle cx="6.2" cy="5.5" r="2.2" />
            <path d="M2.5 13c.4-2.1 1.9-3.3 3.7-3.3s3.3 1.2 3.7 3.3" strokeLinecap="round" />
            <path d="M12.2 6.2v4M10.2 8.2h4" strokeLinecap="round" />
          </svg>
        </span>
      )
    case NOTIFICATION_TYPES.ASSIGNMENT_CREATED:
    default:
      return (
        <span
          className="absolute -bottom-0.5 -right-0.5 flex size-[22px] items-center justify-center rounded-full bg-[#1877f2] text-white ring-2 ring-[var(--color-bg-surface)] dark:ring-[#242526]"
          aria-hidden="true"
        >
          <svg viewBox="0 0 16 16" className="size-3 fill-none stroke-current stroke-[2]">
            <path
              d="M4.5 2.5h5l3 3v8h-8v-11Z"
              strokeLinecap="round"
              strokeLinejoin="round"
            />
            <path d="M6.5 8h4M6.5 10.5h3" strokeLinecap="round" />
          </svg>
        </span>
      )
  }
}

function AvatarTone({ item }) {
  const initials = extractActorInitials(item)
  const palette =
    item?.type === NOTIFICATION_TYPES.RESULTS_READY || item?.type === NOTIFICATION_TYPES.RESULT_UPDATED
      ? 'bg-gradient-to-br from-[#dcfce7] to-[#bbf7d0] text-[#166534]'
      : item?.type === NOTIFICATION_TYPES.DEADLINE_REMINDER
        ? 'bg-gradient-to-br from-[#fef3c7] to-[#fde68a] text-[#92400e]'
        : item?.type === NOTIFICATION_TYPES.AI_GRADING_READY
          ? 'bg-gradient-to-br from-[#ede9fe] to-[#ddd6fe] text-[#5b21b6]'
          : item?.type === NOTIFICATION_TYPES.CLASS_JOINED ||
              item?.type === NOTIFICATION_TYPES.STUDENT_JOINED_CLASS
            ? 'bg-gradient-to-br from-[#cffafe] to-[#a5f3fc] text-[#155e75]'
            : 'bg-gradient-to-br from-[#dbeafe] to-[#bfdbfe] text-[#1d4ed8]'

  return (
    <div className="relative size-[52px] shrink-0">
      <div
        className={cn(
          'flex size-full items-center justify-center rounded-full text-[14px] font-bold tracking-tight select-none',
          palette,
        )}
      >
        {initials}
      </div>
      <EventTypeBadge type={item?.type} />
    </div>
  )
}

export function NotificationBellPopover({
  notifications,
  onNavigateTarget,
  className,
}) {
  const [open, setOpen] = useState(false)
  const [menuOpen, setMenuOpen] = useState(false)
  const [nowMs, setNowMs] = useState(() => Date.now())
  const containerRef = useRef(null)

  const {
    items = [],
    unreadCount = 0,
    hasMore = false,
    loading = false,
    error = false,
    filter = 'all',
    autoRefreshEnabled = true,
    setAutoRefreshEnabled,
    changeFilter,
    loadMore,
    showAllHistory,
    refresh,
    refreshSilent,
    markNotificationRead,
    markAllRead,
  } = notifications || {}

  useEffect(() => {
    if (!open) {
      setMenuOpen(false)
      return undefined
    }
    setNowMs(Date.now())
    refreshSilent?.()

    function handleOutsideMouseDown(event) {
      if (containerRef.current && !containerRef.current.contains(event.target)) {
        setOpen(false)
      }
    }

    function handleKeyDown(event) {
      if (event.key === 'Escape') {
        setOpen(false)
      }
    }

    document.addEventListener('mousedown', handleOutsideMouseDown)
    document.addEventListener('keydown', handleKeyDown)
    return () => {
      document.removeEventListener('mousedown', handleOutsideMouseDown)
      document.removeEventListener('keydown', handleKeyDown)
    }
  }, [open, refreshSilent])

  const badgeLabel = formatUnreadBadgeCount(unreadCount)
  const groupedSections = useMemo(
    () => groupNotificationsByTime(items, nowMs),
    [items, nowMs],
  )

  const handleItemClick = async (item) => {
    if (!item) return
    if (!item.isRead) {
      await markNotificationRead?.(item.id)
    }
    setOpen(false)
    if (item.targetUrl) {
      onNavigateTarget?.(item.targetUrl, item)
    }
  }

  return (
    <div ref={containerRef} className={cn('relative', className)}>
      <button
        type="button"
        onClick={() => setOpen((prev) => !prev)}
        aria-label={
          unreadCount > 0
            ? `Thông báo (${unreadCount} chưa đọc)`
            : 'Thông báo'
        }
        aria-haspopup="dialog"
        aria-expanded={open}
        className={cn(
          'relative inline-flex size-9 cursor-pointer items-center justify-center rounded-full border transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#1877f2]',
          open
            ? 'border-[#bfdbfe] bg-[#e7f3ff] dark:border-[#263951] dark:bg-[#263951]'
            : 'border-[var(--color-border-default)] bg-[#f0f2f5] hover:bg-[#e4e6eb] dark:border-white/10 dark:bg-[#3a3b3c] dark:hover:bg-[#4e4f50]',
        )}
      >
        <BellSvg active={open} />
        {badgeLabel && (
          <span
            data-testid="notification-unread-badge"
            className="absolute -right-1 -top-1 inline-flex min-h-[18px] min-w-[18px] items-center justify-center rounded-full bg-[#e41e3f] px-1 text-[11px] font-bold leading-none text-white ring-2 ring-[var(--color-bg-surface)] dark:ring-[#242526]"
          >
            {badgeLabel}
          </span>
        )}
      </button>

      {open && (
        <section
          role="dialog"
          aria-label="Danh sách thông báo"
          className="fixed right-3 top-[60px] z-50 flex max-h-[min(82vh,640px)] w-[calc(100vw-24px)] flex-col overflow-hidden rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] text-[var(--color-text-primary)] shadow-[0_12px_28px_0_rgba(0,0,0,0.2),0_2px_4px_0_rgba(0,0,0,0.1)] sm:absolute sm:right-0 sm:top-[calc(100%+10px)] sm:w-[392px] dark:border-white/10 dark:bg-[#242526] dark:text-[#e4e6eb]"
        >
          {/* Facebook-style Popover Header */}
          <div className="px-4 pb-2.5 pt-3.5">
            <div className="flex items-center justify-between gap-2">
              <h2 className="text-[22px] font-bold leading-7 tracking-[-0.01em]">
                Thông báo
              </h2>

              <div className="relative">
                <button
                  type="button"
                  onClick={() => setMenuOpen((prev) => !prev)}
                  aria-label="Tùy chọn thông báo"
                  aria-expanded={menuOpen}
                  className="inline-flex size-8 cursor-pointer items-center justify-center rounded-full text-[var(--color-text-secondary)] transition-colors hover:bg-[#f0f2f5] dark:text-[#b0b3b8] dark:hover:bg-[#3a3b3c]"
                >
                  <svg viewBox="0 0 20 20" className="size-5 fill-current" aria-hidden="true">
                    <circle cx="4.5" cy="10" r="1.6" />
                    <circle cx="10" cy="10" r="1.6" />
                    <circle cx="15.5" cy="10" r="1.6" />
                  </svg>
                </button>

                {menuOpen && (
                  <div
                    role="menu"
                    className="absolute right-0 top-[calc(100%+4px)] z-10 w-[236px] rounded-[12px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] p-1.5 shadow-[0_8px_24px_rgba(0,0,0,0.16)] dark:border-white/10 dark:bg-[#2f3031]"
                  >
                    <button
                      type="button"
                      role="menuitem"
                      disabled={unreadCount === 0}
                      onClick={() => {
                        setMenuOpen(false)
                        void markAllRead?.()
                      }}
                      className="flex w-full cursor-pointer items-center gap-2.5 rounded-[8px] px-3 py-2 text-left text-[13px] font-medium transition-colors hover:bg-[#f0f2f5] disabled:cursor-not-allowed disabled:opacity-50 dark:hover:bg-[#3a3b3c]"
                    >
                      <span aria-hidden="true">✓</span>
                      <span>Đánh dấu tất cả là đã đọc</span>
                    </button>
                    <button
                      type="button"
                      role="menuitem"
                      onClick={() => {
                        setAutoRefreshEnabled?.(!autoRefreshEnabled)
                        setMenuOpen(false)
                      }}
                      className="flex w-full cursor-pointer items-center gap-2.5 rounded-[8px] px-3 py-2 text-left text-[13px] font-medium transition-colors hover:bg-[#f0f2f5] dark:hover:bg-[#3a3b3c]"
                    >
                      <span aria-hidden="true">⚙</span>
                      <span>
                        Cài đặt thông báo ({autoRefreshEnabled ? 'Tự cập nhật: Bật' : 'Tự cập nhật: Tắt'})
                      </span>
                    </button>
                  </div>
                )}
              </div>
            </div>

            {/* Filter Pills: Tất cả | Chưa đọc */}
            <div className="mt-2.5 flex items-center gap-2" role="tablist" aria-label="Bộ lọc thông báo">
              <button
                type="button"
                role="tab"
                aria-selected={filter === 'all'}
                onClick={() => changeFilter?.('all')}
                className={cn(
                  'cursor-pointer rounded-full px-3.5 py-1.5 text-[14px] font-semibold transition-colors',
                  filter === 'all'
                    ? 'bg-[#e7f3ff] text-[#1877f2] dark:bg-[#263951] dark:text-[#4599ff]'
                    : 'text-[var(--color-text-primary)] hover:bg-[#f0f2f5] dark:text-[#e4e6eb] dark:hover:bg-[#3a3b3c]',
                )}
              >
                Tất cả
              </button>
              <button
                type="button"
                role="tab"
                aria-selected={filter === 'unread'}
                onClick={() => changeFilter?.('unread')}
                className={cn(
                  'cursor-pointer rounded-full px-3.5 py-1.5 text-[14px] font-semibold transition-colors',
                  filter === 'unread'
                    ? 'bg-[#e7f3ff] text-[#1877f2] dark:bg-[#263951] dark:text-[#4599ff]'
                    : 'text-[var(--color-text-primary)] hover:bg-[#f0f2f5] dark:text-[#e4e6eb] dark:hover:bg-[#3a3b3c]',
                )}
              >
                Chưa đọc
              </button>
            </div>
          </div>

          {/* Scrollable Notification Feed */}
          <div className="min-h-0 flex-1 overflow-y-auto px-2 pb-3">
            {loading && items.length === 0 ? (
              <div className="space-y-2 px-2 py-3" aria-busy="true">
                {[0, 1, 2].map((idx) => (
                  <div key={idx} className="flex items-center gap-3 py-1.5">
                    <div className="size-[52px] shrink-0 animate-pulse rounded-full bg-[#e4e6eb] dark:bg-[#3a3b3c]" />
                    <div className="flex-1 space-y-2">
                      <div className="h-3.5 w-4/5 animate-pulse rounded bg-[#e4e6eb] dark:bg-[#3a3b3c]" />
                      <div className="h-3 w-1/3 animate-pulse rounded bg-[#e4e6eb] dark:bg-[#3a3b3c]" />
                    </div>
                  </div>
                ))}
              </div>
            ) : error && items.length === 0 ? (
              <div className="px-4 py-10 text-center">
                <p className="text-[14px] font-semibold">Không thể tải thông báo</p>
                <p className="mt-1 text-[13px] text-[var(--color-text-secondary)] dark:text-[#b0b3b8]">
                  Vui lòng kiểm tra kết nối mạng và thử lại.
                </p>
                <button
                  type="button"
                  onClick={() => refresh?.()}
                  className="mt-3 cursor-pointer rounded-[8px] bg-[#e7f3ff] px-3.5 py-1.5 text-[13px] font-semibold text-[#1877f2] hover:bg-[#dbeafe]"
                >
                  Thử lại
                </button>
              </div>
            ) : groupedSections.length === 0 ? (
              <div className="px-4 py-12 text-center">
                <p className="text-[15px] font-semibold">
                  {filter === 'unread' ? 'Không có thông báo chưa đọc' : 'Chưa có thông báo nào'}
                </p>
                <p className="mt-1 text-[13px] text-[var(--color-text-secondary)] dark:text-[#b0b3b8]">
                  {filter === 'unread'
                    ? 'Bạn đã xem hết tất cả các thông báo gần đây.'
                    : 'Khi có bài tập mới, kết quả chấm điểm hoặc nhắc hạn nộp, thông báo sẽ xuất hiện tại đây.'}
                </p>
                {filter === 'unread' && (
                  <button
                    type="button"
                    onClick={() => changeFilter?.('all')}
                    className="mt-3 cursor-pointer rounded-[8px] bg-[#f0f2f5] px-3.5 py-1.5 text-[13px] font-semibold hover:bg-[#e4e6eb] dark:bg-[#3a3b3c]"
                  >
                    Xem tất cả thông báo
                  </button>
                )}
              </div>
            ) : (
              <div className="space-y-2">
                {groupedSections.map((section, sectionIndex) => (
                  <div key={section.id}>
                    <div className="flex items-center justify-between px-2 pb-1 pt-1.5">
                      <h3 className="text-[15px] font-semibold">{section.label}</h3>
                      {sectionIndex === 0 && (
                        <button
                          type="button"
                          onClick={() => showAllHistory?.()}
                          className="cursor-pointer rounded-[6px] px-2 py-1 text-[13px] font-medium text-[#1877f2] transition-colors hover:bg-[#f0f2f5] dark:text-[#4599ff] dark:hover:bg-[#3a3b3c]"
                        >
                          Xem tất cả
                        </button>
                      )}
                    </div>

                    <ul className="space-y-0.5">
                      {section.items.map((item) => {
                        const subtitle = buildNotificationSubtitle(item)
                        const relativeTime = formatRelativeTimeVi(item.createdAt, nowMs)
                        return (
                          <li key={item.id}>
                            <button
                              type="button"
                              onClick={() => void handleItemClick(item)}
                              className="flex w-full cursor-pointer items-center gap-3 rounded-[10px] px-2 py-2 text-left transition-colors hover:bg-[#f0f2f5] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#1877f2] dark:hover:bg-[#3a3b3c]"
                            >
                              <AvatarTone item={item} />

                              <div className="min-w-0 flex-1 space-y-0.5">
                                <p
                                  className={cn(
                                    'line-clamp-3 text-[13.5px] leading-[18px]',
                                    item.isRead
                                      ? 'font-normal text-[var(--color-text-secondary)] dark:text-[#b0b3b8]'
                                      : 'font-semibold text-[var(--color-text-primary)] dark:text-[#e4e6eb]',
                                  )}
                                >
                                  {item.message}
                                </p>
                                {subtitle && (
                                  <p className="truncate text-[12px] text-[var(--color-text-muted)] dark:text-[#9ca3af]">
                                    {subtitle}
                                  </p>
                                )}
                                <p
                                  className={cn(
                                    'text-[12px]',
                                    item.isRead
                                      ? 'font-normal text-[var(--color-text-muted)] dark:text-[#8a8d91]'
                                      : 'font-semibold text-[#1877f2] dark:text-[#4599ff]',
                                  )}
                                >
                                  {relativeTime}
                                </p>
                              </div>

                              <div className="flex w-4 shrink-0 items-center justify-center">
                                {!item.isRead && (
                                  <span
                                    className="size-3 rounded-full bg-[#1877f2]"
                                    aria-label="Chưa đọc"
                                  />
                                )}
                              </div>
                            </button>
                          </li>
                        )
                      })}
                    </ul>
                  </div>
                ))}

                {hasMore && (
                  <div className="px-2 pt-2">
                    <button
                      type="button"
                      onClick={() => loadMore?.()}
                      className="w-full cursor-pointer rounded-[8px] bg-[#e4e6eb] py-2 text-[14px] font-semibold text-[var(--color-text-primary)] transition-colors hover:bg-[#d8dadf] dark:bg-[#3a3b3c] dark:text-[#e4e6eb] dark:hover:bg-[#4e4f50]"
                    >
                      Xem thông báo trước đó
                    </button>
                  </div>
                )}
              </div>
            )}
          </div>
        </section>
      )}
    </div>
  )
}
