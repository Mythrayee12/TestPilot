import React, { useEffect, useMemo, useRef, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  BarChart3,
  Bug,
  CheckSquare,
  FolderKanban,
  Layers,
  LayoutDashboard,
  PlayCircle,
  Search,
  Users,
} from 'lucide-react';
import { useAuth } from '../../context/AuthContext';
import { useProjects } from '../../context/ProjectContext';

interface CommandItem {
  id: string;
  label: string;
  group: string;
  subtitle?: string;
  icon: React.ReactNode;
  action: () => void;
}

export const CommandPalette: React.FC<{ open: boolean; onClose: () => void }> = ({ open, onClose }) => {
  const navigate = useNavigate();
  const { isAdmin } = useAuth();
  const { projects, activeProjectId, setActiveProjectId } = useProjects();
  const [query, setQuery] = useState('');
  const inputRef = useRef<HTMLInputElement>(null);

  useEffect(() => {
    if (open) {
      setQuery('');
      window.setTimeout(() => inputRef.current?.focus(), 20);
    }
  }, [open]);

  useEffect(() => {
    if (!open) return;
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') onClose();
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [open, onClose]);

  const items = useMemo<CommandItem[]>(() => {
    const go = (path: string) => {
      navigate(path);
      onClose();
    };
    const nav: CommandItem[] = [
      { id: 'nav-dash', label: 'Overview Dashboard', group: 'Navigation', icon: <LayoutDashboard className="h-4 w-4" />, action: () => go('/') },
      { id: 'nav-proj', label: 'Projects', group: 'Navigation', icon: <FolderKanban className="h-4 w-4" />, action: () => go('/projects') },
    ];
    if (activeProjectId) {
      nav.push(
        { id: 'nav-tc', label: 'Test Cases', group: 'Active Project', icon: <CheckSquare className="h-4 w-4" />, action: () => go(`/projects/${activeProjectId}/test-cases`) },
        { id: 'nav-ts', label: 'Test Suites', group: 'Active Project', icon: <Layers className="h-4 w-4" />, action: () => go(`/projects/${activeProjectId}/test-suites`) },
        { id: 'nav-ex', label: 'Test Execution', group: 'Active Project', icon: <PlayCircle className="h-4 w-4" />, action: () => go(`/projects/${activeProjectId}/executions`) },
        { id: 'nav-df', label: 'Defects', group: 'Active Project', icon: <Bug className="h-4 w-4" />, action: () => go(`/projects/${activeProjectId}/defects`) },
        { id: 'nav-an', label: 'Analytics & Insights', group: 'Active Project', icon: <BarChart3 className="h-4 w-4" />, action: () => go(`/projects/${activeProjectId}/analytics`) },
      );
    }
    if (isAdmin) {
      nav.push({ id: 'nav-users', label: 'Administration / Users', group: 'Navigation', icon: <Users className="h-4 w-4" />, action: () => go('/users') });
    }
    const projItems: CommandItem[] = projects.map((p) => ({
      id: `proj-${p.id}`,
      label: p.name,
      subtitle: p.projectKey,
      group: 'Projects',
      icon: <FolderKanban className="h-4 w-4 text-tp-blue" />,
      action: () => {
        setActiveProjectId(p.id);
        go(`/projects/${p.id}`);
      },
    }));
    return [...nav, ...projItems];
  }, [projects, activeProjectId, isAdmin, navigate, onClose, setActiveProjectId]);

  const filtered = useMemo(() => {
    const q = query.trim().toLowerCase();
    if (!q) return items;
    return items.filter(
      (i) =>
        i.label.toLowerCase().includes(q) ||
        i.group.toLowerCase().includes(q) ||
        (i.subtitle && i.subtitle.toLowerCase().includes(q)),
    );
  }, [items, query]);

  if (!open) return null;

  const grouped = filtered.reduce<Record<string, CommandItem[]>>((acc, item) => {
    (acc[item.group] = acc[item.group] || []).push(item);
    return acc;
  }, {});

  return (
    <div
      className="modal-scrim fixed inset-0 z-[70] flex items-start justify-center px-4 pt-[12vh] backdrop-blur-[2px]"
      onMouseDown={(e) => {
        if (e.target === e.currentTarget) onClose();
      }}
      role="dialog"
      aria-modal="true"
      aria-label="Global search"
    >
      <div className="w-full max-w-xl overflow-hidden rounded-xl border border-tp-border bg-tp-card shadow-elevated">
        <div className="flex items-center gap-3 border-b border-tp-border px-4 py-3">
          <Search className="h-4 w-4 text-tp-dim" />
          <input
            ref={inputRef}
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            placeholder="Jump to a project, module, or command..."
            className="w-full bg-transparent text-sm text-tp-text placeholder:text-tp-dim focus:outline-none"
          />
          <kbd className="rounded border border-tp-border bg-tp-elevated px-1.5 py-0.5 font-mono text-[10px] text-tp-dim">
            ESC
          </kbd>
        </div>

        <div className="max-h-[55vh] overflow-y-auto p-2">
          {filtered.length === 0 ? (
            <p className="px-4 py-8 text-center text-xs text-tp-dim">No matching destinations found.</p>
          ) : (
            Object.entries(grouped).map(([group, groupItems]) => (
              <div key={group} className="mb-2 last:mb-0">
                <p className="px-3 py-1.5 font-mono text-[10px] uppercase tracking-[0.12em] text-tp-dim">{group}</p>
                {groupItems.map((item) => (
                  <button
                    key={item.id}
                    type="button"
                    onClick={item.action}
                    className="flex w-full items-center justify-between gap-3 rounded-lg px-3 py-2 text-left text-sm text-tp-text transition hover:bg-tp-elevated"
                  >
                    <span className="flex items-center gap-2.5">
                      <span className="text-tp-muted">{item.icon}</span>
                      <span>{item.label}</span>
                    </span>
                    {item.subtitle && (
                      <span className="rounded border border-tp-border bg-tp-sidebar px-1.5 py-0.5 font-mono text-[10px] text-tp-blue">
                        {item.subtitle}
                      </span>
                    )}
                  </button>
                ))}
              </div>
            ))
          )}
        </div>
      </div>
    </div>
  );
};
