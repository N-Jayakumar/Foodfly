import { useCallback, useEffect, useState } from 'react';
import { motion } from 'framer-motion';
import { DeliverySubnav } from '../components/DeliverySubnav';
import { FormAlert } from '../components/FormAlert';
import { LoadingSkeleton } from '../components/LoadingSkeleton';
import { deliveryPartnerService } from '../services/deliveryPartnerService';
import { parseApiError } from '../utils/errorParser';
import type { DeliveryEarningsSummaryResponse } from '../types/phase7';

function formatCurrency(val: number): string {
  return `₹${Number(val ?? 0).toFixed(2)}`;
}

export function DeliveryEarningsPage() {
  const [earnings, setEarnings] = useState<DeliveryEarningsSummaryResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const loadEarnings = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await deliveryPartnerService.getEarnings();
      setEarnings(res.data);
    } catch (err) {
      setError(parseApiError(err).message);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadEarnings();
  }, [loadEarnings]);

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
            Delivery Partner Portal
          </p>
          <h1 className="text-2xl font-bold text-slate-900">Earnings &amp; Payout Ledger</h1>
        </div>
        <DeliverySubnav />
      </div>

      {error ? <FormAlert variant="error" message={error} /> : null}

      {loading ? (
        <LoadingSkeleton />
      ) : earnings ? (
        <>
          <section className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm">
              <p className="text-xs font-medium text-slate-500">Daily Earnings</p>
              <p className="mt-1 text-2xl font-bold text-emerald-700">
                {formatCurrency(earnings.dailyEarnings)}
              </p>
            </div>
            <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm">
              <p className="text-xs font-medium text-slate-500">Weekly Earnings</p>
              <p className="mt-1 text-2xl font-bold text-slate-900">
                {formatCurrency(earnings.weeklyEarnings)}
              </p>
            </div>
            <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm">
              <p className="text-xs font-medium text-slate-500">Monthly Earnings</p>
              <p className="mt-1 text-2xl font-bold text-slate-900">
                {formatCurrency(earnings.monthlyEarnings)}
              </p>
            </div>
            <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm">
              <p className="text-xs font-medium text-slate-500">
                Total ({earnings.completedDeliveriesCount} deliveries)
              </p>
              <p className="mt-1 text-2xl font-bold text-brand-600">
                {formatCurrency(earnings.totalEarnings)}
              </p>
            </div>
          </section>

          <section className="rounded-3xl border border-slate-200 bg-white p-6 shadow-sm">
            <h2 className="text-lg font-bold text-slate-900">Completed Delivery Payouts</h2>
            {earnings.transactions.length === 0 ? (
              <p className="mt-4 text-sm text-slate-500">No payouts recorded yet.</p>
            ) : (
              <div className="mt-4 overflow-x-auto">
                <table className="w-full text-left text-sm">
                  <thead>
                    <tr className="border-b border-slate-200 text-xs uppercase text-slate-500">
                      <th className="py-2 pr-4">Order</th>
                      <th className="py-2 pr-4">Restaurant</th>
                      <th className="py-2 pr-4">Earned At</th>
                      <th className="py-2 text-right">Payout</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100">
                    {earnings.transactions.map((tx) => (
                      <tr key={tx.id}>
                        <td className="py-3 pr-4 font-semibold text-slate-900">{tx.orderNumber}</td>
                        <td className="py-3 pr-4 text-slate-600">{tx.restaurantName}</td>
                        <td className="py-3 pr-4 text-xs text-slate-500">
                          {new Date(tx.earnedAt).toLocaleString()}
                        </td>
                        <td className="py-3 text-right font-bold text-emerald-700">
                          {formatCurrency(tx.payoutAmount)}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </section>
        </>
      ) : null}
    </motion.div>
  );
}
