import React, { useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { CheckCircle2, Eye, EyeOff, XCircle } from 'lucide-react';
import { api } from '../api/client';
import { AuthSplitShell } from '../components/brand/AuthSplitShell';
import { Button } from '../components/ui/Button';

export const ResetPasswordPage: React.FC = () => {
  const [params] = useSearchParams();
  const token = params.get('token') || '';
  const [password, setPassword] = useState('');
  const [confirm, setConfirm] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [done, setDone] = useState(false);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);

  if (!token) {
    return (
      <AuthSplitShell>
        <div className="text-left">
          <XCircle className="mb-4 h-10 w-10 text-tp-danger" />
          <h1 className="font-display text-2xl font-bold text-tp-text">Missing reset link</h1>
          <p className="mt-2 text-sm text-tp-muted">
            Request a new password reset link to continue.
          </p>
          <Link to="/forgot-password" className="btn-secondary mt-6 h-12 w-full !rounded-xl">
            Request reset link
          </Link>
        </div>
      </AuthSplitShell>
    );
  }

  if (done) {
    return (
      <AuthSplitShell>
        <div className="text-left">
          <CheckCircle2 className="mb-4 h-10 w-10 text-tp-success" />
          <h1 className="font-display text-2xl font-bold text-tp-text">Password updated</h1>
          <p className="mt-2 text-sm text-tp-muted">
            All previous sessions were signed out. Sign in with your new password.
          </p>
          <Link
            to="/login"
            className="mt-6 inline-flex h-12 w-full items-center justify-center rounded-xl bg-tp-blue px-4 text-sm font-semibold text-white transition hover:brightness-110"
          >
            Sign in
          </Link>
        </div>
      </AuthSplitShell>
    );
  }

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    if (password !== confirm) {
      setError('Passwords do not match');
      return;
    }
    setLoading(true);
    try {
      await api.auth.resetPassword(token, password);
      setDone(true);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Reset failed or link expired');
    } finally {
      setLoading(false);
    }
  };

  return (
    <AuthSplitShell>
      <div className="mb-8">
        <p className="text-sm text-tp-muted">Account recovery</p>
        <h1 className="mt-1 font-display text-[28px] font-bold tracking-tight text-tp-text">
          Set new password
        </h1>
      </div>

      {error && (
        <div
          className="mb-5 rounded-xl border border-tp-danger/35 bg-tp-danger/10 px-4 py-2.5 text-sm text-tp-danger"
          role="alert"
        >
          {error}
        </div>
      )}

      <form onSubmit={handleSubmit} className="space-y-5">
        <div className="group relative">
          <label htmlFor="reset-password" className="floating-label">
            New password
          </label>
          <input
            id="reset-password"
            type={showPassword ? 'text' : 'password'}
            className="floating-input pr-11"
            required
            minLength={8}
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            placeholder="Minimum 8 characters"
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

        <div className="group relative">
          <label htmlFor="reset-confirm" className="floating-label">
            Confirm password
          </label>
          <input
            id="reset-confirm"
            type={showPassword ? 'text' : 'password'}
            className="floating-input"
            required
            minLength={8}
            value={confirm}
            onChange={(e) => setConfirm(e.target.value)}
            placeholder="Repeat new password"
          />
        </div>

        <Button
          type="submit"
          loading={loading}
          className="h-12 w-full !rounded-xl !border-transparent !bg-tp-blue !text-sm !font-semibold !text-white shadow-sm hover:!brightness-110"
        >
          {loading ? 'Updating...' : 'Update password'}
        </Button>
      </form>
    </AuthSplitShell>
  );
};
