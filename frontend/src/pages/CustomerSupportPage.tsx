import { useCallback, useEffect, useState } from 'react';
import { ChevronDown, ChevronUp, HelpCircle, LifeBuoy, RefreshCw } from 'lucide-react';
import { FormAlert } from '../components/FormAlert';
import { LoadingSkeleton } from '../components/LoadingSkeleton';
import { orderService } from '../services/orderService';
import { phase10Service } from '../services/phase10Service';
import type { OrderSummaryView } from '../types/phase5';
import type { AdminRefundView, AdminSupportTicketView } from '../types/phase8';
import { parseApiError } from '../utils/errorParser';

interface FaqItem {
  id: string;
  section: string;
  question: string;
  answer: string;
}

const HELP_FAQS: FaqItem[] = [
  {
    id: 'order-cancel',
    section: 'Orders & Cancellation',
    question: 'When can I cancel my order?',
    answer:
      'You can cancel an order directly from Order Details while its status is Order Placed or Confirmed. Once the kitchen accepts or starts preparing your order, cancellation is disabled.',
  },
  {
    id: 'cod-payment',
    section: 'Payments & Cash on Delivery (COD)',
    question: 'How does Cash on Delivery (COD) work?',
    answer:
      'Select Cash on Delivery at checkout and tap Place Order. Your order is created with PENDING payment status and settled in cash with the delivery partner upon arrival.',
  },
  {
    id: 'delivery-tracking',
    section: 'Delivery & Live Tracking',
    question: 'When does live GPS tracking appear?',
    answer:
      'Live GPS tracking starts once a delivery partner accepts your assignment and stops automatically after delivery or cancellation.',
  },
  {
    id: 'account-profile',
    section: 'Account, Profile & Loyalty',
    question: 'Do my addresses, wishlist, and reward points stay saved after logout?',
    answer:
      'Yes. Your profile, saved delivery addresses, wishlist, order history, and FoodFly reward points are stored against your account and persist across logout and login.',
  },
  {
    id: 'refund-policy',
    section: 'Refunds & Policy',
    question: 'How do refunds work for cancelled orders?',
    answer:
      'For Cash on Delivery orders, no payment is collected prior to delivery so no refund is needed. For eligible captured online orders, refund requests are tracked in My Refund Requests below.',
  },
];

const SUPPORT_CATEGORIES = [
  { value: 'ORDER_ISSUE', label: 'Order Issue' },
  { value: 'PAYMENT_COD', label: 'Payment & COD' },
  { value: 'DELIVERY_DELAY', label: 'Delivery & Tracking' },
  { value: 'ACCOUNT_PROFILE', label: 'Account & Profile' },
  { value: 'REFUND_CANCELLATION', label: 'Refund & Cancellation' },
];

