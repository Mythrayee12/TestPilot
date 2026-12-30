import React, { useEffect, useState } from 'react';
import { useParams } from 'react-router-dom';
import { Archive, Copy, Eye, History, Pencil, Plus, Search, Trash2 } from 'lucide-react';
import { api } from '../api/client';
import type {
  ProjectModuleResponse,
  TestCaseDetail,
  TestCaseStatus,
  TestCaseSummary,
  TestCaseVersion,
  TestPriority,
  TestStep,
  TestType,
} from '../api/types';
import { Modal } from '../components/Modal';
import { StatusBadge } from '../components/StatusBadge';
import { AttachmentsPanel } from '../components/ui/AttachmentsPanel';
import { Button } from '../components/ui/Button';
import { Card } from '../components/ui/Card';
import { ConfirmDialog } from '../components/ui/ConfirmDialog';
import { EmptyState } from '../components/ui/EmptyState';
import { ErrorState } from '../components/ui/ErrorState';
import { Pagination } from '../components/ui/Pagination';
import { PriorityIndicator } from '../components/ui/PriorityIndicator';
import { Select } from '../components/ui/Select';
import { TableSkeleton } from '../components/ui/Skeleton';
import { useToast } from '../context/ToastContext';
import { formatLabel } from '../utils/format';

