import { useCallback, useEffect, useState } from 'react';
import { motion } from 'framer-motion';
import { AccountStatusBadge } from '../components/AccountStatusBadge';
import { AdminSubnav } from '../components/AdminSubnav';
import { FormAlert } from '../components/FormAlert';
import { LoadingSkeleton } from '../components/LoadingSkeleton';
import { adminPortalService } from '../services/adminPortalService';
import { adminService } from '../services/adminService';
import type { UserStatus } from '../types/auth';
import type { AdminDeliveryPartnerView } from '../types/phase8';
import { parseApiError } from '../utils/errorParser';

export function AdminDeliveryPartnersPage() {
  const [partners, setPartners] = useState<AdminDeliveryPartnerView[]>([]);
  const [statusFilter, setStatusFilter] = useState<UserStatus | ''>('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);
  const [reasonByUser, setReasonByUser] = useState<Record<number, string>>({});

  const loadPartners = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await adminPortalService.listDeliveryPartners(statusFilter);
      setPartners(res.data);
    } catch (err) {
      setError(parseApiError(err).message);
    } finally {
      setLoading(false);
    }
  }, [statusFilter]);

  useEffect(() => {
    void loadPartners();
  }, [loadPartners]);

  const handleApproval = async (userId: number, approve: boolean) => {
    setError(null);
    setFeedback(null);
    try {
      await adminService.decideOnboarding(
        userId,
        approve ? 'APPROVE' : 'REJECT',
        reasonByUser[userId] || (approve ? 'Approved by admin' : 'Rejected by admin')
      );
      setFeedback(`Delivery partner #${userId} ${approve ? 'approved' : 'rejected'}.`);
      await loadPartners();
    } catch (err) {
      setError(parseApiError(err).message);
    }
  };

  const handleStatusToggle = async (userId: number, nextStatus: UserStatus) => {
    setError(null);
    setFeedback(null);
    try {
      await adminService.updateUserStatus(
        userId,
        nextStatus,
        reasonByUser[userId] || `Updated to ${nextStatus}`
      );
      setFeedback(`Delivery partner #${userId} status updated to ${nextStatus}.`);
      await loadPartners();
    } catch (err) {
      setError(parseApiError(err).message);
    }
  };

  return (
    <motion.div
      initial={{ opacity: 0, y: 10 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ duration: 0.25 }}
      className="space-y-6"
    >
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <p className="text-xs font-semibold uppercase tracking-[0.2em] text-brand-600">
            Admin Governance Portal
          </p>
          <h1 className="text-2xl font-bold text-slate-900">Delivery Partner Management</h1>
        </div>
        <AdminSubnav />
      </div>

      <div className="flex flex-wrap items-center gap-3 rounded-2xl border border-slate-200 bg-white p-4 shadow-sm">
        <label className="text-xs font-semibold text-slate-600">Filter Status:</label>
        <select
          value={statusFilter}
          onChange={(e) => setStatusFilter(e.target.value as UserStatus | '')}
          className="rounded-xl border border-slate-200 px-3 py-1.5 text-sm"
        >
          <option value="">All Partners</option>
          <option value="PENDING_APPROVAL">Pending Approval</option>
          <option value="ACTIVE">Active</option>
          <option value="SUSPENDED">Suspended</option>
          <option value="REJECTED">Rejected</option>
        </select>
      </div>

      {error ? <FormAlert variant="error" message={error} /> : null}
      {feedback ? <FormAlert variant="success" message={feedback} /> : null}

      {loading ? (
        <LoadingSkeleton />
      ) : partners.length === 0 ? (
        <div className="rounded-3xl border border-dashed border-slate-200 bg-white p-8 text-center text-sm text-slate-500">
          No delivery partners match the selected filter.
        </div>
      ) : (
        <div className="space-y-3">
          {partners.map((p) => (
            <div
              key={p.userId}
              className="flex flex-col gap-4 rounded-2xl border border-slate-200 bg-white p-5 shadow-sm lg:flex-row lg:items-center lg:justify-between"
            >
              <div className="space-y-1">
                <div className="flex flex-wrap items-center gap-2">
                  <span className="text-base font-bold text-slate-900">{p.fullName}</span>
                  <AccountStatusBadge status={p.status} />
                  <span className="rounded-full bg-slate-100 px-2.5 py-0.5 text-xs font-semibold text-slate-700">
                    {p.availabilityStatus}
                  </span>
                </div>
                <p className="text-xs text-slate-600">
                  {p.email} · {p.phone}
                </p>
                <p className="text-xs text-slate-600">
                  Vehicle: <strong>{p.vehicleType || 'N/A'}</strong> · {p.vehicleNumber || 'N/A'} · License:{' '}
                  <strong>{p.drivingLicenseNumber || 'N/A'}</strong>
                </p>
                <p className="text-xs text-slate-500">
                  Completed: <strong>{p.completedDeliveriesCount}</strong> · Cancelled:{' '}
                  <strong>{p.cancelledDeliveriesCount}</strong> · Earnings:{' '}
                  <strong>₹{Number(p.totalEarnings ?? 0).toFixed(2)}</strong>
                </p>
              </div>

              <div className="flex flex-wrap items-center gap-2">
                <input
                  type="text"
                  placeholder="Approval/status reason..."
                  value={reasonByUser[p.userId] ?? ''}
                  onChange={(e) => setReasonByUser((prev) => ({ ...prev, [p.userId]: e.target.value }))}
                  className="rounded-xl border border-slate-200 px-3 py-1.5 text-xs"
                />
                {p.status === 'PENDING_APPROVAL' ? (
                  <>
                    <button
                      type="button"
                      onClick={() => void handleApproval(p.userId, true)}
                      className="rounded-xl bg-emerald-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-emerald-700"
                    >
                      Approve
                    </button>
                    <button
                      type="button"
                      onClick={() => void handleApproval(p.userId, false)}
                      className="rounded-xl bg-rose-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-rose-700"
                    >
                      Reject
                    </button>
                  </>
                ) : p.status === 'ACTIVE' ? (
                  <button
                    type="button"
                    onClick={() => void handleStatusToggle(p.userId, 'SUSPENDED')}
                    className="rounded-xl border border-rose-200 bg-rose-50 px-3 py-1.5 text-xs font-semibold text-rose-700 hover:bg-rose-100"
                  >
                    Suspend
                  </button>
                ) : (
                  <button
                    type="button"
                    onClick={() => void handleStatusToggle(p.userId, 'ACTIVE')}
                    className="rounded-xl border border-emerald-200 bg-emerald-50 px-3 py-1.5 text-xs font-semibold text-emerald-700 hover:bg-emerald-100"
                  >
                    Activate
                  </button>
                )}
              </div>
            </div>
          ))}
        </div>
      )}
    </motion.div>
  );
}
