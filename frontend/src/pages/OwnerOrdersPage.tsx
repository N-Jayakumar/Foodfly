import { useCallback, useEffect, useState } from 'react';
import { ArrowRight, Clock, Package, Search } from 'lucide-react';
import { Link, useParams } from 'react-router-dom';
import { FormAlert } from '../components/FormAlert';
import { OwnerRestaurantSubnav } from '../components/OwnerRestaurantSubnav';
import { ownerOrderAnalyticsService } from '../services/ownerOrderAnalyticsService';
import type { OrderStatus } from '../types/phase5';
import type { OwnerOrderSummary } from '../types/phase6';
import { parseApiError } from '../utils/errorParser';
import { formatInr, formatUtcTimestamp } from '../utils/formatters';

const STATUS_OPTIONS: Array<{ label: string; value: OrderStatus | '' }> = [
  { label: 'All Orders', value: '' },
  { label: 'Confirmed / New', value: 'CONFIRMED' },
  { label: 'Placed', value: 'PLACED' },
  { label: 'Accepted', value: 'ACCEPTED' },
  { label: 'Preparing', value: 'PREPARING' },
  { label: 'Ready for Pickup', value: 'READY_FOR_PICKUP' },
  { label: 'Cancelled', value: 'CANCELLED' },
  { label: 'Rejected', value: 'REJECTED' },
];

