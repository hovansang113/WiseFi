import { teacherRequest } from '../../../app/api/teacher-request.js'

export const dashboardApi = {
  getDashboard: () => teacherRequest('dashboard'),
  getClassDetail: (classId, signal) => teacherRequest(`classes/${classId}`, { signal }),
  getClassInviteQr: (classId) => teacherRequest(`classes/${classId}/invite-qr`),
  updateAssignmentManagement: (assignmentId, settings) => teacherRequest(
    `exams/assignments/${assignmentId}/management`,
    { method: 'PUT', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(settings) },
    { responseType: 'none' },
  ),
  createClass: (classroom) => teacherRequest('classes', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(classroom),
  }, { apiRoot: '/api' }),
}
