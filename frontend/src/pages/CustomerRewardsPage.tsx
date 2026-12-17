import { useEffect, useState } from 'react';
import { Award, Clock, Coins, Gift, TrendingUp } from 'lucide-react';
import { Link } from 'react-router-dom';
import { FormAlert } from '../components/FormAlert';
import { loyaltyService, type CustomerRewardsSummary } from '../services/loyaltyService';
import { parseApiError } from '../utils/errorParser';
import { formatInr } from '../utils/formatters';

export function CustomerRewardsPage() {
  const [summary, setSummary] = useState<CustomerRewardsSummary | null>(null);
  const [loading, setLoading] = useState(true);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const loadRewards = () => {
    setLoading(true);
    setErrorMsg(null);
    loyaltyService
      .getCustomerRewards()
      .then((res) => {
        if (res.success && res.data) {
          setSummary(res.data);
        }
      })
      .catch((err) => {
        setErrorMsg(parseApiError(err).message || 'Unable to load loyalty rewards');
      })
      .finally(() => setLoading(false));
  };

  useEffect(() => {
    loadRewards();
  }, []);

  if (loading) {
    return (
      <div className="mx-auto max-w-4xl space-y-4 pb-24 sm:pb-8">
        <div className="h-36 animate-pulse rounded-3xl bg-slate-200" />
        <div className="h-44 animate-pulse rounded-3xl bg-slate-200" />
      </div>
    );
  }

  const nextTarget = summary?.nextTier
    ? summary.lifetimePoints + (summary.pointsToNextTier ?? 0)
    : summary?.lifetimePoints ?? 100;
  const progressPct = summary
    ? summary.nextTier
      ? Math.min(100, Math.round((summary.lifetimePoints / Math.max(1, nextTarget)) * 100))
      : 100
    : 0;

  return (
    <div className="mx-auto max-w-4xl space-y-6 pb-24 sm:pb-8">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Loyalty &amp; Rewards</h1>
          <p className="text-sm text-slate-600">
            Earn FoodFly points on delivered, settled orders across Chennai kitchens.
          </p>
        </div>
        <Link to="/restaurants" className="ff-btn-primary">
          Order &amp; Earn Points
        </Link>
      </div>

      {errorMsg ? (
        <div className="space-y-2">
          <FormAlert variant="error" message={errorMsg} />
          <button
            type="button"
            onClick={loadRewards}
            className="inline-flex items-center rounded-xl border border-slate-200 bg-white px-4 py-2 text-xs font-semibold text-slate-800 hover:bg-slate-50"
          >
            Retry
          </button>
        </div>
      ) : null}

      {summary ? (
        <>
          <div className="rounded-3xl bg-gradient-to-r from-brand-600 to-red-600 p-5 sm:p-6 text-white shadow-lg">
            <div className="flex flex-wrap items-center justify-between gap-4">
              <div>
                <p className="text-xs font-semibold uppercase tracking-wider text-white/80">
                  FoodFly Rewards Balance
                </p>
                <p className="mt-1 text-3xl font-extrabold">{summary.pointsBalance} pts</p>
                <p className="text-xs text-white/90">
                  Worth {formatInr(summary.pointsValueInr)} at checkout
                </p>
              </div>
              <div className="rounded-2xl bg-white/15 px-4 py-2.5 text-right backdrop-blur-sm">
                <p className="text-[11px] font-semibold uppercase tracking-wider text-white/80">
                  Tier Status
                </p>
                <p className="text-lg font-bold">{summary.tier}</p>
              </div>
            </div>
          </div>
          {(summary.expiringSoonPoints ?? 0) > 0 ? (
            <div className="flex items-start gap-2.5 rounded-2xl border border-amber-200 bg-amber-50 p-4 text-xs text-amber-900">
              <Clock className="mt-0.5 h-4 w-4 shrink-0 text-amber-600" aria-hidden="true" />
              <p>
                <span className="font-bold">{summary.expiringSoonPoints} point(s)</span> are expiring within the next 14 days. Redeem them at checkout before expiry.
              </p>
            </div>
          ) : null}

          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <div className="ff-card p-5 space-y-1">
              <div className="flex items-center gap-2 text-xs font-semibold text-slate-500">
                <Coins className="h-4 w-4 text-amber-500" aria-hidden="true" />
                Available Points
              </div>
              <p className="text-2xl font-bold text-slate-900">{summary.pointsBalance}</p>
              <p className="text-xs text-slate-500">Value: {formatInr(summary.pointsValueInr)}</p>
            </div>

            <div className="ff-card p-5 space-y-1">
              <div className="flex items-center gap-2 text-xs font-semibold text-slate-500">
                <Award className="h-4 w-4 text-brand-600" aria-hidden="true" />
                Membership Tier
              </div>
              <p className="text-2xl font-bold text-brand-700">{summary.tier}</p>
              <p className="text-xs text-slate-500">
                Multiplier: {summary.multiplierPct ?? 100}% &bull; Lifetime: {summary.lifetimePoints}
              </p>
            </div>

            <div className="ff-card p-5 space-y-1">
              <div className="flex items-center gap-2 text-xs font-semibold text-slate-500">
                <TrendingUp className="h-4 w-4 text-emerald-600" aria-hidden="true" />
                Earned &amp; Redeemed
              </div>
              <p className="text-lg font-bold text-slate-900">
                +{summary.totalEarned ?? 0} / -{summary.totalRedeemed ?? 0}
              </p>
              <p className="text-xs text-slate-500">Total earned vs redeemed</p>
            </div>

            <div className="ff-card p-5 space-y-1">
              <div className="flex items-center gap-2 text-xs font-semibold text-slate-500">
                <Gift className="h-4 w-4 text-indigo-600" aria-hidden="true" />
                Earning &amp; Expiry
              </div>
              <p className="text-lg font-bold text-slate-900">
                {summary.config.pointsPer100Inr} pts / ₹100
              </p>
              <p className="text-xs text-slate-500">
                {summary.config.active ? 'Program Active' : 'Paused'} &bull;{' '}
                {summary.config.pointsExpiryDays ?? 90}d expiry
              </p>
            </div>
          </div>

          {/* Tier Progress & How It Works */}
          <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
            <section className="ff-card p-5 space-y-3">
              <div className="flex items-center justify-between text-xs font-semibold text-slate-700">
                <span>Tier Progress ({summary.tier})</span>
                <span>
                  {summary.nextTier
                    ? `${summary.pointsToNextTier ?? 0} pts to ${summary.nextTier}`
                    : 'Highest Tier Reached'}
                </span>
              </div>
              <div className="h-2.5 w-full overflow-hidden rounded-full bg-slate-100">
                <div
                  className="h-full rounded-full bg-brand-600 transition-all"
                  style={{ width: `${progressPct}%` }}
                />
              </div>
              <p className="text-xs text-slate-500">
                Silver ({summary.config.silverThreshold ?? 300} pts · {summary.config.silverMultiplierPct ?? 110}%), Gold ({summary.config.goldThreshold ?? 1000} pts · {summary.config.goldMultiplierPct ?? 125}%), Platinum ({summary.config.platinumThreshold ?? 2500} pts · {summary.config.platinumMultiplierPct ?? 150}%).
              </p>
            </section>

            <section className="ff-card p-5 space-y-2 text-xs text-slate-600">
              <h2 className="text-sm font-bold text-slate-900">How Points Work</h2>
              <p>
                &bull; <span className="font-semibold text-slate-800">Earn:</span> {summary.config.pointsPer100Inr} pts per ₹100 after verified delivery &amp; Cash on Delivery settlement.
              </p>
              <p>
                &bull; <span className="font-semibold text-slate-800">Redeem:</span> 1 pt = ₹{((summary.config.redeemValuePaisePerPoint || 100) / 100).toFixed(2)} (min {summary.config.minRedeemPoints} pts, up to {summary.config.maxRedeemPercent ?? 25}% of item subtotal).
              </p>
              <p>
                &bull; <span className="font-semibold text-slate-800">Protection:</span> Cancelled/refunded orders reverse earned points &amp; restore redeemed points safely.
              </p>
            </section>
          </div>

          <section className="ff-card p-6 space-y-4">
            <h2 className="text-base font-bold text-slate-900">Points History</h2>
            {summary.transactions.length === 0 ? (
              <p className="text-sm text-slate-500">
                No points transactions yet. Complete a paid or COD-settled delivery to earn points.
              </p>
            ) : (
              <div className="divide-y divide-slate-100">
                {summary.transactions.map((tx) => (
                  <div
                    key={tx.id}
                    className="flex flex-wrap items-center justify-between gap-2 py-3 text-sm"
                  >
                    <div>
                      <p className="font-semibold text-slate-900">{tx.description}</p>
                      <p className="text-xs text-slate-500">
                        {tx.transactionType} &bull; {new Date(tx.createdAt).toLocaleString()}
                        {tx.expiresAt && tx.transactionType === 'EARN'
                          ? ` • ${tx.expired ? 'Expired' : `Expires ${new Date(tx.expiresAt).toLocaleDateString()}`}`
                          : ''}
                      </p>
                    </div>
                    <span
                      className={`font-mono font-bold ${
                        tx.points >= 0 ? 'text-emerald-700' : 'text-rose-700'
                      }`}
                    >
                      {tx.points >= 0 ? `+${tx.points}` : tx.points} pts
                    </span>
                  </div>
                ))}
              </div>
            )}
          </section>
        </>
      ) : null}
    </div>
  );
}
