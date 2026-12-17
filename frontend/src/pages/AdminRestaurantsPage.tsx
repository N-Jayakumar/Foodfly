import { useCallback, useEffect, useState } from 'react';
import { Eye, Search } from 'lucide-react';
import { Link } from 'react-router-dom';
import { FormAlert } from '../components/FormAlert';
import { RestaurantApprovalBadge } from '../components/RestaurantBadges';
import { adminRestaurantService } from '../services/adminRestaurantService';
import type { PaginationMeta } from '../types/admin';
import type { RestaurantApprovalStatus, RestaurantItem } from '../types/restaurant';
import { parseApiError } from '../utils/errorParser';

export function AdminRestaurantsPage() {
  const [restaurants, setRestaurants] = useState<RestaurantItem[]>([]);
  const [meta, setMeta] = useState<PaginationMeta | null>(null);
  const [approvalFilter, setApprovalFilter] = useState<RestaurantApprovalStatus | ''>('');
  const [activeFilter, setActiveFilter] = useState<'' | 'true' | 'false'>('');
  const [search, setSearch] = useState('');
  const [page, setPage] = useState(0);
  const [isLoading, setIsLoading] = useState(true);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const loadRestaurants = useCallback(async () => {
    setIsLoading(true);
    setErrorMsg(null);
    try {
      const res = await adminRestaurantService.listRestaurants({
        page,
        size: 15,
        approvalStatus: approvalFilter,
        active: activeFilter,
        search,
      });
      setRestaurants(res.data);
      setMeta(res.meta ?? null);
    } catch (err) {
      setErrorMsg(parseApiError(err).message);
    } finally {
      setIsLoading(false);
    }
  }, [page, approvalFilter, activeFilter, search]);

  useEffect(() => {
    void loadRestaurants();
  }, [loadRestaurants]);

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <p className="text-xs font-semibold uppercase tracking-wider text-brand-600">
            Admin Portal
          </p>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">
            Restaurant Management &amp; Approvals
          </h1>
          <p className="text-sm text-slate-600">
            Review Chennai restaurant submissions, approve listings, and monitor activation status.
          </p>
        </div>
        <Link
          to="/admin/users"
          className="inline-flex items-center rounded-xl border border-slate-200 bg-white px-4 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
        >
          Back to Users
        </Link>
      </div>

      {errorMsg ? <FormAlert variant="error" message={errorMsg} /> : null}

      <div className="grid grid-cols-1 gap-3 rounded-2xl border border-slate-200/90 bg-white p-4 shadow-card sm:grid-cols-4">
        <div className="sm:col-span-2 relative">
          <Search className="pointer-events-none absolute left-3 top-3 h-4 w-4 text-slate-400" />
          <input
            type="search"
            aria-label="Search restaurants"
            value={search}
            onChange={(e) => {
              setPage(0);
              setSearch(e.target.value);
            }}
            placeholder="Search name, locality, or cuisine..."
            className="w-full rounded-xl border border-slate-300 pl-9 pr-3 py-2 text-sm"
          />
        </div>
        <select
          aria-label="Filter by approval status"
          value={approvalFilter}
          onChange={(e) => {
            setPage(0);
            setApprovalFilter(e.target.value as RestaurantApprovalStatus | '');
          }}
          className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm"
        >
          <option value="">All Approval States</option>
          <option value="PENDING_APPROVAL">PENDING_APPROVAL</option>
          <option value="APPROVED">APPROVED</option>
          <option value="DRAFT">DRAFT</option>
          <option value="REJECTED">REJECTED</option>
        </select>
        <select
          aria-label="Filter by active status"
          value={activeFilter}
          onChange={(e) => {
            setPage(0);
            setActiveFilter(e.target.value as '' | 'true' | 'false');
          }}
          className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm"
        >
          <option value="">All Active States</option>
          <option value="true">Active Only</option>
          <option value="false">Deactivated Only</option>
        </select>
      </div>

      <div className="overflow-hidden rounded-3xl border border-slate-200/90 bg-white shadow-card">
        <div className="overflow-x-auto">
          <table className="min-w-full divide-y divide-slate-200 text-sm">
            <thead className="bg-surface-canvas text-left text-xs font-semibold uppercase tracking-wider text-slate-500">
              <tr>
                <th className="px-4 py-3">Restaurant</th>
                <th className="px-4 py-3">Owner</th>
                <th className="px-4 py-3">Approval</th>
                <th className="px-4 py-3">State</th>
                <th className="px-4 py-3 text-right">Details</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {isLoading ? (
                <tr>
                  <td colSpan={5} className="px-4 py-8 text-center text-slate-500">
                    Loading restaurants...
                  </td>
                </tr>
              ) : restaurants.length === 0 ? (
                <tr>
                  <td colSpan={5} className="px-4 py-8 text-center text-slate-500">
                    No restaurants found.
                  </td>
                </tr>
              ) : (
                restaurants.map((r) => (
                  <tr key={r.id} className="hover:bg-surface-canvas/60">
                    <td className="px-4 py-3">
                      <p className="font-semibold text-slate-900">{r.name}</p>
                      <p className="text-xs text-slate-500">
                        {r.locality}, {r.city} &bull; {r.cuisineCategories.join(', ')}
                      </p>
                    </td>
                    <td className="px-4 py-3 text-xs text-slate-700">
                      {r.ownerName || `Owner #${r.ownerUserId}`}
                    </td>
                    <td className="px-4 py-3">
                      <RestaurantApprovalBadge status={r.approvalStatus} />
                    </td>
                    <td className="px-4 py-3 text-xs font-semibold">
                      <span
                        className={`rounded-full px-2.5 py-0.5 ${
                          r.active ? 'bg-emerald-50 text-emerald-700' : 'bg-rose-50 text-rose-700'
                        }`}
                      >
                        {r.active ? 'Active' : 'Deactivated'}
                      </span>
                    </td>
                    <td className="px-4 py-3 text-right">
                      <Link
                        to={`/admin/restaurants/${r.id}`}
                        className="inline-flex items-center gap-1 rounded-lg border border-slate-200 px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                      >
                        <Eye className="h-3.5 w-3.5" aria-hidden="true" />
                        Review
                      </Link>
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>

        {meta && meta.totalPages > 1 ? (
          <div className="flex items-center justify-between border-t border-slate-100 px-4 py-3 text-xs">
            <span>
              Page {meta.page + 1} of {meta.totalPages} ({meta.totalElements} restaurants)
            </span>
            <div className="flex gap-2">
              <button
                type="button"
                disabled={page === 0}
                onClick={() => setPage((p) => Math.max(0, p - 1))}
                className="rounded-lg border border-slate-200 px-3 py-1 font-semibold disabled:opacity-40"
              >
                Previous
              </button>
              <button
                type="button"
                disabled={page + 1 >= meta.totalPages}
                onClick={() => setPage((p) => p + 1)}
                className="rounded-lg border border-slate-200 px-3 py-1 font-semibold disabled:opacity-40"
              >
                Next
              </button>
            </div>
          </div>
        ) : null}
      </div>
    </div>
  );
}
