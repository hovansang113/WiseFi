import { useEffect, useRef, useState } from 'react'
import { WiseFiButton } from '../../dashboard/components/wisefi-primitives.jsx'
import { writingDraftApi } from '../api/writing-draft-api.js'

function closePlayback(playback) {
  const current = playback.current
  if (!current) return
  playback.current = null
  current.request.abort()
  void current.context.close().catch(() => {})
}

export function ListeningPlayer({ assignmentId, enabled, stopOnHidden }) {
  const playback = useRef(null)
  const [status, setStatus] = useState(null)
  const [phase, setPhase] = useState('idle')
  const [error, setError] = useState('')
  const [retry, setRetry] = useState(0)

  useEffect(() => {
    const controller = new AbortController()
    writingDraftApi.getListeningStatus(assignmentId, controller.signal).then(
      (value) => { if (!controller.signal.aborted) setStatus(value) },
      (failure) => {
        if (!controller.signal.aborted) {
          setError(failure.status === 404 ? 'Bài này chưa có tệp nghe.' : 'Không tải được số lượt nghe.')
        }
      },
    )
    return () => {
      controller.abort()
      closePlayback(playback)
    }
  }, [assignmentId, retry])

  useEffect(() => {
    if (!enabled && playback.current) {
      closePlayback(playback)
      setPhase('idle')
    }
    if (!stopOnHidden) return undefined
    function onVisibilityChange() {
      if (document.hidden && playback.current) {
        closePlayback(playback)
        setPhase('idle')
        setRetry((previous) => previous + 1)
      }
    }
    document.addEventListener('visibilitychange', onVisibilityChange)
    return () => document.removeEventListener('visibilitychange', onVisibilityChange)
  }, [enabled, stopOnHidden])

  async function play() {
    if (!enabled || !status?.remainingPlays || playback.current) return
    setError('')
    setPhase('loading')
    let current
    try {
      current = { context: new AudioContext(), request: new AbortController() }
      playback.current = current
      await current.context.resume()
      if (playback.current !== current) return
      const result = await writingDraftApi.playListening(assignmentId, current.request.signal)
      if (playback.current !== current) return
      setStatus((previous) => ({ ...previous, remainingPlays: result.remainingPlays }))
      const buffer = await current.context.decodeAudioData(result.audio)
      if (playback.current !== current) return
      const source = current.context.createBufferSource()
      source.buffer = buffer
      source.connect(current.context.destination)
      source.onended = () => {
        if (playback.current !== current) return
        closePlayback(playback)
        setPhase('idle')
      }
      source.start()
      setPhase('playing')
    } catch (failure) {
      if (current && playback.current !== current) return
      closePlayback(playback)
      setError(failure.status ? failure.message : 'Không phát được tệp nghe. Hãy kiểm tra kết nối và thiết bị âm thanh.')
      setPhase('idle')
      setRetry((previous) => previous + 1)
    }
  }

  return (
    <div className="flex flex-wrap items-center gap-3 rounded-[10px] bg-[var(--color-bg-surface)] p-3.5">
      <WiseFiButton disabled={!enabled || !status?.remainingPlays || phase !== 'idle'} onClick={play}>
        {phase === 'loading' ? 'Đang tải audio…' : phase === 'playing' ? 'Đang phát…' : 'Phát bài nghe'}
      </WiseFiButton>
      {status && <p className="text-[13px] text-[var(--color-text-secondary)]" role="status">
        Còn {status.remainingPlays}/{status.maxPlays} lượt · Mỗi lượt phát từ đầu
      </p>}
      {error && <p className="w-full text-[13px] text-[var(--color-text-danger)]" role="alert">{error}</p>}
    </div>
  )
}
