import { useEffect, useState } from 'react';
import {
  AlertTriangle,
  ArrowRight,
  Heart,
  Plus,
  ShoppingBag,
  Sliders,
  Trash2,
} from 'lucide-react';
import { Link, useNavigate } from 'react-router-dom';
import { FormAlert } from '../components/FormAlert';
import { DietaryBadge } from '../components/RestaurantBadges';
import { FoodImage } from '../components/FoodImage';
import { useCart } from '../context/CartContext';
import { useCustomer } from '../context/CustomerContext';
import type { WishlistItem } from '../types/restaurant';
import { parseApiError } from '../utils/errorParser';
import { formatInr } from '../utils/formatters';

export function CustomerWishlistPage() {
  const {
    wishlistItems,
    isWishlistLoading,
    wishlistError,
    refreshWishlist,
    removeWishlistFood,
  } = useCustomer();
  const { addToCart } = useCart();
  const navigate = useNavigate();

  const [actionNotice, setActionNotice] = useState<{
    message: string;
    variant: 'success' | 'error';
  } | null>(null);
  const [removingFoodId, setRemovingFoodId] = useState<number | null>(null);
  const [busyCartAction, setBusyCartAction] = useState<{
    foodId: number;
    mode: 'order' | 'cart';
  } | null>(null);
  const [replacePrompt, setReplacePrompt] = useState<{
    item: WishlistItem;
    mode: 'order' | 'cart';
  } | null>(null);

  useEffect(() => {
    void refreshWishlist();
  }, [refreshWishlist]);

  const handleRemove = async (foodId: number, foodName: string) => {
    setActionNotice(null);
    setRemovingFoodId(foodId);
    try {
      const res = await removeWishlistFood(foodId);
      if (res.error) {
        setActionNotice({ message: res.error, variant: 'error' });
      } else {
        setActionNotice({
          message: `${foodName} removed from your wishlist.`,
          variant: 'success',
        });
      }
    } finally {
      setRemovingFoodId(null);
    }
  };

  const handleCartOrOrder = async (
    item: WishlistItem,
    mode: 'order' | 'cart',
    replaceExistingCart = false
  ) => {
    if (!item.orderable) {
      setActionNotice({
        message: item.unavailableReason || `${item.name} is currently unavailable.`,
        variant: 'error',
      });
      return;
    }

    const detailPath = `/restaurants/${item.restaurantId}/foods/${item.foodItemId}`;
    if (item.customizationEnabled) {
      navigate(mode === 'order' ? `${detailPath}?quickOrder=1` : detailPath);
      return;
    }

    setActionNotice(null);
    setReplacePrompt(null);
    setBusyCartAction({ foodId: item.foodItemId, mode });
    try {
      await addToCart({
        foodItemId: item.foodItemId,
        quantity: 1,
        selectedOptionIds: [],
        replaceExistingCart,
      });
      if (mode === 'order') {
        navigate('/customer/checkout');
      } else {
        setActionNotice({
          message: `${item.name} added to your cart.`,
          variant: 'success',
        });
      }
    } catch (err) {
      const parsed = parseApiError(err);
      if (
        !replaceExistingCart &&
        (parsed.status === 409 ||
          parsed.message.toLowerCase().includes('different restaurant') ||
          parsed.message.toLowerCase().includes('replace'))
      ) {
        setReplacePrompt({ item, mode });
      } else {
        setActionNotice({
          message: parsed.message || `Unable to add ${item.name} to cart.`,
          variant: 'error',
        });
      }
    } finally {
      setBusyCartAction(null);
    }
  };

  return (
    <div className="space-y-6 pb-24 sm:pb-8">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <p className="text-xs font-semibold uppercase tracking-wider text-brand-600">
            Customer Portal
          </p>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900 sm:text-3xl">
            My Wishlist
          </h1>
          <p className="mt-1 text-sm text-slate-600">
            Saved dishes persisted to your FoodFly account with live restaurant and stock status.
          </p>
        </div>

        <Link
          to="/restaurants?tab=foods"
          className="inline-flex items-center gap-2 rounded-xl border border-slate-200 bg-white px-4 py-2 text-xs font-semibold text-slate-800 shadow-sm hover:bg-slate-50"
        >
          Discover More Dishes
          <ArrowRight className="h-3.5 w-3.5" aria-hidden="true" />
        </Link>
      </div>

      {wishlistError ? (
        <div className="space-y-2">
          <FormAlert variant="error" message={wishlistError} />
          <button
            type="button"
            onClick={() => void refreshWishlist()}
            className="inline-flex items-center rounded-xl border border-slate-200 bg-white px-3.5 py-2 text-xs font-semibold text-slate-800 hover:bg-slate-50"
          >
            Retry
          </button>
        </div>
      ) : null}
      {actionNotice ? (
        <FormAlert variant={actionNotice.variant} message={actionNotice.message} />
      ) : null}

      {isWishlistLoading ? (
        <div className="grid grid-cols-1 gap-4 md:grid-cols-2" aria-label="Loading wishlist">
          {Array.from({ length: 2 }).map((_, i) => (
            <div key={i} className="h-44 animate-pulse rounded-3xl border border-slate-200 bg-white" />
          ))}
        </div>
      ) : wishlistItems.length === 0 ? (
        <div className="rounded-3xl border border-dashed border-slate-300 bg-white p-10 text-center space-y-3">
          <Heart className="mx-auto h-9 w-9 text-slate-400" aria-hidden="true" />
          <p className="text-base font-bold text-slate-800">Your wishlist is empty</p>
          <p className="mx-auto max-w-md text-xs text-slate-500">
            Save favourite dishes while browsing Chennai restaurants and menus so you can check prices and order quickly later.
          </p>
          <div className="pt-2">
            <Link
              to="/restaurants?tab=foods"
              className="inline-flex items-center gap-2 rounded-xl bg-gradient-to-r from-brand-600 to-red-600 px-4 py-2 text-xs font-semibold text-white hover:from-brand-700 hover:to-red-700"
            >
              Browse Foods
              <ArrowRight className="h-3.5 w-3.5" aria-hidden="true" />
            </Link>
          </div>
        </div>
      ) : (
        <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
          {wishlistItems.map((item) => {
            const hasDiscount = item.discountPrice != null && item.discountPrice < item.price;
            const canViewDish = item.restaurantApproved && item.restaurantActive;
            const detailPath = `/restaurants/${item.restaurantId}/foods/${item.foodItemId}`;
            const isItemBusy = busyCartAction?.foodId === item.foodItemId;
            const showReplacePrompt = replacePrompt?.item.foodItemId === item.foodItemId;

            const cardBody = (
              <div className="flex gap-4">
                <div className="h-28 w-28 shrink-0 overflow-hidden rounded-2xl border border-slate-200 bg-surface-muted">
                  <FoodImage
                    src={item.imageUrl}
                    alt={item.name}
                    className="h-full w-full object-cover transition duration-300 group-hover:scale-105"
                    iconClassName="h-7 w-7 text-brand-500/50"
                  />
                </div>

                <div className="flex-1 min-w-0 space-y-1">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <DietaryBadge type={item.dietaryType} />
                    <span
                      className={`rounded-full px-2.5 py-0.5 text-[11px] font-semibold ${
                        item.orderable
                          ? 'bg-emerald-50 text-emerald-700'
                          : 'bg-rose-50 text-rose-700'
                      }`}
                    >
                      {item.orderable ? 'Available' : 'Unavailable'}
                    </span>
                  </div>

                  <h2 className="text-base font-bold text-slate-900 truncate group-hover:text-brand-600">
                    {item.name}
                  </h2>
                  <p className="text-xs font-medium text-brand-700 truncate">
                    {item.restaurantName} &bull; {item.restaurantLocality}
                  </p>
                  <p className="text-xs text-slate-500 line-clamp-2">{item.description}</p>
                </div>
              </div>
            );

            return (
              <div
                key={item.id}
                className="flex flex-col justify-between rounded-3xl border border-slate-200/90 bg-white p-5 shadow-card space-y-4 transition hover:border-brand-300"
              >
                {canViewDish ? (
                  <Link
                    to={detailPath}
                    className="group block rounded-2xl focus:outline-none focus:ring-2 focus:ring-brand-500/30"
                  >
                    {cardBody}
                  </Link>
                ) : (
                  cardBody
                )}

                {!item.orderable && item.unavailableReason ? (
                  <div className="flex items-center gap-2 rounded-2xl border border-amber-200 bg-amber-50 px-3.5 py-2.5 text-xs font-medium text-amber-900">
                    <AlertTriangle className="h-4 w-4 shrink-0 text-amber-600" aria-hidden="true" />
                    <span>{item.unavailableReason}</span>
                  </div>
                ) : null}

                {showReplacePrompt && replacePrompt ? (
                  <div className="rounded-2xl border border-amber-300 bg-amber-50 p-3 text-xs text-amber-950 space-y-2">
                    <p className="font-semibold">
                      Your cart contains items from another restaurant. Replace cart to add{' '}
                      {item.name}?
                    </p>
                    <div className="flex flex-wrap gap-2">
                      <button
                        type="button"
                        disabled={isItemBusy}
                        onClick={() =>
                          void handleCartOrOrder(replacePrompt.item, replacePrompt.mode, true)
                        }
                        className="rounded-xl bg-brand-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-brand-700 disabled:opacity-50"
                      >
                        Replace Cart
                      </button>
                      <button
                        type="button"
                        onClick={() => setReplacePrompt(null)}
                        className="rounded-xl border border-slate-300 bg-white px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                      >
                        Keep Existing
                      </button>
                    </div>
                  </div>
                ) : null}

                <div className="flex flex-wrap items-center justify-between gap-3 border-t border-slate-100 pt-3">
                  <div>
                    <span className="text-lg font-extrabold tracking-tight text-slate-900">
                      {formatInr(item.effectivePrice)}
                    </span>
                    {hasDiscount ? (
                      <span className="ml-1.5 text-xs text-slate-400 line-through">
                        {formatInr(item.price)}
                      </span>
                    ) : null}
                  </div>

                  <div className="flex flex-wrap items-center gap-2">
                    {canViewDish ? (
                      <Link
                        to={detailPath}
                        className="inline-flex min-h-[42px] items-center rounded-xl border border-slate-200 bg-white px-3 py-2 text-xs font-semibold text-slate-800 hover:bg-slate-50"
                      >
                        View Details
                      </Link>
                    ) : null}
                    <button
                      type="button"
                      disabled={!item.orderable || isItemBusy}
                      onClick={() => void handleCartOrOrder(item, 'cart', false)}
                      className="inline-flex min-h-[42px] items-center gap-1 rounded-xl border border-slate-200 bg-white px-3 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50 disabled:cursor-not-allowed disabled:opacity-50"
                    >
                      <ShoppingBag className="h-3.5 w-3.5" aria-hidden="true" />
                      {isItemBusy && busyCartAction?.mode === 'cart' ? 'Adding...' : 'Cart'}
                    </button>
                    <button
                      type="button"
                      disabled={!item.orderable || isItemBusy}
                      onClick={() => void handleCartOrOrder(item, 'order', false)}
                      className="inline-flex min-h-[42px] items-center gap-1 rounded-xl bg-gradient-to-r from-brand-600 to-red-600 px-4 py-2 text-xs font-bold text-white shadow-sm hover:from-brand-700 hover:to-red-700 disabled:cursor-not-allowed disabled:opacity-50"
                    >
                      {item.customizationEnabled ? (
                        <Sliders className="h-3.5 w-3.5" aria-hidden="true" />
                      ) : null}
                      <span>{isItemBusy && busyCartAction?.mode === 'order' ? 'Ordering...' : 'Order Now'}</span>
                      {!item.customizationEnabled ? (
                        <Plus className="h-3.5 w-3.5" aria-hidden="true" />
                      ) : null}
                    </button>
                    <button
                      type="button"
                      disabled={removingFoodId === item.foodItemId}
                      onClick={() => void handleRemove(item.foodItemId, item.name)}
                      className="inline-flex min-h-[42px] items-center gap-1 rounded-xl border border-rose-200 bg-rose-50 px-3 py-2 text-xs font-semibold text-rose-700 hover:bg-rose-100 disabled:opacity-50"
                    >
                      <Trash2 className="h-3.5 w-3.5" aria-hidden="true" />
                      Remove
                    </button>
                  </div>
                </div>
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
}
