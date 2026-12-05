import { Component, type ErrorInfo, type ReactNode } from 'react';
import { AlertTriangle, RotateCcw } from 'lucide-react';
import { Button } from './Button';

interface Props {
  children: ReactNode;
}

interface State {
  hasError: boolean;
  errorMessage: string;
}

export class ErrorBoundary extends Component<Props, State> {
  state: State = { hasError: false, errorMessage: '' };

  static getDerivedStateFromError(error: Error): State {
    return {
      hasError: true,
      errorMessage: error.message || 'An unexpected interface error occurred.',
    };
  }

  componentDidCatch(error: Error, info: ErrorInfo) {
    console.error('MotoBuddy UI ErrorBoundary:', error, info.componentStack);
  }

  render() {
    if (!this.state.hasError) return this.props.children;

    return (
      <div className="min-h-screen bg-midnight text-ink-primary flex items-center justify-center p-6">
        <div className="max-w-md w-full rounded-2xl border border-status-danger/50 bg-surface p-6 space-y-4 text-center">
          <div className="h-12 w-12 rounded-2xl bg-surface-danger text-status-danger flex items-center justify-center mx-auto">
            <AlertTriangle className="w-6 h-6" />
          </div>
          <div className="space-y-1">
            <h1 className="text-lg font-extrabold text-ink-primary">MotoBuddy Recovered Safely</h1>
            <p className="text-xs text-ink-secondary">{this.state.errorMessage}</p>
          </div>
          <Button
            variant="primary"
            leftIcon={<RotateCcw className="w-4 h-4" />}
            onClick={() => window.location.assign('/')}
            fullWidth
          >
            Reload Cockpit
          </Button>
        </div>
      </div>
    );
  }
}
