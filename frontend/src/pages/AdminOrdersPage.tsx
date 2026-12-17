import { useCallback, useEffect, useState } from 'react';
import { motion } from 'framer-motion';
import { AdminSubnav } from '../components/AdminSubnav';
import { FormAlert } from '../components/FormAlert';
import { LoadingSkeleton } from '../components/LoadingSkeleton';
import { adminPortalService } from '../services/adminPortalService';
import type { OrderStatus } from '../types/phase5';
import type { AdminOrderDetailView, PagedAdminOrdersResponse } from '../types/phase8';
import { parseApiError } from '../utils/errorParser';

export function AdminOrdersPage() {
  const [data, setData] = useState<PagedAdminOrdersResponse | null>(null);
  const [selectedDetail, setSelectedDetail] = useState<AdminOrderDetailView | null>(null);
  const [search, setSearch] = useState('');
  const [status, setStatus] = useState<OrderStatus | ''>('');
  const [fromDate, setFromDate] = useState('');
  const [toDate, setToDate] = useState('');
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const loadOrders = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await adminPortalService.listOrders({
        status,
        search,
        from: fromDate,
        to: toDate,
        page,
        size: 15,
      });
      setData(res.data);
    } catch (err) {
      setError(parseApiError(err).message);
    } finally {
      setLoading(false);
    }
  }, [status, search, fromDate, toDate, page]);

  useEffect(() => {
    void loadOrders();
  }, [loadOrders]);

  const openDetail = async (orderId: number) => {
    setError(null);
    try {
      const res = await adminPortalService.getOrderDetail(orderId);
      setSelectedDetail(res.data);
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
          <h1 className="text-2xl font-bold text-slate-900">Platform Order Management</h1>
        </div>
        <AdminSubnav />
      </div>

      <section className="flex flex-wrap items-end gap-3 rounded-2xl border border-slate-200 bg-white p-4 shadow-sm">
        <div className="flex-1 min-w-[200px]">
          <label className="block text-xs font-semibold text-slate-600">Search Order / Customer / Restaurant</label>
          <input
            type="text"
            value={search}
            onChange={(e) => {
              setPage(0);
              setSearch(e.target.value);
            }}
            placeholder="Order #, email, restaurant..."
            className="mt-1 w-full rounded-xl border border-slate-200 px-3 py-1.5 text-sm"
          />
        </div>
        <div>
          <label className="block text-xs font-semibold text-slate-600">Order Status</label>
          <select
            value={status}
            onChange={(e) => {
              setPage(0);
              setStatus(e.target.value as OrderStatus | '');
            }}
            className="mt-1 rounded-xl border border-slate-200 px-3 py-1.5 text-sm"
          >
            <option value="">All Statuses</option>
            <option value="PAYMENT_PENDING">PAYMENT_PENDING</option>
            <option value="PLACED">PLACED</option>
            <option value="ACCEPTED">ACCEPTED</option>
            <option value="PREPARING">PREPARING</option>
            <option value="READY_FOR_PICKUP">READY_FOR_PICKUP</option>
            <option value="OUT_FOR_DELIVERY">OUT_FOR_DELIVERY</option>
            <option value="DELIVERED">DELIVERED</option>
            <option value="CANCELLED">CANCELLED</option>
            <option value="REJECTED">REJECTED</option>
          </select>
        </div>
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
      </section>

      {error ? <FormAlert variant="error" message={error} /> : null}

      {selectedDetail ? (
        <section className="rounded-3xl border border-brand-200 bg-brand-50/40 p-6 shadow-sm space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <h2 className="text-lg font-bold text-slate-900">
              Order Detail · {selectedDetail.summary.orderNumber}
            </h2>
            <button
              type="button"
              onClick={() => setSelectedDetail(null)}
              className="rounded-xl border border-slate-200 bg-white px-3 py-1 text-xs font-semibold text-slate-700"
            >
              Close
            </button>
          </div>
          <div className="grid gap-4 md:grid-cols-3 text-xs text-slate-700">
            <div className="rounded-2xl bg-white p-3 border border-slate-200">
              <p className="font-bold text-slate-900">Customer &amp; Drop-off</p>
              <p>{selectedDetail.summary.customerName} ({selectedDetail.summary.customerEmail})</p>
              <p>{selectedDetail.deliveryPhone}</p>
              <p>{selectedDetail.deliveryAddressLine}</p>
            </div>
            <div className="rounded-2xl bg-white p-3 border border-slate-200">
              <p className="font-bold text-slate-900">Restaurant &amp; Partner</p>
              <p>Restaurant: {selectedDetail.summary.restaurantName}</p>
              <p>Partner: {selectedDetail.summary.deliveryPartnerName || 'Unassigned'}</p>
              <p>Assignment: {selectedDetail.summary.deliveryAssignmentStatus || 'None'}</p>
            </div>
            <div className="rounded-2xl bg-white p-3 border border-slate-200">
              <p className="font-bold text-slate-900">Payment &amp; Totals</p>
              <p>Order Status: {selectedDetail.summary.orderStatus}</p>
              <p>Payment Status: {selectedDetail.summary.paymentStatus}</p>
              <p>Refund Status: {selectedDetail.summary.refundStatus || 'None'}</p>
              <p>Total: ₹{Number(selectedDetail.summary.totalAmount).toFixed(2)}</p>
            </div>
          </div>
          <div className="grid gap-4 md:grid-cols-2 text-xs">
            <div className="rounded-2xl bg-white p-3 border border-slate-200">
              <p className="font-bold text-slate-900 mb-2">Items</p>
              <ul className="space-y-1">
                {selectedDetail.items.map((item, idx) => (
                  <li key={idx}>
                    {item.quantity}× {item.foodName} — ₹{Number(item.lineTotal).toFixed(2)}
                  </li>
                ))}
              </ul>
            </div>
            <div className="rounded-2xl bg-white p-3 border border-slate-200">
              <p className="font-bold text-slate-900 mb-2">Status Timeline</p>
              {selectedDetail.timeline.length === 0 ? (
                <p className="text-slate-500">No status transitions recorded.</p>
              ) : (
                <ul className="space-y-1">
                  {selectedDetail.timeline.map((t, idx) => (
                    <li key={idx}>
                      <strong>{t.toStatus}</strong> ({t.actorRole}) · {new Date(t.changedAt).toLocaleString()}
                      {t.notes ? ` — ${t.notes}` : ''}
                    </li>
                  ))}
                </ul>
              )}
            </div>
          </div>
        </section>
      ) : null}

      {loading ? (
        <LoadingSkeleton />
      ) : !data || data.items.length === 0 ? (
        <div className="rounded-3xl border border-dashed border-slate-200 bg-white p-8 text-center text-sm text-slate-500">
          No orders found matching your criteria.
        </div>
      ) : (
        <div className="rounded-3xl border border-slate-200 bg-white p-4 shadow-sm overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead>
              <tr className="border-b border-slate-200 uppercase text-slate-500">
                <th className="py-2 pr-3">Order #</th>
                <th className="py-2 pr-3">Customer</th>
                <th className="py-2 pr-3">Restaurant</th>
                <th className="py-2 pr-3">Order Status</th>
                <th className="py-2 pr-3">Payment</th>
                <th className="py-2 pr-3">Total</th>
                <th className="py-2 text-right">Action</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {data.items.map((o) => (
                <tr key={o.id}>
                  <td className="py-3 pr-3 font-bold text-slate-900">{o.orderNumber}</td>
                  <td className="py-3 pr-3 text-slate-600">{o.customerEmail}</td>
                  <td className="py-3 pr-3 text-slate-700">{o.restaurantName}</td>
                  <td className="py-3 pr-3 font-semibold">{o.orderStatus}</td>
                  <td className="py-3 pr-3">{o.paymentStatus}</td>
                  <td className="py-3 pr-3 font-semibold">₹{Number(o.totalAmount).toFixed(2)}</td>
                  <td className="py-3 text-right">
                    <button
                      type="button"
                      onClick={() => void openDetail(o.id)}
                      className="rounded-lg border border-slate-200 px-2.5 py-1 font-semibold text-brand-700 hover:bg-brand-50"
                    >
                      Inspect
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
          <div className="mt-4 flex items-center justify-between text-xs text-slate-600">
            <span>
              Page {data.page + 1} of {Math.max(data.totalPages, 1)} ({data.totalItems} orders)
            </span>
            <div className="flex gap-2">
              <button
                type="button"
                disabled={page === 0}
                onClick={() => setPage((p) => Math.max(0, p - 1))}
                className="rounded-lg border border-slate-200 px-3 py-1 disabled:opacity-40"
              >
                Previous
              </button>
              <button
                type="button"
                disabled={page + 1 >= data.totalPages}
                onClick={() => setPage((p) => p + 1)}
                className="rounded-lg border border-slate-200 px-3 py-1 disabled:opacity-40"
              >
                Next
              </button>
            </div>
          </div>
        </div>
      )}
    </motion.div>
  );
}
