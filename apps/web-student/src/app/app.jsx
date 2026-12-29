import { useCallback, useEffect, useRef, useState } from 'react'
import {
  BrowserRouter,
  HashRouter,
  Navigate,
  Route,
  Routes,
  useLocation,
  useNavigate,
  useParams,
  useSearchParams,
} from 'react-router'
import { AuthProvider, LoginPage, SessionExpiredModal, useAuth } from '@wisefi/auth'
import { NotificationsProvider } from '@wisefi/ui/hooks/use-notifications-feed'
import { portal } from '../features/auth/portal.js'
import { RegisterPage } from '../features/auth/register-page.jsx'
import { studentClassroomApi } from '../features/dashboard/api/student-classroom-api.js'
import { studentNotificationFetcher } from '../features/dashboard/api/student-notifications-fetcher.js'
import { JoinClassPanel } from '../features/dashboard/components/join-class-panel.jsx'
import { StudentShell } from '../features/dashboard/components/student-shell.jsx'
import { WiseFiButton } from '../features/dashboard/components/wisefi-primitives.jsx'
import {
  consumePendingJoinCode,
  normalizeJoinCode,
  savePendingJoinCode,
} from '../features/dashboard/lib/join-code.js'
import { AssignmentHandoffPage } from '../features/dashboard/pages/assignment-handoff-page.jsx'
import { PreExamPage } from '../features/pre-exam/pages/pre-exam-page.jsx'
import { AiConversationsPage } from '../features/submission/pages/ai-conversations-page.jsx'
import { SubmissionStatusPage } from '../features/submission/pages/submission-status-page.jsx'
import { WeakTopicsPage } from '../features/submission/pages/weak-topics-page.jsx'
import { useExamCameraMonitoring } from '../features/proctoring/use-exam-camera-monitoring.js'
import { useExamTabMonitoring } from '../features/proctoring/use-exam-tab-monitoring.js'
import { clearPreflightSession } from '../features/proctoring/proctoring-preflight-session.js'
import {
  getFaceMonitoringReadiness,
  subscribeFaceMonitoringReadiness,
} from '../features/proctoring/face-monitoring-readiness.js'
import { ClassDetailPage } from '../features/dashboard/pages/class-detail-page.jsx'
import { StudentDashboardPage } from '../features/dashboard/pages/student-dashboard-page.jsx'
import { WritingEditorPage } from '../features/writing/pages/writing-editor-page.jsx'
import { ProfilePage } from '../features/profile/pages/profile-page.jsx'

const AppRouter = import.meta.env.MODE === 'pages' ? HashRouter : BrowserRouter

function StudentDashboardRoute({
  dashboard,
  loading,
  error,
  onRetry,
  loggingOut,
  onLogout,
  initialJoinCode,
  recentJoinedClass,
  onDismissJoinedBanner,
  onClassJoined,
  onUnauthorized,
  onOpenJoinModal,
}) {
  const navigate = useNavigate()
  const classes = dashboard?.classes || []
  const recentAssignments = dashboard?.recentAssignments || []

  return (
    <StudentShell
      student={dashboard?.student}
      activeNav="classes"
      breadcrumb={
        <>
          <span className="font-normal text-[var(--color-text-muted)]">Học tập</span>
          <span className="text-[#cbd5e1]">/</span>
          <span className="font-semibold text-[var(--color-text-primary)]">Lớp học của tôi</span>
        </>
      }
      onNavigateDashboard={() => navigate('/dashboard')}
      onNavigateResults={() => navigate('/results')}
      onNavigateWeakTopics={() => navigate('/weak-topics')}
      onNavigateGuide={() => navigate('/learning-guide')}
      onOpenProfile={() => navigate('/profile')}
      onLogout={onLogout}
      loggingOut={loggingOut}
    >
      {error && !loading ? (
        <section className="flex flex-col items-center justify-center gap-3 rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-6 py-16 text-center">
          <h2 className="text-[18px] font-semibold text-[var(--color-text-primary)]">
            Không thể tải dữ liệu lớp học
          </h2>
          <p className="max-w-[440px] text-[14px] text-[var(--color-text-secondary)]">
            Vui lòng kiểm tra kết nối máy chủ rồi thử lại.
          </p>
          <WiseFiButton variant="soft" onClick={onRetry}>
            Thử lại
          </WiseFiButton>
        </section>
      ) : (
        <StudentDashboardPage
          student={dashboard?.student}
          classes={classes}
          recentAssignments={recentAssignments}
          loading={loading}
          initialJoinCode={initialJoinCode}
          recentJoinedClass={recentJoinedClass}
          onDismissJoinedBanner={onDismissJoinedBanner}
          onClassJoined={onClassJoined}
          onUnauthorized={onUnauthorized}
          onOpenClass={(classId) => navigate(`/classes/${classId}`)}
          onOpenJoinModal={onOpenJoinModal}
        />
      )}
    </StudentShell>
  )
}

