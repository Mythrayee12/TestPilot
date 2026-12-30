import React, { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { AtSign, Eye, EyeOff, Mail, User } from 'lucide-react';
import type { RoleName } from '../api/types';
import { AuthSplitShell } from '../components/brand/AuthSplitShell';
import { Button } from '../components/ui/Button';
import { Select } from '../components/ui/Select';
import { useAuth } from '../context/AuthContext';

export const RegisterPage: React.FC = () => {
  const { register } = useAuth();
  const navigate = useNavigate();
  const [form, setForm] = useState({
    fullName: '',
    username: '',
    email: '',
    password: '',
    role: 'QA_ENGINEER' as RoleName,
  });
  const [showPassword, setShowPassword] = useState(false);
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    setSubmitting(true);
    try {
      const result = await register(form);
      if (result.verificationRequired) {
        navigate('/login', {
          state: {
            email: form.email,
            notice: 'Account created. Sign in to enter your 6-digit verification code.',
          },
        });
      } else {
        navigate('/');
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Registration failed');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <AuthSplitShell>
      <div className="mb-7">
        <p className="text-sm text-tp-muted">Start your journey</p>
        <h1 className="mt-1 font-display text-[28px] font-bold tracking-tight text-tp-text">
          Create your account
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

      <form onSubmit={handleSubmit} className="space-y-4">
        <div className="group relative">
          <label htmlFor="reg-fullname" className="floating-label">
            Full name
          </label>
          <input
            id="reg-fullname"
            type="text"
            className="floating-input pr-11"
            required
            minLength={2}
            value={form.fullName}
            onChange={(e) => setForm({ ...form, fullName: e.target.value })}
            placeholder="Alex Rivera"
          />
          <User className="pointer-events-none absolute right-3.5 top-1/2 h-4 w-4 -translate-y-1/2 text-tp-dim transition-colors group-focus-within:text-tp-blue" />
        </div>

        <div className="group relative">
          <label htmlFor="reg-username" className="floating-label">
            Username
          </label>
          <input
            id="reg-username"
            type="text"
            className="floating-input pr-11 font-mono"
            required
            minLength={3}
            value={form.username}
            onChange={(e) => setForm({ ...form, username: e.target.value })}
            placeholder="arivera"
          />
          <AtSign className="pointer-events-none absolute right-3.5 top-1/2 h-4 w-4 -translate-y-1/2 text-tp-dim transition-colors group-focus-within:text-tp-blue" />
        </div>

        <div className="group relative">
          <label htmlFor="reg-email" className="floating-label">
            E-mail
          </label>
          <input
            id="reg-email"
            type="email"
            className="floating-input pr-11"
            required
            value={form.email}
            onChange={(e) => setForm({ ...form, email: e.target.value })}
            placeholder="example@company.com"
          />
          <Mail className="pointer-events-none absolute right-3.5 top-1/2 h-4 w-4 -translate-y-1/2 text-tp-dim transition-colors group-focus-within:text-tp-blue" />
        </div>

        <div className="group relative">
          <label htmlFor="reg-password" className="floating-label">
            Password
          </label>
          <input
            id="reg-password"
            type={showPassword ? 'text' : 'password'}
            className="floating-input pr-11"
            required
            minLength={8}
            value={form.password}
            onChange={(e) => setForm({ ...form, password: e.target.value })}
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
          <label htmlFor="reg-role" className="floating-label z-10">
            Role
          </label>
          <Select
            id="reg-role"
            size="lg"
            value={form.role}
            onChange={(role) => setForm({ ...form, role: role as RoleName })}
            buttonClassName="floating-input"
            options={[
              { value: 'QA_ENGINEER', label: 'QA Engineer', sublabel: 'Author cases, run cycles & log defects' },
              { value: 'DEVELOPER', label: 'Developer', sublabel: 'Track & resolve assigned defects' },
            ]}
          />
        </div>

        <Button
          type="submit"
          loading={submitting}
          className="!mt-6 h-12 w-full !rounded-xl !border-transparent !bg-tp-blue !text-sm !font-semibold !text-white shadow-sm hover:!brightness-110"
        >
          {submitting ? 'Creating account...' : 'Create account'}
        </Button>

        <p className="pt-1 text-center text-sm text-tp-muted">
          Already have an account?{' '}
          <Link to="/login" className="font-semibold text-tp-blue hover:underline">
            Sign in
          </Link>
        </p>
      </form>
    </AuthSplitShell>
  );
};
