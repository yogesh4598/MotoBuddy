import { type ButtonHTMLAttributes, type ReactNode } from 'react';
import { Loader2 } from 'lucide-react';

export type ButtonVariant = 'primary' | 'secondary' | 'cyan' | 'danger' | 'ghost';
export type ButtonSize = 'sm' | 'md' | 'lg';

interface ButtonProps extends ButtonHTMLAttributes<HTMLButtonElement> {
  variant?: ButtonVariant;
  size?: ButtonSize;
  isLoading?: boolean;
  leftIcon?: ReactNode;
  rightIcon?: ReactNode;
  fullWidth?: boolean;
}

const variantClasses: Record<ButtonVariant, string> = {
  primary:
    'btn-3d-sheen bg-gradient-to-b from-brand-light via-brand to-brand-deep text-midnight border border-brand-light/55 font-extrabold ' +
    'shadow-[inset_0_1px_0_rgba(255,255,255,0.4),0_5px_0_#8C3500,0_12px_24px_-8px_rgba(255,107,0,0.65)] ' +
    'hover:-translate-y-[1px] hover:brightness-110 active:translate-y-[3px] active:shadow-[inset_0_1px_0_rgba(255,255,255,0.25),0_2px_0_#8C3500]',
  secondary:
    'bg-gradient-to-b from-elevated to-graphite text-ink-primary border border-divider/90 font-semibold ' +
    'shadow-[inset_0_1px_0_rgba(255,255,255,0.08),0_4px_0_#06080D,0_10px_20px_-10px_rgba(0,0,0,0.75)] ' +
    'hover:-translate-y-[1px] hover:border-highlight active:translate-y-[3px] active:shadow-[0_1px_0_#06080D]',
  cyan:
    'btn-3d-sheen bg-gradient-to-b from-cyan/25 to-cyan/10 text-cyan border border-cyan/55 font-bold ' +
    'shadow-[inset_0_1px_0_rgba(0,212,255,0.35),0_4px_0_#005B70,0_10px_22px_-8px_rgba(0,212,255,0.45)] ' +
    'hover:-translate-y-[1px] hover:bg-cyan/22 active:translate-y-[3px] active:shadow-[0_1px_0_#005B70]',
  danger:
    'bg-gradient-to-b from-status-danger/25 to-surface-danger text-status-danger border border-status-danger/60 font-bold ' +
    'shadow-[inset_0_1px_0_rgba(255,77,87,0.28),0_4px_0_#591219] ' +
    'hover:-translate-y-[1px] active:translate-y-[3px] active:shadow-[0_1px_0_#591219]',
  ghost:
    'bg-transparent text-ink-secondary hover:text-ink-primary hover:bg-elevated/70 border border-transparent font-medium active:scale-[0.97]',
};

const sizeClasses: Record<ButtonSize, string> = {
  sm: 'h-8 px-3 text-xs rounded-lg gap-1.5',
  md: 'h-10 px-4 text-sm rounded-xl gap-2',
  lg: 'h-11 px-5 text-sm rounded-xl gap-2',
};

export function Button({
  variant = 'primary',
  size = 'md',
  isLoading = false,
  leftIcon,
  rightIcon,
  fullWidth = false,
  disabled,
  className = '',
  children,
  type = 'button',
  ...props
}: ButtonProps) {
  const isDisabled = disabled || isLoading;

  return (
    <button
      type={type}
      disabled={isDisabled}
      className={[
        'inline-flex items-center justify-center transition-all duration-150 cursor-pointer select-none',
        'focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand/70 focus-visible:ring-offset-2 focus-visible:ring-offset-midnight',
        'disabled:opacity-50 disabled:cursor-not-allowed',
        variantClasses[variant],
        sizeClasses[size],
        fullWidth ? 'w-full' : '',
        className,
      ]
        .filter(Boolean)
        .join(' ')}
      {...props}
    >
      {isLoading ? <Loader2 className="w-4 h-4 animate-spin shrink-0" /> : leftIcon}
      {children}
      {!isLoading && rightIcon}
    </button>
  );
}
