import { AlertTriangle, CheckCircle2, Info, X, XCircle } from 'lucide-react';
import { type ToastType, useToast } from '../../store/toastStore';

const toastTone: Record<ToastType, { box: string; iconColor: string; Icon: typeof Info }> = {
  success: {
    box: 'border-status-success/60 bg-surface-success',
    iconColor: 'text-status-success',
    Icon: CheckCircle2,
  },
  warning: {
    box: 'border-status-warning/60 bg-surface-warning',
    iconColor: 'text-status-warning',
    Icon: AlertTriangle,
  },
  error: {
    box: 'border-status-danger/60 bg-surface-danger',
    iconColor: 'text-status-danger',
    Icon: XCircle,
  },
  info: {
    box: 'border-cyan/55 bg-surface',
    iconColor: 'text-cyan',
    Icon: Info,
  },
};

export function ToastViewport() {
  const { toasts, dismissToast } = useToast();

  if (toasts.length === 0) return null;

  return (
    <div
      className="fixed bottom-4 right-4 z-50 flex flex-col gap-2.5 w-full max-w-sm pointer-events-none px-4 sm:px-0"
      aria-live="polite"
    >
      {toasts.map((toast) => {
        const { box, iconColor, Icon } = toastTone[toast.type];
        return (
          <div
            key={toast.id}
            className={[
              'pointer-events-auto rounded-xl border p-3.5 shadow-xl animate-fade-slide flex items-start gap-3',
              box,
            ].join(' ')}
          >
            <Icon className={['w-5 h-5 shrink-0 mt-0.5', iconColor].join(' ')} />
            <div className="flex-1 min-w-0">
              <p className="text-sm font-bold text-ink-primary">{toast.title}</p>
              {toast.message && (
                <p className="text-xs text-ink-secondary mt-0.5 leading-relaxed">{toast.message}</p>
              )}
            </div>
            <button
              type="button"
              onClick={() => dismissToast(toast.id)}
              aria-label="Dismiss notification"
              className="rounded-md p-1 text-ink-muted hover:text-ink-primary cursor-pointer"
            >
              <X className="w-4 h-4" />
            </button>
          </div>
        );
      })}
    </div>
  );
}
