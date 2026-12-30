import React, { useEffect, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  Bar,
  BarChart,
  CartesianGrid,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import { api } from '../api/client';
import type { CycleTrendPoint, ProjectAnalytics, ProjectResponse } from '../api/types';
import { ErrorState } from '../components/ui/ErrorState';
import { Select } from '../components/ui/Select';
import { WorkflowStepper, type WorkflowStage } from '../components/ui/WorkflowStepper';
import { useAuth } from '../context/AuthContext';

type RangeKey = 'all' | '7d' | '30d' | '90d';
type ViewTab = 'chart' | 'table';

const STATUS_STYLE: Record<string, string> = {
  Healthy: 'text-tp-success',
  Active: 'text-tp-blue',
  'On Track': 'border-tp-success/35 bg-tp-success/10 text-tp-success',
  'Needs Review': 'text-tp-warning',
  Critical: 'text-tp-danger',
  'No Data': 'text-tp-dim',
};

const OverviewSkeleton: React.FC = () => (
  <div className="space-y-6" aria-busy="true" aria-label="Loading overview">
    <div className="grid grid-cols-2 divide-y divide-tp-border border-y border-tp-border py-5 sm:grid-cols-4 sm:divide-x sm:divide-y-0">
      {[0, 1, 2, 3].map((i) => (
        <div key={i} className="space-y-2.5 px-4 py-2 first:pl-0">
          <div className="h-3 w-20 animate-pulse rounded bg-tp-elevated" />
          <div className="h-8 w-16 animate-pulse rounded bg-tp-elevated" />
          <div className="h-3 w-24 animate-pulse rounded bg-tp-elevated" />
        </div>
      ))}
    </div>
    <div className="h-20 w-full animate-pulse rounded-xl bg-tp-elevated/70" />
    <div className="h-64 w-full animate-pulse rounded-2xl bg-tp-elevated/60" />
  </div>
);

export const DashboardPage: React.FC = () => {
  const { user } = useAuth();
  const [projects, setProjects] = useState<ProjectResponse[]>([]);
  const [allTrends, setAllTrends] = useState<CycleTrendPoint[]>([]);
  const [totals, setTotals] = useState({
    totalCases: 0,
    passed: 0,
    failed: 0,
    blocked: 0,
    skipped: 0,
    openDefects: 0,
    totalExecs: 0,
    passRate: 0,
  });
  const [range, setRange] = useState<RangeKey>('all');
  const [activeTab, setActiveTab] = useState<ViewTab>('chart');
  const [hoveredStatus, setHoveredStatus] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const load = async () => {
    setLoading(true);
    setError('');
    try {
      const res = await api.projects.list({ status: 'ACTIVE', size: 12 });
      setProjects(res.content);

      const analyticsList: ProjectAnalytics[] = await Promise.all(
        res.content.map((p) => api.analytics.get(p.id)),
      );

      const totalCases = analyticsList.reduce((acc, a) => acc + a.totalTestCases, 0);
      const passed = analyticsList.reduce((acc, a) => acc + (a.executionsByStatus.PASS || 0), 0);
      const failed = analyticsList.reduce((acc, a) => acc + (a.executionsByStatus.FAIL || 0), 0);
      const blocked = analyticsList.reduce((acc, a) => acc + (a.executionsByStatus.BLOCKED || 0), 0);
      const skipped = analyticsList.reduce((acc, a) => acc + (a.executionsByStatus.SKIPPED || 0), 0);
      const totalExecs = analyticsList.reduce((acc, a) => acc + a.totalExecutions, 0);
      const openDefects = analyticsList.reduce(
        (acc, a) =>
          acc +
          (a.defectsByStatus.OPEN || 0) +
          (a.defectsByStatus.IN_PROGRESS || 0) +
          (a.defectsByStatus.REOPENED || 0) +
          (a.defectsByStatus.BLOCKED || 0),
        0,
      );
      const passRate = totalExecs === 0 ? 0 : Math.round((passed / totalExecs) * 1000) / 10;

      setTotals({ totalCases, passed, failed, blocked, skipped, openDefects, totalExecs, passRate });
      setAllTrends(analyticsList.flatMap((a) => a.historicalTrends));
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load overview');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, []);

  const filteredTrends = useMemo(() => {
    if (range === 'all') return allTrends;
    const days = range === '7d' ? 7 : range === '30d' ? 30 : 90;
    const cutoff = Date.now() - days * 86_400_000;
    return allTrends.filter((t) => !t.startDate || new Date(t.startDate).getTime() >= cutoff);
  }, [allTrends, range]);

  const metrics = useMemo(() => {
    const useFiltered = range !== 'all';
    const passed = useFiltered ? filteredTrends.reduce((a, t) => a + t.passed, 0) : totals.passed;
    const failed = useFiltered ? filteredTrends.reduce((a, t) => a + t.failed, 0) : totals.failed;
    const blocked = useFiltered ? filteredTrends.reduce((a, t) => a + t.blocked, 0) : totals.blocked;
    const skipped = useFiltered ? filteredTrends.reduce((a, t) => a + t.skipped, 0) : totals.skipped;
    const totalRuns = useFiltered
      ? filteredTrends.reduce((a, t) => a + t.total, 0)
      : totals.totalExecs;
    const passRate = totalRuns === 0 ? 0 : Math.round((passed / totalRuns) * 1000) / 10;

    return { passed, failed, blocked, skipped, totalRuns, passRate };
  }, [range, filteredTrends, totals]);

  const primaryProject = projects[0] || null;
  const hasCases = totals.totalCases > 0;
  const hasExecs = metrics.totalRuns > 0;

  const workflowStages: WorkflowStage[] = primaryProject
    ? [
        {
          step: '01',
          title: 'Create Test Cases',
          description: 'Steps and expected results.',
          to: `/projects/${primaryProject.id}/test-cases`,
          status: hasCases ? 'completed' : 'active',
        },
        {
          step: '02',
          title: 'Run a Test Cycle',
          description: 'Log runs or connect Playwright.',
          to: `/projects/${primaryProject.id}/executions`,
          status: totals.totalExecs > 0 ? 'completed' : hasCases ? 'active' : 'upcoming',
        },
        {
          step: '03',
          title: 'Review Analytics',
          description: 'Trends, defects, and insights.',
          to: `/projects/${primaryProject.id}/analytics`,
          status: totals.totalExecs > 0 ? 'active' : 'upcoming',
        },
      ]
    : [];

  const kpis = [
    {
      label: 'Test Cases',
      value: totals.totalCases,
      status: totals.totalCases > 0 ? 'Active' : 'No Data',
      note: `${projects.length} active project${projects.length === 1 ? '' : 's'}`,
    },
    {
      label: 'Pass Rate',
      value: hasExecs ? `${metrics.passRate}%` : '—',
      status: !hasExecs ? 'No Data' : metrics.passRate >= 85 ? 'Healthy' : 'Needs Review',
      note: `${metrics.passed} passed of ${metrics.totalRuns}`,
    },
    {
      label: 'Failed Runs',
      value: metrics.failed,
      status: !hasExecs ? 'No Data' : metrics.failed === 0 ? 'Healthy' : 'Needs Review',
      note: `${metrics.blocked} blocked`,
    },
    {
      label: 'Open Defects',
      value: totals.openDefects,
      status: totals.openDefects === 0 ? 'Healthy' : totals.openDefects >= 5 ? 'Critical' : 'Needs Review',
      note: 'Across active projects',
    },
  ];

  const segments = [
    { label: 'Passed', count: metrics.passed, color: '#10D39A' },
    { label: 'Failed', count: metrics.failed, color: '#FB7185' },
    { label: 'Blocked', count: metrics.blocked, color: '#FBBF24' },
    { label: 'Skipped', count: metrics.skipped, color: '#64748B' },
  ];

  return (
    <div className="space-y-8">
      {/* Open editorial header (no box) */}
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="font-display text-2xl font-semibold tracking-tight text-tp-text sm:text-[28px]">
            Dashboard
          </h1>
          <p className="mt-1 text-sm text-tp-muted">
            {user?.fullName ? `Welcome back, ${user.fullName}.` : 'Track tests, defects, and release quality.'}
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <Select
            className="w-36"
            size="sm"
            ariaLabel="Date range"
            value={range}
            onChange={(v) => setRange(v as RangeKey)}
            options={[
              { value: 'all', label: 'All cycles' },
              { value: '7d', label: 'Last 7 days' },
              { value: '30d', label: 'Last 30 days' },
              { value: '90d', label: 'Last 90 days' },
            ]}
          />
          <Link to="/projects" className="btn-primary !py-1.5 !text-xs">
            Manage Projects
          </Link>
        </div>
      </div>

      {error && <ErrorState message={error} onRetry={load} />}

      {loading ? (
        <OverviewSkeleton />
      ) : (
        <>
          {/* Seamless single horizontal KPI strip separated by hairlines — zero separate boxes */}
          <section
            aria-label="Key quality metrics"
            className="grid grid-cols-2 border-y border-tp-border/80 sm:grid-cols-4 sm:divide-x sm:divide-tp-border/80"
          >
            {kpis.map((k, idx) => (
              <div
                key={k.label}
                className={`py-5 ${idx % 2 === 1 ? 'pl-5' : 'pr-4'} sm:px-6 sm:first:pl-0 sm:last:pr-0`}
              >
                <div className="flex items-center justify-between gap-2">
                  <p className="text-xs font-medium text-tp-muted">{k.label}</p>
                  <span className={`text-[11px] font-medium ${STATUS_STYLE[k.status]}`}>
                    {k.status}
                  </span>
                </div>
                <p className="mt-2 font-display text-3xl font-semibold leading-none tracking-tight tabular-nums text-tp-text sm:text-[34px]">
                  {k.value}
                </p>
                <p className="mt-2 truncate text-xs text-tp-dim">{k.note}</p>
              </div>
            ))}
          </section>

          {/* Connected 3-step workflow arrow progress bar directly on canvas */}
          {primaryProject && (
            <WorkflowStepper
              projectName={primaryProject.name}
              projectKey={primaryProject.projectKey}
              stages={workflowStages}
            />
          )}

          {/* Interactive stacked distribution bar (no outer card box!) */}
          <section aria-label="Execution result distribution" className="space-y-3">
            <div className="flex flex-wrap items-baseline justify-between gap-2">
              <h2 className="font-display text-sm font-semibold text-tp-text">Result Breakdown</h2>
              <span className="font-mono text-xs text-tp-dim">{metrics.totalRuns} total runs</span>
            </div>

            {/* Interactive proportional bar */}
            <div className="flex h-3 w-full overflow-hidden rounded-full bg-tp-elevated/80">
              {metrics.totalRuns > 0 &&
                segments.map((seg) => {
                  const pct = (seg.count / metrics.totalRuns) * 100;
                  if (pct === 0) return null;
                  const dimmed = hoveredStatus !== null && hoveredStatus !== seg.label;
                  return (
                    <div
                      key={seg.label}
                      onMouseEnter={() => setHoveredStatus(seg.label)}
                      onMouseLeave={() => setHoveredStatus(null)}
                      style={{ width: `${pct}%`, backgroundColor: seg.color }}
                      className={`h-full transition-opacity duration-150 ${dimmed ? 'opacity-30' : 'opacity-100'}`}
                      title={`${seg.label}: ${seg.count} (${Math.round(pct)}%)`}
                    />
                  );
                })}
            </div>

            {/* Interactive legend pills */}
            <div className="flex flex-wrap items-center gap-x-6 gap-y-2 text-xs">
              {segments.map((seg) => {
                const pct = metrics.totalRuns === 0 ? 0 : Math.round((seg.count / metrics.totalRuns) * 100);
                const active = hoveredStatus === seg.label;
                return (
                  <button
                    key={seg.label}
                    type="button"
                    onMouseEnter={() => setHoveredStatus(seg.label)}
                    onMouseLeave={() => setHoveredStatus(null)}
                    onFocus={() => setHoveredStatus(seg.label)}
                    onBlur={() => setHoveredStatus(null)}
                    className={`inline-flex items-center gap-2 rounded-md py-0.5 transition ${
                      active ? 'text-tp-text' : 'text-tp-muted hover:text-tp-text'
                    }`}
                  >
                    <span className="h-2 w-2 rounded-full" style={{ backgroundColor: seg.color }} aria-hidden="true" />
                    <span className="font-medium">{seg.label}</span>
                    <span className="font-mono tabular-nums text-tp-dim">
                      {seg.count} ({pct}%)
                    </span>
                  </button>
                );
              })}
            </div>
          </section>

          {/* Single interactive Trend / Data Table panel with segmented tabs */}
          <section className="card overflow-hidden">
            <div className="flex flex-wrap items-center justify-between gap-3 border-b border-tp-border/70 px-5 py-3.5">
              <div>
                <h2 className="font-display text-sm font-semibold text-tp-text">Execution Trend</h2>
                <p className="text-xs text-tp-dim">
                  {filteredTrends.length} cycle{filteredTrends.length === 1 ? '' : 's'} · switch between chart and table
                </p>
              </div>

              <div className="flex items-center gap-3">
                <div
                  role="tablist"
                  aria-label="Trend display mode"
                  className="inline-flex rounded-xl border border-tp-border bg-tp-sidebar/80 p-0.5 text-xs"
                >
                  <button
                    type="button"
                    role="tab"
                    aria-selected={activeTab === 'chart'}
                    onClick={() => setActiveTab('chart')}
                    className={`rounded-lg px-3 py-1 font-medium transition ${
                      activeTab === 'chart'
                        ? 'bg-tp-card text-tp-text shadow-sm'
                        : 'text-tp-dim hover:text-tp-text'
                    }`}
                  >
                    Chart
                  </button>
                  <button
                    type="button"
                    role="tab"
                    aria-selected={activeTab === 'table'}
                    onClick={() => setActiveTab('table')}
                    className={`rounded-lg px-3 py-1 font-medium transition ${
                      activeTab === 'table'
                        ? 'bg-tp-card text-tp-text shadow-sm'
                        : 'text-tp-dim hover:text-tp-text'
                    }`}
                  >
                    Data Table
                  </button>
                </div>
                {primaryProject && (
                  <Link to={`/projects/${primaryProject.id}/analytics`} className="hidden text-xs font-medium text-tp-blue hover:underline sm:inline">
                    Full Analytics →
                  </Link>
                )}
              </div>
            </div>

            {filteredTrends.length === 0 ? (
              <div className="flex flex-col items-start justify-between gap-3 px-5 py-10 sm:flex-row sm:items-center">
                <div>
                  <p className="text-sm font-medium text-tp-text">No runs in this range</p>
                  <p className="mt-0.5 text-xs text-tp-dim">Run a test cycle to populate the trend and table.</p>
                </div>
                {primaryProject && (
                  <Link to={`/projects/${primaryProject.id}/executions`} className="btn-secondary !py-1.5 !text-xs">
                    Start cycle
                  </Link>
                )}
              </div>
            ) : activeTab === 'chart' ? (
              <div className="overflow-x-auto p-5">
                <div className="mb-3 flex flex-wrap items-center gap-4 text-[11px] text-tp-muted">
                  <span className="inline-flex items-center gap-1.5">
                    <span className="h-2 w-2 rounded-full bg-[#10D39A]" /> Passed
                  </span>
                  <span className="inline-flex items-center gap-1.5">
                    <span className="h-2 w-2 rounded-full bg-[#FB7185]" /> Failed
                  </span>
                  <span className="inline-flex items-center gap-1.5">
                    <span className="h-2 w-2 rounded-full bg-[#FBBF24]" /> Blocked
                  </span>
                </div>
                <div style={{ minWidth: filteredTrends.length > 8 ? `${filteredTrends.length * 72}px` : '100%' }}>
                  <ResponsiveContainer width="100%" height={240}>
                    <BarChart data={filteredTrends} barCategoryGap="30%">
                      <CartesianGrid strokeDasharray="3 3" stroke="var(--chart-grid)" vertical={false} />
                      <XAxis
                        dataKey="cycleName"
                        axisLine={false}
                        tickLine={false}
                        tick={{ fontSize: 11, fill: 'var(--text-dim)' }}
                        interval={0}
                        tickFormatter={(v: string) => (v.length > 14 ? `${v.slice(0, 12)}…` : v)}
                      />
                      <YAxis
                        allowDecimals={false}
                        axisLine={false}
                        tickLine={false}
                        tick={{ fontSize: 11, fill: 'var(--text-dim)' }}
                      />
                      <Tooltip
                        cursor={{ fill: 'rgba(99, 179, 255, 0.08)', radius: 6 }}
                        content={({ active, payload, label }) => {
                          if (!active || !payload || payload.length === 0) return null;
                          return (
                            <div className="rounded-xl border border-tp-border bg-tp-card/95 px-3.5 py-2.5 text-xs shadow-xl backdrop-blur-sm">
                              <p className="mb-1.5 font-medium text-tp-text">{label}</p>
                              <ul className="space-y-1">
                                {payload.map((entry) => (
                                  <li key={String(entry.dataKey)} className="flex items-center justify-between gap-4">
                                    <span className="inline-flex items-center gap-1.5 text-tp-muted">
                                      <span
                                        className="h-2 w-2 rounded-full"
                                        style={{ backgroundColor: entry.color }}
                                      />
                                      {entry.name}
                                    </span>
                                    <span className="font-mono font-semibold tabular-nums text-tp-text">
                                      {entry.value}
                                    </span>
                                  </li>
                                ))}
                              </ul>
                            </div>
                          );
                        }}
                      />
                      <Bar dataKey="passed" name="Passed" stackId="a" fill="#10D39A" maxBarSize={32} />
                      <Bar dataKey="failed" name="Failed" stackId="a" fill="#FB7185" maxBarSize={32} />
                      <Bar dataKey="blocked" name="Blocked" stackId="a" fill="#FBBF24" radius={[4, 4, 0, 0]} maxBarSize={32} />
                    </BarChart>
                  </ResponsiveContainer>
                </div>
              </div>
            ) : (
              <div className="overflow-x-auto">
                <table className="min-w-full divide-y divide-tp-border/60 text-left text-xs">
                  <thead className="bg-tp-sidebar/70 font-mono text-[11px] uppercase tracking-wider text-tp-dim">
                    <tr>
                      <th scope="col" className="px-5 py-2.5">Cycle</th>
                      <th scope="col" className="px-5 py-2.5">Passed</th>
                      <th scope="col" className="px-5 py-2.5">Failed</th>
                      <th scope="col" className="px-5 py-2.5">Blocked</th>
                      <th scope="col" className="px-5 py-2.5">Pass Rate</th>
                      <th scope="col" className="px-5 py-2.5">Status</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-tp-border/50">
                    {filteredTrends.map((t) => {
                      const status = t.passRatePercent >= 85 ? 'On Track' : 'Needs Review';
                      return (
                        <tr key={t.cycleId} className="hover:bg-tp-elevated/45">
                          <td className="px-5 py-2.5 font-medium text-tp-text">{t.cycleName}</td>
                          <td className="px-5 py-2.5 font-mono tabular-nums text-tp-text">{t.passed}</td>
                          <td className="px-5 py-2.5 font-mono tabular-nums text-tp-text">{t.failed}</td>
                          <td className="px-5 py-2.5 font-mono tabular-nums text-tp-text">{t.blocked}</td>
                          <td className="px-5 py-2.5 font-mono tabular-nums text-tp-text">{t.passRatePercent}%</td>
                          <td className="px-5 py-2.5">
                            <span className={`inline-flex rounded-full border px-2 py-0.5 text-[11px] font-medium ${STATUS_STYLE[status]}`}>
                              {status}
                            </span>
                          </td>
                        </tr>
                      );
                    })}
                  </tbody>
                </table>
              </div>
            )}
          </section>
        </>
      )}
    </div>
  );
};
