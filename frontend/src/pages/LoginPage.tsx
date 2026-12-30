import React, { useEffect, useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { Eye, EyeOff, Mail } from 'lucide-react';
import { ApiRequestError, api } from '../api/client';
import { AuthSplitShell } from '../components/brand/AuthSplitShell';
import { Button } from '../components/ui/Button';
import { useAuth } from '../context/AuthContext';

interface LoginLocationState {
  email?: string;
  notice?: string;
}

export const LoginPage: React.FC = () => {
  const { login, verifyLoginOtp } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const navState = (location.state as LoginLocationState | null) || null;

  const [identifier, setIdentifier] = useState(navState?.email || '');
  const [password, setPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);

  const [step, setStep] = useState<'credentials' | 'otp'>('credentials');
  const [otpCode, setOtpCode] = useState('');
  const [otpHint, setOtpHint] = useState('');
  const [resendCooldown, setResendCooldown] = useState(0);
  const [resending, setResending] = useState(false);

  const [notice, setNotice] = useState(navState?.notice || '');
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    if (resendCooldown <= 0) return;
    const timer = window.setTimeout(() => setResendCooldown((c) => c - 1), 1000);
    return () => window.clearTimeout(timer);
  }, [resendCooldown]);

  const handleCredentialsSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    setNotice('');
    setSubmitting(true);
    try {
      await login(identifier, password);
      navigate('/');
    } catch (err) {
      if (err instanceof ApiRequestError && err.code === 'EMAIL_NOT_VERIFIED') {
        setStep('otp');
        setOtpHint(err.message);
        setOtpCode('');
        setResendCooldown(30);
      } else {
        setError(err instanceof Error ? err.message : 'Login failed');
      }
    } finally {
      setSubmitting(false);
    }
  };

  const handleOtpSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    setSubmitting(true);
    try {
      await verifyLoginOtp(identifier, password, otpCode.trim());
      navigate('/');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Verification failed');
    } finally {
      setSubmitting(false);
    }
  };

  const handleResendOtp = async () => {
    if (resendCooldown > 0 || resending) return;
    setError('');
    setResending(true);
    try {
      await api.auth.resendLoginOtp(identifier, password);
      setNotice('A new 6-digit code has been sent.');
      setResendCooldown(30);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Could not resend code');
    } finally {
      setResending(false);
    }
  };

  if (step === 'otp') {
    return (
      <AuthSplitShell>
        <div className="mb-7">
          <p className="font-mono text-[11px] uppercase tracking-[0.14em] text-tp-blue">
            Email verification
          </p>
          <h1 className="mt-1 font-display text-[28px] font-bold tracking-tight text-tp-text">
            Enter 6-digit code
          </h1>
          <p className="mt-2 text-sm text-tp-muted">
            {otpHint || 'Check your inbox for the verification code.'}
          </p>
          <p className="mt-1 font-mono text-[11px] text-tp-dim">
            Local inbox: http://localhost:8025
          </p>
        </div>

        {notice && (
          <div className="mb-4 rounded-xl border border-tp-success/35 bg-tp-success/10 px-4 py-2.5 text-xs text-tp-success">
            {notice}
          </div>
        )}

        {error && (
          <div
            className="mb-4 rounded-xl border border-tp-danger/35 bg-tp-danger/10 px-4 py-2.5 text-sm text-tp-danger"
            role="alert"
          >
            {error}
          </div>
        )}

        <form onSubmit={handleOtpSubmit} className="space-y-5">
          <div className="group relative">
            <label htmlFor="login-otp" className="floating-label">
              Verification code
            </label>
            <input
              id="login-otp"
              type="text"
              inputMode="numeric"
              autoComplete="one-time-code"
              pattern="\d{6}"
              maxLength={6}
              required
              autoFocus
              value={otpCode}
              onChange={(e) => setOtpCode(e.target.value.replace(/\D/g, '').slice(0, 6))}
              placeholder="000000"
              className="floating-input text-center font-mono text-xl font-semibold tracking-[0.45em]"
            />
          </div>

          <Button
            type="submit"
            loading={submitting}
            disabled={otpCode.length !== 6}
            className="h-12 w-full !rounded-xl !border-transparent !bg-tp-blue !text-sm !font-semibold !text-white shadow-sm hover:!brightness-110"
          >
            {submitting ? 'Verifying...' : 'Verify & Sign in'}
          </Button>

          <div className="flex items-center justify-between pt-1 text-xs text-tp-muted">
            <button
              type="button"
              onClick={() => {
                setStep('credentials');
                setOtpCode('');
                setError('');
                setNotice('');
              }}
              className="font-medium hover:text-tp-text"
            >
              Back to sign in
            </button>
            <button
              type="button"
              onClick={handleResendOtp}
              disabled={resendCooldown > 0 || resending}
              className="font-semibold text-tp-blue hover:underline disabled:text-tp-dim disabled:no-underline"
            >
              {resending
                ? 'Sending...'
                : resendCooldown > 0
                  ? `Resend in ${resendCooldown}s`
                  : 'Resend code'}
            </button>
          </div>
        </form>
      </AuthSplitShell>
    );
  }

  return (
    <AuthSplitShell>
      <div className="mb-8">
        <p className="text-sm text-tp-muted">Welcome back</p>
        <h1 className="mt-1 font-display text-[28px] font-bold tracking-tight text-tp-text">
          Sign in to TestPilot
        </h1>
      </div>

      {notice && (
        <div className="mb-5 rounded-xl border border-tp-blue/35 bg-tp-blue/10 px-4 py-2.5 text-sm text-tp-text">
          {notice}
        </div>
      )}

      {error && (
        <div
          className="mb-5 rounded-xl border border-tp-danger/35 bg-tp-danger/10 px-4 py-2.5 text-sm text-tp-danger"
          role="alert"
        >
          {error}
        </div>
      )}

      <form onSubmit={handleCredentialsSubmit} className="space-y-5">
        <div className="group relative">
          <label htmlFor="login-identifier" className="floating-label">
            E-mail or username
          </label>
          <input
            id="login-identifier"
            type="text"
            className="floating-input pr-11"
            required
            autoComplete="username"
            value={identifier}
            onChange={(e) => setIdentifier(e.target.value)}
            placeholder="example@company.com"
          />
          <Mail className="pointer-events-none absolute right-3.5 top-1/2 h-4 w-4 -translate-y-1/2 text-tp-dim transition-colors group-focus-within:text-tp-blue" />
        </div>

        <div className="group relative">
          <label htmlFor="login-password" className="floating-label">
            Password
          </label>
          <input
            id="login-password"
            type={showPassword ? 'text' : 'password'}
            className="floating-input pr-11"
            required
            autoComplete="current-password"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            placeholder="••••••••"
          />
          <button
            type="button"
            onClick={() => setShowPassword((v) => !v)}
            aria-label={showPassword ? 'Hide password' : 'Show password'}
            className="absolute right-3 top-1/2 -translate-y-1/2 rounded-md p-1 text-tp-dim transition hover:text-tp-text"
          >
            {showPassword ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
          </button>
        </div>

        <div className="-mt-2 flex justify-end">
          <Link to="/forgot-password" className="text-xs font-medium text-tp-muted hover:text-tp-blue">
            Forgot password?
          </Link>
        </div>

        <Button
          type="submit"
          loading={submitting}
          className="!mt-6 h-12 w-full !rounded-xl !border-transparent !bg-tp-blue !text-sm !font-semibold !text-white shadow-sm hover:!brightness-110"
        >
          {submitting ? 'Signing in...' : 'Sign in'}
        </Button>

        <p className="pt-1 text-center text-sm text-tp-muted">
          New to TestPilot?{' '}
          <Link to="/register" className="font-semibold text-tp-blue hover:underline">
            Create an account
          </Link>
        </p>
      </form>
    </AuthSplitShell>
  );
};
