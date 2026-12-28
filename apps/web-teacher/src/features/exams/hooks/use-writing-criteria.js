import { useEffect, useState } from 'react'
import { writingCriteriaApi } from '../api/writing-criteria-api.js'

export function useWritingCriteria() {
  const [version, setVersion] = useState(0)
  const [library, setLibrary] = useState({ items: [], loading: true, error: false })

  useEffect(() => {
    const controller = new AbortController()
    setLibrary((current) => ({ ...current, loading: true, error: false }))
    writingCriteriaApi.list(controller.signal).then(
      (items) => { if (!controller.signal.aborted) setLibrary({ items, loading: false, error: false }) },
      () => { if (!controller.signal.aborted) setLibrary({ items: [], loading: false, error: true }) },
    )
    return () => controller.abort()
  }, [version])

  return { ...library, reload: () => setVersion((value) => value + 1) }
}
