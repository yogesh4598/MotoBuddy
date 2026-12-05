import { type HTMLAttributes, type ReactNode } from 'react';

interface CardProps extends HTMLAttributes<HTMLDivElement> {
  children: ReactNode;
  accent?: 'none' | 'orange' | 'cyan' | 'success' | 'warning' | 'danger';
  padded?: boolean;
}

const cardBorderAccent: Record<NonNullable<CardProps['accent']>, string> = {
  none: 'border-divider',
  orange: 'border-brand/50',
  cyan: 'border-cyan/45',
  success: 'border-status-success/50',
  warning: 'border-status-warning/55',
  danger: 'border-status-danger/60',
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
        'rounded-2xl bg-surface border transition-colors duration-150',
        cardBorderAccent[accent],
        padded ? 'p-5' : '',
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
  value: string;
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
        'rounded-xl border border-subtle bg-graphite p-4 flex flex-col justify-between gap-2',
        className,
      ].join(' ')}
    >
      <div className="flex items-center justify-between gap-2">
        <span className="text-[11px] font-bold uppercase tracking-wider text-ink-secondary">{label}</span>
        {icon && <span className={statToneValue[tone]}>{icon}</span>}
      </div>
      <div>
        <p className={['text-xl font-extrabold tabular-nums tracking-tight', statToneValue[tone]].join(' ')}>
          {value}
        </p>
        {helper && <p className="mt-0.5 text-xs text-ink-muted">{helper}</p>}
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
      <div className="flex items-center gap-2.5">
        <span className="h-4 w-1 rounded-full bg-brand shrink-0" />
        <div>
          <h2 className="text-sm font-bold uppercase tracking-wider text-ink-primary">{title}</h2>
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
    <header className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between pb-5 border-b border-subtle">
      <div>
        {kicker && (
          <p className="text-[11px] font-bold uppercase tracking-[0.14em] text-brand mb-1">
            {kicker}
          </p>
        )}
        <h1 className="text-2xl font-extrabold tracking-tight text-ink-primary">{title}</h1>
        {description && <p className="mt-1 text-sm text-ink-secondary max-w-2xl">{description}</p>}
      </div>
      {actions && <div className="flex flex-wrap items-center gap-2.5 shrink-0">{actions}</div>}
    </header>
  );
}
