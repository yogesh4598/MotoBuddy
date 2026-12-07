import {
  type InputHTMLAttributes,
  type SelectHTMLAttributes,
  type TextareaHTMLAttributes,
  type ReactNode,
  useId,
} from 'react';

interface FieldWrapperProps {
  id: string;
  label?: string;
  error?: string;
  helperText?: string;
  children: ReactNode;
  className?: string;
}

function FieldWrapper({ id, label, error, helperText, children, className = '' }: FieldWrapperProps) {
  return (
    <div className={['flex flex-col gap-1.5', className].filter(Boolean).join(' ')}>
      {label && (
        <label htmlFor={id} className="text-xs font-semibold uppercase tracking-wider text-ink-secondary">
          {label}
        </label>
      )}
      {children}
      {error ? (
        <p className="text-xs font-medium text-status-danger">{error}</p>
      ) : helperText ? (
        <p className="text-xs text-ink-muted">{helperText}</p>
      ) : null}
    </div>
  );
}

interface InputProps extends InputHTMLAttributes<HTMLInputElement> {
  label?: string;
  error?: string;
  helperText?: string;
  leftIcon?: ReactNode;
  rightElement?: ReactNode;
  containerClassName?: string;
}

export function Input({
  label,
  error,
  helperText,
  leftIcon,
  rightElement,
  containerClassName = '',
  className = '',
  id,
  ...props
}: InputProps) {
  const generatedId = useId();
  const inputId = id ?? generatedId;

  return (
    <FieldWrapper id={inputId} label={label} error={error} helperText={helperText} className={containerClassName}>
      <div className="relative flex items-center">
        {leftIcon && (
          <span className="pointer-events-none absolute left-3.5 text-ink-muted flex items-center">
            {leftIcon}
          </span>
        )}
        <input
          id={inputId}
          aria-invalid={Boolean(error)}
          className={[
            'w-full h-10 rounded-xl bg-carbon/70 text-sm text-ink-primary placeholder:text-ink-muted',
            'border transition-all duration-150 shadow-[inset_0_1px_2px_rgba(0,0,0,0.45)]',
            error ? 'border-status-danger focus:border-status-danger' : 'border-divider hover:border-highlight focus:border-brand',
            'focus:outline-none focus:ring-2',
            error ? 'focus:ring-status-danger/25' : 'focus:ring-brand/25',
            'disabled:opacity-60 disabled:cursor-not-allowed',
            leftIcon ? 'pl-10' : 'pl-3.5',
            rightElement ? 'pr-10' : 'pr-3.5',
            className,
          ]
            .filter(Boolean)
            .join(' ')}
          {...props}
        />
        {rightElement && (
          <div className="absolute right-2.5 flex items-center">{rightElement}</div>
        )}
      </div>
    </FieldWrapper>
  );
}

interface TextareaProps extends TextareaHTMLAttributes<HTMLTextAreaElement> {
  label?: string;
  error?: string;
  helperText?: string;
  containerClassName?: string;
}

export function Textarea({
  label,
  error,
  helperText,
  containerClassName = '',
  className = '',
  id,
  rows = 3,
  ...props
}: TextareaProps) {
  const generatedId = useId();
  const fieldId = id ?? generatedId;

  return (
    <FieldWrapper id={fieldId} label={label} error={error} helperText={helperText} className={containerClassName}>
      <textarea
        id={fieldId}
        rows={rows}
        aria-invalid={Boolean(error)}
        className={[
          'w-full rounded-xl bg-graphite px-3.5 py-2.5 text-sm text-ink-primary placeholder:text-ink-muted',
          'border transition-colors duration-150 resize-y',
          error ? 'border-status-danger focus:border-status-danger' : 'border-divider focus:border-brand',
          'focus:outline-none focus:ring-2',
          error ? 'focus:ring-status-danger/25' : 'focus:ring-brand/25',
          'disabled:opacity-60 disabled:cursor-not-allowed',
          className,
        ]
          .filter(Boolean)
          .join(' ')}
        {...props}
      />
    </FieldWrapper>
  );
}

interface SelectOption {
  value: string;
  label: string;
}

interface SelectProps extends SelectHTMLAttributes<HTMLSelectElement> {
  label?: string;
  error?: string;
  helperText?: string;
  options: SelectOption[];
  containerClassName?: string;
}

export function Select({
  label,
  error,
  helperText,
  options,
  containerClassName = '',
  className = '',
  id,
  ...props
}: SelectProps) {
  const generatedId = useId();
  const fieldId = id ?? generatedId;

  return (
    <FieldWrapper id={fieldId} label={label} error={error} helperText={helperText} className={containerClassName}>
      <select
        id={fieldId}
        aria-invalid={Boolean(error)}
        className={[
          'w-full h-10 rounded-xl bg-graphite px-3.5 text-sm text-ink-primary',
          'border transition-colors duration-150 cursor-pointer',
          error ? 'border-status-danger focus:border-status-danger' : 'border-divider focus:border-brand',
          'focus:outline-none focus:ring-2',
          error ? 'focus:ring-status-danger/25' : 'focus:ring-brand/25',
          className,
        ]
          .filter(Boolean)
          .join(' ')}
        {...props}
      >
        {options.map((opt) => (
          <option key={opt.value} value={opt.value} className="bg-surface text-ink-primary">
            {opt.label}
          </option>
        ))}
      </select>
    </FieldWrapper>
  );
}
