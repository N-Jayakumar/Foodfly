import { useCallback, useEffect, useRef, useState } from 'react';
import {
  ArrowLeft,
  ExternalLink,
  MapPin,
  Navigation,
  Receipt,
  RefreshCw,
  RotateCcw,
  ShieldCheck,
  Store,
  XCircle,
} from 'lucide-react';
import { Link, useLocation, useNavigate, useParams } from 'react-router-dom';
import { FoodImage } from '../components/FoodImage';
import { FormAlert } from '../components/FormAlert';
import {
  OrderStatusTimeline,
  formatOrderStatusLabel,
  formatPaymentStatusLabel,
  orderStatusBadgeClass,
} from '../components/OrderStatusTimeline';
import { DietaryBadge } from '../components/RestaurantBadges';
import { useCart } from '../context/CartContext';
import { useRealtimeChannel, type ConnectionStatus } from '../hooks/useRealtimeChannel';
import { orderService } from '../services/orderService';
import { phase10Service, type OrderReviewView } from '../services/phase10Service';
import { realtimeService } from '../services/realtimeService';
import type { OrderDetailView } from '../types/phase5';
import type { OrderTrackingLocationView } from '../types/phase9';
import { parseApiError } from '../utils/errorParser';
import { formatInr } from '../utils/formatters';

function formatConnectionLabel(status: ConnectionStatus): string {
  switch (status) {
    case 'CONNECTED':
      return 'Live Updates';
    case 'FALLBACK_POLLING':
      return 'Auto-Refreshing';
    case 'CONNECTING':
      return 'Connecting...';
    default:
      return 'Standard Sync';
  }
}

