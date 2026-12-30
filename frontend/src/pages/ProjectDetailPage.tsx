import React, { useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { KeyRound, Plus, Trash2 } from 'lucide-react';
import { api } from '../api/client';
import type {
  AuditLogResponse,
  AutomationClientResponse,
  ProjectAnalytics,
  ProjectMemberResponse,
  ProjectModuleResponse,
  ProjectResponse,
  ProjectRole,
  UserDirectoryEntry,
} from '../api/types';
import { Modal } from '../components/Modal';
import { Select } from '../components/ui/Select';
import { StatusBadge } from '../components/StatusBadge';
import { Button } from '../components/ui/Button';
import { Card, MetricCard } from '../components/ui/Card';
import { ConfirmDialog } from '../components/ui/ConfirmDialog';
import { ErrorState } from '../components/ui/ErrorState';
import { Skeleton } from '../components/ui/Skeleton';
import { useProjects } from '../context/ProjectContext';
import { useToast } from '../context/ToastContext';
import { formatLabel, formatUtcTimestamp } from '../utils/format';

export const ProjectDetailPage: React.FC = () => {
  const { projectId } = useParams<{ projectId: string }>();
  const navigate = useNavigate();
  const { refreshProjects } = useProjects();
  const toast = useToast();

  const [project, setProject] = useState<ProjectResponse | null>(null);
  const [analytics, setAnalytics] = useState<ProjectAnalytics | null>(null);
  const [members, setMembers] = useState<ProjectMemberResponse[]>([]);
  const [directory, setDirectory] = useState<UserDirectoryEntry[]>([]);
  const [modules, setModules] = useState<ProjectModuleResponse[]>([]);
  const [clients, setClients] = useState<AutomationClientResponse[]>([]);
  const [auditLogs, setAuditLogs] = useState<AuditLogResponse[]>([]);

  const [confirmDeleteOpen, setConfirmDeleteOpen] = useState(false);
  const [memberToRemove, setMemberToRemove] = useState<ProjectMemberResponse | null>(null);
  const [deleting, setDeleting] = useState(false);
  const [editOpen, setEditOpen] = useState(false);
  const [editForm, setEditForm] = useState({ name: '', description: '' });
  const [savingEdit, setSavingEdit] = useState(false);

  const [newModule, setNewModule] = useState({ name: '', description: '' });
  const [newMember, setNewMember] = useState({ userId: '', projectRole: 'QA_ENGINEER' as ProjectRole });
  const [newClientName, setNewClientName] = useState('');
  const [createdKey, setCreatedKey] = useState('');
  const [error, setError] = useState('');

  const load = async () => {
    if (!projectId) return;
    setError('');
    try {
      const [p, a, m, mods, cls, dir] = await Promise.all([
        api.projects.get(projectId),
        api.analytics.get(projectId),
        api.projects.members(projectId),
        api.projects.modules(projectId),
        api.automation.clients(projectId),
        api.users.directory(),
      ]);
      setProject(p);
      setAnalytics(a);
      setMembers(m);
      setModules(mods);
      setClients(cls);
      setDirectory(dir.content);
      try {
        const logs = await api.projects.auditLogs(projectId, 0);
        setAuditLogs(logs.content);
      } catch {
        setAuditLogs([]);
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load project');
    }
  };

  useEffect(() => {
    load();
  }, [projectId]);

  const handleAddModule = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!projectId) return;
    try {
      await api.projects.createModule(projectId, newModule.name, newModule.description);
      setNewModule({ name: '', description: '' });
      toast.success('Module created');
      await load();
    } catch (err) {
      toast.error('Failed to add module', err instanceof Error ? err.message : undefined);
    }
  };

  const handleAddMember = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!projectId) return;
    if (!newMember.userId) {
      toast.error('Select a teammate first');
      return;
    }
    try {
      await api.projects.addMember(projectId, newMember.userId, newMember.projectRole);
      setNewMember({ userId: '', projectRole: 'QA_ENGINEER' });
      toast.success('Team member added');
      await load();
    } catch (err) {
      toast.error('Failed to add member', err instanceof Error ? err.message : undefined);
    }
  };

  const handleRemoveMember = async () => {
    if (!projectId || !memberToRemove) return;
    try {
      await api.projects.removeMember(projectId, memberToRemove.userId);
      toast.info('Member removed', memberToRemove.fullName);
      setMemberToRemove(null);
      await load();
    } catch (err) {
      toast.error('Could not remove member', err instanceof Error ? err.message : undefined);
    }
  };

  const handleCreateClient = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!projectId) return;
    try {
      const res = await api.automation.createClient(projectId, newClientName);
      setCreatedKey(res.apiKey);
      setNewClientName('');
      toast.success('Automation API key created', 'Copy it now — it is shown only once.');
      await load();
    } catch (err) {
      toast.error('Failed to create client', err instanceof Error ? err.message : undefined);
    }
  };

  const openEditModal = () => {
    if (!project) return;
    setEditForm({ name: project.name, description: project.description || '' });
    setEditOpen(true);
  };

  const handleEdit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!projectId || !project) return;
    setSavingEdit(true);
    try {
      await api.projects.update(projectId, {
        name: editForm.name.trim(),
        description: editForm.description.trim() || undefined,
        version: project.version,
      });
      toast.success('Project updated');
      setEditOpen(false);
      await Promise.all([load(), refreshProjects()]);
    } catch (err) {
      toast.error('Failed to update project', err instanceof Error ? err.message : undefined);
    } finally {
      setSavingEdit(false);
    }
  };

  if (error && !project) return <ErrorState message={error} onRetry={load} />;
  if (!project) {
    return (
      <div className="space-y-6">
        <Skeleton className="h-28 w-full" />
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
          {[1, 2, 3, 4].map((n) => (
            <Skeleton key={n} className="h-24 w-full" />
          ))}
        </div>
      </div>
    );
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-end justify-between gap-4 border-b border-tp-border/70 pb-5">
        <div>
          <div className="flex items-center gap-2.5">
            <span className="rounded bg-tp-blue/10 px-2 py-0.5 font-mono text-xs font-semibold text-tp-blue">
              {project.projectKey}
            </span>
            <StatusBadge value={project.status} dot />
          </div>
          <h1 className="mt-2 font-display text-2xl font-semibold tracking-tight text-tp-text sm:text-[28px]">
            {project.name}
          </h1>
          <p className="mt-1 text-sm text-tp-muted">{project.description || 'No description provided'}</p>
        </div>
        <div className="flex flex-wrap gap-2">
          <Link to={`/projects/${project.id}/test-cases`} className="btn-secondary">
            Test Cases
          </Link>
          <Link to={`/projects/${project.id}/executions`} className="btn-secondary">
            Run Tests
          </Link>
          <Button type="button" variant="secondary" onClick={openEditModal}>
            Edit
          </Button>
          <Link to={`/projects/${project.id}/analytics`} className="btn-primary">
            Analytics
          </Link>
          <Button type="button" variant="danger" onClick={() => setConfirmDeleteOpen(true)}>
            Delete
          </Button>
        </div>
      </div>

      {error && <ErrorState message={error} />}

      {analytics && (
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
          <MetricCard label="Test Cases" value={analytics.totalTestCases} hint={`${analytics.activeTestCases} active`} accent="blue" />
          <MetricCard label="Executions" value={analytics.totalExecutions} hint="Recorded results" accent="violet" />
          <MetricCard label="Pass Rate" value={`${analytics.passPercentage}%`} hint={`${analytics.executionsByStatus.PASS || 0} passed`} accent="success" />
          <MetricCard label="Total Defects" value={analytics.totalDefects} hint={`${analytics.resolvedDefects} resolved`} accent="danger" />
        </div>
      )}

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
        <Card className="p-5">
          <h2 className="mb-3 font-display text-base font-semibold text-tp-text">
            Team Members <span className="font-mono text-xs text-tp-dim">({members.length})</span>
          </h2>
          <ul className="mb-4 divide-y divide-tp-border/60 text-sm">
            {members.map((m) => (
              <li key={m.id} className="flex items-center justify-between gap-3 py-2.5">
                <div className="flex min-w-0 items-center gap-3">
                  <span className="flex h-8 w-8 shrink-0 items-center justify-center rounded-full border border-tp-blue/30 bg-tp-blue/10 font-mono text-[11px] font-semibold text-tp-blue">
                    {m.fullName.slice(0, 2).toUpperCase()}
                  </span>
                  <div className="min-w-0">
                    <p className="truncate font-medium text-tp-text">{m.fullName}</p>
                    <p className="truncate text-xs text-tp-dim">{m.email}</p>
                  </div>
                </div>
                <div className="flex items-center gap-2">
                  <StatusBadge value={m.projectRole} />
                  {m.projectRole !== 'OWNER' && (
                    <button
                      type="button"
                      onClick={() => setMemberToRemove(m)}
                      className="rounded p-1 text-tp-dim transition hover:bg-tp-danger/10 hover:text-tp-danger"
                      aria-label={`Remove ${m.fullName}`}
                    >
                      <Trash2 className="h-4 w-4" />
                    </button>
                  )}
                </div>
              </li>
            ))}
          </ul>
          <form onSubmit={handleAddMember} className="flex flex-wrap gap-2 border-t border-tp-border/60 pt-3">
            <Select
              className="min-w-[180px] flex-1"
              ariaLabel="Select teammate to add"
              placeholder="Select teammate to add..."
              value={newMember.userId}
              onChange={(userId) => setNewMember({ ...newMember, userId })}
              options={directory
                .filter((u) => !members.some((m) => m.userId === u.id))
                .map((u) => ({
                  value: u.id,
                  label: u.fullName,
                  sublabel: u.username,
                }))}
            />
            <Select
              className="w-40"
              ariaLabel="Project role"
              value={newMember.projectRole}
              onChange={(projectRole) => setNewMember({ ...newMember, projectRole: projectRole as ProjectRole })}
              options={[
                { value: 'QA_LEAD', label: 'QA Lead' },
                { value: 'QA_ENGINEER', label: 'QA Engineer' },
                { value: 'DEVELOPER', label: 'Developer' },
                { value: 'VIEWER', label: 'Viewer' },
              ]}
            />
            <Button type="submit" variant="secondary">
              <Plus className="h-4 w-4" /> Add
            </Button>
          </form>
        </Card>

        <Card className="p-5">
          <h2 className="mb-3 font-display text-base font-semibold text-tp-text">
            Normalized Modules <span className="font-mono text-xs text-tp-dim">({modules.length})</span>
          </h2>
          <ul className="mb-4 space-y-2 text-sm">
            {modules.length === 0 && <li className="py-4 text-xs text-tp-dim">No modules defined yet.</li>}
            {modules.map((mod) => (
              <li key={mod.id} className="rounded-lg border border-tp-border bg-tp-sidebar/70 px-3.5 py-2.5">
                <p className="font-medium text-tp-text">{mod.name}</p>
                {mod.description && <p className="mt-0.5 text-xs text-tp-dim">{mod.description}</p>}
              </li>
            ))}
          </ul>
          <form onSubmit={handleAddModule} className="space-y-2 border-t border-tp-border/60 pt-3">
            <input
              className="input"
              placeholder="Module name (e.g. Payments, Auth)"
              required
              value={newModule.name}
              onChange={(e) => setNewModule({ ...newModule, name: e.target.value })}
            />
            <div className="flex flex-wrap gap-2">
              <input
                className="input flex-1"
                placeholder="Description (optional)"
                value={newModule.description}
                onChange={(e) => setNewModule({ ...newModule, description: e.target.value })}
              />
              <Button type="submit" variant="secondary">
                <Plus className="h-4 w-4" /> Add Module
              </Button>
            </div>
          </form>
        </Card>
      </div>

      <Card className="p-5">
        <div className="mb-3 flex items-center gap-2">
          <KeyRound className="h-4 w-4 text-tp-blue" />
          <h2 className="font-display text-base font-semibold text-tp-text">Playwright Automation API Clients</h2>
        </div>
        {createdKey && (
          <div className="mb-4 rounded-xl border border-tp-warning/40 bg-tp-warning/10 p-3.5 text-xs text-amber-800 dark:text-amber-200">
            <p className="font-semibold">Copy this API key now — it will not be shown again:</p>
            <code className="mt-1.5 block break-all rounded bg-tp-elevated px-3 py-2 font-mono text-sm font-semibold text-tp-text">
              {createdKey}
            </code>
          </div>
        )}
        <form onSubmit={handleCreateClient} className="mb-4 flex max-w-md flex-wrap gap-2">
          <input
            className="input flex-1"
            placeholder="Client name (e.g. GitHub Actions)"
            required
            value={newClientName}
            onChange={(e) => setNewClientName(e.target.value)}
          />
          <Button type="submit">Create Key</Button>
        </form>
        {clients.length === 0 ? (
          <p className="text-xs text-tp-dim">No automation keys created for this project yet.</p>
        ) : (
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-3">
            {clients.map((c) => (
              <div key={c.id} className="rounded-lg border border-tp-border bg-tp-sidebar/70 p-3.5 text-xs">
                <div className="flex items-center justify-between gap-2">
                  <p className="font-semibold text-tp-text">{c.name}</p>
                  <StatusBadge value={c.enabled ? 'ACTIVE' : 'ARCHIVED'} dot />
                </div>
                <p className="mt-1.5 font-mono text-tp-dim">Prefix: {c.apiKeyPrefix}…</p>
              </div>
            ))}
          </div>
        )}
      </Card>

      {auditLogs.length > 0 && (
        <section className="space-y-3 border-t border-tp-border/70 pt-6">
          <div className="flex items-baseline justify-between gap-2">
            <h2 className="font-display text-sm font-semibold text-tp-text">Recent Activity</h2>
            <span className="font-mono text-[11px] text-tp-dim">Latest {Math.min(auditLogs.length, 8)}</span>
          </div>
          <ul className="divide-y divide-tp-border/50 text-xs">
            {auditLogs.slice(0, 8).map((entry) => (
              <li key={entry.id} className="flex items-center justify-between gap-4 py-2.5">
                <div className="flex min-w-0 items-center gap-2.5">
                  <span className="h-1.5 w-1.5 shrink-0 rounded-full bg-tp-blue/80" aria-hidden="true" />
                  <span className="truncate font-medium text-tp-text">{formatLabel(entry.action)}</span>
                  <span className="hidden text-tp-dim sm:inline">· {formatLabel(entry.entityType)}</span>
                </div>
                <span className="shrink-0 font-mono text-[10px] text-tp-dim">
                  {formatUtcTimestamp(entry.createdAt)}
                </span>
              </li>
            ))}
          </ul>
        </section>
      )}

      <Modal
        title="Edit Project"
        subtitle={`${project.projectKey} · Update project details`}
        open={editOpen}
        onClose={() => setEditOpen(false)}
      >
        <form onSubmit={handleEdit} className="space-y-4">
          <div>
            <label className="mb-1.5 block text-xs font-medium text-tp-muted">Project Name</label>
            <input
              className="input"
              required
              minLength={2}
              value={editForm.name}
              onChange={(e) => setEditForm({ ...editForm, name: e.target.value })}
            />
          </div>
          <div>
            <label className="mb-1.5 block text-xs font-medium text-tp-muted">Description</label>
            <textarea
              className="input"
              rows={3}
              value={editForm.description}
              onChange={(e) => setEditForm({ ...editForm, description: e.target.value })}
            />
          </div>
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="secondary" onClick={() => setEditOpen(false)}>
              Cancel
            </Button>
            <Button type="submit" loading={savingEdit}>
              Save Changes
            </Button>
          </div>
        </form>
      </Modal>

      <ConfirmDialog
        open={confirmDeleteOpen}
        title="Delete Project"
        loading={deleting}
        confirmLabel="Delete Permanently"
        description={
          <p>
            Permanently delete <strong className="text-tp-text">{project.name}</strong> (
            <span className="font-mono text-xs text-tp-danger">{project.projectKey}</span>) and all associated data?
          </p>
        }
        warning="This action cannot be undone. Consider archiving the project instead if you want to preserve execution history."
        onConfirm={async () => {
          setDeleting(true);
          try {
            await api.projects.delete(project.id);
            await refreshProjects();
            toast.success('Project deleted');
            navigate('/projects');
          } catch (err) {
            toast.error('Failed to delete project', err instanceof Error ? err.message : undefined);
            setConfirmDeleteOpen(false);
          } finally {
            setDeleting(false);
          }
        }}
        onClose={() => setConfirmDeleteOpen(false)}
      />

      <ConfirmDialog
        open={memberToRemove !== null}
        title="Remove Team Member"
        confirmLabel="Remove Member"
        description={
          <p>
            Remove <strong className="text-tp-text">{memberToRemove?.fullName}</strong> from{' '}
            <strong className="text-tp-text">{project.name}</strong>? They will lose access to project resources.
          </p>
        }
        onConfirm={handleRemoveMember}
        onClose={() => setMemberToRemove(null)}
      />
    </div>
  );
};
