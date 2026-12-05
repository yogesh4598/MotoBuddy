import { type FormEvent, useState } from 'react';
import { Eye, EyeOff, Lock, Mail, User, UserPlus } from 'lucide-react';
import { Link, useNavigate } from 'react-router-dom';
import { Button, Card, Input } from '../../components';
import { ROUTE_PATHS } from '../../routes/paths';
import { useAuth } from '../../store/authStore';
import { useToast } from '../../store/toastStore';

export function RegisterPage() {
  const { register } = useAuth();
  const { showToast } = useToast();
  const navigate = useNavigate();

  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [errorMsg, setErrorMsg] = useState('');
  const [isSubmitting, setIsSubmitting] = useState(false);

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    const cleanName = name.trim();
    const cleanEmail = email.trim();

    if (cleanName.length < 2) {
      setErrorMsg('Please enter your full name (at least 2 characters).');
      return;
    }
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(cleanEmail)) {
      setErrorMsg('Please enter a valid email address.');
      return;
    }
    if (password.length < 6) {
      setErrorMsg('Password must be at least 6 characters.');
      return;
    }
    if (password !== confirmPassword) {
      setErrorMsg('Passwords do not match.');
      return;
    }

    setErrorMsg('');
    setIsSubmitting(true);
    try {
      await register({ name: cleanName, email: cleanEmail, password });
      showToast({
        type: 'success',
        title: 'Account Created',
        message: `Welcome to MotoBuddy 2, ${cleanName}!`,
      });
      navigate(ROUTE_PATHS.dashboard, { replace: true });
    } catch (err) {
      setErrorMsg(
        err instanceof Error ? err.message : 'Unable to register account. Try again.'
      );
    } finally {
      setIsSubmitting(false);
    }
  }

  return (
    <Card className="p-6 sm:p-8 space-y-5 animate-fade-slide">
      <div>
        <p className="text-[11px] font-bold uppercase tracking-[0.14em] text-brand mb-1">
          New Rider
        </p>
        <h2 className="text-2xl font-extrabold text-ink-primary">Create Rider Account</h2>
        <p className="mt-1 text-sm text-ink-secondary">
          Sync your motorcycles, service bills, trips, and fuel logs across Android and Web.
        </p>
      </div>

      <form onSubmit={handleSubmit} className="space-y-4" noValidate>
        <Input
          label="Full Name"
          type="text"
          autoComplete="name"
          placeholder="e.g. Yogesh Chaudhary"
          leftIcon={<User className="w-4 h-4" />}
          value={name}
          onChange={(e) => setName(e.target.value)}
          disabled={isSubmitting}
          required
        />

        <Input
          label="Email Address"
          type="email"
          autoComplete="email"
          placeholder="rider@motobuddy.com"
          leftIcon={<Mail className="w-4 h-4" />}
          value={email}
          onChange={(e) => setEmail(e.target.value)}
          disabled={isSubmitting}
          required
        />

        <Input
          label="Password"
          type={showPassword ? 'text' : 'password'}
          autoComplete="new-password"
          placeholder="At least 6 characters"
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

        <Input
          label="Confirm Password"
          type={showPassword ? 'text' : 'password'}
          autoComplete="new-password"
          placeholder="Re-enter password"
          leftIcon={<Lock className="w-4 h-4" />}
          value={confirmPassword}
          onChange={(e) => setConfirmPassword(e.target.value)}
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
          leftIcon={<UserPlus className="w-4 h-4" />}
        >
          Register Account
        </Button>
      </form>

      <div className="pt-3 border-t border-subtle text-xs text-center">
        <span className="text-ink-secondary">Already registered? </span>
        <Link to={ROUTE_PATHS.login} className="font-semibold text-cyan hover:underline">
          Sign in to your account
        </Link>
      </div>
    </Card>
  );
}
