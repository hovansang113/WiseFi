import { cn } from '@wisefi/ui/lib/utils'
import wisefiMark from '../assets/wisefi-mark.svg'

export function WiseFiLogo({ className }) {
  return (
    <div className={cn('flex items-center gap-2 select-none', className)}>
      <img src={wisefiMark} alt="WiseFi" className="h-[30px] w-[36px] shrink-0" width={36} height={30} />
      <span className="flex items-start text-[21px] font-bold leading-none tracking-[-0.01em]">
        <span className="text-[#10182b]">Wise</span>
        <span className="text-[#12aacf]">Fi</span>
      </span>
    </div>
  )
}

const BADGE_TONES = {
  blue: 'bg-[var(--color-bg-teacher-soft)] text-[var(--color-text-teacher)]',
  solidBlue: 'bg-[var(--color-action-teacher)] text-[var(--color-text-on-accent)]',
  amber: 'bg-[var(--color-bg-warning-soft)] text-[var(--color-text-warning)]',
  green: 'bg-[var(--color-bg-student-soft)] text-[var(--color-text-student)]',
  red: 'bg-[var(--color-bg-danger-soft)] text-[var(--color-text-danger)]',
  gray: 'bg-[var(--color-bg-subtle)] text-[var(--color-text-secondary)]',
}

export function WiseFiBadge({ tone = 'blue', className, children, ...props }) {
  return (
    <span
      className={cn(
        'inline-flex items-center whitespace-nowrap rounded-full px-3 py-[5px] text-[12px] font-semibold leading-[16px]',
        BADGE_TONES[tone] || BADGE_TONES.blue,
        className,
      )}
      {...props}
    >
      {children}
    </span>
  )
}

const BUTTON_VARIANTS = {
  primary:
    'bg-[var(--color-action-teacher)] text-[var(--color-text-on-accent)] hover:bg-[var(--color-action-teacher-hover)] border border-transparent',
  soft:
    'bg-[var(--color-bg-teacher-soft)] text-[var(--color-text-teacher)] border border-[var(--color-border-teacher)] hover:bg-[#dbeafe]',
  outline:
    'bg-[var(--color-bg-surface)] text-[var(--color-text-primary)] border border-[var(--color-border-default)] hover:bg-[#f8fafc]',
}

export function WiseFiButton({
  variant = 'primary',
  type = 'button',
  className,
  children,
  ...props
}) {
  return (
    <button
      type={type}
      className={cn(
        'inline-flex cursor-pointer items-center justify-center whitespace-nowrap rounded-[12px] px-[18px] py-[10px] text-[14px] font-semibold leading-[20px] transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[var(--color-action-teacher)] focus-visible:ring-offset-2 disabled:pointer-events-none disabled:opacity-50',
        BUTTON_VARIANTS[variant] || BUTTON_VARIANTS.primary,
        className,
      )}
      {...props}
    >
      {children}
    </button>
  )
}
