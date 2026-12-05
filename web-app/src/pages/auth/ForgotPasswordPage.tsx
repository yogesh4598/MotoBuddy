import { type FormEvent, useState } from 'react';
import { ArrowLeft, Info, KeyRound, Mail } from 'lucide-react';
import { Link } from 'react-router-dom';
import { Button, Card, Input } from '../../components';
import { ROUTE_PATHS } from '../../routes/paths';

export function ForgotPasswordPage() {
  const [email, setEmail] = useState('');
  const [errorMsg, setErrorMsg] = useState('');
  const [validatedEmail, setValidatedEmail] = useState<string | null>(null);

  function handleSubmit(e: FormEvent) {
    e.preventDefault();
    const clean = email.trim();
    if (!clean || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(clean)) {
      setErrorMsg('Please enter a valid registered email address.');
      setValidatedEmail(null);
      return;
    }
    setErrorMsg('');
    setValidatedEmail(clean);
  }

  return (
    <Card className="p-6 sm:p-8 space-y-5 animate-fade-slide">
      <div>
        <p className="text-[11px] font-bold uppercase tracking-[0.14em] text-brand mb-1">
          Account Recovery
        </p>
        <h2 className="text-2xl font-extrabold text-ink-primary">Reset Rider Password</h2>
        <p className="mt-1 text-sm text-ink-secondary">
          Validate your email and check recovery support for your MotoBuddy account.
        </p>
      </div>

      <form onSubmit={handleSubmit} className="space-y-4" noValidate>
        <Input
          label="Registered Email Address"
          type="email"
          placeholder="rider@motobuddy.com"
          leftIcon={<Mail className="w-4 h-4" />}
          value={email}
          onChange={(e) => setEmail(e.target.value)}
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

        {validatedEmail && (
          <div className="rounded-xl border border-cyan/45 bg-graphite px-3.5 py-3 text-xs text-ink-secondary space-y-1">
            <p className="font-bold text-cyan flex items-center gap-1.5">
              <Info className="w-4 h-4 shrink-0" />
              Backend Password Reset Endpoint Not Configured
            </p>
            <p>
              No email/OTP reset endpoint exists in the current PHP backend (`backend/api/v1/auth/`)
              for <span className="text-ink-primary font-semibold">{validatedEmail}</span>. Use
              phpMyAdmin or create a new rider account to regain access.
            </p>
          </div>
        )}

        <Button type="submit" fullWidth size="lg" leftIcon={<KeyRound className="w-4 h-4" />}>
          Check Recovery Status
        </Button>
      </form>

      <div className="pt-3 border-t border-subtle text-xs">
        <Link
          to={ROUTE_PATHS.login}
          className="inline-flex items-center gap-1.5 font-semibold text-cyan hover:underline"
        >
          <ArrowLeft className="w-3.5 h-3.5" />
          Back to Sign In
        </Link>
      </div>
    </Card>
  );
}
