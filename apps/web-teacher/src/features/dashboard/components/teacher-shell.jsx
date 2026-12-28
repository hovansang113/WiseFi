import { useEffect, useRef, useState } from 'react'
import { useNavigate } from 'react-router'
import { cn } from '@wisefi/ui/lib/utils'
import { WiseFiLogo } from './wisefi-primitives.jsx'
import iconDashboard from '../assets/icon-dashboard.svg'
import iconCreate from '../assets/icon-create.svg'
import iconSubmissions from '../assets/icon-submissions.svg'
import iconGrading from '../assets/icon-grading.svg'
import iconRubrics from '../assets/icon-rubrics.svg'
import iconReports from '../assets/icon-reports.svg'
import iconLogout from '../assets/icon-logout.svg'
import iconChevronDown from '../assets/icon-chevron-down.svg'
import iconBell from '../assets/icon-bell.svg'

const NAV_TEACHING = [
  { id: 'dashboard', label: 'Lớp học', icon: iconDashboard },
  { id: 'create', label: 'Tạo đề', icon: iconCreate },
  { id: 'submissions', label: 'Bài nộp & Giám sát', icon: iconSubmissions },
  { id: 'grading', label: 'Kết quả & Nhận xét AI', icon: iconGrading },
]

const NAV_LIBRARY = [
  { id: 'rubrics', label: 'Tiêu chí', icon: iconRubrics },
  { id: 'reports', label: 'Tiến độ học viên', icon: iconReports },
]

