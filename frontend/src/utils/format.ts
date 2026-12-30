const LABEL_OVERRIDES: Record<string, string> = {
  ADMIN: 'Admin',
  QA_ENGINEER: 'QA Engineer',
  QA_LEAD: 'QA Lead',
  DEVELOPER: 'Developer',
  OWNER: 'Owner',
  VIEWER: 'Viewer',
  IN_PROGRESS: 'In Progress',
  NOT_RUN: 'Not Run',
  WONT_FIX: "Won't Fix",
  E2E: 'E2E',
  PASS: 'Pass',
  FAIL: 'Fail',
};

export function formatLabel(value?: string | null): string {
  if (!value) return '';
  if (LABEL_OVERRIDES[value]) return LABEL_OVERRIDES[value];
  return value
    .toLowerCase()
    .split('_')
    .map((word) => (word === 'qa' ? 'QA' : word.charAt(0).toUpperCase() + word.slice(1)))
    .join(' ');
}

export function formatRole(role?: string | null): string {
  return formatLabel(role);
}

/**
 * Formats an ISO timestamp into crisp monospaced UTC form:
 * e.g. "2026-12-30 10:42:18 UTC"
 */
export function formatUtcTimestamp(value?: string | Date | null): string {
  if (!value) return '—';
  const d = value instanceof Date ? value : new Date(value);
  if (Number.isNaN(d.getTime())) return String(value);
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${d.getUTCFullYear()}-${pad(d.getUTCMonth() + 1)}-${pad(d.getUTCDate())} ${pad(d.getUTCHours())}:${pad(d.getUTCMinutes())}:${pad(d.getUTCSeconds())} UTC`;
}
