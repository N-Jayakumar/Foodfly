import { useCallback, useEffect, useState } from 'react';
import { ArrowLeft, Clock, MapPin, Receipt, ShieldCheck } from 'lucide-react';
import { Link, useParams } from 'react-router-dom';
import { FormAlert } from '../components/FormAlert';
import { OwnerRestaurantSubnav } from '../components/OwnerRestaurantSubnav';
import { DietaryBadge } from '../components/RestaurantBadges';
import { ownerOrderAnalyticsService } from '../services/ownerOrderAnalyticsService';
import type { OrderStatus } from '../types/phase5';
import type { OwnerOrderDetail } from '../types/phase6';
import { parseApiError } from '../utils/errorParser';
import { formatInr, formatUtcTimestamp } from '../utils/formatters';

export function OwnerOrderDetailPage() {
  const { restaurantId, orderId } = useParams();
  const numericRestaurantId = Number(restaurantId);
  const numericOrderId = Number(orderId);

  const [order, setOrder] = useState<OwnerOrderDetail | null>(null);
  const [notes, setNotes] = useState('');
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [successMsg, setSuccessMsg] = useState<string | null>(null);

  const loadOrder = useCallback(async () => {
    setLoading(true);
    setErrorMsg(null);
    try {
      const res = await ownerOrderAnalyticsService.getOrderDetail(
        numericRestaurantId,
        numericOrderId
      );
      setOrder(res.data);
    } catch (err) {
      setErrorMsg(parseApiError(err).message);
    } finally {
      setLoading(false);
    }
  }, [numericRestaurantId, numericOrderId]);

  useEffect(() => {
    void loadOrder();
  }, [loadOrder]);

  const handleTransition = async (targetStatus: OrderStatus) => {
    setBusy(true);
    setErrorMsg(null);
    setSuccessMsg(null);
    try {
      const res = await ownerOrderAnalyticsService.transitionStatus(
        numericRestaurantId,
        numericOrderId,
        {
          targetStatus,
          notes: notes.trim() || undefined,
        }
      );
      setOrder(res.data);
      setNotes('');
      setSuccessMsg(`Order transitioned to ${targetStatus}.`);
    } catch (err) {
      setErrorMsg(parseApiError(err).message);
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="space-y-6">
      <div>
        <Link
          to={`/restaurant/manage/${numericRestaurantId}/orders`}
          className="inline-flex items-center gap-1.5 text-xs font-semibold text-slate-600 hover:text-slate-900"
        >
          <ArrowLeft className="h-3.5 w-3.5" aria-hidden="true" />
          Back to Orders
        </Link>
        <h1 className="mt-1 text-2xl font-bold text-slate-900">
          {order ? `Order #${order.orderNumber}` : 'Order Detail'}
        </h1>
      </div>

      <OwnerRestaurantSubnav restaurantId={numericRestaurantId} />

      {errorMsg ? <FormAlert variant="error" message={errorMsg} /> : null}
      {successMsg ? <FormAlert variant="success" message={successMsg} /> : null}

      {loading ? (
        <div className="h-44 animate-pulse rounded-3xl bg-slate-200" />
      ) : !order ? null : (
        <div className="grid gap-6 lg:grid-cols-3">
          <div className="space-y-4 lg:col-span-2">
            <section className="rounded-3xl border border-slate-200 bg-white p-5 shadow-card space-y-4">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div className="flex items-center gap-2">
                  <span className="rounded-full bg-slate-100 px-3 py-1 text-xs font-bold text-slate-800">
                    {order.orderStatus}
                  </span>
                  <span className="rounded-full bg-emerald-50 px-3 py-1 text-xs font-semibold text-emerald-700">
                    Payment: {order.paymentStatus}
                  </span>
                </div>
                <span className="text-xs text-slate-500">
                  Placed: {formatUtcTimestamp(order.createdAt)}
                </span>
              </div>

              {(order.orderStatus === 'CONFIRMED' ||
                order.orderStatus === 'PLACED' ||
                order.orderStatus === 'ACCEPTED' ||
                order.orderStatus === 'PREPARING') && (
                <div className="rounded-2xl bg-surface-canvas p-4 space-y-3 border border-slate-200">
                  <input
                    type="text"
                    placeholder="Optional kitchen note or rejection reason"
                    value={notes}
                    onChange={(e) => setNotes(e.target.value)}
                    className="w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs text-slate-900"
                  />
                  <div className="flex flex-wrap gap-2">
                    {(order.orderStatus === 'CONFIRMED' || order.orderStatus === 'PLACED') &&
                    order.paymentStatus === 'CAPTURED' ? (
                      <>
                        <button
                          type="button"
                          disabled={busy}
                          onClick={() => handleTransition('ACCEPTED')}
                          className="rounded-xl bg-emerald-600 px-4 py-2 text-xs font-semibold text-white hover:bg-emerald-700 disabled:opacity-50"
                        >
                          Accept Order
                        </button>
                        <button
                          type="button"
                          disabled={busy}
                          onClick={() => handleTransition('REJECTED')}
                          className="rounded-xl border border-rose-300 bg-white px-4 py-2 text-xs font-semibold text-rose-700 hover:bg-rose-50 disabled:opacity-50"
                        >
                          Reject Order
                        </button>
                      </>
                    ) : null}
                    {order.orderStatus === 'ACCEPTED' ? (
                      <>
                        <button
                          type="button"
                          disabled={busy}
                          onClick={() => handleTransition('PREPARING')}
                          className="rounded-xl bg-brand-600 px-4 py-2 text-xs font-semibold text-white hover:bg-brand-700 disabled:opacity-50"
                        >
                          Start Preparing
                        </button>
                        <button
                          type="button"
                          disabled={busy}
                          onClick={() => handleTransition('CANCELLED')}
                          className="rounded-xl border border-rose-300 bg-white px-4 py-2 text-xs font-semibold text-rose-700 hover:bg-rose-50 disabled:opacity-50"
                        >
                          Cancel Order
                        </button>
                      </>
                    ) : null}
                    {order.orderStatus === 'PREPARING' ? (
                      <button
                        type="button"
                        disabled={busy}
                        onClick={() => handleTransition('READY_FOR_PICKUP')}
                        className="rounded-xl bg-indigo-600 px-4 py-2 text-xs font-semibold text-white hover:bg-indigo-700 disabled:opacity-50"
                      >
                        Mark Ready for Pickup
                      </button>
                    ) : null}
                  </div>
                </div>
              )}

              <div className="divide-y divide-slate-100">
                {order.items.map((item) => (
                  <div key={item.id} className="flex items-start justify-between gap-3 py-3 text-xs">
                    <div>
                      <div className="flex items-center gap-2">
                        <DietaryBadge type={item.dietaryType} />
                        <span className="font-bold text-slate-900">
                          {item.quantity} &times; {item.foodName}
                        </span>
                      </div>
                      {item.customizations.length > 0 ? (
                        <p className="mt-0.5 text-[11px] text-slate-500">
                          {item.customizations
                            .map((c) => `${c.groupName}: ${c.optionName}`)
                            .join(', ')}
                        </p>
                      ) : null}
                    </div>
                    <span className="font-mono font-semibold text-slate-900">
                      {formatInr(item.lineTotal)}
                    </span>
                  </div>
                ))}
              </div>
            </section>

            <section className="rounded-3xl border border-slate-200 bg-white p-5 shadow-card space-y-3">
              <h2 className="flex items-center gap-1.5 text-sm font-bold text-slate-900">
                <Clock className="h-4 w-4 text-brand-600" aria-hidden="true" />
                Status History
              </h2>
              {order.statusHistory.length === 0 ? (
                <p className="text-xs text-slate-500">No owner status transitions recorded yet.</p>
              ) : (
                <div className="space-y-2">
                  {order.statusHistory.map((h) => (
                    <div
                      key={h.id}
                      className="flex flex-wrap items-center justify-between gap-2 rounded-xl bg-surface-canvas px-3 py-2 text-xs"
                    >
                      <span className="font-semibold text-slate-800">
                        {h.fromStatus ? `${h.fromStatus} -> ` : ''}
                        {h.toStatus}
                        {h.notes ? ` (${h.notes})` : ''}
                      </span>
                      <span className="text-[11px] text-slate-500">
                        {formatUtcTimestamp(h.createdAt)}
                      </span>
                    </div>
                  ))}
                </div>
              )}
            </section>
          </div>

          <div className="space-y-4">
            <section className="rounded-3xl border border-slate-200 bg-white p-5 shadow-card space-y-2">
              <h2 className="flex items-center gap-1.5 text-sm font-bold text-slate-900">
                <MapPin className="h-4 w-4 text-brand-600" aria-hidden="true" />
                Delivery Details
              </h2>
              <p className="text-xs font-bold text-slate-900">{order.deliveryRecipientName}</p>
              <p className="text-xs text-slate-600">{order.deliveryAddressLine}</p>
              <p className="text-xs text-slate-500">Phone: {order.deliveryPhone}</p>
              {order.customerInstructions ? (
                <p className="rounded-xl bg-amber-50 p-2 text-xs text-amber-900">
                  Instructions: {order.customerInstructions}
                </p>
              ) : null}
            </section>

            <section className="rounded-3xl border border-slate-200 bg-white p-5 shadow-card space-y-2 text-xs text-slate-600">
              <h2 className="flex items-center gap-1.5 text-sm font-bold text-slate-900">
                <Receipt className="h-4 w-4 text-brand-600" aria-hidden="true" />
                Bill Summary
              </h2>
              <div className="flex justify-between">
                <span>Item Subtotal</span>
                <span className="font-mono">{formatInr(order.itemSubtotalAmount)}</span>
              </div>
              {order.couponDiscountAmount > 0 ? (
                <div className="flex justify-between text-emerald-700">
                  <span>Coupon ({order.couponCode})</span>
                  <span className="font-mono">-{formatInr(order.couponDiscountAmount)}</span>
                </div>
              ) : null}
              <div className="flex justify-between">
                <span>Delivery + Packaging</span>
                <span className="font-mono">
                  {formatInr(order.deliveryFeeAmount + order.packagingFeeAmount)}
                </span>
              </div>
              <div className="flex justify-between">
                <span>Tax</span>
                <span className="font-mono">{formatInr(order.taxAmount)}</span>
              </div>
              <div className="flex justify-between border-t border-slate-200 pt-2 text-sm font-bold text-slate-900">
                <span>Total</span>
                <span className="font-mono">{formatInr(order.totalAmount)}</span>
              </div>
              {order.paymentReference ? (
                <p className="flex items-center gap-1 pt-2 text-[11px] text-slate-500">
                  <ShieldCheck className="h-3.5 w-3.5 text-emerald-600" aria-hidden="true" />
                  Ref: {order.paymentReference}
                </p>
              ) : null}
            </section>
          </div>
        </div>
      )}
    </div>
  );
}
