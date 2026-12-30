import React, { useState } from 'react';
import { Link, NavLink, useLocation } from 'react-router-dom';
import {
  Building2,
  ChevronDown,
  ChevronLeft,
  ChevronRight,
  FolderKanban,
  Layers,
  LayoutDashboard,
  Settings,
  X,
} from 'lucide-react';
import { useAuth } from '../../context/AuthContext';
import { useProjects } from '../../context/ProjectContext';
import { formatRole } from '../../utils/format';
import { TestPilotLogo } from '../brand/TestPilotLogo';

interface SidebarProps {
  collapsed: boolean;
  onToggleCollapse: () => void;
  mobileOpen: boolean;
  onCloseMobile: () => void;
  currentProjectId?: string;
}

const TooltipLabel: React.FC<{ label: string; show: boolean }> = ({ label, show }) =>
  show ? (
    <span
      role="tooltip"
      className="pointer-events-none invisible absolute left-full top-1/2 z-50 ml-3 -translate-y-1/2 whitespace-nowrap rounded-lg bg-slate-900 px-3 py-1.5 text-xs font-medium text-white opacity-0 shadow-elevated transition duration-150 group-hover:visible group-hover:opacity-100 dark:bg-tp-elevated dark:text-tp-text dark:ring-1 dark:ring-tp-border-strong"
    >
      {label}
    </span>
  ) : null;

