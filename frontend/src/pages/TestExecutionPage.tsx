import React, { useEffect, useState } from 'react';
import { useParams } from 'react-router-dom';
import { Bug, CheckCircle2, MinusCircle, Paperclip, Plus, ShieldAlert, XCircle } from 'lucide-react';
import { api } from '../api/client';
import type {
  ExecutionStatus,
  TestCaseSummary,
  TestCycleResponse,
  TestExecutionResponse,
} from '../api/types';
import { Modal } from '../components/Modal';
import { AttachmentsPanel } from '../components/ui/AttachmentsPanel';
import { StatusBadge } from '../components/StatusBadge';
import { Button } from '../components/ui/Button';
import { Card } from '../components/ui/Card';
import { ErrorState } from '../components/ui/ErrorState';
import { Select } from '../components/ui/Select';
import { useToast } from '../context/ToastContext';

const STATUS_ACTIONS: { status: ExecutionStatus; label: string; icon: React.ReactNode; activeCls: string }[] = [
  { status: 'PASS', label: 'Pass', icon: <CheckCircle2 className="h-3.5 w-3.5" />, activeCls: 'border-tp-success/70 bg-tp-success/20 text-tp-success' },
  { status: 'FAIL', label: 'Fail', icon: <XCircle className="h-3.5 w-3.5" />, activeCls: 'border-tp-danger/70 bg-tp-danger/20 text-tp-danger' },
  { status: 'BLOCKED', label: 'Blocked', icon: <ShieldAlert className="h-3.5 w-3.5" />, activeCls: 'border-tp-warning/70 bg-tp-warning/20 text-tp-warning' },
  { status: 'SKIPPED', label: 'Skipped', icon: <MinusCircle className="h-3.5 w-3.5" />, activeCls: 'border-tp-border-strong bg-tp-elevated text-tp-text' },
];

