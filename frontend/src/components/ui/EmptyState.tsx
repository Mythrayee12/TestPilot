import React from 'react';

export const EmptyState: React.FC<{
  title: string;
  description: string;
  action?: React.ReactNode;
}> = ({ title, description, action }) => (
  <div className="flex flex-col items-center justify-center rounded-xl border border-dashed border-tp-border bg-tp-elevated/35 px-6 py-10 text-center">
    <p className="font-display text-sm font-semibold text-tp-text">{title}</p>
    <p className="mt-1 max-w-sm text-xs leading-relaxed text-tp-muted">{description}</p>
    {action && <div className="mt-4">{action}</div>}
  </div>
);
