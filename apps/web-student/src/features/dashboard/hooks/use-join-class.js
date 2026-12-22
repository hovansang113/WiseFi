import { useCallback, useEffect, useRef, useState } from 'react'
import { studentClassroomApi } from '../api/student-classroom-api.js'
import {
  getJoinClassErrorMessage,
  normalizeJoinCode,
  resolveJoinErrorCode,
  validateJoinCode,
} from '../lib/join-code.js'

export function useJoinClass({ initialCode = '', onJoined, onUnauthorized } = {}) {
  const [code, setCode] = useState(() => normalizeJoinCode(initialCode))
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState(null)
  const [joinedClasses, setJoinedClasses] = useState([])
  const submittingRef = useRef(false)

  useEffect(() => {
    if (initialCode) {
      setCode(normalizeJoinCode(initialCode))
      setError(null)
    }
  }, [initialCode])

  const updateCode = useCallback((nextValue) => {
    setCode(nextValue)
    setError((prev) => (prev ? null : prev))
  }, [])

  const submitJoin = useCallback(
    async (event) => {
      event?.preventDefault?.()
      if (submittingRef.current) return null

      const validation = validateJoinCode(code)
      if (!validation.valid) {
        setError({
          errorCode: validation.errorCode,
          message: validation.message,
        })
        return null
      }

      submittingRef.current = true
      setSubmitting(true)
      setError(null)

      try {
        const joined = await studentClassroomApi.joinClassByCode(validation.normalized)
        setJoinedClasses((prev) => [
          joined,
          ...prev.filter((item) => item.id !== joined.id),
        ])
        setCode('')
        Promise.resolve(onJoined?.(joined)).catch(() => {})
        return joined
      } catch (failure) {
        if (failure?.status === 401) {
          await onUnauthorized?.()
          return null
        }
        const errorCode = resolveJoinErrorCode(failure)
        setError({
          errorCode,
          message: getJoinClassErrorMessage(failure),
        })
        return null
      } finally {
        submittingRef.current = false
        setSubmitting(false)
      }
    },
    [code, onJoined, onUnauthorized],
  )

  return {
    code,
    updateCode,
    submitting,
    error,
    joinedClasses,
    lastJoined: joinedClasses[0] || null,
    submitJoin,
  }
}
