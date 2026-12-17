import { useCallback, useEffect, useState } from 'react';
import { ArrowLeft, Check, Power, X } from 'lucide-react';
import { Link, useParams } from 'react-router-dom';
import { FormAlert } from '../components/FormAlert';
import { DietaryBadge, RestaurantApprovalBadge } from '../components/RestaurantBadges';
import { adminRestaurantService } from '../services/adminRestaurantService';
import type { RestaurantDetailPayload } from '../types/restaurant';
import { parseApiError } from '../utils/errorParser';
import { formatInr } from '../utils/formatters';

export function AdminRestaurantDetailPage() {
  const { restaurantId } = useParams();
  const numericId = Number(restaurantId);

  const [detail, setDetail] = useState<RestaurantDetailPayload | null>(null);
  const [notes, setNotes] = useState('');
  const [isLoading, setIsLoading] = useState(true);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [successMsg, setSuccessMsg] = useState<string | null>(null);

  const loadDetail = useCallback(async () => {
    setIsLoading(true);
    try {
      const res = await adminRestaurantService.getRestaurantDetail(numericId);
      setDetail(res.data);
    } catch (err) {
      setErrorMsg(parseApiError(err).message);
    } finally {
      setIsLoading(false);
    }
  }, [numericId]);

  useEffect(() => {
    void loadDetail();
  }, [loadDetail]);

  const handleDecision = async (decision: 'APPROVE' | 'REJECT') => {
    setErrorMsg(null);
    setSuccessMsg(null);
    try {
      const res = await adminRestaurantService.decideApproval(
        numericId,
        decision,
        notes.trim() || undefined
      );
      setSuccessMsg(res.message);
      await loadDetail();
    } catch (err) {
      setErrorMsg(parseApiError(err).message);
    }
  };

  const handleToggleActive = async () => {
    if (!detail) return;
    setErrorMsg(null);
    setSuccessMsg(null);
    try {
      const res = await adminRestaurantService.updateActiveStatus(
        numericId,
        !detail.restaurant.active,
        notes.trim() || undefined
      );
      setSuccessMsg(res.message);
      await loadDetail();
    } catch (err) {
      setErrorMsg(parseApiError(err).message);
    }
  };

  if (isLoading) {
    return <div className="h-48 animate-pulse rounded-3xl border border-slate-200 bg-white" />;
  }

  if (!detail) {
    return <FormAlert variant="error" message={errorMsg || 'Restaurant not found.'} />;
  }

  const r = detail.restaurant;

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between">
        <Link
          to="/admin/restaurants"
          className="inline-flex items-center gap-1.5 text-xs font-semibold text-brand-600 hover:underline"
        >
          <ArrowLeft className="h-3.5 w-3.5" aria-hidden="true" />
          Back to Restaurant Management
        </Link>
        <RestaurantApprovalBadge status={r.approvalStatus} />
      </div>

      {errorMsg ? <FormAlert variant="error" message={errorMsg} /> : null}
      {successMsg ? <FormAlert variant="success" message={successMsg} /> : null}

      <section className="rounded-3xl border border-slate-200/90 bg-white p-6 shadow-card space-y-4">
        <div className="flex flex-col gap-3 sm:flex-row sm:items-start sm:justify-between">
          <div>
            <h1 className="text-2xl font-bold text-slate-900">{r.name}</h1>
            <p className="mt-1 text-sm text-slate-600">{r.description}</p>
            <p className="mt-2 text-xs text-slate-500">
              Owner: {r.ownerName || `#${r.ownerUserId}`} &bull; {r.addressLine}, {r.locality},{' '}
              {r.city} &bull; {r.contactPhone} &bull; {r.contactEmail}
            </p>
          </div>
          <span
            className={`rounded-full px-3 py-1 text-xs font-semibold ${
              r.active ? 'bg-emerald-50 text-emerald-700' : 'bg-rose-50 text-rose-700'
            }`}
          >
            {r.active ? 'Active' : 'Deactivated'}
          </span>
        </div>

        <div className="border-t border-slate-100 pt-4 space-y-3">
          <div>
            <label htmlFor="admin-rest-notes" className="block text-xs font-semibold text-slate-700">
              Verification / Governance Notes
            </label>
            <input
              id="admin-rest-notes"
              type="text"
              value={notes}
              onChange={(e) => setNotes(e.target.value)}
              placeholder="Optional verification comment..."
              className="mt-1 w-full rounded-xl border border-slate-300 px-3 py-2 text-xs"
            />
          </div>

          <div className="flex flex-wrap gap-2">
            <button
              type="button"
              onClick={() => void handleDecision('APPROVE')}
              className="inline-flex items-center gap-1.5 rounded-xl bg-emerald-600 px-4 py-2 text-xs font-semibold text-white hover:bg-emerald-700"
            >
              <Check className="h-4 w-4" aria-hidden="true" />
              Approve Restaurant
            </button>
            <button
              type="button"
              onClick={() => void handleDecision('REJECT')}
              className="inline-flex items-center gap-1.5 rounded-xl bg-rose-600 px-4 py-2 text-xs font-semibold text-white hover:bg-rose-700"
            >
              <X className="h-4 w-4" aria-hidden="true" />
              Reject Restaurant
            </button>
            <button
              type="button"
              onClick={() => void handleToggleActive()}
              className="inline-flex items-center gap-1.5 rounded-xl border border-slate-300 bg-white px-4 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
            >
              <Power className="h-4 w-4" aria-hidden="true" />
              {r.active ? 'Deactivate Restaurant' : 'Activate Restaurant'}
            </button>
          </div>
        </div>
      </section>

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
        <section className="rounded-3xl border border-slate-200/90 bg-white p-5 shadow-card space-y-3">
          <h2 className="text-sm font-bold text-slate-900">
            Food Category Oversight ({detail.categories.length})
          </h2>
          {detail.categories.length === 0 ? (
            <p className="text-xs text-slate-500">No categories configured yet.</p>
          ) : (
            <ul className="divide-y divide-slate-100 text-xs">
              {detail.categories.map((c) => (
                <li key={c.id} className="flex items-center justify-between py-2">
                  <span className="font-semibold text-slate-800">{c.name}</span>
                  <span className="text-slate-500">
                    {c.itemCount} item(s) &bull; {c.active ? 'Active' : 'Inactive'}
                  </span>
                </li>
              ))}
            </ul>
          )}
        </section>

        <section className="rounded-3xl border border-slate-200/90 bg-white p-5 shadow-card space-y-3">
          <h2 className="text-sm font-bold text-slate-900">
            Menu Catalogue ({detail.menuItems.length})
          </h2>
          {detail.menuItems.length === 0 ? (
            <p className="text-xs text-slate-500">No food items added yet.</p>
          ) : (
            <ul className="divide-y divide-slate-100 text-xs">
              {detail.menuItems.map((m) => (
                <li key={m.id} className="flex items-center justify-between py-2">
                  <div className="flex items-center gap-2">
                    <DietaryBadge type={m.dietaryType} />
                    <span className="font-semibold text-slate-800">{m.name}</span>
                  </div>
                  <span className="font-mono font-semibold text-slate-700">
                    {formatInr(m.effectivePrice)} ({m.orderable ? 'Available' : 'Unavailable'})
                  </span>
                </li>
              ))}
            </ul>
          )}
        </section>
      </div>
    </div>
  );
}
