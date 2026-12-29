import { teacherRequest } from '../../../app/api/teacher-request.js'

const EXPORT_FILENAME_BY_FORMAT = {
  xlsx: 'bang-diem.xlsx',
  csv: 'bang-diem.csv',
  pdf: 'bao-cao-diem.pdf',
}

export const progressApi = {
  getClassProgress: (classId, { assignmentId, filter = 'all', sort = 'default' } = {}, signal) => {
    const params = new URLSearchParams()
    if (assignmentId != null) params.set('assignmentId', String(assignmentId))
    if (filter && filter !== 'all') params.set('filter', filter)
    if (sort && sort !== 'default') params.set('sort', sort)
    const query = params.toString()
    return teacherRequest(`classes/${classId}/progress${query ? `?${query}` : ''}`, { signal })
  },

  getExportSummary: (classId, assignmentId, signal) => {
    const params = new URLSearchParams()
    if (assignmentId != null) params.set('assignmentId', String(assignmentId))
    const query = params.toString()
    return teacherRequest(`classes/${classId}/scores/export/summary${query ? `?${query}` : ''}`, { signal })
  },

  exportScores: async (classId, { assignmentId, format = 'xlsx', classCode } = {}) => {
    const params = new URLSearchParams({ format })
    if (assignmentId != null) params.set('assignmentId', String(assignmentId))
    const blob = await teacherRequest(
      `classes/${classId}/scores/export?${params.toString()}`,
      { headers: { Accept: '*/*' } },
      { responseType: 'blob', timeout: 15000 },
    )
    const slug = classCode ? String(classCode).trim().toLowerCase().replace(/[^a-z0-9-_]+/g, '-') : ''
    const ext = format === 'csv' || format === 'pdf' ? format : 'xlsx'
    const fallbackName = slug
      ? `${ext === 'pdf' ? 'bao-cao-diem' : 'bang-diem'}-${slug}.${ext}`
      : (EXPORT_FILENAME_BY_FORMAT[ext] || 'bang-diem.xlsx')

    const url = window.URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = fallbackName
    document.body.appendChild(link)
    link.click()
    link.remove()
    window.setTimeout(() => window.URL.revokeObjectURL(url), 1000)
  },
}