export function CustomerSupportPage() {
  const [tickets, setTickets] = useState<AdminSupportTicketView[]>([]);
  const [refunds, setRefunds] = useState<AdminRefundView[]>([]);
  const [orders, setOrders] = useState<OrderSummaryView[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);

  const [category, setCategory] = useState('ORDER_ISSUE');
  const [selectedOrderId, setSelectedOrderId] = useState<string>('');
  const [subject, setSubject] = useState('');
  const [description, setDescription] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [openFaqId, setOpenFaqId] = useState<string | null>('order-cancel');

  const loadAll = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [tRes, rRes, oRes] = await Promise.all([
        phase10Service.listMySupportTickets(),
        phase10Service.listMyRefunds(),
        orderService.listMyOrders().catch(() => null),
      ]);
      setTickets(tRes.data);
      setRefunds(rRes.data);
      if (oRes?.success && oRes.data) {
        setOrders(oRes.data);
      }
    } catch (err) {
      setError(parseApiError(err).message);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadAll();
  }, [loadAll]);

  const handleSubmitTicket = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    setFeedback(null);

    if (subject.trim().length < 3) {
      setError('Subject must be at least 3 characters.');
      return;
    }
    if (description.trim().length < 10) {
      setError('Please describe your issue in at least 10 characters.');
      return;
    }

    setSubmitting(true);
    try {
      await phase10Service.createSupportTicket({
        orderId: selectedOrderId ? Number(selectedOrderId) : undefined,
        subject: subject.trim(),
        description: description.trim(),
        category,
        priority: 'MEDIUM',
      });
      setFeedback('Support ticket submitted.');
      setSubject('');
      setDescription('');
      setSelectedOrderId('');
      await loadAll();
    } catch (err) {
      setError(parseApiError(err).message);
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="mx-auto max-w-4xl space-y-6 pb-24 sm:pb-8">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <p className="text-xs font-semibold uppercase tracking-[0.2em] text-brand-600">
            Customer Care
          </p>
          <h1 className="text-2xl font-bold text-slate-900">Help Center &amp; Support</h1>
          <p className="text-sm text-slate-600">
            Browse quick answers or submit a support ticket to our Chennai care team.
          </p>
        </div>
        <button
          type="button"
          onClick={() => void loadAll()}
          className="inline-flex min-h-[38px] items-center gap-1.5 rounded-xl border border-slate-200 bg-white px-3.5 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
        >
          <RefreshCw className="h-3.5 w-3.5" aria-hidden="true" />
          Refresh
        </button>
      </div>

      {error ? (
        <div className="space-y-2">
          <FormAlert variant="error" message={error} />
          <button
            type="button"
            onClick={() => void loadAll()}
            className="inline-flex items-center rounded-xl border border-slate-200 bg-white px-3.5 py-2 text-xs font-semibold text-slate-800 hover:bg-slate-50"
          >
            Retry
          </button>
        </div>
      ) : null}
      {feedback ? <FormAlert variant="success" message={feedback} /> : null}

      {/* Help Center & FAQs */}
      <section
        aria-labelledby="help-faq-heading"
        className="rounded-3xl border border-slate-200 bg-white p-5 sm:p-6 shadow-sm space-y-3"
      >
        <div className="flex items-center gap-2">
          <HelpCircle className="h-5 w-5 text-brand-600" aria-hidden="true" />
          <h2 id="help-faq-heading" className="text-base font-bold text-slate-900">
            Frequently Asked Questions
          </h2>
        </div>
        <div className="divide-y divide-slate-100">
          {HELP_FAQS.map((faq) => {
            const isOpen = openFaqId === faq.id;
            return (
              <div key={faq.id} className="py-2.5">
                <button
                  type="button"
                  aria-expanded={isOpen}
                  onClick={() => setOpenFaqId(isOpen ? null : faq.id)}
                  className="flex w-full items-center justify-between gap-3 py-1 text-left"
                >
                  <div>
                    <span className="block text-[10px] font-bold uppercase tracking-wider text-brand-600">
                      {faq.section}
                    </span>
                    <span className="text-xs sm:text-sm font-semibold text-slate-900">
                      {faq.question}
                    </span>
                  </div>
                  {isOpen ? (
                    <ChevronUp className="h-4 w-4 shrink-0 text-slate-500" aria-hidden="true" />
                  ) : (
                    <ChevronDown className="h-4 w-4 shrink-0 text-slate-500" aria-hidden="true" />
                  )}
                </button>
                {isOpen ? (
                  <p className="mt-1.5 text-xs leading-relaxed text-slate-600">{faq.answer}</p>
                ) : null}
              </div>
            );
          })}
        </div>
      </section>

      {/* Open Support Request */}
      <form
        onSubmit={(e) => void handleSubmitTicket(e)}
        className="rounded-3xl border border-slate-200 bg-white p-5 sm:p-6 shadow-sm space-y-4"
      >
        <div className="flex items-center gap-2">
          <LifeBuoy className="h-5 w-5 text-brand-600" aria-hidden="true" />
          <h2 className="text-base font-bold text-slate-900">Open Support Request</h2>
        </div>

        <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
          <div>
            <label htmlFor="support-category" className="block text-xs font-semibold text-slate-700">
              Issue Category
            </label>
            <select
              id="support-category"
              value={category}
              onChange={(e) => setCategory(e.target.value)}
              className="mt-1 w-full rounded-xl border border-slate-200 bg-white px-3 py-2.5 text-xs text-slate-800"
            >
              {SUPPORT_CATEGORIES.map((c) => (
                <option key={c.value} value={c.value}>
                  {c.label}
                </option>
              ))}
            </select>
          </div>

          <div>
            <label htmlFor="support-order" className="block text-xs font-semibold text-slate-700">
              Order Reference (Optional)
            </label>
            <select
              id="support-order"
              value={selectedOrderId}
              onChange={(e) => setSelectedOrderId(e.target.value)}
              className="mt-1 w-full rounded-xl border border-slate-200 bg-white px-3 py-2.5 text-xs text-slate-800"
            >
              <option value="">General / Not order-specific</option>
              {orders.map((o) => (
                <option key={o.id} value={String(o.id)}>
                  #{o.orderNumber} · {o.restaurantName}
                </option>
              ))}
            </select>
          </div>
        </div>

        <div>
          <label htmlFor="support-subject" className="block text-xs font-semibold text-slate-700">
            Subject *
          </label>
          <input
            id="support-subject"
            type="text"
            required
            placeholder="Brief summary of your issue"
            value={subject}
            onChange={(e) => setSubject(e.target.value)}
            className="mt-1 w-full rounded-xl border border-slate-200 px-3 py-2.5 text-xs"
          />
        </div>

        <div>
          <label htmlFor="support-description" className="block text-xs font-semibold text-slate-700">
            Description *
          </label>
          <textarea
            id="support-description"
            required
            rows={3}
            placeholder="Describe your issue..."
            value={description}
            onChange={(e) => setDescription(e.target.value)}
            className="mt-1 w-full rounded-xl border border-slate-200 px-3 py-2.5 text-xs"
          />
        </div>

        <button
          type="submit"
          disabled={submitting}
          className="min-h-[40px] rounded-xl bg-gradient-to-r from-brand-600 to-red-600 px-5 py-2 text-xs font-bold text-white shadow-sm hover:from-brand-700 hover:to-red-700 disabled:opacity-50"
        >
          {submitting ? 'Submitting...' : 'Submit Ticket'}
        </button>
      </form>

      {loading ? (
        <LoadingSkeleton />
      ) : (
        <div className="grid gap-6 md:grid-cols-2">
          <section className="rounded-3xl border border-slate-200 bg-white p-5 shadow-sm space-y-3">
            <h2 className="text-sm font-bold text-slate-900">My Support Tickets</h2>
            {tickets.length === 0 ? (
              <p className="text-xs text-slate-500">No support tickets yet.</p>
            ) : (
              <div className="space-y-2.5">
                {tickets.map((t) => (
                  <div key={t.id} className="rounded-2xl border border-slate-200 p-3.5 text-xs space-y-1">
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <p className="font-bold text-slate-900">
                        {t.ticketNumber} &bull; {t.subject}
                      </p>
                      <span className="rounded-full bg-slate-100 px-2 py-0.5 text-[10px] font-bold text-slate-700">
                        {t.status}
                      </span>
                    </div>
                    {t.category ? (
                      <p className="text-[11px] font-semibold text-brand-700">{t.category}</p>
                    ) : null}
                    {t.description ? <p className="text-slate-600">{t.description}</p> : null}
                    {t.resolutionNotes ? (
                      <p className="rounded-lg bg-emerald-50 px-2.5 py-1.5 text-emerald-800">
                        Response: {t.resolutionNotes}
                      </p>
                    ) : null}
                  </div>
                ))}
              </div>
            )}
          </section>

          <section className="rounded-3xl border border-slate-200 bg-white p-5 shadow-sm space-y-3">
            <h2 className="text-sm font-bold text-slate-900">My Refund Requests</h2>
            {refunds.length === 0 ? (
              <p className="text-xs text-slate-500">No refund requests yet.</p>
            ) : (
              <div className="space-y-2.5">
                {refunds.map((r) => (
                  <div key={r.id} className="rounded-2xl border border-slate-200 p-3.5 text-xs space-y-1">
                    <p className="font-bold text-slate-900">
                      {r.orderNumber} &bull; ₹{Number(r.amountInr).toFixed(2)}
                    </p>
                    <p className="font-semibold text-brand-700">Status: {r.status}</p>
                    <p className="text-slate-600">Reason: {r.reason}</p>
                  </div>
                ))}
              </div>
            )}
          </section>
        </div>
      )}
    </div>
  );
}
