import { useCallback, useEffect, useState } from 'react';
import { FormAlert } from '../components/FormAlert';
import { LoadingSkeleton } from '../components/LoadingSkeleton';
import { realtimeService } from '../services/realtimeService';
import type { ScheduledOrderView } from '../types/phase9';
import { parseApiError } from '../utils/errorParser';

export function CustomerScheduledOrdersPage() {
  const [items, setItems] = useState<ScheduledOrderView[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);

  const loadScheduled = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await realtimeService.listScheduledOrders();
      setItems(res.data);
    } catch (err) {
      setError(parseApiError(err).message);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadScheduled();
  }, [loadScheduled]);

  const handleCancel = async (id: number) => {
    setError(null);
    setFeedback(null);
    try {
      await realtimeService.cancelScheduledOrder(id);
      setFeedback(`Scheduled order #${id} cancelled.`);
      await loadScheduled();
    } catch (err) {
      setError(parseApiError(err).message);
    }
  };

  return (
    <div className="mx-auto max-w-4xl space-y-6">
      <div>
        <p className="text-xs font-semibold uppercase tracking-[0.2em] text-brand-600">
          Scheduled Ordering
        </p>
        <h1 className="text-2xl font-bold text-slate-900">My Scheduled Orders</h1>
        <p className="text-xs text-slate-500">
          Scheduled orders run automatically via the backend scheduler within restaurant operating hours.
        </p>
      </div>

      {error ? <FormAlert variant="error" message={error} /> : null}
      {feedback ? <FormAlert variant="success" message={feedback} /> : null}

      {loading ? (
        <LoadingSkeleton />
      ) : items.length === 0 ? (
        <div className="rounded-3xl border border-dashed border-slate-200 bg-white p-8 text-center text-sm text-slate-500">
          No scheduled orders yet.
        </div>
      ) : (
        <div className="space-y-3">
          {items.map((s) => (
            <div
              key={s.id}
              className="flex flex-wrap items-center justify-between gap-4 rounded-2xl border border-slate-200 bg-white p-4 shadow-sm text-xs"
            >
              <div className="space-y-1">
                <p className="text-sm font-bold text-slate-900">
                  {s.restaurantName} · <span className="text-brand-700">{s.status}</span>
                </p>
                <p className="text-slate-600">
                  Scheduled for: {new Date(s.scheduledFor).toLocaleString()} · {s.deliveryAddressLine}
                </p>
                {s.failureReason ? <p className="text-rose-600">{s.failureReason}</p> : null}
              </div>
              {s.status === 'SCHEDULED' ? (
                <button
                  type="button"
                  onClick={() => void handleCancel(s.id)}
                  className="rounded-xl border border-rose-200 bg-rose-50 px-3 py-1.5 font-semibold text-rose-700 hover:bg-rose-100"
                >
                  Cancel Schedule
                </button>
              ) : null}
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
