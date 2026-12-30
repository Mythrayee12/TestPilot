import React, { useEffect, useRef, useState } from 'react';
import { Download, Paperclip, Trash2, Upload } from 'lucide-react';
import { api } from '../../api/client';
import type { AttachmentEntityType, AttachmentResponse } from '../../api/types';
import { useToast } from '../../context/ToastContext';
import { formatUtcTimestamp } from '../../utils/format';
import { Button } from './Button';

function formatBytes(bytes: number): string {
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
}

export const AttachmentsPanel: React.FC<{
  projectId: string;
  entityType: AttachmentEntityType;
  entityId: string;
}> = ({ projectId, entityType, entityId }) => {
  const toast = useToast();
  const inputRef = useRef<HTMLInputElement>(null);
  const [items, setItems] = useState<AttachmentResponse[]>([]);
  const [loading, setLoading] = useState(false);
  const [uploading, setUploading] = useState(false);

  const load = async () => {
    setLoading(true);
    try {
      setItems(await api.attachments.list(projectId, entityType, entityId));
    } catch {
      setItems([]);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, [projectId, entityType, entityId]);

  const handleFile = async (file: File | undefined) => {
    if (!file) return;
    if (file.size > 10 * 1024 * 1024) {
      toast.error('File too large', 'Maximum allowed size is 10 MB.');
      return;
    }
    setUploading(true);
    try {
      await api.attachments.upload(projectId, entityType, entityId, file);
      toast.success('Attachment uploaded', file.name);
      await load();
    } catch (err) {
      toast.error('Upload failed', err instanceof Error ? err.message : undefined);
    } finally {
      setUploading(false);
      if (inputRef.current) inputRef.current.value = '';
    }
  };

  const handleDelete = async (att: AttachmentResponse) => {
    try {
      await api.attachments.remove(projectId, att.id);
      toast.info('Attachment removed', att.fileName);
      setItems((prev) => prev.filter((item) => item.id !== att.id));
    } catch (err) {
      toast.error('Delete failed', err instanceof Error ? err.message : undefined);
    }
  };

  return (
    <div className="space-y-2.5">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <p className="inline-flex items-center gap-1.5 font-mono text-[10px] uppercase tracking-wider text-tp-dim">
          <Paperclip className="h-3.5 w-3.5" /> Attachments ({items.length})
        </p>
        <div>
          <input
            ref={inputRef}
            type="file"
            className="hidden"
            accept=".png,.jpg,.jpeg,.webp,.gif,.pdf,.txt,.log,.json,.csv,.har,.zip"
            onChange={(e) => handleFile(e.target.files?.[0])}
          />
          <Button
            type="button"
            variant="secondary"
            size="sm"
            loading={uploading}
            onClick={() => inputRef.current?.click()}
          >
            <Upload className="h-3.5 w-3.5" /> Upload
          </Button>
        </div>
      </div>

      {loading ? (
        <p className="text-xs text-tp-dim">Loading files...</p>
      ) : items.length === 0 ? (
        <p className="rounded-lg border border-dashed border-tp-border px-3 py-3 text-xs text-tp-dim">
          No attachments yet. Supported: PNG, JPG, WebP, PDF, TXT, LOG, JSON, CSV, HAR, ZIP (max 10 MB).
        </p>
      ) : (
        <ul className="space-y-1.5 text-xs">
          {items.map((att) => (
            <li
              key={att.id}
              className="flex items-center justify-between gap-2 rounded-lg border border-tp-border/80 bg-tp-sidebar/70 px-3 py-2"
            >
              <div className="min-w-0">
                <p className="truncate font-medium text-tp-text">{att.fileName}</p>
                <p className="font-mono text-[10px] text-tp-dim">
                  {formatBytes(att.sizeBytes)} · {att.uploadedByName} · {formatUtcTimestamp(att.createdAt)}
                </p>
              </div>
              <div className="flex shrink-0 items-center gap-1">
                <button
                  type="button"
                  onClick={() =>
                    api.attachments
                      .download(projectId, att.id, att.fileName)
                      .catch((err) => toast.error('Download failed', err instanceof Error ? err.message : undefined))
                  }
                  aria-label={`Download ${att.fileName}`}
                  title="Download"
                  className="rounded-md p-1.5 text-tp-muted transition hover:bg-tp-elevated hover:text-tp-blue"
                >
                  <Download className="h-3.5 w-3.5" />
                </button>
                <button
                  type="button"
                  onClick={() => handleDelete(att)}
                  aria-label={`Delete ${att.fileName}`}
                  title="Delete"
                  className="rounded-md p-1.5 text-tp-muted transition hover:bg-tp-danger/10 hover:text-tp-danger"
                >
                  <Trash2 className="h-3.5 w-3.5" />
                </button>
              </div>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
};