function StudentClassDetailRoute({
  dashboard,
  loading,
  loggingOut,
  onLogout,
  onUnauthorized,
}) {
  const { classId } = useParams()
  const navigate = useNavigate()
  const [classDetail, setClassDetail] = useState(null)
  const [detailLoading, setDetailLoading] = useState(true)
  const [detailError, setDetailError] = useState(false)

  const loadClassDetail = useCallback(async () => {
    if (!classId) return
    setDetailLoading(true)
    setDetailError(false)
    try {
      const data = await studentClassroomApi.getClassDetail(classId)
      setClassDetail(data)
    } catch (err) {
      if (err?.status === 401) {
        await onUnauthorized?.()
        return
      }
      setClassDetail(null)
      if (err?.status !== 404) {
        setDetailError(true)
      }
    } finally {
      setDetailLoading(false)
    }
  }, [classId, onUnauthorized])

  useEffect(() => {
    if (!classId) return
    loadClassDetail()
  }, [classId, loadClassDetail])

  const classroom = classDetail?.classroom

  return (
    <StudentShell
      student={dashboard?.student}
      activeNav="classes"
      breadcrumb={
        <>
          <button
            type="button"
            onClick={() => navigate('/dashboard')}
            className="cursor-pointer font-medium text-[var(--color-text-secondary)] hover:text-[var(--color-text-primary)]"
          >
            ← Lớp học của tôi
          </button>
          <span className="text-[#cbd5e1]">/</span>
          <span className="truncate font-semibold text-[var(--color-text-primary)]">
            {classroom?.code || `Lớp #${classId}`}
          </span>
        </>
      }
      onNavigateDashboard={() => navigate('/dashboard')}
      onNavigateResults={() => navigate('/results')}
      onNavigateWeakTopics={() => navigate('/weak-topics')}
      onNavigateGuide={() => navigate('/learning-guide')}
      onOpenProfile={() => navigate('/profile')}
      onLogout={onLogout}
      loggingOut={loggingOut}
    >
      <ClassDetailPage
        student={dashboard?.student}
        classDetail={classDetail}
        loading={loading || detailLoading}
        error={detailError}
        onRetry={loadClassDetail}
        onBackToClasses={() => navigate('/dashboard')}
      />
    </StudentShell>
  )
}

