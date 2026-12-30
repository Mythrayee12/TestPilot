import { useEffect, useLayoutEffect, useRef, useState } from 'react';
import { createPortal } from 'react-dom';
import { Check, ChevronDown } from 'lucide-react';

export interface SelectOption<T extends string = string> {
  value: T;
  label: string;
  sublabel?: string;
  disabled?: boolean;
}

interface SelectProps<T extends string = string> {
  value: T;
  onChange: (value: T) => void;
  options: SelectOption<T>[];
  placeholder?: string;
  ariaLabel?: string;
  id?: string;
  className?: string;
  buttonClassName?: string;
  disabled?: boolean;
  size?: 'sm' | 'md' | 'lg';
  menuMinWidth?: number;
}

export function Select<T extends string = string>({
  value,
  onChange,
  options,
  placeholder = 'Select...',
  ariaLabel,
  id,
  className = '',
  buttonClassName = '',
  disabled = false,
  size = 'md',
  menuMinWidth,
}: SelectProps<T>) {
  const [open, setOpen] = useState(false);
  const [activeIndex, setActiveIndex] = useState(-1);
  const triggerRef = useRef<HTMLButtonElement>(null);
  const menuRef = useRef<HTMLDivElement>(null);
  const [pos, setPos] = useState<{ top: number; left: number; width: number; maxHeight: number } | null>(null);

  const selected = options.find((o) => o.value === value);

  const updatePosition = () => {
    const el = triggerRef.current;
    if (!el) return;
    const rect = el.getBoundingClientRect();
    const width = Math.max(rect.width, menuMinWidth ?? 180);
    const spaceBelow = window.innerHeight - rect.bottom - 12;
    const spaceAbove = rect.top - 12;
    const estimatedHeight = Math.min(options.length * 42 + 16, 280);
    const openUp = spaceBelow < Math.min(estimatedHeight, 200) && spaceAbove > spaceBelow;
    const maxHeight = Math.max(120, Math.min(280, openUp ? spaceAbove : spaceBelow));
    const top = openUp ? rect.top - 8 : rect.bottom + 8;

    let left = rect.left;
    if (left + width > window.innerWidth - 12) {
      left = Math.max(12, window.innerWidth - width - 12);
    }

    setPos({
      top: openUp ? Math.max(12, top - Math.min(estimatedHeight, maxHeight)) : top,
      left,
      width,
      maxHeight,
    });
  };

  useLayoutEffect(() => {
    if (!open) return;
    updatePosition();
    const idx = options.findIndex((o) => o.value === value);
    setActiveIndex(idx >= 0 ? idx : 0);
  }, [open, options.length, value]);

  useEffect(() => {
    if (!open) return;
    const onDoc = (e: MouseEvent) => {
      const target = e.target as Node;
      if (triggerRef.current?.contains(target) || menuRef.current?.contains(target)) return;
      setOpen(false);
    };
    const onScrollOrResize = () => updatePosition();
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') {
        e.preventDefault();
        setOpen(false);
        triggerRef.current?.focus();
      } else if (e.key === 'ArrowDown') {
        e.preventDefault();
        setActiveIndex((prev) => {
          const next = prev + 1;
          return next >= options.length ? 0 : next;
        });
      } else if (e.key === 'ArrowUp') {
        e.preventDefault();
        setActiveIndex((prev) => {
          const next = prev - 1;
          return next < 0 ? options.length - 1 : next;
        });
      } else if (e.key === 'Enter' || e.key === ' ') {
        if (activeIndex >= 0 && options[activeIndex] && !options[activeIndex].disabled) {
          e.preventDefault();
          onChange(options[activeIndex].value);
          setOpen(false);
          triggerRef.current?.focus();
        }
      }
    };
    document.addEventListener('mousedown', onDoc);
    window.addEventListener('resize', onScrollOrResize);
    window.addEventListener('scroll', onScrollOrResize, true);
    window.addEventListener('keydown', onKey);
    return () => {
      document.removeEventListener('mousedown', onDoc);
      window.removeEventListener('resize', onScrollOrResize);
      window.removeEventListener('scroll', onScrollOrResize, true);
      window.removeEventListener('keydown', onKey);
    };
  }, [open, activeIndex, options, onChange]);

  const sizeClass =
    size === 'sm'
      ? 'h-8 px-2.5 text-xs rounded-lg'
      : size === 'lg'
        ? 'h-12 px-4 text-sm rounded-xl'
        : 'h-[38px] px-3 text-sm rounded-xl';

  return (
    <div className={`relative ${className}`}>
      <button
        ref={triggerRef}
        id={id}
        type="button"
        disabled={disabled}
        aria-label={ariaLabel}
        aria-haspopup="listbox"
        aria-expanded={open}
        onClick={() => !disabled && setOpen((o) => !o)}
        className={`flex w-full items-center justify-between gap-2 border border-tp-border bg-tp-card text-left font-medium text-tp-text shadow-sm transition duration-150 hover:border-tp-border-strong focus:border-tp-blue focus:outline-none focus:ring-2 focus:ring-tp-blue/20 disabled:cursor-not-allowed disabled:opacity-50 ${sizeClass} ${
          open ? 'border-tp-blue ring-2 ring-tp-blue/15' : ''
        } ${buttonClassName}`}
      >
        <span className={`truncate ${selected ? 'text-tp-text' : 'text-tp-dim'}`}>
          {selected ? selected.label : placeholder}
        </span>
        <ChevronDown
          className={`h-4 w-4 shrink-0 text-tp-dim transition-transform duration-150 ${
            open ? 'rotate-180 text-tp-blue' : ''
          }`}
        />
      </button>

      {open &&
        pos &&
        createPortal(
          <div
            ref={menuRef}
            role="listbox"
            style={{
              position: 'fixed',
              top: pos.top,
              left: pos.left,
              width: pos.width,
              maxHeight: pos.maxHeight,
              zIndex: 9999,
            }}
            className="dropdown-panel-left overflow-y-auto rounded-2xl border border-tp-border bg-tp-card p-1.5 shadow-dropdown"
          >
            {options.map((opt, idx) => {
              const isSelected = opt.value === value;
              const isActive = idx === activeIndex;
              return (
                <button
                  key={`${opt.value}-${idx}`}
                  type="button"
                  role="option"
                  disabled={opt.disabled}
                  aria-selected={isSelected}
                  onMouseEnter={() => setActiveIndex(idx)}
                  onClick={() => {
                    onChange(opt.value);
                    setOpen(false);
                    triggerRef.current?.focus();
                  }}
                  className={`group relative flex w-full items-center justify-between gap-2.5 rounded-xl px-3 py-2 text-left text-[13px] font-medium transition duration-150 disabled:cursor-not-allowed disabled:opacity-45 ${
                    isSelected
                      ? 'bg-tp-elevated text-tp-text'
                      : isActive
                        ? 'bg-tp-elevated/80 text-tp-text'
                        : 'text-tp-muted hover:bg-tp-elevated/75 hover:text-tp-text'
                  }`}
                >
                  <span
                    aria-hidden="true"
                    className={`absolute left-1 top-1/2 h-4 w-[3px] -translate-y-1/2 rounded-full bg-tp-text transition-opacity duration-150 dark:bg-tp-blue ${
                      isSelected ? 'opacity-100' : 'opacity-0 group-hover:opacity-100'
                    }`}
                  />
                  <span className="flex min-w-0 flex-col pl-1">
                    <span className="truncate leading-snug">{opt.label}</span>
                    {opt.sublabel && (
                      <span className="truncate font-mono text-[10px] text-tp-dim">{opt.sublabel}</span>
                    )}
                  </span>
                  {isSelected && <Check className="h-3.5 w-3.5 shrink-0 text-tp-blue" />}
                </button>
              );
            })}
          </div>,
          document.body,
        )}
    </div>
  );
}
