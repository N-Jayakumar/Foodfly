import { useEffect, useRef, useState } from 'react';
import { Search, Star, Store, UtensilsCrossed, X } from 'lucide-react';
import { useNavigate } from 'react-router-dom';
import { discoveryService } from '../services/discoveryService';
import type { SearchSuggestionsPayload } from '../types/restaurant';
import { formatInr } from '../utils/formatters';

interface SearchSuggestionsInputProps {
  value: string;
  onChange: (value: string) => void;
  onClear?: () => void;
  placeholder: string;
  ariaLabel: string;
  inputClassName?: string;
}

export function SearchSuggestionsInput({
  value,
  onChange,
  onClear,
  placeholder,
  ariaLabel,
  inputClassName = '',
}: SearchSuggestionsInputProps) {
  const navigate = useNavigate();
  const containerRef = useRef<HTMLDivElement>(null);
  const [suggestions, setSuggestions] = useState<SearchSuggestionsPayload | null>(null);
  const [open, setOpen] = useState(false);
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    const handleOutside = (event: MouseEvent) => {
      if (containerRef.current && !containerRef.current.contains(event.target as Node)) {
        setOpen(false);
      }
    };
    document.addEventListener('mousedown', handleOutside);
    return () => document.removeEventListener('mousedown', handleOutside);
  }, []);

  useEffect(() => {
    const trimmed = value.trim();
    if (trimmed.length < 2) {
      setSuggestions(null);
      setOpen(false);
      return;
    }

    const timer = window.setTimeout(async () => {
      setLoading(true);
      try {
        const res = await discoveryService.getSuggestions(trimmed, 5);
        setSuggestions(res.data);
        setOpen(true);
      } catch {
        setSuggestions(null);
      } finally {
        setLoading(false);
      }
    }, 250);

    return () => window.clearTimeout(timer);
  }, [value]);

  const hasResults =
    Boolean(suggestions) &&
    ((suggestions?.foods.length ?? 0) > 0 || (suggestions?.restaurants.length ?? 0) > 0);

  return (
    <div ref={containerRef} className="relative w-full">
      <Search
        className="pointer-events-none absolute left-3.5 top-1/2 h-4 w-4 -translate-y-1/2 text-slate-400"
        aria-hidden="true"
      />
      <input
        type="text"
        aria-label={ariaLabel}
        value={value}
        onChange={(e) => onChange(e.target.value)}
        onFocus={() => {
          if (value.trim().length >= 2 && suggestions) {
            setOpen(true);
          }
        }}
        onKeyDown={(e) => {
          if (e.key === 'Escape') {
            setOpen(false);
          }
        }}
        placeholder={placeholder}
        className={`w-full rounded-xl border border-slate-300 bg-white pl-10 pr-9 py-2.5 text-sm focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-500/20 ${inputClassName}`}
      />
      {value ? (
        <button
          type="button"
          aria-label="Clear search"
          onClick={() => {
            onChange('');
            onClear?.();
            setSuggestions(null);
            setOpen(false);
          }}
          className="absolute right-2.5 top-1/2 -translate-y-1/2 rounded-full p-1 text-slate-400 hover:bg-slate-100 hover:text-slate-700"
        >
          <X className="h-3.5 w-3.5" aria-hidden="true" />
        </button>
      ) : null}

      {open && (loading || hasResults || (suggestions && !hasResults)) ? (
        <div
          role="listbox"
          aria-label="Search suggestions"
          className="absolute left-0 right-0 top-full z-40 mt-1.5 max-h-80 overflow-y-auto rounded-2xl border border-slate-200 bg-white p-2 shadow-xl"
        >
          {loading ? (
            <p className="px-3 py-2 text-xs text-slate-500">Searching Chennai kitchens...</p>
          ) : !hasResults ? (
            <p className="px-3 py-2 text-xs text-slate-500">
              No quick matches for &ldquo;{value.trim()}&rdquo;. Press Enter or browse all results.
            </p>
          ) : (
            <div className="space-y-2">
              {suggestions?.foods.length ? (
                <div>
                  <p className="px-2.5 py-1 text-[10px] font-bold uppercase tracking-wider text-slate-400">
                    Dishes
                  </p>
                  {suggestions.foods.map((food) => (
                    <button
                      key={`food-${food.id}`}
                      type="button"
                      onClick={() => {
                        setOpen(false);
                        navigate(`/customer/foods/${food.id}`);
                      }}
                      className="flex w-full items-center justify-between gap-2.5 rounded-xl px-2.5 py-2 text-left transition hover:bg-slate-50"
                    >
                      <div className="flex min-w-0 items-center gap-2.5">
                        {food.imageUrl ? (
                          <img
                            src={food.imageUrl}
                            alt={food.name}
                            className="h-9 w-9 shrink-0 rounded-lg object-cover"
                          />
                        ) : (
                          <div className="flex h-9 w-9 shrink-0 items-center justify-center rounded-lg bg-brand-50 text-brand-600">
                            <UtensilsCrossed className="h-4 w-4" aria-hidden="true" />
                          </div>
                        )}
                        <div className="min-w-0">
                          <p className="truncate text-xs font-semibold text-slate-900">
                            {food.name}
                          </p>
                          <p className="truncate text-[11px] text-slate-500">
                            {food.restaurantName} • {food.dietaryType}
                          </p>
                        </div>
                      </div>
                      <span className="shrink-0 text-xs font-bold text-slate-800">
                        {formatInr(food.effectivePrice)}
                      </span>
                    </button>
                  ))}
                </div>
              ) : null}

              {suggestions?.restaurants.length ? (
                <div>
                  <p className="px-2.5 py-1 text-[10px] font-bold uppercase tracking-wider text-slate-400">
                    Restaurants
                  </p>
                  {suggestions.restaurants.map((rest) => (
                    <button
                      key={`rest-${rest.id}`}
                      type="button"
                      onClick={() => {
                        setOpen(false);
                        navigate(`/restaurants/${rest.id}`);
                      }}
                      className="flex w-full items-center justify-between gap-2.5 rounded-xl px-2.5 py-2 text-left transition hover:bg-slate-50"
                    >
                      <div className="flex min-w-0 items-center gap-2.5">
                        {rest.logoUrl ? (
                          <img
                            src={rest.logoUrl}
                            alt={rest.name}
                            className="h-9 w-9 shrink-0 rounded-lg object-cover"
                          />
                        ) : (
                          <div className="flex h-9 w-9 shrink-0 items-center justify-center rounded-lg bg-slate-100 text-slate-600">
                            <Store className="h-4 w-4" aria-hidden="true" />
                          </div>
                        )}
                        <div className="min-w-0">
                          <p className="truncate text-xs font-semibold text-slate-900">
                            {rest.name}
                          </p>
                          <p className="truncate text-[11px] text-slate-500">
                            {rest.locality} • {rest.estimatedPrepMinutes} mins
                          </p>
                        </div>
                      </div>
                      <div className="flex shrink-0 items-center gap-1.5">
                        <span className="inline-flex items-center gap-0.5 rounded-full bg-emerald-50 px-2 py-0.5 text-[11px] font-semibold text-emerald-700">
                          <Star className="h-3 w-3 fill-emerald-500 text-emerald-500" aria-hidden="true" />
                          {Number(rest.ratingAvg || 0).toFixed(1)}
                        </span>
                        <span
                          className={`text-[10px] font-semibold ${
                            rest.open ? 'text-emerald-600' : 'text-slate-400'
                          }`}
                        >
                          {rest.open ? 'Open' : 'Closed'}
                        </span>
                      </div>
                    </button>
                  ))}
                </div>
              ) : null}
            </div>
          )}
        </div>
      ) : null}
    </div>
  );
}
