import { useCallback, useEffect, useState, type FormEvent } from 'react';
import {
  ArrowRight,
  Clock,
  Flame,
  MapPin,
  Sparkles,
  Store,
  Tag,
  UtensilsCrossed,
} from 'lucide-react';
import { motion } from 'motion/react';
import { Link, useNavigate } from 'react-router-dom';
import { CustomerFoodCard } from '../components/CustomerFoodCard';
import { CustomerRestaurantCard } from '../components/CustomerRestaurantCard';
import { FormAlert } from '../components/FormAlert';
import { SearchSuggestionsInput } from '../components/SearchSuggestionsInput';
import { useCustomer } from '../context/CustomerContext';
import { usePlatformConfig } from '../context/PlatformConfigContext';
import { discoveryService } from '../services/discoveryService';
import { orderService } from '../services/orderService';
import type { OrderSummaryView } from '../types/phase5';
import type { CustomerHomePayload } from '../types/restaurant';
import { parseApiError } from '../utils/errorParser';
import { formatInr } from '../utils/formatters';

export function CustomerHomePage() {
  const { defaultCity } = usePlatformConfig();
  const { isCustomer, addresses, selectedAddress, selectAddress } = useCustomer();
  const navigate = useNavigate();

  const [preferredArea, setPreferredArea] = useState<string>(() => {
    try {
      return localStorage.getItem('foodfly_browse_area') || '';
    } catch {
      return '';
    }
  });

  const [homeData, setHomeData] = useState<CustomerHomePayload | null>(null);
  const [recentOrders, setRecentOrders] = useState<OrderSummaryView[]>([]);
  const [searchQuery, setSearchQuery] = useState('');
  const [searchTarget, setSearchTarget] = useState<'restaurants' | 'foods'>('restaurants');
  const [isLoading, setIsLoading] = useState(true);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [wishlistNotice, setWishlistNotice] = useState<{
    message: string;
    variant: 'success' | 'error';
  } | null>(null);

  const loadHome = useCallback(async () => {
    setIsLoading(true);
    setErrorMsg(null);
    try {
      const res = await discoveryService.getHomeFeed();
      setHomeData(res.data);
    } catch (err) {
      setErrorMsg(parseApiError(err).message);
    } finally {
      setIsLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadHome();
  }, [loadHome]);

  useEffect(() => {
    if (!isCustomer || typeof orderService.listMyOrders !== 'function') {
      setRecentOrders([]);
      return;
    }
    orderService
      .listMyOrders()
      .then((res) => {
        if (res.success && Array.isArray(res.data)) {
          setRecentOrders(res.data.slice(0, 3));
        }
      })
      .catch(() => {
        setRecentOrders([]);
      });
  }, [isCustomer]);

  const handleSearchSubmit = (e: FormEvent) => {
    e.preventDefault();
    const params = new URLSearchParams();
    if (searchQuery.trim()) {
      params.set('search', searchQuery.trim());
    }
    if (searchTarget === 'foods') {
      params.set('tab', 'foods');
    }
    navigate(`/restaurants${params.toString() ? `?${params.toString()}` : ''}`);
  };

  const renderSectionEmpty = (title: string, subtitle: string) => (
    <div className="rounded-3xl border border-dashed border-slate-300 bg-white p-8 text-center">
      <Store className="mx-auto h-7 w-7 text-slate-400" aria-hidden="true" />
      <p className="mt-2 text-sm font-semibold text-slate-800">{title}</p>
      <p className="mt-1 text-xs text-slate-500">{subtitle}</p>
    </div>
  );

  return (
    <div className="space-y-8">
      {/* Hero & Search + Location Selector */}
      <motion.section
        initial={{ opacity: 0, y: 8 }}
        animate={{ opacity: 1, y: 0 }}
        transition={{ duration: 0.25 }}
        className="overflow-hidden rounded-3xl border border-brand-200/70 bg-gradient-to-br from-brand-50 via-white to-amber-50/40 p-6 shadow-card sm:p-8"
      >
        <div className="grid grid-cols-1 gap-6 lg:grid-cols-12 lg:items-center">
          <div className="lg:col-span-7 space-y-4">
            <div className="inline-flex items-center gap-2 rounded-full border border-brand-200 bg-white px-3 py-1 text-xs font-semibold text-brand-700 shadow-sm">
              <Sparkles className="h-3.5 w-3.5" aria-hidden="true" />
              Partner Kitchens {preferredArea ? `near ${preferredArea}` : 'Near You'}
            </div>
            <h1 className="text-2xl font-extrabold tracking-tight text-slate-900 sm:text-4xl">
              Order Fresh From Local Kitchens
            </h1>
            <p className="max-w-2xl text-sm text-slate-600">
              Browse local restaurants, live dish availability, and doorstep delivery with Cash on Delivery or online payment.
            </p>
            <div className="flex flex-wrap gap-2.5">
              <Link
                to="/restaurants"
                className="inline-flex items-center gap-1.5 rounded-xl bg-brand-600 px-4 py-2 text-xs font-semibold text-white shadow-sm hover:bg-brand-700"
              >
                Explore Restaurants
                <ArrowRight className="h-3.5 w-3.5" aria-hidden="true" />
              </Link>
              <Link
                to="/restaurants?tab=foods&discountedOnly=true"
                className="inline-flex items-center gap-1.5 rounded-xl border border-slate-200 bg-white px-4 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
              >
                View Offers
              </Link>
            </div>

            {/* Search Bar */}
            <form onSubmit={handleSearchSubmit} className="space-y-2.5 pt-1">
              <div className="flex flex-col gap-2 sm:flex-row">
                <div className="flex-1">
                  <SearchSuggestionsInput
                    ariaLabel="Search restaurants and food"
                    value={searchQuery}
                    onChange={setSearchQuery}
                    placeholder="Search restaurants, Biryani, Filter Coffee, Adyar..."
                    inputClassName="rounded-2xl shadow-sm"
                  />
                </div>
                <button
                  type="submit"
                  className="inline-flex items-center justify-center gap-2 rounded-2xl bg-brand-600 px-5 py-2.5 text-sm font-semibold text-white shadow-sm transition hover:bg-brand-700"
                >
                  Search
                  <ArrowRight className="h-4 w-4" aria-hidden="true" />
                </button>
              </div>
              <div className="flex flex-wrap items-center gap-2 text-xs">
                <span className="font-medium text-slate-500">Search in:</span>
                <button
                  type="button"
                  onClick={() => setSearchTarget('restaurants')}
                  className={`rounded-full px-3 py-1 font-semibold transition ${
                    searchTarget === 'restaurants'
                      ? 'bg-brand-600 text-white'
                      : 'bg-white text-slate-700 border border-slate-200 hover:bg-slate-50'
                  }`}
                >
                  Restaurants
                </button>
                <button
                  type="button"
                  onClick={() => setSearchTarget('foods')}
                  className={`rounded-full px-3 py-1 font-semibold transition ${
                    searchTarget === 'foods'
                      ? 'bg-brand-600 text-white'
                      : 'bg-white text-slate-700 border border-slate-200 hover:bg-slate-50'
                  }`}
                >
                  Food &amp; Dishes
                </button>
              </div>
            </form>
          </div>

          {/* Location / Saved Delivery Address Selector */}
          <div className="lg:col-span-5 rounded-3xl border border-slate-200/90 bg-white p-5 shadow-card space-y-3">
            <div className="flex items-center justify-between gap-2">
              <div className="flex items-center gap-2 text-xs font-bold uppercase tracking-wider text-brand-600">
                <MapPin className="h-4 w-4" aria-hidden="true" />
                Delivery Location
              </div>
              <span className="rounded-full bg-surface-muted px-2.5 py-0.5 text-[11px] font-semibold text-slate-600">
                {selectedAddress ? selectedAddress.city : preferredArea || 'All Areas'}
              </span>
            </div>

            {isCustomer ? (
              addresses.length > 0 ? (
                <div className="space-y-2.5">
                  <label htmlFor="home-address-selector" className="block text-xs font-semibold text-slate-700">
                    Active Delivery Address
                  </label>
                  <select
                    id="home-address-selector"
                    value={selectedAddress?.id ?? ''}
                    onChange={(e) => selectAddress(Number(e.target.value) || null)}
                    className="w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-500/20"
                  >
                    {addresses.map((addr) => (
                      <option key={addr.id} value={addr.id}>
                        {addr.addressType} — {addr.buildingDetails}, {addr.area}
                        {addr.defaultAddress ? ' (Default)' : ''}
                      </option>
                    ))}
                  </select>
                  {selectedAddress ? (
                    <p className="text-xs text-slate-600">
                      Delivering to <span className="font-semibold text-slate-900">{selectedAddress.recipientName}</span>:{' '}
                      {selectedAddress.buildingDetails}, {selectedAddress.street}, {selectedAddress.area},{' '}
                      {selectedAddress.city} &ndash; {selectedAddress.postalCode}
                    </p>
                  ) : null}
                  <Link
                    to="/customer/addresses"
                    className="inline-flex items-center gap-1 text-xs font-semibold text-brand-600 hover:underline"
                  >
                    Manage saved addresses
                    <ArrowRight className="h-3.5 w-3.5" aria-hidden="true" />
                  </Link>
                </div>
              ) : (
                <div className="space-y-2.5">
                  <p className="text-xs text-slate-600">
                    No saved delivery addresses yet. Add your delivery address anytime before checkout.
                  </p>
                  <Link
                    to="/customer/addresses"
                    className="inline-flex items-center gap-1.5 rounded-xl bg-brand-600 px-3.5 py-2 text-xs font-semibold text-white hover:bg-brand-700"
                  >
                    Add Delivery Address
                    <ArrowRight className="h-3.5 w-3.5" aria-hidden="true" />
                  </Link>
                </div>
              )
            ) : (
              <div className="space-y-2.5">
                <label htmlFor="guest-area-input" className="block text-xs font-semibold text-slate-700">
                  Browse by Area / City (Optional)
                </label>
                <div className="flex gap-2">
                  <input
                    id="guest-area-input"
                    type="text"
                    value={preferredArea}
                    onChange={(e) => {
                      const val = e.target.value;
                      setPreferredArea(val);
                      try {
                        localStorage.setItem('foodfly_browse_area', val);
                      } catch {
                        // Ignore storage errors
                      }
                    }}
                    placeholder={`e.g. Adyar, ${defaultCity}`}
                    className="w-full rounded-xl border border-slate-300 bg-white px-3 py-1.5 text-xs focus:border-brand-500 focus:outline-none"
                  />
                </div>
                <p className="text-xs text-slate-600">
                  Browse all restaurants and dishes freely. Sign in when ready to save delivery addresses and place orders.
                </p>
                <div className="flex flex-wrap gap-2">
                  <Link
                    to="/login"
                    className="rounded-xl bg-brand-600 px-3.5 py-2 text-xs font-semibold text-white hover:bg-brand-700"
                  >
                    Customer Login
                  </Link>
                  <Link
                    to="/restaurants"
                    className="rounded-xl border border-slate-200 px-3.5 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                  >
                    Browse All Kitchens
                  </Link>
                </div>
              </div>
            )}
          </div>
        </div>
      </motion.section>

      {wishlistNotice ? (
        <FormAlert variant={wishlistNotice.variant} message={wishlistNotice.message} />
      ) : null}

      {errorMsg ? (
        <div className="space-y-2">
          <FormAlert variant="error" message={errorMsg} />
          <button
            type="button"
            onClick={() => void loadHome()}
            className="rounded-xl border border-slate-200 bg-white px-4 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
          >
            Retry Loading Home Feed
          </button>
        </div>
      ) : null}

      {isLoading ? (
        <div className="space-y-6" aria-label="Loading customer homepage">
          <div className="h-24 animate-pulse rounded-3xl border border-slate-200 bg-white" />
          <div className="grid grid-cols-1 gap-4 md:grid-cols-3">
            {Array.from({ length: 3 }).map((_, i) => (
              <div key={i} className="h-64 animate-pulse rounded-3xl border border-slate-200 bg-white" />
            ))}
          </div>
        </div>
      ) : homeData ? (
        <div className="space-y-8 sm:space-y-10">
          {/* Promotional Banners */}
          <section className="grid grid-cols-1 gap-3 sm:grid-cols-2">
            <Link
              to="/restaurants?tab=foods&discountedOnly=true"
              className="group relative overflow-hidden rounded-3xl bg-gradient-to-r from-orange-500 via-brand-600 to-red-600 p-5 text-white shadow-card transition hover:opacity-95"
            >
              <p className="text-[11px] font-bold uppercase tracking-wider text-orange-100">
                Limited-Time Deals
              </p>
              <h2 className="mt-1 text-lg font-extrabold">Fresh Kitchen Offers &amp; Combos</h2>
              <p className="mt-1 text-xs text-orange-50">
                Save on discounted dishes across top local kitchens.
              </p>
              <span className="mt-3 inline-flex items-center gap-1 rounded-full bg-white/20 px-3 py-1 text-xs font-semibold">
                Explore Offers
                <ArrowRight className="h-3.5 w-3.5" aria-hidden="true" />
              </span>
            </Link>
            <Link
              to={isCustomer ? '/customer/rewards' : '/restaurants'}
              className="group relative overflow-hidden rounded-3xl border border-amber-200 bg-gradient-to-r from-amber-50 to-orange-50 p-5 text-slate-900 shadow-card transition hover:border-brand-300"
            >
              <p className="text-[11px] font-bold uppercase tracking-wider text-brand-700">
                {isCustomer ? 'FoodFly Rewards' : 'Fast Doorstep Delivery'}
              </p>
              <h2 className="mt-1 text-lg font-extrabold">
                {isCustomer ? 'Earn & Redeem Reward Points' : 'Cash on Delivery & Live Tracking'}
              </h2>
              <p className="mt-1 text-xs text-slate-600">
                {isCustomer
                  ? 'Collect points on every completed order and redeem at checkout.'
                  : 'Order in seconds with live kitchen status and doorstep COD.'}
              </p>
              <span className="mt-3 inline-flex items-center gap-1 rounded-full bg-brand-600 px-3 py-1 text-xs font-semibold text-white">
                {isCustomer ? 'View Rewards' : 'Browse Kitchens'}
                <ArrowRight className="h-3.5 w-3.5" aria-hidden="true" />
              </span>
            </Link>
          </section>

          {/* Cuisines / Food Categories */}
          <section className="space-y-3">
            <div className="flex items-center justify-between gap-2">
              <div className="flex items-center gap-2">
                <UtensilsCrossed className="h-4 w-4 text-brand-600" aria-hidden="true" />
                <h2 className="text-lg font-bold text-slate-900">Explore Cuisines</h2>
              </div>
              <Link to="/restaurants" className="text-xs font-semibold text-brand-600 hover:underline">
                View all restaurants
              </Link>
            </div>
            {homeData.cuisines.length === 0 ? (
              renderSectionEmpty(
                'No cuisines available yet',
                'Cuisine categories appear here once partner restaurants are approved and active.'
              )
            ) : (
              <div className="flex overflow-x-auto gap-2.5 pb-1 sm:flex-wrap sm:overflow-visible">
                {homeData.cuisines.map((c) => (
                  <Link
                    key={c.name}
                    to={`/restaurants?cuisine=${encodeURIComponent(c.name)}`}
                    className="inline-flex shrink-0 min-h-[44px] items-center gap-2 rounded-2xl border border-slate-200 bg-white px-4 py-2 text-xs font-semibold text-slate-800 shadow-sm transition hover:border-brand-300 hover:bg-brand-50 hover:text-brand-700"
                  >
                    <span>{c.name}</span>
                    <span className="rounded-full bg-surface-muted px-2 py-0.5 text-[10px] font-bold text-slate-600">
                      {c.restaurantCount}
                    </span>
                  </Link>
                ))}
              </div>
            )}
          </section>

          {/* Recently Ordered (Authenticated Customer) */}
          {isCustomer && recentOrders.length > 0 ? (
            <section className="space-y-3">
              <div className="flex items-center justify-between gap-2">
                <h2 className="text-lg font-bold text-slate-900">Recently Ordered</h2>
                <Link
                  to="/customer/orders"
                  className="inline-flex items-center gap-1 text-xs font-semibold text-brand-600 hover:underline"
                >
                  All Orders
                  <ArrowRight className="h-3.5 w-3.5" aria-hidden="true" />
                </Link>
              </div>
              <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
                {recentOrders.map((ord) => (
                  <Link
                    key={ord.id}
                    to={`/customer/orders/${ord.id}`}
                    className="rounded-2xl border border-slate-200/90 bg-white p-4 shadow-sm transition hover:border-brand-300"
                  >
                    <div className="flex items-center justify-between gap-2">
                      <span className="text-xs font-bold text-slate-900 truncate">
                        {ord.restaurantName}
                      </span>
                      <span className="rounded-full bg-brand-50 px-2 py-0.5 text-[10px] font-bold text-brand-700">
                        {ord.orderStatus}
                      </span>
                    </div>
                    <p className="mt-1 text-[11px] text-slate-500">
                      #{ord.orderNumber} &middot; {ord.itemCount} item(s)
                    </p>
                    <p className="mt-2 font-mono text-xs font-bold text-slate-900">
                      {formatInr(ord.totalAmount)}
                    </p>
                  </Link>
                ))}
              </div>
            </section>
          ) : null}

          {/* Featured Restaurants */}
          <section className="space-y-3">
            <div className="flex items-center justify-between gap-2">
              <div>
                <h2 className="text-lg font-bold text-slate-900">Featured Restaurants</h2>
                <p className="text-xs text-slate-500">Top approved partner kitchens serving in Chennai</p>
              </div>
              <Link
                to="/restaurants"
                className="inline-flex items-center gap-1 text-xs font-semibold text-brand-600 hover:underline"
              >
                Explore all
                <ArrowRight className="h-3.5 w-3.5" aria-hidden="true" />
              </Link>
            </div>
            {homeData.featuredRestaurants.length === 0 ? (
              renderSectionEmpty(
                'No featured restaurants right now',
                'Approved and active partner restaurants will appear here automatically.'
              )
            ) : (
              <div className="grid grid-cols-1 gap-5 md:grid-cols-2 lg:grid-cols-3">
                {homeData.featuredRestaurants.map((r) => (
                  <CustomerRestaurantCard key={r.id} restaurant={r} />
                ))}
              </div>
            )}
          </section>

          {/* Deals & Discounts */}
          <section className="space-y-3">
            <div className="flex items-center justify-between gap-2">
              <div className="flex items-center gap-2">
                <Tag className="h-4 w-4 text-brand-600" aria-hidden="true" />
                <div>
                  <h2 className="text-lg font-bold text-slate-900">Offers &amp; Discounted Dishes</h2>
                  <p className="text-xs text-slate-500">Live kitchen discounts verified from restaurant menus</p>
                </div>
              </div>
              <Link
                to="/restaurants?tab=foods&discountedOnly=true"
                className="inline-flex items-center gap-1 text-xs font-semibold text-brand-600 hover:underline"
              >
                View all deals
                <ArrowRight className="h-3.5 w-3.5" aria-hidden="true" />
              </Link>
            </div>
            {homeData.discountedFoods.length === 0 ? (
              renderSectionEmpty(
                'No active dish discounts currently',
                'Promotional menu pricing added by restaurants appears here automatically.'
              )
            ) : (
              <div className="flex overflow-x-auto snap-x snap-mandatory gap-3 pb-2 -mx-3.5 px-3.5 sm:mx-0 sm:px-0 sm:grid sm:grid-cols-2 sm:gap-4 sm:overflow-visible">
                {homeData.discountedFoods.map((food) => (
                  <CustomerFoodCard
                    key={food.id}
                    food={food}
                    variant="carousel"
                    onWishlistFeedback={(message, variant = 'success') =>
                      setWishlistNotice({ message, variant })
                    }
                  />
                ))}
              </div>
            )}
          </section>

          {/* Best Sellers */}
          {(() => {
            const seen = new Set<number>();
            const bestSellers = [...homeData.popularFoods, ...homeData.discountedFoods].filter((f) => {
              if (!f.bestseller || seen.has(f.id)) return false;
              seen.add(f.id);
              return true;
            });
            if (bestSellers.length === 0) return null;
            return (
              <section className="space-y-3">
                <div className="flex items-center justify-between gap-2">
                  <div className="flex items-center gap-2">
                    <Sparkles className="h-4 w-4 text-amber-500" aria-hidden="true" />
                    <div>
                      <h2 className="text-lg font-bold text-slate-900">Best Sellers</h2>
                      <p className="text-xs text-slate-500">Top-ordered dishes across partner kitchens</p>
                    </div>
                  </div>
                  <Link
                    to="/restaurants?tab=foods"
                    className="inline-flex items-center gap-1 text-xs font-semibold text-brand-600 hover:underline"
                  >
                    See all
                    <ArrowRight className="h-3.5 w-3.5" aria-hidden="true" />
                  </Link>
                </div>
                <div className="flex overflow-x-auto snap-x snap-mandatory gap-3 pb-2 -mx-3.5 px-3.5 sm:mx-0 sm:px-0 sm:grid sm:grid-cols-2 sm:gap-4 sm:overflow-visible">
                  {bestSellers.map((food) => (
                    <CustomerFoodCard
                      key={`best-${food.id}`}
                      food={food}
                      variant="carousel"
                      onWishlistFeedback={(message, variant = 'success') =>
                        setWishlistNotice({ message, variant })
                      }
                    />
                  ))}
                </div>
              </section>
            );
          })()}

          {/* Recommended */}
          {(() => {
            const seen = new Set<number>();
            const recommended = [...homeData.popularFoods, ...homeData.discountedFoods].filter((f) => {
              if (!f.featured || seen.has(f.id)) return false;
              seen.add(f.id);
              return true;
            });
            if (recommended.length === 0) return null;
            return (
              <section className="space-y-3">
                <div className="flex items-center justify-between gap-2">
                  <div className="flex items-center gap-2">
                    <UtensilsCrossed className="h-4 w-4 text-brand-600" aria-hidden="true" />
                    <div>
                      <h2 className="text-lg font-bold text-slate-900">Recommended for You</h2>
                      <p className="text-xs text-slate-500">Chef highlights and fresh kitchen picks</p>
                    </div>
                  </div>
                  <Link
                    to="/restaurants?tab=foods"
                    className="inline-flex items-center gap-1 text-xs font-semibold text-brand-600 hover:underline"
                  >
                    Explore
                    <ArrowRight className="h-3.5 w-3.5" aria-hidden="true" />
                  </Link>
                </div>
                <div className="flex overflow-x-auto snap-x snap-mandatory gap-3 pb-2 -mx-3.5 px-3.5 sm:mx-0 sm:px-0 sm:grid sm:grid-cols-2 sm:gap-4 sm:overflow-visible">
                  {recommended.map((food) => (
                    <CustomerFoodCard
                      key={`rec-${food.id}`}
                      food={food}
                      variant="carousel"
                      onWishlistFeedback={(message, variant = 'success') =>
                        setWishlistNotice({ message, variant })
                      }
                    />
                  ))}
                </div>
              </section>
            );
          })()}

          {/* Popular Dishes */}
          <section className="space-y-3">
            <div className="flex items-center justify-between gap-2">
              <div className="flex items-center gap-2">
                <Flame className="h-4 w-4 text-brand-600" aria-hidden="true" />
                <div>
                  <h2 className="text-lg font-bold text-slate-900">Popular Food Right Now</h2>
                  <p className="text-xs text-slate-500">Available in-stock dishes ready for customization</p>
                </div>
              </div>
              <Link
                to="/restaurants?tab=foods"
                className="inline-flex items-center gap-1 text-xs font-semibold text-brand-600 hover:underline"
              >
                Search all dishes
                <ArrowRight className="h-3.5 w-3.5" aria-hidden="true" />
              </Link>
            </div>
            {homeData.popularFoods.length === 0 ? (
              renderSectionEmpty(
                'No available dishes listed yet',
                'Dishes with active stock and approved kitchens will appear here.'
              )
            ) : (
              <div className="flex overflow-x-auto snap-x snap-mandatory gap-3 pb-2 -mx-3.5 px-3.5 sm:mx-0 sm:px-0 sm:grid sm:grid-cols-2 sm:gap-4 sm:overflow-visible">
                {homeData.popularFoods.map((food) => (
                  <CustomerFoodCard
                    key={food.id}
                    food={food}
                    variant="carousel"
                    onWishlistFeedback={(message, variant = 'success') =>
                      setWishlistNotice({ message, variant })
                    }
                  />
                ))}
              </div>
            )}
          </section>

          {/* Newly Added Restaurants */}
          <section className="space-y-3">
            <div className="flex items-center justify-between gap-2">
              <div className="flex items-center gap-2">
                <Clock className="h-4 w-4 text-brand-600" aria-hidden="true" />
                <div>
                  <h2 className="text-lg font-bold text-slate-900">Newly Added on FoodFly</h2>
                  <p className="text-xs text-slate-500">Freshly approved partner kitchens across Chennai</p>
                </div>
              </div>
              <Link
                to="/restaurants?sortBy=newest"
                className="inline-flex items-center gap-1 text-xs font-semibold text-brand-600 hover:underline"
              >
                Sort by newest
                <ArrowRight className="h-3.5 w-3.5" aria-hidden="true" />
              </Link>
            </div>
            {homeData.newlyAddedRestaurants.length === 0 ? (
              renderSectionEmpty(
                'No newly added restaurants yet',
                'Newly approved restaurants will be highlighted here.'
              )
            ) : (
              <div className="grid grid-cols-1 gap-5 md:grid-cols-2 lg:grid-cols-3">
                {homeData.newlyAddedRestaurants.map((r) => (
                  <CustomerRestaurantCard key={r.id} restaurant={r} />
                ))}
              </div>
            )}
          </section>

          {/* How FoodFly Works & Why Choose FoodFly */}
          <section id="how-it-works" className="grid grid-cols-1 gap-6 lg:grid-cols-2">
            <div className="rounded-3xl border border-slate-200/90 bg-white p-6 shadow-card space-y-4">
              <h2 className="text-lg font-bold text-slate-900">How FoodFly Works</h2>
              <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
                <div className="rounded-2xl bg-surface-muted p-4 space-y-1">
                  <span className="text-xs font-bold text-brand-600">01. Choose</span>
                  <p className="text-sm font-semibold text-slate-900">Pick a Kitchen</p>
                  <p className="text-xs text-slate-600">Browse verified Chennai menus and customize dishes.</p>
                </div>
                <div className="rounded-2xl bg-surface-muted p-4 space-y-1">
                  <span className="text-xs font-bold text-brand-600">02. Order</span>
                  <p className="text-sm font-semibold text-slate-900">Cash on Delivery</p>
                  <p className="text-xs text-slate-600">Confirm your address and place your order in seconds.</p>
                </div>
                <div className="rounded-2xl bg-surface-muted p-4 space-y-1">
                  <span className="text-xs font-bold text-brand-600">03. Track</span>
                  <p className="text-sm font-semibold text-slate-900">Live Delivery</p>
                  <p className="text-xs text-slate-600">Follow kitchen prep and rider updates to your door.</p>
                </div>
              </div>
            </div>

            <div className="rounded-3xl border border-slate-200/90 bg-white p-6 shadow-card space-y-4">
              <h2 className="text-lg font-bold text-slate-900">Why Choose FoodFly</h2>
              <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
                <div className="rounded-2xl border border-slate-100 p-4 space-y-1">
                  <p className="text-sm font-semibold text-slate-900">Verified Kitchens</p>
                  <p className="text-xs text-slate-600">Every restaurant is admin-approved with live stock checks.</p>
                </div>
                <div className="rounded-2xl border border-slate-100 p-4 space-y-1">
                  <p className="text-sm font-semibold text-slate-900">Transparent Bills</p>
                  <p className="text-xs text-slate-600">Server-verified prices, coupons, taxes, and delivery fees.</p>
                </div>
                <div className="rounded-2xl border border-slate-100 p-4 space-y-1">
                  <p className="text-sm font-semibold text-slate-900">Pay at Doorstep</p>
                  <p className="text-xs text-slate-600">Reliable Cash on Delivery with rider collection confirmation.</p>
                </div>
              </div>
            </div>
          </section>
        </div>
      ) : null}
    </div>
  );
}
