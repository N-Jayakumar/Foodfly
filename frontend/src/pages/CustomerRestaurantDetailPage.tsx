import { useCallback, useEffect, useRef, useState } from 'react';
import {
  ArrowLeft,
  ArrowRight,
  ChevronDown,
  ChevronUp,
  Clock,
  Leaf,
  MapPin,
  Search,
  ShoppingBag,
  Star,
  Store,
  Tag,
  UtensilsCrossed,
} from 'lucide-react';
import { Link, useParams } from 'react-router-dom';
import { CustomerFoodCard } from '../components/CustomerFoodCard';
import { FormAlert } from '../components/FormAlert';
import { useAuth } from '../context/AuthContext';
import { useCart } from '../context/CartContext';
import { usePlatformConfig } from '../context/PlatformConfigContext';
import { useMobileAppMode } from '../hooks/useMobileAppMode';
import { checkoutService } from '../services/checkoutService';
import { discoveryService } from '../services/discoveryService';
import type { CouponSummaryView } from '../types/phase5';
import type { DietaryType, FoodItem, RestaurantDetailPayload } from '../types/restaurant';
import { parseApiError } from '../utils/errorParser';
import { formatInr, resolveMediaUrl } from '../utils/formatters';

const DAY_NAMES: Record<number, string> = {
  1: 'Monday',
  2: 'Tuesday',
  3: 'Wednesday',
  4: 'Thursday',
  5: 'Friday',
  6: 'Saturday',
  7: 'Sunday',
};