export function CustomerOrderDetailPage() {
  const { orderId } = useParams();
  const numericOrderId = Number(orderId);
  const { refreshCart } = useCart();
  const navigate = useNavigate();
  const location = useLocation();
  const trackingSectionRef = useRef<HTMLElement | null>(null);

  const [order, setOrder] = useState<OrderDetailView | null>(null);
  const [tracking, setTracking] = useState<OrderTrackingLocationView | null>(null);
  const [review, setReview] = useState<OrderReviewView | null>(null);
  const [rating, setRating] = useState(5);
  const [comment, setComment] = useState('');
  const [reviewMsg, setReviewMsg] = useState<string | null>(null);
  const [actionBusy, setActionBusy] = useState<'reorder' | 'cancel' | 'refresh' | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);
  const [cancelModalOpen, setCancelModalOpen] = useState(false);
  const [cancelReason, setCancelReason] = useState('Changed my mind');
  const [cancelExplanation, setCancelExplanation] = useState('');
  const [loading, setLoading] = useState(true);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const loadOrderAndTracking = useCallback(async () => {
    if (!numericOrderId) return;
    try {
      const [orderRes, trackRes, reviewRes] = await Promise.all([
        orderService.getOrderDetail(numericOrderId),
        realtimeService.getCustomerOrderTracking(numericOrderId).catch(() => null),
        phase10Service.getOrderReview(numericOrderId).catch(() => null),
      ]);
      if (orderRes.success && orderRes.data) {
        setOrder(orderRes.data);
      }
      if (trackRes?.success && trackRes.data) {
        setTracking(trackRes.data);
      }
      if (reviewRes?.success && reviewRes.data) {
        setReview(reviewRes.data);
      }
    } catch (err) {
      setErrorMsg(parseApiError(err).message || 'Unable to load order details');
    }
  }, [numericOrderId]);

  useEffect(() => {
    if (!numericOrderId) {
      setErrorMsg('Invalid order ID');
      setLoading(false);
      return;
    }
    void loadOrderAndTracking().finally(() => setLoading(false));
  }, [numericOrderId, loadOrderAndTracking]);

  useEffect(() => {
    if (!loading && location.hash === '#tracking' && trackingSectionRef.current) {
      trackingSectionRef.current.scrollIntoView?.({ behavior: 'smooth', block: 'start' });
    }
  }, [loading, location.hash]);

  const wsStatus = useRealtimeChannel(
    numericOrderId ? `order:${numericOrderId}` : null,
    (evt) => {
      if (evt.eventType === 'GPS_LOCATION_UPDATED' && evt.payload) {
        setTracking(evt.payload as OrderTrackingLocationView);
      }
      void loadOrderAndTracking();
    },
    () => {
      void loadOrderAndTracking();
    }
  );

  if (loading) {
    return (
      <div className="mx-auto max-w-4xl space-y-4 pb-24 sm:pb-8">
        <div className="h-44 animate-pulse rounded-3xl bg-slate-200" />
        <div className="h-64 animate-pulse rounded-3xl bg-slate-200" />
      </div>
    );
  }

  if (errorMsg || !order) {
    return (
      <div className="mx-auto max-w-2xl space-y-4 pb-24 sm:pb-8">
        <FormAlert variant="error" message={errorMsg ?? 'Order not found'} />
        <Link to="/customer/orders" className="text-xs font-semibold text-brand-700 hover:underline">
          Back to My Orders
        </Link>
      </div>
    );
  }

  const canCancel =
    order.cancellable ?? (order.orderStatus === 'CONFIRMED' || order.orderStatus === 'PLACED');

  return (
    <div className="mx-auto max-w-4xl space-y-6 pb-24 sm:pb-8">
      <div className="flex flex-wrap items-start justify-between gap-4">
        <div className="min-w-0 space-y-2">
          <Link
            to="/customer/orders"
            className="inline-flex items-center gap-1.5 text-xs font-semibold text-slate-600 hover:text-slate-900"
          >
            <ArrowLeft className="h-3.5 w-3.5" aria-hidden="true" />
            Back to My Orders
          </Link>
          <div className="flex items-center gap-3">
            <div className="h-12 w-12 shrink-0 overflow-hidden rounded-2xl border border-slate-200 bg-brand-50 flex items-center justify-center">
              {order.restaurantLogoUrl ? (
                <img
                  src={order.restaurantLogoUrl}
                  alt={order.restaurantName}
                  className="h-full w-full object-cover"
                />
              ) : (
                <Store className="h-5 w-5 text-brand-600" aria-hidden="true" />
              )}
            </div>
            <div className="min-w-0">
              <h1 className="truncate text-xl sm:text-2xl font-bold text-slate-900">
                Order #{order.orderNumber}
              </h1>
              <p className="truncate text-sm text-slate-600">
                {order.restaurantName} &bull; {order.restaurantLocality}
              </p>
              <p className="text-xs text-slate-500">
                Placed on {new Date(order.createdAt).toLocaleString()}
              </p>
            </div>
          </div>
        </div>

        <div className="flex flex-col items-start sm:items-end gap-2">
          <div className="flex flex-wrap items-center gap-2">
            <span
              className={`rounded-full border px-3 py-1 text-xs font-bold ${orderStatusBadgeClass(
                order.orderStatus
              )}`}
            >
              {formatOrderStatusLabel(order.orderStatus)}
            </span>
          </div>
          <p className="text-xs text-slate-500">
            {formatPaymentStatusLabel(order.paymentMethod, order.paymentStatus)}
          </p>
          <div className="flex flex-wrap gap-2">
            <button
              type="button"
              disabled={actionBusy !== null}
              onClick={async () => {
                setActionBusy('refresh');
                await loadOrderAndTracking();
                setActionBusy(null);
              }}
              className="inline-flex min-h-[38px] items-center gap-1.5 rounded-xl border border-slate-200 bg-white px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-50"
            >
              <RefreshCw
                className={`h-3.5 w-3.5 ${actionBusy === 'refresh' ? 'animate-spin' : ''}`}
                aria-hidden="true"
              />
              Refresh
            </button>
            <button
              type="button"
              disabled={actionBusy !== null}
              onClick={async () => {
                setActionBusy('reorder');
                setActionError(null);
                try {
                  const res = await orderService.reorder(order.id);
                  await refreshCart();
                  navigate('/customer/cart', { state: { reorderResult: res.data } });
                } catch (err) {
                  setActionError(parseApiError(err).message || 'Unable to reorder');
                } finally {
                  setActionBusy(null);
                }
              }}
              className="inline-flex min-h-[38px] items-center gap-1.5 rounded-xl bg-brand-600 px-3.5 py-1.5 text-xs font-semibold text-white hover:bg-brand-700 disabled:opacity-50"
            >
              <RotateCcw className="h-3.5 w-3.5" aria-hidden="true" />
              {actionBusy === 'reorder' ? 'Adding...' : 'Reorder'}
            </button>
            {canCancel ? (
              <button
                type="button"
                disabled={actionBusy !== null}
                onClick={() => {
                  setActionError(null);
                  setCancelModalOpen(true);
                }}
                className="inline-flex min-h-[38px] items-center gap-1.5 rounded-xl border border-rose-200 bg-rose-50 px-3 py-1.5 text-xs font-semibold text-rose-700 hover:bg-rose-100 disabled:opacity-50"
              >
                <XCircle className="h-3.5 w-3.5" aria-hidden="true" />
                Cancel Order
              </button>
            ) : null}
          </div>
        </div>
      </div>

      {actionError ? <FormAlert variant="error" message={actionError} /> : null}

      <OrderStatusTimeline order={order} tracking={tracking} />

      {cancelModalOpen ? (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4"
          role="dialog"
          aria-modal="true"
          aria-label="Confirm Order Cancellation"
        >
          <div className="w-full max-w-md rounded-3xl bg-white p-6 shadow-2xl space-y-4">
            <h2 className="text-lg font-bold text-slate-900">Cancel Order #{order.orderNumber}</h2>
            <p className="text-xs text-slate-600">
              {order.paymentMethod === 'COD'
                ? 'This is a Cash on Delivery order. No payment was collected, so no refund is required.'
                : order.paymentStatus === 'CAPTURED'
                  ? 'A refund request will be initiated and tracked until confirmed by the payment gateway.'
                  : 'Order will be cancelled immediately.'}
            </p>
            <div className="space-y-3">
              <div>
                <label htmlFor="cancel-reason" className="block text-xs font-semibold text-slate-700">
                  Cancellation Reason
                </label>
                <select
                  id="cancel-reason"
                  value={cancelReason}
                  onChange={(e) => setCancelReason(e.target.value)}
                  className="mt-1 w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs text-slate-800"
                >
                  <option value="Changed my mind">Changed my mind</option>
                  <option value="Ordered by mistake">Ordered by mistake</option>
                  <option value="Delivery time too long">Delivery time too long</option>
                  <option value="Want to change items or address">Want to change items or address</option>
                  <option value="Other">Other</option>
                </select>
              </div>
              <div>
                <label htmlFor="cancel-explanation" className="block text-xs font-semibold text-slate-700">
                  Additional Explanation (Optional)
                </label>
                <textarea
                  id="cancel-explanation"
                  rows={2}
                  value={cancelExplanation}
                  onChange={(e) => setCancelExplanation(e.target.value)}
                  placeholder="Optional details for the restaurant..."
                  className="mt-1 w-full rounded-xl border border-slate-300 px-3 py-2 text-xs text-slate-800"
                />
              </div>
            </div>
            <div className="flex flex-wrap justify-end gap-2 pt-2">
              <button
                type="button"
                disabled={actionBusy === 'cancel'}
                onClick={() => setCancelModalOpen(false)}
                className="rounded-xl border border-slate-200 px-4 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
              >
                Keep Order
              </button>
              <button
                type="button"
                disabled={actionBusy === 'cancel'}
                onClick={async () => {
                  setActionBusy('cancel');
                  setActionError(null);
                  try {
                    const res = await orderService.cancelOrder(
                      order.id,
                      cancelReason,
                      cancelExplanation
                    );
                    if (res.data) setOrder(res.data);
                    const trackRes = await realtimeService
                      .getCustomerOrderTracking(order.id)
                      .catch(() => null);
                    if (trackRes?.success && trackRes.data) {
                      setTracking(trackRes.data);
                    }
                    setCancelModalOpen(false);
                  } catch (err) {
                    setActionError(parseApiError(err).message || 'Unable to cancel order');
                  } finally {
                    setActionBusy(null);
                  }
                }}
                className="rounded-xl bg-rose-600 px-4 py-2 text-xs font-semibold text-white hover:bg-rose-700 disabled:opacity-50"
              >
                {actionBusy === 'cancel' ? 'Cancelling...' : 'Confirm Cancellation'}
              </button>
            </div>
          </div>
        </div>
      ) : null}

      <div className="grid gap-6 md:grid-cols-3">
        <div className="space-y-4 md:col-span-2">
          <section
            id="tracking"
            ref={trackingSectionRef}
            className="rounded-3xl border border-slate-200/90 bg-white p-5 shadow-card space-y-3"
          >
            <div className="flex flex-wrap items-center justify-between gap-2">
              <h2 className="flex items-center gap-1.5 text-sm font-bold text-slate-900">
                <Navigation className="h-4 w-4 text-brand-600" aria-hidden="true" />
                Live Delivery Tracking
              </h2>
              <span
                data-ws-status={wsStatus}
                className={`rounded-full px-2.5 py-0.5 text-[10px] font-semibold ${
                  wsStatus === 'CONNECTED'
                    ? 'bg-emerald-50 text-emerald-700'
                    : wsStatus === 'FALLBACK_POLLING'
                      ? 'bg-amber-50 text-amber-800'
                      : 'bg-slate-100 text-slate-700'
                }`}
              >
                {formatConnectionLabel(wsStatus)}
              </span>
            </div>

            {!tracking || tracking.trackingState === 'UNAVAILABLE' ? (
              <p className="text-xs text-slate-600">
                {tracking?.partnerAssigned
                  ? `Partner ${tracking.partnerName || ''} assigned — waiting for live GPS signal.`
                  : 'Live GPS tracking starts once a delivery partner is assigned and active.'}
              </p>
            ) : tracking.trackingState === 'STOPPED' ? (
              <p className="text-xs text-slate-600">
                Tracking stopped because this order has reached a completed or closed state.
              </p>
            ) : (
              <div className="space-y-2 rounded-2xl border border-slate-100 bg-slate-50/70 p-3.5 text-xs text-slate-700">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <p>
                    Status:{' '}
                    <strong
                      className={
                        tracking.trackingState === 'LIVE' ? 'text-emerald-700' : 'text-amber-700'
                      }
                    >
                      {tracking.trackingState === 'LIVE' ? 'Live GPS Signal' : 'Last Known Location (Stale)'}
                    </strong>
                  </p>
                  <p>
                    Partner: <strong>{tracking.partnerName || 'Delivery Partner'}</strong>
                  </p>
                </div>
                {tracking.latitude != null && tracking.longitude != null ? (
                  <div className="flex flex-wrap items-center justify-between gap-2 pt-1">
                    <p className="font-mono text-[11px] text-slate-600">
                      {Number(tracking.latitude).toFixed(5)}, {Number(tracking.longitude).toFixed(5)} (
                      {tracking.ageSeconds}s ago)
                    </p>
                    <a
                      href={`https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(
                        `${tracking.latitude},${tracking.longitude}`
                      )}`}
                      target="_blank"
                      rel="noopener noreferrer"
                      className="inline-flex items-center gap-1 rounded-lg border border-brand-200 bg-white px-2.5 py-1 text-[11px] font-semibold text-brand-700 hover:bg-brand-50"
                    >
                      View on Map
                      <ExternalLink className="h-3 w-3" aria-hidden="true" />
                    </a>
                  </div>
                ) : (
                  <p className="text-[11px] text-slate-500">
                    GPS coordinates are currently unavailable.
                  </p>
                )}
              </div>
            )}
          </section>

          <section className="rounded-3xl border border-slate-200/90 bg-white p-5 shadow-card space-y-3">
            <h2 className="text-sm font-bold text-slate-900">
              Order Items ({order.items.reduce((sum, item) => sum + item.quantity, 0)})
            </h2>
            <div className="divide-y divide-slate-100">
              {order.items.map((item) => (
                <div key={item.id} className="flex items-start justify-between gap-3 py-3 text-xs">
                  <div className="flex min-w-0 items-start gap-3">
                    <div className="h-12 w-12 shrink-0 overflow-hidden rounded-xl border border-slate-200 bg-surface-canvas">
                      <FoodImage src={item.imageUrl} alt={item.foodName} iconClassName="h-4 w-4" />
                    </div>
                    <div className="min-w-0 space-y-1">
                      <div className="flex items-center gap-2">
                        <DietaryBadge type={item.dietaryType} />
                        <span className="font-bold text-slate-900">
                          {item.quantity} &times; {item.foodName}
                        </span>
                      </div>
                      {item.customizations.length > 0 ? (
                        <p className="text-[11px] text-slate-500">
                          {item.customizations
                            .map((c) => `${c.groupName}: ${c.optionName}`)
                            .join(', ')}
                        </p>
                      ) : null}
                    </div>
                  </div>
                  <span className="shrink-0 font-mono font-semibold text-slate-900">
                    {formatInr(item.lineTotal)}
                  </span>
                </div>
              ))}
            </div>
          </section>

          <section className="rounded-3xl border border-slate-200/90 bg-white p-5 shadow-card space-y-2">
            <h2 className="flex items-center gap-1.5 text-sm font-bold text-slate-900">
              <MapPin className="h-4 w-4 text-brand-600" aria-hidden="true" />
              Delivery Address
            </h2>
            <p className="text-xs font-bold text-slate-900">{order.deliveryRecipientName}</p>
            <p className="text-xs text-slate-600">{order.deliveryAddressLine}</p>
            <p className="text-xs text-slate-500">Phone: {order.deliveryPhone}</p>
            {order.customerInstructions ? (
              <p className="rounded-xl bg-slate-50 px-3 py-2 text-[11px] text-slate-600">
                Instructions: {order.customerInstructions}
              </p>
            ) : null}
          </section>
        </div>

        <div className="space-y-4">
          <section className="rounded-3xl border border-slate-200/90 bg-white p-5 shadow-card space-y-3">
            <h2 className="flex items-center gap-1.5 text-sm font-bold text-slate-900">
              <Receipt className="h-4 w-4 text-brand-600" aria-hidden="true" />
              Bill Breakdown
            </h2>
            <div className="space-y-1.5 text-xs text-slate-600">
              <div className="flex justify-between">
                <span>Item Subtotal</span>
                <span className="font-mono">{formatInr(order.itemSubtotalAmount)}</span>
              </div>
              {order.itemDiscountAmount > 0 ? (
                <div className="flex justify-between text-emerald-700">
                  <span>Item Discount</span>
                  <span className="font-mono">-{formatInr(order.itemDiscountAmount)}</span>
                </div>
              ) : null}
              {order.couponDiscountAmount > 0 ? (
                <div className="flex justify-between text-emerald-700">
                  <span>Coupon ({order.couponCode})</span>
                  <span className="font-mono">-{formatInr(order.couponDiscountAmount)}</span>
                </div>
              ) : null}
              {(order.loyaltyDiscountAmount ?? 0) > 0 ? (
                <div className="flex justify-between text-emerald-700">
                  <span>Loyalty Rewards ({order.loyaltyPointsRedeemed ?? 0} pts)</span>
                  <span className="font-mono">-{formatInr(order.loyaltyDiscountAmount ?? 0)}</span>
                </div>
              ) : null}
              <div className="flex justify-between">
                <span>Delivery Fee</span>
                <span className="font-mono">{formatInr(order.deliveryFeeAmount)}</span>
              </div>
              <div className="flex justify-between">
                <span>Packaging Fee</span>
                <span className="font-mono">{formatInr(order.packagingFeeAmount)}</span>
              </div>
              {order.taxBreakdown.map((tax) => (
                <div key={tax.label} className="flex justify-between">
                  <span>
                    {tax.label} ({tax.ratePercent}%)
                  </span>
                  <span className="font-mono">{formatInr(tax.amount)}</span>
                </div>
              ))}
              <div className="flex justify-between border-t border-slate-200 pt-2 text-sm font-bold text-slate-900">
                <span>Total</span>
                <span className="font-mono">{formatInr(order.totalAmount)}</span>
              </div>
            </div>
          </section>

          <section className="rounded-3xl border border-slate-200/90 bg-white p-5 shadow-card space-y-1.5 text-xs text-slate-600">
            <h2 className="mb-1 flex items-center gap-1.5 text-sm font-bold text-slate-900">
              <ShieldCheck className="h-4 w-4 text-emerald-600" aria-hidden="true" />
              Payment Details
            </h2>
            <p>
              Method:{' '}
              <span className="font-semibold text-slate-900">
                {order.paymentMethod === 'COD' ? 'Cash on Delivery (COD)' : order.paymentMethod ?? 'COD'}
              </span>
            </p>
            <p>
              Status:{' '}
              <span className="font-semibold text-slate-900">
                {formatPaymentStatusLabel(order.paymentMethod, order.paymentStatus)}
              </span>
            </p>
            {(order.loyaltyPointsEarned ?? 0) > 0 ? (
              <p className="font-semibold text-emerald-700">
                Points Earned: +{order.loyaltyPointsEarned} pts
              </p>
            ) : null}
            {(order.loyaltyPointsRedeemed ?? 0) > 0 ? (
              <p className="font-semibold text-amber-700">
                Points Redeemed: -{order.loyaltyPointsRedeemed} pts
              </p>
            ) : null}
            {order.paymentReference ? (
              <p>
                Ref: <span className="font-mono">{order.paymentReference}</span>
              </p>
            ) : null}
            {order.razorpayOrderId ? (
              <p>
                {order.paymentMethod === 'COD' ? 'Order Ref: ' : 'Razorpay Order: '}
                <span className="font-mono">{order.razorpayOrderId}</span>
              </p>
            ) : null}
            {order.razorpayPaymentId ? (
              <p>
                Razorpay Payment: <span className="font-mono">{order.razorpayPaymentId}</span>
              </p>
            ) : null}
          </section>

          {order.orderStatus === 'DELIVERED' ? (
            <section className="rounded-3xl border border-slate-200/90 bg-white p-5 shadow-card space-y-2 text-xs">
              <h2 className="text-sm font-bold text-slate-900">Order Rating &amp; Review</h2>
              {review ? (
                <div className="space-y-1">
                  <p className="font-bold text-amber-600">Rated {review.rating}/5 ★</p>
                  {review.comment ? <p className="text-slate-600">{review.comment}</p> : null}
                </div>
              ) : (
                <form
                  onSubmit={async (e) => {
                    e.preventDefault();
                    setReviewMsg(null);
                    try {
                      const res = await phase10Service.submitOrderReview(order.id, { rating, comment });
                      setReview(res.data);
                      setReviewMsg('Thank you for your review!');
                    } catch (err) {
                      setReviewMsg(parseApiError(err).message);
                    }
                  }}
                  className="space-y-2"
                >
                  <select
                    value={rating}
                    onChange={(e) => setRating(Number(e.target.value))}
                    className="w-full rounded-xl border border-slate-200 px-2.5 py-1.5"
                  >
                    <option value={5}>5 ★ Excellent</option>
                    <option value={4}>4 ★ Good</option>
                    <option value={3}>3 ★ Okay</option>
                    <option value={2}>2 ★ Poor</option>
                    <option value={1}>1 ★ Bad</option>
                  </select>
                  <textarea
                    rows={2}
                    placeholder="Share your feedback..."
                    value={comment}
                    onChange={(e) => setComment(e.target.value)}
                    className="w-full rounded-xl border border-slate-200 px-2.5 py-1.5"
                  />
                  <button
                    type="submit"
                    className="w-full rounded-xl bg-brand-600 px-3 py-1.5 font-semibold text-white hover:bg-brand-700"
                  >
                    Submit Review
                  </button>
                  {reviewMsg ? <p className="text-slate-600">{reviewMsg}</p> : null}
                </form>
              )}
            </section>
          ) : null}
        </div>
      </div>
    </div>
  );
}