export function OwnerOrdersPage() {
  const { restaurantId } = useParams();
  const numericId = Number(restaurantId);

  const [orders, setOrders] = useState<OwnerOrderSummary[]>([]);
  const [statusFilter, setStatusFilter] = useState<OrderStatus | ''>('');
  const [search, setSearch] = useState('');
  const [sortBy, setSortBy] = useState('newest');
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalItems, setTotalItems] = useState(0);
  const [loading, setLoading] = useState(true);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [actionMsg, setActionMsg] = useState<string | null>(null);
  const [busyOrderId, setBusyOrderId] = useState<number | null>(null);

  const loadOrders = useCallback(async () => {
    setLoading(true);
    setErrorMsg(null);
    try {
      const res = await ownerOrderAnalyticsService.listOrders(numericId, {
        status: statusFilter,
        search: search.trim(),
        sortBy,
        page,
        size: 10,
      });
      setOrders(res.data.items);
      setTotalPages(res.data.totalPages);
      setTotalItems(res.data.totalItems);
    } catch (err) {
      setErrorMsg(parseApiError(err).message);
    } finally {
      setLoading(false);
    }
  }, [numericId, statusFilter, search, sortBy, page]);

  useEffect(() => {
    void loadOrders();
  }, [loadOrders]);

  const handleQuickTransition = async (orderId: number, targetStatus: OrderStatus) => {
    setErrorMsg(null);
    setActionMsg(null);
    setBusyOrderId(orderId);
    try {
      await ownerOrderAnalyticsService.transitionStatus(numericId, orderId, { targetStatus });
      setActionMsg(`Order updated to ${targetStatus}.`);
      await loadOrders();
    } catch (err) {
      setErrorMsg(parseApiError(err).message);
    } finally {
      setBusyOrderId(null);
    }
  };

  return (
    <div className="space-y-6">
      <div>
        <p className="text-xs font-semibold uppercase tracking-wider text-brand-600">
          Kitchen Operations
        </p>
        <h1 className="text-2xl font-bold text-slate-900">Order Management</h1>
        <p className="mt-1 text-sm text-slate-600">
          Accept paid orders, update kitchen preparation stages, and inspect order snapshots.
        </p>
      </div>

      <OwnerRestaurantSubnav restaurantId={numericId} />

      {errorMsg ? <FormAlert variant="error" message={errorMsg} /> : null}
      {actionMsg ? <FormAlert variant="success" message={actionMsg} /> : null}

      <div className="flex flex-wrap items-center gap-3 rounded-3xl border border-slate-200 bg-white p-4 shadow-card">
        <div className="relative flex-1 min-w-[200px]">
          <Search
            className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-slate-400"
            aria-hidden="true"
          />
          <input
            type="text"
            placeholder="Search by order number (e.g. FF-)"
            value={search}
            onChange={(e) => {
              setPage(0);
              setSearch(e.target.value);
            }}
            className="w-full rounded-xl border border-slate-300 py-2 pl-9 pr-3 text-xs text-slate-900 focus:border-brand-500 focus:outline-none"
          />
        </div>

        <select
          aria-label="Filter by order status"
          value={statusFilter}
          onChange={(e) => {
            setPage(0);
            setStatusFilter(e.target.value as OrderStatus | '');
          }}
          className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs font-semibold text-slate-800"
        >
          {STATUS_OPTIONS.map((opt) => (
            <option key={opt.label} value={opt.value}>
              {opt.label}
            </option>
          ))}
        </select>

        <select
          aria-label="Sort orders"
          value={sortBy}
          onChange={(e) => {
            setPage(0);
            setSortBy(e.target.value);
          }}
          className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs font-semibold text-slate-800"
        >
          <option value="newest">Newest First</option>
          <option value="oldest">Oldest First</option>
          <option value="highest_total">Highest Total</option>
          <option value="lowest_total">Lowest Total</option>
        </select>
      </div>

      {loading ? (
        <div className="space-y-3">
          <div className="h-28 animate-pulse rounded-3xl bg-slate-200" />
          <div className="h-28 animate-pulse rounded-3xl bg-slate-200" />
        </div>
      ) : orders.length === 0 ? (
        <div className="rounded-3xl border border-slate-200 bg-white p-10 text-center shadow-card">
          <Package className="mx-auto h-10 w-10 text-slate-400" aria-hidden="true" />
          <h2 className="mt-3 text-lg font-bold text-slate-900">No matching orders</h2>
          <p className="mt-1 text-sm text-slate-600">
            Incoming customer orders for this kitchen will appear here once placed and verified.
          </p>
        </div>
      ) : (
        <div className="space-y-3">
          {orders.map((order) => {
            const busy = busyOrderId === order.id;
            return (
              <div
                key={order.id}
                className="rounded-3xl border border-slate-200 bg-white p-5 shadow-card space-y-3"
              >
                <div className="flex flex-wrap items-start justify-between gap-3">
                  <div>
                    <div className="flex flex-wrap items-center gap-2">
                      <h2 className="text-base font-bold text-slate-900 font-mono">
                        #{order.orderNumber}
                      </h2>
                      <span className="rounded-full bg-slate-100 px-2.5 py-0.5 text-[11px] font-bold text-slate-800">
                        {order.orderStatus}
                      </span>
                      <span className="rounded-full bg-emerald-50 px-2.5 py-0.5 text-[11px] font-semibold text-emerald-700">
                        Payment: {order.paymentStatus}
                      </span>
                    </div>
                    <p className="mt-1 inline-flex items-center gap-1.5 text-xs text-slate-500">
                      <Clock className="h-3.5 w-3.5" aria-hidden="true" />
                      {formatUtcTimestamp(order.createdAt)} &bull; {order.itemCount} item(s)
                    </p>
                  </div>

                  <div className="text-right">
                    <p className="text-base font-bold font-mono text-slate-900">
                      {formatInr(order.totalAmount)}
                    </p>
                  </div>
                </div>

                {order.customerInstructions ? (
                  <p className="rounded-xl bg-amber-50 px-3 py-2 text-xs text-amber-900">
                    Note: {order.customerInstructions}
                  </p>
                ) : null}

                <div className="flex flex-wrap items-center justify-between gap-3 border-t border-slate-100 pt-3">
                  <div className="flex flex-wrap gap-2">
                    {(order.orderStatus === 'CONFIRMED' || order.orderStatus === 'PLACED') &&
                    order.paymentStatus === 'CAPTURED' ? (
                      <>
                        <button
                          type="button"
                          disabled={busy}
                          onClick={() => handleQuickTransition(order.id, 'ACCEPTED')}
                          className="rounded-xl bg-emerald-600 px-3.5 py-1.5 text-xs font-semibold text-white hover:bg-emerald-700 disabled:opacity-50"
                        >
                          Accept Order
                        </button>
                        <button
                          type="button"
                          disabled={busy}
                          onClick={() => handleQuickTransition(order.id, 'REJECTED')}
                          className="rounded-xl border border-rose-300 bg-white px-3.5 py-1.5 text-xs font-semibold text-rose-700 hover:bg-rose-50 disabled:opacity-50"
                        >
                          Reject
                        </button>
                      </>
                    ) : null}
                    {order.orderStatus === 'ACCEPTED' ? (
                      <button
                        type="button"
                        disabled={busy}
                        onClick={() => handleQuickTransition(order.id, 'PREPARING')}
                        className="rounded-xl bg-brand-600 px-3.5 py-1.5 text-xs font-semibold text-white hover:bg-brand-700 disabled:opacity-50"
                      >
                        Start Preparing
                      </button>
                    ) : null}
                    {order.orderStatus === 'PREPARING' ? (
                      <button
                        type="button"
                        disabled={busy}
                        onClick={() => handleQuickTransition(order.id, 'READY_FOR_PICKUP')}
                        className="rounded-xl bg-indigo-600 px-3.5 py-1.5 text-xs font-semibold text-white hover:bg-indigo-700 disabled:opacity-50"
                      >
                        Mark Ready for Pickup
                      </button>
                    ) : null}
                  </div>

                  <Link
                    to={`/restaurant/manage/${numericId}/orders/${order.id}`}
                    className="inline-flex items-center gap-1 text-xs font-semibold text-brand-700 hover:underline"
                  >
                    View Order Detail
                    <ArrowRight className="h-3.5 w-3.5" aria-hidden="true" />
                  </Link>
                </div>
              </div>
            );
          })}
        </div>
      )}

      {totalPages > 1 ? (
        <div className="flex items-center justify-between text-xs text-slate-600">
          <span>
            Page {page + 1} of {totalPages} ({totalItems} orders)
          </span>
          <div className="flex gap-2">
            <button
              type="button"
              disabled={page <= 0}
              onClick={() => setPage((p) => Math.max(0, p - 1))}
              className="rounded-xl border border-slate-300 bg-white px-3 py-1.5 font-semibold disabled:opacity-40"
            >
              Previous
            </button>
            <button
              type="button"
              disabled={page + 1 >= totalPages}
              onClick={() => setPage((p) => p + 1)}
              className="rounded-xl border border-slate-300 bg-white px-3 py-1.5 font-semibold disabled:opacity-40"
            >
              Next
            </button>
          </div>
        </div>
      ) : null}
    </div>
  );
}
