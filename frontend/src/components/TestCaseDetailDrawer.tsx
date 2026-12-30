import React, { useEffect, useState } from 'react';
import { Archive, CheckCircle2, Copy, Download, Pencil, Play, Trash2, X } from 'lucide-react';
import { api } from '../api/client';
import type { TestCaseDetail, TestCaseVersion } from '../api/types';
import { StatusBadge } from './StatusBadge';
import { AttachmentsPanel } from './ui/AttachmentsPanel';
import { Button } from './ui/Button';
import { PriorityIndicator } from './ui/PriorityIndicator';
import { formatLabel } from '../utils/format';
import { downloadTextFile, generatePlaywrightSpec } from '../utils/playwrightExport';

export function parseHttpMethodTitle(title: string): { method: string | null; cleanTitle: string } {
  const match = /^\[(GET|POST|PUT|PATCH|DELETE)\]\s*(.+)$/i.exec(title.trim());
  if (!match) return { method: null, cleanTitle: title };
  return { method: match[1].toUpperCase(), cleanTitle: match[2] };
}

export function httpMethodBadgeClass(method: string): string {
  switch (method) {
    case 'GET':
      return 'border-tp-blue/30 bg-tp-blue/10 text-tp-blue';
    case 'POST':
      return 'border-tp-success/30 bg-tp-success/10 text-tp-success';
    case 'PUT':
    case 'PATCH':
      return 'border-tp-warning/30 bg-tp-warning/10 text-tp-warning';
    case 'DELETE':
      return 'border-tp-danger/30 bg-tp-danger/10 text-tp-danger';
    default:
      return 'border-tp-border bg-tp-elevated text-tp-muted';
  }
}

interface Props {
  projectId: string;
  testCase: TestCaseDetail | null;
  onClose: () => void;
  onEdit: (tc: TestCaseDetail) => void;
  onApproveDraft: (tc: TestCaseDetail) => Promise<void>;
  onDuplicate: (tc: TestCaseDetail) => Promise<void>;
  onArchive: (tc: TestCaseDetail) => void;
  onDelete: (tc: TestCaseDetail) => void;
}

