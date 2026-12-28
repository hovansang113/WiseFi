export const SUBMISSION_HEADLINES = {
  SUBMITTED: 'Successfully Submitted',
  AUTO_SUBMITTED: "Time's up — Assignment auto-submitted",
  RESULTS_AVAILABLE: 'Results Available',
}

export const WAITING_FOR_TEACHER_MESSAGE = 'Waiting for teacher to review results'

export function buildSubmissionViewModel(apiData, fallbackAssignment = null, routeHints = {}) {
  const source = apiData || fallbackAssignment
  if (!source) return null

  const rawStatus = String(
    apiData?.submissionState || routeHints?.submissionState || source.status || '',
  )
    .trim()
    .toLowerCase()

  const autoSubmitted = Boolean(
    apiData?.autoSubmitted ||
      routeHints?.autoSubmitted ||
      rawStatus === 'auto_submitted' ||
      rawStatus === 'timed_out',
  )
  const automaticResult = apiData?.automaticResult ?? null

  const teacherApproved = Boolean(
    apiData?.teacherApproved ||
      (!automaticResult && rawStatus === 'results_available') ||
      rawStatus === 'published' ||
      rawStatus === 'graded',
  )

  const isSubmitted =
    teacherApproved ||
    automaticResult ||
    autoSubmitted ||
    rawStatus === 'submitted' ||
    Boolean(apiData?.submittedAt || routeHints?.submittedAt)

  if (!isSubmitted) {
    return {
      assignmentId: source.assignmentId ?? source.id,
      classroomId: source.classroomId ?? null,
      classroomCode: source.classroomCode || '',
      classroomName: source.classroomName || '',
      teacherName: source.teacherName || '',
      title: source.title || '',
      mode: String(source.mode || 'practice').toLowerCase() === 'exam' ? 'exam' : 'practice',
      submissionState: 'not_submitted',
      headlineStatus: 'Chưa nộp bài',
      reviewStatusMessage: '',
      autoSubmitted: false,
      teacherApproved: false,
      submittedAt: null,
      cutoffAt: null,
      gradedAt: null,
      publishedScore: null,
      correctCount: null,
      incorrectCount: null,
      blankCount: null,
      publishedItemResults: null,
      publishedTopicAnalysis: null,
    }
  }

  const submittedAt =
    apiData?.submittedAt ||
    routeHints?.submittedAt ||
    source.submittedAt ||
    source.assignedAt ||
    null

  const cutoffAt =
    apiData?.cutoffAt ||
    routeHints?.cutoffAt ||
    source.cutoffAt ||
    source.deadlineAt ||
    (autoSubmitted ? submittedAt : null)

  // AC2: Strictly strip any draft/unapproved scores or AI draft comments until teacherApproved is true.
  if (!teacherApproved && !automaticResult) {
    return {
      assignmentId: source.assignmentId ?? source.id,
      classroomId: source.classroomId ?? null,
      classroomCode: source.classroomCode || '',
      classroomName: source.classroomName || '',
      teacherName: source.teacherName || '',
      title: source.title || '',
      mode: String(source.mode || 'practice').toLowerCase() === 'exam' ? 'exam' : 'practice',
      submissionState: autoSubmitted ? 'auto_submitted' : 'submitted',
      headlineStatus: autoSubmitted
        ? SUBMISSION_HEADLINES.AUTO_SUBMITTED
        : SUBMISSION_HEADLINES.SUBMITTED,
      reviewStatusMessage: WAITING_FOR_TEACHER_MESSAGE,
      autoSubmitted,
      teacherApproved: false,
      submittedAt,
      cutoffAt,
      gradedAt: null,
      publishedScore: null,
      correctCount: null,
      incorrectCount: null,
      blankCount: null,
      publishedItemResults: null,
      publishedTopicAnalysis: null,
    }
  }

  // AC4: Teacher approved/published -> "Results Available" with full published details.
  const resolvedScore =
    apiData?.publishedScore ?? (typeof source.score === 'number' ? source.score : null)

  return {
    assignmentId: source.assignmentId ?? source.id,
    classroomId: source.classroomId ?? null,
    classroomCode: source.classroomCode || '',
    classroomName: source.classroomName || '',
    teacherName: source.teacherName || '',
    title: source.title || '',
    mode: String(source.mode || 'practice').toLowerCase() === 'exam' ? 'exam' : 'practice',
    submissionState: 'results_available',
    headlineStatus: SUBMISSION_HEADLINES.RESULTS_AVAILABLE,
    reviewStatusMessage: teacherApproved
      ? 'Giáo viên đã duyệt và công bố kết quả chính thức của bạn.'
      : '',
    autoSubmitted,
    teacherApproved,
    automaticResult,
    correctAnswers: apiData?.correctAnswers ?? {},
    submittedAt,
    cutoffAt,
    gradedAt: apiData?.gradedAt || automaticResult?.gradedAt || source.gradedAt || null,
    publishedScore: resolvedScore,
    correctCount: apiData?.correctCount ?? null,
    incorrectCount: apiData?.incorrectCount ?? null,
    blankCount: apiData?.blankCount ?? null,
    publishedItemResults: apiData?.publishedItemResults ?? null,
    publishedTopicAnalysis: apiData?.publishedTopicAnalysis ?? null,
  }
}