function StudentAssignmentRoute({
  dashboard,
  loading,
  loggingOut,
  onLogout,
  onUnauthorized,
  onRefreshDashboard,
}) {
  const { assignmentId } = useParams()
  const location = useLocation()
  const navigate = useNavigate()

  const stateAssignment = location.state?.assignment || null
  const matchedAssignment =
    stateAssignment ||
    dashboard?.recentAssignments?.find((item) => String(item.id) === String(assignmentId)) ||
    null
  const [loadedDraft, setLoadedDraft] = useState(null)
  const currentDraft = loadedDraft?.assignmentId === String(assignmentId) ? loadedDraft : null
  const activeAttemptId = matchedAssignment?.attemptId ?? currentDraft?.attemptId
  const activeAttemptStatus = currentDraft?.status || matchedAssignment?.status
  const assignmentMode = currentDraft?.mode ?? matchedAssignment?.mode
  const handleDraftLoaded = useCallback((draft) => {
    setLoadedDraft({
      assignmentId: String(assignmentId),
      attemptId: draft?.attemptId,
      status: draft?.attemptStatus,
      mode: draft?.assignment?.mode,
    })
  }, [assignmentId])

  const targetScreen = location.pathname.endsWith('/pre-exam')
    ? 'pre-exam'
    : location.pathname.endsWith('/editor')
      ? 'editor'
      : location.pathname.endsWith('/results')
        ? 'results'
        : location.pathname.endsWith('/submitted') || location.pathname.endsWith('/submission')
          ? 'submitted'
          : 'detail'

  useEffect(() => {
    if (targetScreen !== 'editor') clearPreflightSession(assignmentId)
  }, [assignmentId, targetScreen])

  const isActiveExamEditor =
    matchedAssignment?.mode === 'exam' &&
    activeAttemptStatus === 'in_progress' &&
    activeAttemptId != null &&
    targetScreen === 'editor'

  const tabMonitoring = useExamTabMonitoring({
    assignmentId: matchedAssignment?.id,
    attemptId: activeAttemptId,
    enabled: isActiveExamEditor,
    recordEvents: matchedAssignment?.monitorTab === true,
    requireFullscreen: matchedAssignment?.mode === 'exam'
      && matchedAssignment?.monitorFullscreen === true
      && activeAttemptStatus === 'in_progress',
  })
  const cameraMonitoring = useExamCameraMonitoring({
    assignmentId: matchedAssignment?.id,
    attemptId: activeAttemptId,
    enabled: Boolean(isActiveExamEditor && matchedAssignment?.monitorCamera === true),
  })
  const cameraRequired = Boolean(isActiveExamEditor && matchedAssignment?.monitorCamera === true)
  const [faceReadiness, setFaceReadiness] = useState({
    ready: false,
    detectorReady: false,
    facePresent: false,
    status: 'idle',
    message: '',
  })
  useEffect(() => {
    if (!cameraRequired) {
      setFaceReadiness({
        ready: false,
        detectorReady: false,
        facePresent: false,
        status: 'idle',
        message: '',
      })
      return undefined
    }
    setFaceReadiness(getFaceMonitoringReadiness(matchedAssignment?.id, activeAttemptId))
    return subscribeFaceMonitoringReadiness((nextAssignmentId, nextAttemptId, readiness) => {
      if (
        String(nextAssignmentId) === String(matchedAssignment?.id) &&
        String(nextAttemptId) === String(activeAttemptId)
      ) {
        setFaceReadiness(readiness)
      }
    })
  }, [activeAttemptId, cameraRequired, matchedAssignment?.id])
  const monitoring = {
    ...tabMonitoring,
    enabled: Boolean(isActiveExamEditor && (matchedAssignment?.monitorTab || matchedAssignment?.monitorFullscreen || cameraRequired)),
    camera: { ...cameraMonitoring, required: cameraRequired },
    requiresResume: tabMonitoring.requiresResume || (cameraRequired && (cameraMonitoring.status !== 'active' || !faceReadiness.ready)),
    resumeError: cameraRequired && cameraMonitoring.status !== 'active' && cameraMonitoring.message
      ? cameraMonitoring.message
      : cameraRequired && !faceReadiness.ready
        ? faceReadiness.message || 'Đang khởi tạo nhận diện khuôn mặt; bài thi sẽ mở lại khi bộ nhận diện sẵn sàng.'
      : tabMonitoring.resumeError,
    faceReadiness,
    resumeActionRequired: tabMonitoring.requiresResume || (cameraRequired && (
      cameraMonitoring.status !== 'active' || faceReadiness.status === 'error' || faceReadiness.status === 'idle'
    )),
    resume: async () => {
      const [cameraReady] = await Promise.all([
        cameraRequired && (cameraMonitoring.status !== 'active' || !faceReadiness.detectorReady)
          ? cameraMonitoring.requestCamera({ force: cameraMonitoring.status === 'active' })
          : Promise.resolve(true),
        isActiveExamEditor ? tabMonitoring.resume() : Promise.resolve(true),
      ])
      return cameraReady
    },
  }

  return (
    <StudentShell
      showNavigation={targetScreen !== 'editor' || assignmentMode === 'practice'}
      student={dashboard?.student}
      activeNav={targetScreen === 'results' || targetScreen === 'submitted' ? 'results' : 'classes'}
      breadcrumb={
        <>
          <button
            type="button"
            onClick={() => navigate('/dashboard')}
            className="cursor-pointer font-medium text-[var(--color-text-secondary)] hover:text-[var(--color-text-primary)]"
          >
            ← Lớp học của tôi
          </button>
          <span className="text-[#cbd5e1]">/</span>
          <span className="truncate font-semibold text-[var(--color-text-primary)]">
            {matchedAssignment?.title || `Bài tập #${assignmentId}`}
          </span>
        </>
      }
      onNavigateDashboard={() => navigate('/dashboard')}
      onNavigateResults={() => navigate('/results')}
      onNavigateWeakTopics={() => navigate('/weak-topics')}
      onNavigateGuide={() => navigate('/learning-guide')}
      onOpenProfile={() => navigate('/profile')}
      onLogout={onLogout}
      loggingOut={loggingOut}
    >
      {targetScreen === 'pre-exam' ? (
        <PreExamPage
          assignmentId={assignmentId}
          initialAssignment={matchedAssignment}
          onUnauthorized={onUnauthorized}
          onStartEditor={(readyInfo, meta) =>
            navigate(`/assignments/${assignmentId}/editor`, {
              state: {
                assignment: { ...(matchedAssignment || {}), ...readyInfo },
                cameraReadinessVerified: Boolean(meta?.cameraReadinessVerified),
              },
            })
          }
          onOpenSubmission={() =>
            navigate(`/assignments/${assignmentId}/submitted`, {
              state: { assignment: matchedAssignment },
            })
          }
          onBackToClass={(classId) => navigate(`/classes/${classId}`)}
          onBackToDashboard={() => navigate('/dashboard')}
        />
      ) : targetScreen === 'editor' ? (
        <WritingEditorPage
          assignmentId={assignmentId}
          assignment={matchedAssignment}
          student={dashboard?.student}
          tabMonitoring={monitoring}
          onDraftLoaded={handleDraftLoaded}
          loadingAssignment={loading && !stateAssignment}
          onBackToClass={(classId) => navigate(`/classes/${classId}`)}
          onBackToDashboard={() => navigate('/dashboard')}
          onUnauthorized={onUnauthorized}
          onSubmitted={() => {
            onRefreshDashboard?.()
            navigate(`/assignments/${assignmentId}/submitted`, {
              state: { assignment: matchedAssignment },
            })
          }}
        />
      ) : (
        <SubmissionStatusPage
          key={assignmentId}
          assignmentId={assignmentId}
          initialAssignment={matchedAssignment}
          routeHints={location.state || {}}
          viewMode={targetScreen === 'results' ? 'results' : 'confirmation'}
          onUnauthorized={onUnauthorized}
          onOpenDetailedResults={() =>
            navigate(`/assignments/${assignmentId}/results`, {
              state: { assignment: matchedAssignment },
            })
          }
          onOpenAiAssistant={(target) =>
            navigate('/learning-guide', {
              state: { openAiTarget: target },
            })
          }
          onOpenPreExam={() =>
            navigate(`/assignments/${assignmentId}/pre-exam`, {
              state: { assignment: matchedAssignment },
            })
          }
          onBackToClass={(classId) => navigate(`/classes/${classId}`)}
          onBackToDashboard={() => navigate('/dashboard')}
        />
      )}
    </StudentShell>
  )
}

