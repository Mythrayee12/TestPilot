import React, { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { Archive, LayoutGrid, List, Pencil, RotateCcw, Search, Trash2 } from 'lucide-react';
import { api } from '../api/client';
import type { ProjectResponse, ProjectStatus } from '../api/types';
import { Modal } from '../components/Modal';
import { StatusBadge } from '../components/StatusBadge';
import { Button } from '../components/ui/Button';
import { Card } from '../components/ui/Card';
import { ConfirmDialog } from '../components/ui/ConfirmDialog';
import { EmptyState } from '../components/ui/EmptyState';
import { ErrorState } from '../components/ui/ErrorState';
import { Pagination } from '../components/ui/Pagination';
import { Select } from '../components/ui/Select';
import { TableSkeleton } from '../components/ui/Skeleton';
import { useAuth } from '../context/AuthContext';
import { useProjects } from '../context/ProjectContext';
import { useToast } from '../context/ToastContext';

export const ProjectsPage: React.FC = () => {
  const navigate = useNavigate();
  const { user } = useAuth();
  const { refreshProjects } = useProjects();
  const toast = useToast();
  const canCreate = user?.roles.includes('ADMIN') || user?.roles.includes('QA_ENGINEER');

  const [projects, setProjects] = useState<ProjectResponse[]>([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState<ProjectStatus | ''>('');
  const [viewMode, setViewMode] = useState<'table' | 'grid'>('table');
  const [loading, setLoading] = useState(true);

  const [openCreate, setOpenCreate] = useState(false);
  const [form, setForm] = useState({ projectKey: '', name: '', description: '' });
  const [submitting, setSubmitting] = useState(false);

  const [editTarget, setEditTarget] = useState<ProjectResponse | null>(null);
  const [editForm, setEditForm] = useState({ name: '', description: '' });
  const [savingEdit, setSavingEdit] = useState(false);

  const [projectToDelete, setProjectToDelete] = useState<ProjectResponse | null>(null);
  const [deleting, setDeleting] = useState(false);
  const [error, setError] = useState('');

  const load = async (targetPage = page) => {
    setLoading(true);
    setError('');
    try {
      const res = await api.projects.list({
        search,
        status: statusFilter || undefined,
        page: targetPage,
        size: 12,
      });
      setProjects(res.content);
      setPage(res.page);
      setTotalPages(res.totalPages);
      setTotalElements(res.totalElements);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load projects');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load(0);
  }, [statusFilter]);

  const handleCreate = async (e: React.FormEvent) => {
    e.preventDefault();
    setSubmitting(true);
    setError('');
    try {
      await api.projects.create(form);
      setForm({ projectKey: '', name: '', description: '' });
      setOpenCreate(false);
      toast.success('Project created');
      await Promise.all([load(0), refreshProjects()]);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Could not create project');
    } finally {
      setSubmitting(false);
    }
  };

  const openEditModal = (p: ProjectResponse) => {
    setEditTarget(p);
    setEditForm({ name: p.name, description: p.description || '' });
  };

  const handleEdit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!editTarget) return;
    setSavingEdit(true);
    setError('');
    try {
      await api.projects.update(editTarget.id, {
        name: editForm.name.trim(),
        description: editForm.description.trim() || undefined,
        version: editTarget.version,
      });
      toast.success('Project updated', editForm.name.trim());
      setEditTarget(null);
      await Promise.all([load(page), refreshProjects()]);
    } catch (err) {
      toast.error('Failed to update project', err instanceof Error ? err.message : undefined);
    } finally {
      setSavingEdit(false);
    }
  };

  const toggleArchive = async (p: ProjectResponse) => {
    try {
      if (p.status === 'ACTIVE') {
        await api.projects.archive(p.id);
        toast.info('Project archived', p.name);
      } else {
        await api.projects.restore(p.id);
        toast.success('Project restored', p.name);
      }
      await Promise.all([load(page), refreshProjects()]);
    } catch (err) {
      toast.error('Action failed', err instanceof Error ? err.message : undefined);
    }
  };

  const confirmDelete = async () => {
    if (!projectToDelete) return;
    setDeleting(true);
    try {
      await api.projects.delete(projectToDelete.id);
      toast.success('Project deleted', `${projectToDelete.projectKey} removed permanently`);
      setProjectToDelete(null);
      await Promise.all([load(0), refreshProjects()]);
    } catch (err) {
      toast.error('Failed to delete project', err instanceof Error ? err.message : undefined);
    } finally {
      setDeleting(false);
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-end justify-between gap-4 border-b border-tp-border/70 pb-5">
        <div>
          <h1 className="font-display text-2xl font-semibold tracking-tight text-tp-text sm:text-[28px]">
            Projects
          </h1>
          <p className="mt-1 text-sm text-tp-muted">
            Organize test suites, execution cycles, automation keys, and team access
          </p>
        </div>
        {canCreate && (
          <Button type="button" onClick={() => setOpenCreate(true)}>
            New Project
          </Button>
        )}
      </div>

      {error && <ErrorState message={error} onRetry={() => load(page)} />}

      <Card className="flex flex-wrap items-center gap-3 p-4">
        <div className="relative min-w-[220px] flex-1">
          <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-tp-dim" />
          <input
            className="input pl-9"
            placeholder="Search by project name or key..."
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            onKeyDown={(e) => e.key === 'Enter' && load(0)}
          />
        </div>
        <Select
          className="w-44"
          ariaLabel="Filter projects by status"
          value={statusFilter}
          onChange={(v) => setStatusFilter(v as ProjectStatus | '')}
          options={[
            { value: '', label: 'All statuses' },
            { value: 'ACTIVE', label: 'Active' },
            { value: 'ARCHIVED', label: 'Archived' },
          ]}
        />
        <Button type="button" variant="secondary" onClick={() => load(0)}>
          Filter
        </Button>
        <div className="inline-flex rounded-lg border border-tp-border bg-tp-sidebar p-0.5">
          <button
            type="button"
            onClick={() => setViewMode('table')}
            className={`rounded-md p-1.5 transition ${viewMode === 'table' ? 'bg-tp-elevated text-tp-text' : 'text-tp-dim hover:text-tp-text'}`}
            aria-label="Table view"
          >
            <List className="h-4 w-4" />
          </button>
          <button
            type="button"
            onClick={() => setViewMode('grid')}
            className={`rounded-md p-1.5 transition ${viewMode === 'grid' ? 'bg-tp-elevated text-tp-text' : 'text-tp-dim hover:text-tp-text'}`}
            aria-label="Grid view"
          >
            <LayoutGrid className="h-4 w-4" />
          </button>
        </div>
      </Card>

      {loading ? (
        <Card className="overflow-hidden">
          <TableSkeleton rows={5} cols={5} />
        </Card>
      ) : projects.length === 0 ? (
        <EmptyState
          title="No matching projects"
          description="Create a new project or adjust your search and status filters."
          action={
            canCreate && (
              <Button type="button" onClick={() => setOpenCreate(true)}>
                New Project
              </Button>
            )
          }
        />
      ) : viewMode === 'grid' ? (
        <div className="space-y-4">
          <div className="grid grid-cols-1 gap-4 md:grid-cols-2 lg:grid-cols-3">
            {projects.map((p) => (
              <Card
                key={p.id}
                className="flex cursor-pointer flex-col p-5 transition hover:border-tp-blue/50"
              >
                <div
                  role="link"
                  tabIndex={0}
                  onClick={() => navigate(`/projects/${p.id}`)}
                  onKeyDown={(e) => {
                    if (e.key === 'Enter' || e.key === ' ') {
                      e.preventDefault();
                      navigate(`/projects/${p.id}`);
                    }
                  }}
                  className="flex flex-1 flex-col focus:outline-none"
                >
                  <div className="flex items-start justify-between gap-2">
                    <span className="rounded border border-tp-blue/30 bg-tp-blue/10 px-2 py-0.5 font-mono text-[11px] font-semibold text-tp-blue">
                      {p.projectKey}
                    </span>
                    <StatusBadge value={p.status} dot />
                  </div>
                  <span className="mt-3 font-display text-base font-semibold text-tp-text transition hover:text-tp-blue">
                    {p.name}
                  </span>
                  <p className="mt-1 line-clamp-2 flex-1 text-xs text-tp-muted">
                    {p.description || 'No description provided'}
                  </p>
                </div>
                <div className="mt-4 flex items-center justify-between gap-2 border-t border-tp-border/60 pt-3">
                  <span className="flex min-w-0 items-center gap-2 text-xs text-tp-dim">
                    <span className="flex h-6 w-6 shrink-0 items-center justify-center rounded-full border border-tp-border bg-tp-elevated font-mono text-[10px] text-tp-text">
                      {p.ownerName.slice(0, 2).toUpperCase()}
                    </span>
                    <span className="truncate">{p.ownerName}</span>
                  </span>
                  <div className="flex items-center gap-1" onClick={(e) => e.stopPropagation()}>
                    <Button
                      type="button"
                      variant="ghost"
                      size="sm"
                      onClick={() => openEditModal(p)}
                      aria-label={`Edit ${p.name}`}
                      title="Edit project"
                    >
                      <Pencil className="h-3.5 w-3.5" />
                    </Button>
                    <Button
                      type="button"
                      variant="ghost"
                      size="sm"
                      onClick={() => toggleArchive(p)}
                      aria-label={p.status === 'ACTIVE' ? `Archive ${p.name}` : `Restore ${p.name}`}
                      title={p.status === 'ACTIVE' ? 'Archive' : 'Restore'}
                    >
                      {p.status === 'ACTIVE' ? <Archive className="h-3.5 w-3.5" /> : <RotateCcw className="h-3.5 w-3.5" />}
                    </Button>
                    <Button
                      type="button"
                      variant="ghost"
                      size="sm"
                      onClick={() => setProjectToDelete(p)}
                      className="!text-tp-danger hover:!bg-tp-danger/10"
                      aria-label={`Delete ${p.name}`}
                      title="Delete project"
                    >
                      <Trash2 className="h-3.5 w-3.5" />
                    </Button>
                  </div>
                </div>
              </Card>
            ))}
          </div>
          <Card>
            <Pagination page={page} totalPages={totalPages} totalElements={totalElements} onPageChange={(p) => load(p)} />
          </Card>
        </div>
      ) : (
        <Card className="overflow-hidden">
          <div className="overflow-x-auto">
            <table className="min-w-full divide-y divide-tp-border/70 text-sm">
              <thead className="bg-tp-sidebar/80 text-left font-mono text-[11px] uppercase tracking-wider text-tp-dim">
                <tr>
                  <th className="px-5 py-3">Key</th>
                  <th className="px-5 py-3">Project</th>
                  <th className="px-5 py-3">Owner</th>
                  <th className="px-5 py-3">Status</th>
                  <th className="px-5 py-3 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-tp-border/50">
                {projects.map((p) => (
                  <tr
                    key={p.id}
                    onClick={() => navigate(`/projects/${p.id}`)}
                    className="cursor-pointer transition hover:bg-tp-elevated/55"
                  >
                    <td className="px-5 py-3.5 font-mono text-xs font-semibold text-tp-blue">{p.projectKey}</td>
                    <td className="px-5 py-3.5">
                      <Link
                        to={`/projects/${p.id}`}
                        onClick={(e) => e.stopPropagation()}
                        className="font-medium text-tp-text hover:text-tp-blue"
                      >
                        {p.name}
                      </Link>
                      {p.description && <p className="mt-0.5 line-clamp-1 text-xs text-tp-dim">{p.description}</p>}
                    </td>
                    <td className="px-5 py-3.5">
                      <span className="inline-flex items-center gap-2 text-xs text-tp-muted">
                        <span className="flex h-6 w-6 items-center justify-center rounded-full border border-tp-border bg-tp-elevated font-mono text-[10px] text-tp-text">
                          {p.ownerName.slice(0, 2).toUpperCase()}
                        </span>
                        {p.ownerName}
                      </span>
                    </td>
                    <td className="px-5 py-3.5">
                      <StatusBadge value={p.status} dot />
                    </td>
                    <td className="px-5 py-3.5 text-right" onClick={(e) => e.stopPropagation()}>
                      <div className="inline-flex items-center gap-2">
                        <Button type="button" variant="secondary" size="sm" onClick={() => openEditModal(p)}>
                          Edit
                        </Button>
                        <Button type="button" variant="secondary" size="sm" onClick={() => toggleArchive(p)}>
                          {p.status === 'ACTIVE' ? 'Archive' : 'Restore'}
                        </Button>
                        <Button
                          type="button"
                          variant="danger"
                          size="sm"
                          onClick={() => setProjectToDelete(p)}
                          title="Delete project"
                        >
                          Delete
                        </Button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <Pagination page={page} totalPages={totalPages} totalElements={totalElements} onPageChange={(p) => load(p)} />
        </Card>
      )}

      <Modal title="Create Project" subtitle="Initialize a new QA workspace" open={openCreate} onClose={() => setOpenCreate(false)}>
        <form onSubmit={handleCreate} className="space-y-4">
          <div>
            <label className="mb-1.5 block text-xs font-medium text-tp-muted">Project Key (e.g. TP)</label>
            <input
              className="input font-mono uppercase"
              required
              pattern="[A-Z][A-Z0-9]{1,15}"
              value={form.projectKey}
              onChange={(e) => setForm({ ...form, projectKey: e.target.value.toUpperCase() })}
              placeholder="PAY"
            />
          </div>
          <div>
            <label className="mb-1.5 block text-xs font-medium text-tp-muted">Project Name</label>
            <input
              className="input"
              required
              minLength={2}
              value={form.name}
              onChange={(e) => setForm({ ...form, name: e.target.value })}
            />
          </div>
          <div>
            <label className="mb-1.5 block text-xs font-medium text-tp-muted">Description</label>
            <textarea
              className="input"
              rows={3}
              value={form.description}
              onChange={(e) => setForm({ ...form, description: e.target.value })}
            />
          </div>
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="secondary" onClick={() => setOpenCreate(false)}>
              Cancel
            </Button>
            <Button type="submit" loading={submitting}>
              Create Project
            </Button>
          </div>
        </form>
      </Modal>

      <Modal
        title="Edit Project"
        subtitle={editTarget ? `${editTarget.projectKey} · Update project details` : undefined}
        open={editTarget !== null}
        onClose={() => setEditTarget(null)}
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
            <Button type="button" variant="secondary" onClick={() => setEditTarget(null)}>
              Cancel
            </Button>
            <Button type="submit" loading={savingEdit}>
              Save Changes
            </Button>
          </div>
        </form>
      </Modal>

      <ConfirmDialog
        open={projectToDelete !== null}
        title="Delete Project"
        loading={deleting}
        confirmLabel="Delete Permanently"
        description={
          <p>
            Are you sure you want to permanently delete <strong className="text-tp-text">{projectToDelete?.name}</strong> (
            <span className="font-mono text-xs text-tp-danger">{projectToDelete?.projectKey}</span>)?
          </p>
        }
        warning="This removes all test cases, suites, cycles, executions, defects, modules, and automation keys. Consider Archive to keep historical records."
        onConfirm={confirmDelete}
        onClose={() => setProjectToDelete(null)}
      />
    </div>
  );
};
