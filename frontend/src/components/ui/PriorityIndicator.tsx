import React from 'react';
import { formatLabel } from '../../utils/format';

const CONFIG: Record<string, { bars: number; color: string }> = {
  LOW: { bars: 1, color: 'bg-tp-dim' },
  MEDIUM: { bars: 2, color: 'bg-tp-blue' },
  HIGH: { bars: 3, color: 'bg-tp-warning' },
  CRITICAL: { bars: 4, color: 'bg-tp-danger' },
};

export const PriorityIndicator: React.FC<{ value: string }> = ({ value }) => {
  const cfg = CONFIG[value] || { bars: 1, color: 'bg-tp-dim' };
  return (
    <span className="inline-flex items-center gap-1.5 whitespace-nowrap text-xs font-medium text-tp-muted">
      <span className="inline-flex items-end gap-[2px]" aria-hidden="true">
        {[1, 2, 3, 4].map((level) => (
          <span
            key={level}
            className={`w-[3px] rounded-sm ${level <= cfg.bars ? cfg.color : 'bg-tp-border'}`}
            style={{ height: `${5 + level * 2.5}px` }}
          />
        ))}
      </span>
      <span className={value === 'CRITICAL' ? 'text-tp-danger' : 'text-tp-text'}>{formatLabel(value)}</span>
    </span>
  );
};
