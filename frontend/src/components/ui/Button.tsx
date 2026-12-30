import React from 'react';
import { Loader2 } from 'lucide-react';

export type ButtonVariant = 'primary' | 'secondary' | 'ghost' | 'danger' | 'success';

interface ButtonProps extends React.ButtonHTMLAttributes<HTMLButtonElement> {
  variant?: ButtonVariant;
  size?: 'sm' | 'md';
  loading?: boolean;
}

const VARIANT_CLASS: Record<ButtonVariant, string> = {
  primary: 'btn-primary',
  secondary: 'btn-secondary',
  ghost: 'btn-ghost',
  danger: 'btn-danger',
  success:
    'inline-flex items-center justify-center gap-2 rounded-lg border border-tp-success/40 bg-tp-success/15 px-3 py-1.5 text-sm font-medium text-tp-success transition duration-150 hover:border-tp-success/70 hover:bg-tp-success/25 hover:text-white disabled:cursor-not-allowed disabled:opacity-45',
};

export const Button: React.FC<ButtonProps> = ({
  variant = 'primary',
  size = 'md',
  loading = false,
  className = '',
  disabled,
  children,
  ...props
}) => {
  const sizeClass = size === 'sm' ? '!px-2.5 !py-1.5 !text-xs' : '';
  return (
    <button
      disabled={disabled || loading}
      className={`${VARIANT_CLASS[variant]} ${sizeClass} ${className}`}
      {...props}
    >
      {loading && <Loader2 className="h-3.5 w-3.5 animate-spin" />}
      {children}
    </button>
  );
};
