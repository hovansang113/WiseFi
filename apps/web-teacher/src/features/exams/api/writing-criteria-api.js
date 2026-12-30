import { teacherRequest } from '../../../app/api/teacher-request.js'

const PATH = 'writing-criteria'

export const writingCriteriaApi = {
  list: (signal) => teacherRequest(PATH, { signal }),
  previewImport(file) {
    const body = new FormData()
    body.append('file', file)
    return teacherRequest(`${PATH}/import/preview`, { method: 'POST', body }, { timeout: 30_000 })
  },
  importDescriptions(descriptions) {
    return teacherRequest(`${PATH}/import`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ criteria: descriptions.map((description) => ({ description })) }),
    }, { timeout: 30_000 })
  },
  save(description, id) {
    return teacherRequest(id == null ? PATH : `${PATH}/${id}`, {
      method: id == null ? 'POST' : 'PUT',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ description }),
    })
  },
  remove: (id) => teacherRequest(`${PATH}/${id}`, { method: 'DELETE' }),
}
