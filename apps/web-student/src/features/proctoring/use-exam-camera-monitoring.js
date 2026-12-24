import { useCallback, useEffect, useRef, useState } from 'react'
import { proctoringCameraAdapter } from './proctoring-camera-adapter.js'

function getPermissionError(error) {
  switch (error?.name) {
    case 'NotAllowedError':
    case 'SecurityError':
      return {
        status: 'denied',
        message: 'Chưa được cấp quyền camera. Hãy cho phép Camera trong trình duyệt rồi thử lại.',
      }
    case 'NotFoundError':
      return { status: 'unavailable', message: 'Không tìm thấy camera trên thiết bị này.' }
    case 'NotReadableError':
    case 'AbortError':
      return {
        status: 'error',
        message: 'Camera đang bận hoặc gặp lỗi thiết bị. Hãy đóng ứng dụng khác đang dùng camera rồi thử lại.',
      }
    default:
      return { status: 'error', message: 'Không thể mở camera. Hãy kiểm tra thiết bị và thử lại.' }
  }
}

export function useExamCameraMonitoring({ assignmentId, attemptId, enabled }) {
  const [status, setStatus] = useState('idle')
  const [message, setMessage] = useState('')
  const [stream, setStream] = useState(null)
  const [snapshot, setSnapshot] = useState(() =>
    proctoringCameraAdapter.getSnapshot(assignmentId, attemptId),
  )
  const streamRef = useRef(null)
  const mountedRef = useRef(false)
  const requestIdRef = useRef(0)
  const requestInFlightRef = useRef(false)

  useEffect(() => {
    mountedRef.current = true
    return () => {
      mountedRef.current = false
      requestIdRef.current += 1
      streamRef.current?.getTracks().forEach((track) => track.stop())
      streamRef.current = null
    }
  }, [])

  useEffect(() => {
    setSnapshot(proctoringCameraAdapter.getSnapshot(assignmentId, attemptId))
    setStream(null)
    setStatus('idle')
    setMessage('')
    return () => {
      requestIdRef.current += 1
      requestInFlightRef.current = false
      streamRef.current?.getTracks().forEach((track) => track.stop())
      streamRef.current = null
    }
  }, [assignmentId, attemptId, enabled])

  const requestCamera = useCallback(async () => {
    if (!enabled || !proctoringCameraAdapter.getSnapshot(assignmentId, attemptId).enabled) return
    if (requestInFlightRef.current || status === 'active') return

    const requestId = requestIdRef.current + 1
    requestIdRef.current = requestId
    requestInFlightRef.current = true
    setStatus('requesting')
    setMessage('')

    const getUserMedia = navigator.mediaDevices?.getUserMedia
    if (typeof getUserMedia !== 'function') {
      requestInFlightRef.current = false
      setStatus('unavailable')
      setMessage('Trình duyệt chưa hỗ trợ camera hoặc trang cần được mở trong ngữ cảnh bảo mật (HTTPS/localhost).')
      return
    }

    try {
      const nextStream = await getUserMedia.call(navigator.mediaDevices, { video: true, audio: false })
      if (!mountedRef.current || requestIdRef.current !== requestId) {
        nextStream.getTracks().forEach((track) => track.stop())
        return
      }

      if (nextStream.getVideoTracks().length === 0) {
        nextStream.getTracks().forEach((track) => track.stop())
        setStatus('unavailable')
        setMessage('Không nhận được luồng hình ảnh từ camera.')
        return
      }

      streamRef.current?.getTracks().forEach((track) => track.stop())
      streamRef.current = nextStream
      setStream(nextStream)
      setStatus('active')
      setMessage('Camera đang hoạt động. Hình ảnh chỉ dùng làm preview cục bộ trong giai đoạn này.')
      proctoringCameraAdapter.recordRecovered({ assignmentId, attemptId })
      setSnapshot(proctoringCameraAdapter.getSnapshot(assignmentId, attemptId))
    } catch (error) {
      if (!mountedRef.current || requestIdRef.current !== requestId) return
      const result = getPermissionError(error)
      setStatus(result.status)
      setMessage(result.message)
    } finally {
      if (requestIdRef.current === requestId) requestInFlightRef.current = false
    }
  }, [assignmentId, attemptId, enabled, status])

  const stopCamera = useCallback(() => {
    if (!streamRef.current) return
    proctoringCameraAdapter.recordStopped({ assignmentId, attemptId })
    setSnapshot(proctoringCameraAdapter.getSnapshot(assignmentId, attemptId))
    requestIdRef.current += 1
    requestInFlightRef.current = false
    streamRef.current.getTracks().forEach((track) => track.stop())
    streamRef.current = null
    setStream(null)
    setStatus('stopped')
    setMessage('Camera đã tắt theo lựa chọn của bạn. Bài thi không tự kết thúc vì thao tác này.')
  }, [assignmentId, attemptId])

  useEffect(() => {
    if (!stream || !enabled) return undefined

    const track = stream.getVideoTracks()[0]
    if (!track) {
      setStatus('unavailable')
      setMessage('Không nhận được luồng hình ảnh từ camera.')
      return undefined
    }

    function handleInterrupted() {
      proctoringCameraAdapter.recordInterrupted({ assignmentId, attemptId })
      setSnapshot(proctoringCameraAdapter.getSnapshot(assignmentId, attemptId))
      setStatus('interrupted')
      setMessage('Camera bị gián đoạn. Đây có thể là sự cố thiết bị hoặc quyền truy cập; hãy thử kết nối lại.')
    }

    function handleRecovered() {
      proctoringCameraAdapter.recordRecovered({ assignmentId, attemptId })
      setSnapshot(proctoringCameraAdapter.getSnapshot(assignmentId, attemptId))
      setStatus('active')
      setMessage('Camera đã hoạt động trở lại.')
    }

    function handleEnded() {
      handleInterrupted()
      if (streamRef.current === stream) {
        streamRef.current = null
        setStream(null)
      }
    }

    track.addEventListener('mute', handleInterrupted)
    track.addEventListener('unmute', handleRecovered)
    track.addEventListener('ended', handleEnded)
    if (track.readyState === 'ended' || track.muted) handleInterrupted()

    return () => {
      track.removeEventListener('mute', handleInterrupted)
      track.removeEventListener('unmute', handleRecovered)
      track.removeEventListener('ended', handleEnded)
    }
  }, [assignmentId, attemptId, enabled, stream])

  return {
    ...snapshot,
    assignmentId,
    attemptId,
    status,
    message,
    stream,
    requestCamera,
    stopCamera,
  }
}
