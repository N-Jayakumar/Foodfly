import { useEffect, useState } from 'react';
import { AlertCircle, ArrowLeft, RefreshCw, ShoppingBag, XCircle } from 'lucide-react';
import { Link, useSearchParams } from 'react-router-dom';
import { paymentService } from '../services/paymentService';
import type { PaymentStatusView } from '../types/phase5';
import { parseApiError } from '../utils/errorParser';
import { formatInr } from '../utils/formatters';

export function PaymentStatusPage() {
  const [params] = useSearchParams();
  const paymentId = Number(params.get('paymentId'));
  const hintStatus = params.get('status');

  const [statusView, setStatusView] = useState<PaymentStatusView | null>(null);
  const [loading, setLoading] = useState(Boolean(paymentId));
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  useEffect(() => {
    if (!paymentId) {
      setLoading(false);
      return;
    }
    paymentService
      .getStatus(paymentId)
      .then((res) => {
        if (res.success && res.data) {
          setStatusView(res.data);
        }
      })
      .catch((err) => {
        setErrorMsg(parseApiError(err).message || 'Unable to load payment status');
      })
      .finally(() => setLoading(false));
  }, [paymentId]);

  const isCancelled =
    statusView?.status === 'CANCELLED' || (!statusView && hintStatus === 'cancelled');

  return (
    <div className="mx-auto max-w-xl rounded-3xl border border-slate-200/90 bg-white p-8 text-center shadow-card space-y-5">
      <div
        className={`mx-auto flex h-14 w-14 items-center justify-center rounded-2xl ${
          isCancelled ? 'bg-amber-50 text-amber-600' : 'bg-rose-50 text-rose-600'
        }`}
      >
        {isCancelled ? (
          <AlertCircle className="h-7 w-7" aria-hidden="true" />
        ) : (
          <XCircle className="h-7 w-7" aria-hidden="true" />
        )}
      </div>

      <div>
        <h1 className="text-xl font-bold text-slate-900">
          {isCancelled ? 'Payment Cancelled' : 'Payment Failed'}
        </h1>
        <p className="mt-1.5 text-sm text-slate-600">
          Your cart items are preserved and any reserved stock has been released. You can retry
          payment anytime.
        </p>
      </div>

      {loading ? <p className="text-xs text-slate-500">Checking payment record...</p> : null}
      {errorMsg ? <p className="text-xs text-rose-600">{errorMsg}</p> : null}

      {statusView ? (
        <div className="rounded-2xl bg-surface-canvas p-4 text-left text-xs text-slate-700 space-y-1.5">
          <div className="flex justify-between">
            <span className="text-slate-500">Order Number</span>
            <span className="font-mono font-semibold">{statusView.orderNumber}</span>
          </div>
          <div className="flex justify-between">
            <span className="text-slate-500">Payment Reference</span>
            <span className="font-mono">{statusView.paymentReference}</span>
          </div>
          <div className="flex justify-between">
            <span className="text-slate-500">Amount</span>
            <span className="font-mono font-semibold">
              {formatInr(statusView.amountPaise / 100)}
            </span>
          </div>
          {statusView.failureReason ? (
            <div className="border-t border-slate-200 pt-1.5 text-rose-700">
              Reason: {statusView.failureReason}
            </div>
          ) : null}
        </div>
      ) : null}

      <div className="flex flex-wrap items-center justify-center gap-3 pt-2">
        <Link
          to="/customer/checkout"
          className="inline-flex items-center gap-2 rounded-xl bg-brand-600 px-5 py-2.5 text-sm font-semibold text-white hover:bg-brand-700"
        >
          <RefreshCw className="h-4 w-4" aria-hidden="true" />
          Retry Checkout
        </Link>
        <Link
          to="/customer/cart"
          className="inline-flex items-center gap-2 rounded-xl border border-slate-300 bg-white px-4 py-2.5 text-sm font-semibold text-slate-700 hover:bg-slate-50"
        >
          <ShoppingBag className="h-4 w-4" aria-hidden="true" />
          View Cart
        </Link>
        <Link
          to="/customer/orders"
          className="inline-flex items-center gap-1.5 text-xs font-semibold text-slate-600 hover:text-slate-900"
        >
          <ArrowLeft className="h-3.5 w-3.5" aria-hidden="true" />
          My Orders
        </Link>
      </div>
    </div>
  );
}
