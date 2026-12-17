import { CheckCircle2, ChefHat, Clock, MapPin, PackageCheck, ShoppingBag, Store, Truck, XCircle } from 'lucide-react';
import type { OrderDetailView, OrderStatus, PaymentMethod, PaymentStatus } from '../types/phase5';
import type { OrderTrackingLocationView } from '../types/phase9';

const ACTIVE_ORDER_STATUSES: ReadonlySet<OrderStatus> = new Set([
  'PAYMENT_PENDING',
  'PLACED',
  'CONFIRMED',
  'ACCEPTED',
  'PREPARING',
  'READY_FOR_PICKUP',
  'OUT_FOR_DELIVERY',
]);

const ORDER_LIFECYCLE_RANK: Record<OrderStatus, number> = {
  PAYMENT_PENDING: 0,
  PLACED: 1,
  CONFIRMED: 1,
  ACCEPTED: 2,
  PREPARING: 3,
  READY_FOR_PICKUP: 4,
  OUT_FOR_DELIVERY: 6,
  DELIVERED: 7,
  PAYMENT_FAILED: -1,
  CANCELLED: -1,
  REJECTED: -1,
};

export function isActiveOrderStatus(status: OrderStatus): boolean {
  return ACTIVE_ORDER_STATUSES.has(status);
}

export function formatOrderStatusLabel(status: OrderStatus): string {
  switch (status) {
    case 'PAYMENT_PENDING':
      return 'Payment Pending';
    case 'PLACED':
      return 'Order Placed';
    case 'CONFIRMED':
      return 'Confirmed';
    case 'ACCEPTED':
      return 'Restaurant Accepted';
    case 'PREPARING':
      return 'Preparing';
    case 'READY_FOR_PICKUP':
      return 'Ready for Pickup';
    case 'OUT_FOR_DELIVERY':
      return 'Out for Delivery';
    case 'DELIVERED':
      return 'Delivered';
    case 'CANCELLED':
      return 'Cancelled';
    case 'REJECTED':
      return 'Rejected';
    case 'PAYMENT_FAILED':
      return 'Payment Failed';
    default:
      return status;
  }
}

export function formatPaymentStatusLabel(
  paymentMethod?: PaymentMethod,
  paymentStatus?: PaymentStatus
): string {
  if (paymentMethod === 'COD') {
    if (paymentStatus === 'PAID' || paymentStatus === 'CAPTURED') {
      return 'Cash Collected (Paid)';
    }
    if (paymentStatus === 'CANCELLED') {
      return 'COD Cancelled';
    }
    if (paymentStatus === 'FAILED') {
      return 'COD Failed';
    }
    return 'Cash on Delivery (Pay on arrival)';
  }
  switch (paymentStatus) {
    case 'PAID':
    case 'CAPTURED':
      return 'Paid';
    case 'PENDING':
      return 'Pending';
    case 'FAILED':
      return 'Failed';
    case 'CANCELLED':
      return 'Cancelled';
    default:
      return paymentStatus ?? 'Pending';
  }
}

export function orderStatusBadgeClass(status: OrderStatus): string {
  switch (status) {
    case 'DELIVERED':
      return 'border-emerald-200 bg-emerald-50 text-emerald-700';
    case 'CANCELLED':
    case 'REJECTED':
    case 'PAYMENT_FAILED':
      return 'border-rose-200 bg-rose-50 text-rose-700';
    case 'OUT_FOR_DELIVERY':
    case 'READY_FOR_PICKUP':
      return 'border-brand-200 bg-brand-50 text-brand-700';
    case 'PLACED':
    case 'CONFIRMED':
    case 'ACCEPTED':
    case 'PREPARING':
      return 'border-amber-200 bg-amber-50 text-amber-800';
    default:
      return 'border-slate-200 bg-slate-100 text-slate-700';
  }
}

export interface TimelineStepItem {
  key: string;
  label: string;
  description: string;
  timestamp?: string | null;
  state: 'completed' | 'current' | 'upcoming';
}

