import React from 'react';
import { ChevronLeft, ChevronRight } from 'lucide-react';
import { Button } from './Button';

export const Pagination: React.FC<{
  page: number;
  totalPages: number;
  totalElements: number;
  onPageChange: (page: number) => void;
}> = ({ page, totalPages, totalElements, onPageChange }) => {
  if (totalPages <= 1) return null;
  return (
    <div className="flex flex-wrap items-center justify-between gap-3 border-t border-tp-border px-4 py-3 text-xs text-tp-muted">
      <span>
        Page <span className="font-mono text-tp-text">{page + 1}</span> of{' '}
        <span className="font-mono text-tp-text">{totalPages}</span> ·{' '}
        <span className="font-mono text-tp-text">{totalElements}</span> total
      </span>
      <div className="flex items-center gap-2">
        <Button variant="secondary" size="sm" disabled={page <= 0} onClick={() => onPageChange(page - 1)}>
          <ChevronLeft className="h-3.5 w-3.5" /> Prev
        </Button>
        <Button
          variant="secondary"
          size="sm"
          disabled={page + 1 >= totalPages}
          onClick={() => onPageChange(page + 1)}
        >
          Next <ChevronRight className="h-3.5 w-3.5" />
        </Button>
      </div>
    </div>
  );
};
