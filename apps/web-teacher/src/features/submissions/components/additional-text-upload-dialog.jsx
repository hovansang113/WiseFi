import { useEffect, useMemo, useState } from 'react'
import { submissionsApi } from '../api/submissions-api.js'
import { WiseFiButton } from '../../dashboard/components/wisefi-primitives.jsx'

const isCsv = (file) => file.name.toLowerCase().endsWith('.csv')
function makeFormData(files, studentIds) {
  const form = new FormData()
  files.forEach((file) => form.append('files', file))
  files.forEach((file, index) => { if (!isCsv(file)) form.append('studentIds', String(studentIds[index] || '')) })
  return form
}

export function AdditionalTextUploadDialog({ classId, assignmentId, onClose, onComplete }) {
  const [roster, setRoster] = useState([])
  const [files, setFiles] = useState([])
  const [studentIds, setStudentIds] = useState([])
  const [preview, setPreview] = useState(null)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [savedCount, setSavedCount] = useState(null)
  useEffect(() => {
    const controller = new AbortController()
    submissionsApi.getAdditionalSubmissionStudents(classId, assignmentId, controller.signal).then(setRoster)
      .catch((failure) => { if (failure?.name !== 'AbortError') setError('Could not load students for this task.') })
    return () => controller.abort()
  }, [classId, assignmentId])
  const readyToValidate = files.length > 0 && files.every((file, index) => isCsv(file) || Boolean(studentIds[index]))
  const validCount = useMemo(() => preview?.items?.filter((item) => item.valid).length || 0, [preview])
  function chooseFiles(event) {
    const next = Array.from(event.target.files || [])
    setFiles(next); setStudentIds(next.map(() => '')); setPreview(null); setSavedCount(null); setError('')
  }
  async function validate() {
    setBusy(true); setError(''); setPreview(null)
    try { setPreview(await submissionsApi.validateAdditionalSubmissions(classId, assignmentId, makeFormData(files, studentIds))) }
    catch (failure) { setError(failure.message || 'Could not validate these files.') }
    finally { setBusy(false) }
  }
  async function save() {
    setBusy(true); setError('')
    try {
      const result = await submissionsApi.uploadAdditionalSubmissions(classId, assignmentId, makeFormData(files, studentIds))
      setPreview(result); setSavedCount(result.acceptedCount)
      if (result.acceptedCount > 0) onComplete?.()
    } catch (failure) { setError(failure.message || 'Could not save these submissions.') }
    finally { setBusy(false) }
  }
  return <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-950/45 p-4">
    <section role="dialog" aria-modal="true" aria-labelledby="additional-upload-title" className="max-h-[90vh] w-full max-w-[720px] overflow-y-auto rounded-2xl bg-white p-6 shadow-xl">
      <header className="mb-5 flex items-start justify-between gap-4"><div><h2 id="additional-upload-title" className="text-lg font-bold text-slate-900">Upload Additional Text Submissions</h2><p className="mt-1 text-sm text-slate-600">Choose up to 100 .txt, .docx, or .csv files (5 MB per file, 50 MB total). Map text files to students. CSV files need studentId and text columns.</p></div><button type="button" className="rounded px-2 py-1 text-slate-500 hover:bg-slate-100" onClick={onClose} aria-label="Close">Close</button></header>
      <label className="block text-sm font-semibold text-slate-800">Submission files<input className="mt-2 block w-full rounded-lg border border-slate-300 p-2 text-sm" type="file" multiple accept=".txt,.docx,.csv" onChange={chooseFiles} /></label>
      {files.map((file, index) => <div key={`${file.name}-${file.lastModified}-${index}`} className="mt-3 grid gap-2 rounded-lg border border-slate-200 p-3 sm:grid-cols-2 sm:items-center"><span className="truncate text-sm text-slate-800">{file.name}</span>{isCsv(file) ? <span className="text-xs text-slate-500">Students are mapped by studentId in the CSV.</span> : <label className="text-xs font-medium text-slate-600">Student<select className="mt-1 block w-full rounded border border-slate-300 bg-white p-2 text-sm" value={studentIds[index] || ''} onChange={(event) => setStudentIds((current) => current.map((id, item) => item === index ? event.target.value : id))}><option value="">Select a student</option>{roster.map((student) => <option value={student.id} key={student.id}>{student.name}</option>)}</select></label>}</div>)}
      {error && <p role="alert" className="mt-4 text-sm text-red-700">{error}</p>}
      {preview && <section className="mt-5" aria-live="polite"><h3 className="mb-2 text-sm font-semibold text-slate-800">Validation results</h3><div className="flex flex-col gap-2">{preview.items.map((item, index) => <div key={`${item.source}-${index}`} className={`rounded-lg border p-3 text-sm ${item.valid ? 'border-emerald-200 bg-emerald-50' : 'border-red-200 bg-red-50'}`}><p className="font-semibold">{item.source}{item.studentName ? ` · ${item.studentName}` : ''}</p><p>{item.valid ? `${item.wordCount} words${item.minWords != null || item.maxWords != null ? ` (allowed ${item.minWords ?? 'no minimum'}–${item.maxWords ?? 'no maximum'})` : ''}` : item.error}</p></div>)}</div>{savedCount != null && <p className="mt-3 text-sm font-semibold text-emerald-800">Saved {savedCount} submission{savedCount === 1 ? '' : 's'} to the grading queue.</p>}</section>}
      <footer className="mt-6 flex flex-wrap justify-end gap-2"><WiseFiButton variant="outline" onClick={onClose}>Close</WiseFiButton>{savedCount == null && <WiseFiButton variant="soft" disabled={!readyToValidate || busy} onClick={validate}>{busy ? 'Validating…' : 'Validate files'}</WiseFiButton>}{savedCount == null && preview && validCount > 0 && <WiseFiButton variant="primary" disabled={busy} onClick={save}>{busy ? 'Saving…' : `Confirm and upload ${validCount}`}</WiseFiButton>}</footer>
    </section>
  </div>
}
