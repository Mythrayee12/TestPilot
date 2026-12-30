import React, { useEffect, useRef, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { Check, ChevronDown, FolderKanban, Plus } from 'lucide-react';
import { useProjects } from '../../context/ProjectContext';
import { DropdownDivider } from '../ui/DropdownMenu';

export const ProjectSwitcher: React.FC = () => {
  const { projects, activeProject, activeProjectId, setActiveProjectId } = useProjects();
  const navigate = useNavigate();
  const [open, setOpen] = useState(false);
  const ref = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (!open) return;
    const onDoc = (e: MouseEvent) => {
      if (ref.current && !ref.current.contains(e.target as Node)) setOpen(false);
    };
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') setOpen(false);
    };
    document.addEventListener('mousedown', onDoc);
    window.addEventListener('keydown', onKey);
    return () => {
      document.removeEventListener('mousedown', onDoc);
      window.removeEventListener('keydown', onKey);
    };
  }, [open]);

  if (projects.length === 0) return null;

  return (
    <div ref={ref} className="relative hidden sm:block">
      <button
        type="button"
        onClick={() => setOpen((o) => !o)}
        aria-label="Active project selector"
        aria-expanded={open}
        className="inline-flex h-9 max-w-[260px] items-center gap-2 rounded-xl border border-tp-border bg-tp-card px-2.5 text-xs transition duration-150 hover:border-tp-border-strong hover:bg-tp-elevated/60"
      >
        <span className="shrink-0 rounded-md bg-tp-blue/10 px-1.5 py-0.5 font-mono text-[10px] font-semibold tracking-wide text-tp-blue">
          {activeProject?.projectKey || 'PRJ'}
        </span>
        <span className="truncate font-medium text-tp-text">{activeProject?.name || 'Select project'}</span>
        <ChevronDown
          className={`h-3.5 w-3.5 shrink-0 text-tp-dim transition-transform duration-150 ${open ? 'rotate-180' : ''}`}
        />
      </button>

      {open && (
        <div
          role="menu"
          className="dropdown-panel-left absolute left-0 top-full z-50 mt-2.5 w-72 overflow-hidden rounded-2xl border border-tp-border/90 bg-tp-card p-1.5 shadow-dropdown"
        >
          <div className="px-3 pb-1.5 pt-2">
            <p className="font-mono text-[10px] uppercase tracking-[0.14em] text-tp-dim">Switch Project</p>
          </div>
          <div className="max-h-64 space-y-0.5 overflow-y-auto">
            {projects.map((p) => {
              const isActive = p.id === activeProjectId;
              return (
                <button
                  key={p.id}
                  type="button"
                  role="menuitem"
                  onClick={() => {
                    setActiveProjectId(p.id);
                    setOpen(false);
                    navigate(`/projects/${p.id}`);
                  }}
                  className={`group relative flex w-full items-center justify-between gap-2.5 rounded-xl px-3 py-2.5 text-left text-[13px] font-medium transition duration-150 ${
                    isActive
                      ? 'bg-tp-elevated/90 text-tp-text'
                      : 'text-tp-muted hover:bg-tp-elevated/75 hover:text-tp-text'
                  }`}
                >
                  <span
                    aria-hidden="true"
                    className={`absolute left-1 top-1/2 h-5 w-[3px] -translate-y-1/2 rounded-full bg-tp-text transition-opacity duration-150 dark:bg-tp-blue ${
                      isActive ? 'opacity-100' : 'opacity-0 group-hover:opacity-100'
                    }`}
                  />
                  <span className="flex min-w-0 items-center gap-3 pl-1">
                    <FolderKanban
                      className={`h-[17px] w-[17px] shrink-0 ${
                        isActive ? 'text-tp-text dark:text-tp-blue' : 'text-tp-dim group-hover:text-tp-text dark:group-hover:text-tp-blue'
                      }`}
                    />
                    <span className="flex min-w-0 flex-col">
                      <span className="truncate leading-tight">{p.name}</span>
                      <span className="mt-0.5 font-mono text-[10px] text-tp-dim">{p.projectKey}</span>
                    </span>
                  </span>
                  {isActive && <Check className="h-4 w-4 shrink-0 text-tp-blue" />}
                </button>
              );
            })}
          </div>
          <DropdownDivider />
          <button
            type="button"
            role="menuitem"
            onClick={() => {
              setOpen(false);
              navigate('/projects');
            }}
            className="group relative flex w-full items-center gap-3 rounded-xl px-3 py-2.5 text-left text-[13px] font-medium text-tp-blue transition duration-150 hover:bg-tp-elevated/75"
          >
            <span
              aria-hidden="true"
              className="absolute left-1 top-1/2 h-5 w-[3px] -translate-y-1/2 rounded-full bg-tp-blue opacity-0 transition-opacity duration-150 group-hover:opacity-100"
            />
            <span className="pl-1">
              <Plus className="h-[17px] w-[17px]" />
            </span>
            <span>Manage all projects</span>
          </button>
        </div>
      )}
    </div>
  );
};
