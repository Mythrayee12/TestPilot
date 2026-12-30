import React, { useEffect, useState } from 'react';
import { Building2, Plus } from 'lucide-react';
import { api } from '../api/client';
import type { OrganizationResponse } from '../api/types';
import { Modal } from '../components/Modal';
import { StatusBadge } from '../components/StatusBadge';
import { Button } from '../components/ui/Button';
import { Card } from '../components/ui/Card';
import { ErrorState } from '../components/ui/ErrorState';
import { Skeleton } from '../components/ui/Skeleton';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';

export const OrganizationsPage: React.FC = () => {
  const { user } = useAuth();
  const toast = useToast();
  const isSuperAdmin = Boolean(user?.roles?.includes('SUPER_ADMIN'));

  const [currentOrg, setCurrentOrg] = useState<OrganizationResponse | null>(null);
  const [orgs, setOrgs] = useState<OrganizationResponse[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [openCreate, setOpenCreate] = useState(false);
  const [name, setName] = useState('');
  const [slug, setSlug] = useState('');
  const [saving, setSaving] = useState(false);

  const load = async () => {
    setLoading(true);
    setError('');
    try {
      const cur = await api.organizations.current();
      setCurrentOrg(cur);
      if (isSuperAdmin) {
        setOrgs(await api.organizations.list());
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load organizations');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, [isSuperAdmin]);

  const handleCreate = async (e: React.FormEvent) => {
    e.preventDefault();
    setSaving(true);
    try {
      const created = await api.organizations.create({ name: name.trim(), slug: slug.trim().toLowerCase() });
      toast.success('Organization created', created.name);
      setOpenCreate(false);
      setName('');
      setSlug('');
      await load();
    } catch (err) {
      toast.error('Failed to create organization', err instanceof Error ? err.message : undefined);
    } finally {
      setSaving(false);
    }
  };

  const toggleStatus = async (org: OrganizationResponse) => {
    const next = org.status === 'ACTIVE' ? 'SUSPENDED' : 'ACTIVE';
    try {
      await api.organizations.updateStatus(org.id, next);
      toast.success(`${org.name} ${next === 'ACTIVE' ? 'activated' : 'suspended'}`);
      await load();
    } catch (err) {
      toast.error('Failed to update status', err instanceof Error ? err.message : undefined);
    }
  };

  if (loading) {
    return (
      <div className="space-y-4">
        <Skeleton className="h-12 w-64" />
        <Skeleton className="h-32 w-full" />
      </div>
    );
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="font-display text-2xl font-bold text-tp-text">Organizations</h1>
          <p className="mt-0.5 text-sm text-tp-muted">
            {isSuperAdmin
              ? 'Manage multi-tenant workspaces across the platform'
              : 'Your active organization workspace'}
          </p>
        </div>
        {isSuperAdmin && (
          <Button onClick={() => setOpenCreate(true)}>
            <Plus className="h-4 w-4" /> New Organization
          </Button>
        )}
      </div>

      {error && <ErrorState message={error} onRetry={load} />}

      {currentOrg && (
        <Card className="p-5">
          <div className="flex flex-wrap items-start justify-between gap-4">
            <div className="flex items-start gap-3">
              <div className="flex h-10 w-10 items-center justify-center rounded-xl border border-tp-blue/30 bg-tp-blue/10 text-tp-blue">
                <Building2 className="h-5 w-5" />
              </div>
              <div>
                <p className="font-mono text-[10px] uppercase tracking-wider text-tp-dim">Current Workspace</p>
                <h2 className="mt-0.5 font-display text-lg font-semibold text-tp-text">{currentOrg.name}</h2>
                <p className="font-mono text-xs text-tp-muted">{currentOrg.slug}</p>
              </div>
            </div>
            <StatusBadge value={currentOrg.status} dot />
          </div>
          <div className="mt-5 grid grid-cols-2 gap-4 border-t border-tp-border/60 pt-4 sm:max-w-sm">
            <div>
              <p className="text-xs text-tp-dim">Members</p>
              <p className="mt-1 font-display text-2xl font-semibold tabular-nums text-tp-text">
                {currentOrg.userCount}
              </p>
            </div>
            <div>
              <p className="text-xs text-tp-dim">Projects</p>
              <p className="mt-1 font-display text-2xl font-semibold tabular-nums text-tp-text">
                {currentOrg.projectCount}
              </p>
            </div>
          </div>
        </Card>
      )}

      {isSuperAdmin && (
        <Card className="overflow-hidden">
          <div className="border-b border-tp-border/70 px-5 py-3.5">
            <h2 className="font-display text-sm font-semibold text-tp-text">
              All Tenant Workspaces ({orgs.length})
            </h2>
          </div>
          <div className="overflow-x-auto">
            <table className="min-w-full divide-y divide-tp-border/70 text-sm">
              <thead className="bg-tp-sidebar/80 text-left font-mono text-[11px] uppercase tracking-wider text-tp-dim">
                <tr>
                  <th className="px-5 py-3">Organization</th>
                  <th className="px-5 py-3">Slug</th>
                  <th className="px-5 py-3">Users</th>
                  <th className="px-5 py-3">Projects</th>
                  <th className="px-5 py-3">Status</th>
                  <th className="px-5 py-3 text-right">Action</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-tp-border/50">
                {orgs.map((o) => (
                  <tr key={o.id} className="hover:bg-tp-elevated/45">
                    <td className="px-5 py-3 font-medium text-tp-text">{o.name}</td>
                    <td className="px-5 py-3 font-mono text-xs text-tp-muted">{o.slug}</td>
                    <td className="px-5 py-3 font-mono text-xs tabular-nums text-tp-text">{o.userCount}</td>
                    <td className="px-5 py-3 font-mono text-xs tabular-nums text-tp-text">{o.projectCount}</td>
                    <td className="px-5 py-3">
                      <StatusBadge value={o.status} dot />
                    </td>
                    <td className="px-5 py-3 text-right">
                      <Button size="sm" variant="secondary" onClick={() => toggleStatus(o)}>
                        {o.status === 'ACTIVE' ? 'Suspend' : 'Activate'}
                      </Button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </Card>
      )}

      <Modal title="New Organization" open={openCreate} onClose={() => setOpenCreate(false)}>
        <form onSubmit={handleCreate} className="space-y-4">
          <div>
            <label className="mb-1.5 block text-xs font-medium text-tp-muted">Organization Name</label>
            <input
              className="input"
              required
              placeholder="e.g. Acme QA Team"
              value={name}
              onChange={(e) => {
                setName(e.target.value);
                if (!slug) {
                  setSlug(
                    e.target.value
                      .toLowerCase()
                      .replace(/[^a-z0-9]+/g, '-')
                      .replace(/^-|-$/g, ''),
                  );
                }
              }}
            />
          </div>
          <div>
            <label className="mb-1.5 block text-xs font-medium text-tp-muted">Slug</label>
            <input
              className="input font-mono text-xs"
              required
              pattern="^[a-z0-9][a-z0-9-]{1,78}[a-z0-9]$"
              placeholder="acme-qa-team"
              value={slug}
              onChange={(e) => setSlug(e.target.value.toLowerCase())}
            />
          </div>
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="secondary" onClick={() => setOpenCreate(false)}>
              Cancel
            </Button>
            <Button type="submit" loading={saving}>
              Create Organization
            </Button>
          </div>
        </form>
      </Modal>
    </div>
  );
};
