import { useCallback, useEffect, useState } from 'react';
import { motion } from 'framer-motion';
import { AdminSubnav } from '../components/AdminSubnav';
import { FormAlert } from '../components/FormAlert';
import { LoadingSkeleton } from '../components/LoadingSkeleton';
import { adminPortalService } from '../services/adminPortalService';
import type { PaymentStatus } from '../types/phase5';
import type { AdminPaymentView, AdminRefundView } from '../types/phase8';
import { parseApiError } from '../utils/errorParser';

export function AdminPaymentsRefundsPage() {
  const [payments, setPayments] = useState<AdminPaymentView[]>([]);
  const [refunds, setRefunds] = useState<AdminRefundView[]>([]);
  const [statusFilter, setStatusFilter] = useState<PaymentStatus | ''>('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);
  const [notesByRefund, setNotesByRefund] = useState<Record<number, string>>({});

  const loadData = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [payRes, refRes] = await Promise.all([
        adminPortalService.listPayments(statusFilter),
        adminPortalService.listRefunds(),
      ]);
      setPayments(payRes.data);
      setRefunds(refRes.data);
    } catch (err) {
      setError(parseApiError(err).message);
    } finally {
      setLoading(false);
    }
  }, [statusFilter]);

  useEffect(() => {
    void loadData();
  }, [loadData]);

  const handleDecision = async (refundId: number, approve: boolean) => {
    setError(null);
    setFeedback(null);
    try {
      const res = await adminPortalService.decideRefund(refundId, {
        approve,
        adminNotes: notesByRefund[refundId] || (approve ? 'Approved for gateway payout' : 'Rejected by admin'),
      });
      setFeedback(`Refund #${refundId} updated to ${res.data.status}.`);
      await loadData();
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
          <h1 className="text-2xl font-bold text-slate-900">Payments &amp; Refund Reconciliation</h1>
        </div>
        <AdminSubnav />
      </div>

      {error ? <FormAlert variant="error" message={error} /> : null}
      {feedback ? <FormAlert variant="success" message={feedback} /> : null}

      {loading ? (
        <LoadingSkeleton />
      ) : (
        <>
          <section className="rounded-3xl border border-slate-200 bg-white p-6 shadow-sm space-y-4">
            <h2 className="text-lg font-bold text-slate-900">Refund Requests Queue</h2>
            {refunds.length === 0 ? (
              <p className="text-sm text-slate-500">No refund requests recorded.</p>
            ) : (
              <div className="space-y-3">
                {refunds.map((r) => (
                  <div
                    key={r.id}
                    className="flex flex-wrap items-center justify-between gap-4 rounded-2xl border border-slate-200 p-4"
                  >
                    <div className="text-xs space-y-1">
                      <p className="text-sm font-bold text-slate-900">
                        {r.orderNumber} · ₹{Number(r.amountInr).toFixed(2)} ·{' '}
                        <span className="text-brand-700">{r.status}</span>
                      </p>
                      <p className="text-slate-600">
                        Ref: {r.paymentReference} · Requested by: {r.requestedByEmail}
                      </p>
                      <p className="text-slate-600">Reason: {r.reason}</p>
                    </div>
                    {r.status === 'REQUESTED' ? (
                      <div className="flex flex-wrap items-center gap-2">
                        <input
                          type="text"
                          placeholder="Admin notes..."
                          value={notesByRefund[r.id] ?? ''}
                          onChange={(e) => setNotesByRefund((p) => ({ ...p, [r.id]: e.target.value }))}
                          className="rounded-xl border border-slate-200 px-3 py-1.5 text-xs"
                        />
                        <button
                          type="button"
                          onClick={() => void handleDecision(r.id, true)}
                          className="rounded-xl bg-emerald-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-emerald-700"
                        >
                          Approve (Pending Gateway)
                        </button>
                        <button
                          type="button"
                          onClick={() => void handleDecision(r.id, false)}
                          className="rounded-xl bg-rose-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-rose-700"
                        >
                          Reject
                        </button>
                      </div>
                    ) : null}
                  </div>
                ))}
              </div>
            )}
          </section>

          <section className="rounded-3xl border border-slate-200 bg-white p-6 shadow-sm space-y-4">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <h2 className="text-lg font-bold text-slate-900">Payment Transactions</h2>
              <select
                value={statusFilter}
                onChange={(e) => setStatusFilter(e.target.value as PaymentStatus | '')}
                className="rounded-xl border border-slate-200 px-3 py-1.5 text-xs"
              >
                <option value="">All Statuses</option>
                <option value="CREATED">CREATED</option>
                <option value="PENDING">PENDING</option>
                <option value="AUTHORIZED">AUTHORIZED</option>
                <option value="CAPTURED">CAPTURED</option>
                <option value="FAILED">FAILED</option>
                <option value="CANCELLED">CANCELLED</option>
              </select>
            </div>
            {payments.length === 0 ? (
              <p className="text-sm text-slate-500">No payment transactions recorded yet.</p>
            ) : (
              <div className="overflow-x-auto">
                <table className="w-full text-left text-xs">
                  <thead>
                    <tr className="border-b border-slate-200 uppercase text-slate-500">
                      <th className="py-2 pr-3">Reference</th>
                      <th className="py-2 pr-3">Order #</th>
                      <th className="py-2 pr-3">Customer</th>
                      <th className="py-2 pr-3">Status</th>
                      <th className="py-2 pr-3">Signature</th>
                      <th className="py-2 text-right">Amount</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100">
                    {payments.map((p) => (
                      <tr key={p.id}>
                        <td className="py-2.5 pr-3 font-semibold">{p.paymentReference}</td>
                        <td className="py-2.5 pr-3">{p.orderNumber}</td>
                        <td className="py-2.5 pr-3 text-slate-600">{p.customerEmail}</td>
                        <td className="py-2.5 pr-3 font-semibold">{p.status}</td>
                        <td className="py-2.5 pr-3">{p.signatureVerified ? 'Verified' : 'Unverified'}</td>
                        <td className="py-2.5 text-right font-bold">₹{Number(p.amountInr).toFixed(2)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </section>
        </>
      )}
    </motion.div>
  );
}
