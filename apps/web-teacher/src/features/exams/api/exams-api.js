import { teacherRequest } from '../../../app/api/teacher-request.js'

const EXAMS_PATH = 'exams'
const GENERATION_TIMEOUT = 140_000

function json(method, body) {
  return { method, headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body) }
}

export const examsApi = {
  generate(request, file) {
    const path = `${EXAMS_PATH}/generate`
    const config = { timeout: GENERATION_TIMEOUT }
    if (!file) return teacherRequest(path, json('POST', request), config)

    const body = new FormData()
    body.append('request', new Blob([JSON.stringify(request)], { type: 'application/json' }))
    body.append('file', file)
    return teacherRequest(path, { method: 'POST', body }, config)
  },
  list: (page, signal) => teacherRequest(`${EXAMS_PATH}?page=${page}`, { signal }),
  get: (id) => teacherRequest(`${EXAMS_PATH}/versions/${id}`),
  save({ versionId, content, prompt, sourceName }) {
    const body = { content, prompt, sourceName }
    return versionId
      ? teacherRequest(`${EXAMS_PATH}/versions/${versionId}`, json('PUT', body))
      : teacherRequest(EXAMS_PATH, json('POST', body))
  },
  approve: (id) => teacherRequest(`${EXAMS_PATH}/versions/${id}/approve`, { method: 'POST' }),
  saveListening(id, file, maxPlays) {
    const body = new FormData()
    body.append('maxPlays', String(maxPlays))
    if (file) body.append('file', file)
    return teacherRequest(`${EXAMS_PATH}/versions/${id}/listening`, { method: 'PUT', body }, { timeout: 30_000 })
  },
  previewListening: (id, signal) => teacherRequest(`${EXAMS_PATH}/versions/${id}/listening/audio`,
    { signal }, { timeout: 30_000, responseType: 'blob' }),
  assign: (id, request) => teacherRequest(`${EXAMS_PATH}/versions/${id}/assignments`, json('POST', request)),
}
