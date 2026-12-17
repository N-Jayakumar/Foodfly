import { useCallback, useEffect, useRef, useState } from 'react';
import { Bell, CheckCheck, Lock, Settings, Trash2 } from 'lucide-react';
import { useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { useRealtimeChannel } from '../hooks/useRealtimeChannel';
import { realtimeService } from '../services/realtimeService';
import type { RoleCode } from '../types/auth';
import type {
  NotificationInboxResponse,
  NotificationPreferencesView,
  NotificationView,
} from '../types/phase9';

const EMPTY_INBOX: NotificationInboxResponse = {
  unreadCount: 0,
  items: [],
  totalCount: 0,
  hasMore: false,
  page: 0,
  size: 20,
};

function dedupeNotificationsById(items: NotificationView[]): NotificationView[] {
  const seen = new Set<number>();
  const result: NotificationView[] = [];
  for (const item of items) {
    if (!seen.has(item.id)) {
      seen.add(item.id);
      result.push(item);
    }
  }
  return result;
}

function formatRelativeTime(isoDate: string): string {
  const ts = new Date(isoDate).getTime();
  if (Number.isNaN(ts)) return '';
  const diffSec = Math.max(0, Math.floor((Date.now() - ts) / 1000));
  if (diffSec < 60) return 'Just now';
  const diffMin = Math.floor(diffSec / 60);
  if (diffMin < 60) return `${diffMin}m ago`;
  const diffHr = Math.floor(diffMin / 60);
  if (diffHr < 24) return `${diffHr}h ago`;
  const diffDay = Math.floor(diffHr / 24);
  return `${diffDay}d ago`;
}

function resolveNotificationTarget(n: NotificationView, roles: RoleCode[]): string | null {
  const rType = (n.resourceType || '').toUpperCase();
  const rId = n.resourceId;
  const event = (n.eventType || '').toUpperCase();

  if (roles.includes('ADMIN')) {
    if (rType === 'ORDER') return '/admin/orders';
    if (rType === 'RESTAURANT') return rId ? `/admin/restaurants/${rId}` : '/admin/restaurants';
    if (rType === 'USER') return event.includes('DELIVERY') ? '/admin/delivery-partners' : '/admin/users';
    if (rType === 'SUPPORT_TICKET') return '/admin/support-audit';
    if (rType === 'PAYMENT' || rType === 'REFUND') return '/admin/payments-refunds';
    return '/admin/dashboard';
  }
  if (roles.includes('RESTAURANT_OWNER')) {
    if (rType === 'RESTAURANT') return '/restaurant/dashboard';
    return '/restaurant/dashboard';
  }
  if (roles.includes('DELIVERY_PARTNER')) {
    if (event.includes('EARNING') || event.includes('PAYOUT')) return '/delivery/earnings';
    return '/delivery/dashboard';
  }
  // CUSTOMER
  if (rType === 'ORDER' && rId) return `/customer/orders/${rId}`;
  if (rType === 'LOYALTY' || event.includes('REWARD') || event.includes('LOYALTY')) return '/customer/rewards';
  if (rType === 'SCHEDULED_ORDER') return '/customer/scheduled-orders';
  if (rType === 'SUPPORT_TICKET') return '/customer/support';
  return null;
}

export function NotificationBell() {
  const { user, isAuthenticated } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const containerRef = useRef<HTMLDivElement>(null);

  const [open, setOpen] = useState(false);
  const [filterMode, setFilterMode] = useState<'all' | 'unread'>('all');
  const [showPrefs, setShowPrefs] = useState(false);
  const [confirmClear, setConfirmClear] = useState(false);

  const [inbox, setInbox] = useState<NotificationInboxResponse>(EMPTY_INBOX);
  const [loading, setLoading] = useState(false);
  const [loadingMore, setLoadingMore] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [prefs, setPrefs] = useState<NotificationPreferencesView | null>(null);
  const [savingPrefs, setSavingPrefs] = useState(false);

  const activeUserIdRef = useRef<number | null>(user?.id ?? null);
  const inFlightRef = useRef(false);

  useEffect(() => {
    activeUserIdRef.current = user?.id ?? null;
    // Always clear previous user's notifications & preferences immediately on logout or account switch
    setInbox(EMPTY_INBOX);
    setPrefs(null);
    setOpen(false);
    setShowPrefs(false);
    setConfirmClear(false);
    setErrorMsg(null);
  }, [isAuthenticated, user?.id]);

  useEffect(() => {
    setOpen(false);
    setConfirmClear(false);
  }, [location.pathname, location.search]);

  useEffect(() => {
    if (!open) return;

    const handlePointerDown = (event: PointerEvent) => {
      if (containerRef.current && !containerRef.current.contains(event.target as Node)) {
        setOpen(false);
        setConfirmClear(false);
      }
    };

    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape') {
        setOpen(false);
        setConfirmClear(false);
      }
    };

    document.addEventListener('pointerdown', handlePointerDown, true);
    document.addEventListener('keydown', handleKeyDown);
    return () => {
      document.removeEventListener('pointerdown', handlePointerDown, true);
      document.removeEventListener('keydown', handleKeyDown);
    };
  }, [open]);

  const loadInbox = useCallback(
    async (page = 0, append = false) => {
      const targetUserId = user?.id ?? null;
      if (!isAuthenticated || !targetUserId) {
        setInbox(EMPTY_INBOX);
        return;
      }
      if (inFlightRef.current && !append) {
        return;
      }
      inFlightRef.current = true;
      if (append) {
        setLoadingMore(true);
      } else {
        setLoading(true);
      }
      setErrorMsg(null);
      try {
        const res = await realtimeService.getNotifications({
          unreadOnly: filterMode === 'unread',
          page,
          size: 15,
        });
        // Ignore stale responses if account switched mid-flight
        if (activeUserIdRef.current === targetUserId && res.data) {
          if (append) {
            setInbox((prev) => ({
              ...res.data,
              items: dedupeNotificationsById([...prev.items, ...res.data.items]),
            }));
          } else {
            setInbox({
              ...res.data,
              items: dedupeNotificationsById(res.data.items),
            });
          }
        }
      } catch {
        if (activeUserIdRef.current === targetUserId) {
          setErrorMsg('Unable to load notifications.');
        }
      } finally {
        inFlightRef.current = false;
        setLoading(false);
        setLoadingMore(false);
      }
    },
    [isAuthenticated, user?.id, filterMode]
  );

  useEffect(() => {
    void loadInbox(0, false);
  }, [loadInbox]);

  useRealtimeChannel(
    isAuthenticated && user ? `user:${user.id}` : null,
    () => {
      void loadInbox(0, false);
    },
    () => {
      void loadInbox(0, false);
    }
  );

  const loadPreferences = async () => {
    if (!realtimeService.getNotificationPreferences) return;
    try {
      const res = await realtimeService.getNotificationPreferences();
      if (res.success && res.data) {
        setPrefs(res.data);
      }
    } catch {
      // Ignore if mocked or unavailable
    }
  };

  if (!isAuthenticated || !user) {
    return null;
  }

  const portalLabel = user.roles.includes('ADMIN')
    ? 'Admin'
    : user.roles.includes('RESTAURANT_OWNER')
      ? 'Owner'
      : user.roles.includes('DELIVERY_PARTNER')
        ? 'Delivery'
        : 'Customer';

  const handleMarkRead = async (id: number) => {
    try {
      await realtimeService.markNotificationRead(id);
      await loadInbox(0, false);
    } catch {
      // Ignore transient error
    }
  };

  const handleMarkAll = async () => {
    try {
      await realtimeService.markAllNotificationsRead();
      await loadInbox(0, false);
    } catch {
      // Ignore transient error
    }
  };

  const handleDeleteOne = async (id: number) => {
    try {
      if (realtimeService.deleteNotification) {
        await realtimeService.deleteNotification(id);
        await loadInbox(0, false);
      }
    } catch {
      setErrorMsg('Failed to delete notification.');
    }
  };

  const handleClearAll = async () => {
    try {
      if (realtimeService.clearAllNotifications) {
        await realtimeService.clearAllNotifications();
        setConfirmClear(false);
        await loadInbox(0, false);
      }
    } catch {
      setErrorMsg('Failed to clear notifications.');
    }
  };

  const handleNotificationClick = async (n: NotificationView) => {
    if (!n.read) {
      await handleMarkRead(n.id);
    }
    const target = resolveNotificationTarget(n, user.roles);
    setOpen(false);
    setConfirmClear(false);
    if (target) {
      navigate(target);
    }
  };

  const handleTogglePref = async (
    key: 'orderUpdates' | 'paymentUpdates' | 'deliveryUpdates' | 'promotionalOffers'
  ) => {
    if (!prefs || !realtimeService.updateNotificationPreferences) return;
    const next = { ...prefs, [key]: !prefs[key] };
    setSavingPrefs(true);
    try {
      const res = await realtimeService.updateNotificationPreferences({
        orderUpdates: next.orderUpdates,
        paymentUpdates: next.paymentUpdates,
        deliveryUpdates: next.deliveryUpdates,
        promotionalOffers: next.promotionalOffers,
      });
      if (res.success && res.data) {
        setPrefs(res.data);
      }
    } catch {
      setErrorMsg('Failed to update preferences.');
    } finally {
      setSavingPrefs(false);
    }
  };

  return (
    <div ref={containerRef} className="relative">
      <button
        type="button"
        aria-label="Notifications"
        aria-expanded={open}
        aria-haspopup="dialog"
        onClick={() => setOpen((o) => !o)}
        className="relative inline-flex items-center justify-center rounded-xl border border-slate-200 bg-white p-2 text-slate-700 hover:bg-slate-50"
      >
        <Bell className="h-4 w-4" aria-hidden="true" />
        {inbox.unreadCount > 0 ? (
          <span className="absolute -right-1 -top-1 flex h-4 min-w-[16px] items-center justify-center rounded-full bg-brand-600 px-1 text-[10px] font-bold text-white">
            {inbox.unreadCount}
          </span>
        ) : null}
      </button>

      {open ? (
        <div
          role="dialog"
          aria-label="Notifications panel"
          className="fixed inset-x-3 top-16 z-50 rounded-2xl border border-slate-200 bg-white p-4 shadow-xl sm:inset-x-auto sm:absolute sm:right-0 sm:top-auto sm:mt-2 sm:w-96"
        >
          <div className="flex items-center justify-between gap-2 border-b border-slate-100 pb-2.5">
            <span className="text-xs font-bold uppercase tracking-wider text-slate-700">
              {portalLabel} Notifications ({inbox.unreadCount} unread)
            </span>
            <div className="flex items-center gap-2">
              <button
                type="button"
                aria-label="Notification preferences"
                onClick={() => {
                  const next = !showPrefs;
                  setShowPrefs(next);
                  if (next && !prefs) {
                    void loadPreferences();
                  }
                }}
                className="rounded-lg p-1 text-slate-500 hover:bg-slate-100 hover:text-slate-800"
              >
                <Settings className="h-3.5 w-3.5" aria-hidden="true" />
              </button>
            </div>
          </div>

          {showPrefs ? (
            <div className="mt-3 space-y-2.5 text-xs">
              <p className="font-semibold text-slate-800">Notification Preferences</p>
              {!prefs ? (
                <p className="py-3 text-center text-slate-500">Loading preferences...</p>
              ) : (
                <div className="space-y-2">
                  {(
                    [
                      ['orderUpdates', 'Order updates'],
                      ['paymentUpdates', 'Payment & refund updates'],
                      ['deliveryUpdates', 'Delivery tracking updates'],
                      ['promotionalOffers', 'Promotional offers'],
                    ] as const
                  ).map(([key, label]) => (
                    <label
                      key={key}
                      className="flex items-center justify-between rounded-xl border border-slate-100 px-3 py-2 cursor-pointer"
                    >
                      <span className="text-slate-700">{label}</span>
                      <input
                        type="checkbox"
                        disabled={savingPrefs}
                        checked={prefs[key]}
                        onChange={() => void handleTogglePref(key)}
                        className="h-4 w-4 rounded border-slate-300 text-brand-600"
                      />
                    </label>
                  ))}
                  <div className="flex items-center justify-between rounded-xl border border-slate-100 bg-slate-50 px-3 py-2 text-slate-500">
                    <span className="inline-flex items-center gap-1.5">
                      <Lock className="h-3 w-3" aria-hidden="true" />
                      Security &amp; account alerts
                    </span>
                    <span className="text-[10px] font-semibold uppercase text-emerald-700">
                      Always On
                    </span>
                  </div>
                </div>
              )}
            </div>
          ) : (
            <>
              <div className="mt-2.5 flex flex-wrap items-center justify-between gap-2">
                <div className="inline-flex rounded-xl border border-slate-200 bg-slate-50 p-0.5 text-[11px] font-semibold">
                  <button
                    type="button"
                    onClick={() => setFilterMode('all')}
                    className={`rounded-lg px-2.5 py-1 ${
                      filterMode === 'all' ? 'bg-white text-slate-900 shadow-sm' : 'text-slate-600'
                    }`}
                  >
                    All
                  </button>
                  <button
                    type="button"
                    onClick={() => setFilterMode('unread')}
                    className={`rounded-lg px-2.5 py-1 ${
                      filterMode === 'unread' ? 'bg-white text-slate-900 shadow-sm' : 'text-slate-600'
                    }`}
                  >
                    Unread
                  </button>
                </div>

                <div className="flex items-center gap-2">
                  {inbox.unreadCount > 0 ? (
                    <button
                      type="button"
                      onClick={() => void handleMarkAll()}
                      className="inline-flex items-center gap-1 text-[11px] font-semibold text-brand-600 hover:underline"
                    >
                      <CheckCheck className="h-3 w-3" aria-hidden="true" />
                      Mark all read
                    </button>
                  ) : null}
                  {inbox.items.length > 0 && !confirmClear ? (
                    <button
                      type="button"
                      onClick={() => setConfirmClear(true)}
                      className="text-[11px] font-semibold text-slate-500 hover:text-rose-600"
                    >
                      Clear all
                    </button>
                  ) : null}
                </div>
              </div>

              {confirmClear ? (
                <div className="mt-2 flex items-center justify-between rounded-xl border border-rose-200 bg-rose-50 px-3 py-2 text-[11px] text-rose-900">
                  <span>Clear all notifications?</span>
                  <div className="flex items-center gap-2">
                    <button
                      type="button"
                      onClick={() => void handleClearAll()}
                      className="font-bold text-rose-700 hover:underline"
                    >
                      Confirm
                    </button>
                    <button
                      type="button"
                      onClick={() => setConfirmClear(false)}
                      className="text-slate-600 hover:underline"
                    >
                      Cancel
                    </button>
                  </div>
                </div>
              ) : null}

              {errorMsg ? (
                <div className="mt-2 flex items-center justify-between gap-2 rounded-xl bg-rose-50 px-3 py-2 text-[11px] text-rose-700">
                  <span>{errorMsg}</span>
                  <button
                    type="button"
                    onClick={() => void loadInbox(0, false)}
                    className="font-bold text-rose-800 underline"
                  >
                    Retry
                  </button>
                </div>
              ) : null}

              <div className="mt-2 max-h-72 space-y-2 overflow-y-auto">
                {loading ? (
                  <p className="py-4 text-center text-xs text-slate-500">Loading notifications...</p>
                ) : inbox.items.length === 0 ? (
                  <p className="py-4 text-center text-xs text-slate-500">No notifications yet.</p>
                ) : (
                  inbox.items.map((n) => (
                    <div
                      key={n.id}
                      className={`rounded-xl border p-2.5 text-xs transition ${
                        n.read
                          ? 'border-slate-100 bg-slate-50/50'
                          : 'border-brand-200 bg-brand-50/40'
                      }`}
                    >
                      <div className="flex items-start justify-between gap-2">
                        <button
                          type="button"
                          onClick={() => void handleNotificationClick(n)}
                          className="text-left font-bold text-slate-900 hover:text-brand-600"
                        >
                          {n.title}
                        </button>
                        <div className="flex shrink-0 items-center gap-1.5">
                          {!n.read ? (
                            <button
                              type="button"
                              onClick={() => void handleMarkRead(n.id)}
                              className="text-[10px] font-semibold text-brand-700 hover:underline"
                            >
                              Mark read
                            </button>
                          ) : null}
                          <button
                            type="button"
                            aria-label={`Delete notification ${n.title}`}
                            onClick={() => void handleDeleteOne(n.id)}
                            className="text-slate-400 hover:text-rose-600"
                          >
                            <Trash2 className="h-3 w-3" aria-hidden="true" />
                          </button>
                        </div>
                      </div>
                      <button
                        type="button"
                        onClick={() => void handleNotificationClick(n)}
                        className="mt-0.5 block w-full text-left text-slate-600"
                      >
                        {n.message}
                      </button>
                      {n.createdAt ? (
                        <p className="mt-1 text-[10px] text-slate-400">
                          {formatRelativeTime(n.createdAt)}
                        </p>
                      ) : null}
                    </div>
                  ))
                )}

                {inbox.hasMore ? (
                  <button
                    type="button"
                    disabled={loadingMore}
                    onClick={() => void loadInbox((inbox.page ?? 0) + 1, true)}
                    className="w-full rounded-xl border border-slate-200 py-1.5 text-[11px] font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-50"
                  >
                    {loadingMore ? 'Loading...' : 'Load More'}
                  </button>
                ) : null}
              </div>
            </>
          )}
        </div>
      ) : null}
    </div>
  );
}