export const TestExecutionPage: React.FC = () => {
  const { projectId } = useParams<{ projectId: string }>();
  const toast = useToast();

  const [cycles, setCycles] = useState<TestCycleResponse[]>([]);
  const [selectedCycleId, setSelectedCycleId] = useState('');
  const [executions, setExecutions] = useState<TestExecutionResponse[]>([]);
  const [cases, setCases] = useState<TestCaseSummary[]>([]);
  const [cycleForm, setCycleForm] = useState({ name: '', environment: 'staging' });
  const [execForm, setExecForm] = useState({
    testCaseId: '',
    status: 'PASS' as ExecutionStatus,
    actualResult: '',
    comments: '',
    durationMs: '',
  });
  const [recording, setRecording] = useState(false);
  const [attachExec, setAttachExec] = useState<TestExecutionResponse | null>(null);
  const [error, setError] = useState('');

  const load = async (cycleId?: string) => {
    if (!projectId) return;
    setError('');
    try {
      const [cy, cs] = await Promise.all([
        api.cycles.list(projectId),
        api.testCases.list(projectId, { status: 'ACTIVE', size: 100 }),
      ]);
      setCycles(cy.content);
      setCases(cs.content);
      const target = cycleId || selectedCycleId || cy.content[0]?.id || '';
      setSelectedCycleId(target);
      if (target) {
        const ex = await api.cycles.executions(projectId, target);
        setExecutions(ex.content);
      } else {
        setExecutions([]);
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load execution data');
    }
  };

  useEffect(() => {
    load();
  }, [projectId]);

  const selectedCycle = cycles.find((c) => c.id === selectedCycleId) || null;
  const totalInCycle = selectedCycle
    ? Object.values(selectedCycle.statusCounts).reduce((a, b) => a + b, 0)
    : 0;
  const pct = (n: number) => (totalInCycle === 0 ? 0 : (n / totalInCycle) * 100);

  const handleCreateCycle = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!projectId) return;
    try {
      const created = await api.cycles.create(projectId, cycleForm);
      setCycleForm({ name: '', environment: 'staging' });
      toast.success('Execution cycle created', created.name);
      await load(created.id);
    } catch (err) {
      toast.error('Could not create cycle', err instanceof Error ? err.message : undefined);
    }
  };

  const handleRecord = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!projectId || !selectedCycleId) return;
    if (!execForm.testCaseId) {
      toast.error('Select an active test case first');
      return;
    }
    setRecording(true);
    try {
      await api.cycles.recordExecution(projectId, selectedCycleId, {
        testCaseId: execForm.testCaseId,
        status: execForm.status,
        actualResult: execForm.actualResult || undefined,
        comments: execForm.comments || undefined,
        durationMs: execForm.durationMs ? Number(execForm.durationMs) : undefined,
      });
      setExecForm({ ...execForm, actualResult: '', comments: '', durationMs: '' });
      toast.success('Execution logged', `Marked as ${execForm.status}`);
      await load(selectedCycleId);
    } catch (err) {
      toast.error('Could not record execution', err instanceof Error ? err.message : undefined);
    } finally {
      setRecording(false);
    }
  };

  const raiseDefect = async (ex: TestExecutionResponse) => {
    if (!projectId) return;
    try {
      const created = await api.defects.create(projectId, {
        title: `Failure in ${ex.caseKey}: ${ex.testCaseTitle}`,
        description: ex.actualResult || `Observed FAIL during cycle ${ex.cycleName}`,
        severity: 'HIGH',
        priority: 'HIGH',
        sourceExecutionId: ex.id,
      });
      toast.success(`Defect ${created.defectKey} created`, 'Linked to failed execution');
    } catch (err) {
      toast.error('Failed to raise defect', err instanceof Error ? err.message : undefined);
    }
  };

  return (
    <div className="space-y-6">
      <div>
        <h1 className="font-display text-2xl font-bold text-tp-text">Test Execution</h1>
        <p className="mt-0.5 text-sm text-tp-muted">Schedule testing cycles and log immutable execution results</p>
      </div>

      {error && <ErrorState message={error} onRetry={() => load()} />}

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-3">
        <Card className="space-y-4 p-4">
          <h2 className="font-display text-sm font-semibold text-tp-text">Execution Cycles</h2>
          <form onSubmit={handleCreateCycle} className="space-y-2">
            <input
              className="input"
              placeholder="Cycle name (e.g. Sprint 12)"
              required
              value={cycleForm.name}
              onChange={(e) => setCycleForm({ ...cycleForm, name: e.target.value })}
            />
            <div className="flex gap-2">
              <input
                className="input flex-1"
                placeholder="Environment"
                value={cycleForm.environment}
                onChange={(e) => setCycleForm({ ...cycleForm, environment: e.target.value })}
              />
              <Button type="submit" className="!px-3" aria-label="Create cycle">
                <Plus className="h-4 w-4" />
              </Button>
            </div>
          </form>

          {cycles.length === 0 ? (
            <p className="py-6 text-center text-xs text-tp-dim">No cycles yet. Create your first cycle above.</p>
          ) : (
            <ul className="space-y-2">
              {cycles.map((c) => (
                <li key={c.id}>
                  <button
                    type="button"
                    onClick={() => load(c.id)}
                    className={`w-full rounded-lg border p-3 text-left text-xs transition ${
                      selectedCycleId === c.id
                        ? 'border-tp-blue/50 bg-tp-blue/10'
                        : 'border-tp-border bg-tp-sidebar/60 hover:border-tp-border-strong hover:bg-tp-elevated/60'
                    }`}
                  >
                    <div className="flex items-center justify-between gap-2">
                      <span className="truncate font-semibold text-tp-text">{c.name}</span>
                      <StatusBadge value={c.status} dot />
                    </div>
                    <p className="mt-1.5 font-mono text-[11px] text-tp-dim">
                      <span className="text-tp-success">P:{c.statusCounts.PASS}</span> ·{' '}
                      <span className="text-tp-danger">F:{c.statusCounts.FAIL}</span> ·{' '}
                      <span className="text-tp-warning">B:{c.statusCounts.BLOCKED}</span> ·{' '}
                      <span>S:{c.statusCounts.SKIPPED}</span>
                    </p>
                  </button>
                </li>
              ))}
            </ul>
          )}
        </Card>

        <div className="space-y-6 lg:col-span-2">
          {selectedCycle && (
            <Card className="p-5">
              <div className="mb-3 flex flex-wrap items-center justify-between gap-2">
                <div>
                  <h2 className="font-display text-base font-semibold text-tp-text">{selectedCycle.name}</h2>
                  <p className="font-mono text-[11px] text-tp-dim">
                    Env: {selectedCycle.environment || 'default'} · {totalInCycle} recorded executions
                  </p>
                </div>
                <StatusBadge value={selectedCycle.status} dot />
              </div>
              <div className="flex h-2.5 w-full overflow-hidden rounded-full bg-tp-elevated">
                <div className="bg-tp-success transition-all" style={{ width: `${pct(selectedCycle.statusCounts.PASS)}%` }} />
                <div className="bg-tp-danger transition-all" style={{ width: `${pct(selectedCycle.statusCounts.FAIL)}%` }} />
                <div className="bg-tp-warning transition-all" style={{ width: `${pct(selectedCycle.statusCounts.BLOCKED)}%` }} />
                <div className="bg-tp-dim transition-all" style={{ width: `${pct(selectedCycle.statusCounts.SKIPPED)}%` }} />
              </div>
            </Card>
          )}

          <Card className="p-5">
            <form onSubmit={handleRecord} className="space-y-4">
              <h2 className="font-display text-base font-semibold text-tp-text">Record Execution Result</h2>

              <Select
                ariaLabel="Select active test case"
                placeholder="Select active test case..."
                value={execForm.testCaseId}
                onChange={(testCaseId) => setExecForm({ ...execForm, testCaseId })}
                options={cases.map((tc) => ({
                  value: tc.id,
                  label: tc.title,
                  sublabel: tc.caseKey,
                }))}
              />

              <div className="grid grid-cols-2 gap-2 sm:grid-cols-4" role="group" aria-label="Execution status">
                {STATUS_ACTIONS.map((a) => (
                  <button
                    key={a.status}
                    type="button"
                    onClick={() => setExecForm({ ...execForm, status: a.status })}
                    className={`flex items-center justify-center gap-1.5 rounded-lg border px-3 py-2 text-xs font-semibold transition ${
                      execForm.status === a.status
                        ? a.activeCls
                        : 'border-tp-border bg-tp-sidebar/70 text-tp-muted hover:border-tp-border-strong hover:text-tp-text'
                    }`}
                  >
                    {a.icon} {a.label}
                  </button>
                ))}
              </div>

              <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
                <input
                  className="input sm:col-span-2"
                  placeholder="Actual result / observed behavior"
                  value={execForm.actualResult}
                  onChange={(e) => setExecForm({ ...execForm, actualResult: e.target.value })}
                />
                <input
                  className="input font-mono"
                  type="number"
                  min={0}
                  placeholder="Duration (ms)"
                  value={execForm.durationMs}
                  onChange={(e) => setExecForm({ ...execForm, durationMs: e.target.value })}
                />
              </div>

              <input
                className="input"
                placeholder="Execution notes / comments (optional)"
                value={execForm.comments}
                onChange={(e) => setExecForm({ ...execForm, comments: e.target.value })}
              />

              <Button type="submit" disabled={!selectedCycleId || !execForm.testCaseId} loading={recording}>
                Log Execution
              </Button>
            </form>
          </Card>

          <Card className="overflow-hidden">
            <div className="overflow-x-auto">
              <table className="min-w-full divide-y divide-tp-border/70 text-sm">
                <thead className="bg-tp-sidebar/80 text-left font-mono text-[11px] uppercase tracking-wider text-tp-dim">
                  <tr>
                    <th className="px-4 py-3">Case</th>
                    <th className="px-4 py-3">Attempt</th>
                    <th className="px-4 py-3">Status</th>
                    <th className="px-4 py-3">Executed By</th>
                    <th className="px-4 py-3 text-right">Action</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-tp-border/50">
                  {executions.length === 0 ? (
                    <tr>
                      <td colSpan={5} className="px-4 py-8 text-center text-xs text-tp-dim">
                        No executions logged yet for this cycle.
                      </td>
                    </tr>
                  ) : (
                    executions.map((ex) => (
                      <tr key={ex.id} className="transition hover:bg-tp-elevated/40">
                        <td className="px-4 py-3">
                          <span className="font-mono text-xs font-semibold text-tp-blue">{ex.caseKey}</span>{' '}
                          <span className="text-tp-text">{ex.testCaseTitle}</span>
                          <span className="ml-2 font-mono text-[10px] text-tp-dim">v{ex.testCaseVersion}</span>
                          {ex.actualResult && (
                            <p className="mt-0.5 text-xs text-tp-dim">{ex.actualResult}</p>
                          )}
                        </td>
                        <td className="px-4 py-3 font-mono text-xs text-tp-muted">#{ex.attemptNumber}</td>
                        <td className="px-4 py-3">
                          <StatusBadge value={ex.status} dot />
                        </td>
                        <td className="px-4 py-3 text-xs text-tp-muted">
                          {ex.executedByName}
                          {ex.durationMs != null && (
                            <span className="ml-1.5 font-mono text-[10px] text-tp-dim">({ex.durationMs}ms)</span>
                          )}
                        </td>
                        <td className="px-4 py-3 text-right">
                          <div className="inline-flex items-center gap-1.5">
                            <Button
                              type="button"
                              variant="secondary"
                              size="sm"
                              onClick={() => setAttachExec(ex)}
                              title="Execution attachments"
                            >
                              <Paperclip className="h-3.5 w-3.5" /> Files
                            </Button>
                            {(ex.status === 'FAIL' || ex.status === 'BLOCKED') && (
                              <Button variant="danger" size="sm" onClick={() => raiseDefect(ex)}>
                                <Bug className="h-3.5 w-3.5" /> Raise Defect
                              </Button>
                            )}
                          </div>
                        </td>
                      </tr>
                    ))
                  )}
                </tbody>
              </table>
            </div>
          </Card>
        </div>
      </div>

      <Modal
        title={attachExec ? `Attachments — ${attachExec.caseKey} (#${attachExec.attemptNumber})` : 'Attachments'}
        open={attachExec !== null}
        onClose={() => setAttachExec(null)}
      >
        {attachExec && projectId && (
          <AttachmentsPanel projectId={projectId} entityType="TEST_EXECUTION" entityId={attachExec.id} />
        )}
      </Modal>
    </div>
  );
};
