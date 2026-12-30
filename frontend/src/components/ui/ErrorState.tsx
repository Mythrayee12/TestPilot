import React from 'react';
import { AlertTriangle } from 'lucide-react';
import { Button } from './Button';

export const ErrorState: React.FC<{ message: string; onRetry?: () => void }> = ({ message, onRetry }) => (
  <div
    className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-tp-danger/35 bg-tp-danger/10 px-4 py-3 text-sm text-rose-700 dark:text-rose-200"
    role="alert"
  >
    <div className="flex items-center gap-2.5">
      <AlertTriangle className="h-4 w-4 shrink-0 text-tp-danger" />
      <span>{message}</span>
    </div>
    {onRetry && (
      <Button type="button" variant="secondary" size="sm" onClick={onRetry}>
        Retry
      </Button>
    )}
  </div>
);
