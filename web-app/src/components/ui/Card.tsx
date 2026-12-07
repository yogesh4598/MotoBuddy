import { type HTMLAttributes, type ReactNode } from 'react';

interface CardProps extends HTMLAttributes<HTMLDivElement> {
  children: ReactNode;
  accent?: 'none' | 'orange' | 'cyan' | 'success' | 'warning' | 'danger';
  padded?: boolean;
}

const cardBorderAccent: Record<NonNullable<CardProps['accent']>, string> = {
  none: 'border-divider hover:border-highlight/80',
  orange: 'border-brand/50 shadow-[0_0_28px_-14px_rgba(255,107,0,0.45)]',
  cyan: 'border-cyan/45 shadow-[0_0_28px_-14px_rgba(0,212,255,0.4)]',
  success: 'border-status-success/45 shadow-[0_0_28px_-14px_rgba(46,213,115,0.35)]',
  warning: 'border-status-warning/50 shadow-[0_0_28px_-14px_rgba(255,176,32,0.35)]',
  danger: 'border-status-danger/55 shadow-[0_0_28px_-14px_rgba(255,77,87,0.4)]',
};

export function Card({
  children,
  accent = 'none',
  padded = true,
  className = '',
  ...props
}: CardProps) {
  return (
    <div
      className={[
        'rounded-2xl surface-3d border transition-all duration-200 hover:-translate-y-0.5',
        cardBorderAccent[accent],
        padded ? 'p-5 sm:p-6' : '',
        className,
      ]
        .filter(Boolean)
        .join(' ')}
      {...props}
    >
      {children}
    </div>
  );
}

export type BadgeTone = 'neutral' | 'orange' | 'cyan' | 'success' | 'warning' | 'danger';

const badgeStyles: Record<BadgeTone, string> = {
  neutral: 'bg-graphite text-ink-secondary border-divider',
  orange: 'bg-brand/15 text-brand border-brand/45',
  cyan: 'bg-cyan/15 text-cyan border-cyan/45',
  success: 'bg-surface-success text-status-success border-status-success/50',
  warning: 'bg-surface-warning text-status-warning border-status-warning/50',
  danger: 'bg-surface-danger text-status-danger border-status-danger/55',
};

export function Badge({
  children,
  tone = 'neutral',
  className = '',
}: {
  children: ReactNode;
  tone?: BadgeTone;
  className?: string;
}) {
  return (
    <span
      className={[
        'inline-flex items-center gap-1.5 rounded-full border px-2.5 py-0.5 text-[11px] font-bold tracking-wider uppercase',
        badgeStyles[tone],
        className,
      ].join(' ')}
    >
      {children}
    </span>
  );
}

interface StatTileProps {
  label: string;
  value: ReactNode;
  helper?: string;
  icon?: ReactNode;
  tone?: 'orange' | 'cyan' | 'success' | 'warning' | 'danger' | 'neutral';
  className?: string;
}

const statToneValue: Record<NonNullable<StatTileProps['tone']>, string> = {
  neutral: 'text-ink-primary',
  orange: 'text-brand',
  cyan: 'text-cyan',
  success: 'text-status-success',
  warning: 'text-status-warning',
  danger: 'text-status-danger',
};

const statToneBadge: Record<NonNullable<StatTileProps['tone']>, string> = {
  neutral: 'bg-elevated/80 border-divider text-ink-secondary',
  orange: 'bg-brand/15 border-brand/30 text-brand',
  cyan: 'bg-cyan/15 border-cyan/30 text-cyan',
  success: 'bg-status-success/15 border-status-success/30 text-status-success',
  warning: 'bg-status-warning/15 border-status-warning/30 text-status-warning',
  danger: 'bg-status-danger/15 border-status-danger/30 text-status-danger',
};

export function StatTile({
  label,
  value,
  helper,
  icon,
  tone = 'neutral',
  className = '',
}: StatTileProps) {
  return (
    <div
      className={[
        'rounded-2xl border border-divider/90 surface-3d p-4 flex flex-col justify-between gap-3',
        'hover:-translate-y-1 hover:border-highlight transition-all duration-200',
        className,
      ].join(' ')}
    >
      <div className="flex items-center justify-between gap-2">
        <span className="text-[11px] font-bold uppercase tracking-[0.11em] text-ink-secondary">{label}</span>
        {icon && (
          <span
            className={[
              'h-7 w-7 rounded-lg border flex items-center justify-center shrink-0',
              statToneBadge[tone],
            ].join(' ')}
          >
            {icon}
          </span>
        )}
      </div>
      <div>
        <p className={['text-[22px] font-extrabold tabular-nums tracking-tight leading-tight', statToneValue[tone]].join(' ')}>
          {value}
        </p>
        {helper && <p className="mt-1 text-xs text-ink-muted line-clamp-1">{helper}</p>}
      </div>
    </div>
  );
}

interface SectionHeaderProps {
  title: string;
  subtitle?: string;
  action?: ReactNode;
  className?: string;
}

export function SectionHeader({ title, subtitle, action, className = '' }: SectionHeaderProps) {
  return (
    <div className={['flex flex-wrap items-center justify-between gap-3', className].join(' ')}>
      <div className="flex items-center gap-3">
        <span className="h-5 w-1 rounded-full bg-gradient-to-b from-brand to-brand-light shadow-[0_0_10px_rgba(255,107,0,0.65)] shrink-0" />
        <div>
          <h2 className="text-sm font-extrabold uppercase tracking-[0.08em] text-ink-primary">{title}</h2>
          {subtitle && <p className="text-xs text-ink-muted mt-0.5">{subtitle}</p>}
        </div>
      </div>
      {action && <div className="flex items-center gap-2">{action}</div>}
    </div>
  );
}

interface PageHeaderProps {
  kicker?: string;
  title: string;
  description?: string;
  actions?: ReactNode;
}

export function PageHeader({ kicker, title, description, actions }: PageHeaderProps) {
  return (
    <header className="relative overflow-hidden rounded-2xl border border-divider/90 surface-anodized px-5 py-5 sm:px-6 sm:py-5 flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
      <div
        aria-hidden="true"
        className="pointer-events-none absolute -right-12 -top-12 h-40 w-40 rounded-full bg-brand/10 blur-2xl"
      />
      <div className="relative z-10">
        {kicker && (
          <span className="inline-flex items-center gap-1.5 rounded-full border border-brand/35 bg-brand/10 px-2.5 py-0.5 text-[10px] font-extrabold uppercase tracking-[0.14em] text-brand mb-2">
            <span className="h-1.5 w-1.5 rounded-full bg-brand animate-pulse" />
            {kicker}
          </span>
        )}
        <h1 className="text-2xl sm:text-[26px] font-extrabold tracking-tight text-ink-primary">{title}</h1>
        {description && <p className="mt-1 text-sm text-ink-secondary max-w-2xl leading-relaxed">{description}</p>}
      </div>
      {actions && <div className="relative z-10 flex flex-wrap items-center gap-2.5 shrink-0">{actions}</div>}
    </header>
  );
}