export const TestCaseDetailDrawer: React.FC<Props> = ({
  projectId,
  testCase,
  onClose,
  onEdit,
  onApproveDraft,
  onDuplicate,
  onArchive,
  onDelete,
}) => {
  const [tab, setTab] = useState<'steps' | 'script' | 'attachments' | 'history'>('steps');
  const [versions, setVersions] = useState<TestCaseVersion[] | null>(null);
  const [loadingHistory, setLoadingHistory] = useState(false);
  const [approving, setApproving] = useState(false);
  const [targetUrl, setTargetUrl] = useState('');
  const [appContext, setAppContext] = useState('');
  const [aiScript, setAiScript] = useState<{ filename: string; script: string } | null>(null);
  const [generatingScript, setGeneratingScript] = useState(false);
  const [scriptError, setScriptError] = useState('');
  const [copied, setCopied] = useState(false);
  const [runningScript, setRunningScript] = useState(false);
  const [runResult, setRunResult] = useState<{
    status: 'PASS' | 'FAIL';
    durationMs: number;
    output: string;
    errorMessage: string | null;
  } | null>(null);

  useEffect(() => {
    setTab('steps');
    setVersions(null);
    setAiScript(null);
    setScriptError('');
    setCopied(false);
    setRunResult(null);
  }, [testCase?.id]);

  useEffect(() => {
    if (!testCase) return;
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') onClose();
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [testCase, onClose]);

  useEffect(() => {
    if (tab !== 'history' || !testCase || versions !== null) return;
    setLoadingHistory(true);
    api.testCases
      .versions(projectId, testCase.id)
      .then(setVersions)
      .finally(() => setLoadingHistory(false));
  }, [tab, projectId, testCase, versions]);

  if (!testCase) return null;

  const { method, cleanTitle } = parseHttpMethodTitle(testCase.title);

  const handleApprove = async () => {
    setApproving(true);
    try {
      await onApproveDraft(testCase);
    } finally {
      setApproving(false);
    }
  };

  return (
    <div className="fixed inset-0 z-40 flex justify-end" role="dialog" aria-modal="true" aria-label={testCase.title}>
      <button
        type="button"
        aria-label="Close detail drawer"
        onClick={onClose}
        className="fixed inset-0 bg-black/35 backdrop-blur-[1px] transition-opacity"
      />

      <aside className="relative z-10 flex h-full w-full max-w-xl flex-col border-l border-tp-border bg-tp-card shadow-2xl">
        {/* Header */}
        <div className="border-b border-tp-border/80 px-6 py-5">
          <div className="flex items-start justify-between gap-3">
            <div className="min-w-0 space-y-2">
              <div className="flex flex-wrap items-center gap-2">
                <span className="font-mono text-xs font-semibold text-tp-blue">{testCase.caseKey}</span>
                {method && (
                  <span className={`rounded border px-1.5 py-0.5 font-mono text-[10px] font-semibold ${httpMethodBadgeClass(method)}`}>
                    {method}
                  </span>
                )}
                <StatusBadge value={testCase.status} dot />
              </div>
              <h2 className="font-display text-lg font-bold leading-snug text-tp-text">{cleanTitle}</h2>
            </div>
            <button
              type="button"
              onClick={onClose}
              aria-label="Close"
              className="rounded-lg p-1.5 text-tp-dim transition hover:bg-tp-elevated hover:text-tp-text"
            >
              <X className="h-5 w-5" />
            </button>
          </div>

          {/* Metadata row */}
          <div className="mt-4 flex flex-wrap items-center gap-x-5 gap-y-2 text-xs text-tp-muted">
            <div className="flex items-center gap-1.5">
              <span className="text-tp-dim">Priority:</span>
              <PriorityIndicator value={testCase.priority} />
            </div>
            <div>
              <span className="text-tp-dim">Type:</span>{' '}
              <span className="text-tp-text">{formatLabel(testCase.testType)}</span>
            </div>
            <div>
              <span className="text-tp-dim">Module:</span>{' '}
              <span className="text-tp-text">{testCase.moduleName || 'Unassigned'}</span>
            </div>
            <div className="font-mono text-tp-dim">v{testCase.currentVersion}</div>
          </div>

          {/* Action bar */}
          <div className="mt-4 flex flex-wrap items-center gap-2">
            {testCase.status === 'DRAFT' && (
              <Button size="sm" onClick={handleApprove} loading={approving}>
                <CheckCircle2 className="h-3.5 w-3.5" /> Approve (Set Active)
              </Button>
            )}
            {testCase.status !== 'ARCHIVED' && (
              <Button size="sm" variant="secondary" onClick={() => onEdit(testCase)}>
                <Pencil className="h-3.5 w-3.5" /> Edit
              </Button>
            )}
            <Button size="sm" variant="secondary" onClick={() => onDuplicate(testCase)}>
              <Copy className="h-3.5 w-3.5" /> Duplicate
            </Button>
            <Button
              size="sm"
              variant="secondary"
              onClick={() => {
                const content = generatePlaywrightSpec(testCase.caseKey, [testCase]);
                downloadTextFile(`${testCase.caseKey.toLowerCase()}.spec.ts`, content);
              }}
            >
              <Download className="h-3.5 w-3.5" /> Export .spec.ts
            </Button>
            {testCase.status !== 'ARCHIVED' && (
              <Button size="sm" variant="secondary" onClick={() => onArchive(testCase)}>
                <Archive className="h-3.5 w-3.5" /> Archive
              </Button>
            )}
            <Button size="sm" variant="danger" onClick={() => onDelete(testCase)}>
              <Trash2 className="h-3.5 w-3.5" /> Delete
            </Button>
          </div>
        </div>

        {/* Tabs */}
        <div className="flex gap-6 border-b border-tp-border/80 px-6">
          {(
            [
              { id: 'steps', label: `Steps (${testCase.steps.length})` },
              { id: 'script', label: 'AI Script' },
              { id: 'attachments', label: 'Attachments' },
              { id: 'history', label: 'History' },
            ] as const
          ).map((t) => (
            <button
              key={t.id}
              type="button"
              onClick={() => setTab(t.id)}
              className={`border-b-2 py-3 text-xs font-semibold transition ${
                tab === t.id
                  ? 'border-tp-blue text-tp-blue'
                  : 'border-transparent text-tp-muted hover:text-tp-text'
              }`}
            >
              {t.label}
            </button>
          ))}
        </div>

        {/* Body */}
        <div className="flex-1 overflow-y-auto px-6 py-5">
          {tab === 'steps' && (
            <div className="space-y-5 text-sm">
              {testCase.description && (
                <div>
                  <p className="mb-1 font-mono text-[11px] uppercase tracking-wider text-tp-dim">Description</p>
                  <p className="leading-relaxed text-tp-muted">{testCase.description}</p>
                </div>
              )}

              {testCase.preconditions && (
                <div className="rounded-lg border border-tp-border bg-tp-sidebar/70 p-3.5 text-xs">
                  <p className="font-mono text-[10px] uppercase tracking-wider text-tp-dim">Preconditions</p>
                  <p className="mt-1 text-tp-text">{testCase.preconditions}</p>
                </div>
              )}

              <div>
                <p className="mb-2.5 font-mono text-[11px] uppercase tracking-wider text-tp-dim">
                  Test Steps
                </p>
                {testCase.steps.length === 0 ? (
                  <p className="text-xs text-tp-dim">No steps defined yet.</p>
                ) : (
                  <ol className="space-y-3">
                    {testCase.steps.map((s) => (
                      <li
                        key={s.stepNumber}
                        className="rounded-xl border border-tp-border/80 bg-tp-sidebar/60 p-4 text-xs"
                      >
                        <div className="flex items-start gap-2.5">
                          <span className="mt-0.5 flex h-5 w-5 shrink-0 items-center justify-center rounded-md bg-tp-blue/15 font-mono text-[11px] font-semibold text-tp-blue">
                            {s.stepNumber}
                          </span>
                          <div className="min-w-0 flex-1 space-y-2">
                            <p className="font-medium leading-relaxed text-tp-text">{s.action}</p>
                            {s.testData && (
                              <p className="rounded bg-tp-card/80 px-2.5 py-1 font-mono text-[11px] text-tp-muted">
                                Data: {s.testData}
                              </p>
                            )}
                            <p className="leading-relaxed text-tp-success">
                              <span className="font-mono text-[10px] uppercase tracking-wider text-tp-dim">
                                Expected:{' '}
                              </span>
                              {s.expectedResult}
                            </p>
                          </div>
                        </div>
                      </li>
                    ))}
                  </ol>
                )}
              </div>
            </div>
          )}

          {tab === 'script' && (
            <div className="space-y-4 text-xs">
              <p className="text-tp-muted">
                Generate a runnable Playwright <span className="font-mono text-tp-text">.spec.ts</span> script for{' '}
                <span className="font-mono text-tp-blue">@{testCase.caseKey}</span> using your configured LLM.
              </p>

              <div className="space-y-2.5">
                <input
                  className="input text-xs"
                  placeholder="Optional target URL (e.g. https://www.saucedemo.com)"
                  value={targetUrl}
                  onChange={(e) => setTargetUrl(e.target.value)}
                />
                <textarea
                  className="input min-h-[72px] text-xs"
                  placeholder="Optional selectors / form field names (e.g. user-name, password, login-button)"
                  value={appContext}
                  onChange={(e) => setAppContext(e.target.value)}
                />
                <Button
                  size="sm"
                  loading={generatingScript}
                  onClick={async () => {
                    setScriptError('');
                    setCopied(false);
                    setGeneratingScript(true);
                    try {
                      const res = await api.testCases.generatePlaywrightScript(projectId, testCase.id, {
                        targetUrl: targetUrl.trim() || undefined,
                        appContext: appContext.trim() || undefined,
                      });
                      setAiScript({ filename: res.filename, script: res.script });
                    } catch (err) {
                      setScriptError(err instanceof Error ? err.message : 'Failed to generate Playwright script');
                    } finally {
                      setGeneratingScript(false);
                    }
                  }}
                >
                  Generate AI Script
                </Button>
              </div>

              {scriptError && (
                <div className="rounded-lg border border-tp-danger/35 bg-tp-danger/10 px-3 py-2 text-tp-danger">
                  {scriptError}
                </div>
              )}

              {aiScript && (
                <div className="space-y-2">
                  <div className="flex items-center justify-between gap-2">
                    <span className="font-mono text-[11px] text-tp-dim">{aiScript.filename}</span>
                    <div className="flex items-center gap-2">
                      <Button
                        size="sm"
                        loading={runningScript}
                        onClick={async () => {
                          setScriptError('');
                          setRunResult(null);
                          setRunningScript(true);
                          try {
                            const res = await api.testCases.runPlaywrightScript(projectId, {
                              script: aiScript.script,
                              filename: aiScript.filename,
                            });
                            setRunResult(res);
                          } catch (err) {
                            setScriptError(err instanceof Error ? err.message : 'Failed to run Playwright script');
                          } finally {
                            setRunningScript(false);
                          }
                        }}
                      >
                        <Play className="h-3.5 w-3.5" /> Run Test
                      </Button>
                      <Button
                        size="sm"
                        variant="secondary"
                        onClick={() => {
                          navigator.clipboard.writeText(aiScript.script);
                          setCopied(true);
                          setTimeout(() => setCopied(false), 1800);
                        }}
                      >
                        <Copy className="h-3.5 w-3.5" /> {copied ? 'Copied' : 'Copy'}
                      </Button>
                      <Button
                        size="sm"
                        variant="secondary"
                        onClick={() => downloadTextFile(aiScript.filename, aiScript.script)}
                      >
                        <Download className="h-3.5 w-3.5" /> Download
                      </Button>
                    </div>
                  </div>
                  {runResult && (
                    <div
                      className={`rounded-xl border p-3 text-xs ${
                        runResult.status === 'PASS'
                          ? 'border-tp-success/35 bg-tp-success/10'
                          : 'border-tp-danger/35 bg-tp-danger/10'
                      }`}
                    >
                      <div className="flex items-center justify-between gap-2">
                        <span
                          className={`font-mono font-semibold ${
                            runResult.status === 'PASS' ? 'text-tp-success' : 'text-tp-danger'
                          }`}
                        >
                          {runResult.status}
                        </span>
                        <span className="font-mono text-[11px] text-tp-dim">{runResult.durationMs} ms</span>
                      </div>
                      {runResult.errorMessage && (
                        <p className="mt-1.5 text-tp-danger">{runResult.errorMessage}</p>
                      )}
                      {runResult.output && (
                        <pre className="mt-2 max-h-40 overflow-auto rounded-lg bg-tp-sidebar/80 p-2.5 font-mono text-[10px] text-tp-muted">
                          {runResult.output}
                        </pre>
                      )}
                    </div>
                  )}
                  <pre className="max-h-[360px] overflow-auto rounded-xl border border-tp-border bg-tp-sidebar p-4 font-mono text-[11px] leading-relaxed text-tp-text">
                    <code>{aiScript.script}</code>
                  </pre>
                </div>
              )}
            </div>
          )}

          {tab === 'attachments' && (
            <AttachmentsPanel projectId={projectId} entityType="TEST_CASE" entityId={testCase.id} />
          )}

          {tab === 'history' && (
            <div className="space-y-3">
              {loadingHistory ? (
                <p className="text-xs text-tp-dim">Loading version history...</p>
              ) : !versions || versions.length === 0 ? (
                <p className="text-xs text-tp-dim">No version snapshots recorded.</p>
              ) : (
                versions.map((v) => (
                  <div key={v.id} className="rounded-xl border border-tp-border/80 bg-tp-sidebar/60 p-3.5 text-xs">
                    <div className="flex items-center justify-between gap-2">
                      <span className="rounded border border-tp-violet/30 bg-tp-violet/10 px-2 py-0.5 font-mono font-semibold text-tp-violet">
                        v{v.versionNumber}
                      </span>
                      <span className="font-mono text-[10px] text-tp-dim">
                        {new Date(v.createdAt).toLocaleString()}
                      </span>
                    </div>
                    <p className="mt-2 text-tp-text">{v.changeSummary || 'Updated test case'}</p>
                  </div>
                ))
              )}
            </div>
          )}
        </div>
      </aside>
    </div>
  );
};