export const TestCasesPage: React.FC = () => {
  const { projectId } = useParams<{ projectId: string }>();
  const toast = useToast();

  const [cases, setCases] = useState<TestCaseSummary[]>([]);
  const [modules, setModules] = useState<ProjectModuleResponse[]>([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState<TestCaseStatus | ''>('');
  const [priorityFilter, setPriorityFilter] = useState<TestPriority | ''>('');
  const [loading, setLoading] = useState(true);

  const [openCreate, setOpenCreate] = useState(false);
  const [editingId, setEditingId] = useState<string | null>(null);
  const [editingVersion, setEditingVersion] = useState<number | undefined>(undefined);
  const [editingCaseKey, setEditingCaseKey] = useState('');
  const [detailCase, setDetailCase] = useState<TestCaseDetail | null>(null);
  const [archiveTarget, setArchiveTarget] = useState<TestCaseSummary | null>(null);
  const [versions, setVersions] = useState<TestCaseVersion[] | null>(null);
  const [versionTitle, setVersionTitle] = useState('');
  const [error, setError] = useState('');
  const [saving, setSaving] = useState(false);

  const [form, setForm] = useState({
    title: '',
    moduleId: '',
    description: '',
    preconditions: '',
    priority: 'MEDIUM' as TestPriority,
    testType: 'FUNCTIONAL' as TestType,
    changeSummary: '',
    steps: [{ action: '', expectedResult: '', testData: '' }] as TestStep[],
  });

  const load = async (targetPage = page) => {
    if (!projectId) return;
    setLoading(true);
    setError('');
    try {
      const [c, mods] = await Promise.all([
        api.testCases.list(projectId, {
          search,
          status: statusFilter || undefined,
          priority: priorityFilter || undefined,
          page: targetPage,
          size: 20,
        }),
        api.projects.modules(projectId),
      ]);
      setCases(c.content);
      setPage(c.page);
      setTotalPages(c.totalPages);
      setTotalElements(c.totalElements);
      setModules(mods);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load test cases');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load(0);
  }, [projectId, statusFilter, priorityFilter]);

  const resetForm = () => {
    setEditingId(null);
    setEditingVersion(undefined);
    setEditingCaseKey('');
    setForm({
      title: '',
      moduleId: '',
      description: '',
      preconditions: '',
      priority: 'MEDIUM',
      testType: 'FUNCTIONAL',
      changeSummary: '',
      steps: [{ action: '', expectedResult: '', testData: '' }],
    });
  };

  const openEditModal = async (tc: TestCaseSummary) => {
    if (!projectId) return;
    try {
      const detail = await api.testCases.get(projectId, tc.id);
      setEditingId(detail.id);
      setEditingVersion(detail.version);
      setEditingCaseKey(detail.caseKey);
      setForm({
        title: detail.title,
        moduleId: detail.moduleId || '',
        description: detail.description || '',
        preconditions: detail.preconditions || '',
        priority: detail.priority,
        testType: detail.testType,
        changeSummary: '',
        steps:
          detail.steps.length > 0
            ? detail.steps.map((s) => ({
                action: s.action,
                expectedResult: s.expectedResult,
                testData: s.testData || '',
              }))
            : [{ action: '', expectedResult: '', testData: '' }],
      });
      setOpenCreate(true);
    } catch (err) {
      toast.error('Failed to load test case', err instanceof Error ? err.message : undefined);
    }
  };

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!projectId) return;
    setSaving(true);
    setError('');
    try {
      const validSteps = form.steps.filter((s) => s.action.trim() && s.expectedResult.trim());
      if (editingId) {
        await api.testCases.update(projectId, editingId, {
          title: form.title,
          moduleId: form.moduleId || undefined,
          description: form.description || undefined,
          preconditions: form.preconditions || undefined,
          priority: form.priority,
          testType: form.testType,
          changeSummary: form.changeSummary || 'Updated via TestPilot UI',
          version: editingVersion,
          steps: validSteps,
        });
        toast.success('New version saved', editingCaseKey);
      } else {
        await api.testCases.create(projectId, {
          title: form.title,
          moduleId: form.moduleId || undefined,
          description: form.description || undefined,
          preconditions: form.preconditions || undefined,
          priority: form.priority,
          testType: form.testType,
          steps: validSteps,
        });
        toast.success('Test case created');
      }
      setOpenCreate(false);
      resetForm();
      await load(0);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to save test case');
    } finally {
      setSaving(false);
    }
  };

  const viewDetails = async (tc: TestCaseSummary) => {
    if (!projectId) return;
    try {
      setDetailCase(await api.testCases.get(projectId, tc.id));
    } catch (err) {
      toast.error('Could not load details', err instanceof Error ? err.message : undefined);
    }
  };

  const viewHistory = async (tc: TestCaseSummary) => {
    if (!projectId) return;
    const list = await api.testCases.versions(projectId, tc.id);
    setVersionTitle(`${tc.caseKey} — ${tc.title}`);
    setVersions(list);
  };

  const confirmArchive = async () => {
    if (!projectId || !archiveTarget) return;
    try {
      await api.testCases.archive(projectId, archiveTarget.id);
      toast.info('Test case archived', archiveTarget.caseKey);
      setArchiveTarget(null);
      await load(page);
    } catch (err) {
      toast.error('Failed to archive', err instanceof Error ? err.message : undefined);
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="font-display text-2xl font-bold text-tp-text">Test Cases</h1>
          <p className="mt-0.5 text-sm text-tp-muted">
            Author structured test steps, immutable version history, and reusable scenarios
          </p>
        </div>
        <Button
          onClick={() => {
            resetForm();
            setOpenCreate(true);
          }}
        >
          <Plus className="h-4 w-4" /> New Test Case
        </Button>
      </div>

      {error && <ErrorState message={error} onRetry={() => load(page)} />}

      <Card className="flex flex-wrap items-center gap-3 p-4">
        <div className="relative min-w-[220px] flex-1">
          <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-tp-dim" />
          <input
            className="input pl-9"
            placeholder="Search by key or title..."
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            onKeyDown={(e) => e.key === 'Enter' && load(0)}
          />
        </div>
        <Select
          className="w-40"
          ariaLabel="Filter by status"
          value={statusFilter}
          onChange={(v) => setStatusFilter(v as TestCaseStatus | '')}
          options={[
            { value: '', label: 'All statuses' },
            { value: 'ACTIVE', label: 'Active' },
            { value: 'DRAFT', label: 'Draft' },
            { value: 'ARCHIVED', label: 'Archived' },
          ]}
        />
        <Select
          className="w-40"
          ariaLabel="Filter by priority"
          value={priorityFilter}
          onChange={(v) => setPriorityFilter(v as TestPriority | '')}
          options={[
            { value: '', label: 'All priorities' },
            ...['LOW', 'MEDIUM', 'HIGH', 'CRITICAL'].map((p) => ({
              value: p,
              label: formatLabel(p),
            })),
          ]}
        />
        <Button variant="secondary" onClick={() => load(0)}>
          Filter
        </Button>
      </Card>

      {loading ? (
        <Card className="overflow-hidden">
          <TableSkeleton rows={6} cols={7} />
        </Card>
      ) : cases.length === 0 ? (
        <EmptyState
          title="No test cases found"
          description="Create your first test case with ordered steps and expected results."
          action={
            <Button
              onClick={() => {
                resetForm();
                setOpenCreate(true);
              }}
            >
              <Plus className="h-4 w-4" /> New Test Case
            </Button>
          }
        />
      ) : (
        <Card className="overflow-hidden">
          <div className="overflow-x-auto">
            <table className="min-w-full divide-y divide-tp-border/70 text-sm">
              <thead className="bg-tp-sidebar/80 text-left font-mono text-[11px] uppercase tracking-wider text-tp-dim">
                <tr>
                  <th className="px-4 py-3">Key</th>
                  <th className="px-4 py-3">Title</th>
                  <th className="px-4 py-3">Module</th>
                  <th className="px-4 py-3">Priority</th>
                  <th className="px-4 py-3">Type</th>
                  <th className="px-4 py-3">Ver</th>
                  <th className="px-4 py-3">Status</th>
                  <th className="px-4 py-3 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-tp-border/50">
                {cases.map((tc) => (
                  <tr key={tc.id} className="transition hover:bg-tp-elevated/45">
                    <td className="px-4 py-3 font-mono text-xs font-semibold text-tp-blue">{tc.caseKey}</td>
                    <td className="px-4 py-3 font-medium text-tp-text">{tc.title}</td>
                    <td className="px-4 py-3 text-xs text-tp-dim">{tc.moduleName || '—'}</td>
                    <td className="px-4 py-3">
                      <PriorityIndicator value={tc.priority} />
                    </td>
                    <td className="px-4 py-3 text-xs text-tp-muted">{formatLabel(tc.testType)}</td>
                    <td className="px-4 py-3 font-mono text-xs text-tp-dim">v{tc.currentVersion}</td>
                    <td className="px-4 py-3">
                      <StatusBadge value={tc.status} dot />
                    </td>
                    <td className="px-4 py-3">
                      <div className="flex justify-end gap-1">
                        <button type="button" title="View Details" onClick={() => viewDetails(tc)} className="rounded-md p-1.5 text-tp-dim transition hover:bg-tp-elevated hover:text-tp-text">
                          <Eye className="h-4 w-4" />
                        </button>
                        {tc.status !== 'ARCHIVED' && (
                          <button type="button" title="Edit Test Case" onClick={() => openEditModal(tc)} className="rounded-md p-1.5 text-tp-dim transition hover:bg-tp-blue/15 hover:text-tp-blue">
                            <Pencil className="h-4 w-4" />
                          </button>
                        )}
                        <button type="button" title="Version History" onClick={() => viewHistory(tc)} className="rounded-md p-1.5 text-tp-dim transition hover:bg-tp-elevated hover:text-tp-violet">
                          <History className="h-4 w-4" />
                        </button>
                        <button
                          type="button"
                          title="Duplicate"
                          onClick={() =>
                            projectId &&
                            api.testCases.duplicate(projectId, tc.id).then(() => {
                              toast.success('Test case duplicated');
                              load(0);
                            })
                          }
                          className="rounded-md p-1.5 text-tp-dim transition hover:bg-tp-elevated hover:text-tp-text"
                        >
                          <Copy className="h-4 w-4" />
                        </button>
                        {tc.status !== 'ARCHIVED' && (
                          <button
                            type="button"
                            title="Archive"
                            onClick={() => setArchiveTarget(tc)}
                            className="rounded-md p-1.5 text-tp-dim transition hover:bg-tp-danger/15 hover:text-tp-danger"
                          >
                            <Archive className="h-4 w-4" />
                          </button>
                        )}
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

      {/* Details Modal */}
      <Modal
        title={detailCase ? `${detailCase.caseKey} — ${detailCase.title}` : 'Test Case Details'}
        open={detailCase !== null}
        onClose={() => setDetailCase(null)}
        wide
      >
        {detailCase && (
          <div className="space-y-4 text-sm">
            <div className="flex flex-wrap items-center gap-3">
              <StatusBadge value={detailCase.status} dot />
              <PriorityIndicator value={detailCase.priority} />
              <span className="font-mono text-xs text-tp-dim">
                {formatLabel(detailCase.testType)} · v{detailCase.currentVersion}
              </span>
              {detailCase.moduleName && (
                <span className="rounded border border-tp-border bg-tp-sidebar px-2 py-0.5 text-xs text-tp-muted">
                  {detailCase.moduleName}
                </span>
              )}
            </div>
            {detailCase.description && <p className="text-tp-muted">{detailCase.description}</p>}
            {detailCase.preconditions && (
              <div className="rounded-lg border border-tp-border bg-tp-sidebar/70 p-3 text-xs">
                <p className="font-mono uppercase tracking-wider text-tp-dim">Preconditions</p>
                <p className="mt-1 text-tp-text">{detailCase.preconditions}</p>
              </div>
            )}
            <div>
              <p className="mb-2 font-mono text-[11px] uppercase tracking-wider text-tp-dim">
                Steps ({detailCase.steps.length})
              </p>
              <ol className="space-y-2">
                {detailCase.steps.map((s) => (
                  <li key={s.stepNumber} className="grid grid-cols-1 gap-2 rounded-lg border border-tp-border bg-tp-sidebar/60 p-3 text-xs sm:grid-cols-2">
                    <div>
                      <span className="font-mono font-semibold text-tp-blue">#{s.stepNumber}</span>{' '}
                      <span className="text-tp-text">{s.action}</span>
                    </div>
                    <div className="text-tp-success">→ {s.expectedResult}</div>
                  </li>
                ))}
              </ol>
            </div>
            {projectId && (
              <div className="border-t border-tp-border/70 pt-4">
                <AttachmentsPanel projectId={projectId} entityType="TEST_CASE" entityId={detailCase.id} />
              </div>
            )}
          </div>
        )}
      </Modal>

      {/* Create / Edit Modal */}
      <Modal
        title={editingId ? `Edit ${editingCaseKey}` : 'Create Test Case'}
        subtitle={editingId ? 'Saving creates a new immutable version snapshot' : 'Define clear steps and expected results'}
        open={openCreate}
        onClose={() => {
          setOpenCreate(false);
          resetForm();
        }}
        wide
      >
        <form onSubmit={handleSave} className="space-y-4">
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <div className="sm:col-span-2">
              <label className="mb-1.5 block text-xs font-medium text-tp-muted">Title</label>
              <input className="input" required value={form.title} onChange={(e) => setForm({ ...form, title: e.target.value })} />
            </div>
            <div>
              <label className="mb-1.5 block text-xs font-medium text-tp-muted">Module</label>
              <Select
                ariaLabel="Module"
                value={form.moduleId}
                onChange={(moduleId) => setForm({ ...form, moduleId })}
                options={[
                  { value: '', label: 'None' },
                  ...modules.map((m) => ({ value: m.id, label: m.name })),
                ]}
              />
            </div>
            <div className="grid grid-cols-2 gap-2">
              <div>
                <label className="mb-1.5 block text-xs font-medium text-tp-muted">Priority</label>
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
              <div>
                <label className="mb-1.5 block text-xs font-medium text-tp-muted">Type</label>
                <Select
                  ariaLabel="Type"
                  value={form.testType}
                  onChange={(testType) => setForm({ ...form, testType: testType as TestType })}
                  options={['FUNCTIONAL', 'REGRESSION', 'SMOKE', 'INTEGRATION', 'E2E', 'SECURITY', 'PERFORMANCE'].map((t) => ({
                    value: t as TestType,
                    label: formatLabel(t),
                  }))}
                />
              </div>
            </div>
            <div className="sm:col-span-2">
              <label className="mb-1.5 block text-xs font-medium text-tp-muted">Description</label>
              <textarea className="input" rows={2} value={form.description} onChange={(e) => setForm({ ...form, description: e.target.value })} />
            </div>
          </div>

          <div className="space-y-2">
            <div className="flex items-center justify-between">
              <label className="text-xs font-medium text-tp-muted">Test Steps</label>
              <button
                type="button"
                className="text-xs font-medium text-tp-blue hover:underline"
                onClick={() => setForm({ ...form, steps: [...form.steps, { action: '', expectedResult: '', testData: '' }] })}
              >
                + Add step
              </button>
            </div>
            {form.steps.map((s, idx) => (
              <div key={idx} className="grid grid-cols-1 gap-2 rounded-lg border border-tp-border bg-tp-sidebar/60 p-3 sm:grid-cols-12">
                <input
                  className="input sm:col-span-5"
                  placeholder={`Step ${idx + 1} action`}
                  value={s.action}
                  onChange={(e) => {
                    const next = [...form.steps];
                    next[idx] = { ...s, action: e.target.value };
                    setForm({ ...form, steps: next });
                  }}
                />
                <input
                  className="input sm:col-span-6"
                  placeholder="Expected result"
                  value={s.expectedResult}
                  onChange={(e) => {
                    const next = [...form.steps];
                    next[idx] = { ...s, expectedResult: e.target.value };
                    setForm({ ...form, steps: next });
                  }}
                />
                <button
                  type="button"
                  className="flex items-center justify-center rounded-lg text-tp-dim transition hover:bg-tp-danger/10 hover:text-tp-danger sm:col-span-1"
                  onClick={() => setForm({ ...form, steps: form.steps.filter((_, i) => i !== idx) })}
                  aria-label="Remove step"
                >
                  <Trash2 className="h-4 w-4" />
                </button>
              </div>
            ))}
          </div>

          {editingId && (
            <div>
              <label className="mb-1.5 block text-xs font-medium text-tp-muted">Change summary</label>
              <input
                className="input"
                placeholder="e.g. Added negative validation step"
                value={form.changeSummary}
                onChange={(e) => setForm({ ...form, changeSummary: e.target.value })}
              />
            </div>
          )}

          <div className="flex justify-end gap-2 pt-2">
            <Button
              type="button"
              variant="secondary"
              onClick={() => {
                setOpenCreate(false);
                resetForm();
              }}
            >
              Cancel
            </Button>
            <Button type="submit" loading={saving}>
              {editingId ? 'Save New Version' : 'Create Test Case'}
            </Button>
          </div>
        </form>
      </Modal>

      <Modal title={`Version History — ${versionTitle}`} open={versions !== null} onClose={() => setVersions(null)} wide>
        <div className="space-y-2.5">
          {versions?.map((v) => (
            <div key={v.id} className="rounded-lg border border-tp-border bg-tp-sidebar/70 p-3.5 text-xs">
              <div className="flex items-center justify-between gap-2">
                <span className="rounded border border-tp-violet/30 bg-tp-violet/10 px-2 py-0.5 font-mono font-semibold text-tp-violet">
                  v{v.versionNumber}
                </span>
                <span className="font-mono text-[10px] text-tp-dim">{new Date(v.createdAt).toLocaleString()}</span>
              </div>
              <p className="mt-2 text-tp-text">{v.changeSummary || 'Updated test case'}</p>
            </div>
          ))}
        </div>
      </Modal>

      <ConfirmDialog
        open={archiveTarget !== null}
        title="Archive Test Case"
        confirmLabel="Archive"
        danger={false}
        description={
          <p>
            Archive <span className="font-mono text-tp-blue">{archiveTarget?.caseKey}</span> (
            <strong className="text-tp-text">{archiveTarget?.title}</strong>)? Historical executions remain preserved,
            but it can no longer be executed in new cycles.
          </p>
        }
        onConfirm={confirmArchive}
        onClose={() => setArchiveTarget(null)}
      />
    </div>
  );
};
