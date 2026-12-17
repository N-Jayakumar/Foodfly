import { useEffect, useState } from 'react';
import {
  AlertTriangle,
  ArrowRight,
  Minus,
  Plus,
  ShoppingBag,
  Tag,
  Trash2,
} from 'lucide-react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { FoodImage } from '../components/FoodImage';
import { FormAlert } from '../components/FormAlert';
import { DietaryBadge } from '../components/RestaurantBadges';
import { useCart } from '../context/CartContext';
import { checkoutService } from '../services/checkoutService';
import type { CouponSummaryView, ReorderResult } from '../types/phase5';
import { parseApiError } from '../utils/errorParser';
import { formatInr } from '../utils/formatters';

export function CartPage() {
  const {
    cart,
    loading,
    refreshCart,
    updateCartItem,
    removeCartItem,
    clearCart,
    applyCoupon,
    removeCoupon,
  } = useCart();
  const navigate = useNavigate();
  const location = useLocation();
  const reorderResult = (location.state as { reorderResult?: ReorderResult } | null)?.reorderResult ?? null;

  const [couponInput, setCouponInput] = useState('');
  const [availableCoupons, setAvailableCoupons] = useState<CouponSummaryView[]>([]);
  const [busyItemId, setBusyItemId] = useState<number | null>(null);
  const [busyAction, setBusyAction] = useState(false);
  const [confirmClear, setConfirmClear] = useState(false);
  const [notice, setNotice] = useState<{ message: string; variant: 'success' | 'error' } | null>(
    null
  );

  useEffect(() => {
    void refreshCart();
  }, [refreshCart]);

  useEffect(() => {
    setCouponInput(cart?.appliedCouponCode ?? '');
    if (cart?.restaurant?.id) {
      checkoutService
        .listCoupons(cart.restaurant.id)
        .then((res) => {
          if (res.success && res.data) {
            setAvailableCoupons(res.data);
          }
        })
        .catch(() => {
          setAvailableCoupons([]);
        });
    } else {
      setAvailableCoupons([]);
    }
  }, [cart?.appliedCouponCode, cart?.restaurant?.id]);

  const handleQuantityChange = async (itemId: number, newQty: number) => {
    setNotice(null);
    setBusyItemId(itemId);
    try {
      if (newQty <= 0) {
        await removeCartItem(itemId);
      } else {
        await updateCartItem(itemId, { quantity: newQty });
      }
    } catch (err) {
      setNotice({ message: parseApiError(err).message || 'Unable to update quantity', variant: 'error' });
    } finally {
      setBusyItemId(null);
    }
  };

  const handleRemoveItem = async (itemId: number) => {
    setNotice(null);
    setBusyItemId(itemId);
    try {
      await removeCartItem(itemId);
      setNotice({ message: 'Item removed from cart.', variant: 'success' });
    } catch (err) {
      setNotice({ message: parseApiError(err).message || 'Unable to remove item', variant: 'error' });
    } finally {
      setBusyItemId(null);
    }
  };

  const handleClearCart = async () => {
    setNotice(null);
    setBusyAction(true);
    try {
      await clearCart();
      setConfirmClear(false);
      setNotice({ message: 'Cart cleared.', variant: 'success' });
    } catch (err) {
      setNotice({ message: parseApiError(err).message || 'Unable to clear cart', variant: 'error' });
    } finally {
      setBusyAction(false);
    }
  };

  const handleApplyCoupon = async (code: string) => {
    const trimmed = code.trim();
    if (!trimmed) return;
    setNotice(null);
    setBusyAction(true);
    try {
      await applyCoupon(trimmed);
      setNotice({ message: `Coupon ${trimmed.toUpperCase()} applied.`, variant: 'success' });
    } catch (err) {
      setNotice({ message: parseApiError(err).message || 'Unable to apply coupon', variant: 'error' });
    } finally {
      setBusyAction(false);
    }
  };

  const handleRemoveCoupon = async () => {
    setNotice(null);
    setBusyAction(true);
    try {
      await removeCoupon();
      setCouponInput('');
      setNotice({ message: 'Coupon removed.', variant: 'success' });
    } catch (err) {
      setNotice({ message: parseApiError(err).message || 'Unable to remove coupon', variant: 'error' });
    } finally {
      setBusyAction(false);
    }
  };

  if (loading && !cart) {
    return (
      <div className="mx-auto max-w-4xl space-y-4">
        <div className="h-40 animate-pulse rounded-3xl bg-slate-200" />
        <div className="h-40 animate-pulse rounded-3xl bg-slate-200" />
      </div>
    );
  }

  if (!cart || cart.items.length === 0 || !cart.restaurant) {
    return (
      <div className="mx-auto max-w-2xl rounded-3xl border border-slate-200/90 bg-white p-10 text-center shadow-card">
        <div className="mx-auto flex h-14 w-14 items-center justify-center rounded-2xl bg-brand-50 text-brand-600">
          <ShoppingBag className="h-7 w-7" aria-hidden="true" />
        </div>
        <h1 className="mt-4 text-xl font-bold text-slate-900">Your cart is empty</h1>
        <p className="mt-2 text-sm text-slate-600">
          Explore Chennai kitchens and add freshly prepared dishes to start your order.
        </p>
        <Link
          to="/restaurants"
          className="mt-6 inline-flex items-center gap-2 rounded-xl bg-brand-600 px-5 py-2.5 text-sm font-semibold text-white hover:bg-brand-700"
        >
          Browse Restaurants
          <ArrowRight className="h-4 w-4" aria-hidden="true" />
        </Link>
      </div>
    );
  }

  return (
    <div className="mx-auto max-w-5xl space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Your Cart</h1>
          <p className="text-sm text-slate-600">
            Ordering from{' '}
            <Link
              to={`/restaurants/${cart.restaurant.id}`}
              className="font-semibold text-brand-700 hover:underline"
            >
              {cart.restaurant.name}
            </Link>{' '}
            &bull; {cart.restaurant.locality}
          </p>
        </div>
        {confirmClear ? (
          <div className="flex items-center gap-2">
            <button
              type="button"
              disabled={busyAction}
              onClick={handleClearCart}
              className="inline-flex min-h-[40px] items-center gap-1.5 rounded-xl bg-rose-600 px-3.5 py-2 text-xs font-semibold text-white hover:bg-rose-700 disabled:opacity-50"
            >
              Confirm Clear
            </button>
            <button
              type="button"
              onClick={() => setConfirmClear(false)}
              className="inline-flex min-h-[40px] items-center rounded-xl border border-slate-200 bg-white px-3 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
            >
              Cancel
            </button>
          </div>
        ) : (
          <button
            type="button"
            disabled={busyAction}
            onClick={() => setConfirmClear(true)}
            className="inline-flex min-h-[40px] items-center gap-1.5 rounded-xl border border-rose-200 bg-white px-3.5 py-2 text-xs font-semibold text-rose-700 hover:bg-rose-50 disabled:opacity-50"
          >
            <Trash2 className="h-3.5 w-3.5" aria-hidden="true" />
            Clear Cart
          </button>
        )}
      </div>

      {notice ? <FormAlert variant={notice.variant} message={notice.message} /> : null}

      {reorderResult ? (
        <div className="rounded-2xl border border-brand-200 bg-brand-50/70 p-4 text-xs text-slate-800 space-y-2">
          <p className="font-bold text-brand-800">{reorderResult.summaryMessage}</p>
          {reorderResult.unavailableItems.length > 0 ? (
            <ul className="list-disc pl-5 text-rose-700 space-y-0.5">
              {reorderResult.unavailableItems.map((u, idx) => (
                <li key={`${u.foodName}-${idx}`}>
                  Skipped <span className="font-semibold">{u.foodName}</span> ({u.quantity}×):{' '}
                  {u.reason ?? 'Unavailable'}
                </li>
              ))}
            </ul>
          ) : null}
        </div>
      ) : null}

      {cart.hasUnavailableItems ? (
        <div className="flex items-start gap-2.5 rounded-2xl border border-amber-200 bg-amber-50 p-4 text-xs text-amber-900">
          <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0 text-amber-600" aria-hidden="true" />
          <div>
            <p className="font-semibold">Some items need attention before checkout</p>
            <p className="mt-0.5">
              Update quantities or remove unavailable dishes highlighted below to continue.
            </p>
          </div>
        </div>
      ) : null}

      <div className="grid gap-6 lg:grid-cols-3">
        <div className="space-y-3 lg:col-span-2">
          {cart.items.map((item) => {
            const busy = busyItemId === item.id;
            return (
              <div
                key={item.id}
                className={`rounded-3xl border bg-white p-4 shadow-card ${
                  item.orderable ? 'border-slate-200/90' : 'border-rose-300 bg-rose-50/40'
                }`}
              >
                <div className="flex gap-3.5 sm:gap-4">
                  <div className="h-20 w-20 shrink-0 overflow-hidden rounded-2xl border border-slate-100 bg-surface-muted">
                    <FoodImage src={item.imageUrl} alt={item.name} iconClassName="h-6 w-6" />
                  </div>

                  <div className="flex-1 space-y-1.5">
                    <div className="flex flex-wrap items-start justify-between gap-2">
                      <div className="flex items-center gap-2">
                        <DietaryBadge type={item.dietaryType} />
                        <Link
                          to={`/restaurants/${cart.restaurant!.id}/foods/${item.foodItemId}`}
                          className="text-sm font-bold text-slate-900 hover:text-brand-700"
                        >
                          {item.name}
                        </Link>
                      </div>
                      <p className="text-sm font-bold text-slate-900">{formatInr(item.lineTotal)}</p>
                    </div>

                    {item.selectedCustomizations.length > 0 ? (
                      <div className="flex flex-wrap gap-1.5">
                        {item.selectedCustomizations.map((c) => (
                          <span
                            key={c.optionId}
                            className="rounded-lg bg-slate-100 px-2 py-0.5 text-[11px] text-slate-700"
                          >
                            {c.groupName}: {c.optionName}
                            {c.additionalPrice > 0 ? ` (+${formatInr(c.additionalPrice)})` : ''}
                          </span>
                        ))}
                      </div>
                    ) : null}

                    {!item.orderable && item.unavailableReason ? (
                      <p className="text-xs font-semibold text-rose-700">{item.unavailableReason}</p>
                    ) : null}

                    <div className="flex flex-wrap items-center justify-between gap-3 pt-1">
                      <div className="text-xs text-slate-500">
                        <span>{formatInr(item.unitPrice)} each</span>
                        {item.customizationTotalPerUnit > 0 ? (
                          <span className="block text-[11px] text-slate-400">
                            Base {formatInr(item.effectiveBasePrice)} + Extras{' '}
                            {formatInr(item.customizationTotalPerUnit)}
                          </span>
                        ) : null}
                      </div>

                      <div className="flex items-center gap-2">
                        <div className="inline-flex items-center gap-1 rounded-xl border border-slate-200 bg-surface-canvas px-1.5 py-1">
                          <button
                            type="button"
                            aria-label={`Decrease quantity for ${item.name}`}
                            disabled={busy}
                            onClick={() => handleQuantityChange(item.id, item.quantity - 1)}
                            className="inline-flex min-h-[34px] min-w-[34px] items-center justify-center rounded-lg text-slate-700 hover:bg-white disabled:opacity-40"
                          >
                            <Minus className="h-3.5 w-3.5" aria-hidden="true" />
                          </button>
                          <span className="min-w-[20px] text-center text-xs font-bold text-slate-900">
                            {item.quantity}
                          </span>
                          <button
                            type="button"
                            aria-label={`Increase quantity for ${item.name}`}
                            disabled={
                              busy ||
                              item.quantity >= 50 ||
                              (item.trackInventory && item.quantity >= item.availableStock)
                            }
                            onClick={() => handleQuantityChange(item.id, item.quantity + 1)}
                            className="inline-flex min-h-[34px] min-w-[34px] items-center justify-center rounded-lg text-slate-700 hover:bg-white disabled:opacity-40"
                          >
                            <Plus className="h-3.5 w-3.5" aria-hidden="true" />
                          </button>
                        </div>

                        <button
                          type="button"
                          aria-label={`Remove ${item.name}`}
                          disabled={busy}
                          onClick={() => handleRemoveItem(item.id)}
                          className="inline-flex min-h-[38px] min-w-[38px] items-center justify-center rounded-xl text-slate-400 hover:bg-rose-50 hover:text-rose-600 disabled:opacity-40"
                        >
                          <Trash2 className="h-4 w-4" aria-hidden="true" />
                        </button>
                      </div>
                    </div>
                  </div>
                </div>
              </div>
            );
          })}
        </div>

        <div className="space-y-4">
          <div className="rounded-3xl border border-slate-200/90 bg-white p-5 shadow-card space-y-4">
            <h2 className="flex items-center gap-2 text-sm font-bold text-slate-900">
              <Tag className="h-4 w-4 text-brand-600" aria-hidden="true" />
              Promo Coupon
            </h2>

            <div className="flex gap-2">
              <input
                type="text"
                placeholder="Enter code (e.g. WELCOME50)"
                value={couponInput}
                onChange={(e) => setCouponInput(e.target.value.toUpperCase())}
                className="flex-1 rounded-xl border border-slate-300 px-3 py-2 text-xs font-semibold uppercase text-slate-900 focus:border-brand-500 focus:outline-none"
              />
              {cart.appliedCouponCode ? (
                <button
                  type="button"
                  disabled={busyAction}
                  onClick={handleRemoveCoupon}
                  className="rounded-xl border border-slate-300 px-3 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                >
                  Remove
                </button>
              ) : (
                <button
                  type="button"
                  disabled={busyAction || !couponInput.trim()}
                  onClick={() => handleApplyCoupon(couponInput)}
                  className="rounded-xl bg-slate-900 px-3.5 py-2 text-xs font-semibold text-white hover:bg-slate-800 disabled:opacity-40"
                >
                  Apply
                </button>
              )}
            </div>

            {availableCoupons.length > 0 ? (
              <div className="space-y-2 border-t border-slate-100 pt-3">
                <p className="text-[11px] font-semibold uppercase tracking-wide text-slate-500">
                  Available Coupons
                </p>
                {availableCoupons.map((coupon) => (
                  <button
                    key={coupon.code}
                    type="button"
                    disabled={busyAction}
                    onClick={() => {
                      setCouponInput(coupon.code);
                      void handleApplyCoupon(coupon.code);
                    }}
                    className="w-full rounded-2xl border border-dashed border-brand-300 bg-brand-50/50 p-2.5 text-left transition hover:bg-brand-50"
                  >
                    <div className="flex items-center justify-between">
                      <span className="text-xs font-bold text-brand-700">{coupon.code}</span>
                      <span className="text-[11px] font-semibold text-brand-600">Tap to apply</span>
                    </div>
                    <p className="mt-0.5 text-[11px] text-slate-600">{coupon.description}</p>
                  </button>
                ))}
              </div>
            ) : null}
          </div>

          <div className="rounded-3xl border border-slate-200/90 bg-white p-5 shadow-card space-y-3">
            <h2 className="text-sm font-bold text-slate-900">Cart Summary</h2>
            <div className="space-y-2 text-xs text-slate-600">
              <div className="flex justify-between">
                <span>Items ({cart.totalItemsCount})</span>
                <span className="font-mono">{formatInr(cart.originalItemsTotal)}</span>
              </div>
              {cart.itemDiscountTotal > 0 ? (
                <div className="flex justify-between text-emerald-700">
                  <span>Item Savings</span>
                  <span className="font-mono">-{formatInr(cart.itemDiscountTotal)}</span>
                </div>
              ) : null}
              <div className="flex justify-between border-t border-slate-100 pt-2 text-sm font-bold text-slate-900">
                <span>Subtotal</span>
                <span className="font-mono">{formatInr(cart.subtotalAmount)}</span>
              </div>
            </div>

            <button
              type="button"
              disabled={cart.hasUnavailableItems}
              onClick={() => navigate('/customer/checkout')}
              className="flex min-h-[48px] w-full items-center justify-center gap-2 rounded-xl bg-gradient-to-r from-brand-600 to-red-600 px-4 py-3 text-sm font-bold text-white shadow-sm hover:from-brand-700 hover:to-red-700 disabled:opacity-50"
            >
              Proceed to Checkout
              <ArrowRight className="h-4 w-4" aria-hidden="true" />
            </button>
            <Link
              to={`/restaurants/${cart.restaurant.id}`}
              className="flex min-h-[42px] w-full items-center justify-center rounded-xl border border-slate-200 bg-white px-4 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
            >
              Continue Shopping
            </Link>
          </div>
        </div>
      </div>
    </div>
  );
}
