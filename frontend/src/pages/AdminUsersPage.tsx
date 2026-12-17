import { useCallback, useEffect, useState } from 'react';
import { Check, Eye, Search, Shield, UserCheck, UserX, X } from 'lucide-react';
import { AccountStatusBadge } from '../components/AccountStatusBadge';
import { FormAlert } from '../components/FormAlert';
import { adminService } from '../services/adminService';
import type { AdminAuditLogItem, PaginationMeta } from '../types/admin';
import type { RoleCode, UserProfileSummary, UserStatus } from '../types/auth';
import { parseApiError } from '../utils/errorParser';
import { formatUtcTimestamp } from '../utils/formatters';

export function AdminUsersPage() {
  const [users, setUsers] = useState<UserProfileSummary[]>([]);
  const [meta, setMeta] = useState<PaginationMeta | null>(null);
  const [auditLogs, setAuditLogs] = useState<AdminAuditLogItem[]>([]);
  const [activeTab, setActiveTab] = useState<'users' | 'audit'>('users');

  const [roleFilter, setRoleFilter] = useState<RoleCode | ''>('');
  const [statusFilter, setStatusFilter] = useState<UserStatus | ''>('');
  const [searchInput, setSearchInput] = useState('');
  const [page, setPage] = useState(0);

  const [selectedUser, setSelectedUser] = useState<UserProfileSummary | null>(null);
  const [actionNotes, setActionNotes] = useState('');
  const [isLoading, setIsLoading] = useState(true);
  const [successMsg, setSuccessMsg] = useState<string | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const fetchUsers = useCallback(async () => {
    setIsLoading(true);
    setErrorMsg(null);
    try {
      const response = await adminService.listUsers({
        page,
        size: 12,
        role: roleFilter,
        status: statusFilter,
        search: searchInput,
      });
      setUsers(response.data);
      setMeta(response.meta ?? null);
    } catch (err) {
      setErrorMsg(parseApiError(err).message);
    } finally {
      setIsLoading(false);
    }
  }, [page, roleFilter, statusFilter, searchInput]);

  const fetchAuditLogs = useCallback(async () => {
    try {
      const response = await adminService.listAuditLogs(0, 25);
      setAuditLogs(response.data);
    } catch (err) {
      setErrorMsg(parseApiError(err).message);
    }
  }, []);

  useEffect(() => {
    if (activeTab === 'users') {
      void fetchUsers();
    } else {
      void fetchAuditLogs();
    }
  }, [activeTab, fetchUsers, fetchAuditLogs]);

  const handleInspectUser = async (userId: number) => {
    setErrorMsg(null);
    try {
      const res = await adminService.getUserDetail(userId);
      setSelectedUser(res.data);
      setActionNotes('');
    } catch (err) {
      setErrorMsg(parseApiError(err).message);
    }
  };

  const handleOnboardingDecision = async (
    userId: number,
    decision: 'APPROVE' | 'REJECT'
  ) => {
    setSuccessMsg(null);
    setErrorMsg(null);
    try {
      const res = await adminService.decideOnboarding(
        userId,
        decision,
        actionNotes.trim() || undefined
      );
      setSelectedUser(res.data);
      setSuccessMsg(res.message);
      await fetchUsers();
    } catch (err) {
      setErrorMsg(parseApiError(err).message);
    }
  };

  const handleStatusChange = async (userId: number, nextStatus: UserStatus) => {
    setSuccessMsg(null);
    setErrorMsg(null);
    try {
      const res = await adminService.updateUserStatus(
        userId,
        nextStatus,
        actionNotes.trim() || undefined
      );
      setSelectedUser(res.data);
      setSuccessMsg(res.message);
      await fetchUsers();
    } catch (err) {
      setErrorMsg(parseApiError(err).message);
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <p className="text-xs font-semibold uppercase tracking-wider text-brand-600">
            Admin Portal
          </p>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">
            User Management &amp; Onboarding Approvals
          </h1>
          <p className="text-sm text-slate-600">
            Review registered accounts, filter by portal role, approve pending partners, and inspect audit logs.
          </p>
        </div>

        <div className="inline-flex rounded-xl border border-slate-200 bg-white p-1">
          <button
            type="button"
            onClick={() => setActiveTab('users')}
            className={`rounded-lg px-3.5 py-1.5 text-xs font-semibold transition ${
              activeTab === 'users' ? 'bg-brand-600 text-white' : 'text-slate-600 hover:text-slate-900'
            }`}
          >
            Users ({meta?.totalElements ?? users.length})
          </button>
          <button
            type="button"
            onClick={() => setActiveTab('audit')}
            className={`rounded-lg px-3.5 py-1.5 text-xs font-semibold transition ${
              activeTab === 'audit' ? 'bg-brand-600 text-white' : 'text-slate-600 hover:text-slate-900'
            }`}
          >
            Audit Logs
          </button>
        </div>
      </div>

      {errorMsg ? <FormAlert variant="error" message={errorMsg} /> : null}
      {successMsg ? <FormAlert variant="success" message={successMsg} /> : null}

      {activeTab === 'users' ? (
        <>
          <div className="grid grid-cols-1 gap-3 rounded-2xl border border-slate-200/90 bg-white p-4 shadow-card sm:grid-cols-4">
            <div className="sm:col-span-2 relative">
              <Search
                className="pointer-events-none absolute left-3 top-3 h-4 w-4 text-slate-400"
                aria-hidden="true"
              />
              <input
                type="search"
                aria-label="Search users by name, email, or phone"
                value={searchInput}
                onChange={(e) => {
                  setPage(0);
                  setSearchInput(e.target.value);
                }}
                placeholder="Search name, email, or phone..."
                className="w-full rounded-xl border border-slate-300 pl-9 pr-3 py-2 text-sm focus:border-brand-500 focus:outline-none"
              />
            </div>

            <select
              aria-label="Filter by role"
              value={roleFilter}
              onChange={(e) => {
                setPage(0);
                setRoleFilter(e.target.value as RoleCode | '');
              }}
              className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm"
            >
              <option value="">All Roles</option>
              <option value="CUSTOMER">CUSTOMER</option>
              <option value="RESTAURANT_OWNER">RESTAURANT_OWNER</option>
              <option value="DELIVERY_PARTNER">DELIVERY_PARTNER</option>
              <option value="ADMIN">ADMIN</option>
            </select>

            <select
              aria-label="Filter by status"
              value={statusFilter}
              onChange={(e) => {
                setPage(0);
                setStatusFilter(e.target.value as UserStatus | '');
              }}
              className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm"
            >
              <option value="">All Statuses</option>
              <option value="PENDING_APPROVAL">PENDING_APPROVAL</option>
              <option value="ACTIVE">ACTIVE</option>
              <option value="REJECTED">REJECTED</option>
              <option value="SUSPENDED">SUSPENDED</option>
              <option value="DEACTIVATED">DEACTIVATED</option>
            </select>
          </div>

          <div className="grid grid-cols-1 gap-6 lg:grid-cols-3">
            <div className="lg:col-span-2 overflow-hidden rounded-3xl border border-slate-200/90 bg-white shadow-card">
              <div className="overflow-x-auto">
                <table className="min-w-full divide-y divide-slate-200 text-sm">
                  <thead className="bg-surface-canvas text-left text-xs font-semibold uppercase tracking-wider text-slate-500">
                    <tr>
                      <th className="px-4 py-3">User</th>
                      <th className="px-4 py-3">Role</th>
                      <th className="px-4 py-3">Status</th>
                      <th className="px-4 py-3 text-right">Action</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100">
                    {isLoading ? (
                      <tr>
                        <td colSpan={4} className="px-4 py-8 text-center text-slate-500">
                          Loading users...
                        </td>
                      </tr>
                    ) : users.length === 0 ? (
                      <tr>
                        <td colSpan={4} className="px-4 py-8 text-center text-slate-500">
                          No matching users found.
                        </td>
                      </tr>
                    ) : (
                      users.map((u) => (
                        <tr key={u.id} className="hover:bg-surface-canvas/60">
                          <td className="px-4 py-3">
                            <p className="font-semibold text-slate-900">{u.fullName}</p>
                            <p className="text-xs text-slate-500">{u.email}</p>
                            <p className="font-mono text-[11px] text-slate-400">{u.phone}</p>
                          </td>
                          <td className="px-4 py-3 text-xs font-semibold text-slate-700">
                            {u.roles.join(', ')}
                          </td>
                          <td className="px-4 py-3">
                            <AccountStatusBadge status={u.status} />
                          </td>
                          <td className="px-4 py-3 text-right">
                            <button
                              type="button"
                              onClick={() => void handleInspectUser(u.id)}
                              className="inline-flex items-center gap-1 rounded-lg border border-slate-200 px-2.5 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                            >
                              <Eye className="h-3.5 w-3.5" aria-hidden="true" />
                              Inspect
                            </button>
                          </td>
                        </tr>
                      ))
                    )}
                  </tbody>
                </table>
              </div>

              {meta && meta.totalPages > 1 ? (
                <div className="flex items-center justify-between border-t border-slate-100 px-4 py-3 text-xs text-slate-600">
                  <span>
                    Page {meta.page + 1} of {meta.totalPages} ({meta.totalElements} users)
                  </span>
                  <div className="flex gap-2">
                    <button
                      type="button"
                      disabled={page === 0}
                      onClick={() => setPage((p) => Math.max(0, p - 1))}
                      className="rounded-lg border border-slate-200 px-3 py-1 font-semibold disabled:opacity-40"
                    >
                      Previous
                    </button>
                    <button
                      type="button"
                      disabled={page + 1 >= meta.totalPages}
                      onClick={() => setPage((p) => p + 1)}
                      className="rounded-lg border border-slate-200 px-3 py-1 font-semibold disabled:opacity-40"
                    >
                      Next
                    </button>
                  </div>
                </div>
              ) : null}
            </div>

            <div className="rounded-3xl border border-slate-200/90 bg-white p-5 shadow-card">
              {!selectedUser ? (
                <div className="py-10 text-center text-sm text-slate-500">
                  <Shield className="mx-auto h-8 w-8 text-slate-300" aria-hidden="true" />
                  <p className="mt-2 font-semibold text-slate-700">Select a User</p>
                  <p className="mt-1 text-xs">
                    Click Inspect on any user row to review details, approve onboarding, or update account status.
                  </p>
                </div>
              ) : (
                <div className="space-y-4">
                  <div className="flex items-start justify-between gap-2 border-b border-slate-100 pb-3">
                    <div>
                      <h2 className="text-base font-bold text-slate-900">{selectedUser.fullName}</h2>
                      <p className="text-xs text-slate-500">{selectedUser.email}</p>
                    </div>
                    <AccountStatusBadge status={selectedUser.status} />
                  </div>

                  <dl className="space-y-2 text-xs">
                    <div className="flex justify-between">
                      <dt className="text-slate-500">Phone</dt>
                      <dd className="font-mono text-slate-800">{selectedUser.phone}</dd>
                    </div>
                    <div className="flex justify-between">
                      <dt className="text-slate-500">Role</dt>
                      <dd className="font-semibold text-slate-800">{selectedUser.roles.join(', ')}</dd>
                    </div>
                    {selectedUser.businessName ? (
                      <div className="flex justify-between">
                        <dt className="text-slate-500">Business</dt>
                        <dd className="font-medium text-slate-800">{selectedUser.businessName}</dd>
                      </div>
                    ) : null}
                    {selectedUser.fssaiLicenseNumber ? (
                      <div className="flex justify-between">
                        <dt className="text-slate-500">FSSAI</dt>
                        <dd className="font-mono text-slate-800">{selectedUser.fssaiLicenseNumber}</dd>
                      </div>
                    ) : null}
                    {selectedUser.vehicleType ? (
                      <div className="flex justify-between">
                        <dt className="text-slate-500">Vehicle</dt>
                        <dd className="font-mono text-slate-800">
                          {selectedUser.vehicleType} ({selectedUser.vehicleNumber})
                        </dd>
                      </div>
                    ) : null}
                    {selectedUser.drivingLicenseNumber ? (
                      <div className="flex justify-between">
                        <dt className="text-slate-500">Driving License</dt>
                        <dd className="font-mono text-slate-800">{selectedUser.drivingLicenseNumber}</dd>
                      </div>
                    ) : null}
                    <div className="flex justify-between">
                      <dt className="text-slate-500">Joined</dt>
                      <dd className="text-slate-800">{formatUtcTimestamp(selectedUser.createdAt)}</dd>
                    </div>
                  </dl>

                  <div>
                    <label htmlFor="admin-notes" className="block text-xs font-semibold text-slate-700">
                      Review / Audit Notes
                    </label>
                    <input
                      id="admin-notes"
                      type="text"
                      value={actionNotes}
                      onChange={(e) => setActionNotes(e.target.value)}
                      placeholder="Optional approval or status reason"
                      className="mt-1 w-full rounded-xl border border-slate-300 px-3 py-2 text-xs"
                    />
                  </div>

                  {(selectedUser.roles.includes('RESTAURANT_OWNER') ||
                    selectedUser.roles.includes('DELIVERY_PARTNER')) &&
                  (selectedUser.status === 'PENDING_APPROVAL' ||
                    selectedUser.status === 'REJECTED') ? (
                    <div className="grid grid-cols-2 gap-2 pt-1">
                      <button
                        type="button"
                        onClick={() => void handleOnboardingDecision(selectedUser.id, 'APPROVE')}
                        className="inline-flex items-center justify-center gap-1.5 rounded-xl bg-emerald-600 px-3 py-2 text-xs font-semibold text-white hover:bg-emerald-700"
                      >
                        <Check className="h-3.5 w-3.5" aria-hidden="true" />
                        Approve
                      </button>
                      <button
                        type="button"
                        onClick={() => void handleOnboardingDecision(selectedUser.id, 'REJECT')}
                        className="inline-flex items-center justify-center gap-1.5 rounded-xl bg-rose-600 px-3 py-2 text-xs font-semibold text-white hover:bg-rose-700"
                      >
                        <X className="h-3.5 w-3.5" aria-hidden="true" />
                        Reject
                      </button>
                    </div>
                  ) : null}

                  <div className="border-t border-slate-100 pt-3 space-y-2">
                    <p className="text-[11px] font-semibold uppercase tracking-wider text-slate-500">
                      Account Status Controls
                    </p>
                    <div className="flex flex-wrap gap-2">
                      {selectedUser.status !== 'ACTIVE' ? (
                        <button
                          type="button"
                          onClick={() => void handleStatusChange(selectedUser.id, 'ACTIVE')}
                          className="inline-flex items-center gap-1 rounded-lg border border-emerald-200 bg-emerald-50 px-2.5 py-1.5 text-xs font-semibold text-emerald-800 hover:bg-emerald-100"
                        >
                          <UserCheck className="h-3.5 w-3.5" aria-hidden="true" />
                          Activate
                        </button>
                      ) : null}
                      {selectedUser.status !== 'SUSPENDED' ? (
                        <button
                          type="button"
                          onClick={() => void handleStatusChange(selectedUser.id, 'SUSPENDED')}
                          className="inline-flex items-center gap-1 rounded-lg border border-amber-200 bg-amber-50 px-2.5 py-1.5 text-xs font-semibold text-amber-800 hover:bg-amber-100"
                        >
                          Suspend
                        </button>
                      ) : null}
                      {selectedUser.status !== 'DEACTIVATED' ? (
                        <button
                          type="button"
                          onClick={() => void handleStatusChange(selectedUser.id, 'DEACTIVATED')}
                          className="inline-flex items-center gap-1 rounded-lg border border-rose-200 bg-rose-50 px-2.5 py-1.5 text-xs font-semibold text-rose-800 hover:bg-rose-100"
                        >
                          <UserX className="h-3.5 w-3.5" aria-hidden="true" />
                          Deactivate
                        </button>
                      ) : null}
                    </div>
                  </div>
                </div>
              )}
            </div>
          </div>
        </>
      ) : (
        <div className="overflow-hidden rounded-3xl border border-slate-200/90 bg-white shadow-card">
          <div className="overflow-x-auto">
            <table className="min-w-full divide-y divide-slate-200 text-xs">
              <thead className="bg-surface-canvas text-left font-semibold uppercase tracking-wider text-slate-500">
                <tr>
                  <th className="px-4 py-3">Timestamp (IST)</th>
                  <th className="px-4 py-3">Action</th>
                  <th className="px-4 py-3">Target</th>
                  <th className="px-4 py-3">Actor</th>
                  <th className="px-4 py-3">Details</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {auditLogs.map((log) => (
                  <tr key={log.id}>
                    <td className="px-4 py-3 whitespace-nowrap text-slate-600">
                      {formatUtcTimestamp(log.createdAt)}
                    </td>
                    <td className="px-4 py-3 font-mono font-semibold text-slate-900">
                      {log.action}
                    </td>
                    <td className="px-4 py-3 font-mono text-slate-700">
                      {log.entityType} #{log.entityId}
                    </td>
                    <td className="px-4 py-3 text-slate-600">
                      {log.actorUserId ? `User #${log.actorUserId}` : 'System'} ({log.actorRole || '—'})
                    </td>
                    <td className="px-4 py-3 font-mono text-slate-500">
                      {log.detailsJson || '—'}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}
    </div>
  );
}
