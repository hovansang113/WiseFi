import { useId, useRef } from 'react'
import { WiseFiButton } from '../../dashboard/components/wisefi-primitives.jsx'

export const LISTENING_FILE_ERROR = 'Hãy chọn tệp MP3 hoặc WAV có nội dung, tối đa 5 MB.'

export function isValidListeningFile(file) {
  return file?.size > 0 && file.size <= 5 * 1024 * 1024 && /\.(mp3|wav)$/i.test(file.name)
}

export function ExamListeningFields({ file, required, initialMaxPlays = 2, onFileChange, onMaxPlaysChange }) {
  const fileInput = useRef(null)
  const helpId = useId()

  function selectFile(event) {
    const input = event.currentTarget
    const selectedFile = input.files[0]
    if (selectedFile) onFileChange(selectedFile)
    input.value = ''
  }

  return (
    <div className="exam-grid">
      <div className="exam-field">
        <span>Tệp nghe{required && ' *'}</span>
        <div className="exam-actions">
          <WiseFiButton variant="outline" aria-describedby={helpId} onClick={() => fileInput.current?.click()}>
            {file ? 'Đổi tệp nghe' : 'Chọn tệp nghe'}
          </WiseFiButton>
          <span className="min-w-0 break-all" aria-live="polite">{file?.name}</span>
        </div>
        <input hidden ref={fileInput} type="file" accept=".mp3,.wav,audio/mpeg,audio/wav" onChange={selectFile} />
        <span id={helpId} className="exam-muted">MP3 hoặc WAV · tối đa 5 MB</span>
      </div>
      <label className="exam-field">Số lượt nghe tối đa
        <input name="listeningMaxPlays" type="number" min="1" max="10" defaultValue={initialMaxPlays}
          required={required} onChange={(event) => onMaxPlaysChange?.(event.target.value)} />
      </label>
    </div>
  )
}
