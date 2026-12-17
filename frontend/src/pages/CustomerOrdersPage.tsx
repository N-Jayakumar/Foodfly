import { useEffect, useMemo, useState } from 'react';
import { ArrowRight, Award, Clock, MapPin, Package, ReceiptText, RotateCcw, Store } from 'lucide-react';
import { Link, useNavigate } from 'react-router-dom';
import { FoodImage } from '../components/FoodImage';
import { FormAlert } from '../components/FormAlert';
import {
  formatOrderStatusLabel,
  formatPaymentStatusLabel,
  isActiveOrderStatus,
  orderStatusBadgeClass,
} from '../components/OrderStatusTimeline';
import { useCart } from '../context/CartContext';
import { orderService } from '../services/orderService';
import type { OrderSummaryView } from '../types/phase5';
import { parseApiError } from '../utils/errorParser';
import { formatInr } from '../utils/formatters';

export function CustomerOrdersPage() {
  const { refreshCart } = useCart();
  const navigate = useNavigate();
  const [orders, setOrders] = useState<OrderSummaryView[]>([]);
  const [loading, setLoading] = useState(true);
  const [reorderingId, setReorderingId] = useState<number | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  useEffect(() => {
    orderService
      .listMyOrders()
      .then((res) => {
        if (res.success && res.data) {
          setOrders(res.data);
        }
      })
      .catch((err) => {
        setErrorMsg(parseApiError(err).message || 'Unable to load your orders');
      })
      .finally(() => setLoading(false));
  }, []);

  const activeOrders = useMemo(
    () => orders.filter((order) => isActiveOrderStatus(order.orderStatus)),
    [orders]
  );
  const pastOrders = useMemo(
    () => orders.filter((order) => !isActiveOrderStatus(order.orderStatus)),
    [orders]
  );

  const handleReorder = async (orderId: number) => {
    if (reorderingId !== null) return;
    setReorderingId(orderId);
    setErrorMsg(null);
    try {
      const res = await orderService.reorder(orderId);
      await refreshCart();
      navigate('/customer/cart', { state: { reorderResult: res.data } });
    } catch (err) {
      setErrorMsg(parseApiError(err).message || 'Unable to reorder items');
    } finally {
      setReorderingId(null);
    }
  };

  const renderOrderCard = (order: OrderSummaryView, isActive: boolean) => {
    const previewItems = order.items?.slice(0, 3) ?? [];
    const remainingItemsCount = Math.max(0, (order.items?.length ?? 0) - previewItems.length);

    return (
      <article
        key={order.id}
        className={`rounded-3xl border bg-white p-4 sm:p-5 shadow-card transition ${
          isActive ? 'border-brand-200 ring-1 ring-brand-100' : 'border-slate-200/90 hover:border-brand-200'
        }`}
      >
        <div className="flex items-start justify-between gap-3">
          <div className="flex min-w-0 items-start gap-3">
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
              <div className="flex flex-wrap items-center gap-2">
                <h3 className="truncate text-base font-bold text-slate-900">
                  {order.restaurantName}
                </h3>
                <span
                  className={`rounded-full border px-2.5 py-0.5 text-[11px] font-bold ${orderStatusBadgeClass(
                    order.orderStatus
                  )}`}
                >
                  {formatOrderStatusLabel(order.orderStatus)}
                </span>
              </div>
              <p className="mt-0.5 truncate text-xs text-slate-500">
                {order.restaurantLocality} &bull; Order #{order.orderNumber}
              </p>
            </div>
          </div>
          <div className="shrink-0 text-right">
            <p className="text-base font-bold font-mono text-slate-900">
              {formatInr(order.totalAmount)}
            </p>
            <p className="text-[11px] text-slate-500">
              {formatPaymentStatusLabel(order.paymentMethod, order.paymentStatus)}
            </p>
          </div>
        </div>

        {previewItems.length > 0 ? (
          <div className="mt-3.5 space-y-2 rounded-2xl bg-slate-50/80 p-3">
            {previewItems.map((item, idx) => (
              <div key={`${order.id}-${item.foodItemId ?? idx}`} className="flex items-center gap-2.5 text-xs">
                <div className="h-9 w-9 shrink-0 overflow-hidden rounded-xl border border-slate-200 bg-white">
                  <FoodImage src={item.imageUrl} alt={item.foodName} iconClassName="h-3.5 w-3.5" />
                </div>
                <span className="min-w-0 flex-1 truncate font-medium text-slate-800">
                  <span className="font-bold text-slate-900">{item.quantity}&times;</span> {item.foodName}
                </span>
              </div>
            ))}
            {remainingItemsCount > 0 ? (
              <p className="text-[11px] font-semibold text-slate-500">
                +{remainingItemsCount} more item{remainingItemsCount > 1 ? 's' : ''}
              </p>
            ) : null}
          </div>
        ) : null}

        <div className="mt-3.5 flex flex-wrap items-center justify-between gap-3 border-t border-slate-100 pt-3 text-xs text-slate-600">
          <div className="flex flex-wrap items-center gap-x-4 gap-y-1">
            <span className="inline-flex items-center gap-1">
              <ReceiptText className="h-3.5 w-3.5 text-slate-400" aria-hidden="true" />
              {order.itemCount} item{order.itemCount === 1 ? '' : 's'}
            </span>
            <span className="inline-flex items-center gap-1">
              <Clock className="h-3.5 w-3.5 text-slate-400" aria-hidden="true" />
              {new Date(order.createdAt).toLocaleString()}
            </span>
          </div>
          <div className="flex flex-wrap items-center gap-2">
            {isActive ? (
              <Link
                to={`/customer/orders/${order.id}#tracking`}
                className="inline-flex min-h-[36px] items-center gap-1.5 rounded-xl bg-brand-600 px-3 py-1.5 font-semibold text-white shadow-sm hover:bg-brand-700"
              >
                <MapPin className="h-3.5 w-3.5" aria-hidden="true" />
                Track Order
              </Link>
            ) : null}
            <button
              type="button"
              disabled={reorderingId !== null}
              onClick={() => void handleReorder(order.id)}
              className="inline-flex min-h-[36px] items-center gap-1 rounded-xl border border-slate-200 px-3 py-1.5 font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-50"
            >
              <RotateCcw className="h-3.5 w-3.5" aria-hidden="true" />
              {reorderingId === order.id ? 'Adding...' : 'Reorder'}
            </button>
            <Link
              to={`/customer/orders/${order.id}`}
              className="inline-flex min-h-[36px] items-center gap-1 rounded-xl border border-brand-200 bg-brand-50/70 px-3 py-1.5 font-semibold text-brand-700 hover:bg-brand-100"
            >
              View Details
              <ArrowRight className="h-3.5 w-3.5" aria-hidden="true" />
            </Link>
          </div>
        </div>
      </article>
    );
  };

  if (loading) {
    return (
      <div className="mx-auto max-w-4xl space-y-4 pb-24 sm:pb-8">
        <div className="h-32 animate-pulse rounded-3xl bg-slate-200" />
        <div className="h-32 animate-pulse rounded-3xl bg-slate-200" />
      </div>
    );
  }

  return (
    <div className="mx-auto max-w-4xl space-y-6 pb-24 sm:pb-8">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">My Orders</h1>
          <p className="text-sm text-slate-600">
            Track live deliveries, view receipts, and reorder your favorites.
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <Link
            to="/customer/rewards"
            className="inline-flex items-center gap-1.5 rounded-xl border border-amber-200 bg-amber-50 px-3.5 py-2 text-xs font-semibold text-amber-800 hover:bg-amber-100"
          >
            <Award className="h-3.5 w-3.5" aria-hidden="true" />
            Rewards
          </Link>
          <Link
            to="/restaurants"
            className="rounded-xl bg-brand-600 px-4 py-2 text-xs font-semibold text-white hover:bg-brand-700"
          >
            Browse Restaurants
          </Link>
        </div>
      </div>

      {errorMsg ? <FormAlert variant="error" message={errorMsg} /> : null}

      {orders.length === 0 ? (
        <div className="rounded-3xl border border-slate-200/90 bg-white p-8 sm:p-10 text-center shadow-card">
          <div className="mx-auto flex h-12 w-12 items-center justify-center rounded-2xl bg-brand-50 text-brand-600">
            <Package className="h-6 w-6" aria-hidden="true" />
          </div>
          <h2 className="mt-4 text-lg font-bold text-slate-900">No orders yet</h2>
          <p className="mt-1 text-sm text-slate-600">
            Once you place an order, your live tracking and order receipts will appear here.
          </p>
          <Link
            to="/restaurants"
            className="mt-5 inline-flex items-center gap-2 rounded-2xl bg-brand-600 px-5 py-2.5 text-sm font-semibold text-white hover:bg-brand-700"
          >
            Explore Restaurants
            <ArrowRight className="h-4 w-4" aria-hidden="true" />
          </Link>
        </div>
      ) : (
        <div className="space-y-8">
          <section aria-labelledby="active-orders-heading" className="space-y-3">
            <div className="flex items-center justify-between gap-2">
              <div className="flex items-center gap-2">
                <span className="h-2.5 w-2.5 rounded-full bg-brand-600" aria-hidden="true" />
                <h2 id="active-orders-heading" className="text-base font-bold text-slate-900">
                  Active Orders
                </h2>
                <span className="rounded-full bg-brand-50 px-2 py-0.5 text-xs font-bold text-brand-700">
                  {activeOrders.length}
                </span>
              </div>
            </div>
            {activeOrders.length === 0 ? (
              <div className="rounded-2xl border border-dashed border-slate-200 bg-white/70 p-5 text-xs text-slate-500">
                You have no active orders in progress right now.
              </div>
            ) : (
              <div className="space-y-4">
                {activeOrders.map((order) => renderOrderCard(order, true))}
              </div>
            )}
          </section>

          <section aria-labelledby="past-orders-heading" className="space-y-3">
            <div className="flex items-center gap-2">
              <h2 id="past-orders-heading" className="text-base font-bold text-slate-900">
                Past Orders
              </h2>
              <span className="rounded-full bg-slate-100 px-2 py-0.5 text-xs font-bold text-slate-700">
                {pastOrders.length}
              </span>
            </div>
            {pastOrders.length === 0 ? (
              <div className="rounded-2xl border border-dashed border-slate-200 bg-white/70 p-5 text-xs text-slate-500">
                Completed and cancelled orders will appear here.
              </div>
            ) : (
              <div className="space-y-4">
                {pastOrders.map((order) => renderOrderCard(order, false))}
              </div>
            )}
          </section>
        </div>
      )}
    </div>
  );
}
