import { useCallback, useEffect, useState } from 'react';
import { motion } from 'framer-motion';
import { DeliverySubnav } from '../components/DeliverySubnav';
import { FormAlert } from '../components/FormAlert';
import { LoadingSkeleton } from '../components/LoadingSkeleton';
import { deliveryPartnerService } from '../services/deliveryPartnerService';
import { parseApiError } from '../utils/errorParser';
import type { DeliveryAssignmentView } from '../types/phase7';

export function DeliveryHistoryPage() {
  const [history, setHistory] = useState<DeliveryAssignmentView[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const loadHistory = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await deliveryPartnerService.getHistory();
      setHistory(res.data);
    } catch (err) {
      setError(parseApiError(err).message);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadHistory();
  }, [loadHistory]);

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
          <h1 className="text-2xl font-bold text-slate-900">Delivery History</h1>
        </div>
        <DeliverySubnav />
      </div>

      {error ? <FormAlert variant="error" message={error} /> : null}

      {loading ? (
        <LoadingSkeleton />
      ) : history.length === 0 ? (
        <div className="rounded-3xl border border-dashed border-slate-200 bg-white p-8 text-center text-sm text-slate-500">
          No completed, cancelled, failed, or rejected deliveries recorded yet.
        </div>
      ) : (
        <div className="space-y-3">
          {history.map((item) => (
            <div
              key={item.id}
              className="flex flex-wrap items-center justify-between gap-4 rounded-2xl border border-slate-200 bg-white p-4 shadow-sm"
            >
              <div>
                <div className="flex items-center gap-2">
                  <span className="text-sm font-bold text-slate-900">{item.orderNumber}</span>
                  <span
                    className={`rounded-full px-2.5 py-0.5 text-xs font-bold ${
                      item.status === 'DELIVERED'
                        ? 'bg-emerald-100 text-emerald-700'
                        : 'bg-rose-100 text-rose-700'
                    }`}
                  >
                    {item.status}
                  </span>
                </div>
                <p className="mt-1 text-xs text-slate-600">
                  {item.restaurantName} ({item.restaurantLocality}) → {item.customerDeliveryAddress}
                </p>
                {item.failureReason ? (
                  <p className="mt-1 text-xs text-rose-600">Reason: {item.failureReason}</p>
                ) : null}
              </div>
              <div className="text-right">
                <p className="text-sm font-bold text-slate-900">
                  ₹{Number(item.estimatedPayoutAmount ?? 0).toFixed(2)}
                </p>
                <p className="text-xs text-slate-500">
                  {item.deliveredAt
                    ? `Delivered ${new Date(item.deliveredAt).toLocaleString()}`
                    : item.cancelledAt
                    ? `Closed ${new Date(item.cancelledAt).toLocaleString()}`
                    : new Date(item.createdAt).toLocaleString()}
                </p>
              </div>
            </div>
          ))}
        </div>
      )}
    </motion.div>
  );
}
