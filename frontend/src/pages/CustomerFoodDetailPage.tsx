import { useEffect, useState } from 'react';
import { isAxiosError } from 'axios';
import {
  ArrowLeft,
  Calculator,
  Clock,
  Lock,
  Minus,
  Plus,
  ShoppingBag,
  Zap,
  UtensilsCrossed,
} from 'lucide-react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { FormAlert } from '../components/FormAlert';
import { DietaryBadge } from '../components/RestaurantBadges';
import { WishlistButton } from '../components/WishlistButton';
import { useAuth } from '../context/AuthContext';
import { useCart } from '../context/CartContext';
import { usePlatformConfig } from '../context/PlatformConfigContext';
import { discoveryService } from '../services/discoveryService';
import type { FoodItem, PriceQuoteResponse } from '../types/restaurant';
import { parseApiError } from '../utils/errorParser';
import { formatInr, resolveMediaUrl } from '../utils/formatters';

export function CustomerFoodDetailPage() {
  const { restaurantId, foodId } = useParams();
  const numericFoodId = Number(foodId);
  const { apiBaseUrl } = usePlatformConfig();
  const { isAuthenticated, user } = useAuth();
  const { addToCart } = useCart();
  const navigate = useNavigate();

  const [food, setFood] = useState<FoodItem | null>(null);
  const [selectedOptions, setSelectedOptions] = useState<number[]>([]);
  const [quantity, setQuantity] = useState(1);
  const [quote, setQuote] = useState<PriceQuoteResponse | null>(null);
  const [isLoading, setIsLoading] = useState(true);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [quoteError, setQuoteError] = useState<string | null>(null);
  const [imgBroken, setImgBroken] = useState(false);
  const [wishlistNotice, setWishlistNotice] = useState<{
    message: string;
    variant: 'success' | 'error';
  } | null>(null);
  const [addingToCart, setAddingToCart] = useState(false);
  const [orderingNow, setOrderingNow] = useState(false);
  const [pendingGoToCheckout, setPendingGoToCheckout] = useState(false);
  const [cartNotice, setCartNotice] = useState<{
    message: string;
    variant: 'success' | 'error';
  } | null>(null);
  const [replacePrompt, setReplacePrompt] = useState<string | null>(null);

  const handleAddToCart = async (replaceExistingCart = false, goToCheckout = false) => {
    if (!food) return;
    if (!isAuthenticated || !user?.roles.includes('CUSTOMER')) {
      navigate('/login');
      return;
    }
    if (goToCheckout) {
      setOrderingNow(true);
    } else {
      setAddingToCart(true);
    }
    setPendingGoToCheckout(goToCheckout);
    setCartNotice(null);
    setReplacePrompt(null);
    try {
      await addToCart({
        foodItemId: food.id,
        selectedOptionIds: selectedOptions,
        quantity,
        replaceExistingCart,
      });
      if (goToCheckout) {
        navigate('/customer/checkout');
        return;
      }
      setCartNotice({
        message: `${food.name} added to your cart.`,
        variant: 'success',
      });
    } catch (err) {
      if (isAxiosError(err) && err.response?.status === 409) {
        setReplacePrompt(
          parseApiError(err).message ||
            'Your cart contains items from another restaurant. Replace your cart to add this dish?'
        );
      } else {
        setCartNotice({
          message: parseApiError(err).message || 'Unable to add item to cart',
          variant: 'error',
        });
      }
    } finally {
      setAddingToCart(false);
      setOrderingNow(false);
    }
  };

  useEffect(() => {
    let active = true;
    setIsLoading(true);
    discoveryService
      .getFoodDetail(numericFoodId)
      .then((res) => {
        if (!active) return;
        const item = res.data;
        setFood(item);
        const defaults: number[] = [];
        item.customizationGroups?.forEach((grp) => {
          const def = grp.options.find((o) => o.defaultOption && o.available);
          if (def?.id) {
            defaults.push(def.id);
          } else if (grp.required && grp.options[0]?.id) {
            defaults.push(grp.options[0].id);
          }
        });
        setSelectedOptions(defaults);
      })
      .catch((err) => {
        if (active) setErrorMsg(parseApiError(err).message);
      })
      .finally(() => {
        if (active) setIsLoading(false);
      });
    return () => {
      active = false;
    };
  }, [numericFoodId]);

  const toggleOption = (groupId: number, optionId: number, maxSelections: number) => {
    if (!food?.customizationGroups) return;
    const group = food.customizationGroups.find((g) => g.id === groupId);
    if (!group) return;
    const groupOptionIds = new Set(group.options.map((o) => o.id));

    setSelectedOptions((prev) => {
      const others = prev.filter((id) => !groupOptionIds.has(id));
      const inGroup = prev.filter((id) => groupOptionIds.has(id));
      if (maxSelections === 1) {
        return inGroup.includes(optionId) && !group.required
          ? others
          : [...others, optionId];
      }
      if (inGroup.includes(optionId)) {
        return [...others, ...inGroup.filter((id) => id !== optionId)];
      }
      if (inGroup.length >= maxSelections) {
        return prev;
      }
      return [...others, ...inGroup, optionId];
    });
  };

  useEffect(() => {
    if (!food || !food.orderable) {
      setQuote(null);
      return;
    }

    // Validate required minSelections client-side to surface clear guidance cleanly
    const violatedGroup = food.customizationGroups?.find((grp) => {
      const selectedCount = grp.options.filter(
        (o) => o.id != null && selectedOptions.includes(o.id)
      ).length;
      const minRequired = grp.required ? Math.max(1, grp.minSelections) : grp.minSelections;
      return selectedCount < minRequired || selectedCount > grp.maxSelections;
    });

    if (violatedGroup) {
      setQuote(null);
      const minRequired = violatedGroup.required
        ? Math.max(1, violatedGroup.minSelections)
        : violatedGroup.minSelections;
      setQuoteError(
        `Please select ${minRequired} to ${violatedGroup.maxSelections} option(s) for ${violatedGroup.name}.`
      );
      return;
    }

    let active = true;
    setQuoteError(null);
    discoveryService
      .calculateQuote(food.id, selectedOptions, quantity)
      .then((res) => {
        if (active) setQuote(res.data);
      })
      .catch((err) => {
        if (active) {
          setQuote(null);
          setQuoteError(parseApiError(err).message);
        }
      });
    return () => {
      active = false;
    };
  }, [food, selectedOptions, quantity]);

  if (isLoading) {
    return <div className="h-56 animate-pulse rounded-3xl border border-slate-200 bg-white" />;
  }

  if (!food) {
    return <FormAlert variant="error" message={errorMsg || 'Food item not found.'} />;
  }

  const img = resolveMediaUrl(food.imageUrl, apiBaseUrl);
  const maxQuantity = food.trackInventory ? Math.min(20, Math.max(1, food.availableStock)) : 20;
  const missingRequiredGroups = (food.customizationGroups ?? []).filter((grp) => {
    const minNeeded = grp.required ? Math.max(1, grp.minSelections) : grp.minSelections;
    if (minNeeded <= 0) return false;
    const count = grp.options.filter((o) => o.id != null && selectedOptions.includes(o.id)).length;
    return count < minNeeded;
  });

  return (
    <div className="mx-auto max-w-3xl space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <Link
          to={`/restaurants/${restaurantId || food.restaurantId}`}
          className="inline-flex items-center gap-1.5 text-xs font-semibold text-brand-600 hover:underline"
        >
          <ArrowLeft className="h-3.5 w-3.5" aria-hidden="true" />
          Back to {food.restaurantName} Menu
        </Link>

        <WishlistButton
          foodId={food.id}
          foodName={food.name}
          size="md"
          showLabel
          onFeedback={(message, variant = 'success') =>
            setWishlistNotice({ message, variant })
          }
        />
      </div>

      {wishlistNotice ? (
        <FormAlert variant={wishlistNotice.variant} message={wishlistNotice.message} />
      ) : null}

      <div className="overflow-hidden rounded-3xl border border-slate-200/90 bg-white shadow-card">
        <div className="h-60 w-full bg-surface-muted overflow-hidden">
          {img && !imgBroken ? (
            <img
              src={img}
              alt={food.name}
              onError={() => setImgBroken(true)}
              className="h-full w-full object-cover"
            />
          ) : (
            <div className="flex h-full items-center justify-center bg-gradient-to-br from-brand-50 to-surface-muted text-brand-500/50">
              <UtensilsCrossed className="h-12 w-12" aria-hidden="true" />
            </div>
          )}
        </div>

        <div className="p-6 space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div className="flex flex-wrap items-center gap-2">
              <DietaryBadge type={food.dietaryType} />
              <h1 className="text-2xl font-bold text-slate-900">{food.name}</h1>
              {food.bestseller ? (
                <span className="rounded-full bg-amber-50 px-2.5 py-0.5 text-[11px] font-bold text-amber-800 border border-amber-200">
                  Bestseller
                </span>
              ) : null}
            </div>
            <span
              className={`rounded-full px-3 py-1 text-xs font-semibold ${
                food.orderable
                  ? 'bg-emerald-50 text-emerald-700'
                  : 'bg-rose-50 text-rose-700'
              }`}
            >
              {food.orderable
                ? `Available (${food.trackInventory ? `${food.availableStock} in stock` : 'In stock'})`
                : 'Unavailable / Out of Stock'}
            </span>
          </div>

          <p className="text-sm text-slate-600">{food.description}</p>

          <div className="flex flex-wrap items-center justify-between gap-2">
            <p className="text-lg font-bold text-slate-900">
              Base Price: {formatInr(food.effectivePrice)}{' '}
              {food.discountPrice != null ? (
                <span className="text-sm font-normal text-slate-400 line-through">
                  {formatInr(food.price)}
                </span>
              ) : null}
            </p>
            <span className="inline-flex items-center gap-1 text-xs text-slate-500">
              <Clock className="h-3.5 w-3.5" aria-hidden="true" />
              Prep time ~{food.prepTimeMinutes} mins
            </span>
          </div>

          {food.customizationGroups && food.customizationGroups.length > 0 ? (
            <div className="space-y-4 border-t border-slate-100 pt-4">
              <h2 className="text-sm font-bold text-slate-900">Customize Your Dish</h2>
              {food.customizationGroups.map((grp) => {
                const selectedCount = grp.options.filter(
                  (o) => o.id != null && selectedOptions.includes(o.id)
                ).length;
                return (
                  <div key={grp.id} className="rounded-2xl bg-surface-canvas p-4 space-y-2">
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <p className="text-xs font-bold text-slate-900">{grp.name}</p>
                      <span className="text-[11px] text-slate-500">
                        {grp.required ? 'Required' : 'Optional'} &bull;{' '}
                        {grp.maxSelections === 1
                          ? 'Choose 1'
                          : `Min ${grp.minSelections}, Max ${grp.maxSelections}`}{' '}
                        ({selectedCount} selected)
                      </span>
                    </div>
                    <div className="space-y-1.5">
                      {grp.options.map((opt) => {
                        const optId = opt.id!;
                        const checked = selectedOptions.includes(optId);
                        return (
                          <label
                            key={optId}
                            className={`flex min-h-[44px] items-center justify-between rounded-xl bg-white px-3.5 py-2.5 text-xs border transition ${
                              checked ? 'border-brand-300 ring-1 ring-brand-200' : 'border-slate-200'
                            } ${!opt.available || !food.orderable ? 'opacity-50 cursor-not-allowed' : 'cursor-pointer'}`}
                          >
                            <span className="inline-flex items-center gap-2 font-medium text-slate-800">
                              <input
                                type={grp.maxSelections === 1 ? 'radio' : 'checkbox'}
                                name={`group-${grp.id}`}
                                disabled={!opt.available || !food.orderable}
                                checked={checked}
                                onChange={() => toggleOption(grp.id, optId, grp.maxSelections)}
                              />
                              {opt.name}
                              {!opt.available ? (
                                <span className="text-[10px] text-rose-600">(Unavailable)</span>
                              ) : null}
                            </span>
                            <span className="font-mono font-semibold text-slate-900">
                              +{formatInr(opt.additionalPrice)}
                            </span>
                          </label>
                        );
                      })}
                    </div>
                  </div>
                );
              })}
            </div>
          ) : null}

          {!food.orderable ? (
            <div className="flex items-center gap-2 rounded-2xl border border-rose-200 bg-rose-50 p-4 text-xs font-semibold text-rose-800">
              <Lock className="h-4 w-4 shrink-0" aria-hidden="true" />
              This item is currently unavailable or out of stock and cannot be ordered.
            </div>
          ) : (
            <div className="rounded-2xl border border-slate-200 bg-surface-canvas p-4 space-y-3">
              <div className="flex items-center justify-between">
                <label htmlFor="qty-input" className="text-xs font-semibold text-slate-700">
                  Quantity
                </label>
                <div className="inline-flex items-center gap-1.5">
                  <button
                    type="button"
                    aria-label="Decrease quantity"
                    disabled={quantity <= 1}
                    onClick={() => setQuantity((q) => Math.max(1, q - 1))}
                    className="inline-flex min-h-[40px] min-w-[40px] items-center justify-center rounded-xl border border-slate-300 bg-white text-slate-700 hover:bg-slate-50 disabled:opacity-40"
                  >
                    <Minus className="h-4 w-4" aria-hidden="true" />
                  </button>
                  <input
                    id="qty-input"
                    type="number"
                    min={1}
                    max={maxQuantity}
                    value={quantity}
                    onChange={(e) =>
                      setQuantity(Math.min(maxQuantity, Math.max(1, Number(e.target.value) || 1)))
                    }
                    className="h-10 w-14 rounded-xl border border-slate-300 bg-white px-2 py-1 text-center text-sm font-mono font-bold"
                  />
                  <button
                    type="button"
                    aria-label="Increase quantity"
                    disabled={quantity >= maxQuantity}
                    onClick={() => setQuantity((q) => Math.min(maxQuantity, q + 1))}
                    className="inline-flex min-h-[40px] min-w-[40px] items-center justify-center rounded-xl border border-slate-300 bg-white text-slate-700 hover:bg-slate-50 disabled:opacity-40"
                  >
                    <Plus className="h-4 w-4" aria-hidden="true" />
                  </button>
                </div>
              </div>

              {quoteError ? <FormAlert variant="error" message={quoteError} /> : null}

              {quote ? (
                <div className="space-y-1.5 border-t border-slate-200 pt-3 text-xs text-slate-600">
                  <div className="flex items-center justify-between">
                    <span>Base Unit Price</span>
                    <span className="font-mono">{formatInr(quote.baseUnitPrice)}</span>
                  </div>
                  <div className="flex items-center justify-between">
                    <span>Selected Customizations</span>
                    <span className="font-mono">+{formatInr(quote.customizationTotalPerUnit)}</span>
                  </div>
                  {quote.quantity > 1 ? (
                    <div className="flex items-center justify-between font-medium text-slate-800">
                      <span>Unit Price &times; {quote.quantity}</span>
                      <span className="font-mono">{formatInr(quote.calculatedUnitPrice)}</span>
                    </div>
                  ) : null}
                  <div className="flex items-center justify-between border-t border-slate-200 pt-2 text-sm">
                    <span className="inline-flex items-center gap-1.5 font-semibold text-slate-800">
                      <Calculator className="h-4 w-4 text-brand-600" aria-hidden="true" />
                      Backend-Calculated Total
                    </span>
                    <span className="text-lg font-bold text-slate-900">
                      {formatInr(quote.calculatedLineTotal)}
                    </span>
                  </div>
                </div>
              ) : null}

              {cartNotice ? (
                <div className="space-y-2">
                  <FormAlert variant={cartNotice.variant} message={cartNotice.message} />
                  {cartNotice.variant === 'success' ? (
                    <Link
                      to="/customer/cart"
                      className="inline-flex items-center gap-1.5 text-xs font-bold text-brand-700 hover:underline"
                    >
                      Go to Cart &rarr;
                    </Link>
                  ) : null}
                </div>
              ) : null}

              {replacePrompt ? (
                <div className="rounded-2xl border border-amber-300 bg-amber-50 p-3.5 text-xs text-amber-950 space-y-2.5">
                  <p className="font-semibold">{replacePrompt}</p>
                  <div className="flex flex-wrap gap-2">
                    <button
                      type="button"
                      disabled={addingToCart || orderingNow}
                      onClick={() => handleAddToCart(true, pendingGoToCheckout)}
                      className="rounded-xl bg-brand-600 px-3.5 py-2 text-xs font-semibold text-white hover:bg-brand-700 disabled:opacity-50"
                    >
                      Replace Cart &amp; Add
                    </button>
                    <button
                      type="button"
                      disabled={addingToCart}
                      onClick={() => setReplacePrompt(null)}
                      className="rounded-xl border border-slate-300 bg-white px-3.5 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                    >
                      Keep Existing Cart
                    </button>
                  </div>
                </div>
              ) : null}

              {missingRequiredGroups.length > 0 ? (
                <FormAlert
                  variant="error"
                  message={`Please complete required customization: ${missingRequiredGroups.map((g) => g.name).join(', ')}`}
                />
              ) : null}

              <div className="flex flex-col gap-2.5 sm:flex-row">
                <button
                  type="button"
                  disabled={
                    addingToCart ||
                    orderingNow ||
                    Boolean(quoteError) ||
                    missingRequiredGroups.length > 0
                  }
                  onClick={() => handleAddToCart(false, true)}
                  className="flex min-h-[48px] flex-1 items-center justify-center gap-2 rounded-xl bg-gradient-to-r from-brand-600 to-red-600 px-4 py-3 text-sm font-bold text-white shadow-sm hover:from-brand-700 hover:to-red-700 disabled:opacity-50"
                >
                  <Zap className="h-4 w-4" aria-hidden="true" />
                  {orderingNow ? 'Proceeding...' : 'Order Now'}
                </button>
                <button
                  type="button"
                  disabled={
                    addingToCart ||
                    orderingNow ||
                    Boolean(quoteError) ||
                    missingRequiredGroups.length > 0
                  }
                  onClick={() => handleAddToCart(false, false)}
                  className="flex min-h-[48px] flex-1 items-center justify-center gap-2 rounded-xl border border-slate-300 bg-white px-4 py-3 text-sm font-semibold text-slate-800 hover:bg-slate-50 disabled:opacity-50"
                >
                  <ShoppingBag className="h-4 w-4" aria-hidden="true" />
                  {addingToCart ? 'Adding to Cart...' : 'Add to Cart'}
                </button>
              </div>
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