export function buildOrderTimelineSteps(
  order: Pick<
    OrderDetailView,
    | 'orderStatus'
    | 'createdAt'
    | 'confirmedAt'
    | 'acceptedAt'
    | 'preparingAt'
    | 'readyAt'
    | 'pickedUpAt'
    | 'deliveredAt'
  >,
  tracking?: OrderTrackingLocationView | null
): TimelineStepItem[] {
  const rank = ORDER_LIFECYCLE_RANK[order.orderStatus] ?? 0;
  const partnerAssigned = Boolean(tracking?.partnerAssigned) || rank >= 6;
  const effectiveRank = rank === 4 && partnerAssigned ? 5 : rank;

  const rawSteps: Array<{
    key: string;
    label: string;
    description: string;
    stepRank: number;
    timestamp?: string | null;
  }> = [
    {
      key: 'placed',
      label: 'Order Placed',
      description: 'Order received and confirmed with the restaurant.',
      stepRank: 1,
      timestamp: order.confirmedAt ?? order.createdAt,
    },
    {
      key: 'accepted',
      label: 'Restaurant Accepted',
      description: 'Kitchen has accepted your order.',
      stepRank: 2,
      timestamp: order.acceptedAt,
    },
    {
      key: 'preparing',
      label: 'Preparing',
      description: 'Your dishes are being freshly prepared.',
      stepRank: 3,
      timestamp: order.preparingAt,
    },
    {
      key: 'ready',
      label: 'Ready for Pickup',
      description: 'Packed and ready for delivery pickup.',
      stepRank: 4,
      timestamp: order.readyAt,
    },
    {
      key: 'assigned',
      label: 'Delivery Partner Assigned',
      description: tracking?.partnerName
        ? `${tracking.partnerName} is assigned to your order.`
        : 'Waiting for a delivery partner.',
      stepRank: 5,
      timestamp: null,
    },
    {
      key: 'picked_up',
      label: 'Out for Delivery',
      description: 'Order picked up and heading to your doorstep.',
      stepRank: 6,
      timestamp: order.pickedUpAt,
    },
    {
      key: 'delivered',
      label: 'Delivered',
      description: 'Order delivered. Enjoy your meal!',
      stepRank: 7,
      timestamp: order.deliveredAt,
    },
  ];

  return rawSteps.map((step) => {
    let state: TimelineStepItem['state'] = 'upcoming';
    if (effectiveRank >= step.stepRank) {
      state = effectiveRank === step.stepRank && order.orderStatus !== 'DELIVERED' ? 'current' : 'completed';
    }
    return {
      key: step.key,
      label: step.label,
      description: step.description,
      timestamp: step.timestamp,
      state,
    };
  });
}

function StepIcon({ stepKey }: { stepKey: string }) {
  switch (stepKey) {
    case 'placed':
      return <ShoppingBag className="h-4 w-4" aria-hidden="true" />;
    case 'accepted':
      return <Store className="h-4 w-4" aria-hidden="true" />;
    case 'preparing':
      return <ChefHat className="h-4 w-4" aria-hidden="true" />;
    case 'ready':
      return <PackageCheck className="h-4 w-4" aria-hidden="true" />;
    case 'assigned':
      return <MapPin className="h-4 w-4" aria-hidden="true" />;
    case 'picked_up':
      return <Truck className="h-4 w-4" aria-hidden="true" />;
    case 'delivered':
      return <CheckCircle2 className="h-4 w-4" aria-hidden="true" />;
    default:
      return <Clock className="h-4 w-4" aria-hidden="true" />;
  }
}

interface OrderStatusTimelineProps {
  order: OrderDetailView;
  tracking?: OrderTrackingLocationView | null;
}

