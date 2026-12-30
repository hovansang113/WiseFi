import { teacherRequest } from '../../../app/api/teacher-request.js'

const submissionPath = (classId, assignmentId) => `classes/${classId}/assignments/${assignmentId}/submissions`
const assignmentPath = (classId, assignmentId) => `classes/${classId}/assignments/${assignmentId}`

export const submissionsApi = {
  getAdditionalSubmissionStudents: (classId, assignmentId, signal) =>
    teacherRequest(`${assignmentPath(classId, assignmentId)}/additional-submissions/students`, { signal }),
  validateAdditionalSubmissions: (classId, assignmentId, formData) =>
    teacherRequest(`${assignmentPath(classId, assignmentId)}/additional-submissions/validate`, { method: 'POST', body: formData }),
  uploadAdditionalSubmissions: (classId, assignmentId, formData) =>
    teacherRequest(`${assignmentPath(classId, assignmentId)}/additional-submissions`, { method: 'POST', body: formData }),
  getWorkspace: (classId, assignmentId, attemptId, signal) =>
    teacherRequest(`${submissionPath(classId, assignmentId)}/${attemptId}/workspace`, { signal }),
  saveWorkspace: (classId, assignmentId, attemptId, body) =>
    teacherRequest(`${submissionPath(classId, assignmentId)}/${attemptId}/workspace`, {
      method: 'PUT', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body),
    }),
  correctReleasedWorkspace: (classId, assignmentId, attemptId, body) =>
    teacherRequest(`${submissionPath(classId, assignmentId)}/${attemptId}/workspace/correction`, {
      method: 'PUT', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body),
    }),
  getReviewAudit: (classId, assignmentId, attemptId, signal) =>
    teacherRequest(`${submissionPath(classId, assignmentId)}/${attemptId}/workspace/audit`, { signal }),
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
