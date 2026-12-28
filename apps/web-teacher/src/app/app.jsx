import { useCallback, useEffect, useRef, useState } from 'react'
import { BrowserRouter, Link, Navigate, Route, Routes, useNavigate, useParams, useSearchParams } from 'react-router'
import { AuthProvider, LoginPage, SessionExpiredModal, useAuth } from '@wisefi/auth'
import { dashboardApi } from '../features/dashboard/api/dashboard-api.js'
import { CreateClassModal } from '../features/dashboard/components/create-class-modal.jsx'
import { TeacherShell } from '../features/dashboard/components/teacher-shell.jsx'
import { WiseFiButton } from '../features/dashboard/components/wisefi-primitives.jsx'
import { ClassDetailPage } from '../features/dashboard/pages/class-detail-page.jsx'
import { TeacherDashboardPage } from '../features/dashboard/pages/teacher-dashboard-page.jsx'
import { ProfilePage } from '../features/profile/pages/profile-page.jsx'
import { portal } from '../features/auth/portal.js'
import { ClassroomManager } from '../features/classes/classroom-manager.jsx'
import { TeacherExamPage } from '../features/exams/pages/teacher-exam-page.jsx'
import { TeacherProctorReviewPage } from '../features/proctoring/pages/teacher-proctor-review-page.jsx'

function TeacherDashboardRoute({
  dashboard,
  loading,
  error,
  onRetry,
  loggingOut,
  onLogout,
  onOpenCreateClass,
}) {
  const navigate = useNavigate()
  const classes = dashboard?.classes || []
  const recentAssignments = dashboard?.recentAssignments || []
  const pendingReviewCount = classes
    .filter((c) => !c.archived)
    .reduce((sum, c) => sum + (c.pendingReviewCount || 0), 0)

  return (
    <TeacherShell
      teacher={dashboard?.teacher}
      classes={classes}
      selectedClass={null}
      pendingReviewCount={pendingReviewCount}
      activeNav="dashboard"
      breadcrumb={
        <>
          <span className="font-normal text-[var(--color-text-muted)]">Giảng dạy</span>
          <span className="text-[#cbd5e1]">/</span>
          <span className="font-semibold text-[var(--color-text-primary)]">Lớp học</span>
        </>
      }
      onNavigateDashboard={() => navigate('/dashboard')}
      onSelectClass={(classId) => navigate(`/classes/${classId}`)}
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
        <TeacherDashboardPage
          teacher={dashboard?.teacher}
          classes={classes}
          recentAssignments={recentAssignments}
          stats={dashboard?.stats}
          loading={loading}
          onOpenClass={(classId) => navigate(`/classes/${classId}`)}
          onOpenCreateClass={onOpenCreateClass}
          onOpenExam={() => navigate('/exams')}
          onOpenRecentTarget={(classId) => navigate(`/classes/${classId}`)}
        />
      )}
    </TeacherShell>
  )
}

function TeacherClassDetailRoute({ dashboard, loading, loggingOut, onLogout }) {
  const { classId } = useParams()
  const navigate = useNavigate()
  const [classDetail, setClassDetail] = useState(null)
  const [detailLoading, setDetailLoading] = useState(true)
  const [detailError, setDetailError] = useState(false)
  const [detailReloadTick, setDetailReloadTick] = useState(0)

  const classes = dashboard?.classes || []
  const pendingReviewCount = classes
    .filter((c) => !c.archived)
    .reduce((sum, c) => sum + (c.pendingReviewCount || 0), 0)

  useEffect(() => {
    if (!classId || !dashboard) return undefined
    let active = true
    setDetailLoading(true)
    setDetailError(false)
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
        setDetailError(true)
        setDetailLoading(false)
      })
    return () => {
      active = false
    }
  }, [classId, dashboard, detailReloadTick])

  const selectedClass =
    classDetail?.classroom || classes.find((c) => String(c.id) === String(classId)) || null

  return (
    <TeacherShell
      teacher={dashboard?.teacher}
      classes={classes}
      selectedClass={selectedClass}
      pendingReviewCount={pendingReviewCount}
      activeNav="dashboard"
      breadcrumb={
        <>
          <button
            type="button"
            onClick={() => navigate('/dashboard')}
            className="cursor-pointer font-normal text-[var(--color-text-muted)] hover:text-[var(--color-text-primary)]"
          >
            Lớp học
          </button>
          <span className="text-[#cbd5e1]">/</span>
          <span className="font-semibold text-[var(--color-text-primary)]">
            {selectedClass?.displayCode || '...'}
          </span>
        </>
      }
      onNavigateDashboard={() => navigate('/dashboard')}
      onSelectClass={(id) => navigate(`/classes/${id}`)}
      onOpenProfile={() => navigate('/profile')}
      onLogout={onLogout}
      loggingOut={loggingOut}
    >
      <ClassDetailPage
        classroom={selectedClass}
        assignments={classDetail?.assignments || []}
        classInfo={classDetail?.classInfo}
        students={classDetail?.students || []}
        error={detailError}
        loading={loading || detailLoading}
        onBack={() => navigate('/dashboard')}
        onRetry={() => setDetailReloadTick((tick) => tick + 1)}
        onGenerateQr={async () => (await dashboardApi.getClassInviteQr(classId)).qrCodeDataUri}
        onOpenExam={() => navigate(`/exams?classId=${classId}`)}
        onReviewMonitoring={(assignment) => navigate(
          `/classes/${classId}/assignments/${assignment.id}/monitoring`,
        )}
        onManageAssignment={async (assignmentId, settings) => {
          await dashboardApi.updateAssignmentManagement(assignmentId, settings)
          setDetailReloadTick((tick) => tick + 1)
        }}
      />
    </TeacherShell>
  )
}

