import { useCallback, useEffect, useMemo, useState } from 'react';
import { RotateCcw, SlidersHorizontal, Store, UtensilsCrossed, X } from 'lucide-react';
import { useSearchParams } from 'react-router-dom';
import { CustomerFoodCard } from '../components/CustomerFoodCard';
import { CustomerRestaurantCard } from '../components/CustomerRestaurantCard';
import { FormAlert } from '../components/FormAlert';
import { SearchSuggestionsInput } from '../components/SearchSuggestionsInput';
import { discoveryService } from '../services/discoveryService';
import { useMobileAppMode } from '../hooks/useMobileAppMode';
import type { PaginationMeta } from '../types/admin';
import type {
  DietaryType,
  FoodItem,
  FoodSortOption,
  RestaurantItem,
  RestaurantSortOption,
} from '../types/restaurant';
import { parseApiError } from '../utils/errorParser';

export function CustomerRestaurantsPage() {
  const isMobileApp = useMobileAppMode();
  const [searchParams, setSearchParams] = useSearchParams();

  const tab = searchParams.get('tab') === 'foods' ? 'foods' : 'restaurants';
  const search = searchParams.get('search') ?? '';
  const cuisine = searchParams.get('cuisine') ?? '';
  const openOnly = searchParams.get('openOnly') === 'true';
  const minRatingStr = searchParams.get('minRating') ?? '';
  const maxDeliveryStr = searchParams.get('maxDeliveryMinutes') ?? '';
  const minPriceStr = searchParams.get('minPrice') ?? '';
  const maxPriceStr = searchParams.get('maxPrice') ?? '';
  const restaurantSort =
    (searchParams.get('sortBy') as RestaurantSortOption | null) ?? 'recommended';

  const dietaryType = (searchParams.get('dietaryType') as DietaryType | '') ?? '';
  const availableOnly = searchParams.get('availableOnly') === 'true';
  const discountedOnly = searchParams.get('discountedOnly') === 'true';
  const foodSort = (searchParams.get('foodSort') as FoodSortOption | null) ?? 'recommended';
  const page = Math.max(0, Number(searchParams.get('page') ?? '0') || 0);

  const [searchInput, setSearchInput] = useState(search);
  const [mobileFiltersOpen, setMobileFiltersOpen] = useState(false);

  const [restaurants, setRestaurants] = useState<RestaurantItem[]>([]);
  const [foods, setFoods] = useState<FoodItem[]>([]);
  const [meta, setMeta] = useState<PaginationMeta | null>(null);
  const [isLoading, setIsLoading] = useState(true);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [wishlistNotice, setWishlistNotice] = useState<{
    message: string;
    variant: 'success' | 'error';
  } | null>(null);

  useEffect(() => {
    setSearchInput(search);
  }, [search]);

  const updateParams = useCallback(
    (updates: Record<string, string | null>, resetPage = true) => {
      const next = new URLSearchParams(searchParams);
      if (resetPage) {
        next.delete('page');
      }
      Object.entries(updates).forEach(([key, val]) => {
        if (val === null || val === '' || val === 'false') {
          next.delete(key);
        } else {
          next.set(key, val);
        }
      });
      setSearchParams(next, { replace: true });
    },
    [searchParams, setSearchParams]
  );

  // Debounce search input -> URL param sync
  useEffect(() => {
    if (searchInput === search) {
      return;
    }
    const timer = window.setTimeout(() => {
      updateParams({ search: searchInput.trim() || null });
    }, 250);
    return () => window.clearTimeout(timer);
  }, [searchInput, search, updateParams]);

  const clearAllFilters = () => {
    setSearchInput('');
    const next = new URLSearchParams();
    if (tab === 'foods') {
      next.set('tab', 'foods');
    }
    setSearchParams(next, { replace: true });
    setMobileFiltersOpen(false);
  };

  const minRating = minRatingStr ? Number(minRatingStr) : undefined;
  const maxDeliveryMinutes = maxDeliveryStr ? Number(maxDeliveryStr) : undefined;
  const minPrice = minPriceStr ? Number(minPriceStr) : undefined;
  const maxPrice = maxPriceStr ? Number(maxPriceStr) : undefined;

  const loadData = useCallback(async () => {
    setIsLoading(true);
    setErrorMsg(null);
    try {
      if (tab === 'foods') {
        const res = await discoveryService.searchFoods({
          page,
          size: 12,
          search,
          cuisine,
          dietaryType,
          availableOnly,
          discountedOnly,
          minPrice,
          maxPrice,
          minRating,
          maxDeliveryMinutes,
          openOnly,
          sortBy: foodSort,
        });
        setFoods(res.data);
        setMeta(res.meta ?? null);
      } else {
        const res = await discoveryService.listRestaurants({
          page,
          size: 12,
          search,
          cuisine,
          openOnly,
          minRating,
          maxDeliveryMinutes,
          sortBy: restaurantSort,
        });
        setRestaurants(res.data);
        setMeta(res.meta ?? null);
      }
    } catch (err) {
      setErrorMsg(parseApiError(err).message);
    } finally {
      setIsLoading(false);
    }
  }, [
    tab,
    page,
    search,
    cuisine,
    openOnly,
    minRating,
    maxDeliveryMinutes,
    minPrice,
    maxPrice,
    restaurantSort,
    dietaryType,
    availableOnly,
    discountedOnly,
    foodSort,
  ]);

  useEffect(() => {
    void loadData();
  }, [loadData]);

  const activeFilterChips = useMemo(() => {
    const chips: Array<{ key: string; label: string; clear: () => void }> = [];
    if (search) {
      chips.push({
        key: 'search',
        label: `Search: "${search}"`,
        clear: () => {
          setSearchInput('');
          updateParams({ search: null });
        },
      });
    }
    if (cuisine) {
      chips.push({
        key: 'cuisine',
        label: `Cuisine: ${cuisine}`,
        clear: () => updateParams({ cuisine: null }),
      });
    }
    if (openOnly) {
      chips.push({
        key: 'openOnly',
        label: 'Open Now',
        clear: () => updateParams({ openOnly: null }),
      });
    }
    if (minRatingStr) {
      chips.push({
        key: 'minRating',
        label: `Rating ${minRatingStr}+`,
        clear: () => updateParams({ minRating: null }),
      });
    }
    if (maxDeliveryStr) {
      chips.push({
        key: 'maxDeliveryMinutes',
        label: `Under ${maxDeliveryStr} mins`,
        clear: () => updateParams({ maxDeliveryMinutes: null }),
      });
    }
    if (tab === 'foods') {
      if (dietaryType) {
        chips.push({
          key: 'dietaryType',
          label: dietaryType,
          clear: () => updateParams({ dietaryType: null }),
        });
      }
      if (minPriceStr) {
        chips.push({
          key: 'minPrice',
          label: `Min ₹${minPriceStr}`,
          clear: () => updateParams({ minPrice: null }),
        });
      }
      if (maxPriceStr) {
        chips.push({
          key: 'maxPrice',
          label: `Max ₹${maxPriceStr}`,
          clear: () => updateParams({ maxPrice: null }),
        });
      }
      if (availableOnly) {
        chips.push({
          key: 'availableOnly',
          label: 'In Stock',
          clear: () => updateParams({ availableOnly: null }),
        });
      }
      if (discountedOnly) {
        chips.push({
          key: 'discountedOnly',
          label: 'Discounted Deals',
          clear: () => updateParams({ discountedOnly: null }),
        });
      }
    }
    return chips;
  }, [
    search,
    cuisine,
    openOnly,
    minRatingStr,
    maxDeliveryStr,
    tab,
    dietaryType,
    minPriceStr,
    maxPriceStr,
    availableOnly,
    discountedOnly,
    updateParams,
  ]);

  const hasActiveFilters = Boolean(
    activeFilterChips.length > 0 ||
      restaurantSort !== 'recommended' ||
      foodSort !== 'recommended'
  );

  const renderFilterControls = (isDrawer = false) => (
    <div
      className={`grid grid-cols-1 gap-3 ${
        isDrawer ? '' : tab === 'foods' ? 'md:grid-cols-4' : 'md:grid-cols-2'
      }`}
    >
      <input
        type="text"
        aria-label="Filter by cuisine"
        value={cuisine}
        onChange={(e) => updateParams({ cuisine: e.target.value })}
        placeholder="Cuisine (e.g. South Indian)"
        className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-500/20"
      />

      <select
        aria-label="Filter by minimum rating"
        value={minRatingStr}
        onChange={(e) => updateParams({ minRating: e.target.value })}
        className="w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm focus:border-brand-500 focus:outline-none"
      >
        <option value="">Any Rating</option>
        <option value="4.5">Rating 4.5★ &amp; up</option>
        <option value="4.0">Rating 4.0★ &amp; up</option>
        <option value="3.5">Rating 3.5★ &amp; up</option>
      </select>

      {tab === 'foods' ? (
        <>
          <select
            aria-label="Filter dishes by dietary type"
            value={dietaryType}
            onChange={(e) => updateParams({ dietaryType: e.target.value })}
            className="w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm focus:border-brand-500 focus:outline-none"
          >
            <option value="">Veg / Non-Veg (All)</option>
            <option value="VEG">Veg Only</option>
            <option value="NON_VEG">Non-Veg</option>
            <option value="VEGAN">Vegan</option>
            <option value="EGG">Egg</option>
          </select>

          <div className="grid grid-cols-2 gap-2">
            <input
              type="number"
              min={0}
              aria-label="Minimum price"
              value={minPriceStr}
              onChange={(e) => updateParams({ minPrice: e.target.value })}
              placeholder="Min ₹"
              className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm focus:border-brand-500 focus:outline-none"
            />
            <input
              type="number"
              min={0}
              aria-label="Maximum price"
              value={maxPriceStr}
              onChange={(e) => updateParams({ maxPrice: e.target.value })}
              placeholder="Max ₹"
              className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm focus:border-brand-500 focus:outline-none"
            />
          </div>
        </>
      ) : null}
    </div>
  );

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-end sm:justify-between">
        <div>
          <p className="text-xs font-semibold uppercase tracking-wider text-brand-600">
            Chennai Discovery
          </p>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900 sm:text-3xl">
            {tab === 'foods' ? 'Search Dishes Across Chennai' : 'Approved Restaurants in Chennai'}
          </h1>
          <p className="mt-1 text-sm text-slate-600">
            {tab === 'foods'
              ? 'Find verified dishes across active kitchens, compare deals, and save favourites.'
              : 'Browse verified, active partner kitchens and inspect live menu availability & customizations.'}
          </p>
        </div>

        {/* Discovery Mode Switch */}
        <div
          role="tablist"
          aria-label="Discovery view mode"
          className="inline-flex w-full sm:w-auto rounded-2xl border border-slate-200 bg-white p-1 shadow-sm"
        >
          <button
            type="button"
            role="tab"
            aria-selected={tab === 'restaurants'}
            onClick={() => updateParams({ tab: null })}
            className={`flex-1 sm:flex-none inline-flex items-center justify-center gap-1.5 rounded-xl px-4 py-2 text-xs font-semibold transition ${
              tab === 'restaurants'
                ? 'bg-brand-600 text-white shadow-sm'
                : 'text-slate-600 hover:text-slate-900'
            }`}
          >
            <Store className="h-3.5 w-3.5" aria-hidden="true" />
            Restaurants
          </button>
          <button
            type="button"
            role="tab"
            aria-selected={tab === 'foods'}
            onClick={() => updateParams({ tab: 'foods' })}
            className={`flex-1 sm:flex-none inline-flex items-center justify-center gap-1.5 rounded-xl px-4 py-2 text-xs font-semibold transition ${
              tab === 'foods'
                ? 'bg-brand-600 text-white shadow-sm'
                : 'text-slate-600 hover:text-slate-900'
            }`}
          >
            <UtensilsCrossed className="h-3.5 w-3.5" aria-hidden="true" />
            Food Items
          </button>
        </div>
      </div>

      {wishlistNotice ? (
        <FormAlert variant={wishlistNotice.variant} message={wishlistNotice.message} />
      ) : null}

      {errorMsg ? (
        <div className="space-y-2">
          <FormAlert variant="error" message={errorMsg} />
          <button
            type="button"
            onClick={() => void loadData()}
            className="rounded-xl border border-slate-200 bg-white px-4 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
          >
            Retry
          </button>
        </div>
      ) : null}

      {/* Search + Sort + Filters */}
      <div className="rounded-3xl border border-slate-200/90 bg-white p-4 shadow-card space-y-3">
        <div className="grid grid-cols-1 gap-3 md:grid-cols-12">
          <div className="md:col-span-7">
            <SearchSuggestionsInput
              ariaLabel={
                tab === 'foods'
                  ? 'Search dishes across restaurants'
                  : 'Search restaurants, dishes or localities'
              }
              value={searchInput}
              onChange={setSearchInput}
              onClear={() => updateParams({ search: null })}
              placeholder={
                tab === 'foods'
                  ? 'Search dish, description, cuisine, or kitchen...'
                  : 'Search restaurant, dish, Adyar, Biryani...'
              }
            />
          </div>

          {!isMobileApp ? (
            <div className="flex items-center gap-2 md:col-span-5">
              {tab === 'foods' ? (
                <button
                  type="button"
                  onClick={() => setMobileFiltersOpen(true)}
                  className="md:hidden inline-flex shrink-0 items-center gap-1.5 rounded-xl border border-slate-300 bg-white px-3.5 py-2.5 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                >
                  <SlidersHorizontal className="h-4 w-4" aria-hidden="true" />
                  Filters
                  {activeFilterChips.length > 0 ? (
                    <span className="rounded-full bg-brand-600 px-1.5 py-0.5 text-[10px] font-bold text-white">
                      {activeFilterChips.length}
                    </span>
                  ) : null}
                </button>
              ) : null}

              {tab === 'restaurants' ? (
                <select
                  aria-label="Sort restaurants"
                  value={restaurantSort}
                  onChange={(e) => updateParams({ sortBy: e.target.value })}
                  className="w-full rounded-xl border border-slate-300 bg-white px-3 py-2.5 text-sm focus:border-brand-500 focus:outline-none"
                >
                  <option value="recommended">Sort: Recommended</option>
                  <option value="relevance">Sort: Relevance</option>
                  <option value="rating">Sort: Rating High to Low</option>
                  <option value="prep_time">Sort: Fastest Delivery</option>
                  <option value="newest">Sort: Newly Added</option>
                  <option value="name">Sort: Name (A–Z)</option>
                </select>
              ) : (
                <select
                  aria-label="Sort dishes"
                  value={foodSort}
                  onChange={(e) => updateParams({ foodSort: e.target.value })}
                  className="w-full rounded-xl border border-slate-300 bg-white px-3 py-2.5 text-sm focus:border-brand-500 focus:outline-none"
                >
                  <option value="recommended">Sort: Popular &amp; Featured</option>
                  <option value="relevance">Sort: Relevance</option>
                  <option value="price_asc">Sort: Price Low to High</option>
                  <option value="price_desc">Sort: Price High to Low</option>
                  <option value="rating_desc">Sort: Rating High to Low</option>
                  <option value="prep_time">Sort: Fastest Delivery</option>
                  <option value="newest">Sort: Newly Added</option>
                </select>
              )}
            </div>
          ) : null}
        </div>

        {/* Tablet/Desktop Inline Filters (Foods tab only) */}
        {!isMobileApp && tab === 'foods' ? (
          <div className="hidden md:block pt-1">{renderFilterControls(false)}</div>
        ) : null}

        {/* Active Filter Indicator Chips */}
        {!isMobileApp && hasActiveFilters ? (
          <div className="flex flex-wrap items-center gap-2 border-t border-slate-100 pt-3">
            {activeFilterChips.map((chip) => (
              <button
                key={chip.key}
                type="button"
                onClick={chip.clear}
                className="inline-flex items-center gap-1 rounded-full border border-brand-200 bg-brand-50 px-2.5 py-1 text-[11px] font-semibold text-brand-700 hover:bg-brand-100"
              >
                <span>{chip.label}</span>
                <X className="h-3 w-3" aria-hidden="true" />
              </button>
            ))}
            <button
              type="button"
              onClick={clearAllFilters}
              className="inline-flex items-center gap-1 rounded-full border border-slate-200 px-3 py-1 text-[11px] font-semibold text-slate-600 hover:bg-slate-50 hover:text-slate-900"
            >
              <RotateCcw className="h-3 w-3" aria-hidden="true" />
              Clear All Filters
            </button>
          </div>
        ) : null}
      </div>

      {/* Mobile Bottom Sheet / Filter Drawer (disabled in mobile app mode) */}
      {!isMobileApp && mobileFiltersOpen && tab === 'foods' ? (
        <div
          className="fixed inset-0 z-50 flex items-end bg-slate-900/50 md:hidden"
          role="dialog"
          aria-modal="true"
          aria-label="Filter results"
        >
          <div className="w-full max-h-[85vh] overflow-y-auto rounded-t-3xl bg-white p-5 shadow-2xl space-y-4">
            <div className="flex items-center justify-between border-b border-slate-100 pb-3">
              <h2 className="text-base font-bold text-slate-900">Filter Results</h2>
              <button
                type="button"
                aria-label="Close filters"
                onClick={() => setMobileFiltersOpen(false)}
                className="rounded-full p-1.5 text-slate-500 hover:bg-slate-100"
              >
                <X className="h-5 w-5" aria-hidden="true" />
              </button>
            </div>
            {renderFilterControls(true)}
            <div className="flex gap-2 border-t border-slate-100 pt-3">
              <button
                type="button"
                onClick={clearAllFilters}
                className="flex-1 rounded-xl border border-slate-200 py-2.5 text-xs font-semibold text-slate-700 hover:bg-slate-50"
              >
                Clear All
              </button>
              <button
                type="button"
                onClick={() => setMobileFiltersOpen(false)}
                className="flex-1 rounded-xl bg-brand-600 py-2.5 text-xs font-semibold text-white hover:bg-brand-700"
              >
                Apply Filters
              </button>
            </div>
          </div>
        </div>
      ) : null}

      {/* Results */}
      {isLoading ? (
        <div className="grid grid-cols-1 gap-4 md:grid-cols-3" aria-label="Loading discovery results">
          {Array.from({ length: 3 }).map((_, i) => (
            <div key={i} className="h-60 animate-pulse rounded-3xl border border-slate-200 bg-white" />
          ))}
        </div>
      ) : tab === 'foods' ? (
        foods.length === 0 ? (
          <div className="rounded-3xl border border-dashed border-slate-300 bg-white p-10 text-center space-y-2">
            <UtensilsCrossed className="mx-auto h-9 w-9 text-slate-400" aria-hidden="true" />
            <p className="text-sm font-semibold text-slate-800">No matching dishes found</p>
            <p className="text-xs text-slate-500">
              {isMobileApp
                ? 'Try a different search term or browse all restaurants.'
                : 'Try adjusting your search keywords, price range, rating, or clearing active filters.'}
            </p>
            {!isMobileApp && hasActiveFilters ? (
              <button
                type="button"
                onClick={clearAllFilters}
                className="mt-2 rounded-xl bg-brand-600 px-4 py-2 text-xs font-semibold text-white hover:bg-brand-700"
              >
                Clear All Filters
              </button>
            ) : null}
          </div>
        ) : (
          <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
            {foods.map((food) => (
              <CustomerFoodCard
                key={food.id}
                food={food}
                onWishlistFeedback={(message, variant = 'success') =>
                  setWishlistNotice({ message, variant })
                }
              />
            ))}
          </div>
        )
      ) : restaurants.length === 0 ? (
        <div className="rounded-3xl border border-dashed border-slate-300 bg-white p-10 text-center space-y-2">
          <Store className="mx-auto h-9 w-9 text-slate-400" aria-hidden="true" />
          <p className="text-sm font-semibold text-slate-800">No matching restaurants found</p>
          <p className="text-xs text-slate-500">
            {isMobileApp
              ? 'Try searching for another restaurant or dish.'
              : 'Try loosening your rating, delivery time, or search filters to see more Chennai kitchens.'}
          </p>
          {!isMobileApp && hasActiveFilters ? (
            <button
              type="button"
              onClick={clearAllFilters}
              className="mt-2 rounded-xl bg-brand-600 px-4 py-2 text-xs font-semibold text-white hover:bg-brand-700"
            >
              Clear All Filters
            </button>
          ) : null}
        </div>
      ) : (
        <div className="grid grid-cols-1 gap-5 md:grid-cols-2 lg:grid-cols-3">
          {restaurants.map((r) => (
            <CustomerRestaurantCard key={r.id} restaurant={r} />
          ))}
        </div>
      )}

      {meta && meta.totalPages > 1 ? (
        <div className="flex flex-wrap items-center justify-between gap-2 text-xs text-slate-600">
          <span>
            Page {meta.page + 1} of {meta.totalPages} ({meta.totalElements} results)
          </span>
          <div className="flex gap-2">
            <button
              type="button"
              disabled={page === 0}
              onClick={() => updateParams({ page: String(Math.max(0, page - 1)) }, false)}
              className="rounded-xl border border-slate-200 bg-white px-3 py-1.5 font-semibold disabled:opacity-40"
            >
              Previous
            </button>
            <button
              type="button"
              disabled={page + 1 >= meta.totalPages}
              onClick={() => updateParams({ page: String(page + 1) }, false)}
              className="rounded-xl border border-slate-200 bg-white px-3 py-1.5 font-semibold disabled:opacity-40"
            >
              Next
            </button>
          </div>
        </div>
      ) : null}
    </div>
  );
}
