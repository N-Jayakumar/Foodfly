import { useEffect, useState, type FormEvent } from 'react';
import { Save } from 'lucide-react';
import { useNavigate, useParams } from 'react-router-dom';
import { FormAlert } from '../components/FormAlert';
import { ImageUploadField } from '../components/ImageUploadField';
import { OwnerRestaurantSubnav } from '../components/OwnerRestaurantSubnav';
import { restaurantOwnerService } from '../services/restaurantOwnerService';
import type { FieldValidationError } from '../types/api';
import type { DietaryType, FoodCategoryItem } from '../types/restaurant';
import { parseApiError } from '../utils/errorParser';

export function FoodFormPage() {
  const { restaurantId, foodId } = useParams();
  const numericRestId = Number(restaurantId);
  const numericFoodId = foodId ? Number(foodId) : null;
  const isEdit = numericFoodId !== null;
  const navigate = useNavigate();

  const [categories, setCategories] = useState<FoodCategoryItem[]>([]);
  const [categoryId, setCategoryId] = useState<string>('');
  const [name, setName] = useState('');
  const [description, setDescription] = useState('');
  const [imageUrl, setImageUrl] = useState('');
  const [price, setPrice] = useState('180.00');
  const [discountPrice, setDiscountPrice] = useState('');
  const [dietaryType, setDietaryType] = useState<DietaryType>('VEG');
  const [prepTimeMinutes, setPrepTimeMinutes] = useState('15');
  const [stockQuantity, setStockQuantity] = useState('25');
  const [lowStockThreshold, setLowStockThreshold] = useState('5');
  const [trackInventory, setTrackInventory] = useState(true);
  const [available, setAvailable] = useState(true);
  const [bestseller, setBestseller] = useState(false);
  const [featured, setFeatured] = useState(false);
  const [customizationEnabled, setCustomizationEnabled] = useState(false);

  const [isLoading, setIsLoading] = useState(true);
  const [isSaving, setIsSaving] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<FieldValidationError[] | undefined>();

  useEffect(() => {
    let active = true;
    setIsLoading(true);
    const load = async () => {
      try {
        const catRes = await restaurantOwnerService.listCategories(numericRestId);
        if (!active) return;
        setCategories(catRes.data);
        if (catRes.data.length > 0 && !isEdit) {
          setCategoryId(String(catRes.data[0].id));
        }
        if (isEdit && numericFoodId) {
          const foodRes = await restaurantOwnerService.getFood(numericRestId, numericFoodId);
          if (!active) return;
          const f = foodRes.data;
          setCategoryId(String(f.categoryId));
          setName(f.name);
          setDescription(f.description);
          setImageUrl(f.imageUrl || '');
          setPrice(String(f.price));
          setDiscountPrice(f.discountPrice != null ? String(f.discountPrice) : '');
          setDietaryType(f.dietaryType);
          setPrepTimeMinutes(String(f.prepTimeMinutes));
          setStockQuantity(String(f.stockQuantity));
          setLowStockThreshold(String(f.lowStockThreshold));
          setTrackInventory(f.trackInventory);
          setAvailable(f.available);
          setBestseller(f.bestseller);
          setFeatured(f.featured);
          setCustomizationEnabled(f.customizationEnabled);
        }
      } catch (err) {
        if (active) setErrorMsg(parseApiError(err).message);
      } finally {
        if (active) setIsLoading(false);
      }
    };
    void load();
    return () => {
      active = false;
    };
  }, [numericRestId, numericFoodId, isEdit]);

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setErrorMsg(null);
    setFieldErrors(undefined);

    const priceNum = Number(price);
    const discountNum = discountPrice.trim() ? Number(discountPrice) : null;
    if (priceNum < 0 || (discountNum !== null && (discountNum < 0 || discountNum > priceNum))) {
      setErrorMsg('Discount price must be non-negative and cannot exceed original price.');
      return;
    }

    setIsSaving(true);
    try {
      const payload = {
        categoryId: Number(categoryId),
        name: name.trim(),
        description: description.trim(),
        imageUrl: imageUrl.trim() || undefined,
        price: priceNum,
        discountPrice: discountNum,
        dietaryType,
        prepTimeMinutes: Number(prepTimeMinutes),
        available,
        bestseller,
        featured,
        customizationEnabled,
        stockQuantity: Number(stockQuantity),
        lowStockThreshold: Number(lowStockThreshold),
        trackInventory,
      };
      if (isEdit && numericFoodId) {
        await restaurantOwnerService.updateFood(numericRestId, numericFoodId, payload);
      } else {
        await restaurantOwnerService.createFood(numericRestId, payload);
      }
      navigate(`/restaurant/manage/${numericRestId}/foods`);
    } catch (err) {
      const parsed = parseApiError(err);
      setErrorMsg(parsed.message);
      setFieldErrors(parsed.fieldErrors);
    } finally {
      setIsSaving(false);
    }
  };

  if (isLoading) {
    return <div className="h-48 animate-pulse rounded-3xl border border-slate-200 bg-white" />;
  }

  return (
    <div className="space-y-6">
      <div>
        <p className="text-xs font-semibold uppercase tracking-wider text-brand-600">
          Menu Catalogue
        </p>
        <h1 className="text-2xl font-bold tracking-tight text-slate-900">
          {isEdit ? 'Edit Food Item' : 'Add Food Item'}
        </h1>
      </div>

      <OwnerRestaurantSubnav restaurantId={numericRestId} />

      <form
        onSubmit={handleSubmit}
        className="rounded-3xl border border-slate-200/90 bg-white p-6 shadow-card space-y-5"
      >
        {errorMsg ? (
          <FormAlert variant="error" message={errorMsg} fieldErrors={fieldErrors} />
        ) : null}

        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
          <div>
            <label htmlFor="food-name" className="block text-xs font-semibold text-slate-700">
              Food Name *
            </label>
            <input
              id="food-name"
              type="text"
              required
              value={name}
              onChange={(e) => setName(e.target.value)}
              placeholder="Ghee Roast Masala Dosa"
              className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm"
            />
          </div>

          <div>
            <label htmlFor="food-category" className="block text-xs font-semibold text-slate-700">
              Category *
            </label>
            <select
              id="food-category"
              required
              value={categoryId}
              onChange={(e) => setCategoryId(e.target.value)}
              className="mt-1.5 w-full rounded-xl border border-slate-300 bg-white px-3.5 py-2.5 text-sm"
            >
              {categories.map((c) => (
                <option key={c.id} value={c.id}>
                  {c.name}
                </option>
              ))}
            </select>
          </div>

          <div className="sm:col-span-2">
            <label htmlFor="food-desc" className="block text-xs font-semibold text-slate-700">
              Description *
            </label>
            <textarea
              id="food-desc"
              rows={3}
              required
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm"
            />
          </div>

          <div className="sm:col-span-2">
            <ImageUploadField
              id="food-img"
              label="Food Item Image"
              folder="foods"
              value={imageUrl}
              onChange={setImageUrl}
            />
          </div>

          <div>
            <label htmlFor="food-price" className="block text-xs font-semibold text-slate-700">
              Price (INR) *
            </label>
            <input
              id="food-price"
              type="number"
              min={0}
              step="0.01"
              required
              value={price}
              onChange={(e) => setPrice(e.target.value)}
              className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm"
            />
          </div>

          <div>
            <label htmlFor="food-discount" className="block text-xs font-semibold text-slate-700">
              Discount Price (INR, Optional)
            </label>
            <input
              id="food-discount"
              type="number"
              min={0}
              step="0.01"
              value={discountPrice}
              onChange={(e) => setDiscountPrice(e.target.value)}
              className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm"
            />
          </div>

          <div>
            <label htmlFor="food-diet" className="block text-xs font-semibold text-slate-700">
              Dietary Classification *
            </label>
            <select
              id="food-diet"
              value={dietaryType}
              onChange={(e) => setDietaryType(e.target.value as DietaryType)}
              className="mt-1.5 w-full rounded-xl border border-slate-300 bg-white px-3.5 py-2.5 text-sm"
            >
              <option value="VEG">VEG</option>
              <option value="NON_VEG">NON_VEG</option>
              <option value="VEGAN">VEGAN</option>
              <option value="EGG">EGG</option>
            </select>
          </div>

          <div>
            <label htmlFor="food-prep" className="block text-xs font-semibold text-slate-700">
              Prep Time (minutes) *
            </label>
            <input
              id="food-prep"
              type="number"
              min={1}
              max={180}
              required
              value={prepTimeMinutes}
              onChange={(e) => setPrepTimeMinutes(e.target.value)}
              className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm"
            />
          </div>

          <div>
            <label htmlFor="food-stock" className="block text-xs font-semibold text-slate-700">
              Stock Quantity *
            </label>
            <input
              id="food-stock"
              type="number"
              min={0}
              required
              value={stockQuantity}
              onChange={(e) => setStockQuantity(e.target.value)}
              className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm"
            />
          </div>

          <div>
            <label htmlFor="food-threshold" className="block text-xs font-semibold text-slate-700">
              Low-Stock Alert Threshold *
            </label>
            <input
              id="food-threshold"
              type="number"
              min={0}
              required
              value={lowStockThreshold}
              onChange={(e) => setLowStockThreshold(e.target.value)}
              className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm"
            />
          </div>
        </div>

        <div className="flex flex-wrap gap-5 pt-1 text-sm text-slate-700">
          <label className="inline-flex items-center gap-2 cursor-pointer">
            <input
              type="checkbox"
              checked={available}
              onChange={(e) => setAvailable(e.target.checked)}
              className="h-4 w-4 rounded border-slate-300 text-brand-600"
            />
            Available
          </label>
          <label className="inline-flex items-center gap-2 cursor-pointer">
            <input
              type="checkbox"
              checked={trackInventory}
              onChange={(e) => setTrackInventory(e.target.checked)}
              className="h-4 w-4 rounded border-slate-300 text-brand-600"
            />
            Track Inventory
          </label>
          <label className="inline-flex items-center gap-2 cursor-pointer">
            <input
              type="checkbox"
              checked={bestseller}
              onChange={(e) => setBestseller(e.target.checked)}
              className="h-4 w-4 rounded border-slate-300 text-brand-600"
            />
            Bestseller
          </label>
          <label className="inline-flex items-center gap-2 cursor-pointer">
            <input
              type="checkbox"
              checked={featured}
              onChange={(e) => setFeatured(e.target.checked)}
              className="h-4 w-4 rounded border-slate-300 text-brand-600"
            />
            Featured
          </label>
          <label className="inline-flex items-center gap-2 cursor-pointer">
            <input
              type="checkbox"
              checked={customizationEnabled}
              onChange={(e) => setCustomizationEnabled(e.target.checked)}
              className="h-4 w-4 rounded border-slate-300 text-brand-600"
            />
            Customizations Enabled
          </label>
        </div>

        <div className="flex justify-end">
          <button
            type="submit"
            disabled={isSaving}
            className="inline-flex items-center gap-2 rounded-xl bg-brand-600 px-5 py-2.5 text-sm font-semibold text-white hover:bg-brand-700 disabled:opacity-60"
          >
            <Save className="h-4 w-4" aria-hidden="true" />
            {isSaving ? 'Saving...' : isEdit ? 'Update Food Item' : 'Create Food Item'}
          </button>
        </div>
      </form>
    </div>
  );
}
