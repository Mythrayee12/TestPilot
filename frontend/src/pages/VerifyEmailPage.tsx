import React, { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { CheckCircle2, XCircle } from 'lucide-react';
import { api } from '../api/client';
import { AuthSplitShell } from '../components/brand/AuthSplitShell';
import { useAuth } from '../context/AuthContext';

export const VerifyEmailPage: React.FC = () => {
  const [params] = useSearchParams();
  const token = params.get('token') || '';
  const { refreshUser } = useAuth();
  const [status, setStatus] = useState<'loading' | 'success' | 'error'>('loading');
  const [message, setMessage] = useState('Verifying your email address...');

  useEffect(() => {
    if (!token) {
      setStatus('error');
      setMessage('Missing verification token.');
      return;
    }
    api.auth
      .verifyEmail(token)
      .then(async () => {
        setStatus('success');
        setMessage('Your email address has been verified.');
        await refreshUser();
      })
      .catch((err) => {
        setStatus('error');
        setMessage(err instanceof Error ? err.message : 'Verification failed or link expired.');
      });
  }, [token]);

  return (
    <AuthSplitShell
      footer={
        <Link to="/login" className="font-semibold text-tp-blue hover:underline">
          Back to Sign in
        </Link>
      }
    >
      <div className="text-left">
        {status === 'loading' && (
          <>
            <p className="font-mono text-[11px] uppercase tracking-[0.14em] text-tp-blue">Verification</p>
            <h1 className="mt-1 font-display text-2xl font-bold text-tp-text">Checking link</h1>
            <p className="mt-2 text-sm text-tp-muted">{message}</p>
          </>
        )}
        {status === 'success' && (
          <>
            <CheckCircle2 className="mb-4 h-10 w-10 text-tp-success" />
            <h1 className="font-display text-2xl font-bold text-tp-text">Email verified</h1>
            <p className="mt-2 text-sm text-tp-muted">{message}</p>
            <Link
              to="/"
              className="mt-6 inline-flex h-12 w-full items-center justify-center rounded-xl bg-tp-blue px-4 text-sm font-semibold text-white transition hover:brightness-110"
            >
              Go to Dashboard
            </Link>
          </>
        )}
        {status === 'error' && (
          <>
            <XCircle className="mb-4 h-10 w-10 text-tp-danger" />
            <h1 className="font-display text-2xl font-bold text-tp-text">Verification failed</h1>
            <p className="mt-2 text-sm text-tp-muted">{message}</p>
            <Link
              to="/login"
              className="btn-secondary mt-6 h-12 w-full !rounded-xl"
            >
              Back to Sign in
            </Link>
          </>
        )}
      </div>
    </AuthSplitShell>
  );
};
