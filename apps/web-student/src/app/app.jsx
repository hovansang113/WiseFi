import { useCallback, useEffect, useState } from 'react'
import {
  BrowserRouter,
  Navigate,
  Route,
  Routes,
  useLocation,
  useNavigate,
  useParams,
  useSearchParams,
} from 'react-router'
import { AuthProvider, LoginPage, useAuth } from '@wisefi/auth'
import { portal } from '../features/auth/portal.js'
import { RegisterPage } from '../features/auth/register-page.jsx'
import { studentClassroomApi } from '../features/dashboard/api/student-classroom-api.js'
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
import { SubmissionStatusPage } from '../features/submission/pages/submission-status-page.jsx'
import { useExamCameraMonitoring } from '../features/proctoring/use-exam-camera-monitoring.js'
import { useExamTabMonitoring } from '../features/proctoring/use-exam-tab-monitoring.js'
import { ClassDetailPage } from '../features/dashboard/pages/class-detail-page.jsx'
import { StudentDashboardPage } from '../features/dashboard/pages/student-dashboard-page.jsx'
import { WritingEditorPage } from '../features/writing/pages/writing-editor-page.jsx'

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

function StudentAssignmentRoute({ dashboard, loading, loggingOut, onLogout, onUnauthorized }) {
  const { assignmentId } = useParams()
  const location = useLocation()
  const navigate = useNavigate()

  const stateAssignment = location.state?.assignment || null
  const matchedAssignment =
    stateAssignment ||
    dashboard?.recentAssignments?.find((item) => String(item.id) === String(assignmentId)) ||
    null

  const targetScreen = location.pathname.endsWith('/pre-exam')
    ? 'pre-exam'
    : location.pathname.endsWith('/editor')
      ? 'editor'
      : location.pathname.endsWith('/results')
        ? 'results'
        : location.pathname.endsWith('/submitted') || location.pathname.endsWith('/submission')
          ? 'submitted'
          : 'detail'

  const isActiveExamEditor =
    matchedAssignment?.mode === 'exam' &&
    matchedAssignment?.status === 'in_progress' &&
    matchedAssignment?.attemptId != null &&
    targetScreen === 'editor'

  const tabMonitoring = useExamTabMonitoring({
    assignmentId: matchedAssignment?.id,
    attemptId: matchedAssignment?.attemptId,
    enabled: isActiveExamEditor && matchedAssignment?.monitorTab === true,
  })
  const cameraMonitoring = useExamCameraMonitoring({
    assignmentId: matchedAssignment?.id,
    attemptId: matchedAssignment?.attemptId,
    enabled: isActiveExamEditor && matchedAssignment?.recordingRequired === true,
  })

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
            {matchedAssignment?.title || `Bài tập #${assignmentId}`}
          </span>
        </>
      }
      onNavigateDashboard={() => navigate('/dashboard')}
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
          tabMonitoring={{ ...tabMonitoring, camera: cameraMonitoring }}
          loadingAssignment={loading && !stateAssignment}
          onBackToClass={(classId) => navigate(`/classes/${classId}`)}
          onBackToDashboard={() => navigate('/dashboard')}
          onUnauthorized={onUnauthorized}
          onSubmitted={() =>
            navigate(`/assignments/${assignmentId}/submitted`, {
              state: { assignment: matchedAssignment },
            })
          }
        />
      ) : (
        <SubmissionStatusPage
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

function StudentWorkspace() {
  const { isSignedIn, checkingSession, signOut } = useAuth()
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

  const handleUnauthorized = useCallback(async () => {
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
    <>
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
    </>
  )
}

export function App() {
  return (
    <BrowserRouter>
      <AuthProvider role={portal.role}>
        <Routes>
          <Route path="/login" element={<LoginPage portal={portal} registrationPath="/register" />} />
          <Route path="/register" element={<RegisterPage />} />
          <Route path="/*" element={<StudentWorkspace />} />
        </Routes>
      </AuthProvider>
    </BrowserRouter>
  )
}
