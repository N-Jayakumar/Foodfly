import { useCallback, useEffect, useState } from 'react';
import {
  AlertTriangle,
  Boxes,
  CheckCircle2,
  Clock,
  FolderKanban,
  Plus,
  Power,
  Send,
  Store,
  UtensilsCrossed,
} from 'lucide-react';
import { Link } from 'react-router-dom';
import { FormAlert } from '../components/FormAlert';
import { OwnerRestaurantSubnav } from '../components/OwnerRestaurantSubnav';
import { RestaurantApprovalBadge } from '../components/RestaurantBadges';
import { useAuth } from '../context/AuthContext';
import { ownerOrderAnalyticsService } from '../services/ownerOrderAnalyticsService';
import { restaurantOwnerService } from '../services/restaurantOwnerService';
import type { OwnerDashboardOverview } from '../types/phase6';
import type { RestaurantDashboardSummary, RestaurantItem } from '../types/restaurant';
import { parseApiError } from '../utils/errorParser';
import { formatInr, formatUtcTimestamp } from '../utils/formatters';

export function RestaurantDashboardPage() {
  const { user } = useAuth();
  const [restaurants, setRestaurants] = useState<RestaurantItem[]>([]);
  const [selectedId, setSelectedId] = useState<number | null>(null);
  const [dashboard, setDashboard] = useState<RestaurantDashboardSummary | null>(null);
  const [overview, setOverview] = useState<OwnerDashboardOverview | null>(null);
  const [isLoading, setIsLoading] = useState(true);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [successMsg, setSuccessMsg] = useState<string | null>(null);

  const loadRestaurants = useCallback(async () => {
    setIsLoading(true);
    setErrorMsg(null);
    try {
      const res = await restaurantOwnerService.listMyRestaurants();
      setRestaurants(res.data);
      if (res.data.length > 0) {
        setSelectedId((prev) =>
          prev && res.data.some((r) => r.id === prev) ? prev : res.data[0].id
        );
      } else {
        setSelectedId(null);
        setDashboard(null);
      }
    } catch (err) {
      setErrorMsg(parseApiError(err).message);
    } finally {
      setIsLoading(false);
    }
  }, []);

  const loadDashboard = useCallback(async (restaurantId: number) => {
    setErrorMsg(null);
    try {
      const res = await restaurantOwnerService.getDashboard(restaurantId);
      setDashboard(res.data);
      try {
        const ovRes = await ownerOrderAnalyticsService.getOverview(restaurantId);
        if (ovRes?.success && ovRes.data) {
          setOverview(ovRes.data);
        }
      } catch {
        setOverview(null);
      }
    } catch (err) {
      setErrorMsg(parseApiError(err).message);
    }
  }, []);

  useEffect(() => {
    if (user?.status === 'ACTIVE') {
      void loadRestaurants();
    } else {
      setIsLoading(false);
    }
  }, [user?.status, loadRestaurants]);

  useEffect(() => {
    if (selectedId !== null) {
      void loadDashboard(selectedId);
    }
  }, [selectedId, loadDashboard]);

  const handleToggleOpen = async () => {
    if (!dashboard) return;
    setErrorMsg(null);
    setSuccessMsg(null);
    try {
      const res = await restaurantOwnerService.toggleOpen(
        dashboard.restaurant.id,
        !dashboard.restaurant.open
      );
      setSuccessMsg(res.message);
      await loadDashboard(dashboard.restaurant.id);
    } catch (err) {
      setErrorMsg(parseApiError(err).message);
    }
  };

  const handleToggleActive = async () => {
    if (!dashboard) return;
    setErrorMsg(null);
    setSuccessMsg(null);
    try {
      const res = await restaurantOwnerService.toggleActive(
        dashboard.restaurant.id,
        !dashboard.restaurant.active
      );
      setSuccessMsg(res.message);
      await loadDashboard(dashboard.restaurant.id);
    } catch (err) {
      setErrorMsg(parseApiError(err).message);
    }
  };

  const handleSubmitForApproval = async () => {
    if (!dashboard) return;
    setErrorMsg(null);
    setSuccessMsg(null);
    try {
      const res = await restaurantOwnerService.submitForApproval(dashboard.restaurant.id);
      setSuccessMsg(res.message);
      await loadDashboard(dashboard.restaurant.id);
    } catch (err) {
      setErrorMsg(parseApiError(err).message);
    }
  };

  if (!user) return null;

  if (user.status !== 'ACTIVE') {
    return (
      <div className="rounded-3xl border border-amber-200 bg-amber-50 p-6 space-y-3">
        <h1 className="text-xl font-bold text-amber-950">Owner Approval Required</h1>
        <p className="text-sm text-amber-900">
          Your restaurant owner account is currently <span className="font-mono font-semibold">{user.status}</span>.
          Once an Administrator approves your account, you can create restaurants and manage menus.
        </p>
        <Link
          to="/restaurant/profile"
          className="inline-flex rounded-xl bg-amber-700 px-4 py-2 text-xs font-semibold text-white hover:bg-amber-800"
        >
          View Onboarding Status
        </Link>
      </div>
    );
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <p className="text-xs font-semibold uppercase tracking-wider text-brand-600">
            Restaurant Owner Portal
          </p>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">
            Restaurant Dashboard
          </h1>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          {restaurants.length > 1 ? (
            <select
              aria-label="Select Restaurant"
              value={selectedId ?? ''}
              onChange={(e) => setSelectedId(Number(e.target.value))}
              className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs font-semibold"
            >
              {restaurants.map((r) => (
                <option key={r.id} value={r.id}>
                  {r.name}
                </option>
              ))}
            </select>
          ) : null}
          <Link
            to="/restaurant/manage/new"
            className="inline-flex items-center gap-1.5 rounded-xl bg-brand-600 px-4 py-2 text-xs font-semibold text-white shadow-sm hover:bg-brand-700"
          >
            <Plus className="h-4 w-4" aria-hidden="true" />
            New Restaurant
          </Link>
        </div>
      </div>

      {errorMsg ? <FormAlert variant="error" message={errorMsg} /> : null}
      {successMsg ? <FormAlert variant="success" message={successMsg} /> : null}

      {isLoading ? (
        <div className="h-40 animate-pulse rounded-3xl border border-slate-200 bg-white" />
      ) : restaurants.length === 0 ? (
        <div className="rounded-3xl border border-dashed border-slate-300 bg-white p-10 text-center space-y-3">
          <Store className="mx-auto h-10 w-10 text-slate-400" aria-hidden="true" />
          <h2 className="text-lg font-bold text-slate-900">Create Your First Restaurant</h2>
          <p className="mx-auto max-w-md text-sm text-slate-600">
            Set up your Chennai restaurant profile, cuisines, operating hours, and submit for admin approval.
          </p>
          <Link
            to="/restaurant/manage/new"
            className="inline-flex items-center gap-2 rounded-xl bg-brand-600 px-5 py-2.5 text-sm font-semibold text-white hover:bg-brand-700"
          >
            <Plus className="h-4 w-4" aria-hidden="true" />
            Create Restaurant
          </Link>
        </div>
      ) : dashboard ? (
        <>
          <OwnerRestaurantSubnav restaurantId={dashboard.restaurant.id} />

          <section className="rounded-3xl border border-slate-200/90 bg-white p-6 shadow-card space-y-4">
            <div className="flex flex-col gap-4 md:flex-row md:items-center md:justify-between">
              <div>
                <div className="flex flex-wrap items-center gap-2.5">
                  <h2 className="text-xl font-bold text-slate-900">
                    {dashboard.restaurant.name}
                  </h2>
                  <RestaurantApprovalBadge status={dashboard.restaurant.approvalStatus} />
                  <span
                    className={`rounded-full px-2.5 py-0.5 text-xs font-semibold ${
                      dashboard.restaurant.open
                        ? 'bg-emerald-50 text-emerald-700'
                        : 'bg-slate-100 text-slate-600'
                    }`}
                  >
                    {dashboard.restaurant.open ? 'Open Now' : 'Closed'}
                  </span>
                  {!dashboard.restaurant.active ? (
                    <span className="rounded-full bg-rose-50 px-2.5 py-0.5 text-xs font-semibold text-rose-700">
                      Deactivated
                    </span>
                  ) : null}
                </div>
                <p className="mt-1 text-xs text-slate-500">
                  {dashboard.restaurant.locality}, {dashboard.restaurant.city} &bull; Hours:{' '}
                  <span className="font-mono">
                    {dashboard.restaurant.openingTime.slice(0, 5)}–{dashboard.restaurant.closingTime.slice(0, 5)}
                  </span>{' '}
                  &bull; Cuisines: {dashboard.restaurant.cuisineCategories.join(', ')}
                </p>
                {dashboard.restaurant.verificationNotes ? (
                  <p className="mt-2 text-xs text-slate-600">
                    Review Note: {dashboard.restaurant.verificationNotes}
                  </p>
                ) : null}
              </div>

              <div className="flex flex-wrap gap-2">
                {(dashboard.restaurant.approvalStatus === 'DRAFT' ||
                  dashboard.restaurant.approvalStatus === 'REJECTED') ? (
                  <button
                    type="button"
                    onClick={() => void handleSubmitForApproval()}
                    className="inline-flex items-center gap-1.5 rounded-xl bg-brand-600 px-3.5 py-2 text-xs font-semibold text-white hover:bg-brand-700"
                  >
                    <Send className="h-3.5 w-3.5" aria-hidden="true" />
                    Submit for Approval
                  </button>
                ) : null}
                <button
                  type="button"
                  onClick={() => void handleToggleOpen()}
                  className="inline-flex items-center gap-1.5 rounded-xl border border-slate-200 bg-white px-3.5 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                >
                  <Clock className="h-3.5 w-3.5 text-brand-600" aria-hidden="true" />
                  {dashboard.restaurant.open ? 'Mark Closed' : 'Mark Open'}
                </button>
                <button
                  type="button"
                  onClick={() => void handleToggleActive()}
                  className="inline-flex items-center gap-1.5 rounded-xl border border-slate-200 bg-white px-3.5 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                >
                  <Power className="h-3.5 w-3.5 text-slate-600" aria-hidden="true" />
                  {dashboard.restaurant.active ? 'Deactivate' : 'Activate'}
                </button>
              </div>
            </div>
          </section>

          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <Link
              to={`/restaurant/manage/${dashboard.restaurant.id}/categories`}
              className="rounded-2xl border border-slate-200/80 bg-white p-5 shadow-card hover:border-brand-300 transition"
            >
              <div className="flex items-center justify-between">
                <p className="text-xs font-semibold uppercase tracking-wider text-slate-500">
                  Food Categories
                </p>
                <FolderKanban className="h-5 w-5 text-brand-600" aria-hidden="true" />
              </div>
              <p className="mt-2 text-2xl font-bold text-slate-900">{dashboard.totalCategories}</p>
              <p className="mt-1 text-xs text-slate-500">
                {dashboard.activeCategories} active categories
              </p>
            </Link>

            <Link
              to={`/restaurant/manage/${dashboard.restaurant.id}/foods`}
              className="rounded-2xl border border-slate-200/80 bg-white p-5 shadow-card hover:border-brand-300 transition"
            >
              <div className="flex items-center justify-between">
                <p className="text-xs font-semibold uppercase tracking-wider text-slate-500">
                  Menu Items
                </p>
                <UtensilsCrossed className="h-5 w-5 text-brand-600" aria-hidden="true" />
              </div>
              <p className="mt-2 text-2xl font-bold text-slate-900">{dashboard.totalFoodItems}</p>
              <p className="mt-1 text-xs text-slate-500">
                {dashboard.availableFoodItems} available now
              </p>
            </Link>

            <Link
              to={`/restaurant/manage/${dashboard.restaurant.id}/inventory`}
              className="rounded-2xl border border-slate-200/80 bg-white p-5 shadow-card hover:border-brand-300 transition"
            >
              <div className="flex items-center justify-between">
                <p className="text-xs font-semibold uppercase tracking-wider text-slate-500">
                  Low-Stock Alerts
                </p>
                <AlertTriangle className="h-5 w-5 text-amber-500" aria-hidden="true" />
              </div>
              <p className="mt-2 text-2xl font-bold text-slate-900">
                {dashboard.lowStockAlertsCount}
              </p>
              <p className="mt-1 text-xs text-slate-500">
                {dashboard.outOfStockFoodItems} out of stock
              </p>
            </Link>

            <Link
              to={`/restaurant/manage/${dashboard.restaurant.id}/foods/new`}
              className="rounded-2xl border border-brand-200 bg-brand-50/70 p-5 shadow-card hover:bg-brand-50 transition"
            >
              <div className="flex items-center justify-between">
                <p className="text-xs font-semibold uppercase tracking-wider text-brand-700">
                  Quick Action
                </p>
                <Plus className="h-5 w-5 text-brand-600" aria-hidden="true" />
              </div>
              <p className="mt-2 text-base font-bold text-brand-900">Add New Dish</p>
              <p className="mt-1 text-xs text-brand-700">Upload photo, set price &amp; stock</p>
            </Link>
          </div>

          {overview ? (
            <div className="space-y-4">
              <div className="grid grid-cols-2 gap-4 sm:grid-cols-4 lg:grid-cols-6">
                <Link
                  to={`/restaurant/manage/${dashboard.restaurant.id}/orders`}
                  className="rounded-2xl border border-slate-200/80 bg-white p-4 shadow-card hover:border-brand-300"
                >
                  <p className="text-[11px] font-semibold uppercase text-slate-500">Total Orders</p>
                  <p className="mt-1 text-xl font-bold text-slate-900">{overview.totalOrders}</p>
                  <p className="text-[11px] text-slate-500">{overview.todaysOrders} today</p>
                </Link>
                <div className="rounded-2xl border border-slate-200/80 bg-white p-4 shadow-card">
                  <p className="text-[11px] font-semibold uppercase text-slate-500">Pending</p>
                  <p className="mt-1 text-xl font-bold text-amber-700">{overview.pendingOrders}</p>
                  <p className="text-[11px] text-slate-500">{overview.acceptedOrders} accepted</p>
                </div>
                <div className="rounded-2xl border border-slate-200/80 bg-white p-4 shadow-card">
                  <p className="text-[11px] font-semibold uppercase text-slate-500">Preparing</p>
                  <p className="mt-1 text-xl font-bold text-brand-700">{overview.preparingOrders}</p>
                  <p className="text-[11px] text-slate-500">
                    {overview.readyForPickupOrders} ready
                  </p>
                </div>
                <div className="rounded-2xl border border-slate-200/80 bg-white p-4 shadow-card">
                  <p className="text-[11px] font-semibold uppercase text-slate-500">
                    Completed / Cancel
                  </p>
                  <p className="mt-1 text-xl font-bold text-slate-900">
                    {overview.completedOrders}{' '}
                    <span className="text-xs font-normal text-rose-600">
                      / {overview.cancelledOrders}
                    </span>
                  </p>
                </div>
                <div className="rounded-2xl border border-slate-200/80 bg-white p-4 shadow-card">
                  <p className="text-[11px] font-semibold uppercase text-slate-500">
                    Today&apos;s Sales
                  </p>
                  <p className="mt-1 text-lg font-bold font-mono text-emerald-700">
                    {formatInr(overview.todaysSales)}
                  </p>
                </div>
                <Link
                  to={`/restaurant/manage/${dashboard.restaurant.id}/analytics`}
                  className="rounded-2xl border border-slate-200/80 bg-white p-4 shadow-card hover:border-brand-300"
                >
                  <p className="text-[11px] font-semibold uppercase text-slate-500">
                    Total Sales / AOV
                  </p>
                  <p className="mt-1 text-lg font-bold font-mono text-slate-900">
                    {formatInr(overview.totalSales)}
                  </p>
                  <p className="text-[11px] font-mono text-slate-500">
                    AOV {formatInr(overview.averageOrderValue)}
                  </p>
                </Link>
              </div>

              {overview.bestSellingDishes.length > 0 ? (
                <section className="rounded-3xl border border-slate-200/90 bg-white p-5 shadow-card space-y-2">
                  <h3 className="text-sm font-bold text-slate-900">Best-Selling Dishes</h3>
                  <div className="grid gap-2 sm:grid-cols-2 lg:grid-cols-3">
                    {overview.bestSellingDishes.map((dish) => (
                      <div
                        key={dish.foodItemId}
                        className="flex items-center justify-between rounded-xl bg-surface-canvas px-3 py-2 text-xs"
                      >
                        <span className="font-semibold text-slate-900">{dish.foodName}</span>
                        <span className="font-mono text-slate-600">
                          {dish.quantitySold} &bull; {formatInr(dish.revenue)}
                        </span>
                      </div>
                    ))}
                  </div>
                </section>
              ) : null}
            </div>
          ) : null}

          <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
            <section className="rounded-3xl border border-slate-200/90 bg-white p-5 shadow-card space-y-3">
              <div className="flex items-center justify-between">
                <h3 className="flex items-center gap-2 text-sm font-bold text-slate-900">
                  <AlertTriangle className="h-4 w-4 text-amber-500" aria-hidden="true" />
                  Low-Stock &amp; Out-of-Stock Notifications
                </h3>
                <Link
                  to={`/restaurant/manage/${dashboard.restaurant.id}/inventory`}
                  className="text-xs font-semibold text-brand-600 hover:underline"
                >
                  Manage Inventory
                </Link>
              </div>
              {dashboard.lowStockAlerts.length === 0 ? (
                <div className="flex items-center gap-2 rounded-2xl bg-emerald-50 p-4 text-xs text-emerald-800">
                  <CheckCircle2 className="h-4 w-4 text-emerald-600" aria-hidden="true" />
                  All tracked dishes are stocked above threshold.
                </div>
              ) : (
                <ul className="divide-y divide-slate-100 text-xs">
                  {dashboard.lowStockAlerts.map((item) => (
                    <li key={item.id} className="flex items-center justify-between py-2.5">
                      <div>
                        <p className="font-semibold text-slate-900">{item.foodName}</p>
                        <p className="text-slate-500">
                          Threshold: {item.lowStockThreshold}
                        </p>
                      </div>
                      <span
                        className={`rounded-full px-2.5 py-0.5 font-mono font-semibold ${
                          item.outOfStock
                            ? 'bg-rose-100 text-rose-800'
                            : 'bg-amber-100 text-amber-800'
                        }`}
                      >
                        {item.outOfStock ? 'OUT OF STOCK (0)' : `LOW (${item.availableQuantity})`}
                      </span>
                    </li>
                  ))}
                </ul>
              )}
            </section>

            <section className="rounded-3xl border border-slate-200/90 bg-white p-5 shadow-card space-y-3">
              <h3 className="flex items-center gap-2 text-sm font-bold text-slate-900">
                <Boxes className="h-4 w-4 text-brand-600" aria-hidden="true" />
                Recent Inventory Activity
              </h3>
              {dashboard.recentInventoryActivity.length === 0 ? (
                <p className="text-xs text-slate-500 py-4">No stock updates recorded yet.</p>
              ) : (
                <ul className="divide-y divide-slate-100 text-xs">
                  {dashboard.recentInventoryActivity.map((entry) => (
                    <li key={entry.id} className="flex items-center justify-between gap-2 py-2.5">
                      <div>
                        <p className="font-semibold text-slate-900">{entry.foodName}</p>
                        <p className="text-slate-500">
                          {entry.changeType} &bull; {formatUtcTimestamp(entry.createdAt)}
                        </p>
                      </div>
                      <span className="font-mono font-semibold text-slate-800">
                        {entry.quantityDelta >= 0 ? `+${entry.quantityDelta}` : entry.quantityDelta} (
                        {entry.newQuantity})
                      </span>
                    </li>
                  ))}
                </ul>
              )}
            </section>
          </div>
        </>
      ) : null}
    </div>
  );
}
