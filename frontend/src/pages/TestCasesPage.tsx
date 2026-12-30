import React, { useEffect, useState } from 'react';
import { useParams } from 'react-router-dom';
import { Archive, Copy, Download, MoreHorizontal, Pencil, Plus, Search, Trash2 } from 'lucide-react';
import { api } from '../api/client';
import type {
  ProjectModuleResponse,
  TestCaseDetail,
  TestCaseStatus,
  TestCaseSummary,
  TestPriority,
  TestStep,
  TestType,
} from '../api/types';
import { Modal } from '../components/Modal';
import { OpenApiGeneratorModal } from '../components/OpenApiGeneratorModal';
import {
  TestCaseDetailDrawer,
  httpMethodBadgeClass,
  parseHttpMethodTitle,
} from '../components/TestCaseDetailDrawer';
import { StatusBadge } from '../components/StatusBadge';
import { BulkActionBar } from '../components/ui/BulkActionBar';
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
import { downloadTextFile, generatePlaywrightSpec } from '../utils/playwrightExport';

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
  const [typeFilter, setTypeFilter] = useState<TestType | ''>('');
  const [moduleFilter, setModuleFilter] = useState<string>('');
  const [loading, setLoading] = useState(true);

  const [openCreate, setOpenCreate] = useState(false);
  const [openGenerator, setOpenGenerator] = useState(false);
  const [editingId, setEditingId] = useState<string | null>(null);
  const [editingVersion, setEditingVersion] = useState<number | undefined>(undefined);
  const [editingCaseKey, setEditingCaseKey] = useState('');
  const [detailCase, setDetailCase] = useState<TestCaseDetail | null>(null);
  const [archiveTarget, setArchiveTarget] = useState<TestCaseSummary | null>(null);
  const [deleteTarget, setDeleteTarget] = useState<TestCaseSummary | null>(null);
  const [selectedIds, setSelectedIds] = useState<Set<string>>(new Set());
  const [selectMode, setSelectMode] = useState(false);
  const [confirmBulkDelete, setConfirmBulkDelete] = useState(false);
  const [bulkDeleting, setBulkDeleting] = useState(false);
  const [openMenuId, setOpenMenuId] = useState<string | null>(null);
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
          testType: typeFilter || undefined,
          moduleId: moduleFilter || undefined,
          page: targetPage,
          size: 20,
        }),
        api.projects.modules(projectId),
      ]);
      setCases(c.content);
      setSelectedIds(new Set());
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
    const timer = setTimeout(() => {
      load(0);
    }, 250);
    return () => clearTimeout(timer);
  }, [projectId, statusFilter, priorityFilter, typeFilter, moduleFilter, search]);

  useEffect(() => {
    if (!openMenuId) return;
    const close = () => setOpenMenuId(null);
    window.addEventListener('click', close);
    return () => window.removeEventListener('click', close);
  }, [openMenuId]);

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

  const approveDraft = async (tc: TestCaseDetail) => {
    if (!projectId) return;
    try {
      const updated = await api.testCases.update(projectId, tc.id, {
        moduleId: tc.moduleId || undefined,
        title: tc.title,
        description: tc.description || undefined,
        preconditions: tc.preconditions || undefined,
        priority: tc.priority,
        testType: tc.testType,
        status: 'ACTIVE',
        changeSummary: 'Approved draft test case',
        version: tc.version,
        steps: tc.steps.map((s) => ({
          action: s.action,
          expectedResult: s.expectedResult,
          testData: s.testData || '',
        })),
      });
      setDetailCase(updated);
      toast.success('Draft approved', updated.caseKey);
      await load(page);
    } catch (err) {
      toast.error('Failed to approve draft', err instanceof Error ? err.message : undefined);
    }
  };

  const toggleSelect = (id: string) => {
    setSelectedIds((prev) => {
      const next = new Set(prev);
      if (next.has(id)) next.delete(id);
      else next.add(id);
      return next;
    });
  };

  const allSelected = cases.length > 0 && selectedIds.size === cases.length;
  const toggleSelectAll = () => {
    setSelectedIds(allSelected ? new Set() : new Set(cases.map((c) => c.id)));
  };

  const confirmDelete = async () => {
    if (!projectId || !deleteTarget) return;
    try {
      await api.testCases.delete(projectId, deleteTarget.id);
      toast.success('Test case deleted', deleteTarget.caseKey);
      if (detailCase?.id === deleteTarget.id) setDetailCase(null);
      setDeleteTarget(null);
      await load(page);
    } catch (err) {
      toast.error('Cannot delete test case', err instanceof Error ? err.message : undefined);
      setDeleteTarget(null);
    }
  };

  const handleBulkDelete = async () => {
    if (!projectId || selectedIds.size === 0) return;
    setBulkDeleting(true);
    try {
      const res = await api.testCases.bulkDelete(projectId, Array.from(selectedIds));
      if (res.deletedCount > 0) {
        toast.success(
          `Deleted ${res.deletedCount} test case(s)`,
          res.skippedCount > 0 ? `Skipped ${res.skippedCount} with execution history` : undefined,
        );
      } else {
        toast.error('No test cases deleted', res.skippedReasons[0] || 'Selected cases have execution history.');
      }
      if (detailCase && selectedIds.has(detailCase.id)) setDetailCase(null);
      setConfirmBulkDelete(false);
      setSelectMode(false);
      await load(0);
    } catch (err) {
      toast.error('Bulk delete failed', err instanceof Error ? err.message : undefined);
    } finally {
      setBulkDeleting(false);
    }
  };

  const confirmArchive = async () => {
    if (!projectId || !archiveTarget) return;
    try {
      await api.testCases.archive(projectId, archiveTarget.id);
      toast.info('Test case archived', archiveTarget.caseKey);
      if (detailCase?.id === archiveTarget.id) setDetailCase(null);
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
        <div className="flex flex-wrap items-center gap-2">
          {cases.length > 0 && (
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
          {cases.length > 0 && (
            <Button
              variant="secondary"
              onClick={() => {
                const label = typeFilter ? `${formatLabel(typeFilter)} Tests` : 'TestPilot Filtered Suite';
                const content = generatePlaywrightSpec(label, cases);
                downloadTextFile(`testpilot-${(typeFilter || 'suite').toLowerCase()}.spec.ts`, content);
                toast.success(`Exported ${cases.length} test(s) to Playwright spec`);
              }}
            >
              <Download className="h-4 w-4" /> Export Spec
            </Button>
          )}
          <Button variant="secondary" onClick={() => setOpenGenerator(true)}>
            Generate Workflows
          </Button>
          <Button
            onClick={() => {
              resetForm();
              setOpenCreate(true);
            }}
          >
            <Plus className="h-4 w-4" /> New Test Case
          </Button>
        </div>
      </div>

      {error && <ErrorState message={error} onRetry={() => load(page)} />}

      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="inline-flex rounded-xl border border-tp-border/80 bg-tp-sidebar/80 p-1">
          {(
            [
              { value: '', label: 'All' },
              { value: 'ACTIVE', label: 'Active' },
              { value: 'DRAFT', label: 'Draft' },
              { value: 'ARCHIVED', label: 'Archived' },
            ] as const
          ).map((tab) => (
            <button
              key={tab.label}
              type="button"
              onClick={() => setStatusFilter(tab.value as TestCaseStatus | '')}
              className={`rounded-lg px-3.5 py-1.5 text-xs font-medium transition ${
                statusFilter === tab.value
                  ? 'bg-tp-card text-tp-text shadow-sm'
                  : 'text-tp-muted hover:text-tp-text'
              }`}
            >
              {tab.label}
            </button>
          ))}
        </div>

        <div className="flex flex-wrap items-center gap-2.5">
          <div className="relative min-w-[240px] flex-1">
            <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-tp-dim" />
            <input
              className="input pl-9"
              placeholder="Search by key or title..."
              value={search}
              onChange={(e) => setSearch(e.target.value)}
            />
          </div>
          <Select
            className="w-36"
            ariaLabel="Filter by type"
            value={typeFilter}
            onChange={(v) => setTypeFilter(v as TestType | '')}
            options={[
              { value: '', label: 'All types' },
              ...['FUNCTIONAL', 'REGRESSION', 'SMOKE', 'INTEGRATION', 'E2E', 'SECURITY', 'PERFORMANCE'].map((t) => ({
                value: t,
                label: formatLabel(t),
              })),
            ]}
          />
          {modules.length > 0 && (
            <Select
              className="w-40"
              ariaLabel="Filter by module"
              value={moduleFilter}
              onChange={(v) => setModuleFilter(v)}
              options={[
                { value: '', label: 'All modules' },
                ...modules.map((m) => ({ value: m.id, label: m.name })),
              ]}
            />
          )}
          <Select
            className="w-36"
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
        </div>
      </div>

      <BulkActionBar
        count={selectedIds.size}
        label="test case"
        onClear={() => setSelectedIds(new Set())}
        onDelete={() => setConfirmBulkDelete(true)}
        deleting={bulkDeleting}
      />

      {loading ? (
        <Card className="overflow-hidden">
          <TableSkeleton rows={6} cols={6} />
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
        <Card className="overflow-visible">
          <div className="overflow-x-auto">
            <table className="min-w-full divide-y divide-tp-border/70 text-sm">
              <thead className="bg-tp-sidebar/80 text-left font-mono text-[11px] uppercase tracking-wider text-tp-dim">
                <tr>
                  {(selectMode || selectedIds.size > 0) && (
                    <th className="w-10 px-4 py-3">
                      <input
                        type="checkbox"
                        aria-label="Select all test cases"
                        checked={allSelected}
                        onChange={toggleSelectAll}
                        className="h-4 w-4 rounded border-tp-border accent-tp-blue"
                      />
                    </th>
                  )}
                  <th className="w-32 px-4 py-3">Key</th>
                  <th className="px-4 py-3">Title</th>
                  <th className="w-28 px-4 py-3">Priority</th>
                  <th className="w-28 px-4 py-3">Status</th>
                  <th className="w-16 px-4 py-3 text-right"></th>
                </tr>
              </thead>
              <tbody className="divide-y divide-tp-border/50">
                {cases.map((tc) => {
                  const { method, cleanTitle } = parseHttpMethodTitle(tc.title);
                  const isSelected = detailCase?.id === tc.id;
                  return (
                    <tr
                      key={tc.id}
                      onClick={() => viewDetails(tc)}
                      className={`cursor-pointer transition ${
                        isSelected ? 'bg-tp-blue/10' : 'hover:bg-tp-elevated/45'
                      }`}
                    >
                      {(selectMode || selectedIds.size > 0) && (
                        <td className="px-4 py-3.5" onClick={(e) => e.stopPropagation()}>
                          <input
                            type="checkbox"
                            aria-label={`Select ${tc.caseKey}`}
                            checked={selectedIds.has(tc.id)}
                            onChange={() => toggleSelect(tc.id)}
                            className="h-4 w-4 rounded border-tp-border accent-tp-blue"
                          />
                        </td>
                      )}
                      <td className="px-4 py-3.5 font-mono text-xs font-semibold text-tp-blue">{tc.caseKey}</td>
                      <td className="px-4 py-3.5">
                        <div className="flex items-center gap-2">
                          {method && (
                            <span className={`shrink-0 rounded border px-1.5 py-0.5 font-mono text-[10px] font-semibold ${httpMethodBadgeClass(method)}`}>
                              {method}
                            </span>
                          )}
                          <span className="font-medium text-tp-text">{cleanTitle}</span>
                        </div>
                        <p className="mt-0.5 text-xs text-tp-dim">
                          {formatLabel(tc.testType)}
                          {tc.moduleName ? ` · ${tc.moduleName}` : ''} · v{tc.currentVersion}
                        </p>
                      </td>
                      <td className="px-4 py-3.5">
                        <PriorityIndicator value={tc.priority} />
                      </td>
                      <td className="px-4 py-3.5">
                        <StatusBadge value={tc.status} dot />
                      </td>
                      <td className="relative px-4 py-3.5 text-right" onClick={(e) => e.stopPropagation()}>
                        <button
                          type="button"
                          aria-label={`Actions for ${tc.caseKey}`}
                          onClick={() => setOpenMenuId(openMenuId === tc.id ? null : tc.id)}
                          className="rounded-md p-1.5 text-tp-dim transition hover:bg-tp-elevated hover:text-tp-text"
                        >
                          <MoreHorizontal className="h-4 w-4" />
                        </button>
                        {openMenuId === tc.id && (
                          <div className="absolute right-4 top-12 z-30 w-40 rounded-xl border border-tp-border bg-tp-card p-1.5 text-left shadow-xl">
                            {tc.status !== 'ARCHIVED' && (
                              <button
                                type="button"
                                onClick={() => {
                                  setOpenMenuId(null);
                                  openEditModal(tc);
                                }}
                                className="flex w-full items-center gap-2 rounded-lg px-2.5 py-2 text-xs text-tp-text transition hover:bg-tp-elevated"
                              >
                                <Pencil className="h-3.5 w-3.5 text-tp-blue" /> Edit
                              </button>
                            )}
                            <button
                              type="button"
                              onClick={() => {
                                setOpenMenuId(null);
                                projectId &&
                                  api.testCases.duplicate(projectId, tc.id).then(() => {
                                    toast.success('Test case duplicated');
                                    load(0);
                                  });
                              }}
                              className="flex w-full items-center gap-2 rounded-lg px-2.5 py-2 text-xs text-tp-text transition hover:bg-tp-elevated"
                            >
                              <Copy className="h-3.5 w-3.5 text-tp-muted" /> Duplicate
                            </button>
                            {tc.status !== 'ARCHIVED' && (
                              <button
                                type="button"
                                onClick={() => {
                                  setOpenMenuId(null);
                                  setArchiveTarget(tc);
                                }}
                                className="flex w-full items-center gap-2 rounded-lg px-2.5 py-2 text-xs text-tp-warning transition hover:bg-tp-warning/10"
                              >
                                <Archive className="h-3.5 w-3.5" /> Archive
                              </button>
                            )}
                            <button
                              type="button"
                              onClick={() => {
                                setOpenMenuId(null);
                                setDeleteTarget(tc);
                              }}
                              className="flex w-full items-center gap-2 rounded-lg px-2.5 py-2 text-xs text-tp-danger transition hover:bg-tp-danger/10"
                            >
                              <Trash2 className="h-3.5 w-3.5" /> Delete
                            </button>
                          </div>
                        )}
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
          <Pagination page={page} totalPages={totalPages} totalElements={totalElements} onPageChange={(p) => load(p)} />
        </Card>
      )}

      {projectId && (
        <TestCaseDetailDrawer
          projectId={projectId}
          testCase={detailCase}
          onClose={() => setDetailCase(null)}
          onEdit={(tc) => openEditModal(tc)}
          onApproveDraft={approveDraft}
          onDuplicate={async (tc) => {
            await api.testCases.duplicate(projectId, tc.id);
            toast.success('Test case duplicated');
            await load(0);
          }}
          onArchive={(tc) => setArchiveTarget(tc)}
          onDelete={(tc) => setDeleteTarget(tc)}
        />
      )}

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

      <OpenApiGeneratorModal
        open={openGenerator}
        projectId={projectId || ''}
        onClose={() => setOpenGenerator(false)}
        onGenerated={() => load(0)}
      />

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

      <ConfirmDialog
        open={deleteTarget !== null}
        title="Delete Test Case"
        confirmLabel="Delete"
        danger
        description={
          <p>
            Permanently delete <span className="font-mono text-tp-blue">{deleteTarget?.caseKey}</span> (
            <strong className="text-tp-text">{deleteTarget?.title}</strong>)? Cases with execution history cannot be
            deleted and should be archived instead.
          </p>
        }
        onConfirm={confirmDelete}
        onClose={() => setDeleteTarget(null)}
      />

      <ConfirmDialog
        open={confirmBulkDelete}
        title={`Delete ${selectedIds.size} Test Case(s)`}
        confirmLabel="Delete Selected"
        danger
        description={
          <p>
            Permanently delete <strong className="text-tp-text">{selectedIds.size}</strong> selected test case(s)? Any
            case with existing execution history will be automatically skipped.
          </p>
        }
        onConfirm={handleBulkDelete}
        onClose={() => setConfirmBulkDelete(false)}
      />
    </div>
  );
};