function TeacherProctorReviewRoute({ dashboard, loading, error, loggingOut, onLogout }) {
  const { classId, assignmentId } = useParams()
  const navigate = useNavigate()
  const [classDetail, setClassDetail] = useState(null)
  const [detailLoading, setDetailLoading] = useState(true)
  const [detailError, setDetailError] = useState(false)

  useEffect(() => {
    if (!classId) {
      setDetailLoading(false)
      setDetailError(true)
      return undefined
    }
    if (!dashboard) {
      if (!loading) {
        setDetailLoading(false)
        setDetailError(true)
      }
      return undefined
    }
    const controller = new AbortController()
    setDetailLoading(true)
    setDetailError(false)
    dashboardApi.getClassDetail(classId, controller.signal)
      .then((data) => {
        setClassDetail(data)
        setDetailLoading(false)
      })
      .catch((error) => {
        if (error?.name === 'AbortError') return
        setClassDetail(null)
        setDetailError(true)
        setDetailLoading(false)
      })
    return () => controller.abort()
  }, [classId, dashboard, loading])

  const classroom = dashboard?.classes?.find((item) => String(item.id) === String(classId))
  const assignment = classDetail?.assignments?.find((item) => String(item.id) === String(assignmentId))

  return (
    <TeacherShell
      teacher={dashboard?.teacher}
      classes={dashboard?.classes || []}
      selectedClass={classroom}
      activeNav="submissions"
      breadcrumb={
        <>
          <button type="button" onClick={() => navigate(`/classes/${classId}`)} className="text-[var(--color-text-muted)] hover:underline">
            {classroom?.displayCode || 'Lớp học'}
          </button>
          <span className="text-[#cbd5e1]">/</span>
          <span className="font-semibold text-[var(--color-text-primary)]">Nhật ký giám sát</span>
        </>
      }
      onNavigateDashboard={() => navigate('/dashboard')}
      onSelectClass={(id) => navigate(`/classes/${id}`)}
      onOpenProfile={() => navigate('/profile')}
      onLogout={onLogout}
      loggingOut={loggingOut}
    >
      {loading || detailLoading ? (
        <div className="rounded-xl border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] p-8 text-center text-[13px]" aria-busy="true">Đang tải bài thi…</div>
      ) : error || detailError || !assignment || assignment.mode !== 'exam' ? (
        <div className="rounded-xl border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] p-8 text-center">
          <h1 className="font-semibold text-[var(--color-text-primary)]">Không tìm thấy bài thi</h1>
          <p className="mt-1 text-[13px] text-[var(--color-text-secondary)]">Bài thi không tồn tại hoặc bạn chưa được phân công phụ trách lớp.</p>
          <button type="button" onClick={() => navigate(`/classes/${classId}`)} className="mt-3 font-semibold text-[var(--color-text-teacher)] hover:underline">Quay lại lớp</button>
        </div>
      ) : (
        <TeacherProctorReviewPage
          assignmentId={assignment.id}
          assignmentTitle={assignment.title}
          className={classroom?.displayCode || classroom?.name}
          onBack={() => navigate(`/classes/${classId}`)}
        />
      )}
    </TeacherShell>
  )
}

