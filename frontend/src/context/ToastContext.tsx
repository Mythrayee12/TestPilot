import React, { createContext, useCallback, useContext, useState } from 'react';
import { AlertCircle, CheckCircle2, Info, X } from 'lucide-react';

export type ToastVariant = 'success' | 'error' | 'info' | 'warning';

interface ToastItem {
  id: string;
  title: string;
  description?: string;
  variant: ToastVariant;
}

interface ToastContextValue {
  notify: (title: string, variant?: ToastVariant, description?: string) => void;
  success: (title: string, description?: string) => void;
  error: (title: string, description?: string) => void;
  info: (title: string, description?: string) => void;
}

const ToastContext = createContext<ToastContextValue | null>(null);

const VARIANT_STYLES: Record<ToastVariant, string> = {
  success: 'border-tp-success/35 bg-tp-card text-tp-text',
  error: 'border-tp-danger/40 bg-tp-card text-tp-text',
  warning: 'border-tp-warning/40 bg-tp-card text-tp-text',
  info: 'border-tp-blue/35 bg-tp-card text-tp-text',
};

const VARIANT_ICON: Record<ToastVariant, React.ReactNode> = {
  success: <CheckCircle2 className="h-4 w-4 shrink-0 text-tp-success" />,
  error: <AlertCircle className="h-4 w-4 shrink-0 text-tp-danger" />,
  warning: <AlertCircle className="h-4 w-4 shrink-0 text-tp-warning" />,
  info: <Info className="h-4 w-4 shrink-0 text-tp-blue" />,
};

export const ToastProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const [items, setItems] = useState<ToastItem[]>([]);

  const dismiss = useCallback((id: string) => {
    setItems((prev) => prev.filter((item) => item.id !== id));
  }, []);

  const notify = useCallback(
    (title: string, variant: ToastVariant = 'info', description?: string) => {
      const id = `${Date.now()}-${Math.random().toString(36).slice(2, 7)}`;
      setItems((prev) => [...prev.slice(-3), { id, title, description, variant }]);
      window.setTimeout(() => dismiss(id), 4200);
    },
    [dismiss],
  );

  const success = useCallback((title: string, description?: string) => notify(title, 'success', description), [notify]);
  const error = useCallback((title: string, description?: string) => notify(title, 'error', description), [notify]);
  const info = useCallback((title: string, description?: string) => notify(title, 'info', description), [notify]);

  return (
    <ToastContext.Provider value={{ notify, success, error, info }}>
      {children}
      <div
        className="pointer-events-none fixed bottom-4 right-4 z-[80] flex w-full max-w-sm flex-col gap-2 px-4 sm:px-0"
        aria-live="polite"
      >
        {items.map((item) => (
          <div
            key={item.id}
            role="status"
            className={`pointer-events-auto flex items-start gap-3 rounded-xl border px-4 py-3 shadow-elevated transition duration-200 ${VARIANT_STYLES[item.variant]}`}
          >
            <div className="mt-0.5">{VARIANT_ICON[item.variant]}</div>
            <div className="min-w-0 flex-1">
              <p className="text-sm font-medium text-tp-text">{item.title}</p>
              {item.description && <p className="mt-0.5 text-xs text-tp-muted">{item.description}</p>}
            </div>
            <button
              type="button"
              onClick={() => dismiss(item.id)}
              className="rounded p-0.5 text-tp-dim transition hover:bg-tp-elevated hover:text-tp-text"
              aria-label="Dismiss notification"
            >
              <X className="h-3.5 w-3.5" />
            </button>
          </div>
        ))}
      </div>
    </ToastContext.Provider>
  );
};

export function useToast(): ToastContextValue {
  const ctx = useContext(ToastContext);
  if (!ctx) throw new Error('useToast must be used inside ToastProvider');
  return ctx;
}
