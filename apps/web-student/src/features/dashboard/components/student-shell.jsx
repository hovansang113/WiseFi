import { useState } from 'react'
import { useNavigate } from 'react-router'
import { NotificationBellPopover } from '@wisefi/ui/components/notification-bell-popover'
import { useNotifications } from '@wisefi/ui/hooks/use-notifications-feed'
import { cn } from '@wisefi/ui/lib/utils'
import { WiseFiBadge, WiseFiLogo } from './wisefi-primitives.jsx'
import classesIcon from '../assets/icon-classes.svg'
import resultsIcon from '../assets/icon-results.svg'
import weakIcon from '../assets/icon-weak.svg'
import progressIcon from '../assets/icon-progress.svg'
import helpIcon from '../assets/icon-help.svg'
import logoutIcon from '../assets/icon-logout.svg'

const NAV_LEARNING = [
  { id: 'classes', label: 'Lớp học của tôi', icon: classesIcon },
  { id: 'results', label: 'Điểm số & Nhận xét', icon: resultsIcon },
  { id: 'weak', label: 'Chủ điểm yếu & AI', icon: weakIcon },
]

const NAV_PERSONAL = [
  { id: 'progress', label: 'Tiến độ tự sửa', icon: progressIcon },
  { id: 'help', label: 'Hướng dẫn học', icon: helpIcon },
]