export const Sidebar: React.FC<SidebarProps> = ({
  collapsed,
  onToggleCollapse,
  mobileOpen,
  onCloseMobile,
  currentProjectId,
}) => {
  const { user, isAdmin } = useAuth();
  const { activeProjectId } = useProjects();
  const location = useLocation();
  const effectiveProjectId = currentProjectId || activeProjectId;

  const isMissionRoute =
    !!effectiveProjectId &&
    (location.pathname.includes('/test-cases') ||
      location.pathname.includes('/test-suites') ||
      location.pathname.includes('/executions') ||
      location.pathname.includes('/defects') ||
      location.pathname.includes('/analytics'));

  const [missionOpen, setMissionOpen] = useState(true);

  const initials = (user?.fullName || 'TP')
    .split(' ')
    .map((p) => p[0])
    .slice(0, 2)
    .join('')
    .toUpperCase();

  const roleLabel = user?.roles?.[0] ? formatRole(user.roles[0]) : 'Member';

  const topLinkClass = (isActive: boolean, isMobile: boolean) =>
    `group relative flex items-center gap-3 rounded-xl px-3 py-2.5 text-[13px] font-medium transition duration-150 ${
      collapsed && !isMobile ? 'justify-center px-2' : ''
    } ${
      isActive
        ? 'bg-tp-elevated text-tp-text shadow-sm'
        : 'text-tp-muted hover:bg-tp-elevated/70 hover:text-tp-text'
    }`;

  const subLinkClass = ({ isActive }: { isActive: boolean }) =>
    `relative flex items-center rounded-xl px-3 py-2 text-[13px] font-medium transition duration-150 ${
      isActive
        ? 'bg-tp-elevated text-tp-text shadow-sm'
        : 'text-tp-dim hover:bg-tp-elevated/60 hover:text-tp-text'
    }`;

  const renderLinks = (isMobile = false) => {
    const isCollapsed = collapsed && !isMobile;

    return (
      <div className="relative flex h-full flex-col">
        {/* Top brand bar matching TopBar h-14 seam */}
        <div
          className={`flex h-14 shrink-0 items-center border-b border-tp-border/80 ${
            isCollapsed ? 'justify-center px-2' : 'justify-between px-4'
          }`}
        >
          <Link to="/" onClick={onCloseMobile} className="focus:outline-none">
            <TestPilotLogo compact={isCollapsed} size="md" />
          </Link>
          {isMobile && (
            <button
              type="button"
              onClick={onCloseMobile}
              className="rounded-lg p-1.5 text-tp-muted hover:bg-tp-elevated hover:text-tp-text"
              aria-label="Close navigation"
            >
              <X className="h-4 w-4" />
            </button>
          )}
        </div>

        {/* Edge-mounted circular collapse pill matching reference */}
        {!isMobile && (
          <button
            type="button"
            onClick={onToggleCollapse}
            aria-label={collapsed ? 'Expand sidebar' : 'Collapse sidebar'}
            className="absolute -right-3 top-[68px] z-40 flex h-6 w-6 items-center justify-center rounded-full border border-tp-border bg-tp-card text-tp-muted shadow-sm transition duration-150 hover:border-tp-border-strong hover:text-tp-text"
          >
            {collapsed ? <ChevronRight className="h-3.5 w-3.5" /> : <ChevronLeft className="h-3.5 w-3.5" />}
          </button>
        )}

        {/* Profile header inside sidebar matching reference */}
        <div className={`border-b border-tp-border/70 px-4 py-4 ${isCollapsed ? 'flex justify-center px-2' : ''}`}>
          <div className={`group relative flex items-center gap-3 ${isCollapsed ? 'justify-center' : ''}`}>
            <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full border border-tp-blue/35 bg-tp-blue/15 font-mono text-xs font-semibold text-tp-blue">
              {initials}
            </span>
            {!isCollapsed && (
              <div className="min-w-0">
                <p className="truncate font-mono text-[10px] uppercase tracking-[0.12em] text-tp-dim">
                  {roleLabel}
                </p>
                <p className="truncate font-display text-sm font-semibold text-tp-text">
                  {user?.fullName || 'Workspace User'}
                </p>
              </div>
            )}
            <TooltipLabel label={`${user?.fullName || 'User'} · ${roleLabel}`} show={isCollapsed} />
          </div>
        </div>

        <nav
          className={`flex-1 space-y-1 px-3 py-4 ${isCollapsed ? 'overflow-visible' : 'overflow-y-auto'}`}
          aria-label="Primary navigation"
        >
          {!isCollapsed && (
            <p className="px-3 pb-1.5 font-mono text-[10px] font-medium uppercase tracking-[0.14em] text-tp-dim">
              Main
            </p>
          )}

          <NavLink
            to="/"
            end
            onClick={onCloseMobile}
            className={({ isActive }) => topLinkClass(isActive, isMobile)}
          >
            <LayoutDashboard className="h-[17px] w-[17px] shrink-0" />
            {!isCollapsed && <span>Overview</span>}
            <TooltipLabel label="Overview" show={isCollapsed} />
          </NavLink>

          <NavLink
            to="/projects"
            end
            onClick={onCloseMobile}
            className={({ isActive }) => topLinkClass(isActive, isMobile)}
          >
            <FolderKanban className="h-[17px] w-[17px] shrink-0" />
            {!isCollapsed && <span>Projects</span>}
            <TooltipLabel label="Projects" show={isCollapsed} />
          </NavLink>

          {/* Collapsible Quality Mission accordion group with vertical tree line */}
          {effectiveProjectId && (
            <div className="pt-1">
              {isCollapsed ? (
                <Link
                  to={`/projects/${effectiveProjectId}/test-cases`}
                  onClick={onCloseMobile}
                  className={topLinkClass(isMissionRoute, isMobile)}
                >
                  <Layers className="h-[17px] w-[17px] shrink-0" />
                  <TooltipLabel label="Quality Mission" show={isCollapsed} />
                </Link>
              ) : (
                <>
                  <button
                    type="button"
                    aria-expanded={missionOpen}
                    onClick={() => setMissionOpen((o) => !o)}
                    className={`flex w-full items-center justify-between gap-2 rounded-xl px-3 py-2.5 text-[13px] font-medium transition duration-150 ${
                      isMissionRoute || missionOpen
                        ? 'bg-tp-elevated/75 text-tp-text'
                        : 'text-tp-muted hover:bg-tp-elevated/60 hover:text-tp-text'
                    }`}
                  >
                    <span className="flex items-center gap-3">
                      <Layers className="h-[17px] w-[17px] shrink-0" />
                      <span>Quality Mission</span>
                    </span>
                    <ChevronDown
                      className={`h-3.5 w-3.5 text-tp-dim transition-transform duration-150 ${
                        missionOpen ? 'rotate-180' : ''
                      }`}
                    />
                  </button>

                  {missionOpen && (
                    <div className="relative ml-5 mt-1.5 space-y-0.5 border-l border-tp-border pl-3.5">
                      <NavLink
                        to={`/projects/${effectiveProjectId}/test-cases`}
                        onClick={onCloseMobile}
                        className={subLinkClass}
                      >
                        Test Cases
                      </NavLink>
                      <NavLink
                        to={`/projects/${effectiveProjectId}/test-suites`}
                        onClick={onCloseMobile}
                        className={subLinkClass}
                      >
                        Test Suites
                      </NavLink>
                      <NavLink
                        to={`/projects/${effectiveProjectId}/executions`}
                        onClick={onCloseMobile}
                        className={subLinkClass}
                      >
                        Test Execution
                      </NavLink>
                      <NavLink
                        to={`/projects/${effectiveProjectId}/defects`}
                        onClick={onCloseMobile}
                        className={subLinkClass}
                      >
                        Defects
                      </NavLink>
                      <NavLink
                        to={`/projects/${effectiveProjectId}/analytics`}
                        onClick={onCloseMobile}
                        className={subLinkClass}
                      >
                        Analytics & Insights
                      </NavLink>
                    </div>
                  )}
                </>
              )}
            </div>
          )}

          <div className="pt-5">
            {!isCollapsed && (
              <p className="px-3 pb-1.5 font-mono text-[10px] font-medium uppercase tracking-[0.14em] text-tp-dim">
                Workspace
              </p>
            )}
            <NavLink
              to="/organizations"
              onClick={onCloseMobile}
              className={({ isActive }) => topLinkClass(isActive, isMobile)}
            >
              <Building2 className="h-[17px] w-[17px] shrink-0" />
              {!isCollapsed && <span>Organizations</span>}
              <TooltipLabel label="Organizations" show={isCollapsed} />
            </NavLink>
            {isAdmin && (
              <NavLink
                to="/users"
                onClick={onCloseMobile}
                className={({ isActive }) => topLinkClass(isActive, isMobile)}
              >
                <Settings className="h-[17px] w-[17px] shrink-0" />
                {!isCollapsed && <span>Administration</span>}
                <TooltipLabel label="Administration" show={isCollapsed} />
              </NavLink>
            )}
          </div>
        </nav>

        {/* Bottom status line */}
        <div className={`border-t border-tp-border/70 px-4 py-3 ${isCollapsed ? 'flex justify-center px-2' : ''}`}>
          <div className="flex items-center gap-2 text-[11px] text-tp-dim">
            <span className="h-1.5 w-1.5 shrink-0 rounded-full bg-tp-success" aria-hidden="true" />
            {!isCollapsed && <span className="font-mono">API Online</span>}
          </div>
        </div>
      </div>
    );
  };

  return (
    <>
      <aside
        className={`relative hidden shrink-0 overflow-visible border-r border-tp-border bg-tp-sidebar/85 backdrop-blur-md transition-[width] duration-200 lg:block ${
          collapsed ? 'w-[76px]' : 'w-64'
        }`}
      >
        <div className="sticky top-0 h-screen">{renderLinks(false)}</div>
      </aside>

      {mobileOpen && (
        <div className="fixed inset-0 z-50 lg:hidden">
          <div className="modal-scrim fixed inset-0 backdrop-blur-[2px]" onClick={onCloseMobile} />
          <aside className="relative z-10 h-full w-64 border-r border-tp-border bg-tp-sidebar shadow-elevated">
            {renderLinks(true)}
          </aside>
        </div>
      )}
    </>
  );
};
