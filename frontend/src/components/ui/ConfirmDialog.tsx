import React from 'react';
import { Modal } from '../Modal';
import { Button } from './Button';

export const ConfirmDialog: React.FC<{
  open: boolean;
  title: string;
  description: React.ReactNode;
  warning?: React.ReactNode;
  confirmLabel?: string;
  loading?: boolean;
  danger?: boolean;
  onConfirm: () => void;
  onClose: () => void;
}> = ({
  open,
  title,
  description,
  warning,
  confirmLabel = 'Confirm',
  loading = false,
  danger = true,
  onConfirm,
  onClose,
}) => (
  <Modal title={title} open={open} onClose={onClose}>
    <div className="space-y-4">
      <div className="text-sm leading-relaxed text-tp-muted">{description}</div>
      {warning && (
        <div className="rounded-lg border border-tp-danger/30 bg-tp-danger/10 px-3.5 py-2.5 text-xs text-rose-700 dark:text-rose-200">
          {warning}
        </div>
      )}
      <div className="flex justify-end gap-2 pt-1">
        <Button type="button" variant="secondary" onClick={onClose} disabled={loading}>
          Cancel
        </Button>
        <Button type="button" variant={danger ? 'danger' : 'primary'} loading={loading} onClick={onConfirm}>
          {confirmLabel}
        </Button>
      </div>
    </div>
  </Modal>
);
