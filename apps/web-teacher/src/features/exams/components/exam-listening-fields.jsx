export const LISTENING_FILE_ERROR = 'Hãy chọn tệp MP3 hoặc WAV có nội dung, tối đa 5 MB.'

export function isValidListeningFile(file) {
  return file?.size > 0 && file.size <= 5 * 1024 * 1024 && /\.(mp3|wav)$/i.test(file.name)
}

export function ExamListeningFields({ fileInput, required, initialMaxPlays = 2, onFileChange, onMaxPlaysChange }) {
  return (
    <div className="exam-grid">
      <label className="exam-field">Tệp MP3 hoặc WAV, tối đa 5 MB
        <input ref={fileInput} name="listeningAudio" type="file" accept=".mp3,.wav,audio/mpeg,audio/wav"
          required={required} onChange={(event) => onFileChange?.(event.target.files[0] ?? null)} />
      </label>
      <label className="exam-field">Số lượt nghe tối đa
        <input name="listeningMaxPlays" type="number" min="1" max="10" defaultValue={initialMaxPlays}
          required={required} onChange={(event) => onMaxPlaysChange?.(event.target.value)} />
      </label>
    </div>
  )
}
