import { useState } from 'react';
import { ArrowRight, Clock, Leaf, MapPin, Star, Store } from 'lucide-react';
import { Link } from 'react-router-dom';
import { usePlatformConfig } from '../context/PlatformConfigContext';
import type { RestaurantItem } from '../types/restaurant';
import { formatInr, resolveMediaUrl } from '../utils/formatters';

interface CustomerRestaurantCardProps {
  restaurant: RestaurantItem;
}

export function CustomerRestaurantCard({ restaurant }: CustomerRestaurantCardProps) {
  const { apiBaseUrl } = usePlatformConfig();
  const [imgBroken, setImgBroken] = useState(false);
  const [logoBroken, setLogoBroken] = useState(false);
  const coverUrl = resolveMediaUrl(restaurant.coverImageUrl || restaurant.logoUrl, apiBaseUrl);
  const logoUrl = resolveMediaUrl(restaurant.logoUrl, apiBaseUrl);

  const isPureVeg = restaurant.cuisineCategories.some(
    (c) => c.trim().toLowerCase() === 'pure veg'
  );

  return (
    <Link
      to={`/restaurants/${restaurant.id}`}
      className="group flex flex-col overflow-hidden rounded-3xl border border-slate-200/90 bg-white shadow-card transition hover:-translate-y-0.5 hover:border-brand-300"
    >
      <div className="relative h-44 w-full shrink-0 overflow-hidden bg-surface-muted">
        {coverUrl && !imgBroken ? (
          <img
            src={coverUrl}
            alt={restaurant.name}
            loading="lazy"
            decoding="async"
            onError={() => setImgBroken(true)}
            className="h-full w-full object-cover transition duration-300 group-hover:scale-105"
          />
        ) : (
          <div className="flex h-full flex-col items-center justify-center gap-1 bg-gradient-to-br from-brand-50 to-surface-muted text-brand-500/60">
            <Store className="h-10 w-10" aria-hidden="true" />
            <span className="text-[11px] font-semibold text-slate-500">{restaurant.locality}</span>
          </div>
        )}

        <span
          className={`absolute right-3 top-3 rounded-full px-2.5 py-0.5 text-[11px] font-semibold shadow-sm ${
            restaurant.open ? 'bg-emerald-600 text-white' : 'bg-slate-800 text-white'
          }`}
        >
          {restaurant.open ? 'Open Now' : 'Closed'}
        </span>

        {restaurant.ratingAvg > 0 ? (
          <span className="absolute left-3 top-3 inline-flex items-center gap-1 rounded-full bg-white/95 px-2.5 py-0.5 text-[11px] font-bold text-slate-800 shadow-sm">
            <Star className="h-3 w-3 fill-amber-400 text-amber-500" aria-hidden="true" />
            {restaurant.ratingAvg.toFixed(1)}
          </span>
        ) : null}

        {logoUrl && !logoBroken ? (
          <img
            src={logoUrl}
            alt={`${restaurant.name} logo`}
            loading="lazy"
            decoding="async"
            onError={() => setLogoBroken(true)}
            className="absolute bottom-2.5 left-3 h-11 w-11 rounded-2xl border-2 border-white bg-white object-cover shadow-md"
          />
        ) : null}
      </div>

      <div className="flex flex-1 flex-col justify-between p-5 space-y-3">
        <div className="space-y-1.5">
          <div className="flex items-start justify-between gap-2">
            <h3 className="text-lg font-bold text-slate-900 line-clamp-1 group-hover:text-brand-600">
              {restaurant.name}
            </h3>
            <span
              className={`inline-flex shrink-0 items-center gap-1 rounded-full border px-2 py-0.5 text-[10px] font-bold ${
                isPureVeg
                  ? 'border-emerald-200 bg-emerald-50 text-emerald-700'
                  : 'border-rose-200 bg-rose-50 text-rose-700'
              }`}
            >
              {isPureVeg ? <Leaf className="h-3 w-3" aria-hidden="true" /> : null}
              {isPureVeg ? 'Pure Veg' : 'Non-Veg & Veg'}
            </span>
          </div>
          <p className="text-xs font-medium text-slate-500 line-clamp-1">
            {restaurant.cuisineCategories.join(' • ')}
          </p>
        </div>

        <div className="space-y-2 border-t border-slate-100 pt-3 text-xs text-slate-600">
          <div className="flex items-center justify-between gap-2">
            <span className="inline-flex items-center gap-1 truncate">
              <MapPin className="h-3.5 w-3.5 shrink-0 text-brand-600" aria-hidden="true" />
              <span className="truncate">{restaurant.locality}, {restaurant.city}</span>
            </span>
            <span className="inline-flex shrink-0 items-center gap-1 font-medium text-slate-700">
              <Clock className="h-3.5 w-3.5 text-slate-400" aria-hidden="true" />
              {restaurant.estimatedPrepMinutes} mins
            </span>
          </div>
          <div className="flex items-center justify-between text-[11px] text-slate-500">
            <span>Min order: {formatInr(restaurant.minimumOrderAmount)}</span>
            <span className="inline-flex items-center gap-1 font-semibold text-brand-600 group-hover:underline">
              View Menu
              <ArrowRight className="h-3 w-3" aria-hidden="true" />
            </span>
          </div>
        </div>
      </div>
    </Link>
  );
}
