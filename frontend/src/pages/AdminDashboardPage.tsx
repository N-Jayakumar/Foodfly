import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { motion } from 'framer-motion';
import { AdminSubnav } from '../components/AdminSubnav';
import { FormAlert } from '../components/FormAlert';
import { LoadingSkeleton } from '../components/LoadingSkeleton';
import { useRealtimeChannel } from '../hooks/useRealtimeChannel';
import { adminPortalService } from '../services/adminPortalService';
import type { AdminOverviewResponse } from '../types/phase8';
import { parseApiError } from '../utils/errorParser';

function formatInr(val: number): string {
  return `₹${Number(val ?? 0).toFixed(2)}`;
}

export function AdminDashboardPage() {
  const [overview, setOverview] = useState<AdminOverviewResponse | null>(null);
  const [fromDate, setFromDate] = useState('');
  const [toDate, setToDate] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const loadOverview = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await adminPortalService.getOverview({ from: fromDate, to: toDate });
      setOverview(res.data);
    } catch (err) {
      setError(parseApiError(err).message);
    } finally {
      setLoading(false);
    }
  }, [fromDate, toDate]);

  useEffect(() => {
    void loadOverview();
  }, [loadOverview]);

  const wsStatus = useRealtimeChannel(
    'admin:platform',
    () => {
      void loadOverview();
    },
    () => {
      void loadOverview();
    }
  );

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
          <h1 className="text-2xl font-bold text-slate-900">
            Admin Dashboard Overview{' '}
            <span className="ml-2 rounded-full bg-slate-100 px-2.5 py-0.5 text-[10px] font-semibold text-slate-600 align-middle">
              {wsStatus}
            </span>
          </h1>
        </div>
        <AdminSubnav />
      </div>

      <section className="flex flex-wrap items-end gap-3 rounded-2xl border border-slate-200 bg-white p-4 shadow-sm">
        <div>
          <label className="block text-xs font-semibold text-slate-600">From Date</label>
          <input
            type="date"
            value={fromDate}
            onChange={(e) => setFromDate(e.target.value)}
            className="mt-1 rounded-xl border border-slate-200 px-3 py-1.5 text-sm"
          />
        </div>
        <div>
          <label className="block text-xs font-semibold text-slate-600">To Date</label>
          <input
            type="date"
            value={toDate}
            onChange={(e) => setToDate(e.target.value)}
            className="mt-1 rounded-xl border border-slate-200 px-3 py-1.5 text-sm"
          />
        </div>
        <button
          type="button"
          onClick={() => void loadOverview()}
          className="rounded-xl bg-brand-600 px-4 py-2 text-xs font-semibold text-white hover:bg-brand-700"
        >
          Apply Filter
        </button>
        {(fromDate || toDate) ? (
          <button
            type="button"
            onClick={() => {
              setFromDate('');
              setToDate('');
            }}
            className="rounded-xl border border-slate-200 px-3 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
          >
            Clear
          </button>
        ) : null}
      </section>

      {error ? <FormAlert variant="error" message={error} /> : null}

      {loading ? (
        <LoadingSkeleton />
      ) : overview ? (
        <>
          <section className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm">
              <p className="text-xs font-medium text-slate-500">Total Customers</p>
              <p className="mt-1 text-2xl font-bold text-slate-900">{overview.totalCustomers}</p>
            </div>
            <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm">
              <p className="text-xs font-medium text-slate-500">Active Restaurants</p>
              <p className="mt-1 text-2xl font-bold text-emerald-700">{overview.activeRestaurants}</p>
              <Link to="/admin/restaurants" className="mt-1 inline-block text-xs font-semibold text-amber-700">
                {overview.pendingRestaurantApprovals} pending approvals →
              </Link>
            </div>
            <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm">
              <p className="text-xs font-medium text-slate-500">Active Delivery Partners</p>
              <p className="mt-1 text-2xl font-bold text-emerald-700">{overview.activeDeliveryPartners}</p>
              <Link to="/admin/delivery-partners" className="mt-1 inline-block text-xs font-semibold text-amber-700">
                {overview.pendingDeliveryPartnerApprovals} pending approvals →
              </Link>
            </div>
            <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm">
              <p className="text-xs font-medium text-slate-500">Open Support Tickets</p>
              <p className="mt-1 text-2xl font-bold text-brand-600">{overview.openSupportTickets}</p>
              <Link to="/admin/support-audit" className="mt-1 inline-block text-xs font-semibold text-brand-600">
                Manage tickets →
              </Link>
            </div>
          </section>

          <section className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
            <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
              <p className="text-xs font-medium text-slate-500">Orders Breakdown</p>
              <p className="mt-1 text-2xl font-bold text-slate-900">{overview.totalOrders} total</p>
              <p className="mt-1 text-xs text-slate-600">
                Completed: <strong>{overview.completedOrders}</strong> · Cancelled:{' '}
                <strong>{overview.cancelledOrders}</strong>
              </p>
            </div>
            <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
              <p className="text-xs font-medium text-slate-500">Gross Sales (Captured)</p>
              <p className="mt-1 text-2xl font-bold text-emerald-700">{formatInr(overview.grossSales)}</p>
              <p className="mt-1 text-xs text-slate-600">
                Platform Delivery Fees: <strong>{formatInr(overview.platformDeliveryFees)}</strong>
              </p>
            </div>
            <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
              <p className="text-xs font-medium text-slate-500">Completed Refunds</p>
              <p className="mt-1 text-2xl font-bold text-rose-700">{formatInr(overview.totalRefunds)}</p>
              <Link to="/admin/payments-refunds" className="mt-1 inline-block text-xs font-semibold text-brand-600">
                Payments &amp; Refunds →
              </Link>
            </div>
          </section>
        </>
      ) : null}
    </motion.div>
  );
}
