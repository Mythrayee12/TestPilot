import React, { useEffect, useState } from 'react';
import { useParams } from 'react-router-dom';
import { api } from '../api/client';
import { useAuth } from '../context/AuthContext';
import { useProjects } from '../context/ProjectContext';
import { useToast } from '../context/ToastContext';
import { Breadcrumbs } from './layout/Breadcrumbs';
import { CommandPalette } from './layout/CommandPalette';
import { Sidebar } from './layout/Sidebar';
import { TopBar } from './layout/TopBar';

export const Layout: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const { user } = useAuth();
  const { projectId } = useParams();
  const { setActiveProjectId } = useProjects();
  const toast = useToast();

  const [collapsed, setCollapsed] = useState(false);
  const [mobileOpen, setMobileOpen] = useState(false);
  const [searchOpen, setSearchOpen] = useState(false);
  const [resendState, setResendState] = useState<'idle' | 'sending' | 'sent'>('idle');

  useEffect(() => {
    if (projectId) setActiveProjectId(projectId);
  }, [projectId, setActiveProjectId]);

  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k') {
        e.preventDefault();
        setSearchOpen((open) => !open);
      }
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, []);

  const handleResend = async () => {
    setResendState('sending');
    try {
      await api.auth.resendVerification();
      setResendState('sent');
      toast.success('Verification email sent', 'Check Mailpit at localhost:8025');
    } catch {
      setResendState('idle');
      toast.error('Could not resend verification email');
    }
  };

  return (
    <div className="relative flex min-h-screen text-tp-text">
      {/* Subtle fixed space-themed backdrop sitting behind all cards and layout chrome */}
      <div aria-hidden="true" className="pointer-events-none fixed inset-0 z-0 overflow-hidden bg-tp-bg">
        <img
          src="/app-space-light-bg.jpg"
          alt=""
          className="h-full w-full object-cover object-center opacity-100 dark:hidden"
        />
        <img
          src="/app-space-bg.jpg"
          alt=""
          className="hidden h-full w-full object-cover object-center opacity-90 dark:block"
        />
        <div className="absolute inset-0 bg-white/15 dark:bg-gradient-to-br dark:from-[#050A1B]/30 dark:via-[#050A1B]/15 dark:to-[#050A1B]/35" />
      </div>

      <div className="relative z-10 flex min-h-screen w-full">
      <Sidebar
        collapsed={collapsed}
        onToggleCollapse={() => setCollapsed((c) => !c)}
        mobileOpen={mobileOpen}
        onCloseMobile={() => setMobileOpen(false)}
        currentProjectId={projectId}
      />

      <div className="flex min-w-0 flex-1 flex-col">
        <TopBar
          onOpenMobileMenu={() => setMobileOpen(true)}
          onOpenSearch={() => setSearchOpen(true)}
        />

        <main className="mx-auto w-full max-w-[1440px] flex-1 px-4 py-6 sm:px-6 lg:px-8">
          {user && !user.emailVerified && (
            <div className="mb-5 flex flex-wrap items-center justify-between gap-2 rounded-lg border border-tp-border bg-tp-card px-4 py-2 text-xs text-tp-muted">
              <div className="flex items-center gap-2.5">
                <span className="h-1.5 w-1.5 shrink-0 rounded-full bg-tp-warning" aria-hidden="true" />
                <span>
                  Unverified email <strong className="font-mono text-tp-text">{user.email}</strong>
                  <span className="hidden text-tp-dim sm:inline"> · Local inbox: localhost:8025</span>
                </span>
              </div>
              <button
                type="button"
                onClick={handleResend}
                disabled={resendState !== 'idle'}
                className="font-medium text-tp-blue transition hover:underline disabled:opacity-55"
              >
                {resendState === 'sent' ? 'Sent' : resendState === 'sending' ? 'Sending...' : 'Resend link'}
              </button>
            </div>
          )}

          <Breadcrumbs />
          {children}
        </main>
      </div>
      </div>

      <CommandPalette open={searchOpen} onClose={() => setSearchOpen(false)} />
    </div>
  );
};
