import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { motion } from 'framer-motion';
import { DeliverySubnav } from '../components/DeliverySubnav';
import { FormAlert } from '../components/FormAlert';
import { LoadingSkeleton } from '../components/LoadingSkeleton';
import { useAuth } from '../context/AuthContext';
import { useRealtimeChannel } from '../hooks/useRealtimeChannel';
import { deliveryPartnerService } from '../services/deliveryPartnerService';
import { realtimeService } from '../services/realtimeService';
import { parseApiError } from '../utils/errorParser';
import type { DeliveryAssignmentView, DeliveryDashboardResponse } from '../types/phase7';

function formatCurrency(val: number): string {
  return `₹${Number(val ?? 0).toFixed(2)}`;
}

export function DeliveryDashboardPage() {
  const { user } = useAuth();
  const [dashboard, setDashboard] = useState<DeliveryDashboardResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [actionMessage, setActionMessage] = useState<string | null>(null);
  const [busyAction, setBusyAction] = useState<string | null>(null);
  const [issueReason, setIssueReason] = useState('');
  const [gpsStatus, setGpsStatus] = useState<string | null>(null);

  const loadDashboard = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await deliveryPartnerService.getDashboard();
      setDashboard(res.data);
    } catch (err) {
      setError(parseApiError(err).message);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadDashboard();
  }, [loadDashboard]);

  const wsStatus = useRealtimeChannel(
    user ? `partner:${user.id}` : null,
    () => {
      void loadDashboard();
    },
    () => {
      void loadDashboard();
    }
  );

  const handleShareGps = (assignmentId: number) => {
    if (!navigator.geolocation) {
      setGpsStatus('Geolocation is not supported by this browser.');
      return;
    }
    setGpsStatus('Capturing GPS coordinates...');
    navigator.geolocation.getCurrentPosition(
      async (pos) => {
        try {
          await realtimeService.updatePartnerGps(
            assignmentId,
            pos.coords.latitude,
            pos.coords.longitude,
            pos.coords.accuracy
          );
          setGpsStatus(
            `GPS shared (${pos.coords.latitude.toFixed(5)}, ${pos.coords.longitude.toFixed(5)}).`
          );
        } catch (err) {
          setGpsStatus(parseApiError(err).message);
        }
      },
      (geoErr) => {
        setGpsStatus(`Location unavailable (${geoErr.message}).`);
      },
      { enableHighAccuracy: true, timeout: 10000 }
    );
  };

  const handleToggleAvailability = async () => {
    if (!dashboard) return;
    const nextStatus = dashboard.availabilityStatus === 'ONLINE' ? 'OFFLINE' : 'ONLINE';
    setBusyAction('availability');
    setError(null);
    setActionMessage(null);
    try {
      const res = await deliveryPartnerService.updateAvailability(nextStatus);
      setActionMessage(`Availability switched to ${res.data.availabilityStatus}.`);
      await loadDashboard();
    } catch (err) {
      setError(parseApiError(err).message);
    } finally {
      setBusyAction(null);
    }
  };

  const runAssignmentAction = async (
    key: string,
    fn: () => Promise<unknown>,
    successMsg: string
  ) => {
    setBusyAction(key);
    setError(null);
    setActionMessage(null);
    try {
      await fn();
      setActionMessage(successMsg);
      setIssueReason('');
      await loadDashboard();
    } catch (err) {
      setError(parseApiError(err).message);
    } finally {
      setBusyAction(null);
    }
  };

  const renderActiveDelivery = (active: DeliveryAssignmentView) => {
    const canPickup = active.status === 'ACCEPTED' && active.orderStatus === 'READY_FOR_PICKUP';
    const canDeliver = active.status === 'PICKED_UP';

    return (
      <section className="rounded-3xl border border-brand-200 bg-gradient-to-br from-brand-50/60 to-white p-6 shadow-sm">
        <div className="flex flex-wrap items-start justify-between gap-4">
          <div>
            <span className="inline-flex items-center rounded-full bg-brand-100 px-3 py-1 text-xs font-bold uppercase tracking-wider text-brand-700">
              Active Delivery · {active.status}
            </span>
            <h2 className="mt-2 text-xl font-bold text-slate-900">
              Order {active.orderNumber} · {active.restaurantName}
            </h2>
            <p className="text-sm text-slate-600">
              Order Status: <strong className="text-slate-900">{active.orderStatus}</strong> · Payout:{' '}
              <strong className="text-emerald-700">{formatCurrency(active.estimatedPayoutAmount)}</strong>
            </p>
          </div>
        </div>

        <div className="mt-5 grid gap-4 md:grid-cols-2">
          <div className="rounded-2xl border border-slate-200 bg-white p-4">
            <p className="text-xs font-semibold uppercase tracking-wider text-slate-400">Pickup Location</p>
            <p className="mt-1 text-sm font-semibold text-slate-900">{active.restaurantName}</p>
            <p className="text-xs text-slate-600">{active.restaurantPickupAddress}</p>
          </div>
          <div className="rounded-2xl border border-slate-200 bg-white p-4">
            <p className="text-xs font-semibold uppercase tracking-wider text-slate-400">Customer Drop-off</p>
            <p className="mt-1 text-sm font-semibold text-slate-900">{active.customerRecipientName}</p>
            <p className="text-xs text-slate-600">{active.customerPhone}</p>
            <p className="mt-1 text-xs text-slate-600">{active.customerDeliveryAddress}</p>
            {active.customerInstructions ? (
              <p className="mt-1 text-xs italic text-amber-700">Note: {active.customerInstructions}</p>
            ) : null}
          </div>
        </div>

        {active.items.length > 0 ? (
          <div className="mt-4 rounded-2xl border border-slate-200 bg-white p-4">
            <p className="text-xs font-semibold uppercase tracking-wider text-slate-400">Order Items</p>
            <ul className="mt-2 space-y-1 text-sm text-slate-700">
              {active.items.map((item, idx) => (
                <li key={`${item.foodName}-${idx}`}>
                  {item.quantity}× {item.foodName}
                </li>
              ))}
            </ul>
          </div>
        ) : null}

        <div className="mt-5 flex flex-wrap items-center gap-3">
          {active.status === 'ACCEPTED' ? (
            <button
              type="button"
              disabled={!canPickup || busyAction !== null}
              onClick={() =>
                void runAssignmentAction(
                  `pickup-${active.id}`,
                  () => deliveryPartnerService.markPickedUp(active.id),
                  'Order marked as picked up and out for delivery.'
                )
              }
              className="rounded-xl bg-brand-600 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-brand-700 disabled:cursor-not-allowed disabled:opacity-50"
            >
              {busyAction === `pickup-${active.id}`
                ? 'Confirming...'
                : canPickup
                ? 'Confirm Pickup'
                : `Waiting for Restaurant (${active.orderStatus})`}
            </button>
          ) : null}

          {canDeliver ? (
            <button
              type="button"
              disabled={busyAction !== null}
              onClick={() => {
                const isCodPending =
                  active.paymentMethod === 'COD' && active.paymentStatus === 'PENDING';
                void runAssignmentAction(
                  `deliver-${active.id}`,
                  () =>
                    isCodPending
                      ? deliveryPartnerService.markDelivered(
                          active.id,
                          'COD cash collected and delivered',
                          true
                        )
                      : deliveryPartnerService.markDelivered(active.id, 'Delivered to customer'),
                  isCodPending
                    ? 'COD cash collection confirmed & delivery completed.'
                    : 'Delivery completed and payout credited.'
                );
              }}
              className="rounded-xl bg-emerald-600 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-emerald-700 disabled:opacity-50"
            >
              {busyAction === `deliver-${active.id}`
                ? 'Completing...'
                : active.paymentMethod === 'COD' && active.paymentStatus === 'PENDING'
                ? `Confirm COD Collected (₹${(active.orderTotalAmount ?? 0).toFixed(2)}) & Mark Delivered`
                : 'Mark Delivered'}
            </button>
          ) : null}

          <button
            type="button"
            onClick={() => handleShareGps(active.id)}
            className="rounded-xl border border-brand-200 bg-white px-4 py-2.5 text-xs font-semibold text-brand-700 hover:bg-brand-50"
          >
            Share Live GPS ({wsStatus})
          </button>
          {gpsStatus ? <span className="text-xs text-slate-600">{gpsStatus}</span> : null}

          <div className="flex w-full sm:flex-1 flex-wrap items-center gap-2 sm:min-w-[260px]">
            <input
              type="text"
              value={issueReason}
              onChange={(e) => setIssueReason(e.target.value)}
              placeholder="Optional reason for fail/cancel..."
              className="flex-1 rounded-xl border border-slate-200 bg-white px-3 py-2 text-xs text-slate-700"
            />
            <button
              type="button"
              disabled={busyAction !== null}
              onClick={() =>
                void runAssignmentAction(
                  `fail-${active.id}`,
                  () => deliveryPartnerService.markFailed(active.id, issueReason || 'Delivery failed'),
                  'Delivery marked as failed.'
                )
              }
              className="rounded-xl border border-rose-200 bg-rose-50 px-3 py-2 text-xs font-semibold text-rose-700 hover:bg-rose-100 disabled:opacity-50"
            >
              Report Failed
            </button>
            <button
              type="button"
              disabled={busyAction !== null}
              onClick={() =>
                void runAssignmentAction(
                  `cancel-${active.id}`,
                  () => deliveryPartnerService.markCancelled(active.id, issueReason || 'Partner cancelled'),
                  'Delivery assignment cancelled.'
                )
              }
              className="rounded-xl border border-slate-200 bg-white px-3 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-50"
            >
              Cancel
            </button>
          </div>
        </div>
      </section>
    );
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
            Delivery Partner Portal
          </p>
          <h1 className="text-2xl font-bold text-slate-900">Delivery Partner Dashboard</h1>
        </div>
        <DeliverySubnav />
      </div>

      {error ? <FormAlert variant="error" message={error} /> : null}
      {actionMessage ? <FormAlert variant="success" message={actionMessage} /> : null}

      {loading ? (
        <LoadingSkeleton />
      ) : dashboard ? (
        <>
          <section className="flex flex-wrap items-center justify-between gap-4 rounded-3xl border border-slate-200 bg-white p-6 shadow-sm">
            <div>
              <p className="text-xs font-semibold uppercase tracking-wider text-slate-400">
                Duty Availability
              </p>
              <div className="mt-1 flex items-center gap-3">
                <span
                  className={`inline-flex items-center rounded-full px-3 py-1 text-xs font-bold ${
                    dashboard.availabilityStatus === 'ONLINE'
                      ? 'bg-emerald-100 text-emerald-700'
                      : dashboard.availabilityStatus === 'BUSY'
                      ? 'bg-amber-100 text-amber-700'
                      : 'bg-slate-100 text-slate-600'
                  }`}
                >
                  {dashboard.availabilityStatus}
                </span>
                <p className="text-sm text-slate-600">
                  {dashboard.availabilityStatus === 'ONLINE'
                    ? 'You are online and visible for new Chennai delivery offers.'
                    : dashboard.availabilityStatus === 'BUSY'
                    ? 'You are currently on an active delivery.'
                    : 'Switch Online to receive delivery assignments.'}
                </p>
              </div>
            </div>
            <button
              type="button"
              disabled={busyAction !== null || dashboard.availabilityStatus === 'BUSY'}
              onClick={() => void handleToggleAvailability()}
              className={`rounded-xl px-5 py-2.5 text-sm font-semibold text-white transition disabled:cursor-not-allowed disabled:opacity-50 ${
                dashboard.availabilityStatus === 'ONLINE'
                  ? 'bg-slate-700 hover:bg-slate-800'
                  : 'bg-emerald-600 hover:bg-emerald-700'
              }`}
            >
              {busyAction === 'availability'
                ? 'Updating...'
                : dashboard.availabilityStatus === 'ONLINE'
                ? 'Go Offline'
                : 'Go Online'}
            </button>
          </section>

          <section className="grid gap-4 sm:grid-cols-2 lg:grid-cols-5">
            <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm">
              <p className="text-xs font-medium text-slate-500">New Offers</p>
              <p className="mt-1 text-2xl font-bold text-slate-900">{dashboard.newAssignmentsCount}</p>
            </div>
            <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm">
              <p className="text-xs font-medium text-slate-500">Active Deliveries</p>
              <p className="mt-1 text-2xl font-bold text-brand-600">{dashboard.activeDeliveriesCount}</p>
            </div>
            <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm">
              <p className="text-xs font-medium text-slate-500">Completed</p>
              <p className="mt-1 text-2xl font-bold text-emerald-700">{dashboard.completedDeliveriesCount}</p>
            </div>
            <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm">
              <p className="text-xs font-medium text-slate-500">Today&apos;s Earnings</p>
              <p className="mt-1 text-2xl font-bold text-slate-900">{formatCurrency(dashboard.todaysEarnings)}</p>
            </div>
            <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm">
              <p className="text-xs font-medium text-slate-500">Total Earnings</p>
              <p className="mt-1 text-2xl font-bold text-slate-900">{formatCurrency(dashboard.totalEarnings)}</p>
            </div>
          </section>

          {dashboard.activeAssignment ? renderActiveDelivery(dashboard.activeAssignment) : null}

          <section className="rounded-3xl border border-slate-200 bg-white p-6 shadow-sm">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div>
                <h2 className="text-lg font-bold text-slate-900">Available Delivery Offers</h2>
                <p className="text-xs text-slate-500">
                  Customer contact details remain masked until you accept an assignment.
                </p>
              </div>
              <Link
                to="/delivery/earnings"
                className="text-xs font-semibold text-brand-600 hover:text-brand-700"
              >
                View Earnings Ledger →
              </Link>
            </div>

            {dashboard.newAssignments.length === 0 ? (
              <div className="mt-4 rounded-2xl border border-dashed border-slate-200 bg-slate-50 p-6 text-center text-sm text-slate-500">
                No new delivery assignments right now. Keep your status Online to receive offers.
              </div>
            ) : (
              <div className="mt-4 grid gap-4 md:grid-cols-2">
                {dashboard.newAssignments.map((offer) => (
                  <div
                    key={offer.id}
                    className="flex flex-col justify-between rounded-2xl border border-slate-200 p-4"
                  >
                    <div>
                      <div className="flex items-center justify-between gap-2">
                        <span className="text-xs font-bold uppercase tracking-wider text-brand-600">
                          {offer.orderNumber}
                        </span>
                        <span className="rounded-full bg-emerald-50 px-2.5 py-0.5 text-xs font-bold text-emerald-700">
                          {formatCurrency(offer.estimatedPayoutAmount)} · ~{offer.estimatedMinutes} min
                        </span>
                      </div>
                      <h3 className="mt-1 text-base font-bold text-slate-900">{offer.restaurantName}</h3>
                      <p className="text-xs text-slate-600">
                        Pickup: {offer.restaurantPickupAddress} ({offer.restaurantLocality})
                      </p>
                      <p className="mt-1 text-xs text-slate-500">
                        Drop-off: {offer.customerDeliveryAddress}
                      </p>
                    </div>
                    <div className="mt-4 flex items-center gap-2">
                      <button
                        type="button"
                        disabled={busyAction !== null}
                        onClick={() =>
                          void runAssignmentAction(
                            `accept-${offer.id}`,
                            () => deliveryPartnerService.acceptAssignment(offer.id),
                            `Accepted assignment for ${offer.orderNumber}.`
                          )
                        }
                        className="flex-1 rounded-xl bg-brand-600 px-3 py-2 text-xs font-semibold text-white hover:bg-brand-700 disabled:opacity-50"
                      >
                        {busyAction === `accept-${offer.id}` ? 'Accepting...' : 'Accept Offer'}
                      </button>
                      <button
                        type="button"
                        disabled={busyAction !== null}
                        onClick={() =>
                          void runAssignmentAction(
                            `reject-${offer.id}`,
                            () => deliveryPartnerService.rejectAssignment(offer.id, 'Declined by partner'),
                            `Declined assignment ${offer.orderNumber}.`
                          )
                        }
                        className="rounded-xl border border-slate-200 px-3 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-50"
                      >
                        Reject
                      </button>
                    </div>
                  </div>
                ))}
              </div>
            )}
          </section>
        </>
      ) : null}
    </motion.div>
  );
}
