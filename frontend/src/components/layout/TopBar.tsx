import React, { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import {
  BarChart3,
  Bell,
  FolderKanban,
  LogOut,
  Menu,
  Search,
  ShieldCheck,
  User as UserIcon,
} from 'lucide-react';
import { api } from '../../api/client';
import type { DefectResponse } from '../../api/types';
import { useAuth } from '../../context/AuthContext';
import { useProjects } from '../../context/ProjectContext';
import { formatRole } from '../../utils/format';
import { TestPilotLogo } from '../brand/TestPilotLogo';
import { DropdownDivider, DropdownItem, DropdownMenu } from '../ui/DropdownMenu';
import { ThemeToggle } from '../ui/ThemeToggle';
import { ProjectSwitcher } from './ProjectSwitcher';

export const TopBar: React.FC<{
  onOpenMobileMenu: () => void;
  onOpenSearch: () => void;
}> = ({ onOpenMobileMenu, onOpenSearch }) => {
  const { user, isAdmin, logout } = useAuth();
  const { activeProjectId } = useProjects();
  const navigate = useNavigate();
  const [criticalDefects, setCriticalDefects] = useState<DefectResponse[]>([]);

  useEffect(() => {
    if (!activeProjectId) {
      setCriticalDefects([]);
      return;
    }
    api.defects
      .list(activeProjectId, { severity: 'CRITICAL', page: 0 })
      .then((res) => setCriticalDefects(res.content.filter((d) => d.status !== 'CLOSED').slice(0, 5)))
      .catch(() => setCriticalDefects([]));
  }, [activeProjectId]);

  const initials = (user?.fullName || 'TP')
    .split(' ')
    .map((p) => p[0])
    .slice(0, 2)
    .join('')
    .toUpperCase();

  return (
    <header className="sticky top-0 z-30 flex h-14 items-center justify-between gap-3 border-b border-tp-border bg-tp-sidebar/90 px-4 backdrop-blur-md lg:px-8">
      <div className="flex min-w-0 items-center gap-2.5">
        <button
          type="button"
          onClick={onOpenMobileMenu}
          className="inline-flex h-9 w-9 items-center justify-center rounded-xl text-tp-muted hover:bg-tp-elevated hover:text-tp-text lg:hidden"
          aria-label="Open navigation"
        >
          <Menu className="h-5 w-5" />
        </button>

        <Link to="/" className="lg:hidden">
          <TestPilotLogo size="sm" compact />
        </Link>

        <ProjectSwitcher />
      </div>

      <div className="flex items-center gap-2">
        <button
          type="button"
          onClick={onOpenSearch}
          className="inline-flex h-9 items-center gap-2.5 rounded-xl border border-tp-border bg-tp-bg/60 px-3 text-xs text-tp-dim transition hover:border-tp-border-strong hover:text-tp-text"
          aria-label="Open global search"
        >
          <Search className="h-3.5 w-3.5" />
          <span className="hidden md:inline">Search...</span>
          <kbd className="hidden rounded-md border border-tp-border bg-tp-card px-1.5 py-0.5 font-mono text-[10px] leading-none text-tp-muted md:inline">
            Ctrl K
          </kbd>
        </button>

        <ThemeToggle className="rounded-xl" />

        <DropdownMenu
          widthClass="w-80"
          trigger={
            <button
              type="button"
              className="relative inline-flex h-9 w-9 items-center justify-center rounded-xl border border-tp-border bg-tp-card text-tp-muted transition hover:border-tp-border-strong hover:bg-tp-elevated hover:text-tp-text"
              aria-label="Notifications"
            >
              <Bell className="h-4 w-4" />
              {criticalDefects.length > 0 && (
                <span className="absolute right-2 top-2 h-1.5 w-1.5 rounded-full bg-tp-danger" />
              )}
            </button>
          }
        >
          <div className="px-3 pb-1.5 pt-2">
            <p className="font-display text-xs font-semibold text-tp-text">Critical Alerts</p>
            <p className="text-[11px] text-tp-dim">Open critical defects in active project</p>
          </div>
          <DropdownDivider />
          <div className="max-h-72 space-y-0.5 overflow-y-auto">
            {criticalDefects.length === 0 ? (
              <p className="px-3 py-5 text-center text-xs text-tp-dim">All clear — no open critical defects.</p>
            ) : (
              criticalDefects.map((d) => (
                <DropdownItem
                  key={d.id}
                  to={`/projects/${d.projectId}/defects`}
                  label={d.title}
                  sublabel={`${d.defectKey} · ${d.status}`}
                />
              ))
            )}
          </div>
        </DropdownMenu>

        <DropdownMenu
          widthClass="w-64"
          trigger={
            <button
              type="button"
              className="inline-flex h-9 items-center gap-2 rounded-xl border border-tp-border bg-tp-card pl-1.5 pr-2.5 transition hover:border-tp-border-strong hover:bg-tp-elevated"
              aria-label="User menu"
            >
              <span className="flex h-6 w-6 items-center justify-center rounded-lg bg-tp-blue/15 font-mono text-[10px] font-semibold text-tp-blue">
                {initials}
              </span>
              <span className="hidden max-w-[110px] truncate text-xs font-medium text-tp-text md:block">
                {user?.fullName}
              </span>
            </button>
          }
        >
          <div className="px-3 pb-2 pt-2.5">
            <p className="truncate font-display text-sm font-semibold text-tp-text">{user?.fullName}</p>
            <p className="truncate text-xs text-tp-dim">{user?.email}</p>
            <p className="mt-1 font-mono text-[10px] uppercase tracking-wider text-tp-blue">
              {user?.roles.map(formatRole).join(', ')}
            </p>
          </div>
          <DropdownDivider />
          <div className="space-y-0.5">
            <DropdownItem
              to="/"
              active
              icon={<UserIcon className="h-[17px] w-[17px]" />}
              label="Overview"
            />
            <DropdownItem
              to="/projects"
              icon={<FolderKanban className="h-[17px] w-[17px]" />}
              label="Projects"
            />
            {activeProjectId && (
              <DropdownItem
                to={`/projects/${activeProjectId}/analytics`}
                icon={<BarChart3 className="h-[17px] w-[17px]" />}
                label="Analytics & Insights"
              />
            )}
            {isAdmin && (
              <DropdownItem
                to="/users"
                icon={<ShieldCheck className="h-[17px] w-[17px]" />}
                label="Administration"
              />
            )}
          </div>
          <DropdownDivider />
          <DropdownItem
            danger
            icon={<LogOut className="h-[17px] w-[17px]" />}
            label="Sign Out"
            onClick={async () => {
              await logout();
              navigate('/login');
            }}
          />
        </DropdownMenu>
      </div>
    </header>
  );
};
