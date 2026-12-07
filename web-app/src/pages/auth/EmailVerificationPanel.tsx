import { type FormEvent, useState } from 'react';
import { ArrowLeft, KeyRound, MailCheck, RefreshCw } from 'lucide-react';
import { Button, Input } from '../../components';
import { useAuth } from '../../store/authStore';
import { useToast } from '../../store/toastStore';

interface EmailVerificationPanelProps {
  email: string;
  initialMessage?: string;
  onVerified: () => void;
  onCancel: () => void;
}

export function EmailVerificationPanel({
  email,
  initialMessage,
  onVerified,
  onCancel,
}: EmailVerificationPanelProps) {
  const { verifyOtp, resendOtp } = useAuth();
  const { showToast } = useToast();

  const [code, setCode] = useState('');
  const [infoMsg, setInfoMsg] = useState(
    initialMessage || `Enter the 6-digit verification code sent to ${email}.`
  );
  const [errorMsg, setErrorMsg] = useState('');
  const [isVerifying, setIsVerifying] = useState(false);
  const [isResending, setIsResending] = useState(false);

  async function handleVerify(e: FormEvent) {
    e.preventDefault();
    const digits = code.replace(/\D/g, '');
    if (digits.length !== 6) {
      setErrorMsg('Please enter the 6-digit verification code from your email.');
      return;
    }

    setErrorMsg('');
    setIsVerifying(true);
    try {
      await verifyOtp({ email, code: digits });
      showToast({
        type: 'success',
        title: 'Email Verified',
        message: `Welcome to MotoBuddy 2, ${email}!`,
      });
      onVerified();
    } catch (err) {
      setErrorMsg(
        err instanceof Error ? err.message : 'Invalid or expired verification code.'
      );
    } finally {
      setIsVerifying(false);
    }
  }

  async function handleResend() {
    setErrorMsg('');
    setIsResending(true);
    try {
      const res = await resendOtp({ email });
      const msg = res.message || `A new verification code was sent to ${email}.`;
      setInfoMsg(msg);
      showToast({
        type: 'info',
        title: 'Verification Code Sent',
        message: msg,
      });
    } catch (err) {
      setErrorMsg(
        err instanceof Error ? err.message : 'Unable to resend verification code.'
      );
    } finally {
      setIsResending(false);
    }
  }

  return (
    <div className="space-y-4 animate-fade-slide">
      <div className="flex items-start gap-3 rounded-xl border border-cyan/40 bg-graphite p-3.5">
        <div className="h-10 w-10 rounded-xl bg-cyan/15 text-cyan flex items-center justify-center shrink-0">
          <MailCheck className="w-5 h-5" />
        </div>
        <div className="min-w-0 space-y-1">
          <p className="text-[11px] font-bold uppercase tracking-[0.14em] text-cyan">
            Email Verification Required
          </p>
          <p className="text-sm font-bold text-ink-primary truncate">{email}</p>
          <p className="text-xs text-ink-secondary leading-relaxed">{infoMsg}</p>
        </div>
      </div>

      <form onSubmit={handleVerify} className="space-y-4" noValidate>
        <Input
          label="6-Digit Verification Code"
          type="text"
          inputMode="numeric"
          autoComplete="one-time-code"
          placeholder="e.g. 482910"
          leftIcon={<KeyRound className="w-4 h-4" />}
          value={code}
          onChange={(e) => setCode(e.target.value.replace(/\D/g, '').slice(0, 6))}
          disabled={isVerifying}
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
          isLoading={isVerifying}
          leftIcon={<MailCheck className="w-4 h-4" />}
        >
          Verify Email &amp; Sign In
        </Button>

        <div className="grid grid-cols-1 sm:grid-cols-2 gap-2.5">
          <Button
            type="button"
            variant="cyan"
            size="sm"
            isLoading={isResending}
            leftIcon={<RefreshCw className="w-3.5 h-3.5" />}
            onClick={() => void handleResend()}
          >
            Resend Code
          </Button>
          <Button
            type="button"
            variant="ghost"
            size="sm"
            leftIcon={<ArrowLeft className="w-3.5 h-3.5" />}
            onClick={onCancel}
          >
            Use Different Email
          </Button>
        </div>
      </form>
    </div>
  );
}
