import React from 'react';
import { formatLabel } from '../utils/format';

const STYLE_MAP: Record<string, string> = {
  ACTIVE: 'border-tp-success/35 bg-tp-success/10 text-tp-success',
  PASS: 'border-tp-success/35 bg-tp-success/10 text-tp-success',
  RESOLVED: 'border-tp-success/35 bg-tp-success/10 text-tp-success',
  VERIFIED: 'border-teal-500/35 bg-teal-500/10 text-teal-600 dark:text-teal-300',
  COMPLETED: 'border-tp-success/35 bg-tp-success/10 text-tp-success',
  FAIL: 'border-tp-danger/40 bg-tp-danger/10 text-tp-danger',
  CRITICAL: 'border-tp-danger/50 bg-tp-danger/15 text-rose-700 dark:text-rose-300',
  REOPENED: 'border-tp-danger/40 bg-tp-danger/10 text-tp-danger',
  HIGH: 'border-orange-500/35 bg-orange-500/10 text-orange-700 dark:text-orange-300',
  BLOCKED: 'border-tp-warning/40 bg-tp-warning/10 text-amber-700 dark:text-amber-300',
  WARNING: 'border-tp-warning/40 bg-tp-warning/10 text-amber-700 dark:text-amber-300',
  MEDIUM: 'border-tp-blue/35 bg-tp-blue/10 text-tp-blue',
  IN_PROGRESS: 'border-tp-blue/35 bg-tp-blue/10 text-tp-blue',
  OPEN: 'border-sky-500/35 bg-sky-500/10 text-sky-700 dark:text-sky-300',
  INFO: 'border-tp-blue/35 bg-tp-blue/10 text-tp-blue',
  ADMIN: 'border-tp-violet/40 bg-tp-violet/15 text-violet-700 dark:text-violet-300',
  OWNER: 'border-tp-violet/40 bg-tp-violet/15 text-violet-700 dark:text-violet-300',
  QA_LEAD: 'border-tp-blue/35 bg-tp-blue/10 text-tp-blue',
  QA_ENGINEER: 'border-tp-blue/35 bg-tp-blue/10 text-sky-700 dark:text-sky-300',
  DEVELOPER: 'border-tp-success/35 bg-tp-success/10 text-emerald-700 dark:text-emerald-300',
  VIEWER: 'border-tp-border bg-tp-elevated text-tp-muted',
  PLANNED: 'border-tp-border bg-tp-elevated/80 text-tp-muted',
  DRAFT: 'border-tp-border bg-tp-elevated/80 text-tp-muted',
  LOW: 'border-tp-border bg-tp-elevated/80 text-tp-muted',
  SKIPPED: 'border-tp-border bg-tp-elevated/80 text-tp-muted',
  NOT_RUN: 'border-tp-border bg-tp-elevated/60 text-tp-dim',
  ARCHIVED: 'border-tp-border bg-tp-elevated/60 text-tp-dim',
  CLOSED: 'border-tp-border bg-tp-elevated/70 text-tp-muted',
  ABORTED: 'border-tp-border bg-tp-elevated/60 text-tp-dim',
  WONT_FIX: 'border-tp-border bg-tp-elevated/60 text-tp-dim',
  DUPLICATE: 'border-tp-border bg-tp-elevated/60 text-tp-dim',
};

const DOT_COLOR: Record<string, string> = {
  ACTIVE: 'bg-tp-success',
  PASS: 'bg-tp-success',
  RESOLVED: 'bg-tp-success',
  COMPLETED: 'bg-tp-success',
  FAIL: 'bg-tp-danger',
  CRITICAL: 'bg-tp-danger',
  REOPENED: 'bg-tp-danger',
  BLOCKED: 'bg-tp-warning',
  HIGH: 'bg-orange-500',
  IN_PROGRESS: 'bg-tp-blue',
  OPEN: 'bg-sky-500',
  MEDIUM: 'bg-tp-blue',
};

export const StatusBadge: React.FC<{ value: string; dot?: boolean }> = ({ value, dot = false }) => {
  const cls = STYLE_MAP[value] || 'border-tp-border bg-tp-elevated/70 text-tp-muted';
  const dotCls = DOT_COLOR[value];
  return (
    <span
      className={`inline-flex items-center gap-1.5 whitespace-nowrap rounded-full border px-2.5 py-0.5 text-[11px] font-medium tracking-wide ${cls}`}
    >
      {dot && dotCls && <span className={`h-1.5 w-1.5 rounded-full ${dotCls}`} aria-hidden="true" />}
      {formatLabel(value)}
    </span>
  );
};
