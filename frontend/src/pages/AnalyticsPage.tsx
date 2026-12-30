import React, { useEffect, useState } from 'react';
import { useParams } from 'react-router-dom';
import { Download } from 'lucide-react';
import {
  Bar,
  BarChart,
  CartesianGrid,
  Cell,
  Line,
  LineChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import { api } from '../api/client';
import type { ProjectAnalytics, ProjectInsights } from '../api/types';
import { StatusBadge } from '../components/StatusBadge';
import { Card } from '../components/ui/Card';
import { ErrorState } from '../components/ui/ErrorState';
import { Skeleton } from '../components/ui/Skeleton';
import { formatLabel } from '../utils/format';

const EXEC_COLORS: Record<string, string> = {
  PASS: '#34D399',
  FAIL: '#FB7185',
  BLOCKED: '#FBBF24',
  SKIPPED: '#64748B',
  NOT_RUN: '#334155',
};

const SEV_COLORS: Record<string, string> = {
  CRITICAL: '#FB7185',
  HIGH: '#F97316',
  MEDIUM: '#63B3FF',
  LOW: '#64748B',
};

export const AnalyticsPage: React.FC = () => {
  const { projectId } = useParams<{ projectId: string }>();
  const [analytics, setAnalytics] = useState<ProjectAnalytics | null>(null);
  const [insights, setInsights] = useState<ProjectInsights | null>(null);
  const [error, setError] = useState('');

  const load = () => {
    if (!projectId) return;
    setError('');
    Promise.all([api.analytics.get(projectId), api.analytics.insights(projectId)])
      .then(([a, i]) => {
        setAnalytics(a);
        setInsights(i);
      })
      .catch((err) => setError(err instanceof Error ? err.message : 'Failed to load analytics'));
  };

  useEffect(() => {
    load();
  }, [projectId]);

  if (error) return <ErrorState message={error} onRetry={load} />;

  if (!analytics) {
    return (
      <div className="space-y-6">
        <Skeleton className="h-24 w-full" />
        <div className="grid grid-cols-2 gap-4 lg:grid-cols-4">
          {[1, 2, 3, 4].map((n) => (
            <Skeleton key={n} className="h-28 w-full" />
          ))}
        </div>
      </div>
    );
  }

  const execChartData = Object.entries(analytics.executionsByStatus).map(([status, count]) => ({
    status: formatLabel(status),
    raw: status,
    count,
  }));
  const severityChartData = Object.entries(analytics.defectsBySeverity).map(([severity, count]) => ({
    severity: formatLabel(severity),
    raw: severity,
    count,
  }));

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-end justify-between gap-4 border-b border-tp-border/70 pb-5">
        <div>
          <h1 className="font-display text-2xl font-semibold tracking-tight text-tp-text sm:text-[28px]">
            Analytics & Quality Insights
          </h1>
          <p className="mt-1 text-sm text-tp-muted">
            Live execution performance, release comparisons, and rule-based recommendations
          </p>
        </div>
        {projectId && (
          <div className="flex flex-wrap gap-2">
            <button type="button" onClick={() => api.analytics.downloadReport(projectId, 'csv')} className="btn-secondary">
              <Download className="h-4 w-4" /> Export CSV
            </button>
            <button type="button" onClick={() => api.analytics.downloadReport(projectId, 'json')} className="btn-secondary">
              <Download className="h-4 w-4" /> Export JSON
            </button>
          </div>
        )}
      </div>

      <section
        aria-label="Key analytics metrics"
        className="grid grid-cols-2 border-y border-tp-border/80 sm:grid-cols-4 sm:divide-x sm:divide-tp-border/80"
      >
        {[
          {
            label: 'Total Test Cases',
            value: analytics.totalTestCases,
            hint: `${analytics.activeTestCases} active · ${analytics.archivedTestCases} archived`,
          },
          {
            label: 'Pass Rate',
            value: `${analytics.passPercentage}%`,
            hint: `${analytics.totalExecutions} total runs`,
          },
          {
            label: 'Failure Rate',
            value: `${analytics.failurePercentage}%`,
            hint: `${analytics.executionsByStatus.FAIL || 0} failed runs`,
          },
          {
            label: 'Avg Resolution',
            value: analytics.avgResolutionHours == null ? '—' : `${analytics.avgResolutionHours}h`,
            hint: `${analytics.resolvedDefects} of ${analytics.totalDefects} resolved`,
          },
        ].map((k, idx) => (
          <div
            key={k.label}
            className={`py-5 ${idx % 2 === 1 ? 'pl-5' : 'pr-4'} sm:px-6 sm:first:pl-0 sm:last:pr-0`}
          >
            <p className="text-xs font-medium text-tp-muted">{k.label}</p>
            <p className="mt-2 font-display text-3xl font-semibold leading-none tracking-tight tabular-nums text-tp-text sm:text-[34px]">
              {k.value}
            </p>
            <p className="mt-2 truncate text-xs text-tp-dim">{k.hint}</p>
          </div>
        ))}
      </section>

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
        <Card className="p-5">
          <h2 className="mb-3 font-display text-sm font-semibold text-tp-text">Executions by Status</h2>
          <ResponsiveContainer width="100%" height={250}>
            <BarChart data={execChartData}>
              <CartesianGrid strokeDasharray="3 3" stroke="var(--chart-grid)" />
              <XAxis dataKey="status" />
              <YAxis allowDecimals={false} />
              <Tooltip />
              <Bar dataKey="count" radius={[6, 6, 0, 0]}>
                {execChartData.map((d) => (
                  <Cell key={d.raw} fill={EXEC_COLORS[d.raw] || '#63B3FF'} />
                ))}
              </Bar>
            </BarChart>
          </ResponsiveContainer>
        </Card>

        <Card className="p-5">
          <h2 className="mb-3 font-display text-sm font-semibold text-tp-text">Defects by Severity</h2>
          <ResponsiveContainer width="100%" height={250}>
            <BarChart data={severityChartData}>
              <CartesianGrid strokeDasharray="3 3" stroke="var(--chart-grid)" />
              <XAxis dataKey="severity" />
              <YAxis allowDecimals={false} />
              <Tooltip />
              <Bar dataKey="count" radius={[6, 6, 0, 0]}>
                {severityChartData.map((d) => (
                  <Cell key={d.raw} fill={SEV_COLORS[d.raw] || '#FB7185'} />
                ))}
              </Bar>
            </BarChart>
          </ResponsiveContainer>
        </Card>
      </div>

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
        {analytics.defectsByModule.length > 0 && (
          <Card className="p-5">
            <h2 className="mb-3 font-display text-sm font-semibold text-tp-text">Defect Concentration by Module</h2>
            <ResponsiveContainer width="100%" height={240}>
              <BarChart data={analytics.defectsByModule} layout="vertical">
                <CartesianGrid strokeDasharray="3 3" stroke="var(--chart-grid)" />
                <XAxis type="number" allowDecimals={false} />
                <YAxis type="category" dataKey="moduleName" width={110} />
                <Tooltip />
                <Bar dataKey="count" fill="#A78BFA" radius={[0, 6, 6, 0]} />
              </BarChart>
            </ResponsiveContainer>
          </Card>
        )}

        {analytics.historicalTrends.length > 0 && (
          <Card className={`p-5 ${analytics.defectsByModule.length === 0 ? 'lg:col-span-2' : ''}`}>
            <h2 className="mb-3 font-display text-sm font-semibold text-tp-text">Cycle / Release Comparison (%)</h2>
            <ResponsiveContainer width="100%" height={240}>
              <LineChart data={analytics.historicalTrends}>
                <CartesianGrid strokeDasharray="3 3" stroke="var(--chart-grid)" />
                <XAxis dataKey="cycleName" />
                <YAxis domain={[0, 100]} unit="%" />
                <Tooltip />
                <Line type="monotone" dataKey="passRatePercent" stroke="#34D399" strokeWidth={2.5} dot={{ r: 3 }} name="Pass %" />
                <Line type="monotone" dataKey="failureRatePercent" stroke="#FB7185" strokeWidth={2.5} dot={{ r: 3 }} name="Fail %" />
              </LineChart>
            </ResponsiveContainer>
          </Card>
        )}
      </div>

      {insights && insights.repeatedlyFailingAndFlakyTests.length > 0 && (
        <Card className="overflow-hidden">
          <div className="border-b border-tp-border px-5 py-3.5">
            <h2 className="font-display text-sm font-semibold text-tp-text">Unstable & Repeatedly Failing Tests</h2>
          </div>
          <div className="overflow-x-auto">
            <table className="min-w-full divide-y divide-tp-border/60 text-sm">
              <thead className="bg-tp-sidebar/80 text-left font-mono text-[11px] uppercase tracking-wider text-tp-dim">
                <tr>
                  <th className="px-5 py-3">Key</th>
                  <th className="px-5 py-3">Test Case</th>
                  <th className="px-5 py-3">Runs</th>
                  <th className="px-5 py-3">Failures</th>
                  <th className="px-5 py-3">Status Flips</th>
                  <th className="px-5 py-3">Flakiness</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-tp-border/50">
                {insights.repeatedlyFailingAndFlakyTests.map((t) => (
                  <tr key={t.testCaseId} className="hover:bg-tp-elevated/40">
                    <td className="px-5 py-3 font-mono text-xs font-semibold text-tp-blue">{t.caseKey}</td>
                    <td className="px-5 py-3 text-tp-text">{t.title}</td>
                    <td className="px-5 py-3 font-mono text-xs text-tp-muted">{t.totalRuns}</td>
                    <td className="px-5 py-3 font-mono text-xs text-tp-danger">{t.failCount}</td>
                    <td className="px-5 py-3 font-mono text-xs text-tp-warning">{t.statusFlips}</td>
                    <td className="px-5 py-3 font-mono text-xs text-tp-violet">{t.flakinessScore.toFixed(2)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </Card>
      )}

      <Card className="p-5">
        <h2 className="mb-4 font-display text-base font-semibold text-tp-text">Explainable Quality Insights</h2>
        <div className="space-y-3">
          {insights?.recommendations.map((rec, i) => (
            <div key={i} className="rounded-xl border border-tp-border bg-tp-sidebar/70 p-4">
              <div className="flex flex-wrap items-center gap-2">
                <StatusBadge value={rec.severity} />
                <span className="font-display text-sm font-semibold text-tp-text">{rec.title}</span>
              </div>
              <p className="mt-1.5 text-xs leading-relaxed text-tp-muted">{rec.explanation}</p>
              <p className="mt-1.5 text-xs font-medium text-tp-blue">Recommendation: {rec.recommendation}</p>
            </div>
          ))}
        </div>
      </Card>
    </div>
  );
};
