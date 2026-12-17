import { useCallback, useEffect, useState } from 'react';
import { Boxes, Minus, Plus } from 'lucide-react';
import { useParams } from 'react-router-dom';
import { FormAlert } from '../components/FormAlert';
import { OwnerRestaurantSubnav } from '../components/OwnerRestaurantSubnav';
import { restaurantOwnerService } from '../services/restaurantOwnerService';
import type { InventoryHistoryItem, InventoryItem } from '../types/restaurant';
import { parseApiError } from '../utils/errorParser';
import { formatUtcTimestamp } from '../utils/formatters';

export function InventoryManagementPage() {
  const { restaurantId } = useParams();
  const numericId = Number(restaurantId);

  const [items, setItems] = useState<InventoryItem[]>([]);
  const [history, setHistory] = useState<InventoryHistoryItem[]>([]);
  const [deltaByFood, setDeltaByFood] = useState<Record<number, string>>({});
  const [noteByFood, setNoteByFood] = useState<Record<number, string>>({});
  const [thresholdByFood, setThresholdByFood] = useState<Record<number, string>>({});
  const [isLoading, setIsLoading] = useState(true);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [successMsg, setSuccessMsg] = useState<string | null>(null);

  const loadData = useCallback(async () => {
    setIsLoading(true);
    try {
      const [invRes, histRes] = await Promise.all([
        restaurantOwnerService.listInventory(numericId),
        restaurantOwnerService.listInventoryHistory(numericId),
      ]);
      setItems(invRes.data);
      setHistory(histRes.data);
    } catch (err) {
      setErrorMsg(parseApiError(err).message);
    } finally {
      setIsLoading(false);
    }
  }, [numericId]);

  useEffect(() => {
    void loadData();
  }, [loadData]);

  const handleAdjust = async (foodId: number, delta: number) => {
    setErrorMsg(null);
    setSuccessMsg(null);
    try {
      const thresholdRaw = thresholdByFood[foodId];
      const threshold =
        thresholdRaw !== undefined && thresholdRaw.trim() !== ''
          ? Math.max(0, Number(thresholdRaw))
          : undefined;
      const res = await restaurantOwnerService.adjustStock(numericId, foodId, {
        quantityDelta: delta,
        lowStockThreshold: Number.isFinite(threshold) ? threshold : undefined,
        notes: noteByFood[foodId]?.trim() || 'Manual stock adjustment',
      });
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
          Live Stock Control
        </p>
        <h1 className="text-2xl font-bold tracking-tight text-slate-900">
          Inventory Management
        </h1>
      </div>

      <OwnerRestaurantSubnav restaurantId={numericId} />

      {errorMsg ? <FormAlert variant="error" message={errorMsg} /> : null}
      {successMsg ? <FormAlert variant="success" message={successMsg} /> : null}

      {isLoading ? (
        <div className="h-40 animate-pulse rounded-3xl border border-slate-200 bg-white" />
      ) : (
        <div className="overflow-hidden rounded-3xl border border-slate-200/90 bg-white shadow-card">
          <div className="overflow-x-auto">
            <table className="min-w-full divide-y divide-slate-200 text-sm">
              <thead className="bg-surface-canvas text-left text-xs font-semibold uppercase tracking-wider text-slate-500">
                <tr>
                  <th className="px-4 py-3">Food Item</th>
                  <th className="px-4 py-3">Available Stock</th>
                  <th className="px-4 py-3">Status</th>
                  <th className="px-4 py-3">Manual Adjustment</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {items.map((item) => {
                  const customDelta = Number(deltaByFood[item.foodItemId] || '5');
                  return (
                    <tr key={item.id}>
                      <td className="px-4 py-3">
                        <p className="font-semibold text-slate-900">{item.foodName}</p>
                        <p className="text-xs text-slate-500">
                          Low-stock threshold: {item.lowStockThreshold}
                        </p>
                      </td>
                      <td className="px-4 py-3 font-mono font-bold text-slate-900">
                        {item.availableQuantity}
                      </td>
                      <td className="px-4 py-3">
                        <span
                          className={`rounded-full px-2.5 py-0.5 text-xs font-semibold ${
                            item.outOfStock
                              ? 'bg-rose-100 text-rose-800'
                              : item.lowStock
                                ? 'bg-amber-100 text-amber-800'
                                : 'bg-emerald-100 text-emerald-800'
                          }`}
                        >
                          {item.outOfStock ? 'Out of Stock' : item.lowStock ? 'Low Stock' : 'In Stock'}
                        </span>
                      </td>
                      <td className="px-4 py-3">
                        <div className="flex flex-wrap items-center gap-2">
                          <input
                            type="number"
                            min={1}
                            aria-label={`Adjustment amount for ${item.foodName}`}
                            value={deltaByFood[item.foodItemId] ?? '5'}
                            onChange={(e) =>
                              setDeltaByFood((prev) => ({
                                ...prev,
                                [item.foodItemId]: e.target.value,
                              }))
                            }
                            className="w-16 rounded-lg border border-slate-300 px-2 py-1 text-xs font-mono"
                          />
                          <input
                            type="text"
                            placeholder="Reason"
                            value={noteByFood[item.foodItemId] ?? ''}
                            onChange={(e) =>
                              setNoteByFood((prev) => ({
                                ...prev,
                                [item.foodItemId]: e.target.value,
                              }))
                            }
                            className="w-32 rounded-lg border border-slate-300 px-2 py-1 text-xs"
                          />
                          <input
                            type="number"
                            min={0}
                            aria-label={`Low-stock threshold for ${item.foodName}`}
                            placeholder={`Min (${item.lowStockThreshold})`}
                            value={thresholdByFood[item.foodItemId] ?? ''}
                            onChange={(e) =>
                              setThresholdByFood((prev) => ({
                                ...prev,
                                [item.foodItemId]: e.target.value,
                              }))
                            }
                            className="w-20 rounded-lg border border-slate-300 px-2 py-1 text-xs font-mono"
                          />
                          <button
                            type="button"
                            onClick={() => void handleAdjust(item.foodItemId, 0)}
                            className="rounded-lg border border-slate-300 bg-white px-2.5 py-1 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                          >
                            Save Min
                          </button>
                          <button
                            type="button"
                            aria-label={`Increase stock for ${item.foodName}`}
                            onClick={() => void handleAdjust(item.foodItemId, Math.abs(customDelta))}
                            className="inline-flex items-center gap-1 rounded-lg bg-emerald-600 px-2.5 py-1 text-xs font-semibold text-white hover:bg-emerald-700"
                          >
                            <Plus className="h-3.5 w-3.5" aria-hidden="true" />
                            Add
                          </button>
                          <button
                            type="button"
                            aria-label={`Decrease stock for ${item.foodName}`}
                            onClick={() =>
                              void handleAdjust(item.foodItemId, -Math.abs(customDelta))
                            }
                            className="inline-flex items-center gap-1 rounded-lg bg-rose-600 px-2.5 py-1 text-xs font-semibold text-white hover:bg-rose-700"
                          >
                            <Minus className="h-3.5 w-3.5" aria-hidden="true" />
                            Deduct
                          </button>
                        </div>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        </div>
      )}

      <section className="rounded-3xl border border-slate-200/90 bg-white p-5 shadow-card space-y-3">
        <h2 className="flex items-center gap-2 text-sm font-bold text-slate-900">
          <Boxes className="h-4 w-4 text-brand-600" aria-hidden="true" />
          Inventory Ledger History
        </h2>
        <div className="overflow-x-auto">
          <table className="min-w-full divide-y divide-slate-200 text-xs">
            <thead className="bg-surface-canvas text-left font-semibold uppercase tracking-wider text-slate-500">
              <tr>
                <th className="px-3 py-2">Time</th>
                <th className="px-3 py-2">Dish</th>
                <th className="px-3 py-2">Type</th>
                <th className="px-3 py-2">Delta</th>
                <th className="px-3 py-2">New Stock</th>
                <th className="px-3 py-2">Notes</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {history.map((h) => (
                <tr key={h.id}>
                  <td className="px-3 py-2 whitespace-nowrap text-slate-500">
                    {formatUtcTimestamp(h.createdAt)}
                  </td>
                  <td className="px-3 py-2 font-semibold text-slate-900">{h.foodName}</td>
                  <td className="px-3 py-2 font-mono">{h.changeType}</td>
                  <td className="px-3 py-2 font-mono">
                    {h.quantityDelta >= 0 ? `+${h.quantityDelta}` : h.quantityDelta}
                  </td>
                  <td className="px-3 py-2 font-mono font-bold">{h.newQuantity}</td>
                  <td className="px-3 py-2 text-slate-600">{h.notes || '—'}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </section>
    </div>
  );
}
