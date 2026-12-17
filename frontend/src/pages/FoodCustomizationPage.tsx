import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { Plus, Trash2 } from 'lucide-react';
import { useParams } from 'react-router-dom';
import { FormAlert } from '../components/FormAlert';
import { OwnerRestaurantSubnav } from '../components/OwnerRestaurantSubnav';
import { restaurantOwnerService } from '../services/restaurantOwnerService';
import type { CustomizationGroupItem, CustomizationOptionItem } from '../types/restaurant';
import { parseApiError } from '../utils/errorParser';
import { formatInr } from '../utils/formatters';

export function FoodCustomizationPage() {
  const { restaurantId, foodId } = useParams();
  const numericRestId = Number(restaurantId);
  const numericFoodId = Number(foodId);

  const [foodName, setFoodName] = useState('');
  const [groups, setGroups] = useState<CustomizationGroupItem[]>([]);
  const [groupName, setGroupName] = useState('');
  const [required, setRequired] = useState(true);
  const [minSelections, setMinSelections] = useState('1');
  const [maxSelections, setMaxSelections] = useState('1');
  const [options, setOptions] = useState<CustomizationOptionItem[]>([
    { name: 'Regular', additionalPrice: 0, defaultOption: true, available: true, displayOrder: 0 },
    { name: 'Large', additionalPrice: 40, defaultOption: false, available: true, displayOrder: 1 },
  ]);

  const [isLoading, setIsLoading] = useState(true);
  const [isSaving, setIsSaving] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [successMsg, setSuccessMsg] = useState<string | null>(null);

  const loadData = useCallback(async () => {
    setIsLoading(true);
    try {
      const [foodRes, custRes] = await Promise.all([
        restaurantOwnerService.getFood(numericRestId, numericFoodId),
        restaurantOwnerService.listCustomizations(numericRestId, numericFoodId),
      ]);
      setFoodName(foodRes.data.name);
      setGroups(custRes.data);
    } catch (err) {
      setErrorMsg(parseApiError(err).message);
    } finally {
      setIsLoading(false);
    }
  }, [numericRestId, numericFoodId]);

  useEffect(() => {
    void loadData();
  }, [loadData]);

  const addOptionRow = () => {
    setOptions((prev) => [
      ...prev,
      {
        name: '',
        additionalPrice: 0,
        defaultOption: false,
        available: true,
        displayOrder: prev.length,
      },
    ]);
  };

  const updateOptionRow = (idx: number, patch: Partial<CustomizationOptionItem>) => {
    setOptions((prev) => prev.map((opt, i) => (i === idx ? { ...opt, ...patch } : opt)));
  };

  const removeOptionRow = (idx: number) => {
    setOptions((prev) => prev.filter((_, i) => i !== idx));
  };

  const handleCreateGroup = async (e: FormEvent) => {
    e.preventDefault();
    setErrorMsg(null);
    setSuccessMsg(null);
    setIsSaving(true);
    try {
      const res = await restaurantOwnerService.createCustomizationGroup(
        numericRestId,
        numericFoodId,
        {
          name: groupName.trim(),
          required,
          minSelections: Number(minSelections),
          maxSelections: Number(maxSelections),
          displayOrder: groups.length,
          options: options.map((o, idx) => ({ ...o, name: o.name.trim(), displayOrder: idx })),
        }
      );
      setSuccessMsg(res.message);
      setGroupName('');
      await loadData();
    } catch (err) {
      setErrorMsg(parseApiError(err).message);
    } finally {
      setIsSaving(false);
    }
  };

  const handleDeleteGroup = async (groupId: number) => {
    setErrorMsg(null);
    setSuccessMsg(null);
    try {
      const res = await restaurantOwnerService.deleteCustomizationGroup(
        numericRestId,
        numericFoodId,
        groupId
      );
      setSuccessMsg(res.message);
      await loadData();
    } catch (err) {
      setErrorMsg(parseApiError(err).message);
    }
  };

  return (
    <div className="space-y-6">
      <div>
        <p className="text-xs font-semibold uppercase tracking-wider text-brand-600">
          {foodName || 'Food Item'} &bull; Customizations
        </p>
        <h1 className="text-2xl font-bold tracking-tight text-slate-900">
          Food Customization Groups
        </h1>
      </div>

      <OwnerRestaurantSubnav restaurantId={numericRestId} />

      {errorMsg ? <FormAlert variant="error" message={errorMsg} /> : null}
      {successMsg ? <FormAlert variant="success" message={successMsg} /> : null}

      <form
        onSubmit={handleCreateGroup}
        className="rounded-3xl border border-slate-200/90 bg-white p-6 shadow-card space-y-4"
      >
        <h2 className="text-base font-bold text-slate-900">Add Customization Group</h2>
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-4">
          <div className="sm:col-span-2">
            <label htmlFor="cg-name" className="block text-xs font-semibold text-slate-700">
              Group Name (e.g., Size, Spice Level, Add-ons) *
            </label>
            <input
              id="cg-name"
              type="text"
              required
              value={groupName}
              onChange={(e) => setGroupName(e.target.value)}
              placeholder="Size"
              className="mt-1 w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
            />
          </div>
          <div>
            <label htmlFor="cg-min" className="block text-xs font-semibold text-slate-700">
              Min Selections
            </label>
            <input
              id="cg-min"
              type="number"
              min={0}
              value={minSelections}
              onChange={(e) => setMinSelections(e.target.value)}
              className="mt-1 w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
            />
          </div>
          <div>
            <label htmlFor="cg-max" className="block text-xs font-semibold text-slate-700">
              Max Selections
            </label>
            <input
              id="cg-max"
              type="number"
              min={1}
              value={maxSelections}
              onChange={(e) => setMaxSelections(e.target.value)}
              className="mt-1 w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
            />
          </div>
        </div>

        <label className="inline-flex items-center gap-2 text-xs font-semibold text-slate-700 cursor-pointer">
          <input
            type="checkbox"
            checked={required}
            onChange={(e) => setRequired(e.target.checked)}
            className="h-4 w-4 rounded border-slate-300 text-brand-600"
          />
          Selection required before ordering
        </label>

        <div className="space-y-2 border-t border-slate-100 pt-3">
          <div className="flex items-center justify-between">
            <p className="text-xs font-semibold text-slate-700">Options &amp; Additional Charges</p>
            <button
              type="button"
              onClick={addOptionRow}
              className="text-xs font-semibold text-brand-600 hover:underline"
            >
              + Add Option
            </button>
          </div>
          {options.map((opt, idx) => (
            <div key={idx} className="grid grid-cols-1 gap-2 sm:grid-cols-4 items-center">
              <input
                type="text"
                required
                placeholder="Option name"
                value={opt.name}
                onChange={(e) => updateOptionRow(idx, { name: e.target.value })}
                className="rounded-xl border border-slate-300 px-3 py-2 text-xs"
              />
              <input
                type="number"
                min={0}
                step="0.01"
                required
                placeholder="Additional INR"
                value={opt.additionalPrice}
                onChange={(e) =>
                  updateOptionRow(idx, { additionalPrice: Number(e.target.value) })
                }
                className="rounded-xl border border-slate-300 px-3 py-2 text-xs"
              />
              <label className="inline-flex items-center gap-1.5 text-xs text-slate-600">
                <input
                  type="checkbox"
                  checked={opt.defaultOption}
                  onChange={(e) => updateOptionRow(idx, { defaultOption: e.target.checked })}
                />
                Default
              </label>
              {options.length > 1 ? (
                <button
                  type="button"
                  onClick={() => removeOptionRow(idx)}
                  className="text-xs font-semibold text-rose-600 hover:underline justify-self-start"
                >
                  Remove
                </button>
              ) : null}
            </div>
          ))}
        </div>

        <div className="flex justify-end">
          <button
            type="submit"
            disabled={isSaving}
            className="inline-flex items-center gap-2 rounded-xl bg-brand-600 px-4 py-2 text-sm font-semibold text-white hover:bg-brand-700"
          >
            <Plus className="h-4 w-4" aria-hidden="true" />
            {isSaving ? 'Saving Group...' : 'Save Customization Group'}
          </button>
        </div>
      </form>

      {isLoading ? (
        <div className="h-28 animate-pulse rounded-3xl border border-slate-200 bg-white" />
      ) : (
        <div className="space-y-3">
          {groups.map((grp) => (
            <div
              key={grp.id}
              className="rounded-2xl border border-slate-200/90 bg-white p-5 shadow-card"
            >
              <div className="flex items-center justify-between">
                <div>
                  <h3 className="text-sm font-bold text-slate-900">
                    {grp.name}{' '}
                    <span className="ml-2 text-xs font-normal text-slate-500">
                      ({grp.required ? 'Required' : 'Optional'}, min {grp.minSelections}, max{' '}
                      {grp.maxSelections})
                    </span>
                  </h3>
                </div>
                <button
                  type="button"
                  onClick={() => void handleDeleteGroup(grp.id)}
                  className="rounded-lg border border-slate-200 p-1.5 text-rose-600 hover:bg-rose-50"
                >
                  <Trash2 className="h-3.5 w-3.5" aria-hidden="true" />
                </button>
              </div>
              <ul className="mt-3 grid grid-cols-1 gap-2 sm:grid-cols-3 text-xs">
                {grp.options.map((opt) => (
                  <li
                    key={opt.id ?? opt.name}
                    className="flex items-center justify-between rounded-xl bg-surface-canvas px-3 py-2"
                  >
                    <span className="font-medium text-slate-800">{opt.name}</span>
                    <span className="font-mono font-semibold text-slate-900">
                      +{formatInr(opt.additionalPrice)}
                    </span>
                  </li>
                ))}
              </ul>
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
