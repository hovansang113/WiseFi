import { teacherRequest } from '../../../app/api/teacher-request.js'

export const dashboardApi = {
  getDashboard: () => teacherRequest('dashboard'),
  getClassDetail: (classId) => teacherRequest(`classes/${classId}`),
  createClass: (classroom) => teacherRequest('classes', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(classroom),
  }, { apiRoot: '/api' }),
}