export function StudentShell({
  student,
  activeNav = 'classes',
  breadcrumb,
  onNavigateDashboard,
  onNavigateResults,
  onNavigateWeakTopics,
  onNavigateGuide,
  onOpenProfile,
  onLogout,
  loggingOut = false,
  showNavigation = true,
  children,
}) {
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false)
  const navigate = useNavigate()
  const notifications = useNotifications()

  const initials = student?.initials || 'HS'
  const studentName = student?.fullName || 'Học sinh'

  const handleNavClick = (itemId) => {
    setMobileMenuOpen(false)
    if (itemId === 'classes') {
      onNavigateDashboard?.()
    } else if (itemId === 'results') {
      onNavigateResults?.()
    } else if (itemId === 'weak') {
      onNavigateWeakTopics?.()
    } else if (itemId === 'help') {
      onNavigateGuide?.()
    }
  }

  return (
    <div className={cn(
      'flex min-h-screen bg-[var(--color-bg-canvas)] text-[var(--color-text-primary)]',
      showNavigation && '[--student-header-offset:57px]',
    )}>
      {showNavigation && mobileMenuOpen && (
        <div
          className="fixed inset-0 z-30 bg-slate-900/25 lg:hidden"
          onClick={() => setMobileMenuOpen(false)}
          aria-hidden="true"
        />
      )}

      <aside
        className={cn(
          'fixed inset-y-0 left-0 z-40 w-[240px] shrink-0 flex-col gap-5 border-r border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-4 py-5 transition-transform duration-200 lg:sticky lg:top-0 lg:h-screen lg:translate-x-0',
          showNavigation ? 'flex' : 'hidden',
          mobileMenuOpen ? 'translate-x-0' : '-translate-x-full',
        )}
      >
        <button
          type="button"
          onClick={() => handleNavClick('classes')}
          className="flex cursor-pointer items-start pb-1 pl-[6px] pt-[2px] text-left focus-visible:outline-none"
          aria-label="Về trang Lớp học của tôi"
        >
          <WiseFiLogo />
        </button>

        <nav className="flex flex-1 flex-col gap-5 overflow-y-auto" aria-label="Điều hướng học sinh">
          <div className="flex flex-col gap-1">
            <p className="pb-1 pl-[10px] text-[11px] font-semibold tracking-[0.6px] text-[#94a3b8]">
              HỌC TẬP
            </p>
            {NAV_LEARNING.map((item) => {
              const isActive = activeNav === item.id
              const isImplemented =
                item.id === 'classes' || item.id === 'results' || item.id === 'weak'
              return (
                <button
                  key={item.id}
                  type="button"
                  disabled={!isImplemented}
                  onClick={() => handleNavClick(item.id)}
                  title={!isImplemented ? 'Tính năng thuộc User Story tiếp theo' : undefined}
                  className={cn(
                    'flex w-full items-center gap-[10px] rounded-[8px] px-[10px] py-[9px] text-left text-[13px] transition-colors',
                    isActive
                      ? 'bg-[var(--color-bg-teacher-soft)] font-semibold text-[var(--color-text-teacher)]'
                      : 'font-medium text-[var(--color-text-secondary)]',
                    isImplemented ? 'cursor-pointer hover:bg-[#f8fafc]' : 'cursor-default opacity-75',
                  )}
                >
                  <img src={item.icon} alt="" className="size-4 shrink-0" />
                  <span className="truncate">{item.label}</span>
                </button>
              )
            })}
          </div>

          <div className="flex flex-col gap-1">
            <p className="pb-1 pl-[10px] text-[11px] font-semibold tracking-[0.6px] text-[#94a3b8]">
              CÁ NHÂN
            </p>
            {NAV_PERSONAL.map((item) => {
              const isActive = activeNav === item.id
              const isImplemented = item.id === 'help'
              return (
                <button
                  key={item.id}
                  type="button"
                  disabled={!isImplemented}
                  onClick={() => handleNavClick(item.id)}
                  title={!isImplemented ? 'Tính năng thuộc User Story tiếp theo' : undefined}
                  className={cn(
                    'flex w-full items-center gap-[10px] rounded-[8px] px-[10px] py-[9px] text-left text-[13px] transition-colors',
                    isActive
                      ? 'bg-[var(--color-bg-teacher-soft)] font-semibold text-[var(--color-text-teacher)]'
                      : 'font-medium text-[var(--color-text-secondary)]',
                    isImplemented ? 'cursor-pointer hover:bg-[#f8fafc]' : 'cursor-default opacity-75',
                  )}
                >
                  <img src={item.icon} alt="" className="size-4 shrink-0" />
                  <span className="truncate">{item.label}</span>
                </button>
              )
            })}
          </div>
        </nav>

        <div className="border-t border-[var(--color-border-default)] pt-3">
          <button
            type="button"
            onClick={onLogout}
            disabled={loggingOut}
            className="flex w-full cursor-pointer items-center gap-[10px] rounded-[8px] px-[10px] py-[9px] text-left text-[13px] font-medium text-[var(--color-text-secondary)] transition-colors hover:bg-[#f8fafc] disabled:opacity-60"
          >
            <img src={logoutIcon} alt="" className="size-4 shrink-0" />
            <span>{loggingOut ? 'Đang đăng xuất…' : 'Đăng xuất'}</span>
          </button>
        </div>
      </aside>

      <div className="flex min-w-0 flex-1 flex-col">
        <header className={cn(
          'sticky top-0 z-20 min-h-[56px] items-center justify-between gap-3 border-b border-[var(--color-border-default)] bg-[var(--color-bg-surface)] px-4 py-2 sm:px-6',
          showNavigation ? 'flex' : 'hidden',
        )}>
          <div className="flex min-w-0 items-center gap-2.5">
            <button
              type="button"
              onClick={() => setMobileMenuOpen(true)}
              className="inline-flex size-9 cursor-pointer items-center justify-center rounded-[10px] border border-[var(--color-border-default)] bg-[var(--color-bg-surface)] text-[16px] text-[var(--color-text-primary)] lg:hidden"
              aria-label="Mở menu"
            >
              ☰
            </button>
            <div className="flex min-w-0 items-center gap-2 truncate text-[13px]">{breadcrumb}</div>
          </div>

          <div className="flex shrink-0 items-center gap-2.5">
            {notifications && (
              <NotificationBellPopover
                notifications={notifications}
                onNavigateTarget={(targetUrl) => navigate(targetUrl)}
              />
            )}

            <button
              type="button"
              onClick={() => onOpenProfile?.()}
              className="flex shrink-0 cursor-pointer items-center gap-[10px] rounded-full border border-[var(--color-border-default)] bg-[var(--color-bg-canvas)] py-1 pl-[6px] pr-[10px] transition-colors hover:bg-[var(--color-bg-subtle)]"
              aria-label="Mở hồ sơ học sinh"
            >
              <span className="flex size-7 items-center justify-center rounded-full bg-[#dbeafe] text-[11px] font-bold text-[var(--color-text-teacher)]">
                {initials}
              </span>
              <span className="hidden max-w-[140px] truncate text-[13px] font-semibold text-[var(--color-text-primary)] sm:inline">
                {studentName}
              </span>
              <WiseFiBadge tone="blue">Học sinh</WiseFiBadge>
            </button>
          </div>
        </header>

        <main className="mx-auto w-full max-w-[1200px] flex-1 px-4 py-5 sm:px-6">{children}</main>
      </div>
    </div>
  )
}
