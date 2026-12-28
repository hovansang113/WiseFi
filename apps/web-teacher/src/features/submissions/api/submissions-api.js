import { teacherRequest } from '../../../app/api/teacher-request.js'

export const submissionsApi = {
  getClassOverview: (classId, signal) =>
    teacherRequest(`classes/${classId}/submissions/overview`, { signal }),
  getAssignmentSubmissions: (classId, assignmentId, status = 'all', signal) =>
    teacherRequest(
      `classes/${classId}/assignments/${assignmentId}/submissions?status=${encodeURIComponent(status)}`,
      { signal },
    ),
}
