import { useCallback, useEffect, useState } from 'react';
import { motion } from 'framer-motion';
import { AdminSubnav } from '../components/AdminSubnav';
import { FormAlert } from '../components/FormAlert';
import { LoadingSkeleton } from '../components/LoadingSkeleton';
import { adminPortalService } from '../services/adminPortalService';
import type { AdminAnalyticsResponse } from '../types/phase8';
import { parseApiError } from '../utils/errorParser';

function formatInr(val: number): string {
  return `₹${Number(val ?? 0).toFixed(2)}`;
}

export function AdminAnalyticsPage() {
  const [analytics, setAnalytics] = useState<AdminAnalyticsResponse | null>(null);
  const [fromDate, setFromDate] = useState('');
  const [toDate, setToDate] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const loadAnalytics = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await adminPortalService.getAnalytics({ from: fromDate, to: toDate });
      setAnalytics(res.data);
    } catch (err) {
      setError(parseApiError(err).message);
    } finally {
      setLoading(false);
    }
  }, [fromDate, toDate]);

  useEffect(() => {
    void loadAnalytics();
  }, [loadAnalytics]);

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
          <h1 className="text-2xl font-bold text-slate-900">Platform Analytics &amp; Trends</h1>
        </div>
        <AdminSubnav />
      </div>

      <section className="flex flex-wrap items-end gap-3 rounded-2xl border border-slate-200 bg-white p-4 shadow-sm">
        <div>
          <label className="block text-xs font-semibold text-slate-600">From</label>
          <input
            type="date"
            value={fromDate}
            onChange={(e) => setFromDate(e.target.value)}
            className="mt-1 rounded-xl border border-slate-200 px-3 py-1.5 text-sm"
          />
        </div>
        <div>
          <label className="block text-xs font-semibold text-slate-600">To</label>
          <input
            type="date"
            value={toDate}
            onChange={(e) => setToDate(e.target.value)}
            className="mt-1 rounded-xl border border-slate-200 px-3 py-1.5 text-sm"
          />
        </div>
        <button
          type="button"
          onClick={() => void loadAnalytics()}
          className="rounded-xl bg-brand-600 px-4 py-2 text-xs font-semibold text-white hover:bg-brand-700"
        >
          Refresh
        </button>
      </section>

      {error ? <FormAlert variant="error" message={error} /> : null}

      {loading ? (
        <LoadingSkeleton />
      ) : analytics ? (
        <>
          <section className="grid gap-4 sm:grid-cols-2 lg:grid-cols-6">
            <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm">
              <p className="text-xs text-slate-500">Orders</p>
              <p className="mt-1 text-xl font-bold">{analytics.totalOrdersInRange}</p>
            </div>
            <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm">
              <p className="text-xs text-slate-500">Completed</p>
              <p className="mt-1 text-xl font-bold text-emerald-700">{analytics.completedOrdersInRange}</p>
            </div>
            <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm">
              <p className="text-xs text-slate-500">Cancelled</p>
              <p className="mt-1 text-xl font-bold text-rose-700">{analytics.cancelledOrdersInRange}</p>
            </div>
            <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm">
              <p className="text-xs text-slate-500">Refund Requests</p>
              <p className="mt-1 text-xl font-bold">{analytics.refundRequestsInRange}</p>
            </div>
            <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm">
              <p className="text-xs text-slate-500">Active Customers</p>
              <p className="mt-1 text-xl font-bold">{analytics.activeCustomersInRange}</p>
            </div>
            <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm">
              <p className="text-xs text-slate-500">Gross Sales</p>
              <p className="mt-1 text-xl font-bold text-emerald-700">{formatInr(analytics.grossSalesInRange)}</p>
            </div>
          </section>

          <section className="grid gap-6 lg:grid-cols-2">
            <div className="rounded-3xl border border-slate-200 bg-white p-6 shadow-sm">
              <h2 className="text-base font-bold text-slate-900">Daily Sales &amp; Order Trends</h2>
              {analytics.dailyTrends.length === 0 ? (
                <p className="mt-3 text-sm text-slate-500">No order activity in the selected range.</p>
              ) : (
                <div className="mt-3 overflow-x-auto">
                  <table className="w-full text-left text-xs">
                    <thead>
                      <tr className="border-b border-slate-200 text-slate-500">
                        <th className="py-2 pr-3">Date</th>
                        <th className="py-2 pr-3">Orders</th>
                        <th className="py-2 pr-3">Cancelled</th>
                        <th className="py-2 text-right">Sales</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-slate-100">
                      {analytics.dailyTrends.map((d) => (
                        <tr key={d.date}>
                          <td className="py-2 pr-3 font-semibold">{d.date}</td>
                          <td className="py-2 pr-3">{d.orderCount}</td>
                          <td className="py-2 pr-3">{d.cancelledCount}</td>
                          <td className="py-2 text-right font-bold">{formatInr(d.grossSales)}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </div>

            <div className="rounded-3xl border border-slate-200 bg-white p-6 shadow-sm">
              <h2 className="text-base font-bold text-slate-900">Restaurant Performance</h2>
              {analytics.restaurantPerformance.length === 0 ? (
                <p className="mt-3 text-sm text-slate-500">No restaurant order performance data yet.</p>
              ) : (
                <div className="mt-3 overflow-x-auto">
                  <table className="w-full text-left text-xs">
                    <thead>
                      <tr className="border-b border-slate-200 text-slate-500">
                        <th className="py-2 pr-3">Restaurant</th>
                        <th className="py-2 pr-3">Orders</th>
                        <th className="py-2 text-right">Gross Sales</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-slate-100">
                      {analytics.restaurantPerformance.map((r) => (
                        <tr key={r.restaurantId}>
                          <td className="py-2 pr-3 font-semibold">{r.restaurantName}</td>
                          <td className="py-2 pr-3">{r.orderCount}</td>
                          <td className="py-2 text-right font-bold">{formatInr(r.grossSales)}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </div>
          </section>
        </>
      ) : null}
    </motion.div>
  );
}
