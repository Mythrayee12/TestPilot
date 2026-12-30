import React, { useEffect, useState } from 'react';
import { useParams } from 'react-router-dom';
import { Archive, ArrowDown, ArrowUp, Plus, Trash2, User as UserIcon } from 'lucide-react';
import { api } from '../api/client';
import type { TestCaseSummary, TestSuiteDetail, TestSuiteSummary } from '../api/types';
import { StatusBadge } from '../components/StatusBadge';
import { BulkActionBar } from '../components/ui/BulkActionBar';
import { Button } from '../components/ui/Button';
import { Card } from '../components/ui/Card';
import { ConfirmDialog } from '../components/ui/ConfirmDialog';
import { EmptyState } from '../components/ui/EmptyState';
import { ErrorState } from '../components/ui/ErrorState';
import { PriorityIndicator } from '../components/ui/PriorityIndicator';
import { Select } from '../components/ui/Select';
import { useToast } from '../context/ToastContext';

export const TestSuitesPage: React.FC = () => {
  const { projectId } = useParams<{ projectId: string }>();
  const toast = useToast();

  const [suites, setSuites] = useState<TestSuiteSummary[]>([]);
  const [selected, setSelected] = useState<TestSuiteDetail | null>(null);
  const [allCases, setAllCases] = useState<TestCaseSummary[]>([]);
  const [name, setName] = useState('');
  const [caseToAdd, setCaseToAdd] = useState('');
  const [archiveTarget, setArchiveTarget] = useState<TestSuiteDetail | null>(null);
  const [deleteTarget, setDeleteTarget] = useState<TestSuiteDetail | null>(null);
  const [selectedIds, setSelectedIds] = useState<Set<string>>(new Set());
  const [selectMode, setSelectMode] = useState(false);
  const [confirmBulkDelete, setConfirmBulkDelete] = useState(false);
  const [bulkDeleting, setBulkDeleting] = useState(false);
  const [error, setError] = useState('');

  const load = async (keepId?: string) => {
    if (!projectId) return;
    setError('');
    try {
      const [s, c] = await Promise.all([
        api.suites.list(projectId),
        api.testCases.list(projectId, { status: 'ACTIVE', size: 100 }),
      ]);
      setSuites(s.content);
      setSelectedIds(new Set());
      setAllCases(c.content);
      const targetId = keepId || selected?.id || s.content[0]?.id;
      if (targetId) {
        setSelected(await api.suites.get(projectId, targetId));
      } else {
        setSelected(null);
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load suites');
    }
  };

  useEffect(() => {
    load();
  }, [projectId]);

  const handleCreate = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!projectId || !name.trim()) return;
    try {
      const created = await api.suites.create(projectId, { name });
      setName('');
      toast.success('Test suite created', created.name);
      await load(created.id);
    } catch (err) {
      toast.error('Could not create suite', err instanceof Error ? err.message : undefined);
    }
  };

  const move = async (idx: number, dir: -1 | 1) => {
    if (!projectId || !selected) return;
    const ids = selected.testCases.map((c) => c.testCaseId);
    const target = idx + dir;
    if (target < 0 || target >= ids.length) return;
    [ids[idx], ids[target]] = [ids[target], ids[idx]];
    setSelected(await api.suites.reorder(projectId, selected.id, ids));
  };

  const toggleSelect = (id: string) => {
    setSelectedIds((prev) => {
      const next = new Set(prev);
      if (next.has(id)) next.delete(id);
      else next.add(id);
      return next;
    });
  };

  const allSelected = suites.length > 0 && selectedIds.size === suites.length;
  const toggleSelectAll = () => {
    setSelectedIds(allSelected ? new Set() : new Set(suites.map((s) => s.id)));
  };

  const handleDelete = async () => {
    if (!projectId || !deleteTarget) return;
    try {
      await api.suites.delete(projectId, deleteTarget.id);
      toast.success('Suite deleted', deleteTarget.name);
      if (selected?.id === deleteTarget.id) setSelected(null);
      setDeleteTarget(null);
      await load();
    } catch (err) {
      toast.error('Cannot delete suite', err instanceof Error ? err.message : undefined);
      setDeleteTarget(null);
    }
  };

  const handleBulkDelete = async () => {
    if (!projectId || selectedIds.size === 0) return;
    setBulkDeleting(true);
    try {
      const res = await api.suites.bulkDelete(projectId, Array.from(selectedIds));
      if (res.deletedCount > 0) {
        toast.success(
          `Deleted ${res.deletedCount} suite(s)`,
          res.skippedCount > 0 ? `Skipped ${res.skippedCount} linked to test cycles` : undefined,
        );
      } else {
        toast.error('No suites deleted', res.skippedReasons[0] || 'Selected suites are linked to test cycles.');
      }
      if (selected && selectedIds.has(selected.id)) setSelected(null);
      setConfirmBulkDelete(false);
      setSelectMode(false);
      await load();
    } catch (err) {
      toast.error('Bulk delete failed', err instanceof Error ? err.message : undefined);
    } finally {
      setBulkDeleting(false);
    }
  };

  const handleArchive = async () => {
    if (!projectId || !archiveTarget) return;
    try {
      await api.suites.archive(projectId, archiveTarget.id);
      toast.info('Suite archived', archiveTarget.name);
      setArchiveTarget(null);
      await load(archiveTarget.id);
    } catch (err) {
      toast.error('Failed to archive suite', err instanceof Error ? err.message : undefined);
    }
  };

  return (
    <div className="space-y-6">
      <div>
        <h1 className="font-display text-2xl font-bold text-tp-text">Test Suites</h1>
        <p className="mt-0.5 text-sm text-tp-muted">Organize test case membership, ordering, and suite assignments</p>
      </div>

      {error && <ErrorState message={error} onRetry={() => load()} />}

      <BulkActionBar
        count={selectedIds.size}
        label="suite"
        onClear={() => setSelectedIds(new Set())}
        onDelete={() => setConfirmBulkDelete(true)}
        deleting={bulkDeleting}
      />

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-3">
        <Card className="space-y-4 p-4">
          <form onSubmit={handleCreate} className="flex gap-2">
            <input
              className="input flex-1"
              placeholder="New suite name..."
              value={name}
              onChange={(e) => setName(e.target.value)}
            />
            <Button type="submit" className="!px-3" aria-label="Create suite">
              <Plus className="h-4 w-4" />
            </Button>
          </form>

          {suites.length > 0 && (
            <div className="flex items-center justify-between px-1">
              {selectMode || selectedIds.size > 0 ? (
                <label className="flex cursor-pointer items-center gap-2 text-xs text-tp-muted">
                  <input
                    type="checkbox"
                    checked={allSelected}
                    onChange={toggleSelectAll}
                    className="h-3.5 w-3.5 rounded border-tp-border accent-tp-blue"
                  />
                  Select all ({suites.length})
                </label>
              ) : (
                <span className="text-xs text-tp-dim">{suites.length} suite(s)</span>
              )}
              <button
                type="button"
                onClick={() => {
                  if (selectMode) {
                    setSelectMode(false);
                    setSelectedIds(new Set());
                  } else {
                    setSelectMode(true);
                  }
                }}
                className="text-xs font-medium text-tp-blue hover:underline"
              >
                {selectMode ? 'Done' : 'Select'}
              </button>
            </div>
          )}

          {suites.length === 0 ? (
            <p className="py-6 text-center text-xs text-tp-dim">No test suites yet.</p>
          ) : (
            <ul className="space-y-2">
              {suites.map((s) => (
                <li key={s.id} className="flex items-center gap-2">
                  {(selectMode || selectedIds.size > 0) && (
                    <input
                      type="checkbox"
                      aria-label={`Select ${s.name}`}
                      checked={selectedIds.has(s.id)}
                      onChange={() => toggleSelect(s.id)}
                      className="h-4 w-4 shrink-0 rounded border-tp-border accent-tp-blue"
                    />
                  )}
                  <button
                    type="button"
                    onClick={() => projectId && api.suites.get(projectId, s.id).then(setSelected)}
                    className={`min-w-0 flex-1 rounded-lg border p-3 text-left transition ${
                      selected?.id === s.id
                        ? 'border-tp-blue/50 bg-tp-blue/10'
                        : 'border-tp-border bg-tp-sidebar/60 hover:border-tp-border-strong hover:bg-tp-elevated/60'
                    }`}
                  >
                    <div className="flex items-center justify-between gap-2">
                      <span className="truncate font-medium text-tp-text">{s.name}</span>
                      <StatusBadge value={s.status} dot />
                    </div>
                    <div className="mt-1.5 flex items-center justify-between text-[11px] text-tp-dim">
                      <span className="font-mono">{s.testCaseCount} cases</span>
                      {s.assigneeName && (
                        <span className="inline-flex items-center gap-1 truncate">
                          <UserIcon className="h-3 w-3" /> {s.assigneeName}
                        </span>
                      )}
                    </div>
                  </button>
                </li>
              ))}
            </ul>
          )}
        </Card>

        <Card className="p-5 lg:col-span-2">
          {!selected ? (
            <EmptyState
              title="Select or create a suite"
              description="Group related test cases together and order them for structured execution."
            />
          ) : (
            <div className="space-y-4">
              <div className="flex flex-wrap items-start justify-between gap-3 border-b border-tp-border/60 pb-4">
                <div>
                  <div className="flex items-center gap-2.5">
                    <h2 className="font-display text-lg font-semibold text-tp-text">{selected.name}</h2>
                    <StatusBadge value={selected.status} dot />
                  </div>
                  {selected.assigneeName && (
                    <p className="mt-1 text-xs text-tp-dim">Assigned to {selected.assigneeName}</p>
                  )}
                </div>
                <div className="flex items-center gap-2">
                  {selected.status === 'ACTIVE' && (
                    <Button variant="secondary" size="sm" onClick={() => setArchiveTarget(selected)}>
                      <Archive className="h-3.5 w-3.5" /> Archive
                    </Button>
                  )}
                  <Button variant="danger" size="sm" onClick={() => setDeleteTarget(selected)}>
                    <Trash2 className="h-3.5 w-3.5" /> Delete
                  </Button>
                </div>
              </div>

              {selected.status === 'ACTIVE' && (
                <div className="flex flex-wrap gap-2">
                  <Select
                    className="min-w-[200px] flex-1"
                    ariaLabel="Select active test case to add"
                    placeholder="Select active test case to add..."
                    value={caseToAdd}
                    onChange={setCaseToAdd}
                    options={allCases
                      .filter((c) => !selected.testCases.some((sc) => sc.testCaseId === c.id))
                      .map((c) => ({
                        value: c.id,
                        label: c.title,
                        sublabel: c.caseKey,
                      }))}
                  />
                  <Button
                    disabled={!caseToAdd}
                    onClick={() =>
                      projectId &&
                      api.suites.addCase(projectId, selected.id, caseToAdd).then((res) => {
                        setSelected(res);
                        setCaseToAdd('');
                        toast.success('Case added to suite');
                      })
                    }
                  >
                    Add Case
                  </Button>
                </div>
              )}

              {selected.testCases.length === 0 ? (
                <p className="py-8 text-center text-xs text-tp-dim">No test cases in this suite yet.</p>
              ) : (
                <ul className="divide-y divide-tp-border/60 text-sm">
                  {selected.testCases.map((tc, idx) => (
                    <li key={tc.testCaseId} className="flex flex-wrap items-center justify-between gap-3 py-3">
                      <div className="flex min-w-0 items-center gap-3">
                        <span className="font-mono text-[11px] text-tp-dim">{String(idx + 1).padStart(2, '0')}</span>
                        <div className="min-w-0">
                          <p className="truncate font-medium text-tp-text">
                            <span className="mr-2 font-mono text-xs font-semibold text-tp-blue">{tc.caseKey}</span>
                            {tc.title}
                          </p>
                          <div className="mt-1 flex items-center gap-3">
                            <PriorityIndicator value={tc.priority} />
                            {tc.moduleName && <span className="text-[11px] text-tp-dim">{tc.moduleName}</span>}
                          </div>
                        </div>
                      </div>
                      <div className="flex items-center gap-1">
                        <button
                          type="button"
                          onClick={() => move(idx, -1)}
                          disabled={idx === 0}
                          className="rounded-md p-1.5 text-tp-dim transition hover:bg-tp-elevated hover:text-tp-text disabled:opacity-30"
                          aria-label="Move up"
                        >
                          <ArrowUp className="h-4 w-4" />
                        </button>
                        <button
                          type="button"
                          onClick={() => move(idx, 1)}
                          disabled={idx === selected.testCases.length - 1}
                          className="rounded-md p-1.5 text-tp-dim transition hover:bg-tp-elevated hover:text-tp-text disabled:opacity-30"
                          aria-label="Move down"
                        >
                          <ArrowDown className="h-4 w-4" />
                        </button>
                        <button
                          type="button"
                          onClick={() =>
                            projectId &&
                            api.suites.removeCase(projectId, selected.id, tc.testCaseId).then((res) => {
                              setSelected(res);
                              toast.info('Case removed from suite');
                            })
                          }
                          className="rounded-md p-1.5 text-tp-dim transition hover:bg-tp-danger/15 hover:text-tp-danger"
                          aria-label="Remove"
                        >
                          <Trash2 className="h-4 w-4" />
                        </button>
                      </div>
                    </li>
                  ))}
                </ul>
              )}
            </div>
          )}
        </Card>
      </div>

      <ConfirmDialog
        open={archiveTarget !== null}
        title="Archive Test Suite"
        confirmLabel="Archive Suite"
        danger={false}
        description={
          <p>
            Archive <strong className="text-tp-text">{archiveTarget?.name}</strong>? Historical cycles referencing this
            suite remain intact.
          </p>
        }
        onConfirm={handleArchive}
        onClose={() => setArchiveTarget(null)}
      />

      <ConfirmDialog
        open={deleteTarget !== null}
        title="Delete Test Suite"
        confirmLabel="Delete"
        danger
        description={
          <p>
            Permanently delete <strong className="text-tp-text">{deleteTarget?.name}</strong>? Suites linked to test
            cycles cannot be deleted and should be archived instead.
          </p>
        }
        onConfirm={handleDelete}
        onClose={() => setDeleteTarget(null)}
      />

      <ConfirmDialog
        open={confirmBulkDelete}
        title={`Delete ${selectedIds.size} Test Suite(s)`}
        confirmLabel="Delete Selected"
        danger
        description={
          <p>
            Permanently delete <strong className="text-tp-text">{selectedIds.size}</strong> selected suite(s)? Any suite
            linked to a test cycle will be skipped automatically.
          </p>
        }
        onConfirm={handleBulkDelete}
        onClose={() => setConfirmBulkDelete(false)}
      />
    </div>
  );
};
