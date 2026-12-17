import { useEffect, useState, type FormEvent } from 'react';
import { Clock, Save } from 'lucide-react';
import { useParams } from 'react-router-dom';
import { FormAlert } from '../components/FormAlert';
import { OwnerRestaurantSubnav } from '../components/OwnerRestaurantSubnav';
import { restaurantOwnerService } from '../services/restaurantOwnerService';
import type { OperatingHourEntry } from '../types/restaurant';
import { parseApiError } from '../utils/errorParser';

const DAY_NAMES = [
  'Monday',
  'Tuesday',
  'Wednesday',
  'Thursday',
  'Friday',
  'Saturday',
  'Sunday',
];

export function RestaurantHoursPage() {
  const { restaurantId } = useParams();
  const numericId = Number(restaurantId);

  const [hours, setHours] = useState<OperatingHourEntry[]>([]);
  const [isOpen, setIsOpen] = useState(true);
  const [restaurantName, setRestaurantName] = useState('');
  const [isLoading, setIsLoading] = useState(true);
  const [isSaving, setIsSaving] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [successMsg, setSuccessMsg] = useState<string | null>(null);

  useEffect(() => {
    let active = true;
    setIsLoading(true);
    restaurantOwnerService
      .getRestaurantDetail(numericId)
      .then((res) => {
        if (!active) return;
        setRestaurantName(res.data.restaurant.name);
        setIsOpen(res.data.restaurant.open);
        setHours(
          res.data.operatingHours.map((h) => ({
            ...h,
            openTime: h.openTime.slice(0, 5),
            closeTime: h.closeTime.slice(0, 5),
          }))
        );
      })
      .catch((err) => {
        if (active) setErrorMsg(parseApiError(err).message);
      })
      .finally(() => {
        if (active) setIsLoading(false);
      });
    return () => {
      active = false;
    };
  }, [numericId]);

  const updateRow = (dayOfWeek: number, patch: Partial<OperatingHourEntry>) => {
    setHours((prev) =>
      prev.map((row) => (row.dayOfWeek === dayOfWeek ? { ...row, ...patch } : row))
    );
  };

  const handleSaveHours = async (e: FormEvent) => {
    e.preventDefault();
    setErrorMsg(null);
    setSuccessMsg(null);
    setIsSaving(true);
    try {
      const normalized = hours.map((h) => ({
        ...h,
        openTime: h.openTime.length === 5 ? `${h.openTime}:00` : h.openTime,
        closeTime: h.closeTime.length === 5 ? `${h.closeTime}:00` : h.closeTime,
      }));
      const res = await restaurantOwnerService.updateHours(
        numericId,
        normalized,
        normalized[0]?.openTime,
        normalized[0]?.closeTime
      );
      setSuccessMsg(res.message || 'Operating hours saved.');
    } catch (err) {
      setErrorMsg(parseApiError(err).message);
    } finally {
      setIsSaving(false);
    }
  };

  const handleToggleOpen = async () => {
    setErrorMsg(null);
    setSuccessMsg(null);
    try {
      const res = await restaurantOwnerService.toggleOpen(numericId, !isOpen);
      setIsOpen(res.data.open);
      setSuccessMsg(res.message);
    } catch (err) {
      setErrorMsg(parseApiError(err).message);
    }
  };

  if (isLoading) {
    return <div className="h-48 animate-pulse rounded-3xl border border-slate-200 bg-white" />;
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <p className="text-xs font-semibold uppercase tracking-wider text-brand-600">
            {restaurantName || 'Restaurant'} &bull; Operating Hours
          </p>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">
            Operating Hours &amp; Open Status
          </h1>
        </div>
        <button
          type="button"
          onClick={() => void handleToggleOpen()}
          className={`inline-flex items-center gap-2 rounded-xl px-4 py-2 text-xs font-semibold ${
            isOpen
              ? 'bg-emerald-600 text-white hover:bg-emerald-700'
              : 'bg-slate-700 text-white hover:bg-slate-800'
          }`}
        >
          <Clock className="h-4 w-4" aria-hidden="true" />
          {isOpen ? 'Restaurant Open (Click to Close)' : 'Restaurant Closed (Click to Open)'}
        </button>
      </div>

      <OwnerRestaurantSubnav restaurantId={numericId} />

      {errorMsg ? <FormAlert variant="error" message={errorMsg} /> : null}
      {successMsg ? <FormAlert variant="success" message={successMsg} /> : null}

      <form
        onSubmit={handleSaveHours}
        className="rounded-3xl border border-slate-200/90 bg-white p-6 shadow-card space-y-4"
      >
        <div className="divide-y divide-slate-100">
          {hours.map((row) => (
            <div
              key={row.dayOfWeek}
              className="grid grid-cols-1 items-center gap-3 py-3 sm:grid-cols-4"
            >
              <span className="text-sm font-semibold text-slate-900">
                {DAY_NAMES[row.dayOfWeek - 1]}
              </span>
              <input
                type="time"
                aria-label={`${DAY_NAMES[row.dayOfWeek - 1]} open time`}
                disabled={row.closed}
                value={row.openTime}
                onChange={(e) => updateRow(row.dayOfWeek, { openTime: e.target.value })}
                className="rounded-xl border border-slate-300 px-3 py-2 text-sm disabled:bg-slate-100"
              />
              <input
                type="time"
                aria-label={`${DAY_NAMES[row.dayOfWeek - 1]} close time`}
                disabled={row.closed}
                value={row.closeTime}
                onChange={(e) => updateRow(row.dayOfWeek, { closeTime: e.target.value })}
                className="rounded-xl border border-slate-300 px-3 py-2 text-sm disabled:bg-slate-100"
              />
              <label className="inline-flex items-center gap-2 text-xs font-semibold text-slate-700 cursor-pointer">
                <input
                  type="checkbox"
                  checked={row.closed}
                  onChange={(e) => updateRow(row.dayOfWeek, { closed: e.target.checked })}
                  className="h-4 w-4 rounded border-slate-300 text-brand-600"
                />
                Closed this day
              </label>
            </div>
          ))}
        </div>

        <div className="flex justify-end pt-2">
          <button
            type="submit"
            disabled={isSaving}
            className="inline-flex items-center gap-2 rounded-xl bg-brand-600 px-5 py-2.5 text-sm font-semibold text-white hover:bg-brand-700 disabled:opacity-60"
          >
            <Save className="h-4 w-4" aria-hidden="true" />
            {isSaving ? 'Saving Hours...' : 'Save Operating Hours'}
          </button>
        </div>
      </form>
    </div>
  );
}
