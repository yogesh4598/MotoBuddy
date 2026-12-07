import { type FormEvent, useState } from 'react';
import { Eye, EyeOff, Lock, LogIn, Mail } from 'lucide-react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { Button, Card, Input } from '../../components';
import { ROUTE_PATHS } from '../../routes/paths';
import { useAuth } from '../../store/authStore';
import { useToast } from '../../store/toastStore';
import { validateRealEmailInput } from '../../utilities/emailValidation';
import { EmailVerificationPanel } from './EmailVerificationPanel';

export function LoginPage() {
  const { login } = useAuth();
  const { showToast } = useToast();
  const navigate = useNavigate();
  const location = useLocation();
  const redirectTarget =
    (location.state as { from?: string } | null)?.from || ROUTE_PATHS.dashboard;

  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [errorMsg, setErrorMsg] = useState('');
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [pendingEmail, setPendingEmail] = useState<string | null>(null);
  const [verificationMsg, setVerificationMsg] = useState<string | undefined>();

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    const cleanEmail = email.trim().toLowerCase();
    const emailErr = validateRealEmailInput(cleanEmail);
    if (emailErr) {
      setErrorMsg(emailErr);
      return;
    }
    if (!password) {
      setErrorMsg('Please enter your password.');
      return;
    }

    setErrorMsg('');
    setIsSubmitting(true);
    try {
      const result = await login({ email: cleanEmail, password });
      if (result.requiresVerification) {
        setPendingEmail(result.email || cleanEmail);
        setVerificationMsg(result.message);
        showToast({
          type: 'info',
          title: 'Verification Required',
          message: result.message || `Check ${cleanEmail} for your 6-digit code.`,
        });
        return;
      }
      showToast({
        type: 'success',
        title: 'Welcome back',
        message: 'Signed in to your MotoBuddy rider account.',
      });
      navigate(redirectTarget, { replace: true });
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : 'Unable to login. Check credentials.');
    } finally {
      setIsSubmitting(false);
    }
  }

  return (
    <Card className="p-6 sm:p-8 space-y-5 animate-fade-slide">
      <div>
        <p className="text-[11px] font-bold uppercase tracking-[0.14em] text-brand mb-1">
          {pendingEmail ? 'Inbox Security Check' : 'Rider Access'}
        </p>
        <h2 className="text-2xl font-extrabold text-ink-primary">
          {pendingEmail ? 'Verify Your Email' : 'Sign In to MotoBuddy'}
        </h2>
        <p className="mt-1 text-sm text-ink-secondary">
          {pendingEmail
            ? 'Unverified accounts must confirm email ownership before signing in.'
            : 'Log in with the same verified account used on your MotoBuddy Android app.'}
        </p>
      </div>

      {pendingEmail ? (
        <EmailVerificationPanel
          email={pendingEmail}
          initialMessage={verificationMsg}
          onVerified={() => navigate(redirectTarget, { replace: true })}
          onCancel={() => {
            setPendingEmail(null);
            setVerificationMsg(undefined);
          }}
        />
      ) : (
        <form onSubmit={handleSubmit} className="space-y-4" noValidate>
          <Input
            label="Email Address"
            type="email"
            autoComplete="email"
            placeholder="yourname@gmail.com"
            leftIcon={<Mail className="w-4 h-4" />}
            value={email}
            onChange={(e) => setEmail(e.target.value)}
            disabled={isSubmitting}
            required
          />

          <Input
            label="Password"
            type={showPassword ? 'text' : 'password'}
            autoComplete="current-password"
            placeholder="Enter your password"
            leftIcon={<Lock className="w-4 h-4" />}
            rightElement={
              <button
                type="button"
                onClick={() => setShowPassword((prev) => !prev)}
                aria-label={showPassword ? 'Hide password' : 'Show password'}
                className="text-ink-muted hover:text-ink-primary p-1 cursor-pointer"
              >
                {showPassword ? <EyeOff className="w-4 h-4" /> : <Eye className="w-4 h-4" />}
              </button>
            }
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            disabled={isSubmitting}
            required
          />

          {errorMsg && (
            <div
              role="alert"
              className="rounded-xl border border-status-danger/60 bg-surface-danger px-3.5 py-2.5 text-xs font-semibold text-status-danger"
            >
              {errorMsg}
            </div>
          )}

          <Button
            type="submit"
            fullWidth
            size="lg"
            isLoading={isSubmitting}
            leftIcon={<LogIn className="w-4 h-4" />}
          >
            Login to MotoBuddy
          </Button>
        </form>
      )}

      <div className="flex items-center justify-between pt-3 border-t border-subtle text-xs">
        <Link to={ROUTE_PATHS.register} className="font-semibold text-brand hover:underline">
          New rider? Register here
        </Link>
        <Link
          to={ROUTE_PATHS.forgotPassword}
          className="text-ink-secondary hover:text-ink-primary transition-colors"
        >
          Forgot password?
        </Link>
      </div>
    </Card>
  );
}
