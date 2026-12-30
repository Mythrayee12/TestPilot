import React from 'react';
import { Trash2, X } from 'lucide-react';
import { Button } from './Button';

interface Props {
  count: number;
  label?: string;
  onClear: () => void;
  onDelete: () => void;
  deleting?: boolean;
}

export const BulkActionBar: React.FC<Props> = ({
  count,
  label = 'item',
  onClear,
  onDelete,
  deleting = false,
}) => {
  if (count === 0) return null;

  return (
    <div className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-tp-danger/35 bg-tp-danger/10 px-4 py-2.5 text-sm">
      <div className="flex items-center gap-2 font-medium text-tp-text">
        <span className="rounded-md bg-tp-danger/20 px-2 py-0.5 font-mono text-xs font-semibold text-tp-danger">
          {count}
        </span>
        <span>
          {label}
          {count === 1 ? '' : 's'} selected
        </span>
      </div>
      <div className="flex items-center gap-2">
        <Button size="sm" variant="secondary" onClick={onClear} disabled={deleting}>
          <X className="h-3.5 w-3.5" /> Clear
        </Button>
        <Button size="sm" variant="danger" onClick={onDelete} loading={deleting}>
          <Trash2 className="h-3.5 w-3.5" /> Delete Selected
        </Button>
      </div>
    </div>
  );
};
