import { teacherRequest } from '../../../app/api/teacher-request.js'

export const teacherSubmissionApi = {
  getResults(classId, assignmentId, signal) {
    return teacherRequest(`classes/${classId}/assignments/${assignmentId}/submissions`, { signal })
  },
}
