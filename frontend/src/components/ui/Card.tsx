import React from 'react';

export const Card: React.FC<{ children: React.ReactNode; className?: string }> = ({
  children,
  className = '',
}) => <div className={`card ${className}`}>{children}</div>;

export const MetricCard: React.FC<{
  label: string;
  value: string | number;
  hint?: string;
  accent?: 'blue' | 'violet' | 'success' | 'warning' | 'danger' | 'neutral';
  loading?: boolean;
}> = ({ label, value, hint, accent = 'neutral', loading = false }) => {
  const topBar: Record<string, string> = {
    neutral: 'bg-tp-border-strong/70',
    blue: 'bg-tp-blue/70',
    violet: 'bg-tp-violet/70',
    success: 'bg-tp-success/75',
    warning: 'bg-tp-warning/75',
    danger: 'bg-tp-danger/75',
  };

  const valueTone: Record<string, string> = {
    neutral: 'text-tp-text',
    blue: 'text-tp-text',
    violet: 'text-tp-text',
    success: 'text-tp-success',
    warning: 'text-tp-warning',
    danger: 'text-tp-danger',
  };

  const numericValue = typeof value === 'number' ? value : Number.parseFloat(String(value));
  const isZero = !Number.isNaN(numericValue) && numericValue === 0;

  return (
    <div className="card relative flex h-full flex-col justify-between overflow-hidden px-5 pb-5 pt-4 transition duration-150 hover:border-tp-border-strong">
      <span
        aria-hidden="true"
        className={`absolute inset-x-0 top-0 h-[2px] ${topBar[accent]}`}
      />
      <p className="truncate font-mono text-[11px] font-medium uppercase tracking-[0.08em] text-tp-muted">
        {label}
      </p>
      <div className="mt-4">
        {loading ? (
          <div className="h-9 w-16 animate-pulse rounded bg-tp-elevated" />
        ) : (
          <p
            className={`font-display text-[34px] font-semibold leading-none tracking-tight tabular-nums ${
              isZero ? 'text-tp-text' : valueTone[accent]
            }`}
          >
            {value}
          </p>
        )}
        {hint && <p className="mt-2.5 truncate text-xs text-tp-dim">{hint}</p>}
      </div>
    </div>
  );
};
