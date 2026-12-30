import React, { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';

export const DropdownMenu: React.FC<{
  trigger: React.ReactNode;
  children: React.ReactNode;
  align?: 'left' | 'right';
  widthClass?: string;
}> = ({ trigger, children, align = 'right', widthClass = 'w-64' }) => {
  const [open, setOpen] = useState(false);
  const ref = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (!open) return;
    const onDoc = (e: MouseEvent) => {
      if (ref.current && !ref.current.contains(e.target as Node)) setOpen(false);
    };
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') setOpen(false);
    };
    document.addEventListener('mousedown', onDoc);
    window.addEventListener('keydown', onKey);
    return () => {
      document.removeEventListener('mousedown', onDoc);
      window.removeEventListener('keydown', onKey);
    };
  }, [open]);

  return (
    <div ref={ref} className="relative">
      <div onClick={() => setOpen((o) => !o)}>{trigger}</div>
      {open && (
        <div
          role="menu"
          className={`absolute top-full z-50 mt-2.5 ${
            align === 'right' ? 'right-0 dropdown-panel' : 'left-0 dropdown-panel-left'
          } ${widthClass} overflow-hidden rounded-2xl border border-tp-border/90 bg-tp-card p-1.5 shadow-dropdown`}
          onClick={() => setOpen(false)}
        >
          {children}
        </div>
      )}
    </div>
  );
};

interface DropdownItemProps {
  icon?: React.ReactNode;
  label: React.ReactNode;
  sublabel?: React.ReactNode;
  active?: boolean;
  danger?: boolean;
  to?: string;
  onClick?: () => void;
  trailing?: React.ReactNode;
}

export const DropdownItem: React.FC<DropdownItemProps> = ({
  icon,
  label,
  sublabel,
  active = false,
  danger = false,
  to,
  onClick,
  trailing,
}) => {
  const classes = `group relative flex w-full items-center justify-between gap-3 rounded-xl px-3 py-2.5 text-left text-[13px] font-medium transition duration-150 ${
    danger
      ? 'text-tp-danger hover:bg-tp-danger/10'
      : active
        ? 'bg-tp-elevated/90 text-tp-text'
        : 'text-tp-muted hover:bg-tp-elevated/75 hover:text-tp-text'
  }`;

  const inner = (
    <>
      {/* Curved left-edge active/hover indicator bar */}
      <span
        aria-hidden="true"
        className={`absolute left-1 top-1/2 h-5 w-[3px] -translate-y-1/2 rounded-full transition-opacity duration-150 ${
          danger ? 'bg-tp-danger' : 'bg-tp-text dark:bg-tp-blue'
        } ${active ? 'opacity-100' : 'opacity-0 group-hover:opacity-100'}`}
      />
      <span className="flex min-w-0 items-center gap-3 pl-1">
        {icon && (
          <span
            className={`shrink-0 transition-colors duration-150 ${
              danger
                ? 'text-tp-danger'
                : active
                  ? 'text-tp-text dark:text-tp-blue'
                  : 'text-tp-dim group-hover:text-tp-text dark:group-hover:text-tp-blue'
            }`}
          >
            {icon}
          </span>
        )}
        <span className="flex min-w-0 flex-col">
          <span className="truncate leading-tight">{label}</span>
          {sublabel && <span className="mt-0.5 truncate font-mono text-[10px] text-tp-dim">{sublabel}</span>}
        </span>
      </span>
      {trailing && <span className="shrink-0">{trailing}</span>}
    </>
  );

  if (to) {
    return (
      <Link to={to} role="menuitem" className={classes} onClick={onClick}>
        {inner}
      </Link>
    );
  }

  return (
    <button type="button" role="menuitem" className={classes} onClick={onClick}>
      {inner}
    </button>
  );
};

export const DropdownDivider: React.FC = () => (
  <div className="mx-2 my-1.5 h-px bg-tp-border/80" role="separator" />
);
