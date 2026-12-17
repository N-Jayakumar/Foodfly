import { useCallback, useEffect, useState } from 'react';
import { motion } from 'framer-motion';
import { AdminSubnav } from '../components/AdminSubnav';
import { FormAlert } from '../components/FormAlert';
import { LoadingSkeleton } from '../components/LoadingSkeleton';
import { adminPortalService } from '../services/adminPortalService';
import {
  loyaltyService,
  type AdminLoyaltyAccountView,
  type AdminLoyaltyTransactionView,
  type LoyaltyConfigView,
} from '../services/loyaltyService';
import type { AdminCouponView, DiscountType } from '../types/phase8';
import { parseApiError } from '../utils/errorParser';

export function AdminCouponsPage() {
  const [coupons, setCoupons] = useState<AdminCouponView[]>([]);
  const [loyaltyCfg, setLoyaltyCfg] = useState<LoyaltyConfigView>({
    pointsPer100Inr: 10,
    redeemValuePaisePerPoint: 100,
    minRedeemPoints: 50,
    active: true,
    maxRedeemPercent: 25,
    pointsExpiryDays: 90,
    silverThreshold: 300,
    goldThreshold: 1000,
    platinumThreshold: 2500,
    silverMultiplierPct: 110,
    goldMultiplierPct: 125,
    platinumMultiplierPct: 150,
  });
  const [loyaltyAccounts, setLoyaltyAccounts] = useState<AdminLoyaltyAccountView[]>([]);
  const [loyaltyTxs, setLoyaltyTxs] = useState<AdminLoyaltyTransactionView[]>([]);
  const [adjustUserId, setAdjustUserId] = useState('');
  const [adjustDelta, setAdjustDelta] = useState('');
  const [adjustReason, setAdjustReason] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);

  const [code, setCode] = useState('');
  const [description, setDescription] = useState('');
  const [discountType, setDiscountType] = useState<DiscountType>('PERCENTAGE');
  const [discountValue, setDiscountValue] = useState('15');
  const [minOrderAmount, setMinOrderAmount] = useState('199');
  const [maxDiscountAmount, setMaxDiscountAmount] = useState('100');
  const [usageLimit, setUsageLimit] = useState('100');
  const [perCustomerLimit, setPerCustomerLimit] = useState('1');
  const [categoryName, setCategoryName] = useState('');
  const [startsAt, setStartsAt] = useState(() => new Date().toISOString().slice(0, 16));
  const [expiresAt, setExpiresAt] = useState(() =>
    new Date(Date.now() + 7 * 86400_000).toISOString().slice(0, 16)
  );

  const loadCoupons = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [res, cfgRes, acctRes, txRes] = await Promise.all([
        adminPortalService.listCoupons(),
        loyaltyService.getAdminConfig().catch(() => null),
        loyaltyService.listAdminAccounts().catch(() => null),
        loyaltyService.listAdminTransactions().catch(() => null),
      ]);
      setCoupons(res.data);
      if (cfgRes?.success && cfgRes.data) {
        setLoyaltyCfg(cfgRes.data);
      }
      if (acctRes?.success && acctRes.data) {
        setLoyaltyAccounts(acctRes.data);
      }
      if (txRes?.success && txRes.data) {
        setLoyaltyTxs(txRes.data);
      }
    } catch (err) {
      setError(parseApiError(err).message);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadCoupons();
  }, [loadCoupons]);

  const handleCreate = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    setFeedback(null);
    try {
      await adminPortalService.createCoupon({
        code,
        description,
        discountType,
        discountValue: Number(discountValue),
        minOrderAmount: Number(minOrderAmount),
        maxDiscountAmount: maxDiscountAmount ? Number(maxDiscountAmount) : null,
        startsAt: new Date(startsAt).toISOString(),
        expiresAt: new Date(expiresAt).toISOString(),
        active: true,
        usageLimit: usageLimit ? Number(usageLimit) : null,
        perCustomerLimit: Number(perCustomerLimit) || 1,
        categoryName: categoryName || null,
      });
      setFeedback(`Coupon ${code.toUpperCase()} created.`);
      setCode('');
      setDescription('');
      await loadCoupons();
    } catch (err) {
      setError(parseApiError(err).message);
    }
  };

  const toggleStatus = async (c: AdminCouponView) => {
    setError(null);
    setFeedback(null);
    try {
      await adminPortalService.updateCouponStatus(c.id, !c.active);
      setFeedback(`Coupon ${c.code} ${!c.active ? 'enabled' : 'disabled'}.`);
      await loadCoupons();
    } catch (err) {
      setError(parseApiError(err).message);
    }
  };

  return (
    <motion.div
      initial={{ opacity: 0, y: 10 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ duration: 0.25 }}
      className="space-y-6"
    >
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <p className="text-xs font-semibold uppercase tracking-[0.2em] text-brand-600">
            Admin Governance Portal
          </p>
          <h1 className="text-2xl font-bold text-slate-900">Coupon &amp; Promotion Management</h1>
        </div>
        <AdminSubnav />
      </div>

      {error ? <FormAlert variant="error" message={error} /> : null}
      {feedback ? <FormAlert variant="success" message={feedback} /> : null}

      <form
        onSubmit={(e) => void handleCreate(e)}
        className="rounded-3xl border border-slate-200 bg-white p-6 shadow-sm space-y-4"
      >
        <h2 className="text-base font-bold text-slate-900">Create New Coupon</h2>
        <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4 text-xs">
          <input
            type="text"
            required
            placeholder="Code (e.g. CHENNAI50)"
            value={code}
            onChange={(e) => setCode(e.target.value)}
            className="rounded-xl border border-slate-200 px-3 py-2"
          />
          <input
            type="text"
            required
            placeholder="Description"
            value={description}
            onChange={(e) => setDescription(e.target.value)}
            className="rounded-xl border border-slate-200 px-3 py-2"
          />
          <select
            value={discountType}
            onChange={(e) => setDiscountType(e.target.value as DiscountType)}
            className="rounded-xl border border-slate-200 px-3 py-2"
          >
            <option value="PERCENTAGE">PERCENTAGE</option>
            <option value="FIXED">FIXED</option>
          </select>
          <input
            type="number"
            step="0.01"
            required
            placeholder="Discount Value"
            value={discountValue}
            onChange={(e) => setDiscountValue(e.target.value)}
            className="rounded-xl border border-slate-200 px-3 py-2"
          />
          <input
            type="number"
            step="0.01"
            required
            placeholder="Min Order (₹)"
            value={minOrderAmount}
            onChange={(e) => setMinOrderAmount(e.target.value)}
            className="rounded-xl border border-slate-200 px-3 py-2"
          />
          <input
            type="number"
            step="0.01"
            placeholder="Max Cap (₹)"
            value={maxDiscountAmount}
            onChange={(e) => setMaxDiscountAmount(e.target.value)}
            className="rounded-xl border border-slate-200 px-3 py-2"
          />
          <input
            type="number"
            placeholder="Usage Limit"
            value={usageLimit}
            onChange={(e) => setUsageLimit(e.target.value)}
            className="rounded-xl border border-slate-200 px-3 py-2"
          />
          <input
            type="number"
            min="1"
            placeholder="Per Customer Limit"
            value={perCustomerLimit}
            onChange={(e) => setPerCustomerLimit(e.target.value)}
            className="rounded-xl border border-slate-200 px-3 py-2"
          />
          <input
            type="text"
            placeholder="Category restriction (optional)"
            value={categoryName}
            onChange={(e) => setCategoryName(e.target.value)}
            className="rounded-xl border border-slate-200 px-3 py-2"
          />
          <input
            type="datetime-local"
            required
            value={startsAt}
            onChange={(e) => setStartsAt(e.target.value)}
            className="rounded-xl border border-slate-200 px-3 py-2"
          />
          <input
            type="datetime-local"
            required
            value={expiresAt}
            onChange={(e) => setExpiresAt(e.target.value)}
            className="rounded-xl border border-slate-200 px-3 py-2"
          />
          <button
            type="submit"
            className="rounded-xl bg-brand-600 px-4 py-2 font-semibold text-white hover:bg-brand-700"
          >
            Create Coupon
          </button>
        </div>
      </form>

      {loading ? (
        <LoadingSkeleton />
      ) : coupons.length === 0 ? (
        <div className="rounded-3xl border border-dashed border-slate-200 bg-white p-8 text-center text-sm text-slate-500">
          No coupons configured yet.
        </div>
      ) : (
        <div className="grid gap-3 md:grid-cols-2">
          {coupons.map((c) => (
            <div key={c.id} className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm flex justify-between gap-4">
              <div className="space-y-1 text-xs">
                <div className="flex items-center gap-2">
                  <span className="text-sm font-bold text-slate-900">{c.code}</span>
                  <span
                    className={`rounded-full px-2 py-0.5 font-bold ${
                      c.active ? 'bg-emerald-100 text-emerald-700' : 'bg-slate-100 text-slate-600'
                    }`}
                  >
                    {c.active ? 'ACTIVE' : 'DISABLED'}
                  </span>
                </div>
                <p className="text-slate-600">{c.description}</p>
                <p className="text-slate-600">
                  {c.discountType === 'PERCENTAGE' ? `${c.discountValue}%` : `₹${c.discountValue}`} · Min ₹
                  {c.minOrderAmount} · Used {c.usedCount}
                  {c.usageLimit ? ` / ${c.usageLimit}` : ''}
                </p>
              </div>
              <button
                type="button"
                onClick={() => void toggleStatus(c)}
                className="self-start rounded-xl border border-slate-200 px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50"
              >
                {c.active ? 'Disable' : 'Enable'}
              </button>
            </div>
          ))}
        </div>
      )}

      <section className="ff-card p-5 space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div>
            <h2 className="text-sm font-bold text-slate-900">Loyalty &amp; Rewards Configuration</h2>
            <p className="text-xs text-slate-500">
              Configure how customers earn FoodFly loyalty points on delivered orders.
            </p>
          </div>
          <label className="inline-flex items-center gap-2 text-xs font-semibold text-slate-700">
            <input
              type="checkbox"
              checked={loyaltyCfg.active}
              onChange={(e) => setLoyaltyCfg((p) => ({ ...p, active: e.target.checked }))}
            />
            Program Active
          </label>
        </div>
        <div className="grid grid-cols-1 gap-3 sm:grid-cols-4 text-xs">
          <div>
            <label className="block font-semibold text-slate-700 mb-1">Points / ₹100</label>
            <input
              type="number"
              min="0"
              value={loyaltyCfg.pointsPer100Inr}
              onChange={(e) =>
                setLoyaltyCfg((p) => ({ ...p, pointsPer100Inr: Number(e.target.value) || 0 }))
              }
              className="w-full rounded-xl border border-slate-200 px-3 py-2"
            />
          </div>
          <div>
            <label className="block font-semibold text-slate-700 mb-1">Paise / Point</label>
            <input
              type="number"
              min="1"
              value={loyaltyCfg.redeemValuePaisePerPoint}
              onChange={(e) =>
                setLoyaltyCfg((p) => ({
                  ...p,
                  redeemValuePaisePerPoint: Number(e.target.value) || 1,
                }))
              }
              className="w-full rounded-xl border border-slate-200 px-3 py-2"
            />
          </div>
          <div>
            <label className="block font-semibold text-slate-700 mb-1">Min Redeem Pts</label>
            <input
              type="number"
              min="1"
              value={loyaltyCfg.minRedeemPoints}
              onChange={(e) =>
                setLoyaltyCfg((p) => ({ ...p, minRedeemPoints: Number(e.target.value) || 1 }))
              }
              className="w-full rounded-xl border border-slate-200 px-3 py-2"
            />
          </div>
          <div>
            <label className="block font-semibold text-slate-700 mb-1">Max Redeem %</label>
            <input
              type="number"
              min="1"
              max="100"
              value={loyaltyCfg.maxRedeemPercent ?? 25}
              onChange={(e) =>
                setLoyaltyCfg((p) => ({ ...p, maxRedeemPercent: Number(e.target.value) || 25 }))
              }
              className="w-full rounded-xl border border-slate-200 px-3 py-2"
            />
          </div>
          <div>
            <label className="block font-semibold text-slate-700 mb-1">Expiry (Days)</label>
            <input
              type="number"
              min="1"
              value={loyaltyCfg.pointsExpiryDays ?? 90}
              onChange={(e) =>
                setLoyaltyCfg((p) => ({ ...p, pointsExpiryDays: Number(e.target.value) || 90 }))
              }
              className="w-full rounded-xl border border-slate-200 px-3 py-2"
            />
          </div>
          <div>
            <label className="block font-semibold text-slate-700 mb-1">Silver Threshold</label>
            <input
              type="number"
              min="1"
              value={loyaltyCfg.silverThreshold ?? 300}
              onChange={(e) =>
                setLoyaltyCfg((p) => ({ ...p, silverThreshold: Number(e.target.value) || 300 }))
              }
              className="w-full rounded-xl border border-slate-200 px-3 py-2"
            />
          </div>
          <div>
            <label className="block font-semibold text-slate-700 mb-1">Gold Threshold</label>
            <input
              type="number"
              min="1"
              value={loyaltyCfg.goldThreshold ?? 1000}
              onChange={(e) =>
                setLoyaltyCfg((p) => ({ ...p, goldThreshold: Number(e.target.value) || 1000 }))
              }
              className="w-full rounded-xl border border-slate-200 px-3 py-2"
            />
          </div>
          <div>
            <label className="block font-semibold text-slate-700 mb-1">Platinum Threshold</label>
            <input
              type="number"
              min="1"
              value={loyaltyCfg.platinumThreshold ?? 2500}
              onChange={(e) =>
                setLoyaltyCfg((p) => ({ ...p, platinumThreshold: Number(e.target.value) || 2500 }))
              }
              className="w-full rounded-xl border border-slate-200 px-3 py-2"
            />
          </div>
          <div className="flex items-end gap-2 sm:col-span-2">
            <button
              type="button"
              onClick={async () => {
                setError(null);
                setFeedback(null);
                try {
                  const res = await loyaltyService.updateAdminConfig(loyaltyCfg);
                  if (res.data) setLoyaltyCfg(res.data);
                  setFeedback('Loyalty rewards configuration saved.');
                } catch (err) {
                  setError(parseApiError(err).message);
                }
              }}
              className="flex-1 rounded-xl bg-brand-600 px-4 py-2 font-semibold text-white hover:bg-brand-700"
            >
              Save Rewards Config
            </button>
            <button
              type="button"
              onClick={async () => {
                setError(null);
                setFeedback(null);
                try {
                  const res = await loyaltyService.expireStalePoints();
                  setFeedback(`Expiry sweep complete (${res.data?.expiredEntries ?? 0} entries processed).`);
                  await loadCoupons();
                } catch (err) {
                  setError(parseApiError(err).message);
                }
              }}
              className="rounded-xl border border-slate-200 px-3 py-2 font-semibold text-slate-700 hover:bg-slate-50"
            >
              Run Expiry Sweep
            </button>
          </div>
        </div>

        {/* Admin Manual Adjustment & Customer Balances */}
        <div className="grid grid-cols-1 gap-4 border-t border-slate-100 pt-4 lg:grid-cols-2">
          <div className="space-y-3">
            <h3 className="text-xs font-bold uppercase tracking-wider text-slate-500">
              Manual Points Adjustment (Audited)
            </h3>
            <div className="grid grid-cols-1 gap-2 sm:grid-cols-3 text-xs">
              <input
                type="number"
                placeholder="Customer ID"
                value={adjustUserId}
                onChange={(e) => setAdjustUserId(e.target.value)}
                className="rounded-xl border border-slate-200 px-3 py-2"
              />
              <input
                type="number"
                placeholder="Delta (+50 / -20)"
                value={adjustDelta}
                onChange={(e) => setAdjustDelta(e.target.value)}
                className="rounded-xl border border-slate-200 px-3 py-2"
              />
              <input
                type="text"
                placeholder="Audit reason *"
                value={adjustReason}
                onChange={(e) => setAdjustReason(e.target.value)}
                className="rounded-xl border border-slate-200 px-3 py-2"
              />
            </div>
            <button
              type="button"
              onClick={async () => {
                setError(null);
                setFeedback(null);
                try {
                  await loyaltyService.adjustCustomerPoints({
                    userId: Number(adjustUserId),
                    pointsDelta: Number(adjustDelta),
                    reason: adjustReason,
                  });
                  setFeedback('Loyalty points adjusted & logged in audit trail.');
                  setAdjustUserId('');
                  setAdjustDelta('');
                  setAdjustReason('');
                  await loadCoupons();
                } catch (err) {
                  setError(parseApiError(err).message);
                }
              }}
              className="rounded-xl bg-slate-900 px-4 py-2 text-xs font-semibold text-white hover:bg-slate-800"
            >
              Apply Points Adjustment
            </button>

            <div className="space-y-2 pt-2">
              <h4 className="text-xs font-bold uppercase tracking-wider text-slate-500">
                Customer Reward Balances ({loyaltyAccounts.length})
              </h4>
              <div className="max-h-48 overflow-y-auto divide-y divide-slate-100 text-xs">
                {loyaltyAccounts.map((a) => (
                  <div key={a.userId} className="flex items-center justify-between py-2">
                    <div>
                      <p className="font-semibold text-slate-900">
                        #{a.userId} · {a.email}
                      </p>
                      <p className="text-slate-500">
                        {a.tier} &bull; Lifetime: {a.lifetimePoints} pts
                      </p>
                    </div>
                    <span className="font-mono font-bold text-slate-900">{a.pointsBalance} pts</span>
                  </div>
                ))}
              </div>
            </div>
          </div>

          <div className="space-y-2">
            <h3 className="text-xs font-bold uppercase tracking-wider text-slate-500">
              Recent Loyalty Ledger ({loyaltyTxs.length})
            </h3>
            <div className="max-h-64 overflow-y-auto divide-y divide-slate-100 text-xs">
              {loyaltyTxs.map((tx) => (
                <div key={tx.id} className="flex items-center justify-between gap-2 py-2">
                  <div className="min-w-0">
                    <p className="truncate font-semibold text-slate-900">
                      {tx.userEmail} &bull; {tx.transactionType}
                    </p>
                    <p className="truncate text-slate-500">{tx.description}</p>
                  </div>
                  <span
                    className={`shrink-0 font-mono font-bold ${
                      tx.points >= 0 ? 'text-emerald-700' : 'text-rose-700'
                    }`}
                  >
                    {tx.points >= 0 ? `+${tx.points}` : tx.points} pts
                  </span>
                </div>
              ))}
            </div>
          </div>
        </div>
      </section>
    </motion.div>
  );
}
