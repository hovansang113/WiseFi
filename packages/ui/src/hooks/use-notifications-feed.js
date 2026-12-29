import { createContext, createElement, useCallback, useContext, useEffect, useRef, useState } from 'react'

const NotificationsContext = createContext(null)

const DEFAULT_POLL_MS = 45_000
const INITIAL_LIMIT = 20
const EXPANDED_LIMIT = 60

export function useNotificationsFeed({
  enabled = true,
  storageTokenKey,
  fetcher = globalThis.fetch,
  pollIntervalMs = DEFAULT_POLL_MS,
  onUnauthorized,
} = {}) {
  const [filter, setFilter] = useState('all')
  const [limit, setLimit] = useState(INITIAL_LIMIT)
  const [items, setItems] = useState([])
  const [unreadCount, setUnreadCount] = useState(0)
  const [hasMore, setHasMore] = useState(false)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState(false)
  const [autoRefreshEnabled, setAutoRefreshEnabled] = useState(true)
  const onUnauthorizedRef = useRef(onUnauthorized)
  onUnauthorizedRef.current = onUnauthorized

  const getToken = useCallback(() => {
    if (!storageTokenKey || typeof window === 'undefined') return null
    try {
      return window.sessionStorage.getItem(storageTokenKey)
    } catch {
      return null
    }
  }, [storageTokenKey])

  const loadFeed = useCallback(
    async ({ silent = false, targetFilter = filter, targetLimit = limit } = {}) => {
      if (!enabled || typeof fetcher !== 'function') return
      const token = getToken()
      if (storageTokenKey && !token) return

      if (!silent) {
        setLoading(true)
      }
      setError(false)

      try {
        const response = await fetcher(
          `/api/notifications?filter=${encodeURIComponent(targetFilter)}&limit=${targetLimit}`,
          {
            headers: {
              Accept: 'application/json',
              ...(token ? { Authorization: `Bearer ${token}` } : {}),
            },
          },
        )
        if (response.status === 401) {
          await onUnauthorizedRef.current?.()
          return
        }
        if (!response.ok) {
          throw new Error(`HTTP ${response.status}`)
        }
        const data = await response.json()
        setItems(Array.isArray(data?.items) ? data.items : [])
        setUnreadCount(Number(data?.unreadCount) || 0)
        setHasMore(Boolean(data?.hasMore))
      } catch {
        if (!silent) {
          setError(true)
        }
      } finally {
        if (!silent) {
          setLoading(false)
        }
      }
    },
    [enabled, fetcher, filter, getToken, limit, storageTokenKey],
  )

  useEffect(() => {
    if (!enabled) return
    void loadFeed()
  }, [enabled, loadFeed])

  useEffect(() => {
    if (!enabled || !autoRefreshEnabled || pollIntervalMs <= 0) return undefined

    const timer = window.setInterval(() => {
      if (typeof document !== 'undefined' && document.hidden) return
      void loadFeed({ silent: true })
    }, pollIntervalMs)

    function handleVisibilityChange() {
      if (typeof document !== 'undefined' && !document.hidden) {
        void loadFeed({ silent: true })
      }
    }

    document.addEventListener('visibilitychange', handleVisibilityChange)
    return () => {
      window.clearInterval(timer)
      document.removeEventListener('visibilitychange', handleVisibilityChange)
    }
  }, [autoRefreshEnabled, enabled, loadFeed, pollIntervalMs])

  const markNotificationRead = useCallback(
    async (notificationId) => {
      if (notificationId == null) return
      let wasUnread = false
      setItems((prev) => {
        const updated = prev.map((item) => {
          if (item.id === notificationId && !item.isRead) {
            wasUnread = true
            return { ...item, isRead: true }
          }
          return item
        })
        return filter === 'unread' ? updated.filter((item) => !item.isRead) : updated
      })
      if (wasUnread) {
        setUnreadCount((prev) => Math.max(0, prev - 1))
      }

      const token = getToken()
      try {
        const response = await fetcher(`/api/notifications/${notificationId}/read`, {
          method: 'PATCH',
          headers: {
            Accept: 'application/json',
            ...(token ? { Authorization: `Bearer ${token}` } : {}),
          },
        })
        if (response.status === 401) {
          await onUnauthorizedRef.current?.()
          return
        }
        if (response.ok) {
          const payload = await response.json().catch(() => null)
          if (typeof payload?.unreadCount === 'number') {
            setUnreadCount(payload.unreadCount)
          }
        }
      } catch {
        // Keep optimistic UI state and resync on next poll.
      }
    },
    [fetcher, filter, getToken],
  )

  const markAllRead = useCallback(async () => {
    setItems((prev) =>
      filter === 'unread' ? [] : prev.map((item) => ({ ...item, isRead: true })),
    )
    setUnreadCount(0)

    const token = getToken()
    try {
      const response = await fetcher('/api/notifications/read-all', {
        method: 'PATCH',
        headers: {
          Accept: 'application/json',
          ...(token ? { Authorization: `Bearer ${token}` } : {}),
        },
      })
      if (response.status === 401) {
        await onUnauthorizedRef.current?.()
      }
    } catch {
      void loadFeed({ silent: true })
    }
  }, [fetcher, filter, getToken, loadFeed])

  const changeFilter = useCallback((nextFilter) => {
    setFilter(nextFilter)
  }, [])

  const loadMore = useCallback(() => {
    setLimit((prev) => Math.min(100, prev + EXPANDED_LIMIT - INITIAL_LIMIT))
  }, [])

  const showAllHistory = useCallback(() => {
    setFilter('all')
    setLimit(EXPANDED_LIMIT)
  }, [])

  return {
    items,
    unreadCount,
    hasMore,
    loading,
    error,
    filter,
    autoRefreshEnabled,
    setAutoRefreshEnabled,
    changeFilter,
    loadMore,
    showAllHistory,
    refresh: () => loadFeed({ silent: false }),
    refreshSilent: () => loadFeed({ silent: true }),
    markNotificationRead,
    markAllRead,
  }
}

export function NotificationsProvider({ children, ...options }) {
  const feed = useNotificationsFeed(options)
  return createElement(NotificationsContext.Provider, { value: feed }, children)
}

export function useNotifications() {
  return useContext(NotificationsContext)
}
