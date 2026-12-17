import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { Edit3, FolderKanban, Plus, Power, Trash2 } from 'lucide-react';
import { useParams } from 'react-router-dom';
import { FormAlert } from '../components/FormAlert';
import { ImageUploadField } from '../components/ImageUploadField';
import { OwnerRestaurantSubnav } from '../components/OwnerRestaurantSubnav';
import { usePlatformConfig } from '../context/PlatformConfigContext';
import { restaurantOwnerService } from '../services/restaurantOwnerService';
import type { FoodCategoryItem } from '../types/restaurant';
import { parseApiError } from '../utils/errorParser';
import { resolveMediaUrl } from '../utils/formatters';

export function FoodCategoriesPage() {
  const { restaurantId } = useParams();
  const numericId = Number(restaurantId);
  const { apiBaseUrl } = usePlatformConfig();

  const [categories, setCategories] = useState<FoodCategoryItem[]>([]);
  const [isLoading, setIsLoading] = useState(true);
  const [formOpen, setFormOpen] = useState(false);
  const [editingId, setEditingId] = useState<number | null>(null);

  const [name, setName] = useState('');
  const [description, setDescription] = useState('');
  const [imageUrl, setImageUrl] = useState('');
  const [displayOrder, setDisplayOrder] = useState('0');
  const [active, setActive] = useState(true);

  const [reassignTargetByCat, setReassignTargetByCat] = useState<Record<number, string>>({});
  const [isSaving, setIsSaving] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [successMsg, setSuccessMsg] = useState<string | null>(null);

  const loadCategories = useCallback(async () => {
    setIsLoading(true);
    try {
      const res = await restaurantOwnerService.listCategories(numericId);
      setCategories(res.data);
    } catch (err) {
      setErrorMsg(parseApiError(err).message);
    } finally {
      setIsLoading(false);
    }
  }, [numericId]);

  useEffect(() => {
    void loadCategories();
  }, [loadCategories]);

  const openCreate = () => {
    setEditingId(null);
    setName('');
    setDescription('');
    setImageUrl('');
    setDisplayOrder(String(categories.length));
    setActive(true);
    setFormOpen(true);
  };

  const openEdit = (cat: FoodCategoryItem) => {
    setEditingId(cat.id);
    setName(cat.name);
    setDescription(cat.description || '');
    setImageUrl(cat.imageUrl || '');
    setDisplayOrder(String(cat.displayOrder));
    setActive(cat.active);
    setFormOpen(true);
  };

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setErrorMsg(null);
    setSuccessMsg(null);
    setIsSaving(true);
    try {
      const payload = {
        name: name.trim(),
        description: description.trim() || undefined,
        imageUrl: imageUrl.trim() || undefined,
        displayOrder: Number(displayOrder) || 0,
        active,
      };
      if (editingId !== null) {
        const res = await restaurantOwnerService.updateCategory(numericId, editingId, payload);
        setSuccessMsg(res.message);
      } else {
        const res = await restaurantOwnerService.createCategory(numericId, payload);
        setSuccessMsg(res.message);
      }
      setFormOpen(false);
      await loadCategories();
    } catch (err) {
      setErrorMsg(parseApiError(err).message);
    } finally {
      setIsSaving(false);
    }
  };

  const handleToggleActive = async (cat: FoodCategoryItem) => {
    setErrorMsg(null);
    setSuccessMsg(null);
    try {
      const res = await restaurantOwnerService.toggleCategoryActive(
        numericId,
        cat.id,
        !cat.active
      );
      setSuccessMsg(res.message);
      await loadCategories();
    } catch (err) {
      setErrorMsg(parseApiError(err).message);
    }
  };

  const handleDelete = async (cat: FoodCategoryItem) => {
    setErrorMsg(null);
    setSuccessMsg(null);
    const reassignIdRaw = reassignTargetByCat[cat.id];
    const reassignId = reassignIdRaw ? Number(reassignIdRaw) : undefined;
    try {
      const res = await restaurantOwnerService.deleteCategory(numericId, cat.id, reassignId);
      setSuccessMsg(res.message);
      await loadCategories();
    } catch (err) {
      setErrorMsg(parseApiError(err).message);
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <p className="text-xs font-semibold uppercase tracking-wider text-brand-600">
            Menu Organization
          </p>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">Food Categories</h1>
        </div>
        <button
          type="button"
          onClick={openCreate}
          className="inline-flex items-center gap-2 rounded-xl bg-brand-600 px-4 py-2 text-sm font-semibold text-white hover:bg-brand-700"
        >
          <Plus className="h-4 w-4" aria-hidden="true" />
          Add Category
        </button>
      </div>

      <OwnerRestaurantSubnav restaurantId={numericId} />

      {errorMsg ? <FormAlert variant="error" message={errorMsg} /> : null}
      {successMsg ? <FormAlert variant="success" message={successMsg} /> : null}

      {formOpen ? (
        <form
          onSubmit={handleSubmit}
          className="rounded-3xl border border-slate-200/90 bg-white p-6 shadow-card space-y-4"
        >
          <h2 className="text-lg font-bold text-slate-900">
            {editingId !== null ? 'Edit Category' : 'Create Category'}
          </h2>
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <div>
              <label htmlFor="cat-name" className="block text-xs font-semibold text-slate-700">
                Category Name *
              </label>
              <input
                id="cat-name"
                type="text"
                required
                value={name}
                onChange={(e) => setName(e.target.value)}
                placeholder="Dosa & Tiffin"
                className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm"
              />
            </div>
            <div>
              <label htmlFor="cat-order" className="block text-xs font-semibold text-slate-700">
                Display Order
              </label>
              <input
                id="cat-order"
                type="number"
                min={0}
                value={displayOrder}
                onChange={(e) => setDisplayOrder(e.target.value)}
                className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm"
              />
            </div>
            <div className="sm:col-span-2">
              <label htmlFor="cat-desc" className="block text-xs font-semibold text-slate-700">
                Description
              </label>
              <input
                id="cat-desc"
                type="text"
                value={description}
                onChange={(e) => setDescription(e.target.value)}
                className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm"
              />
            </div>
            <div className="sm:col-span-2">
              <ImageUploadField
                id="cat-img"
                label="Category Image"
                folder="categories"
                value={imageUrl}
                onChange={setImageUrl}
              />
            </div>
          </div>

          <label className="inline-flex items-center gap-2 text-sm text-slate-700 cursor-pointer">
            <input
              type="checkbox"
              checked={active}
              onChange={(e) => setActive(e.target.checked)}
              className="h-4 w-4 rounded border-slate-300 text-brand-600"
            />
            Active on customer menu
          </label>

          <div className="flex justify-end gap-2">
            <button
              type="button"
              onClick={() => setFormOpen(false)}
              className="rounded-xl border border-slate-300 px-4 py-2 text-sm font-semibold text-slate-700"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={isSaving}
              className="rounded-xl bg-brand-600 px-5 py-2 text-sm font-semibold text-white hover:bg-brand-700"
            >
              {isSaving ? 'Saving...' : 'Save Category'}
            </button>
          </div>
        </form>
      ) : null}

      {isLoading ? (
        <div className="h-32 animate-pulse rounded-3xl border border-slate-200 bg-white" />
      ) : categories.length === 0 ? (
        <div className="rounded-3xl border border-dashed border-slate-300 bg-white p-10 text-center">
          <FolderKanban className="mx-auto h-8 w-8 text-slate-400" aria-hidden="true" />
          <p className="mt-2 text-sm font-semibold text-slate-800">No categories yet</p>
        </div>
      ) : (
        <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
          {categories.map((cat) => {
            const img = resolveMediaUrl(cat.imageUrl, apiBaseUrl);
            const otherCats = categories.filter((c) => c.id !== cat.id);
            return (
              <div
                key={cat.id}
                className="rounded-2xl border border-slate-200/90 bg-white p-5 shadow-card space-y-3"
              >
                <div className="flex items-start justify-between gap-3">
                  <div className="flex items-center gap-3">
                    {img ? (
                      <img
                        src={img}
                        alt={cat.name}
                        className="h-12 w-12 rounded-xl object-cover border border-slate-200"
                      />
                    ) : null}
                    <div>
                      <div className="flex items-center gap-2">
                        <h3 className="text-base font-bold text-slate-900">{cat.name}</h3>
                        <span
                          className={`rounded-full px-2 py-0.5 text-[11px] font-semibold ${
                            cat.active
                              ? 'bg-emerald-50 text-emerald-700'
                              : 'bg-slate-100 text-slate-600'
                          }`}
                        >
                          {cat.active ? 'Active' : 'Inactive'}
                        </span>
                      </div>
                      <p className="text-xs text-slate-500">
                        Order #{cat.displayOrder} &bull; {cat.itemCount} dish(es)
                      </p>
                    </div>
                  </div>

                  <div className="flex items-center gap-1.5">
                    <button
                      type="button"
                      aria-label={`Toggle active for ${cat.name}`}
                      onClick={() => void handleToggleActive(cat)}
                      className="rounded-lg border border-slate-200 p-1.5 text-slate-600 hover:bg-slate-50"
                    >
                      <Power className="h-3.5 w-3.5" aria-hidden="true" />
                    </button>
                    <button
                      type="button"
                      aria-label={`Edit category ${cat.name}`}
                      onClick={() => openEdit(cat)}
                      className="rounded-lg border border-slate-200 p-1.5 text-slate-600 hover:bg-slate-50"
                    >
                      <Edit3 className="h-3.5 w-3.5" aria-hidden="true" />
                    </button>
                    <button
                      type="button"
                      aria-label={`Delete category ${cat.name}`}
                      onClick={() => void handleDelete(cat)}
                      className="rounded-lg border border-slate-200 p-1.5 text-rose-600 hover:bg-rose-50"
                    >
                      <Trash2 className="h-3.5 w-3.5" aria-hidden="true" />
                    </button>
                  </div>
                </div>

                {cat.itemCount > 0 && otherCats.length > 0 ? (
                  <div className="flex items-center gap-2 border-t border-slate-100 pt-2.5 text-xs">
                    <span className="text-slate-500">Reassign before delete:</span>
                    <select
                      aria-label={`Reassign target for ${cat.name}`}
                      value={reassignTargetByCat[cat.id] || ''}
                      onChange={(e) =>
                        setReassignTargetByCat((prev) => ({
                          ...prev,
                          [cat.id]: e.target.value,
                        }))
                      }
                      className="rounded-lg border border-slate-300 px-2 py-1 text-xs"
                    >
                      <option value="">Select category...</option>
                      {otherCats.map((o) => (
                        <option key={o.id} value={o.id}>
                          {o.name}
                        </option>
                      ))}
                    </select>
                  </div>
                ) : null}
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
}