export function CustomerRestaurantDetailPage() {
  const { restaurantId } = useParams();
  const numericId = Number(restaurantId);
  const { apiBaseUrl } = usePlatformConfig();
  const { isAuthenticated, user } = useAuth();
  const { cart } = useCart();
  const isCustomer = Boolean(isAuthenticated && user?.roles.includes('CUSTOMER'));
  const isMobileApp = useMobileAppMode();

  const [detail, setDetail] = useState<RestaurantDetailPayload | null>(null);
  const [menuItems, setMenuItems] = useState<FoodItem[]>([]);
  const [offers, setOffers] = useState<CouponSummaryView[]>([]);
  const [selectedCategoryId, setSelectedCategoryId] = useState<number | undefined>();
  const [dietaryType, setDietaryType] = useState<DietaryType | ''>('');
  const [search, setSearch] = useState('');
  const [availableOnly, setAvailableOnly] = useState(false);
  const [showHours, setShowHours] = useState(false);
  const [coverBroken, setCoverBroken] = useState(false);
  const [logoBroken, setLogoBroken] = useState(false);

  const [isLoading, setIsLoading] = useState(true);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [wishlistNotice, setWishlistNotice] = useState<{
    message: string;
    variant: 'success' | 'error';
  } | null>(null);
  const filtersTouchedRef = useRef(false);

  const loadRestaurant = useCallback(async () => {
    setIsLoading(true);
    setErrorMsg(null);
    filtersTouchedRef.current = false;
    try {
      const res = await discoveryService.getRestaurantDetail(numericId);
      setDetail(res.data);
      setMenuItems(res.data.menuItems);
    } catch (err) {
      setErrorMsg(parseApiError(err).message);
    } finally {
      setIsLoading(false);
    }
  }, [numericId]);

  useEffect(() => {
    void loadRestaurant();
  }, [loadRestaurant]);

  useEffect(() => {
    if (
      !isCustomer ||
      !Number.isFinite(numericId) ||
      typeof checkoutService.listCoupons !== 'function'
    ) {
      setOffers([]);
      return;
    }
    checkoutService
      .listCoupons(numericId)
      .then((res) => {
        if (res.success && Array.isArray(res.data)) {
          setOffers(res.data);
        }
      })
      .catch(() => {
        setOffers([]);
      });
  }, [numericId, isCustomer]);

  const loadFilteredMenu = useCallback(async () => {
    if (!detail) return;
    try {
      const res = await discoveryService.listMenu(numericId, {
        categoryId: selectedCategoryId,
        dietaryType,
        availableOnly,
        search,
      });
      setMenuItems(res.data);
    } catch (err) {
      setErrorMsg(parseApiError(err).message);
    }
  }, [numericId, detail, selectedCategoryId, dietaryType, availableOnly, search]);

  useEffect(() => {
    if (!filtersTouchedRef.current) return;
    void loadFilteredMenu();
  }, [loadFilteredMenu]);

  if (isLoading) {
    return <div className="h-60 animate-pulse rounded-3xl border border-slate-200 bg-white" />;
  }

  if (!detail) {
    return <FormAlert variant="error" message={errorMsg || 'Restaurant is unavailable.'} />;
  }

  const r = detail.restaurant;
  const coverUrl = resolveMediaUrl(r.coverImageUrl || r.logoUrl, apiBaseUrl);
  const logoUrl = resolveMediaUrl(r.logoUrl, apiBaseUrl);
  const isPureVeg = r.cuisineCategories.some((c) => c.trim().toLowerCase() === 'pure veg');
  const hasMenuFilters = Boolean(selectedCategoryId || dietaryType || availableOnly || search);

  return (
    <div className="space-y-6">
      <Link
        to="/restaurants"
        className="inline-flex items-center gap-1.5 text-xs font-semibold text-brand-600 hover:underline"
      >
        <ArrowLeft className="h-3.5 w-3.5" aria-hidden="true" />
        All Chennai Restaurants
      </Link>

      <section className="overflow-hidden rounded-3xl border border-slate-200/90 bg-white shadow-card">
        <div className="relative h-52 sm:h-64 w-full bg-surface-muted">
          {coverUrl && !coverBroken ? (
            <img
              src={coverUrl}
              alt={`${r.name} cover`}
              onError={() => setCoverBroken(true)}
              className="h-full w-full object-cover"
            />
          ) : (
            <div className="flex h-full items-center justify-center bg-gradient-to-br from-brand-50 to-surface-muted text-brand-500/50">
              <Store className="h-12 w-12" aria-hidden="true" />
            </div>
          )}
          <div className="pointer-events-none absolute inset-x-0 bottom-0 h-16 bg-gradient-to-t from-black/45 to-transparent" />
        </div>

        <div className="p-6 space-y-4">
          <div className="flex flex-col gap-4 sm:flex-row sm:items-start sm:justify-between">
            <div className="flex items-start gap-4">
              {logoUrl && !logoBroken ? (
                <img
                  src={logoUrl}
                  alt={`${r.name} logo`}
                  onError={() => setLogoBroken(true)}
                  className="h-16 w-16 shrink-0 rounded-2xl border border-slate-200 bg-white object-cover shadow-sm"
                />
              ) : (
                <div className="flex h-16 w-16 shrink-0 items-center justify-center rounded-2xl border border-slate-200 bg-brand-50 text-brand-600">
                  <Store className="h-7 w-7" aria-hidden="true" />
                </div>
              )}
              <div className="space-y-1">
                <div className="flex flex-wrap items-center gap-2">
                  <h1 className="text-2xl font-bold text-slate-900">{r.name}</h1>
                  <span
                    className={`inline-flex items-center gap-1 rounded-full border px-2.5 py-0.5 text-[11px] font-bold ${
                      isPureVeg
                        ? 'border-emerald-200 bg-emerald-50 text-emerald-700'
                        : 'border-rose-200 bg-rose-50 text-rose-700'
                    }`}
                  >
                    {isPureVeg ? <Leaf className="h-3 w-3" aria-hidden="true" /> : null}
                    {isPureVeg ? 'Pure Veg' : 'Non-Veg & Veg'}
                  </span>
                  {r.ratingAvg > 0 ? (
                    <span className="inline-flex items-center gap-1 rounded-full bg-emerald-50 px-2.5 py-0.5 text-xs font-bold text-emerald-800 border border-emerald-200">
                      <Star className="h-3.5 w-3.5 fill-emerald-600 text-emerald-600" aria-hidden="true" />
                      {r.ratingAvg.toFixed(1)}
                      {r.ratingCount != null && r.ratingCount > 0 ? (
                        <span className="font-medium text-emerald-700">({r.ratingCount})</span>
                      ) : null}
                    </span>
                  ) : null}
                </div>
                <p className="text-xs font-semibold text-brand-700">
                  {r.cuisineCategories.join(' • ')}
                </p>
                <p className="text-sm text-slate-600">{r.description}</p>
              </div>
            </div>

            <span
              className={`self-start rounded-full px-3 py-1 text-xs font-semibold ${
                r.open ? 'bg-emerald-50 text-emerald-700' : 'bg-slate-100 text-slate-700'
              }`}
            >
              {r.open ? 'Open for Orders' : 'Currently Closed'}
            </span>
          </div>

          <div className="flex flex-wrap items-center gap-x-5 gap-y-2 border-t border-slate-100 pt-3 text-xs text-slate-600">
            <span className="inline-flex items-center gap-1.5">
              <MapPin className="h-3.5 w-3.5 text-brand-600" aria-hidden="true" />
              {r.addressLine}, {r.locality}, {r.city} &ndash; {r.postalCode}
            </span>
            <span className="inline-flex items-center gap-1.5">
              <Clock className="h-3.5 w-3.5 text-slate-400" aria-hidden="true" />
              {r.openingTime.slice(0, 5)}–{r.closingTime.slice(0, 5)} &bull; ~{r.estimatedPrepMinutes} mins prep
            </span>
            <span>Min order: {formatInr(r.minimumOrderAmount)}</span>
            {detail.operatingHours.length > 0 ? (
              <button
                type="button"
                onClick={() => setShowHours((prev) => !prev)}
                className="inline-flex items-center gap-1 font-semibold text-brand-600 hover:underline"
              >
                Weekly Hours
                {showHours ? (
                  <ChevronUp className="h-3.5 w-3.5" aria-hidden="true" />
                ) : (
                  <ChevronDown className="h-3.5 w-3.5" aria-hidden="true" />
                )}
              </button>
            ) : null}
          </div>

          {showHours && detail.operatingHours.length > 0 ? (
            <div className="grid grid-cols-2 gap-2 rounded-2xl border border-slate-100 bg-surface-canvas p-4 text-xs sm:grid-cols-4">
              {detail.operatingHours.map((h) => (
                <div key={h.dayOfWeek} className="space-y-0.5">
                  <p className="font-semibold text-slate-800">{DAY_NAMES[h.dayOfWeek] || `Day ${h.dayOfWeek}`}</p>
                  <p className="text-slate-500">
                    {h.closed ? 'Closed' : `${h.openTime.slice(0, 5)}–${h.closeTime.slice(0, 5)}`}
                  </p>
                </div>
              ))}
            </div>
          ) : null}
        </div>
      </section>

      {offers.length > 0 ? (
        <section aria-label="Available Restaurant Offers" className="space-y-2">
          <div className="flex items-center gap-1.5 text-xs font-bold uppercase tracking-wider text-brand-700">
            <Tag className="h-3.5 w-3.5" aria-hidden="true" />
            Available Offers
          </div>
          <div className="flex overflow-x-auto snap-x snap-mandatory gap-2.5 pb-1 -mx-3.5 px-3.5 sm:mx-0 sm:px-0 sm:flex-wrap">
            {offers.map((offer) => (
              <div
                key={offer.code}
                className="min-w-[210px] shrink-0 snap-start rounded-2xl border border-brand-200 bg-gradient-to-r from-brand-50 to-amber-50/70 px-3.5 py-2.5 shadow-sm"
              >
                <p className="font-mono text-xs font-extrabold text-brand-700">{offer.code}</p>
                <p className="mt-0.5 text-[11px] font-medium text-slate-700 line-clamp-1">
                  {offer.description}
                </p>
              </div>
            ))}
          </div>
        </section>
      ) : null}

      {wishlistNotice ? (
        <FormAlert variant={wishlistNotice.variant} message={wishlistNotice.message} />
      ) : null}

      <div className="space-y-3">
        <div
          role="tablist"
          aria-label="Menu Categories"
          className="flex overflow-x-auto snap-x gap-2 pb-1 -mx-3.5 px-3.5 sm:mx-0 sm:px-0 sm:flex-wrap sm:overflow-visible"
        >
          <button
            type="button"
            role="tab"
            aria-selected={selectedCategoryId === undefined}
            onClick={() => {
              filtersTouchedRef.current = true;
              setSelectedCategoryId(undefined);
            }}
            className={`shrink-0 snap-start min-h-[40px] rounded-xl px-4 py-2 text-xs font-semibold transition ${
              selectedCategoryId === undefined
                ? 'bg-gradient-to-r from-brand-600 to-red-600 text-white shadow-sm'
                : 'border border-slate-200 bg-white text-slate-700 hover:bg-slate-50'
            }`}
          >
            All Categories
          </button>
          {detail.categories.map((cat) => (
            <button
              key={cat.id}
              type="button"
              role="tab"
              aria-selected={selectedCategoryId === cat.id}
              onClick={() => {
                filtersTouchedRef.current = true;
                setSelectedCategoryId(cat.id);
              }}
              className={`shrink-0 snap-start min-h-[40px] rounded-xl px-4 py-2 text-xs font-semibold transition ${
                selectedCategoryId === cat.id
                  ? 'bg-gradient-to-r from-brand-600 to-red-600 text-white shadow-sm'
                  : 'border border-slate-200 bg-white text-slate-700 hover:bg-slate-50'
              }`}
            >
              {cat.name}
            </button>
          ))}
        </div>

        <div
          className={`grid grid-cols-1 gap-3 rounded-2xl border border-slate-200/90 bg-white p-3.5 sm:p-4 shadow-card ${
            isMobileApp ? '' : 'sm:grid-cols-3'
          }`}
        >
          <div className="relative">
            <Search className="pointer-events-none absolute left-3 top-3 h-4 w-4 text-slate-400" />
            <input
              type="search"
              aria-label="Search menu dishes"
              value={search}
              onChange={(e) => {
                filtersTouchedRef.current = true;
                setSearch(e.target.value);
              }}
              placeholder="Search dishes in this menu..."
              className="w-full min-h-[42px] rounded-xl border border-slate-300 pl-9 pr-3 py-2 text-sm focus:border-brand-500 focus:outline-none"
            />
          </div>
          {!isMobileApp ? (
            <>
              <select
                aria-label="Filter menu by dietary preference"
                value={dietaryType}
                onChange={(e) => {
                  filtersTouchedRef.current = true;
                  setDietaryType(e.target.value as DietaryType | '');
                }}
                className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm"
              >
                <option value="">All Dietary Options</option>
                <option value="VEG">VEG</option>
                <option value="NON_VEG">NON_VEG</option>
                <option value="VEGAN">VEGAN</option>
                <option value="EGG">EGG</option>
              </select>
              <label className="inline-flex items-center justify-center gap-2 rounded-xl border border-slate-200 px-3 py-2 text-xs font-semibold text-slate-700 cursor-pointer">
                <input
                  type="checkbox"
                  checked={availableOnly}
                  onChange={(e) => {
                    filtersTouchedRef.current = true;
                    setAvailableOnly(e.target.checked);
                  }}
                  className="h-4 w-4 rounded border-slate-300 text-brand-600"
                />
                Available Dishes Only
              </label>
            </>
          ) : null}
        </div>
      </div>

      {errorMsg ? <FormAlert variant="error" message={errorMsg} /> : null}

      {menuItems.length === 0 ? (
        <div className="rounded-3xl border border-dashed border-slate-300 bg-white p-10 text-center space-y-2">
          <UtensilsCrossed className="mx-auto h-8 w-8 text-slate-400" aria-hidden="true" />
          <p className="text-sm font-semibold text-slate-800">No dishes match your menu filters</p>
          {hasMenuFilters ? (
            <button
              type="button"
              onClick={() => {
                filtersTouchedRef.current = true;
                setSelectedCategoryId(undefined);
                setDietaryType('');
                setSearch('');
                setAvailableOnly(false);
              }}
              className="rounded-xl bg-brand-600 px-4 py-2 text-xs font-semibold text-white hover:bg-brand-700"
            >
              Reset Menu Filters
            </button>
          ) : null}
        </div>
      ) : (
        <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
          {menuItems.map((food) => (
            <CustomerFoodCard
              key={food.id}
              food={food}
              showRestaurantName={false}
              onWishlistFeedback={(message, variant = 'success') =>
                setWishlistNotice({ message, variant })
              }
            />
          ))}
        </div>
      )}
      {cart && cart.totalItemsCount > 0 ? (
        <div className="fixed bottom-[calc(64px+env(safe-area-inset-bottom,0px))] lg:bottom-6 inset-x-3.5 sm:inset-x-auto sm:right-6 z-30">
          <Link
            to="/customer/cart"
            className="flex items-center justify-between gap-4 rounded-2xl bg-gradient-to-r from-brand-600 to-red-600 px-4 py-3 text-white shadow-xl hover:from-brand-700 hover:to-red-700"
          >
            <div className="flex items-center gap-2.5 text-xs">
              <ShoppingBag className="h-4 w-4 shrink-0" aria-hidden="true" />
              <span className="font-bold">
                {cart.totalItemsCount} {cart.totalItemsCount === 1 ? 'item' : 'items'} &bull;{' '}
                {formatInr(cart.subtotalAmount)}
              </span>
            </div>
            <span className="inline-flex items-center gap-1 text-xs font-extrabold">
              View Cart
              <ArrowRight className="h-3.5 w-3.5" aria-hidden="true" />
            </span>
          </Link>
        </div>
      ) : null}
    </div>
  );
}