export function OrderStatusTimeline({ order, tracking }: OrderStatusTimelineProps) {
  const isTerminalFailure =
    order.orderStatus === 'CANCELLED' ||
    order.orderStatus === 'REJECTED' ||
    order.orderStatus === 'PAYMENT_FAILED';

  if (isTerminalFailure) {
    const headingLabel =
      order.orderStatus === 'CANCELLED'
        ? 'Order Cancelled'
        : formatOrderStatusLabel(order.orderStatus);
    return (
      <section className="rounded-3xl border border-rose-200 bg-rose-50/70 p-4 sm:p-5 space-y-2">
        <div className="flex items-center gap-2.5">
          <div className="flex h-9 w-9 shrink-0 items-center justify-center rounded-2xl bg-rose-100 text-rose-700">
            <XCircle className="h-5 w-5" aria-hidden="true" />
          </div>
          <div>
            <h2 className="text-sm font-bold text-rose-900">{headingLabel}</h2>
            <p className="text-xs text-rose-700">
              {order.cancelledAt
                ? `Updated on ${new Date(order.cancelledAt).toLocaleString()}`
                : `Created on ${new Date(order.createdAt).toLocaleString()}`}
            </p>
          </div>
        </div>
        {order.rejectionReason ? (
          <p className="text-xs text-rose-900">Reason: {order.rejectionReason}</p>
        ) : null}
        <p className="text-xs font-semibold text-rose-900">
          {order.paymentMethod === 'COD'
            ? `Cash on Delivery — Payment Status: ${order.paymentStatus} (no payment collected)`
            : order.refundStatus
              ? `Refund Status: ${order.refundStatus}`
              : `Payment Status: ${formatPaymentStatusLabel(order.paymentMethod, order.paymentStatus)}`}
        </p>
      </section>
    );
  }

  const steps = buildOrderTimelineSteps(order, tracking);

  return (
    <section className="rounded-3xl border border-slate-200/90 bg-white p-4 sm:p-5 shadow-card space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div>
          <h2 className="text-sm font-bold text-slate-900">Order Progress</h2>
          <p className="text-xs text-slate-500">Real-time status from kitchen to doorstep</p>
        </div>
        <span
          className={`rounded-full border px-3 py-1 text-xs font-bold ${orderStatusBadgeClass(
            order.orderStatus
          )}`}
        >
          {formatOrderStatusLabel(order.orderStatus)}
        </span>
      </div>

      <ol className="space-y-3" aria-label="Order tracking timeline">
        {steps.map((step, index) => {
          const isCompleted = step.state === 'completed';
          const isCurrent = step.state === 'current';
          return (
            <li key={step.key} className="relative flex items-start gap-3">
              {index < steps.length - 1 ? (
                <span
                  aria-hidden="true"
                  className={`absolute left-4 top-8 h-[calc(100%-0.5rem)] w-0.5 ${
                    isCompleted ? 'bg-brand-500' : 'bg-slate-200'
                  }`}
                />
              ) : null}
              <div
                className={`relative z-10 flex h-8 w-8 shrink-0 items-center justify-center rounded-full border transition ${
                  isCompleted
                    ? 'border-brand-600 bg-brand-600 text-white'
                    : isCurrent
                      ? 'border-brand-600 bg-brand-50 text-brand-700 ring-4 ring-brand-100'
                      : 'border-slate-200 bg-slate-50 text-slate-400'
                }`}
              >
                <StepIcon stepKey={step.key} />
              </div>
              <div className="min-w-0 flex-1 pt-0.5">
                <div className="flex flex-wrap items-center justify-between gap-x-2 gap-y-0.5">
                  <p
                    className={`text-xs font-bold ${
                      isCompleted || isCurrent ? 'text-slate-900' : 'text-slate-400'
                    }`}
                  >
                    {step.label}
                  </p>
                  {step.timestamp ? (
                    <span className="text-[11px] text-slate-500">
                      {new Date(step.timestamp).toLocaleTimeString([], {
                        hour: '2-digit',
                        minute: '2-digit',
                      })}
                    </span>
                  ) : null}
                </div>
                <p
                  className={`text-[11px] leading-snug ${
                    isCompleted || isCurrent ? 'text-slate-600' : 'text-slate-400'
                  }`}
                >
                  {step.description}
                </p>
              </div>
            </li>
          );
        })}
      </ol>
    </section>
  );
}