function TeacherExamRoute({ dashboard, loading, error, onRetry, loggingOut, onLogout }) {
  const navigate = useNavigate()
  const [searchParams, setSearchParams] = useSearchParams()
  const classes = (dashboard?.classes || []).filter((classroom) => !classroom.archived)
  const selectedClass = classes.find((classroom) => String(classroom.id) === searchParams.get('classId'))
  const selectClass = (id) => setSearchParams(id ? { classId: id } : {}, { replace: true })

  return (
    <TeacherShell
      teacher={dashboard?.teacher}
      classes={classes}
      selectedClass={selectedClass}
      pendingReviewCount={classes.reduce((sum, classroom) => sum + (classroom.pendingReviewCount || 0), 0)}
      activeNav="create"
      breadcrumb={
        <>
          <Link className="text-[var(--color-text-muted)] hover:underline" to="/dashboard">Lớp học</Link>
          {selectedClass && (
            <>
              <span aria-hidden="true" className="text-[#cbd5e1]">/</span>
              <Link className="truncate text-[var(--color-text-muted)] hover:underline" to={`/classes/${selectedClass.id}`}>
                {selectedClass.displayCode}
              </Link>
            </>
          )}
          <span aria-hidden="true" className="text-[#cbd5e1]">/</span>
          <span className="whitespace-nowrap font-semibold" aria-current="page">Tạo đề</span>
        </>
      }
      onNavigateDashboard={() => navigate('/dashboard')}
      onSelectClass={selectClass}
      onClearClass={() => selectClass('')}
      onOpenProfile={() => navigate('/profile')}
      onLogout={onLogout}
      loggingOut={loggingOut}
    >
      <TeacherExamPage classes={classes} selectedClass={selectedClass} onSelectClass={selectClass}
        classesLoading={loading} classesError={error} onRetryClasses={onRetry} />
    </TeacherShell>
  )
}

function TeacherProfileRoute({
  dashboard,
  loggingOut,
  onLogout,
  onProfileUpdated,
  onPasswordChanged,
  onUnauthorized,
}) {
  const navigate = useNavigate()
  const classes = dashboard?.classes || []
  const pendingReviewCount = classes
    .filter((c) => !c.archived)
    .reduce((sum, c) => sum + (c.pendingReviewCount || 0), 0)

  return (
    <TeacherShell
      teacher={dashboard?.teacher}
      classes={classes}
      selectedClass={null}
      pendingReviewCount={pendingReviewCount}
      activeNav=""
      breadcrumb={
        <>
          <button
            type="button"
            onClick={() => navigate('/dashboard')}
            className="cursor-pointer font-normal text-[var(--color-text-muted)] hover:text-[var(--color-text-primary)]"
          >
            Giảng dạy
          </button>
          <span className="text-[#cbd5e1]">/</span>
          <span className="font-semibold text-[var(--color-text-primary)]">Hồ sơ cá nhân</span>
        </>
      }
      onNavigateDashboard={() => navigate('/dashboard')}
      onSelectClass={(id) => navigate(`/classes/${id}`)}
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
    </TeacherShell>
  )
}