function StudentJoinLinkRoute({ onInviteCode }) {
  const [searchParams] = useSearchParams()
  const rawCode = searchParams.get('code') || ''

  useEffect(() => {
    const normalized = normalizeJoinCode(rawCode)
    onInviteCode(normalized)
  }, [onInviteCode, rawCode])

  return <Navigate to="/dashboard" replace />
}

function StudentResultsRoute({ dashboard, loggingOut, onLogout }) {
  const navigate = useNavigate()
  const submittedItems = (dashboard?.recentAssignments || []).filter((item) =>
    ['submitted', 'timed_out', 'results_available', 'auto_submitted', 'graded', 'published'].includes(
      String(item.status || '').toLowerCase(),
    ),
  )

  return (
    <StudentShell
      student={dashboard?.student}
      activeNav="results"
      breadcrumb={
        <>
          <span className="font-normal text-[var(--color-text-muted)]">Học tập</span>
          <span className="text-[#cbd5e1]">/</span>
          <span className="font-semibold text-[var(--color-text-primary)]">Điểm số & Nhận xét</span>
        </>
      }
      onNavigateDashboard={() => navigate('/dashboard')}
      onNavigateResults={() => navigate('/results')}
      onNavigateWeakTopics={() => navigate('/weak-topics')}
      onNavigateGuide={() => navigate('/learning-guide')}
      onOpenProfile={() => navigate('/profile')}
      onLogout={onLogout}
      loggingOut={loggingOut}
    >
      <section className="space-y-4 rounded-[16px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] p-5 sm:p-6">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div>
            <h1 className="text-[20px] font-bold text-[var(--color-text-primary)]">
              Điểm số & Nhận xét
            </h1>
            <p className="mt-0.5 text-[13px] text-[var(--color-text-secondary)]">
              Chọn bài làm đã nộp để xem kết quả và hỏi trợ lý AI theo từng câu.
            </p>
          </div>
          <WiseFiButton variant="outline" onClick={() => navigate('/dashboard')}>
            ← Lớp học của tôi
          </WiseFiButton>
        </div>

        {submittedItems.length === 0 ? (
          <div className="rounded-[14px] border border-dashed border-[var(--color-border-default)] bg-[var(--color-bg-canvas)] px-6 py-12 text-center">
            <p className="text-[14px] font-medium text-[var(--color-text-primary)]">
              Chưa có bài làm nào đã nộp.
            </p>
          </div>
        ) : (
          <div className="grid gap-3 sm:grid-cols-2">
            {submittedItems.map((item) => (
              <article
                key={item.id}
                className="flex flex-col justify-between gap-3 rounded-[12px] border border-[var(--color-border-default)] bg-[var(--color-bg-canvas)] p-4"
              >
                <div className="space-y-1">
                  <p className="text-[12px] font-semibold text-[var(--color-text-teacher)]">
                    {item.classroomCode || item.classroomName}
                  </p>
                  <h2 className="text-[15px] font-bold text-[var(--color-text-primary)]">
                    {item.title}
                  </h2>
                </div>
                <div className="flex justify-end">
                  <WiseFiButton
                    variant="primary"
                    onClick={() =>
                      navigate(`/assignments/${item.id}/results`, {
                        state: { assignment: item },
                      })
                    }
                  >
                    Xem kết quả →
                  </WiseFiButton>
                </div>
              </article>
            ))}
          </div>
        )}
      </section>
    </StudentShell>
  )
}

