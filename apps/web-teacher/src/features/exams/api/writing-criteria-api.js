import { teacherRequest } from '../../../app/api/teacher-request.js'

const PATH = 'writing-criteria'

export const writingCriteriaApi = {
  list: (signal) => teacherRequest(PATH, { signal }),
  save(description, id) {
    return teacherRequest(id == null ? PATH : `${PATH}/${id}`, {
      method: id == null ? 'POST' : 'PUT',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ description }),
    })
  },
  remove: (id) => teacherRequest(`${PATH}/${id}`, { method: 'DELETE' }),
}
