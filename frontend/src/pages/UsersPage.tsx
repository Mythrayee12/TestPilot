import React, { useEffect, useState } from 'react';
import { Search } from 'lucide-react';
import { api } from '../api/client';
import type { RoleName, UserResponse } from '../api/types';
import { StatusBadge } from '../components/StatusBadge';
import { Button } from '../components/ui/Button';
import { Card } from '../components/ui/Card';
import { ConfirmDialog } from '../components/ui/ConfirmDialog';
import { ErrorState } from '../components/ui/ErrorState';
import { Pagination } from '../components/ui/Pagination';
import { Select } from '../components/ui/Select';
import { TableSkeleton } from '../components/ui/Skeleton';
import { useToast } from '../context/ToastContext';
import { formatRole } from '../utils/format';

export const UsersPage: React.FC = () => {
  const toast = useToast();
  const [users, setUsers] = useState<UserResponse[]>([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [search, setSearch] = useState('');
  const [loading, setLoading] = useState(true);
  const [statusTarget, setStatusTarget] = useState<UserResponse | null>(null);
  const [error, setError] = useState('');

  const load = async (targetPage = page) => {
    setLoading(true);
    setError('');
    try {
      const res = await api.users.list({ search, page: targetPage, size: 20 });
      setUsers(res.content);
      setPage(res.page);
      setTotalPages(res.totalPages);
      setTotalElements(res.totalElements);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load users');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load(0);
  }, []);

  const confirmStatusToggle = async () => {
    if (!statusTarget) return;
    try {
      await api.users.updateStatus(statusTarget.id, !statusTarget.enabled);
      toast.success(
        statusTarget.enabled ? 'Account disabled' : 'Account enabled',
        statusTarget.email,
      );
      setStatusTarget(null);
      await load(page);
    } catch (err) {
      toast.error('Failed to update status', err instanceof Error ? err.message : undefined);
    }
  };

  const setRole = async (u: UserResponse, role: RoleName) => {
    try {
      await api.users.updateRoles(u.id, [role]);
      toast.success('Role updated', `${u.fullName} → ${formatRole(role)}`);
      await load(page);
    } catch (err) {
      toast.error('Failed to update role', err instanceof Error ? err.message : undefined);
    }
  };

  return (
    <div className="space-y-6">
      <div>
        <h1 className="font-display text-2xl font-bold text-tp-text">Administration</h1>
        <p className="mt-0.5 text-sm text-tp-muted">Manage platform accounts, role assignments, and access status</p>
      </div>

      {error && <ErrorState message={error} onRetry={() => load(page)} />}

      <Card className="flex flex-wrap gap-3 p-4">
        <div className="relative min-w-[220px] flex-1 max-w-sm">
          <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-tp-dim" />
          <input
            className="input pl-9"
            placeholder="Search users..."
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            onKeyDown={(e) => e.key === 'Enter' && load(0)}
          />
        </div>
        <Button variant="secondary" onClick={() => load(0)}>
          Search
        </Button>
      </Card>

      <Card className="overflow-hidden">
        {loading ? (
          <TableSkeleton rows={5} cols={5} />
        ) : (
          <div className="overflow-x-auto">
            <table className="min-w-full divide-y divide-tp-border/70 text-sm">
              <thead className="bg-tp-sidebar/80 text-left font-mono text-[11px] uppercase tracking-wider text-tp-dim">
                <tr>
                  <th className="px-5 py-3">User</th>
                  <th className="px-5 py-3">Username</th>
                  <th className="px-5 py-3">Role</th>
                  <th className="px-5 py-3">Account Status</th>
                  <th className="px-5 py-3 text-right">Action</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-tp-border/50">
                {users.map((u) => (
                  <tr key={u.id} className="transition hover:bg-tp-elevated/45">
                    <td className="px-5 py-3.5">
                      <p className="font-medium text-tp-text">{u.fullName}</p>
                      <p className="text-xs text-tp-dim">{u.email}</p>
                    </td>
                    <td className="px-5 py-3.5 font-mono text-xs text-tp-blue">{u.username}</td>
                    <td className="px-5 py-3.5">
                      <Select
                        className="w-44"
                        size="sm"
                        ariaLabel={`Role for ${u.fullName}`}
                        value={u.roles[0]}
                        onChange={(role) => setRole(u, role as RoleName)}
                        options={[
                          { value: 'ADMIN', label: formatRole('ADMIN') },
                          { value: 'QA_ENGINEER', label: formatRole('QA_ENGINEER') },
                          { value: 'DEVELOPER', label: formatRole('DEVELOPER') },
                        ]}
                      />
                    </td>
                    <td className="px-5 py-3.5">
                      <StatusBadge value={u.enabled ? 'ACTIVE' : 'ARCHIVED'} dot />
                    </td>
                    <td className="px-5 py-3.5 text-right">
                      <Button
                        variant={u.enabled ? 'danger' : 'secondary'}
                        size="sm"
                        onClick={() => setStatusTarget(u)}
                      >
                        {u.enabled ? 'Disable' : 'Enable'}
                      </Button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
        <Pagination page={page} totalPages={totalPages} totalElements={totalElements} onPageChange={(p) => load(p)} />
      </Card>

      <ConfirmDialog
        open={statusTarget !== null}
        title={statusTarget?.enabled ? 'Disable Account' : 'Enable Account'}
        confirmLabel={statusTarget?.enabled ? 'Disable Account' : 'Enable Account'}
        danger={Boolean(statusTarget?.enabled)}
        description={
          <p>
            {statusTarget?.enabled ? 'Disable' : 'Re-enable'} access for{' '}
            <strong className="text-tp-text">{statusTarget?.fullName}</strong> ({statusTarget?.email})?
          </p>
        }
        warning={
          statusTarget?.enabled
            ? 'All active refresh tokens for this user will be immediately revoked.'
            : undefined
        }
        onConfirm={confirmStatusToggle}
        onClose={() => setStatusTarget(null)}
      />
    </div>
  );
};