function StudentWeakTopicsRoute({ dashboard, loggingOut, onLogout, onUnauthorized }) {
  const navigate = useNavigate()

  return (
    <StudentShell
      student={dashboard?.student}
      activeNav="weak"
      breadcrumb={
        <>
          <span className="font-normal text-[var(--color-text-muted)]">Học tập</span>
          <span className="text-[#cbd5e1]">/</span>
          <span className="font-semibold text-[var(--color-text-primary)]">Chủ điểm yếu & AI</span>
        </>
      }
      onNavigateDashboard={() => navigate('/dashboard')}
      onNavigateResults={() => navigate('/results')}
      onNavigateWeakTopics={() => navigate('/weak-topics')}
      onNavigateGuide={() => navigate('/learning-guide')}
      onOpenProfile={() => navigate('/profile')}
      onLogout={onLogout}
      loggingOut={loggingOut}
    >
      <WeakTopicsPage
        onStartPractice={(exam) =>
          navigate('/learning-guide', {
            state: {
              openAiTarget: {
                assignmentId: exam.assignmentId,
                questionId: '__practice__',
                questionType: 'PRACTICE',
                assignmentTitle: exam.assignmentTitle,
                prompt: `Bài kiểm tra gốc: ${exam.assignmentTitle}`,
              },
            },
          })
        }
        onBackToDashboard={() => navigate('/dashboard')}
        onUnauthorized={onUnauthorized}
      />
    </StudentShell>
  )
}

