import { useCallback, useEffect, useState } from 'react'
import { BrowserRouter, Navigate, Route, Routes, useNavigate, useParams } from 'react-router'
import { AuthProvider, LoginPage, useAuth } from '@wisefi/auth'
import { portal } from '../features/auth/portal.js'
import { RegisterPage } from '../features/auth/register-page.jsx'
import { dashboardApi } from '../features/dashboard/api/dashboard-api.js'
import { JoinClassPanel } from '../features/dashboard/components/join-class-panel.jsx'
import { StudentShell } from '../features/dashboard/components/student-shell.jsx'
import { WiseFiButton } from '../features/dashboard/components/wisefi-primitives.jsx'
import { ClassDetailPage } from '../features/dashboard/pages/class-detail-page.jsx'
import { StudentDashboardPage } from '../features/dashboard/pages/student-dashboard-page.jsx'

function StudentDashboardRoute({
  dashboard,
  loading,
  error,
  onRetry,
  loggingOut,
  onLogout,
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
          onOpenClass={(classId) => navigate(`/classes/${classId}`)}
          onOpenJoinModal={onOpenJoinModal}
        />
      )}
    </StudentShell>
  )
}

function StudentClassDetailRoute({ dashboard, loading, loggingOut, onLogout }) {
  const { classId } = useParams()
  const navigate = useNavigate()
  const [classDetail, setClassDetail] = useState(null)
  const [detailLoading, setDetailLoading] = useState(true)

  useEffect(() => {
    if (!classId || !dashboard) return undefined
    let active = true
    setDetailLoading(true)
    dashboardApi
      .getClassDetail(classId)
      .then((data) => {
        if (!active) return
        setClassDetail(data)
        setDetailLoading(false)
      })
      .catch(() => {
        if (!active) return
        setClassDetail(null)
        setDetailLoading(false)
      })
    return () => {
      active = false
    }
  }, [classId, dashboard])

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
        onBackToClasses={() => navigate('/dashboard')}
      />
    </StudentShell>
  )
}

function StudentWorkspace() {
  const { isSignedIn, checkingSession, signOut } = useAuth()
  const [dashboard, setDashboard] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(false)
  const [loggingOut, setLoggingOut] = useState(false)
  const [joinModalOpen, setJoinModalOpen] = useState(false)

  const loadDashboard = useCallback(async () => {
    if (!isSignedIn) return
    setLoading(true)
    setError(false)
    try {
      const data = await dashboardApi.getDashboard()
      setDashboard(data)
    } catch (err) {
      if (err?.status === 401) {
        await signOut().catch(() => {})
        return
      }
      setError(true)
    } finally {
      setLoading(false)
    }
  }, [isSignedIn, signOut])

  useEffect(() => {
    if (isSignedIn) {
      loadDashboard()
    }
  }, [isSignedIn, loadDashboard])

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
    return <Navigate replace to="/login" />
  }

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
              onRetry={loadDashboard}
              loggingOut={loggingOut}
              onLogout={handleLogout}
              onOpenJoinModal={() => setJoinModalOpen(true)}
            />
          }
        />
        <Route
          path="/classes/:classId"
          element={
            <StudentClassDetailRoute
              dashboard={dashboard}
              loading={loading}
              loggingOut={loggingOut}
              onLogout={handleLogout}
            />
          }
        />
        <Route path="*" element={<Navigate to="/dashboard" replace />} />
      </Routes>

      {joinModalOpen && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-[#0f1729]/40 p-4"
          role="dialog"
          aria-modal="true"
          aria-label="Tham gia lớp"
        >
          <JoinClassPanel isModal onClose={() => setJoinModalOpen(false)} />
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
