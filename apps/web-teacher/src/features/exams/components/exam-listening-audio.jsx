import { useEffect, useRef, useState } from 'react'
import { WiseFiButton } from '../../dashboard/components/wisefi-primitives.jsx'
import { examsApi } from '../api/exams-api.js'
import { ExamListeningFields, isValidListeningFile, LISTENING_FILE_ERROR } from './exam-listening-fields.jsx'

export function ExamListeningAudio({ versionId, audio, approved, onSave }) {
  const [file, setFile] = useState(null)
  const [maxPlays, setMaxPlays] = useState(String(audio?.maxPlays ?? 2))
  const [error, setError] = useState('')
  const [previewUrl, setPreviewUrl] = useState('')
  const [loadingPreview, setLoadingPreview] = useState(false)
  const previewRequest = useRef(null)
  const fileInput = useRef(null)
  useEffect(() => () => previewRequest.current?.abort(), [])
  useEffect(() => () => { if (previewUrl) URL.revokeObjectURL(previewUrl) }, [previewUrl])

  async function preview() {
    const request = new AbortController()
    previewRequest.current = request
    setLoadingPreview(true)
    setError('')
    try {
      const blob = await examsApi.previewListening(versionId, request.signal)
      if (!request.signal.aborted) setPreviewUrl(URL.createObjectURL(blob))
    } catch {
      if (!request.signal.aborted) setError('Không phát được tệp nghe. Hãy tải lại và thử lại.')
    } finally {
      if (!request.signal.aborted) setLoadingPreview(false)
    }
  }

  async function save() {
    setError('')
    if (file && !isValidListeningFile(file)) {
      setError(LISTENING_FILE_ERROR)
      return
    }
    try {
      await onSave(file, Number(maxPlays))
      setFile(null)
      setPreviewUrl('')
      if (fileInput.current) fileInput.current.value = ''
    } catch (failure) {
      setError(failure.status === 413 ? 'Tệp nghe vượt quá 5 MB.' : failure.message)
    }
  }

  const validLimit = /^([1-9]|10)$/.test(maxPlays)
  return (
    <div className="exam-stimulus exam-stack">
      <strong>Tệp nghe</strong>
      <p className="exam-muted">
        {audio ? `${audio.fileName} · Tối đa ${audio.maxPlays} lượt nghe`
          : approved ? 'Đề này chưa có tệp nghe.'
            : versionId ? 'Tải tệp MP3 hoặc WAV khớp với kịch bản để duyệt đề.'
              : 'Lưu nháp trước để tải tệp nghe lên.'}
      </p>
      {versionId && !approved && (
        <>
          <ExamListeningFields fileInput={fileInput} initialMaxPlays={maxPlays} onMaxPlaysChange={setMaxPlays}
            onFileChange={(value) => { setFile(value); setError('') }} />
          <div className="exam-actions">
            <WiseFiButton type="button" variant="soft" onClick={save}
              disabled={!validLimit || (!file && (!audio || Number(maxPlays) === audio.maxPlays))}>
              Lưu phần nghe
            </WiseFiButton>
          </div>
        </>
      )}
      {audio && !previewUrl && (
        <div className="exam-actions">
          <WiseFiButton type="button" variant="outline" disabled={loadingPreview} onClick={preview}>
            {loadingPreview ? 'Đang tải audio…' : 'Nghe thử'}
          </WiseFiButton>
        </div>
      )}
      {previewUrl && <audio controls src={previewUrl} onError={() => setError('Trình duyệt không đọc được tệp nghe này.')} />}
      {error && <p className="exam-notice exam-notice--error" role="alert">{error}</p>}
    </div>
  )
}
