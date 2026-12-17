import { useCallback, useEffect, useState } from 'react';
import { BarChart3, TrendingDown, TrendingUp } from 'lucide-react';
import { useParams } from 'react-router-dom';
import { FormAlert } from '../components/FormAlert';
import { OwnerRestaurantSubnav } from '../components/OwnerRestaurantSubnav';
import { ownerOrderAnalyticsService } from '../services/ownerOrderAnalyticsService';
import type { OwnerAnalyticsResponse } from '../types/phase6';
import { parseApiError } from '../utils/errorParser';
import { formatInr } from '../utils/formatters';

export function OwnerAnalyticsPage() {
  const { restaurantId } = useParams();
  const numericId = Number(restaurantId);

  const [analytics, setAnalytics] = useState<OwnerAnalyticsResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const loadAnalytics = useCallback(async () => {
    setLoading(true);
    setErrorMsg(null);
    try {
      const res = await ownerOrderAnalyticsService.getAnalytics(numericId);
      setAnalytics(res.data);
    } catch (err) {
      setErrorMsg(parseApiError(err).message);
    } finally {
      setLoading(false);
    }
  }, [numericId]);

  useEffect(() => {
    void loadAnalytics();
  }, [loadAnalytics]);

  const maxTrendRevenue =
    analytics?.salesTrends.reduce((max, p) => Math.max(max, p.revenue), 0) ?? 0;

  return (
    <div className="space-y-6">
      <div>
        <p className="text-xs font-semibold uppercase tracking-wider text-brand-600">
          Performance Insights
        </p>
        <h1 className="text-2xl font-bold text-slate-900">Restaurant Analytics</h1>
        <p className="mt-1 text-sm text-slate-600">
          Verified revenue metrics excluding unpaid, failed, and cancelled orders.
        </p>
      </div>

      <OwnerRestaurantSubnav restaurantId={numericId} />

      {errorMsg ? <FormAlert variant="error" message={errorMsg} /> : null}

      {loading ? (
        <div className="grid gap-4 sm:grid-cols-3">
          <div className="h-24 animate-pulse rounded-3xl bg-slate-200" />
          <div className="h-24 animate-pulse rounded-3xl bg-slate-200" />
          <div className="h-24 animate-pulse rounded-3xl bg-slate-200" />
        </div>
      ) : !analytics ? null : (
        <>
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-5">
            <div className="rounded-3xl border border-slate-200 bg-white p-5 shadow-card">
              <p className="text-xs font-medium text-slate-500">Daily Sales</p>
              <p className="mt-1 text-xl font-bold font-mono text-slate-900">
                {formatInr(analytics.dailySales)}
              </p>
            </div>
            <div className="rounded-3xl border border-slate-200 bg-white p-5 shadow-card">
              <p className="text-xs font-medium text-slate-500">Weekly Sales (7d)</p>
              <p className="mt-1 text-xl font-bold font-mono text-slate-900">
                {formatInr(analytics.weeklySales)}
              </p>
            </div>
            <div className="rounded-3xl border border-slate-200 bg-white p-5 shadow-card">
              <p className="text-xs font-medium text-slate-500">Monthly Sales (30d)</p>
              <p className="mt-1 text-xl font-bold font-mono text-slate-900">
                {formatInr(analytics.monthlySales)}
              </p>
            </div>
            <div className="rounded-3xl border border-slate-200 bg-white p-5 shadow-card">
              <p className="text-xs font-medium text-slate-500">Paid Orders / AOV</p>
              <p className="mt-1 text-xl font-bold text-slate-900">
                {analytics.orderCount}{' '}
                <span className="text-xs font-mono text-slate-500">
                  ({formatInr(analytics.averageOrderValue)})
                </span>
              </p>
            </div>
            <div className="rounded-3xl border border-slate-200 bg-white p-5 shadow-card">
              <p className="text-xs font-medium text-slate-500">Cancelled / Rejected</p>
              <p className="mt-1 text-xl font-bold text-rose-700">{analytics.cancelledOrders}</p>
            </div>
          </div>

          <div className="grid gap-6 lg:grid-cols-2">
            <section className="rounded-3xl border border-slate-200 bg-white p-5 shadow-card space-y-3">
              <h2 className="flex items-center gap-2 text-sm font-bold text-slate-900">
                <TrendingUp className="h-4 w-4 text-emerald-600" aria-hidden="true" />
                Best-Selling Dishes
              </h2>
              {analytics.bestSellingFoods.length === 0 ? (
                <p className="text-xs text-slate-500">
                  No paid dish sales recorded yet for this kitchen.
                </p>
              ) : (
                <div className="space-y-2">
                  {analytics.bestSellingFoods.map((d) => (
                    <div
                      key={d.foodItemId}
                      className="flex items-center justify-between rounded-xl bg-surface-canvas px-3 py-2 text-xs"
                    >
                      <span className="font-semibold text-slate-900">{d.foodName}</span>
                      <span className="font-mono text-slate-700">
                        {d.quantitySold} sold &bull; {formatInr(d.revenue)}
                      </span>
                    </div>
                  ))}
                </div>
              )}
            </section>

            <section className="rounded-3xl border border-slate-200 bg-white p-5 shadow-card space-y-3">
              <h2 className="flex items-center gap-2 text-sm font-bold text-slate-900">
                <TrendingDown className="h-4 w-4 text-amber-600" aria-hidden="true" />
                Least-Selling Dishes
              </h2>
              {analytics.leastSellingFoods.length === 0 ? (
                <p className="text-xs text-slate-500">
                  No paid dish sales recorded yet for this kitchen.
                </p>
              ) : (
                <div className="space-y-2">
                  {analytics.leastSellingFoods.map((d) => (
                    <div
                      key={d.foodItemId}
                      className="flex items-center justify-between rounded-xl bg-surface-canvas px-3 py-2 text-xs"
                    >
                      <span className="font-semibold text-slate-900">{d.foodName}</span>
                      <span className="font-mono text-slate-700">
                        {d.quantitySold} sold &bull; {formatInr(d.revenue)}
                      </span>
                    </div>
                  ))}
                </div>
              )}
            </section>
          </div>

          <section className="rounded-3xl border border-slate-200 bg-white p-5 shadow-card space-y-3">
            <h2 className="flex items-center gap-2 text-sm font-bold text-slate-900">
              <BarChart3 className="h-4 w-4 text-brand-600" aria-hidden="true" />
              Sales Trends
            </h2>
            {analytics.salesTrends.length === 0 ? (
              <p className="text-xs text-slate-500">
                Daily sales chart will appear once verified orders are completed.
              </p>
            ) : (
              <div className="space-y-2">
                {analytics.salesTrends.map((point) => {
                  const pct =
                    maxTrendRevenue > 0
                      ? Math.max(8, Math.round((point.revenue / maxTrendRevenue) * 100))
                      : 0;
                  return (
                    <div key={point.date} className="space-y-1 text-xs">
                      <div className="flex justify-between text-slate-700">
                        <span className="font-mono">{point.date}</span>
                        <span className="font-mono font-semibold">
                          {point.orderCount} order(s) &bull; {formatInr(point.revenue)}
                        </span>
                      </div>
                      <div className="h-2.5 w-full rounded-full bg-slate-100 overflow-hidden">
                        <div
                          className="h-full rounded-full bg-brand-600"
                          style={{ width: `${pct}%` }}
                        />
                      </div>
                    </div>
                  );
                })}
              </div>
            )}
          </section>
        </>
      )}
    </div>
  );
}