function TeacherWorkspace() {
  const { isSignedIn, signOut, clearSession } = useAuth()
  const navigate = useNavigate()
  const [dashboard, setDashboard] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(false)
  const [reloadTick, setReloadTick] = useState(0)
  const [createOpen, setCreateOpen] = useState(false)
  const [loggingOut, setLoggingOut] = useState(false)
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

  const handleLogout = useCallback(async () => {
    if (loggingOut) return
    setLoggingOut(true)
    try {
      await signOut()
      navigate('/login', { replace: true })
    } catch {
      // Keep the current session state if logout fails transiently.
    } finally {
      setLoggingOut(false)
    }
  }, [loggingOut, navigate, signOut])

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

  const handleUnauthorized = useCallback(async () => {
    if (passwordChangedPendingRef.current) return
    await signOut().catch(() => {})
    navigate('/login', { replace: true })
  }, [navigate, signOut])

  const handleProfileUpdated = useCallback((updated) => {
    setDashboard((prev) => {
      if (!prev?.teacher) return prev
      const words = (updated.fullName || '').trim().split(/\s+/).filter(Boolean)
      const initials =
        words.length >= 2
          ? `${words[0][0]}${words[words.length - 1][0]}`.toUpperCase()
          : (updated.fullName || 'GV').slice(0, 2).toUpperCase()
      return {
        ...prev,
        teacher: {
          ...prev.teacher,
          fullName: updated.fullName,
          initials,
        },
      }
    })
  }, [])

  useEffect(() => {
    if (!isSignedIn) return undefined
    let active = true
    setLoading(true)
    setError(false)
    dashboardApi
      .getDashboard()
      .then((data) => {
        if (!active) return
        setDashboard(data)
        setLoading(false)
      })
      .catch(async (err) => {
        if (!active) return
        if (err?.status === 401 || err?.status === 403) {
          if (passwordChangedPendingRef.current) {
            setLoading(false)
            return
          }
          await signOut().catch(() => {})
          navigate('/login', { replace: true })
          return
        }
        setError(true)
        setLoading(false)
      })
    return () => {
      active = false
    }
  }, [isSignedIn, reloadTick, navigate, signOut])

  if (!isSignedIn) {
    return <Navigate replace to="/login" />
  }

  const handleCreateClass = (newClass) => {
    setDashboard((prev) => {
      const prevClasses = prev?.classes || []
      return {
        ...prev,
        classes: [newClass, ...prevClasses],
        stats: {
          ...prev?.stats,
          activeClassCount: prevClasses.filter((c) => !c.archived).length + 1,
        },
      }
    })
  }

  const handleCreateClassWithApi = async (classroom) => {
    const created = await dashboardApi.createClass(classroom)
    const rawName = created.name?.trim() || classroom.name
    const separator = rawName.indexOf('·')
    const prefix = separator > 0 ? rawName.slice(0, separator).trim() : ''
    const displayName = separator > 0 && rawName.slice(separator + 1).trim()
      ? rawName.slice(separator + 1).trim()
      : rawName
    const displayCode = prefix && prefix.length <= 16
      ? prefix
      : rawName.length <= 12 && !rawName.includes(' ')
        ? rawName.toUpperCase()
        : `CLS-${created.id}`

    handleCreateClass({
      id: created.id,
      displayCode,
      name: displayName,
      joinCode: created.joinCode,
      studentCount: 0,
      pendingReviewCount: 0,
      activeExamCount: 0,
      averageScore: null,
      gradedAssignmentCount: 0,
      archived: false,
      assignments: [],
    })

    return created
  }

  return (
    <>
      <Routes>
        <Route
          path="/dashboard"
          element={
            <TeacherDashboardRoute
              dashboard={dashboard}
              loading={loading}
              error={error}
              onRetry={() => setReloadTick((n) => n + 1)}
              loggingOut={loggingOut}
              onLogout={handleLogout}
              onOpenCreateClass={() => setCreateOpen(true)}
            />
          }
        />
        <Route
          path="/exams"
          element={
            <TeacherExamRoute
              dashboard={dashboard}
              loading={loading}
              error={error}
              onRetry={() => setReloadTick((n) => n + 1)}
              loggingOut={loggingOut}
              onLogout={handleLogout}
            />
          }
        />
        <Route
          path="/classes/:classId"
          element={
            <TeacherClassDetailRoute
              dashboard={dashboard}
              loading={loading}
              loggingOut={loggingOut}
              onLogout={handleLogout}
            />
          }
        />
        <Route
          path="/classes/:classId/assignments/:assignmentId/monitoring"
          element={
            <TeacherProctorReviewRoute
              dashboard={dashboard}
              loading={loading}
              error={error}
              loggingOut={loggingOut}
              onLogout={handleLogout}
            />
          }
        />
        <Route path="/classes/manage" element={<ClassroomManager />} />
        <Route
          path="/profile"
          element={
            <TeacherProfileRoute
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

      <CreateClassModal
        open={createOpen}
        onClose={() => setCreateOpen(false)}
        onCreate={handleCreateClassWithApi}
      />

      <SessionExpiredModal
        open={sessionExpiredModalOpen}
        onRelogin={handleReloginAfterPasswordChange}
      />
    </>
  )
}

export function App() {
  return (
    <BrowserRouter>
      <AuthProvider role={portal.role}>
        <Routes>
          <Route path="/login" element={<LoginPage portal={portal} />} />
          <Route path="/*" element={<TeacherWorkspace />} />
        </Routes>
      </AuthProvider>
    </BrowserRouter>
  )
}
