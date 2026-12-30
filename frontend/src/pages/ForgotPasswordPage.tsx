import React, { useState } from 'react';
import { Link } from 'react-router-dom';
import { CheckCircle2, Mail } from 'lucide-react';
import { api } from '../api/client';
import { AuthSplitShell } from '../components/brand/AuthSplitShell';
import { Button } from '../components/ui/Button';

export const ForgotPasswordPage: React.FC = () => {
  const [email, setEmail] = useState('');
  const [submitted, setSubmitted] = useState(false);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    setLoading(true);
    try {
      await api.auth.forgotPassword(email.trim());
      setSubmitted(true);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Request failed');
    } finally {
      setLoading(false);
    }
  };

  if (submitted) {
    return (
      <AuthSplitShell>
        <div className="text-left">
          <CheckCircle2 className="mb-4 h-10 w-10 text-tp-success" />
          <h1 className="font-display text-2xl font-bold text-tp-text">Check your inbox</h1>
          <p className="mt-2 text-sm text-tp-muted">
            If an account exists for <strong className="text-tp-text">{email}</strong>, a reset link has been sent.
          </p>
          <p className="mt-1 font-mono text-[11px] text-tp-dim">
            Local inbox: http://localhost:8025
          </p>
          <Link
            to="/login"
            className="btn-secondary mt-6 h-12 w-full !rounded-xl"
          >
            Back to Sign in
          </Link>
        </div>
      </AuthSplitShell>
    );
  }

  return (
    <AuthSplitShell>
      <div className="mb-8">
        <p className="text-sm text-tp-muted">Account recovery</p>
        <h1 className="mt-1 font-display text-[28px] font-bold tracking-tight text-tp-text">
          Reset your password
        </h1>
        <p className="mt-2 text-sm text-tp-muted">
          Enter your email to receive a reset link.
        </p>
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
          <label htmlFor="forgot-email" className="floating-label">
            E-mail
          </label>
          <input
            id="forgot-email"
            type="email"
            className="floating-input pr-11"
            required
            value={email}
            onChange={(e) => setEmail(e.target.value)}
            placeholder="example@company.com"
          />
          <Mail className="pointer-events-none absolute right-3.5 top-1/2 h-4 w-4 -translate-y-1/2 text-tp-dim transition-colors group-focus-within:text-tp-blue" />
        </div>

        <Button
          type="submit"
          loading={loading}
          className="h-12 w-full !rounded-xl !border-transparent !bg-tp-blue !text-sm !font-semibold !text-white shadow-sm hover:!brightness-110"
        >
          {loading ? 'Sending...' : 'Send reset link'}
        </Button>

        <p className="pt-1 text-center text-sm text-tp-muted">
          <Link to="/login" className="font-semibold text-tp-blue hover:underline">
            Back to Sign in
          </Link>
        </p>
      </form>
    </AuthSplitShell>
  );
};
