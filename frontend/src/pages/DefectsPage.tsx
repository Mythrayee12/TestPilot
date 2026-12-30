import React, { useEffect, useState } from 'react';
import { useParams } from 'react-router-dom';
import { Plus, Search, Trash2 } from 'lucide-react';
import { api } from '../api/client';
import type {
  DefectComment,
  DefectHistoryItem,
  DefectResponse,
  DefectSeverity,
  DefectStatus,
  ProjectMemberResponse,
  TestPriority,
} from '../api/types';
import { Modal } from '../components/Modal';
import { StatusBadge } from '../components/StatusBadge';
import { AttachmentsPanel } from '../components/ui/AttachmentsPanel';
import { BulkActionBar } from '../components/ui/BulkActionBar';
import { Button } from '../components/ui/Button';
import { Card } from '../components/ui/Card';
import { ConfirmDialog } from '../components/ui/ConfirmDialog';
import { EmptyState } from '../components/ui/EmptyState';
import { ErrorState } from '../components/ui/ErrorState';
import { Pagination } from '../components/ui/Pagination';
import { PriorityIndicator } from '../components/ui/PriorityIndicator';
import { Select } from '../components/ui/Select';
import { useToast } from '../context/ToastContext';
import { formatLabel, formatRole } from '../utils/format';

