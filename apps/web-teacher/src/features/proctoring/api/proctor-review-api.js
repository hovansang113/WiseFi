import { teacherRequest } from '../../../app/api/teacher-request.js'

const PAGE_SIZE = 25

function queryString({ page, eventType, studentId, hasEvidence, from, to }) {
  const query = new URLSearchParams({ page: String(page), size: String(PAGE_SIZE) })
  if (eventType) query.set('eventType', eventType)
  if (studentId) query.set('studentId', String(studentId))
  if (hasEvidence) query.set('hasEvidence', 'true')
  if (from) query.set('from', new Date(from).toISOString())
  if (to) query.set('to', new Date(to).toISOString())
  return query.toString()
}

export const proctorReviewApi = {
  getEvents({ assignmentId, page, eventType, studentId, hasEvidence, from, to, signal }) {
    return teacherRequest(
      `assignments/${assignmentId}/proctor-events?${queryString({ page, eventType, studentId, hasEvidence, from, to })}`,
      { signal },
    )
  },
  getStudentStatuses(assignmentId, signal) {
    return teacherRequest(`assignments/${assignmentId}/proctoring/students`, { signal })
  },
  getSummary(assignmentId, studentId, signal) {
    const query = studentId ? `?studentId=${encodeURIComponent(studentId)}` : ''
    return teacherRequest(`assignments/${assignmentId}/proctoring/summary${query}`, { signal })
  },
  getEvidence(assignmentId, eventId, signal) {
    return teacherRequest(`assignments/${assignmentId}/proctor-events/${eventId}/evidence`, { signal })
  },
  getEvidenceAccess(assignmentId, eventId, evidenceId, signal) {
    return teacherRequest(
      `assignments/${assignmentId}/proctor-events/${eventId}/evidence/${evidenceId}/access`,
      { signal },
    )
  },
}
