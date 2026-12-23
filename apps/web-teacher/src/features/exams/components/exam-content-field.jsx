export function ExamContentField({
  label, value, onChange, editing, maxLength, rows, optional = false, hideLabel = false,
}) {
  if (!editing) {
    return (
      <div className="exam-content-field">
        <span className={hideLabel ? 'sr-only' : 'exam-label'}>{label}</span>
        <p className="exam-text">{value || '—'}</p>
      </div>
    )
  }

  const attributes = {
    value: value ?? '',
    onChange: (event) => onChange(event.target.value),
    required: !optional,
    maxLength,
  }
  return (
    <label className="exam-field">
      <span className={hideLabel ? 'sr-only' : undefined}>{label}</span>
      {rows ? <textarea rows={rows} {...attributes} /> : <input {...attributes} />}
    </label>
  )
}