export const DefectsPage: React.FC = () => {
  const { projectId } = useParams<{ projectId: string }>();
  const toast = useToast();

  const [defects, setDefects] = useState<DefectResponse[]>([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [members, setMembers] = useState<ProjectMemberResponse[]>([]);
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState<DefectStatus | ''>('');
  const [severityFilter, setSeverityFilter] = useState<DefectSeverity | ''>('');
  const [selected, setSelected] = useState<DefectResponse | null>(null);
  const [comments, setComments] = useState<DefectComment[]>([]);
  const [history, setHistory] = useState<DefectHistoryItem[]>([]);
  const [newComment, setNewComment] = useState('');
  const [openCreate, setOpenCreate] = useState(false);
  const [selectedIds, setSelectedIds] = useState<Set<string>>(new Set());
  const [selectMode, setSelectMode] = useState(false);
  const [deleteTarget, setDeleteTarget] = useState<DefectResponse | null>(null);
  const [confirmBulkDelete, setConfirmBulkDelete] = useState(false);
  const [bulkDeleting, setBulkDeleting] = useState(false);
  const [form, setForm] = useState({
    title: '',
    description: '',
    severity: 'HIGH' as DefectSeverity,
    priority: 'HIGH' as TestPriority,
  });
  const [error, setError] = useState('');

  const load = async (targetPage = page) => {
    if (!projectId) return;
    setError('');
    try {
      const [res, mems] = await Promise.all([
        api.defects.list(projectId, {
          search: search || undefined,
          status: statusFilter || undefined,
          severity: severityFilter || undefined,
          page: targetPage,
        }),
        api.projects.members(projectId),
      ]);
      setDefects(res.content);
      setSelectedIds(new Set());
      setPage(res.page);
      setTotalPages(res.totalPages);
      setTotalElements(res.totalElements);
      setMembers(mems);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load defects');
    }
  };

  useEffect(() => {
    const timer = setTimeout(() => {
      load(0);
    }, 250);
    return () => clearTimeout(timer);
  }, [projectId, statusFilter, severityFilter, search]);

  const toggleSelect = (id: string) => {
    setSelectedIds((prev) => {
      const next = new Set(prev);
      if (next.has(id)) next.delete(id);
      else next.add(id);
      return next;
    });
  };

  const allSelected = defects.length > 0 && selectedIds.size === defects.length;
  const toggleSelectAll = () => {
    setSelectedIds(allSelected ? new Set() : new Set(defects.map((d) => d.id)));
  };

  const confirmDelete = async () => {
    if (!projectId || !deleteTarget) return;
    try {
      await api.defects.delete(projectId, deleteTarget.id);
      toast.success('Defect deleted', deleteTarget.defectKey);
      if (selected?.id === deleteTarget.id) setSelected(null);
      setDeleteTarget(null);
      await load(page);
    } catch (err) {
      toast.error('Failed to delete defect', err instanceof Error ? err.message : undefined);
      setDeleteTarget(null);
    }
  };

  const handleBulkDelete = async () => {
    if (!projectId || selectedIds.size === 0) return;
    setBulkDeleting(true);
    try {
      const res = await api.defects.bulkDelete(projectId, Array.from(selectedIds));
      toast.success(`Deleted ${res.deletedCount} defect(s)`);
      if (selected && selectedIds.has(selected.id)) setSelected(null);
      setConfirmBulkDelete(false);
      setSelectMode(false);
      await load(0);
    } catch (err) {
      toast.error('Bulk delete failed', err instanceof Error ? err.message : undefined);
    } finally {
      setBulkDeleting(false);
    }
  };

  const openDetail = async (d: DefectResponse) => {
    if (!projectId) return;
    setSelected(d);
    const [c, h] = await Promise.all([
      api.defects.comments(projectId, d.id),
      api.defects.history(projectId, d.id),
    ]);
    setComments(c);
    setHistory(h);
  };

  const handleAssign = async (assigneeId: string) => {
    if (!projectId || !selected) return;
    try {
      const updated = await api.defects.update(projectId, selected.id, {
        title: selected.title,
        description: selected.description,
        severity: selected.severity,
        priority: selected.priority,
        moduleId: selected.moduleId,
        assigneeId: assigneeId || undefined,
        version: selected.version,
      });
      toast.success('Assignee updated');
      await openDetail(updated);
      await load(page);
    } catch (err) {
      toast.error('Failed to assign defect', err instanceof Error ? err.message : undefined);
    }
  };

  const handleTransition = async (next: DefectStatus) => {
    if (!projectId || !selected) return;
    try {
      const updated = await api.defects.transition(projectId, selected.id, next);
      toast.success('Status updated', `${selected.defectKey} → ${formatLabel(next)}`);
      await openDetail(updated);
      await load(page);
    } catch (err) {
      toast.error('Transition failed', err instanceof Error ? err.message : undefined);
    }
  };

  const handleCreate = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!projectId) return;
    try {
      await api.defects.create(projectId, form);
      setOpenCreate(false);
      setForm({ title: '', description: '', severity: 'HIGH', priority: 'HIGH' });
      toast.success('Defect reported');
      await load(0);
    } catch (err) {
      toast.error('Failed to create defect', err instanceof Error ? err.message : undefined);
    }
  };

  const handleComment = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!projectId || !selected || !newComment.trim()) return;
    await api.defects.addComment(projectId, selected.id, newComment);
    setNewComment('');
    toast.success('Comment posted');
    await openDetail(selected);
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="font-display text-2xl font-bold text-tp-text">Defects</h1>
          <p className="mt-0.5 text-sm text-tp-muted">
            Track defects through enforced workflow transitions, comments, and immutable history
          </p>
        </div>
        <Button onClick={() => setOpenCreate(true)}>
          <Plus className="h-4 w-4" /> Report Defect
        </Button>
      </div>

      {error && <ErrorState message={error} onRetry={() => load(page)} />}

      <Card className="flex flex-wrap items-center gap-3 p-4">
        <div className="relative min-w-[200px] flex-1">
          <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-tp-dim" />
          <input
            className="input pl-9"
            placeholder="Search by defect key or title..."
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            onKeyDown={(e) => e.key === 'Enter' && load(0)}
          />
        </div>
        <Select
          className="w-44"
          ariaLabel="Filter by status"
          value={statusFilter}
          onChange={(v) => setStatusFilter(v as DefectStatus | '')}
          options={[
            { value: '', label: 'All statuses' },
            ...['OPEN', 'IN_PROGRESS', 'BLOCKED', 'RESOLVED', 'VERIFIED', 'CLOSED', 'REOPENED', 'WONT_FIX', 'DUPLICATE'].map((s) => ({
              value: s,
              label: formatLabel(s),
            })),
          ]}
        />
        <Select
          className="w-44"
          ariaLabel="Filter by severity"
          value={severityFilter}
          onChange={(v) => setSeverityFilter(v as DefectSeverity | '')}
          options={[
            { value: '', label: 'All severities' },
            ...['LOW', 'MEDIUM', 'HIGH', 'CRITICAL'].map((s) => ({
              value: s,
              label: formatLabel(s),
            })),
          ]}
        />
        {defects.length > 0 && (
          <Button
            variant="secondary"
            onClick={() => {
              if (selectMode) {
                setSelectMode(false);
                setSelectedIds(new Set());
              } else {
                setSelectMode(true);
              }
            }}
          >
            {selectMode ? 'Done' : 'Select'}
          </Button>
        )}
      </Card>

      <BulkActionBar
        count={selectedIds.size}
        label="defect"
        onClear={() => setSelectedIds(new Set())}
        onDelete={() => setConfirmBulkDelete(true)}
        deleting={bulkDeleting}
      />

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-5">
        <Card className="overflow-hidden lg:col-span-3">
          <div className="overflow-x-auto">
            <table className="min-w-full divide-y divide-tp-border/70 text-sm">
              <thead className="bg-tp-sidebar/80 text-left font-mono text-[11px] uppercase tracking-wider text-tp-dim">
                <tr>
                  {(selectMode || selectedIds.size > 0) && (
                    <th className="w-10 px-4 py-3">
                      <input
                        type="checkbox"
                        aria-label="Select all defects"
                        checked={allSelected}
                        onChange={toggleSelectAll}
                        className="h-4 w-4 rounded border-tp-border accent-tp-blue"
                      />
                    </th>
                  )}
                  <th className="px-4 py-3">Key</th>
                  <th className="px-4 py-3">Title</th>
                  <th className="px-4 py-3">Severity</th>
                  <th className="px-4 py-3">Status</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-tp-border/50">
                {defects.length === 0 ? (
                  <tr>
                    <td colSpan={5} className="p-6">
                      <EmptyState title="No defects reported" description="All clear — or adjust your active filters." />
                    </td>
                  </tr>
                ) : (
                  defects.map((d) => (
                    <tr
                      key={d.id}
                      onClick={() => openDetail(d)}
                      className={`cursor-pointer transition hover:bg-tp-elevated/50 ${
                        selected?.id === d.id ? 'bg-tp-blue/10' : ''
                      }`}
                    >
                      {(selectMode || selectedIds.size > 0) && (
                        <td className="px-4 py-3" onClick={(e) => e.stopPropagation()}>
                          <input
                            type="checkbox"
                            aria-label={`Select ${d.defectKey}`}
                            checked={selectedIds.has(d.id)}
                            onChange={() => toggleSelect(d.id)}
                            className="h-4 w-4 rounded border-tp-border accent-tp-blue"
                          />
                        </td>
                      )}
                      <td className="px-4 py-3 font-mono text-xs font-semibold text-tp-danger">{d.defectKey}</td>
                      <td className="px-4 py-3 font-medium text-tp-text">{d.title}</td>
                      <td className="px-4 py-3">
                        <PriorityIndicator value={d.severity} />
                      </td>
                      <td className="px-4 py-3">
                        <StatusBadge value={d.status} dot />
                      </td>
                    </tr>
                  ))
                )}
              </tbody>
            </table>
          </div>
          <Pagination page={page} totalPages={totalPages} totalElements={totalElements} onPageChange={(p) => load(p)} />
        </Card>

        <Card className="p-5 lg:col-span-2">
          {!selected ? (
            <EmptyState
              title="Select a defect"
              description="Inspect details, assign engineers, transition lifecycle states, and review history."
            />
          ) : (
            <div className="space-y-4">
              <div>
                <div className="flex items-center justify-between gap-2">
                  <span className="font-mono text-xs font-semibold text-tp-danger">{selected.defectKey}</span>
                  <div className="flex items-center gap-2">
                    <StatusBadge value={selected.status} dot />
                    <button
                      type="button"
                      title="Delete defect"
                      aria-label={`Delete ${selected.defectKey}`}
                      onClick={() => setDeleteTarget(selected)}
                      className="rounded-md p-1 text-tp-dim transition hover:bg-tp-danger/15 hover:text-tp-danger"
                    >
                      <Trash2 className="h-3.5 w-3.5" />
                    </button>
                  </div>
                </div>
                <h2 className="mt-1.5 font-display text-base font-semibold text-tp-text">{selected.title}</h2>
                <p className="mt-1 text-xs leading-relaxed text-tp-muted">{selected.description}</p>
                {selected.reopenCount > 0 && (
                  <p className="mt-1.5 font-mono text-[10px] text-tp-warning">
                    Reopened {selected.reopenCount} time{selected.reopenCount === 1 ? '' : 's'}
                  </p>
                )}
              </div>

              <div>
                <p className="mb-1.5 font-mono text-[10px] uppercase tracking-wider text-tp-dim">Assignee</p>
                <Select
                  size="sm"
                  ariaLabel="Assignee"
                  value={selected.assigneeId || ''}
                  onChange={(v) => handleAssign(v)}
                  options={[
                    { value: '', label: 'Unassigned' },
                    ...members.map((m) => ({
                      value: m.userId,
                      label: m.fullName,
                      sublabel: formatRole(m.projectRole),
                    })),
                  ]}
                />
              </div>

              <div>
                <p className="mb-1.5 font-mono text-[10px] uppercase tracking-wider text-tp-dim">Transition Status</p>
                <div className="flex flex-wrap gap-1.5">
                  {selected.allowedNextStates.map((next) => (
                    <Button key={next} variant="secondary" size="sm" onClick={() => handleTransition(next)}>
                      → {formatLabel(next)}
                    </Button>
                  ))}
                </div>
              </div>

              <div className="border-t border-tp-border/60 pt-3">
                <p className="mb-2 font-mono text-[10px] uppercase tracking-wider text-tp-dim">
                  Comments ({comments.length})
                </p>
                <ul className="mb-2.5 max-h-40 space-y-2 overflow-y-auto text-xs">
                  {comments.map((c) => (
                    <li key={c.id} className="rounded-lg border border-tp-border/70 bg-tp-sidebar/70 p-2.5">
                      <span className="font-semibold text-tp-text">{c.authorName}</span>
                      <p className="mt-0.5 text-tp-muted">{c.body}</p>
                    </li>
                  ))}
                </ul>
                <form onSubmit={handleComment} className="flex gap-2">
                  <input
                    className="input flex-1 !py-1.5 !text-xs"
                    placeholder="Add comment..."
                    value={newComment}
                    onChange={(e) => setNewComment(e.target.value)}
                  />
                  <Button type="submit" size="sm">
                    Post
                  </Button>
                </form>
              </div>

              <div className="border-t border-tp-border/60 pt-3">
                <p className="mb-2 font-mono text-[10px] uppercase tracking-wider text-tp-dim">Status History</p>
                <ul className="max-h-36 space-y-1.5 overflow-y-auto text-[11px] text-tp-muted">
                  {history.map((h) => (
                    <li key={h.id}>
                      <strong className="text-tp-text">{h.changedByName}</strong> {h.fieldName}:{' '}
                      <span className="font-mono text-tp-dim">{h.oldValue || '—'}</span> →{' '}
                      <span className="font-mono text-tp-blue">{h.newValue}</span>
                    </li>
                  ))}
                </ul>
              </div>

              {projectId && (
                <div className="border-t border-tp-border/60 pt-3">
                  <AttachmentsPanel projectId={projectId} entityType="DEFECT" entityId={selected.id} />
                </div>
              )}
            </div>
          )}
        </Card>
      </div>

      <Modal title="Report Defect" subtitle="Log a new defect with severity and priority" open={openCreate} onClose={() => setOpenCreate(false)}>
        <form onSubmit={handleCreate} className="space-y-4">
          <input className="input" placeholder="Defect title" required value={form.title} onChange={(e) => setForm({ ...form, title: e.target.value })} />
          <textarea className="input" rows={4} placeholder="Steps to reproduce and impact..." required value={form.description} onChange={(e) => setForm({ ...form, description: e.target.value })} />
          <div className="grid grid-cols-2 gap-3">
            <Select
              ariaLabel="Severity"
              value={form.severity}
              onChange={(severity) => setForm({ ...form, severity: severity as DefectSeverity })}
              options={['LOW', 'MEDIUM', 'HIGH', 'CRITICAL'].map((s) => ({
                value: s as DefectSeverity,
                label: formatLabel(s),
              }))}
            />
            <Select
              ariaLabel="Priority"
              value={form.priority}
              onChange={(priority) => setForm({ ...form, priority: priority as TestPriority })}
              options={['LOW', 'MEDIUM', 'HIGH', 'CRITICAL'].map((p) => ({
                value: p as TestPriority,
                label: formatLabel(p),
              }))}
            />
          </div>
          <div className="flex justify-end gap-2 pt-1">
            <Button type="button" variant="secondary" onClick={() => setOpenCreate(false)}>
              Cancel
            </Button>
            <Button type="submit">Create Defect</Button>
          </div>
        </form>
      </Modal>

      <ConfirmDialog
        open={deleteTarget !== null}
        title="Delete Defect"
        confirmLabel="Delete"
        danger
        description={
          <p>
            Permanently delete <span className="font-mono text-tp-danger">{deleteTarget?.defectKey}</span> (
            <strong className="text-tp-text">{deleteTarget?.title}</strong>) along with its comments and history?
          </p>
        }
        onConfirm={confirmDelete}
        onClose={() => setDeleteTarget(null)}
      />

      <ConfirmDialog
        open={confirmBulkDelete}
        title={`Delete ${selectedIds.size} Defect(s)`}
        confirmLabel="Delete Selected"
        danger
        description={
          <p>
            Permanently delete <strong className="text-tp-text">{selectedIds.size}</strong> selected defect(s) along with
            their comments and history?
          </p>
        }
        onConfirm={handleBulkDelete}
        onClose={() => setConfirmBulkDelete(false)}
      />
    </div>
  );
};
