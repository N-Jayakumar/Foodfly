import { useCallback, useEffect, useState } from 'react';
import { Edit3, Plus, Search, Sliders, Trash2 } from 'lucide-react';
import { Link, useParams } from 'react-router-dom';
import { FormAlert } from '../components/FormAlert';
import { OwnerRestaurantSubnav } from '../components/OwnerRestaurantSubnav';
import { DietaryBadge } from '../components/RestaurantBadges';
import { usePlatformConfig } from '../context/PlatformConfigContext';
import { restaurantOwnerService } from '../services/restaurantOwnerService';
import type { DietaryType, FoodCategoryItem, FoodItem } from '../types/restaurant';
import { parseApiError } from '../utils/errorParser';
import { formatInr, resolveMediaUrl } from '../utils/formatters';

export function FoodListingPage() {
  const { restaurantId } = useParams();
  const numericId = Number(restaurantId);
  const { apiBaseUrl } = usePlatformConfig();

  const [foods, setFoods] = useState<FoodItem[]>([]);
  const [categories, setCategories] = useState<FoodCategoryItem[]>([]);
  const [search, setSearch] = useState('');
  const [categoryId, setCategoryId] = useState<string>('');
  const [dietaryType, setDietaryType] = useState<DietaryType | ''>('');
  const [isLoading, setIsLoading] = useState(true);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [successMsg, setSuccessMsg] = useState<string | null>(null);

  const loadData = useCallback(async () => {
    setIsLoading(true);
    try {
      const [catRes, foodRes] = await Promise.all([
        restaurantOwnerService.listCategories(numericId),
        restaurantOwnerService.listFoods(numericId, {
          categoryId: categoryId ? Number(categoryId) : undefined,
          dietaryType,
          search,
        }),
      ]);
      setCategories(catRes.data);
      setFoods(foodRes.data);
    } catch (err) {
      setErrorMsg(parseApiError(err).message);
    } finally {
      setIsLoading(false);
    }
  }, [numericId, categoryId, dietaryType, search]);

  useEffect(() => {
    void loadData();
  }, [loadData]);

  const handleToggleAvailability = async (food: FoodItem) => {
    setErrorMsg(null);
    setSuccessMsg(null);
    try {
      const res = await restaurantOwnerService.toggleFoodAvailability(
        numericId,
        food.id,
        !food.available
      );
      setSuccessMsg(res.message);
      await loadData();
    } catch (err) {
      setErrorMsg(parseApiError(err).message);
    }
  };

  const handleDelete = async (foodId: number) => {
    setErrorMsg(null);
    setSuccessMsg(null);
    try {
      const res = await restaurantOwnerService.deleteFood(numericId, foodId);
      setSuccessMsg(res.message);
      await loadData();
    } catch (err) {
      setErrorMsg(parseApiError(err).message);
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <p className="text-xs font-semibold uppercase tracking-wider text-brand-600">
            Menu Catalogue
          </p>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">Food Items</h1>
        </div>
        <Link
          to={`/restaurant/manage/${numericId}/foods/new`}
          className="inline-flex items-center gap-2 rounded-xl bg-brand-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-brand-700"
        >
          <Plus className="h-4 w-4" aria-hidden="true" />
          Add Food Item
        </Link>
      </div>

      <OwnerRestaurantSubnav restaurantId={numericId} />

      {errorMsg ? <FormAlert variant="error" message={errorMsg} /> : null}
      {successMsg ? <FormAlert variant="success" message={successMsg} /> : null}

      <div className="grid grid-cols-1 gap-3 rounded-2xl border border-slate-200/90 bg-white p-4 shadow-card sm:grid-cols-3">
        <div className="relative">
          <Search className="pointer-events-none absolute left-3 top-3 h-4 w-4 text-slate-400" />
          <input
            type="search"
            aria-label="Search food items"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="Search dish name..."
            className="w-full rounded-xl border border-slate-300 pl-9 pr-3 py-2 text-sm"
          />
        </div>
        <select
          aria-label="Filter by category"
          value={categoryId}
          onChange={(e) => setCategoryId(e.target.value)}
          className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm"
        >
          <option value="">All Categories</option>
          {categories.map((c) => (
            <option key={c.id} value={c.id}>
              {c.name}
            </option>
          ))}
        </select>
        <select
          aria-label="Filter by dietary type"
          value={dietaryType}
          onChange={(e) => setDietaryType(e.target.value as DietaryType | '')}
          className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm"
        >
          <option value="">All Dietary Types</option>
          <option value="VEG">VEG</option>
          <option value="NON_VEG">NON_VEG</option>
          <option value="VEGAN">VEGAN</option>
          <option value="EGG">EGG</option>
        </select>
      </div>

      {isLoading ? (
        <div className="h-40 animate-pulse rounded-3xl border border-slate-200 bg-white" />
      ) : foods.length === 0 ? (
        <div className="rounded-3xl border border-dashed border-slate-300 bg-white p-10 text-center space-y-2">
          <p className="text-sm font-semibold text-slate-800">No food items match your filters</p>
          <p className="text-xs text-slate-500">
            Create a category first if needed, then add dishes to your menu.
          </p>
        </div>
      ) : (
        <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
          {foods.map((food) => {
            const img = resolveMediaUrl(food.imageUrl, apiBaseUrl);
            return (
              <div
                key={food.id}
                className="rounded-2xl border border-slate-200/90 bg-white p-5 shadow-card flex flex-col justify-between gap-4"
              >
                <div className="flex gap-4">
                  {img ? (
                    <img
                      src={img}
                      alt={food.name}
                      className="h-20 w-20 shrink-0 rounded-xl object-cover border border-slate-200"
                    />
                  ) : null}
                  <div className="flex-1 space-y-1">
                    <div className="flex flex-wrap items-center gap-2">
                      <DietaryBadge type={food.dietaryType} />
                      <h3 className="text-base font-bold text-slate-900">{food.name}</h3>
                    </div>
                    <p className="text-xs text-slate-500">
                      {food.categoryName} &bull; {food.prepTimeMinutes} mins &bull; Stock:{' '}
                      <span className="font-mono font-semibold">{food.availableStock}</span>
                    </p>
                    <p className="text-sm font-semibold text-slate-900">
                      {formatInr(food.effectivePrice)}{' '}
                      {food.discountPrice != null ? (
                        <span className="text-xs text-slate-400 line-through">
                          {formatInr(food.price)}
                        </span>
                      ) : null}
                    </p>
                  </div>
                </div>

                <div className="flex flex-wrap items-center justify-between gap-2 border-t border-slate-100 pt-3">
                  <button
                    type="button"
                    onClick={() => void handleToggleAvailability(food)}
                    className={`rounded-lg px-2.5 py-1 text-xs font-semibold ${
                      food.available
                        ? 'bg-emerald-50 text-emerald-800 border border-emerald-200'
                        : 'bg-rose-50 text-rose-800 border border-rose-200'
                    }`}
                  >
                    {food.available ? 'Available' : 'Unavailable'}
                  </button>

                  <div className="flex items-center gap-2">
                    <Link
                      to={`/restaurant/manage/${numericId}/foods/${food.id}/customizations`}
                      className="inline-flex items-center gap-1 rounded-lg border border-slate-200 px-2.5 py-1 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                    >
                      <Sliders className="h-3.5 w-3.5 text-brand-600" aria-hidden="true" />
                      Customizations
                    </Link>
                    <Link
                      to={`/restaurant/manage/${numericId}/foods/${food.id}/edit`}
                      aria-label={`Edit ${food.name}`}
                      className="rounded-lg border border-slate-200 p-1.5 text-slate-600 hover:bg-slate-50"
                    >
                      <Edit3 className="h-3.5 w-3.5" aria-hidden="true" />
                    </Link>
                    <button
                      type="button"
                      aria-label={`Delete ${food.name}`}
                      onClick={() => void handleDelete(food.id)}
                      className="rounded-lg border border-slate-200 p-1.5 text-rose-600 hover:bg-rose-50"
                    >
                      <Trash2 className="h-3.5 w-3.5" aria-hidden="true" />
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