function StudentLearningGuideRoute({ dashboard, loggingOut, onLogout, onUnauthorized }) {
  const navigate = useNavigate()
  const location = useLocation()
  const initialTarget = location.state?.openAiTarget || null
  const initialTopic = location.state?.topic || ''

  return (
    <StudentShell
      student={dashboard?.student}
      activeNav="help"
      breadcrumb={
        <>
          <span className="font-normal text-[var(--color-text-muted)]">Cá nhân</span>
          <span className="text-[#cbd5e1]">/</span>
          <span className="font-semibold text-[var(--color-text-primary)]">Hướng dẫn học</span>
        </>
      }
      onNavigateDashboard={() => navigate('/dashboard')}
      onNavigateResults={() => navigate('/results')}
      onNavigateWeakTopics={() => navigate('/weak-topics')}
      onNavigateGuide={() => navigate('/learning-guide')}
      onOpenProfile={() => navigate('/profile')}
      onLogout={onLogout}
      loggingOut={loggingOut}
    >
      <AiConversationsPage
        initialTarget={initialTarget}
        initialTopic={initialTopic}
        onOpenAssignmentResults={(assignmentId) => navigate(`/assignments/${assignmentId}/results`)}
        onBackToDashboard={() => navigate('/dashboard')}
        onUnauthorized={onUnauthorized}
      />
    </StudentShell>
  )
}

function StudentProfileRoute({
  dashboard,
  loggingOut,
  onLogout,
  onProfileUpdated,
  onPasswordChanged,
  onUnauthorized,
}) {
  const navigate = useNavigate()

  return (
    <StudentShell
      student={dashboard?.student}
      activeNav=""
      breadcrumb={
        <>
          <button
            type="button"
            onClick={() => navigate('/dashboard')}
            className="cursor-pointer font-medium text-[var(--color-text-secondary)] hover:text-[var(--color-text-primary)]"
          >
            ← Lớp học của tôi
          </button>
          <span className="text-[#cbd5e1]">/</span>
          <span className="truncate font-semibold text-[var(--color-text-primary)]">Hồ sơ cá nhân</span>
        </>
      }
      onNavigateDashboard={() => navigate('/dashboard')}
      onNavigateResults={() => navigate('/results')}
      onNavigateWeakTopics={() => navigate('/weak-topics')}
      onNavigateGuide={() => navigate('/learning-guide')}
      onOpenProfile={() => navigate('/profile')}
      onLogout={onLogout}
      loggingOut={loggingOut}
    >
      <ProfilePage
        onBack={() => navigate('/dashboard')}
        onProfileUpdated={onProfileUpdated}
        onPasswordChanged={onPasswordChanged}
        onUnauthorized={onUnauthorized}
      />
    </StudentShell>
  )
}