export function TeacherShell({
  teacher,
  classes = [],
  selectedClass = null,
  pendingReviewCount = 0,
  activeNav = 'dashboard',
  breadcrumb,
  onNavigateDashboard,
  onClearClass = onNavigateDashboard,
  onSelectClass,
  onOpenProfile,
  onLogout,
  loggingOut = false,
  children,
}) {
  const navigate = useNavigate()
  const [switcherOpen, setSwitcherOpen] = useState(false)
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false)
  const switcherRef = useRef(null)

  useEffect(() => {
    function handleOutsideClick(event) {
      if (switcherRef.current && !switcherRef.current.contains(event.target)) {
        setSwitcherOpen(false)
      }
    }
    document.addEventListener('mousedown', handleOutsideClick)
    return () => document.removeEventListener('mousedown', handleOutsideClick)
  }, [])

  const classSwitcherLabel = selectedClass
    ? `Lớp: ${selectedClass.displayCode}`
    : classes.length > 0
      ? `Lớp: Tất cả (${classes.length})`
      : 'Lớp: Chưa có lớp'

  const initials = teacher?.initials || 'GV'
  const teacherName = teacher?.fullName || 'Giáo viên'

  const handleNavClick = (itemId) => {
    setMobileMenuOpen(false)
    if (itemId === 'dashboard') {
      onNavigateDashboard?.()
    }
    if (itemId === 'create' && activeNav !== 'create') {
      navigate(selectedClass && !selectedClass.archived ? `/exams?classId=${selectedClass.id}` : '/exams')
    }
    if (itemId === 'submissions') {
      const targetClass = selectedClass || classes.find((c) => !c.archived) || classes[0]
      navigate(targetClass ? `/classes/${targetClass.id}/submissions` : '/dashboard')
    }
    if (itemId === 'grading') {
      const classroom = selectedClass || classes.find((item) => !item.archived) || classes[0]
      if (classroom) navigate(`/classes/${classroom.id}?tab=grading`)
    }
    if (itemId === 'rubrics' && activeNav !== 'rubrics') {
      navigate('/writing-criteria')
    }
    if (itemId === 'reports') {
      const classroom = selectedClass || classes.find((item) => !item.archived) || classes[0]
      navigate(classroom ? `/classes/${classroom.id}?tab=progress` : '/dashboard')
    }
  }

  return (
    <div className="flex min-h-screen bg-[var(--color-bg-canvas)] text-[var(--color-text-primary)]">
      {mobileMenuOpen && (
        <div
          className="fixed inset-0 z-30 bg-slate-900/25 lg:hidden"
          onClick={() => setMobileMenuOpen(false)}
          aria-hidden="true"
        />
      )}

      <aside
        id="teacher-workspace-menu"
        className={cn(
          'fixed inset-y-0 left-0 z-40 flex w-[240px] shrink-0 flex-col gap-5 border-r border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-4 py-5 transition-transform duration-200 lg:sticky lg:top-0 lg:h-screen lg:translate-x-0',
          mobileMenuOpen ? 'visible translate-x-0' : 'invisible -translate-x-full lg:visible',
        )}
      >
        <button
          type="button"
          onClick={() => handleNavClick('dashboard')}
          className="flex cursor-pointer items-start pb-1 pl-[6px] pt-[2px] text-left focus-visible:outline-none"
          aria-label="Về trang Lớp học"
        >
          <WiseFiLogo />
        </button>

        <nav className="flex flex-1 flex-col gap-5 overflow-y-auto" aria-label="Điều hướng giáo viên">
          <div className="flex flex-col gap-1">
            <p className="pb-1 pl-[10px] text-[11px] font-semibold tracking-[0.6px] text-[#94a3b8]">
              GIẢNG DẠY
            </p>
            {NAV_TEACHING.map((item) => {
              const isActive = activeNav === item.id
              return (
                <button
                  key={item.id}
                  type="button"
                  aria-current={isActive ? 'page' : undefined}
                  onClick={() => handleNavClick(item.id)}
                  className={cn(
                    'flex w-full cursor-pointer items-center justify-between rounded-[8px] px-[10px] py-[9px] text-left text-[13px] transition-colors',
                    isActive
                      ? 'bg-[var(--color-bg-teacher-soft)] font-semibold text-[var(--color-text-teacher)]'
                      : 'font-medium text-[var(--color-text-secondary)] hover:bg-[#f8fafc]',
                  )}
                >
                  <span className="flex items-center gap-[10px]">
                    <img src={item.icon} alt="" className="size-4 shrink-0" width={16} height={16} />
                    <span className="whitespace-nowrap">{item.label}</span>
                  </span>
                  {item.id === 'grading' && pendingReviewCount > 0 && (
                    <span className="rounded-full bg-[var(--color-bg-warning-soft)] px-[7px] py-[1px] text-[11px] font-semibold text-[var(--color-text-warning)]">
                      {pendingReviewCount}
                    </span>
                  )}
                </button>
              )
            })}
          </div>

          <div className="flex flex-col gap-1">
            <p className="pb-1 pl-[10px] text-[11px] font-semibold tracking-[0.6px] text-[#94a3b8]">
              THƯ VIỆN
            </p>
            {NAV_LIBRARY.map((item) => {
              const isActive = activeNav === item.id
              return (
                <button
                  key={item.id}
                  type="button"
                  aria-current={isActive ? 'page' : undefined}
                  onClick={() => handleNavClick(item.id)}
                  className={cn(
                    'flex w-full cursor-pointer items-center gap-[10px] rounded-[8px] px-[10px] py-[9px] text-left text-[13px] transition-colors',
                    isActive
                      ? 'bg-[var(--color-bg-teacher-soft)] font-semibold text-[var(--color-text-teacher)]'
                      : 'font-medium text-[var(--color-text-secondary)] hover:bg-[#f8fafc]',
                  )}
                >
                  <img src={item.icon} alt="" className="size-4 shrink-0" width={16} height={16} />
                  <span className="whitespace-nowrap">{item.label}</span>
                </button>
              )
            })}
          </div>
        </nav>

        <div className="flex flex-col gap-2 pt-2">
          <div className="h-px w-full bg-[var(--color-border-default)]" />
          <button
            type="button"
            disabled={loggingOut}
            onClick={() => {
              setMobileMenuOpen(false)
              onLogout?.()
            }}
            className="flex w-full cursor-pointer items-center gap-[10px] rounded-[8px] px-[10px] py-[9px] text-left text-[13px] font-medium text-[var(--color-text-secondary)] transition-colors hover:bg-[#f8fafc] disabled:pointer-events-none disabled:opacity-50"
          >
            <img src={iconLogout} alt="" className="size-4 shrink-0" width={16} height={16} />
            <span className="whitespace-nowrap">{loggingOut ? 'Đang đăng xuất…' : 'Đăng xuất'}</span>
          </button>
        </div>
      </aside>

      <div className="flex min-w-0 flex-1 flex-col">
        <header className="sticky top-0 z-20 flex h-[56px] shrink-0 items-center justify-between border-b border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-4 lg:px-6">
          <div className="flex min-w-0 items-center gap-3">
            <button
              type="button"
              onClick={() => setMobileMenuOpen(true)}
              className="inline-flex size-8 items-center justify-center rounded-[8px] border border-[var(--color-border-default)] text-[var(--color-text-secondary)] lg:hidden"
              aria-label="Mở menu"
              aria-expanded={mobileMenuOpen}
              aria-controls="teacher-workspace-menu"
            >
              <span className="text-[15px] leading-none">☰</span>
            </button>
            <nav aria-label="Breadcrumb" className="flex items-center gap-2 text-[13px]">
              {breadcrumb}
            </nav>
          </div>

          <div className="flex items-center gap-2.5">
            <div className="relative hidden sm:block" ref={switcherRef}>
              <button
                type="button"
                onClick={() => setSwitcherOpen((prev) => !prev)}
                className="flex cursor-pointer items-center gap-1.5 rounded-[8px] border border-[var(--color-border-default)] bg-[var(--color-bg-canvas)] py-[6px] pl-3 pr-[10px] text-[12px] font-medium text-[var(--color-text-primary)] transition-colors hover:bg-[var(--color-bg-subtle)]"
              >
                <span className="whitespace-nowrap">{classSwitcherLabel}</span>
                <img src={iconChevronDown} alt="" className="size-[14px] shrink-0" width={14} height={14} />
              </button>

              {switcherOpen && (
                <div className="absolute right-0 top-[calc(100%+6px)] z-30 w-60 rounded-[12px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] p-1.5 shadow-[0px_8px_24px_0px_rgba(15,23,42,0.08)]">
                  <button
                    type="button"
                    onClick={() => {
                      setSwitcherOpen(false)
                      onClearClass?.()
                    }}
                    className={cn(
                      'flex w-full cursor-pointer items-center justify-between rounded-[8px] px-3 py-2 text-left text-[13px] transition-colors',
                      !selectedClass
                        ? 'bg-[var(--color-bg-teacher-soft)] font-semibold text-[var(--color-text-teacher)]'
                        : 'text-[var(--color-text-primary)] hover:bg-[#f8fafc]',
                    )}
                  >
                    <span>Tất cả lớp học</span>
                    <span className="text-[12px] text-[var(--color-text-muted)]">{classes.length}</span>
                  </button>
                  {classes.length > 0 && <div className="my-1 h-px bg-[var(--color-border-default)]" />}
                  {classes.map((cls) => (
                    <button
                      key={cls.id}
                      type="button"
                      onClick={() => {
                        setSwitcherOpen(false)
                        onSelectClass?.(cls.id)
                      }}
                      className={cn(
                        'flex w-full cursor-pointer items-center justify-between rounded-[8px] px-3 py-2 text-left text-[13px] transition-colors',
                        selectedClass?.id === cls.id
                          ? 'bg-[var(--color-bg-teacher-soft)] font-semibold text-[var(--color-text-teacher)]'
                          : 'text-[var(--color-text-primary)] hover:bg-[#f8fafc]',
                      )}
                    >
                      <span className="truncate">{cls.displayCode}</span>
                      {cls.pendingReviewCount > 0 && (
                        <span className="ml-2 shrink-0 rounded-full bg-[var(--color-bg-warning-soft)] px-2 py-0.5 text-[11px] font-semibold text-[var(--color-text-warning)]">
                          {cls.pendingReviewCount}
                        </span>
                      )}
                    </button>
                  ))}
                </div>
              )}
            </div>

            <button
              type="button"
              className="flex cursor-pointer items-center gap-[5px] rounded-[8px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-[10px] py-[6px] transition-colors hover:bg-[#f8fafc]"
              aria-label="Thông báo"
            >
              <img src={iconBell} alt="" className="size-[15px] shrink-0" width={15} height={15} />
              <span className="rounded-full bg-[var(--color-bg-danger-soft)] px-[5px] py-px text-[11px] font-semibold leading-tight text-[#b91c1c]">
                {pendingReviewCount > 0 ? Math.min(pendingReviewCount, 99) : 0}
              </span>
            </button>

            <button
              type="button"
              onClick={() => onOpenProfile?.()}
              className="flex cursor-pointer items-center gap-2 rounded-full border border-[var(--color-border-default)] bg-[var(--color-bg-canvas)] py-1 pl-1.5 pr-[10px] transition-colors hover:bg-[var(--color-bg-subtle)]"
              aria-label="Mở hồ sơ giáo viên"
            >
              <span className="flex size-[26px] shrink-0 items-center justify-center rounded-full bg-[var(--color-bg-teacher-soft)] text-[11px] font-semibold text-[var(--color-text-teacher)]">
                {initials}
              </span>
              <span className="hidden whitespace-nowrap text-[12px] font-semibold text-[var(--color-text-primary)] sm:inline">
                {teacherName}
              </span>
            </button>
          </div>
        </header>

        <main className="flex flex-1 flex-col gap-4 px-4 pb-7 pt-5 lg:px-6">
          {children}
        </main>
      </div>
    </div>
  )
}
