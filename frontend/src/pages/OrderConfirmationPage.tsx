import { useEffect, useState } from 'react';
import { ArrowRight, CheckCircle2, MapPin, PackageCheck, Receipt } from 'lucide-react';
import { motion } from 'motion/react';
import { Link, useParams } from 'react-router-dom';
import { FormAlert } from '../components/FormAlert';
import { orderService } from '../services/orderService';
import type { OrderDetailView } from '../types/phase5';
import { parseApiError } from '../utils/errorParser';
import { formatInr } from '../utils/formatters';

export function OrderConfirmationPage() {
  const { orderId } = useParams();
  const numericOrderId = Number(orderId);

  const [order, setOrder] = useState<OrderDetailView | null>(null);
  const [loading, setLoading] = useState(true);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  useEffect(() => {
    if (!numericOrderId) {
      setErrorMsg('Invalid order identifier');
      setLoading(false);
      return;
    }
    orderService
      .getOrderDetail(numericOrderId)
      .then((res) => {
        if (res.success && res.data) {
          setOrder(res.data);
        }
      })
      .catch((err) => {
        setErrorMsg(parseApiError(err).message || 'Unable to load order confirmation');
      })
      .finally(() => setLoading(false));
  }, [numericOrderId]);

  if (loading) {
    return (
      <div className="mx-auto max-w-3xl space-y-4">
        <div className="h-44 animate-pulse rounded-3xl bg-slate-200" />
      </div>
    );
  }

  if (errorMsg || !order) {
    return (
      <div className="mx-auto max-w-2xl space-y-4">
        <FormAlert variant="error" message={errorMsg ?? 'Order not found'} />
        <Link to="/customer/orders" className="text-xs font-semibold text-brand-700 hover:underline">
          Go to My Orders
        </Link>
      </div>
    );
  }

  return (
    <div className="mx-auto max-w-3xl space-y-6">
      <motion.div
        initial={{ opacity: 0, scale: 0.96, y: 8 }}
        animate={{ opacity: 1, scale: 1, y: 0 }}
        transition={{ duration: 0.25 }}
        className="rounded-3xl border border-emerald-200 bg-emerald-50/60 p-6 text-center shadow-card space-y-3"
      >
        <div className="mx-auto flex h-14 w-14 items-center justify-center rounded-2xl bg-emerald-100 text-emerald-700">
          <CheckCircle2 className="h-8 w-8" aria-hidden="true" />
        </div>
        <h1 className="text-2xl font-bold text-slate-900">Order Confirmed!</h1>
        <p className="text-sm text-slate-700">
          Thank you for ordering from <span className="font-semibold">{order.restaurantName}</span>.{' '}
          {order.paymentMethod === 'COD'
            ? `Your Cash on Delivery order is confirmed. Please keep ${formatInr(order.totalAmount)} ready on arrival.`
            : 'Your payment has been verified and your order is confirmed.'}
        </p>
        <div className="inline-flex flex-wrap items-center justify-center gap-3 rounded-2xl bg-white px-4 py-2 text-xs font-semibold text-slate-700 border border-emerald-200">
          <span>Order #{order.orderNumber}</span>
          <span>&bull; {order.paymentMethod === 'COD' ? 'Cash on Delivery (COD)' : 'Online Payment'}</span>
          <span>&bull; Payment: {order.paymentStatus}</span>
          {order.paymentReference ? <span>&bull; Ref: {order.paymentReference}</span> : null}
        </div>
      </motion.div>

      <div className="rounded-3xl border border-slate-200/90 bg-white p-6 shadow-card space-y-5">
        <div className="flex flex-wrap items-start justify-between gap-3 border-b border-slate-100 pb-4">
          <div className="space-y-1">
            <p className="flex items-center gap-1.5 text-xs font-bold uppercase tracking-wide text-slate-500">
              <MapPin className="h-3.5 w-3.5 text-brand-600" aria-hidden="true" />
              Delivery To
            </p>
            <p className="text-sm font-bold text-slate-900">{order.deliveryRecipientName}</p>
            <p className="text-xs text-slate-600">{order.deliveryAddressLine}</p>
            <p className="text-xs text-slate-500">Phone: {order.deliveryPhone}</p>
          </div>
          <div className="text-right space-y-1">
            <span className="inline-flex items-center gap-1 rounded-full bg-emerald-50 px-3 py-1 text-xs font-bold text-emerald-700">
              <PackageCheck className="h-3.5 w-3.5" aria-hidden="true" />
              {order.orderStatus}
            </span>
            <p className="text-[11px] text-slate-500">Payment: {order.paymentStatus}</p>
          </div>
        </div>

        <div className="space-y-2.5">
          <h2 className="text-sm font-bold text-slate-900">Items Ordered</h2>
          {order.items.map((item) => (
            <div key={item.id} className="flex items-start justify-between gap-3 text-xs">
              <div>
                <p className="font-semibold text-slate-900">
                  {item.quantity} &times; {item.foodName}
                </p>
                {item.customizations.length > 0 ? (
                  <p className="text-[11px] text-slate-500">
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

        <div className="border-t border-slate-100 pt-4 space-y-1.5 text-xs text-slate-600">
          <p className="flex items-center gap-1.5 text-sm font-bold text-slate-900 mb-2">
            <Receipt className="h-4 w-4 text-brand-600" aria-hidden="true" />
            {order.paymentMethod === 'COD' ? 'Cash on Delivery Bill Summary' : 'Paid Bill Summary'}
          </p>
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
            <span>Taxes (GST)</span>
            <span className="font-mono">{formatInr(order.taxAmount)}</span>
          </div>
          <div className="flex justify-between border-t border-slate-200 pt-2 text-sm font-bold text-slate-900">
            <span>{order.paymentMethod === 'COD' ? 'Total Payable (COD)' : 'Total Paid'}</span>
            <span className="font-mono">{formatInr(order.totalAmount)}</span>
          </div>
        </div>

        <div className="flex flex-col sm:flex-row flex-wrap gap-3 pt-2">
          <Link
            to={`/customer/orders/${order.id}`}
            className="inline-flex min-h-[46px] flex-1 items-center justify-center gap-2 rounded-xl bg-gradient-to-r from-brand-600 to-red-600 px-4 py-2.5 text-xs font-bold text-white shadow-sm hover:from-brand-700 hover:to-red-700"
          >
            View Order Status
            <ArrowRight className="h-3.5 w-3.5" aria-hidden="true" />
          </Link>
          <Link
            to="/home"
            className="inline-flex min-h-[46px] flex-1 items-center justify-center rounded-xl border border-slate-300 bg-white px-4 py-2.5 text-xs font-semibold text-slate-700 hover:bg-slate-50"
          >
            Continue Exploring
          </Link>
        </div>
      </div>
    </div>
  );
}