function StudentWorkspace() {
  const { isSignedIn, checkingSession, signOut, clearSession } = useAuth()
  const location = useLocation()
  const navigate = useNavigate()
  const [dashboard, setDashboard] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(false)
  const [loggingOut, setLoggingOut] = useState(false)
  const [joinModalOpen, setJoinModalOpen] = useState(false)
  const [joinSubmitting, setJoinSubmitting] = useState(false)
  const [prefilledJoinCode, setPrefilledJoinCode] = useState('')
  const [recentJoinedClass, setRecentJoinedClass] = useState(null)
  const [sessionExpiredModalOpen, setSessionExpiredModalOpen] = useState(false)
  const passwordChangedPendingRef = useRef(false)
  const expireTimerRef = useRef(null)

  useEffect(() => {
    return () => {
      if (expireTimerRef.current) {
        window.clearTimeout(expireTimerRef.current)
      }
    }
  }, [])

  const handleUnauthorized = useCallback(async () => {
    if (passwordChangedPendingRef.current) return
    await signOut().catch(() => {})
  }, [signOut])

  const loadDashboard = useCallback(
    async ({ silent = false } = {}) => {
      if (!isSignedIn) return
      if (!silent) {
        setLoading(true)
      }
      setError(false)
      try {
        const data = await studentClassroomApi.getDashboard()
        setDashboard(data)
      } catch (err) {
        if (err?.status === 401) {
          await handleUnauthorized()
          return
        }
        if (!silent) {
          setError(true)
        }
      } finally {
        if (!silent) {
          setLoading(false)
        }
      }
    },
    [handleUnauthorized, isSignedIn],
  )

  useEffect(() => {
    if (!isSignedIn) return
    loadDashboard()
    const pendingCode = consumePendingJoinCode()
    if (pendingCode) {
      setPrefilledJoinCode(pendingCode)
      setJoinModalOpen(true)
    }
  }, [isSignedIn, loadDashboard])

  const handleInviteCode = useCallback((normalizedCode) => {
    setPrefilledJoinCode(normalizedCode)
    setJoinModalOpen(true)
  }, [])

  const handleClassJoined = useCallback(
    (joinedClass) => {
      setRecentJoinedClass(joinedClass)
      setPrefilledJoinCode('')
      void loadDashboard({ silent: true })
    },
    [loadDashboard],
  )

  const handlePasswordChanged = useCallback(() => {
    passwordChangedPendingRef.current = true
    if (expireTimerRef.current) {
      window.clearTimeout(expireTimerRef.current)
    }
    expireTimerRef.current = window.setTimeout(() => {
      setSessionExpiredModalOpen(true)
    }, 2000)
  }, [])

  const handleReloginAfterPasswordChange = useCallback(() => {
    passwordChangedPendingRef.current = false
    setSessionExpiredModalOpen(false)
    clearSession()
    navigate('/login', { replace: true, state: { passwordChanged: true } })
  }, [clearSession, navigate])

  const handleProfileUpdated = useCallback((updated) => {
    setDashboard((prev) => {
      if (!prev?.student) return prev
      const words = (updated.fullName || '').trim().split(/\s+/).filter(Boolean)
      const initials =
        words.length >= 2
          ? `${words[0][0]}${words[words.length - 1][0]}`.toUpperCase()
          : (updated.fullName || 'HS').slice(0, 2).toUpperCase()
      return {
        ...prev,
        student: {
          ...prev.student,
          fullName: updated.fullName,
          initials,
        },
      }
    })
  }, [])

  async function handleLogout() {
    if (loggingOut) return
    setLoggingOut(true)
    try {
      await signOut()
    } finally {
      setLoggingOut(false)
    }
  }

  if (checkingSession) {
    return null
  }

  if (!isSignedIn) {
    if (location.pathname === '/join') {
      const code = new URLSearchParams(location.search).get('code')
      if (code) {
        savePendingJoinCode(code)
      }
    }
    return <Navigate replace to="/login" />
  }

  const classes = dashboard?.classes || []
  const showModal = joinModalOpen && (classes.length > 0 || !loading)

  return (
    <NotificationsProvider
      enabled={isSignedIn}
      storageTokenKey="wisefi.auth.student"
      fetcher={studentNotificationFetcher}
      onUnauthorized={handleUnauthorized}
    >
      <Routes>
        <Route
          path="/dashboard"
          element={
            <StudentDashboardRoute
              dashboard={dashboard}
              loading={loading}
              error={error}
              onRetry={() => loadDashboard()}
              loggingOut={loggingOut}
              onLogout={handleLogout}
              initialJoinCode={classes.length === 0 ? prefilledJoinCode : ''}
              recentJoinedClass={recentJoinedClass}
              onDismissJoinedBanner={() => setRecentJoinedClass(null)}
              onClassJoined={handleClassJoined}
              onUnauthorized={handleUnauthorized}
              onOpenJoinModal={() => {
                setPrefilledJoinCode('')
                setJoinModalOpen(true)
              }}
            />
          }
        />
        <Route path="/join" element={<StudentJoinLinkRoute onInviteCode={handleInviteCode} />} />
        <Route
          path="/classes/:classId"
          element={
            <StudentClassDetailRoute
              dashboard={dashboard}
              loading={loading}
              loggingOut={loggingOut}
              onLogout={handleLogout}
              onUnauthorized={handleUnauthorized}
            />
          }
        />
        <Route
          path="/assignments/:assignmentId/*"
          element={
            <StudentAssignmentRoute
              dashboard={dashboard}
              loading={loading}
              loggingOut={loggingOut}
              onLogout={handleLogout}
              onUnauthorized={handleUnauthorized}
              onRefreshDashboard={() => void loadDashboard({ silent: true })}
            />
          }
        />
        <Route
          path="/results"
          element={
            <StudentResultsRoute
              dashboard={dashboard}
              loggingOut={loggingOut}
              onLogout={handleLogout}
            />
          }
        />
        <Route
          path="/weak-topics"
          element={
            <StudentWeakTopicsRoute
              dashboard={dashboard}
              loggingOut={loggingOut}
              onLogout={handleLogout}
              onUnauthorized={handleUnauthorized}
            />
          }
        />
        <Route
          path="/learning-guide"
          element={
            <StudentLearningGuideRoute
              dashboard={dashboard}
              loggingOut={loggingOut}
              onLogout={handleLogout}
              onUnauthorized={handleUnauthorized}
            />
          }
        />
        <Route path="/ai-history" element={<Navigate to="/learning-guide" replace />} />
        <Route
          path="/profile"
          element={
            <StudentProfileRoute
              dashboard={dashboard}
              loggingOut={loggingOut}
              onLogout={handleLogout}
              onProfileUpdated={handleProfileUpdated}
              onPasswordChanged={handlePasswordChanged}
              onUnauthorized={handleUnauthorized}
            />
          }
        />
        <Route path="*" element={<Navigate to="/dashboard" replace />} />
      </Routes>

      {showModal && classes.length > 0 && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center overflow-y-auto bg-[#0f1729]/40 p-4"
          role="dialog"
          aria-modal="true"
          aria-labelledby="join-class-modal-title"
          onMouseDown={(event) => {
            if (event.target === event.currentTarget && !joinSubmitting) {
              setJoinModalOpen(false)
            }
          }}
        >
          <JoinClassPanel
            isModal
            hasEnrolledClasses={classes.length > 0}
            initialCode={prefilledJoinCode}
            onJoined={handleClassJoined}
            onUnauthorized={handleUnauthorized}
            onBusyChange={setJoinSubmitting}
            onOpenClass={(classId) => navigate(`/classes/${classId}`)}
            onClose={() => {
              if (!joinSubmitting) setJoinModalOpen(false)
            }}
          />
        </div>
      )}
      <SessionExpiredModal
        open={sessionExpiredModalOpen}
        onRelogin={handleReloginAfterPasswordChange}
      />
    </NotificationsProvider>
  )
}

export function App() {
  return (
    <AppRouter>
      <AuthProvider role={portal.role}>
        <Routes>
          <Route path="/login" element={<LoginPage portal={portal} registrationPath="/register" />} />
          <Route path="/register" element={<RegisterPage />} />
          <Route path="/*" element={<StudentWorkspace />} />
        </Routes>
      </AuthProvider>
    </AppRouter>
  )
}
