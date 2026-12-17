import { useState } from 'react';
import { Clock, Minus, Plus, ShoppingBag, Sliders, Star, UtensilsCrossed } from 'lucide-react';
import { Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { useCart } from '../context/CartContext';
import { usePlatformConfig } from '../context/PlatformConfigContext';
import type { FoodItem } from '../types/restaurant';
import { parseApiError } from '../utils/errorParser';
import { formatInr, resolveMediaUrl } from '../utils/formatters';
import { DietaryBadge } from './RestaurantBadges';
import { WishlistButton } from './WishlistButton';

interface CustomerFoodCardProps {
  food: FoodItem;
  showRestaurantName?: boolean;
  variant?: 'default' | 'carousel';
  onWishlistFeedback?: (message: string, variant?: 'success' | 'error') => void;
}

export function CustomerFoodCard({
  food,
  showRestaurantName = true,
  variant = 'default',
  onWishlistFeedback,
}: CustomerFoodCardProps) {
  const { apiBaseUrl } = usePlatformConfig();
  const { isAuthenticated, user } = useAuth();
  const { cart, addToCart, updateCartItem, removeCartItem } = useCart();
  const navigate = useNavigate();

  const [imgBroken, setImgBroken] = useState(false);
  const [busyAction, setBusyAction] = useState<'order' | 'cart' | 'qty' | null>(null);
  const [cardError, setCardError] = useState<string | null>(null);
  const [replaceTarget, setReplaceTarget] = useState<'order' | 'cart' | null>(null);

  const foodImg = resolveMediaUrl(food.imageUrl, apiBaseUrl);
  const detailPath = `/restaurants/${food.restaurantId}/foods/${food.id}`;
  const isCustomer = Boolean(isAuthenticated && user?.roles.includes('CUSTOMER'));

  const hasDiscount = food.discountPrice != null && food.discountPrice < food.price;
  const discountPct = hasDiscount
    ? Math.round(((food.price - (food.discountPrice ?? food.price)) / food.price) * 100)
    : 0;

  const matchingCartItems = cart?.items?.filter((i) => i.foodItemId === food.id) ?? [];
  const cartQuantity = matchingCartItems.reduce((sum, i) => sum + i.quantity, 0);
  const singleCartItem =
    !food.customizationEnabled && matchingCartItems.length === 1 ? matchingCartItems[0] : null;

  const handleAdjustCartQty = async (nextQty: number) => {
    if (!singleCartItem) return;
    setBusyAction('qty');
    setCardError(null);
    try {
      if (nextQty <= 0 && typeof removeCartItem === 'function') {
        await removeCartItem(singleCartItem.id);
      } else if (typeof updateCartItem === 'function') {
        await updateCartItem(singleCartItem.id, { quantity: nextQty });
      }
    } catch (err) {
      setCardError(parseApiError(err).message || 'Unable to update quantity.');
    } finally {
      setBusyAction(null);
    }
  };

  const executeAdd = async (mode: 'order' | 'cart', replaceCart: boolean) => {
    if (!food.orderable) {
      setCardError('This item is currently unavailable.');
      return;
    }
    if (!isCustomer) {
      navigate('/login', { state: { from: detailPath } });
      return;
    }
    if (food.customizationEnabled) {
      navigate(mode === 'order' ? `${detailPath}?quickOrder=1` : detailPath);
      return;
    }

    setBusyAction(mode);
    setCardError(null);
    setReplaceTarget(null);
    try {
      await addToCart({
        foodItemId: food.id,
        quantity: 1,
        selectedOptionIds: [],
        replaceExistingCart: replaceCart,
      });
      if (mode === 'order') {
        navigate('/customer/checkout');
      } else {
        onWishlistFeedback?.(`Added ${food.name} to cart.`, 'success');
      }
    } catch (err) {
      const parsed = parseApiError(err);
      if (
        !replaceCart &&
        (parsed.status === 409 ||
          parsed.message.toLowerCase().includes('different restaurant') ||
          parsed.message.toLowerCase().includes('replace'))
      ) {
        setReplaceTarget(mode);
      } else {
        setCardError(parsed.message || 'Unable to add item.');
      }
    } finally {
      setBusyAction(null);
    }
  };

  const isCarousel = variant === 'carousel';

  return (
    <div
      className={`group relative flex overflow-hidden rounded-2xl sm:rounded-3xl border border-slate-200/90 bg-white shadow-card transition hover:-translate-y-0.5 hover:border-brand-300 ${
        isCarousel
          ? 'w-[152px] shrink-0 snap-start flex-col sm:w-auto sm:flex-row'
          : 'flex-row sm:flex-row'
      }`}
    >
      <div
        className={`relative shrink-0 overflow-hidden bg-surface-muted ${
          isCarousel
            ? 'h-28 w-full sm:h-auto sm:w-40'
            : 'h-28 w-28 sm:h-auto sm:w-40'
        }`}
      >
        <Link to={detailPath} className="block h-full w-full">
          {foodImg && !imgBroken ? (
            <img
              src={foodImg}
              alt={food.name}
              loading="lazy"
              decoding="async"
              onError={() => setImgBroken(true)}
              className="h-full w-full object-cover transition duration-300 group-hover:scale-105"
            />
          ) : (
            <div className="flex h-full items-center justify-center bg-gradient-to-br from-brand-50 to-surface-muted text-brand-500/50">
              <UtensilsCrossed className="h-7 w-7" aria-hidden="true" />
            </div>
          )}
        </Link>

        <div className="absolute left-2 top-2 flex flex-wrap items-center gap-1">
          {hasDiscount && discountPct > 0 ? (
            <span className="rounded-full bg-gradient-to-r from-brand-600 to-red-600 px-2 py-0.5 text-[9px] sm:text-[10px] font-bold text-white shadow-sm">
              {discountPct}% OFF
            </span>
          ) : null}
          {!isCarousel && food.bestseller ? (
            <span className="rounded-full bg-amber-500 px-2 py-0.5 text-[10px] font-bold text-white shadow-sm">
              Bestseller
            </span>
          ) : null}
        </div>

        <div className="absolute right-1.5 top-1.5 rounded-full bg-white/90 p-0.5 shadow-sm backdrop-blur-sm sm:hidden">
          <WishlistButton
            foodId={food.id}
            foodName={food.name}
            onFeedback={onWishlistFeedback}
          />
        </div>
      </div>

      <div
        className={`flex flex-1 flex-col justify-between ${
          isCarousel ? 'p-2.5 sm:p-5 space-y-2 sm:space-y-3' : 'p-3 sm:p-5 space-y-2 sm:space-y-3'
        }`}
      >
        <div className="space-y-1">
          <div className="flex items-start justify-between gap-1.5">
            <div className="flex flex-wrap items-center gap-1 min-w-0">
              <DietaryBadge type={food.dietaryType} />
              {!isCarousel ? (
                <span
                  className={`rounded-full px-2 py-0.5 text-[10px] font-semibold ${
                    food.orderable
                      ? 'bg-emerald-50 text-emerald-700'
                      : 'bg-rose-50 text-rose-700'
                  }`}
                >
                  {food.orderable ? 'Available' : 'Unavailable'}
                </span>
              ) : null}
              {food.ratingAvg != null && food.ratingAvg > 0 ? (
                <span className="inline-flex items-center gap-0.5 rounded-full bg-emerald-50 px-1.5 py-0.5 text-[10px] font-bold text-emerald-800">
                  <Star className="h-2.5 w-2.5 fill-emerald-600 text-emerald-600" aria-hidden="true" />
                  {food.ratingAvg.toFixed(1)}
                  {food.ratingCount != null && food.ratingCount > 0 ? (
                    <span className="font-medium text-emerald-700">({food.ratingCount})</span>
                  ) : null}
                </span>
              ) : null}
            </div>
            <div className="hidden sm:block">
              <WishlistButton
                foodId={food.id}
                foodName={food.name}
                onFeedback={onWishlistFeedback}
              />
            </div>
          </div>

          <Link to={detailPath} className="block">
            <h3
              className={`font-extrabold tracking-tight text-slate-900 line-clamp-1 group-hover:text-brand-600 ${
                isCarousel ? 'text-xs sm:text-base' : 'text-sm sm:text-base'
              }`}
            >
              {food.name}
            </h3>
          </Link>

          {showRestaurantName || food.prepTimeMinutes > 0 ? (
            <div className="flex flex-wrap items-center gap-x-2 gap-y-0.5 text-[11px] sm:text-xs font-medium text-slate-500">
              {showRestaurantName ? (
                <span className="line-clamp-1">{food.restaurantName}</span>
              ) : null}
              {!isCarousel && food.prepTimeMinutes > 0 ? (
                <span className="inline-flex shrink-0 items-center gap-1 text-[11px] text-slate-500">
                  <Clock className="h-3 w-3 text-brand-500" aria-hidden="true" />
                  {food.prepTimeMinutes} mins
                </span>
              ) : null}
            </div>
          ) : null}
        </div>

        {replaceTarget ? (
          <div className="rounded-xl border border-amber-300 bg-amber-50 p-2.5 text-[11px] text-amber-950 space-y-2">
            <p className="font-semibold">
              Your cart has items from another restaurant. Replace cart to add {food.name}?
            </p>
            <div className="flex flex-wrap gap-1.5">
              <button
                type="button"
                disabled={busyAction !== null}
                onClick={() => void executeAdd(replaceTarget, true)}
                className="rounded-lg bg-brand-600 px-2.5 py-1 text-[11px] font-semibold text-white hover:bg-brand-700"
              >
                Replace Cart
              </button>
              <button
                type="button"
                onClick={() => setReplaceTarget(null)}
                className="rounded-lg border border-slate-300 bg-white px-2.5 py-1 text-[11px] font-semibold text-slate-700"
              >
                Keep Existing
              </button>
            </div>
          </div>
        ) : null}

        {cardError ? <p className="text-[11px] font-medium text-rose-600">{cardError}</p> : null}

        <div
          className={`flex flex-wrap items-center justify-between gap-2 border-t border-slate-100 ${
            isCarousel ? 'pt-2 flex-col items-stretch sm:flex-row sm:items-center sm:pt-3' : 'pt-2.5 sm:pt-3'
          }`}
        >
          <div className="flex items-baseline gap-1.5">
            <span className={`${isCarousel ? 'text-sm sm:text-lg' : 'text-base sm:text-lg'} font-extrabold tracking-tight text-slate-900`}>
              {formatInr(food.effectivePrice)}
            </span>
            {hasDiscount ? (
              <span className="text-[11px] sm:text-xs text-slate-400 line-through">
                {formatInr(food.price)}
              </span>
            ) : null}
          </div>

          <div className={`flex items-center gap-1.5 sm:gap-2 ${isCarousel ? 'w-full sm:w-auto' : ''}`}>
            {!isCarousel ? (
              singleCartItem &&
              typeof updateCartItem === 'function' &&
              typeof removeCartItem === 'function' ? (
                <div className="inline-flex min-h-[38px] sm:min-h-[42px] items-center rounded-xl border border-brand-200 bg-brand-50">
                  <button
                    type="button"
                    aria-label={`Decrease quantity of ${food.name}`}
                    disabled={busyAction !== null}
                    onClick={() => void handleAdjustCartQty(singleCartItem.quantity - 1)}
                    className="px-2.5 py-1.5 text-brand-700 hover:bg-brand-100 rounded-l-xl disabled:opacity-50"
                  >
                    <Minus className="h-3.5 w-3.5" aria-hidden="true" />
                  </button>
                  <span className="min-w-[1.5rem] text-center text-xs font-extrabold text-brand-800">
                    {singleCartItem.quantity}
                  </span>
                  <button
                    type="button"
                    aria-label={`Increase quantity of ${food.name}`}
                    disabled={busyAction !== null}
                    onClick={() => void handleAdjustCartQty(singleCartItem.quantity + 1)}
                    className="px-2.5 py-1.5 text-brand-700 hover:bg-brand-100 rounded-r-xl disabled:opacity-50"
                  >
                    <Plus className="h-3.5 w-3.5" aria-hidden="true" />
                  </button>
                </div>
              ) : (
                <button
                  type="button"
                  disabled={!food.orderable || busyAction !== null}
                  onClick={() => void executeAdd('cart', false)}
                  className="inline-flex min-h-[38px] sm:min-h-[42px] items-center gap-1 rounded-xl border border-slate-200 bg-white px-2.5 sm:px-3 py-1.5 text-xs font-semibold text-slate-700 transition hover:bg-slate-50 disabled:cursor-not-allowed disabled:opacity-50"
                >
                  <ShoppingBag className="h-3.5 w-3.5" aria-hidden="true" />
                  {busyAction === 'cart'
                    ? 'Adding...'
                    : cartQuantity > 0
                      ? `Cart (${cartQuantity})`
                      : 'Cart'}
                </button>
              )
            ) : null}
            <button
              type="button"
              disabled={!food.orderable || busyAction !== null}
              onClick={() => void executeAdd('order', false)}
              className={`inline-flex items-center justify-center gap-1 rounded-xl bg-gradient-to-r from-brand-600 to-red-600 font-bold text-white shadow-sm transition hover:from-brand-700 hover:to-red-700 disabled:cursor-not-allowed disabled:opacity-50 ${
                isCarousel
                  ? 'w-full sm:w-auto min-h-[36px] sm:min-h-[42px] px-3 py-1.5 text-[11px] sm:text-xs'
                  : 'min-h-[38px] sm:min-h-[42px] px-3 sm:px-4 py-1.5 text-xs'
              }`}
            >
              {food.customizationEnabled ? (
                <Sliders className="h-3 w-3 sm:h-3.5 sm:w-3.5" aria-hidden="true" />
              ) : null}
              <span>{busyAction === 'order' ? 'Ordering...' : 'Order Now'}</span>
              {!food.customizationEnabled ? (
                <Plus className="h-3 w-3 sm:h-3.5 sm:w-3.5" aria-hidden="true" />
              ) : null}
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}
