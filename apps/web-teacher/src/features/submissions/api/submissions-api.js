import { teacherRequest } from '../../../app/api/teacher-request.js'

const submissionPath = (classId, assignmentId) => `classes/${classId}/assignments/${assignmentId}/submissions`

export const submissionsApi = {
  getClassOverview: (classId, signal) =>
    teacherRequest(`classes/${classId}/submissions/overview`, { signal }),
  getAssignmentSubmissions: (classId, assignmentId, status = 'all', signal) =>
    teacherRequest(
      `${submissionPath(classId, assignmentId)}?status=${encodeURIComponent(status)}`,
      { signal },
    ),
  getExamReview: (classId, assignmentId, attemptId, signal) =>
    teacherRequest(`${submissionPath(classId, assignmentId)}/${attemptId}`, { signal }),
  approveExamResult: (classId, assignmentId, attemptId, score) =>
    teacherRequest(`${submissionPath(classId, assignmentId)}/${attemptId}/approval`, {
      method: 'PUT',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ score }),
    }),
  releaseExamResult: (classId, assignmentId, attemptId) =>
    teacherRequest(`${submissionPath(classId, assignmentId)}/${attemptId}/release`, { method: 'POST' }),
  releaseApprovedExamResults: (classId, assignmentId) =>
    teacherRequest(`${submissionPath(classId, assignmentId)}/release`, { method: 'POST' }),
}
