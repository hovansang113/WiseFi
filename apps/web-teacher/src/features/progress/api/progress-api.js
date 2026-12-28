import { teacherRequest } from '../../../app/api/teacher-request.js'

export const progressApi = {
  getClassProgress: (classId, { assignmentId, filter = 'all', sort = 'default' } = {}, signal) => {
    const params = new URLSearchParams()
    if (assignmentId != null) params.set('assignmentId', String(assignmentId))
    if (filter && filter !== 'all') params.set('filter', filter)
    if (sort && sort !== 'default') params.set('sort', sort)
    const query = params.toString()
    return teacherRequest(`classes/${classId}/progress${query ? `?${query}` : ''}`, { signal })
  },
}
